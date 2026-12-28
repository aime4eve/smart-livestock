// Step 2 (en session, 1440x900): item 2 English expand labels + English clear
// button accessible name. Read-only: only list queries.
const L = require('./lib169.cjs');
const fs = require('fs');
const path = require('path');

const W = { width: 1440, height: 900 };
const TZ = 'Asia/Shanghai';
const ROW_RE = /^\d{4}-\d\d-\d\d \d\d:\d\d/;

function rowsOf(nodes) {
  return nodes
    .filter((n) => ROW_RE.test(L.textOf(n)) && n.w > 1000)
    .map((n) => ({ display: L.textOf(n).split('\n')[0].trim(), y: n.y }))
    .sort((a, b) => a.y - b.y);
}

(async () => {
  const auth = await L.loginPadmin();
  const result = {
    env: { environment: 'test', build: 'v1.0.1-b923', account: 'platform admin seed account',
      role: auth.user.role, viewport: `${W.width}x${W.height}@2x`, browserTimezone: TZ,
      appLocale: 'en', startedAt: new Date().toISOString() },
    item2en: {}, item4en: {},
  };

  const { browser, context } = await L.launch({ locale: 'en-US', ...W, timezoneId: TZ });
  await L.injectSession(context, { token: auth.token, user: auth.user, farmId: null, locale: 'en' });
  const { page, requests } = await L.openApp(context, '/admin/audit-logs');
  await L.sleep(10000);

  // ---- item 2 (en): expand first row, expect Event ID / Event Type / Details ----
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
    const shot = await L.shot(page, '169-C2-en-expanded-row');
    result.item2en = {
      clicked: { x: Math.round(cx), y: Math.round(cy) },
      addedTexts: added.map((t) => t.slice(0, 120)),
      labelEventId: added.find((t) => /^Event ID\b/.test(t)) || null,
      labelEventType: added.find((t) => /^Event Type\b/.test(t)) || null,
      labelDetails: added.find((t) => /^Details\b/.test(t)) || null,
      zhResidueInLabels: added.filter((t) => /^(事件ID|事件类型|详情)/.test(t)),
      shot: path.basename(shot),
    };
    result.item2en.pass = !!result.item2en.labelEventId && !!result.item2en.labelEventType &&
      !!result.item2en.labelDetails && result.item2en.zhResidueInLabels.length === 0;
    console.log('ITEM2en', JSON.stringify({ pass: result.item2en.pass,
      labels: [result.item2en.labelEventId, result.item2en.labelEventType, result.item2en.labelDetails].map((t) => t && t.slice(0, 80)) }));
    // collapse again
    await page.mouse.click(cx, cy);
    await L.sleep(1500);
  }

  // ---- item 4 (en glance): pick a range, read the clear button accessible name ----
  {
    let nodes = await L.semNodes(page);
    const btn = L.smallest(nodes.filter((n) => n.role === 'button' && (/select range|选择范围/i.test(L.textOf(n)) || /^\d{4}-\d\d-\d\d ~ /.test(L.textOf(n)))));
    if (!btn) {
      // diagnostic dump if the range button cannot be found in English
      console.log('DIAG range button candidates:', JSON.stringify(
        nodes.filter((n) => n.y < 200 && n.w > 40 && n.role === 'button').map((n) => L.textOf(n).slice(0, 40))));
      throw new Error('range button not found (en)');
    }
    await L.clickNode(page, btn, 'range button (en)');
    await L.sleep(2500);
    nodes = await L.semNodes(page);
    // Day cells: role=button, label mentions the day-of-month; disambiguate December 2026.
    const dumpDays = nodes.filter((n) => n.role === 'button' && /(^|, |为 )18,/.test(L.textOf(n)))
      .map((n) => L.textOf(n));
    console.log('DIAG day-18 cell labels:', JSON.stringify(dumpDays));
    const dayNode = (d) => nodes.find((n) => n.role === 'button' && (
      new RegExp(`(^|, |为 )${d}, .*December ${d}, 2026`).test(L.textOf(n)) ||
      new RegExp(`(^|为 )${d}, 2026年12月${d}日`).test(L.textOf(n))));
    const a = dayNode(18); const b = dayNode(20);
    if (!a || !b) throw new Error(`day cells not found in en picker (18:${!!a} 20:${!!b})`);
    await L.clickNode(page, a, 'day 18');
    await L.sleep(900);
    await L.clickNode(page, b, 'day 20');
    await L.sleep(900);
    nodes = await L.semNodes(page);
    const save = nodes.find((n) => n.role === 'button' && /^(Save|保存|OK|确定)$/i.test(L.textOf(n)));
    if (!save) {
      console.log('DIAG save candidates:', JSON.stringify(
        nodes.filter((n) => n.role === 'button' && n.h < 60 && L.textOf(n) && L.textOf(n).length < 20)
          .map((n) => ({ t: L.textOf(n), x: n.x, y: n.y }))));
      throw new Error('save button not found in en picker');
    }
    await L.clickNode(page, save, 'save (en)');
    await L.sleep(2000);

    nodes = await L.semNodes(page);
    const echo = nodes.find((n) => n.role === 'button' && /^2026-12-18 ~ 2026-12-20$/.test(L.textOf(n)));
    const clearNode = L.smallest(nodes.filter((n) => n.role === 'button' && L.textOf(n) === 'Clear date range'));
    const shotEcho = await L.shot(page, '169-C4-en-echo-clear-btn');
    result.item4en = {
      echo: echo ? L.textOf(echo) : null,
      clearButtonName: clearNode ? L.textOf(clearNode) : null,
      clearButtonRect: clearNode ? { x: clearNode.x, y: clearNode.y, w: clearNode.w, h: clearNode.h } : null,
      zhResidue: nodes.filter((n) => n.role === 'button' && L.textOf(n) === '清除时间范围').length,
      shot: path.basename(shotEcho),
    };
    // also click clear + query to confirm behaviour mirrors zh (read-only)
    if (clearNode) {
      await L.clickNode(page, clearNode, 'Clear date range');
      await L.sleep(1500);
      let n2 = await L.semNodes(page);
      const back = n2.find((n) => n.role === 'button' && (/select range|选择范围/i.test(L.textOf(n))));
      const q = n2.find((n) => n.role === 'button' && /^(Query|查询)$/.test(L.textOf(n)));
      const start = requests.length;
      if (q) { await L.clickNode(page, q, 'Query'); await L.sleep(3500); }
      const req2 = requests.slice(start).find((r) => r.startsWith('GET') && r.includes('audit-logs')) || '';
      result.item4en.afterClear = {
        rangeButton: back ? L.textOf(back).split('\n')[0] : null,
        queryRequest: req2.replace(L.BASE, ''),
        hasTimeParams: /[?&](startTime|endTime)=/.test(req2),
      };
      result.item4en.pass = result.item4en.clearButtonName === 'Clear date range' &&
        !!back && !/[?&](startTime|endTime)=/.test(req2);
    } else {
      result.item4en.pass = false;
    }
    console.log('ITEM4en', JSON.stringify(result.item4en));
  }

  result.finishedAt = new Date().toISOString();
  fs.writeFileSync('/private/tmp/qa-b923/qa-169/shots/169-step2-en.json', JSON.stringify(result, null, 1));
  console.log('VERDICTS item2en=', result.item2en.pass, 'item4en=', result.item4en.pass);
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
