/*  inspection.js — ASP Inspection Programme 2027, shared by the module page
 *  /inspection-programme and the reminders on the Home dashboard (desktop and phone).
 *  Needs supabase-sync.js first.
 *
 *  The programme itself is fixed (approved Word file). What the user notes against an
 *  office is one row of app_prefs, key "insp2027.<Sl.No>", value = JSON:
 *      { planned, doi, doi2, dor, irno, remarks, by }      dates are yyyy-mm-dd or ''
 *  The Android app syncs app_prefs already, so it reads and writes the same rows
 *  (InspectionProgramme.kt). Keep the two in step.
 */
window.Insp = (function () {
  'use strict';

  const YEAR = 2027, PREFIX = 'insp2027.', SETTINGS = PREFIX + 'settings', CACHE = 'insp2027.cache';
  const MODULE = '/inspection-programme';
  const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  // [Sl.No, month, office, status, account office, DLI, days, office id]
  const OFFICES = [
    [1, 1, 'Melapalayam', 'BO', 'Puliyur CF SO', '2026-01-02', 1, '29106857'],
    [2, 1, 'Minnampalli', 'BO', 'Vangal SO', '2026-01-17', 1, '29106861'],
    [3, 1, 'Kathalapatti', 'BO', 'Karur Collectorate SO', '2026-01-30', 1, '29106813'],
    [4, 2, 'Kuppachipalayam', 'BO', 'Vangal SO', '2026-02-02', 1, '29106834'],
    [5, 2, 'S.Vellalapatti', 'BO', 'Pasupathipalayam SO', '2026-02-03', 1, '29106952'],
    [6, 2, 'Punjaithottakurichi', 'BO', 'Pugalur SF SO', '2026-02-12', 1, '29106938'],
    [7, 2, 'Athur', 'BO', 'Andankoil SO', '2026-02-13', 1, '29106752'],
    [8, 2, 'Kadaparai', 'BO', 'Vengamedu SO', '2026-02-14', 1, '29106786'],
    [9, 3, 'Panjamadevi', 'BO', 'Pasupathipalayam SO', '2026-03-02', 1, '29106908'],
    [10, 3, 'Kattalai', 'BO', 'Mayanur SO', '2026-03-06', 1, '29106814'],
    [11, 4, 'Emur', 'BO', 'Karur Collectorate SO', '2026-03-09', 1, '29106770'],
    [12, 4, 'Vangal East', 'BO', 'Vangal SO', '2026-04-01', 1, '29106998'],
    [13, 4, 'Nadayanur', 'BO', 'Velayuthampalayam SO', '2026-04-02', 1, '29106879'],
    [14, 4, 'Punnamchatram', 'BO', 'Kagithapuram SO', '2026-04-04', 1, '29106940'],
    [15, 4, 'East Thavittupalayam', 'BO', 'Pugalur SF SO', '2026-04-04', 1, '29106766'],
    [16, 4, 'Uppidamangalam', 'BO', 'Puliyur CF SO', '2026-04-06', 1, '29106990'],
    [17, 4, 'Kadambankurichi', 'BO', 'Pugalur SF SO', '2026-04-21', 1, '29106785'],
    [18, 4, 'Thumbivadi', 'BO', 'Sengunthapuram SO', '2026-04-21', 1, '29106986'],
    [19, 5, 'Puliyur', 'BO', 'Puliyur CF SO', '2026-05-07', 1, '29106933'],
    [20, 5, 'Viswanathapuri', 'BO', 'Sengunthapuram SO', '2026-05-08', 1, '29107016'],
    [21, 5, 'West Orathai', 'BO', 'Pugalur SF SO', '2026-05-12', 1, '29107017'],
    [22, 5, 'Renganathampettai', 'BO', 'Pasupathipalayam SO', '2026-05-13', 1, '29106949'],
    [23, 5, 'Kodangipatti', 'BO', 'Thanthonimalai SO', '2026-05-19', 1, '29106821'],
    [24, 5, 'Karuppur', 'BO', 'Mayanur SO', '2026-05-25', 1, '29106811'],
    [25, 5, 'Manavasi', 'BO', 'Mayanur SO', '2026-05-26', 1, '29106848'],
    [26, 5, 'Thoranakkalpatti', 'BO', 'Tirumanilaiyur SO', '2026-05-26', 1, '29106984'],
    [27, 6, 'Koyampalli', 'BO', 'Puliyur CF SO', '2026-06-06', 1, '29106829'],
    [28, 6, 'Kakkavadi', 'BO', 'Tirumanilaiyur SO', '2026-06-08', 1, '29106788'],
    [29, 6, 'Pallamarudapatti', 'BO', 'Sengunthapuram SO', '2026-06-11', 1, '29106904'],
    [30, 6, 'Vennamalai', 'BO', 'Vengamedu SO', '2026-06-17', 1, '29107013'],
    [31, 6, 'Valayalkaranpudur', 'BO', 'Mayanur SO', '2026-06-18', 1, '29106996'],
    [32, 6, 'Senapiratti', 'BO', 'Pasupathipalayam SO', '2026-06-19', 1, '29106961'],
    [33, 6, 'Paganatham', 'BO', 'Thanthonimalai SO', '2026-06-23', 1, '29106898'],
    [34, 6, 'Vedichipalayam', 'BO', 'Puliyur CF SO', '2026-07-07', 1, '29107002'],
    [35, 7, 'Palaiyur', 'BO', 'Pasupathipalayam SO', '2026-07-07', 1, '29106899'],
    [36, 7, 'Sukkaliyur', 'BO', 'Tirumanilaiyur SO', '2026-07-08', 1, '29106972'],
    [37, 7, 'Renganathapuram', 'BO', 'Mayanur SO', '2026-07-09', 1, '29106950'],
    [38, 7, 'Appipalayam', 'BO', 'Tirumanilaiyur SO', '2026-07-15', 1, '29106748'],
    [39, 7, 'Mudiganam', 'BO', 'Sengunthapuram SO', '2026-07-22', 1, '29106867'],
    [40, 8, 'Poolampalayam', 'BO', 'Andankoil SO', '2026-08-06', 1, '29106925'],
    [41, 8, 'Thanthonimalai', 'CL II SO', 'Karur HO', '2026-08-10', 2, '29661947'],
    [42, 8, 'Puthambur', 'BO', 'Tirumanilaiyur SO', '2026-08-10', 1, '29106941'],
    [43, 8, 'Semangi', 'BO', 'Velayuthampalayam SO', '2026-08-17', 1, '29106959'],
    [44, 8, 'Nerur', 'BO', 'Pasupathipalayam SO', '2026-08-20', 1, '29106893'],
    [45, 8, 'Thalapatti', 'BO', 'Tirumanilaiyur SO', '2026-08-21', 1, '29106975'],
    [46, 8, 'Pavithram', 'BO', 'Sengunthapuram SO', '2026-08-21', 1, '29106914'],
    [47, 9, 'Mookanankurichi', 'BO', 'Thanthonimalai SO', '2026-09-04', 1, '29106865'],
    [48, 9, 'Vengamedu', 'CL II SO', 'Karur HO', '2026-09-07', 2, '29661958'],
    [49, 9, 'Somur', 'BO', 'Puliyur CF SO', '2026-09-09', 1, '29106970'],
    [50, 9, 'Tirumanilaiyur', 'CL II SO', 'Karur HO', '2026-09-10', 2, '29661952'],
    [51, 9, 'Karur West', 'CL III SO', 'Karur HO', '2026-09-16', 2, '29661924'],
    [52, 9, 'Karur Collectorate', 'CL III SO', 'Karur HO', '2026-09-22', 2, '29661923'],
    [53, 9, 'Velayuthampalayam', 'CL I SO', 'Karur HO', '2026-09-30', 2, '29661956'],
    [54, 9, 'Punnam', 'BO', 'Kagithapuram SO', '2026-10-05', 1, '29106939'],
    [55, 10, 'Moolimangalam', 'BO', 'Kagithapuram SO', '2026-10-06', 1, '29106866'],
    [56, 10, 'Vettamangalam', 'BO', 'Velayuthampalayam SO', '2026-10-15', 1, '29107015'],
    [57, 10, 'Nanniyur', 'BO', 'Pugalur SF SO', '2026-10-17', 1, '29106889'],
    [58, 10, 'Pallapalayam', 'BO', 'Sengunthapuram SO', '2026-10-22', 1, '29106905'],
    [59, 10, 'Gandhigramam', 'CL III SO', 'Karur HO', '2026-10-23', 2, '29661920'],
    [60, 10, 'Mayanur', 'CL II SO', 'Karur HO', '2026-10-23', 2, '29661932'],
    [61, 11, 'Vangal', 'CL III SO', 'Karur HO', '2026-11-04', 2, '29661955'],
    [62, 11, 'Nanjaipugalur', 'BO', 'Pugalur SF SO', '2026-11-06', 1, '29106887'],
    [63, 11, 'Punjaipugalur', 'BO', 'Pugalur SF SO', '2026-11-11', 1, '29106937'],
    [64, 11, 'Puliyur CF', 'CL I SO', 'Karur HO', '2026-11-18', 2, '29661942'],
    [65, 11, 'Andankoil', 'CL III SO', 'Karur HO', '2026-11-30', 2, '29661915'],
    [66, 12, 'Pugalur SF', 'CL II SO', 'Karur HO', '2026-12-03', 2, '29661941'],
    [67, 12, 'Othaiyur', 'BO', 'Tirumanilaiyur SO', '2026-12-04', 1, '29109278'],
    [68, 12, 'Manmangalam', 'SO', 'Karur HO', '2026-12-24', 2, '29106853']
  ].map(a => ({ sl: a[0], month: a[1], q: Math.ceil(a[1] / 3), name: a[2], type: a[3], ao: a[4], dli: a[5], days: a[6], id: a[7] }));

  // Offices of the sub division in the SPOs' own programme (excluded above).
  // [Sl.No in SPOs programme, month, office, status, DLI, office id]
  const SPOS = [
    [2, 1, 'Veerarakkiam', 'BO', '2026-01-27', '29107004'],
    [13, 5, 'Manavadi', 'BO', '2026-05-07', '29106847'],
    [26, 7, 'Dalavapalayam', 'BO', '2026-07-29', '29106765'],
    [28, 8, 'Kagithapuram', 'CL III SO', '2026-08-12', '29661922'],
    [29, 8, 'Noyyal', 'BO', '2026-08-18', '29106894'],
    [33, 9, 'Sengunthapuram', 'LSG SO', '2026-09-29', '29661945'],
    [35, 10, 'Pasupathipalayam', 'CL I SO', '2026-10-26', '29661940']
  ].map(a => ({ sl: a[0], month: a[1], name: a[2], type: a[3], dli: a[4], id: a[5] }));

  // ── Dates (plain yyyy-mm-dd strings; arithmetic in UTC so no timezone drift) ──
  const p2 = n => String(n).padStart(2, '0');
  const iso = (y, m, d) => y + '-' + p2(m) + '-' + p2(d);
  const today = () => { const d = new Date(); return iso(d.getFullYear(), d.getMonth() + 1, d.getDate()); };
  const diff = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5); // days from a to b
  const monthEnd = m => iso(YEAR, m, new Date(Date.UTC(YEAR, m, 0)).getUTCDate());
  const dmy = s => (s ? s.split('-').reverse().join('.') : '');
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const days = n => n + (n === 1 ? ' day' : ' days');
  const label = o => o.name + ' ' + (o.type === 'BO' ? 'BO' : 'SO');

  // ── Records ─────────────────────────────────────────────────────────
  const BLANK = { planned: '', doi: '', doi2: '', dor: '', irno: '', remarks: '', by: '' };

  function parse(rows) {
    const st = { recs: {}, irDays: 15, offline: false };
    rows.forEach(r => {
      let v; try { v = JSON.parse(r.value); } catch (_) { return; }
      if (!v || typeof v !== 'object') return;
      if (r.key === SETTINGS) { if (v.irDays >= 1 && v.irDays <= 90) st.irDays = Math.round(v.irDays); return; }
      const rec = Object.assign({}, BLANK, { at: Number(r.updated_at_ms) || 0 });
      Object.keys(BLANK).forEach(k => { if (v[k]) rec[k] = String(v[k]); });
      ['planned', 'doi', 'doi2', 'dor'].forEach(k => { if (!/^\d{4}-\d{2}-\d{2}$/.test(rec[k])) rec[k] = ''; });
      st.recs[r.key.slice(PREFIX.length)] = rec;
    });
    return st;
  }

  /** Everything noted so far. Offline: the last copy seen on this device, marked as such. */
  async function load() {
    try {
      const rows = await SB.select('app_prefs', 'key=like.' + PREFIX + '*&select=key,value,updated_at_ms');
      try { localStorage.setItem(CACHE, JSON.stringify(rows)); } catch (_) {}
      return parse(rows);
    } catch (err) {
      const raw = localStorage.getItem(CACHE);
      if (!raw) throw err;
      return Object.assign(parse(JSON.parse(raw)), { offline: true });
    }
  }

  /** What is wrong with the entry, as { field: message }; empty when it can be saved. */
  function check(o, r, now) {
    const e = {}, last = r.doi2 || r.doi;
    if (r.planned && r.planned.slice(0, 4) !== String(YEAR)) e.planned = 'The tour date must be in ' + YEAR + '.';
    if (r.doi && r.doi < YEAR + '-01-01') e.doi = 'The date of inspection cannot be before 01.01.' + YEAR + '.';
    else if (r.doi > now) e.doi = 'The date of inspection cannot be in the future. Use Tour date to plan ahead.';
    if (r.doi2) {
      if (!r.doi) e.doi = 'Enter the first day of inspection.';
      else if (r.doi2 <= r.doi) e.doi2 = 'The second day must be after the first day.';
      else if (r.doi2 > now) e.doi2 = 'The second day cannot be in the future.';
    }
    if (r.dor) {
      if (!r.doi) e.dor = 'Enter the date of inspection first.';
      else if (r.dor < last) e.dor = 'The IR cannot be released before the inspection (' + dmy(last) + ').';
      else if (r.dor > now) e.dor = 'The date of release cannot be in the future.';
    }
    return e;
  }

  /** Save one office. Refuses if someone else changed it since `was` was loaded. */
  async function save(o, rec, was) {
    const key = PREFIX + o.sl;
    const cur = await SB.select('app_prefs', 'key=eq.' + key + '&select=updated_at_ms');
    if (cur.length && Number(cur[0].updated_at_ms) !== ((was && was.at) || 0)) {
      const err = new Error('changed'); err.changed = true; throw err;
    }
    const at = Date.now(), v = {};
    Object.keys(BLANK).forEach(k => { v[k] = rec[k] || ''; });
    await SB.upsert('app_prefs', { key: key, value: JSON.stringify(v), updated_at_ms: at });
    return Object.assign(v, { at: at });
  }

  const saveIrDays = n => SB.upsert('app_prefs', { key: SETTINGS, value: JSON.stringify({ irDays: n }), updated_at_ms: Date.now() });

  // ── Status ──────────────────────────────────────────────────────────
  const STATUS = {
    overdue: 'Overdue', due: 'Due this month', ir: 'IR to be released', done: 'Completed', next: 'Upcoming'
  };

  /** One office today: { o, r, s: status key, late: IR beyond the target, wait: days since inspection } */
  function look(st, o, now) {
    const r = st.recs[o.sl] || BLANK, x = { o: o, r: r, late: false, wait: 0 };
    if (r.dor) x.s = 'done';
    else if (r.doi) { x.s = 'ir'; x.wait = diff(r.doi2 || r.doi, now); x.late = x.wait > st.irDays; }
    else if (monthEnd(o.month) < now) x.s = 'overdue';
    else if (iso(YEAR, o.month, 1) <= now) x.s = 'due';
    else x.s = 'next';
    return x;
  }
  const all = (st, now) => OFFICES.map(o => look(st, o, now));

  function totals(list) {
    const n = s => list.filter(x => x.s === s).length;
    const seen = list.filter(x => x.r.doi);
    return {
      offices: list.length, days: list.reduce((t, x) => t + x.o.days, 0),
      inspected: seen.length, daysDone: seen.reduce((t, x) => t + x.o.days, 0),
      released: n('done'), ir: n('ir'), late: list.filter(x => x.late).length, overdue: n('overdue'), due: n('due'), next: n('next')
    };
  }

  /** The day an office falls due: one year from its DLI, kept inside the month the
   *  approved programme gives it (a few offices are programmed a month earlier or later). */
  function dueOn(o) {
    const d = YEAR + o.dli.slice(4), first = iso(YEAR, o.month, 1), last = monthEnd(o.month);
    return d < first ? first : d > last ? last : d;
  }

  /** The dashboard's list, most pressing first. Each: { x, tone, text, dli, cd: [above, number, below] }.
   *  Everything overdue, awaiting its IR, due this month or due within 30 days is in it; the
   *  offices after those fill it up to `least`, so the next inspections are always in view. */
  function reminders(list, now, least) {
    const rank = x => (x.late ? 0 : x.s === 'overdue' ? 1 : x.s === 'ir' ? 2 : 3);
    const open = list.filter(x => x.s !== 'done').map(x => ({ x: x, due: dueOn(x.o), left: diff(now, dueOn(x.o)) }))
      .sort((a, b) => rank(a.x) - rank(b.x) || (a.x.s === 'ir' ? b.x.wait - a.x.wait : 0) || a.due.localeCompare(b.due) || a.x.o.sl - b.x.o.sl);
    const must = open.filter(v => v.x.s !== 'next' || v.left <= 30).length;
    return open.slice(0, Math.max(must, least || 0)).map(v => {
      const x = v.x, n = v.left, unit = k => (Math.abs(k) === 1 ? 'day' : 'days'), out = { x: x, dli: 'DLI ' + dmy(x.o.dli) };
      if (x.s === 'ir') return Object.assign(out, { tone: x.late ? 'bad' : 'warn', text: 'Inspected ' + dmy(x.r.doi2 || x.r.doi) + '. Release the IR.', cd: x.wait ? ['IR pending', x.wait, unit(x.wait)] : ['Inspected', 'Today', ''] });
      const trip = x.r.planned ? (x.r.planned < now ? 'Tour date ' + dmy(x.r.planned) + ' has passed. Note the inspection.' : 'Tour date ' + dmy(x.r.planned) + ', due ' + dmy(v.due)) : '';
      return Object.assign(out, {
        tone: x.s === 'overdue' ? 'bad' : n <= 7 ? 'warn' : n <= 30 ? 'due' : 'far',
        text: trip || 'Inspection ' + (n < 0 ? 'was due ' : 'due ') + dmy(v.due),
        cd: n < 0 ? (x.s === 'overdue' ? ['Overdue', -n, unit(n)] : ['Due', -n, unit(n) + ' ago']) : n === 0 ? ['Due', 'Today', ''] : ['Due in', n, unit(n)]
      });
    });
  }

  function headline(t, now, first) {
    const n = (c, a, b) => (c ? [c + ' ' + (c === 1 ? a : b)] : []);
    const parts = [].concat(n(t.overdue, 'inspection overdue', 'inspections overdue'), n(t.ir, 'IR to release', 'IRs to release'));
    if (parts.length) return parts.concat(n(t.due, 'inspection due this month', 'inspections due this month')).join(', ');
    if (!t.due && !t.next) return 'The ' + YEAR + ' programme is complete';
    const f = first, left = f ? diff(now, dueOn(f.o)) : 0;
    return f ? esc(label(f.o)) + (left < 0 ? ' inspection was due ' + days(-left) + ' ago' : left === 0 ? ' inspection due today' : ' inspection due in ' + days(left)) : 'All inspections are up to date';
  }
  /** The next office to be inspected, for the headline. */
  const nextUp = list => list.filter(x => x.s === 'due' || x.s === 'next').sort((a, b) => dueOn(a.o).localeCompare(dueOn(b.o)))[0];

  // ── The year at a glance: one mark per office, stacked under its month ──
  function year(list, now) {
    const cur = now.slice(0, 4) === String(YEAR) ? +now.slice(5, 7) : 0;
    return '<div class="ip-year">' + MONTHS.map((m, i) => {
      const xs = list.filter(x => x.o.month === i + 1);
      return '<a class="ip-mon' + (cur === i + 1 ? ' now' : '') + '" href="' + MODULE + '#m' + (i + 1) + '" aria-label="' + m + ': ' +
        xs.filter(x => x.r.doi).length + ' of ' + xs.length + ' inspected">' +
        '<span class="ip-marks">' + xs.map(x => '<i class="ip-mark ' + x.s + (x.late ? ' late' : '') + '" title="' + esc(label(x.o) + ': ' + STATUS[x.s]) + '"></i>').join('') + '</span>' +
        '<b>' + m.slice(0, 3) + '</b></a>';
    }).join('') + '</div>';
  }
  const legend = () => '<div class="ip-legend">' + [['done', 'IR released'], ['ir', 'Inspected, IR pending'], ['due', 'Due this month'], ['overdue', 'Overdue'], ['next', 'Upcoming']]
    .map(a => '<span><i class="ip-mark ' + a[0] + '"></i>' + a[1] + '</span>').join('') + '</div>';

  // ── Dashboard card ──────────────────────────────────────────────────
  const canSee = () => !window.CardAccess || CardAccess.canSee('inspection-programme');
  const hosts = [];
  let loading = null, loadedAt = 0;

  function card(st) {
    const now = today(), list = all(st, now), t = totals(list), rem = reminders(list, now, 6), show = rem.slice(0, 6);
    return '<div class="ip-home-top"><div class="ip-home-head"><p>ASP Inspection Programme ' + YEAR + '</p><h3>' + headline(t, now, nextUp(list)) + '</h3></div>' +
      '<div class="ip-score"><b>' + t.inspected + '</b><span>of ' + t.offices + '<br>inspected</span></div></div>' +
      (show.length ? '<div class="ip-rems">' + show.map(r =>
        '<a class="ip-rem ' + r.tone + '" href="' + MODULE + '?office=' + r.x.o.sl + '">' +
        '<span class="ip-cd' + (r.cd[2] ? '' : ' word') + '"><small>' + r.cd[0] + '</small><b>' + r.cd[1] + '</b><small>' + r.cd[2] + '</small></span>' +
        '<span class="ip-rem-body"><b>' + esc(label(r.x.o)) + '</b><span>' + esc(r.text) + '</span><span class="ip-dli">' + r.dli + '</span></span></a>').join('') + '</div>' : '') +
      year(list, now) +
      '<div class="ip-home-foot">' + (st.offline ? '<span>Offline. Showing the last saved copy.</span>' : legend()) +
      '<a class="ip-open" href="' + MODULE + '">' + (rem.length > show.length ? 'See all ' + rem.length + ' reminders' : 'Open the programme') + '</a></div>';
  }

  function refresh() {
    if (loading || !canSee()) return loading;
    loading = load().then(st => { loadedAt = Date.now(); hosts.forEach(h => { h.innerHTML = card(st); }); })
      .catch(() => { hosts.forEach(h => { h.innerHTML = '<div class="ip-home-head"><p>ASP Inspection Programme ' + YEAR + '</p><h3>Reminders could not be loaded</h3></div><a class="ip-open" href="' + MODULE + '">Open the programme</a>'; }); })
      .then(() => { loading = null; });
    return loading;
  }

  /** Draw the reminders in `host` and keep them current while the page stays open. */
  function mountHome(host) {
    host.classList.add('ip-home');
    host.innerHTML = '<div class="ip-home-head"><p>ASP Inspection Programme ' + YEAR + '</p><h3>Loading reminders…</h3></div>';
    const access = () => { host.hidden = !canSee(); };
    access();
    document.addEventListener('cardaccess:change', () => { access(); if (!loadedAt) refresh(); });
    if (!hosts.length) document.addEventListener('visibilitychange', () => { if (!document.hidden && Date.now() - loadedAt > 60000) refresh(); });
    hosts.push(host);
    // Hosts mounted together share one request.
    setTimeout(refresh, 0);
  }

  return { YEAR, MONTHS, OFFICES, SPOS, BLANK, STATUS, today, diff, days, dmy, esc, label, monthEnd, parse, load, check, save, saveIrDays, look, all, totals, reminders, dueOn, nextUp, headline, year, legend, mountHome };
})();
