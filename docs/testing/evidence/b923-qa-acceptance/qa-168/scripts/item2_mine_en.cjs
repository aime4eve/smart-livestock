// Issue #168 item 2 — English "Mine" page (v2, corrected).
// Learned in v1: the owner subscription on test is TRIAL ("Trial ends
// 2027-12-27"), so per subscription_status_card.dart the expected badge is
// "Trial" (English label), the validity row is "Trial ends …", and the
// "Cancel Subscription" button is hidden BY DESIGN (isActive && status !=
// 'trial'). Also: nodes must be scrolled into the viewport before clicking
// (negative-y clicks do nothing).
// Checks: English badge (no raw status code), Livestock Count -> Unlimited,
// validity row, Upgrade Plan + Renew buttons visible, edit dialog fully
// English, Upgrade/Renew navigate sanely. Cancel Subscription: record
// visibility only (hidden for trial; clicking it on an active sub would
// modify data). Nothing is committed anywhere.
const L = require('/tmp/qa-34-154/lib.cjs');
const path = require('path');

const TOP_SAFE = 100;
const BOTTOM_SAFE = 800;

async function bringIntoView(page, node) {
  for (let i = 0; i < 12; i++) {
    const ns = await L.semNodes(page);
    const cur = L.smallest(ns.filter((n) => n.role === node.role && L.textOf(n) === node.text && Math.abs(n.x - node.x) < 400));
    const live = cur || node;
    if (live.y >= TOP_SAFE && live.y + live.h <= BOTTOM_SAFE) return live;
    await page.mouse.move(195, 500);
    await page.mouse.wheel(0, live.y < TOP_SAFE ? -400 : 400);
    await L.sleep(450);
  }
  const ns = await L.semNodes(page);
  return L.smallest(ns.filter((n) => L.textOf(n) === node.text));
}

async function fullTranscript(page) {
  // scroll from top to bottom collecting text
  await page.mouse.move(195, 500);
  await page.mouse.wheel(0, -20000);
  await L.sleep(800);
  let transcript = '';
  for (let i = 0; i < 12; i++) {
    const ns = await L.semNodes(page);
    transcript += '\n---seg-' + i + '---\n' + L.pageText(ns);
    await page.mouse.move(195, 500);
    await page.mouse.wheel(0, 700);
    await L.sleep(400);
  }
  await page.mouse.move(195, 500);
  await page.mouse.wheel(0, -20000);
  await L.sleep(800);
  return transcript;
}

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test', item: '#168-2 mine page English', locale: 'en', note: 'owner subscription on test is TRIAL — badge/validity/button expectations adapted per subscription_status_card.dart' };
  const owner = await L.apiLogin('owner');

  // API truth about the subscription shown on this page
  const subs = await L.apiGet(owner.token, '/subscription', 'en');
  out.subscriptionApi = { status: subs.status, body: subs.json && subs.json.data ? { status: subs.json.data.status, tier: subs.json.data.tier, currentPeriodEnd: subs.json.data.currentPeriodEnd, trialEndsAt: subs.json.data.trialEndsAt } : subs.json };
  console.log('subscription api', JSON.stringify(out.subscriptionApi));

  const { browser, context } = await L.launch({ locale: 'en-US' });
  await L.injectSession(context, { token: owner.token, user: owner.user, farmId: '1', locale: 'en' });
  const { page, requests } = await L.openApp(context, '/mine');
  await L.sleep(10000);

  const transcript = await fullTranscript(page);
  out.transcript = transcript;
  const has = (s) => transcript.includes(s);

  const apiStatus = (out.subscriptionApi.body && out.subscriptionApi.body.status || '').toLowerCase(); // e.g. trial
  const badgeMap = { trial: 'Trial', active: 'Active', cancelled: 'Cancelled', expired: 'Expired', free: 'Free', suspended: 'Suspended' };
  const expectedBadge = badgeMap[apiStatus] || null;

  out.checks = {
    apiSubscriptionStatus: apiStatus,
    expectedBadgeEnglish: expectedBadge,
    badgeEnglishShown: expectedBadge ? has(expectedBadge) : null,
    rawStatusCodeVisible: { found: (transcript.match(/\b(ACTIVE|TRIAL|CANCELLED|EXPIRED|SUSPENDED|RENEWAL_FAILED)\b/) || [null])[0] },
    livestockCountRow: { ok: has('Livestock Count') && has('Unlimited') },
    validityRow: { ok: has('Trial ends') || /Valid until \d{4}-\d{2}-\d{2}/.test(transcript), sample: (transcript.match(/Trial ends[^\n]*|Valid until[^\n]*/) || [null])[0] },
    upgradeBtn: { ok: has('Upgrade Plan') },
    renewBtn: { ok: has('Renew') },
    cancelBtnVisibleForTrial: { ok: has('Cancel Subscription'), expectation: 'hidden by design for trial (isActive && status != trial)' },
    rawChineseOnEnPage: { found: (transcript.match(/[\u4e00-\u9fff]+/g) || []).slice(0, 10) },
  };
  console.log('checks', JSON.stringify(out.checks, null, 1));
  await L.shot(page, '168-2-01-mine-en-top');

  const findBtn = async (label) => {
    const ns = await L.semNodes(page);
    return L.smallest(ns.filter((n) => n.role === 'button' && L.textOf(n) === label));
  };

  // ---- edit profile dialog ----
  let editBtn = await findBtn('Edit profile');
  if (!editBtn) {
    const ns = await L.semNodes(page);
    editBtn = L.smallest(ns.filter((n) => n.role === 'button' && n.w <= 60 && n.h <= 60 && /edit/i.test(n.label || '')));
  }
  out.editButton = { found: !!editBtn, text: editBtn ? L.textOf(editBtn) : null };
  if (editBtn) {
    const live = await bringIntoView(page, editBtn);
    if (live && live.y >= 0) {
      await L.clickNode(page, live, 'edit profile');
      await L.sleep(2500);
      const ns = await L.semNodes(page);
      // dialog content: overlay nodes; compare leaf texts now visible
      const dlg = L.pageText(ns);
      const dialogNodes = ns.filter((n) => n.y > TOP_SAFE && n.y < BOTTOM_SAFE);
      const dlgVisible = L.pageText(dialogNodes);
      out.editDialog = {
        visibleText: dlgVisible.slice(0, 1000),
        titleEditProfile: dlg.includes('Edit profile'),
        fieldAccount: dlg.includes('Account'),
        accountHint: dlg.includes('Used to sign in. Changes need your password'),
        fieldName: dlg.includes('Name'),
        fieldPhone: dlg.includes('Phone'),
        phoneHint: dlg.includes('Changes need your password'),
        fieldEmail: dlg.includes('Email'),
        fieldCurrentPassword: dlg.includes('Current password'),
        currentPasswordHint: dlg.includes('Required to change sign-in details'),
        rawChinese: (dlg.match(/[\u4e00-\u9fff]+/g) || []).slice(0, 10),
      };
      console.log('edit dialog', JSON.stringify(out.editDialog, null, 1));
      await L.shot(page, '168-2-02-edit-dialog-en');
      const cancel = L.smallest(ns.filter((n) => n.role === 'button' && /^Cancel$/.test(L.textOf(n))));
      if (cancel) {
        await L.clickNode(page, cancel, 'dialog Cancel');
        await L.sleep(1500);
        out.editDialogClosedBy = 'Cancel';
      } else {
        await page.keyboard.press('Escape');
        await L.sleep(1200);
        out.editDialogClosedBy = 'Escape';
      }
    } else {
      out.editButton.broughtIntoView = false;
    }
  }

  // ---- Upgrade Plan ----
  {
    const btn = await findBtn('Upgrade Plan');
    out.upgradePlan = { found: !!btn };
    if (btn) {
      const live = await bringIntoView(page, btn);
      const reqStart = requests.length;
      await L.clickNode(page, live, 'Upgrade Plan');
      await L.sleep(4000);
      const ns = await L.semNodes(page);
      const txt = L.pageText(ns);
      out.upgradePlan.after = {
        text: txt.slice(0, 700),
        requests: requests.slice(reqStart).slice(0, 10),
        shot: path.basename(await L.shot(page, '168-2-03-upgrade-plan-clicked')),
      };
      console.log('upgrade ->', JSON.stringify(out.upgradePlan.after.text.slice(0, 250)));
      const back = ns.find((n) => n.role === 'button' && n.x === 8 && n.y === 64 && n.w === 40);
      if (back) { await L.clickNode(page, back, 'back'); await L.sleep(2500); out.upgradePlan.backVia = 'appbar back'; }
    }
  }

  // ---- Renew ----
  {
    const btn = await findBtn('Renew');
    out.renew = { found: !!btn };
    if (btn) {
      const live = await bringIntoView(page, btn);
      const reqStart = requests.length;
      await L.clickNode(page, live, 'Renew');
      await L.sleep(4000);
      const ns = await L.semNodes(page);
      const txt = L.pageText(ns);
      out.renew.after = {
        text: txt.slice(0, 700),
        requests: requests.slice(reqStart).slice(0, 10),
        shot: path.basename(await L.shot(page, '168-2-04-renew-clicked')),
      };
      console.log('renew ->', JSON.stringify(out.renew.after.text.slice(0, 250)));
      const back = ns.find((n) => n.role === 'button' && n.x === 8 && n.y === 64 && n.w === 40);
      if (back) { await L.clickNode(page, back, 'back'); await L.sleep(2500); out.renew.backVia = 'appbar back'; }
    }
  }

  // ---- Cancel Subscription: visibility only (would modify data on an active sub) ----
  {
    const btn = await findBtn('Cancel Subscription');
    out.cancelSubscription = { visible: !!btn, note: 'expected hidden for trial; click skipped to avoid any data change' };
    console.log('cancel subscription visible?', !!btn);
  }

  out.verdict = {
    badgeEnglishNotRawCode: !!(out.checks.badgeEnglishShown && !out.checks.rawStatusCodeVisible.found),
    livestockUnlimited: out.checks.livestockCountRow.ok,
    validityRowShown: out.checks.validityRow.ok,
    upgradeAndRenewVisible: out.checks.upgradeBtn.ok && out.checks.renewBtn.ok,
    cancelVisibilityMatchesDesign: out.cancelSubscription.visible === false,
    editDialogEnglish: out.editDialog ? (out.editDialog.titleEditProfile && out.editDialog.fieldAccount && out.editDialog.accountHint && out.editDialog.fieldName && out.editDialog.fieldPhone && out.editDialog.phoneHint && out.editDialog.fieldEmail && out.editDialog.fieldCurrentPassword && out.editDialog.currentPasswordHint && (out.editDialog.rawChinese || []).length === 0) : null,
    noChineseLeftover: (out.checks.rawChineseOnEnPage.found || []).length === 0,
  };
  out.finishedAt = new Date().toISOString();
  console.log('VERDICT', JSON.stringify(out.verdict, null, 1));
  console.log('SAVED', L.saveJson('168-item2-mine-en', out));
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
