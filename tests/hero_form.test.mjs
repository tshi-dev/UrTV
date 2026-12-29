// 4.4 «tvOS» (#hero=1, docs/design/LAYOUT.md §11): one card at a time, large. Every kind of card in its form for that place (a label, a headline, a line, up to
// five small pairs, or a text), in both languages, with data and without, at 1080p and 720p: never empty, nothing outside the place, nothing over
// anything else; and whose turn it is (heroTurn): a game under way, a prayer within the hour, then the person's own order. Offline.
//   node tests/hero_form.test.mjs      (SHOTS=<dir> writes a picture of each)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { hear, heard } from './our_letters.mjs';
import { existsSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-05T14:00:00Z');   // Thursday 17:00 in Riyadh
const iso = ms => new Date(ms).toISOString().slice(0, 19);
const H = 3600000;
const ev = (id, h, hn, a, an, at, extra = {}) => ({ idEvent: id, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', idHomeTeam: h, idAwayTeam: a, strHomeTeam: hn, strAwayTeam: an,
  strStatus: 'NS', strTimestamp: iso(at), dateEvent: iso(at).slice(0, 10), strTime: iso(at).slice(11), strSport: 'Soccer', strSeason: '2026-2027', intRound: '11', ...extra });
const g = (id, h, hn, a, an, at, hs = null, as = null) => ({ id, lg: '4668', t: iso(at) + 'Z', r: '11', h, a, hn, an, hs, as, st: hs == null ? 'NS' : 'FT' });
const T = { hilal: ['136013', 'Al-Hilal'], nassr: ['136022', 'Al-Nassr'], ittihad: ['136018', 'Al-Ittihad'], shabab: ['136020', 'Al-Shabab'], ahli: ['137721', 'Al-Ahli'],
  ettifaq: ['136017', 'Al-Ettifaq'], fateh: ['136011', 'Al-Fateh'], qadsiah: ['136015', 'Al-Qadsiah'] };
const row = (k, pts, f) => ({ id: T[k][0], n: T[k][1], ar: '', p: 10, w: 0, d: 0, l: 0, gf: 0, ga: 0, pts, f });
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: '2026-11-05T00:00:00Z',
  table: [row('hilal', 30, 'wwdww'), row('nassr', 26, 'wdwlw'), row('ittihad', 24, 'wwlwd'), row('ahli', 22, 'dwwlw'), row('qadsiah', 18, 'lwdwl'), row('fateh', 17, 'wlldw'), row('ettifaq', 16, 'dlwdw'), row('shabab', 12, 'llldw')],
  last: [g('y1', ...T.ittihad, ...T.shabab, NOW - 22 * H, '0', '0'), g('y2', ...T.ahli, ...T.ettifaq, NOW - 20 * H, '3', '1')],
  next: [g('w1', ...T.ittihad, ...T.shabab, NOW + 1 * H), g('w2', ...T.ahli, ...T.fateh, NOW + 27 * H), g('w3', ...T.ettifaq, ...T.qadsiah, NOW + 51 * H)] };
// the cup files as sports_files.cup writes them: the knockout rounds with their ties (two legs, the aggregate), the league phase as groups
const tie = (a, an, b, bn, legs, ag) => ({ a, b, an, bn, legs, ...(ag ? { ag } : {}) });
const CUP = { v: 1, id: '4719', en: 'AFC Champions League Elite', ar: 'دوري أبطال آسيا للنخبة', season: '2025-2026', updated: 'x', table: [], last: [], next: [],
  cup: { rounds: [
    { r: '16', ar: 'دور الـ١٦', games: [], ties: [tie(T.hilal[0], T.hilal[1], '134000', 'Sepahan', [g('c1', ...T.hilal, '134000', 'Sepahan', NOW - 200 * H, '3', '1'), g('c1b', '134000', 'Sepahan', ...T.hilal, NOW - 30 * H, '1', '1')], [4, 2]),
      tie('134002', 'Al-Duhail', '134003', 'Persepolis', [], null)] },
    { r: '125', ar: 'ربع النهائي', games: [], ties: [tie('134001', 'Al-Sadd', T.hilal[0], T.hilal[1], [g('c2', '134001', 'Al-Sadd', ...T.hilal, NOW + 300 * H)], null)] }] } };
const row2 = (id, n, pts, f) => ({ id, n, ar: '', p: 4, w: 0, d: 0, l: 0, gf: 0, ga: 0, pts, f });
const PHASE = { v: 1, id: '4480', en: 'UEFA Champions League', ar: 'دوري أبطال أوروبا', season: '2026-2027', updated: 'x', table: [], last: [], next: [],
  cup: { phase: { md: 4, of: 8, groups: [[row2('1', 'A', 12, 'wwww'), row2('2', 'B', 10, 'wwdw'), row2('3', 'C', 9, 'wwwl'), row2('4', 'D', 9, 'wlww'), row2('5', 'E', 8, 'wwdl'),
    row2(T.nassr[0], T.nassr[1], 7, 'wdwl'), row2('7', 'G', 6, 'lwlw')], [row2('8', 'H', 12, 'wwww'), row2('9', 'I', 3, 'llwl')]] } } };
const INDEX = { v: 1, updated: 'x', leagues: { '4719': { en: 'AFC Champions League', ar: 'دوري أبطال آسيا للنخبة' } }, teams: { [T.hilal[0]]: { en: 'Al-Hilal', ar: 'الهلال', leagues: ['4668', '4719'] },
  [T.nassr[0]]: { en: 'Al-Nassr', ar: 'النصر', leagues: ['4668', '4480'] } } };
const F1 = { v: 1, updated: 'x', season: '2026', round: '24', name: 'Abu Dhabi Grand Prix', ar: 'جائزة أبوظبي الكبرى', circuit: 'Yas Marina Circuit', country: 'UAE',
  sessions: [{ k: 'fp1', t: '2026-12-04T09:30:00Z' }, { k: 'q', t: '2026-12-05T14:00:00Z' }, { k: 'race', t: '2026-12-06T13:00:00Z' }] };
const H2H = { v: 1, pair: '136013-136022', meetings: [g('m1', ...T.hilal, ...T.nassr, NOW - 900 * H, '2', '1'), g('m2', ...T.nassr, ...T.hilal, NOW - 1900 * H, '1', '1')] };
const KSA = { v: 1, id: '136137', en: 'Saudi Arabia', ar: 'السعودية', next: [{ id: 'n1', lg: '4500', s: '2026', t: iso(NOW + 100 * H) + 'Z', home: true, vs: '140000', vsn: 'Jordan', gf: null, ga: null, st: 'NS', r: '' }], last: [] };
const GAME = { before: ev('d1', ...T.hilal, ...T.nassr, NOW + 27.5 * H), live: ev('d1', ...T.hilal, ...T.nassr, NOW - 60 * 60000, { strStatus: '2H', intHomeScore: '2', intAwayScore: '1', strProgress: '60' }) };
const DAY = 864e5, day = k => new Date(NOW + 3 * H + k * DAY).toISOString().slice(0, 10);
const METEO = { current: { temperature_2m: 14.2, weather_code: 0, is_day: 1, relative_humidity_2m: 40, wind_speed_10m: 5 },
  daily: { time: [0, 1, 2, 3, 4, 5].map(day), weather_code: [0, 2, 61, 0, 3, 95], temperature_2m_max: [21, 22, 19, 20, 24, 23], temperature_2m_min: [9, 10, 8, 7, 11, 12] },
  hourly: { time: Array.from({ length: 48 }, (_, i) => day(Math.floor(i / 24)) + 'T' + String(i % 24).padStart(2, '0') + ':00'), weather_code: Array(48).fill(1), temperature_2m: Array.from({ length: 48 }, (_, i) => 10 + i % 12) } };
const SHOW = (id, name, when, ep) => ({ id, season: 2, number: ep, airdate: when, airstamp: when + 'T20:00:00+00:00', name: 'x', show: { id, name, type: 'Scripted', language: 'English', genres: ['Drama'], rating: { average: 8.4 }, premiered: '2024-01-01' } });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const json = (r, j) => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
const STOCKS = { '2222': { p: 27.45, v: 27.1, c: [27, 27.2, 27.45], at: NOW }, AAPL: { p: 231.4, v: 233, c: [233, 232, 231.4], at: NOW }, '1120': { p: 98.6, v: 98.6, c: [98, 98.6], at: NOW } };
async function open(file, kinds, { data = true, state = 'before', u = 1, extra = '', at = NOW, tasks = TASKS } = {}) {
  const ctx = await browser.newContext({ viewport: { width: Math.round(1000 * u), height: Math.round(388 * u) }, deviceScaleFactor: 1, timezoneId: 'Asia/Riyadh' });
  if (data) await ctx.addInitScript(s => { try { localStorage.setItem('stocks:1120,2222,AAPL', JSON.stringify(s)); } catch (e) {} }, STOCKS);
  await ctx.route(/^https?:/, r => {
    const x = r.request().url();
    if (x.endsWith('/master/dist/sports.js') || x.endsWith('/master/dist/sports-en.js')) return r.fulfill({ path: path.join(DIST, x.split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/(Thmanyah|Uthmanic)[\w-]+\.woff2$/.test(x) && existsSync(path.join(ROOT, 'assets/fonts', x.split('/').pop()))) return r.fulfill({ path: path.join(ROOT, 'assets/fonts', x.split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } });   // the real font where there is a copy
    if (!data) return r.abort();
    if (/api\.open-meteo\.com/.test(x)) return json(r, METEO);
    if (/api\.tvmaze\.com\/schedule\/web/.test(x)) return json(r, [SHOW(1, 'The Lord of the Rings: The Rings of Power', day(0), 3), SHOW(2, 'Slow Horses', day(1), 5)]);
    if (/api\.tvmaze\.com/.test(x)) return json(r, []);
    const a = /\/data-archive\/(.+)$/.exec(x), files = { 'sports/4668.json': SPORTS, 'sports/4719.json': CUP, 'sports/4480.json': PHASE, 'index.json': INDEX, 'f1/next.json': F1, 'h2h/136013-136022.json': H2H, 'teams/136137.json': KSA };
    if (a) return files[a[1]] ? json(r, files[a[1]]) : r.fulfill({ status: 404, body: '' });
    if (/eventsnext\.php\?id=136013/.test(x)) return json(r, { events: [GAME[state]] });
    if (/events|lookup/.test(x)) return json(r, { results: null, events: null, table: null });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  p.on('console', m => { if (m.type() === 'error' && /UrTV card/.test(m.text())) errors.push(m.text()); });
  await p.clock.setFixedTime(at);
  await p.goto('file://' + path.join(DIST, file) + `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&live=1&hero=1&u=${u}&gap=0`
    + `&home_panel=${kinds}${data ? '&teams=136013&leagues=Saudi-Arabian Pro League&stocks=2222,AAPL,1120&tasks=' + encodeURIComponent(tasks.join('\n')) : ''}` + extra);
  await p.waitForFunction(() => document.querySelector('html.ready'), null, { timeout: 8000 }).catch(() => {});
  await p.waitForTimeout(data ? 1100 : 600);
  await p.evaluate(() => { renderPanel(false); });
  await p.waitForTimeout(120);
  await hear(p);
  return { p, ctx, errors };
}
const look = p => p.evaluate(() => {
  const w = [...document.querySelectorAll('.mid .week')].filter(e => e.getClientRects().length), out = { shown: w.length };
  if (!w.length) return out;
  const el = w[0], t = q => { const e = el.querySelector(q); return e ? e.textContent.replace(/\s+/g, ' ').trim() : ''; }, box = e => { const r = document.createRange(); r.selectNodeContents(e); const b = r.getBoundingClientRect(); return [b.left, b.top, b.right, b.bottom].map(v => +v.toFixed(1)); };
  const parts = [...el.querySelectorAll('.hl,.hm,.hs,.hx > div')].map(e => [e.className || 'pair', ...box(e)]);
  const cut = [...el.querySelectorAll('.hx span,.hx b')].filter(e => e.scrollWidth > e.clientWidth + 1 || getComputedStyle(e).textOverflow === 'ellipsis').map(e => e.textContent);
  return { ...out, cut, l: t('.hl'), m: t('.hm'), s: t('.hs'), x: [...el.querySelectorAll('.hx > div')].map(e => [e.children[0].textContent, e.children[1].textContent, e.classList.contains('on')]), parts, album: el.classList.contains('cfalb'),
    size: Math.min(...[...el.querySelectorAll('.hm')].map(e => parseFloat(getComputedStyle(e).fontSize))), w: innerWidth, h: innerHeight };
});
const TASKS = ['موعد الأسنان الساعة ٥', 'شراء هدية لأم خالد من السوق قبل العشاء', 'تجديد الإقامة'];
function whole(c) {   // every line inside the place, none over another
  const e = 1.5, out = c.parts.filter(x => x[1] < -e || x[3] > c.w + e || x[2] < -e || x[4] > c.h + 6);
  const over = c.parts.some((a, i) => c.parts.some((b, k) => k > i && a[1] < b[3] - e && b[1] < a[3] - e && a[2] < b[4] - 14 && b[2] < a[4] - 14));
  return out.length || over || c.cut.length ? JSON.stringify([out, over, c.cut, c.parts]) : '';
}
const KINDS = ['nextprayer', 'nextmatch', 'hourly', 'prayers', 'prayerrow', 'forecast', 'matches', 'stocks', 'tasks', 'shows', 'today', 'year', 'smart', 'verse', 'hadith', 'wisdom', 'adhkar',
  'matchday', 'livenow', 'minitable', 'nextmatches', 'yesterday', 'weekend', 'cuppath', 'formula', 'national', 'album', 'countdown', 'fasting'];
const SHOTS = process.env.SHOTS, shot = async (p, n) => { if (SHOTS) await p.screenshot({ path: path.join(SHOTS, n + '.png'), style: 'html{background:#334!important}' }); };
const only = process.env.ONLY ? process.env.ONLY.split(',') : KINDS;
for (const file of ['tv.html', 'tv-en.html']) for (const data of [true, false]) for (const [u, tag] of data ? [[1, '1080'], [2 / 3, '720']] : [[1, '1080']]) {
  for (const kind of only) {
    const { p, ctx, errors } = await open(file, kind, { data, u }), c = await look(p), name = `${file} ${tag} ${data ? 'data' : 'nothing loaded'}: ${kind}`;
    if (process.env.SAY) console.log('   ', kind, '|', c.l, '|', c.m, '|', c.s, '|', JSON.stringify(c.x), '|', c.size);
    check(`${name}: one card, a label and a headline, all inside its place`, c.shown === 1 && !errors.length && (c.album || c.l && c.m && c.size >= 22 * u - .1 && !whole(c)), JSON.stringify([c.l, c.m, c.s, c.x, c.size]) + errors.join(' | ') + (c.album ? '' : whole(c)));
    await shot(p, `${file.replace('.html', '')}-${tag}-${data ? 'data' : 'empty'}-${kind}`);
    await ctx.close();
  }
}
const turn = (p, step, held = false) => p.evaluate(([s, h]) => JSON.parse(heroTurn(s, h)), [step, held]);
{   // the approved prayer card
  const { p, ctx } = await open('tv.html', 'nextprayer', { at: NOW - 13 * 60000 }), c = await look(p);
  check('the prayer card says the approved words: the prayer and its time, what is left and the iqama, the five prayers with the next one marked',
    c.l === 'الصلاة القادمة' && /^المغرب [٠-٩:]+ م$/.test(c.m) && /^بعد .+ الإقامة [٠-٩:]+$/.test(c.s) && c.x.length === 5 && c.x.filter(x => x[2]).map(x => x[0]).join() === 'المغرب' && c.x[0][0] === 'الفجر', JSON.stringify(c));
  const t = await turn(p, 0);
  check('the launcher is told where every line is, and how see-through', t.n === 1 && t.r.length === 13 && t.r.every(r => r.length === 5 && r[2] > 0 && r[3] > 0 && r[4] > .7 && r[4] <= 1) && t.say.includes('المغرب'), JSON.stringify(t));
  await ctx.close();
}
{   // a game under way
  const { p, ctx } = await open('tv.html', 'nextprayer,hourly,nextmatch', { state: 'live' }), t = await turn(p, 0), c = await look(p);
  check('a game under way comes first, whatever its place among the cards', t.i === 0 && t.k === 'matches' && /^مباشر/.test(c.l) && /٦٠/.test(c.l) && c.m === 'الهلال ٢ - ١ النصر' && /دوري روشن/.test(c.s), JSON.stringify([t, c]));
  const a = await turn(p, 2), b = await turn(p, 2), d = await turn(p, 2);
  check('then the person’s own order, and round again', [a, b, d].map(x => x.k).join() === 'nextprayer,hourly,matches', [a, b, d].map(x => x.k).join());
  const e = await turn(p, -1);
  check('by hand: the one before', e.k === 'hourly', e.k);
  await ctx.close();
}
{   // a prayer within the hour goes before the person's first card; a farther one does not
  const { p, ctx } = await open('tv.html', 'year,nextprayer,tasks', { at: Date.parse('2026-11-05T13:40:00Z') }), t = await turn(p, 0);
  check('a prayer within 60 minutes comes first', t.k === 'nextprayer', t.k);
  const a = await turn(p, 1), b = await turn(p, 0), h = await turn(p, 2, true);
  check('then the first of the person’s cards; asked again it stays, and with the focus on it too', a.k === 'year' && b.k === 'year' && h.k === 'year', [a.k, b.k, h.k].join());
  await ctx.close();
  const far = await open('tv.html', 'year,nextprayer,tasks', { at: Date.parse('2026-11-05T19:00:00Z') }), f = await turn(far.p, 0);
  check('a prayer farther than that: the person’s own order', f.k === 'year' && f.i === 0, f.k);
  await far.ctx.close();
}
{   // a game that starts while the cards turn is shown at the next turn
  const { p, ctx } = await open('tv.html', 'year,tasks,nextmatch'), a = [await turn(p, 0), await turn(p, 2)];
  await p.evaluate(ev => { MATCHES[136013] = ev; }, GAME.live);
  const b = await turn(p, 2);
  check('a game that has just started is the next turn', a.map(x => x.k).join() === 'year,tasks' && b.k === 'matches' && b.i === 0, JSON.stringify([a, b]));
  await ctx.close();
}
for (const file of ['tv.html', 'tv-en.html']) for (const u of [1, 2 / 3]) {   // a word longer than the place itself, as the first task and as the second
  const long = 'ا'.repeat(30) + 'ن'.repeat(170);
  for (const [tasks, where] of [[[long, 'شراء هدية'], '.hm'], [['شراء هدية', long], '.hs'], [['a', 'W'.repeat(120)], '.hs']]) {
    const { p, ctx } = await open(file, 'tasks', { u, tasks }), c = await look(p);
    const w = await p.evaluate(s => { const e = document.querySelector('.hf ' + s); return [e.scrollWidth, e.clientWidth, e.textContent.length]; }, where);
    check(`${file} ${u === 1 ? 1080 : 720}: a task of one endless word (${where}) goes on in the next line, whole`, w[0] <= w[1] + 1 && w[2] >= 60 && !whole(c), JSON.stringify([w, whole(c)]));
    await ctx.close();
  }
}
{   // WebView 58 has no margin-inline-start (Chrome 69): the pairs stand apart there by the older name
  const css = (await import('node:fs')).readFileSync(path.join(ROOT, 'src/template.html'), 'utf8').match(/html\.hero li\.hf \.hx[^{]*\{[^}]*\}/g).filter(x => x.includes('margin-inline-start'));
  check('every margin at the start side has its older name before it (WebView 58)', css.length === 3 && css.every(x => /-webkit-margin-start:([^;}]+);margin-inline-start:\1[;}]/.test(x)), css.join(' '));
}
{   // the words read on the photo: the page draws no glass of its own
  const { p, ctx } = await open('tv.html', 'verse'), bg = await p.evaluate(() => { const c = getComputedStyle(document.querySelector('.mid .week')), q = document.querySelector('.hm.quran .qt'); return [c.backgroundColor, c.boxShadow, q && getComputedStyle(q).fontFamily]; });
  check('no box under the words; a verse in the Quran’s own face', /rgba\(0, 0, 0, 0\)/.test(bg[0]) && bg[1] === 'none' && /^"?UthmanicHafs/.test(bg[2] || ''), bg.join(' | '));
  await ctx.close();
}
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
console.log(failed ? failed + ' failed' : 'all passed');
process.exit(failed ? 1 : 0);
