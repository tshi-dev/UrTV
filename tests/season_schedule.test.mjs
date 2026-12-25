// 4.4 the season's schedule (docs/MATCH-ARCHIVE.md «store»): every round of a league's season in one wheel under the words, a past season, a
// club's whole season by month, the clubs of a season as a grid, a cup's rounds and phase tables; offline in a real browser, with the remote's
// keys. The season files are read only when a person opens a league or a schedule, and at most eight stay in memory. (R-911 to R-915; the wheel: R-952)
//   node tests/season_schedule.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T04:13:00Z'), DAY = 86400000;
const CL = [['136013', 'Al-Hilal', 'الهلال'], ['136022', 'Al-Nassr', 'النصر'], ['900001', 'Club One', 'نادي واحد'], ['900002', 'Club Two', 'نادي اثنين'], ['900003', 'Club Three', 'نادي ثلاثة'], ['900004', 'Club Four', 'نادي أربعة']];
const N = CL.length;
// a double round robin of six clubs: ten rounds of three games, one a week from start (a Friday); a game is over when it is before NOW
function league(lg, season, start) {
  const events = {}; let id = 0;
  for (let r = 0; r < 2 * (N - 1); r++) for (let k = 0; k < N / 2; k++) {
    const q = r % (N - 1), a = k === 0 ? N - 1 : (q + N - 1 - k) % (N - 1), b = (q + k) % (N - 1), [h, w] = r < N - 1 ? [a, b] : [b, a];
    const t = start + r * 7 * DAY + k * 7200000, done = t < NOW - 3 * 3600000, e = 'g' + lg + season + (++id);
    events[e] = { id: e, lg, s: season, t: new Date(t).toISOString().replace('.000', ''), h: CL[h][0], a: CL[w][0], hn: CL[h][1], an: CL[w][1], hs: done ? '2' : null, as: done ? '1' : null, st: done ? 'FT' : 'NS', r: String(r + 1), sp: 'Soccer', pp: false };
  }
  return { v: 1, id: lg, league: 'x', season, updated: 'x', events };
}
const game = (id, lg, s, t, h, a, r, hs, as) => ({ id, lg, s, t, h: CL[h][0], a: CL[a][0], hn: CL[h][1], an: CL[a][1], hs, as, st: hs == null ? 'NS' : 'FT', r, sp: 'Soccer', pp: false });
const LIVE = league('4668', '2026-2027', Date.parse('2026-10-02T15:00:00Z')), OLD = league('4668', '2025-2026', Date.parse('2025-09-05T15:00:00Z'));
// the past season had a play-off after its last round, and one game of round 3 played two months late
OLD.events.po = game('po', '4668', '2025-2026', '2026-06-01T17:00:00Z', 2, 3, '160', '1', '0');
Object.values(OLD.events).filter(e => e.r === '3')[0].t = '2025-11-25T15:00:00Z';
// R-949: a league whose second stage starts again at round 1 (Egypt), and the American one, whose play-offs are numbered 16 and 32 like matchdays
const TWO = league('4829', '2025-2026', Date.parse('2025-09-05T15:00:00Z')), USA = league('4346', '2025', Date.parse('2025-02-07T15:00:00Z'));
[1, 2, 3].forEach(r => [0, 1, 2, 3].forEach(k => { TWO.events['z' + r + k] = game('z' + r + k, '4829', '2025-2026', '2026-0' + (2 + r) + '-1' + k + 'T17:00:00Z', k, k + 2 > 5 ? 0 : k + 2, String(r), '1', '0'); }));
Object.values(USA.events).forEach(e => { e.r = String(+e.r + 24); });
[['32', '2025-10-20'], ['16', '2025-10-25'], ['16', '2025-11-01'], ['125', '2025-11-08'], ['200', '2025-11-20']].forEach(([r, d], i) => { USA.events['y' + i] = game('y' + i, '4346', '2025', d + 'T17:00:00Z', i, (i + 1) % 6, r, '1', '0'); });
const OTHER = (id, en, ar, season) => ({ v: 1, id, en, ar, season, updated: 'x', last: [], next: [], table: CL.map((c, i) => row(i, 5, 15 - 2 * i)), seasons: [season], champs: [] });
const row = (i, p, pts) => ({ id: CL[i][0], n: CL[i][1], ar: CL[i][2], p, w: 0, d: 0, l: 0, gf: 0, ga: 0, pts, f: '' });
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', last: [], next: [], table: CL.map((c, i) => row(i, 5, 15 - 2 * i)), seasons: ['2026-2027', '2025-2026'], champs: [] };
// a cup of knockout rounds alone, over: four, four, two games and the final
const CUP = { v: 1, id: '5649', season: '2025-2026', updated: 'x', events: {} };
[['16', '2025-09-22', 4], ['125', '2025-11-28', 4], ['150', '2026-03-18', 2], ['200', '2026-05-08', 1]].forEach(([r, d, n]) => { for (let k = 0; k < n; k++) CUP.events[r + k] = game('c' + r + k, '5649', '2025-2026', d + 'T1' + k + ':00:00Z', k % 3, k < 3 ? 3 + k : 1, r, '1', '0'); });
const SPCUP = { v: 1, id: '5649', en: 'Saudi King Cup', ar: 'كأس خادم الحرمين الشريفين', season: '2025-2026', updated: 'x', table: [], seasons: ['2025-2026', '2024-2025'], champs: [], cup: { rounds: [{ r: '200', ar: 'النهائي', games: [], ties: [] }] } };
// a cup's league phase, whole; and one the archive holds only some games of
const phase = p => ({ groups: [CL.map((c, i) => row(i, p[i], 12 - i))], md: 4, of: 8 });
const SPUCL = { v: 1, id: '4480', en: 'UEFA Champions League', ar: 'دوري أبطال أوروبا', season: '2026-2027', updated: 'x', table: [], seasons: ['2026-2027'], champs: [], cup: { phase: phase([4, 4, 4, 4, 3, 4]) } };
const SPUEL = Object.assign({}, SPUCL, { id: '4481', en: 'UEFA Europa League', ar: 'الدوري الأوروبي', cup: { phase: phase([4, 1, 1, 0, 1, 1]) } });
const UCL = { v: 1, id: '4480', season: '2026-2027', updated: 'x', events: {} };
// July's qualifying round «1», then matchdays 1 to 4 of three games
[0, 1, 2].forEach(k => { UCL.events['q' + k] = game('q' + k, '4480', '2026-2027', '2026-07-1' + k + 'T18:00:00Z', k, 5 - k, '1', '1', '0'); });
['2026-09-16', '2026-09-30', '2026-10-21', '2026-11-25'].forEach((d, m) => [0, 1, 2].forEach(k => { const t = d + 'T1' + (6 + k) + ':00:00Z', over = Date.parse(t) < NOW; UCL.events['u' + m + k] = game('u' + m + k, '4480', '2026-2027', t, k, 5 - k, String(m + 1), over ? '3' : null, over ? '0' : null); }));
const INDEX = { v: 1, updated: 'x', teams: Object.fromEntries(CL.map(c => [c[0], { en: c[1], ar: c[2], leagues: ['4668', '4480'] }])),
  leagues: { '4668': { en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي' }, '4480': { en: 'UEFA Champions League', ar: 'دوري أبطال أوروبا' }, '5649': { en: 'Saudi King Cup', ar: 'كأس خادم الحرمين الشريفين' }, '4481': { en: 'UEFA Europa League', ar: 'الدوري الأوروبي' } } };
const TEAM = { v: 1, id: '136013', en: 'Al-Hilal', ar: 'الهلال', updated: 'x', last: [], next: [] };
const ALL = { 'index.json': INDEX, 'sports/4668.json': SPORTS, 'store/4668/2026-2027.json': LIVE, 'store/4668/2025-2026.json': OLD, 'sports/5649.json': SPCUP, 'store/5649/2025-2026.json': CUP,
  'sports/4480.json': SPUCL, 'store/4480/2026-2027.json': UCL, 'sports/4481.json': SPUEL,
  'sports/4829.json': OTHER('4829', 'Egyptian Premier League', 'الدوري المصري', '2025-2026'), 'store/4829/2025-2026.json': TWO, 'sports/4346.json': OTHER('4346', 'American Major League Soccer', 'الدوري الأمريكي', '2025'), 'store/4346/2025.json': USA, 'teams/136013.json': TEAM };

const browser = await chromium.launch();
async function open(files, { en = false, width = 1920, height = 1080 } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' }), asked = [], errors = [];
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), a = /\/(?:data-archive|football\/archive)\/(.+)$/.exec(u), js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (a) asked.push(a[1]);
    if (a && files[a[1]]) return r.fulfill({ json: files[a[1]], headers: { 'Access-Control-Allow-Origin': '*' } });
    return a ? r.fulfill({ status: 404, body: '' }) : r.abort();
  });
  const p = await ctx.newPage();
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, en ? 'dist/tv-en.html' : 'dist/tv.html') + '#gap=0&matchpage=1&teams=136013');
  await p.waitForTimeout(900);
  return { p, ctx, errors, asked };
}
const go = async (p, v) => { await p.evaluate(x => mpGo(x), v); await p.waitForTimeout(900); };
const key = async (p, k, n = 1) => { for (let i = 0; i < n; i++) { await p.keyboard.press(k); await p.waitForTimeout(70); } await p.waitForTimeout(250); };
// strip: every part of the season the wheel turns over; shown: the ones on the screen; on: the chosen one, now: the one being played
const look = p => p.evaluate(() => { const T = q => [...document.querySelectorAll(q)].map(x => x.innerText.replace(/\s+/g, ' ').trim()), b = document.getElementById('mp-btns'), wheel = !b.hidden && b.classList.contains('st');
  return { tabs: T('#mp-days li').join(), strip: wheel ? MP.btns.map(x => x.t) : [], shown: wheel ? T('#mp-btns button') : [], big: wheel ? T('#mp-btns button.on').join() : '', on: wheel ? MP.strip : -1, now: wheel ? MP.btns.findIndex(x => /nw/.test(x.cls || '')) : -1,
    heads: T('#mp-list h2'), rows: T('#mp-list li.mpg'), f: [...document.querySelectorAll('#mp-list li.mpg')].findIndex(x => x.classList.contains('f')), sub: T('#mp-age').join(), zone: MP.zone,
    ring: document.querySelectorAll('#mp .f').length, title: (document.querySelector('#mp h1') || {}).innerText || '', cards: T('#mp-list .pg-k > div'),
    cut: [...document.querySelectorAll('#mp-list .mpg .nm, #mp-list .mpg .mpw span, #mp-list .pg-k strong, #mp-list .pg-k .l, #mp-btns button')].filter(x => x.scrollWidth > x.clientWidth + 1 && getComputedStyle(x).display !== 'inline').length }; });

{   // the league: its rounds
  const { p, ctx, errors, asked } = await open(ALL);
  check('no season file is asked before a league or a schedule is opened', !asked.some(x => x.startsWith('store/')), asked.join());
  await go(p, { k: 'league', id: '4668' });
  check('a league\'s home asks only the season under way, once', asked.filter(x => x.startsWith('store/')).join() === 'store/4668/2026-2027.json', asked.join());
  check('the words: its home, its games, the table, the clubs and the seasons', (await look(p)).tabs === 'الرئيسية,المباريات,الترتيب,الأندية,المواسم', (await look(p)).tabs);
  await go(p, { k: 'league', id: '4668', tab: 2 });
  let l = await look(p);
  check('every round of the season in the wheel, by number', l.strip.join() === '١,٢,٣,٤,٥,٦,٧,٨,٩,١٠', l.strip.join());
  check('it opens on the round being played (the 6th), large in the middle, three beside it at each side', l.on === 5 && l.now === 5 && l.big === 'الجولة ٦' && l.shown.join() === '٣,٤,٥,الجولة ٦,٧,٨,٩', JSON.stringify([l.on, l.now, l.big, l.shown]));
  const mid = await p.evaluate(() => { const r = document.querySelector('#mp-btns .on').getBoundingClientRect(); return Math.abs((r.left + r.right) / 2 - innerWidth / 2); });
  check('…in the very middle of the screen', mid < 3, mid);
  check('a club the page does not carry has its Arabic name from the archive\'s index', l.rows.some(x => /نادي (واحد|اثنين|ثلاثة|أربعة)/.test(x)) && !/كلوب/.test(l.rows.join()), JSON.stringify(l.rows));
  check('the round\'s own games with the day, the date and the hour', l.rows.length === 3 && /^الجمعة ٦ نوفمبر/.test(l.rows[0]) && /٦:٠٠ م/.test(l.rows[0]), JSON.stringify([l.heads, l.rows]));
  check('one focus on the screen, on the first game', l.ring === 1 && l.f === 0 && l.zone === 'rows', JSON.stringify([l.ring, l.f, l.zone]));
  await key(p, 'ArrowUp');
  await key(p, 'ArrowLeft');
  l = await look(p);
  check('▲ then ◀: the next round at once, the focus stays on the wheel', l.on === 6 && l.zone === 'btns' && l.big === 'الجولة ٧' && l.ring === 1, JSON.stringify([l.on, l.zone, l.big, l.ring]));
  await key(p, 'ArrowRight', 3);
  l = await look(p);
  check('▶ three times: a round that is over, with its results and no broadcaster', l.on === 3 && l.big === 'الجولة ٤' && l.rows.every(x => /انتهت .+ ٢ .+ ١$/.test(x) && !/ثمانية/.test(x)), JSON.stringify(l.rows));
  await key(p, 'Enter');
  check('OK on the wheel goes to its games', (await look(p)).zone === 'rows', (await look(p)).zone);
  await key(p, 'ArrowUp'); await key(p, 'ArrowRight', 9);
  check('the first round is the end: no wrap, nothing breaks', (await look(p)).on === 0 && !errors.length, errors.join('|'));
  await p.evaluate(() => { MP.stack = MP.stack; mpRender(); });
  check('a redraw keeps the round chosen', (await look(p)).on === 0);
  // a past season
  await go(p, { k: 'league', id: '4668', tab: 2, season: '2025-2026' });
  l = await look(p);
  check('a past season: its rounds and its play-off, opened on the last', l.strip.length === 11 && l.strip[10] === 'الملحق' && l.on === 10 && l.now === -1 && l.rows.length === 1, JSON.stringify([l.strip, l.on, l.now, l.rows]));
  await key(p, 'ArrowUp'); await key(p, 'ArrowRight', 8);
  l = await look(p);
  check('a game played two months late stays in its round', l.big === 'الجولة ٣' && l.rows.length === 3 && /٢٥ نوفمبر/.test(l.rows[2]), JSON.stringify([l.big, l.rows]));
  check('the season file is asked once', asked.filter(x => x === 'store/4668/2025-2026.json').length === 1, asked.filter(x => /store/.test(x)).join());
  check('nothing broke', !errors.length, errors.join('|'));
  await ctx.close();
}
{   // a second stage, and play-offs with a matchday's number
  const { p, ctx, errors } = await open(ALL);
  await go(p, { k: 'league', id: '4829', tab: 2 });
  let l = await look(p);
  check('a second stage has its own rounds after the first one\'s', l.strip.join() === '١,٢,٣,٤,٥,٦,٧,٨,٩,١٠,١,٢,٣' && l.big === 'المرحلة الثانية، الجولة ٣' && l.rows.length === 4, JSON.stringify([l.strip, l.big, l.rows.length]));
  await key(p, 'ArrowUp'); await key(p, 'ArrowRight', 12);
  l = await look(p);
  check('the first stage\'s round 1 has only its own games', l.big === 'الجولة ١' && l.rows.length === 3, JSON.stringify([l.big, l.rows.length]));
  await go(p, { k: 'league', id: '4346', tab: 2 });
  l = await look(p);
  check('play-offs numbered 16 and 32 are the play-off, not matchdays', l.strip.slice(-4).join() === '٣٤,الملحق,ربع النهائي,النهائي' && l.strip.length === 13 && !errors.length, JSON.stringify(l.strip) + errors.join('|'));
  await ctx.close();
}
{   // the clubs of a season, a grid
  const { p, ctx, errors } = await open(ALL);
  await go(p, { k: 'league', id: '4668', tab: 5 });
  let l = await look(p);
  check('the season\'s clubs, by name, each with its place and points', l.rows.length === 6 && l.rows.some(x => x === 'الهلال المركز ١، ١٥ نقطة'), JSON.stringify(l.rows));
  const box = await p.evaluate(() => [...document.querySelectorAll('#mp-list li.mpg')].map(x => { const r = x.getBoundingClientRect(); return [Math.round(r.left), Math.round(r.top)]; }));
  check('three in a row', new Set(box.slice(0, 3).map(x => x[1])).size === 1 && new Set(box.slice(0, 3).map(x => x[0])).size === 3 && box[3][1] > box[0][1], JSON.stringify(box));
  await key(p, 'ArrowLeft'); await key(p, 'ArrowDown');
  l = await look(p);
  check('◀ a club, ▼ a line', l.f === 4, l.f);
  await key(p, 'ArrowRight'); await key(p, 'ArrowUp'); check('▶ and ▲ back to the first', (await look(p)).f === 0, (await look(p)).f);
  const name = l.rows[0].replace(/ المركز.*/, '');
  await key(p, 'Enter');
  l = await look(p);
  check('OK opens the club\'s page', l.title.includes(name), l.title + ' / ' + name);
  await p.evaluate(() => mpBack()); await p.waitForTimeout(400);
  await key(p, 'ArrowDown'); await key(p, 'ArrowLeft'); await key(p, 'Enter'); await p.evaluate(() => mpBack()); await p.waitForTimeout(400);
  l = await look(p);
  check('Back returns to the clubs, the focus where it was', l.rows.length === 6 && l.f === 4 && !errors.length, JSON.stringify([l.rows.length, l.f]) + errors.join('|'));
  await ctx.close();
}
{   // a club's season, all its competitions by month
  const { p, ctx, errors } = await open(ALL);
  await go(p, { k: 'club', id: '136013', tab: 1 });
  let l = await look(p);
  check('the club\'s months, from the first game to the last, the one under way chosen, the season before at the wheel\'s start', l.strip.join() === '٢٠٢٥-٢٠٢٦,يوليو,سبتمبر,أكتوبر,نوفمبر,ديسمبر' && l.big === 'نوفمبر', JSON.stringify([l.strip, l.on]));
  check('its league and its cup together in the order they are played, a card each with the day, the other club, home or away, the hour and the round', l.cards.length >= 4 && l.cards.some(x => /أبطال أوروبا الجولة ٤/.test(x)) && l.cards.some(x => /دوري روشن الجولة ٦/.test(x)) && l.cards.every(x => /أرضه/.test(x) && !/الهلال/.test(x)), JSON.stringify(l.cards));
  check('the season under the club\'s name', /مباريات موسم ٢٠٢٦-٢٠٢٧/.test(l.sub), l.sub);
  check('no name, date or round is cut', l.cut === 0, l.cut);
  await go(p, { k: 'club', id: '136013', tab: 1, season: '2025-2026' });
  l = await look(p);
  check('a past season of the club: the scores from its side, won or lost', l.cards.length > 0 && l.cards.every(x => (/٢ - ١ فاز/.test(x) || /١ - ٢ خسر/.test(x)) && /دوري روشن/.test(x)) && !errors.length, JSON.stringify(l.cards) + errors.join('|'));
  check('…and the season after it at the wheel\'s end', l.strip[l.strip.length - 1] === '٢٠٢٦-٢٠٢٧', l.strip.join());
  await key(p, 'ArrowUp'); await key(p, 'ArrowLeft', 14); l = await look(p);
  check('◀ past the last month goes into the next season, its first month', /٢٠٢٦-٢٠٢٧/.test(l.sub) && l.zone === 'btns' && !errors.length, JSON.stringify([l.sub, l.big, l.zone]));
  await ctx.close();
}
{   // cups
  const { p, ctx, errors } = await open(ALL);
  await go(p, { k: 'league', id: '5649' });
  let l = await look(p);
  check('a cup of knockout rounds alone has no table word; its home shows the final it ended with', l.tabs === 'الرئيسية,المباريات,الأندية,المواسم' && await p.evaluate(() => /آخر مباراة/.test(document.querySelector('.pg-b').innerText)), l.tabs);
  await go(p, { k: 'league', id: '5649', tab: 2 });
  l = await look(p);
  check('its rounds in the wheel', l.strip.join() === 'دور الـ١٦,ربع النهائي,نصف النهائي,النهائي', JSON.stringify([l.tabs, l.strip]));
  check('a final is one game: the rounds before it follow, so the page tells the road to it', l.big === 'النهائي' && l.heads.length === 2 && /^نصف النهائي/.test(l.heads[0]) && l.rows.length === 7, JSON.stringify(l.heads));
  check('a cup whose newest season is over does not call it the current one', !/هذا الموسم/.test(await p.evaluate(() => { MP.view.tab = 7; mpRender(); return document.getElementById('mp').innerText; })), '');
  check('the cup\'s Arabic name from the archive', l.title.includes('كأس خادم الحرمين الشريفين'), l.title);
  await go(p, { k: 'league', id: '4480', tab: 0 });
  l = await look(p);
  check('a cup\'s league phase as a table', /الترتيب/.test(l.tabs) && await p.evaluate(() => document.querySelectorAll('#mp ul.mpt li.tr').length) === 6, JSON.stringify(l.heads));
  await go(p, { k: 'league', id: '4480', tab: 2 });
  l = await look(p);
  check('July\'s qualifying round «1» is not matchday 1', l.strip.join() === 'التصفيات,١,٢,٣,٤' && l.big === 'الجولة ٤' && l.on === 4, JSON.stringify([l.strip, l.on]));
  await go(p, { k: 'league', id: '4481' });
  l = await look(p);
  check('a cup the archive has only some games of shows no table (never a wrong one)', await p.evaluate(() => { MP.view.tab = 0; mpRender(); return !document.querySelectorAll('#mp ul.mpt li.tr').length; }) && !(await p.evaluate(() => document.querySelectorAll('#mp ul.mpt li.tr').length)), l.tabs);
  check('nothing broke', !errors.length, errors.join('|'));
  await ctx.close();
}
{   // an archive without the season file: the games of the coming days as before; the memory stays small
  const files = Object.assign({}, ALL); delete files['store/4668/2026-2027.json'];
  const { p, ctx, errors } = await open(files);
  await go(p, { k: 'league', id: '4668', tab: 2 });
  let l = await look(p);
  check('no season file: the games of the coming days by round, no wheel, no error', !l.strip.length && !errors.length && /^ما فيه شي هنا$|الجولة/.test(await p.evaluate(() => document.getElementById('mp-list').innerText)), JSON.stringify(l.heads) + errors.join('|'));
  const n = await p.evaluate(async () => { for (let i = 0; i < 14; i++) { ARCH_C[ARCH_BASE + 'store/1/' + (2000 + i) + '.json'] = { j: { events: {} }, at: i, p: null }; } mpGo({ k: 'league', id: '4668', tab: 2, season: '2025-2026' }); await new Promise(r => setTimeout(r, 600)); return Object.keys(ARCH_C).filter(k => /\/store\//.test(k)).length; });
  check('at most eight season files stay in memory', n <= 8, n);
  await ctx.close();
}
{   // English, and a small screen
  const { p, ctx, errors } = await open(ALL, { en: true });
  const ar = async () => p.evaluate(() => (document.getElementById('mp').innerText.match(/[\u0600-\u06FF]+/g) || []).join());
  await go(p, { k: 'league', id: '4668', tab: 2 });
  let l = await look(p);
  check('English: the rounds and the games with no Arabic', l.strip.join() === '1,2,3,4,5,6,7,8,9,10' && l.big === 'Round 6' && !(await ar()), JSON.stringify(l.heads) + await ar());
  await go(p, { k: 'club', id: '136013', tab: 1 });
  check('English: the club\'s name and season in English', (await look(p)).title.includes('Al-Hilal') && !(await ar()), (await look(p)).title + await ar());
  await go(p, { k: 'league', id: '5649' });
  check('English: a cup by its English name and rounds', (await look(p)).title.includes('Saudi King Cup') && !(await ar()) && !errors.length, (await look(p)).title + await ar() + errors.join('|'));
  await ctx.close();
}
{   // R-783: in the app the page lies on the home's photo (pageglass=1), anywhere else on its own ground
  const { p, ctx } = await open(ALL);
  const bg = () => p.evaluate(() => [document.documentElement, document.body].map(x => getComputedStyle(x).backgroundColor).join());
  const own = await bg();
  await p.evaluate(() => { location.hash += '&pageglass=1'; }); await p.reload(); await p.waitForTimeout(900);
  check('R-783: the ground is see-through only when the app says the photo is there', /rgba\(0, 0, 0, 0\),rgba\(0, 0, 0, 0\)/.test(await bg()) && !/^rgba\(0, 0, 0, 0\),rgba\(0, 0, 0, 0\)$/.test(own), own + ' / ' + await bg());
  await ctx.close();
}
for (const [w, h] of [[1280, 720], [960, 540]]) {
  const { p, ctx, errors } = await open(ALL, { width: w, height: h });
  await go(p, { k: 'league', id: '4668', tab: 2 });
  const l = await look(p), over = await p.evaluate(() => document.documentElement.scrollWidth > innerWidth + 1);
  check(w + ' wide: the wheel with its six neighbours and nothing cut or outside', l.shown.length === 7 && !l.cut && !over && !errors.length, JSON.stringify([l.shown, l.cut, over]) + errors.join('|'));
  await ctx.close();
}
await browser.close();
console.log(failed ? `\n${failed} FAILED` : '\nall passed');
process.exit(failed ? 1 : 0);
