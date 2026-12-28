// Shared helpers for the #169 QA re-verification on test (v1.0.1-b923).
// Reuses the #34/#154 helper library; evidence goes to /tmp/qa-b923/qa-169/.
const BASE_LIB = '/private/tmp/qa-34-154/lib.cjs';
const L = require(BASE_LIB);
const fs = require('fs');
const path = require('path');

const EVID = '/private/tmp/qa-b923/qa-169/shots';
fs.mkdirSync(EVID, { recursive: true });
process.env.QA_EVID = EVID;

const TOK_FILE = '/private/tmp/qa-b923/qa-169/tok_padmin.json';

// Login is throttled per minute on the server, so the token is cached on disk
// for 45 minutes (the JWT lives 60). Platform admin credentials come from
// docs/reference/deployment.md at runtime (never hardcoded here).
async function loginPadmin() {
  const hit = (() => {
    try {
      const d = JSON.parse(fs.readFileSync(TOK_FILE, 'utf8'));
      if (Date.now() / 1000 - d.ts < 45 * 60 && d.token && d.user) return d;
    } catch (e) { /* no cache */ }
    return null;
  })();
  if (hit) return { ...hit, cached: true };
  const doc = fs.readFileSync(
    '/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/docs/reference/deployment.md', 'utf8');
  const row = doc.split('\n').find((l) => l.includes('platform_admin'));
  const cells = row.split('|').map((c) => c.trim());
  const identifier = cells[2].match(/`(?:\+86)?(1\d{10})`/)[1];
  const password = cells[3].replace(/`/g, '');
  const res = await fetch(`${L.BASE}/api/v1/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifier, password }),
  });
  const json = await res.json();
  if (!res.ok || !json.data || !json.data.accessToken) {
    throw new Error(`login failed ${res.status} ${JSON.stringify(json)}`);
  }
  const out = { token: json.data.accessToken, user: json.data.user, ts: Date.now() / 1000 };
  fs.writeFileSync(TOK_FILE, JSON.stringify(out));
  return out;
}

module.exports = { ...L, EVID, loginPadmin };
