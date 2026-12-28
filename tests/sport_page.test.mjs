// «الملعب»: the football home as the owner's picture of 26 Dec (#football=1&sport=1), in a real browser on fixed games. R-1090 to R-1095.
// 1 the team's game: before (what is left, day and hour, league and round), live (score and minute), just after (the result); beside it what is live and the table with the own row lit.
// 2 the quiet states: no team, no game near, no table, no crests, no network; two clubs that play each other are one game, never twice.
// 3 what the launcher is told (fsRects, fsOpen, fsFocus), and that nothing moves with the focus; 720p, large letters, English, the light look: nothing cut.
// 4 a home of 4.3 opens this page too (HomePage) and asks for football=1 alone: it gets the widgets it knows, as they were.
//   node tests/sport_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const H = '136013', NS = '136022', IT = '136018', AH = '137721', TA = '136012', FA = '136014', NOW = Date.parse('2026-12-31T14:46:00Z'), HR = 3600000;   // 17:46 in Riyadh
const NAMES = { [H]: 'Al-Hilal', [NS]: 'Al-Nassr', [IT]: 'Al-Ittihad', [AH]: 'Al-Ahli', [TA]: 'Al-Taawoun', [FA]: 'Al-Fayha' };
const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==', 'base64');
const g = (id, h, a, at, x = {}) => { const t = new Date(NOW + at * HR).toISOString(); return Object.assign({ idEvent: id, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', strSeason: '2026-2027', strSport: 'Soccer', intRound: '17', idHomeTeam: h, idAwayTeam: a,
  strHomeTeam: NAMES[h], strAwayTeam: NAMES[a], strStatus: 'NS', intHomeScore: null, intAwayScore: null, strTimestamp: t.slice(0, 19), dateEvent: t.slice(0, 10), strTime: t.slice(11, 19), strHomeTeamBadge: 'https://r2.thesportsdb.com/images/media/team/badge/' + h + '.png', strAwayTeamBadge: 'https://r2.thesportsdb.com/images/media/team/badge/' + a + '.png' }, x); };
const LIVE = (h, a, m) => ({ strStatus: '2H', intHomeScore: String(h), intAwayScore: String(a), strProgress: String(m) }), FT = (h, a) => ({ strStatus: 'FT', intHomeScore: String(h), intAwayScore: String(a) });
const row = (id, pts) => ({ id, n: NAMES[id], ar: '', p: 16, w: 1, d: 1, l: 1, gf: 1, ga: 1, pts }), TABLE = { v: 1, id: '4668', table: [row(H, 43), row(NS, 40), row(AH, 34), row(TA, 30), row(FA, 29), row(IT, 20)] };
const NEXT = 14 / 60 + 2;   // 20:00, 2:14 away

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(events, { teams = IT, hash = '&sport=1', en = false, size = [1920, 1080], table = TABLE, offline = false, crests = true, wait = true, js = true, flow = false, slow = 0, soft = false, gone = null, leagues = 'Saudi-Arabian Pro League', set = null, index = null } = {}) {
  const c = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' }), errors = [], asked = [], sent = [];
  await c.route(/^https?:/, async r => {
    const u = decodeURI(r.request().url()), h = { 'Access-Control-Allow-Origin': '*' }, file = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (file) { sent.push(file[1]); return js === true ? r.fulfill({ path: path.join(ROOT, 'dist', file[1]), headers: h }) : js ? r.fulfill({ body: js, headers: h }) : r.abort(); }
    asked.push(u);
    if (offline || gone && gone.on && /sports\/\d+\.json/.test(u)) return r.abort();
    if (/saudi-arabian-pro-league\.json/.test(u)) return r.fulfill({ json: { id: '4668', league: 'Saudi-Arabian Pro League', updated: new Date(NOW - 60000).toISOString(), events }, headers: h });
    if (/english-premier-league\.json/.test(u)) return r.fulfill({ json: { id: '4328', league: 'English Premier League', updated: new Date(NOW - 60000).toISOString(), events: [{ ...events[0], idEvent: '9', idLeague: '4328', strLeague: 'English Premier League', idHomeTeam: '133604', idAwayTeam: '133610', strHomeTeam: 'Arsenal', strAwayTeam: 'Chelsea' }] }, headers: h });
    if (/sports\/4668\.json/.test(u) && table) return r.fulfill({ json: table, headers: h });
    if (index && /data-archive\/index\.json/.test(u)) return r.fulfill({ json: index, headers: h });
    if (slow && /sports\/4328\.json/.test(u)) await new Promise(f => setTimeout(f, slow));
    if (/sports\/4328\.json/.test(u)) return r.fulfill({ json: { v: 1, id: '4328', table: ['Arsenal', 'Chelsea', 'Everton'].map((n, i) => ({ ...row(H, 30 - i), id: String(133600 + i), n })) }, headers: h });
    if (soft && /\/small$/.test(u)) return r.abort();
    if (/\/badge\//.test(u) && crests) return r.fulfill({ body: PNG, contentType: 'image/png', headers: h });
    if (/thesportsdb\.com\/api/.test(u)) return r.fulfill({ json: { events: null, results: null }, headers: h });
    return r.fulfill({ status: 404, body: '', headers: h });
  });
  const p = await c.newPage();
  p.on('pageerror', e => errors.push(e.message));
  if (flow) await p.clock.install({ time: NOW }); else await p.clock.setFixedTime(NOW);
  if (set) await p.addInitScript(s => localStorage.setItem('fsSet', s), JSON.stringify(set));
  if (crests) await p.addInitScript(cr => localStorage.setItem('crests', cr), JSON.stringify(Object.fromEntries(Object.keys(NAMES).map(id => [id, { u: 'https://r2.thesportsdb.com/images/media/team/badge/' + id + '.png', d: 'data:image/png;base64,' + PNG.toString('base64') }]))));
  await p.goto('file://' + path.join(ROOT, en ? 'dist/tv-en.html' : 'dist/tv.html') + `#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=${teams}&widget=1&football=1${hash}&leagues=${leagues}`);
  if (js === true) await p.waitForFunction(() => typeof SPORTS !== 'undefined' && SPORTS, null, { timeout: 15000 }).catch(() => errors.push('sports.js not read'));
  if (wait) await p.waitForFunction(() => MATCHES_LOADED, null, { timeout: 15000 }).catch(() => errors.push('no games read'));
  await p.waitForTimeout(700);
  return { p, c, errors, asked, sent };
}
const look = p => p.evaluate(() => {
  const T = id => { const b = document.getElementById(id); return !b || b.hidden ? null : b.innerText.replace(/[\u200e\u200f\u2066-\u2069]/g, '').replace(/\s+/g, ' ').trim(); };
  const bad = [];
  document.querySelectorAll('#fs section *').forEach(x => { const r = x.getBoundingClientRect(), q = x.closest('section').getBoundingClientRect(); if (!r.width || x.closest('[hidden]')) return;
    if (!x.children.length && x.textContent.trim() && x.clientWidth && x.scrollWidth > x.clientWidth + 1 || r.left < q.left - 2 || r.right > q.right + 2 || r.top < q.top - 2 || r.bottom > q.bottom + 2) bad.push(x.className + ' ' + x.textContent.trim().slice(0, 30)); });
  return { mt: T('fs-mt'), lv: T('fs-lv'), tb: T('fs-tb'), me: [...document.querySelectorAll('#fs .fsw.me')].map(x => x.innerText.replace(/\s+/g, ' ').trim()), rects: Object.fromEntries(fsRects().split(';').map(x => [x.slice(0, 2), x.slice(3).split(',').slice(0, 4).map(Number)])), say: Object.fromEntries(fsRects().split(';').map(x => [x.slice(0, 2), decodeURIComponent(x.split(',')[4])])), open: Object.fromEntries(['mt', 'lv', 'tb', 'pk'].map(k => [k, fsOpen(k)])), bad };
});
const GAMES = [g('1', IT, TA, NEXT), g('2', NS, AH, -1.2, LIVE(1, 2, 67)), g('3', H, FA, 26)];
{   // before
  const { p, c, errors, asked } = await open(GAMES), v = await look(p);
  check('R-1090 before: the team\'s game, tonight and its hour, what is left, both names, the league and the round', /مباراة فريقك، الليلة ٨:٠٠ م/.test(v.mt) && /تبدأ بعد ٢:١٤ ساعات ودقائق/.test(v.mt) && /الاتحاد/.test(v.mt) && /التعاون/.test(v.mt) && /الجولة ١٧/.test(v.mt), JSON.stringify(v));
  check('…beside it the live game with its minute, and the table with the team\'s own row lit though it stands low', /مباشر الحين/.test(v.lv) && /الدقيقة ٦٧/.test(v.lv) && /النصر ١ ?- ?٢ الأهلي/.test(v.lv) && v.me.length === 1 && /^٦ الاتحاد ٢٠$/.test(v.me[0]) && /١ الهلال ٤٣/.test(v.tb), JSON.stringify(v));
  check('…the table goes 1, 2, 3 and then the own club, no other gap', (r => r.length >= 3 && r.slice(0, -1).every((x, i) => x === i + 1) && r.at(-1) === 6)(await p.evaluate(() => [...document.querySelectorAll('#fs-tb .fsw > i:first-child')].map(x => [...x.textContent.trim()].reduce((a, c) => a * 10 + '٠١٢٣٤٥٦٧٨٩'.indexOf(c), 0)))), v.tb);
  check('…two crests large, taken once from the same address', await p.evaluate(() => { const i = [...document.querySelectorAll('#fs .fst img')]; return i.length === 2 && i.every(x => Math.abs(x.getBoundingClientRect().width - 200) < 1); }), JSON.stringify(v));
  check('…OK: the game, the live game, the league', v.open.mt === 'event:1' && v.open.lv === 'event:2' && v.open.tb === 'league:4668' && !v.rects.pk, JSON.stringify(v.open));
  check('…the screen reader hears each card', /الاتحاد × التعاون/.test(v.say.mt) && /النصر ١ - ٢ الأهلي/.test(v.say.lv) && /الاتحاد، المركز ٦، ٢٠ نقطة/.test(v.say.tb), JSON.stringify(v.say));
  const f = await p.evaluate(() => { const a = fsRects(), b = fsFocus('tb'), on = document.querySelectorAll('#fs .f').length, s = getComputedStyle(document.getElementById('fs-tb')); const o = [a === b, on, s.outlineStyle, s.borderTopWidth, s.textDecorationLine]; fsFocus(''); return o.concat(document.querySelectorAll('#fs .f').length); });
  check('…the focus is the card\'s own ground and size: no line, and no place moves with it', f[0] && f[1] === 1 && f[2] === 'none' && f[3] === '0px' && f[4] === 'none' && f[5] === 0, JSON.stringify(f));
  const ink = await p.evaluate(async () => { const m = document.getElementById('fs-mt'), num = s => s.match(/[\d.]+/g).slice(0, 3).map(Number), sum = s => num(s).reduce((a, b) => a + b, 0) / 3, out = []; for (const l of [false, true]) { fbLight(l); fsFocus('mt'); await new Promise(r => setTimeout(r, 300)); out.push(sum(getComputedStyle(m).backgroundColor), sum(getComputedStyle(m.querySelector('.fst .nm')).color), sum(getComputedStyle(m.querySelector('.fsk')).color)); fsFocus(''); } fbLight(false); return out; });
  check('…a solid soft white block with dark letters, the other way round in the light look', ink[0] > 225 && ink[1] < 40 && ink[2] < 60 && ink[3] < 40 && ink[4] > 225 && ink[5] > 225, JSON.stringify(ink));
  check('…nothing asked for but the games\' file, the table\'s and pictures of clubs (no weather, no prayer times)', !asked.some(u => /open-meteo|aladhan/.test(u)) && asked.filter(u => /sports\/4668/.test(u)).length === 1, asked.join('\n'));
  check('…whole, no error', !v.bad.length && !errors.length, JSON.stringify([v.bad, errors])); await c.close();
}
for (const en of [false, true]) for (const size of [[1920, 1080], [1280, 720]]) for (const letters of ['', '&letters=1.30']) {   // what is left, from a day to a minute: its words, and nothing beside it moves when they change
  const { p, c, errors } = await open(GAMES, { en, size, hash: '&sport=1' + letters }), out = [];
  for (const left of [1433, 754, 599, 134, 60, 59, 45, 9, 2, 1]) {
    await p.clock.setFixedTime(NOW + (134 - left) * 60000);
    out.push(await p.evaluate(() => { fsRender(); const x = document.querySelector('#fs-mt .fsx'), R = e => { const b = e.getBoundingClientRect(); return [b.left, b.top, b.width, b.height].map(n => Math.round(n * 2) / 2).join(); };
      return { t: x.innerText.replace(/[\u200e\u200f\u2066-\u2069]/g, '').replace(/\s+/g, ' ').trim(), at: ['#fs-mt', '#fs-mt .fst img', '#fs-mt .fst .nm', '#fs-mt .fso'].flatMap(q => [...document.querySelectorAll(q)]).map(R).join(' ') + ' ' + R(x.querySelector('b')).split(',').filter((_, i) => i % 2).join(), gap: (t => Math.max(...t) - Math.min(...t))([...document.querySelectorAll('#fs-mt .fst img')].map(e => e.getBoundingClientRect().top)) }; }));
  }
  const said = out.map(o => o.t), want = en ? ['2:14 hours and minutes', '1:00 hours and minutes', '59 minutes', '45 minutes', '9 minutes', '2 minutes', '1 min'] : ['٢:١٤ ساعات ودقائق', '١:٠٠ ساعات ودقائق', '٥٩ دقايق', '٤٥ دقايق', '٩ دقايق', '٢ دقايق', '١ دقيقة'];
  const name = `R-1090 what is left (${en ? 'English' : 'Arabic'}, ${size[1]}p${letters ? ', letters 1.3' : ''})`;
  check(name + ': hours and minutes, then the minutes alone', want.every((w, i) => said[i + 3].endsWith(w)), JSON.stringify(said));
  check(name + ': the crests, the names and the card stand still while it counts down, the two crests level', new Set(out.map(o => o.at)).size === 1 && out.every(o => o.gap < .5)   /* the real gap: each top rounded by itself calls 209.49 and 209.51 two heights */ && !errors.length, JSON.stringify([out.map(o => o.t + ' | ' + o.at), errors]));
  await c.close();
}
{   // live, and it is not said again beside it
  const { p, c, errors } = await open([g('1', IT, TA, -1.1, LIVE(1, 0, 52)), g('2', NS, AH, 3)]), v = await look(p);
  check('R-1091 live: the score and the minute large, and the same game nowhere else', /مباراة فريقك الحين/.test(v.mt) && /١ ?- ?٠/.test(v.mt) && /الدقيقة ٥٢/.test(v.mt) && !/التعاون/.test(v.lv || '') && await p.evaluate(() => parseFloat(getComputedStyle(document.querySelector('.fsx .fsg')).fontSize) >= 44 && parseFloat(getComputedStyle(document.querySelector('.fsx b')).fontSize) >= 110), JSON.stringify(v));
  check('…no error', !v.bad.length && !errors.length, JSON.stringify([v.bad, errors])); await c.close();
}
{   // just after; its next one is days away
  const { p, c } = await open([g('1', IT, TA, -3, FT(2, 1)), g('4', H, IT, 80)]), v = await look(p);
  check('R-1091 just after: the result stays', /النتيجة ٢ ?- ?١ انتهت/.test(v.mt), JSON.stringify(v)); await c.close();
  const n = await open([g('1', IT, TA, -3, FT(2, 1)), g('4', H, IT, 80)], { hash: '&sport=1&fbhide=1' }), w = await look(n.p);
  check('…«أخف النتائج»: the next game instead, no score', !/٢ ?- ?١/.test(w.mt) && /تبدأ بعد/.test(w.mt), JSON.stringify(w)); await n.c.close();
}
{   // two clubs followed that play each other now: one game, once
  const { p, c } = await open([g('1', H, NS, -1.1, LIVE(2, 2, 80)), g('2', NS, AH, 100)], { teams: H + ',' + NS }), v = await look(p);
  check('R-1092 a derby of two followed clubs is there once', /الهلال/.test(v.mt) && /النصر/.test(v.mt) && !(/الهلال/.test(v.lv || '')), JSON.stringify(v)); await c.close();
}
{   // no team
  const { p, c } = await open([g('1', IT, TA, 1), g('2', NS, H, 2), g('3', AH, FA, 3)], { teams: '' }), v = await look(p);
  check('R-1093 no team: the day\'s biggest game (the best placed two), and a plain way to choose one', /أكبر مباراة اليوم/.test(v.mt) && /النصر/.test(v.mt) && /الهلال/.test(v.mt) && /اختر فريقك/.test(v.mt) && v.open.pk === 'pick' && !!v.rects.pk && !v.me.length && /باقي مباريات اليوم/.test(v.lv), JSON.stringify(v)); await c.close();
}
{   // nothing near, and the league has no table: no empty box is left
  const { p, c, errors } = await open([], { table: null }), v = await look(p);
  check('R-1093 no game near and no table: said plainly, the whole width', /ما فيه مباراة قريبة لفريقك/.test(v.mt) && v.lv === null && v.tb === null && Math.abs(v.rects.mt[2] - 1676) < 2 && !errors.length, JSON.stringify([v, errors])); await c.close();
  const n = await open([g('1', IT, TA, NEXT), g('3', H, FA, 26)], { table: null }), w = await look(n.p);
  check('…a league with no table: the coming games in its place', /المباريات الجاية/.test(w.tb) && /الهلال/.test(w.tb) && !/الاتحاد/.test(w.tb), JSON.stringify(w)); await n.c.close();
  const o = await open([], { offline: true, wait: false }), x = await look(o.p);
  check('…no network at the first start: a word, never an empty page', x.mt && x.mt.length > 5 && !o.errors.length, JSON.stringify([x, o.errors])); await o.c.close();
  const k = await open([g('1', IT, TA, NEXT, { strHomeTeamBadge: '', strAwayTeamBadge: '' })], { crests: false }), y = await look(k.p);
  check('…no crests: the names alone, larger', await k.p.evaluate(() => !document.querySelector('#fs-mt img') && parseFloat(getComputedStyle(document.querySelector('.fst .nm')).fontSize) > 55), JSON.stringify(y)); await k.c.close();
}
for (const [n, o] of [['720p', { size: [1280, 720] }], ['letters 1.3', { hash: '&sport=1&letters=1.3' }], ['English, letters 1.3', { en: true, hash: '&sport=1&letters=1.3' }], ['English 720p, letters 1.3', { en: true, size: [1280, 720], hash: '&sport=1&letters=1.3' }]]) {
  const { p, c, errors } = await open(GAMES, o), v = await look(p), k = 1920 / (o.size || [1920])[0];
  check('R-1094 ' + n + ': everything whole and inside its card, over the tray', !v.bad.length && !errors.length && Object.values(v.rects).every(r => (r[1] + r[3]) * k <= 717 && r[0] * k >= 121 && (r[0] + r[2]) * k <= 1799), JSON.stringify([v.bad, v.rects, errors]));
  await p.evaluate(() => fbLight(true)); const l = await p.evaluate(() => { const rgb = s => s.match(/[\d.]+/g).slice(0, 3).map(Number), b = document.getElementById('fs-mt'); return [Math.min(...rgb(getComputedStyle(b).backgroundColor)), Math.max(...rgb(getComputedStyle(b).color))]; });
  check('…the light look: dark letters on a light ground', l[0] > 200 && l[1] < 90, JSON.stringify(l)); await c.close();
}
{   // R-1110 the owner: «the green background is just disturbing»: the cards' ground is the launcher's glass (#glass=1), nothing on this home is green, and the page alone has a neutral block
  const paint = p => p.evaluate(() => {
    const rgb = s => (s.match(/[\d.]+/g) || []).map(Number), green = [], G = ['mt', 'lv', 'tb'].map(k => document.getElementById('fs-' + k));
    [document.getElementById('fs'), ...document.querySelectorAll('#fs *')].forEach(x => { if (x.closest('[hidden]') || x.tagName === 'IMG') return; const s = getComputedStyle(x);
      for (const c of [s.color, s.backgroundColor, ...(s.backgroundImage.match(/rgba?\([^)]*\)/g) || [])]) { const [r, g, b, a = 1] = rgb(c); if (a && g > r + 5 && g > b + 5) green.push((x.id || x.className) + ' ' + c); } });
    return { green: [...new Set(green)], ground: G.map(x => rgb(getComputedStyle(x).backgroundColor)[3] ?? 1), shade: getComputedStyle(document.getElementById('fs-sh')).display, shown: +getComputedStyle(document.getElementById('fs')).opacity, live: ['rgb(255, 255, 255)', getComputedStyle(document.getElementById('fs')).color].includes(getComputedStyle(document.querySelector('#fs-lv .fsg')).color), line: G.map(x => getComputedStyle(x).borderTopWidth + getComputedStyle(x).outlineStyle).join() };
  });
  const said = [], { p, c, errors } = await open(GAMES, { hash: '&sport=1&glass=1' }); p.on('console', m => said.push(m.text()));
  const w = await paint(p); await p.evaluate(() => fsBox(176, 716, '', '')); await p.waitForTimeout(450); const v = await paint(p);
  check('R-1110 the cards on glass: the page paints no ground and no shade, and its words come with the launcher\'s first word, never before the glass', w.shown === 0 && v.shown === 1 && v.ground.join() === '0,0,0' && v.shade === 'none', JSON.stringify([w, v]));
  check('…nothing on it is green, no line and no outline, and the live minute is in the normal ink', !v.green.length && v.live && /^(0pxnone,?){3}$/.test(v.line), JSON.stringify(v));
  await p.evaluate(() => fsFocus('tb')); await p.waitForTimeout(300); const f = await paint(p);
  check('…the focus stays the solid soft white block', f.ground.join() === '0,0,1' && !f.green.length && await p.evaluate(() => getComputedStyle(document.getElementById('fs-tb')).backgroundColor) === 'rgb(243, 239, 230)', JSON.stringify(f));
  const n = said.length; await p.evaluate(() => fsBox(176, 716, 'lv', '')); await p.waitForTimeout(300); const one = said.slice(n).filter(x => x === 'UrTVRects sport').length; await p.evaluate(() => { fbRender(); fsFocus('mt'); fbRender(); });
  check('…a card that goes is said once, so its glass follows at once; a minute and the focus say nothing', one === 1 && said.slice(n).filter(x => x === 'UrTVRects sport').length === 1 && !errors.length, JSON.stringify([said, errors]));
  await p.evaluate(() => { fbLight(1); fsBox(176, 716, '', ''); }); await p.waitForTimeout(300); const l = await paint(p);
  check('…the light look: no green either', !l.green.length, JSON.stringify(l.green)); await c.close();
  const o = await open(GAMES), q = await paint(o.p); await o.p.evaluate(() => { fbLight(1); }); const ql = await paint(o.p); await o.c.close();
  check('…the page alone (no glass said): neutral, nearly solid blocks, its words there from the start', q.shown === 1 && q.ground.every(x => x >= .9) && ql.ground.every(x => x >= .9) && !q.green.length && !ql.green.length, JSON.stringify([q, ql]));
}
{   // R-1112 the owner on the picture: the big card and the table must end on one line. Every state, both languages, letters 1.0 and 1.3, the px of a 1080p TV (its page is 960 wide, density 2) and of a 720p one
  const live2 = [g('1', IT, TA, NEXT), g('2', NS, AH, -1.2, LIVE(1, 2, 67)), g('3', H, FA, -.5, LIVE(0, 0, 20))], bad = [], seen = new Set();
  const STATES = [['live', { ev: GAMES }], ['two live', { ev: live2 }], ['three live', { ev: live2.concat(g('4', AH, NS, -.4, LIVE(2, 0, 18))) }], ['no live', { ev: [GAMES[0], GAMES[2]] }], ['no table', { ev: GAMES, table: null }], ['two teams', { ev: GAMES, teams: IT + ',' + NS }], ['no team', { ev: GAMES, teams: '' }], ['its own live', { ev: [g('1', IT, TA, -1, LIVE(0, 1, 44)), GAMES[1]] }]];
  for (const en of [false, true]) for (const [size, d] of [[[960, 540], 2], [[1280, 720], 1]]) for (const letters of ['', '&letters=1.3']) for (const [n, o] of STATES) {
    if (en !== !!letters && n !== 'live') continue;   // every state in Arabic at 1.0 and in English at 1.3; the fullest one in the other two as well
    const { p, c } = await open(o.ev, { teams: IT, ...o, en, size, hash: '&sport=1&glass=1' + letters });
    for (const [hide, h] of n === 'live' ? [['', 716], ['lv', 716], ['tb', 716], ['', 689.5]] : [['', 716]]) {
      const r = await p.evaluate(([h, hide]) => { fsBox(176, h, hide, ''); const at = k => { const b = document.getElementById('fs-' + k); return b.hidden ? null : b.getBoundingClientRect(); }, m = at('mt'), l = at('lv'), t = at('tb'); return { said: fsRects().split(';').filter(x => !/^pk/.test(x)).map(x => [x.slice(0, 2), ...x.slice(3).split(',').slice(0, 4).map(Number)]), css: [m, l, t].map(x => x && [x.left, x.top, x.right, x.bottom]), w: innerWidth }; }, [h, hide]);
      const e = Object.fromEntries(r.said.map(([k, l, t, w, h]) => [k, [l * d, t * d, (l + w) * d, (t + h) * d].map(Math.round)])), high = size[1] * d, px = v => Math.round(v * high / 1080), side = [e.lv, e.tb].filter(Boolean), W = size[0] * d, all = [e.mt, ...side];   // as SportChoice.edges rounds them
      const what = [en ? 'en' : 'ar', high, letters, n, hide, h].join(' ');
      seen.add([!!e.lv, !!e.tb].join());
      if (side.length && (side[0][1] !== e.mt[1] || side[side.length - 1][3] !== e.mt[3])) bad.push(what + ' lines ' + JSON.stringify(e));
      if (side.length === 2 && (side[0][0] !== side[1][0] || side[0][2] !== side[1][2] || Math.abs(side[1][1] - side[0][3] - px(24)) > 1)) bad.push(what + ' column ' + JSON.stringify(e));
      if (Math.abs(Math.min(...all.map(x => x[0])) - px(122)) > 0 || Math.abs(W - Math.max(...all.map(x => x[2])) - px(122)) > 0) bad.push(what + ' outer edges ' + JSON.stringify(e));
    }
    await c.close();
  }
  check('R-1112 the big card and the side column start and end on exactly the same lines, in every state, and their outer edges are 122 of 1080 from both sides, the apps row\'s and the top line\'s', !bad.length && seen.size === 3, bad.length + ' ' + bad.slice(0, 4).join(' | ') + [...seen]);
}
for (const en of [false, true]) {   // R-1132 «مباشر الحين»: three games under way, one place: they take turns, the followed clubs' first
  const ev = [g('1', IT, TA, -.3, LIVE(0, 1, 14)), g('2', NS, FA, -1.2, LIVE(1, 2, 67)), g('3', H, '139080', -.5, { ...LIVE(0, 0, 20), strAwayTeam: 'Al-Khaleej' }), g('4', AH, '136200', -.4, { ...LIVE(2, 0, 18), strAwayTeam: 'Al-Hazem' })];
  const { p, c, errors, asked } = await open(ev, { flow: true, en, teams: AH + ',' + IT, hash: '&sport=1&glass=1' }), go = async s => { for (let i = 0; i < s; i++) await p.clock.runFor(1000); await p.waitForTimeout(450); };
  const said = []; p.on('console', m => { if (m.text() === 'UrTVRects sport') said.push(1); });
  const see = () => p.evaluate(() => { const l = document.getElementById('fs-lv'), d = l.querySelector('.dots'), r = Object.fromEntries(fsRects().split(';').map(x => [x.slice(0, 2), x.slice(3).split(',')])), box = e => { const b = e.getBoundingClientRect(); return [b.left, b.top, b.width, b.height].map(v => Math.round(v * 10) / 10); }, lit = d && box(d.querySelector('b'));
    return { rows: l.querySelectorAll('.fsr').length, t: l.innerText.replace(/[\u200e\u200f\u2066-\u2069]/g, '').replace(/\s+/g, ' ').trim(), n: d && d.childElementCount - 1, on: d && +d.dataset.on, lit, first: d && [...d.querySelectorAll('i:not(.on)')].map(e => box(e)[0]), box: box(l), low: Math.max(...[...l.querySelectorAll('.fsr .nm,.fsr .cr')].map(e => e.getBoundingClientRect().bottom)), open: fsOpen('lv'), say: decodeURIComponent(r.lv[4]), rects: Object.values(r).map(x => x.slice(0, 4).join()).join(';'), end: +r.tb[1] + +r.tb[3] === +r.mt[1] + +r.mt[3] }; });
  await p.evaluate(() => { fsBox(176, 716); FS.lvId = ''; FS.lvI = 0; fsRender(); fsTurnOn(true); }); await p.waitForTimeout(450);
  const s = [], calls = asked.length; for (let i = 0; i < 4; i++) { s.push(await see()); said.length = 0; await go(8); }
  const [a, b, d] = s, L = en ? 'English' : 'Arabic', own = en ? /Al-\S?Ittihad/ : /الاتحاد/;
  check(`R-1132 ${L}: «مباشر الحين» shows one game with its minute, and three dots under it, inside the card; the first at the reading start`, a.rows === 1 && a.n === 3 && a.on === 0 && a.lit[2] === 26 && a.lit[3] === 9 && a.first.every(x => en ? x > a.lit[0] : x < a.lit[0]) && a.low <= a.lit[1] && a.lit[1] + 9 < a.box[1] + a.box[3] && Math.abs(b.lit[0] + 13 - b.box[0] - b.box[2] / 2) < 1 && (en ? /14'/ : /الدقيقة ١٤/).test(a.t), JSON.stringify(a));
  check(`…${L}: the followed club's first, 8 seconds each, round and round; the dot moves with them`, own.test(a.t) && s.map(x => x.on).join() === '0,1,2,0' && s[3].t === a.t && new Set(s.map(x => x.t)).size === 3, JSON.stringify(s.map(x => [x.on, x.t])));
  check(`…${L}: OK opens the one that is seen and the screen reader hears it (the launcher is told at each turn)`, new Set([a.open, b.open, d.open]).size === 3 && a.open === 'event:1' && s.every(x => x.t.split(' ').filter(w => /^[^\d\W]{4,}$/.test(w) && !/Live|now/.test(w)).every(w => x.say.includes(w))) && said.length > 0, JSON.stringify([s.map(x => [x.open, x.say]), said.length]));
  check(`…${L}: no card moves or changes its height, and the columns end on one line (R-1112)`, new Set(s.map(x => x.rects)).size === 1 && s.every(x => x.end), JSON.stringify(s.map(x => x.rects)));
  await p.evaluate(() => fsFocus('lv')); const f = await see(); await go(20); const f2 = await see(); await p.evaluate(() => fsFocus('')); await go(6); const f3 = await see(); await go(3); const f4 = await see();
  check(`…${L}: it stays while the card has the focus, and has its whole 8 seconds after`, f.open === f2.open && f3.open === f.open && f4.open !== f.open, JSON.stringify([f.open, f2.open, f3.open, f4.open]));
  const e = await p.evaluate(() => { Object.values(LEAGUE_DATA).forEach(l => (l.events || []).forEach(x => { if (x.idEvent !== FS.lvId && x.idEvent !== '4') x.strStatus = 'FT'; })); fsRender(); const l = document.getElementById('fs-lv'); return [l.querySelectorAll('.fsr').length, l.querySelectorAll('.dots').length, FS.lvT]; });
  check(`…${L}: one game left: no dots and no turning`, e[0] === 1 && e[1] === 0 && !e[2] && !errors.length, JSON.stringify([e, errors]));
  check(`…${L}: nothing more is asked for than before`, asked.slice(calls).every(u => /thesportsdb|pro-league|livescore|data-/.test(u)), asked.slice(calls).join(' '));
  await c.close();
  const { p: q, c: k } = await open(ev, { flow: true, en, teams: AH, hash: '&sport=1' }), o = async () => q.evaluate(() => [document.querySelectorAll('#fs-lv .fsr').length, document.querySelectorAll('.dots').length, document.getElementById('fs-lv').innerText]), x = await o(); await q.clock.runFor(9000);
  check(`…${L}: a build that does not say #glass=1 keeps its two games in a list`, x[0] === 2 && x[1] === 0 && JSON.stringify(x) === JSON.stringify(await o()), JSON.stringify(x)); await k.close();
  const { p: w, c: z } = await open(ev, { flow: true, en, teams: AH, hash: '&sport=1&glass=1' }), m = await w.evaluate(() => { fsBox(176, 716, 'tb', ''); return [document.querySelectorAll('#fs-lv .fsr').length, document.querySelectorAll('.dots').length]; });
  check(`…${L}: the table hidden: the three together, a list, with no dots`, m[0] === 3 && m[1] === 0, JSON.stringify(m)); await z.close();
}
for (const many of [1, 2]) {   // R-1141 the focus comes before the first turn, and then a followed club's game begins: it would be the first, but the one under the focus stays
  const ev = [g('4', AH, '136200', -.4, { ...LIVE(2, 0, 18), strAwayTeam: 'Al-Hazem' }), g('1', IT, TA, .5), g('2', NS, FA, -1.2, LIVE(1, 2, 67)), g('3', H, '139080', -.5, { ...LIVE(0, 0, 20), strAwayTeam: 'Al-Khaleej' })].slice(0, many + 2), { p, c, errors } = await open(ev, { flow: true, teams: AH + ',' + IT, hash: '&sport=1&glass=1' });
  const see = () => p.evaluate(() => [fsOpen('lv'), document.querySelector('#fs-lv .fsr').innerText.replace(/\s+/g, ' ').trim(), document.querySelectorAll('#fs-lv .dots i:not(.on)').length + document.querySelectorAll('#fs-lv .dots b').length]);
  await p.evaluate(() => { fsBox(176, 716); FS.lvId = ''; FS.lvI = 0; fsRender(); fsFocus('lv'); }); const a = await see();
  await p.evaluate(() => { Object.values(LEAGUE_DATA).forEach(d => (d.events || []).forEach(e => { if (e.idEvent === '1') Object.assign(e, { strStatus: '1H', intHomeScore: '0', intAwayScore: '0', strProgress: '1', strTimestamp: new Date(Date.now() - 60000).toISOString().slice(0, 19) }); })); fsRender(); }); const b = await see(), first = await p.evaluate(() => { const at = FS.lvNext; return [FS.lvN, at]; });
  await p.evaluate(() => fsFocus('')); for (let i = 0; i < 9; i++) await p.clock.runFor(1000); const d = await see();
  check(`R-1141 ${many} live, the focus on the card, a followed club's game begins: the game under the focus stays and OK opens it; it turns after the focus has left`, a[0] === b[0] && a[1] === b[1] && first[0] === many + 1 && d[0] !== a[0] && !errors.length, JSON.stringify([a, b, first, d, errors])); await c.close();
}
{   // R-1137 a large crest that did not come: the small one stays, and the large one is asked for again a minute later, not before
  const { p, c, asked } = await open(GAMES, { flow: true, soft: true }), n = () => asked.filter(u => /badge\/136018\.png\/small/.test(u)).length, a = n();
  await p.clock.runFor(45000); await p.waitForTimeout(300); const b = n(); await p.clock.runFor(40000); await p.waitForTimeout(400); const d = n();
  check('R-1137 a large crest that did not come is asked for again after a minute', a === 1 && b === 1 && d === 2, JSON.stringify([a, b, d])); await c.close();
}
{   // 4.3's own home
  const { p, c, errors } = await open(GAMES, { hash: '' }), v = await p.evaluate(() => [!!document.getElementById('fs'), !!document.getElementById('fb-wx'), !!document.getElementById('fb-pr'), !!document.getElementById('fb-mt'), typeof fbRects === 'function' && fbRects().split(';').map(x => x.slice(0, 2)).join(), [...document.querySelectorAll('#fb .fsc')].every(x => getComputedStyle(x).position === 'static')]);
  check('R-1095 a home of 4.3 (football=1 alone) still gets its three widgets, untouched by the new drawing\'s styles', !v[0] && v[1] && v[2] && v[3] && v[4] === 'wx,pr,mt' && v[5] && !errors.length, JSON.stringify([v, errors])); await c.close();
  const { p: q, c: d } = await open(GAMES, { hash: '' });   // and its keys answer as they did: the row opens under the focus, ◀ ▶ walk the games and stop at the ends, OK is the chosen one
  const k = await q.evaluate(() => { const o = [fbMove(1), fbPick()], r = fbFocus('mt'), n = FB.list.length; o.push(/^wx:.*;pr:.*;mt:/.test(r), n, fbPick() === String(FB.list[0].idEvent), fbMove(-1), fbMove(1), fbPick() === String(FB.list[1].idEvent)); for (let i = 0; i < n; i++) fbMove(1); o.push(fbPick() === String(FB.list[n - 1].idEvent), fbMove(1), fbFocus('') === r, fbPick()); return o; });
  check('…and its keys: the games are walked to both ends, OK is the game that is chosen, and nothing once the focus has left', JSON.stringify([...k.slice(0, 3), ...k.slice(4)]) === JSON.stringify([false, '', true, true, false, true, true, true, false, false, '']) && k[3] >= 2, JSON.stringify(k)); await d.close();
}
{   // R-1098 what the person changed with OK held (the launcher keeps it and says it with the cards' room): a side card hidden, the table's league
  const MANY = GAMES.concat([g('4', FA, H, 1), g('5', NS, H, 2.5)]), LG = 'Saudi-Arabian Pro League,English Premier League';
  const say = (p, h, l) => p.evaluate(([h, l]) => fsBox(176, 716, h, l), [h, l]).then(() => p.waitForTimeout(400));
  const { p, c, errors, asked } = await open(MANY, { leagues: LG }), a = await look(p);
  await p.evaluate(() => fsBox(176, 716)); const b = await look(p);
  await say(p, '', ''); const b2 = await look(p);
  check('R-1098 nothing chosen: the home is what it was, and nothing is kept', JSON.stringify(a) === JSON.stringify(b) && JSON.stringify(a) === JSON.stringify(b2) && await p.evaluate(() => localStorage.getItem('fsSet')) === null && !asked.some(u => /4328\.json/.test(u)), JSON.stringify([a, b2]));
  await say(p, 'lv', ''); const lv = await look(p);
  check('…the live card hidden: the table has its room and more rows, the big game stays where it was', !lv.lv && !lv.rects.lv && lv.rects.tb[3] === 540 && lv.rects.tb[1] === a.rects.mt[1] && JSON.stringify(lv.rects.mt) === JSON.stringify(a.rects.mt) && !lv.bad.length, JSON.stringify(lv));
  await say(p, 'tb', ''); const tb = await look(p);
  check('…the table hidden: the other card has its room, the big game stays where it was', !tb.tb && !tb.rects.tb && tb.rects.lv[3] === 540 && JSON.stringify(tb.rects.mt) === JSON.stringify(a.rects.mt) && !tb.bad.length, JSON.stringify(tb));
  await say(p, 'lv,tb', ''); const no = await look(p);
  check('…both hidden: the game alone, as wide as the screen\'s edges', !no.lv && !no.tb && no.rects.mt[0] === 122 && no.rects.mt[2] === 1676 && !no.bad.length, JSON.stringify(no));
  await say(p, '', ''); check('…and back: as it was', JSON.stringify((await look(p)).rects) === JSON.stringify(a.rects), JSON.stringify((await look(p)).rects));
  const menu = (await p.evaluate(() => fsMenu())).split(';').map(x => [x.split(',')[0], decodeURIComponent(x.split(',')[1])]);
  check('R-1098 the leagues to choose from are the followed ones, by their names', JSON.stringify(menu.map(x => x[0])) === '["4668","4328"]' && menu.every(x => /[\u0600-\u06ff]/.test(x[1])), JSON.stringify(menu));
  await say(p, '', '4328'); await p.waitForFunction(() => /30/.test(document.getElementById('fs-tb').innerText), null, { timeout: 5000 }).catch(() => 0); const en = await look(p);
  check('…another league\'s table, with its name over it, and OK opens that league', en.open.tb === 'league:4328' && en.tb.includes(menu[1][1]) && !en.me.length && JSON.stringify(en.rects) === JSON.stringify(a.rects) && !en.bad.length, JSON.stringify(en));
  await say(p, '', '4999'); await p.waitForTimeout(400); const un = await look(p);
  check('…a league that is not followed any more: the game\'s own again', un.open.tb === 'league:4668' && un.me.length === 1 && !errors.length, JSON.stringify([un, errors])); await c.close();
  // R-1136 a league whose table is never shown is not offered; one without a table says so, and OK still opens it
  const { p: nb, c: nbc } = await open(MANY.concat(g('8', IT, H, 30, { idLeague: '4387', strLeague: 'NBA' }), g('9', IT, H, 54, { idLeague: '4391', strLeague: 'NFL' })), { leagues: LG }), nba = await nb.evaluate(() => [fsLeagues(FS.ev).join(), fsMenu()]); await nbc.close();
  check('R-1136 a league whose table is never shown (R-964) is not offered', /4387/.test(nba[0]) && /4391/.test(nba[0]) && !/4387|4391/.test(nba[1]) && /4668/.test(nba[1]), JSON.stringify(nba));
  const { p: sl, c: slc } = await open(MANY, { leagues: LG, slow: 1500 }); await sl.evaluate(() => { fsBox(176, 716, '', '4328'); }); await sl.waitForTimeout(200); await sl.evaluate(() => { fsBox(176, 716, '', '4668'); }); await sl.waitForTimeout(2200); const slv = await look(sl);
  check('R-1135 two leagues chosen one after the other, the first one\'s file late: the table is the last one\'s', slv.open.tb === 'league:4668' && slv.me.length === 1, JSON.stringify(slv.tb)); await slc.close();
  const { p: z, c: zc, errors: ze } = await open(MANY, { leagues: LG, table: null, set: { h: '', l: '4668' } }), zv = await look(z);
  check('R-1136 the league that was chosen has no table: its name and one line, the card stays and OK opens the league', /دوري روشن/.test(zv.tb) && /الترتيب غير متاح الآن/.test(zv.tb) && zv.open.tb === 'league:4668' && /غير متاح/.test(zv.say.tb) && !zv.bad.length && !ze.length, JSON.stringify([zv, ze])); await zc.close();
  // R-1140 a league whose file did not come at all is no league without a table: the table that was there stays, nothing is said, and it is asked for again after a minute
  const net = { on: false }, { p: y, c: yc, errors: ye, asked: ya } = await open(MANY, { leagues: LG, flow: true, gone: net }), count = () => ya.filter(u => /sports\/4328\.json/.test(u)).length, run = async s => { for (let i = 0; i < s; i++) await y.clock.runFor(1000); await y.waitForTimeout(400); };
  net.on = true; await say(y, '', '4328'); const y1 = await look(y), n1 = count(); await run(45); const n2 = count(); net.on = false; await run(20); const y2 = await look(y), n3 = count(); await run(130); const n4 = count();
  check('R-1140 the chosen league\'s file did not come: no «no table» line, the table that was there stays with its own name', !/غير متاح/.test(y1.tb) && y1.open.tb === 'league:4668' && y1.me.length === 1 && !y1.bad.length, JSON.stringify(y1));
  check('…asked for again after a minute and not before, then the league is there, and no more is asked', n1 > 0 && n2 === n1 && n3 > n2 && n4 === n3 && y2.open.tb === 'league:4328' && y2.tb.includes(menu[1][1]) && !ye.length, JSON.stringify([n1, n2, n3, n4, y2.tb, ye])); await yc.close();
  const { p: x, c: xc, asked: xa } = await open(MANY, { leagues: LG, table: null, flow: true, set: { h: '', l: '4668' } }), x1 = xa.filter(u => /sports\/4668\.json/.test(u)).length; for (let i = 0; i < 130; i++) await x.clock.runFor(1000); await x.waitForTimeout(300);
  check('…a file that is not there (404) says its line and is not asked for each minute', /غير متاح/.test((await look(x)).tb) && x1 > 0 && xa.filter(u => /sports\/4668\.json/.test(u)).length === x1, JSON.stringify([x1, xa.filter(u => /sports\/4668/.test(u)).length])); await xc.close();
  const k = await open(MANY, { set: { h: 'tb', l: '' } }), kv = await look(k.p);
  check('…kept: right from the first drawing, before the launcher has said it, and no table is asked for', !kv.tb && !!kv.lv && !k.asked.some(u => /sports\/\d+\.json/.test(u)), JSON.stringify([kv, k.asked])); await k.c.close();
  const old = await open(MANY, { hash: '', set: { h: 'lv,tb', l: '4328' } });
  check('…and a home of 4.3 sees none of it', await old.p.evaluate(() => !document.getElementById('fs') && fbRects().replace(/[^a-z]+/g, ',') === 'wx,pr,mt,'), ''); await old.c.close();
}
{   // R-1097 a downloaded page whose sports.js is not to be had: said to the launcher (it opens its own page), and asked for less and less often
  const ask = "typeof fsBox==='function'?fsBox(176,716):typeof FS==='undefined'||FS.miss?'none':''";
  for (const js of ['/* SPORTS_BUILD:20200101000000: */ SPORTS = {}', false]) {
    const { p, c, errors, sent } = await open(GAMES, { js, flow: true });
    await p.waitForFunction(() => FS.miss, null, { timeout: 9000 }).catch(() => 0);
    const said = await p.evaluate(ask), first = sent.length;
    for (let i = 0; i < 20; i++) { await p.clock.runFor(60000); await p.waitForTimeout(60); }
    check(`R-1097 ${js ? 'another build\'s' : 'no'} sports.js: the launcher hears that nothing can be drawn, and 20 minutes ask for it four times more, not twenty`, said === 'none' && first === 1 && sent.length >= 4 && sent.length <= 6 && !errors.length, JSON.stringify([said, first, sent.length, errors])); await c.close();
  }
  const { p, c } = await open(GAMES); check('…with it the answer is the cards\' places, as always', /^mt:/.test(await p.evaluate(ask))); await c.close();
}
for (const [what, games, text] of [['before the game', GAMES, /٢:٠٩/], ['during it', [g('1', IT, TA, -1.1, LIVE(1, 0, 52)), g('2', NS, AH, 3)], /الدقيقة ٥٧/]]) {   // R-1097 a minute that passes writes a few letters
  const { p, c, errors, asked } = await open(games, { flow: true });
  for (let i = 0; i < 4; i++) { await p.clock.runFor(500); await p.waitForTimeout(150); }
  await p.evaluate(() => { window.__i = [...document.querySelectorAll('#fs-mt .fst img')]; window.__n = 0; new MutationObserver(l => l.forEach(m => { window.__n += m.addedNodes.length + m.removedNodes.length; })).observe(document.getElementById('fs-mt'), { childList: true, subtree: true }); });
  const big = () => asked.filter(u => /\/badge\/.*\/small/.test(u)).length, was = big();
  for (let i = 0; i < 5; i++) { if (what !== 'before the game') await p.evaluate(m => { Object.values(LEAGUE_DATA).forEach(d => (d.events || []).forEach(e => { if (e.idEvent === '1') e.strProgress = String(m); })); }, 53 + i); await p.clock.runFor(60000); await p.waitForTimeout(80); }
  const v = await p.evaluate(() => [window.__n, window.__i.length === 2 && window.__i.every(x => x.isConnected && /\/small$/.test(x.src)), document.getElementById('fs-mt').innerText]);
  check(`R-1097 five minutes ${what}: the letters change, the card and its two sharp crests are never made again nor asked for again`, v[0] === 0 && v[1] && text.test(v[2]) && was === 2 && big() === 2 && !errors.length, JSON.stringify([v, was, big(), errors])); await c.close();
}
{   // …and when the card is made anew (the game begins) the sharp crests stand in it at once
  const { p, c } = await open(GAMES);
  const v = await p.evaluate(() => { const e = Object.values(LEAGUE_DATA).flatMap(d => d.events || []).find(x => x.idEvent === '1'), a = [...document.querySelectorAll('#fs-mt .fst img')]; Object.assign(e, { strStatus: '1H', intHomeScore: '0', intAwayScore: '0', strProgress: '1', strTimestamp: new Date(Date.now() - 60000).toISOString().slice(0, 19) }); fsRender(); const b = [...document.querySelectorAll('#fs-mt .fst img')]; return [a.length, b.length, b.every(x => /\/small$/.test(x.src) && x.complete), a.every(x => b.includes(x)), document.getElementById('fs-mt').innerText]; });
  check('…a card made anew has the same two pictures at once', v[0] === 2 && v[1] === 2 && v[2] && v[3] && /الحين/.test(v[4]), JSON.stringify(v)); await c.close();
}
{   // R-1210: a club of the table that no kept game shows: its crest's address is in the archive's index, which the home reads by itself, once
  const T = { ...TABLE, table: [{ ...row(H, 50), id: '152473', n: 'Al-Ula' }, ...TABLE.table] };
  const { p, c, asked } = await open([g('1', IT, H, NEXT)], { table: T, index: { v: 1, teams: { 152473: { en: 'Al-Ula', ar: 'العلا', b: '9px2xb.png' } }, leagues: {} } });
  await p.waitForTimeout(500);
  const src = await p.evaluate(() => [...document.querySelectorAll('#fs-tb .fsw')].map(x => (x.querySelector('img.cr') || {}).src || ''));
  check('R-1210: every club of the small table has its crest, also one no kept game shows', src.length > 1 && src.every(Boolean) && src[0].includes('9px2xb.png'), JSON.stringify(src.map(x => x.slice(0, 80))));
  check('…and the index is asked for once', asked.filter(u => /data-archive\/index\.json/.test(u)).length === 1, asked.filter(u => /index/.test(u)).length);
  await c.close();
  const n = await open([g('1', IT, H, NEXT)], { table: T });
  await n.p.evaluate(() => { for (let i = 0; i < 5; i++) fsRender(); }); await n.p.waitForTimeout(400);
  check('…no answer: asked for once too, the name stands alone', n.asked.filter(u => /data-archive\/index\.json/.test(u)).length === 1 && !n.errors.length, n.asked.filter(u => /index/.test(u)).length + ' ' + n.errors);
  await n.c.close();
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
console.log('all passed');
