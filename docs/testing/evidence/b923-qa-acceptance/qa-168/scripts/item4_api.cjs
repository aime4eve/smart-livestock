// Issue #168 item 4 — disabled-worker token must be cut off from farm 1.
// Worker seed account (userId 4) holds a DISABLED farm-1 membership row.
// 5 farm-1 read endpoints + mark-read/dismiss (nonexistent alert id 99999999,
// so no data can change even if the gate leaked) must all be 403 with
// "无权访问该牧场"; the owner token must still get 200 on the same reads.
// Sanity: the worker token still reads its own farm 2 (farm-specific gate).
const L = require('/tmp/qa-34-154/lib.cjs');

const READS = [
  '/farms/1/alerts/summary',
  '/farms/1/alerts/workbench?bucket=all&page=1&pageSize=20',
  '/farms/1/sites',
  '/farms/1/fences',
  '/farms/1/ranch-overview',
];

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test', item: '#168-4 disabled worker token' };
  const owner = await L.apiLogin('owner');
  const worker = await L.apiLogin('worker');
  out.tokens = { ownerStatus: owner.status, workerStatus: worker.status, workerUserId: worker.user && worker.user.id };

  out.workerFarm1 = [];
  for (const p of READS) {
    const zh = await L.apiGet(worker.token, p, 'zh');
    const en = await L.apiGet(worker.token, p, 'en');
    const row = {
      path: p,
      statusZh: zh.status,
      messageZh: zh.json && zh.json.message,
      code: zh.json && zh.json.code,
      statusEn: en.status,
      messageEn: en.json && en.json.message,
    };
    out.workerFarm1.push(row);
    console.log('worker', p, JSON.stringify(row));
  }

  out.workerFarm1Writes = [];
  for (const p of ['/farms/1/alerts/99999999/read', '/farms/1/alerts/99999999/dismiss']) {
    const resp = await fetch(`${L.BASE}/api/v1${p}`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${worker.token}`, 'Accept-Language': 'zh', 'Content-Type': 'application/json' },
      body: '{}',
    });
    const j = await resp.json().catch(() => null);
    const row = { path: `POST ${p}`, status: resp.status, message: j && j.message, code: j && j.code };
    out.workerFarm1Writes.push(row);
    console.log('worker write', JSON.stringify(row));
  }

  out.ownerFarm1 = [];
  for (const p of READS) {
    const r = await L.apiGet(owner.token, p, 'zh');
    const d = r.json && r.json.data;
    const row = {
      path: p,
      status: r.status,
      shape: d === undefined || d === null ? null : Array.isArray(d) ? `array(${d.length})` : typeof d === 'object' ? `object(${Object.keys(d).slice(0, 6).join(',')})` : typeof d,
      sample: d && typeof d === 'object' && !Array.isArray(d) && d.active ? { activeTotal: d.active.total, critical: d.active.critical } : undefined,
    };
    out.ownerFarm1.push(row);
    console.log('owner', p, JSON.stringify(row));
  }

  // sanity: worker token still reads its own farm 2
  const w2 = await L.apiGet(worker.token, '/farms/2/alerts/summary', 'zh');
  out.workerFarm2Sanity = { path: '/farms/2/alerts/summary', status: w2.status, activeTotal: w2.json && w2.json.data && w2.json.data.active && w2.json.data.active.total };
  console.log('worker farm2 sanity', JSON.stringify(out.workerFarm2Sanity));

  // verdicts
  out.verdict = {
    workerFarm1All403: out.workerFarm1.every((r) => r.statusZh === 403 && r.statusEn === 403),
    workerFarm1MessageZh: out.workerFarm1.every((r) => (r.messageZh || '').includes('无权访问该牧场')),
    workerWrites403: out.workerFarm1Writes.every((r) => r.status === 403),
    ownerFarm1All200: out.ownerFarm1.every((r) => r.status === 200),
    workerFarm2Still200: out.workerFarm2Sanity.status === 200,
  };
  out.finishedAt = new Date().toISOString();
  console.log('VERDICT', JSON.stringify(out.verdict));
  console.log('SAVED', L.saveJson('168-item4-worker-token-403', out));
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
