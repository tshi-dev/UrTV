// 4.4 the look «إسلامي» on the home (#islam=1): the five prayers in one band, the ayah and the khatma under it. The approved picture is one size: whatever ayah
// the day brings stands whole on one line with its source inside the card, and the two cards keep one height; the five names fit; after Isha the next prayer is
// Fajr; no city, no khatma, English, 720p. The page is served with quotes.json beside it, or only the twenty ayat inside the page would be tried.
//   node tests/islam_look.test.mjs      (WEBFONTS=<dir> the TV's fonts; without them the wide stand-in lets only a few ayat on one line, and which day has which is not asked)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { existsSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const CITY = 'city=Riyadh&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&', KHATMA = 'khatma=' + encodeURIComponent('12;;;') + '&';
const LOOK = 'islam=1&panel=prayerrow&home_panel=prayerrow,verse,khatma&widget=1&live=1&tap=1&frost=1&u=0.5&hpanel=rgba(42,46,53,0.549)&hink=rgba(238,240,242,1)&hsub=rgba(196,201,208,1)&hacc=rgba(238,240,242,1)';
const read = () => {
  const q = document.querySelector('li.quote'), t = q.querySelector('.qt'), card = q.closest('.week').getBoundingClientRect(), s = document.querySelector('li.src').getBoundingClientRect(), b = document.createRange();
  b.selectNodeContents(q); const in1 = b.getBoundingClientRect(), all = [...document.querySelectorAll('.week')].map(e => e.getBoundingClientRect()), P = [...document.querySelectorAll('.prow .pc')];
  return { isl: document.documentElement.classList.contains('isl'), text: t.textContent, whole: VERSES.some(v => v.text === t.textContent), many: VERSES.length, lines: Math.round(q.clientHeight / parseFloat(getComputedStyle(q).lineHeight)), size: getComputedStyle(q).fontSize,
    inside: in1.left >= card.left && in1.right <= card.right && s.top >= q.getBoundingClientRect().bottom - 1 && s.bottom <= card.bottom, heights: all.slice(0, 3).map(r => Math.round(r.height)), page: Math.max(...all.map(r => r.bottom)) <= innerHeight + .5,
    names: P.length === 5 && P.every(p => p.scrollWidth <= p.clientWidth + 1), next: document.querySelector('.week .hd').textContent.trim() };
};
async function open(at, { en = 0, scale = 1, hash = CITY + KHATMA } = {}) {
  const ctx = await browser.newContext({ viewport: { width: en ? 498 : 561, height: 280 }, deviceScaleFactor: scale, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = new URL(r.request().url()), name = u.pathname.split('/').pop(), font = process.env.WEBFONTS && /\.woff2$/.test(name) && path.join(process.env.WEBFONTS, name);
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    return u.host === 'tv.test' && existsSync(DIST + u.pathname) ? r.fulfill({ path: DIST + u.pathname }) : r.abort();
  });
  const p = await ctx.newPage(), errors = []; p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date(at));
  await p.goto(`http://tv.test/tv${en ? '-en' : ''}.html#${hash}${en ? 'lang=en&' : ''}${LOOK}`);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready') && VERSES.length > 100, null, { timeout: 8000 }).catch(() => errors.push('never ready'));
  // the page as it stands in the end: read until two looks half a second apart are the same (a busy machine lays it out late); one that never settles is read as it is
  await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(400);
  let o = await p.evaluate(read); for (let i = 0; i < 12; i++) { await p.waitForTimeout(i ? 500 : 250); const n = await p.evaluate(read), same = JSON.stringify(n) === JSON.stringify(o); o = n; if (same && (i || good({ ...n, errors: [] }))) break; }
  o.errors = errors; await ctx.close(); return o;
}
const good = (o, h) => o.isl && o.whole && o.many > 100 && o.lines === 1 && o.inside && o.page && o.names && !o.errors.length && o.heights[1] === o.heights[2] && (!h || Math.abs(o.heights[1] - h) <= 8);
for (const [name, opt, days] of [['Arabic', { scale: 2 }, 24], ['English', { en: 1, scale: 2 }, 12], ['Arabic 720p', { scale: 4 / 3 }, 12]]) {
  const got = []; for (let d = 0; d < days; d++) got.push(await open(Date.parse('2026-12-29T14:46:00Z') + d * 864e5, opt));
  const h = got[0].heights[1], bad = got.filter(o => !good(o, h) || o.size !== got[0].size);
  check(`${name}, ${days} days: the ayah whole, on one line, in one size, its source inside, the cards of one height, the five names whole`, !bad.length, JSON.stringify(bad.slice(0, 2)));
  console.log('     heights', got[0].heights.join());
  if (process.env.WEBFONTS) check(`${name}: another ayah on the next day`, got.filter((o, i) => i && o.text === got[i - 1].text).length <= 2 && new Set(got.map(o => o.text)).size > days / 2, new Set(got.map(o => o.text)).size + ' of ' + days);
  for (const at of ['2026-12-29T14:46:00Z', '2026-12-29T06:40:00Z']) { const plain = await open(at, opt), glass = await open(at, { ...opt, hash: CITY + KHATMA + 'lg=1&' });
    check(`${name}: on the person's own glass (#lg=1) the same words in the same places`, good(glass, h) && JSON.stringify(plain) === JSON.stringify(glass), JSON.stringify(glass)); }
  const isha = await open('2026-12-29T18:30:00Z', opt), fajr = opt.en ? /^Fajr/ : /^الفجر/;
  check(`${name}: after Isha the next one is Fajr`, good(isha, h) && fajr.test(isha.next), isha.next);
  for (const [what, hash] of [['no city yet', KHATMA], ['no khatma yet', CITY]]) { const o = await open('2026-12-29T14:46:00Z', { ...opt, hash }); check(`${name}, ${what}: the same page`, good(o, h), JSON.stringify(o)); }
}
await browser.close();
console.log(failed ? `${failed} FAILED` : 'all passed'); process.exit(failed ? 1 : 0);
