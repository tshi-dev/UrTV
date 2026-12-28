// R-952 the matches pages' look and keys, offline in a real browser, on fixed files: the owner's words measured on every screen in every look.
// 1 the look: no border, outline, underline, shadow ring, hairline or pill anywhere; one focus, a solid block every text on it is read on (4.5:1);
//   the chosen word is bigger and brighter than its neighbours and not green; colour only for win, draw, loss, a live game and a note; nothing cut
//   at 1920x1080, 1280x720 and with large letters (--u x 1.15).
// 2 the keys: every block is reached by the arrows, ▲ always comes to the wheel and then to the words, no key loses the focus, one Back a level.
// 3 the goals (goals/<league>/<season>.json): under a finished game and on the league's home, and silent when the file is absent, old or odd.
//   node tests/football_look.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T17:10:00Z'), DAY = 86400000, iso = ms => new Date(ms).toISOString().slice(0, 19) + 'Z';
const AR = ['الهلال', 'النصر', 'الاتحاد', 'القادسية', 'الأهلي', 'التعاون', 'الاتفاق', 'الشباب', 'الفتح', 'الخليج', 'الرياض', 'الفيحاء', 'ضمك', 'الخلود', 'النجمة', 'الأخدود', 'الحزم', 'بوروسيا مونشنغلادباخ'];
const N = AR.length, ID = i => String(910000 + i);
// a double round robin of 18 clubs, a round a week; the tenth is being played now: its first game is live
const START = NOW - 9 * 7 * DAY - 40 * 60000;
function season(s, start) {
  const events = {}; let n = 0;
  for (let r = 0; r < 2 * (N - 1); r++) for (let k = 0; k < N / 2; k++) {
    const q = r % (N - 1), a = k === 0 ? N - 1 : (q + N - 1 - k) % (N - 1), b = (q + k) % (N - 1), [h, w] = r < N - 1 ? [a, b] : [b, a];
    const t = start + r * 7 * DAY + (k > 5 ? DAY : 0) + (k % 3) * 7200000, done = t < NOW - 3 * 3600000, live = !done && t <= NOW, id = 'g' + s.slice(2, 4) + (++n);
    events[id] = { id, lg: '4668', s, t: iso(t), h: ID(h), a: ID(w), hn: 'Club ' + h, an: 'Club ' + w, hs: done ? String((h * 3 + r) % 4) : live ? '2' : null, as: done ? String((w * 5 + r) % 3) : live ? '1' : null, st: done ? 'FT' : live ? '2H' : 'NS', r: String(r + 1), sp: 'Soccer', pp: false };
  }
  return { v: 1, id: '4668', league: 'x', season: s, updated: 'x', events };
}
const CUR = season('2026-2027', START), OLD = season('2025-2026', START - 370 * DAY), EV = Object.values(CUR.events), over = EV.filter(e => e.st === 'FT');
const TABLE = AR.map((a, i) => ({ id: ID(i), n: 'Club ' + i, ar: a, p: 9, w: Math.max(0, 8 - (i >> 1)), d: 1, l: Math.min(8, i >> 1), gf: 28 - i, ga: 6 + i, pts: Math.max(1, 25 - (i >> 1) * 3 - i % 2), f: 'wwdlw', mv: i % 3 - 1 }));
const ZONES = [{ from: 1, to: 3, k: 'acle' }, { from: 4, to: 4, k: 'acl2' }, { from: 16, to: 18, k: 'down' }];
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', last: [], next: [], table: TABLE, zones: ZONES, seasons: ['2026-2027', '2025-2026', '2024-2025'], champs: [] };
const CHAMPS = { v: 1, id: '4668', complete: true, titles: { [ID(0)]: 19, [ID(1)]: 11, [ID(2)]: 3 }, updated: 'x', held: ['2024-2025'], seasons: ['2025-2026', '2024-2025', '2023-2024', '2022-2023', '2021-2022', '2020-2021', '2019-2020', '2018-2019', '2017-2018', '2016-2017'].map((s, i) => ({ s, id: ID([0, 2, 0, 1][i % 4]), en: 'Club', ar: AR[[0, 2, 0, 1][i % 4]], src: 'archive+wikidata' })) };
const SCORERS = { v: 1, id: '4668', lic: 'CC BY-SA 4.0', updated: 'x', seasons: { '2025-2026': { top: [{ ar: 'لاعب أول', en: 'Player One', team: ID(1), goals: 28 }], src: [] }, '2024-2025': { top: [{ ar: 'لاعب ثاني', en: 'Player Two', team: ID(0), goals: 25 }, { ar: 'لاعب ثالث', en: 'Player Three', team: ID(2), goals: 25 }], src: [] } } };
const mine = (i, e) => ({ id: e.id, lg: '4668', s: e.s, t: e.t, home: e.h === ID(i), vs: e.h === ID(i) ? e.a : e.h, vsn: 'x', gf: e.hs == null ? null : e.h === ID(i) ? e.hs : e.as, ga: e.hs == null ? null : e.h === ID(i) ? e.as : e.hs, st: e.st, r: e.r });
const its = i => EV.filter(e => e.h === ID(i) || e.a === ID(i));
const TEAM = i => ({ v: 1, id: ID(i), en: 'Club ' + i, ar: AR[i], updated: 'x', last: its(i).filter(e => e.st === 'FT').reverse().map(e => mine(i, e)), next: its(i).filter(e => e.st === 'NS').slice(0, 5).map(e => mine(i, e)) });
const MEET = Array.from({ length: 34 }, (_, k) => ({ id: 'm' + k, lg: '4668', s: '20' + (24 - (k >> 1)), t: iso(NOW - (200 + k * 170) * DAY), r: '3', h: ID(k % 2), a: ID(1 - k % 2), hn: 'x', an: 'y', hs: String(k % 3), as: String((k >> 1) % 3), st: 'FT' }));
const PAIRS = {}; for (let i = 0; i < N; i++) for (let j = i + 1; j < N; j++) PAIRS[`h2h/${ID(i)}-${ID(j)}.json`] = { v: 1, pair: `${ID(i)}-${ID(j)}`, meetings: MEET.map(m => Object.assign({}, m, { id: m.id + i + 'x' + j, h: m.h === ID(0) ? ID(i) : ID(j), a: m.a === ID(0) ? ID(i) : ID(j) })) };
const last = over[over.length - 1], PLAYERS = { 1: { ar: 'مهاجم أول', en: 'Forward One' }, 2: { ar: 'مدافع ثاني', en: 'Back Two' }, 3: { ar: '', en: 'Winger Three' } };
const GOALS = { v: 1, lg: '4668', s: '2026-2027', through: last.t.slice(0, 10), full: true, players: PLAYERS, ev: { [last.id]: [[12, 'h', '1', ''], [55, 'h', '1', 'p'], [71, 'a', '3', ''], [88, 'a', '2', 'o']] }, top: [['1', ID(0), 11], ['3', ID(1), 9], ['2', ID(2), 2]] };
const INDEX = { v: 1, updated: 'x', teams: Object.fromEntries(AR.map((a, i) => [ID(i), { en: 'Club ' + i, ar: a, leagues: ['4668'] }])), leagues: { '4668': { en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي' } } };
const FILES = Object.assign({ 'index.json': INDEX, 'sports/4668.json': SPORTS, 'store/4668/2026-2027.json': CUR, 'store/4668/2025-2026.json': OLD, 'champions/4668.json': CHAMPS, 'scorers/4668.json': SCORERS,
  'results/4668.json': { v: 1, id: '4668', results: over.slice(-30).reverse() }, 'goals/4668/2026-2027.json': GOALS }, PAIRS, Object.fromEntries(AR.map((_, i) => [`teams/${ID(i)}.json`, TEAM(i)])));
const tsdb = e => ({ idEvent: e.id, idLeague: '4668', idHomeTeam: e.h, idAwayTeam: e.a, strHomeTeam: e.hn, strAwayTeam: e.an, strStatus: e.st, intHomeScore: e.hs, intAwayScore: e.as, strProgress: e.st === '2H' ? '67' : null, strTimestamp: e.t.slice(0, 19), dateEvent: e.t.slice(0, 10),
  strTime: e.t.slice(11, 19), strSport: 'Soccer', strSeason: e.s, intRound: e.r, strLeague: 'Saudi-Arabian Pro League', strVenue: 'King Abdullah Sports City' });
const LEAGUE = { league: 'Saudi-Arabian Pro League', id: '4668', updated: iso(NOW - 120000), events: EV.filter(e => Math.abs(Date.parse(e.t) - NOW) < 9 * DAY).map(tsdb) };

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open({ files = FILES, hash = '', page = 'dist/tv.html', size = [1920, 1080], big = false } = {}) {
  const ctx = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' }), errors = [], asked = [];
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), h = { 'Access-Control-Allow-Origin': '*' }, js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u), a = /\/(?:data-archive|football\/archive|data-honours|football\/honours)\/(.+)$/.exec(u);
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: h });
    if (/\/assets\/fonts\/[^/]*$/.test(u)) return r.fulfill({ path: path.join(ROOT, 'assets/fonts', u.split('/').pop()), headers: h }).catch(() => r.abort());
    if (a) { asked.push(a[1]); const f = files[a[1]]; return f === undefined ? r.fulfill({ status: 404, body: '' }) : typeof f === 'string' ? r.fulfill({ body: f, headers: h }) : r.fulfill({ json: f, headers: h }); }
    if (/data-leagues\/leagues\/saudi-arabian-pro-league\.json/.test(u)) return r.fulfill({ json: LEAGUE, headers: h });
    if (/thesportsdb\.com\/api/.test(u)) return r.fulfill({ json: { events: null, results: null, table: null, teams: null }, headers: h });
    return r.abort();
  });
  const p = await ctx.newPage();
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.addInitScript(() => { window.UrtvMatches = { openTeams: () => true, follow: () => true, unfollow: () => true, followLeague: () => true, unfollowLeague: () => true, remind: () => true }; });
  await p.goto('file://' + path.join(ROOT, page) + `#gap=0&matchpage=1&sport=1&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=${ID(0)},${ID(1)}&leagues=Saudi-Arabian Pro League&formstyle=boxes-letters` + hash);
  await p.waitForFunction(() => typeof SPORTS !== 'undefined' && SPORTS && MATCHES_LOADED, null, { timeout: 15000 }).catch(() => errors.push('sports.js not read'));
  if (big) await p.evaluate(() => { const s = document.documentElement.style; s.setProperty('--u', innerWidth / 1920 * 1.15 + 'px'); mpRender(); });
  return { p, ctx, errors, asked };
}
// every screen of the brief: how it is come to, and what must be on it
const LG = { k: 'league', id: '4668' }, CB = { k: 'club', id: ID(0), vs: ID(1) };
const SCREENS = [['0 the day', null], ['0 my teams', { k: 'mine' }], ['1 a league\'s home', LG], ['2 a round', { ...LG, tab: 2 }], ['3 the table', { ...LG, tab: 0 }], ['3 a club\'s quick view', { ...LG, tab: 0 }, 'qv'], ['1 the clubs', { ...LG, tab: 5 }],
  ['4 a club', CB], ['5 a club\'s month', { ...CB, tab: 1 }], ['5 a club\'s titles', { ...CB, tab: 3 }], ['5 two clubs', { ...CB, tab: 4 }], ['6 the seasons', { ...LG, tab: 7 }], ['6 a past season', { ...LG, season: '2025-2026', tab: 0 }],
  ['7 a coming game', null, 'NS'], ['7 a live game', null, '2H'], ['7 a finished game', null, 'FT']];
const show = async (p, [, v, extra]) => {
  await p.evaluate(() => { let i = 0; while ((MP.view || MP.detail || MP.qv) && i++ < 20) mpBack(); MP.zone = 'rows'; MP.r = 0; mpRender(); });
  if (v) await p.evaluate(v => mpGo(v), v);
  if (extra === 'qv') await p.evaluate(() => { MP.r = 1; mpQvOpen(); });
  else if (extra) await p.evaluate(([st, id]) => mpOpen(st === 'FT' ? archEv(MP_LAST_OF) : fbGames().find(e => e.strStatus === st)), [extra, last.id]);
  await p.waitForTimeout(v || extra ? 260 : 120);
  await p.evaluate(() => mpRender());
};

// ---- 1 the look
const measure = p => p.evaluate(() => {
  const out = [], U = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--u')), num = c => (c.match(/[\d.]+/g) || [0, 0, 0, 0]).map(Number), a = c => { const n = num(c); return n.length > 3 ? n[3] : 1; };
  const lum = c => { const f = v => { v /= 255; return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }; return .2126 * f(c[0]) + .7152 * f(c[1]) + .0722 * f(c[2]); };
  const ratio = (x, y) => { const p = lum(x), q = lum(y); return (Math.max(p, q) + .05) / (Math.min(p, q) + .05); }, sat = c => Math.max(...c.slice(0, 3)) - Math.min(...c.slice(0, 3));
  const roots = ['mp', 'mp-detail', 'mp-qv'].map(i => document.getElementById(i)).filter(e => e && !e.hidden && (e.id !== 'mp' || !MP.detail)), say = e => (e.className && typeof e.className === 'string' ? e.tagName + '.' + e.className : e.tagName + '#' + e.id) + ' «' + e.textContent.trim().slice(0, 24) + '»';
  const seen = e => { const c = getComputedStyle(e), r = e.getBoundingClientRect(); return c.visibility !== 'hidden' && c.display !== 'none' && r.width > 0 && r.height > 0; };
  const foc = [];
  roots.forEach(root => [root, ...root.querySelectorAll('*')].filter(seen).forEach(e => {
    const r = e.getBoundingClientRect();
    if (e.classList.contains('f')) foc.push(e);
    [null, '::before', '::after'].forEach(ps => {
      const c = getComputedStyle(e, ps);
      if (ps && (c.content === 'none' || c.content === 'normal')) return;
      ['Top', 'Right', 'Bottom', 'Left'].forEach(s => { if (parseFloat(c['border' + s + 'Width']) > 0 && c['border' + s + 'Style'] !== 'none' && a(c['border' + s + 'Color']) > 0) out.push('border ' + say(e)); });
      if (c.outlineStyle !== 'none' && parseFloat(c.outlineWidth) > 0 && e.id !== 'mp-q') out.push('outline ' + say(e));
      if (/underline/.test(c.textDecorationLine)) out.push('underline ' + say(e));
      if (c.boxShadow !== 'none') out.push('shadow ' + say(e));
      if ((c.backdropFilter && c.backdropFilter !== 'none') || /blur/.test(c.filter)) out.push('blur ' + say(e));
      const w = ps ? parseFloat(c.width) : r.width, h = ps ? parseFloat(c.height) : r.height, filled = a(c.backgroundColor) > 0;
      if (filled && Math.min(w, h) <= 5 * U && Math.max(w, h) > 24 * U) out.push('hairline ' + say(e));
      if (filled && e.textContent.trim() && !ps && h > 24 * U && parseFloat(c.borderTopLeftRadius) >= h / 2 - .5) out.push('pill ' + say(e));
      if (/gradient/.test(c.backgroundImage)) out.push('gradient ' + say(e));
    });
  }));
  // the text: inside the screen, not under a clipping edge, readable, coloured only where the colour says something
  const clip = e => { const l = []; for (let n = e; n && n !== document.documentElement; n = n.parentElement) if (/hidden|clip/.test(getComputedStyle(n).overflow)) l.push(n.getBoundingClientRect()); return l; };
  const gb = getComputedStyle(document.body).backgroundColor, ground = num(gb).slice(0, 3).concat(a(gb));
  const words = [], blockOf = e => { for (let k = e; k; k = k.parentElement) if (k.dataset && k.dataset.r != null || (a(getComputedStyle(k).backgroundColor) > 0 && !k.matches('.fbox,.mpbar'))) return k; return null; };
  roots.forEach(root => { const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    for (let n; (n = w.nextNode());) {
      const e = n.parentElement; if (!n.textContent.trim() || !seen(e)) continue;
      const g = document.createRange(); g.selectNodeContents(n);
      const box = clip(e), blk = blockOf(e), B = blk && blk.getBoundingClientRect(), c = num(getComputedStyle(e).color), f = e.closest('.f'), said = n.textContent.trim().slice(0, 28);
      for (const r of g.getClientRects()) { if (!r.width) continue;
        words.push([r, said, root]);
        if (B && (r.left < B.left - 1 || r.right > B.right + 1 || r.top < B.top - r.height * .3 || r.bottom > B.bottom + r.height * .3)) out.push('out of its block «' + said + '»');
        if (r.left < 0 || r.right > innerWidth || r.top < 0 || r.bottom > innerHeight) out.push('off the screen «' + said + '»');
        box.forEach(b => { if (r.left < b.left - 1 || r.right > b.right + 1 || r.top < b.top - r.height * .25 || r.bottom > b.bottom + r.height * .25) out.push('cut «' + said + '»'); }); }
      if (getComputedStyle(e).textOverflow === 'ellipsis') out.push('dots «' + said + '»');
      if (sat(c) > 40 && !e.closest('.fo,.mpr,.mpl,.mv,.ptl,.fnote')) out.push('colour ' + c + ' «' + said + '»');
      if (!f && ground[3] === 1 && !e.closest('.srcl')) { const l = []; for (let k = e; k; k = k.parentElement) { const b = num(getComputedStyle(k).backgroundColor), y = a(getComputedStyle(k).backgroundColor); if (y > 0) l.push([b, y]); if (y === 1) break; }   // without the photo the ground is known: every word is read on it too
        let g0 = ground.slice(0, 3); l.reverse().forEach(([b, y]) => { g0 = g0.map((v, i) => b[i] * y + v * (1 - y)); }); const y = a(getComputedStyle(e).color), q = ratio(g0.map((v, i) => c[i] * y + v * (1 - y)), g0); if (q < 4.5) out.push('dim ' + q.toFixed(2) + ' «' + said + '»'); }
      if (f) { const over = [], base = num(getComputedStyle(f).backgroundColor); for (let k = e; k !== f; k = k.parentElement) { const b = num(getComputedStyle(k).backgroundColor); if (a(getComputedStyle(k).backgroundColor) === 1) { over.push(b); break; } }
        const q = ratio(c, over[0] || base); if (q < 4.5) out.push('on the focus ' + q.toFixed(2) + ' «' + said + '»'); }
    } });
  words.forEach(([x, t, R], i) => { for (let k = i + 1; k < words.length; k++) { const [y, q, Q] = words[k]; if (R === Q && Math.min(x.right, y.right) - Math.max(x.left, y.left) > 3 && Math.min(x.bottom, y.bottom) - Math.max(x.top, y.top) > Math.min(x.height, y.height) * .45) out.push('on top of each other «' + t + '» «' + q + '»'); } });
  if (/كلوب|Club \d/.test(roots.map(e => e.textContent).join()) && document.documentElement.lang !== 'en') out.push('a club under two names');
  if (foc.length !== 1) out.push(foc.length + ' focused: ' + foc.map(say).join());
  foc.forEach(e => { const c = getComputedStyle(e), b = num(c.backgroundColor), r = e.getBoundingClientRect(); if (a(c.backgroundColor) !== 1 || sat(b) > 12) out.push('the focus is not solid ' + c.backgroundColor);
    if (r.top < -1 || r.bottom > innerHeight + 1 || r.left < -1 || r.right > innerWidth + 1) out.push('the focus is off the screen'); if (c.transform !== 'none') out.push('the focus moves');
    e.querySelectorAll('.fld,.fdot').forEach(d => { if (ratio(num(getComputedStyle(d).backgroundColor), b) < 3) out.push('a dot is lost on the focus ' + say(d)); }); });
  // the chosen word or day without the focus: bigger and brighter than the ones beside it
  [['#mp-days li', '.on'], ['#mp-btns.st button', '.on'], ['#mp-btns.sg button', '.on']].forEach(([q, on]) => { const all = [...document.querySelectorAll(q)].filter(seen), x = all.find(e => e.matches(on)), o = all.find(e => e !== x && !e.classList.contains('f'));
    if (!x || !o || x.classList.contains('f')) return;
    const X = getComputedStyle(x), O = getComputedStyle(o), light = lum(num(getComputedStyle(document.getElementById('mp')).color)) < .2, d = lum(num(X.color)) * a(X.color) - lum(num(O.color)) * a(O.color);
    if (parseFloat(X.fontSize) <= parseFloat(O.fontSize)) out.push('chosen not bigger ' + say(x)); if (!light && d <= 0 || light && lum(num(X.color)) >= lum(num(O.color))) out.push('chosen not brighter ' + say(x)); });
  return [...new Set(out)];
});
const LOOKS = [['glass', '&pagedark=1&pageglass=1'], ['dark', '&pagedark=1'], ['light', '']], SIZES = [['1920', {}], ['1280', { size: [1280, 720] }], ['large letters', { big: true }]];
for (const [look, hash] of LOOKS) for (const [sz, o] of SIZES) {
  const { p, ctx, errors } = await open(Object.assign({ hash }, o)), bad = [];
  await p.evaluate(e => { window.MP_LAST_OF = e; }, last);
  let n = 0;
  for (const s of SCREENS) {
    await show(p, s);
    const zones = await p.evaluate(() => MP.detail || MP.qv ? ['rows'] : ['rows'].concat(MP.btns ? ['btns'] : [], MP.tabs.length ? ['days'] : []));
    for (const z of zones) { await p.evaluate(z => { if (!MP.detail && !MP.qv) { MP.zone = z; mpRender(); } }, z); n++; (await measure(p)).forEach(x => bad.push(s[0] + ' / ' + z + ': ' + x)); }
  }
  check(`look: ${look}, ${sz}: ${SCREENS.length} screens, the focus in each part: no line, ring, underline, hairline, pill or blur; a solid readable focus; the chosen bigger and brighter; nothing cut`, n >= 35 && !bad.length && !errors.length, bad.slice(0, 12).join('\n     ') + errors.join(' | ') + ' ' + bad.length + ' of ' + n);
  await ctx.close();
}
{ // English: the same on the page laid out left to right
  const { p, ctx, errors } = await open({ page: 'dist/tv-en.html', hash: '&pagedark=1&pageglass=1&lang=en' }), bad = [];
  await p.evaluate(e => { window.MP_LAST_OF = e; }, last);
  for (const s of SCREENS) { await show(p, s); (await measure(p)).forEach(x => bad.push(s[0] + ': ' + x)); }
  check('look: English: the same on every screen', !bad.length && !errors.length, bad.slice(0, 12).join('\n     ') + errors.join(' | '));
  await ctx.close();
}

// ---- 2 the keys
{
  const { p, ctx, errors } = await open({ hash: '&pagedark=1&pageglass=1' });
  await p.evaluate(e => { window.MP_LAST_OF = e; window.press = k => { mpKey({ key: k, preventDefault() {}, target: document.body }); const f = [...document.querySelectorAll('#mp .f')].filter(e => getComputedStyle(e).visibility !== 'hidden'); return f.length === 1; }; }, last);
  for (const s of SCREENS.filter(s => !s[2])) {
    await show(p, s);
    const r = await p.evaluate(() => {
      const rows = MP.rows.length, start = MP.r, lost = [], seen = new Set([start]), todo = [start];
      const put = i => { MP.zone = 'rows'; MP.r = i; mpRender(); };
      while (todo.length) { const i = todo.pop(); for (const k of ['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight']) { put(i); if (!press(k)) lost.push(k + ' from ' + i); if (MP.zone === 'rows' && !seen.has(MP.r)) { seen.add(MP.r); todo.push(MP.r); } } }
      const up = []; put(rows - 1); for (let i = 0; i < rows + 6 && MP.zone !== 'days'; i++) { if (!press('ArrowUp')) lost.push('▲'); if (up[up.length - 1] !== MP.zone) up.push(MP.zone); }
      const down = []; for (let i = 0; i < 4 && MP.zone !== 'rows'; i++) { if (!press('ArrowDown')) lost.push('▼'); if (down[down.length - 1] !== MP.zone) down.push(MP.zone); }
      put(rows - 1); const at = [MP.zone, MP.r].join(); mpRender(); const same = [MP.zone, MP.r].join() === at && document.querySelectorAll('#mp .f').length === 1;
      return { rows, seen: seen.size, lost, up: up.filter(z => z !== 'rows').join('>'), down: down.join('>'), want: (MP.btns ? 'btns>' : '') + 'days', back: (MP.btns ? 'btns>' : '') + 'rows', same, wheel: MP.strip != null };
    });
    check(`keys: ${s[0]}: every one of its ${r.rows} blocks is reached with the arrows, the focus is never lost and stays through a refresh`, r.rows > 0 && r.seen === r.rows && !r.lost.length && r.same, JSON.stringify(r));
    check(`keys: ${s[0]}: ▲ from the last block comes to ${r.want.replace('btns', r.wheel ? 'the wheel' : 'the buttons').replace('days', 'the words')}, ▼ goes back the same way`, r.up === r.want && r.down === r.back, JSON.stringify(r));
  }
  // the wheel turns with ◀ ▶ (◀ is forward in Arabic), stops at its ends, and OK or ▼ goes into the cards
  await show(p, SCREENS[3]);
  const w = await p.evaluate(() => { const at = MP.strip, r = []; MP.zone = 'btns'; mpRender(); press('ArrowLeft'); r.push(MP.strip - at); press('ArrowRight'); press('ArrowRight'); r.push(MP.strip - at);
    for (let i = 0; i < 60; i++) if (!press('ArrowLeft')) r.push('lost'); r.push(MP.strip === MP.btns.length - 1); press('Enter'); r.push(MP.zone); MP.zone = 'btns'; mpRender(); press('ArrowDown'); r.push(MP.zone); return r.join(); });
  check('keys: the wheel: ◀ the next, ▶ the one before, it stops at its end, OK and ▼ go into the cards', w === '1,-1,true,rows,rows', w);
  const back = await p.evaluate(() => { let i = 0; while (MP.view || MP.detail) if (mpBack() !== 'closed' || i++ > 20) break; mpGo({ k: 'league', id: '4668' }); mpGo({ k: 'league', id: '4668', tab: 0 }); mpQvOpen(); const r = []; const say = () => (MP.qv ? 'qv' : MP.detail ? 'game' : MP.view ? MP.view.k + (MP.view.tab == null ? '' : MP.view.tab) : 'day');
    mpQvKey('Enter', 'ArrowLeft', 'ArrowRight'); MP.zone = 'rows'; MP.r = 0; mpRender(); press('Enter'); r.push(say()); for (let k = 0; k < 6; k++) r.push(mpBack() + ':' + say()); return r.join(' '); });
  check('keys: Back closes one level each time: the game, the club, the quick view it came from or its table, the league, the day, then out', /^game closed:club(undefined)? (closed:qv )?closed:league0 closed:league closed:day out:day/.test(back), back);
  check('keys: no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}

// ---- 3 the goals
{
  const goalsOn = async (files, what) => { const { p, ctx, errors, asked } = await open({ files }); await p.evaluate(e => { window.MP_LAST_OF = e; }, last);
    const before = asked.filter(x => x.startsWith('goals/')).length;
    await show(p, ['', null, 'FT']); await p.waitForTimeout(250);
    const game = await p.evaluate(() => { const o = document.querySelector('#mp-detail .pg-o'); return o ? [...o.children].map(d => [...d.querySelectorAll('p')].map(x => x.textContent.replace(/\u00a0/g, ' ')).join(' / ')).join(' | ') : ''; });
    await show(p, ['', LG]); await p.waitForTimeout(250);
    const home = await p.evaluate(() => { const g = document.querySelector('#mp-list .pg-g'); return { top: g ? [...g.querySelectorAll('p')].map(x => x.textContent.replace(/\s+/g, ' ').trim()).join(' / ') : '', text: document.getElementById('mp-list').textContent }; });
    const n = asked.filter(x => x.startsWith('goals/')).length; await ctx.close(); return { game, home, errors, before, n, what }; };
  const g = await goalsOn(FILES);
  check('goals: under a finished game, the home club\'s at its side and the other\'s at its own: the scorer once with his minutes, (ج) a penalty, (عكسي) an own goal', /^مهاجم أول ١٢، ٥٥ \(ج\) \| .+ ٧١ \/ مدافع ثاني ٨٨ \(عكسي\)$/.test(g.game), g.game + g.errors.join());
  check('goals: the league\'s home has its first scorers', /مهاجم أول.*١١/.test(g.home.top), g.home.top);
  check('goals: the file is asked only when a finished game or a league\'s home is opened, and once', g.before === 0 && g.n === 1, [g.before, g.n].join());
  const odd = { 'no file': undefined, 'not json': '<html>', 'an empty object': {}, 'a list': [], 'players missing': Object.assign({}, GOALS, { players: null }), 'another league\'s': Object.assign({}, GOALS, { lg: '4328' }),
    'odd values': Object.assign({}, GOALS, { ev: { [last.id]: [[0, 'h', '1', ''], [900, 'h', '1', ''], ['x', 'h', '1', ''], [5, 'z', '1', ''], [5, 'h', '77', ''], null, 7] }, top: [null, ['77', ID(0), 9], ['1', ID(0), 0], 'x'] }) };
  for (const [what, f] of Object.entries(odd)) { const files = Object.assign({}, FILES); if (f === undefined) delete files['goals/4668/2026-2027.json']; else files['goals/4668/2026-2027.json'] = f;
    const x = await goalsOn(files); check(`goals: ${what}: nothing said, no empty heading, no error`, !x.game && !x.home.top && !/الهدافون|الهدّافون/.test(x.home.text) && !x.errors.length, JSON.stringify([x.game, x.home.top, x.errors])); }
  const stale = await goalsOn(Object.assign({}, FILES, { 'goals/4668/2026-2027.json': Object.assign({}, GOALS, { through: iso(Date.parse(last.t) - 6 * DAY).slice(0, 10) }) }));
  check('goals: a file more than 4 days behind the league\'s last game: no first scorers (they would be wrong), the goals it has still under their game', !stale.home.top && /مهاجم أول/.test(stale.game), JSON.stringify([stale.home.top, stale.game]));
}
// ---- R-970 a followed league has its badge on the teams page, as a club has its crest (its games bring the badge)
{
  const badge = 'https://r2.thesportsdb.com/images/media/league/badge/x.png', { p, ctx, errors } = await open({ files: FILES });
  const r = await p.evaluate(badge => { mpGo({ k: 'mine' }); const lis = () => [...document.querySelectorAll('#mp li.mpg')].filter(e => /دوري روشن/.test(e.textContent)).map(e => (e.querySelector('img.cr') || { src: '' }).src);
    const none = lis(); fbGames().forEach(g => { g.strLeagueBadge = badge; }); mpRender(); return [none, lis()]; }, badge);
  check('the followed leagues: the league\'s badge when its games bring one, only its name when not', !errors.length && r[0].join() === '' && r[0].length === 1 && r[1].join() === badge + '/small', JSON.stringify([r, errors]));
  await ctx.close();
}
// ---- R-973 a club no kept game shows has its crest from the index's file name; a name that is no file name is left alone; the titles say since when; a Latin
// name stands between marks, never in isolates (Android 8 drew those from their end)
{
  const IX = JSON.parse(JSON.stringify(INDEX)); IX.teams[ID(0)].b = 'ab_1-C.png'; IX.teams[ID(1)].b = '../x.png'; IX.teams[ID(2)].b = 'q.png" onerror="alert(1)';
  const { p, ctx, errors } = await open({ files: Object.assign({}, FILES, { 'index.json': IX, 'champions/4668.json': Object.assign({}, CHAMPS, { first: '1974-1975' }) }) });
  await show(p, ['', { ...LG, tab: 0 }]);
  const r = await p.evaluate(ids => { const src = ids.map(id => [...document.querySelectorAll(`#mp img.cr[data-t="${id}"]`)].map(i => i.src)[0] || ''); return [src, crestSrc(ids[0], 1), spCrestOf(ids[0]), fbIso('Villa Park'), fbIso('ملعب')]; }, [ID(0), ID(1), ID(2)]);
  check('a crest from the index: small beside a row, larger where it stands big, only from a clean file name', !errors.length && r[1].endsWith('/team/badge/ab_1-C.png/small') && r[2].endsWith('/ab_1-C.png/tiny') && !r[0][1] && !r[0][2], JSON.stringify([r, errors]));
  check('a Latin name stands between left-to-right marks', r[3] === '\u200EVilla Park\u200E' && r[4] === 'ملعب', JSON.stringify(r.slice(3)));
  await show(p, ['', { ...CB, tab: 3 }]);
  const t = await p.evaluate(() => document.getElementById('mp').textContent);
  check('the titles say since when they are counted', /١٩ لقبًا منذ ١٩٧٤، آخرها/.test(t), t.slice(0, 300));
  await ctx.close();
}
// ---- R-971 the review's small findings: a league outside the archive has its name, countries in the page's language, added time, an old game's year,
// one play-off, a knockout's own order, a lost answer asked again after a minute, the game's words never on the heading
{
  const CAT = { leagues: [{ id: '4397', en: 'English League 2', ar: 'الدوري الإنجليزي الرابع', country: 'England', country_ar: 'إنجلترا', top: 1 }] };
  for (const [page, name, land] of [['dist/tv.html', 'الدوري الإنجليزي الرابع', 'إنجلترا'], ['dist/tv-en.html', 'English League 2', 'England']]) {
    const { p, ctx, errors } = await open({ page });
    const r = await p.evaluate(async cat => { archWant(CATALOGUE); await new Promise(r => setTimeout(r, 200)); Object.assign(ARCH_C[CATALOGUE], { j: cat, at: Date.now() });
      const title = () => mpView(MP.view).title; mpGo({ k: 'pick' }); const lands = MP.btns.map(b => b.t);
      const u = 'https://www.thesportsdb.com/api/v1/json/' + CONFIG.sportsKey + '/search_all_teams.php?l=English%20League%202'; archWant(u); await new Promise(r => setTimeout(r, 200));
      ARCH_C[u].j = { teams: [{ idTeam: '777001', strTeam: 'Barrow' }] };
      mpGo({ k: 'lteams', id: '4397', ar: cat.leagues[0].ar, en: cat.leagues[0].en }); mpGo({ k: 'league', id: '4397' }); const lg = title(); mpGo({ k: 'club', id: '777001' }); return [lands, lg, title(), archUrl('x') && typeof mpDMY]; }, CAT);
    check(`${page}: the country in the page's language, a league and a club outside the archive under their names (they were «#4397»)`, r[0].includes(land) && r[1] === name && r[2] && !/#/.test(r[2]) && !errors.length, JSON.stringify([r, errors]));
    await ctx.close();
  }
  const added = Object.assign({}, FILES, { 'goals/4668/2026-2027.json': Object.assign({}, GOALS, { ev: { [last.id]: [['45+2', 'h', '1', ''], ['90+4', 'a', '3', '']] } }) });
  const { p, ctx, errors } = await open({ files: added });
  await p.evaluate(e => { window.MP_LAST_OF = e; }, last);
  await show(p, ['', null, 'FT']); await p.waitForTimeout(300);
  const g = await p.evaluate(() => { mpDetailRender(); return document.getElementById('mp-detail').innerText; });
  check('a goal in added time is said as it is: «٤٥+٢»', /٤٥\+٢/.test(g) && /٩٠\+٤/.test(g), g);
  const r = await p.evaluate(([lg, now]) => {
    const ev = (n, day, h = 0) => ({ idEvent: 'q' + n + day + h, idLeague: lg, intRound: String(n), strTimestamp: new Date(now - day * 864e5 + h * 36e5).toISOString().slice(0, 19), idHomeTeam: String(100 + h), idAwayTeam: String(200 + h), strHomeTeam: 'a', strAwayTeam: 'b' });
    const league = []; for (let i = 1; i <= 10; i++) league.push(ev(i, 200 - i * 7), ev(i, 200 - i * 7, 1));
    const two = schRounds(league.concat([ev(160, 100), ev(160, 97), ev(0, 90), ev(0, 88)])).map(p => [p.name, p.games.length]);
    const cup = schRounds([1, 2, 3, 4, 5, 6, 7, 8].map(h => ev(16, h > 4 ? 200 : 20, h)).concat([ev(125, 196, 1), ev(125, 16, 2), ev(125, 16, 3)], [ev(150, 193, 1)], [ev(200, 3, 1)])).map(p => p.k);
    const late = schRounds([1, 2, 3, 4, 5, 6, 7, 8].map(h => ev(32, 220, h)).concat([1, 2, 3, 4, 5, 6, 7, 8].map(h => ev(16, h > 5 ? 200 : 20, h)), [1, 2, 3, 4].map(h => ev(0, 60, h)), [ev(0, 40, 1), ev(0, 40, 2)], [ev(0, 10, 1)])).map(p => p.k);
    return [mpDMY(Date.parse('2023-10-20T15:00:00Z')), mpDMY(now - 9 * 864e5), two.slice(-2), cup, late];
  }, ['4668', NOW]);
  check('a game of 2023 says its year, one of last week does not', /٢٠٢٣$/.test(r[0]) && !/٢٠٢/.test(r[1]), JSON.stringify(r.slice(0, 2)));
  check('a league\'s play-off is one part, not two of one name', r[2][1][1] === 4 && r[2][0][0] !== r[2][1][0], JSON.stringify(r[2]));
  check('a knockout\'s rounds stand in their order, whatever half was played first', r[3].join() === 'r16,r125,r150,r200', JSON.stringify(r[3]));
  check('... and the last rounds known only by their number of games too', r[4].join() === 'r32,r16,k0,k1,k2', JSON.stringify(r[4]));
  const again = await p.evaluate(async () => { await archLoad('sports/1.json'); return Date.now() - ARCH_C[archUrl('sports/1.json')].at; });   // 404
  check('«no such file» is an answer, kept 15 minutes', again < 60000, again);
  await ctx.route(/sports\/2\.json/, x => x.abort());
  const lost = await p.evaluate(async () => { await archLoad('sports/2.json'); return Date.now() - ARCH_C[archUrl('sports/2.json')].at; });
  check('no answer at all is asked again after a minute', lost >= 14 * 60000 && !errors.length, JSON.stringify([lost, errors]));
  await ctx.close();
  for (const [page, big] of [['dist/tv.html', true], ['dist/tv-en.html', true]]) {
    const { p, ctx } = await open({ page, big, size: [1280, 720] });
    const over = await p.evaluate(now => { const ev = Object.assign({}, fbGames().find(e => e.strStatus === 'NS')); const day = fbDayOf(now + 864e5), t = Date.parse(day + 'T20:00:00Z');
      ev.idEvent = 'late'; ev.strTimestamp = new Date(t).toISOString().slice(0, 19); ev.dateEvent = ev.strTimestamp.slice(0, 10); ev.strTime = ev.strTimestamp.slice(11); ev.idHomeTeam = '888001'; ev.idAwayTeam = '888002'; mpOpen(ev); mpDetailRender();
      const q = s => { const e = document.querySelector('#mp-detail ' + s); return e && e.getBoundingClientRect(); }, h = q('.mdp h2'), g = q('.mpgl'); return h && g ? [Math.round(h.bottom), Math.round(g.top)] : null; }, NOW);
    check(`${page}: the game's words above the band stay under the heading (large letters, 720)`, over && over[1] >= over[0] - 2, JSON.stringify(over));
    await ctx.close();
  }
}
// ---- R-976 a Latin name's hyphen is the font's own, and a long league never runs into the time beside it
{
  const { p, ctx, errors } = await open({ page: 'dist/tv-en.html', big: true, size: [1280, 720] });
  const r = await p.evaluate(async () => {
    await document.fonts.ready;
    const w = (t, f, box) => { const s = document.createElement('div'); s.style.cssText = `position:fixed;left:0;top:0;font:700 40px ${f};` + (box ? `width:${box}px` : 'white-space:nowrap;width:auto;display:inline-block'); s.textContent = t; document.body.appendChild(s); const b = s.getBoundingClientRect(); s.remove(); return [Math.round(b.width * 10), Math.round(b.height)]; };
    const out = [];
    for (const f of ["'ThmanyahDisplay'", "'Thmanyah'"]) out.push(w('Al-Nassr', f)[0] === w(nbName('Al-Nassr'), f)[0], w(nbName('Al-Nassr'), f, 60)[1] === w('Al-Nassr', f)[1], w('Al-Nassr', f, 60)[1] > w('Al-Nassr', f)[1]);
    const ev = Object.assign({}, fbGames().find(e => e.strStatus === 'NS')), bad = [], heads = [];
    for (const [id, en] of [['4351', 'AFC Champions League Elite'], ['999991', 'CONCACAF Champions Cup of the North and the South of America']]) {
      ev.idLeague = id; ev.strLeague = en; ev.intRound = '3';
      const ul = document.createElement('ul'); ul.innerHTML = mpRow(ev, Date.now(), 0, 1) + mpRow(ev, Date.now(), 1, 0); document.getElementById('mp-list').innerHTML = ''; document.getElementById('mp-list').appendChild(ul);
      const a = ul.querySelector('.mpw span'), b = ul.querySelector('.mpw i'), A = a.getBoundingClientRect(), B = b.getBoundingClientRect(), L = ul.querySelector('.mpg').getBoundingClientRect();
      heads.push(a.textContent + ' / ' + b.textContent);
      if (A.right > B.left - 4 || B.right > L.right + 1 || A.height > B.height * 1.6 || a.scrollWidth > a.clientWidth + 1) bad.push([A.right, B.left, B.right, L.right, A.height, B.height, a.scrollWidth, a.clientWidth].map(Math.round));
    }
    return [out, bad, heads];
  });
  check('tv-en: «Al-Nassr» has the font\'s own hyphen, and does not break there', r[0].join() === 'true,true,true,true,true,true', JSON.stringify(r[0]));
  check('tv-en: a long league stays off the time beside it (large letters, 720)', !r[1].length && r[2].length === 2 && !errors.length, JSON.stringify([r, errors]));
  await ctx.close();
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
console.log('all passed');
