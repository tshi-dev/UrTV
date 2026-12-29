// R-1062 (the owner: «I want to choose another card» from the home): in the classic look every card is a button (#tap=1, the launcher's page): the page says where each
// one stands and rings the one in focus, and only that one. With three cards the third lies under the other two (the arrows are wired so: MainActivity.wireFocus).
// Offline, the page's clock pinned.   node tests/card_tap.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

async function page(file, q, focus, pic) {
  const ctx = await browser.newContext({ viewport: { width: 561, height: 270 }, deviceScaleFactor: 2 });
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage(), errors = [];
  await p.clock.setFixedTime(Date.parse('2026-11-18T07:30:00Z'));
  p.on('pageerror', e => errors.push(e.message));
  await p.goto('file://' + path.join(ROOT, 'dist', file) + '#lat=24.7&lon=46.7&city=x&widget=1&u=0.5&' + q);
  await p.waitForSelector('.week li', { timeout: 8000 });
  await p.waitForTimeout(700);
  if (focus) await p.evaluate(k => setLiveFocus(true, k), focus);
  if (process.env.PICS && pic) { await p.evaluate(() => { document.documentElement.style.background = '#26303c'; }); await p.screenshot({ path: path.join(process.env.PICS, pic + '.png') }); }
  const r = await p.evaluate(() => ({ at: CARDS.map(c => liveRect(c.kind)), lf: CARDS.filter(c => c.el.classList.contains('lf')).map(c => c.kind), ring: CARDS.map(c => getComputedStyle(c.el).boxShadow),
    fill: CARDS.map(c => getComputedStyle(c.el).backgroundColor), mics: document.querySelectorAll('.week.live .micmark').length }));
  await ctx.close();
  return { ...r, errors };
}

const FROST = '&frost=1&hink=rgba(238,240,242,1)&hsub=rgba(196,201,208,1)&hacc=rgba(238,240,242,1)&hpanel=rgba(42,46,53,0.549)&hline=rgba(255,255,255,0.161)';
for (const file of ['tv.html', 'tv-en.html']) for (const look of ['', FROST]) {
  const tag = file + (look ? ' glass' : '');
  const three = await page(file, 'home_panel=nextprayer,hourly,tasks&live=1&tap=1' + look, 'hourly', 'tap-' + file.slice(0, -5) + (look ? '-glass' : ''));
  const box = three.at.map(s => s.split(',').map(Number));
  check(`${tag}: each of three cards says its place`, box.length === 3 && box.every(b => b.length === 4 && b[2] > 100 && b[3] > 40) && !three.errors.length, JSON.stringify([three.at, three.errors]));
  check(`${tag}: two beside each other, the third under the first (as wide as both without the glass)`, Math.abs(box[0][1] - box[1][1]) < 2 && box[2][1] >= box[0][1] + box[0][3] - 1 && (look ? Math.abs(box[2][0] - box[0][0]) < 2 : box[2][2] > box[0][2] + box[1][2]), JSON.stringify(three.at));
  check(`${tag}: the card in focus is one solid block with no line round it (R-1383), no other; the mic is on «المهام» alone`, three.lf.join() === 'hourly' && three.fill[1] === 'rgb(238, 240, 242)' && three.ring[1] === 'none' && three.fill[0] !== three.fill[1] && three.fill[2] !== three.fill[1] && three.mics === 1, JSON.stringify([three.lf, three.fill, three.ring, three.mics]));
  const one = await page(file, 'home_panel=nextprayer&tap=1' + look, 'nextprayer');
  check(`${tag}: a lone card too`, one.lf.join() === 'nextprayer' && one.at[0].split(',').length === 4 && one.fill[0] === 'rgb(238, 240, 242)' && one.ring[0] === 'none', JSON.stringify(one));
}
const old = await page('tv.html', 'home_panel=nextprayer,tasks&live=1', 'nextprayer');
check('without #tap=1 (the big card of «tvOS», an older home): «المهام» alone is a button, as before', old.at[0] === '' && old.at[1] !== '' && !old.lf.length, JSON.stringify(old));
await browser.close();
process.exit(failed ? 1 : 0);
