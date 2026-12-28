// Issue #168 QA re-verification — step 0: environment + baseline snapshot.
// - fresh login for owner & worker (tokens cached 45 min by lib.cjs)
// - worker identity + farm list (expect farm 2 only, farm-1 row DISABLED)
// - owner: full member list of farm 1 (before-state for item 5)
// - owner: farm 1 alerts summary (severe-alert data prerequisite for item 1)
const L = require('/tmp/qa-34-154/lib.cjs');

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test https://172.22.1.123:18443' };

  const owner = await L.apiLogin('owner');
  out.ownerLogin = { status: owner.status, cached: !!owner.cached, userId: owner.user && owner.user.id, role: owner.user && owner.user.role, name: owner.user && (owner.user.name || owner.user.displayName) };
  console.log('owner login', JSON.stringify(out.ownerLogin));

  const worker = await L.apiLogin('worker');
  out.workerLogin = { status: worker.status, cached: !!worker.cached, userId: worker.user && worker.user.id, role: worker.user && worker.user.role, name: worker.user && (worker.user.name || worker.user.displayName) };
  console.log('worker login', JSON.stringify(out.workerLogin));

  // worker's own farm list
  const wf = await L.apiGet(worker.token, '/farms');
  out.workerFarms = wf.status === 200 && wf.json && wf.json.data && wf.json.data.items
    ? { status: wf.status, items: wf.json.data.items.map((f) => ({ id: f.id, name: f.name })) }
    : { status: wf.status, body: wf.json || wf.text };
  console.log('worker /farms', JSON.stringify(out.workerFarms));

  // farm 1 member list (owner) — before-state for item 5
  const mem = await L.apiGet(owner.token, '/farms/1/members');
  if (mem.status === 200 && mem.json && mem.json.data) {
    const arr = Array.isArray(mem.json.data) ? mem.json.data : mem.json.data.items || mem.json.data.members || [];
    out.farm1MembersBefore = {
      status: mem.status,
      rows: arr.map((m) => ({ userId: m.userId ?? m.user?.id, name: m.name ?? m.user?.name ?? m.userName, role: m.role, status: m.status ?? m.assignmentStatus, raw: Object.keys(m).length < 12 ? m : undefined })),
    };
  } else {
    out.farm1MembersBefore = { status: mem.status, body: mem.json || mem.text };
  }
  console.log('farm1 members (before)', JSON.stringify(out.farm1MembersBefore));

  // alerts summary of farm 1 — severe alert presence for item 1
  const sum = await L.apiGet(owner.token, '/farms/1/alerts/summary');
  out.farm1AlertsSummary = { status: sum.status, body: sum.json && sum.json.data ? sum.json.data : sum.json || sum.text };
  console.log('farm1 alerts summary', JSON.stringify(out.farm1AlertsSummary).slice(0, 1200));

  // workbench severe bucket (data the severe-alert sheet lists)
  const wb = await L.apiGet(owner.token, '/farms/1/alerts/workbench?bucket=immediate&page=1&pageSize=20');
  out.farm1WorkbenchImmediate = wb.status === 200 && wb.json && wb.json.data
    ? { status: wb.status, total: wb.json.data.total, items: (wb.json.data.items || []).slice(0, 5).map((a) => ({ id: a.id, title: a.title, severity: a.severity || a.level, occurredAt: a.occurredAt || a.triggeredAt || a.createdAt, keys: Object.keys(a).slice(0, 25) })) }
    : { status: wb.status, body: (wb.json || wb.text || '').toString().slice(0, 400) };
  console.log('farm1 workbench immediate', JSON.stringify(out.farm1WorkbenchImmediate));

  out.finishedAt = new Date().toISOString();
  console.log('SAVED', L.saveJson('168-step0-env-baseline', out));
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
