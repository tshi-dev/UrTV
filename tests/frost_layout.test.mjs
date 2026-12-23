// docs/design/LAYOUT.md, the cards' page's part (#frost=1, the launcher's frosted cards), measured on the rendered page at the TV's density (2):
//   the side column's cards fill its width (so their edges are the grid's, where the launcher puts the column), 24 px apart;
//   in the strip a lone stocks card is one of three slots, at the start edge (never the whole strip);
//   nothing a person reads is under 22 px at 1080p; no hairline after a label; the focus keeps the card's corners and box.
// Offline, the page's clock pinned.   node tests/frost_layout.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const AT = Date.parse('2026-11-18T07:30:00Z');
const U = 0.5;   // one 1080p px in the page's px at density 2 (1080 / 1080 / 2)
const LIGHT = 'hpanel=rgba(255,255,255,0.62)&hline=rgba(20,22,26,0.12)&hink=rgba(20,22,26,1)&hsub=rgba(58,62,70,1)&hacc=rgba(20,22,26,1)';

// devW x devH: the WebView's size in the TV's px
async function page(file, devW, devH, q, focus) {
  const ctx = await browser.newContext({ viewport: { width: devW / 2, height: devH / 2 }, deviceScaleFactor: 2 });
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage();
  await p.clock.setFixedTime(AT);
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.goto('file://' + path.join(ROOT, 'dist', file) + `#lat=24.7&lon=46.7&city=x&widget=1&frost=1&u=${U}&` + q);
  await p.waitForSelector('.week li', { timeout: 8000 });
  await p.waitForTimeout(700);
  if (focus) await p.evaluate(k => setLiveFocus(true, k), focus);
  await p.waitForTimeout(100);
  const r = await p.evaluate(() => {
    const box = e => { const b = e.getBoundingClientRect(); return [b.left, b.top, b.right, b.bottom].map(v => Math.round(v * 2)); };   // the TV's px
    const cards = [...document.querySelectorAll('.week')].filter(e => e.getClientRects().length);
    const small = [];
    for (const c of cards) for (const e of c.querySelectorAll('*')) {
      if (!e.getClientRects().length || ![...e.childNodes].some(n => n.nodeType === 3 && n.textContent.trim())) continue;
      const px = parseFloat(getComputedStyle(e).fontSize) * 2;   // in the TV's px, 1080p
      if (px < 21.5) small.push(e.className + ':' + e.textContent.trim().slice(0, 20) + ':' + px.toFixed(1));
    }
    return { cls: document.documentElement.className, cards: cards.map(box), small,
      rule: cards.map(c => getComputedStyle(c.querySelector('.hd'), '::after').display),
      border: cards.map(c => getComputedStyle(c).borderTopWidth + ' ' + getComputedStyle(c).backgroundColor),
      radius: cards.map(c => getComputedStyle(c).borderTopLeftRadius), transform: cards.map(c => getComputedStyle(c).transform),
      lf: cards.map(c => c.classList.contains('lf')), rects: typeof cardRects === 'function' ? cardRects() : null,
      pads: typeof cardPads === 'function' ? cardPads() : null };
  });
  await ctx.close();
  return { ...r, errors };
}

for (const file of ['tv.html', 'tv-en.html']) {
  // «كنبة»'s side column: three columns of the grid (398 px), down to 32 above the dock
  const side = await page(file, 398, 580, `home_panel=nextprayer,hourly,nextmatch&side=1&${LIGHT}`);
  check(`${file} side: frosted (html.frost), three cards, no error`, side.cls.includes('frost') && side.cards.length === 3 && !side.errors.length, JSON.stringify([side.cls, side.cards.length, side.errors]));
  check(`${file} side: every card fills the column's width (its edges are the grid's)`, side.cards.every(b => b[0] === 0 && Math.abs(b[2] - 398) <= 1), JSON.stringify(side.cards));
  const gaps = side.cards.slice(1).map((b, i) => b[1] - side.cards[i][3]);
  check(`${file} side: 24 px between the cards`, gaps.every(g => Math.abs(g - 24) <= 1), JSON.stringify(gaps));
  check(`${file} side: nothing under 22 px at 1080p`, !side.small.length, JSON.stringify(side.small));
  check(`${file} side: no hairline after a label, no box of the page's own (the launcher's glass is behind)`, side.rule.every(d => d === 'none')
    && side.border.every(b => /^0px rgba\(0, 0, 0, 0\)/.test(b)), JSON.stringify([side.rule, side.border]));
  check(`${file} side: every card hugs its words, the same space above its first line and under its last (24 px, within 4)`, side.pads && side.pads.every(p => p && Math.abs(p[0] - 24) <= 4 && Math.abs(p[1] - p[0]) <= 4), JSON.stringify(side.pads));
  check(`${file} side: cardRects() says where the cards are (the glass and the layout check read it)`, side.rects && side.rects.split(';').length === 3, side.rects);

  // the strip beside the column: 9 columns (1250 px), a lone stocks card is one slot at the start edge
  const strip = await page(file, 1250, 208, `home_panel=stocks&row=1&live=1&stocks=2222&${LIGHT}`);
  const slot = (1250 - 2 * 28) / 3;
  const c = strip.cards[0] || [0, 0, 0, 0];
  const start = file === 'tv.html' ? Math.abs(c[2] - 1250) <= 1 : Math.abs(c[0]) <= 1;
  check(`${file} strip: a lone stocks card is one slot (${slot.toFixed(0)} px) at the start edge, never the whole strip`, strip.cards.length === 1 && Math.abs((c[2] - c[0]) - slot) <= 2 && start, JSON.stringify(strip.cards));
  const two = await page(file, 1250, 208, `home_panel=stocks,verse&row=1&stocks=2222&${LIGHT}`);
  check(`${file} strip: beside it a verse takes the two slots left (the whole strip used, each card its content's size)`, two.cards.length === 2
    && Math.abs((two.cards[1][2] - two.cards[1][0]) - (2 * slot + 28)) <= 2, JSON.stringify(two.cards));
  check(`${file} strip: both cards hug their words (top and bottom within 4 px)`, two.pads && two.pads.every(p => p && Math.abs(p[1] - p[0]) <= 4), JSON.stringify(two.pads));
  const low = await page(file, 1250, 140, `home_panel=stocks,verse&row=1&stocks=2222&${LIGHT}`);
  check(`${file} strip too low for the verse: the verse is left out whole, never cut through the shelf; the stocks card stays`, low.cards.length === 1
    && low.cards[0][3] <= 140 && low.cards[0][1] >= 0, JSON.stringify(low.cards));
  // the focus: a ring inside the edge, the same corners, no growth
  const foc = await page(file, 1250, 208, `home_panel=stocks&row=1&live=1&stocks=2222&${LIGHT}`, 'stocks');
  check(`${file} strip: the focused card keeps its corners and its box (no scale out of its place)`, foc.lf[0] && foc.radius[0] === strip.radius[0]
    && foc.transform[0] === 'none' && JSON.stringify(foc.cards) === JSON.stringify(strip.cards), JSON.stringify([foc.lf, foc.radius, strip.radius, foc.transform, foc.cards, strip.cards]));

  // a card's data that comes late: the page says the cards' new places on its console, and the launcher's glass is asked for at that word (CardFrost.SAID, perf_frost_test.py)
  const ctx = await browser.newContext({ viewport: { width: 268, height: 420 }, deviceScaleFactor: 2 });
  const day = k => new Date(AT + k * 864e5).toISOString().slice(0, 10);
  const wx = { current: { temperature_2m: 14, weather_code: 0, is_day: 1, relative_humidity_2m: 40, wind_speed_10m: 5 }, daily: { time: [0, 1, 2, 3, 4, 5].map(day), weather_code: Array(6).fill(0), temperature_2m_max: Array(6).fill(21), temperature_2m_min: Array(6).fill(9) },
    hourly: { time: Array.from({ length: 48 }, (_, i) => day(Math.floor(i / 24)) + 'T' + String(i % 24).padStart(2, '0') + ':00'), weather_code: Array(48).fill(0), temperature_2m: Array(48).fill(12) } };
  let go;
  const held = new Promise(r => { go = r; });
  await ctx.route(/^https?:/, async r => { if (!/open-meteo/.test(r.request().url())) return r.abort(); await held; await r.fulfill({ json: wx, headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => {}); });
  const p = await ctx.newPage(), said = [];
  await p.clock.setFixedTime(AT);
  p.on('console', m => { if (m.text().startsWith('UrTVRects ')) said.push(JSON.parse(m.text().slice(10)).cards); });
  await p.goto('file://' + path.join(ROOT, 'dist', file) + `#lat=24.7&lon=46.7&city=x&widget=1&frost=1&u=${U}&home_panel=hourly,verse&${LIGHT}`);
  await p.waitForSelector('.week li', { timeout: 8000 });
  await p.waitForTimeout(1500);
  const empty = said[said.length - 1], n = said.length;
  go();
  await p.waitForFunction(() => /12/.test(document.querySelector('.week').textContent) && document.querySelector('.week').textContent.length > 40, null, { timeout: 8000 }).catch(() => {});
  await p.waitForTimeout(400);
  const now = await p.evaluate(() => cardRects().split(';').map(x => x.split(',').map(Number))), full = said[said.length - 1];
  check(`${file}: the hours come late: their card grows, and the page says its new place at once`, empty && full && said.length > n && full[0][3] - full[0][1] > empty[0][3] - empty[0][1] + 10 && JSON.stringify(full) === JSON.stringify(now), JSON.stringify([empty, full, now]));
  const m = said.length;
  await p.waitForTimeout(1500);
  check(`${file}: nothing moves: nothing said`, said.length === m, JSON.stringify(said.slice(m)));
  await ctx.close();
}
await browser.close();
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
