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
    const read = (name) => records(book[name], name).filter((record) => {
      const updated = Date.parse(record.updated_at);
      return updated > since || Number.isNaN(updated);
    }).map((record) => {
      delete record.updated_at;
      delete record._sheet_row;
      return record;
    });
    return {transactions: read('Transactions'), cards: read('Cards'), topups: read('CardTopups'), server_time: cursor};
  });
}

function setupLedger() {
  const props = PropertiesService.getScriptProperties();
  const lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    openBook(props);
    SpreadsheetApp.flush();
  } finally {
    lock.releaseLock();
  }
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
  return table.getRange(2, 1, count, columns.length).getValues()
    .map((row, index) => ({row, index}))
    .filter(({row}) => row[0] !== '')
    .map(({row, index}) => ({
      _sheet_row: index + 2,
      ...Object.fromEntries(columns.map((key, position) => [key, decodeCell(row[position], key)])),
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

function decodeCell(value, key) {
  if (value instanceof Date) return value.toISOString();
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
      !['EXPENSE', 'REFUND', 'TOPUP', 'VOID'].includes(type) || amount <= 0) throw new InputError('Invalid transaction');
  const share = raw.my_share === '' || raw.my_share == null ? null : number(raw.my_share, unit);
  if (share !== null && (share < 0 || share > amount)) throw new InputError('Invalid split share');
  const merchant = valueString(raw.merchant, 240).replace(/\s+/g, ' ') || 'Apple Pay';
  return {
    id: raw.id, date: validateDate(raw.date || Utilities.formatDate(now, zone, 'yyyy-MM-dd')), time,
    amount, currency: unit, merchant,
    card_raw: valueString(raw.card_raw, 240), card_id: raw.card_id ? validId(raw.card_id) : '',
    card_name: valueString(raw.card_name, 120) || 'Unknown Card', location: valueString(raw.location, 300),
    category: valueString(raw.category, 120) || categoryFor(merchant), tx_type: type, note: valueString(raw.note, 3500),
    is_split: bool(raw.is_split), split_note: valueString(raw.split_note, 45000), my_share: share,
    deleted: bool(raw.deleted), refund_of: raw.refund_of ? validId(raw.refund_of) : '', sync_status: 'SYNCED',
  };
}

function categoryFor(merchant) {
  const name = merchant.toLowerCase().replace(/đ/g, 'd').normalize('NFD').replace(/\p{M}+/gu, '');
  const groups = [
    ['Ăn uống', /cafe|coffee|restaurant|pizza|tra sua|quan an|trattoria|ristorante/],
    ['Siêu thị', /lidl|aldi|coop|rewe|conad|market|sieu thi|edeka/],
    ['Di chuyển', /uber|grab|bahn|metro|trenitalia|shell|taxi/],
    ['Giải trí', /steam|netflix|cinema|spotify|rap phim/],
    ['Mua sắm', /amazon|shopee|ikea|uniqlo/],
    ['Hóa đơn', /internet|vodafone|electric|tien dien/],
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
  if (id === 'cash') throw new InputError('Invalid card ID');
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
