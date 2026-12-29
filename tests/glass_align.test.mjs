// R-1424 «زجاج البطاقات»: everything on the matches' home stands straight, measured on the screen's own px, in the three levels of glass, Arabic and English, 1080p and 720p.
// The page is the home's own (dist), the glass is the home's own (LiquidGlass through tests/LiquidGlassRun.java), laid where the launcher lays it (SportChoice.edges). Every number is in px of 1080.
// 1 the cards' outer edges are the app row's and the top line's; the gaps between the cards are one gap. 2 the big card: two crests on one line and one size, two names on one line, the middle midway.
// 3 the live card and the table: crests, names and numbers in straight columns. 4 the glass, its bright edge and the card are one box with one corner: read back from the picture's px.
// 5 R-1421 a dark blue crest on blue glass gets its soft light, a light one none.
//   node tests/glass_align.test.mjs      (needs javac)
import { chromium } from 'playwright';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), HOME = path.join(ROOT, 'android/launcher/src/main/java/sa/urtv/home');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 900))); if (!ok) failed++; };
const TMP = fs.mkdtempSync(path.join(os.tmpdir(), 'glass-')), src = f => fs.readFileSync(path.join(HOME, f), 'utf8');
try { execFileSync('javac', ['-encoding', 'UTF-8', '-d', TMP, ...['LiquidGlass', 'GlassStyle'].map(n => path.join(HOME, n + '.java')), path.join(ROOT, 'tests/LiquidGlassRun.java')], { stdio: 'inherit' }); }
catch (e) { if (e.code !== 'ENOENT') throw e; console.log('SKIP: no javac here'); process.exit(0); }
const SIDE = +/static final int SIDE = (\d+),/.exec(src('FavBar.java'))[1], TOPLINE = /static final int EDGE = FavBar\.SIDE;/.test(src('HomeGrid.java')) ? SIDE : NaN, RADIUS = +/RADIUS = (\d+)/.exec(src('SportGlass.java'))[1];
const PHOTO = process.env.PHOTO || path.join(ROOT, 'android/app/src/main/assets/presets/bg-sport.jpg'), OUT = process.env.OUT;

const NOW = Date.parse('2026-12-31T14:46:00Z'), HR = 3600000, ID = { H: '136013', NS: '136022', IT: '136018', AH: '137721', TA: '136012', FA: '136014' };
const NAMES = { [ID.H]: 'Al-Hilal', [ID.NS]: 'Al-Nassr', [ID.IT]: 'Al-Ittihad', [ID.AH]: 'Al-Ahli', [ID.TA]: 'Al-Taawoun', [ID.FA]: 'Al-Fayha' };
const svg = c => 'data:image/svg+xml;base64,' + Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64"><rect width="64" height="64" fill="${c}"/></svg>`).toString('base64');
const INKS = { [ID.H]: '#ffffff', [ID.NS]: '#f2c200', [ID.IT]: '#f2c200', [ID.AH]: '#0f7a3d', [ID.TA]: '#f2c200', [ID.FA]: '#ff7a00', '139080': '#1c9a5b', '139081': '#f2a000' };
const g = (id, h, a, at, x = {}) => { const t = new Date(NOW + at * HR).toISOString(), b = k => 'https://r2.thesportsdb.com/images/media/team/badge/' + k + '.png'; return { idEvent: id, idLeague: '4668', strLeague: 'Saudi-Arabian Pro League', strSeason: '2026-2027', strSport: 'Soccer', intRound: '17', idHomeTeam: h, idAwayTeam: a,
  strHomeTeam: NAMES[h], strAwayTeam: NAMES[a], strStatus: 'NS', intHomeScore: null, intAwayScore: null, strTimestamp: t.slice(0, 19), dateEvent: t.slice(0, 10), strTime: t.slice(11, 19), strHomeTeamBadge: b(h), strAwayTeamBadge: b(a), ...x }; };
const live = (h, a, m) => ({ strStatus: '2H', intHomeScore: String(h), intAwayScore: String(a), strProgress: String(m) });
const TABLE = { v: 1, id: '4668', table: Object.entries({ H: 43, NS: 40, AH: 34, TA: 30, FA: 29, IT: 9 }).map(([k, pts]) => ({ id: ID[k], n: NAMES[ID[k]], ar: '', p: 16, w: 1, d: 1, l: 1, gf: 1, ga: 1, pts })) };
const STATES = { 'a game live beside it': [g('1', ID.H, ID.TA, 2.24), g('2', ID.NS, ID.AH, -1.2, live(1, 2, 67)), g('3', ID.IT, ID.FA, 26)], 'the day\'s other games beside it': [g('1', ID.H, ID.TA, 2.24), g('2', ID.NS, ID.AH, 3), g('3', ID.IT, ID.FA, 4)],
  'a long name against a short one': [g('1', ID.H, '139080', 2.24, { strAwayTeam: 'Borussia Monchengladbach' }), g('2', ID.AH, '139081', -1.2, { ...live(1, 2, 67), strAwayTeam: 'Wolverhampton Wanderers' })] };

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
/** the page of a TV h px high, as its WebView has it: 960 x 540 dp */
async function open(events, { en, h, inks = INKS }) {
  const d = h / 540, c = await browser.newContext({ viewport: { width: 960, height: 540 }, deviceScaleFactor: d, timezoneId: 'Asia/Riyadh' });
  await c.route(/^https?:/, r => {
    const u = decodeURI(r.request().url()), headers = { 'Access-Control-Allow-Origin': '*' }, file = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (file) return r.fulfill({ path: path.join(ROOT, 'dist', file[1]), headers });
    if (/saudi-arabian-pro-league\.json/.test(u)) return r.fulfill({ json: { id: '4668', league: 'Saudi-Arabian Pro League', updated: new Date(NOW - 60000).toISOString(), events }, headers });
    if (/sports\/4668\.json/.test(u)) return r.fulfill({ json: TABLE, headers });
    if (/\/assets\/fonts\/[^/]*$/.test(u)) return r.fulfill({ path: path.join(ROOT, 'assets/fonts', u.split('/').pop()), headers }).catch(() => r.abort());
    return r.fulfill({ status: 404, body: '', headers });
  });
  const p = await c.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.addInitScript(cr => localStorage.setItem('crests', cr), JSON.stringify(Object.fromEntries(Object.entries(inks).map(([id, c]) => [id, { u: 'https://r2.thesportsdb.com/images/media/team/badge/' + id + '.png', d: svg(c) }]))));
  await p.goto('file://' + path.join(ROOT, en ? 'dist/tv-en.html' : 'dist/tv.html') + `#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=${ID.H}&widget=1&football=1&sport=1&glass=1&leagues=Saudi-Arabian Pro League`);
  await p.waitForFunction(() => typeof SPORTS !== 'undefined' && SPORTS && MATCHES_LOADED, null, { timeout: 15000 });
  await p.evaluate(() => { fsBox(176, 716, '', ''); return document.fonts.ready; });
  await p.waitForTimeout(700);
  return { p, c, d, errors };
}
/** where the launcher puts the glass: SportChoice.edges of what the page says */
const boxes = async (p, d) => (await p.evaluate(() => fsRects())).split(';').filter(x => !x.startsWith('pk')).map(x => { const [l, t, w, h] = x.slice(3).split(',').map(Number); return [l, t, l + w, t + h].map(v => Math.round(v * d)); });
const paint = (level, h, d, at, photo) => { const f = path.join(TMP, 'g.png'); return [f, execFileSync('java', ['-cp', TMP, 'sa.urtv.home.LiquidGlassRun', 'home', PHOTO, f, String(level), String(h * 16 / 9), String(h), String(d), at.map(b => b.join()).join(';'), photo ? 'photo' : 'alone'], { encoding: 'utf8' }).trim()]; };
const behind = async (p, file) => { await p.evaluate(b => { document.documentElement.style.background = 'none'; document.body.style.background = `url(${b}) 0 0 / 960px 540px no-repeat`; }, 'data:image/png;base64,' + fs.readFileSync(file).toString('base64')); await p.waitForTimeout(100); };

/** every place, in px of 1080 */
const measure = p => p.evaluate(() => {
  const U = 1920 / innerWidth, R = e => { const r = e.getBoundingClientRect(); return { l: r.left * U, t: r.top * U, r: r.right * U, b: r.bottom * U, w: r.width * U, h: r.height * U, x: (r.left + r.right) / 2 * U, y: (r.top + r.bottom) / 2 * U }; };
  const T = e => { const g = document.createRange(); g.selectNodeContents(e); const o = R(g); o.size = parseFloat(getComputedStyle(e).fontSize) * U; return o; }, all = q => [...document.querySelectorAll(q)].filter(e => e.getBoundingClientRect().width), card = id => { const e = document.getElementById(id); return e && !e.hidden ? R(e) : null; };
  const live = all('#fs-lv .fsr').map(r => { const [a, b] = r.children[0].tagName === 'SPAN' ? [r.children[0], r.children[2]] : []; return { crests: [...r.querySelectorAll('img')].map(R), names: [a, b].map(s => T(s.querySelector('.nm') || s)), mid: T(r.querySelector('b')) }; });
  return { mt: card('fs-mt'), lv: card('fs-lv'), tb: card('fs-tb'), corner: ['fs-mt', 'fs-lv', 'fs-tb'].map(i => parseFloat(getComputedStyle(document.getElementById(i)).borderTopLeftRadius) * U), rtl: document.documentElement.dir !== 'ltr',
    crests: all('#fs-mt .fst img').map(R), names: all('#fs-mt .fst .nm').map(T), mid: R(document.querySelector('#fs-mt .fsx')), midInk: T(document.querySelector('#fs-mt .fsx b')), live,
    rows: all('#fs-tb .fsw').map(r => ({ rank: T(r.children[0]), crest: R(r.querySelector('img')), name: T(r.querySelector('.nm')), pts: T(r.lastElementChild), row: R(r) })) };
});
/** the glass alone, read back: each card's box where it is at least half there, and its top corner's size (from where its first row begins) */
const glassBoxes = (p, file, at) => p.evaluate(async ([src, at]) => {
  const im = new Image(); im.src = src; await im.decode();
  const c = document.createElement('canvas'), g = c.getContext('2d', { willReadFrequently: true }); c.width = im.width; c.height = im.height; g.drawImage(im, 0, 0);
  const K = 1080 / im.height, px = g.getImageData(0, 0, im.width, im.height).data, A = (x, y) => px[(y * im.width + x) * 4 + 3], L = (x, y) => { const i = (y * im.width + x) * 4; return px[i] + px[i + 1] + px[i + 2]; };
  return at.map(([l, t, r, b]) => { const mx = (l + r) >> 1, my = (t + b) >> 1; let L0 = mx, R0 = mx, T0 = my, B0 = my;
    while (L0 > 0 && A(L0 - 1, my) >= 128) L0--; while (R0 < im.width - 1 && A(R0 + 1, my) >= 128) R0++; while (T0 > 0 && A(mx, T0 - 1) >= 128) T0--; while (B0 < im.height - 1 && A(mx, B0 + 1) >= 128) B0++;
    // the corner: along its diagonal the round starts r*(1 - 1/√2) in from both sides
    const cut = (sx, sy, dx, dy) => { let n = 0; while (n < 200 && A(sx + dx * n, sy + dy * n) < 128) n++; return n / (1 - Math.SQRT1_2) * K; };
    // the bright edge: how far in from the top side its lightest px stands
    let lit = 0; for (let n = 1; n < 24 / K; n++) if (L(mx, T0 + n) > L(mx, T0 + lit)) lit = n;
    return { box: [L0 * K, T0 * K, (R0 + 1) * K, (B0 + 1) * K], corner: [cut(L0, T0, 1, 1), cut(R0, T0, -1, 1), cut(L0, B0, 1, -1), cut(R0, B0, -1, -1)], lit: lit * K, edge: L(mx, T0 + lit) / 3, inside: L(mx, T0 + Math.round(60 / K)) / 3 }; });
}, ['data:image/png;base64,' + fs.readFileSync(file).toString('base64'), at]);

const f1 = n => (Math.round(n * 100) / 100).toString(), spread = a => Math.max(...a) - Math.min(...a), LEVELS = ['dark', 'clear', 'liquid'], PXOF = h => 1080 / h;
for (const [state, events] of Object.entries(STATES)) for (const en of [false, true]) for (const h of [1080, 720]) {
  const { p, c, d, errors } = await open(events, { en, h });
  for (let level = 0; level < 3; level++) {
    const at = await boxes(p, d), [alone] = paint(level, h, d, at, false), glass = await glassBoxes(p, alone, at), [file, ground] = paint(level, h, d, at, true);
    await behind(p, file); await p.evaluate(s => glassGround(s), ground);
    const m = await measure(p), one = PXOF(h), name = `${LEVELS[level]}, ${en ? 'English' : 'Arabic'}, ${h}p, ${state}`, cards = [m.mt, m.lv, m.tb];
    if (OUT && state === 'a game live beside it') await p.screenshot({ path: path.join(OUT, `align-${LEVELS[level]}-${en ? 'en' : 'ar'}-${h}.png`) });
    // 1 the edges and the gaps
    const left = Math.min(...cards.map(k => k.l)), right = 1920 - Math.max(...cards.map(k => k.r)), side = m.lv, across = Math.max(side.l, m.mt.l) - Math.min(side.r, m.mt.r), down = m.tb.t - m.lv.b;
    check(`${name}: the cards' outer edges left ${f1(left)}, right ${f1(right)} (the app row ${SIDE}, the top line ${TOPLINE}); gaps ${f1(across)} across, ${f1(down)} down; tops ${f1(m.mt.t)} ${f1(m.lv.t)}, ends ${f1(m.mt.b)} ${f1(m.tb.b)}`,
      Math.abs(left - SIDE) < .5 && Math.abs(right - SIDE) < .5 && TOPLINE === SIDE && Math.abs(across - down) < .5 && Math.abs(m.mt.t - m.lv.t) < .5 && Math.abs(m.mt.b - m.tb.b) < .5 && Math.abs(m.lv.l - m.tb.l) < .5 && Math.abs(m.lv.r - m.tb.r) < .5, JSON.stringify(cards));
    // 2 the big card
    const [a, b] = m.crests, [n1, n2] = m.names, half = (a.x + b.x) / 2;
    check(`${name}: the two crests at ${f1(a.y)} and ${f1(b.y)} down, ${f1(a.w)}x${f1(a.h)} and ${f1(b.w)}x${f1(b.h)}; the names' line at ${f1(n1.t)} and ${f1(n2.t)}, letters ${f1(n1.size)} and ${f1(n2.size)}, each under its crest (off by ${f1(n1.x - a.x)}, ${f1(n2.x - b.x)}); the middle at ${f1(m.mid.x)}, midway is ${f1(half)}, the card's middle ${f1(m.mt.x)}`,
      m.crests.length === 2 && Math.abs(a.y - b.y) < .5 && Math.abs(a.w - b.w) < .5 && Math.abs(a.h - b.h) < .5 && Math.abs(a.w - a.h) < .5 && Math.abs(n1.t - n2.t) < .5 && Math.abs(n1.size - n2.size) < .1 && Math.abs(n1.x - a.x) < 1 && Math.abs(n2.x - b.x) < 1 && Math.abs(m.mid.x - half) < 1 && Math.abs(m.midInk.x - half) < 1 && Math.abs(m.mt.x - half) < 1, JSON.stringify([m.crests, m.names, m.mid, m.midInk]));
    // 3 the columns (the start of each name, the end of each number, as the page reads)
    const S = k => m.rtl ? k.r : k.l, E = k => m.rtl ? k.l : k.r, T = m.rows, col = { rank: spread(T.map(r => S(r.rank))), crest: spread(T.map(r => r.crest.x)), name: spread(T.map(r => S(r.name))), points: spread(T.map(r => E(r.pts))) }, step = T.slice(1).map((r, i) => r.row.t - T[i].row.t);
    check(`${name}: the table's ${T.length} rows: columns off by ${Object.entries(col).map(([k, v]) => k + ' ' + f1(v)).join(', ')}; the rows ${f1(step[0])} apart, off by ${f1(spread(step))}; crest and name level within ${f1(Math.max(...T.map(r => Math.abs(r.crest.y - r.row.y))))}`,
      T.length >= 3 && Object.values(col).every(v => v < .5) && spread(step) < .5 && T.every(r => Math.abs(r.crest.y - r.row.y) < 1 && Math.abs(r.crest.w - r.crest.h) < .5), JSON.stringify(T));
    const long = state.startsWith('a long'), L = m.live, li = { 'first crest': spread(L.map(r => r.crests[0].x)), 'second crest': spread(L.map(r => r.crests[1].x)), 'first name': spread(L.map(r => S(r.names[0]))), 'second name': spread(L.map(r => E(r.names[1]))), middle: spread(L.map(r => r.mid.x)) }, off = Math.max(...L.map(r => Math.abs(r.mid.x - (r.crests[0].x + r.crests[1].x) / 2)));
    check(`${name}: the live card's ${L.length} row${L.length > 1 ? 's' : ''}: columns off by ${Object.entries(li).map(([k, v]) => k + ' ' + f1(v)).join(', ')}; the score midway between the crests within ${f1(off)}, the crests level within ${f1(Math.max(...L.map(r => Math.abs(r.crests[0].y - r.crests[1].y))))}`,
      L.length >= 1 && Object.values(li).every(v => v < .5) && off < 1 && L.every(r => r.crests.length === 2 && Math.abs(r.crests[0].y - r.crests[1].y) < .5 && Math.abs(r.names[0].y - r.names[1].y) < (long ? 2 : .5) && (long || Math.abs(r.names[0].size - r.names[1].size) < .1)), JSON.stringify(L));
    // 4 the glass is the card
    const far = glass.map((k, i) => Math.max(...['l', 't', 'r', 'b'].map((q, n) => Math.abs(k.box[n] - cards[i][q])))), corners = glass.flatMap(k => k.corner);
    check(`${name}: the glass of the three cards is on their boxes within ${far.map(f1).join(', ')} (a px of this screen is ${f1(one)}); corners ${f1(Math.min(...corners))} to ${f1(Math.max(...corners))}, the card's ${m.corner.map(f1).join(', ')}${level === 2 ? `; its bright edge ${glass.map(k => f1(k.lit)).join(', ')} from the side, light ${glass.map(k => Math.round(k.edge)).join(', ')} over ${glass.map(k => Math.round(k.inside)).join(', ')}` : ''}`,
      far.every(v => v <= one * .5 + .01) && m.corner.every(v => Math.abs(v - RADIUS) < .5) && corners.every(v => Math.abs(v - RADIUS) <= 5 * one) && (level < 2 || glass.every(k => k.lit <= 8 && k.edge > k.inside)), JSON.stringify(glass));
  }
  check(`${en ? 'English' : 'Arabic'}, ${h}p, ${state}: no error`, !errors.length, errors.join());
  await c.close();
}
{   // 5 the crest: dark blue on dark blue, and a white one beside it
  const { p, c, d } = await open(STATES['a game live beside it'], { en: false, h: 1080, inks: { ...INKS, [ID.H]: '#1c3fae', [ID.TA]: '#ffffff' } });
  const lit = async hex => { const at = await boxes(p, d); await p.evaluate(s => glassGround(s), at.map(([l, t, r, b]) => [l, t, r - l, b - t].map(v => v / d).join() + ',' + hex.repeat(32)).join(';')); await p.waitForTimeout(150); return p.evaluate(() => [...document.querySelectorAll('#fs-mt .fst img')].map(i => { const s = getComputedStyle(i); return [i.classList.contains('lit'), s.filter, s.outlineStyle, s.borderTopWidth, s.boxShadow]; })); };
  const blue = await lit('1a3a8c'), warm = await lit('6b5a4a'), none = await p.evaluate(() => { glassGround(''); return document.querySelectorAll('img.lit').length; });
  check('R-1421 a dark blue crest on blue glass has a soft light behind it, the white one beside it none; no ring and no line', blue[0][0] && /drop-shadow/.test(blue[0][1]) && !blue[1][0] && blue.every(x => x[2] === 'none' && x[3] === '0px' && x[4] === 'none'), JSON.stringify(blue));
  check('R-1421 …on glass where it is seen it has none, and none is left when the look\'s own glass comes back', !warm[0][0] && none === 0, JSON.stringify([warm, none]));
  await c.close();
}
await browser.close();
fs.rmSync(TMP, { recursive: true, force: true });
console.log(failed ? `\n${failed} failed` : '\nall passed');
process.exit(failed ? 1 : 0);
