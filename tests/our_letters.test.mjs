// R-1368: the rare states of the TV's own page, in both languages: nothing loaded yet and no internet, the plain home, the screensaver and its designs. Every word is drawn in our letters
// (tests/our_letters.mjs asks the browser itself). The cards with their data ask the same in couch_form, hero_form, sports_cards, saver_designs, eid_page, iftar_page and school_page.
//   node tests/our_letters.test.mjs        SHOTS=<folder> a picture of each
import { chromium } from 'playwright';
import { existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { foreign } from './our_letters.mjs';
const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function page(size = [1920, 1080]) {
  const ctx = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => { const f = path.join(ROOT, 'assets/fonts', r.request().url().split('/').pop()); return /\.woff2$/.test(f) && existsSync(f) ? r.fulfill({ path: f, headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort(); });
  return { ctx, p: await ctx.newPage() };
}
{   // the question itself: it sees a font that is not ours, asked for or fallen into, and lets an arrow be an arrow
  const { ctx, p } = await page();
  await p.setContent(`<style>@font-face{font-family:Th;src:url(http://x.test/Thmanyah-Regular.woff2)}body{font:20px Th,sans-serif}</style><p id=a>كلام English 12</p><p id=b style="font-family:sans-serif">غريب</p><p id=c>رجوع ←</p><p id=d>한국</p><button id=e>زر</button><p id=f style="display:none;font-family:serif">مخفي</p>`);
  const bad = (await foreign(p)).join(' ');
  check('the question sees a strange font, a button left to the browser, a hidden word, and letters ours does not have; never an arrow', ['p#b', 'p#d', 'button#e', 'p#f'].every(x => bad.includes(x)) && !bad.includes('p#a') && !bad.includes('p#c'), bad);
  await ctx.close();
}
for (const file of ['tv.html', 'tv-en.html']) for (const [name, hash] of [['the screensaver, nothing loaded', ''], ['no place chosen', 'none'], ['letters', '&formstyle=letters'], ...['clean', 'big', 'frame', 'day'].map(d => ['design ' + d, '&design=' + d]), ['the home, nothing loaded', '&widget=1&live=1'], ['matches, no answer', '&teams=136013&leagues=Saudi-Arabian Pro League&panel=matches']]) for (const size of name.startsWith('design') ? [[1920, 1080]] : [[1920, 1080], [1280, 720]]) {
  const { ctx, p } = await page(size), errors = []; p.on('pageerror', e => errors.push(e.message));
  await p.goto('file://' + path.join(ROOT, 'dist', file) + (hash === 'none' ? '' : `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0` + hash));
  await p.waitForFunction(() => document.querySelector('html.ready'), null, { timeout: 9000 }).catch(() => {}); await p.waitForTimeout(700);
  const bad = await foreign(p), wide = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth);
  if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `${file.slice(0, -5)}-${name.replace(/\W+/g, '-')}-${size[1]}.png`) });
  check(`${file} ${size[1]}, ${name}: every word in our letters, nothing wider than the screen, no script error`, !bad.length && wide <= 0 && !errors.length, bad.slice(0, 6).join(' | ') + ' ' + wide + errors.join('; '));
  await ctx.close();
}
{   // R-1379: the English page with the city's name in Arabic letters: the high and the low after it read from the left («الرياض, 17° / 9°»), never over the name or turned round
  const { ctx, p } = await page();
  await p.goto('file://' + path.join(ROOT, 'dist/tv-en.html') + '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0'); await p.waitForTimeout(700);
  const at = await p.evaluate(() => { const r = document.getElementById('wx-range'), box = (n, i) => { const o = document.createRange(); o.setStart(n, i); o.setEnd(n, i + 1); return o.getBoundingClientRect().left; }; r.textContent = '17° / 9°'; const t = r.firstChild; r.parentElement.style.cssText = 'display:block;visibility:visible';
    return { shown: document.getElementById('wx-city').textContent, city: document.getElementById('wx-city').getBoundingClientRect().right, x: [...t.data].map((c, i) => c === ' ' ? null : box(t, i)).filter(x => x !== null) }; });
  check('the English page, a city in Arabic letters: the temperatures stand after it, in their own order (R-1379)', at.shown === 'الرياض' && at.x[0] >= at.city && at.x.every((x, i) => !i || x > at.x[i - 1]), JSON.stringify(at));
  await ctx.close();
}
await browser.close(); process.exit(failed ? 1 : 0);
