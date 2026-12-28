// 4.5 a league's champions, top scorers and past seasons (docs/HONOURS-STUDY.md) in their new face «المواسم» (R-952), offline in a real browser:
// a card for each season with its champion and top scorer (the season under way with who leads it), OK opens that season's final table and games
// from its own file, the sources under the cards, a club's titles (a count only when the league's list is complete), English, 720p. The honours
// part is in dist/sports.js, loaded beside the page.
//   node tests/honours.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T04:13:00Z');
const row = (id, n, ar, p, pts) => ({ id, n, ar, p, w: 0, d: 0, l: 0, gf: 0, ga: 0, pts, f: '' });
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', last: [], next: [],
  table: [row('136013', 'Al-Hilal', 'الهلال', 10, 26), row('136014', 'Al-Nassr', 'النصر', 10, 22)],
  seasons: ['2026-2027', '2025-2026', '2024-2025', '2023-2024'],
  champs: [{ s: '2025-2026', id: '136014', n: 'Al-Nassr', ar: 'النصر', pts: 86, gap: 2, vs: '136013', vn: 'Al-Hilal', var: 'الهلال' },
           { s: '2024-2025', id: '136015', n: 'Al-Ittihad', ar: 'الاتحاد', pts: 83, gap: 8, vs: '136013', vn: 'Al-Hilal', var: 'الهلال' },
           { s: '2023-2024', id: '136013', n: 'Al-Hilal', ar: 'الهلال', pts: 96, gap: 14, vs: '136014', vn: 'Al-Nassr', var: 'النصر' }] };
const PAST = { v: 1, id: '4668', season: '2025-2026', updated: 'x',
  table: [row('136014', 'Al-Nassr', 'النصر', 34, 86), row('136013', 'Al-Hilal', 'الهلال', 34, 84), row('136015', 'Al-Ittihad', 'الاتحاد', 34, 71)],
  results: [{ id: 'p2', lg: '4668', t: '2026-05-20T18:00:00Z', r: '34', h: '136014', a: '136013', hn: 'Al-Nassr', an: 'Al-Hilal', hs: '2', as: '1', st: 'FT' },
            { id: 'p1', lg: '4668', t: '2026-05-13T18:00:00Z', r: '33', h: '136013', a: '136015', hn: 'Al-Hilal', an: 'Al-Ittihad', hs: '3', as: '0', st: 'FT' }],
  champ: SPORTS.champs[0] };
// the weekly file: 2023-24 cross-checked, an old season by name only; 2024-25 held (its sources disagreed): the archive's is not shown then
const CHAMPS = { v: 1, id: '4668', complete: false, updated: 'x', held: ['2024-2025'],
  seasons: [{ s: '2025-2026', id: '136014', en: 'Al-Nassr', ar: 'النصر', src: 'archive+wikidata', pts: 86, gap: 2, vs: '136013', vn: 'Al-Hilal', var: 'الهلال' },
            { s: '2023-2024', id: '136013', en: 'Al-Hilal', ar: 'الهلال', src: 'archive+wikidata', pts: 96, gap: 14, vs: '136014', vn: 'Al-Nassr', var: 'النصر' },
            { s: '2017-2018', id: '136013', en: 'Al Hilal SFC', ar: 'الهلال', src: 'wikidata' },
            { s: '1977-1978', en: 'Al-Ahli', ar: 'الأهلي', src: 'wikipedia', url: ['https://ar.wikipedia.org/wiki/x'] }] };
const SCORERS = { v: 1, id: '4668', lic: 'CC BY-SA 4.0', updated: 'x', seasons: {
  '2024-2025': { top: [{ en: 'Cristiano Ronaldo', ar: 'كريستيانو رونالدو', goals: 25 }], src: ['https://ar.wikipedia.org/wiki/a', 'https://en.wikipedia.org/wiki/b'] },
  '2023-2024': { top: [{ en: 'Cristiano Ronaldo', ar: 'كريستيانو رونالدو', goals: 35 }], src: [] },
  '2021-2022': { top: [{ en: 'Odion Ighalo', ar: '', goals: 24 }, { en: 'Second Player', ar: 'لاعب ثان', goals: 24 }], src: [] } } };
const TEAM = { v: 1, id: '136013', en: 'Al-Hilal', ar: 'الهلال', updated: 'x', last: [{ id: 'l1', lg: '4668', s: '2026-2027', t: '2026-10-30T18:00:00Z', home: true, vs: '136014', vsn: 'Al-Nassr', gf: 2, ga: 1, st: 'FT', r: '9' }], next: [] };

const browser = await chromium.launch();
async function open(files, { en = false, width = 1920, height = 1080 } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  const asked = [];
  await ctx.route(/^https?:/, r => {
    const u = r.request().url();
    asked.push(u);
    const ok = j => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
    const js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);   // the honours part is in dist/sports.js (the test's browser reads no file: XHR, the TV's WebView does)
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    const a = /\/(?:data-archive|football\/archive|data-honours|football\/honours)\/(.+)$/.exec(u);
    const k = a && (/honours/.test(u) ? 'h:' : '') + a[1];
    if (a && files[k] !== undefined) return files[k] === null ? r.fulfill({ status: 404, body: '' }) : ok(files[k]);
    if (a) return r.fulfill({ status: 404, body: '' });
    if (/thesportsdb/.test(u)) return ok({ table: null, events: null, results: null });
    return r.abort();
  });
  const p = await ctx.newPage();
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, en ? 'dist/tv-en.html' : 'dist/tv.html') + '#gap=0&matchpage=1&teams=136013');
  await p.waitForTimeout(1000);
  return { p, ctx, errors, asked };
}
const ALL = { 'sports/4668.json': SPORTS, 'sports/4668/2025-2026.json': PAST, 'results/4668.json': { v: 1, id: '4668', results: [] },
  'h:champions/4668.json': CHAMPS, 'h:scorers/4668.json': SCORERS, 'teams/136013.json': TEAM };
const rows = p => p.evaluate(() => [...document.querySelectorAll('#mp li.mpg, #mp ul.mpt li.tr')].map(li => li.innerText.replace(/\s+/g, ' ').trim()));
const words = p => p.$$eval('#mp-days li', ls => ls.map(l => l.textContent).join());
const text = p => p.evaluate(() => document.getElementById('mp').innerText.replace(/\s+/g, ' '));
const key = async (p, k, n = 1) => { for (let i = 0; i < n; i++) { await p.keyboard.press(k); await p.waitForTimeout(60); } await p.waitForTimeout(300); };

{   // «المواسم»: every season a card (its champion, his crest, the top scorer), a season's own page by the remote: its final table, then its games
  const { p, ctx, errors } = await open(ALL);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 0 }));
  await p.waitForTimeout(800);
  check('the season under way: its table', /^١ الهلال /.test((await rows(p))[0] || ''), JSON.stringify(await rows(p)));
  await p.evaluate(() => mpBack());
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));   // an old link to «الأبطال»
  await p.waitForTimeout(800);
  const s = await rows(p), t = await text(p);
  check('an old link to the champions opens «المواسم»', await p.$eval('#mp-days li.on', l => l.textContent) === 'المواسم', await words(p));
  check('the season under way first («هذا الموسم», who leads it), then each season with its champion', !errors.length && /^٢٠٢٦-٢٠٢٧ هذا الموسم المتصدر الهلال، .+/.test(s[0]) && /^٢٠٢٥-٢٠٢٦ النصر /.test(s[1]), JSON.stringify(s) + errors.join('|'));
  check('…a champion with no known scorer says how he won it: the points and the margin', s[1] === '٢٠٢٥-٢٠٢٦ النصر ٨٦ نقطة، بفارق ٢ عن الهلال', s[1]);
  check('…a season the weekly check held (its sources disagreed) names no champion, even though the archive does; its top scorer stays', s.some(x => /^٢٠٢٤-٢٠٢٥ الهداف كريستيانو رونالدو، ٢٥$/.test(x)), JSON.stringify(s));
  check('…the older seasons too, down to the first known', s.some(x => /^٢٠١٧-٢٠١٨ الهلال/.test(x)) && s.some(x => /^١٩٧٧-١٩٧٨ الأهلي/.test(x)), JSON.stringify(s));
  check('…the sources under them, Wikipedia\'s licence named', t.includes('المصدر: نتائج المباريات وويكي بيانات وويكيبيديا (CC BY-SA 4.0)'), t.slice(-300));
  check('no «·» or «•»', !/[·•]/.test(t), '');
  check('the focus starts on the season under way', await p.evaluate(() => /هذا الموسم/.test((document.querySelector('#mp li.mpg.f') || {}).innerText || '')));
  await key(p, 'ArrowLeft');
  await key(p, 'Enter');
  const r = await rows(p), t1 = await text(p);
  check('OK on 2025-26: its final table from its own file, the champion said on its row and under the name',
    !errors.length && /موسم ٢٠٢٥-٢٠٢٦، البطل النصر، ٨٦ نقطة، بفارق ٢ عن الهلال/.test(t1) && /^١ النصر البطل ٣٤ .* ٨٦$/.test(r[0] || '') && r.length === 3, JSON.stringify([t1.slice(0, 160), r]) + errors.join('|'));
  check('…its words: the table and the games', (await words(p)) === 'الترتيب,المباريات', await words(p));
  await key(p, 'ArrowUp', 2); await key(p, 'ArrowLeft'); await key(p, 'Enter');
  const t2 = await text(p), wheel = await p.evaluate(() => MP.btns.map(b => b.t).join());
  check('«المباريات» of 2025-26: its results by round in the wheel, the last one chosen', wheel === '٣٣,٣٤' && t2.includes('الجولة ٣٤'), wheel + ' ' + t2.slice(0, 300));
  const asked = await p.evaluate(() => Object.keys(ARCH_C).filter(u => /sports\/4668\//.test(u)).map(u => u.split('/').pop()));
  check('only the chosen season\'s file is downloaded', JSON.stringify(asked) === '["2025-2026.json"]', JSON.stringify(asked));
  const b = await p.evaluate(() => [mpBack(), MP.view.k, MP.view.tab, MP.rows.length > 3, MP.r]);
  check('Back: the seasons again, the focus on the one that was open', JSON.stringify(b) === '["closed","league",3,true,1]', JSON.stringify(b));
  await ctx.close();
}
{   // before the data exists (no seasons in the archive's file, no weekly files): no «المواسم», no «البطولات»
  const OLD = { 'sports/4668.json': Object.assign({}, SPORTS, { seasons: undefined, champs: undefined }), 'results/4668.json': { v: 1, id: '4668', results: [] }, 'teams/136013.json': TEAM };
  const { p, ctx, errors } = await open(OLD);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));
  await p.waitForTimeout(900);
  check('no data yet: no empty «المواسم»; a view asked for that is not there opens the league\'s home',
    !errors.length && !/المواسم/.test(await words(p)) && await p.evaluate(() => /الهلال/.test(document.getElementById('mp-list').innerText)), await words(p) + errors.join('|'));
  await p.evaluate(() => mpGo({ k: 'club', id: '136013' }));
  await p.waitForTimeout(700);
  check('…and the club page has no «البطولات»', !(await text(p)).includes('البطولات'), (await text(p)).slice(0, 300));
  await ctx.close();
}
{   // only scorers known: the seasons still show, by their scorers; a season with two names opens them
  const ONE = { 'sports/4668.json': Object.assign({}, SPORTS, { champs: [] }), 'h:scorers/4668.json': SCORERS, 'results/4668.json': { v: 1, id: '4668', results: [] } };
  const { p, ctx, errors } = await open(ONE);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 4 }));   // an old link to «الهدّافون»
  await p.waitForTimeout(900);
  const s = await rows(p), t = await text(p);
  check('only scorers known: the seasons with their top scorer and goals, the source and its licence', !errors.length && s.some(x => /^٢٠٢٣-٢٠٢٤ الهداف كريستيانو رونالدو، ٣٥$/.test(x)) && t.includes('ويكيبيديا وويكي بيانات (CC BY-SA 4.0)'), JSON.stringify(s) + t.slice(-200));
  await p.evaluate(() => { const i = MP.rows.findIndex((x, i) => /٢٠٢١-٢٠٢٢/.test(document.querySelector('#mp-list [data-r="' + i + '"]').innerText)); MP.rows[i].act(); });
  await p.waitForTimeout(500);
  const r2 = await rows(p);
  check('a shared top scorer: both, the Latin name when the data has no Arabic one', JSON.stringify(r2) === '["Odion Ighalo ٢٤ هدفًا","لاعب ثان ٢٤ هدفًا"]', JSON.stringify(r2));
  await ctx.close();
}
{   // the named parts the league page v2's cards call (SPORTS.hon), and what they give
  const { p, ctx, errors } = await open(ALL);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));
  await p.waitForTimeout(800);
  const r = await p.evaluate(() => { const H = SPORTS.hon, sp = archWant('sports/4668.json'), sc = H.want('scorers', '4668'), last = H.scorerSeasons(sc, sp).find(x => H.top(sc, x).length);
    return { names: ['has', 'champList', 'top', 'scorerSeasons', 'lastTitle', 'want'].filter(k => typeof H[k] === 'function').length,
      champs: H.champList('4668', sp).list.slice(0, 3).map(c => c.s + ' ' + c.ar), last, top: H.top(sc, last).map(t => t.goals), has: H.has('4668') }; });
  check('SPORTS.hon names its parts: the last 3 champions, last season\'s top scorer, has()',
    !errors.length && r.names === 6 && r.champs[0] === '2025-2026 النصر' && r.champs.length === 3 && r.last === '2024-2025' && r.top[0] === 25 && r.has.champs && r.has.scorers, JSON.stringify(r) + errors.join('|'));
  await ctx.close();
}
{   // no weekly file yet: the archive's own champions
  const { p, ctx } = await open(Object.assign({}, ALL, { 'h:champions/4668.json': null, 'h:scorers/4668.json': null }));
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));
  await p.waitForTimeout(800);
  const r = await rows(p), t = await text(p);
  check('no weekly file: the archive\'s three champions, and the plain source line', r.length === 4 && r[2] === '٢٠٢٤-٢٠٢٥ الاتحاد ٨٣ نقطة، بفارق ٨ عن الهلال'
    && t.includes('المصدر: نتائج المباريات وويكي بيانات') && !t.includes('ويكيبيديا'), JSON.stringify(r));
  await ctx.close();
}
{   // a club's titles, the latest only while the list is incomplete; the count once it is complete
  const { p, ctx, errors } = await open(ALL);
  await p.evaluate(() => mpGo({ k: 'club', id: '136013', tab: 3 }));
  await p.waitForTimeout(1000);
  const t = await text(p), r = await rows(p);
  check('«البطولات»: the league, its latest title only (the list is not complete: no count), a card for each season he won',
    !errors.length && t.includes('آخرها ٢٠٢٣-٢٠٢٤') && !/لقب/.test(t) && r.some(x => /^٢٠٢٣-٢٠٢٤/.test(x)) && r.some(x => /^٢٠١٧-٢٠١٨/.test(x)), t.slice(0, 500) + errors.join('|'));
  check('…his latest title under his name', t.includes('آخر بطولة: دوري روشن ٢٠٢٣-٢٠٢٤'), t.slice(0, 200));
  await ctx.close();
  const done = Object.assign({}, ALL, { 'h:champions/4668.json': Object.assign({}, CHAMPS, { complete: true, first: '1974-1975', titles: { '136013': 19, '136014': 11 } }) });
  const o = await open(done);
  await o.p.evaluate(() => mpGo({ k: 'club', id: '136013', tab: 3 }));
  await o.p.waitForTimeout(1000);
  const t2 = await text(o.p);
  check('a complete list: the count, the year it starts at and the latest «١٩ لقبًا منذ ١٩٧٤، آخرها ٢٠٢٣-٢٠٢٤»', t2.includes('١٩ لقبًا منذ ١٩٧٤، آخرها ٢٠٢٣-٢٠٢٤'), t2.slice(0, 500));
  await o.ctx.close();
}
{   // English: the English names, the words in English
  const { p, ctx, errors } = await open(ALL, { en: true });
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));
  await p.waitForTimeout(800);
  const r = await rows(p), t = await text(p);
  check('English «Seasons»: English club names and words, Latin digits, one name for a club everywhere', !errors.length && r[1] === '2025-2026 Al-Nassr 86 points, 2 ahead of Al-Hilal' && r.some(x => /^2024-2025 Top scorer: Cristiano Ronaldo, 25$/.test(x)) && !r.some(x => /SFC/.test(x))
    && t.includes('CC BY-SA 4.0') && !/[؀-ۿ]/.test(t), JSON.stringify(r) + errors.join('|'));
  await p.evaluate(() => { MP.view.tab = 0; mpRender(); });
  await p.waitForTimeout(300);
  check('English: the archive\'s table shows the English names too (not the Arabic ones the file has)', /^1 Al-Hilal /.test((await rows(p))[0] || ''), JSON.stringify(await rows(p)));
  await ctx.close();
}
for (const [w, h] of [[1280, 720], [960, 540]]) {   // 720p: the words and the seasons fit, nothing wider than the screen
  const { p, ctx, errors } = await open(ALL, { width: w, height: h });
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 3 }));
  await p.waitForTimeout(800);
  const m = await p.evaluate(() => { const all = [...document.querySelectorAll('#mp-days li')], ok = all.every(x => { const r = x.getBoundingClientRect(); return !x.hidden && r.left >= -1 && r.right <= innerWidth + 1; });
    return { wide: document.documentElement.scrollWidth <= innerWidth + 1, n: all.length, ok }; });
  check(`${w}x${h}: every word on screen, nothing wider than the screen`, m.wide && m.ok && m.n >= 5 && !errors.length, JSON.stringify(m) + errors.join('|'));
  const sz = await p.evaluate(() => [parseFloat(getComputedStyle(document.querySelector('#mp .mpsrc')).fontSize), parseFloat(getComputedStyle(document.querySelector('#mp li.mpi i')).fontSize)]);
  check(`${w}x${h}: the source line as big as the cards' small text (never smaller: read from the couch)`, sz[0] >= sz[1] - .5 && sz[1] > 0, JSON.stringify(sz));
  await ctx.close();
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
console.log('all honours tests passed');
