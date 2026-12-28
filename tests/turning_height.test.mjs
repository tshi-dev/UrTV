// R-1161, R-1164, R-1167, seen on the TV with build 745, on the home's own page (#widget=1&frost=1):
//   the weather card names the city that was chosen, whichever it is;
//   a card that turns through several things keeps one height for the whole set, so its dots and its lower edge stand still;
//   a price that did not change has no arrow, no green and no red.
// PAGE=<a folder with tv.html> runs it on another build of the page.   node tests/turning_height.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), PAGE = process.env.PAGE || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const day = (t, k) => new Date(t + k * 864e5).toISOString().slice(0, 10);

async function open(hash, { at, size = [461, 300], stocks = null, file = 'tv.html', games = null } = {}) {
  const NOW = Date.parse(at), errors = [];
  const c = await browser.newContext({ viewport: { width: size[0], height: size[1] }, deviceScaleFactor: 2, timezoneId: 'Asia/Riyadh' });
  await c.route(/^https?:/, r => {
    const u = r.request().url(), headers = { 'Access-Control-Allow-Origin': '*' }, js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (js) return r.fulfill({ path: path.join(PAGE, js[1]), headers });
    if (/open-meteo/.test(u)) return r.fulfill({ headers, json: { current: { temperature_2m: 14, weather_code: 0, is_day: 1, relative_humidity_2m: 40, wind_speed_10m: 5 },
      daily: { time: [0, 1, 2, 3, 4, 5].map(k => day(NOW, k)), weather_code: Array(6).fill(0), temperature_2m_max: Array(6).fill(21), temperature_2m_min: Array(6).fill(9) },
      hourly: { time: Array.from({ length: 48 }, (_, i) => day(NOW, Math.floor(i / 24)) + 'T' + String(i % 24).padStart(2, '0') + ':00'), weather_code: Array(48).fill(0), temperature_2m: Array(48).fill(12) } } });
    if (games && /saudi-arabian-pro-league\.json/.test(u)) return r.fulfill({ headers, json: { id: '4668', league: 'Saudi-Arabian Pro League', updated: new Date(NOW - 6e4).toISOString(), events: games(NOW) } });
    return r.fulfill({ status: 404, body: '', headers });
  });
  const p = await c.newPage();
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.install({ time: NOW });
  if (stocks) await p.addInitScript(() => { window.SAID = 1; });
  await p.goto('file://' + path.join(PAGE, file) + '#lat=26.3&lon=43.9&tz=Asia/Riyadh&widget=1&frost=1&ng=1&u=0.5&tap=1&live=1&' + hash);
  await p.waitForSelector('.week li', { timeout: 8000 });
  await p.evaluate(() => document.fonts.ready);
  await p.clock.runFor(1500);
  await p.waitForTimeout(400);
  if (stocks) await p.evaluate(s => { for (const k in s) STOCKS[k] = Object.assign({ at: Date.now(), c: [] }, s[k]); renderPanel(false); }, stocks);
  return { p, c, errors };
}
// the card's box, its dots' and its head's place, and the words, after each turn
const turns = (p, how, n) => p.evaluate(([how, n]) => { const out = [], c = CARDS[0]; for (let i = 0; i < n; i++) {
  c.ul.classList.remove('flip');   // the soft turn: where it ends
  const b = c.el.getBoundingClientRect(), d = c.el.querySelector('.dots'), q = c.ul.querySelector('.quote'), f = c.ul.querySelector('.adf');
  const words = Math.max(...[...c.ul.querySelectorAll('li')].map(e => e.getBoundingClientRect().bottom));
  out.push({ h: b.height, dots: d && d.getBoundingClientRect().top, hd: c.hd.getBoundingClientRect().top, foot: f && f.getBoundingClientRect().bottom, in: b.bottom <= innerHeight + .5, clear: !d || words <= d.getBoundingClientRect().top + 1, t: (q || c.ul).textContent.slice(0, 12), cut: cardCut(c) });
  if (how === 'adhkar') adhkarNext(c); else { c.page++; renderCard(c, true); fitCards(); }
} return { out, n: c.dn && c.dn[0] }; }, [how, n]);
const one = l => new Set(l.map(v => v === null ? v : Math.round(v * 2))).size === 1;

for (const file of ['tv.html', 'tv-en.html']) for (const [when, at] of [['morning', '2026-12-31T05:30:00Z'], ['evening', '2026-12-31T13:00:00Z']]) for (const size of [[461, 300], [461, 214]]) {
  const { p, c, errors } = await open('city=x&home_panel=adhkar', { at, file, size }), n = await p.evaluate(() => CARDS[0].ad.n), r = await turns(p, 'adhkar', n + 1), o = r.out;
  check(`R-1164 ${file} the ${when}'s adhkar in ${size}: one height for all ${n}, the dots, the head and the source stand still`, n > 5 && o.length === n + 1 && one(o.map(x => x.h)) && one(o.map(x => x.dots)) && one(o.map(x => x.hd)) && one(o.map(x => x.foot)), JSON.stringify(o.map(x => [x.h, x.dots, x.foot])));
  check(`…each text whole, inside the home's box, clear of the dots; the one that was on is still on first`, o.every(x => x.in && x.clear && !x.cut) && (size[1] < 300 || o[0].t === o[n].t) && !errors.length, JSON.stringify([errors, o]));
  await c.close();
}
{   // a list by pages: the last page is not full
  const N = ['Al-Hilal', 'Al-Nassr', 'Al-Ittihad', 'Al-Ahli'], ID = ['136013', '136022', '136018', '137721'];
  const games = now => Array.from({ length: 11 }, (_, i) => { const t = new Date(now + (20 + 24 * (i % 6) + i / 10) * 36e5).toISOString(), a = i % 3; return { idEvent: 'c' + i, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', strSeason: '2026-2027', strSport: 'Soccer', intRound: '17',
    idHomeTeam: ID[a], idAwayTeam: ID[3], strHomeTeam: N[a], strAwayTeam: N[3], strStatus: 'NS', intHomeScore: null, intAwayScore: null, strTimestamp: t.slice(0, 19), dateEvent: t.slice(0, 10), strTime: t.slice(11, 19) }; });
  const { p, c } = await open('city=x&home_panel=matches&teams=136013,136022,136018&leagues=Saudi-Arabian Pro League', { at: '2026-12-31T05:30:00Z', games });
  await p.waitForFunction(() => CARDS[0].dn && CARDS[0].dn[0] > 1, null, { timeout: 8000 }).catch(() => {});
  const r = await turns(p, 'page', 6);
  check('R-1164 the matches by pages: one height, also for the last page', r.n > 1 && one(r.out.map(x => x.h)) && one(r.out.map(x => x.dots)) && new Set(r.out.map(x => x.t)).size > 1, JSON.stringify(r));
  await p.evaluate(() => { matchRows = () => ['<li class="mg"><span>واحدة</span></li>']; renderPanel(false); });
  const lone = await p.evaluate(() => [CARDS[0].el.offsetHeight, CARDS[0].el.classList.contains('even'), CARDS[0].dn]);
  check('…a card that no longer turns hugs its words again', !lone[1] && lone[0] < r.out[0].h, JSON.stringify([lone, r.out[0].h]));
  await c.close();
}
{   // two cards: the adhkar and a short one: neither is cut, both keep their places
  const { p, c } = await open('city=x&home_panel=adhkar,nextprayer', { at: '2026-12-31T05:30:00Z', size: [461, 300] }), n = await p.evaluate(() => CARDS[0].ad.n), r = await turns(p, 'adhkar', n);
  check('R-1164 with a second card: one height, all inside', one(r.out.map(x => x.h)) && r.out.every(x => x.in && !x.cut) && await p.evaluate(() => document.querySelector('.mid').getBoundingClientRect().height <= innerHeight + 1), JSON.stringify(r.out.map(x => [x.h, x.in, x.cut])));
  await c.close();
}
for (const [city, hash] of [['الرس', ''], ['عنيزة', '&row=1&couch=1&u=1&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,.84)']]) {
  const { p, c } = await open('city=' + encodeURIComponent(city) + '&home_panel=hourly,nextprayer' + hash, { at: '2026-12-31T05:30:00Z', size: hash ? [1548, 128] : [461, 300] });
  await p.waitForFunction(() => /1[24]|١[٢٤]/.test(document.querySelector('.week').textContent), null, { timeout: 8000 }).catch(() => {});
  const w = JSON.parse(await p.evaluate(() => cardWords()));
  check(`R-1161 the weather card's own words, which «بطاقاتك» shows, name the chosen city (${city})`, JSON.stringify(w.hourly || w).includes(city) && !JSON.stringify(w.hourly || w).includes('الرياض'), JSON.stringify(w));
  await c.close();
}
{   // 0.00 %
  const S = { 2222: { p: 27.4, v: 27.4, c: [27.3, 27.5, 27.4] }, 1120: { p: 95.8, v: 95.803, c: [95.9, 95.7, 95.8] }, 7010: { p: 41, v: 40, c: [40, 40.5, 41] }, 2010: { p: 60, v: 61, c: [61, 60.4, 60] } };
  for (const file of ['tv.html', 'tv-en.html']) {
    const { p, c } = await open('city=x&home_panel=stocks&stocks=2222,1120,7010,2010', { at: '2026-12-31T09:30:00Z', stocks: S, file });
    const r = await p.evaluate(() => [...document.querySelectorAll('li.stk')].map(li => { const e = li.querySelector('.chg'); return [li.dataset.k, e.textContent.replace(/[\u200e\u200f\u2066-\u2069]/g, ''), getComputedStyle(e).color, getComputedStyle(document.querySelector('.hd span')).color]; }));
    const by = Object.fromEntries(r.map(x => [x[0], x]));
    check(`R-1167 ${file}: no change, also less than half of 0.01: no arrow, the quiet ink`, r.length === 4 && ['2222', '1120'].every(k => !/[▲▼]/.test(by[k][1]) && /(0\.00|٠[.٫]٠٠)/.test(by[k][1]) && by[k][2] === by[k][3]), JSON.stringify(r));
    check(`…${file}: up and down as before`, /▲/.test(by['7010'][1]) && /▼/.test(by['2010'][1]) && new Set([by['2222'][2], by['7010'][2], by['2010'][2]]).size === 3, JSON.stringify(r));
    await c.close();
  }
  const { p, c } = await open('city=x&home_panel=stocks&stocks=2222&row=1&couch=1&u=1', { at: '2026-12-31T09:30:00Z', stocks: S, size: [1548, 128] });
  const f = await p.evaluate(() => { const w = JSON.parse(cardWords()); return [JSON.stringify(w), !!document.querySelector('.cfg.ln.fl'), document.querySelector('.cfg.ln.dw,.cfg.ln.up') === null]; });
  check('R-1167 «كنبة» and the small pictures: its line is neither green nor red', /"u":2/.test(f[0]) && f[1] && f[2] && !/[▲▼]/.test(f[0]), JSON.stringify(f));
  await c.close();
}
await browser.close();
console.log(failed ? failed + ' failed' : 'all passed');
process.exit(failed ? 1 : 0);
