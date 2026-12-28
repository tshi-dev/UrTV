// 4.4 the football pages say nothing false (R-957 to R-965, the last checking swarm of 25 December 2026), offline in a real browser: a knockout's
// round by its name; a game the source left half way has no result; the last meetings in plain words; the day beside «آخر تحديث»; a far round whose
// hours are not set shows its days; a club's title from every competition it is in; its games from the last season it played; its meetings with the
// first opponent that has some; no table of the NBA's part of its games; a long name never on the words beside it.
//   node tests/football_truth.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T16:30:00Z'), DAY = 86400000;
const iso = ms => new Date(ms).toISOString().slice(0, 19) + 'Z';
const g = (id, lg, s, t, h, a, hs, as, r, st) => ({ id, lg, s, t: iso(t), h, hn: 'Club ' + h, a, an: 'Club ' + a, hs, as, st: st || (hs == null ? 'NS' : 'FT'), r: String(r) });
const store = (lg, s, list) => ({ v: 1, events: Object.fromEntries(list.map(x => [x.id, x])) });
const ME = '136101', season = '2026-2027', old = '2025-2026';
// a far round of five games at one moment (the source's 18:00), one with its real hours
const far = [0, 1, 2, 3, 4].map(i => g('f' + i, '4668', season, NOW + 60 * DAY, String(136110 + 2 * i), String(136111 + 2 * i), null, null, 22));
const real = [0, 1, 2, 3, 4].map(i => g('r' + i, '4668', season, NOW + 50 * DAY + i * 3600000, String(136110 + 2 * i), String(136111 + 2 * i), null, null, 21));
const files = {
  'index.json': { v: 1, teams: { [ME]: { en: 'Me', ar: 'نادينا', leagues: ['4668', '5649'] } }, leagues: { 4668: { en: 'Saudi-Arabian Pro League', ar: 'دوري روشن' }, 5649: { en: 'Saudi King Cup', ar: 'كأس الملك' } } },
  ['teams/' + ME + '.json']: { v: 1, id: ME, en: 'Me', ar: 'نادينا', updated: 'x',
    last: [{ id: 'l1', lg: '4668', s: old, t: iso(NOW - 200 * DAY), home: true, vs: '136103', vsn: 'Club 136103', gf: 1, ga: 0, st: 'FT', r: '30' }],
    next: [{ id: 'n1', lg: '4668', s: season, t: iso(NOW + 5 * DAY), home: true, vs: '136102', vsn: 'Club 136102', gf: null, ga: null, st: 'NS', r: '9' }] },
  'sports/4668.json': { v: 1, id: '4668', season, table: [], last: [], next: [], seasons: [season, old], champs: [] },
  'sports/5649.json': { v: 1, id: '5649', season: old, table: [], cup: { rounds: [] }, last: [], next: [], seasons: [old], champs: [{ s: old, id: ME, n: 'Me', ar: 'نادينا' }] },
  'sports/4387.json': { v: 1, id: '4387', season, table: [{ id: '1', n: 'Lakers', ar: 'ليكرز', p: 7, w: 7, d: 0, l: 0, gf: 800, ga: 700, pts: 21, f: 'wwwww', mv: 0 }], last: [], next: [], seasons: [season], champs: [] },
  ['store/4668/' + season + '.json']: store('4668', season, far.concat(real)),
  ['store/4668/' + old + '.json']: store('4668', old, [g('o1', '4668', old, NOW - 200 * DAY, ME, '136103', '1', '0', 30), g('o2', '4668', old, NOW - 207 * DAY, '136104', ME, '2', '0', 29)]),
  ['store/5649/' + old + '.json']: store('5649', old, []),
  ['h2h/' + ME + '-136103.json']: { v: 1, meetings: [g('o1', '4668', old, NOW - 200 * DAY, ME, '136103', '1', '0', 30)] },
};
const browser = await chromium.launch();
async function open(size = [1920, 1080], page = 'dist/tv.html') {
  const ctx = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), ok = j => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
    const js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    const a = /\/(?:data-archive|football\/archive)\/(.+)$/.exec(u);
    if (a) return files[a[1]] ? ok(files[a[1]]) : r.fulfill({ status: 404, body: '', headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/thesportsdb/.test(u)) return ok({ events: null, results: null, table: null });
    return r.fulfill({ status: 404, body: '', headers: { 'Access-Control-Allow-Origin': '*' } });
  });
  await ctx.route(/\/assets\/fonts\/[^/]*$/, r => r.fulfill({ path: path.join(ROOT, 'assets/fonts', r.request().url().split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => r.abort()));
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, page) + '#gap=0&matchpage=1&teams=' + ME);
  await p.waitForFunction(() => typeof SPORTS !== 'undefined' && SPORTS && SPORTS.pg, null, { timeout: 15000 });
  return { p, ctx, errors, go: async v => { await p.evaluate(v => mpGo(v), v); await p.waitForTimeout(900); } };
}
{
  const { p, ctx, errors, go } = await open();
  const rounds = await p.evaluate(() => [['4480', 'UEFA Champions League', 200], ['4480', 'UEFA Champions League', 125], ['4480', 'UEFA Champions League', 16], ['4480', 'UEFA Champions League', 7], ['4480', 'UEFA Champions League', 160],
    ['4480', 'UEFA Champions League', 400], ['4490', 'UEFA Nations League', 160], ['4668', 'Saudi-Arabian Pro League', 16], ['4668', 'Saudi-Arabian Pro League', 32], ['4346', 'American Major League Soccer', 150], ['4346', 'American Major League Soccer', 51],
    ['4520', 'Moroccan Championship', 16], ['5649', 'Saudi King Cup', 32], ['4668', 'Saudi-Arabian Pro League', 0]].map(([idLeague, strLeague, intRound]) => fbRoundNo({ idLeague, strLeague, intRound })));
  check('a knockout\'s round by its name, a matchday by its number; a number the source alone knows is not said', rounds.join('|')
    === 'النهائي|ربع النهائي|دور الـ١٦|الجولة ٧|الملحق|التصفيات|المركز الثالث|الجولة ١٦|الجولة ٣٢|نصف النهائي||الجولة ١٦|دور الـ٣٢|', rounds.join('|'));
  const stuck = await p.evaluate(now => { const ev = (st, h, sp) => ({ strStatus: st, strTimestamp: new Date(now - h * 3600000).toISOString().slice(0, 19), dateEvent: new Date(now - h * 3600000).toISOString().slice(0, 10), strTime: new Date(now - h * 3600000).toISOString().slice(11, 19), intHomeScore: '2', intAwayScore: '1', strSport: sp || 'Soccer' });
    return [ev('2H', 30), ev('Q1', 30, 'Basketball'), ev('2H', 1), ev('FT', 30), ev('', 30), ev('2H', 3)].map(fbScored).join(); }, NOW);
  check('a game left at «2H» or «Q1» hours after its end has no result; one under way, one just over and a finished one have', stuck === 'false,false,true,true,true,true', stuck);
  const ago = await p.evaluate(now => [fmtAgo(now - 60000), fmtAgo(now - 20 * 3600000)], NOW);
  check('«آخر تحديث» of another day says the day', ago[0] === 'آخر تحديث ٧:٢٩ م' && ago[1] === 'آخر تحديث أمس ١١:٣٠ م', ago.join('|'));
  await go({ k: 'league', id: '4668', tab: 2 });
  const tbd = await p.evaluate(async s => { const e = schStore('4668', s); return [e.filter(x => x.intRound === '22').every(timeTbd), e.filter(x => x.intRound === '21').some(timeTbd)].join(); }, season);
  check('a far round whose games all stand at one moment has no hours; one with its own hours keeps them', tbd === 'true,false', tbd);
  await go({ k: 'club', id: ME }); await p.waitForTimeout(900);
  const sub = await p.textContent('#mp-age');
  check('a club\'s last title comes from every competition of the index (the cup that is in neither its last nor its next games)', /آخر بطولة: كأس الملك ٢٠٢٥-٢٠٢٦/.test(sub), sub);
  await go({ k: 'club', id: ME, tab: 1 }); await p.waitForTimeout(900);
  const games = await p.evaluate(() => [document.getElementById('mp-age').textContent, document.querySelectorAll('.pg-k > div').length].join('|'));
  check('a club with no game this season opens on the last season it played', /٢٠٢٥-٢٠٢٦\|[12]$/.test(games), games);
  await go({ k: 'club', id: ME, tab: 4 }); await p.waitForTimeout(900);
  const vs = await p.evaluate(() => [document.querySelector('#mp-list h2').textContent, document.querySelectorAll('#mp-list .mpg').length].join('|'));
  check('«المواجهات» opens on the first opponent it has met, not on an empty page of the next one', /136103|كلوب|Club/.test(vs) && /\|1$/.test(vs), vs);
  const line = await p.evaluate(async me => { const ev = (a, b) => ({ idHomeTeam: a, idAwayTeam: b, strHomeTeam: a, strAwayTeam: b }), real = ARCH_C[ARCH_BASE + 'h2h/' + me + '-136103.json'].j.meetings[0], out = [], set = m => { ARCH_C[ARCH_BASE + 'h2h/' + me + '-136103.json'].j.meetings = m; };
    const as = (hs, a, id) => Object.assign({}, real, { hs: String(hs), as: String(a), id });
    out.push(h2hLine(ev(me, '136103'))); set([as(1, 1, 'x')]); out.push(h2hLine(ev(me, '136103'))); set([as(1, 0, 'x'), as(2, 0, 'y'), as(0, 0, 'z')]); out.push(h2hLine(ev(me, '136103'))); return out.map(x => x.replace(/[\u2060\u200e]/g, '')); }, ME);
  check('the last meetings in plain words: one has no count, and what did not happen is not said', line.join('|') === 'آخر مواجهة: فاز نادينا|آخر مواجهة: انتهت بالتعادل|آخر ٣ مواجهات: فاز نادينا ٢، تعادل ١', line.join('|'));
  await go({ k: 'league', id: '4387' }); await p.waitForTimeout(500);
  const nba = await p.evaluate(() => [[...document.querySelectorAll('#mp-days li')].map(x => x.textContent).join(), document.querySelectorAll('.pg-t li').length].join('|'));
  check('the NBA has no table (the archive holds a part of its games)', !/الترتيب/.test(nba) && /\|0$/.test(nba), nba);
  const may = await p.evaluate(now => { const ev = (d, s) => ({ idHomeTeam: '1', idAwayTeam: '2', strTimestamp: new Date(now + d * 86400000).toISOString().slice(0, 19), strStatus: s, intHomeScore: '1', intAwayScore: '0' });
    return [ev(200, 'FT'), ev(-1, 'FT'), ev(.1, 'FT'), ev(200, 'NS')].map(x => fbDone(x, now)).join(); }, NOW);
  check('R-1010: a game months ahead that the source calls finished is still to come', may === 'false,true,true,false', may);
  const fol = await p.evaluate(() => { const was = window.UrtvMatches, n = x => { window.UrtvMatches = x; return mpFollowBtn({ id: '4668' }, 'x').length; }, r = [n(undefined), n({ follow() {} }), n({ followLeague() {} })].join(); window.UrtvMatches = was; return r; });
  check('R-1011: an app that cannot follow a league from the page (4.3.8) gets no button for it', fol === '0,0,1', fol);
  const ded = await p.evaluate(() => { const r = (id, ded) => ({ id, n: 'C' + id, ar: 'نادي ' + id, p: 38, w: 22, d: 6, l: 10, gf: 56, ga: 33, pts: 72 - (ded || 0), f: 'wwllw', ...(ded ? { ded } : {}) });
    const box = document.createElement('div'); box.innerHTML = mptHtml(mptGroup({ id: '4332', rows: [r('1'), r('2', 10)], past: 1 }), 0); return [...box.querySelectorAll('li.tr .nm')].map(x => x.textContent.replace(/[\u2060\u200e]/g, '')).join('|'); });
  check('R-1012: points the league took away are said beside the club, so its row adds up', ded === 'نادي 1|نادي 2انخصم منه ١٠ نقاط', ded);
  check('no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}
for (const [w, h] of [[1280, 720], [1920, 1080]]) {   // a long name in English
  files['teams/' + ME + '.json'].en = 'Ludogorets Razgrad of Somewhere'; files['index.json'].teams[ME] = { en: 'Ludogorets Razgrad of Somewhere', ar: '', leagues: ['4668'] };
  const { p, ctx, errors, go } = await open([w, h], 'dist/tv-en.html');
  await p.evaluate(() => { document.documentElement.style.setProperty('--u', innerWidth / 1920 * 1.15 + 'px'); });
  await go({ k: 'club', id: ME }); await p.waitForTimeout(700);
  const hit = await p.evaluate(() => { const r = document.createRange(); r.selectNodeContents(document.getElementById('mp-h')); const a = r.getBoundingClientRect(), over = b => b.width && a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom;
    return [...document.querySelectorAll('#mp-days li:not([hidden]),#mp-btns button')].filter(x => over(x.getBoundingClientRect())).map(x => x.textContent).join() + '|' + [...document.querySelectorAll('#mp-days li:not([hidden])')].length; });
  check(w + ' English, large letters: the club\'s long name lies on none of the words beside it', /^\|[3-5]$/.test(hit) && !errors.length, hit + errors.join('|'));
  await ctx.close();
}
await browser.close();
process.exit(failed ? 1 : 0);
