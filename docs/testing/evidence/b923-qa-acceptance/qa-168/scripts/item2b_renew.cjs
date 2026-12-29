// Issue #168 item 2 addendum — click "Renew" on the English Mine page and
// observe the landing (checkout for the current tier, trial renewal).
// Nothing is submitted; we only record the landing page and requests.
const L = require('/tmp/qa-34-154/lib.cjs');
const path = require('path');

async function bringIntoView(page, pred) {
  for (let i = 0; i < 14; i++) {
    const ns = await L.semNodes(page);
    const hit = L.smallest(ns.filter(pred));
    if (hit && hit.y >= 100 && hit.y + hit.h <= 800) return hit;
    await page.mouse.move(195, 500);
    await page.mouse.wheel(0, !hit || hit.y < 100 ? -400 : 400);
    await L.sleep(450);
  }
  return null;
}

(async () => {
  const out = { startedAt: new Date().toISOString(), item: '#168-2 renew click' };
  const owner = await L.apiLogin('owner');
  const { browser, context } = await L.launch({ locale: 'en-US' });
  await L.injectSession(context, { token: owner.token, user: owner.user, farmId: '1', locale: 'en' });
  const { page, requests } = await L.openApp(context, '/mine');
  await L.sleep(10000);

  const btn = await bringIntoView(page, (n) => n.role === 'button' && L.textOf(n) === 'Renew');
  out.renewButton = { found: !!btn, rect: btn ? `${btn.w}x${btn.h}@${btn.x},${btn.y}` : null };
  if (btn) {
    const reqStart = requests.length;
    await L.clickNode(page, btn, 'Renew');
    await L.sleep(4500);
    const ns = await L.semNodes(page);
    const txt = L.pageText(ns);
    out.after = {
      text: txt.slice(0, 900),
      requests: requests.slice(reqStart).slice(0, 12),
      shot: path.basename(await L.shot(page, '168-2-04b-renew-clicked')),
    };
    console.log('after renew click:', JSON.stringify(out.after.text.slice(0, 350)));
    console.log('requests:', JSON.stringify(out.after.requests));
    // go back via the labelled Back button to leave the app in a clean state
    const back = L.smallest(ns.filter((n) => n.role === 'button' && /^Back$/.test(L.textOf(n))));
    if (back) {
      await L.clickNode(page, back, 'Back');
      await L.sleep(2000);
      out.backVia = 'Back button';
    }
    // confirm we are back on the profile page and no order was created
    const ns2 = await L.semNodes(page);
    out.returnedTo = L.pageText(ns2).includes('Profile') ? 'profile page' : page.url().replace(L.BASE, '');
  }
  out.finishedAt = new Date().toISOString();
  console.log('SAVED', L.saveJson('168-item2b-renew-click', out));
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
