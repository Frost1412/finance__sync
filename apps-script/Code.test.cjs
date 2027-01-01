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
  const writes = [];
  function makeSheet(name) {
    const data = [];
    const formats = [];
    let width = 26;
    let height = 1000;
    return {
      getMaxColumns: () => width,
      insertColumnsAfter(_, count) { width += count; },
      getMaxRows: () => height,
      insertRowsAfter(_, count) { height += count; },
      resize(columns, rows) { width = columns; height = rows; },
      getName: () => name,
      getLastRow: () => data.length,
      setFrozenRows() {},
      deleteRow: (row) => data.splice(row - 1, 1),
      getParent: () => ({getSpreadsheetTimeZone: () => 'Asia/Ho_Chi_Minh'}),
      data,
      formats,
      getRange(row, column, rows, columns) {
        assert.ok(row + rows - 1 <= height && column + columns - 1 <= width, 'range outside the grid');
        const cells = (change) => {
          for (let i = 0; i < rows; i++) {
            const line = data[row - 1 + i] = data[row - 1 + i] || [];
            for (let j = 0; j < columns; j++) line[column - 1 + j] = change(i, j);
          }
        };
        return {
          setNumberFormats(next) {
            assert.equal(next.length, rows);
            next.forEach((line, i) => { formats[row - 1 + i] = line; });
          },
          setValues(values) {
            writes.push(name);
            assert.equal(values.length, rows);
            cells((i, j) => {
              assert.equal(values[i].length, columns);
              const cell = values[i][j];
              return typeof cell === 'string' && cell.startsWith("'") ? cell.slice(1) : cell;
            });
          },
          clearContent: () => cells(() => ''),
          getValues: () => data.slice(row - 1, row - 1 + rows)
            .map((value) => Array.from({length: columns}, (_, j) => value[column - 1 + j] ?? '')),
        };
      },
    };
  }
  const source = fs.readFileSync(require.resolve('./Code.gs'), 'utf-8');
  const context = vm.createContext({
    PropertiesService: {
      getScriptProperties: () => ({
        getProperty: (key) => properties.get(key),
        getProperties: () => Object.fromEntries(properties),
        deleteProperty: (key) => properties.delete(key),
        setProperty: (key, value) => {
          assert.ok(Buffer.byteLength(value) <= 9216, 'Apps Script allows 9 KB per property');
          properties.set(key, value);
        },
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
          const sheet = makeSheet(name);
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
    sheets, writes, properties, inside: (code) => vm.runInContext(code, context),
    pull: (since = '') => JSON.parse(context.doPost({postData: {contents: JSON.stringify({token, kind: 'pull', since, v: 2})}})),
    /** What Sheets does when a person changes one cell. */
    edit(table, row, key, value) {
      const sheet = sheets.get(table);
      const column = sheet.data[0].indexOf(key) + 1;
      sheet.data[row - 1][column - 1] = value;
      context.onEdit({range: {
        getSheet: () => sheet, getRow: () => row, getLastRow: () => row, getColumn: () => column, getLastColumn: () => column,
      }});
    },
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

test('files a known merchant where the user last put it, own categories included', () => {
  const api = harness();
  const buy = (id, merchant, extra) => api.post({id, amount: 10, currency: 'EUR', date: '2026-12-20', time: '10:00', merchant, ...extra});
  buy('old', 'REWE City 0412', {category: 'Ăn uống', date: '2026-12-01'});
  buy('new', 'Rewe City 77', {category: 'Thú cưng'});
  buy('unsure', 'REWE City', {category: 'Khác', date: '2026-12-21'});
  buy('gone', 'REWE City', {category: 'Quà', date: '2026-12-22', deleted: true});
  buy('wallet', 'rewe city 9');
  buy('income', 'REWE City', {tx_type: 'INCOME'});
  buy('first', 'Lidl');
  buy('chosen', 'REWE City', {category: 'Mua sắm'});
  const category = Object.fromEntries(api.get().transactions.map((row) => [row.id, row.category]));
  assert.equal(category.wallet, 'Thú cưng');
  assert.equal(category.income, 'Khác');
  assert.equal(category.first, 'Siêu thị');
  assert.equal(category.chosen, 'Mua sắm');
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

test('reads through POST exactly like GET', () => {
  const api = harness();
  api.post({id: 'a', amount: 10, currency: 'EUR', merchant: 'Lidl'});
  const pulled = api.pull();
  assert.deepEqual(pulled.transactions, api.get().transactions);
  assert.equal(api.pull(pulled.server_time).transactions.length, 0);
  assert.equal(api.post({kind: 'pull'}, 'wrong').code, 401);
});

test('sends a row edited by hand to every device once', () => {
  const api = harness();
  api.post({id: 'a', amount: 10, currency: 'EUR', merchant: 'Lidl'});
  api.post({id: 'b', amount: 20, currency: 'EUR', merchant: 'Aldi'});
  const {server_time: phone} = api.pull();
  api.edit('Transactions', 2, 'amount', 99);
  const delta = api.pull(phone);
  assert.deepEqual(delta.transactions.map((row) => [row.id, row.amount]), [['a', 99]]);
  assert.equal(api.pull(delta.server_time).transactions.length, 0);
  assert.equal(api.pull(phone).transactions.length, 1, 'a second device still gets it');
  api.edit('Transactions', 1, 'amount', 'amount');
  assert.equal(api.pull(delta.server_time).transactions.length, 0, 'the header is not a row');
});

test('gives a row deleted by hand the full five days', () => {
  const api = harness();
  api.post({id: 'a', amount: 10, currency: 'EUR'});
  api.sheets.get('Transactions').data[1][19] = new Date(Date.now() - 30 * 864e5).toISOString();
  api.edit('Transactions', 2, 'deleted', true);
  const pulled = api.pull();
  assert.deepEqual(pulled.purged_ids, []);
  assert.equal(pulled.transactions[0].deleted, true);
});

test('stores a batch in a few writes and reports each refused record', () => {
  const api = harness();
  const buy = (id, amount) => ({kind: 'transaction', record: {id, amount, currency: 'EUR', merchant: 'Lidl'}});
  api.pull();
  api.writes.length = 0;
  const {status, results} = api.post({kind: 'batch', records: [
    {kind: 'card', record: {card_id: 'c', card_name: 'Visa', card_type: 'PREPAID', currency: 'EUR', initial_balance: 0}},
    ...Array.from({length: 40}, (_, i) => buy(`t${i}`, i + 1)),
    buy('bad', -1), {kind: 'nonsense', record: {}}, null, buy('t0', 77),
    {kind: 'delete_card', record: {card_id: 'c'}},
  ]});
  assert.equal(status, 'ok');
  assert.equal(results.length, 46);
  assert.deepEqual(results.map((r, i) => r.code ? i : -1).filter((i) => i >= 0), [41, 42, 43]);
  assert.equal(api.writes.length, 2);
  const pulled = api.pull();
  assert.equal(pulled.transactions.length, 40);
  assert.equal(pulled.transactions[0].amount, 77);
  assert.equal(pulled.cards.length, 0);
  assert.equal(api.post({kind: 'batch', records: 'x'}).code, 400);
});

test('remembers hundreds of purged rows within the property limit', () => {
  const api = harness();
  const ids = Array.from({length: 200}, () => require('node:crypto').randomUUID());
  api.properties.set('PURGED_IDS', JSON.stringify([{id: 'from-1.4.0', at: Date.now() - 1000}]));
  api.post({kind: 'batch', records: ids.map((id) => ({kind: 'transaction', record: {id, amount: 1, currency: 'EUR', tx_type: 'VOID', deleted: true}}))});
  api.sheets.get('Transactions').data.slice(1).forEach((row) => { row[19] = new Date(Date.now() - 6 * 864e5).toISOString(); });
  const pulled = api.pull();
  assert.equal(pulled.status, 'ok');
  assert.deepEqual([...pulled.purged_ids].sort(), [...ids, 'from-1.4.0'].sort());
  assert.equal(api.sheets.get('Transactions').data.length, 1);
  assert.equal(api.properties.has('PURGED_IDS'), false);
  assert.equal(api.pull().purged_ids.length, 201);
  assert.equal(api.pull(pulled.server_time).purged_ids.length, 0);
});

test('keeps what a card was charged until the purchase itself changes', () => {
  const api = harness();
  const buy = {id: 'a', amount: 50, currency: 'EUR', card_id: 'vnd', charged_amount: 1389450, charged_currency: 'VND'};
  const charge = () => { const [row] = api.pull().transactions; return [row.charged_amount, row.charged_currency]; };
  api.post(buy);
  assert.deepEqual(charge(), [1389450, 'VND']);
  api.post({id: 'a', amount: 50, note: 'app cũ'});
  assert.deepEqual(charge(), [1389450, 'VND']);
  api.edit('Transactions', 2, 'note', 'sửa tay');
  assert.deepEqual(charge(), [1389450, 'VND']);
  api.edit('Transactions', 2, 'amount', 60);
  assert.deepEqual(charge(), ['', '']);
  api.post(buy);
  api.post({id: 'a', amount: 70});
  assert.deepEqual(charge(), ['', '']);
  assert.equal(api.post({...buy, charged_currency: 'XXX'}).code, 400);
});

test('extends a sheet from an older version and grows past its last row', () => {
  const api = harness();
  api.post({id: 'a', amount: 10, currency: 'EUR'});
  const sheet = api.sheets.get('Transactions');
  sheet.data.forEach((row) => row.splice(20));
  sheet.resize(20, 2);
  assert.equal(api.post({id: 'b', amount: 11, currency: 'EUR', charged_amount: 300000, charged_currency: 'VND'}).status, 'ok');
  assert.deepEqual(sheet.data[0].slice(19), ['updated_at', 'charged_amount', 'charged_currency']);
  assert.deepEqual(api.pull().transactions.map((row) => row.charged_amount), ['', 300000]);
  sheet.data[0][3] = 'tiền';
  assert.equal(api.pull().code, 500, 'rearranged columns are still refused');
});

test('writes amounts with as many decimals as their currency has', () => {
  const api = harness();
  const format = (key) => {
    const sheet = api.sheets.get('Transactions');
    return sheet.formats.slice(1).map((line) => line[sheet.data[0].indexOf(key)]);
  };
  api.post({id: 'one', amount: 95000, currency: 'VND', merchant: 'Phở'});
  api.post({id: 'two', amount: 12.5, currency: 'EUR', merchant: 'Conad', charged_amount: 330000, charged_currency: 'VND'});
  assert.deepEqual(format('amount'), ['#,##0', '#,##0.00']);
  assert.equal(format('charged_amount')[1], '#,##0');
  assert.deepEqual(format('merchant'), ['@', '@']);
});

test('the layout of the spreadsheet knows every column, and hides none that a person has to fill in', () => {
  const api = harness();
  const {schema, columns, hidden} = JSON.parse(api.inside(
    'JSON.stringify({schema: SCHEMA, columns: Object.fromEntries(Object.keys(COLUMNS).map((name) => [name, Object.keys(COLUMNS[name])])), hidden: TECHNICAL})'));
  assert.deepEqual(columns, schema);
  ['id', 'topup_id', 'card_id', 'amount', 'currency', 'date', 'deleted'].forEach((key) => assert.ok(!hidden.includes(key), key));
});
