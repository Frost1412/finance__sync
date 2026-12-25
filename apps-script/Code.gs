const SCHEMA = {
  Transactions: [
    'id', 'date', 'time', 'amount', 'currency', 'merchant', 'card_raw', 'card_id', 'card_name',
    'location', 'category', 'tx_type', 'note', 'is_split', 'split_note', 'my_share', 'deleted',
    'refund_of', 'sync_status', 'updated_at',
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
  return locked(props, (book) => {
    const record = input.record || input;
    switch (input.kind || 'transaction') {
      case 'transaction': {
        const table = book.Transactions;
        const id = validId(record.id || Utilities.getUuid());
        const previous = findRow(table, 'Transactions', id);
        const entry = transaction(Object.assign({}, previous && previous.record, record, {id}), props);
        const topups = book.CardTopups;
        const history = findRow(topups, 'CardTopups', id);
        putRow(table, 'Transactions', entry, previous);
        if ((entry.tx_type === 'TOPUP' && entry.card_id) || history) {
          const topup = {
            topup_id: id, card_id: entry.card_id || history.record.card_id, date: entry.date,
            amount: entry.amount, currency: entry.currency, note: entry.note, adjustment: false,
            voided: entry.deleted || entry.tx_type !== 'TOPUP',
          };
          putRow(topups, 'CardTopups', topup, history);
        }
        return {id};
      }
      case 'card': {
        const card = normalizeCard(record);
        const previous = findRow(book.Cards, 'Cards', card.card_id);
        putRow(book.Cards, 'Cards', card, previous);
        return {id: card.card_id};
      }
      case 'delete_card': {
        const cardId = validId(record.card_id);
        const previous = findRow(book.Cards, 'Cards', cardId);
        if (previous) book.Cards.deleteRow(previous.index);
        return {id: cardId, deleted: Boolean(previous)};
      }
      case 'topup': {
        const topup = normalizeTopup(record);
        const previous = findRow(book.CardTopups, 'CardTopups', topup.topup_id);
        putRow(book.CardTopups, 'CardTopups', topup, previous);
        return {id: topup.topup_id};
      }
      default:
        throw new InputError('Unknown kind');
    }
  });
}

function doGet(event) {
  const props = PropertiesService.getScriptProperties();
  const params = event.parameter || {};
  if (!authorized(params.token, props)) return unauthorized();
  return locked(props, (book, cursor) => {
    const since = params.since ? Date.parse(params.since) : -Infinity;
    if (Number.isNaN(since)) throw new InputError('Invalid since');
    const nowMs = Date.parse(cursor);
    const purgedIds = purgeOldVoided(book, props, nowMs, since);
    // Version 1.1.0 and older stop syncing for good on a type they do not know, so it is never sent to them.
    const knowsIncome = Number(params.v || 1) >= 2;
    const read = (name) => records(book[name], name).filter((record) => {
      const updated = Date.parse(record.updated_at);
      return updated > since || Number.isNaN(updated);
    }).map((record) => {
      delete record.updated_at;
      delete record._sheet_row;
      return record;
    });
    const transactions = read('Transactions').filter((row) => knowsIncome || row.tx_type !== 'INCOME');
    return {transactions, cards: read('Cards'), topups: read('CardTopups'), purged_ids: purgedIds, server_time: cursor};
  });
}

const VOID_RETENTION_MS = 5 * 24 * 60 * 60 * 1000;
const PURGED_KEEP_MS = 60 * 24 * 60 * 60 * 1000;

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

function purgeOldVoided(book, props, nowMs, sinceMs) {
  let history = [];
  try {
    const parsed = JSON.parse(props.getProperty('PURGED_IDS') || '[]');
    if (Array.isArray(parsed)) history = parsed.filter((item) => item && item.id && nowMs - item.at <= PURGED_KEEP_MS);
  } catch (_) {
    history = [];
  }
  const seen = new Set(history.map((item) => item.id));
  const recordPurged = (id) => {
    if (id && !seen.has(id)) {
      seen.add(id);
      history.push({id, at: nowMs});
    }
  };
  let changed = false;

  const txRows = records(book.Transactions, 'Transactions')
    .filter((row) => (bool(row.deleted) || row.tx_type === 'VOID') && nowMs - Date.parse(row.updated_at) >= VOID_RETENTION_MS)
    .sort((a, b) => b._sheet_row - a._sheet_row);
  txRows.forEach((row) => {
    book.Transactions.deleteRow(row._sheet_row);
    recordPurged(row.id);
    changed = true;
  });

  const topupRows = records(book.CardTopups, 'CardTopups')
    .filter((row) => bool(row.voided) && nowMs - Date.parse(row.updated_at) >= VOID_RETENTION_MS)
    .sort((a, b) => b._sheet_row - a._sheet_row);
  topupRows.forEach((row) => {
    book.CardTopups.deleteRow(row._sheet_row);
    recordPurged(row.topup_id);
    changed = true;
  });

  if (history.length > 500) history = history.slice(history.length - 500);
  if (changed) props.setProperty('PURGED_IDS', JSON.stringify(history));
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

function styleLedger(tables) {
  const sample = tables.Transactions;
  if (!sample || typeof sample.getParent !== 'function') return;
  const book = sample.getParent();
  const theme = {
    ink: '#172022',
    inkDeep: '#0E1314',
    panelAlt: '#1D282B',
    gold: '#E5C37E',
    jade: '#7ECAB2',
    jadeBg: '#18332B',
    jadeText: '#9CE3CC',
    carmine: '#BA3C38',
    roseBg: '#3A1E1E',
    roseText: '#F09A97',
    paper: '#F3E9D2',
    border: '#323E40',
    muted: '#9CA39B',
  };

  // Remove default empty Sheet1 if present.
  const defaultSheet = book.getSheetByName('Sheet1');
  if (defaultSheet && defaultSheet.getLastRow() === 0 && book.getSheets().length > 1) {
    book.deleteSheet(defaultSheet);
  }

  const widths = {
    Transactions: [155, 102, 68, 105, 80, 215, 150, 120, 130, 160, 115, 92, 220, 72, 180, 100, 74, 120, 96, 175],
    Cards: [140, 160, 230, 105, 125, 85, 95, 175],
    CardTopups: [145, 135, 105, 115, 85, 240, 95, 76, 175],
  };
  const tabColors = {Transactions: theme.jade, Cards: theme.gold, CardTopups: theme.carmine};

  Object.keys(SCHEMA).forEach((name) => {
    const sheet = tables[name];
    const cols = SCHEMA[name].length;
    const maxRows = Math.max(sheet.getMaxRows(), 200);
    if (sheet.getMaxRows() < 200) sheet.insertRowsAfter(sheet.getMaxRows(), 200 - sheet.getMaxRows());
    sheet.setTabColor(tabColors[name] || theme.gold);
    sheet.setFrozenRows(1);
    sheet.setRowHeight(1, 38);
    if (maxRows > 1) sheet.setRowHeights(2, Math.min(maxRows - 1, 199), 26);

    // Header styling
    sheet.getRange(1, 1, 1, cols)
      .setBackground(theme.inkDeep)
      .setFontColor(theme.gold)
      .setFontWeight('bold')
      .setFontSize(10)
      .setVerticalAlignment('middle')
      .setHorizontalAlignment('center')
      .setWrap(true)
      .setBorder(true, true, true, true, true, false, theme.gold, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);

    // Dark obsidian body styling
    const body = sheet.getRange(2, 1, Math.min(maxRows - 1, 199), cols);
    body.setFontColor(theme.paper)
      .setVerticalAlignment('middle')
      .setFontSize(10)
      .setBorder(false, true, true, true, true, true, theme.border, SpreadsheetApp.BorderStyle.SOLID);

    // Column widths
    widths[name].forEach((px, i) => sheet.setColumnWidth(i + 1, px));

    // Alternating dark obsidian row banding
    sheet.getBandings().forEach((b) => b.remove());
    sheet.getRange(1, 1, Math.min(maxRows, 200), cols)
      .applyRowBanding(SpreadsheetApp.BandingTheme.LIGHT_GREY, true, false)
      .setHeaderRowColor(theme.inkDeep)
      .setFirstRowColor(theme.ink)
      .setSecondRowColor(theme.panelAlt);

    // Auto-filter on row 1
    if (!sheet.getFilter()) sheet.getRange(1, 1, Math.min(maxRows, 200), cols).createFilter();
  });

  // Alignment & number polish on Transactions
  const tx = tables.Transactions;
  const txRows = Math.min(Math.max(tx.getMaxRows(), 200) - 1, 199);
  tx.getRange(2, 2, txRows, 2).setHorizontalAlignment('center');
  tx.getRange(2, 4, txRows, 1).setHorizontalAlignment('right').setNumberFormat('#,##0.##');
  tx.getRange(2, 5, txRows, 1).setHorizontalAlignment('center');
  tx.getRange(2, 12, txRows, 1).setHorizontalAlignment('center');
  tx.getRange(2, 14, txRows, 1).setHorizontalAlignment('center');
  tx.getRange(2, 16, txRows, 1).setHorizontalAlignment('right').setNumberFormat('#,##0.##');
  tx.getRange(2, 17, txRows, 1).setHorizontalAlignment('center');
  tx.getRange(2, 19, txRows, 1).setHorizontalAlignment('center');

  // Conditional formatting on Transactions
  const fullTxRange = tx.getRange(2, 1, txRows, SCHEMA.Transactions.length);
  tx.setConditionalFormatRules([
    SpreadsheetApp.newConditionalFormatRule()
      .whenFormulaSatisfied('=OR($Q2=TRUE,$L2="VOID")')
      .setBackground(theme.roseBg)
      .setFontColor(theme.muted)
      .setStrikethrough(true)
      .setRanges([fullTxRange])
      .build(),
    SpreadsheetApp.newConditionalFormatRule()
      .whenFormulaSatisfied('=OR($L2="REFUND",$L2="TOPUP",$L2="INCOME")')
      .setBackground(theme.jadeBg)
      .setFontColor(theme.jadeText)
      .setRanges([fullTxRange])
      .build(),
  ]);

  // Build / refresh the dark Metaphor dashboard tab "Tổng quan"
  const dashName = 'Tổng quan';
  const oldDash = book.getSheetByName(dashName);
  const dash = oldDash || book.insertSheet(dashName, 0);
  dash.clear();
  dash.clearFormats();
  dash.setTabColor(theme.inkDeep);
  dash.setHiddenGridlines(true);
  if (oldDash) {
    book.setActiveSheet(dash);
    book.moveActiveSheet(1);
  }

  // Dark canvas backdrop
  dash.getRange(1, 1, 35, 10).setBackground(theme.inkDeep).setFontColor(theme.paper);

  const dashWidths = [24, 118, 120, 125, 125, 125, 125, 125, 155, 24];
  dashWidths.forEach((px, i) => dash.setColumnWidth(i + 1, px));
  dash.setRowHeight(1, 18);
  dash.setRowHeight(2, 46);
  dash.setRowHeight(3, 24);
  dash.setRowHeight(4, 18);

  // Title banner
  dash.getRange('B2:I2').merge()
    .setValue('◆  SỔ KÝ SỰ · TỔNG QUAN TÀI CHÍNH')
    .setBackground(theme.ink)
    .setFontColor(theme.gold)
    .setFontWeight('bold')
    .setFontSize(17)
    .setVerticalAlignment('middle')
    .setHorizontalAlignment('left')
    .setBorder(true, true, false, true, false, false, theme.gold, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);
  dash.getRange('B3:I3').merge()
    .setValue('Tự động tổng hợp từ Transactions · tính cả Tiền vào (INCOME) · bỏ qua deleted=TRUE hoặc VOID')
    .setBackground(theme.inkDeep)
    .setFontColor(theme.jade)
    .setFontSize(9.5)
    .setVerticalAlignment('middle')
    .setBorder(false, true, true, true, false, false, theme.gold, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);

  // Section 1: Summary by currency (including INCOME & cashflow)
  dash.setRowHeight(5, 30);
  dash.getRange('B5:I5').merge()
    .setValue('◆  TỔNG HỢP THEO TIỀN TỆ')
    .setBackground(theme.ink)
    .setFontColor(theme.gold)
    .setFontWeight('bold')
    .setFontSize(11)
    .setVerticalAlignment('middle')
    .setBorder(false, false, true, false, false, false, theme.gold, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);

  dash.setRowHeight(6, 32);
  dash.getRange('B6:I6')
    .setValues([['Tiền tệ', 'Chi hôm nay', 'Chi tháng này', 'Hoàn tiền', 'Chi ròng', 'Thu nhập tháng', 'Dòng tiền ròng', 'Số giao dịch']])
    .setBackground(theme.panelAlt)
    .setFontColor(theme.gold)
    .setFontWeight('bold')
    .setHorizontalAlignment('center')
    .setVerticalAlignment('middle');

  ['EUR', 'VND', 'USD'].forEach((unit, idx) => {
    const r = 7 + idx;
    dash.setRowHeight(r, 30);
    const fmt = unit === 'VND' ? '#,##0' : '#,##0.00';
    const monthRange = `B >= '"&TEXT(EOMONTH(TODAY(),-1)+1,"yyyy-mm-dd")&"' and B <= '"&TEXT(EOMONTH(TODAY(),0),"yyyy-mm-dd")&"'`;
    const todayMatch = `B = '"&TEXT(TODAY(),"yyyy-mm-dd")&"'`;
    const sumQuery = (kind, cond) =>
      `=IFERROR(INDEX(QUERY(Transactions!A2:Q,"select sum(D) where A is not null and Q <> TRUE and L = '${kind}' and E = '${unit}' and ${cond} label sum(D) ''",0),1,1),0)`;
    const countQuery = (kind, cond) =>
      `=IFERROR(INDEX(QUERY(Transactions!A2:Q,"select count(A) where A is not null and Q <> TRUE and L = '${kind}' and E = '${unit}' and ${cond} label count(A) ''",0),1,1),0)`;
    dash.getRange(r, 2).setValue(unit).setHorizontalAlignment('center').setFontWeight('bold').setFontColor(theme.gold);
    dash.getRange(r, 3).setFormula(sumQuery('EXPENSE', todayMatch)).setNumberFormat(fmt);
    dash.getRange(r, 4).setFormula(sumQuery('EXPENSE', monthRange)).setNumberFormat(fmt);
    dash.getRange(r, 5).setFormula(sumQuery('REFUND', monthRange)).setNumberFormat(fmt);
    dash.getRange(r, 6).setFormula(`=D${r}-E${r}`).setNumberFormat(fmt).setFontWeight('bold');
    dash.getRange(r, 7).setFormula(sumQuery('INCOME', monthRange)).setNumberFormat(fmt).setFontColor(theme.jadeText);
    dash.getRange(r, 8).setFormula(`=G${r}-F${r}`).setNumberFormat(fmt).setFontWeight('bold');
    dash.getRange(r, 9).setFormula(countQuery('EXPENSE', monthRange)).setHorizontalAlignment('center').setNumberFormat('#,##0');
    dash.getRange(r, 2, 1, 8)
      .setBackground(idx % 2 === 0 ? theme.ink : theme.panelAlt)
      .setVerticalAlignment('middle')
      .setBorder(false, true, true, true, true, false, theme.border, SpreadsheetApp.BorderStyle.SOLID);
  });

  // Section 2: Recent transactions table (includes tx_type)
  dash.setRowHeight(10, 18);
  dash.setRowHeight(11, 30);
  dash.getRange('B11:I11').merge()
    .setValue('◆  15 GIAO DỊCH GẦN NHẤT')
    .setBackground(theme.ink)
    .setFontColor(theme.gold)
    .setFontWeight('bold')
    .setFontSize(11)
    .setVerticalAlignment('middle')
    .setBorder(false, false, true, false, false, false, theme.gold, SpreadsheetApp.BorderStyle.SOLID_MEDIUM);

  dash.setRowHeight(12, 32);
  dash.getRange('B12:I12')
    .setValues([['Ngày', 'Giờ', 'Loại', 'Số tiền', 'Tiền tệ', 'Nơi giao dịch', 'Danh mục', 'Thẻ']])
    .setBackground(theme.panelAlt)
    .setFontColor(theme.gold)
    .setFontWeight('bold')
    .setHorizontalAlignment('center')
    .setVerticalAlignment('middle');

  dash.getRange('B13').setFormula(
    '=IFERROR(QUERY(Transactions!A2:Q,"select B,C,L,D,E,F,K,I where A is not null and Q <> TRUE and L <> \'VOID\' order by B desc, C desc limit 15",0),"Chưa có giao dịch nào")'
  );
  dash.getRange('B13:I27')
    .setBackground(theme.ink)
    .setFontColor(theme.paper)
    .setVerticalAlignment('middle')
    .setBorder(false, true, true, true, true, true, theme.border, SpreadsheetApp.BorderStyle.SOLID);
  dash.setRowHeights(13, 15, 26);
  dash.getRange('B13:D27').setHorizontalAlignment('center');
  dash.getRange('E13:E27').setHorizontalAlignment('right').setNumberFormat('#,##0.##');
  dash.getRange('F13:F27').setHorizontalAlignment('center');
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
    if (table.getRange(1, 1, 1, columns.length).getValues()[0].join('|') !== columns.join('|')) {
      throw new Error('Unexpected columns');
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

function findRow(table, name, id) {
  const record = records(table, name).find((row) => row[SCHEMA[name][0]] === id);
  return record ? {index: record._sheet_row, record} : null;
}

function putRow(table, name, record, previous) {
  const columns = SCHEMA[name];
  const index = previous ? previous.index : table.getLastRow() + 1;
  const stamp = new Date(Number(PropertiesService.getScriptProperties().getProperty('LAST_CURSOR_MS'))).toISOString();
  const range = table.getRange(index, 1, 1, columns.length);
  const values = columns.map((key) => key === 'updated_at' ? stamp : record[key]);
  range.setNumberFormats([values.map((value) => typeof value === 'string' ? '@' : 'General')]);
  range.setValues([values.map((value) => {
    if (value === null || value === undefined) return '';
    return typeof value === 'string' && /^[=+\-@']/.test(value) ? "'" + value : value;
  })]);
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
  const merchant = valueString(raw.merchant, 240).replace(/\s+/g, ' ') || 'Apple Pay';
  return {
    id: raw.id, date: validateDate(raw.date || Utilities.formatDate(now, zone, 'yyyy-MM-dd')), time,
    amount, currency: unit, merchant,
    card_raw: valueString(raw.card_raw, 240), card_id: raw.card_id ? validId(raw.card_id) : '',
    card_name: valueString(raw.card_name, 120) || 'Unknown Card', location: valueString(raw.location, 300),
    category: valueString(raw.category, 120) || (type === 'INCOME' ? 'Khác' : categoryFor(merchant)), tx_type: type, note: valueString(raw.note, 3500),
    is_split: bool(raw.is_split), split_note: valueString(raw.split_note, 45000), my_share: share,
    deleted: bool(raw.deleted), refund_of: raw.refund_of ? validId(raw.refund_of) : '', sync_status: 'SYNCED',
  };
}

function categoryFor(merchant) {
  const name = merchant.toLowerCase().replace(/đ/g, 'd').normalize('NFD').replace(/\p{M}+/gu, '');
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
