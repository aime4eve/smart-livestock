// Issue #168 item 1 — severe-alert sheet must show LOCAL time consistent with
// the alert detail (pre-fix it showed UTC, 8h early on a UTC+8 machine).
// Flow: ranch page -> chip "{n} 条严重告警" (heroAttentionAlerts) -> sheet rows
// (M/d HH:mm) -> compare each row against the ranch-overview API occurredAt
// (Asia/Shanghai = UTC+8) -> open one row's detail page and compare its
// 时间 metadata + timeline entry. Read-only.
const L = require('/tmp/qa-34-154/lib.cjs');
const path = require('path');

const pad = (n) => String(n).padStart(2, '0');
// occurredAt UTC ISO -> expected sheet label in Asia/Shanghai ("M/d HH:mm", "HH:mm" today)
function expectedLabel(iso, nowLocal) {
  const dt = new Date(iso);
  const loc = new Date(dt.getTime() + 8 * 3600 * 1000); // fixed UTC+8 like the browser tz
  const hm = `${pad(loc.getUTCHours())}:${pad(loc.getUTCMinutes())}`;
  const sameDay = nowLocal.getUTCDate() === loc.getUTCDate() && nowLocal.getUTCMonth() === loc.getUTCMonth();
  return sameDay ? hm : `${loc.getUTCMonth() + 1}/${loc.getUTCDate()} ${hm}`;
}

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test', item: '#168-1 severe sheet time', tz: 'Asia/Shanghai (browser)' };
  const owner = await L.apiLogin('owner');

  // API truth: the ACTIVE+CRITICAL alerts that feed the sheet
  const ov = await L.apiGet(owner.token, '/farms/1/ranch-overview', 'zh');
  const alerts = (ov.json && ov.json.data && ov.json.data.alerts) || [];
  const severe = alerts.filter((a) => a.status === 'ACTIVE' && a.severity === 'CRITICAL');
  const nowLocal = new Date(Date.now() + 8 * 3600 * 1000);
  out.apiSevereAlerts = severe.map((a) => ({
    id: a.id, title: (a.title || '').slice(0, 60), severity: a.severity, status: a.status,
    occurredAt: a.occurredAt, expectedSheetLabel: expectedLabel(a.occurredAt, nowLocal),
  }));
  console.log('api severe alerts', JSON.stringify(out.apiSevereAlerts, null, 1));

  const { browser, context } = await L.launch();
  await L.injectSession(context, { token: owner.token, user: owner.user, farmId: '1', locale: 'zh-CN' });
  const { page } = await L.openApp(context, '/');
  await L.sleep(10000);
  let nodes = await L.semNodes(page);
  const transcript = L.pageText(nodes);

  // find the severe-alert chip
  const chip = L.smallest(nodes.filter((n) => /条严重告警|severe alerts/.test(L.textOf(n))));
  out.chip = { found: !!chip, text: chip ? L.textOf(chip) : null };
  out.ranchPageShown = transcript.includes('概览');
  if (!chip) {
    out.aborted = 'severe alert chip not found on ranch page';
    await L.shot(page, '168-1-ranch-no-chip');
    await browser.close();
    console.log('SAVED', L.saveJson('168-item1-severe-sheet', out));
    return;
  }
  await L.shot(page, '168-1-01-ranch-chip');
  await L.clickNode(page, chip, 'severe alert chip');
  await L.sleep(3500);
  nodes = await L.semNodes(page);
  const sheetText = L.pageText(nodes);
  out.sheet = { text: sheetText.slice(0, 1500) };
  await L.shot(page, '168-1-02-severe-sheet');

  // collect row times: nodes whose text contains an M/d HH:mm or HH:mm pattern
  const timeRe = /(\d{1,2}\/\d{1,2} \d{2}:\d{2}|\d{2}:\d{2})/;
  const rowNodes = nodes
    .filter((n) => timeRe.test(n.text) && n.w > 100 && n.h > 30 && n.h < 300 && !/订阅|套餐/.test(n.text))
    .map((n) => ({ text: L.textOf(n).replace(/\n/g, ' | ').slice(0, 140), t: (n.text.match(timeRe) || [])[1], x: n.x, y: n.y, w: n.w, h: n.h }));
  out.sheetTimeRows = rowNodes;

  // match each API alert to a row by expected label
  const matched = out.apiSevereAlerts.map((a) => {
    const hit = rowNodes.find((r) => r.t === a.expectedSheetLabel);
    return { id: a.id, occurredAt: a.occurredAt, expected: a.expectedSheetLabel, sheetRowFound: !!hit, rowText: hit ? hit.text : null };
  });
  out.sheetVsApi = matched;
  console.log('sheet vs api', JSON.stringify(matched, null, 1));

  // open the first matched row's detail page
  const first = matched.find((m) => m.sheetRowFound);
  if (first) {
    const rowNode = rowNodes.find((r) => r.t === first.expected);
    await L.clickNode(page, rowNode, 'sheet row -> detail');
    await L.sleep(4000);
    nodes = await L.semNodes(page);
    const detailText = L.pageText(nodes);
    out.detail = {
      url: page.url().replace(L.BASE, ''),
      text: detailText.slice(0, 2000),
      hasExpectedTime: detailText.includes(first.expected),
    };
    await L.shot(page, '168-1-03-alert-detail');
    console.log('detail time present?', out.detail.hasExpectedTime, '| expected', first.expected);
    console.log('detail transcript head:', detailText.slice(0, 600).replace(/\n/g, ' | '));
  }

  out.verdict = {
    chipShown: !!out.chip.found,
    sheetOpened: !!out.sheet,
    allRowsMatchApiLocalTime: matched.length > 0 && matched.every((m) => m.sheetRowFound),
    detailTimeConsistent: first ? out.detail.hasExpectedTime : null,
  };
  out.finishedAt = new Date().toISOString();
  console.log('VERDICT', JSON.stringify(out.verdict));
  console.log('SAVED', L.saveJson('168-item1-severe-sheet', out));
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
