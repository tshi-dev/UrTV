// 4.4 «كنبة» (#couch=1, docs/design/LAYOUT.md §10): every kind of card in the one low form of the couch row (a label, one strong line, two short lines
// beside it, or a short text), in both languages, with data and without, one to three cards, at 1080p and 720p: never empty, never left out,
// nothing outside its card and nothing over anything else. Offline.
//   node tests/couch_form.test.mjs      (SHOTS=<dir> writes a picture of each)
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
async function open(file, kinds, { data = true, state = 'before', width = 1548, height = 128, u = 1, extra = '', at = NOW, ink = '&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,0.8)', form = 'row=1&couch=1' } = {}) {
  const ctx = await browser.newContext({ viewport: { width: Math.round(width * u), height: Math.round(height * u) }, deviceScaleFactor: 1, timezoneId: 'Asia/Riyadh' });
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
  await p.goto('file://' + path.join(DIST, file) + `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&live=1&${form}&u=${u}${ink}&gap=0`
    + `&home_panel=${kinds}${data ? '&teams=136013&leagues=Saudi-Arabian Pro League&stocks=2222,AAPL,1120&tasks=' + encodeURIComponent(TASKS.join('\n')) : ''}` + extra);
  await p.waitForFunction(() => document.querySelector('html.ready'), null, { timeout: 8000 }).catch(() => {});
  await p.waitForTimeout(data ? 1100 : 600);
  await p.evaluate(() => { renderPanel(false); });
  await p.waitForTimeout(120);
  if (/couch=1/.test(form)) await hear(p);   // the other looks' letters: our_letters.test.mjs
  const cards = await p.evaluate(() => {
    const out = [];
    for (const w of document.querySelectorAll('.mid .week')) {
      if (!w.getClientRects().length) continue;
      const b = w.getBoundingClientRect(), leaf = [];
      const walk = document.createTreeWalker(w, NodeFilter.SHOW_TEXT);
      for (let n = walk.nextNode(); n; n = walk.nextNode()) {
        if (!n.textContent.trim() || !n.parentElement.getClientRects().length) continue;
        const g = document.createRange(); g.selectNodeContents(n);
        leaf.push([n.parentElement.className, ...['left', 'top', 'right', 'bottom'].map(k => +g.getBoundingClientRect()[k].toFixed(1))]);
      }
      const t = q => { const e = w.querySelector(q); return e ? e.textContent.trim() : ''; };
      const cfa = w.querySelector('.cfa'), cfs = w.querySelector('.cfs');
      out.push({ box: [b.left, b.top, b.right, b.bottom].map(v => +v.toFixed(1)), leaf, l: t('.cfl'), m: t('.cfm'), fig: t('.cfg'), s: [...w.querySelectorAll('.cfs div')].map(e => e.textContent), cut: [...w.querySelectorAll('li, li *')].filter(e => e.clientWidth && e.scrollWidth > e.clientWidth + 1 || e.className === 'cfm' && e.scrollHeight > e.clientHeight + 2).map(e => e.className + ' ' + e.textContent), size: parseFloat(getComputedStyle(w.querySelector('.cfm') || w).fontSize),
        album: w.classList.contains('cfalb'), a: cfa && cfa.getBoundingClientRect().toJSON(), sd: cfs && cfs.getBoundingClientRect().toJSON() });
    }
    return out;
  });
  return { p, ctx, errors, cards };
}
const TASKS = ['موعد الأسنان الساعة ٥', 'شراء هدية لأم خالد من السوق قبل العشاء'];
function whole(c, u) {   // every word inside the card with air round it, the side lines clear of the strong one
  const [l, t, r, b] = c.box, e = 1, pad = 16 * u;
  const out = c.leaf.filter(x => x[1] < l + pad - e || x[3] > r - pad + e || x[2] < t - e || x[4] > b + e);
  const over = c.a && c.sd && c.a.left < c.sd.right - e && c.sd.left < c.a.right - e;
  return !out.length && !over && !c.cut.length ? '' : JSON.stringify([c.box, out, over, c.cut]);
}
const KINDS = ['nextprayer', 'nextmatch', 'hourly', 'prayers', 'prayerrow', 'forecast', 'matches', 'stocks', 'tasks', 'shows', 'today', 'year', 'smart', 'verse', 'hadith', 'wisdom', 'adhkar',
  'matchday', 'livenow', 'minitable', 'nextmatches', 'yesterday', 'weekend', 'cuppath', 'formula', 'national', 'album', 'countdown', 'fasting'];
const SHOTS = process.env.SHOTS, shot = async (p, n) => { if (SHOTS) await p.screenshot({ path: path.join(SHOTS, n + '.png'), omitBackground: true }); };
const only = process.env.ONLY ? process.env.ONLY.split(',') : KINDS;
for (const file of ['tv.html', 'tv-en.html']) for (const data of [true, false]) for (const [u, tag] of data ? [[1, '1080'], [2 / 3, '720']] : [[1, '1080']]) {
  for (let i = 0; i < only.length; i += 3) {
    const set = only.slice(i, i + 3), { p, ctx, errors, cards } = await open(file, set.join(','), { data, u, width: set.length > 1 ? 1548 / 3 * set.length - (set.length < 3 ? 9.33 * (3 - set.length) : 0) : 497 });
    const name = `${file} ${tag} ${data ? 'data' : 'nothing loaded'}`;
    check(`${name}: ${set.join(' ')}: ${set.length} cards, no script error`, cards.length === set.length && !errors.length, cards.length + ' ' + errors.join(' | '));
    cards.forEach((c, k) => {
      if (process.env.SAY) console.log('   ', set[k], '|', c.l, '|', c.m, '|', c.s.join(' / '), '|', c.size);
      check(`${name}: ${set[k]}: a label, a line, at most two beside it, all inside the card`, (c.album || c.l && c.m) && c.s.length <= 2 && !whole(c, u) && (c.album || c.size >= 22 * u - .1), JSON.stringify([c.l, c.m, c.s, c.size]) + whole(c, u));
    });
    await shot(p, `${file.replace('.html', '')}-${tag}-${data ? 'data' : 'empty'}-${set[0]}`);
    await ctx.close();
  }
}
// 4.4 «الصيام»: the next fast, or in Ramadan what is left; never a fast on the Eids or the days of Tashreeq; every state whole in the narrowest card. (Riyadh's times)
const F = (d, t) => Date.parse(`${d}T${t}:00+03:00`);
for (const [what, file, extra, at, l, m, side] of [
  ['tomorrow, Monday', 'tv.html', '', F('2026-12-27', '10:00'), 'الصيام', /^غدًا صيام الاثنين$/, /^الفجر,٥:١[٠-٩]$/], ['the same in English', 'tv-en.html', '', F('2026-12-27', '10:00'), 'Fasting', /^Tomorrow: Monday fast$/, /^Fajr,5:1\d$/],
  ['the day itself: its Maghrib', 'tv.html', '', F('2026-12-28', '12:00'), 'الصيام', /^اليوم صيام الاثنين$/, /^المغرب,٥:[٠-٩][٠-٩]$/], ['the day itself before Fajr', 'tv.html', '', F('2026-12-28', '03:00'), 'الصيام', /^اليوم صيام الاثنين$/, /^الفجر,/],
  ['after its Maghrib: the next one', 'tv.html', '', F('2026-12-28', '20:00'), 'الصيام', /^صيام الخميس$/, /^بعد ٣ أيام,٣١ ديسمبر$/],
  ['the longest name', 'tv-en.html', '', F('2026-12-21', '19:00'), 'Fasting', /^Tomorrow: White Days fast$/, /^Fajr,/], ['the white days', 'tv.html', '', F('2026-12-21', '19:00'), 'الصيام', /^غدًا صيام الأيام البيض$/, /^الفجر,/],
  ['«فرق التاريخ الهجري» moves them', 'tv.html', '&hijri=1', F('2026-12-21', '12:00'), 'الصيام', /^اليوم صيام الأيام البيض$/, /^المغرب,/], ['…the other way: the day itself is only a Monday', 'tv.html', '&hijri=-1', F('2026-12-21', '12:00'), 'الصيام', /^اليوم صيام الاثنين$/, /^المغرب,/],
  ['the eve of Ramadan', 'tv.html', '', F('2027-02-07', '21:00'), 'الصيام', /^غدًا أول رمضان$/, /^متوقّع$/], ['…a day later with the offset', 'tv.html', '&hijri=-1', F('2027-02-08', '12:00'), 'الصيام', /^غدًا أول رمضان$/, /^متوقّع$/],
  ['Ramadan: to the iftar', 'tv.html', '', F('2027-02-20', '17:05'), 'رمضان', /^الإفطار بعد ٤[٠-٩] دقيقة$/, /^المغرب,٥:٥[٠-٩]$/], ['…with hours', 'tv.html', '', F('2027-02-20', '09:03'), 'رمضان', /^الإفطار بعد (٨ ساعات و ٤[٠-٩] دقيقة|٨ س و ٤[٠-٩] د)$/, /^المغرب,٥:٥[٠-٩]$/],
  ['…in English', 'tv-en.html', '', F('2027-02-20', '09:03'), 'Ramadan', /^Iftar in 8 h(ours)?, 4\d m(in)?$/, /^Maghrib,5:5\d$/], ['at the iftar', 'tv.html', '', F('2027-02-20', '17:55'), 'رمضان', /^حان وقت الإفطار$/, /^المغرب,/],
  ['the evening', 'tv.html', '', F('2027-02-20', '21:00'), 'رمضان', /^غدًا ١٤ رمضان$/, /^الفجر,/], ['after midnight: to the imsak', 'tv.html', '', F('2027-02-21', '02:30'), 'رمضان', /^الإمساك بعد (ساعتين|٢ س) و \S+ (دقيقة|دقائق|د)$/, /^الفجر,/],
  ['the last iftar', 'tv.html', '', F('2027-03-08', '18:10'), 'رمضان', /^حان وقت الإفطار$/, /^المغرب,/], ['the last night', 'tv.html', '', F('2027-03-08', '20:00'), 'الصيام', /^غدًا عيد الفطر$/, /^متوقّع$/], ['Eid al-Fitr', 'tv.html', '', F('2027-03-09', '10:00'), 'الصيام', /^عيد الفطر$/, /^لا صيام اليوم$/],
  ['the day after it is a day like the others', 'tv.html', '', F('2027-03-10', '10:00'), 'الصيام', /^غدًا صيام الخميس$/, /^الفجر,/],
  ['the eve of Arafah', 'tv.html', '', F('2027-05-14', '12:00'), 'الصيام', /^غدًا صيام عرفة$/, /^الفجر,/], ['its evening', 'tv.html', '', F('2027-05-15', '20:00'), 'الصيام', /^عيد الأضحى$/, /^لا صيام غدًا$/],
  ['Eid al-Adha', 'tv.html', '', F('2027-05-16', '10:00'), 'الصيام', /^عيد الأضحى$/, /^لا صيام اليوم$/], ['Tashreeq, a Monday', 'tv.html', '', F('2027-05-17', '10:00'), 'الصيام', /^أيام التشريق$/, /^لا صيام اليوم$/],
  ['the last of Tashreeq, one of the white days', 'tv.html', '', F('2027-05-19', '10:00'), 'الصيام', /^أيام التشريق$/, /^لا صيام اليوم$/], ['Ashura', 'tv.html', '', F('2027-06-14', '20:00'), 'الصيام', /^غدًا صيام عاشوراء$/, /^الفجر,/]]) {
  const { ctx, p, cards, errors } = await open(file, 'fasting', { width: 497, extra, at });
  const s = await p.evaluate(() => { const e = document.querySelector('.cfs'); return e ? [...e.querySelectorAll('div,.cfg i')].map(x => x.textContent.trim()).filter(Boolean).join() : ''; });
  check(`the fasts: ${what}`, !errors.length && cards[0].l === l && m.test(cards[0].m) && side.test(s) && !whole(cards[0], 1), JSON.stringify([cards[0], s, errors]));
  if (what === 'tomorrow, Monday') {   // three years, each day at noon and at 21:00: a fast is said only on a day that may be fasted, and never on its own Eid or Tashreeq; every state has words
    const bad = await p.evaluate(() => {
      const out = [];
      for (const k of [-2, -1, 0, 1, 2]) {
        CONFIG.hijri = k;
        for (let d = 0; d < 1100; d++) for (const h of [2, 9, 18]) {
          const now = new Date(Date.UTC(2026, 11, 1 + d, h)), f = fastCard(now), t = riyadhParts(now), i = /^غدًا/.test(f.m) || f.s[0] === 'لا صيام غدًا' ? 1 : 0, u = fastAhead(i, now), banned = u.h.m === 10 && u.h.d === 1 || u.h.m === 12 && u.h.d >= 10 && u.h.d <= 13;
          const says = /صيام (الاثنين|الخميس|الأيام|عرفة|تاسوعاء|عاشوراء)|رمضان|الإفطار|الإمساك/.test(f.m) && /^(غدًا|اليوم|الإفطار|الإمساك|حان)/.test(f.m);
          if (!f.m || /undefined|NaN/.test(JSON.stringify(f)) || banned && says || says && !u.why.length || f.x.some(x => !x.k || !x.v)) out.push([k, now.toISOString(), f.m, f.s, u.h]);
          if (u.h.m === 9 && i === 0 && t.h >= 6 && t.h < 17 && !/^الإفطار بعد/.test(f.m)) out.push(['no iftar', k, now.toISOString(), f.m]);
        }
      }
      CONFIG.hijri = 0;
      return out;
    });
    check('the fasts: three years of days, with every offset of the Hijri date: never on an Eid or in Tashreeq, never empty, the iftar all through Ramadan', !bad.length, JSON.stringify(bad.slice(0, 4)));
  }
  await ctx.close();
}
{   // no prayer times: still the day, without a time
  const { ctx, p, errors } = await open('tv.html', 'fasting', { width: 497, at: F('2026-12-27', '10:00') });
  const f = await p.evaluate(() => { PRAYERS = []; return [fastCard(), fastCard(new Date('2027-02-20T17:05:00+03:00'))]; });
  check('the fasts: with no prayer times, the day alone', !errors.length && f[0].m === 'غدًا صيام الاثنين' && !f[0].s.length && f[1].m === 'اليوم ١٣ رمضان' && !f[1].x.length, JSON.stringify(f));
  await ctx.close();
}
// «العدّ التنازلي»: the person's own date first, else what comes next; the day itself has its own words; no digit of an occasion's day is made up (the moon decides it)
for (const [what, file, extra, at, l, m, side] of [
  ['the next occasion', 'tv.html', '', NOW, 'رمضان', /^بعد ٩[٤-٦] يومًا$/, /^١٤٤٨$/], ['in English', 'tv-en.html', '', NOW, 'Ramadan', /^In 9[4-6] days$/, /^1448$/],
  ['their own date', 'tv.html', '&cd=2026-11-07&cdname=رحلة جدة', NOW, 'رحلة جدة', /^بعد يومين$/, /^٧ نوفمبر$/], ['tomorrow', 'tv.html', '&cd=2026-11-06&cdname=رحلة', NOW, 'رحلة', /^غداً$/, /^٦ نوفمبر$/],
  ['the day itself', 'tv.html', '&cd=2026-11-05&cdname=رحلة', NOW, 'رحلة', /^اليوم$/, /^$/], ['a date that has passed gives way', 'tv.html', '&cd=2026-11-01&cdname=رحلة', NOW, 'رمضان', /^بعد/, /^١٤٤٨$/],
  ['National Day is sure of its date', 'tv.html', '', Date.parse('2026-09-13T14:00:00Z'), 'اليوم الوطني', /^بعد ١٠ أيام$/, /^٢٣ سبتمبر$/], ['on National Day', 'tv.html', '', Date.parse('2026-09-23T14:00:00Z'), 'اليوم الوطني', /^كل عام والوطن بخير$/, /^$/],
  ['with the national days off', 'tv.html', '&national=off', Date.parse('2026-09-13T14:00:00Z'), 'رمضان', /^بعد/, /^١٤٤٨$/], ['within Ramadan: the Eid, expected', 'tv.html', '', Date.parse('2027-02-20T14:00:00Z'), 'يوم التأسيس', /^بعد يومين$/, /^٢٢ فبراير$/],
  ['the Eid', 'tv.html', '', Date.parse('2027-02-25T14:00:00Z'), 'عيد الفطر', /^بعد ١[٢-٤] يومًا$/, /^(٩|١٠) مارس,متوقّع$/]]) {
  const { ctx, cards, errors } = await open(file, 'countdown', { width: 497, extra, at });
  check(`the days left: ${what}`, !errors.length && cards[0].l === l && m.test(cards[0].m) && side.test(cards[0].s.join()) && !whole(cards[0], 1), JSON.stringify([cards[0], errors]));
  await ctx.close();
}
// the person's club in the table: its place in words, its points and its games, counted as Arabic counts them
for (const [file, m, s] of [['tv.html', 'الهلال الأول', '٣٠ نقطة,١٠ مباريات'], ['tv-en.html', 'Al-Hilal, 1st', '30 points,10 matches']]) {
  const { ctx, cards } = await open(file, 'minitable', { width: 497 });
  check(`${file}: the club's place in the table`, cards[0].m.replace('Al Hilal', 'Al-Hilal') === m && cards[0].s.join() === s, JSON.stringify(cards[0]));
  await ctx.close();
}
// the Quran's words are drawn in their own face only (assets/fonts/UthmanicHafs-NOTICE.txt), and measured in it
{
  const { p, ctx } = await open('tv.html', 'verse', { width: 497 });
  const r = await p.evaluate(() => { const q = document.querySelector('.cfm.quran .qt'); return q && { fam: getComputedStyle(q).fontFamily, in: document.fonts.check('20px UthmanicHafs', q.textContent), st: [...document.fonts].filter(f => /Uthmanic/.test(f.family)).map(f => f.status) }; });
  check('the verse is in the Quran face, and that face is loaded', r && /^"?UthmanicHafs/.test(r.fam) && r.in && r.st.includes('loaded'), JSON.stringify(r));
  await shot(p, 'verse-alone');
  await ctx.close();
}
// a game under way: the score and the minute; one card alone; two; the row with a place kept for a notice; a click target's ring
{
  const { ctx, cards } = await open('tv.html', 'nextmatch', { state: 'live', width: 497 });
  check('a live game: the score between the names, «مباشر» and the minute beside it', /الهلال ٢ - ١ النصر/.test(cards[0].m) && cards[0].s[0] === 'مباشر' && /٦٠/.test(cards[0].s[1]), JSON.stringify(cards[0]));
  await ctx.close();
}
{
  const { ctx, cards } = await open('tv.html', 'nextprayer', { width: 497 });
  check('one card alone: the whole page is its place', cards.length === 1 && Math.abs(cards[0].box[2] - cards[0].box[0] - 497) < 1, JSON.stringify(cards.map(c => c.box)));
  await ctx.close();
}
{
  const { p, ctx, cards } = await open('tv.html', 'nextprayer,nextmatch,hourly', { width: 1022.67 });
  const seen = await p.evaluate(() => { const at = () => CARDS.filter(c => c.el.offsetParent).map(c => c.kind).join(); const a = at(); COUCH_TURN++; couchRow(); couchCards(); return [a, at()]; });
  check('a place kept for a notice: two places, the cards over it take turns in the second', cards.length === 2 && seen[0] === 'nextprayer,nextmatch' && seen[1] === 'nextprayer,hourly', JSON.stringify(seen));
  await ctx.close();
}
{
  const { p, ctx, cards } = await open('tv.html', 'nextprayer,nextmatch,hourly');
  check('three cards: equal, 28 px apart, the first at the right (the tray’s own edges)', cards.length === 3 && Math.abs(cards[0].box[2] - 1548) < 1 && Math.abs(cards[2].box[0]) < 1 && Math.abs(cards[0].box[0] - cards[1].box[2] - 28) < 1, JSON.stringify(cards.map(c => c.box)));
  check('the approved words: the next prayer, the match, the weather', cards[0].l === 'الصلاة القادمة' && /^\S+ [٠-٩:]+$/.test(cards[0].m) && /^بعد [٠-٩]+ د$/.test(cards[0].fig) && cards[1].l === 'مباراة فريقك' && cards[1].m === 'الهلال × النصر' && cards[1].s[0] === 'غداً'
    && cards[2].l === 'الرياض' && cards[2].m === '١٤° صافي' && /^٦٧٨٩$|^٦١٦°٧١٧°٨١٨°٩١٩°$/.test(cards[2].fig), JSON.stringify(cards.map(c => [c.l, c.m, c.s])));
  const bg = await p.evaluate(() => [...document.querySelectorAll('.mid .week')].map(w => getComputedStyle(w).backgroundColor + getComputedStyle(w).backdropFilter));
  check('no glass of the page’s own (the launcher draws it once)', bg.every(b => /rgba\(0, 0, 0, 0\)/.test(b) && !/blur/.test(b)), bg.join());
  await ctx.close();
}
// 4.4 «ترتيب الشاشة» and «بطاقاتك»: the big card with its small facts, the column, the cards' own words for the launcher's pictures, a card moved by hand
const spill = () => CARDS.filter(c => c.el.offsetParent).map(c => { const b = c.el.getBoundingClientRect(), r = document.createRange(); r.selectNodeContents(c.el.querySelector('.cfa')); const t = r.getBoundingClientRect();
  return t.left < b.left - 1 || t.right > b.right + 1 || t.top < -1 || t.bottom > innerHeight + 1 ? c.kind : ''; }).filter(Boolean).join();
for (const [file, kinds] of [['tv.html', 'nextprayer,nextmatch,hourly'], ['tv-en.html', 'nextmatch,verse,stocks'], ['tv.html', 'hadith,tasks,minitable']]) {
  const { p, ctx } = await open(file, kinds, { extra: '&big=1', height: 168 });
  const q = await p.evaluate(spill), n = await p.evaluate(() => [CARDS[0].el.offsetWidth, ...CARDS.slice(1).map(c => c.el.offsetWidth), ...CARDS.slice(1).map(c => +!!c.el.querySelector('.cfs')), +!!CARDS[1].el.querySelector('.txt')]);
  check(`${file} one big card, ${kinds}: every word inside, the first is the wide one, a fact has two lines and never a piece of a text`, !q && n[0] > 2 * Math.max(n[1], n[2]) && Math.max(n[1], n[2]) <= 321 && !n[3] && !n[4] && !n[5], q + JSON.stringify(n));
  await ctx.close();
}
{
  const { p, ctx } = await open('tv.html', 'nextprayer,nextmatch,hourly', { width: 430, height: 428, extra: '&col=1' });
  const q = await p.evaluate(spill), b = await p.evaluate(() => CARDS.map(c => { const r = c.el.getBoundingClientRect(); return [r.left, r.top, r.width, r.height].map(Math.round); }));
  check('the column: three cards one under the other, 128 high and 22 apart, every word inside', !q && JSON.stringify(b) === '[[0,0,430,128],[0,150,430,128],[0,300,430,128]]', q + JSON.stringify(b));
  await ctx.close();
}
{
  const { p, ctx } = await open('tv.html', 'nextprayer,nextmatch,hourly', {});
  const r = await p.evaluate(() => { const o = () => CARDS.map(c => c.kind + ':' + c.i + ':' + liveRect(c.kind).split(',')[0]).join(' '); setLiveFocus(true, 'nextmatch'); couchHold('nextmatch'); const s = getComputedStyle(CARDS[1].el), ring = s.backgroundColor + ' ' + s.boxShadow, a = o(); couchSwap('nextmatch', 'hourly'); couchSwap('nextmatch', 'nobody'); const b = o(), held = document.querySelectorAll('.held.lf').length; couchHold(''); return { ring, a, b, held, left: document.querySelectorAll('.held').length }; });
  const x = s => s.split(' ').map(v => v.split(':')[2]).join();
  check('every card takes the focus: a solid soft white block, no line', r.ring === 'rgb(238, 240, 242) none', r.ring);
  check('a card in the hand changes places with the next one: the places stay, the words and the focus go with their card', r.a.startsWith('nextprayer:0:') && r.b.replace(/:[^ ]*/g, '') === 'nextprayer hourly nextmatch' && / hourly:1:.* nextmatch:2:/.test(r.b) && x(r.a) === x(r.b) && r.held === 1 && r.left === 0, JSON.stringify(r));
  await ctx.close();
}
for (const file of ['tv.html', 'tv-en.html']) {   // R-1040: the owner's TV, UP from the apps to the stocks: the row's own rule for the two cards that open a page is as strong as the look's and stands later
  const { p, ctx } = await open(file, 'stocks,tasks,nextmatch', {});
  const r = await p.evaluate(() => ['stocks', 'tasks', 'nextmatch'].map(k => { setLiveFocus(true, k); const c = CARDS.find(x => x.kind === k), s = getComputedStyle(c.el); return [k, c.el.className, s.backgroundColor + ' ' + s.boxShadow]; }));
  check(`${file} the stocks and the tasks are the same block as every card`, r.every(x => x[2] === 'rgb(238, 240, 242) none'), JSON.stringify(r));
  await ctx.close();
}
// R-1383 (the owner's rule: no outlines): in every look of the home the card in focus is one solid block, far brighter (or, on pale glass, far darker) than the cards beside it, with every
// word on it readable, no ring, no edge, no line, and nothing moves for it. The launcher makes it bigger (HomeCard.block; cards_pick_test.py)
const GLASS = { dark: '&hpanel=rgba(42,46,53,0.549)&hline=rgba(255,255,255,0.161)&hink=rgba(238,240,242,1)&hsub=rgba(196,201,208,1)&hacc=rgba(238,240,242,1)',
  light: '&hpanel=rgba(255,255,255,0.62)&hline=rgba(20,22,26,0.12)&hink=rgba(20,22,26,1)&hsub=rgba(58,62,70,1)&hacc=rgba(20,22,26,1)' };
const LOOKS = [['couch', {}, 0], ['couch pale', { ink: '&hink=rgba(29,32,38,1)&hsub=rgba(29,32,38,0.75)' }, 1], ['couch big', { extra: '&big=1', height: 168 }, 0], ['couch column', { extra: '&col=1', width: 430, height: 428 }, 0],
  ['classic', { form: 'tap=1&frost=1', ink: GLASS.dark, width: 1122, height: 540 }, 0], ['classic pale', { form: 'tap=1&frost=1', ink: GLASS.light, width: 1122, height: 540 }, 1],
  ['strip', { form: 'tap=1&frost=1&row=1', ink: GLASS.dark, height: 260 }, 0], ['own ink', { form: 'tap=1&frost=1', ink: '&hpanel=rgba(255,255,255,0.141)&hline=rgba(255,255,255,0.278)', width: 1122, height: 540 }, 0], ['no glass', { form: 'tap=1', ink: '', width: 1122, height: 540 }, 0]];
const see = k => {
  const n = s => (s.match(/[\d.]+/g) || [0, 0, 0, 0]).map(Number), lum = c => { const f = v => { v /= 255; return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }; return .2126 * f(c[0]) + .7152 * f(c[1]) + .0722 * f(c[2]); };
  const places = () => CARDS.filter(c => c.el.offsetParent).map(c => { const b = c.el.getBoundingClientRect(); return [b.left, b.top, b.right, b.bottom].map(Math.round).join(); }).join(' ');
  const c = CARDS.find(x => x.kind === k), was = places(), said = setLiveFocus(true, k), e = c.el, s = getComputedStyle(e), big = getComputedStyle(e, '::before');
  const fill = document.documentElement.classList.contains('big') ? big.backgroundColor : s.backgroundColor, L = lum(n(fill)), low = [];
  for (const x of e.querySelectorAll('*')) {
    const q = getComputedStyle(x);
    if (!x.getClientRects().length || ![...x.childNodes].some(t => t.nodeType === 3 && t.textContent.trim()) || x.closest('.micmark,svg,.alb')) continue;
    let ground = null, o = 1; for (let y = x; y !== e; y = y.parentElement) { const g = n(getComputedStyle(y).backgroundColor); if (!ground && g.length < 4 && getComputedStyle(y).backgroundColor !== 'rgba(0, 0, 0, 0)') ground = g; o *= +getComputedStyle(y).opacity; }
    const t = n(q.color), G = ground || n(fill), a = (t[3] === undefined ? 1 : t[3]) * o, l = lum(t.slice(0, 3).map((v, i) => v * a + G[i] * (1 - a))), g = lum(G), r = (Math.max(l, g) + .05) / (Math.min(l, g) + .05);
    if (r < (/past/.test(x.className + x.parentElement.className) || o < 1 ? 3 : 4.5)) low.push([x.className, x.textContent.trim().slice(0, 16), q.color, +r.toFixed(2)]);
  }
  const lines = [s, big, getComputedStyle(e, '::after')].filter(q => q.boxShadow !== 'none' || q.outlineStyle !== 'none' && parseFloat(q.outlineWidth) || ['Top', 'Right', 'Bottom', 'Left'].some(z => parseFloat(q['border' + z + 'Width']) && q['border' + z + 'Style'] !== 'none' && !/, 0\)$/.test(q['border' + z + 'Color']))).length;
  const mine = lum(n(fill)), beside = CARDS.filter(x => x !== c && x.el.offsetParent).map(x => getComputedStyle(x.el).backgroundColor).filter(x => n(x).length < 4), still = places() === was;
  setLiveFocus(false, k);
  return { fill, said, low, lines, beside, still, mine, back: getComputedStyle(e).backgroundColor };
};
for (const file of ['tv.html', 'tv-en.html']) for (const [look, o, pale] of LOOKS) {
  const bad = [];
  for (let i = 0; i < KINDS.length; i += 3) {
    const set = KINDS.slice(i, i + 3), { p, ctx, errors } = await open(file, set.join(','), { state: i % 2 ? 'live' : 'before', ...o });
    for (const k of set) {
      if (!await p.evaluate(k => !!liveRect(k), k)) continue;   // turned out of the strip: no focus there
      const r = await p.evaluate(see, k), want = pale ? 'rgb(30, 33, 38)' : 'rgb(238, 240, 242)';
      if (r.fill !== want || r.low.length || r.lines || r.beside.length || !r.still || r.back === want || r.said !== (/big/.test(look) ? '' : pale ? '#1E2126' : '#EEF0F2') || errors.length) bad.push([k, r, errors]);
      if (SHOTS && i === 0) { await p.evaluate(k => { setLiveFocus(true, k); }, k); await shot(p, `focus-${file.replace('.html', '')}-${look.replace(' ', '-')}-${k}`); }
    }
    await ctx.close();
  }
  check(`${file} «${look}»: every card in focus is one solid block, its words read, no line round it, nothing moves, the others stay glass`, !bad.length, JSON.stringify(bad).slice(0, 3000));
}
// a card's small picture: the day's arc, the next hours, a share's line; the words they stand for are in cardWords for the launcher, and back in the card where a picture does not fit
for (const file of ['tv.html', 'tv-en.html']) for (const u of [1, 2 / 3]) for (const pale of [false, true]) {
  const { p, ctx, cards } = await open(file, 'nextprayer,hourly,stocks', { u, ...(pale ? { ink: '&hink=rgba(29,32,38,1)&hsub=rgba(29,32,38,0.75)' } : {}) });
  const r = await p.evaluate(() => ({ w: JSON.parse(cardWords()), at: [...document.querySelectorAll('.cfg')].map(e => { const c = e.closest('.week').getBoundingClientRect(), b = e.getBoundingClientRect(), t = e.closest('li').querySelector('.cfm'), g = document.createRange(); g.selectNodeContents(t);
    const m = g.getBoundingClientRect(); return b.width > 90 * innerWidth / 1548 && b.left >= c.left && b.right <= c.right && b.top >= c.top + 4 && b.bottom <= c.bottom - 4 && (b.right <= m.left || b.left >= m.right); }),
    hours: [...document.querySelectorAll('.cfg.hrs i')].map(e => e.textContent), arc: (document.querySelector('.cfg.arc i') || {}).textContent, dw: document.querySelectorAll('.cfg.ln.dw').length, ink: getComputedStyle(document.querySelector('.cfg.arc .dn')).stroke }));
  const G = Object.fromEntries(r.w.map(x => [x.k, x.g || {}])), en = file !== 'tv.html';
  check(`${file} ${u < 1 ? '720' : '1080'}${pale ? ' pale' : ''}: the arc, the hours and the line are in their cards, clear of the strong line`, cards.length === 3 && r.at.length === 3 && r.at.every(Boolean) && cards.every(c => !whole(c, u)), JSON.stringify([r.at, cards.map(c => whole(c, u))]));
  check(`${file} ${u < 1 ? '720' : '1080'}${pale ? ' pale' : ''}: their numbers are the day's own`, G.nextprayer.a > .45 && G.nextprayer.a < .55 && r.arc === G.nextprayer.c && (en ? /\d/ : /[٠-٩]/).test(r.arc) && G.hourly.h.length === 4 && r.hours.join() === G.hourly.h.map(x => x[0]).join() && (en ? /^6$/ : /^٦$/).test(r.hours[0]) && G.stocks.l.join() === '0,44,100' && G.stocks.u === 1 && !r.dw
    && r.w.every(x => x.s.length) && r.ink === (pale ? 'rgb(184, 106, 0)' : 'rgb(255, 208, 138)'), JSON.stringify(r));
  await shot(p, `fig-${file.replace('.html', '')}-${u < 1 ? 720 : 1080}${pale ? '-pale' : ''}`);
  await ctx.close();
}
// R-647: more than one symbol: the card, its line and its side words are of the row that shows, on every page; gold keeps its unit and «تقريبي» only on its own row
for (const file of ['tv.html', 'tv-en.html']) {
  const { p, ctx } = await open(file, 'stocks,hourly', { extra: '&gold=with&goldcc=SA' });
  const r = await p.evaluate(at => { STOCKS['GC=F'] = { p: 4000, v: 4040, c: [4040, 4030, 4000], at };
    return [0, 1, 2, 3, 4, 5, 6, 7, 8].map(n => { const c = CARDS[0]; c.page = n; renderCard(c, false); const f = couchForm(c), k = CARD_STOCKS.filter(stockQuote)[n % 7], q = stockQuote(k); return { k, l: f.l, m: f.m, g: f.g && f.g.l.join(), want: q.c.length > 2 ? figLine(q.c).join() : null, name: stockName(k), up: f.g && f.g.u }; }); }, NOW);
  const per = file === 'tv.html' ? /تقريبي/ : /approx/;
  check(`${file}: a stocks card of many pages: each page's name and small line are the same symbol's`, new Set(r.map(x => x.k)).size === 7 && r.every(x => x.m.startsWith(x.name) && (x.g || null) === x.want), JSON.stringify(r));
  check(`${file}: gold says its unit and «approximate», a share never does`, r.every(x => per.test(x.l) === /^XAU/.test(x.k)), JSON.stringify(r.map(x => [x.k, x.l])));
  await ctx.close();
}
{   // R-648: the internet dropped: an old reading is not «now» on the home either; a fresh one stays
  const { p, ctx } = await open('tv.html', 'hourly', { width: 497 });
  const r = await p.evaluate(() => { const o = [], go = h => { setText(document.getElementById('wx-temp'), '٤٤°'); setText(document.getElementById('wx-desc'), 'صافي'); WX.at = Date.now() - h * 36e5; renderPanel(false, 'hourly'); o.push(CARDS[0].out.textContent); }; go(2); go(4); return o; });
  check('the weather on the home: a reading of 2 hours is «now», one of 4 hours is gone (as on the screensaver)', r[0].includes('٤٤°') && !r[1].includes('٤٤°') && r[1].length > 0, JSON.stringify(r));
  await ctx.close();
}
for (const [kind, width] of [['nextprayer', 330], ['hourly', 280], ['stocks', 330]]) {
  const { ctx, cards } = await open('tv.html', kind, { width });
  check(`${kind}: no room for the picture: the lines it stands for, in its place`, !cards[0].fig && cards[0].s.length > 0 && !whole(cards[0], 1), JSON.stringify(cards[0]));
  await ctx.close();
}
{
  const { p, ctx, cards } = await open('tv.html', 'nextprayer', { width: 497, at: NOW + 2 * H });   // 19:00, just after Isha: the longest wait of the day
  const r = await p.evaluate(() => { const i = document.querySelector('.cfg.arc i'), g = document.createRange(); g.selectNodeContents(i); const b = g.getBoundingClientRect(), v = i.parentNode.firstChild.getBoundingClientRect(), top = (b.top + 5 - v.top) / .95 + 10; return [b.width, 2 * .95 * (Math.sqrt(107 * 107 - (131.25 - top) ** 2)), i.textContent, b.bottom]; });
  check('the longest wait fits under the arc: its words are narrower than the arc at their own height', r[0] < r[1] - 4 && r[3] < 122 && !whole(cards[0], 1), JSON.stringify(r));
  await shot(p, 'fig-long');
  await ctx.close();
}
for (const file of ['tv.html', 'tv-en.html']) {
  const all = ['nextprayer', 'prayers', 'prayerrow', 'verse', 'hadith', 'adhkar', 'wisdom', 'nextmatch', 'matches', 'nextmatches', 'matchday', 'livenow', 'minitable', 'yesterday', 'weekend', 'cuppath', 'national', 'formula', 'hourly', 'forecast', 'stocks', 'tasks', 'today', 'smart', 'album', 'shows', 'year', 'countdown', 'khatma', 'fasting'];
  const { p, ctx } = await open(file, all.join(), { extra: '&gallery=1' });
  const w = await p.evaluate(() => JSON.parse(cardWords())), said = w.filter(x => !x.none);
  check(`${file} «بطاقاتك»: every card says its words, the photo album aside (${said.length} with words, ${w.length - said.length} with nothing to say)`, w.length === all.length - 1 && w.every(x => x.none || x.l && x.m && x.s.length <= 2), JSON.stringify(all.filter(k => !w.some(x => x.k === k)).concat(w.filter(x => !x.none && !(x.l && x.m)))));
  check(`${file} a card with nothing says so, and no word of it is given`, w.filter(x => x.none).every(x => ['livenow', 'matchday'].includes(x.k) && !x.m), JSON.stringify(w.filter(x => x.none)));
  await ctx.close();
  const q = await open(file, 'nextprayer,nextmatch,hourly,verse', {});
  check(`${file} without #gallery=1 there are three cards, as always`, q.cards.length === 3, String(q.cards.length));
  await q.ctx.close();
}
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
console.log(failed ? failed + ' failed' : 'all passed');
process.exit(failed ? 1 : 0);
