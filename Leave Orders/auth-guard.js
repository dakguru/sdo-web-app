/*  auth-guard.js  –  Client-side authentication gate for Karur SDO web app
 *  ────────────────────────────────────────────────────────────────────────
 *  Include this script in the <head> of EVERY protected page (before any
 *  other scripts or stylesheets that render content).
 *
 *  On load it checks localStorage for a valid session token. If the session
 *  is missing or expired, it immediately hides the page and redirects to
 *  /login.
 *
 *  Public API  (global `AuthSession`):
 *    AuthSession.user()      → { username, displayName, role } | null
 *    AuthSession.logout()    → clears session & redirects to /login
 *    AuthSession.isAdmin()   → boolean
 *  ────────────────────────────────────────────────────────────────────── */

(function () {
  'use strict';

  const SESSION_KEY  = 'sdo_session';
  const SESSION_TTL  = 7 * 24 * 60 * 60 * 1000;  // 7 days
  const LOGIN_PATH   = '/login';

  function getSession() {
    try {
      const raw = localStorage.getItem(SESSION_KEY);
      if (!raw) return null;
      const s = JSON.parse(raw);
      if (!s || !s.username || !s.ts) return null;
      if (Date.now() - s.ts > SESSION_TTL) {
        localStorage.removeItem(SESSION_KEY);
        return null;
      }
      return s;
    } catch (_) {
      return null;
    }
  }

  // ── Gate: hide page + redirect if no session ──────────────────
  const session = getSession();
  if (!session) {
    // Hide everything instantly to prevent flash of protected content
    document.documentElement.style.visibility = 'hidden';
    document.documentElement.style.opacity = '0';
    window.location.replace(LOGIN_PATH);
    // Halt script execution on this page
    throw new Error('[auth-guard] No valid session — redirecting to login.');
  }

  // ── Card access (which homepage modules this user may open) ───
  // An Admin picks the cards per user on /user-management. The list lives
  // in app_prefs under key "card_access.<username>" as a JSON array of the
  // keys below. No row = every card (how it always was). ADMIN accounts
  // always see every card, so an admin can never lock themselves out.
  const CARDS = [
    { key: 'quiz',          icon: '🎓', title: 'Employee Quiz & Assessment', paths: [] },
    { key: 'leave-orders',  icon: '📋', title: 'Leave Orders',               paths: ['/leave-orders', '/leave-orders/index.html'] },
    { key: 'employees',     icon: '👥', title: 'Employee Directory',         paths: ['/employees', '/leave-orders/employees.html'] },
    { key: 'phone-directory', icon: '📞', title: 'Phone Directory',          paths: ['/phone-directory', '/leave-orders/phone-directory.html'] },
    { key: 'mail-overseers', icon: '🗺', title: 'Mail Overseers',            paths: ['/mail-overseers', '/leave-orders/mo-beats.html'] },
    { key: 'performance',   icon: '🏅', title: 'Delivery Performance',       paths: ['/performance', '/leave-orders/performance.html'] },
    { key: 'deliveryareas', icon: '📮', title: 'Beats & Delivery Areas',     paths: [] },
    { key: 'locality',      icon: '📍', title: 'PIN Code & Locality Directory', paths: [] },
    { key: 'locality-android', icon: '📲', title: 'PIN Directory Android App', paths: [] },
    { key: 'sanctioned-posts', icon: '📋', title: 'Sanctioned & Working',    paths: ['/sanctioned-posts', '/leave-orders/sanctioned-posts.html'] },
    { key: 'office-management', icon: '🏤', title: 'Office Management',      paths: ['/office-management', '/leave-orders/office-management.html'] },
    { key: 'arrangements',  icon: '🔄', title: 'Temporary Arrangements',     paths: ['/arrangements', '/leave-orders/arrangements.html'] },
    { key: 'ir-builder',    icon: '📝', title: 'Inspection Reports',         paths: ['/ir-builder', '/ir-builder/', '/ir-builder/index.html'] },
    { key: 'inspection-programme', icon: '🧭', title: 'ASP Inspection Programme 2027', paths: ['/inspection-programme', '/leave-orders/inspection-programme.html'] },
    { key: 'ir-library',    icon: '📚', title: 'IR / VR Library',            paths: ['/ir-library', '/leave-orders/ir-library.html'] },
    { key: 'high-value-memos', icon: '💰', title: 'High Value Memos',        paths: ['/high-value-memos', '/leave-orders/hmvm.html'] },
    { key: 'verification',  icon: '🛡️', title: 'Verification',              paths: ['/verification', '/leave-orders/verification.html'] },
    { key: 'cent-percent-verification', icon: '✅', title: 'Cent Percent Verification', paths: ['/cent-percent-verification', '/leave-orders/cpv.html'] },
    { key: 'sb-46',         icon: '📮', title: 'SB-46 Notice Management',    paths: ['/sb-46', '/leave-orders/sb46.html'] },
    { key: 'birthdays',     icon: '🎂', title: 'Staff Birthdays',            paths: ['/birthdays', '/leave-orders/birthdays.html'] },
    { key: 'retirements',   icon: '🎉', title: 'Retirements & Discharges',   paths: ['/retirements', '/leave-orders/retirements.html'] },
    { key: 'address-labels', icon: '🏷️', title: 'Address Labels',           paths: ['/address-labels', '/leave-orders/address-labels.html'] },
    { key: 'test-letters',  icon: '✉️', title: 'Test Letters',               paths: ['/test-letters', '/leave-orders/test-letters.html'] },
    { key: 'format-corrector', icon: '🪄', title: 'Alignment / Format Corrector', paths: ['/format-corrector', '/leave-orders/format-corrector.html'] }
  ];
  const PREF_PREFIX = 'card_access.';

  function normRole(r) { return String(r || '').toUpperCase().replace(/[^A-Z]/g, ''); }

  /** Parse a stored app_prefs value → array of keys, or null (= all cards). */
  function parseCards(value) {
    if (value == null || value === '') return null;
    try {
      const v = typeof value === 'string' ? JSON.parse(value) : value;
      return Array.isArray(v) ? v.map(String) : null;
    } catch (_) { return null; }
  }

  function canSee(s, key) {
    if (!s) return false;
    if (normRole(s.role) === 'ADMIN') return true;
    if (!Array.isArray(s.cards)) return true;
    return s.cards.indexOf(key) >= 0;
  }

  function cardForPath(pathname) {
    const p = String(pathname || '').toLowerCase().replace(/\/+$/, '') || '/';
    for (const c of CARDS) {
      for (const cp of c.paths) {
        const q = cp.toLowerCase().replace(/\/+$/, '');
        if (p === q) return c.key;
      }
    }
    return null;
  }

  function denyAndGoHome(key) {
    document.documentElement.style.visibility = 'hidden';
    window.location.replace('/?noaccess=' + encodeURIComponent(key));
  }

  // Gate this page with the cached list (instant, no flash) …
  const pageCard = cardForPath(location.pathname);
  if (pageCard && !canSee(session, pageCard)) {
    denyAndGoHome(pageCard);
    throw new Error('[auth-guard] No access to "' + pageCard + '" — redirecting home.');
  }

  // … then refresh the list from the cloud so changes made by the Admin
  // take effect without the user signing out.
  function refreshCards() {
    const s = getSession();
    if (!s || normRole(s.role) === 'ADMIN') return Promise.resolve(s);
    // supabase-sync.js declares `const SB` (global lexical, not on window).
    const sb = (typeof SB !== 'undefined') ? SB : null;
    if (!sb || typeof sb.select !== 'function') return Promise.resolve(s);
    return sb.select('app_prefs', 'key=eq.' + encodeURIComponent(PREF_PREFIX + String(s.username).toLowerCase()) + '&select=value')
      .then(function (rows) {
        const cur = getSession();
        if (!cur) return null;
        cur.cards = rows && rows.length ? parseCards(rows[0].value) : null;
        localStorage.setItem(SESSION_KEY, JSON.stringify(cur));
        if (pageCard && !canSee(cur, pageCard)) denyAndGoHome(pageCard);
        document.dispatchEvent(new CustomEvent('cardaccess:change', { detail: { cards: cur.cards } }));
        return cur;
      })
      .catch(function () { return getSession(); });
  }
  window.addEventListener('DOMContentLoaded', refreshCards);

  window.CardAccess = {
    CARDS: CARDS,
    PREF_PREFIX: PREF_PREFIX,
    parse: parseCards,
    /** True if the signed-in user may see/open the card with this key. */
    canSee: function (key) { return canSee(getSession(), key); },
    /** The cached list of allowed keys, or null for "all cards". */
    allowed: function () { const s = getSession(); return s && normRole(s.role) !== 'ADMIN' && Array.isArray(s.cards) ? s.cards.slice() : null; },
    refresh: refreshCards
  };

  // ── Public helper ─────────────────────────────────────────────
  window.AuthSession = {
    /** Returns the logged-in user object, or null. */
    user: function () {
      const s = getSession();
      return s ? { username: s.username, displayName: s.displayName, role: s.role } : null;
    },

    /** Returns true if the current user has the ADMIN role. */
    isAdmin: function () {
      const s = getSession();
      return s ? s.role === 'ADMIN' : false;
    },

    /** Clears the session and redirects to the login page. */
    logout: function () {
      localStorage.removeItem(SESSION_KEY);
      window.location.replace(LOGIN_PATH);
    }
  };
})();
