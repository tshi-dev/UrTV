// 4.4 beta 5, the league's full table in its new face (R-952), offline in a real browser: 18 rows (place, movement, crest, club, P W D L GF GA
// GD Pts, the last five), the movement only where the file has mv, a zone told by a gap and its small word, only from the file's zones, the form
// newest first next to the points in the three styles of «شكل آخر المباريات», OK on a row opens the club's quick view, the words over the table
// («الكل», «على أرضه», «خارج أرضه», and «مع المباريات الجارية» only while a game of the league is live: the live score added and the rows sorted
// again), the followed club's row, all rows in sight, the sizes at 1280x720 and 960x540, the large font (له / عليه go first), the safe area, a past
// season on the same rows (no movement, «البطل»), the English page.
//   node tests/league_table.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T16:30:00Z');
const AR = ['الهلال', 'النصر', 'الاتحاد', 'القادسية', 'الأهلي', 'التعاون', 'الاتفاق', 'الشباب', 'نيوم', 'الفتح', 'الخليج', 'الفيحاء', 'الحزم', 'الرياض', 'ضمك', 'الخلود', 'الأخدود', 'النجمة'];
const ID = i => String(136000 + i);
// 18 clubs, 11 games each; points falling by rank; mv: club 2 up 1, club 5 up 2, club 7 down 2, the rest 0, club 17 none (its first place)
const TABLE = AR.map((a, i) => ({ id: ID(i), n: 'Club ' + i, ar: a, p: 11, w: 9 - Math.floor(i / 2), d: 1, l: 1 + Math.floor(i / 2), gf: 30 - i, ga: 8 + i,
  pts: 28 - i, f: ['wwdlw', 'wdwww', 'lwwdw', 'wwlww', 'dlwdw'][i % 5], ...(i === 17 ? {} : { mv: i === 2 ? 1 : i === 5 ? 2 : i === 7 ? -2 : 0 }) }));
const ZONES = [{ from: 1, to: 3, k: 'acle' }, { from: 4, to: 4, k: 'acl2' }, { from: 16, to: 18, k: 'down' }];
const SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', table: TABLE, zones: ZONES, last: [], next: [],
  seasons: ['2026-2027', '2025-2026'], champs: [] };
const PAST = { v: 1, id: '4668', season: '2025-2026', updated: 'x', table: TABLE.map(({ mv, ...r }) => r), results: [], champ: { s: '2025-2026', id: ID(0), n: 'Club 0', ar: 'الهلال', pts: 28 } };
// a live game of the league: club 9 (الفتح, 19 pts) 2-0 up on club 8 (نيوم, 20 pts), 34'
const LIVE = { idEvent: 'lv1', idLeague: '4668', strLeague: 'Saudi Pro League', strSeason: '2026-2027', idHomeTeam: ID(9), idAwayTeam: ID(8), strHomeTeam: 'Club 9', strAwayTeam: 'Club 8',
  intHomeScore: '2', intAwayScore: '0', strStatus: '1H', strProgress: '34', strTimestamp: '2026-11-04T16:00:00', dateEvent: '2026-11-04', strTime: '16:00:00', intRound: '12', strSport: 'Soccer' };

const browser = await chromium.launch();
async function open(hash, { live = false, size = [1920, 1080], files = {}, page = 'dist/tv.html' } = {}) {
  const ctx = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' });
  const all = Object.assign({ 'sports/4668.json': SPORTS, 'sports/4668/2025-2026.json': PAST, 'results/4668.json': { v: 1, id: '4668', results: [] } }, files);
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), ok = j => r.fulfill({ json: j, headers: { 'Access-Control-Allow-Origin': '*' } });
    const js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    const a = /\/(?:data-archive|football\/archive)\/(.+)$/.exec(u);
    if (a) return all[a[1]] ? ok(all[a[1]]) : r.fulfill({ status: 404, body: '' });
    if (/livescore|eventsday|eventsnextleague|eventspastleague|eventsround/.test(u)) return ok(live ? { events: [LIVE], livescore: null } : { events: null });
    if (/thesportsdb|data-honours/.test(u)) return ok({ events: null, results: null, table: null });
    return r.abort();
  });
  const p = await ctx.newPage();
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  await p.goto('file://' + path.join(ROOT, page) + '#gap=0&matchpage=1&' + (/formstyle=/.test(hash) ? '' : 'formstyle=boxes-letters&') + hash);   // the new screensaver app always sends #formstyle= (review F151): a page with none reads dots, so these pages say the default the app would
  await p.waitForTimeout(900);
  if (live) await p.evaluate(ev => { const n = 'Saudi-Arabian Pro League'; LEAGUE_DATA[n] = { updated: new Date().toISOString(), events: [ev] }; if (!CONFIG.leagues.includes(n)) CONFIG.leagues.push(n); MATCH_REV++; }, LIVE);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 0 }));
  await p.waitForTimeout(700);
  return { p, ctx, errors };
}
const table = p => p.evaluate(() => [...document.querySelectorAll('#mp-list ul.mpt li.tr')].map(li => ({ cells: li.children.length, text: li.innerText.replace(/\s+/g, ' ').trim(),
  name: li.querySelector('.nm span').textContent, small: (li.querySelector('.nm small') || {}).textContent || '', gp: li.classList.contains('gp'), mv: (li.querySelector('.mv') || {}).textContent || '', mvc: (li.querySelector('.mv') || {}).className || '',
  pts: li.querySelector('.pt').textContent, form: [...li.querySelectorAll('.fo i')].map(i => i.className), say: (li.querySelector('.fo') || {}).getAttribute && li.querySelector('.fo').getAttribute('aria-label'),
  f: li.classList.contains('f'), mine: li.classList.contains('mine') })));
const zl = async p => (await table(p)).map((r, i) => r.gp || r.small ? (i + 1) + (r.gp ? '+' : '') + (r.small ? ':' + r.small : '') : '').filter(Boolean).join(' ');   // the gaps and the small words, by place
const words = p => p.evaluate(() => { const b = document.getElementById('mp-btns'); return b.hidden ? '' : [...b.children].map(x => x.textContent + (x.classList.contains('on') ? '*' : '')).join('|'); });

{   // the full table: 18 rows of 13 cells, the movement, the zones, the form, the followed club
  const { p, ctx, errors } = await open('teams=' + ID(6));
  const t = await table(p);
  check('18 rows, each of 13 cells (rank, movement, crest, club, P W D L GF GA GD Pts, the last five), in the file\'s order with the Arabic names',
    t.length === 18 && t.every(r => r.cells === 13) && t[0].name === 'الهلال' && t[17].name === 'النجمة' && /^١ /.test(t[0].text), JSON.stringify(t.slice(0, 2)) + errors.join('|'));
  check('the column heads: النادي لعب فاز تعادل خسر له عليه الفارق نقاط آخر خمس', await p.evaluate(() => document.querySelector('ul.mpt li.th').innerText.replace(/\s+/g, ' ').trim())
    === 'النادي لعب فاز تعادل خسر له عليه الفارق نقاط آخر خمس', await p.evaluate(() => document.querySelector('ul.mpt li.th').innerText));
  check('movement as the file says: «+١» green, «+٢», «−٢» red, nothing for a club that did not move or without mv', t[2].mv === '+١' && /up/.test(t[2].mvc) && t[5].mv === '+٢' && t[7].mv === '−٢' && /dn/.test(t[7].mvc)
    && t[0].mv === '' && t[17].mv === '', JSON.stringify(t.map(r => r.mv)));
  check('zones only from the file: a gap before each and its small word beside its first club, a gap after one that ends, no line',
    (await zl(p)) === '1:دوري أبطال آسيا للنخبة 4+:دوري أبطال آسيا ٢ 5+ 16+:منطقة الهبوط', await zl(p));
  check('the form: five boxes with ف ت خ (the default since 1 Dec), newest first, a text for TalkBack', JSON.stringify(t[0].form) === JSON.stringify(['fbox fbl w', 'fbox fbl w', 'fbox fbl d', 'fbox fbl l', 'fbox fbl w'])
    && t[0].say === 'آخر خمس مباريات: فوز، فوز، تعادل، خسارة، فوز', JSON.stringify([t[0].form, t[0].say]));
  const order = await p.evaluate(() => { const li = document.querySelectorAll('ul.mpt li.tr')[0], pt = li.querySelector('.pt').getBoundingClientRect(), d = [...li.querySelectorAll('.fo i')].map(i => i.getBoundingClientRect());
    return [Math.abs(d[0].right - pt.left), Math.abs(d[4].right - pt.left)]; });
  check('…the newest dot is the one next to the points', order[0] < order[1], JSON.stringify(order));
  check('the followed club\'s row: bold, and the table opens with the focus on it', t[6].mine && t[6].f && t.filter(r => r.mine).length === 1, JSON.stringify(t[6]));
  check('no live game, no home and away counts: no words over the table', (await words(p)) === '', await words(p));
  check('▼ walks the clubs only', await p.evaluate(() => MP.rows.length === 18 && MP.rows.every(x => x.tr)));
  // 4.4 (phase d) OK on a row: the club's quick view; its «صفحة النادي» is the club's page
  const key = k => p.evaluate(k => { dispatchEvent(new KeyboardEvent('keydown', { key: k })); }, k);
  await p.evaluate(() => { MP.zone = 'rows'; MP.r = 6; mpRender(); });
  await key('Enter');
  const qv = await p.evaluate(() => { const q = document.getElementById('mp-qv'); return [!q.hidden, q.querySelector('h3').textContent, q.querySelector('.qs').textContent, q.querySelector('.qc').textContent,
    [...q.querySelectorAll('.qb button')].map(b => b.textContent + (b.classList.contains('f') ? '*' : '')).join('|'), MP.view.k, document.querySelector('ul.mpt li.sl .nm span').textContent]; });
  check('OK on row 7: the club\'s quick view (its place, points, played; W D L GF GA; «صفحة النادي» lit), the table still there, its row the bright one',
    qv[0] && qv[1] === 'الاتفاق' && qv[2] === 'المركز ٧، ٢٢ نقطة، لعب ١١' && qv[3] === 'فاز ٦، تعادل ١، خسر ٤، له ٢٤، عليه ١٤' && qv[4] === 'صفحة النادي*|المواجهات|شيل من فرقي'
    && qv[5] === 'league' && qv[6] === 'الاتفاق', JSON.stringify(qv));
  await key('ArrowDown');
  const down = await p.evaluate(() => document.querySelector('#mp-qv h3').textContent + '|' + document.querySelector('ul.mpt li.sl .nm span').textContent);
  check('▼ in the quick view: the club below (the table\'s bright row moves with it)', down === 'الشباب|الشباب', down);
  await key('ArrowUp');
  const fwd = await p.evaluate(() => Dir_rtl() ? 'ArrowLeft' : 'ArrowRight');
  await key(fwd);
  check('◀ ▶ walk the buttons', await p.evaluate(() => document.querySelector('#mp-qv .qb button.f').dataset.k === 'h2h'));
  check('no button text cut or ending in «…»', await p.evaluate(() => [...document.querySelectorAll('#mp-qv .qb button')].every(b => b.scrollWidth <= b.clientWidth + 1)));
  const fb = await p.evaluate(() => { const cs = getComputedStyle(document.querySelector('#mp-qv .qb button.f')); return [cs.outlineStyle, cs.transform, cs.boxShadow, cs.backgroundColor]; });
  check('a lit button is a solid block: no outline, no shadow, nothing grows', JSON.stringify(fb.slice(0, 3)) === '["none","none","none"]' && /^rgb\(/.test(fb[3]), JSON.stringify(fb));
  const b1 = await p.evaluate(() => [mpBack(), document.getElementById('mp-qv').hidden, MP.view.k]);
  check('رجوع: the quick view closes first (the table stays)', JSON.stringify(b1) === '["closed",true,"league"]', JSON.stringify(b1));
  await key('Enter'); await key(await p.evaluate(() => Dir_rtl() ? 'ArrowRight' : 'ArrowLeft')); await key('Enter');
  const opened = await p.evaluate(() => MP.view.k + ':' + MP.view.id);
  check('OK on «صفحة النادي»: that club\'s page', opened === 'club:' + ID(6), opened);
  check('no script error', !errors.length, errors.join('|'));
  await ctx.close();
}
for (const hash of ['', 'formstyle=boxes', 'formstyle=boxes-letters', 'pagedark=1']) {   // the owner's rule (24 Dec): the focus is a solid block, never an outline, a line, a shadow or a scale
  const { p, ctx } = await open('teams=' + ID(6) + '&' + hash, { live: true });
  const r = await p.evaluate(() => ['ul.mpt li.f', '#mp-btns button.f'].map((q, k) => {
    if (k) { MP.zone = 'btns'; mpRender(); }
    const cs = getComputedStyle(document.querySelector('#mp ' + q));
    return { outline: cs.outlineStyle, border: ['Top', 'Right', 'Bottom', 'Left'].some(k => parseFloat(cs['border' + k + 'Width']) > 0), shadow: cs.boxShadow, scale: cs.transform, solid: /^rgb\(/.test(cs.backgroundColor) };
  }));
  check(`focus on a table row and on the words over it (${hash || 'dots'}): a solid block, no outline, border, shadow or scale`, r.every(x => x.outline === 'none' && !x.border && x.shadow === 'none' && x.scale === 'none' && x.solid), JSON.stringify(r));
  await ctx.close();
}
{   // R-977 large rows that scroll (the owner: «no need to show all the 18 at once»), and its keys: words, words over the table, clubs
  const { p, ctx } = await open('teams=' + ID(0), { live: true });
  const st = () => p.evaluate(() => MP.zone + ':' + MP.r);
  const seen = r => p.evaluate(r => { MP.zone = 'rows'; MP.r = r; mpRender(); const l = document.getElementById('mp-list').getBoundingClientRect(), th = document.querySelector('ul.mpt li.th').getBoundingClientRect();
    const on = [...document.querySelectorAll('ul.mpt li.tr')].filter(li => getComputedStyle(li).visibility === 'visible'), b = on.map(li => li.getBoundingClientRect());
    return { n: on.map(li => +li.dataset.r), whole: b.every(x => x.top >= th.bottom - 1 && x.bottom <= l.bottom + 1), h: Math.min(...b.map(x => x.height)), px: parseFloat(getComputedStyle(on[0].querySelector('.nm span')).fontSize), head: th.top >= l.top - 1 && th.bottom < b[0].top + 2, more: document.getElementById('mp').classList.contains('mo') }; }, r);
  const first = await seen(0), mid = await seen(9), end = await seen(17), back = await seen(3);
  check('the first club: rows of at least 70 px and letters of 36, about ten in sight, a sign that there are more', first.n[0] === 0 && first.n.length >= 9 && first.n.length <= 11 && first.h >= 69 && first.px >= 35.9 && first.whole && first.more, JSON.stringify(first));
  check('going down: the column heads stay on top, the club before and the one after stay in sight', mid.head && mid.whole && mid.n.includes(8) && mid.n.includes(10) && mid.n[0] > 0, JSON.stringify(mid));
  check('the last club: whole, at the end, no sign of more; and up again the club before is in sight', end.head && end.whole && end.n[end.n.length - 1] === 17 && !end.more && back.n.includes(2) && back.whole, JSON.stringify([end, back]));
  await seen(0);
  await p.evaluate(() => { MP.zone = 'days'; mpRender(); });
  await p.keyboard.press('ArrowDown'); const k1 = await st();
  await p.keyboard.press('ArrowDown'); const k2 = await st();
  await p.keyboard.press('ArrowUp'); const k3 = await st();
  await p.keyboard.press('ArrowUp'); const k4 = await st();
  check('▼ from the words to the table\'s words, ▼ to the first club, ▲ ▲ the same way back', [k1, k2, k3, k4].map(x => x.split(':')[0]).join() === 'btns,rows,btns,days', [k1, k2, k3, k4].join());
  const b = await p.evaluate(() => [mpBack(), !!MP.view]);
  check('رجوع: the view goes in one press', JSON.stringify(b) === '["closed",false]', JSON.stringify(b));
  await ctx.close();
}
{   // the live toggle
  const { p, ctx, errors } = await open('teams=' + ID(0), { live: true });
  check('a live game of the league: the words «الكل» and «مع المباريات الجارية», «الكل» chosen (the file)', (await words(p)) === 'الكل*|مع المباريات الجارية', (await words(p)) + errors.join('|'));
  const turn = async k => { await p.evaluate(() => { MP.zone = 'btns'; mpRender(); }); await p.keyboard.press(k); await p.waitForTimeout(120); };
  const before = await table(p);
  check('…off: the file as it is (نيوم 9th on 20, الفتح 10th on 19)', before[8].name === 'نيوم' && before[8].pts === '٢٠' && before[9].name === 'الفتح', JSON.stringify(before.slice(8, 10).map(r => [r.name, r.pts])));
  await turn('ArrowLeft');
  const on = await table(p);
  const k = on.findIndex(r => r.name === 'الفتح'), n = on.findIndex(r => r.name === 'نيوم');
  check('…on: الفتح +3 (22, red, the minute after the name) goes above نيوم (20, still in its game, red), sorted again', k < n && on[k].pts === '٢٢' && on[n].pts === '٢٠'
    && /٣٤/.test(on[k].text) && on.filter(r => /ptl/.test(r.text) || false).length === 0, JSON.stringify(on.slice(6, 11).map(r => [r.name, r.pts, r.text.slice(0, 30)])));
  check('…the provisional points in red', await p.evaluate(() => document.querySelectorAll('ul.mpt li.tr .pt.ptl').length === 2));
  check('…nothing written back: the file still says 19 and 20', await p.evaluate(() => { const f = ARCH_C[ARCH_BASE + 'sports/4668.json'].j; return f.table[9].pts === 19 && f.table[8].pts === 20; }));
  await turn('ArrowRight');
  const off = await table(p);
  check('…off again: the file', off[8].name === 'نيوم' && off[9].name === 'الفتح' && off[9].pts === '١٩', JSON.stringify(off.slice(8, 10).map(r => [r.name, r.pts])));
  check('no script error', !errors.length, errors.join('|'));
  await ctx.close();
}
{   // 4.4 «على أرضه» / «خارج أرضه»: the file's hm / aw per row; ◀ ▶ on the words turn the table at once
  const HA = TABLE.map((r, i) => Object.assign({}, r, { hm: i === 17 ? [6, 6, 0, 0, 15, 2, 18] : [6, 3, 1, 2, 10, 8, 10 - (i % 5)], aw: [5, 1, 0, 4, 4, 9, 3] }));
  const { p, ctx, errors } = await open('teams=' + ID(0), { files: { 'sports/4668.json': Object.assign({}, SPORTS, { table: HA }) } });
  const tg = () => words(p);
  check('a file with home and away counts: the words «الكل» «على أرضه» «خارج أرضه» (no live game: no «مع المباريات الجارية»)', (await tg()) === 'الكل*|على أرضه|خارج أرضه', (await tg()) + errors.join('|'));
  const step = async (k = 'ArrowLeft') => { await p.evaluate(() => { MP.zone = 'btns'; mpRender(); }); await p.keyboard.press(k); await p.waitForTimeout(120); };
  await step();
  const h = await table(p);
  check('◀: «على أرضه»: the home counts, sorted again (النجمة, 18 home points, first), no form, no movement, no zones',
    (await tg()) === 'الكل|على أرضه*|خارج أرضه' && h[0].name === 'النجمة' && h[0].pts === '١٨' && /^١ /.test(h[0].text) && h.every(r => !r.form.length && r.mv === '')
    && (await zl(p)) === '', JSON.stringify(h.slice(0, 2)));
  await step();
  const a = await table(p);
  check('◀ again: «خارج أرضه»: the away counts (every club 3 points here, then by goal difference and goals)', (await tg()) === 'الكل|على أرضه|خارج أرضه*' && a.every(r => r.pts === '٣'), JSON.stringify(a.slice(0, 2)));
  await step('ArrowRight'); await step('ArrowRight');
  const b = await table(p);
  check('▶ ▶: back to «الكل», the file as it is with its form, movement and zones', (await tg()) === 'الكل*|على أرضه|خارج أرضه' && b[0].name === 'الهلال' && b[0].form.length === 5 && (await zl(p)).includes('الهبوط'), (await tg()));
  check('no script error', !errors.length, errors.join('|'));
  await ctx.close();
}
for (const [style, cls, n] of [['dots', 'fdot w', ''], ['boxes', 'fbox w', ''], ['boxes-letters', 'fbox fbl w', 'ف']]) {   // «شكل آخر المباريات»
  const { p, ctx } = await open('formstyle=' + style + '&teams=' + ID(0));
  const t = await table(p);
  check(`formstyle=${style}: ${cls}, newest first${n ? ', the letters ف ت خ' : ''}`, t[0].form[0] === cls && t[0].form.length === 5
    && (await p.evaluate(() => document.querySelector('ul.mpt li.tr .fo').textContent)) === (n ? 'ففتخف' : ''), JSON.stringify(t[0].form));
  await ctx.close();
}
{ const { p, ctx } = await open('formstyle=pills&teams=' + ID(0)); check('formstyle: anything else reads «dots» (an older screensaver app never sent it for dots; the new app always sends its own)', (await table(p))[0].form[0] === 'fdot w'); await ctx.close(); }
// the sizes and the safe area at 1280x720 and 960x540 in the three styles, and the large font (the whole page ×1.15 as the mockups did)
for (const [w, h] of [[1920, 1080], [1280, 720], [960, 540]]) for (const style of ['dots', 'boxes', 'boxes-letters']) for (const big of [false, true]) {
  if (big && w === 1920) continue;
  const { p, ctx, errors } = await open('formstyle=' + style + '&teams=' + ID(6), { size: [w, h] });
  if (big) await p.evaluate(() => { document.documentElement.style.setProperty('--u', (innerWidth / 1920 * 1.15) + 'px'); mpRender(); });
  await p.evaluate(() => { MP.zone = 'rows'; MP.r = 17; mpRender(); });
  const r = await p.evaluate(() => {
    const ref = parseFloat(getComputedStyle(document.querySelector('ul.mpt li.th .c')).fontSize), floor = innerWidth / 1920 * 24 - 0.5, small = [], out = [], spill = [];
    document.querySelectorAll('ul.mpt li').forEach(li => li.querySelectorAll('*').forEach(el => {
      if (!el.childElementCount && el.textContent.trim() && getComputedStyle(el).display !== 'none' && parseFloat(getComputedStyle(el).fontSize) < floor) small.push(el.className + ':' + el.textContent);
    }));
    const box = document.querySelector('#mp-list').getBoundingClientRect(), x0 = innerWidth * .05, y0 = innerHeight * .027;
    const ul = box;
    if (ul.left < x0 - 1 || ul.right > innerWidth - x0 + 1) out.push('table ' + Math.round(ul.left) + '-' + Math.round(ul.right));
    const f = document.querySelector('ul.mpt li.f').getBoundingClientRect();
    if (f.top < y0 - 1 || f.bottom > innerHeight - y0 + 1) out.push('focus ' + Math.round(f.top) + '-' + Math.round(f.bottom));
    document.querySelectorAll('ul.mpt li.tr').forEach(li => { const fo = li.querySelector('.fo'), b = fo.getBoundingClientRect();
      fo.querySelectorAll('i').forEach(i => { if (getComputedStyle(i).display === 'none') return; const c = i.getBoundingClientRect(); if (c.left < b.left - .5 || c.right > b.right + .5) spill.push(li.querySelector('.nm span').textContent); });
      if (li.scrollWidth > li.clientWidth + 1) spill.push('row ' + li.querySelector('.nm span').textContent); });
    const u = document.querySelector('ul.mpt');
    return { small: small.slice(0, 4), out, spill: spill.slice(0, 3), nga: u.classList.contains('nga'), f3: u.classList.contains('f3'), gfa: getComputedStyle(document.querySelector('ul.mpt li.tr .gfa')).display, ref, floor };
  });
  const label = `${w}x${h} ${style}${big ? ' large font' : ''}`;
  check(`${label}: no text under the rows' muted size (.mpi i), nothing outside the 5 % safe area, no form marker out of its column, no row spills`,
    !r.small.length && !r.out.length && !r.spill.length && !errors.length, JSON.stringify(r) + errors.join('|'));
  await ctx.close();
}
{   // a name longer than its room: «له / عليه» go first, then the form shows its last three; no text shrinks and no name is cut
  const long = TABLE.map((r, i) => i === 3 ? Object.assign({}, r, { ar: 'نادي الاسم الطويل جدًا الذي يملأ السطر' }) : r);
  const { p, ctx } = await open('teams=' + ID(0), { files: { 'sports/4668.json': Object.assign({}, SPORTS, { table: long }) } });
  const r = await p.evaluate(() => [document.querySelector('ul.mpt').classList.contains('nga'), getComputedStyle(document.querySelector('ul.mpt li.tr .gfa')).display, [...document.querySelectorAll('ul.mpt .nm')].every(n => n.scrollWidth <= n.clientWidth + 1), document.querySelector('ul.mpt li.tr .nm').offsetParent !== null]);
  check('a very long name: «له / عليه» go first, the name whole', r[0] && r[1] === 'none' && r[2], JSON.stringify(r));
  await ctx.close();
}
{   // a name that fills the row even then (a wider font than ours, very large letters): the words beside it go, never the name's end. Letters are added until that step is reached, whatever the font
  const { p, ctx } = await open('teams=' + ID(0));
  const r = await p.evaluate(() => { const n = document.querySelectorAll('ul.mpt li.tr .nm')[3], t = n.querySelector('span'); t.textContent = 'نادي الاسم الطويل'; if (!n.querySelector('small')) n.insertAdjacentHTML('beforeend', '<small>آسيا للنخبة</small>');
    for (let i = 0; i < 60 && !n.classList.contains('lx'); i++) { t.textContent += 'م'; mptFit(); }
    return [n.scrollWidth <= n.clientWidth + 1, n.className, getComputedStyle(n.querySelector('small')).display, t.textContent.length]; });
  check('a name that needs the whole row has it: the words beside it go, it is not cut', r[0] && /lx/.test(r[1]) && r[2] === 'none', JSON.stringify(r));
  await ctx.close();
}
{   // a past season (4.5 honours, the side's seasons) on the same rows: no movement, «البطل» after the champion
  const { p, ctx, errors } = await open('teams=' + ID(0));
  await p.waitForFunction(() => typeof SPORTS !== 'undefined' && SPORTS && SPORTS.hon, null, { timeout: 8000 }).catch(() => {});
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', season: '2025-2026' }));
  await p.waitForTimeout(700);
  const t = await table(p);
  check('a past season: the same rows, no movement, «البطل» after the champion\'s name, no words over it', t.length === 18 && t.every(r => r.mv === '') && /الهلال البطل/.test(t[0].text)
    && (await words(p)) === '', JSON.stringify(t.slice(0, 2)) + errors.join('|'));
  check('…and no zone from the current season', (await zl(p)) === '1:البطل', await zl(p));
  await ctx.close();
}
{   // the fallback when the archive has no table: TheSportsDB's lines as before (no movement, no zones invented)
  const { p, ctx } = await open('teams=' + ID(0), { files: { 'sports/4668.json': null } });
  check('no archive table: no full table drawn', !(await p.evaluate(() => !!document.querySelector('ul.mpt'))));
  await ctx.close();
}
{   // English
  const { p, ctx, errors } = await open('teams=' + ID(0), { page: 'dist/tv-en.html' });
  const h = await p.evaluate(() => [document.querySelector('ul.mpt li.th').innerText.replace(/\s+/g, ' ').trim(), document.querySelector('ul.mpt li.tr .nm small').textContent, document.querySelector('ul.mpt li.tr .fo').getAttribute('aria-label')]);
  check('the English page: the heads, a zone and the form\'s text in English', h[0] === 'Club P W D L GF GA GD Pts Last five' && h[1] === 'AFC Champions League Elite' && /^Last five games: win, win, draw/.test(h[2]), JSON.stringify(h) + errors.join('|'));
  await ctx.close();
}
{   // ---- R-1172: the crests of clubs none of the kept games shows come by themselves, on the league's home and in its table (their address is in the archive's index)
  const index = { v: 1, leagues: {}, teams: Object.fromEntries(TABLE.map((r, i) => [r.id, { en: r.n, b: 'c' + i + '.png' }])) };
  for (const tab of [undefined, 0]) {
    const { p, ctx, errors } = await open('', { files: { 'index.json': index } });
    await ctx.route(/r2\.thesportsdb\.com/, r => r.fulfill({ body: '<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8"/>', contentType: 'image/svg+xml' }));
    await p.evaluate(t => { delete ARCH_C[ARCH_BASE + 'index.json']; MP.view = null; mpGo({ k: 'league', id: '4668', ...(t === undefined ? {} : { tab: t }) }); }, tab);
    await p.waitForTimeout(700);
    const r = await p.evaluate(() => { const l = [...document.querySelectorAll('#mp-list ul.mpt li.tr, #mp-list li[data-r]')].filter(x => !x.closest('.mpg')); return [l.length, l.filter(x => x.querySelector('img.cr[src]')).length]; });
    check(`R-1172 the league's ${tab === 0 ? 'table' : 'home'}: every club has its crest, with no other page opened first (${r[0]} rows)`, r[0] >= (tab === 0 ? 18 : 5) && r[1] === r[0] && !errors.length, JSON.stringify([r, errors]));
    await ctx.close();
  }
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
console.log('all league table tests passed');
