// R-1130 to R-1134: one card that turns through several things says so with dots, as «tvOS» does (TvosPlan.dots): the one that is on longer and bright, the first at the reading start, in
// the middle under the words, seven at the most. The cards of «كنبة», the classic look, the old strip, the screensaver's strip, the tafsir, the adhkar; the football home is
// tests/sport_page.test.mjs. An older app opens this page too and says no #ng=1: for it nothing changed.
//   node tests/dots.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const NOW = Date.parse('2026-12-31T14:46:00Z'), HR = 3600000, N = { 136013: 'Al-Hilal', 136022: 'Al-Nassr', 136018: 'Al-Ittihad', 137721: 'Al-Ahli', 136012: 'Al-Taawoun', 136014: 'Al-Fayha' };
const g = (id, h, a, at, x = {}) => { const t = new Date(NOW + at * HR).toISOString(); return Object.assign({ idEvent: id, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', strSeason: '2026-2027', strSport: 'Soccer', intRound: '17', idHomeTeam: h, idAwayTeam: a,
  strHomeTeam: N[h], strAwayTeam: N[a], strStatus: 'NS', intHomeScore: null, intAwayScore: null, strTimestamp: t.slice(0, 19), dateEvent: t.slice(0, 10), strTime: t.slice(11, 19) }, x); };
const L = (h, a, m) => ({ strStatus: '2H', intHomeScore: String(h), intAwayScore: String(a), strProgress: String(m) });
const LIVE = [g('1', '136013', '136014', -1.2, L(1, 0, 67)), g('2', '136022', '137721', -1.1, L(2, 2, 61)), g('3', '136018', '136012', -1, L(0, 3, 55))];
const COMING = Array.from({ length: 11 }, (_, i) => g('c' + i, ['136013', '136022', '136018'][i % 3], ['136014', '137721', '136012'][i % 3], 20 + 24 * (i % 6) + i / 10));
const NG = '&widget=1&ng=1', COUCH = NG + '&couch=1&row=1&u=1&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,.84)&home_panel=', STRIP = [1548, 128];

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(hash, { events = LIVE, teams = '136018', en = false, size = [1122, 500], before = null } = {}) {
  const c = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' }), errors = [], asked = [];
  await c.route(/^https?:/, r => {
    const u = decodeURI(r.request().url()), h = { 'Access-Control-Allow-Origin': '*' }, file = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (file) return r.fulfill({ path: path.join(ROOT, 'dist', file[1]), headers: h });
    asked.push(u);
    if (/saudi-arabian-pro-league\.json/.test(u)) return r.fulfill({ json: { id: '4668', league: 'Saudi-Arabian Pro League', updated: new Date(NOW - 60000).toISOString(), events }, headers: h });
    return r.fulfill({ status: 404, body: '', headers: h });
  });
  const p = await c.newPage();
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.install({ time: NOW });
  if (before) await p.addInitScript(before);
  await p.goto('file://' + path.join(ROOT, en ? 'dist/tv-en.html' : 'dist/tv.html') + `#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&teams=${teams}&leagues=Saudi-Arabian Pro League` + hash);
  await p.waitForFunction(w => (!w || typeof SPORTS !== 'undefined' && SPORTS) && (MATCHES_LOADED || (CONFIG.widget || !NEEDS_MATCHES) && !USES('matches')), /livenow/.test(hash), { timeout: 15000 }).catch(() => errors.push('no data'));
  await p.evaluate(() => { renderPanel(false); fitCards(); });
  const go = async s => { for (let i = 0; i < s; i++) await p.clock.runFor(1000); await p.waitForTimeout(450); };
  await go(1);
  return { p, c, errors, asked, go };
}
// a card: {n dots, on, x: the lit one's middle less the row's own, gap, order, text, box}
const see = (p, sel) => p.evaluate(sel => {
  const w = typeof sel === 'number' ? CARDS[sel].el : document.querySelector(sel), d = w.querySelector('.dots'), b = w.getBoundingClientRect(), t = w.innerText.replace(/[\u200e\u200f\u2066-\u2069]/g, '').replace(/\s+/g, ' ').trim();
  if (!d) return { n: 0, t, h: b.height };
  const at = e => { const r = e.getBoundingClientRect(); return [r.left, r.top, r.width, r.height].map(v => +v.toFixed(2)); }, dots = [...d.querySelectorAll('i')], lit = at(d.querySelector('b')), rest = dots.filter(e => !e.classList.contains('on')).map(at), all = rest.concat([lit]).sort((x, y) => x[0] - y[0]);
  const low = Math.max(...[...w.querySelectorAll('ul *')].filter(e => !e.children.length && e.textContent.trim() && e.getClientRects().length && !e.closest('.dots')).map(e => e.getBoundingClientRect().bottom));
  return { n: dots.length, on: +d.dataset.on, place: all.indexOf(lit), all, lit, rest, op: [getComputedStyle(d.querySelector('b')).opacity, getComputedStyle(dots.find(e => !e.classList.contains('on'))).opacity].map(Number), hidden: getComputedStyle(dots.find(e => e.classList.contains('on'))).opacity,
    mid: all[0][0] + (all.at(-1)[0] + all.at(-1)[2] - all[0][0]) / 2 - (b.left + b.width / 2), low, top: lit[1], in: lit[1] + lit[3] <= b.bottom, h: b.height, t, line: [d, d.querySelector('b')].map(e => { const s = getComputedStyle(e); return s.outlineStyle + s.borderTopWidth + s.textDecorationLine; }).join(), aria: d.getAttribute('aria-hidden'), move: getComputedStyle(d.querySelector('b')).transitionDuration };
}, sel);
const near = (a, b, e = .3) => Math.abs(a - b) <= e;

for (const en of [false, true]) {   // «كنبة»: three games under way, one place
  const { p, c, errors, asked, go } = await open(COUCH + 'nextprayer,livenow,matches', { en, size: STRIP }), was = asked.length, seen = [];
  for (let i = 0; i < 4; i++) { seen.push(await see(p, 1)); await go(8); }
  const [a, b] = seen, name = en ? 'English' : 'Arabic', W = a.all;
  check(`R-1130 ${name}: three games are three round dots of 9, 12 apart, the lit one 26 long and bright, the others dim; no line, no outline, not read aloud`, a.n === 3 && W.length === 3 && a.rest.every(r => near(r[2], 9) && near(r[3], 9)) && near(a.lit[2], 26) && near(a.lit[3], 9)
    && W.slice(1).every((r, i) => near(r[0] - W[i][0] - W[i][2], 12, .5)) && a.op[0] === 1 && a.op[1] < .5 && a.hidden === '0' && a.line === 'none0pxnone,none0pxnone' && a.aria === 'true', JSON.stringify(a));
  check(`…${name}: the first is at the reading start, in the middle under the words, inside the card`, a.place === (en ? 0 : 2) && b.place === 1 && near(a.mid, 0, .6) && a.in && a.low <= a.top + 1, JSON.stringify([a, b]));
  check(`R-1131 ${name}: the three take turns, the own club's first, 8 seconds each, the dot goes with them and the card keeps its height`, seen.map(x => x.on).join() === '0,1,2,0' && new Set(seen.map(x => x.t)).size === 3 && seen[3].t === a.t && /الاتحاد|Al-Ittihad/.test(a.t) && new Set(seen.map(x => x.h)).size === 1, JSON.stringify(seen.map(x => [x.on, x.t, x.h])));
  await p.evaluate(() => setLiveFocus(true, 'livenow')); const f = await see(p, 1); await go(20); const f2 = await see(p, 1);
  await p.evaluate(() => setLiveFocus(false, 'livenow')); await go(9); const f3 = await see(p, 1);
  check(`…${name}: the card with the focus stays as it is, and goes on after`, f.t === f2.t && f.on === f2.on && f3.on !== f.on, JSON.stringify([f.t, f2.t, f3.t]));
  check(`…${name}: nothing is asked for that was not`, !errors.length && asked.slice(was).every(u => /pro-league|livescore|eventsday|lookup|thesportsdb|data-archive|teams\//.test(u)), JSON.stringify([errors, asked.slice(was)]));
  await c.close();
}
{   // the matches card of «كنبة»: the followed clubs' games under way; one game: no dots, its words where they always were
  const { p, c, go } = await open(COUCH + 'matches,nextprayer', { size: STRIP, teams: '136018,136013,136022' }), a = await see(p, 0); await go(8); const b = await see(p, 0);
  check('R-1131 «مباريات» in «كنبة»: two followed clubs play, both are seen in turn', a.n === 3 && b.on === 1 && a.t !== b.t, JSON.stringify([a, b])); await c.close();
  const { p: q, c: d, go: on } = await open(COUCH + 'matches,livenow', { size: STRIP, events: LIVE.slice(2) }), e = [await see(q, 0), await see(q, 1)]; await on(9);
  check('R-1130 one game: no dots, and its words stand still', e.every(x => x.n === 0) && (await see(q, 0)).t === e[0].t && (await q.evaluate(() => !document.querySelector('.dotted'))), JSON.stringify(e)); await d.close();
}
{   // more cards than places (a notice took one): the cards take turns, told by the launcher; their dots, not a card's own
  const { p, c } = await open(COUCH + 'nextprayer,livenow,adhkar', { size: [1022, 128] }), out = [];
  for (const n of [0, 1, 2]) { await p.evaluate(n => couchTurn(n), n); await p.waitForTimeout(450); out.push(await p.evaluate(() => { const v = CARDS.filter(c => !c.el.classList.contains('coff')); return v.map(c => c.kind + ':' + (c.el.__dots ? c.el.__dots.childElementCount - 1 + '/' + c.el.__dots.dataset.on : '')); })); }
  check('R-1133 «كنبة»: cards that take turns in one place are dots there', JSON.stringify(out) === JSON.stringify([['nextprayer:', 'livenow:2/0'], ['nextprayer:', 'adhkar:2/1'], ['nextprayer:', 'livenow:2/0']]), JSON.stringify(out)); await c.close();
}
{   // the classic look: a long list goes by pages; a list of games shown whole has none
  const { p, c, go } = await open(NG + '&frost=1&u=0.5&home_panel=matches,livenow', { size: [561, 250], events: COMING, teams: '136013,136022,136018' }), a = await see(p, 0), n = await p.evaluate(() => Math.ceil(matchRows(CARDS[0]).length / (CARDS[0].cap || MATCH_ROWS)));
  await go(26); const b = await see(p, 0);
  check('R-1130 the classic look: a list longer than its card is one dot a page, under the last row', a.n === Math.min(7, n) && n > 1 && a.on === 0 && b.on === 1 && a.t !== b.t && a.low <= a.top + 1 && a.in && near(a.mid, 0, .6), JSON.stringify([n, a, b])); await c.close();
  const { p: q, c: d } = await open(NG + '&frost=1&u=0.5&home_panel=livenow', { size: [461, 250] }), l = await see(q, 0);
  check('…three games seen together are a list, with no dots', l.n === 0 && /الاتحاد/.test(l.t) && /الهلال/.test(l.t) && /النصر/.test(l.t), JSON.stringify(l)); await d.close();
}
{   // «tvOS»: its dots are the launcher's, one a card; the other games stand beside the first
  const { p, c } = await open(NG + '&couch=1&row=1&hero=1&u=1&home_panel=livenow,nextprayer', { size: [1100, 432] }), v = await p.evaluate(() => { const j = JSON.parse(heroTurn(0, false)); heroCards(); return { n: j.n, dots: document.querySelectorAll('.dots').length, t: CARDS[0].el.innerText.replace(/\s+/g, ' ') }; });
  check('R-1131 «tvOS»: the game under way large, the others beside it at once, no dots of the page\'s', v.n === 2 && v.dots === 0 && /الاتحاد/.test(v.t) && /الهلال/.test(v.t) && /النصر/.test(v.t), JSON.stringify(v)); await c.close();
}
{   // the adhkar: more than seven
  const { p, c, errors } = await open(NG + '&home_panel=adhkar', { size: [461, 250] }), n = await p.evaluate(() => CARDS[0].ad.n), a = await see(p, 0), ons = await p.evaluate(() => { const o = [], c = CARDS[0]; for (let i = 0; i < c.ad.n; i++) { cardDots(c, c.ad.n, i); o.push(+c.el.__dots.dataset.on); } return o; });
  check('R-1134 the adhkar: seven dots at the most, each for its share, never back; the old small ones are gone', n > 7 && a.n === 7 && ons[0] === 0 && ons.at(-1) === 6 && ons.every((x, i) => !i || x - ons[i - 1] === 0 || x - ons[i - 1] === 1) && (await p.evaluate(() => !document.querySelector('li.adf .d'))) && a.low <= a.top + 2 && !errors.length, JSON.stringify([n, ons, errors, a.low, a.top])); await c.close();
}
{   // the tafsir's pages, and the old strip: dots, no numbers
  const T = () => { const w = Array.from({ length: 80 }, (_, i) => 'كلمة' + i).join(' '); addEventListener('DOMContentLoaded', () => { TAFSIR = new Proxy({}, { get: () => w }); }); };
  const { p, c, go } = await open(NG + '&frost=1&u=0.5&home_panel=verse&tafsir=1', { size: [461, 250], before: T }), a = await see(p, '.week li.tafsir'); await go(12); const b = await see(p, '.week li.tafsir');
  check('R-1133 the tafsir\'s pages: dots under the text, which go with it; no «١/٢»', a.n > 1 && a.n < 7 && a.on === 0 && b.on === 1 && a.t !== b.t && !/[٠-٩]\/[٠-٩]/.test(a.t + b.t), JSON.stringify([a, b])); await c.close();
  const S = NG + '&row=1&slots=2&home_panel=nextprayer,verse,fasting';
  const { p: q, c: d, go: on } = await open(S, { size: [864, 108] }), r = await see(q, 1); await on(21); const r2 = await see(q, 2), turn = await q.evaluate(() => [document.querySelectorAll('.turnmark').length, ...CARDS.map(c => c.el.classList.contains('turnoff'))]);
  check('…the old strip\'s last place: dots, no «١/٢»; both cards of the place say the same', r.n === 2 && r.on === 0 && r2.n === 2 && r2.on === 1 && JSON.stringify(turn) === '[0,false,true,false]', JSON.stringify([r, r2, turn])); await d.close();
}
{   // the screensaver's strip: a page of games at a time
  const { p, c, go, errors } = await open('&ng=1&panel=verse', { size: [1920, 1080], teams: '136018,136013,136022' }), at = () => p.evaluate(() => { const l = document.getElementById('slot-label'), d = l.querySelector('.dots'), r = d && d.getBoundingClientRect(), b = l.getBoundingClientRect(); return { n: d && d.childElementCount - 1, on: d && +d.dataset.on, page: MATCH_PAGE, pages: MATCH_PAGES, t: l.textContent, in: r && r.left >= b.left - 1 && r.right <= b.right + 1 && r.width > 0, top: b.top, h: b.height }; }), a = await at();
  await go(Math.ceil(await p.evaluate(() => CONFIG.matchPageMs) / 1000) + 1); const b = await at();
  check('R-1130 the screensaver\'s strip: the followed clubs\' games one at a time, the dots beside its label', a.n > 1 && a.n === a.pages && a.on === a.page && b.on !== a.on && b.on === b.page && a.in && a.t === b.t && a.h === b.h && near(a.top, b.top, 1) && !errors.length, JSON.stringify([a, b, errors])); await c.close();
}
{   // a weak TV: there at once
  const { p, c } = await open(COUCH + 'livenow,nextprayer&lowram=1', { size: STRIP }), a = await see(p, 0), on = await p.evaluate(() => [CONFIG.lowram, document.documentElement.classList.contains('lowram')]);
  check('R-1130 a weak TV: the dot does not slide', on[1] && a.n === 3 && a.move === '0s', JSON.stringify([on, a.move])); await c.close();
}
{   // an app of 4.3 or an earlier 4.4 opens this page: as it was
  const OLD = COUCH.replace('&ng=1', '');
  const { p, c, go } = await open(OLD + 'livenow,adhkar,matches', { size: STRIP }), a = await see(p, 0); await go(17); const b = await see(p, 0);
  check('R-1130 an older app: no dots, and its live card stays on the first game', a.n === 0 && a.t === b.t && !(await p.evaluate(() => document.querySelector('.dots,.dotted'))), JSON.stringify([a.t, b.t])); await c.close();
  const { p: q, c: d } = await open('&widget=1&row=1&slots=2&home_panel=nextprayer,adhkar,fasting', { size: [864, 108] }), m = await q.evaluate(() => [[...document.querySelectorAll('.turnmark')].map(e => e.textContent).join(), document.querySelectorAll('li.adf .d i').length]);
  check('…its «١/٢» and its adhkar\'s dots are the ones it had', m[0] === '١/٢,٢/٢' && m[1] > 1 && m[1] <= 12, JSON.stringify(m)); await d.close();
}
await browser.close();
console.log(failed ? failed + ' failed' : 'all passed');
process.exit(failed ? 1 : 0);
