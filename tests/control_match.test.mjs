// R-1072: the question «مركز التحكم» asks the home's card page when it opens (ControlMatch.ASK, a line of JavaScript in the Java): the followed team's
// game with the crests the page keeps, its time, or its score and minute while it is under way; nothing asked of the network for it, nothing kept.
// R-1120: and its second question (ControlMatch.large): the two clubs' large crests, one request for each, kept beside the small ones.
//   node tests/control_match.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import { readFileSync } from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const java = readFileSync(path.join(ROOT, 'android/launcher/src/main/java/sa/urtv/home/ControlMatch.java'), 'utf8');
const ASK = [...java.split('static final String ASK =')[1].split('";\n')[0].concat('"').matchAll(/"((?:[^"\\]|\\.)*)"/g)].map(m => JSON.parse('"' + m[1] + '"')).join('');
const NOW = Date.parse('2026-11-05T14:00:00Z'), H = 3600000, iso = ms => new Date(ms).toISOString().slice(0, 19);
const ev = (id, h, hn, a, an, at, extra = {}) => ({ idEvent: id, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', idHomeTeam: h, idAwayTeam: a, strHomeTeam: hn, strAwayTeam: an, strStatus: 'NS',
  strTimestamp: iso(at), dateEvent: iso(at).slice(0, 10), strTime: iso(at).slice(11), strSport: 'Soccer', strSeason: '2026-2027', intRound: '11', ...extra });
const teams = ['136013', 'Al-Hilal', '136022', 'Al-Nassr'];
const STATE = { soon: ev('d1', ...teams, NOW + 3 * H), live: ev('d1', ...teams, NOW - H, { strStatus: '2H', intHomeScore: '2', intAwayScore: '1', strProgress: '60' }),
  over: ev('d1', ...teams, NOW - 3 * H, { strStatus: 'FT', intHomeScore: '3', intAwayScore: '1' }) };
const DOT = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==';

const browser = await chromium.launch();
async function ask(state, crests, team = '136013') {
  const ctx = await browser.newContext({ viewport: { width: 461, height: 250 }, timezoneId: 'Asia/Riyadh' });
  await ctx.addInitScript(c => { try { localStorage.setItem('crests', JSON.stringify(c)); } catch (e) { } }, crests);
  let asked = 0;
  await ctx.route(/^https?:/, r => { asked++; const u = r.request().url(), json = j => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
    return /eventsnext\.php\?id=136013/.test(u) && STATE[state] ? json({ events: [STATE[state]] }) : /\.php/.test(u) ? json({ events: null, results: null, table: null }) : r.abort(); });
  const p = await ctx.newPage();
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + `#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&home_panel=nextmatch&teams=${team}&gap=0`);
  await p.waitForTimeout(1500);
  const kept = () => p.evaluate(() => JSON.stringify(Object.entries(localStorage).sort()));
  const before = await kept(), net = asked;
  const out = await p.evaluate(ASK);
  const after = await kept();
  const still = before === after && net === asked;
  await ctx.close();
  return { j: out ? JSON.parse(out) : null, out, still };
}
const both = { 136013: { u: 'https://r2.thesportsdb.com/a.png', d: DOT }, 136022: { u: 'https://r2.thesportsdb.com/b.png', d: DOT } };
let r = await ask('soon', both);
check('the coming game: its names in Arabic, its time, both crests from the page\'s own store, no score', r.j && r.j.h === 'الهلال' && r.j.a === 'النصر' && r.j.t === NOW + 3 * H && r.j.hc === DOT && r.j.ac === DOT && !r.j.live && r.j.hs === -1 && !r.j.st, r.out);
check('asking changes nothing the page keeps and asks nothing of the network', r.still);
r = await ask('live', both);
check('the game under way: live, its score and its minute', r.j && r.j.live && r.j.hs === 2 && r.j.as === 1 && /٦٠/.test(r.j.st), r.out);
r = await ask('soon', { 136013: { u: 'https://r2.thesportsdb.com/a.png', d: DOT }, 136022: { u: 'https://r2.thesportsdb.com/b.png' } });
check('a crest the page has only the address of is not handed over (it would be a request)', r.j && r.j.hc === DOT && r.j.ac === '' && !/https:/.test(r.out), r.out);
r = await ask('over', both);
check('a game that is over: nothing (the empty pitch)', r.out === '', r.out);
r = await ask('soon', both, '');
check('no team followed: nothing', r.out === '', r.out);

// R-1120: the large crests. The Java puts three numbers and the light mode's answer into the line
const body = java.split('static String large(boolean may) {')[1].split('\n    }\n')[0], num = n => java.match(new RegExp(n + ' = ([\\d_]+)'))[1].replace(/_/g, '');
const large = may => [...body.matchAll(/"((?:[^"\\]|\\.)*)"|\+ (may|LARGE_KEEP|LARGE_BYTES) \+/g)].map(m => m[2] ? m[2] === 'may' ? String(may) : num(m[2]) : JSON.parse('"' + m[1] + '"')).join('');
async function big({ may = true, kept, offline, status = 200, type = 'image/png', times = 2, d = DOT } = {}) {
  const ctx = await browser.newContext({ viewport: { width: 461, height: 250 }, timezoneId: 'Asia/Riyadh' });
  await ctx.addInitScript(([c, k]) => { try { localStorage.setItem('crests', JSON.stringify(c)); if (k && !localStorage.getItem('crestsLarge')) localStorage.setItem('crestsLarge', JSON.stringify(k)); } catch (e) { } },
    [{ 136013: { u: 'https://r2.thesportsdb.com/a.png', d }, 136022: { u: 'https://r2.thesportsdb.com/b.png/medium', d } }, kept]);
  const asked = [], cors = { 'Access-Control-Allow-Origin': '*' };
  await ctx.route(/^https?:/, r => { const u = r.request().url();
    if (/r2\.thesportsdb/.test(u)) { asked.push(u.replace('https://r2.thesportsdb.com/', '')); return r.fulfill({ status, headers: cors, contentType: type, body: Buffer.from(DOT.split(',')[1], 'base64') }); }
    return /eventsnext\.php\?id=136013/.test(u) ? r.fulfill({ json: { events: [STATE.soon] }, headers: cors }) : /\.php/.test(u) ? r.fulfill({ json: { events: null }, headers: cors }) : r.abort(); });
  const p = await ctx.newPage(), said = [];
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&home_panel=nextmatch&teams=136013&gap=0');
  await p.waitForTimeout(1500);
  asked.length = 0;
  if (offline) await ctx.setOffline(true);
  for (let i = 0; i < times; i++) { said.push(await p.evaluate(large(may))); await p.waitForTimeout(500); }
  const store = await p.evaluate(() => JSON.parse(localStorage.getItem('crestsLarge') || '{}'));
  await ctx.close();
  return { asked: asked.sort(), said, store };
}
const none = JSON.stringify({ h: '', a: '' }), two = JSON.stringify({ h: DOT, a: DOT });
let b = await big({ times: 4 });
check('R-1120: the large crests are asked for once each, at the address of the small one, and handed over when they are there', b.asked.join() === 'a.png/small,b.png/medium' && b.said[0] === 'wait' && b.said[1] === two && b.said[3] === two, JSON.stringify([b.asked, b.said]));
check('R-1120: and kept with the address they came from', Object.keys(b.store).sort().join() === '136013,136022' && b.store[136013].u === 'https://r2.thesportsdb.com/a.png' && b.store[136013].d === DOT, JSON.stringify(b.store));
b = await big({ kept: b.store });
check('R-1120: kept, they come at once and nothing is asked', !b.asked.length && b.said[0] === two, JSON.stringify([b.asked, b.said]));
b = await big({ kept: { 136013: { u: 'https://r2.thesportsdb.com/old.png', d: DOT } } });
check('R-1120: a new address is a new picture', b.asked.includes('a.png/small') && b.store[136013].u.endsWith('/a.png'), JSON.stringify([b.asked, b.store]));
b = await big({ may: false });
check('R-1120: the light mode asks for none', !b.asked.length && b.said[0] === none, JSON.stringify([b.asked, b.said]));
b = await big({ offline: true });
check('R-1120: nor a TV with no internet, and nothing is noted against the address', !b.asked.length && b.said[0] === none && !Object.keys(b.store).length, JSON.stringify([b.asked, b.said, b.store]));
b = await big({ status: 404, times: 3 });
check('R-1120: an address with no such picture is asked once and left for a day', b.asked.length === 2 && b.said[2] === none && b.store[136013].t === NOW && !b.store[136013].d, JSON.stringify([b.asked, b.said, b.store]));
b = await big({ kept: { 136013: { u: 'https://r2.thesportsdb.com/a.png', t: NOW - H }, 136022: { u: 'https://r2.thesportsdb.com/b.png/medium', t: NOW - 25 * H } } });
check('R-1120: and after a day once more', b.asked.join() === 'b.png/medium', JSON.stringify(b.asked));
b = await big({ type: 'text/html' });
check('R-1120: what is no picture is not kept as one', b.said[1] === none && !b.store[136013].d, JSON.stringify([b.said, b.store]));
b = await big({ d: '' });
check('R-1120: a club whose small crest is not here has no large one either', !b.asked.length && b.said[0] === none, JSON.stringify([b.asked, b.said]));
b = await big({ kept: Object.fromEntries(['1', '2', '3', '4'].map(i => [i, { u: 'https://r2.thesportsdb.com/' + i, d: DOT }])) });
check('R-1120: four clubs are kept, the oldest go', Object.keys(b.store).length === 4 && b.store[136013] && b.store[136022] && !b.store[1], Object.keys(b.store).join());
await browser.close();
process.exit(failed ? 1 : 0);
