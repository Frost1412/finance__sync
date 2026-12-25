const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');

function formatDate(value, timeZone, format) {
  return format === 'HH:mm'
    ? new Intl.DateTimeFormat('en-GB', {timeZone, hour: '2-digit', minute: '2-digit'}).format(value)
    : new Intl.DateTimeFormat('sv-SE', {timeZone}).format(value);
}

function harness() {
  const token = 'sample-token-for-tests';
  const properties = new Map([
    ['SPREADSHEET_ID', 'test-ledger'], ['API_TOKEN', token], ['DEFAULT_CURRENCY', 'EUR'],
  ]);
  const sheets = new Map();
  function makeSheet() {
    const data = [];
    return {
      getLastRow: () => data.length,
      setFrozenRows() {},
      deleteRow: (row) => data.splice(row - 1, 1),
      getParent: () => ({getSpreadsheetTimeZone: () => 'Asia/Ho_Chi_Minh'}),
      data,
      getRange(row, column, height, width) {
        return {
          setNumberFormats() {},
          setValues(values) {
            values.forEach((value, i) => {
              assert.equal(column, 1);
              data[row - 1 + i] = value.map((cell) =>
                typeof cell === 'string' && cell.startsWith("'") ? cell.slice(1) : cell
              );
            });
          },
          getValues: () => data.slice(row - 1, row - 1 + height).map((value) => value.slice(0, width)),
        };
      },
    };
  }
  const source = fs.readFileSync(require.resolve('./Code.gs'), 'utf-8');
  const context = vm.createContext({
    PropertiesService: {
      getScriptProperties: () => ({
        getProperty: (key) => properties.get(key),
        setProperty: (key, value) => properties.set(key, value),
      }),
    },
    LockService: {
      getScriptLock: () => {
        let held = false;
        return {waitLock() { held = true; }, hasLock: () => held, releaseLock() { held = false; }};
      },
    },
    SpreadsheetApp: {
      openById: () => ({
        getSheetByName: (name) => sheets.get(name),
        insertSheet: (name) => {
          const sheet = makeSheet();
          sheets.set(name, sheet);
          return sheet;
        },
      }),
      flush() {},
    },
    Utilities: {getUuid: () => 'shortcut-generated-id', formatDate},
    ContentService: {createTextOutput: (text) => ({setMimeType: () => text}), MimeType: {JSON: 'JSON'}},
  });
  vm.runInContext(source, context);
  return {
    sheets,
    post: (payload, auth = token) => JSON.parse(context.doPost({postData: {contents: JSON.stringify({token: auth, ...payload})}})),
    get: (since = '', auth = token, v = '2') => JSON.parse(context.doGet({parameter: {token: auth, since, v}})),
  };
}

test('rejects unauthorized reads and writes before opening storage', () => {
  const api = harness();
  assert.equal(api.get('', 'wrong').code, 401);
  assert.equal(api.post({amount: 100}, 'wrong').code, 401);
  assert.equal(api.sheets.size, 0);
});

test('normalizes Apple Pay and retries update the same ID with an incremental cursor', () => {
  const api = harness();
  const amount = '€1.234,56';
  const first = api.post({amount, merchant: '=SUM(A1:A5)', card_raw: ' Revolut '});
  assert.equal(first.status, 'ok');
  const full = api.get();
  assert.equal(full.transactions[0].amount, 1234.56);
  assert.equal(full.transactions[0].merchant, '=SUM(A1:A5)');
  assert.equal(full.transactions[0].category, 'Khác');
  assert.equal(full.transactions[0].card_raw, 'Revolut');
  assert.equal(full.transactions[0]._sheet_row, undefined);
  assert.equal(api.get(full.server_time).transactions.length, 0);
  assert.equal(api.post({id: first.id, is_split: true, my_share: 0}).status, 'ok');
  const delta = api.get(full.server_time);
  assert.equal(delta.transactions.length, 1);
  assert.equal(delta.transactions[0].is_split, true);
  assert.equal(delta.transactions[0].my_share, 0);
  assert.equal(api.get().transactions.length, 1);
});

test('guesses the same categories as the Android app', () => {
  const api = harness();
  // Keep in step with FinanceTest.merchantKeywordsMatchTheSheetScript.
  const expected = {
    'Phúc Long Nguyễn Huệ': 'Ăn uống', 'WinMart+': 'Siêu thị', 'Grab': 'Di chuyển', 'Tiền nước tháng 12': 'Hóa đơn',
    'Nhà thuốc Long Châu': 'Sức khỏe', 'Tiền nhà': 'Nhà ở', 'Nhà sách Fahasa': 'Học tập', 'Kiosk': 'Khác',
  };
  Object.keys(expected).forEach((merchant, i) => api.post({id: `row-${i}`, amount: 10, currency: 'EUR', merchant}));
  const actual = Object.fromEntries(api.get().transactions.map((row) => [row.merchant, row.category]));
  assert.deepEqual(actual, expected);
});

test('keeps payment methods without a card apart from real cards', () => {
  const api = harness();
  const card = {card_name: 'Trùng', card_type: 'PREPAID', currency: 'EUR'};
  ['cash', 'transfer', 'ewallet', 'bankcard'].forEach((id) => {
    assert.equal(api.post({kind: 'card', record: {...card, card_id: id}}).code, 400);
    assert.equal(api.post({id: `tx-${id}`, amount: 1, currency: 'EUR', card_id: id}).status, 'ok');
  });
  assert.deepEqual(api.get().transactions.map((row) => row.card_id), ['cash', 'transfer', 'ewallet', 'bankcard']);
});

test('hides income from app versions that cannot read it', () => {
  const api = harness();
  assert.equal(api.post({id: 'pay', tx_type: 'INCOME', amount: 100, currency: 'EUR', merchant: 'Grab'}).status, 'ok');
  assert.equal(api.post({id: 'buy', amount: 5, currency: 'EUR', merchant: 'Lidl'}).status, 'ok');
  const row = api.get().transactions.find(({id}) => id === 'pay');
  assert.equal(row.tx_type, 'INCOME');
  assert.equal(row.category, 'Khác');
  assert.deepEqual(api.get('', undefined, undefined).transactions.length, 2);
  assert.deepEqual(api.get('', undefined, '1').transactions.map(({id}) => id), ['buy']);
  assert.deepEqual(api.get('', undefined, '').transactions.map(({id}) => id), ['buy']);
});

test('mirrors topups idempotently and carries deletion through the pull response', () => {
  const api = harness();
  const record = {id: 'topup-1', card_id: 'card-1', tx_type: 'TOPUP', currency: 'EUR', amount: 25};
  assert.equal(api.post(record).status, 'ok');
  assert.equal(api.post(record).status, 'ok');
  const before = api.get();
  assert.equal(before.topups.length, 1);
  assert.equal(api.post({id: 'topup-1', tx_type: 'VOID', deleted: true}).status, 'ok');
  const after = api.get(before.server_time);
  assert.equal(after.topups[0].voided, true);
  assert.equal(after.transactions[0].deleted, true);
});

test('reads dates typed by hand in the time zone of the spreadsheet', () => {
  const api = harness();
  assert.equal(api.post({id: 'row-1', amount: 12, currency: 'EUR', date: '2026-12-24', time: '10:00'}).status, 'ok');
  const row = api.sheets.get('Transactions').data[1];
  row[1] = new Date('2026-12-19T17:00:00Z'); // Midnight on 20 December in Vietnam.
  row[2] = new Date('2026-12-20T01:15:00Z');
  const [entry] = api.get().transactions;
  assert.equal(entry.date, '2026-12-20');
  assert.equal(entry.time, '08:15');
  assert.equal(api.post({id: 'row-1', note: 'vẫn sửa được'}).status, 'ok');
});

test('validates malformed amounts, dates and shares without writing rows', () => {
  const api = harness();
  assert.equal(api.post({amount: '12,2.50'}).code, 400);
  assert.equal(api.post({amount: 12, date: '2026-02-31'}).code, 400);
  assert.equal(api.post({amount: 12, currency: 'ABC'}).code, 400);
  assert.equal(api.post({amount: 12, my_share: 13}).code, 400);
  assert.equal(api.get().transactions.length, 0);
});

test('deletes a card row idempotently', () => {
  const api = harness();
  assert.equal(api.post({
    kind: 'card',
    record: {card_id: 'mistake-1', card_name: 'Temp', card_type: 'PREPAID', currency: 'EUR', initial_balance: 0},
  }).status, 'ok');
  assert.equal(api.get().cards.length, 1);
  assert.equal(api.post({kind: 'delete_card', record: {card_id: 'mistake-1'}}).deleted, true);
  assert.equal(api.post({kind: 'delete_card', record: {card_id: 'mistake-1'}}).deleted, false);
  assert.equal(api.get().cards.length, 0);
});

test('purges voided transactions older than 5 days and reports purged_ids', () => {
  const api = harness();
  assert.equal(api.post({id: 'old-void', amount: 10, currency: 'EUR', tx_type: 'VOID', deleted: true}).status, 'ok');
  assert.equal(api.post({id: 'recent-void', amount: 12, currency: 'EUR', tx_type: 'VOID', deleted: true}).status, 'ok');
  assert.equal(api.post({id: 'active-buy', amount: 20, currency: 'EUR', tx_type: 'EXPENSE'}).status, 'ok');
  const rows = api.sheets.get('Transactions').data;
  rows[1][19] = new Date(Date.now() - 6 * 24 * 60 * 60 * 1000).toISOString();
  rows[2][19] = new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString();
  const pulled = api.get();
  assert.deepEqual(pulled.purged_ids, ['old-void']);
  assert.deepEqual(pulled.transactions.map((r) => r.id), ['recent-void', 'active-buy']);
  assert.equal(api.get(pulled.server_time).purged_ids.length, 0);
});
