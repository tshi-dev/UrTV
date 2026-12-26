// R-1072: the question «مركز التحكم» asks the home's card page when it opens (ControlMatch.ASK, a line of JavaScript in the Java): the followed team's
// game with the crests the page keeps, its time, or its score and minute while it is under way; nothing asked of the network for it, nothing kept.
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
await browser.close();
process.exit(failed ? 1 : 0);
