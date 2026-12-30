/*  thermal.js — shared by the public form /thermal (thermal.html) and the Admin
 *  report /thermal/admin (thermal-admin.html). Needs supabase-sync.js first.
 */
window.Thermal = (function () {
  'use strict';
  const TABLE = 'app_thermal_printers';
  const s = v => (v == null ? '' : String(v)).trim();

  /** Branch Offices of Karur Sub Division, from the live Office Master. */
  async function offices() {
    const ds = await SB.getDataset('OFFICES');
    const list = ((ds && ds.data) || [])
      .filter(o => s(o.office_type).toUpperCase() === 'BPO' && s(o.sub_division).toLowerCase() === 'karur')
      .map(o => ({ id: s(o.office_id), name: s(o.office_name), so: s(o.so_name) }))
      .sort((a, b) => a.name.localeCompare(b.name));
    if (!list.length) throw new Error('Office Master has no Karur B.Os');
    return list;
  }

  function rows(officeId) {
    return SB.select(TABLE, 'select=*' + (officeId ? '&office_id=eq.' + encodeURIComponent(officeId) : ''));
  }

  /** Every B.O with its submitted row (r) or null when pending. */
  function merge(offs, rs) {
    const by = new Map(rs.map(r => [r.office_id, r]));
    return offs.map(o => Object.assign({ r: by.get(o.id) || null }, o));
  }

  /** Sums; `rolls` is the average over submitted B.Os that have a printer. */
  function totals(list) {
    const done = list.filter(x => x.r).map(x => x.r);
    const sum = (a, k) => a.reduce((t, r) => t + Number(r[k]), 0);
    const having = done.filter(r => r.supplied > 0);
    const t = { offices: list.length, done: done.length };
    ['supplied', 'working', 'not_working', 'faulty_not_used'].forEach(k => { t[k] = sum(done, k); });
    t.ippb = done.filter(r => r.ippb_given).length;
    t.rolls = having.length ? Math.round(sum(having, 'rolls_per_month') / having.length * 10) / 10 : 0;
    return t;
  }

  const p2 = n => String(n).padStart(2, '0');
  const dmy = d => p2(d.getDate()) + '.' + p2(d.getMonth() + 1) + '.' + d.getFullYear();
  const today = () => dmy(new Date());
  function when(ms) { const d = new Date(Number(ms)); return dmy(d) + ' ' + p2(d.getHours()) + ':' + p2(d.getMinutes()); }

  /** Answers of one row as text; '-' where the question did not apply. */
  function answers(r) {
    const yn = b => (b ? 'Yes' : 'No'), has = r.supplied > 0, down = has && !r.working;
    return [yn(has), has ? yn(r.working) : '-', down ? yn(r.ippb_given) : '-',
      r.ippb_date ? r.ippb_date.split('-').reverse().join('.') : '-', has ? Number(r.rolls_per_month) : '-'];
  }

  const title = () => 'Details of Thermal Printers supplied to BOs as on date ' + today();

  /** The Divisional Office's own file (thermal-template.xlsx, already loaded in wb)
   *  with the date and the Karur row filled in; the other rows stay as they are. */
  function fillFormat(wb, t) {
    const ws = wb.worksheets[0];
    let row = null;
    ws.eachRow(r => { if (s(r.getCell(2).value).toLowerCase() === 'karur') row = r; });
    if (!row) throw new Error('Karur row not found in thermal-template.xlsx');
    const pending = t.offices - t.done;
    ws.getCell('A1').value = title();
    [t.offices, t.supplied, t.working, t.not_working, t.faulty_not_used, t.rolls, pending ? pending + ' BOs yet to report' : '']
      .forEach((v, i) => { row.getCell(i + 3).value = v; });
    row.getCell(9).alignment = { wrapText: true };
    if (pending) row.height = 37.5; // two lines of remarks
    return wb;
  }

  /** Every B.O with its answers. */
  function boWise(wb, list, t) {
    const ws = sheet('BO wise', ['Sl.No', 'Name of the BO', 'Account Office', 'Thermal Printer supplied', 'Working', 'Given to IPPB for repair',
      'Date given to IPPB', 'Average no.of rolls used per Month', 'Remarks', 'Name of the BPM', 'Submitted on'],
      [8, 26, 26, 16, 12, 16, 16, 18, 36, 24, 18],
      list.map((x, i) => [i + 1, x.name, x.so].concat(x.r
        ? answers(x.r).concat(x.r.remarks, x.r.submitted_by, when(x.r.updated_at_ms))
        : ['', '', '', '', '', 'Not submitted', '', ''])));
    style(ws.addRow(['', 'Total (Yes)', '', t.supplied, t.working, t.ippb, '', t.rolls + ' (average)', '', '', '']), true);
    return wb;

    function sheet(name, head, widths, data) {
      const w = wb.addWorksheet(name, {
        views: [{ state: 'frozen', ySplit: 2 }],
        pageSetup: { paperSize: 9, orientation: 'landscape', fitToPage: true, fitToWidth: 1, fitToHeight: 0, printTitlesRow: '1:2' }
      });
      widths.forEach((n, i) => { w.getColumn(i + 1).width = n; });
      style(w.addRow([title()]), true);
      w.mergeCells(1, 1, 1, head.length);
      w.getCell(1, 1).alignment = { horizontal: 'center', vertical: 'middle' };
      w.getRow(1).height = 24;
      style(w.addRow(head), true);
      data.forEach(r => style(w.addRow(r), false));
      return w;
    }
    function style(row, bold) {
      const edge = { style: 'thin' };
      row.eachCell({ includeEmpty: true }, c => {
        c.font = { name: 'Calibri', size: 11, bold: bold };
        c.border = { top: edge, left: edge, bottom: edge, right: edge };
        c.alignment = { wrapText: true, vertical: 'middle', horizontal: typeof c.value === 'number' ? 'center' : 'left' };
      });
    }
  }

  return { TABLE, offices, rows, merge, totals, answers, today, when, fillFormat, boWise };
})();
