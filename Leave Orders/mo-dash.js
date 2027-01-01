/*  mo-dash.js — Mail Overseer visits: who looks after which beat, and what is due when.
 *  Shared by the module page /mail-overseers and the Home dashboard (desktop and phone).
 *  Needs supabase-sync.js and mo-seed.js first.
 *
 *  Two things that are easy to mix up:
 *    overseer  the post and the person in it, MO I or MO II (app_prefs mo_i_username, mo_ii_username)
 *    beat      a fixed list of offices, the 31 of Beat I or the 29 of Beat II (mo-seed.js)
 *  Every six months the beats are fixed to the overseers, and may be interchanged. A fixation is
 *  one row of app_prefs, key "mo_beat.<year>H<1|2>", value = JSON:
 *      { MO_I: overseer of Beat I, MO_II: overseer of Beat II, names: {MO_I, MO_II}, by }
 *  Visits (app_mo_visits) and tour programmes (app_programmes) are the rows the Android app uses.
 */
window.MoDash = (function () {
  'use strict';

  const CYCLE = 3;            // an office falls due this many months after its last visit
  const MODULE = '/mail-overseers', FIX = 'mo_beat.', CACHE = 'mo_dash.cache';
  const MOS = ['MO_I', 'MO_II'];
  const POST = { MO_I: 'Mail Overseer I', MO_II: 'Mail Overseer II' };
  const SHORT = { MO_I: 'MO I', MO_II: 'MO II' };
  const BEAT = { MO_I: 'Beat I', MO_II: 'Beat II' };
  const MON = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

  // ── Dates (plain yyyy-mm-dd strings; arithmetic in UTC so no timezone drift) ──
  const p2 = n => String(n).padStart(2, '0');
  const today = () => { const d = new Date(); return d.getFullYear() + '-' + p2(d.getMonth() + 1) + '-' + p2(d.getDate()); };
  const diff = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5);
  /** Whole months on, the day clamped to the target month, as Java's LocalDate.plusMonths does. */
  function addMonths(s, n) {
    const a = s.split('-').map(Number), t = a[1] - 1 + n, y = a[0] + Math.floor(t / 12), m = ((t % 12) + 12) % 12;
    return y + '-' + p2(m + 1) + '-' + p2(Math.min(a[2], new Date(Date.UTC(y, m + 1, 0)).getUTCDate()));
  }
  const dmy = s => (s ? s.split('-').reverse().join('.') : '');
  const days = n => n + (n === 1 ? ' day' : ' days');
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  // ── Six-month periods: January to June (H1), July to December (H2) ──
  function period(id) {
    const y = +id.slice(0, 4), h = +id.slice(5);
    return { id: id, start: y + (h === 1 ? '-01-01' : '-07-01'), end: y + (h === 1 ? '-06-30' : '-12-31'), label: (h === 1 ? 'January to June ' : 'July to December ') + y, short: (h === 1 ? 'Jan–Jun ' : 'Jul–Dec ') + y };
  }
  const periodOf = d => period(d.slice(0, 4) + 'H' + (+d.slice(5, 7) <= 6 ? 1 : 2));
  function shift(id, n) { const k = +id.slice(0, 4) * 2 + (+id.slice(5) - 1) + n; return Math.floor(k / 2) + 'H' + (k % 2 + 1); }

  // ── Records ─────────────────────────────────────────────────────────
  function parse(raw) {
    const st = { offices: [], programmes: raw.progs, names: Object.assign({}, POST), users: {}, fix: {}, offline: false };
    const real = {}; raw.users.forEach(u => { real[u.username] = (u.display_name || '').trim(); });
    [['MO_I', SEED_MO_I], ['MO_II', SEED_MO_II]].forEach(([beat, seed]) => seed.forEach(s =>
      st.offices.push({ beat: beat, serial: s[0], name: s[1], officeId: s[2], visits: s[3].slice().sort(), updatedBy: null, updatedAt: null })));
    const byKey = {}; st.offices.forEach(o => { byKey[o.beat + ':' + o.serial] = o; });
    raw.visits.forEach(v => {
      const o = byKey[v.beat + ':' + v.serial_no]; if (!o) return;
      o.visits = String(v.visits || '').split(',').map(s => s.trim()).filter(Boolean).sort();
      o.updatedBy = v.updated_by; o.updatedAt = Number(v.updated_at_ms) || null;
    });
    raw.prefs.forEach(p => {
      if (p.key === 'mo_i_username' || p.key === 'mo_ii_username') {
        const mo = p.key === 'mo_i_username' ? 'MO_I' : 'MO_II';
        if (p.value) { st.users[mo] = p.value; st.names[mo] = real[p.value] || p.value; }
      } else if (/^mo_beat\.\d{4}H[12]$/.test(p.key)) {
        let v; try { v = JSON.parse(p.value); } catch (_) { return; }
        if (v && MOS.includes(v.MO_I) && MOS.includes(v.MO_II)) st.fix[p.key.slice(FIX.length)] = Object.assign(v, { at: Number(p.updated_at_ms) || 0 });
      }
    });
    return st;
  }

  /** Everything, from the cloud. Offline: the last copy seen on this device, marked as such. */
  async function load() {
    try {
      const r = await Promise.all([
        SB.select('app_mo_visits', 'select=beat,serial_no,visits,updated_by,updated_at_ms'),
        SB.select('app_programmes', 'deleted=eq.false&select=id,beat,date,details,author,created_at,updated_at_ms,deleted'),
        SB.select('app_prefs', 'key=like.mo_*&select=key,value,updated_at_ms'),
        SB.select('app_users', 'select=username,display_name')
      ]);
      const raw = { visits: r[0], progs: r[1], prefs: r[2], users: r[3] };
      try { localStorage.setItem(CACHE, JSON.stringify(raw)); } catch (_) {}
      return parse(raw);
    } catch (err) {
      const raw = localStorage.getItem(CACHE);
      if (!raw) throw err;
      return Object.assign(parse(JSON.parse(raw)), { offline: true });
    }
  }

  // ── Who looks after a beat ──────────────────────────────────────────
  /** What the visit register itself shows for a period not fixed: the overseer who noted most visits. */
  function fromRecords(st, beat, id) {
    const p = period(id), n = { MO_I: 0, MO_II: 0 };
    st.offices.forEach(o => {
      const last = o.beat === beat && o.visits[o.visits.length - 1];
      if (last && last >= p.start && last <= p.end) MOS.forEach(m => { if (o.updatedBy === st.names[m]) n[m]++; });
    });
    return n.MO_I === n.MO_II ? null : n.MO_I > n.MO_II ? 'MO_I' : 'MO_II';
  }
  /** { mo, how }: 'fixed' for the period, seen in its 'records', 'carried' from the one before, or their 'own' beat. */
  function holder(st, beat, id) {
    for (let k = 0; k < 6; k++) {
      const q = shift(id, -k), f = st.fix[q], r = f ? f[beat] : fromRecords(st, beat, q);
      if (r) return { mo: r, how: k ? 'carried' : f ? 'fixed' : 'records' };
    }
    return { mo: beat, how: 'own' };
  }
  const beatsOf = (st, mo, id) => MOS.filter(b => holder(st, b, id).mo === mo);
  const beatNames = bs => (bs.length === 2 ? 'Beats I and II' : bs.length ? BEAT[bs[0]] : 'No beat');
  const nameIn = (st, mo, id) => (st.fix[id] && st.fix[id].names && st.fix[id].names[mo]) || st.names[mo];
  const canFix = () => { const u = window.AuthSession && AuthSession.user(); return !!u && ['ADMIN', 'ASP', 'PA'].includes(String(u.role).toUpperCase()); };

  async function saveFix(st, id, i, ii) {
    const u = AuthSession.user() || {}, at = Date.now();
    const v = { MO_I: i, MO_II: ii, names: { MO_I: st.names.MO_I, MO_II: st.names.MO_II }, by: u.displayName || u.username || '' };
    await SB.upsert('app_prefs', { key: FIX + id, value: JSON.stringify(v), updated_at_ms: at });
    st.fix[id] = Object.assign(v, { at: at });
  }

  /** Whose tour programme an entry is. An overseer's own entry is theirs; one keyed in by the
   *  office belongs to whoever looks after that beat on the day. */
  function owner(st, p) {
    return MOS.find(m => p.author && p.author === st.names[m]) || holder(st, p.beat, periodOf(p.date).id).mo;
  }

  // ── One office today ────────────────────────────────────────────────
  const TONE = { bad: 'Overdue', warn: 'Due within 7 days', due: 'Due within 30 days', ok: 'On track', none: 'No visit yet' };
  function look(o, now) {
    const last = o.visits[o.visits.length - 1] || '', due = last ? addMonths(last, CYCLE) : '', left = due ? diff(now, due) : null;
    return { o: o, last: last, due: due, left: left, tone: !last ? 'none' : left < 0 ? 'bad' : left <= 7 ? 'warn' : left <= 30 ? 'due' : 'ok' };
  }
  /** The offices of these beats, the soonest due first. */
  const rows = (st, beats, now) => st.offices.filter(o => beats.includes(o.beat)).map(o => look(o, now))
    .sort((a, b) => (a.due || '9').localeCompare(b.due || '9') || a.o.serial - b.o.serial);
  function figures(xs, p) {
    const n = (...t) => xs.filter(x => t.includes(x.tone)).length;
    return { offices: xs.length, bad: n('bad'), week: n('warn'), month: n('warn', 'due'), ok: n('ok'), none: n('none'),
      // Two rounds fall in six months; an extra visit to one office does not make up for another.
      visits: xs.reduce((t, x) => t + Math.min(2, x.o.visits.filter(d => d >= p.start && d <= p.end).length), 0), target: xs.length * 2 };
  }

  // ── Pieces shared by Home and the module page ───────────────────────
  function count(x) {
    const n = x.left, u = Math.abs(n) === 1 ? 'day' : 'days';
    const c = n === null ? ['No visit', '–', 'yet'] : n < 0 ? ['Overdue', -n, u] : n === 0 ? ['Due', 'Today', ''] : ['Due in', n, u];
    return '<span class="ip-cd' + (c[2] ? '' : ' word') + '"><small>' + c[0] + '</small><b>' + c[1] + '</b><small>' + c[2] + '</small></span>';
  }
  const TONECLASS = { bad: 'bad', warn: 'warn', due: 'due', ok: 'far', none: 'far' };
  const link = x => MODULE + '#office=' + x.o.beat + ':' + x.o.serial;
  const officeCard = x => '<a class="ip-rem ' + TONECLASS[x.tone] + '" href="' + link(x) + '">' + count(x) +
    '<span class="ip-rem-body"><b>' + esc(x.o.name) + ' BO</b><span>' + (x.due ? 'Visit ' + (x.left < 0 ? 'was due ' : 'due ') + dmy(x.due) : 'No visit recorded') + '</span>' +
    (x.last ? '<span class="ip-dli">Last visit ' + dmy(x.last) + '</span>' : '') + '</span></a>';

  /** Six months: the round just made (filled) and the round to come, one mark per visit. */
  function strip(xs, now) {
    const first = addMonths(now.slice(0, 7) + '-01', -2);
    return '<div class="mo-strip">' + [0, 1, 2, 3, 4, 5].map(i => {
      const m = addMonths(first, i).slice(0, 7), marks = [];
      xs.forEach(x => x.o.visits.forEach(d => { if (d.slice(0, 7) === m) marks.push([d, 'done', x.o.name + ': visited ' + dmy(d)]); }));
      const made = marks.length;
      // A visit due before the strip begins still has to be seen: it goes in the first month.
      xs.forEach(x => { if (x.due && (x.due.slice(0, 7) === m || (i === 0 && x.due < first))) marks.push([x.due, x.tone, x.o.name + ': ' + (x.left < 0 ? 'was due ' : 'due ') + dmy(x.due)]); });
      const due = marks.length - made;
      return '<div class="mo-mon' + (i === 2 ? ' now' : '') + '"><span class="mo-marks">' + marks.sort((a, b) => a[0].localeCompare(b[0])).map(k => '<i class="mo-mark ' + k[1] + '" title="' + esc(k[2]) + '"></i>').join('') +
        '</span><b>' + MON[+m.slice(5) - 1] + '</b><small>' + (made ? made + ' made' : '') + (made && due ? ', ' : '') + (due ? due + ' due' : '') + '</small></div>';
    }).join('') + '</div>';
  }
  const legend = () => '<div class="ip-legend">' + [['done', 'Visit made'], ['bad', TONE.bad], ['warn', TONE.warn], ['due', TONE.due], ['ok', 'Due later']]
    .map(a => '<span><i class="mo-mark ' + a[0] + '"></i>' + a[1] + '</span>').join('') + '</div>';
  const initials = s => s.split(/\s+/).filter(w => w.length > 1).slice(0, 2).map(w => w[0]).join('').toUpperCase() || s.slice(0, 1);
  function figs(f) {
    return '<dl class="mo-figs">' + [['bad', f.bad, 'Overdue'], ['warn', f.week, 'Due in 7 days'], ['due', f.month, 'Due in 30 days'], ['done', f.visits + '<small> of ' + f.target + '</small>', 'Visits made']]
      .map(a => '<div class="' + a[0] + (a[1] === 0 ? ' zero' : '') + '"><dd>' + a[1] + '</dd><dt>' + a[2] + '</dt></div>').join('') + '</dl>';
  }
  /** The overseer's coloured band: who, which post, which beat. */
  function band(st, mo, p, bs) {
    const nm = nameIn(st, mo, p.id), n = st.offices.filter(o => bs.includes(o.beat)).length;
    const swapped = bs.length === 1 && bs[0] !== mo;
    return '<div class="mo-band"><span class="mo-av" aria-hidden="true">' + esc(initials(nm)) + '</span><div class="mo-who"><p>' + POST[mo] + '</p><h3>' + esc(nm) + '</h3></div>' +
      '<div class="mo-beat"><b>' + beatNames(bs) + '</b><span>' + (bs.length ? n + ' offices' + (swapped ? ', interchanged' : '') : 'in this period') + '</span></div></div>';
  }

  /** The line about the beat fixation, when there is something to say. */
  function notice(st, now) {
    const p = periodOf(now), next = period(shift(p.id, 1)), left = diff(now, next.start), when = left === 1 ? 'tomorrow' : 'in ' + days(left);
    const fix = canFix() ? '<a class="ip-open" href="' + MODULE + '#fix=' : '', btn = id => (fix ? fix + id + '">Fix the beats</a>' : '');
    const who = b => esc(nameIn(st, st.fix[next.id][b], next.id));
    if (left <= 30) return st.fix[next.id]
      ? '<div class="mo-note ok"><span>' + (st.fix[next.id].MO_I === holder(st, 'MO_I', p.id).mo && st.fix[next.id].MO_II === holder(st, 'MO_II', p.id).mo ? 'The beats stay as they are' : 'The beats change ' + when) + ' for ' + next.label + ': ' + who('MO_I') + ' on Beat I, ' + who('MO_II') + ' on Beat II.</span></div>'
      : '<div class="mo-note"><span><b>' + next.label + ' begins ' + when + '.</b> The beats are not fixed yet.</span>' + btn(next.id) + '</div>';
    if (st.fix[p.id]) return '';
    return '<div class="mo-note"><span><b>The beats for ' + p.label + ' are not fixed yet.</b> Shown as last looked after.</span>' + btn(p.id) + '</div>';
  }

  /** The nearest tour programme entry from today on. */
  function nextTour(st, mo, now) {
    return st.programmes.filter(p => p.date >= now && owner(st, p) === mo).sort((a, b) => a.date.localeCompare(b.date))[0];
  }

  // ── Dashboard card on Home ──────────────────────────────────────────
  function panel(st, mo, now) {
    const p = periodOf(now), bs = beatsOf(st, mo, p.id), xs = rows(st, bs, now), t = nextTour(st, mo, now), d = t && diff(now, t.date);
    return '<article class="mo-panel ' + mo + '">' + band(st, mo, p, bs) +
      (bs.length ? figs(figures(xs, p)) + '<div class="mo-next">' + xs.slice(0, 3).map(officeCard).join('') + '</div>' + strip(xs, now) : '<p class="mo-none">No beat to look after in ' + p.label + '.</p>') +
      '<div class="mo-foot"><span>' + (t ? '<b>' + (d === 0 ? 'Today' : d === 1 ? 'Tomorrow' : dmy(t.date)) + ':</b> ' + esc(t.details) : 'No tour programme entered ahead.') + '</span>' +
      '<a class="ip-open" href="' + MODULE + '#' + mo + '">Open dashboard</a></div></article>';
  }
  function headline(xs) {
    const n = t => xs.filter(x => x.tone === t).length, over = n('bad'), week = n('warn');
    if (over) return over + (over === 1 ? ' visit' : ' visits') + ' overdue' + (week ? ', ' + week + ' due within 7 days' : '');
    if (week) return week + (week === 1 ? ' visit' : ' visits') + ' due within 7 days';
    const f = xs.find(x => x.due); return f ? 'Next visit is due in ' + days(f.left) : 'No visits recorded yet';
  }
  const top = (h, sub, xs) => '<div class="ip-home-top"><div class="ip-home-head"><p>' + sub + '</p><h3>' + h + '</h3></div>' +
    (xs ? '<div class="ip-score"><b>' + xs.length + '</b><span>branch<br>offices</span></div>' : '') + '</div>';
  function card(st) {
    const now = today(), xs = rows(st, MOS, now);
    return top(headline(xs), 'Mail Overseer Visits, ' + periodOf(now).label, xs) + notice(st, now) +
      '<div class="mo-pair">' + MOS.map(m => panel(st, m, now)).join('') + '</div>' +
      '<div class="ip-home-foot">' + (st.offline ? '<span>Offline. Showing the last saved copy.</span>' : legend()) + '<a class="ip-open" href="' + MODULE + '">Open Mail Overseers</a></div>';
  }

  /** Draw the card in `host` and keep it current while the page stays open. */
  function mountHome(host) {
    let at = 0, busy = false;
    const canSee = () => !window.CardAccess || CardAccess.canSee('mail-overseers');
    host.classList.add('ip-home', 'mo-home');
    host.innerHTML = top('Loading visits…', 'Mail Overseer Visits');
    const draw = async () => {
      host.hidden = !canSee(); if (host.hidden || busy) return;
      busy = true;
      try { host.innerHTML = card(await load()); at = Date.now(); }
      catch (_) { if (!at) host.innerHTML = top('Visits could not be loaded', 'Mail Overseer Visits') + '<a class="ip-open" href="' + MODULE + '">Open Mail Overseers</a>'; }
      busy = false;
    };
    document.addEventListener('cardaccess:change', () => { host.hidden = !canSee(); if (!at) draw(); });
    document.addEventListener('visibilitychange', () => { if (!document.hidden && Date.now() - at > 60000) draw(); });
    draw();
  }

  return { MOS, POST, SHORT, BEAT, TONE, CYCLE, today, diff, addMonths, dmy, days, esc, period, periodOf, shift, parse, load, holder, beatsOf, beatNames, nameIn, canFix, saveFix, owner,
    look, rows, figures, officeCard, strip, legend, figs, band, notice, panel, headline, top, mountHome };
})();
