// 4.4 «صور ليلية» on the page: the screensaver and the cards turn at Isha and at Fajr on the same page, right from the first frame, never black, never with the dimming; the same minutes as the home's rule.
//   python3 src/build.py && node tests/night_pics_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const CITY = '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh', at = t => Date.parse('2026-12-22T' + t + ':00+03:00');
async function open(t, hash, file = 'tv.html') {
  const ctx = await browser.newContext({ viewport: { width: 960, height: 540 }, deviceScaleFactor: 1, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage(); p.errors = []; p.on('pageerror', e => p.errors.push(e.message));
  await p.clock.setFixedTime(at(t)); await p.goto('file://' + path.join(DIST, file) + CITY + hash); await p.waitForTimeout(1500);
  return p;
}
const see = p => p.evaluate(() => { const shown = getComputedStyle(document.querySelector('.photo')).backgroundImage.replace('none', '');
  return { nt: document.documentElement.classList.contains('nt'), dim: document.getElementById('dimmer') ? +getComputedStyle(document.getElementById('dimmer')).opacity : 0, mark: window.__mark, photo: shown, dark: NIGHTS.some(b => shown.includes(b.u.split('/').pop())) }; });

for (const f of ['tv.html', 'tv-en.html']) {
  const p = await open('18:30', '&nightpics=1', f), a = await see(p); await p.evaluate(() => { window.__mark = 1; });
  check(`${f}: before Isha a usual photo and the usual words`, !a.nt && !a.dark, JSON.stringify(a));
  await p.clock.setFixedTime(at('18:45')); let black = 0;
  for (let k = 0; k < 40; k++) { await p.waitForTimeout(250); if (!(await see(p)).photo) black++; }
  const b = await see(p); check(`${f}: Isha passed: a dark photo and the soft words, on the same page`, b.nt && b.dark && b.mark === 1, JSON.stringify(b));
  check(`${f}: a photo was on the screen at every look of the turn (40 in 10 s)`, black === 0, black);
  check(`${f}: never the night dimming with it`, b.dim === 0, b.dim);
  await p.clock.setFixedTime(at('23:30')); await p.waitForTimeout(500); await p.evaluate(() => applyNight()); check(`${f}: 23:30, the hour of the dimming: still none`, (await see(p)).dim === 0);
  await p.clock.setFixedTime(at('05:15') + 864e5); await p.waitForTimeout(9000); const c = await see(p);
  check(`${f}: Fajr passed: the usual photos and words again, the same page`, !c.nt && !c.dark && c.mark === 1, JSON.stringify(c));
  check(`${f}: no script error`, !p.errors.length, p.errors.join('; ')); await p.context().close();
}
{ const p = await open('23:30', ''); const a = await see(p); check('off: no night photo, no soft words, the dimming as always', !a.nt && !a.dark && a.dim > 0, JSON.stringify(a)); await p.context().close(); }
{ const p = await open('20:47', '&nightpics=1&widget=1&panel=nextmatch&row=1'); check('a card page with no prayers on it: the soft words from the first frame', (await see(p)).nt); await p.context().close(); }
{ // the page's rule and the home's give the same answer all day
  const p = await open('12:00', '&nightpics=1'); const days = await p.evaluate(() => { const t = nightTimes(riyadhParts()), m = k => { const [h, x] = t[k].split(':').map(Number); return h * 60 + x; }; return { fajr: m('Fajr'), isha: m('Isha') }; });
  const got = []; for (const min of [0, 1, days.fajr - 1, days.fajr, days.fajr + 1, 720, 1199, days.isha - 1, days.isha, 1439]) { await p.clock.setFixedTime(at('00:00') + min * 6e4 + 1000); got.push(await p.evaluate(() => nightNow()) === (min < days.fajr || min >= days.isha)); }
  check('by the times: night until the minute of Fajr and from the minute of Isha', got.every(Boolean), JSON.stringify([days, got]));
  await p.context().close(); const q = await open('12:00', '&nightpics=2'), g2 = [];
  for (const [t, want] of [['19:59', false], ['20:00', true], ['00:00', true], ['04:59', true], ['05:00', false]]) { await q.clock.setFixedTime(at(t)); g2.push(await q.evaluate(() => nightNow()) === want); }
  check('no city: 20:00 to 05:00', g2.every(Boolean), JSON.stringify(g2)); await q.context().close(); }
await browser.close();
process.exit(failed ? 1 : 0);
