// Step 0: login + API baseline for the #169 re-verification (read-only).
const L = require('./lib169.cjs');
const fs = require('fs');

(async () => {
  const auth = await L.loginPadmin();
  console.log('login ok, cached=', !!auth.cached, 'role=', auth.user && auth.user.role,
    'tokenTail=', auth.token.slice(-8));

  // Page 1 exactly as the default page loads it (20 rows) — the display
  // expectation for item 1 is derived from these occurredAt values.
  const p1 = await L.apiGet(auth.token, '/admin/audit-logs?page=1&pageSize=20');
  const p200 = await L.apiGet(auth.token, '/admin/audit-logs?page=1&pageSize=200');
  const out = {
    startedAt: new Date().toISOString(),
    loginRole: auth.user && auth.user.role,
    page1: { status: p1.status, total: p1.json.data.total, items: p1.json.data.items },
    page200: { status: p200.status, total: p200.json.data.total },
    actionsInData: [...new Set(p200.json.data.items.map((i) => i.action))].sort(),
  };
  // Expected zh display for the first rows (browser tz = Asia/Shanghai, +8h;
  // platform admin has no farm override, so the device offset applies).
  const fmt = (iso, offMin) => {
    const t = new Date(iso).getTime();
    const d = new Date(t + offMin * 60000);
    const p = (n) => String(n).padStart(2, '0');
    return `${d.getUTCFullYear()}-${p(d.getUTCMonth() + 1)}-${p(d.getUTCDate())} ${p(d.getUTCHours())}:${p(d.getUTCMinutes())}`;
  };
  out.expectedDisplayUtc8 = p1.json.data.items.slice(0, 5).map((i) => ({
    occurredAt: i.occurredAt, expect: fmt(i.occurredAt, 480), rawWall: i.occurredAt.slice(0, 16).replace('T', ' '),
  }));
  fs.writeFileSync('/private/tmp/qa-b923/qa-169/shots/169-baseline.json', JSON.stringify(out, null, 1));
  console.log('total=', out.page1.total, 'page1Rows=', out.page1.items.length);
  console.log('expectedDisplayUtc8=', JSON.stringify(out.expectedDisplayUtc8, null, 1));
  console.log('actionsInData=', JSON.stringify(out.actionsInData));
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
