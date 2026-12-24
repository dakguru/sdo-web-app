/* build-locality-data.js
 * ---------------------------------------------------------------------------
 * Builds Leave Orders/locality-data.json — the bundled master dataset of the
 * public Karur Postal PIN Code & Locality Directory (/locality).
 *
 * Sources (all in this folder unless noted):
 *   OM  ../Office Master.xls                      Karur Division office master (facility IDs, PIN, account office…)
 *   SD  Supabase app_datasets OFFICES snapshot    Karur Sub Division office master (2026, newer — passed as argv[2])
 *   CL  Copy of karur_classifed_list (1).xls      Classified list of POs (2020) — gives each office's sub division
 *   VS  village sorting List Karur Sub Division DO.docx   BO-wise fixed / unfixed villages (Karur Sub Division)
 *   AV  Sorting list of AVK sub dvn.xlsx          Village → BO / SO / PIN (Aravakurichi Sub Division, 03.12.2026)
 *   MN  MNR-SO Delivery area.docx                 SO-wise delivery areas (Manaparai Sub Division)
 *   DA  Delivery_Areas_Karur_SubDivision_16-12-2026.xlsx  HO/SO beat-wise delivery areas (Karur Sub Division)
 *
 * Nothing is invented: every locality → office link comes from one of the
 * lists above and keeps its source + row. Names that could not be tied to a
 * real office are NOT published; they are listed in meta.issues for review.
 *
 * Run (needs `npm i xlsx mammoth` somewhere on NODE_PATH):
 *   node "PINCODE Area/build-locality-data.js" <offices-snapshot.json>
 * ------------------------------------------------------------------------- */
'use strict';
const fs = require('fs');
const path = require('path');
const XLSX = require('xlsx');
const mammoth = require('mammoth');

const DIR = __dirname;
const ROOT = path.join(DIR, '..');
const OUT = path.join(ROOT, 'Leave Orders', 'locality-data.json');

// ---------- text helpers ----------
const clean = v => (v == null ? '' : String(v)).replace(/ /g, ' ').replace(/\s+/g, ' ').trim();
const ACRONYMS = new Set(['TNPL','KMC','LIC','PWD','EB','TNEB','GH','NH','VAO','BPCL','KCP','MGR','VOC','SKS','NKN','AKC','LRG','LGB','PKG','KG','MP','NK','AD','SP','RTO','CBCID','SBCID','TNHB','APR','AVP','VMG','VKG','KGB','OKR','VGB','SNM','MLA','AWPS','NCPM','NSK','BC','PWD','KK','CAK','AK','TVS','RS','LB','IDC','NDC','ESI','BSNL','SBI','IOB','TV','CSI','RC','PHC','GHSS','HSS','OMYA','KVSS','KVB','SS','CF','SF']);
function nice(s) {
  s = clean(s).replace(/\s*,\s*$/, '');
  if (!s) return '';
  return s.split(' ').map(w => {
    const bare = w.replace(/[^A-Za-z]/g, '').toUpperCase();
    if (ACRONYMS.has(bare)) return w.toUpperCase();
    if (/^[A-Z]\.[A-Z]?\.?$/i.test(w) || /^[A-Z](\.[A-Z])+\.?$/i.test(w)) return w.toUpperCase();
    // dotted initials glued to a word: "S.Vellalapatti" / "K.Pitchampatti"
    return w.replace(/([A-Za-z]+)/g, (m, p, off) => {
      const before = w.slice(0, off);
      if (/[0-9]$/.test(before)) return m.toLowerCase();            // 1st, 2nd
      return m.charAt(0).toUpperCase() + m.slice(1).toLowerCase();
    });
  }).join(' ');
}
// exact search key: letters+digits only
const key = s => clean(s).toLowerCase().replace(/\(lb\)/g, '').replace(/[^a-z0-9]+/g, '');
// sound-alike key used only to tie office names across sources
function phon(s) {
  let k = key(s).replace(/[0-9]/g, '');
  k = k.replace(/zh/g, 'l').replace(/th/g, 't').replace(/dh/g, 'd').replace(/sh/g, 's').replace(/ch/g, 'c')
       .replace(/w/g, 'v').replace(/y/g, 'i').replace(/ee/g, 'i').replace(/oo/g, 'u').replace(/aa/g, 'a')
       .replace(/ph/g, 'p').replace(/kh/g, 'k').replace(/gh/g, 'g').replace(/bh/g, 'b')
       .replace(/(.)\1+/g, '$1').replace(/ai/g, 'a').replace(/ei/g, 'e');
  return k;
}
const stripType = s => clean(s).replace(/\s*\([^)]*\)\s*/g, ' ').trim().replace(/\b(b\.?\s?o|s\.?\s?o|h\.?\s?o|t\.?s\.?o|tbo|spo|hpo|bpo|ido|idc|ndc)\.?$/i, '').replace(/\bbo$/i, '').trim();

// ---------- issue log (reconciliation report) ----------
const issues = [];
const issue = (cat, src, row, text) => issues.push({ c: cat, s: src, r: row, t: text });

// ======================================================================
// 1. OFFICES
// ======================================================================
const offices = [];          // final office records
const byId = new Map();
function addOffice(o) { offices.push(o); byId.set(o.id, o); return o; }

// --- Classified list: sub division per office name ---
const subdivOf = new Map();   // phon(name) -> sub division
{
  const wb = XLSX.readFile(path.join(DIR, 'Copy of karur_classifed_list (1).xls'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets.Sheet1, { header: 1, defval: '' });
  for (const r of rows.slice(3)) {
    const nm = clean(r[1]).replace(/^\d+\.\s*/, '').replace(/\bBO\b/i, '').trim();
    const sd = clean(r[6]);
    if (nm && /^(Karur|Aravakurichi|Kulittalai|Manaparai)$/i.test(sd)) subdivOf.set(phon(stripType(nm)), nice(sd));
  }
}

// --- Office Master (division-wide) ---
{
  const wb = XLSX.readFile(path.join(ROOT, 'Office Master.xls'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets[wb.SheetNames[0]], { header: 1, defval: '' });
  rows.slice(1).forEach((r, i) => {
    const id = clean(r[1]); if (!id) return;
    const rawType = clean(r[3]).toUpperCase();
    if (!['HO', 'PO', 'BO'].includes(rawType)) return;      // BPC / LPC / WCTC / Division / SDO are not post offices
    const type = rawType === 'HO' ? 'HO' : rawType === 'BO' ? 'BO' : 'SO';
    const phone = clean(r[13]).replace(/\D/g, '');
    addOffice({
      id, name: nice(clean(r[2]).replace('Kagtithapuram', 'Kagithapuram')),
      type, pin: clean(r[12]).replace(/\D/g, ''),
      acct: clean(r[4]).replace('Kagtithapuram', 'Kagithapuram'), ho: clean(r[7]),
      district: nice(r[11]), taluk: nice(r[19]),
      dely: /^n/i.test(clean(r[14])) ? 'ND' : 'D',
      addr: clean(r[9]),
      lat: +r[15] || null, lng: +r[16] || null,
      // only office landlines (STD numbers) are published, never personal mobiles
      phone: type !== 'BO' && /^4\d{9}$/.test(phone) ? '0' + phone.slice(0, 4) + ' ' + phone.slice(4) : '',
      status: 'Active', src: 'OM', row: i + 2,
    });
  });
}
// tidy names: "Karur H.O", "Vangal S.O", "Athur B.O"
for (const o of offices) o.name = o.name.replace(/\b([HSB])\.o\b/gi, (m, l) => l.toUpperCase() + '.O');

// --- Karur Sub Division 2026 snapshot overlays (newer than Office Master) ---
const snapPath = process.argv[2];
if (snapPath && fs.existsSync(snapPath)) {
  const raw = JSON.parse(fs.readFileSync(snapPath, 'utf8'));
  const list = JSON.parse(raw[0].payload);
  for (const s of list) {
    const t = s.officeType;
    if (!['BPO', 'SPO', 'SO', 'HPO'].includes(t)) continue;      // admin units are not post offices
    const sName = clean(s.officeName).replace('Kagtithapuram', 'Kagithapuram');
    const k = phon(stripType(sName));
    const type = t === 'HPO' ? 'HO' : t === 'BPO' ? 'BO' : 'SO';
    const cand = offices.filter(x => phon(stripType(x.name)) === k && (x.type === type || (type === 'SO' && x.type === 'BO')));
    let o = cand.find(x => x.pin === s.pincode && !/\(/.test(x.name)) || cand.find(x => x.pin === s.pincode) || cand.find(x => !/\(/.test(x.name)) || cand[0];
    if (!o) {
      o = addOffice({ id: 'SD' + s.officeId, name: sName, type, pin: s.pincode, acct: clean(s.soName || s.hoName).replace('Kagtithapuram', 'Kagithapuram'),
        ho: s.hoName, district: nice(s.city || 'Karur'), taluk: nice(s.taluk), dely: 'D', addr: clean(s.address1), lat: +s.latitude || null, lng: +s.longitude || null,
        phone: '', status: 'Active', src: 'SD', row: 0 });
      issue('OFFICE_ADDED', 'SD', s.officeId, `${sName} is in the 2026 Karur Sub Division office master but not in the Division Office Master — added.`);
    }
    if (o.type !== type) {
      issue('OFFICE_UPGRADED', 'SD', s.officeId, `${o.name} is a ${o.type} in the Division Office Master but a ${type} in the 2026 Karur Sub Division office master — 2026 status used.`);
      o.prevName = o.name; o.type = type; o.name = sName.replace(/\bS\.O\b/, 'S.O');
      if (type === 'SO') o.acct = s.hoName;
    }
    if (s.pincode && o.pin !== s.pincode) { issue('PIN_DIFF', 'SD', s.officeId, `${o.name}: PIN ${o.pin} (Office Master) vs ${s.pincode} (2026) — 2026 used.`); o.pin = s.pincode; }
    const acct = clean(type === 'BO' ? s.soName : s.hoName).replace('Kagtithapuram', 'Kagithapuram');
    if (type !== 'HO' && acct && phon(stripType(acct)) !== phon(stripType(o.acct))) {
      issue('ACCOUNT_OFFICE_DIFF', 'SD', s.officeId, `${o.name}: account office ${o.acct} (Office Master) vs ${acct} (2026) — 2026 used.`);
      o.acct = acct;
    }
    o.sd = 'Karur';
  }
}

// --- PIN corrections (confirmed by the Karur SDO) — win over both office masters ---
const PIN_FIX = [
  { name: 'Manmangalam S.O', pin: '639009' },   // 24-12-2026: the masters still carry Vengamedu's 639006
];
for (const f of PIN_FIX) {
  const o = offices.find(x => x.name === f.name);
  if (!o) { issue('PIN_FIX', 'SDO', '', `${f.name} has a confirmed PIN ${f.pin} but was not found in the office masters.`); continue; }
  if (o.pin !== f.pin) issue('PIN_FIX', 'SDO', o.id, `${o.name}: PIN ${o.pin} in the office masters corrected to ${f.pin} (confirmed by the Karur SDO).`);
  o.pin = f.pin;
}

// --- Closed offices (confirmed by the Karur SDO, 16-12-2026) ---
// They leave the directory; the place name stays as a locality of the office that now delivers it.
const CLOSED = [
  { name: 'Ramakrishnapuram S.O',        to: 'Karur H.O' },
  { name: 'Kulittalai Periyapalam B.O',  to: 'Kulittalai H.O' },
  { name: 'Manathattai B.O',             to: 'Kulittalai H.O' },
];
const closedAreas = [];
for (const c of CLOSED) {
  const i = offices.findIndex(o => o.name === c.name);
  if (i < 0) { issue('OFFICE_CLOSED', 'SDO', '', `${c.name} is listed as closed but was not found in the office masters.`); continue; }
  const [o] = offices.splice(i, 1); byId.delete(o.id);
  closedAreas.push({ name: stripType(o.name), office: o, to: c.to });
  issue('OFFICE_CLOSED', 'SDO', o.id, `${o.name} (PIN ${o.pin}) is closed — removed from the directory; ${stripType(o.name)} is now delivered by ${c.to}.`);
}

// resolve parent ids + sub division
const officeIndex = new Map();   // phon -> [office]
for (const o of offices) {
  const k = phon(stripType(o.name));
  if (!officeIndex.has(k)) officeIndex.set(k, []);
  officeIndex.get(k).push(o);
}
function findOffice(name, opts = {}) {
  const k = phon(stripType(name));
  let c = (officeIndex.get(k) || []).slice();
  if (opts.type) { const t = c.filter(o => o.type === opts.type || (opts.type === 'SO' && o.type === 'HO')); if (t.length) c = t; }
  if (opts.parent && c.length > 1) { const p = c.filter(o => o.parent === opts.parent); if (p.length) c = p; }
  if (opts.pin && c.length > 1) { const p = c.filter(o => o.pin === opts.pin); if (p.length) c = p; }
  return c.length === 1 ? c[0] : c.length ? c[0] : null;
}
for (const o of offices) {
  if (o.type === 'HO') { o.parent = null; continue; }
  const p = findOffice(o.acct, { type: o.type === 'BO' ? 'SO' : 'HO' });
  o.parent = p ? p.id : null;
  if (!p) issue('PARENT_MISSING', o.src, o.row, `${o.name}: account office "${o.acct}" not found.`);
}
for (const o of offices) {
  if (o.sd) continue;
  const so = o.type === 'BO' && o.parent ? byId.get(o.parent) : o;
  o.sd = subdivOf.get(phon(stripType(so.name))) || subdivOf.get(phon(stripType(o.name))) || '';
  if (!o.sd && o.type === 'HO') o.sd = /kulit/i.test(o.name) ? 'Kulittalai' : 'Karur';
  if (!o.sd) issue('SUBDIV_MISSING', o.src, o.row, `${o.name}: sub division not found in the classified list.`);
}

// office-name aliases seen in the sorting lists
const OFFICE_ALIASES = {
  'pugalur sf': 'Pugalur Sugar Factory', 'puliyur cf': 'Puliyur Cement Factory', 'k paramathi': 'Paramathi (Karur)',
  'andankovil': 'Andankoil', 'thonthonimalai': 'Thanthonimalai', 'thirumanilaiyur': 'Tirumanilaiyur', 'sanapiratti': 'Senapiratti',
  'pujaithottakurichi': 'Punjaithottakurichi', 'vishwanathapuri': 'Viswanathapuri', 'kuppichipalayam': 'Kuppachipalayam',
  'pallamaruthapatti': 'Pallamarudapatti', 'panchamadevi': 'Panjamadevi', 'pavithiram': 'Pavithram', 'punnam chantaram': 'Punnamchatram',
  'velampudni': 'Velampundi', 'moolapati': 'Moolapatti', 'kagtithapuram': 'Kagithapuram', 'kanakkuvelampati': 'Kanakkuvelampatti',
  'z alamarathupati': 'Alamarathupatti', 'santhapadi': 'Sandapadi', 'verisinamopatti': 'Verisinampatti', 'selllivalasu': 'Sellivalasu',
  'kuriikaranvalasu': 'Kurikkaranvalasu', 'periyamathiyagudalur': 'Periamathiagudalur', 'thokkupatti pudur': 'Thokkupattipudur',
  'chinnakariyampati': 'Chinnakkariyampatti', 'punjaikalakkurichi': 'Punjaikalakurichi', 'a meenakchivalasu': 'A.Meenakshivalasu',
  'malaikoil': 'Malaikovil', 'velambadi': 'Velampadi', 'elangakurichi': 'Elangakurichi', 'east thavittupalayam': 'East Thavittupalayam',
  'nanjai pugalur': 'Nanjaipugalur', 'puthampur': 'Puthambur', 'periyamanjuveli': 'Perityamanjuveli', 'punjai pugalur': 'Punjaipugalur', 'manmangalam': 'Manmangalam',
};
function resolveOffice(raw, opts, src, row) {
  let n = stripType(clean(raw).replace(/\(.*?\)/g, '').replace(/\bSO\b|\bBO\b|\bBo\b/g, '')).replace(/\s+/g, ' ').trim();
  const ak = n.toLowerCase().replace(/[^a-z ]/g, ' ').replace(/\s+/g, ' ').trim();
  if (OFFICE_ALIASES[ak]) n = OFFICE_ALIASES[ak];
  const o = findOffice(n, opts);
  if (!o) issue('OFFICE_UNRESOLVED', src, row, `Office "${clean(raw)}" could not be matched to the office master — its localities were not published.`);
  return o;
}

// ======================================================================
// 2. LOCALITIES
// ======================================================================
const locs = new Map();       // key -> {n, a:Set, m:[]}
let mapCount = 0;
function addLocality(rawName, office, m) {
  let name = clean(rawName).replace(/^\d+\s*[.)]\s*/, '').replace(/^\.+/, '').trim();
  const lb = /\(\s*lb\s*\)/i.test(name);
  name = name.replace(/\(\s*lb\s*\)/ig, '').replace(/\s+/g, ' ').trim().replace(/[.,;:-]+$/, '').trim();
  if (/^cusba$/i.test(name) || !name) name = stripType(office.name);       // "Cusba" = the office's own village
  if (!/[a-z]/i.test(name)) return;
  const display = nice(name);
  const k = key(display);
  if (!k) return;
  let L = locs.get(k);
  if (!L) { L = { n: display, a: new Set(), m: [] }; locs.set(k, L); }
  const dup = L.m.find(x => x.o === office.id && x.k === m.k && (x.b || '') === (m.b || ''));
  if (dup) { if (!dup.s.includes(m.s)) dup.s += ',' + m.s; return; }
  const rec = { o: office.id, k: m.k, s: m.s, r: m.r };
  if (m.b) rec.b = m.b;
  if (lb) rec.lb = 1;
  if (m.note) rec.x = m.note;
  if (m.srcPin && m.srcPin !== office.pin) {
    rec.sp = m.srcPin;
    issue('PIN_MISMATCH', m.s, m.r, `"${display}" — source PIN ${m.srcPin} differs from ${office.name} PIN ${office.pin}.`);
  }
  L.m.push(rec); mapCount++;
}

// every post office's own name is a locality it serves (its "cusba")
for (const o of offices) addLocality(stripType(o.name), o, { k: 'office', s: 'OM', r: o.row });
for (const c of closedAreas) {
  const to = offices.find(o => o.name === c.to);
  addLocality(c.name, to, { k: 'closed', s: 'OM', r: c.office.row, note: `Formerly served by ${c.office.name} (closed)` });
}

// ---------- VS: Karur Sub Division village sorting list ----------
async function parseVS() {
  const { value: html } = await mammoth.convertToHtml({ path: path.join(DIR, 'village sorting List Karur Sub Division DO.docx') });
  const tokens = html.split(/(<table>[\s\S]*?<\/table>)/);
  let cur = null, n = 0;
  for (const t of tokens) {
    if (!t.startsWith('<table>')) {
      const paras = t.split('</p>').map(p => p.replace(/<br \/>/g, '\n').replace(/<[^>]+>/g, ''));
      for (const p of paras) {
        if (!/VILLAGE SORTING LIST/i.test(p)) continue;
        const lines = p.split('\n').map(clean).filter(Boolean);
        const boLine = lines.find(l => /\bBO\b|BO$/i.test(l) && !/VILLAGE/i.test(l)) || lines[1] || '';
        const awLine = lines.find(l => /A\\W|A\/W/i.test(l)) || '';
        const beat = (boLine.match(/BEAT\s*(\d+)/i) || [])[1];
        const boName = boLine.replace(/BEAT\s*\d+/i, '').replace(/BO\s*$/i, '').replace(/BO$/i, '').trim();
        const pin = (awLine.replace(/\s/g, '').match(/(\d{6})/) || [])[1];
        const soName = awLine.replace(/A[\\/]W/i, '').replace(/\d[\d\s]*$/, '').trim();
        n++;
        const so = resolveOffice(soName, { type: 'SO', pin }, 'VS', `List ${n}`);
        const bo = resolveOffice(boName, { type: 'BO', parent: so && so.id, pin }, 'VS', `List ${n}`);
        cur = bo ? { bo, beat: beat ? 'BO Beat ' + beat : '', pin, list: n } : null;
      }
      continue;
    }
    if (!cur) continue;
    const rows = t.split('</tr>');
    rows.forEach((tr, ri) => {
      const cells = tr.split('</td>').map(c => clean(c.replace(/<[^>]+>/g, ' ')));
      if (cells.length < 4 || /FIXED VILLAGE/i.test(cells.join(' '))) return;
      if (cells[1]) addLocality(cells[1], cur.bo, { k: 'fixed', b: cur.beat, s: 'VS', r: `List ${cur.list} row ${ri}`, srcPin: cur.pin });
      if (cells[3]) addLocality(cells[3], cur.bo, { k: 'unfixed', b: cur.beat, s: 'VS', r: `List ${cur.list} row ${ri}`, srcPin: cur.pin });
    });
  }
}

// ---------- AV: Aravakurichi Sub Division sorting list ----------
function parseAV() {
  const wb = XLSX.readFile(path.join(DIR, 'Sorting list of AVK sub dvn.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets.Sheet1, { header: 1, defval: '' });
  let cur = null, lastSO = null;
  rows.forEach((r, i) => {
    if (i < 4) return;
    const village = clean(r[1]), boCell = clean(r[2]), soCell = clean(r[3]), pinCell = clean(r[4]).replace(/\D/g, '');
    const startsGroup = clean(r[0]) !== '';
    if (startsGroup && boCell) {
      const pin = /^\d{6}$/.test(pinCell) ? pinCell : (/^\d{6}$/.test(soCell) ? soCell : '');
      if (pinCell && !/^\d{6}$/.test(pinCell)) issue('PIN_INVALID', 'AV', i + 1, `PIN "${clean(r[4])}" for ${boCell} is not a valid 6-digit PIN Code — office master PIN used.`);
      const isSO = /\bSO\b/i.test(boCell);
      let off;
      if (isSO) { off = resolveOffice(boCell, { type: 'SO' }, 'AV', i + 1); lastSO = off; }
      else {
        const so = soCell && !/^\d+$/.test(soCell) ? resolveOffice(soCell, { type: 'SO' }, 'AV', i + 1) : lastSO;
        off = resolveOffice(boCell, { type: 'BO', parent: so && so.id }, 'AV', i + 1);
      }
      cur = off ? { off, pin, row0: i + 1 } : null;
    } else if (boCell && cur && phon(stripType(boCell)) !== phon(stripType(cur.off.name))) {
      // a row naming a different office mid-group
      const o = resolveOffice(boCell, {}, 'AV', i + 1);
      if (o) cur = { off: o, pin: cur.pin, row0: i + 1 };
    }
    if (!cur || !village) return;
    addLocality(village, cur.off, { k: 'village', s: 'AV', r: `Row ${i + 1}`, srcPin: cur.pin });
  });
}

// ---------- MN: Manaparai Sub Division SO delivery areas ----------
async function parseMN() {
  const { value: html } = await mammoth.convertToHtml({ path: path.join(DIR, 'MNR-SO Delivery area.docx') });
  const trs = html.split('</tr>');
  let cur = null;
  trs.forEach((tr, i) => {
    const cells = tr.split('</td>').map(c => clean(c.replace(/<br \/>/g, ' ').replace(/<[^>]+>/g, ' '))).slice(0, -1);
    if (!cells.length || /Delivery Area/i.test(cells.join(' '))) return;
    // find a cell that names an office (has SO / known office) and one with a PIN
    const pinIdx = cells.findIndex(c => /^\d{6}$/.test(c.replace(/\s/g, '')));
    let area = '';
    if (pinIdx >= 2) {
      const soCell = cells[pinIdx - 1];
      area = cells[pinIdx - 2];
      const beat = (soCell.match(/\(([^)]*beat[^)]*)\)/i) || [])[1] || '';
      const pin = cells[pinIdx].replace(/\s/g, '');
      const so = resolveOffice(soCell.replace(/\(.*\)/, ''), { type: 'SO', pin }, 'MN', `Row ${i + 1}`);
      cur = so ? { so, beat: nice(beat), pin } : null;
    } else {
      area = cells.filter(c => c && !/^\d+$/.test(c)).pop() || '';
    }
    if (!cur || !area || /^\d+$/.test(area)) return;
    // "Dindigul Road ( Abbas Pettai, Ponnagaram … )" stays one locality — search matches the bracketed names too
    addLocality(area.replace(/\(\s*/g, '(').replace(/\s*\)/g, ')'), cur.so, { k: 'delivery', b: cur.beat, s: 'MN', r: `Row ${i + 1}`, srcPin: cur.pin });
  });
}

// ---------- DA: Karur Sub Division beat-wise delivery areas ----------
function parseDA() {
  const wb = XLSX.readFile(path.join(DIR, 'Delivery_Areas_Karur_SubDivision_16-12-2026.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets['Delivery Areas'], { header: 1, defval: '' });
  let office = null, beat = '';
  rows.forEach((r, i) => {
    if (i < 5) return;
    if (clean(r[1])) office = resolveOffice(clean(r[1]), { type: 'SO' }, 'DA', i + 1);
    if (clean(r[2])) beat = 'Postman Beat ' + clean(r[2]);
    if (!office || !clean(r[5])) return;
    addLocality(r[5], office, { k: 'beat', b: beat, s: 'DA', r: `Row ${i + 1}` });
  });
}

// ---------- KL: Kulittalai Sub Division BO / SO delivery villages & areas ----------
// Every spreadsheet row is tied to its office by Facility ID (checked by hand against the office master,
// 16-12-2026) — nothing is matched by name similarity. Group PINs in the sheet are checked against the office.
const KL_ROWS = {
  4:'PO29402201000', 5:'BO29402201001', 6:'BO29402201002', 7:'BO29402201003', 8:'BO29402201004', 9:'BO29402201005',
  10:'BO29402201006', 11:'BO29402201008', 12:'BO29402201010', 13:'BO29402201011',
  14:'PO29402204000', 15:'BO29402204001', 16:'BO29402204002', 17:'BO29402204003', 18:'BO29402204004', 19:'BO29402204005',
  20:'BO29402204006', 21:'BO29402204007',
  22:'PO29402206000', 23:'BO29402206001', 24:'BO29402206002', 25:'BO29402206003', 26:'BO29402206004', 27:'BO29402206005',
  28:'BO29402206006', 29:'BO29402206007', 30:'BO29402206008', 31:'BO29402206009',
  32:'PO29402209000', 33:'BO29402209001', 34:'BO29402209002', 35:'BO29402209003', 36:'BO29402209004', 37:'BO29402209005', 38:'BO29402209006',
  39:'PO29402211000', 40:'BO29402211001', 41:'BO29402211002', 42:'BO29402211003', 43:'BO29402211004', 44:'BO29402211005',
  45:'BO29402211006', 46:'BO29402211007', 47:'BO29402211008', 48:'BO29402211009', 49:'BO29402211010',
  50:'PO29402213000', 51:'BO29402213001', 52:'BO29402213002', 53:'BO29402213003', 54:'BO29402213006', 55:'BO29402213007',
  56:'BO29402213004', 57:'BO29402213008', 58:'BO29402213005',
  59:'PO29402217000', 60:'BO29402217001', 61:'BO29402217002', 62:'BO29402217003', 63:'BO29402217004', 64:'BO29402217006',
  65:'BO29402217009', 66:'BO29402217010', 67:'BO29402217011', 68:'BO29402217012', 69:'BO29402217013',
  70:'PO29402219000', 71:'BO29402219001', 72:'BO29402219002', 73:'BO29402219009', 74:'BO29402219003', 75:'BO29402219004',
  76:'BO29402219010', 77:'BO29402219005', 78:'BO29402219006', 79:'BO29402219007', 80:'BO29402219008',
};
// Rows whose text cannot be split mechanically: the split below follows the sheet's own village counts where given.
const KL_TEXT = {
  5:  'Fixed: Kalaiyapatti, Chinandipatti, Salikaraipatti Unfixed: C Pudhur, Kulathupalayam, Madukarai East, Kalathupatty South, Kommyampattiyar Nagar, Rajalingam Nagar South',
  61: 'Fixed: Kavalkaranpatti, Uppukachipatti Unfixed: Desipatti, Anna Nagar',
  63: 'Fixed: Keelaveliyur, Melaveliyur Unfixed: Manickapuram, Idaiyapatti, Renganathapuram, Alaganampatti, Nelluripatti, Manjampatti, Pillaiyar Kovilpatti, Sevakattupatti, Perumal Kovil Patti, Thirumalai Nagar, Thennagar, Periyakalathupatti, Karaiyampatti',
};
// Obvious misspellings of the office's own village (the office name itself is the reference).
const KL_FIX = { 'munayanr':'Munayanur', 'racahandar thirumalai':'Rachandar Thirumalai', 'timachipuram':'Timmachipuram', 'manjayackenpatti':'Manjanaickenpatti' };
function parseKL() {
  const wb = XLSX.readFile(path.join(DIR, 'Kulittalai BOs Delivery Villages and Area.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets['SSA&PPF'], { header: 1, defval: '' });
  let pin = '';
  rows.forEach((r, i) => {
    const rowNo = i + 1;
    if (rowNo < 4) return;
    if (/^\d{6}$/.test(clean(r[1]))) pin = clean(r[1]);
    const id = KL_ROWS[rowNo];
    if (!id) { if (clean(r[2])) issue('OFFICE_UNRESOLVED', 'KL', rowNo, `Row for "${clean(r[2])}" has no office mapping — not published.`); return; }
    const office = byId.get(id);
    if (!office) { issue('OFFICE_UNRESOLVED', 'KL', rowNo, `Office ${id} for "${clean(r[2])}" is not in the directory.`); return; }
    let text = KL_TEXT[rowNo] || String(r[3] || '');
    if (!clean(text)) { issue('NO_AREAS', 'KL', rowNo, `${office.name}: no delivery villages given in the Kulittalai sheet.`); return; }
    // mark section labels, then split on commas / semicolons / line breaks only (initials like "K.T." stay intact)
    text = text.replace(/\r?\n/g, ',')
      .replace(/\bBEAT\s*(\d+)\s*-+/gi, '|B:Beat $1|')
      .replace(/\bABPM\s*(\d+)\b/gi, '|B:ABPM $1|')
      .replace(/\b(?:non[\s-]*fixed|unfixed)(?:\s*villages?)?\s*(?:\(\s*\d+\s*\)|-?\s*\d+\b)?\s*[:\-]*/gi, '|U|')
      .replace(/\bfixed(?:\s*villages?)?\s*(?:\(\s*\d+\s*\)|-?\s*\d+\b)?\s*[:\-]*/gi, '|F|');
    let kind = 'delivery', beat = '';
    for (const seg of text.split('|')) {
      if (seg === 'F') { kind = 'fixed'; continue; }
      if (seg === 'U') { kind = 'unfixed'; continue; }
      if (seg.startsWith('B:')) { beat = seg.slice(2); continue; }
      for (let part of seg.split(/[,;]/)) {
        part = clean(part).replace(/^[\s.:\-]+/, '').replace(/^\(\s*\d+\s*\)\s*/, '').replace(/[\s.:\-]+$/, '').trim();
        if (!part || !/[a-z]/i.test(part)) continue;
        const fx = KL_FIX[part.toLowerCase().replace(/\s+/g, ' ')];
        if (fx) part = fx;
        addLocality(part, office, { k: kind, b: beat, s: 'KL', r: `Row ${rowNo}`, srcPin: pin });
      }
    }
  });
}

// ---------- AS: Aravakurichi Sub Division S.O beat-wise delivery areas ----------
// One sheet per S.O, tied to the office by Facility ID (checked by hand, 17-12-2026). Column B carries
// the beat label, column C the area; the Pallapatti sheet has a second beat in columns D / E.
const AS_SHEETS = {
  'AVK': 'PO29402102000', 'C.DP': 'PO29402103000', 'ISA': 'PO29402105000', 'MLP': 'PO29402109000',
  'K.Paramathi': 'PO29402112000', 'VLY': 'PO29402123000', 'PLP': 'PO29402111000', 'PLP BZR': 'PO29402110000',
  'TENNILAI': 'PO29402118000',
};
function parseAS() {
  const wb = XLSX.readFile(path.join(DIR, 'SO delivery area of avk sdn on 16.12.26.xlsx'));
  for (const sn of wb.SheetNames) {
    const id = AS_SHEETS[sn];
    const office = id && byId.get(id);
    if (!office) { issue('OFFICE_UNRESOLVED', 'AS', sn, `Sheet "${sn}" has no office mapping — not published.`); continue; }
    const rows = XLSX.utils.sheet_to_json(wb.Sheets[sn], { header: 1, defval: '' });
    const own = phon(stripType(office.name));
    const cols = [[1, 2], [3, 4]];                 // [beat label column, area column]
    const beat = ['', ''];
    rows.forEach((r, i) => {
      if (i < 1) return;                           // header row
      cols.forEach(([bc, ac], j) => {
        const lab = clean(r[bc]).match(/^beat\s*(\d+)$/i);
        if (lab) beat[j] = 'Postman Beat ' + lab[1];
        const area = clean(r[ac]);
        if (!area || !/[a-z]/i.test(area)) return;
        // "Pallapatti Bazaar SO" in its own list just names the office itself
        if (/\bS\.?O\b$/i.test(area) && phon(stripType(area.replace(/\bS\.?O\b$/i, ''))) === own) return;
        // K.Paramathi lists its first area on the office row, just above the "BEAT 1" label
        const b = beat[j] || (clean(rows[i + 1] && rows[i + 1][bc]).match(/^beat\s*(\d+)$/i) ? 'Postman Beat ' + clean(rows[i + 1][bc]).match(/(\d+)/)[1] : '');
        addLocality(area, office, { k: 'beat', b, s: 'AS', r: `${sn} row ${i + 1}` });
      });
    });
  }
}

(async () => {
  await parseVS();
  parseAV();
  await parseMN();
  parseDA();
  parseKL();
  parseAS();

  // ---------- emit ----------
  const offOut = offices
    .sort((a, b) => ({ HO: 0, SO: 1, BO: 2 }[a.type] - { HO: 0, SO: 1, BO: 2 }[b.type]) || a.name.localeCompare(b.name))
    .map(o => {
      const x = { id: o.id, n: o.name, t: o.type, p: o.pin, pa: o.parent || '', sd: o.sd, d: o.district, tk: o.taluk, dl: o.dely, ad: o.addr };
      if (o.lat && o.lng) { x.la = +o.lat.toFixed(5); x.lo = +o.lng.toFixed(5); }
      if (o.phone) x.ph = o.phone;
      if (o.prevName) x.pv = o.prevName;
      return x;
    });
  const locOut = [...locs.values()].sort((a, b) => a.n.localeCompare(b.n)).map(L => ({ n: L.n, m: L.m }));
  const counts = {};
  issues.forEach(x => counts[x.c] = (counts[x.c] || 0) + 1);
  const data = {
    v: 1,
    generated: new Date().toISOString(),
    sources: {
      OM: { name: 'Office Master — Karur Division', note: 'Facility IDs, PIN Codes, account offices, addresses' },
      SD: { name: 'Office Master — Karur Sub Division (2026)', note: 'Current status of Karur Sub Division offices' },
      VS: { name: 'Village Sorting List — Karur Sub Division', note: 'BO-wise fixed and unfixed villages, issued by the ASP, Karur Sub Division' },
      AV: { name: 'Village Sorting List — Aravakurichi Sub Division', note: 'Villages mapped to BO / SO and PIN Code, as on 03.12.2026' },
      MN: { name: 'SO Delivery Areas — Manaparai Sub Division', note: 'SO-wise / beat-wise delivery areas' },
      DA: { name: 'Postman Beats & Delivery Areas — Karur Sub Division', note: 'Beat-wise delivery areas of Karur H.O and its S.Os, 16-12-2026' },
      AS: { name: 'Postman Beats & Delivery Areas — Aravakurichi Sub Division', note: 'Beat-wise delivery areas of the Aravakurichi Sub Division S.Os, 16-12-2026' },
      KL: { name: 'BO & SO Delivery Areas — Kulittalai Sub Division', note: 'Office-wise fixed / unfixed villages and delivery areas, 16-12-2026' },
    },
    offices: offOut,
    loc: locOut,
    issues,
  };
  // same capitals / punctuation as the website and app (Leave Orders/locality-names.js); the search key does not change
  {
    const window = {};
    new Function('window', fs.readFileSync(path.join(ROOT, 'Leave Orders', 'locality-names.js'), 'utf8'))(window);
    for (const L of locOut) L.n = window.LocNames.tidy(L.n);
    // spacing and commas corrected on 24-12-2026 (same letters, so the search key does not change)
    const FIX = JSON.parse(fs.readFileSync(path.join(__dirname, 'name-fixes.json'), 'utf8'));
    for (const L of locOut) L.n = FIX[L.n] || L.n;
  }
  fs.writeFileSync(OUT, JSON.stringify(data));
  console.log(`offices ${offOut.length} (HO ${offOut.filter(o => o.t === 'HO').length}, SO ${offOut.filter(o => o.t === 'SO').length}, BO ${offOut.filter(o => o.t === 'BO').length})`);
  console.log(`localities ${locOut.length}, mappings ${mapCount}, multi-office ${locOut.filter(l => new Set(l.m.map(m => m.o)).size > 1).length}`);
  console.log('issues', counts);
  console.log('size', (fs.statSync(OUT).size / 1024).toFixed(1) + ' KB');
})().catch(e => { console.error(e); process.exit(1); });
