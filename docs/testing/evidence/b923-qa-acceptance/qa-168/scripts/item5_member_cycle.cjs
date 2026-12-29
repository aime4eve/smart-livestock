// Issue #168 item 5 — re-add a removed (DISABLED) worker to farm 1 via
// POST /farms/1/members. Sequence:
//   before-state snapshot (API + kept in JSON)
//   1. owner POST {userId:4, role:"WORKER"}        -> expect 201
//   2. worker GET /farms/1/alerts/summary          -> expect 200
//      worker GET /farms/1/sites                   -> expect 200 (2 sites)
//   3. owner POST same body again                  -> expect 409 (duplicate ACTIVE)
//   restore baseline:
//   4. owner DELETE /farms/1/members/4             -> expect 200
//   5. worker GET /farms/1/alerts/summary          -> expect 403 again
//   6. owner GET /farms/1/members                  -> no row for user 4 (same as before)
//      (DB row back to DISABLED is verified separately via read-only psql)
const L = require('/tmp/qa-34-154/lib.cjs');

async function post(token, p, body, lang) {
  const res = await fetch(`${L.BASE}/api/v1${p}`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'Accept-Language': lang || 'zh' },
    body: JSON.stringify(body),
  });
  const text = await res.text();
  try { return { status: res.status, json: JSON.parse(text) }; } catch (e) { return { status: res.status, text }; }
}
async function del(token, p, lang) {
  const res = await fetch(`${L.BASE}/api/v1${p}`, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${token}`, 'Accept-Language': lang || 'zh' },
  });
  const text = await res.text();
  try { return { status: res.status, json: JSON.parse(text) }; } catch (e) { return { status: res.status, text }; }
}

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test', item: '#168-5 re-add disabled worker to farm 1', workerUserId: 4 };
  const owner = await L.apiLogin('owner');
  const worker = await L.apiLogin('worker');

  // before-state: member list (DISABLED rows filtered by design -> no user 4)
  const beforeList = await L.apiGet(owner.token, '/farms/1/members');
  out.before = {
    memberListStatus: beforeList.status,
    memberUserIds: (beforeList.json.data.items || []).map((m) => m.userId),
    workerFarm1Summary: (await L.apiGet(worker.token, '/farms/1/alerts/summary')).status,
  };
  console.log('before', JSON.stringify(out.before));

  // 1. re-add -> 201
  out.add1 = await post(owner.token, '/farms/1/members', { userId: 4, role: 'WORKER' }, 'zh');
  out.add1 = { status: out.add1.status, body: out.add1.json };
  console.log('POST members ->', out.add1.status, JSON.stringify(out.add1.body));

  // 2. worker reads farm 1 -> 200
  out.workerAfterAdd = {
    summary: (await L.apiGet(worker.token, '/farms/1/alerts/summary', 'zh')),
    sites: (await L.apiGet(worker.token, '/farms/1/sites', 'zh')),
  };
  out.workerAfterAdd = {
    summaryStatus: out.workerAfterAdd.summary.status,
    summaryActiveTotal: out.workerAfterAdd.summary.json && out.workerAfterAdd.summary.json.data && out.workerAfterAdd.summary.json.data.active && out.workerAfterAdd.summary.json.data.active.total,
    sitesStatus: out.workerAfterAdd.sites.status,
    sitesCount: Array.isArray(out.workerAfterAdd.sites.json && out.workerAfterAdd.sites.json.data) ? out.workerAfterAdd.sites.json.data.length : null,
  };
  console.log('worker after add', JSON.stringify(out.workerAfterAdd));

  // member list now contains user 4 ACTIVE
  const midList = await L.apiGet(owner.token, '/farms/1/members');
  out.memberListWhileActive = {
    status: midList.status,
    workerRow: (midList.json.data.items || []).find((m) => m.userId === 4) || null,
  };
  console.log('members while active', JSON.stringify(out.memberListWhileActive));

  // 3. duplicate add -> 409
  out.add2 = await post(owner.token, '/farms/1/members', { userId: 4, role: 'WORKER' }, 'zh');
  out.add2 = { status: out.add2.status, message: out.add2.json && out.add2.json.message, code: out.add2.json && out.add2.json.code };
  console.log('POST members again ->', JSON.stringify(out.add2));

  // 4. restore: remove -> 200
  out.remove = await del(owner.token, '/farms/1/members/4', 'zh');
  out.remove = { status: out.remove.status, body: out.remove.json };
  console.log('DELETE member ->', out.remove.status);

  // 5. worker blocked again -> 403
  const after = await L.apiGet(worker.token, '/farms/1/alerts/summary', 'zh');
  out.workerAfterRemove = { status: after.status, message: after.json && after.json.message };
  console.log('worker after remove', JSON.stringify(out.workerAfterRemove));

  // 6. member list back to baseline (no user 4)
  const endList = await L.apiGet(owner.token, '/farms/1/members');
  out.after = {
    memberListStatus: endList.status,
    memberUserIds: (endList.json.data.items || []).map((m) => m.userId),
  };
  console.log('after', JSON.stringify(out.after));

  out.verdict = {
    addReturns201: out.add1.status === 201,
    workerReads200AfterAdd: out.workerAfterAdd.summaryStatus === 200 && out.workerAfterAdd.sitesStatus === 200,
    duplicateReturns409: out.add2.status === 409,
    removeReturns200: out.remove.status === 200,
    worker403AfterRemove: out.workerAfterRemove.status === 403 && (out.workerAfterRemove.message || '').includes('无权访问该牧场'),
    memberListBackToBaseline: JSON.stringify(out.after.memberUserIds) === JSON.stringify(out.before.memberUserIds),
  };
  out.finishedAt = new Date().toISOString();
  console.log('VERDICT', JSON.stringify(out.verdict));
  console.log('SAVED', L.saveJson('168-item5-member-cycle', out));
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
