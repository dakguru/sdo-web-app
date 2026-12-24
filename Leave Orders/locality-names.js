/* locality-names.js — how a PIN Directory name is written, shared by
 * /locality (locality.html) and the staff data collection page (/locality/data).
 *   LocNames.tidy(name)                 "Vip nagar ,Athur" → "VIP Nagar, Athur"
 *   LocNames.withPlace(name, office, isPlace)
 *                                       addressee + its place: "Library" → "Library, Paluvanji"
 *     isPlace(text) → true when the text is a known village / area (optional)
 * Pure functions; each page keeps its own copies of clean / key / phon, so they are repeated here. */
window.LocNames = (function(){
const clean = v => (v == null ? '' : String(v)).replace(/\s+/g, ' ').trim();
const key = s => clean(s).toLowerCase().replace(/\(lb\)/g, '').replace(/[^a-z0-9]+/g, '');
function phon(s){
  let k = key(s).replace(/[0-9]/g, '');
  return k.replace(/zh/g,'l').replace(/th/g,'t').replace(/dh/g,'d').replace(/sh/g,'s').replace(/ch/g,'c')
    .replace(/w/g,'v').replace(/y/g,'i').replace(/ee/g,'i').replace(/oo/g,'u').replace(/aa/g,'a')
    .replace(/ph/g,'p').replace(/kh/g,'k').replace(/gh/g,'g').replace(/bh/g,'b')
    .replace(/(.)\1+/g,'$1').replace(/ai/g,'a').replace(/ei/g,'e')
    // common Tamil place-name spelling variants
    .replace(/pudur|puthur|pudhur|putur/g,'putur').replace(/palaiyam|palayam|palaym/g,'palayam')
    .replace(/pati$/,'pati').replace(/kovil|koil/g,'kovil').replace(/nur$|noor$/,'nur');
}
const rvSim = (a, b) => { a = phon(a); b = phon(b); return 1 - rvLev(a, b) / Math.max(a.length, b.length, 1); };
function rvLev(a, b){
  if (a === b) return 0; if (!a.length) return b.length; if (!b.length) return a.length;
  let p = Array.from({length:b.length + 1}, (_, i) => i);
  for (let i = 1; i <= a.length; i++){ const c = [i]; for (let j = 1; j <= b.length; j++) c[j] = Math.min(p[j] + 1, c[j-1] + 1, p[j-1] + (a[i-1] === b[j-1] ? 0 : 1)); p = c; }
  return p[b.length];
}
// sound-alike key that keeps the numbers: "9th Cross" and "10th Cross" are different places
const rvPh = s => phon(s) + '#' + (key(s).match(/\d+/g) || []).join('.');
// Auto-correct how a name is written: "Vip Nagar" → "VIP Nagar", "Mgr nagar" → "MGR Nagar", "School ,Athur" → "School, Athur".
const RV_ACR = new Set('VIP MGR VOC KK KMC KVB TNEB EB PACCS PACS PHC GH NH LIC SBI IOB ICICI HDFC IDFC UCO IOCL BPCL HPCL BSNL TNPL VAO PWD RTO ADW GHSS HSS PUMS PUPS CSI RC ESI ITI TVS TNSTC SIPCOT AP KG KR KP KN RS SKS NKN AKC LRG LGB PKG VKG KGB OKR VGB SNM MLA AWPS NCPM NSK BC CAK AK APR AVP VMG TNHB CBCID SBCID IDC NDC KVSS OMYA SF CF MM TRD ATM ICDS BDO DEO CEO DSP SP TV KPR SRM SRV VKA'.split(' '));
const RV_KEEP = new Set(['st','rd','dr','mr','mrs','ms','smt','nr','pvt','ltd','bldg','mkt','extn','thru','hr','jn','sr','jr','crs','strt','opp','bhd','nxt','km','kms','sqr']);
const RV_SMALL = new Set(['of','and','the','for','to','in','at','on','by','or','near']);
function rvTidy(s){
  s = clean(s).replace(/\s+([,.;:)])/g, '$1').replace(/([,;])(?=[A-Za-z0-9])/g, '$1 ').replace(/\(\s+/g, '(').replace(/[\s,;:\-]+$/, '')
    .replace(/([a-z]{3,})\.$/i, '$1').replace(/\s+/g, ' ');
  // written all in capitals: start from lower case (initials come back from the list)
  if (/[A-Z]{3}/.test(s) && s === s.toUpperCase()) s = s.toLowerCase();
  let first = true;
  return s.replace(/[A-Za-z]+/g, (w, at) => {
    const prev = s.charAt(at - 1), isFirst = first; first = false;
    if (/\d/.test(prev) && /^(st|nd|rd|th)$/i.test(w)) return w.toLowerCase();       // 1st, 2nd
    if (prev === "'" ) return w;                                                       // St.Joseph's
    const U = w.toUpperCase(), lo = w.toLowerCase();
    if (RV_ACR.has(U)) return U;
    if (w === lo || (w.length > 1 && w === U && w.length > 5) || /^[A-Z]?[a-z]+[A-Z]/.test(w)){
      if (!isFirst && RV_SMALL.has(lo)) return lo;
      // vowel-less short words are initials: "Kvb" → "KVB" (but keep St, Rd, Pvt, Ltd…)
      if (w.length >= 2 && w.length <= 4 && !/[aeiouy]/i.test(w) && !RV_KEEP.has(lo)) return U;
      return w === U && w.length <= 5 ? w : lo.charAt(0).toUpperCase() + lo.slice(1);
    }
    if (/^[A-Z][a-z]+$/.test(w) && w.length >= 2 && w.length <= 4 && !/[aeiouy]/i.test(w) && !RV_KEEP.has(lo)) return U;
    return w;
  });
}
const RV_FIRM = /\b(schools?|college|universit\w*|society|socity|bank|temples?|kovil|koil|church\w*|mosque|masjid|darga|offices?|hospital|clinic|medicals?|pharmacy|mills?|tex|textiles?|traders?|trading|company|industr\w*|enterprises?|agenc\w*|stores?|shops?|hall|mahal|hotels?|restaurants?|hostels?|centre|center|station|substation|paccs|pacs|cooperative|co-?operative|coperative|depot|factory|ltd|limited|pvt|private|corporation|board|union|panchayath?|vao|ang[ae]n[wv]+adi|balvadi|balwadi|police|court|library|bunk|petrol|fuels?|motors?|garage|metals?|bricks|blocks|packers|packag\w*|process(ing)?|unit|coach|services?|sales|trust|sangam|convent|matric\w*|academy|institut\w*|polytechnic|iti|lodge|theat(re|er)|bakery|kalyana|marriage|godown|warehouse|plant|farms?|dairy|milk|bsnl|tneb|tnpl|ration|veterinary|phc|ghss|hss|pups|adw|kvb|sbi|iob|icici|hdfc|axis|lic|construction|shelter|showroom|agro|spinning|weaving|exports?|imports?|fashions?|home|residency|apartments?|church|mutt|ashram|seminary|nursery|creche|quarters|camp|tower|complex|plaza|mall|market|bazaar|gas|lpg|cinemas?|works|workshop|press|printers|studio|cable|finance|chit|fund|insurance|courier|transports?|travels|logistics|hardwares?|electricals?|electronics|furniture|jewel\w*|gold|silks?|sarees?|readymades?|tailors?|steels?|cements?|timber|saw|rice|oil|flour|sugar|cotton|yarn|tiles|granites?|quarry|crusher|blue|hollow|hallow|bus|lorry|auto|tractors?|lubricators?|mission|foundation|hr|sec|middle|primary|elementary|higher|government|govt|panchayatunion|commission\w*|director|inspector|disability|welfare|agriculture|agricultural|horticulture|cooperatives?|credit|teachers?|pension\w*|pums|pups|mines|packs|chits|grama|educational|statistics|resource|development|ccc|dam|gh|mobiles?|dairies|polymers?|chamber|committee|market\w*|pues|churuch|apartments?|mandapam|cooperative|sosaity)\b/i;
const RV_GENERIC = /\b(the|of|and|for|in|at|a|an|govt|government|panchayat|panchayath|union|primary|middle|high|higher|secondary|elementary|aided|school|schools|hr|sec|girls|boys|matric|matriculation|cooperative|co|operative|coperative|credit|society|socity|agricultural|agriculture|bank|office|offices|vao|health|centre|center|sub|post|temple|church|mosque|hostel|social|justice|veterinary|hospital|anganvadi|anganwadi|ration|shop|library|police|station|milk|producers|adw|pups|ghss|hss|phc|paccs|pacs|tneb|eb|assistant|director|inspector|staff|teachers|for|new|old|main|branch|primaryschool)\b/gi;
// Addressee names carry their place: "Panchayat Office" under Mayanur S.O → "Panchayat Office, Mayanur".
const rvPlaceOf = o => o ? clean(String(o.n).replace(/\s*\([^)]*\)\s*/g, ' ').replace(/\b[HSB]\.?\s?O\.?\s*$/i, '')) : '';
const RV_PLACE_END = /(pa[td]{1,2}[iy]|patty|palayam|palaiyam|pudur|puthur|pudhur|puram|nallur|kurichi|kurichy|kulam|kottai|medu|valasu|chatram|chathiram|pettai|kadu|malai|thurai|mangalam|samudram|nagar|nagaram|ur|oor|vadi|vasal|vayal|pakkam|kalam|kovil|koil|thottam|thoppu|pallam|pallai)$/i;
function rvHasPlace(nm, o, isPlace){
  const words = clean(nm).replace(/[^A-Za-z0-9 ]/g, ' ').split(/\s+/).filter(Boolean);
  const plain = words.filter(w => !RV_FIRM.test(w) && w.replace(RV_GENERIC, '') !== '');
  const op = rvPlaceOf(o);
  // the office's own place, or a distinctive word of it ("Puliyur" for Puliyur Cement Factory)
  if (op && plain.length && (phon(plain.join(' ')).includes(phon(op)) || rvSim(plain.join(' '), op) >= 0.8)) return true;
  if (op && op.split(/\s+/).some(w => w.length >= 5 && !RV_FIRM.test(w) && plain.some(p => phon(p) === phon(w)))) return true;
  for (let n = 3; n >= 1; n--) for (let i = 0; i + n <= plain.length; i++){
    const g = plain.slice(i, i + n).join(' '), gk = key(g);
    if (gk.length < 5) continue;
    if (gk.length >= 6 && RV_PLACE_END.test(gk)) return true;                     // "...patti", "...palayam"
    if (isPlace && isPlace(g)) return true;                                        // a known village / area
  }
  return false;
}
// One spelling for the commonest village ending: "Chinnagoundampaty" / "Arthampatty" → "-patti".
const rvSpell = nm => clean(nm).replace(/(patty|paty|pety|pattty)\b/gi, m => m.charAt(0) === 'P' ? 'Patti' : 'patti');
const rvArea = nm => rvSpell(rvTidy(nm));
function rvWithPlace(nm, o, isPlace){
  const op = rvPlaceOf(o);
  nm = rvArea(nm);
  return !op || rvHasPlace(nm, o, isPlace) ? nm : nm + ', ' + op;
}
// What stops an entry at the door (staff data collection): only mistakes that are never right.
function rvEntryProblem(nm, firm){
  nm = clean(nm);
  if (/[^\x00-\x7F]/.test(nm)) return 'Type the name in English letters only.';
  if (/\d\s*(?:[,'&]|and)\s*\d|\b\d+\s*(?:to|-)\s*\d+\s*(?:st|nd|rd|th)?\s*cross/i.test(nm)) return 'Several crosses / parts in one entry — add each one separately (e.g. "Gandhi Nagar 1st Cross", then "Gandhi Nagar 2nd Cross").';
  if (/\d+\s*\/\s*\d*|\bhouse\b|\bd\.?\s?no\b|\bdoor\b|\bplot\b|\d{3,}\s*to\s*\d+/i.test(nm)) return 'Leave out door / house numbers — type the area name only.';
  const seps = (nm.match(/[,&;+]/g) || []).length;
  if (firm){
    if (seps >= 1 && nm.split(/[,&;+]|\band\b/i).filter(p => RV_FIRM.test(p)).length >= 2) return 'Several addressees in one entry — add each one separately.';
  } else if (seps >= 2 || /&|[A-Za-z]\s*\/\s*[A-Za-z]/.test(nm)) return 'Several places in one entry — add each one separately.';
  return '';
}
// An entry sent as an area that is really an addressee (school, bank, office, temple…) — it is published as one.
// Names that end like an area ("LIC Colony", "KVB Gayathri Nagar") stay areas.
const RV_AREA_END = /\b(nagar|colony|layout|lay out|street|extension|extn|road|salai|garden|gardens|city|avenue|enclave|park|cross|puram|pudur|puthur|patti|patty|palayam|kadu|medu|valasu|thottam|kalam|kulam|ur)\.?\s*(\d+(st|nd|rd|th)?\s*(cross|street)?)?$/i;
const RV_AREA_WORD = /\b(street|nagar|colony|layout|lay out|theru|road|salai|veedhi|extension|extn|garden|gardens|avenue|enclave|cross|park)\b/i;
// a village name after the institution still makes an addressee: "Govt Primary School Kannipatti"
const rvLooksFirm = nm => { nm = clean(nm); if (!RV_FIRM.test(nm) || RV_AREA_WORD.test(nm)) return false; const head = nm.replace(/[\s,\-]*\S+$/, ''); return !RV_AREA_END.test(nm) || (/\s/.test(head) && RV_FIRM.test(head)); };
return { looksFirm: rvLooksFirm, AREA_END: RV_AREA_END, tidy: rvTidy, spell: rvSpell, area: rvArea, placeOf: rvPlaceOf, hasPlace: rvHasPlace, withPlace: rvWithPlace, entryProblem: rvEntryProblem, FIRM: RV_FIRM, GENERIC: RV_GENERIC, ACR: RV_ACR };
})();
