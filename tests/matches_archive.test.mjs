// «المباريات» (#matchpage=1) with the match archive (docs/MATCH-ARCHIVE.md, branch data-archive), in a real browser, offline, on fixed data:
// A3 three followed teams all reach the page (the server's free answer holds one, the archive's team files the others)
//   node tests/matches_archive.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { readFileSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T04:13:00Z');   // 7:13 in Riyadh, a Wednesday
const ev = (id, home, hid, away, aid, iso, extra = {}) => ({ idEvent: id, idLeague: '4668', idHomeTeam: hid, idAwayTeam: aid, strHomeTeam: home,
  strAwayTeam: away, strStatus: 'NS', strTimestamp: iso, dateEvent: iso.slice(0, 10), strTime: iso.slice(11), strSport: 'Soccer', strSeason: '2026-2027', intRound: '13', ...extra });
const g = (id, t, home, vs, vsn, gf, ga, r = '13', lg = '4668') => ({ id, lg, s: '2026-2027', t, home, vs, vsn, gf, ga, st: gf == null ? 'NS' : 'FT', r });
const m = (id, t, h, hn, a, an, hs, as, lg = '4668') => ({ id, lg, s: '2026-2027', t, r: '12', h, a, hn, an, hs, as, st: 'FT' });
const team = (id, en, ar, next, last) => ({ v: 1, id, en, ar, updated: '2026-11-04T00:00:00Z', next, last });
// the server's free answer: Al-Hilal's next home game only; nothing for the two others
const SERVER_NEXT = { '136013': [ev('11', 'Al-Hilal', '136013', 'Al-Fateh', '136011', '2026-11-04T17:00:00')] };
const ARCHIVE = {
  'index.json': { v: 1, updated: '2026-11-04T00:00:00Z', teams: { '136013': { en: 'Al-Hilal', ar: 'الهلال', leagues: ['4668'] }, '136014': { en: 'Al-Nassr', ar: 'النصر', leagues: ['4668'] },
    '136015': { en: 'Al-Ittihad', ar: 'الاتحاد', leagues: ['4668'] }, '133600': { en: 'Ajax', ar: 'أياكس', leagues: ['4337'] }, '133601': { en: 'PSV Eindhoven', ar: 'آيندهوفن', leagues: ['4337', '4480'] }, '136017': { en: 'Al-Shabab', ar: 'الشباب', leagues: ['4668'] }, '136016': { en: 'Al-Qadsiah', ar: 'القادسية', leagues: ['4668'] } },
    leagues: { '4668': { en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي' }, '4328': { en: 'English Premier League', ar: 'الدوري الإنجليزي' } } },
  'teams/136013.json': team('136013', 'Al-Hilal', 'الهلال', [g('11', '2026-11-04T17:00:00Z', true, '136011', 'Al-Fateh', null, null), g('14', '2026-11-08T17:00:00Z', false, '136017', 'Al-Shabab', null, null, '14'),
    g('15', '2026-11-26T17:00:00Z', false, '4999', 'Cup Side', null, null, '', '5649')], [g('23', '2026-11-02T18:00:00Z', true, '136011', 'Al-Fateh', '3', '0', '12'), g('d:2026-10-20:136013:136016', '2026-10-20T15:00:00Z', true, '136016', 'Al-Qadsiah', '1', '1', '')]),
  'h2h/136011-136013.json': { v: 1, pair: '136011-136013', updated: '2026-11-04T00:00:00Z', meetings: [m('23', '2026-11-02T18:00:00Z', '136013', 'Al-Hilal', '136011', 'Al-Fateh', '3', '0'),
    m('d:2025-03-01:136011:136013', '2025-03-01T15:00:00Z', '136011', 'Al-Fateh', '136013', 'Al-Hilal', '0', '2')] },
  'teams/136014.json': team('136014', 'Al-Nassr', 'النصر', [g('12', '2026-11-04T18:00:00Z', false, '136016', 'Al-Qadsiah', null, null)], []),
  'teams/136015.json': team('136015', 'Al-Ittihad', 'الاتحاد', [g('13', '2026-11-05T18:00:00Z', false, '136017', 'Al-Shabab', null, null)], []),
  'results/4668.json': { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', updated: '2026-11-04T00:00:00Z', results: [
    m('21', '2026-11-03T17:00:00Z', '136015', 'Al-Ittihad', '136017', 'Al-Shabab', '2', '0'), m('22', '2026-11-03T15:00:00Z', '136016', 'Al-Qadsiah', '136020', 'Al-Ettifaq', '1', '1'),
    m('23', '2026-11-02T18:00:00Z', '136013', 'Al-Hilal', '136011', 'Al-Fateh', '3', '0')] },
  'results/4328.json': { v: 1, id: '4328', en: 'English Premier League', ar: 'الدوري الإنجليزي', updated: '2026-11-04T00:00:00Z', results: [
    m('31', '2026-11-03T20:00:00Z', '133604', 'Arsenal', '133610', 'Chelsea', '1', '2', '4328')] },
  'results/4335.json': { v: 2, results: [m('41', '2026-11-03T20:00:00Z', '133739', 'Barcelona', '133738', 'Real Madrid', '9', '9', '4335')] },   // a format this page does not know: nothing from it
};

const LEAGUES = { 'english-premier-league': { league: 'English Premier League', id: '4328', updated: '2026-11-04T04:00:00Z', events: [
  ev('51', 'Arsenal', '133604', 'Chelsea', '133610', '2026-11-07T15:00:00', { idLeague: '4328', strLeague: 'English Premier League', intRound: '11' }),
  ev('52', 'Everton', '133615', 'Fulham', '133600', '2026-11-08T15:00:00', { idLeague: '4328', strLeague: 'English Premier League', intRound: '11' })] } };
const TABLE = { table: [{ idTeam: '133604', strTeam: 'Arsenal', intRank: '1', intPoints: '25' }, { idTeam: '133610', strTeam: 'Chelsea', intRank: '2', intPoints: '22' }] };

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const json = (r, j) => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
const CATALOGUE = { leagues: [{ id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', country: 'Saudi Arabia', country_ar: 'السعودية', sport: 'Soccer', top: true },
  { id: '4328', en: 'English Premier League', ar: 'الدوري الإنجليزي', country: 'England', country_ar: 'إنجلترا', sport: 'Soccer', top: true },
  { id: '4396', en: 'English League 1', ar: '', country: 'England', country_ar: 'إنجلترا', sport: 'Soccer' },
  { id: '4337', en: 'Dutch Eredivisie', ar: 'الدوري الهولندي', country: 'Netherlands', country_ar: 'هولندا', sport: 'Soccer', top: true }] };
// the launcher's bridge, as MatchesActivity gives it; every call is written down
const HOST = () => { window.__calls = []; const w = (x, r = true) => { window.__calls.push(x); return r; };
  window.UrtvMatches = { openTeams: () => w('openTeams'), follow: (id, n) => w('follow:' + id + ':' + n), unfollow: id => w('unfollow:' + id),
    followLeague: (id, ar, en, t) => w(['followLeague', id, ar, en, t].join(':')), unfollowLeague: (id, en) => w('unfollowLeague:' + id + ':' + en) }; };
async function open(hash, { archive = ARCHIVE, host = false, sportsJs = true } = {}) {
  const ctx = await browser.newContext({ viewport: { width: 1920, height: 1080 }, timezoneId: 'Asia/Riyadh' });
  const asked = [];
  await ctx.route(/^https?:/, r => {
    const u = r.request().url();
    const a = /\/data-archive\/(.+)$/.exec(u);
    if (a) { asked.push(a[1]); return archive[a[1]] ? json(r, archive[a[1]]) : r.fulfill({ status: 404, body: '' }); }
    const js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);   // the pages' drawing is in dist/sports.js (the test's browser reads no file: XHR, the TV's WebView does)
    if (js) return sportsJs ? r.fulfill({ body: readFileSync(path.join(ROOT, 'dist', js[1]), 'utf8'), headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort();
    const l = /\/data-leagues\/leagues\/(.+)\.json$/.exec(u);
    if (l) return LEAGUES[l[1]] ? json(r, LEAGUES[l[1]]) : r.fulfill({ status: 404, body: '' });
    if (u.endsWith('/data-catalogue/catalogue/catalogue.json')) return json(r, CATALOGUE);
    if (/search_all_teams\.php\?l=English%20League%201$/.test(u)) return json(r, { teams: [{ idTeam: '134000', strTeam: 'Wigan Athletic' }, { idTeam: '134001', strTeam: 'Bolton Wanderers' }] });
    if (/lookuptable\.php\?l=4668&s=2026-2027$/.test(u)) { asked.push('table4668'); return json(r, { table: [{ idTeam: '136013', strTeam: 'Al-Hilal', intRank: '1', intPoints: '30' }, { idTeam: '136011', strTeam: 'Al-Fateh', intRank: '9', intPoints: '14' }] }); }
    if (/lookuptable\.php/.test(u) && !/l=4328&/.test(u)) return json(r, { table: null });
    if (/lookuptable\.php\?l=4328&s=2026-2027$/.test(u)) { asked.push('table'); return json(r, TABLE); }
    const n = /eventsnext\.php\?id=(\d+)/.exec(u);
    if (n) return json(r, { events: SERVER_NEXT[n[1]] || null });
    if (u.includes('eventslast.php')) return json(r, { results: null });
    return r.abort();
  });
  const p = await ctx.newPage();
  if (host) await p.addInitScript(HOST);
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&' + (/formstyle=/.test(hash) ? '' : 'formstyle=boxes-letters&') + hash + '&gap=0');   // the new screensaver app always sends #formstyle= (review F151): a page with none reads dots, so these pages say the default the app would
  await p.waitForTimeout(1200);
  return { p, ctx, errors, asked };
}
const section = (p, key) => p.$$eval(`#mp-list section[data-g="${key}"] li`, ls => ls.map(l => l.textContent));
// what is on the page: its sections in order, each with its key, its name and its games' ids (or its cards' names)
const groups = p => p.evaluate(() => [...document.querySelectorAll('#mp-list section')].map(s => ({ key: s.dataset.g, name: ((s.querySelector('h2') || {}).textContent || '').trim(), games: [...s.querySelectorAll('[data-r]')].map(x => { const r = MP.rows[+x.dataset.r]; return r.idEvent || r.t; }) })));
const ids = async (p, key) => ((await groups(p)).find(g => g.key === key) || { games: [] }).games.join();
const words = p => p.$$eval('#mp-days li', ls => ls.map(l => l.textContent).join());
const zone = (p, z, i = 0) => p.evaluate(([z, i]) => { MP.zone = z; if (z === 'rows') MP.r = i; else if (z === 'days') MP.d = i; else MP.b = i; mpRender(); }, [z, i]);

// ---- A3: three followed teams, every one on the page
{
  const { p, ctx, errors, asked } = await open('teams=136013,136014,136015&matchpage=1');
  check('A3: no script error', !errors.length, errors.join(' | '));
  check('A3: the page has the three teams', await p.evaluate(() => CONFIG.teamIds.join()) === '136013,136014,136015');
  check('A3: each followed team\'s archive file is asked for', ['teams/136013.json', 'teams/136014.json', 'teams/136015.json'].every(f => asked.includes(f)), asked.join());
  const mine = await ids(p, 'mine');
  check('A3: today «فرقك» has the server\'s game of the first team and the archive\'s away game of the second', mine === '11,12', mine);
  check('A3: …drawn as two rows of the section', (await section(p, 'mine')).length === 2);
  await p.evaluate(() => { MP.day = fbDayAdd(cityToday(), 1); MP.picked = true; mpRender(); });
  const tomorrow = await ids(p, 'mine');
  check('A3: tomorrow «فرقك» has the third team\'s game (the archive alone has it)', tomorrow === '13', tomorrow);
  check('A3: the archive\'s game is not twice (Al-Hilal\'s is the server\'s and the archive\'s)', await p.evaluate(() => fbGames().filter(e => e.idEvent === '11').length) === 1);
  check('A3: the teams\' archive games are kept for a quick reopen', await p.evaluate(() => Object.keys(JSON.parse(localStorage.getItem('archTeams'))).sort().join()) === '136013,136014,136015');
  await ctx.close();
}
{   // the archive is down (every file 404): the page is as before, the server's game alone, no error
  const { p, ctx, errors } = await open('teams=136013,136014,136015&matchpage=1', { archive: {} });
  const mine = await ids(p, 'mine');
  check('A3: with no archive the server\'s game is there and nothing breaks', !errors.length && mine === '11', errors.join(' | ') + mine);
  await ctx.close();
}

// ---- G2: yesterday's results by themselves: the followed teams' first, then the followed leagues', then the top leagues'
{
  const { p, ctx, errors, asked } = await open('teams=136015&leagues=English Premier League&matchpage=1');
  await p.evaluate(() => { MP.day = fbDayAdd(cityToday(), -1); MP.picked = true; mpRender(); });
  await p.waitForTimeout(500);
  check('G2: no script error', !errors.length, errors.join(' | '));
  check('G2: the followed league\'s and the top leagues\' results files are asked', ['results/4328.json', 'results/4668.json'].every(f => asked.includes(f)), asked.join());
  const order = (await groups(p)).map(g => g.key + ':' + g.games.join('+')).join(' ');
  check('G2: «فرقك» first (the followed team\'s result), then the followed league, then the top league; only that day, only results', order === 'mine:21 4328:31 4668:22', order);
  check('G2: a result shows its score', /٢[^٠-٩]+٠/.test(await p.textContent('#mp-list section[data-g="mine"] li')), await p.textContent('#mp-list section[data-g="mine"]'));
  check('G2: a file of an unknown format gives nothing', !(await p.evaluate(() => MP.rows.some(e => e.idEvent === '41'))));
  await p.evaluate(() => { MP.day = cityToday(); mpRender(); });
  check('G2: today shows no result of yesterday', !(await p.evaluate(() => MP.rows.some(e => ['21', '22', '31'].includes(e.idEvent)))));
  await ctx.close();
}

// ---- A2: a club's page from a game's card: its coming games by round, its last results, its meetings with the other club
{
  const { p, ctx, errors } = await open('teams=136013&matchpage=1');
  await p.evaluate(() => { const ev = fbGames().find(e => e.idEvent === '11'); mpOpen(ev); });
  const btns = await p.$$eval('#mp-detail .mdb button', bs => bs.map(b => b.dataset.k + ':' + b.textContent));
  check('A2: a game\'s page has each club\'s page among its buttons', btns.length >= 2 && btns.slice(-2).join() === 'clubHome:صفحة الهلال,clubAway:صفحة الفتح', btns.join());
  for (let i = 0; i < 8 && !(await p.$$eval('#mp-detail button.f', b => b.length && b[0].dataset.k === 'clubHome')); i++) await p.keyboard.press('ArrowLeft');
  check('A2: ◀ walks to «صفحة الهلال», one focus', await p.$$eval('#mp-detail button.f', b => b.length === 1 && b[0].dataset.k === 'clubHome'));
  await p.keyboard.press('Enter');
  await p.waitForTimeout(500);
  check('A2: no script error', !errors.length, errors.join(' | '));
  check('A2: the game closed, the club\'s page is open with its name', await p.evaluate(() => !MP.detail && MP.view && MP.view.k === 'club') && /الهلال/.test(await p.textContent('#mp-h')), await p.textContent('#mp-h'));
  // 4.4 beta 5 the club page has tabs by key: 1 «المباريات» (by round), 2 «النتائج», 4 «المواجهات»; the sections are the same as before, each under its tab
  const sec = async tab => { await p.evaluate(t => { MP.view.tab = t; mpRender(); }, tab); return (await groups(p)).map(g => g.name + ':' + g.games.join('+')); };
  const s1 = await sec(1), s2 = await sec(2), s4 = await sec(4), secs = s1.concat(s2, s4);
  check('A2: the coming games in order, then the last results, then the meetings', secs.length === 3 && secs[0] === ':11+14+15' && secs[1] === ':23+d:2026-10-20:136013:136016' && /^المواجهات مع .+:23\+d:2025-03-01:136011:136013$/.test(secs[2]), secs.join(' | '));
  await p.evaluate(() => { MP.view.tab = 1; mpRender(); });
  const rounds = await p.$$eval('#mp-list li.mpg', ls => ls.map(l => (/الجولة [٠-٩]+/.exec(l.textContent) || [''])[0]).join());
  check('A2: …each coming game with its round', /^الجولة ١٣,الجولة ١٤/.test(rounds), rounds);
  await p.evaluate(() => { MP.view.tab = 2; mpRender(); });
  check('A2: a result in the club\'s page says its day', /أمس|الاثنين|٢ نوفمبر/.test(await p.textContent('#mp-list section[data-g="last"] li')), await p.textContent('#mp-list section[data-g="last"] li'));
  await p.evaluate(() => { MP.view.tab = 0; mpRender(); });
  const tabs = await p.$$eval('#mp-days li', ls => ls.map(l => l.textContent));
  const bts = await p.$$eval('#mp-btns button', bs => bs.map(b => b.textContent));
  check('A2: the tabs are the page\'s sections; follow or unfollow the club is a button under them', tabs.slice(0, 3).join('|') === 'النادي|المباريات|النتائج' && tabs.includes('المواجهات')
    && !tabs.some(t => /متابعة|^صفحة /.test(t)) && bts.length >= 1 && /^ألغِ متابعة الهلال$/.test(bts[0]), tabs.join(' / ') + ' // ' + bts.join(' / '));
  await p.evaluate(() => { MP.view.tab = 4; mpRender(); });
  await zone(p, 'btns');
  await p.keyboard.press('Enter');
  await p.waitForTimeout(300);
  check('A2: «صفحة …» in the meetings goes to the other club, the meetings still there', await p.evaluate(() => MP.view.id === '136011' && MP.view.vs === '136013' && MP.tabs.some(t => t.k === 4)));
  await p.evaluate(() => { MP.view.tab = 4; mpRender(); });
  await p.evaluate(() => { MP.zone = 'rows'; MP.r = 0; mpRender(); });
  await p.keyboard.press('Enter');
  check('A2: OK on a game of the club\'s page opens its card', await p.evaluate(() => !!MP.detail));
  check('A2: Back goes one level each time: the game, the other club, the first club, the game it was opened from, then the day as it was',
    await p.evaluate(() => [mpBack() + (MP.view && MP.view.id), mpBack() + MP.view.id, mpBack() + (MP.view ? 'v' : '') + (MP.detail ? MP.detail.idEvent : ''), mpBack() + !!MP.detail, mpBack()].join()) === 'closed136011,closed136013,closed11,closedfalse,out', await p.evaluate(() => MP.zone));
  await ctx.close();
}
{   // a club with no archive file: its page still opens, with what the page has and «ما فيه شي هنا»
  const { p, ctx, errors } = await open('teams=136014&matchpage=1', { archive: {} });
  await p.evaluate(() => mpGo({k: 'club', id: '136014'}));
  await p.waitForTimeout(400);
  const none = await p.$$eval('#mp-list .fnone', ns => ns.map(n => n.textContent));
  await p.evaluate(() => { MP.view.tab = 2; mpRender(); });
  const none2 = await p.$$eval('#mp-list .fnone', ns => ns.map(n => n.textContent));
  check('A2: no file, no error: the empty lists say so (the coming games on «النادي», the results on «النتائج»)', !errors.length && none.length === 1 && none2.length === 1 && none.concat(none2).every(t => t === 'ما فيه شي هنا'), errors.join(' | ') + none.join(' / ') + ' // ' + none2.join(' / '));
  await ctx.close();
}

// ---- the followed leagues are words on top of the day («اليوم», each league, «فرقي»): OK opens the league (its home, its games, its table, its results)
{
  const { p, ctx, errors, asked } = await open('teams=136013&leagues=English Premier League&matchpage=1');
  check('leagues: the day\'s words: «اليوم» chosen, the followed league, «فرقي»', (await words(p)) === 'اليوم,الدوري الإنجليزي,فرقي' && await p.$eval('#mp-days li.on', l => l.textContent) === 'اليوم', await words(p));
  await zone(p, 'days', 1);
  await p.keyboard.press('Enter');
  await p.waitForTimeout(400);
  check('leagues: no script error', !errors.length, errors.join(' | '));
  check('leagues: OK on it opens the league, its name on top, its home first (no season file here: the results and the table are words of their own; the seasons only with their data)', await p.evaluate(() => MP.view && MP.view.k === 'league' && MP.view.id === '4328')
    && await p.textContent('#mp-h') === 'الدوري الإنجليزي' && (await words(p)) === 'الرئيسية,المباريات,النتائج,الترتيب', await words(p));
  await p.evaluate(() => { MP.view.tab = 0; mpRender(); });
  await p.waitForTimeout(400);
  check('leagues: the table asks TheSportsDB once for the season the league\'s games say', asked.filter(a => a === 'table').length === 1, asked.join());
  const table = await p.$$eval('#mp-list li', ls => ls.map(l => l.textContent));
  check('leagues: the table\'s rows: place, club, points', table.length === 2 && /^١\. .+٢٥ نقطة$/.test(table[0]), table.join(' / '));
  await zone(p, 'rows', 1);
  await p.keyboard.press('Enter');
  check('leagues: OK on a club of the table opens its page', await p.evaluate(() => MP.view.k === 'club' && MP.view.id === '133610'));
  await p.evaluate(() => mpBack());
  await zone(p, 'days', 2);
  await p.keyboard.press('Enter');
  const res = (await groups(p)).map(g => g.games.join('+')).join(' ');
  check('leagues: «النتائج» the league\'s last results (the archive), by day', res === '31', res);
  await zone(p, 'days', 1);
  await p.keyboard.press('Enter');
  const fx = (await groups(p)).map(g => g.name + ':' + g.games.join('+')).join(' | ');
  check('leagues: «المباريات» its coming games by round', /الجولة ١١:51\+52$/.test(fx), fx);
  check('leagues: Back to the day', await p.evaluate(() => [mpBack(), MP.view].join()) === 'closed,');
  await ctx.close();
}
{   // the table not answered (no archive table, no season known, nothing asked): 4.4 «الترتيب غير متاح لهذا الدوري» («…الآن» only offline), no error
  const { p, ctx, errors } = await open('matchpage=1', { archive: {} });
  await p.evaluate(() => mpGo({k: 'league', id: '4339', tab: 0}));
  await p.waitForTimeout(300);
  check('pins: a league with no table says so', !errors.length && await p.textContent('#mp-list .fnone') === 'الترتيب غير متاح لهذا الدوري', errors.join(' | ') + await p.textContent('#mp-list'));
  await ctx.close();
}

// ---- «فرقي», the chooser («كل الدول», a country, «فرق هذا الدوري») and the search: following natively from the page
{
  const { p, ctx, errors } = await open('teams=136013&leagues=English Premier League&matchpage=1', { host: true });
  await zone(p, 'days', 2);
  await p.keyboard.press('Enter');
  await p.waitForTimeout(300);
  check('native: OK on «فرقي» opens the page\'s own «فرقي», not the settings', await p.evaluate(() => MP.view && MP.view.k === 'mine' && !__calls.includes('openTeams')));
  const mine = (await groups(p)).map(g => g.key + ':' + g.games.join('+')).join(' | ');
  check('native: «فرقي» lists the followed teams and leagues', mine === 'teams:الهلال | leagues:الدوري الإنجليزي', mine);
  check('native: its buttons: «أضف دوريًا أو فريقًا» and the settings\' «إعدادات فرقي»', (await p.$$eval('#mp-btns button', ls => ls.map(l => l.textContent).join())) === 'أضف دوريًا أو فريقًا,إعدادات فرقي', await p.$$eval('#mp-btns button', ls => ls.map(l => l.textContent).join()));
  await zone(p, 'rows');
  await p.keyboard.press('Enter');
  check('native: OK on a team opens its club page', await p.evaluate(() => MP.view.k === 'club' && MP.view.id === '136013'));
  await p.evaluate(() => mpBack());
  await zone(p, 'btns');
  await p.keyboard.press('Enter');
  await p.waitForTimeout(300);
  const side = await p.evaluate(() => MP.btns.map(b => b.t).join());
  check('6: the chooser\'s wheel: «كل الدول» first, then each country', side === 'كل الدول,السعودية,إنجلترا,هولندا', side);
  const all = await p.$$eval('#mp-list li', ls => ls.map(l => l.textContent));
  check('6: «كل الدول» lists every league, the best-known first, with its country (a followed one says so)', all.length === 4 && all[0] === 'دوري روشن السعوديالسعودية' && all[1] === 'الدوري الإنجليزيمتابَع' && all[3] === 'English League 1إنجلترا', all.join(' / '));
  await zone(p, 'btns');
  await p.keyboard.press('ArrowLeft'); await p.keyboard.press('ArrowLeft');
  const eng = await p.$$eval('#mp-list li', ls => ls.map(l => l.textContent));
  check('6: ◀ turns to a country: its leagues alone', eng.length === 2 && /الدوري الإنجليزي/.test(eng[0]) && /English League 1/.test(eng[1]), eng.join(' / '));
  await p.keyboard.press('ArrowLeft');
  await p.keyboard.press('Enter');   // to the list
  await p.keyboard.press('Enter');   // «الدوري الهولندي»
  await p.waitForTimeout(300);
  const teams = await p.evaluate(() => MP.view.k) + ':' + (await groups(p)).map(g => g.name + '=' + g.games.join('+')).join();
  check('6: «فرق هذا الدوري»: the archive\'s clubs in it', teams === 'lteams:فرق هذا الدوري=آيندهوفن+أياكس', teams);
  await zone(p, 'btns');
  check('native: its buttons offer «تابع الدوري الهولندي» and its table and results', (await p.$$eval('#mp-btns button', ls => ls.map(l => l.textContent).join())) === 'تابع الدوري الهولندي,الترتيب والنتائج', await p.$$eval('#mp-btns button', ls => ls.map(l => l.textContent).join()));
  await p.keyboard.press('Enter');
  check('native: one OK asks again, follows nothing', await p.evaluate(() => !__calls.length) && await p.textContent('#mp-age') === 'اضغط مرة ثانية للتأكيد');
  await p.keyboard.press('Enter');
  check('native: the second OK follows the league by its own file\'s name (a built-in one)', await p.evaluate(() => __calls.join()) === 'followLeague:4337:الدوري الهولندي:Dutch Eredivisie:Dutch Eredivisie', await p.evaluate(() => __calls.join()));
  check('native: the page has it at once («دورياتي»)', await p.evaluate(() => CONFIG.ownLeagues.includes('Dutch Eredivisie') && mpLeagueIds().includes('4337')) && await p.textContent('#mp-age') === 'انضاف الدوري الهولندي لدورياتك', await p.textContent('#mp-age'));
  await p.evaluate(() => { MP.zone = 'rows'; MP.r = 1; mpRender(); });
  await p.keyboard.press('Enter');
  await p.evaluate(() => { MP.zone = 'btns'; MP.b = 0; mpRender(); });   // 4.4 follow is the club page's first button, under the tabs
  await p.keyboard.press('Enter'); await p.keyboard.press('Enter');
  check('native: a club of the league followed from its page (its English name to the app)', await p.evaluate(() => __calls.includes('follow:133600:Ajax') && CONFIG.teamIds.includes('133600')), await p.evaluate(() => __calls.join()));
  await p.evaluate(() => { mpBack(); mpBack(); });
  await zone(p, 'btns');
  await p.keyboard.press('ArrowRight'); await p.keyboard.press('Enter'); await p.keyboard.press('ArrowLeft'); await p.keyboard.press('Enter');
  await p.waitForTimeout(300);
  const l1 = await p.evaluate(() => MP.view.k) + ':' + ((await groups(p))[0] || { games: [] }).games.join('+');
  check('6: a league the archive has no club of: TheSportsDB\'s list of it', /^lteams:(بولتون|Bolton).*\+/.test(l1) && l1.split('+').length === 2, l1);
  check('native: no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}
{   // the search: a field in the strip, the archive's clubs by Arabic or English name
  const { p, ctx, errors } = await open('matchpage=1', { host: true });
  await p.evaluate(() => mpGo({k: 'find'}));
  await p.waitForTimeout(300);
  check('search: the field has the focus', await p.evaluate(() => document.activeElement && document.activeElement.id === 'mp-q'));
  await p.keyboard.type('نصر');
  await p.waitForTimeout(400);   // 4.4 beta 2: the list is drawn once the typing rests (MP_Q_MS)
  check('search: an Arabic part of the name finds the club', (await p.$$eval('#mp-list li', ls => ls.map(l => l.textContent))).join() === 'النصر');
  await p.evaluate(() => { const q = document.getElementById('mp-q'); q.value = 'psv'; q.dispatchEvent(new Event('input', {bubbles: true})); });
  await p.waitForTimeout(400);
  check('search: …and an English one', (await p.$$eval('#mp-list li', ls => ls.map(l => l.textContent))).join() === 'آيندهوفن');
  await p.keyboard.press('ArrowDown'); await p.keyboard.press('Enter');
  check('search: ▼ then OK opens the club', await p.evaluate(() => MP.view.k === 'club' && MP.view.id === '133601'));
  check('search: no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}

// ---- 4.3.3 a coming game's card: the two clubs' last 5 meetings in one line (data-archive h2h)
{
  const six = [['3', '0'], ['1', '1'], ['0', '2'], ['2', '1'], ['1', '0'], ['0', '5']].map(([x, y], i) => m('h' + i, `2026-0${9 - i}-01T15:00:00Z`, i % 2 ? '136011' : '136013', '', i % 2 ? '136013' : '136011', '', i % 2 ? y : x, i % 2 ? x : y));
  const { p, ctx, errors } = await open('teams=136013&matchpage=1', { archive: { ...ARCHIVE, 'h2h/136011-136013.json': { v: 1, pair: '136011-136013', meetings: six } } });
  await p.evaluate(() => mpOpen(fbGames().find(e => e.idEvent === '11')));
  await p.waitForTimeout(400);
  const low = await p.$eval('#mp-detail .pg-l', d => [d.querySelector('small').textContent, [...d.querySelectorAll('.n')].map(n => n.textContent.trim()).join(), d.querySelectorAll('p').length].join(' | ')).catch(() => '');
  check('h2h: a coming game\'s page has the two clubs\' meetings in numbers (how many, the home club\'s wins, the draws, the other\'s) and the last three', low === '٦ مباريات بينهم | ٣فاز الهلال,١تعادل,٢فاز الفتح | 3', low);
  const box = await p.$eval('#mp-detail .mdl', d => { const b = d.getBoundingClientRect(); return [b.top, b.bottom]; });
  check('h2h: with the meetings, the places and the forms the page stays inside the screen', box[0] >= 0 && box[1] <= 1080, box.join());
  await p.evaluate(() => mpOpen(Object.assign({}, fbGames().find(e => e.idEvent === '11'), { idEvent: 'x1', strStatus: 'FT', intHomeScore: '1', intAwayScore: '0', strTimestamp: '2026-11-03T17:00:00' })));
  check('h2h: a finished game has the numbers and the last meetings in two blocks', (await p.$$eval('#mp-detail .pg-l', d => d.length)) === 2);
  await p.evaluate(() => mpOpen(Object.assign({}, fbGames().find(e => e.idEvent === '11'), { idEvent: 'x2', idAwayTeam: '136017' })));
  await p.waitForTimeout(300);
  check('h2h: two clubs with no meeting known: no block', !(await p.$$eval('#mp-detail .mdv, #mp-detail .pg-l', d => d.length)) && !errors.length, errors.join(' | '));
  await ctx.close();
}

// ---- 4.3.3 each club's form: its last 5 results as ف ت خ, newest first, on a game's page and on the club's page
{
  const { p, ctx, errors } = await open('teams=136013&matchpage=1');
  await p.evaluate(() => mpOpen(fbGames().find(e => e.idEvent === '11')));
  await p.waitForTimeout(400);
  const forms = await p.$$eval('#mp-detail .mdt', ts => ts.map(t => [...t.querySelectorAll('.fo i')].map(i => i.className + ':' + i.textContent).join(' ')));
  check('form: on the card under each name (the home club: a win then a draw; the other: the loss it had in that game)', forms[0] === 'fbox fbl w:ف fbox fbl d:ت' && forms[1] === 'fbox fbl l:خ', JSON.stringify(forms));
  await p.evaluate(() => { mpBack(); mpGo({k: 'club', id: '136013'}); });
  await p.waitForTimeout(300);
  const tl = await p.$$eval('.pg-5 .mpr', is => is.map(i => i.className + ':' + i.textContent).join());
  check('form: on the club\'s page, its last results (a win, then a draw)', tl === 'mpr w:فاز,mpr d:تعادل', tl);
  check('form: no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}

// ---- 4.3.3 the league table's place beside each club's name on a game's card, when the league has a table
{
  const { p, ctx, errors, asked } = await open('teams=136013&matchpage=1');
  await p.evaluate(() => mpOpen(fbGames().find(e => e.idEvent === '11')));
  await p.waitForTimeout(400);
  const rk = await p.$$eval('#mp-detail .mdt', ts => ts.map(t => (t.querySelector('.rk') || {}).textContent || ''));
  check('table: each club\'s place under its name', rk.join('|') === 'الأول|التاسع', rk.join('|'));
  // R-1173: the ink of a line and of the one under it (the names' tails are long in the TV's font), .06 rem and more between them
  const air = await p.evaluate(() => {
    const cx = document.createElement('canvas').getContext('2d'), rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
    const line = (e, t) => { const g = document.createRange(); g.selectNodeContents(e); const b = g.getBoundingClientRect(), s = getComputedStyle(e); cx.font = `${s.fontWeight} ${s.fontSize} ${s.fontFamily}`; const m = cx.measureText(t || e.textContent);
      const base = b.top + (b.height - m.fontBoundingBoxAscent - m.fontBoundingBoxDescent) / 2 + m.fontBoundingBoxAscent; return { top: base - m.actualBoundingBoxAscent, low: base + m.actualBoundingBoxDescent }; };
    const gap = (a, b, t) => +((line(b).top - line(a, t).low) / rem).toFixed(3), out = [];
    document.querySelectorAll('#mp-detail .mdt').forEach(t => out.push(gap(t.querySelector('b'), t.querySelector('.rk'), 'النصر ج')));
    const k = document.querySelector('#mp-detail .mdk .mpk'); out.push(gap(k, k.nextElementSibling));
    return out;
  });
  check('R-1173 a game\'s page: the line under a club\'s name, and the one under the hour, are clear of the letters above', air.length === 3 && air.every(x => x >= .06), air.join());
  check('table: one request for the league\'s season', asked.filter(a => a === 'table4668').length === 1, asked.join());
  await p.evaluate(() => mpOpen(Object.assign({}, fbGames().find(e => e.idEvent === '11'), { idEvent: 'x3', idLeague: '4339' })));
  await p.waitForTimeout(300);
  check('table: a league with no table: no place shown, no error', !(await p.$$eval('#mp-detail .rk', r => r.length)) && !errors.length, errors.join(' | '));
  await ctx.close();
}

// ---- 4.3.3 the home card «مباراة فريقك القادمة»: the followed teams' next game alone, in the games' card look, the clubs' last meetings under it
{
  const { p, ctx, errors } = await open('widget=1&home_panel=nextmatch&teams=136013,136014');
  await p.waitForTimeout(600);
  const c = await p.evaluate(() => { const k = CARDS[0]; return { kind: k.kind, eff: k.eff, hd: k.hd.textContent, rows: [...k.ul.children].map(li => li.className + '|' + li.textContent) }; });
  check('next match: the card is there with its title', c.kind === 'nextmatch' && c.hd === 'مباراة فريقك القادمة', JSON.stringify(c));
  check('next match: one game, the soonest of the followed teams (not the later one), as a row of the games\' card', c.rows.length === 2 && c.rows[0].startsWith('mg|') && /الهلال/.test(c.rows[0]) && !/القادسية/.test(c.rows[0]), JSON.stringify(c.rows));
  check('next match: under it the two clubs\' last meetings', /^h2l\|آخر مواجهتين: فاز الهلال ٢$/.test(c.rows[1]), c.rows[1]);
  check('next match: no script error', !errors.length, errors.join(' | '));
  await ctx.close();
}
{   // no meeting known, no team followed: the game alone; then the games card's own empty line
  const { p, ctx } = await open('widget=1&home_panel=nextmatch&teams=136014', { archive: { ...ARCHIVE, 'h2h/136011-136013.json': undefined } });
  await p.waitForTimeout(600);
  const rows = await p.evaluate(() => [...CARDS[0].ul.children].map(li => li.className));
  check('next match: no meetings known: the game\'s row alone', rows.join() === 'mg', rows.join());
  await ctx.close();
}

// R-509: from the first game: UP to the wheel, UP to the words, LEFT along them: the focus sits on one drawn item at every step and the keys are consumed (a key left to the WebView ringed the whole list)
{
  const { p, ctx, errors } = await open('teams=136013&leagues=English Premier League&matchpage=1', { host: true });
  await p.evaluate(() => { window.__free = []; window.addEventListener('keydown', e => { if (!e.defaultPrevented) window.__free.push(e.key); }); MP.zone = 'rows'; MP.r = 0; mpRender(); });
  const hasRows = await p.evaluate(() => MP.rows.length > 0), at = [];
  for (const k of ['ArrowUp', 'ArrowUp', 'ArrowUp', 'ArrowLeft']) { await p.keyboard.press(k); at.push(await p.evaluate(() => MP.zone + document.querySelectorAll('#mp .f').length)); }
  const r = await p.evaluate(() => ({ t: (document.querySelector('#mp .f') || {}).textContent, free: window.__free, ring: getComputedStyle(document.getElementById('mp-list')).outlineStyle }));
  check('matches page: UP, UP, UP, LEFT from the first game: the wheel, the words, the next word; one focus at every step, the keys consumed, no ring on the list', hasRows && at.join() === 'btns1,days1,days1,days1' && r.t === 'الدوري الإنجليزي' && !r.free.length && r.ring === 'none' && !errors.length, JSON.stringify([at, r]) + errors.join(' | '));
  await ctx.close();
}

// R-952 dist/sports.js not reached: the league and the club still open as plain lists, a game with its one line of meetings, no error
{
  const { p, ctx, errors } = await open('teams=136013&leagues=English Premier League&matchpage=1', { sportsJs: false });
  await p.evaluate(() => mpGo({k: 'club', id: '136013', vs: '136011'}));
  await p.waitForTimeout(300);
  const club = (await groups(p)).map(g => g.name + ':' + g.games.join('+')).join(' | ');
  check('without sports.js: a club: its coming games, then its last results', club === 'المباريات القادمة:11+14+15 | آخر النتائج:23+d:2026-10-20:136013:136016', club);
  await p.evaluate(() => mpGo({k: 'league', id: '4328'}));
  await p.waitForTimeout(400);
  check('without sports.js: a league: its table, its results and its games are the words', (await words(p)) === 'جدول الترتيب,النتائج,المباريات' && (await p.$$eval('#mp-list li', l => l.length)) === 2, await words(p));
  await p.evaluate(() => { mpBack(); mpBack(); mpOpen(fbGames().find(e => e.idEvent === '11')); });
  await p.waitForTimeout(300);
  check('without sports.js: a game: the meetings in one line', /^آخر مواجهتين: فاز الهلال ٢/.test(await p.textContent('#mp-detail .mdv')) && !errors.length, errors.join(' | '));
  await ctx.close();
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
console.log('all match archive tests passed');
