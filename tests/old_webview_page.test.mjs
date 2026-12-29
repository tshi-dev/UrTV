// 4.4 (the emulator matrix, Android 8.0 to 10): the page in an engine without what Chrome 58 to 86 lacked, taken away before it loads: AbortController,
// Object.fromEntries, Array flat/flatMap, inset-inline in the sheet and in the script's styles, CSS.supports for clamp and inset-inline, the flex gap's measure, and an Intl that knows the
// Hijri day and year but gives a Gregorian month name. Live data arrives and a late answer ends in time, the Hijri date is right, the cards stand apart, the
// words keep their sizes, and a load that failed is asked again soon.   node tests/old_webview_page.test.mjs
import { chromium } from 'playwright';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if(!ok) failed++; };
const DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
const NOW = '2026-12-22T04:00:00Z';   // 13 Rajab 1448, 7:00 in Riyadh

const OLD = () => {
  delete window.AbortController; delete Object.fromEntries; delete Array.prototype.flat; delete Array.prototype.flatMap;
  const sup = CSS.supports.bind(CSS);
  CSS.supports = (...a) => /inset-inline|clamp\(/.test(a.join(':')) ? false : sup(...a);
  // the flex gap's probe (two empty children 1px apart) is as tall as nothing
  const h = Object.getOwnPropertyDescriptor(Element.prototype, 'scrollHeight');
  Object.defineProperty(Element.prototype, 'scrollHeight', { configurable: true, get(){ return /row-gap/.test(this.getAttribute('style') || '') ? 0 : h.get.call(this); } });
};
const BAD_INTL = () => {   // the Hijri day and year, and the Gregorian month
  const D = Intl.DateTimeFormat, UQ = /islamic(-umalqura)?/;
  Intl.DateTimeFormat = function(l, o){
    const f = new D(l, o);
    if(!UQ.test(String(l))) return f;
    const g = new D(String(l).replace(UQ, 'gregory'), o), parts = d => { const m = g.formatToParts(d).find(x => x.type === 'month'); return f.formatToParts(d).map(x => x.type === 'month' && m ? m : x); };
    return { formatToParts: parts, format: d => parts(d).map(x => x.value).join(''), resolvedOptions: () => f.resolvedOptions() };
  };
};

const day = k => new Date(Date.parse(NOW) + 108e5 + k * 864e5).toISOString().slice(0, 10);
const wx = { current: { temperature_2m: 9, weather_code: 0, visibility: 20000, relative_humidity_2m: 40, wind_speed_10m: 8, apparent_temperature: 7, is_day: 0 },
  hourly: { time: Array.from({ length: 120 }, (_, i) => `${day(Math.floor(i / 24))}T${String(i % 24).padStart(2, '0')}:00`), temperature_2m: Array.from({ length: 120 }, (_, i) => 7 + i % 12), weather_code: Array(120).fill(0) },
  daily: { time: [0, 1, 2, 3, 4].map(day), temperature_2m_max: [18, 19, 20, 21, 19], temperature_2m_min: [7, 8, 8, 9, 7], weather_code: [0, 1, 2, 3, 0], sunrise: [0, 1, 2, 3, 4].map(k => day(k) + 'T06:32'), sunset: [0, 1, 2, 3, 4].map(k => day(k) + 'T17:10') } };
const markets = { updated: NOW, quotes: Object.fromEntries(['^TASI.SR', '^GSPC', 'BTC-USD', '2222.SR', '1120.SR'].map((s, i) => [s, { p: 26.24 + i * 7, v: 26.1 + i * 7, c: [26, 26.1, 26.3], t: NOW }])) };

const browser = await chromium.launch({ args: ['--allow-file-access-from-files'], ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) });
async function open(hash, { file = 'tv.html', old = true, intl = false, w = 960, h = 540, fail = () => false, bare = () => false, tz = 'Asia/Riyadh', wait = 2500 } = {}){
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, timezoneId: tz });
  const asked = [], errors = [], t0 = Date.now();
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), json = o => r.fulfill({ json: o, headers: { 'Access-Control-Allow-Origin': '*' } });
    if(u.startsWith('https://page.test/')){
      const f = u.slice(18).split('?')[0];
      let s; try{ s = readFileSync(path.join(DIST, f), 'utf8'); }catch(e){ return r.abort(); }
      if(old) s = s.replace(/(?<![\w-])inset-(?:inline|block)(?:-start|-end)?:[^;}"]*/g, '');   // an engine without it drops the declaration
      return r.fulfill({ body: s, contentType: f.endsWith('js') ? 'text/javascript' : 'text/html; charset=utf-8' });
    }
    const kind = /air-quality/.test(u) ? 'air' : /api\.open-meteo\.com/.test(u) ? 'wx' : /markets\.json/.test(u) ? 'markets' : '';
    if(kind) asked.push([kind, Date.now() - t0]);
    if(!kind || fail(kind, asked.filter(x => x[0] === kind).length)) return r.abort();
    if(bare(kind, asked.filter(x => x[0] === kind).length)) return json({ ...wx, hourly: {} });   // an answer, but without the hours
    return json(kind === 'wx' ? wx : kind === 'markets' ? markets : { current: { pm10: 20, dust: 5 } });
  });
  const p = await ctx.newPage();
  p.on('pageerror', e => errors.push(e.message));
  if(old) await p.addInitScript(OLD);
  if(intl) await p.addInitScript(BAD_INTL);
  await p.clock.install({ time: new Date(NOW) });
  await p.goto(`https://page.test/${file}#lat=24.6877&lon=46.7219&city=x&tz=Asia/Riyadh&gap=0&${hash}`);
  await p.waitForTimeout(wait);
  return { p, asked, errors, close: () => ctx.close() };
}

// ---- 2: live data without AbortController, and time limits that still hold
for(const file of ['tv.html', 'tv-en.html']){
  const x = await open('widget=1&home_panel=stocks,hourly&panel=stocks&stocks=2222,1120', { file, w: 461, h: 250 });
  const t = await x.p.evaluate(() => ({ body: document.body.innerText.replace(/[٠-٩]/g, d => '٠١٢٣٤٥٦٧٨٩'.indexOf(d)), ac: typeof AbortController }));
  check(`${file} without AbortController: the stock's price and the hours' degrees are there`, t.ac === 'undefined' && /47[.٫]24/.test(t.body) && /\d+°/.test(t.body), JSON.stringify(t.body.slice(0, 200)));
  check(`${file}: no page error`, !x.errors.length, x.errors.join(' | '));
  await x.close();
}
for(const old of [true, false]){
  const x = await open('', { old, wait: 300 });
  await x.p.evaluate(() => { window.__r = {}; const real = window.fetch;
    window.fetch = u => u === 'hang' ? new Promise(() => {}) : u === 'slow' ? Promise.resolve({ ok: true, status: 200, json: () => new Promise(() => {}) }) : u === 'good' ? Promise.resolve({ ok: true, status: 200, json: async () => ({ a: 1 }) }) : u === 'down' ? Promise.reject(new TypeError('x')) : real(u);
    const put = (k, p) => p.then(v => { __r[k] = JSON.stringify(v); }, e => { __r[k] = e.name; });
    put('hang', fetchT('hang', 400)); put('slow', fetchT('slow', 400).then(r => r.json())); put('good', fetchT('good', 400).then(r => r.json())); put('down', fetchT('down', 400)); });
  await x.p.waitForTimeout(900);
  const r = await x.p.evaluate(() => __r);
  check(`fetchT ${old ? 'without' : 'with'} AbortController: no answer, and an answer whose body never ends, end in time with AbortError; a good one and a refused one as always`,
    r.hang === 'AbortError' && r.slow === 'AbortError' && r.good === '{"a":1}' && r.down === 'TypeError', JSON.stringify(r));
  await x.close();
}

// ---- 3: the Hijri date
const uq = new Intl.DateTimeFormat('en-u-ca-islamic-umalqura-nu-latn', { timeZone: 'UTC', day: 'numeric', month: 'numeric', year: 'numeric' });
const START = Date.UTC(2024, 6, 7, 12), DAYS = 1772;   // 1 Muharram 1446 to the last day of 1450
const want = Array.from({ length: DAYS }, (_, k) => { const p = Object.fromEntries(uq.formatToParts(START + k * 864e5).map(x => [x.type, parseInt(x.value, 10)])); return [p.year, p.month, p.day].join('/'); });
check('the days compared are 1 Muharram 1446 to the end of 1450', want[0] === '1446/1/1' && /^1450\/12\/(29|30)$/.test(want[DAYS - 1]), want[0] + ' ' + want[DAYS - 1]);
for(const [why, intl, tz] of [['an Intl that gives a Gregorian month', true, 'Asia/Riyadh'], ['a new Intl', false, 'Asia/Riyadh'], ['a TV set to New York', true, 'America/New_York']]){
  const x = await open('', { intl, tz, wait: 600 });
  const got = await x.p.evaluate(([a, n]) => Array.from({ length: n }, (_, k) => { const h = typeof hijriOf === 'function' ? hijriOf(new Date(a + k * 864e5)) : {}; return [h.y, h.m, h.d].join('/'); }), [START, DAYS]);
  const bad = got.map((g, k) => g === want[k] ? null : `${want[k]}: ${g}`).filter(Boolean);
  check(`${why}: all ${DAYS} days of 1446 to 1450 are Umm al-Qura's`, !bad.length, `${bad.length}: ${bad.slice(0, 3).join(', ')}`);
  await x.close();
}
for(const [file, hash, text] of [['tv.html', '', 'الثلاثاء، ١٣ رجب ١٤٤٨ هـ'], ['tv-en.html', '', 'Tuesday, 13 Rajab 1448 AH'], ['tv.html', 'datenum=1', '١٣/٠٧/١٤٤٨'], ['tv.html', 'hijri=-1', 'الثلاثاء، ١٢ رجب ١٤٤٨ هـ']]){
  const seen = [];
  for(const intl of [true, false]){ const x = await open(hash, { file, intl, old: intl, wait: 600 }); seen.push(await x.p.evaluate(() => document.getElementById('hijri').textContent)); await x.close(); }
  check(`${file} ${hash || 'as it is'}: «${text}» with the wrong Intl and with a new one`, seen[0] === seen[1] && seen[0].includes(text), seen.join(' | '));
}
const names = Array.from({ length: 12 }, (_, m) => new Intl.DateTimeFormat('ar-SA-u-ca-islamic-umalqura', { timeZone: 'UTC', month: 'long' }).format(START + want.indexOf(`1446/${m + 1}/15`) * 864e5));
{ const x = await open('', { wait: 300 }); const own = await x.p.evaluate(() => HIJRI_MONTHS); check('our month names are the ones a new Android writes', own.join() === names.join(), own.join() + ' / ' + names.join()); await x.close(); }

// ---- 6: the football home's cards, and what has a place by a logical side
for(const file of ['tv.html', 'tv-en.html']){
  const box = async old => { const x = await open('widget=1&football=1', { file, old }); const r = await x.p.evaluate(() => ['fb-mt', 'fb-pr', 'fb-wx', 'fb-row'].map(i => { const b = document.getElementById(i).getBoundingClientRect(); return [b.left, b.top, b.width, b.height].map(Math.round); })); await x.close(); return r; };
  const [a, b] = [await box(true), await box(false)];
  const over = (p, q) => p[0] < q[0] + q[2] && q[0] < p[0] + p[2];
  check(`${file}: the football home's three cards stand beside each other without inset-inline, where they are with it`, a.every(q => q[2] > 50) && !over(a[0], a[1]) && !over(a[1], a[2]) && !over(a[0], a[2]) && a.join('|') === b.join('|'), a.join(' | ') + ' // ' + b.join(' | '));
}

// ---- R-1634 «مكان جلوسك» there: the window changes its size (the sheet is worked out anew for it), and the words keep the size the person chose
for(const sit of ['near', 'farther']){
  const words = x => x.p.evaluate(() => [...document.querySelectorAll('body *')].filter(e => e.offsetWidth && typeof e.className === 'string').map(e => (e.id || '') + '.' + e.className + ' ' + parseFloat(getComputedStyle(e).fontSize).toFixed(1)));
  const x = await open('design=clean&panel=prayers&sit=' + sit, { w: 960, h: 540, wait: 1500 }), small = await words(x);
  await x.p.setViewportSize({ width: 1280, height: 720 }); await x.p.waitForTimeout(400);
  const y = await open('design=clean&panel=prayers&sit=' + sit, { w: 1280, h: 720, wait: 1900 }), a = await words(x), b = new Set(await words(y)), bad = a.filter(w => !b.has(w));
  check(`R-1634 ${sit}: after the window grew the words are as large as on a page that opened in it`, a.length > 20 && a.join() !== small.join() && !bad.length && !x.errors.length, bad.slice(0, 6).join(' | ') + x.errors.join());
  await x.close(); await y.close();
}

// ---- 9: the gaps as margins, and the sizes that clamp() gave
for(const [what, hash, w, h] of [['the screensaver', 'stocks=2222,1120&clocksize=small&panel=hourly&panel2=stocks&prayerbar=1', 960, 540], ['the home\'s three small cards', 'widget=1&panel=stocks&home_panel=stocks,hourly,verse&stocks=2222,1120', 461, 250]]){
  const look = async old => { const x = await open(hash, { old, w, h, wait: 3500 }); const r = await x.p.evaluate(() => {
      const glued = [], size = {};
      document.querySelectorAll('body *').forEach(el => {
        const cs = getComputedStyle(el);
        if(el.id || el.className && typeof el.className === 'string') (size[(el.id || '') + '.' + el.className] = size[(el.id || '') + '.' + el.className] || cs.fontSize);
        const col = cs.flexDirection.indexOf('column') === 0, gap = parseFloat(col ? cs.rowGap : cs.columnGap) || 0;
        if(!/flex/.test(cs.display) || !gap || !el.offsetWidth) return;
        const kids = [...el.children].filter(c => { const k = getComputedStyle(c); return k.display !== 'none' && !/absolute|fixed/.test(k.position); });
        kids.slice(1).forEach(c => { const k = getComputedStyle(c), m = parseFloat(col ? (cs.flexDirection === 'column' ? k.marginTop : k.marginBottom) : (cs.direction === 'rtl') === (cs.flexDirection === 'row') ? k.marginRight : k.marginLeft); if(m < gap - .1) glued.push(el.id + '.' + el.className + '>' + c.className); });
      });
      return { glued, size };
    }); await x.close(); return r; };
  const [a, b] = [await look(true), await look(false)];
  check(`${what}: every child of a flex box with a gap has it as a margin on an engine without the flex gap`, !a.glued.length && b.glued.length > 3, a.glued.slice(0, 5).join(', ') + ' / new: ' + b.glued.length);
  const keys = Object.keys(b.size).filter(k => a.size[k]), off = keys.filter(k => Math.abs(parseFloat(a.size[k]) - parseFloat(b.size[k])) > .6);
  check(`${what}: the words keep their sizes without clamp() (${keys.length} kinds)`, keys.length > 40 && !off.length, off.slice(0, 6).map(k => `${k} ${a.size[k]} for ${b.size[k]}`).join(', '));
}

// ---- 8: a load that got nothing is asked again soon, and not after it got an answer
for(const [what, kind, hash, seen] of [['the hours', 'wx', 'widget=1&home_panel=hourly&panel=hourly', /\d+°/], ['the stocks', 'markets', 'widget=1&home_panel=stocks&panel=stocks&stocks=2222', /47[.٫]24/]]){
  const x = await open(hash, { old: false, w: 461, h: 250, fail: (k, n) => k === kind && n === 1, wait: 9000 });
  const t = await x.p.evaluate(() => document.body.innerText.replace(/[٠-٩]/g, d => '٠١٢٣٤٥٦٧٨٩'.indexOf(d)));
  const at = x.asked.filter(a => a[0] === kind).map(a => a[1]);
  check(`${what}: asked as the card opens (${at[0]} ms), again within 8 seconds of a failure, and the card fills by itself`, at[0] < 2500 && at.length >= 2 && at[1] - at[0] < 8000 && seen.test(t), JSON.stringify(at) + ' ' + JSON.stringify(t.slice(0, 120)));
  await x.p.waitForTimeout(7000);
  const more = x.asked.filter(a => a[0] === kind).length;
  check(`${what}: … and not asked again after the answer`, more === at.length, `${at.length} then ${more}`);
  await x.close();
}
{ // an answer without hours never empties the card, and is asked again (Codex)
  const x = await open('widget=1&home_panel=hourly&panel=hourly', { old: false, w: 461, h: 250, bare: (k, n) => k === 'wx' && n === 1, wait: 9000 });
  const t = await x.p.evaluate(() => document.body.innerText), n = x.asked.filter(a => a[0] === 'wx').length;
  check('the hours: an answer without them is asked again, and the card fills by itself', n >= 2 && /[\d٠-٩]+°/.test(t), n + ' ' + JSON.stringify(t.slice(0, 120)));
  await x.close();
}
{
  const x = await open('widget=1&home_panel=hourly&panel=hourly', { old: false, w: 461, h: 250, bare: (k, n) => k === 'wx' && n === 2 });
  const [was, now] = await x.p.evaluate(async () => { const n = HOURLY.length; await loadWeather(); return [n, HOURLY.length]; });
  check('the hours: a later answer without them leaves the ones on the card', was > 0 && now === was && x.asked.filter(a => a[0] === 'wx').length === 2, `${was} then ${now}`);
  await x.close();
}
await browser.close();
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
