// R-1422 «زجاج البطاقات»: every word of every kind of card on the person's own glass, on the brightest ground a level may ever show (GlassStyle.GLASS_MOST), at least 4.5:1
// (3:1 for large words), Arabic and English, by day and at night, in the cards' own form, in the row and on the couch. Offline.
//   node tests/glass_words.test.mjs      (SAY=1 prints the lowest word of every card)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { readFileSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const src = readFileSync(path.join(ROOT, 'android/launcher/src/main/java/sa/urtv/home/GlassStyle.java'), 'utf8');
const hex = n => parseInt(new RegExp(n + '\\s*=\\s*0x([0-9A-Fa-f]{8})').exec(src)[1], 16), most = hex('GLASS_MOST'), sub = hex('GLASS_SUB');
const rgb = c => [c >>> 16 & 255, c >>> 8 & 255, c & 255], SUB = `rgba(${rgb(sub)},${((sub >>> 24) / 255).toFixed(3)})`;
const NOW = Date.parse('2026-11-05T14:00:00Z'), H = 3600000, DAY = 864e5, iso = ms => new Date(ms).toISOString().slice(0, 19), day = k => new Date(NOW + 3 * H + k * DAY).toISOString().slice(0, 10);
const T = { hilal: ['136013', 'Al-Hilal'], nassr: ['136022', 'Al-Nassr'], ittihad: ['136018', 'Al-Ittihad'], shabab: ['136020', 'Al-Shabab'] };
const g = (id, h, a, at, hs = null, as = null) => ({ id, lg: '4668', t: iso(at) + 'Z', r: '11', h: h[0], a: a[0], hn: h[1], an: a[1], hs, as, st: hs == null ? 'NS' : 'FT' });
const row = (k, pts, f) => ({ id: T[k][0], n: T[k][1], ar: '', p: 10, w: 0, d: 0, l: 0, gf: 0, ga: 0, pts, f });
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', table: [row('hilal', 30, 'wwdww'), row('nassr', 26, 'wdwlw'), row('ittihad', 24, 'wwlwd'), row('shabab', 12, 'llldw')],
  last: [g('y1', T.ittihad, T.shabab, NOW - 22 * H, '0', '0')], next: [g('w1', T.ittihad, T.shabab, NOW + H), g('w2', T.hilal, T.nassr, NOW + 27 * H)] };
const F1 = { v: 1, updated: 'x', season: '2026', round: '24', name: 'Abu Dhabi Grand Prix', ar: 'جائزة أبوظبي الكبرى', circuit: 'Yas Marina Circuit', country: 'UAE', sessions: [{ k: 'q', t: '2026-12-05T14:00:00Z' }, { k: 'race', t: '2026-12-06T13:00:00Z' }] };
const KSA = { v: 1, id: '136137', en: 'Saudi Arabia', ar: 'السعودية', next: [{ id: 'n1', lg: '4500', s: '2026', t: iso(NOW + 100 * H) + 'Z', home: true, vs: '140000', vsn: 'Jordan', gf: null, ga: null, st: 'NS', r: '' }], last: [] };
const GAME = { idEvent: 'd1', idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', idHomeTeam: T.hilal[0], idAwayTeam: T.nassr[0], strHomeTeam: 'Al-Hilal', strAwayTeam: 'Al-Nassr', strStatus: '2H', strProgress: '60', intHomeScore: '2', intAwayScore: '1',
  strTimestamp: iso(NOW - H), dateEvent: iso(NOW).slice(0, 10), strTime: iso(NOW - H).slice(11), strSport: 'Soccer', strSeason: '2026-2027', intRound: '11' };
const METEO = { current: { temperature_2m: 14.2, weather_code: 0, is_day: 1, relative_humidity_2m: 40, wind_speed_10m: 5 }, daily: { time: [0, 1, 2, 3, 4, 5].map(day), weather_code: [0, 2, 61, 0, 3, 95], temperature_2m_max: [21, 22, 19, 20, 24, 23], temperature_2m_min: [9, 10, 8, 7, 11, 12] },
  hourly: { time: Array.from({ length: 48 }, (_, i) => day(Math.floor(i / 24)) + 'T' + String(i % 24).padStart(2, '0') + ':00'), weather_code: Array(48).fill(1), temperature_2m: Array.from({ length: 48 }, (_, i) => 10 + i % 12) } };
const SHOW = (id, name, when, ep) => ({ id, season: 2, number: ep, airdate: when, airstamp: when + 'T20:00:00+00:00', name: 'x', show: { id, name, type: 'Scripted', language: 'English', genres: ['Drama'], rating: { average: 8.4 }, premiered: '2024-01-01' } });
const STOCKS = { '2222': { p: 27.45, v: 27.1, c: [27, 27.2, 27.45], at: NOW }, AAPL: { p: 231.4, v: 233, c: [233, 232, 231.4], at: NOW }, '1120': { p: 98.6, v: 98.6, c: [98, 98.6], at: NOW } };
const KINDS = [...(/PANELS = \{([\s\S]*?)\n    \};/.exec(readFileSync(path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver/Prefs.java'), 'utf8'))[1]).matchAll(/\{"(\w+)",/g)].map(m => m[1]).filter(k => k !== 'none');
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), json = (r, j) => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
async function open(file, kinds, form, night) {
  const ctx = await browser.newContext({ viewport: { width: 1548, height: form === '&couch=1' ? 128 : 620 }, timezoneId: 'Asia/Riyadh' });
  await ctx.addInitScript(s => { try { localStorage.setItem('stocks:1120,2222,AAPL', JSON.stringify(s)); } catch (e) {} }, STOCKS);
  await ctx.route(/^https?:/, r => {
    const x = r.request().url(), a = /\/data-archive\/(.+)$/.exec(x), files = { 'sports/4668.json': SPORTS, 'f1/next.json': F1, 'teams/136137.json': KSA };
    if (/\/master\/dist\/sports(-en)?\.js$/.test(x)) return r.fulfill({ path: path.join(DIST, x.split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/api\.open-meteo\.com/.test(x)) return json(r, METEO);
    if (/api\.tvmaze\.com\/schedule\/web/.test(x)) return json(r, [SHOW(1, 'The Rings of Power', day(0), 3), SHOW(2, 'Slow Horses', day(1), 5)]);
    if (a) return files[a[1]] ? json(r, files[a[1]]) : r.fulfill({ status: 404, body: '' });
    if (/eventsnext\.php\?id=136013/.test(x)) return json(r, { events: [GAME] });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(DIST, file) + `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&live=1&u=1${form.includes('islam') ? form : '&row=1&gap=0' + form}`
    + `&hpanel=rgba(0,0,0,0)&hline=rgba(0,0,0,0)&hink=rgba(255,255,255,1)&hsub=${SUB}&hacc=rgba(255,255,255,1)&lg=1`
    + `&home_panel=${kinds}&teams=136013&leagues=Saudi-Arabian Pro League&stocks=2222,AAPL,1120&tasks=${encodeURIComponent('شراء هدية\nموعد الأسنان')}`);
  await p.waitForFunction(() => document.querySelector('html.ready'), null, { timeout: 8000 }).catch(() => {});
  await p.waitForTimeout(900);
  if (night) await p.evaluate(() => document.documentElement.classList.add('nt'));
  await p.evaluate(() => renderPanel(false));
  await p.waitForTimeout(700);   // the colours' own change
  const words = await p.evaluate(ground => {
    const lin = v => (v /= 255) <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4), lum = c => .2126 * lin(c[0]) + .7152 * lin(c[1]) + .0722 * lin(c[2]);
    const parse = c => { const m = (c.match(/[\d.]+/g) || []).map(Number); return m.length < 3 ? [0, 0, 0, 0] : [m[0], m[1], m[2], m.length > 3 ? m[3] : 1]; };
    return [...document.querySelectorAll('.mid .week')].filter(w => w.getClientRects().length).map(w => {
      const out = [], walk = document.createTreeWalker(w, NodeFilter.SHOW_TEXT);
      for (let n = walk.nextNode(); n; n = walk.nextNode()) {
        const e = n.parentElement, s = getComputedStyle(e), b = e.getBoundingClientRect();
        if (!n.textContent.trim() || !b.width || !b.height || s.visibility === 'hidden') continue;
        let a = 1, bg = ground; const own = [];
        for (let x = e; x && x !== document.body; x = x.parentElement) { const t = getComputedStyle(x), k = parse(t.backgroundColor); a *= +t.opacity; if (k[3] > 0) own.unshift(k); }
        for (const k of own) bg = bg.map((v, i) => v * (1 - k[3]) + k[i] * k[3]);
        const c = parse(s.color); a *= c[3];
        if (!a) continue;
        const f = bg.map((v, i) => v * (1 - a) + c[i] * a), l = [lum(f), lum(bg)].sort((x, y) => y - x), px = parseFloat(s.fontSize);
        out.push([+((l[0] + .05) / (l[1] + .05)).toFixed(2), px >= 32 || px >= 25 && +s.fontWeight >= 700 ? 3 : 4.5, e.className || e.parentElement.className, n.textContent.trim().slice(0, 14), s.color, +a.toFixed(2)]);
      }
      return out.sort((x, y) => x[0] / x[1] - y[0] / y[1]);
    });
  }, rgb(most));
  await ctx.close();
  return { words, errors };
}
const only = process.env.ONLY ? process.env.ONLY.split(',') : KINDS; let least = 99, n = 0;
check('the kinds of card are read from the app (' + KINDS.length + ')', KINDS.length > 25, KINDS.join());
for (const file of ['tv.html', 'tv-en.html']) for (const form of ['', '&couch=1']) for (const night of [false, true]) for (let i = 0; i < only.length; i += 3) {
  const set = only.slice(i, i + 3), { words, errors } = await open(file, set.join(','), form, night), low = words.flatMap(w => w.filter(x => x[0] < x[1]));
  for (const w of words) { n += w.length; if (w.length) least = Math.min(least, w[0][0]); if (process.env.SAY) console.log('   ', set.join(), JSON.stringify(w[0])); }
  check(`${file}${form} ${night ? 'night' : 'day'}: ${set.join(' ')}: every word reads on the brightest glass`, words.length > 0 && !errors.length && !low.length, errors.join(' | ') + JSON.stringify(low.slice(0, 6)));
}
// the look «إسلامي» has a form of its own (one wide band, two cards under it)
if (!process.env.ONLY) for (const file of ['tv.html', 'tv-en.html']) for (const night of [false, true]) {
  const { words, errors } = await open(file, 'prayerrow,verse,khatma', '&frost=1&islam=1&khatma=' + encodeURIComponent('12;;;'), night), low = words.flatMap(w => w.filter(x => x[0] < x[1]));
  for (const w of words) { n += w.length; if (w.length) least = Math.min(least, w[0][0]); }
  check(`${file} ${night ? 'night' : 'day'}: the look «إسلامي»: every word of its three cards reads on the brightest glass`, words.length === 3 && words.every(w => w.length > 1) && !errors.length && !low.length, words.length + ' ' + errors.join(' | ') + JSON.stringify(low.slice(0, 6)));
}
console.log(`measured: ${n} words, the lowest ${least}:1 on ${most.toString(16)}`);
await browser.close();
console.log(failed ? `\n${failed} FAILED` : '\nALL PASSED'); process.exit(failed ? 1 : 0);
