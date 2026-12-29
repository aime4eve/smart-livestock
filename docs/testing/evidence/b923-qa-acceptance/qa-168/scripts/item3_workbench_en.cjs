// Issue #168 item 3 — English alert centre group cards (v2).
// Cards are role=button nodes with composite own text "Label\n<count>\n<sub>"
// (~92px wide). Capture the whole card strip at 2x plus per-card crops for
// the visual ellipsis check; record the exact subtitle strings from semantics.
const L = require('/tmp/qa-34-154/lib.cjs');
const path = require('path');
const sharp = require('sharp');

const CARDS = [
  { label: 'Immediate', sub: 'Breach · tamper' },
  { label: 'Field check', sub: 'Near · offline' },
  { label: 'Observe', sub: 'AI · no ticket' },
  { label: 'Handled today', sub: 'Closed today' },
];

(async () => {
  const out = { startedAt: new Date().toISOString(), env: 'test', item: '#168-3 alert centre group cards English', locale: 'en' };
  const owner = await L.apiLogin('owner');
  const { browser, context } = await L.launch({ locale: 'en-US' });
  await L.injectSession(context, { token: owner.token, user: owner.user, farmId: '1', locale: 'en' });
  const { page } = await L.openApp(context, '/alerts');
  await L.sleep(11000);
  const nodes = await L.semNodes(page);
  const transcript = L.pageText(nodes);
  out.transcriptHead = transcript.slice(0, 800);
  await L.shot(page, '168-3-00-alert-centre-en-full');

  out.cards = [];
  for (const c of CARDS) {
    const node = nodes.find((n) => n.role === 'button' && n.w > 60 && n.w < 140 && (n.own || '').startsWith(c.label));
    const row = {
      label: c.label,
      subExpected: c.sub,
      found: !!node,
      rect: node ? `${node.w}x${node.h}@${node.x},${node.y}` : null,
      ownText: node ? node.own : null,
      subInOwnText: node ? node.own.includes(c.sub) : false,
      shot: null,
    };
    if (node) {
      const file = path.join(L.EVID, `168-3-card-${c.label.toLowerCase().replace(/[^a-z]+/g, '-')}.png`);
      await page.screenshot({
        path: file,
        clip: { x: node.x, y: node.y - 4, width: node.w, height: node.h + 8 },
      });
      // 4x upscale so the ellipsis (or lack of it) is easy to judge
      const big = file.replace('.png', '-4x.png');
      await sharp(file).resize({ width: Math.round(node.w * 4), kernel: 'nearest' }).toFile(big);
      row.shot = path.basename(big);
    }
    out.cards.push(row);
    console.log('card', JSON.stringify(row));
  }

  // strip screenshot of the whole card row
  {
    const first = out.cards.find((c) => c.found);
    if (first) {
      const node = nodes.find((n) => n.role === 'button' && (n.own || '').startsWith('Immediate'));
      const strip = path.join(L.EVID, '168-3-cards-strip-4x.png');
      await page.screenshot({ path: strip.replace('-4x', ''), clip: { x: 0, y: node.y - 4, width: 390, height: node.h + 8 } });
      await sharp(strip.replace('-4x', '')).resize({ width: 390 * 4, kernel: 'nearest' }).toFile(strip);
      out.stripShot = path.basename(strip);
    }
  }

  out.verdict = {
    allFourCardsFound: out.cards.every((c) => c.found),
    allSubtitlesExact: out.cards.every((c) => c.subInOwnText),
  };
  out.note = 'ellipsis judgment: visual on 4x crops (semantics always carries the full string)';
  out.finishedAt = new Date().toISOString();
  console.log('VERDICT', JSON.stringify(out.verdict));
  console.log('SAVED', L.saveJson('168-item3-workbench-en', out));
  await browser.close();
})().catch((e) => { console.error('ERR', e && e.stack ? e.stack : e); process.exit(1); });
