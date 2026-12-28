// Step 3 (zh session, tall viewport 1440x3000): item 3 action-type dropdown —
// all options must be built and readable; expect exactly the 29 codes from the
// source list, with the 5 datagen console ops present and no DATAGEN_* entries.
// Read-only: opening the dropdown selects nothing.
const L = require('./lib169.cjs');
const fs = require('fs');
const path = require('path');

const W = { width: 1440, height: 3000 };
const TZ = 'Asia/Shanghai';

// The 29 expected options, transcribed from AuditLogPage.auditLogActionOptions
// (Mobile/mobile_app/lib/features/admin/audit_log/presentation/audit_log_page.dart).
const EXPECTED = [
  'TENANT_STATUS_CHANGED', 'TENANT_DELETED', 'TENANT_RESTORED', 'AUTH_CONTEXT_SWITCHED',
  'USER_LOGIN_IDENTIFIER_CHANGED', 'DEVICE_TENANT_TRANSFERRED',
  'DATA_EXPORT_REQUESTED', 'DATA_EXPORT_REQUEST_DENIED', 'DATA_EXPORT_DELIVERED', 'DATA_EXPORT_CLEANED',
  'PLATFORM_DISPLAY_SETTINGS_UPDATED', 'SUBSCRIPTION_HEALTH_SETTINGS_UPDATED',
  'TB_DEVICE_PROVISIONED', 'TB_DEVICE_IMPORTED', 'DEVICEHUB_DEVICE_PROVISIONED', 'DEVICEHUB_DEVICES_IMPORTED',
  'DEVICE_PROFILE_RULE_CREATED', 'DEVICE_PROFILE_RULE_UPDATED', 'DEVICE_PROFILE_RULE_DELETED',
  'CALIBRATION_INVALIDATED', 'CALIBRATION_TRUST_START_SET', 'INSTALLATION_FORCED',
  'PILOT_LICENSE_GRANT', 'PILOT_LICENSE_REJECTED',
  'START', 'STOP', 'UPDATE_DEVICES', 'UPDATE_RULES', 'CLEAR_DATA',
];
const MUST_HAVE = ['START', 'STOP', 'UPDATE_DEVICES', 'UPDATE_RULES', 'CLEAR_DATA'];
const FORBIDDEN = ['DATAGEN_CONTROL_CHANGED', 'DATAGEN_DATA_CLEARED'];
const CODE_RE = /^[A-Z][A-Z0-9]+(_[A-Z0-9]+)*$/;

(async () => {
  const auth = await L.loginPadmin();
  const result = {
    env: { environment: 'test', build: 'v1.0.1-b923', account: 'platform admin seed account',
      role: auth.user.role, viewport: `${W.width}x${W.height}@2x`, browserTimezone: TZ,
      startedAt: new Date().toISOString() },
    item3: {},
  };

  const { browser, context } = await L.launch({ locale: 'zh-CN', ...W, timezoneId: TZ });
  await L.injectSession(context, { token: auth.token, user: auth.user, farmId: null, locale: 'zh' });
  const { page } = await L.openApp(context, '/admin/audit-logs');
  await L.sleep(10000);

  let nodes = await L.semNodes(page);
  const dd = L.smallest(nodes.filter((n) => n.y < 300 && n.w > 400 &&
    (n.role === 'button' || n.role === 'checkbox') && /全部|操作类型/.test(L.textOf(n))));
  if (!dd) throw new Error('action dropdown not found');
  await L.clickNode(page, dd, '操作类型 dropdown');
  await L.sleep(2500);

  nodes = await L.semNodes(page);
  const codeNodes = nodes.filter((n) => n.w > 0 && n.h > 0 && CODE_RE.test(L.textOf(n).trim()));
  const uniq = {};
  for (const n of codeNodes) {
    const t = L.textOf(n).trim();
    (uniq[t] = uniq[t] || []).push({ x: n.x, y: n.y, w: n.w, role: n.role });
  }
  const found = Object.keys(uniq).sort();
  const shot = await L.shot(page, '169-C3-dropdown-tall-viewport');
  const allItem = nodes.some((n) => n.y > 100 && n.y < 400 && L.textOf(n).trim() === '全部');

  result.item3 = {
    uniqueCodeTextsFound: found.length,
    foundWithPositions: uniq,
    expectedCount: EXPECTED.length,
    missingFromFound: EXPECTED.filter((e) => !uniq[e]),
    unexpectedFound: found.filter((f) => !EXPECTED.includes(f)),
    mustHavePresent: MUST_HAVE.filter((m) => !!uniq[m]),
    forbiddenPresent: FORBIDDEN.filter((f) => !!uniq[f]),
    allMenuItemPresent: allItem,
    shot: path.basename(shot),
  };
  result.item3.pass =
    found.length === EXPECTED.length &&
    result.item3.missingFromFound.length === 0 &&
    result.item3.unexpectedFound.length === 0 &&
    result.item3.forbiddenPresent.length === 0 &&
    MUST_HAVE.every((m) => uniq[m]);
  console.log('ITEM3', JSON.stringify({
    foundCount: found.length, expected: EXPECTED.length,
    missing: result.item3.missingFromFound, unexpected: result.item3.unexpectedFound,
    mustHavePresent: result.item3.mustHavePresent, forbiddenPresent: result.item3.forbiddenPresent,
    allMenuItemPresent: allItem, pass: result.item3.pass,
  }));
  console.log('positions of the 5 new options:', JSON.stringify(
    Object.fromEntries(MUST_HAVE.map((m) => [m, uniq[m] && uniq[m][0]]))));

  result.finishedAt = new Date().toISOString();
  fs.writeFileSync('/private/tmp/qa-b923/qa-169/shots/169-step3-dropdown.json', JSON.stringify(result, null, 1));
  console.log('VERDICT item3=', result.item3.pass);
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
