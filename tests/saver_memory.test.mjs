// R-942 (a real TV: the screensaver's page grew by 1.1 MB a minute, without a stop): the page runs for days. A night of it in a minute here: its timers run on a clock of our own,
// its data comes from this file. After the first hour nothing is left over: no more nodes, listeners, documents or script memory, and no formatter is made again: each holds about
// 32 KB the browser does not count, so nothing hurries it to give them back. The process itself is read too (Linux), with the browser's full clean-up put off, as it was on the TV.
//   node tests/saver_memory.test.mjs        URTV_PAGE=/path/tv.html: another page (the one before the fix: 2200 formatters and 70 MB an hour)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), PAGE = process.env.URTV_PAGE || path.join(ROOT, 'dist/tv.html');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const START = Date.UTC(2026, 11, 24, 14, 0, 0);   // Thursday 17:00 in Riyadh: sunset, midnight, a Friday, dawn
const USUAL = 'city=x&lat=24.6877&lon=46.7219&tz=Asia/Riyadh&digits=hindi&midram=1&gap=0&teams=136013,150643&markets=tasi,spx,btc,gold&adhanbar=1&';

// in the page, before its own script: the clock, the app's bridge, the answers of the services, and a count of the formatters
const inPage = START => {
  const D = Date, realTimeout = window.setTimeout.bind(window), Q = new Map();
  let now = START, ids = 0;
  window.Date = class extends D { constructor(...a) { if (a.length) super(...a); else super(now); } static now() { return now; } };
  performance.now = () => now - START;
  const put = (f, ms, a, every) => { Q.set(++ids, { at: now + Math.max(1, +ms || 0), f, a, every: every && Math.max(1, +ms || 0) }); return ids; };
  window.setTimeout = (f, ms, ...a) => put(f, ms, a, false);
  window.setInterval = (f, ms, ...a) => put(f, ms, a, true);
  window.clearTimeout = window.clearInterval = id => { Q.delete(id); };
  window.PASS_TIME = async ms => {
    const end = now + ms;
    for (let n = 1; ; n++) {
      let id = 0, t = null;
      for (const [k, x] of Q) if (x.at <= end && (!t || x.at < t.at)) { id = k; t = x; }
      if (!t) break;
      now = Math.max(now, t.at);
      if (t.every) t.at = now + t.every; else Q.delete(id);
      try { t.f(...t.a); } catch (e) { (window.BROKE = window.BROKE || []).push(e.message); }
      for (let k = 0; k < 25; k++) await null;   // what waits for an answer goes on
      if (n % 500 === 0) await new Promise(r => realTimeout(r, 0));   // and the browser may do its own work
    }
    now = end;
  };
  window.TIMERS = () => Q.size;
  window.UrtvNative = { pageReady() {}, openingPhoto: () => '', openingNext() {}, nowPlaying: () => '', adhan: () => '', reminderShown() {}, zoneOffset() {}, clockOff: () => '0', photoError() {} };
  const day = n => new D(now + n * 864e5).toISOString().slice(0, 10), five = [0, 1, 2, 3, 4];
  const game = (id, n, on) => ({ idEvent: id + n, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', strTimestamp: day(on) + 'T17:00:00', dateEvent: day(on), strTime: '17:00:00', idHomeTeam: id, strHomeTeam: 'Al-Hilal', idAwayTeam: '136001', strAwayTeam: 'Al-Adalah', intHomeScore: on < 0 ? '2' : null, intAwayScore: on < 0 ? '1' : null, strStatus: on < 0 ? 'FT' : 'NS', strSport: 'Soccer' });
  window.fetch = async u => {
    const id = (/[?&]id=(\d+)/.exec(u) || [])[1];
    const j = /api\.open-meteo/.test(u) ? { current: { temperature_2m: 10 + Math.floor(now / 18e5) % 9, weather_code: 1, visibility: 24000 }, daily: { time: five.map(day), temperature_2m_max: five.map(k => 23 + k), temperature_2m_min: five.map(k => 7 + k), weather_code: five.map(() => 1), sunrise: five.map(k => day(k) + 'T06:36'), sunset: five.map(k => day(k) + 'T17:10') },
        hourly: { time: Array.from({ length: 48 }, (_, k) => new D(Math.floor(now / 36e5 + k + 3) * 36e5).toISOString().slice(0, 16)), temperature_2m: Array(48).fill(12), weather_code: Array(48).fill(1) } }
      : /air-quality/.test(u) ? { current: { pm10: 40, dust: 20 } }
      : /eventsnext/.test(u) ? { events: [2, 5, 12].map((on, n) => game(id, n, on)) } : /eventslast/.test(u) ? { results: [-4, -9].map((on, n) => game(id, 50 + n, on)) }
      : /tvmaze/.test(u) ? [{ id: 1, number: 1, season: 1, airdate: day(1), show: { name: 'x', rating: { average: 9 } } }] : null;
    return { ok: !!j, status: j ? 200 : 404, json: async () => j, text: async () => JSON.stringify(j), blob: async () => { throw 0; } };
  };
  const R = Intl.DateTimeFormat, N = Intl.NumberFormat;
  window.MADE = 0;
  Intl.DateTimeFormat = function (...a) { window.MADE++; return new R(...a); };
  Intl.NumberFormat = function (...a) { window.MADE++; return new N(...a); };
};
const LAUNCH = { ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) };
const open = async (browser, frag, file = PAGE) => {
  const ctx = await browser.newContext({ viewport: { width: 1920, height: 1080 } });
  await ctx.route(/^https?:/, r => { const rel = r.request().url().split('/master/')[1] || ''; return /^(assets\/(fonts|night|backgrounds)|photos)\/[\w-]+\.\w+$/.test(rel) && fs.existsSync(path.join(ROOT, rel)) ? r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort(); });
  const p = await ctx.newPage();
  p.on('pageerror', e => check('no script error ' + frag, false, e.message));
  await p.addInitScript(inPage, START);
  await p.goto('file://' + file + '#' + USUAL + frag);
  return p;
};
const pass = (p, min) => p.evaluate(ms => PASS_TIME(ms), min * 60000);
const count = async p => {   // after a full clean-up: what is really held
  const c = await p.context().newCDPSession(p);
  await c.send('Performance.enable');
  for (let i = 0; i < 3; i++) await c.send('HeapProfiler.collectGarbage');
  const m = Object.fromEntries((await c.send('Performance.getMetrics')).metrics.map(x => [x.name, x.value])), d = await c.send('Memory.getDOMCounters');
  await c.detach();
  return { nodes: d.nodes, listeners: d.jsEventListeners, docs: d.documents, heap: m.JSHeapUsedSize / 1048576, timers: await p.evaluate(() => TIMERS()) };
};

const HOURS = +process.env.HOURS || 12;
{ // the usual screen, a night long
  const browser = await chromium.launch(LAUNCH), p = await open(browser, 'panel=verse');
  await pass(p, 60);
  const a = await count(p), first = await p.evaluate(() => [MADE, MADE = 0][0]);
  await pass(p, HOURS * 60);
  const b = await count(p), made = await p.evaluate(() => [MADE, document.getElementById('ck-h').textContent + ':' + document.getElementById('ck-m').textContent, (window.BROKE || []).slice(0, 2).join()]);
  console.log(`     after 1 hour ${JSON.stringify(a)}, ${first} formatters\n     after ${HOURS + 1} hours ${JSON.stringify(b)}, ${made[0]} more formatters, the clock says ${made[1]}`);
  const hour = String((17 + 1 + HOURS + 11) % 12 + 1).replace(/\d/g, d => '٠١٢٣٤٥٦٧٨٩'[d]);
  check('the clock went on all night, and no timer broke', made[1] === hour + ':٠٠' && !made[2], made.join(' '));
  check(`${HOURS} hours: no formatter is made again`, made[0] === 0, `${made[0]} made, ${(made[0] / HOURS).toFixed(0)} an hour`);
  check(`${HOURS} hours: no more nodes, listeners, documents, timers`, b.nodes <= a.nodes + 40 && b.listeners <= a.listeners && b.docs <= a.docs && b.timers <= a.timers + 1, JSON.stringify([a, b]));
  check(`${HOURS} hours: no more script memory`, b.heap <= a.heap + .5, `${a.heap.toFixed(2)} -> ${b.heap.toFixed(2)} MB`);
  await p.context().close();

  // every other thing that is drawn again by itself: the cards, the designs, the dates in numbers, the English page, the home's cards
  const en = path.join(path.dirname(PAGE), 'tv-en.html');
  const more = [['panel=prayers&panel2=forecast'], ['panel=countdown&panel2=fasting&cd=2027-03-01&cdname=x'], ['panel=matches&panel2=shows&teams=11,22,33,44'], ['panel=today&panel2=smart&slot=fasting&datenum=1'], ['panel=hourly&panel2=prayerrow&slot=countdown&cd=2027-03-01'],
    ['panel=year&panel2=stocks&stocks=2222,1120&slot=weather&seconds=1&yearstrip=1'], ['panel=adhkar&design=dayline&bar=prayers&sunrise=1&prayerbar=1'], ['panel=verse&design=clean&bar=weather&clockface=hands'],
    ['widget=1&panel=prayers&panel2=countdown'], ['widget=1&football=1'], ['matchpage=1'], ['widget=1&panel=nextprayer&panel2=fasting'], ['panel=prayers&panel2=countdown&slot=fasting&datenum=1&lang=en', en]];
  for (const [frag, file] of more) {
    if (file && !fs.existsSync(file)) continue;
    const q = await open(browser, frag + '&', file);
    await pass(q, 10);
    await q.evaluate(() => { MADE = 0; });
    await pass(q, 30);
    const n = await q.evaluate(() => [MADE, (window.BROKE || []).slice(0, 2).join()]);
    check(`${file ? 'English, ' : ''}${frag}: half an hour, no formatter made again`, n[0] === 0 && !n[1], n.join(' '));
    await q.context().close();
  }
  await browser.close();
}
if (fs.existsSync('/proc/self/smaps_rollup')) { // the process: its own memory, when no full clean-up comes
  const browser = await chromium.launch({ ...LAUNCH, args: ['--js-flags=--no-memory-reducer,--initial-old-space-size=1500'] }), p = await open(browser, 'panel=verse');
  const pids = async () => (await (await browser.newBrowserCDPSession()).send('SystemInfo.getProcessInfo')).processInfo.filter(x => x.type === 'renderer').map(x => x.id);
  const own = async () => Math.max(...(await pids()).map(id => { try { return +/^Anonymous:\s+(\d+)/m.exec(fs.readFileSync(`/proc/${id}/smaps_rollup`, 'utf8'))[1] / 1024; } catch (e) { return 0; } }));
  await pass(p, 60);
  const a = await own();
  await pass(p, 180);
  const b = await own();
  console.log(`     the page's process: ${a.toFixed(0)} MB after 1 hour, ${b.toFixed(0)} MB after 4`);
  check('3 hours more: the page\'s process grows by less than 15 MB an hour with no full clean-up (it was 70)', (b - a) / 3 < 15, `${((b - a) / 3).toFixed(1)} MB an hour`);
  await browser.close();
} else console.log('SKIP the process: no /proc here');
process.exit(failed ? 1 : 0);
