// Step 1 (zh session, 1440x900): item 1 time column, item 2 zh expand labels,
// item 4 date-range clear flow. Read-only: only list queries.
const L = require('./lib169.cjs');
const fs = require('fs');
const path = require('path');

const W = { width: 1440, height: 900 };
const TZ = 'Asia/Shanghai';

const ROW_RE = /^\d{4}-\d\d-\d\d \d\d:\d\d/;      // fixed format
const ROW_ISO_RE = /^\d{4}-\d\d-\d\dT[0-9:.]+Z/;  // pre-fix raw format

function rowsOf(nodes) {
  const rows = [];
  const chips = nodes.filter((n) => n.role === 'checkbox' && /^[A-Z][A-Z_]+$/.test(L.textOf(n)) && n.h < 40);
  for (const n of nodes) {
    const t = L.textOf(n);
    if (!ROW_RE.test(t) || n.w < 1000) continue;
    const chip = chips.find((c) => Math.abs(c.y - n.y) < 14);
    rows.push({ display: t.split('\n')[0].trim(), action: chip ? L.textOf(chip) : null, role: n.role, y: n.y });
  }
  return rows.sort((a, b) => a.y - b.y);
}

function pager(nodes) {
  let page = null; let total = null;
  for (const n of nodes) {
    const t = L.textOf(n);
    let m;
    if ((m = t.match(/^(\d+) \/ (\d+)$/))) page = { current: +m[1], pages: +m[2] };
    else if ((m = t.match(/^共 (\d+) 条$/))) total = +m[1];
  }
  return { page, total, noData: nodes.some((n) => L.textOf(n) === '暂无审计日志') };
}

function paramsOf(reqs) {
  const req = reqs.find((r) => r.startsWith('GET') && r.includes('audit-logs')) || '';
  const p = {};
  for (const k of ['page', 'pageSize', 'startTime', 'endTime', 'action']) {
    const m = req.match(new RegExp(`[?&]${k}=([^&]+)`));
    if (m) p[k] = decodeURIComponent(m[1]);
  }
  return { req: req.replace(BASE_URL, ''), params: p };
}
let BASE_URL = '';

async function clickQuery(page, requests, mark) {
  const nodes = await L.semNodes(page);
  const q = nodes.find((n) => n.role === 'button' && L.textOf(n) === '查询');
  if (!q) throw new Error('查询 button not found');
  const start = requests.length;
  await L.clickNode(page, q, '查询');
  await L.sleep(3500);
  return requests.slice(start).filter((r) => r.includes('audit-logs'));
}

(async () => {
  const auth = await L.loginPadmin();
  const baseline = JSON.parse(fs.readFileSync('/private/tmp/qa-b923/qa-169/shots/169-baseline.json', 'utf8'));
  const apiTotal = baseline.page1.total;
  BASE_URL = L.BASE;
  const result = {
    env: { environment: 'test', build: 'v1.0.1-b923', account: 'platform admin seed account',
      role: auth.user.role, viewport: `${W.width}x${W.height}@2x`, browserTimezone: TZ,
      startedAt: new Date().toISOString() },
    item1: {}, item2zh: {}, item4: {},
  };

  const { browser, context } = await L.launch({ locale: 'zh-CN', ...W, timezoneId: TZ });
  await L.injectSession(context, { token: auth.token, user: auth.user, farmId: null, locale: 'zh' });
  const { page, requests } = await L.openApp(context, '/admin/audit-logs');
  await L.sleep(10000);

  // ---- item 1: time column format + value vs expected local time ----
  {
    const nodes = await L.semNodes(page);
    const rows = rowsOf(nodes);
    const isoLeft = nodes.filter((n) => ROW_ISO_RE.test(L.textOf(n))).length;
    const exp0 = baseline.expectedDisplayUtc8[0];
    const shot = await L.shot(page, '169-C1-zh-default-list');
    result.item1 = {
      visibleRows: rows.length,
      firstThree: rows.slice(0, 3),
      isoFormattedRowsRemaining: isoLeft,
      expectedFirstDisplay: exp0.expect,
      firstRowDisplayMatchesExpected: rows.length > 0 && rows[0].display === exp0.expect,
      apiTotal,
      pager: pager(nodes),
      shot: path.basename(shot),
    };
    result.item1.pass = rows.length >= 10 && isoLeft === 0 &&
      rows.slice(0, 3).every((r) => /^\d{4}-\d\d-\d\d \d\d:\d\d$/.test(r.display)) &&
      result.item1.firstRowDisplayMatchesExpected;
    console.log('ITEM1', JSON.stringify(result.item1));
  }

  // ---- item 2 (zh): expand first row, expect 事件ID / 事件类型 / 详情 ----
  {
    let nodes = await L.semNodes(page);
    const firstRow = nodes.find((n) => n.role === 'group' && ROW_RE.test(L.textOf(n)) && n.w > 1000);
    if (!firstRow) throw new Error('first row group not found');
    const before = L.textOf(firstRow);
    const cx = firstRow.x + firstRow.w - 28;
    const cy = firstRow.y + firstRow.h / 2;
    await page.mouse.click(cx, cy);
    await L.sleep(2500);
    nodes = await L.semNodes(page);
    const rowAfter = nodes.find((n) => n.role === 'group' && L.textOf(n).startsWith(before.split('\n')[0])) || null;
    const added = rowAfter ? L.textOf(rowAfter).split('\n').map((t) => t.trim()).filter(Boolean) : [];
    const shot = await L.shot(page, '169-C2-zh-expanded-row');
    const has = (re) => added.some((t) => re.test(t));
    result.item2zh = {
      clicked: { x: Math.round(cx), y: Math.round(cy) },
      addedTexts: added.map((t) => t.slice(0, 120)),
      labelEventId: added.find((t) => t.startsWith('事件ID')) || null,
      labelEventType: added.find((t) => t.startsWith('事件类型')) || null,
      labelDetails: added.find((t) => t.startsWith('详情')) || null,
      shot: path.basename(shot),
    };
    result.item2zh.pass = has(/^事件ID/) && has(/^事件类型/) && has(/^详情/);
    console.log('ITEM2zh', JSON.stringify({ pass: result.item2zh.pass,
      labels: [result.item2zh.labelEventId, result.item2zh.labelEventType, result.item2zh.labelDetails].map((t) => t && t.slice(0, 60)) }));
    // collapse again before item 4
    await page.mouse.click(cx, cy);
    await L.sleep(1500);
  }

  // ---- item 4: pick range -> query -> clear -> query ----
  {
    // 4a. open picker, pick 2026-12-18 ~ 2026-12-20
    let nodes = await L.semNodes(page);
    const btn = nodes.find((n) => n.role === 'button' && /选择范围/.test(L.textOf(n)));
    if (!btn) throw new Error('range button not found');
    await L.clickNode(page, btn, '选择范围');
    await L.sleep(2500);
    nodes = await L.semNodes(page);
    const dayNode = (d) => nodes.find((n) => n.role === 'button' &&
      new RegExp(`(^|为 )${d}, 2026年12月${d}日`).test(L.textOf(n)));
    const a = dayNode(18); const b = dayNode(20);
    if (!a || !b) throw new Error(`day cells not found 18/${b ? '' : '20'}`);
    await L.clickNode(page, a, 'day 18');
    await L.sleep(900);
    await L.clickNode(page, b, 'day 20');
    await L.sleep(900);
    nodes = await L.semNodes(page);
    const save = nodes.find((n) => n.role === 'button' && L.textOf(n) === '保存');
    if (!save) throw new Error('保存 not found');
    await L.clickNode(page, save, '保存');
    await L.sleep(2000);

    // 4b. echo + clear button presence/label
    nodes = await L.semNodes(page);
    const echo = nodes.find((n) => n.role === 'button' && /^2026-12-18 ~ 2026-12-20$/.test(L.textOf(n)));
    const clearNode = L.smallest(nodes.filter((n) => n.role === 'button' && L.textOf(n) === '清除时间范围'));
    const shotEcho = await L.shot(page, '169-C4-01-range-echo-clear-btn');
    result.item4.step1_pick = {
      echo: echo ? L.textOf(echo) : null,
      clearButton: clearNode ? { label: L.textOf(clearNode), x: clearNode.x, y: clearNode.y, w: clearNode.w, h: clearNode.h } : null,
      echoRightOfRange: echo && clearNode ? clearNode.x > echo.x : null,
      shot: path.basename(shotEcho),
    };
    result.item4.step1_pick.pass = !!echo && !!clearNode;
    console.log('ITEM4-1', JSON.stringify(result.item4.step1_pick));

    // 4c. query -> request carries startTime/endTime
    const reqs1 = await clickQuery(page, requests);
    const p1 = paramsOf(reqs1);
    nodes = await L.semNodes(page);
    const pg1 = pager(nodes);
    const rows1 = rowsOf(nodes);
    const shotFiltered = await L.shot(page, '169-C4-02-filtered-result');
    result.item4.step2_query = {
      ...p1, pager: pg1, visibleRows: rows1.length,
      firstRowDisplays: rows1.slice(0, 3).map((r) => r.display),
      shot: path.basename(shotFiltered),
    };
    result.item4.step2_query.pass =
      p1.params.startTime === '2026-12-17T16:00:00.000Z' &&
      p1.params.endTime === '2026-12-20T15:59:59.999999Z' && pg1.total > 0 &&
      rows1.every((r) => { const d = r.display.slice(0, 10); return d >= '2026-12-18' && d <= '2026-12-20'; });
    console.log('ITEM4-2', JSON.stringify({ params: p1.params, pager: pg1, rows: rows1.length,
      firstDisplays: result.item4.step2_query.firstRowDisplays, pass: result.item4.step2_query.pass }));

    // 4d. click the clear button
    let nodes2 = await L.semNodes(page);
    const clear2 = L.smallest(nodes2.filter((n) => n.role === 'button' && L.textOf(n) === '清除时间范围'));
    if (!clear2) throw new Error('clear button not found before click');
    await L.clickNode(page, clear2, '清除时间范围');
    await L.sleep(1500);
    nodes2 = await L.semNodes(page);
    const echoAfter = nodes2.find((n) => n.role === 'button' && /选择范围/.test(L.textOf(n)));
    const clearGone = !nodes2.some((n) => n.role === 'button' && L.textOf(n) === '清除时间范围');
    const shotCleared = await L.shot(page, '169-C4-03-after-clear');
    result.item4.step3_clear = {
      rangeButtonBackToSelect: echoAfter ? L.textOf(echoAfter).split('\n')[0] : null,
      clearButtonGone: clearGone,
      shot: path.basename(shotCleared),
    };
    result.item4.step3_clear.pass = !!echoAfter && clearGone;
    console.log('ITEM4-3', JSON.stringify(result.item4.step3_clear));

    // 4e. query again -> no time params, total restored
    const reqs2 = await clickQuery(page, requests);
    const p2 = paramsOf(reqs2);
    nodes2 = await L.semNodes(page);
    const pg2 = pager(nodes2);
    const rows2 = rowsOf(nodes2);
    const shotRestored = await L.shot(page, '169-C4-04-restored-result');
    result.item4.step4_query_after_clear = {
      ...p2, pager: pg2, visibleRows: rows2.length,
      apiTotal,
      totalRestored: pg2.total === apiTotal,
      shot: path.basename(shotRestored),
    };
    result.item4.step4_query_after_clear.pass =
      p2.params.startTime === undefined && p2.params.endTime === undefined &&
      pg2.total === apiTotal && rows2.length >= 10;
    console.log('ITEM4-4', JSON.stringify({ params: p2.params, pager: pg2, rows: rows2.length,
      pass: result.item4.step4_query_after_clear.pass }));
  }

  result.item4.pass = ['step1_pick', 'step2_query', 'step3_clear', 'step4_query_after_clear']
    .every((k) => result.item4[k].pass);
  result.finishedAt = new Date().toISOString();
  fs.writeFileSync('/private/tmp/qa-b923/qa-169/shots/169-step1-zh.json',
    JSON.stringify(result, null, 1));
  console.log('VERDICTS item1=', result.item1.pass, 'item2zh=', result.item2zh.pass, 'item4=', result.item4.pass);
  await browser.close();
})().catch((e) => {
  console.error('ERR', e && e.stack ? e.stack : e);
  process.exit(1);
});
