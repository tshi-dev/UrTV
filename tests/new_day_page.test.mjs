// R-767: a box without a battery clock starts with an old date; when the right one comes while the screensaver is on, the prayer times are that day's at once (they
// stayed those of the wrong season up to half an hour). And with a network that answers nothing one retry of the matches and of the week's shows waits, not one more after each run.
//   node tests/new_day_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const MIN = 60000, JUNE = Date.UTC(2026, 5, 20, 9, 0, 0), DEC = Date.UTC(2026, 11, 20, 9, 0, 0);

async function open(at, hash, asked) {
  const ctx = await browser.newContext({ viewport: { width: 1920, height: 1080 } });
  await ctx.route(/^https?:/, r => { asked && asked.push(r.request().url()); return r.abort(); });
  const p = await ctx.newPage();
  p.on('pageerror', e => { console.log('pageerror: ' + e.message); failed++; });
  await p.clock.install({ time: at });
  await p.addInitScript(() => { try { localStorage.setItem('jitter', '29'); } catch (e) {} });   // the TV that waits longest
  await p.goto('file://' + path.join(ROOT, 'dist', 'tv.html') + '#tz=Asia%2FRiyadh&lat=24.7136&lng=46.6753&method=4' + hash);
  await p.clock.runFor(3000);
  return p;
}
const times = p => p.evaluate(() => ({ day: PRAYERS_DAY, t: PRAYERS.map(x => x.key + ' ' + x.h + ':' + x.mi).join(', '), calc: (buildPrayers(computePrayers()), PRAYERS.map(x => x.key + ' ' + x.h + ':' + x.mi).join(', ')) }));

let p = await open(JUNE, '');
const june = await times(p);
await p.clock.setSystemTime(DEC);
await p.clock.runFor(2 * MIN);
const dec = await times(p);
check('the date was put right: the times are the new day\'s within two minutes', dec.day.startsWith('20-12-2026') && dec.t === dec.calc && dec.t !== june.t, JSON.stringify([june, dec]));
await p.close();

p = await open(Date.UTC(2026, 11, 20, 20, 58, 0), '');   // 23:58 in Riyadh
await p.evaluate(() => { window.__was = PRAYERS_DAY; });
await p.clock.runFor(4 * MIN);
check('an ordinary midnight waits for its answer as before', await p.evaluate(() => PRAYERS_DAY === window.__was));
await p.close();

// asked before midnight, answered after a date that moved meanwhile: the answer of the old day is not put over the new day's times
p = await open(DEC, '');
await p.evaluate(() => { window.__go = null; fetchT = u => window.__go || !/aladhan/.test(u) ? Promise.reject(new Error('no network')) : new Promise(r => { window.__go = r; }); loadPrayers(); });
await p.clock.setSystemTime(DEC + 3 * 86400000);
await p.clock.runFor(2 * MIN);
const moved = await p.evaluate(async () => { const was = PRAYERS_DAY; const T = {}; ['Fajr', 'Sunrise', 'Dhuhr', 'Asr', 'Maghrib', 'Isha'].forEach((k, i) => { T[k] = '0' + (i + 1) + ':11'; });
  __go({ json: async () => ({ code: 200, data: { timings: T, date: { gregorian: { date: '20-12-2026' } } } }) }); for (let i = 0; i < 40; i++) await 0;   // the page's own steps after an answer (its clock stands)
  return [was, PRAYERS_DAY]; });
check('yesterday\'s answer that comes late is dropped', moved[0].startsWith('23-12-2026') && moved[1] === moved[0], JSON.stringify(moved));
await p.close();

const asked = [];
p = await open(DEC, '&teams=2939&panel=matches', asked);
await p.clock.runFor(90 * MIN);
const n0 = asked.length;
await p.clock.runFor(30 * MIN);
const first = asked.length - n0;
await p.clock.runFor(240 * MIN);
const n1 = asked.length;
await p.clock.runFor(30 * MIN);
const last = asked.length - n1;
check('hours without an answer do not make it ask more and more often', first > 0 && last <= first * 1.3, first + ' in half an hour, then ' + last);
await browser.close();
process.exit(failed ? 1 : 0);
