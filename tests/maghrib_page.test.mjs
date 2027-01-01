// 4.5 «قبل المغرب» on the screensaver: its line stands in the last ten minutes before Maghrib where the bar before every adhan is off, for no other prayer and at no other time, never
// beside an adhan; with the bar on it changes nothing; off, the page is as before. Offline.   node tests/maghrib_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const DIST = process.env.URTV_DIST || path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

/** the bar's words at each of these minutes from a prayer (below 0: before it) */
async function says(hash, tries, { en = false, live = false, hide = 0 } = {}) {
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 720 }, timezoneId: 'Asia/Riyadh' }), errors = [];
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage();
  p.on('pageerror', e => errors.push(e.message));
  if (live) await p.addInitScript(() => { window.UrtvNative = { adhan: () => JSON.stringify({ live: true, prayer: 4, any: false }) }; });
  await p.clock.setFixedTime(new Date('2026-12-24T12:00:00Z'));
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + `#city=${en ? 'Riyadh' : 'الرياض'}&lat=24.6877&lon=46.7219&tz=Asia/Riyadh&gap=0&` + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 9000 });
  const at = await p.evaluate(() => Object.fromEntries(PRAYERS.map(x => [x.key, x.h * 60 + x.mi]))), out = [];
  for (const [key, min] of tries) {
    await p.clock.setFixedTime(new Date(Date.parse('2026-12-23T21:00:00Z') + ((at[key] || 1023) + min) * 60000));
    if (live) await p.evaluate(() => adhanLiveTick());
    out.push(await p.evaluate(h => { if (h) ADHAN_HIDE = h; tickAdhanBar(); const b = document.getElementById('adbar'); return b.hidden || getComputedStyle(b).display === 'none' ? '' : b.textContent; }, hide));
  }
  await ctx.close();
  if (errors.length) out.push('errors: ' + errors.join('; '));
  return out;
}
const TRIES = [['Maghrib', -11], ['Maghrib', -10], ['Maghrib', -4.5], ['Maghrib', -0.5], ['Maghrib', 0], ['Maghrib', 5], ['Asr', -5], ['Isha', -5], ['Fajr', -5]];
const is = (name, got, want) => check(name, got.length === want.length && want.every((w, i) => w === '' ? got[i] === '' : w.test(got[i])), JSON.stringify(got));
const LINE = [/^أذان المغرب بعد /, /^أذان المغرب بعد /, /^أذان المغرب بعد /];
is('its line alone: the last ten minutes before Maghrib and nothing else', await says('adhanbar=0&maghribcount=1', TRIES), ['', ...LINE, '', '', '', '', '']);
is('off, with the bar off: nothing at all', await says('adhanbar=0', TRIES), TRIES.map(() => ''));
const plain = await says('', TRIES), both = await says('maghribcount=1', TRIES);
check('with the bar before every adhan on it changes nothing', JSON.stringify(plain) === JSON.stringify(both) && plain[1] !== '', JSON.stringify([plain, both]));
is('Maghrib hidden from the screen by its own setting, this line chosen: it stands', await says('maghribcount=1', TRIES, { hide: 255 }), ['', ...LINE, '', '', '', '', '']);
is('an adhan of ours sounds: no line beside it', await says('adhanbar=0&maghribcount=1', [['Maghrib', -3]], { live: true }), ['']);
is('the prayer part off: no line', await says('adhanbar=0&maghribcount=1&off=prayer', TRIES), TRIES.map(() => ''));
is('not in the home\'s card (the home has its own)', await says('adhanbar=0&maghribcount=1&widget=1', [['Maghrib', 3]]), ['']);
is('in English', await says('adhanbar=0&maghribcount=1', [['Maghrib', -4.5], ['Asr', -5]], { en: true }), [/Maghrib/, '']);
await browser.close();
console.log(failed ? `${failed} failed` : 'ALL PASS');
process.exit(failed ? 1 : 0);
