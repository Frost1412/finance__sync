const SCHEMA = {
  Transactions: [
    'id', 'date', 'time', 'amount', 'currency', 'merchant', 'card_raw', 'card_id', 'card_name',
    'location', 'category', 'tx_type', 'note', 'is_split', 'split_note', 'my_share', 'deleted',
    'refund_of', 'sync_status', 'updated_at', 'charged_amount', 'charged_currency',
  ],
  Cards: ['card_id', 'card_name', 'aliases', 'card_type', 'initial_balance', 'currency', 'color_hex', 'updated_at'],
  CardTopups: ['topup_id', 'card_id', 'date', 'amount', 'currency', 'note', 'adjustment', 'voided', 'updated_at'],
};
const CURRENCIES = new Set((
  'AED AFN ALL AMD ANG AOA ARS AUD AWG AZN BAM BBD BDT BGN BHD BIF BMD BND BOB BOV BRL BSD BTN BWP BYN BZD ' +
  'CAD CDF CHE CHF CHW CLF CLP CNY COP COU CRC CUC CUP CVE CZK DJF DKK DOP DZD EGP ERN ETB EUR FJD FKP GBP ' +
  'GEL GHS GIP GMD GNF GTQ GYD HKD HNL HTG HUF IDR ILS INR IQD IRR ISK JMD JOD JPY KES KGS KHR KMF KPW KRW ' +
  'KWD KYD KZT LAK LBP LKR LRD LSL LYD MAD MDL MGA MKD MMK MNT MOP MRU MUR MVR MWK MXN MXV MYR MZN NAD NGN ' +
  'NIO NOK NPR NZD OMR PAB PEN PGK PHP PKR PLN PYG QAR RON RSD RUB RWF SAR SBD SCR SDG SEK SGD SHP SLE SLL ' +
  'SOS SRD SSP STN SVC SYP SZL THB TJS TMT TND TOP TRY TTD TWD TZS UAH UGX USD USN UYI UYU UYW UZS VED VES ' +
  'VND VUV WST XAF XCD XCG XOF XPF YER ZAR ZMW ZWG ZWL'
).split(' '));

function doPost(event) {
  const props = PropertiesService.getScriptProperties();
  let input;
  try {
    input = JSON.parse(event.postData.contents);
  } catch (_) {
    return unauthorized();
  }
  if (!input || !authorized(input.token, props)) return unauthorized();
  return locked(props, (book, cursor) => {
    // Reads go through here so the token stays in the request body instead of the address.
    if (input.kind === 'pull') return pull(book, props, input, cursor);
    const store = openStore(book, cursor);
    if (input.kind === 'batch') {
      if (!Array.isArray(input.records) || input.records.length > MAX_BATCH) throw new InputError('Invalid batch');
      const results = input.records.map((item) => {
        try {
          return Object.assign({status: 'ok'}, apply(store, props, item && item.kind, item && item.record));
        } catch (error) {
          // One refused record must not hold back the others; a storage error still fails the whole batch.
          if (!(error instanceof InputError)) throw error;
          return {status: 'error', code: 400, message: error.message};
        }
      });
      store.commit();
      return {results};
    }
    const result = apply(store, props, input.kind || 'transaction', input.record || input);
    store.commit();
    return result;
  });
}

const MAX_BATCH = 200;
const CHARGE_INPUTS = ['amount', 'currency', 'card_raw', 'card_id', 'card_name'];

/** Checks one record completely before it changes anything in [store]. */
function apply(store, props, kind, record) {
  if (!record || typeof record !== 'object') throw new InputError('Invalid record');
  switch (kind) {
    case 'transaction': {
      const id = validId(record.id || Utilities.getUuid());
      const previous = store.find('Transactions', id);
      const merged = Object.assign({}, previous && previous.record, record, {id});
      // Older apps do not send what the card was charged, and it no longer fits once these change.
      if (previous && !('charged_amount' in record) &&
          CHARGE_INPUTS.some((key) => key in record && String(record[key]) !== String(previous.record[key]))) {
        merged.charged_amount = '';
        merged.charged_currency = '';
      }
      if (!valueString(merged.category, 120)) merged.category = learnedCategory(store, merged);
      const entry = transaction(merged, props);
      const history = store.find('CardTopups', id);
      store.put('Transactions', entry, previous);
      if ((entry.tx_type === 'TOPUP' && entry.card_id) || history) {
        store.put('CardTopups', {
          topup_id: id, card_id: entry.card_id || history.record.card_id, date: entry.date,
          amount: entry.amount, currency: entry.currency, note: entry.note, adjustment: false,
          voided: entry.deleted || entry.tx_type !== 'TOPUP',
        }, history);
      }
      return {id};
    }
    case 'card': {
      const card = normalizeCard(record);
      store.put('Cards', card, store.find('Cards', card.card_id));
      return {id: card.card_id};
    }
    case 'delete_card': {
      const cardId = validId(record.card_id);
      return {id: cardId, deleted: store.remove('Cards', cardId)};
    }
    case 'topup': {
      const topup = normalizeTopup(record);
      store.put('CardTopups', topup, store.find('CardTopups', topup.topup_id));
      return {id: topup.topup_id};
    }
    default:
      throw new InputError('Unknown kind');
  }
}

/** Reads each table once and writes neighbouring rows together, so a long batch costs a handful of calls. */
function openStore(book, stamp) {
  const loaded = {};
  const load = (name) => {
    if (!loaded[name]) {
      const rows = new Map();
      records(book[name], name).forEach((record) => {
        const id = record[SCHEMA[name][0]];
        if (!rows.has(id)) rows.set(id, {index: record._sheet_row, record});
      });
      loaded[name] = {rows, next: book[name].getLastRow() + 1, changed: new Map()};
    }
    return loaded[name];
  };
  const write = (name) => {
    const changed = loaded[name].changed;
    let run = [];
    [...changed.keys()].sort((a, b) => a - b).forEach((index, at, all) => {
      run.push(changed.get(index));
      if (all[at + 1] === index + 1) return;
      putRows(book[name], name, index - run.length + 1, run, stamp);
      run = [];
    });
    changed.clear();
  };
  return {
    find: (name, id) => load(name).rows.get(id) || null,
    put(name, record, previous) {
      const table = load(name);
      const index = previous ? previous.index : table.next++;
      table.rows.set(record[SCHEMA[name][0]], {index, record});
      table.changed.set(index, record);
    },
    all: (name) => [...load(name).rows.values()].map((row) => row.record),
    remove(name, id) {
      const row = load(name).rows.get(id);
      if (!row) return false;
      // Deleting moves the rows below, so finish the writes first and read the table again after.
      write(name);
      book[name].deleteRow(row.index);
      delete loaded[name];
      return true;
    },
    commit: () => Object.keys(loaded).forEach(write),
  };
}

/** Kept for app versions that still read with GET. */
function doGet(event) {
  const props = PropertiesService.getScriptProperties();
  const params = event.parameter || {};
  if (!authorized(params.token, props)) return unauthorized();
  return locked(props, (book, cursor) => pull(book, props, params, cursor));
}

function pull(book, props, params, cursor) {
  const since = params.since ? Date.parse(params.since) : -Infinity;
  if (Number.isNaN(since)) throw new InputError('Invalid since');
  const purgedIds = purgeOldVoided(book, props, Date.parse(cursor), since);
  // Version 1.1.0 and older stop syncing for good on a type they do not know, so it is never sent to them.
  const knowsIncome = Number(params.v || 1) >= 2;
  const read = (name) => {
    const rows = records(book[name], name).map((record) => ({record, updated: Date.parse(record.updated_at)}));
    // Typed or edited by hand, see onEdit. Stamping them now lets every device fetch them exactly once.
    rows.filter(({updated}) => Number.isNaN(updated)).forEach(({record}) => {
      const cell = book[name].getRange(record._sheet_row, SCHEMA[name].indexOf('updated_at') + 1, 1, 1);
      cell.setNumberFormats([['@']]);
      cell.setValues([[cursor]]);
    });
    return rows.filter(({updated}) => updated > since || Number.isNaN(updated)).map(({record}) => {
      delete record.updated_at;
      delete record._sheet_row;
      return record;
    });
  };
  const transactions = read('Transactions').filter((row) => knowsIncome || row.tx_type !== 'INCOME');
  return {transactions, cards: read('Cards'), topups: read('CardTopups'), purged_ids: purgedIds, server_time: cursor};
}

/**
 * Runs by itself whenever someone edits the spreadsheet by hand. An empty updated_at marks the row as new
 * for the next pull; without it the phones would never hear about the change.
 */
function onEdit(event) {
  const range = event && event.range;
  if (!range) return;
  const sheet = range.getSheet();
  const columns = SCHEMA[sheet.getName()];
  const first = Math.max(range.getRow(), 2);
  const count = range.getLastRow() - first + 1;
  if (!columns || count < 1 || range.getColumn() > columns.length) return;
  sheet.getRange(first, columns.indexOf('updated_at') + 1, count, 1).clearContent();
  const edited = columns.slice(range.getColumn() - 1, range.getLastColumn());
  if (columns.includes('charged_amount') && !edited.includes('charged_amount') && edited.some((key) => CHARGE_INPUTS.includes(key))) {
    sheet.getRange(first, columns.indexOf('charged_amount') + 1, count, 2).clearContent();
  }
}

const VOID_RETENTION_MS = 5 * 24 * 60 * 60 * 1000;
const PURGED_KEEP_MS = 60 * 24 * 60 * 60 * 1000;
const PURGED_LIMIT = 1000;
// A script property holds 9 KB. Even at three bytes per character a part stays below that.
const PURGED_PART = 2500;

function cleanupVoidedRows() {
  const props = PropertiesService.getScriptProperties();
  const lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    const purged = purgeOldVoided(openBook(props), props, Date.now(), -Infinity);
    SpreadsheetApp.flush();
    return purged;
  } finally {
    lock.releaseLock();
  }
}

function readPurged(props, nowMs) {
  const stored = props.getProperties();
  const parts = Object.keys(stored).filter((key) => /^PURGED_IDS(_\d+)?$/.test(key));
  return parts.flatMap((key) => {
    try {
      const items = JSON.parse(stored[key]);
      return Array.isArray(items) ? items : [];
    } catch (_) {
      return [];
    }
  }).filter((item) => item && item.id && nowMs - item.at <= PURGED_KEEP_MS).sort((a, b) => a.at - b.at);
}

function writePurged(props, history) {
  const parts = [[]];
  let size = 0;
  history.forEach((item) => {
    const length = JSON.stringify(item).length + 1;
    if (size + length > PURGED_PART && size > 0) {
      parts.push([]);
      size = 0;
    }
    parts[parts.length - 1].push(item);
    size += length;
  });
  parts.forEach((items, i) => props.setProperty(`PURGED_IDS_${i}`, JSON.stringify(items)));
  Object.keys(props.getProperties()).forEach((key) => {
    const part = /^PURGED_IDS(?:_(\d+))?$/.exec(key);
    if (part && (part[1] === undefined || Number(part[1]) >= parts.length)) props.deleteProperty(key);
  });
}

function purgeOldVoided(book, props, nowMs, sinceMs) {
  let history = readPurged(props, nowMs);
  const expired = (name, gone) => records(book[name], name)
    .filter((row) => gone(row) && nowMs - Date.parse(row.updated_at) >= VOID_RETENTION_MS)
    .sort((a, b) => b._sheet_row - a._sheet_row);
  const txRows = expired('Transactions', (row) => bool(row.deleted) || row.tx_type === 'VOID');
  const topupRows = expired('CardTopups', (row) => bool(row.voided));

  if (txRows.length || topupRows.length) {
    const seen = new Set(history.map((item) => item.id));
    txRows.map((row) => row.id).concat(topupRows.map((row) => row.topup_id)).forEach((id) => {
      if (seen.has(id)) return;
      seen.add(id);
      history.push({id, at: nowMs});
    });
    history = history.slice(-PURGED_LIMIT);
    // Remember first, delete second: a row gone without a note would stay on the phones forever.
    writePurged(props, history);
    txRows.forEach((row) => book.Transactions.deleteRow(row._sheet_row));
    topupRows.forEach((row) => book.CardTopups.deleteRow(row._sheet_row));
  }
  return history.filter((item) => item.at > sinceMs).map((item) => item.id);
}

function setupLedger() {
  const props = PropertiesService.getScriptProperties();
  const lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    const sheets = openBook(props);
    styleLedger(sheets);
    SpreadsheetApp.flush();
  } finally {
    lock.releaseLock();
  }
}

/** Colours of the app's logo on paper. */
const LOOK = {
  font: 'Be Vietnam Pro', canvas: '#F4EFE3', card: '#FFFFFF', stripe: '#FAF7EF', line: '#E8E0CE',
  pine: '#12382F', mint: '#A3DBC2', cream: '#F9F1D9', gold: '#FFD686', ink: '#22302B', muted: '#7C857E',
  leaf: '#2F7D62', leafPale: '#E9F5EE', brick: '#B3402F', brickPale: '#FBECE8',
};
const DASHBOARD = 'Tổng quan';
const DASH_UNITS = ['EUR', 'VND', 'USD'];

/** Width and explanation of every column. The titles themselves are what the script and the app go by. */
const COLUMNS = {
  Transactions: {
    id: [155, 'Mã riêng của giao dịch. Khi tự thêm dòng, hãy gõ một mã chưa dùng; dòng không có mã sẽ bị bỏ qua.'],
    date: [104, 'Ngày, dạng 2026-12-31'], time: [70, 'Giờ, dạng 18:30'], amount: [120, 'Số tiền, luôn là số dương'], currency: [104, 'Loại tiền, ví dụ EUR'],
    merchant: [220, 'Nơi giao dịch'], card_raw: [150, 'Tên thẻ như điện thoại gửi lên'], card_id: [120, 'Mã thẻ'], card_name: [150, 'Tên thẻ'],
    location: [150, 'Địa điểm'], category: [125, 'Danh mục'],
    tx_type: [100, 'EXPENSE: chi · REFUND: hoàn tiền · TOPUP: nạp thẻ · INCOME: tiền vào · VOID: đã hủy'],
    note: [220, 'Ghi chú'], is_split: [84, 'TRUE nếu chia hóa đơn'], split_note: [170, 'Chia với ai'], my_share: [110, 'Phần của mình khi chia'],
    deleted: [88, 'Đặt TRUE để xóa giao dịch này trên mọi máy'], refund_of: [130, 'Mã giao dịch được hoàn tiền'], sync_status: [100, 'Trạng thái đồng bộ'],
    updated_at: [175, 'Script tự ghi, đừng sửa'], charged_amount: [130, 'Số tiền thẻ thật sự bị trừ'], charged_currency: [140, 'Loại tiền của thẻ'],
  },
  Cards: {
    card_id: [140, 'Mã thẻ'], card_name: [180, 'Tên thẻ'], aliases: [240, 'Các tên khác của thẻ'], card_type: [110, 'Loại thẻ'],
    initial_balance: [130, 'Số dư ban đầu'], currency: [90, 'Loại tiền'], color_hex: [100, 'Màu thẻ trong app'], updated_at: [175, 'Script tự ghi, đừng sửa'],
  },
  CardTopups: {
    topup_id: [155, 'Mã lần nạp'], card_id: [140, 'Mã thẻ'], date: [104, 'Ngày, dạng 2026-12-31'], amount: [120, 'Số tiền'], currency: [90, 'Loại tiền'],
    note: [240, 'Ghi chú'], adjustment: [105, 'TRUE nếu là chỉnh số dư'], voided: [84, 'TRUE nếu đã hủy'], updated_at: [175, 'Script tự ghi, đừng sửa'],
  },
};
/** Only the script needs these. They are hidden, not gone: right-click the letters next to them to show them. */
const TECHNICAL = ['card_raw', 'refund_of', 'sync_status', 'updated_at'];
const LEFT = ['merchant', 'card_raw', 'card_name', 'location', 'note', 'split_note', 'aliases', 'id', 'card_id', 'topup_id', 'refund_of'];

/** Amounts as people write them: no decimals for đồng, two for euros. Null for a column that holds no money. */
function moneyFormat(key, record) {
  if (!['amount', 'my_share', 'charged_amount', 'initial_balance'].includes(key)) return null;
  const unit = key === 'charged_amount' ? record.charged_currency : record.currency;
  const digits = /^[A-Z]{3}$/.test(unit || '') ? fractionDigits(unit) : 2;
  return digits ? '#,##0.' + '0'.repeat(digits) : '#,##0';
}

function styleLedger(tables) {
  const sample = tables.Transactions;
  if (!sample || typeof sample.getParent !== 'function') return;
  const book = sample.getParent();
  // Remove default empty Sheet1 if present.
  const blank = book.getSheetByName('Sheet1');
  if (blank && blank.getLastRow() === 0 && book.getSheets().length > 1) book.deleteSheet(blank);

  const tabs = {Transactions: LOOK.leaf, Cards: LOOK.gold, CardTopups: LOOK.mint};
  Object.keys(SCHEMA).forEach((name) => styleTable(tables[name], name, tabs[name]));
  const inactive = {Transactions: '=OR($Q2=TRUE,$L2="VOID")', CardTopups: '=$H2=TRUE'};
  Object.keys(inactive).forEach((name) => {
    const body = [tables[name].getRange(2, 1, tables[name].getMaxRows() - 1, SCHEMA[name].length)];
    const rules = [SpreadsheetApp.newConditionalFormatRule().whenFormulaSatisfied(inactive[name])
      .setBackground(LOOK.brickPale).setFontColor(LOOK.muted).setStrikethrough(true).setRanges(body).build()];
    if (name === 'Transactions') {
      rules.push(SpreadsheetApp.newConditionalFormatRule().whenFormulaSatisfied('=OR($L2="REFUND",$L2="TOPUP",$L2="INCOME")')
        .setBackground(LOOK.leafPale).setFontColor(LOOK.leaf).setRanges(body).build());
    }
    tables[name].setConditionalFormatRules(rules);
  });
  drawDashboard(book);
}

function styleTable(sheet, name, tab) {
  const columns = SCHEMA[name];
  if (sheet.getMaxRows() < 200) sheet.insertRowsAfter(sheet.getMaxRows(), 200 - sheet.getMaxRows());
  const height = sheet.getMaxRows();
  sheet.setTabColor(tab).setFrozenRows(1);
  sheet.setHiddenGridlines(true);
  sheet.setRowHeight(1, 40);
  // Forced, because a note of several lines would otherwise stretch its row.
  sheet.setRowHeightsForced(2, height - 1, 28);

  sheet.getBandings().forEach((banding) => banding.remove());
  const whole = sheet.getRange(1, 1, height, columns.length);
  whole.applyRowBanding(SpreadsheetApp.BandingTheme.LIGHT_GREY, true, false)
    .setHeaderRowColor(LOOK.pine).setFirstRowColor(LOOK.card).setSecondRowColor(LOOK.stripe);
  whole.setBackground(null).setBorder(false, false, false, false, false, false)
    .setFontFamily(LOOK.font).setFontSize(10).setVerticalAlignment('middle');

  sheet.getRange(1, 1, 1, columns.length)
    .setFontColor(LOOK.cream).setFontWeight('bold').setHorizontalAlignment('center').setWrap(true)
    .setNotes([columns.map((key) => COLUMNS[name][key][1])]);
  sheet.getRange(2, 1, height - 1, columns.length).setFontColor(LOOK.ink).setFontWeight('normal')
    .setBorder(null, null, true, null, null, true, LOOK.line, SpreadsheetApp.BorderStyle.SOLID);

  const stored = records(sheet, name);
  const count = sheet.getLastRow() - 1;
  columns.forEach((key, i) => {
    const body = sheet.getRange(2, i + 1, height - 1, 1);
    const money = moneyFormat(key, {}) !== null;
    sheet.setColumnWidth(i + 1, COLUMNS[name][key][0]);
    body.setHorizontalAlignment(money ? 'right' : LEFT.includes(key) ? 'left' : 'center');
    if (money) {
      body.setFontWeight(key === 'amount' ? 'bold' : 'normal');
      if (count > 0) {
        const formats = Array.from({length: count}, () => [moneyFormat(key, {})]);
        stored.forEach((record) => { formats[record._sheet_row - 2] = [moneyFormat(key, record)]; });
        sheet.getRange(2, i + 1, count, 1).setNumberFormats(formats);
      }
    }
    if (TECHNICAL.includes(key)) {
      body.setFontColor(LOOK.muted);
      sheet.hideColumns(i + 1);
    }
  });

  // A filter that somebody has set stays, unless it is from when only the first 200 rows were covered.
  const filter = sheet.getFilter();
  if (filter && filter.getRange().getNumRows() < height) filter.remove();
  if (!sheet.getFilter()) whole.createFilter();
}

/** What was spent or came in, by currency and between two days written as 2026-12-31. Each argument is a piece of a formula. */
function sumFormula(kind, unit, from, to, more) {
  const col = (letter) => `Transactions!$${letter}$2:$${letter}`;
  const day = `TEXT(${col('B')},"yyyy-mm-dd")`;
  return `SUMPRODUCT((${col('L')}="${kind}")*(${col('E')}=${unit})*(${col('Q')}<>TRUE)*(${day}>=${from})*(${day}<=${to})${more || ''},${col('D')})`;
}
const netFormula = (...args) => `(${sumFormula('EXPENSE', ...args)}-${sumFormula('REFUND', ...args)})`;

/**
 * The first tab. Everything is worked out in the hidden columns from O on, as plain numbers; the cards on the left only show it.
 * Options of the small charts are cells as well, because how a list is written inside a formula depends on the country of the sheet.
 */
function drawDashboard(book) {
  const old = book.getSheetByName(DASHBOARD);
  const dash = old || book.insertSheet(DASHBOARD, 0);
  const chosen = old ? old.getRange('L2').getValue() : '';
  const unit = DASH_UNITS.includes(chosen) ? chosen : DASH_UNITS[0];
  const ROWS = 45;
  const COLS = 35;
  if (dash.getMaxRows() < ROWS) dash.insertRowsAfter(dash.getMaxRows(), ROWS - dash.getMaxRows());
  if (dash.getMaxColumns() < COLS) dash.insertColumnsAfter(dash.getMaxColumns(), COLS - dash.getMaxColumns());
  // Whatever an earlier layout left behind: charts float above the cells, and a hidden column would hide a card.
  dash.getCharts().forEach((chart) => dash.removeChart(chart));
  dash.setFrozenRows(0);
  dash.setFrozenColumns(0);
  dash.showRows(1, dash.getMaxRows());
  dash.showColumns(1, dash.getMaxColumns());
  const all = dash.getRange(1, 1, dash.getMaxRows(), dash.getMaxColumns());
  all.breakApart();
  all.clearDataValidations();
  dash.clear();
  dash.setConditionalFormatRules([]);
  if (dash.getMaxRows() > ROWS) dash.deleteRows(ROWS + 1, dash.getMaxRows() - ROWS);
  if (dash.getMaxColumns() > COLS) dash.deleteColumns(COLS + 1, dash.getMaxColumns() - COLS);
  if (old) {
    book.setActiveSheet(dash);
    book.moveActiveSheet(1);
  }
  dash.setTabColor(LOOK.pine).setHiddenGridlines(true);

  dash.getRange(1, 1, ROWS, COLS).setBackground(LOOK.canvas).setFontColor(LOOK.ink).setFontFamily(LOOK.font)
    .setFontSize(10).setVerticalAlignment('middle');
  // Four cards of two columns each, with narrow gaps between them.
  [28, 124, 124, 16, 124, 124, 16, 124, 124, 16, 124, 124, 28, 20].forEach((px, i) => dash.setColumnWidth(i + 1, px));
  dash.setRowHeights(1, ROWS, 28);
  Object.entries({1: 16, 2: 46, 3: 30, 4: 16, 5: 30, 6: 42, 7: 28, 8: 16, 9: 38, 18: 16, 19: 38, 26: 16, 27: 38, 28: 30, 44: 30, 45: 16})
    .forEach(([row, px]) => dash.setRowHeight(Number(row), px));

  const set = (a1, formula) => dash.getRange(a1).setFormula('=' + formula);
  const card = (a1) => dash.getRange(a1).setBackground(LOOK.card)
    .setBorder(true, true, true, true, false, false, LOOK.line, SpreadsheetApp.BorderStyle.SOLID);
  const title = (a1, text) => dash.getRange(a1).merge().setValue(text).setFontSize(12).setFontWeight('bold').setFontColor(LOOK.pine);
  const money = (value, currency) => `FIXED(${value},IF(${currency}="VND",0,2))&" "&${currency}`;

  // ——— Worked out out of sight ———
  const date = (day) => `TEXT(${day},"yyyy-mm-dd")`;
  set('P1', '$L$2');
  set('P3', date('EOMONTH(TODAY(),-1)+1'));
  set('P4', date('EOMONTH(TODAY(),0)'));
  set('P5', date('TODAY()'));
  set('P6', date('EOMONTH(TODAY(),-2)+1'));
  set('P7', date('EDATE(TODAY(),-1)'));
  set('P8', netFormula('$P$1', '$P$3', '$P$4'));
  set('P9', netFormula('$P$1', '$P$6', '$P$7'));
  set('P10', netFormula('$P$1', '$P$5', '$P$5'));
  set('P11', sumFormula('INCOME', '$P$1', '$P$3', '$P$4'));
  set('P12', 'DAY(EOMONTH(TODAY(),0))');
  dash.getRange('O14:P16').setValues([['charttype', 'column'], ['color', LOOK.leaf], ['ymin', 0]]);
  dash.getRange('O18:P19').setValues([['charttype', 'bar'], ['color1', LOOK.leaf]]);
  dash.getRange('O20').setValue('max');
  set('P20', 'MAX(1,$U$1:$U$8)');
  dash.getRange('O22:P23').setValues([['charttype', 'bar'], ['color1', '#D9A441']]);
  dash.getRange('O24').setValue('max');
  set('P24', 'MAX(1,$Z$1:$Z$6)');

  const where = 'Transactions!$E$2:$E=$P$1,Transactions!$Q$2:$Q<>TRUE,Transactions!$L$2:$L="EXPENSE",TEXT(Transactions!$B$2:$B,"yyyy-mm")=LEFT($P$3,7),Transactions!$K$2:$K<>""';
  set('R1', `IFERROR(ARRAY_CONSTRAIN(UNIQUE(FILTER(Transactions!$K$2:$K,${where})),40,1),"")`);
  for (let row = 1; row <= 40; row++) {
    set(`S${row}`, `IF($R${row}="",0,${netFormula('$P$1', '$P$3', '$P$4', `*(Transactions!$K$2:$K=$R${row})`)})`);
  }
  set('T1', 'ARRAY_CONSTRAIN(SORT($R$1:$S$40,2,FALSE),8,2)');
  for (let day = 1; day <= 31; day++) {
    const at = `LEFT($P$3,8)&"${String(day).padStart(2, '0')}"`;
    set(`W${day}`, `MAX(0,${netFormula('$P$1', at, at)})`);
  }
  for (let i = 0; i < 6; i++) {
    const back = 5 - i;
    set(`Y${i + 1}`, `"Tháng "&MONTH(EOMONTH(TODAY(),-${back}))`);
    set(`Z${i + 1}`, netFormula('$P$1', date(`EOMONTH(TODAY(),-${back + 1})+1`), date(`EOMONTH(TODAY(),-${back})`)));
  }
  set('AB1', `IFERROR(QUERY(Transactions!$A$2:$Q,"select B,C,K,F,L,I,E,D where A is not null and Q <> TRUE and L <> 'VOID' order by B desc, C desc limit 15",0),"")`);
  dash.hideColumns(15, COLS - 14);

  // ——— Head ———
  dash.getRange('B2:L3').setBackground(LOOK.pine).setFontColor(LOOK.cream);
  dash.getRange('B2:F2').merge().setValue('   Sổ Ký Sự').setFontSize(20).setFontWeight('bold').setVerticalAlignment('bottom');
  dash.getRange('B3:F3').merge().setFontColor(LOOK.mint).setVerticalAlignment('top');
  set('B3', '"     Tổng quan tháng "&MONTH(TODAY())&"/"&YEAR(TODAY())');
  dash.getRange('H2:K2').merge().setValue('Xem theo loại tiền  ').setHorizontalAlignment('right').setFontColor(LOOK.mint);
  dash.getRange('H3:L3').merge().setHorizontalAlignment('right').setFontSize(9).setFontColor(LOOK.mint).setVerticalAlignment('top');
  set('H3', 'IFERROR("1 EUR ≈ "&FIXED(GOOGLEFINANCE("CURRENCY:EURVND"),0)&" VND   ","")');
  dash.getRange('L2').setValue(unit).setBackground(LOOK.gold).setFontColor(LOOK.pine).setFontSize(13).setFontWeight('bold').setHorizontalAlignment('center')
    .setDataValidation(SpreadsheetApp.newDataValidation().requireValueInList(DASH_UNITS, true).setAllowInvalid(false).build());

  // ——— Four numbers ———
  const cents = '$P$1';
  [
    ['B', 'C', 'Hôm nay đã chi', money('$P$10', cents), '"Trung bình "&' + money('$P$8/DAY(TODAY())', cents) + '&" mỗi ngày"', LOOK.ink],
    ['E', 'F', 'Tháng này đã chi', money('$P$8', cents),
      'IF($P$9<=0,"Chưa có số liệu tháng trước",IF($P$8>=$P$9,"Nhiều hơn ","Ít hơn ")&ROUND(ABS($P$8-$P$9)/$P$9*100)&"% so với cùng kỳ")', LOOK.ink],
    ['H', 'I', 'Tiền vào tháng này', money('$P$11', cents), '"Lương, thưởng và các khoản nhận"', LOOK.leaf],
    ['K', 'L', 'Còn lại trong tháng', money('$P$11-$P$8', cents), '"Tiền vào trừ tiền đã chi"', LOOK.leaf],
  ].forEach(([from, to, name, value, hint, color]) => {
    card(`${from}5:${to}7`);
    dash.getRange(`${from}5:${to}5`).merge().setValue('  ' + name).setFontColor(LOOK.muted).setFontWeight('bold').setVerticalAlignment('bottom');
    dash.getRange(`${from}6:${to}6`).merge().setFontSize(18).setFontWeight('bold').setFontColor(color);
    set(`${from}6`, '" "&' + value);
    dash.getRange(`${from}7:${to}7`).merge().setFontSize(9).setFontColor(LOOK.muted).setVerticalAlignment('top');
    set(`${from}7`, '"  "&' + hint);
  });

  // ——— Days and categories ———
  card('B9:F17');
  title('B9:F9', '  Chi theo ngày');
  dash.getRange('B10:F16').merge();
  set('B10', 'IF(SUM($W$1:$W$31)=0,"Tháng này chưa có khoản chi nào",SPARKLINE($W$1:INDEX($W$1:$W$31,$P$12),$O$14:$P$16))');
  dash.getRange('B10').setHorizontalAlignment('center').setFontColor(LOOK.muted);
  dash.getRange('B17:F17').setFontSize(9).setFontColor(LOOK.muted);
  dash.getRange('B17').setValue('  Ngày 1');
  dash.getRange('F17').setHorizontalAlignment('right');
  set('F17', '"Ngày "&$P$12&"  "');

  card('H9:L17');
  title('H9:L9', '  Tiền đi đâu tháng này');
  for (let i = 1; i <= 8; i++) {
    const row = 9 + i;
    dash.getRange(`K${row}:L${row}`).merge();
    set(`H${row}`, `IF($U${i}>0,"  "&$T${i},"")`);
    set(`I${row}`, `IF($U${i}>0,${money(`$U${i}`, cents)},"")`);
    set(`K${row}`, `IF($U${i}>0,SPARKLINE($U${i},$O$18:$P$20),"")`);
  }
  dash.getRange('I10:I17').setHorizontalAlignment('right').setFontWeight('bold');

  // ——— Months and currencies ———
  card('B19:F25');
  title('B19:F19', '  Sáu tháng gần đây');
  for (let i = 1; i <= 6; i++) {
    const row = 19 + i;
    dash.getRange(`E${row}:F${row}`).merge();
    set(`B${row}`, `"  "&$Y${i}`);
    set(`C${row}`, money(`$Z${i}`, cents));
    set(`E${row}`, `IF($Z${i}>0,SPARKLINE($Z${i},$O$22:$P$24),"")`);
  }
  dash.getRange('C20:C25').setHorizontalAlignment('right').setFontWeight('bold');

  card('H19:L25');
  title('H19:L19', '  Mọi loại tiền trong tháng');
  dash.getRange('H20:L20').setValues([['  Loại tiền', 'Đã chi', '', 'Tiền vào', 'Còn lại  ']]).setFontSize(9).setFontColor(LOOK.muted);
  DASH_UNITS.forEach((name, i) => {
    const row = 21 + i;
    const format = name === 'VND' ? '#,##0' : '#,##0.00';
    dash.getRange(`H${row}`).setValue('  ' + name).setFontWeight('bold');
    set(`I${row}`, netFormula(`"${name}"`, '$P$3', '$P$4'));
    set(`K${row}`, sumFormula('INCOME', `"${name}"`, '$P$3', '$P$4'));
    set(`L${row}`, `K${row}-I${row}`);
    dash.getRange(`I${row}:L${row}`).setNumberFormat(format);
    dash.getRange(`H${row}:L${row}`).setBorder(true, null, null, null, null, null, LOOK.line, SpreadsheetApp.BorderStyle.SOLID);
  });
  dash.getRange('I20:L23').setHorizontalAlignment('right');
  dash.getRange('L21:L23').setFontWeight('bold');

  // ——— Latest entries ———
  card('B27:L43');
  title('B27:L27', '  15 giao dịch gần nhất');
  dash.getRange('B28:L28').setValues([['  Ngày', 'Loại', '', 'Nơi giao dịch', '', '', 'Danh mục', 'Thẻ', '', '', 'Số tiền  ']])
    .setFontSize(9).setFontColor(LOOK.muted).setBorder(null, null, true, null, null, null, LOOK.line, SpreadsheetApp.BorderStyle.SOLID);
  for (let i = 1; i <= 15; i++) {
    const row = 28 + i;
    const shown = (value) => `IF($AB${i}="","",${value})`;
    dash.getRange(`E${row}:G${row}`).merge();
    dash.getRange(`I${row}:K${row}`).merge();
    const on = `TEXT($AB${i},"yyyy-mm-dd")`;
    set(`B${row}`, shown(`"  "&RIGHT(${on},2)&"/"&MID(${on},6,2)&"  "&$AC${i}`));
    set(`C${row}`, shown(`SWITCH($AF${i},"EXPENSE","Chi","REFUND","Hoàn tiền","TOPUP","Nạp thẻ","INCOME","Tiền vào",$AF${i})`));
    set(`E${row}`, shown(`$AE${i}&""`));
    set(`H${row}`, shown(`$AD${i}&""`));
    set(`I${row}`, shown(`$AG${i}&""`));
    set(`L${row}`, shown(`${money(`$AI${i}`, `$AH${i}`)}&"  "`));
    if (i < 15) dash.getRange(`B${row}:L${row}`).setBorder(null, null, true, null, null, null, LOOK.line, SpreadsheetApp.BorderStyle.SOLID);
  }
  dash.getRange('L28:L43').setHorizontalAlignment('right');
  dash.getRange('L29:L43').setFontWeight('bold');
  dash.getRange('B5:L43').setWrapStrategy(SpreadsheetApp.WrapStrategy.CLIP);
  dash.getRange('B44:L44').merge().setValue('  Số liệu tự tính từ tab Transactions. Khoản đã xóa hoặc đã hủy không được tính.').setFontSize(9).setFontColor(LOOK.muted);

  const rule = (formula, color, a1) => SpreadsheetApp.newConditionalFormatRule().whenFormulaSatisfied(formula).setFontColor(color).setRanges([dash.getRange(a1)]).build();
  dash.setConditionalFormatRules([
    rule('=$P$11<$P$8', LOOK.brick, 'K6'),
    rule('=$L21<0', LOOK.brick, 'L21:L23'),
    rule('=AND($AB1<>"",$AF1<>"EXPENSE")', LOOK.leaf, 'C29:C43'),
    rule('=AND($AB1<>"",$AF1<>"EXPENSE")', LOOK.leaf, 'L29:L43'),
  ]);
}

function locked(props, action) {
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(15000);
    const now = Math.max(Date.now(), Number(props.getProperty('LAST_CURSOR_MS') || 0) + 1);
    // Reserve the timestamp even if a later sheet write fails.
    props.setProperty('LAST_CURSOR_MS', String(now));
    const cursor = new Date(now).toISOString();
    const data = action(openBook(props), cursor);
    SpreadsheetApp.flush();
    return response(Object.assign({status: 'ok'}, data));
  } catch (error) {
    return response({
      status: 'error', code: error instanceof InputError ? 400 : 500,
      message: error instanceof InputError ? error.message : 'Storage error',
    });
  } finally {
    if (lock.hasLock()) lock.releaseLock();
  }
}

function openBook(props) {
  const id = props.getProperty('SPREADSHEET_ID');
  if (!id) throw new Error('Missing SPREADSHEET_ID');
  const book = SpreadsheetApp.openById(id);
  return Object.fromEntries(Object.keys(SCHEMA).map((name) => {
    const table = book.getSheetByName(name) || book.insertSheet(name);
    const columns = SCHEMA[name];
    if (table.getLastRow() === 0) {
      table.getRange(1, 1, 1, columns.length).setValues([columns]);
      table.setFrozenRows(1);
    }
    const wide = table.getMaxColumns();
    if (wide < columns.length) table.insertColumnsAfter(wide, columns.length - wide);
    const header = table.getRange(1, 1, 1, columns.length).getValues()[0];
    if (header.join('|') !== columns.join('|')) {
      // A sheet from before the last columns were added gets their names; anything else was rearranged by hand.
      const known = header.filter((title) => title !== '').length;
      const extendable = known > columns.indexOf('updated_at') &&
        header.every((title, i) => title === (i < known ? columns[i] : ''));
      if (!extendable) throw new Error('Unexpected columns');
      table.getRange(1, 1, 1, columns.length).setValues([columns]);
    }
    return [name, table];
  }));
}

function records(table, name) {
  const count = table.getLastRow() - 1;
  if (count < 1) return [];
  const columns = SCHEMA[name];
  // Dates typed by hand arrive as Date objects in the time zone of the spreadsheet, not of the script.
  const zone = table.getParent().getSpreadsheetTimeZone();
  return table.getRange(2, 1, count, columns.length).getValues()
    .map((row, index) => ({row, index}))
    .filter(({row}) => row[0] !== '')
    .map(({row, index}) => ({
      _sheet_row: index + 2,
      ...Object.fromEntries(columns.map((key, position) => [key, decodeCell(row[position], key, zone)])),
    }));
}

function putRows(table, name, first, list, stamp) {
  const columns = SCHEMA[name];
  const last = first + list.length - 1;
  const height = table.getMaxRows();
  if (last > height) table.insertRowsAfter(height, last - height);
  const range = table.getRange(first, 1, list.length, columns.length);
  const rows = list.map((record) => columns.map((key) => key === 'updated_at' ? stamp : record[key]));
  range.setNumberFormats(rows.map((values, i) => values.map((value, j) => typeof value === 'string' ? '@' : moneyFormat(columns[j], list[i]) || 'General')));
  range.setValues(rows.map((values) => values.map((value) => {
    if (value === null || value === undefined) return '';
    return typeof value === 'string' && /^[=+\-@']/.test(value) ? "'" + value : value;
  })));
}

function decodeCell(value, key, zone) {
  if (Object.prototype.toString.call(value) === '[object Date]') {
    if (key === 'date') return Utilities.formatDate(value, zone, 'yyyy-MM-dd');
    if (key === 'time') return Utilities.formatDate(value, zone, 'HH:mm');
    return value.toISOString();
  }
  if (key === 'aliases') return value || '[]';
  return value;
}

class InputError extends Error {}

function valueString(value, maxLength) {
  return value === undefined || value === null ? '' : String(value).trim().slice(0, maxLength);
}

function validId(value) {
  const id = valueString(value, 96);
  if (!/^[\w-]{1,96}$/.test(id)) throw new InputError('Invalid record ID');
  return id;
}

function validateDate(value) {
  const date = valueString(value, 11);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || Number.isNaN(Date.parse(date)) ||
      new Date(date).toISOString().slice(0, 10) !== date) throw new InputError('Invalid date');
  return date;
}

function transaction(raw, props) {
  const zone = props.getProperty('TIME_ZONE') || 'Europe/Berlin';
  const now = new Date();
  const unit = currency(raw.currency || guessCurrency(raw.amount) || props.getProperty('DEFAULT_CURRENCY') || 'EUR');
  const amount = number(raw.amount, unit);
  const type = valueString(raw.tx_type || 'EXPENSE', 12).toUpperCase();
  const time = valueString(raw.time || Utilities.formatDate(now, zone, 'HH:mm'), 8);
  if (!/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(time) ||
      !['EXPENSE', 'INCOME', 'REFUND', 'TOPUP', 'VOID'].includes(type) || amount <= 0) throw new InputError('Invalid transaction');
  const share = raw.my_share === '' || raw.my_share == null ? null : number(raw.my_share, unit);
  if (share !== null && (share < 0 || share > amount)) throw new InputError('Invalid split share');
  // What the card was charged in its own currency, fixed when the entry was booked.
  const charged = [raw.charged_amount, raw.charged_currency].every((value) => value !== '' && value != null);
  const chargedUnit = charged ? currency(raw.charged_currency) : '';
  const merchant = valueString(raw.merchant, 240).replace(/\s+/g, ' ') || 'Apple Pay';
  return {
    id: raw.id, date: validateDate(raw.date || Utilities.formatDate(now, zone, 'yyyy-MM-dd')), time,
    amount, currency: unit, merchant,
    card_raw: valueString(raw.card_raw, 240), card_id: raw.card_id ? validId(raw.card_id) : '',
    card_name: valueString(raw.card_name, 120) || 'Unknown Card', location: valueString(raw.location, 300),
    category: valueString(raw.category, 120) || (type === 'INCOME' ? 'Khác' : categoryFor(merchant)), tx_type: type, note: valueString(raw.note, 3500),
    is_split: bool(raw.is_split), split_note: valueString(raw.split_note, 45000), my_share: share,
    deleted: bool(raw.deleted), refund_of: raw.refund_of ? validId(raw.refund_of) : '', sync_status: 'SYNCED',
    charged_amount: charged ? number(raw.charged_amount, chargedUnit) : null, charged_currency: chargedUnit,
  };
}

function searchText(text) {
  return String(text).toLowerCase().replace(/đ/g, 'd').normalize('NFD').replace(/\p{M}+/gu, '');
}

/** Branch numbers and punctuation are not identity; the same rule as merchantKey in the app. */
function merchantKey(merchant) {
  return searchText(merchant).replace(/[^\p{L}]+/gu, ' ').trim();
}

/**
 * What this merchant was filed under last time, so a purchase from the iPhone lands in the user's own categories too.
 * Empty when it is new, and then categoryFor() guesses by keyword.
 */
function learnedCategory(store, raw) {
  const key = merchantKey(valueString(raw.merchant, 240));
  if (!key || valueString(raw.tx_type || 'EXPENSE', 12).toUpperCase() !== 'EXPENSE') return '';
  const moment = (row) => `${row.date} ${row.time}`;
  return store.all('Transactions')
    .filter((row) => row.id !== raw.id && row.tx_type === 'EXPENSE' && !bool(row.deleted) &&
      row.category && row.category !== 'Khác' && merchantKey(row.merchant) === key)
    .reduce((latest, row) => (!latest || moment(row) >= moment(latest) ? row : latest), null)?.category || '';
}

function categoryFor(merchant) {
  const name = searchText(merchant);
  const groups = [
    ['Ăn uống', /cafe|coffee|restaurant|pizza|tra sua|quan an|trattoria|ristorante|highlands|phuc long|nha hang/],
    ['Siêu thị', /lidl|aldi|coop|rewe|conad|market|sieu thi|edeka|winmart|bach hoa/],
    ['Di chuyển', /uber|grab|bahn|metro|trenitalia|shell|taxi/],
    ['Giải trí', /steam|netflix|cinema|spotify|rap phim/],
    ['Mua sắm', /amazon|shopee|ikea|uniqlo/],
    ['Hóa đơn', /internet|vodafone|electric|tien dien|tien nuoc/],
    ['Sức khỏe', /apotheke|pharmac|farmacia|nha thuoc|benh vien|phong kham|fitness/],
    ['Nhà ở', /miete|tien nha|tien phong/],
    ['Học tập', /udemy|coursera|nha sach|hoc phi/],
  ];
  const match = groups.find(([, words]) => words.test(name));
  return match ? match[0] : 'Khác';
}

function normalizeCard(raw) {
  const name = valueString(raw.card_name, 60);
  const unit = currency(raw.currency);
  let aliases = raw.aliases || [];
  if (typeof aliases === 'string') {
    try { aliases = JSON.parse(aliases); } catch (_) { throw new InputError('Invalid aliases'); }
  }
  if (!name || !Array.isArray(aliases) || !['PREPAID', 'POSTPAID'].includes(raw.card_type)) {
    throw new InputError('Invalid card');
  }
  const id = validId(raw.card_id);
  if (['cash', 'transfer', 'ewallet', 'bankcard'].includes(id)) throw new InputError('Invalid card ID');
  return {
    card_id: id, card_name: name,
    aliases: JSON.stringify(aliases.map((value) => valueString(value, 240)).filter(Boolean)),
    card_type: raw.card_type, initial_balance: number(raw.initial_balance || 0, unit), currency: unit,
    color_hex: /^#[0-9A-Fa-f]{6}$/.test(raw.color_hex) ? raw.color_hex : '#79B9A6',
  };
}

function normalizeTopup(raw) {
  const unit = currency(raw.currency);
  const amount = number(raw.amount, unit);
  const adjustment = bool(raw.adjustment);
  if (!adjustment && amount <= 0) throw new InputError('Invalid top-up');
  return {
    topup_id: validId(raw.topup_id), card_id: validId(raw.card_id), date: validateDate(raw.date), amount,
    currency: unit, note: valueString(raw.note, 3500), adjustment, voided: bool(raw.voided),
  };
}

function guessCurrency(raw) {
  const text = String(raw);
  const code = (text.match(/(?:^|[^A-Z])([A-Z]{3})(?![A-Z])/i) || [])[1];
  return (code && CURRENCIES.has(code.toUpperCase()) ? code : null) ||
    ({'€': 'EUR', '₫': 'VND', '$': 'USD', '£': 'GBP'})[(text.match(/[€₫$£]/) || [])[0]];
}

function currency(raw) {
  const code = valueString(raw, 4).toUpperCase();
  if (!CURRENCIES.has(code)) throw new InputError('Invalid currency');
  return code;
}

function fractionDigits(unit) {
  // ISO currencies with a nonstandard number of minor digits.
  if (['BIF','CLP','DJF','GNF','ISK','JPY','KMF','KRW','PYG','RWF','UGX','UYI','VND','VUV','XAF','XOF','XPF'].includes(unit)) return 0;
  if (['BHD','IQD','JOD','KWD','LYD','OMR','TND'].includes(unit)) return 3;
  if (['CLF','UYW'].includes(unit)) return 4;
  return 2;
}

function number(raw, unit) {
  const digits = fractionDigits(unit);
  let parsed = raw;
  if (typeof raw === 'string') {
    const text = raw.replace(new RegExp(unit, 'ig'), '').replace(/[€₫$£¥\s]/g, '').replace('−', '-');
    const unsigned = text.replace(/^[+-]/, '');
    if (!/^\d+([.,]\d+)*$/.test(unsigned)) throw new InputError('Invalid amount');
    const last = Math.max(unsigned.lastIndexOf('.'), unsigned.lastIndexOf(','));
    const places = unsigned.length - last - 1;
    const explicit = last >= 0 && places > 0 && places <= digits;
    const whole = explicit ? unsigned.slice(0, last) : unsigned;
    const groups = whole.split(/[.,]/);
    if (groups.length > 1 && (groups[0].length > 3 || groups.slice(1).some((part) => part.length !== 3) ||
        (whole.includes('.') && whole.includes(',')) || (explicit && whole.includes(unsigned[last])))) {
      throw new InputError('Invalid amount grouping');
    }
    parsed = Number((text.startsWith('-') ? '-' : '') + groups.join('') + (explicit ? '.' + unsigned.slice(last + 1) : ''));
  }
  const scaled = parsed * 10 ** digits;
  const tolerance = Number.EPSILON * Math.max(1, Math.abs(scaled));
  if (typeof parsed !== 'number' || !Number.isFinite(scaled) || Math.abs(scaled) > 999999999999999 ||
      Math.abs(scaled - Math.round(scaled)) > tolerance) throw new InputError('Invalid amount precision');
  return parsed;
}

function bool(value) {
  return value === true || value === 'true';
}

function authorized(token, props) {
  const expected = props.getProperty('API_TOKEN');
  if (!expected || typeof token !== 'string' || token.length !== expected.length) return false;
  let differences = 0;
  for (let i = 0; i < expected.length; i++) differences |= token.charCodeAt(i) ^ expected.charCodeAt(i);
  return differences === 0;
}

function unauthorized() {
  return response({status: 'error', code: 401, message: 'Unauthorized'});
}

function response(data) {
  return ContentService.createTextOutput(JSON.stringify(data)).setMimeType(ContentService.MimeType.JSON);
}
