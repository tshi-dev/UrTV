// The football home's widgets (#widget=1&football=1) and «المباريات» (#matchpage=1) in a real browser, offline, on fixed data
// (docs/PROPOSALS-NOV2.md §1): the three cards end by y 572 and the open row by 824 at 1080p, every text at least 16 px inside its box,
// the followed team first, the live minute and score, the prayer that falls in a game, the marks of assets/shared/broadcast.json only
// when a row is high, whole, verified and in season; and the matches page of R-952: the day wheel, the cards, the keys, a game's own page and its buttons.
//   node tests/football_page.test.mjs            (SHOTS=1 also writes docs/shots/football-*.png)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const NOW = Date.parse('2026-11-04T04:13:00Z');   // 7:13 in Riyadh, a Wednesday
const badge = n => `https://r2.thesportsdb.com/images/media/team/badge/${n}.png`;
const ev = (id, home, hid, away, aid, iso, extra = {}) => ({ idEvent: id, idLeague: '4668', idHomeTeam: hid, idAwayTeam: aid, strHomeTeam: home,
  strAwayTeam: away, strStatus: 'NS', strTimestamp: iso, dateEvent: iso.slice(0, 10), strTime: iso.slice(11), strSport: 'Soccer',
  strSeason: '2026-2027', intRound: '13', strHomeTeamBadge: badge('h' + id), strAwayTeamBadge: badge('a' + id), ...extra });
const LEAGUE = { league: 'Saudi-Arabian Pro League', id: '4668', updated: '2026-11-04T04:10:00Z', events: [
  ev('1', 'Al-Hilal', '136013', 'Al-Ettifaq', '136020', '2026-11-04T03:30:00', { strStatus: '2H', intHomeScore: '2', intAwayScore: '1', strProgress: '67' }),
  ev('2', 'Al-Ahli', '137721', 'Al-Taawoun', '136012', '2026-11-04T17:00:00', { strVenue: 'King Abdullah Sports City' }),
  ev('3', 'Al-Fateh', '136011', 'Al-Riyadh', '147445', '2026-11-04T14:10:00'),
  ev('4', 'Al-Nassr', '136014', 'Al-Qadsiah', '136016', '2026-11-04T18:00:00'),
  ev('5', 'Al-Ittihad', '136015', 'Al-Shabab', '136017', '2026-11-05T18:00:00'),
] };
const ROWS = [{ idLeague: '4668', competition: 'Saudi Pro League', ar: 'ثمانية', en: 'Thmanyah', detail_ar: 'ثمانية، أو تطبيق ثمانية', detail_en: 'Thmanyah, or the Thmanyah app',
  from: '2025-26', until: '2030-31', source: 'https://example.org/source', confidence: 'high', whole: true, verified: '2026-11-04', app: ['com.thmanyah.shasha.tv', 'com.thmanyah.shasha'] }];

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
let TOUR_ASKED = 0;   // how many times a page asked for leagues/tournaments.json
async function open(hash, { file = 'tv.html', rows = null, width = 1920, height = 832, epl = false, tour = null } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url();
    const js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u);   // the pages' drawing is in dist/sports.js (the test's browser reads no file: XHR, the TV's WebView does)
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.includes('/data-leagues/leagues/saudi-arabian-pro-league.json')) return r.fulfill({ json: LEAGUE, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.includes('/data-leagues/leagues/tournaments.json')) { TOUR_ASKED++; return new Promise(res => setTimeout(res, (tour && tour.delay) || 0)).then(() => tour ? r.fulfill({ json: tour, headers: { 'Access-Control-Allow-Origin': '*' } }) : r.fulfill({ status: 404, body: '' })); }
    if (epl && u.includes('eventsnextleague.php?id=4328')) return r.fulfill({ json: { events: [ev('901', 'Arsenal', '133604', 'Chelsea', '133610', '2026-11-04T19:00:00', { idLeague: '4328', strLeague: 'English Premier League' }),
      ev('902', 'Everton', '133615', 'Fulham', '133600', '2026-11-05T17:00:00', { idLeague: '4328', strLeague: 'English Premier League' })] }, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (epl && u.includes('eventspastleague.php')) return r.fulfill({ json: { results: null }, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.includes('eventsnext.php') || u.includes('eventslast.php')) return r.fulfill({ json: { events: null, results: null }, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.includes('api.open-meteo.com')) return r.fulfill({ json: { current: { temperature_2m: 28, apparent_temperature: 30, relative_humidity_2m: 18, wind_speed_10m: 12, weather_code: 0, is_day: 1 } }, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.includes('/badge/')) return r.fulfill({ path: path.join(ROOT, 'android/app/src/main/res/mipmap-xhdpi/ic_launcher.png') }).catch(() => r.abort());
    return r.abort();
  });
  const p = (await ctx.route(/\/assets\/fonts\/[^/]*$/, r => r.fulfill({ path: path.join(ROOT, 'assets/fonts', r.request().url().split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => r.abort())), await ctx.newPage());
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(NOW);
  if (rows) await p.addInitScript(r => { window.__rows = r; }, rows);
  await p.goto('file://' + path.join(ROOT, 'dist', file) + '#' + hash + '&gap=0');
  if (rows) await p.evaluate(r => { BROADCAST.length = 0; r.forEach(x => BROADCAST.push(x)); }, rows);
  await p.waitForTimeout(900);
  return { p, ctx, errors };
}
const box = (p, sel) => p.evaluate(s => { const b = document.querySelector(s).getBoundingClientRect(); return { l: b.left, t: b.top, r: b.right, b: b.bottom, w: b.width, h: b.height }; }, sel);
// every text node's box inside its card, at least `pad` px from the card's edges
const crowded = (p, card, pad) => p.evaluate(([sel, pad]) => {
  const out = [];
  document.querySelectorAll(sel).forEach(c => {
    const b = c.getBoundingClientRect(), w = document.createTreeWalker(c, NodeFilter.SHOW_TEXT);
    for (let n; (n = w.nextNode());) {
      if (!n.textContent.trim()) continue;
      const r = document.createRange(); r.selectNodeContents(n);
      for (const t of r.getClientRects()) if (t.width && (t.left < b.left + pad - .5 || t.right > b.right - pad + .5 || t.top < b.top + pad * .5 - .5 || t.bottom > b.bottom - pad * .5 + .5))
        out.push(n.textContent.trim().slice(0, 20));
    }
  });
  return out;
}, [card, pad]);

// SHOTS=1: the pictures in docs/shots; the home's widgets over one of our photos (the launcher draws the photo, the clock and the tray)
const shot = async (p, name) => {
  if (!process.env.SHOTS) return;
  if (name.startsWith('football-home')) await p.addStyleTag({ content: `html.fb body{background:url("file://${path.join(ROOT, 'assets/backgrounds/LAj90eAXOZA.jpg')}") center/cover}` });
  await p.waitForTimeout(400);
  await p.screenshot({ path: path.join(ROOT, 'docs/shots', name) });
};

// The geometry of the home widget's match line (.fln): the × (or the score) is the shared axis; the time is a column at the row's start;
// 24 px between a crest and its name, 32 px between the names and the ×; crests 40 px, centred with the text. Measured in the page, in px at the page's own unit.
const lineGeo = async (p, sel) => p.evaluate(sel => {
  const u = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--u')) || 1;
  const near = (a, b) => Math.min(Math.abs(a.left - b.right), Math.abs(b.left - a.right));
  const rtl = getComputedStyle(document.documentElement).direction === 'rtl';
  return { u, rtl, rows: [...document.querySelectorAll(sel)].filter(r => r.offsetParent).map(r => {
    const q = c => r.querySelector(c), R = e => e.getBoundingClientRect(), mid = R(q('.fx, .fsc')), w = R(q('.mlw')), rr = R(r);
    const hn = R(q('.mlh .nm')), an = R(q('.mla .nm')), hc = R(q('.mlh .cr, .mlh .crgap')), ac = R(q('.mla .cr, .mla .crgap'));
    return { axis: (mid.left + mid.right) / 2, midGapHome: near(hn, mid), midGapAway: near(an, mid), crHome: near(hc, hn), crAway: near(ac, an), crW: [hc.width, hc.height, ac.width, ac.height],
      timeEdge: rtl ? rr.right - w.right : w.left - rr.left, timeY: (w.top + w.bottom) / 2, midY: (mid.top + mid.bottom) / 2, hcY: (hc.top + hc.bottom) / 2, hnY: (hn.top + hn.bottom) / 2,
      homeToward: rtl ? hn.left - hc.left : hc.right - hn.right, rowH: rr.height, textInset: Math.min(...[...r.querySelectorAll('.nm,.mlw')].map(e => Math.min(R(e).left - rr.left, rr.right - R(e).right))) };
  }) };
}, sel);
const checkLineGeo = (label, g, sel) => {
  const u = g.u, same = (xs, tol = 1.5) => Math.max(...xs) - Math.min(...xs) <= tol;
  check(`${label}: rows found`, g.rows.length >= 2, g.rows.length);
  check(`${label}: the × (or the score) is one axis for every row`, same(g.rows.map(r => r.axis)), JSON.stringify(g.rows.map(r => r.axis)));
  check(`${label}: 32 px between the names and the ×, both sides`, g.rows.every(r => Math.abs(r.midGapHome - 32 * u) <= 1.5 && Math.abs(r.midGapAway - 32 * u) <= 1.5), JSON.stringify(g.rows.map(r => [r.midGapHome, r.midGapAway])));
  check(`${label}: 24 px between a crest and its name`, g.rows.every(r => Math.abs(r.crHome - 24 * u) <= 1.5 && Math.abs(r.crAway - 24 * u) <= 1.5), JSON.stringify(g.rows.map(r => [r.crHome, r.crAway])));
  check(`${label}: crests 40 px, the same on both sides`, g.rows.every(r => r.crW.every(x => Math.abs(x - 40 * u) <= 1)), JSON.stringify(g.rows.map(r => r.crW)));
  check(`${label}: the time is a column at the row's start (same edge in every row), centred with the line`, same(g.rows.map(r => r.timeEdge)) && g.rows.every(r => Math.abs(r.timeY - r.midY) <= 3 && Math.abs(r.hcY - r.hnY) <= 3), JSON.stringify(g.rows.map(r => [r.timeEdge, r.timeY, r.midY])));
};

// The geometry of the matches page's cards (.mpg, R-952): three equal columns, the two clubs under each other: crests of one size on one axis, names on one axis, scores on one axis at the far side;
// every text 16 px or more from the card's edges, no text cut
const checkCards = async (label, p) => {
  const g = await p.evaluate(() => {
    const u = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--u')) || 1, rtl = getComputedStyle(document.documentElement).direction === 'rtl', R = e => e.getBoundingClientRect();
    return { u, cards: [...document.querySelectorAll('#mp-list .mpg')].map(c => { const b = R(c), from = e => Math.round((rtl ? b.right - R(e).right : R(e).left - b.left) / u), at = q => [...c.querySelectorAll(q)];
      return { w: Math.round(b.width / u), h: b.height, x: b.left, y: b.top, cr: at('.mtm .cr').map(from), crw: at('.mtm .cr').map(e => Math.round(R(e).width / u) + 'x' + Math.round(R(e).height / u)), nm: at('.mtm .nm').map(from),
        sc: at('.mtm em').map(e => Math.round((rtl ? R(e).left - b.left : b.right - R(e).right) / u)), cut: at('*').filter(e => e.scrollWidth > e.clientWidth + 1 && e.clientWidth && getComputedStyle(e).display !== 'inline').map(e => e.textContent.trim()) }; }) };
  });
  const one = xs => new Set(xs).size <= 1, all = k => g.cards.reduce((a, c) => a.concat(c[k]), []);
  check(`${label}: cards found, one width`, g.cards.length >= 2 && one(g.cards.map(c => c.w)), JSON.stringify(g.cards.map(c => c.w)));
  check(`${label}: the crests one size, on one axis`, one(all('cr')) && one(all('crw')) && all('cr').length === g.cards.length * 2, JSON.stringify([all('cr'), all('crw')]));
  check(`${label}: the names on one axis beside them, the scores on one axis at the far side`, one(all('nm')) && one(all('sc')) && all('nm')[0] > all('cr')[0], JSON.stringify([all('nm'), all('sc')]));
  check(`${label}: nothing cut in a card`, !all('cut').length, all('cut').join(' | '));
  check(`${label}: text at least 16 px inside the cards`, !(await crowded(p, '#mp-list .mpg', 16)).length, (await crowded(p, '#mp-list .mpg', 16)).join(' | '));
};
const wheel = p => p.$$eval('#mp-btns.st button', l => l.map(x => x.textContent));

// ---- the football home
{
  const sp = 'city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&widget=1&football=1';
  const { p, ctx, errors } = await open(sp, { rows: ROWS });
  await p.evaluate(() => fbTop(216));
  await p.waitForTimeout(200);
  check('football home: no script error', !errors.length, errors.join(' | '));
  const k = 1920 / 1920;
  for (const id of ['fb-wx', 'fb-pr', 'fb-mt']) {
    const b = await box(p, '#' + id);
    check(`football home: ${id} ends by y 572 (the favourites' name needs up to 728)`, b.b <= 572 * k + .5, JSON.stringify(b));
    check(`football home: ${id} inside the safe sides (120 to 1800)`, b.l >= 120 - .5 && b.r <= 1800 + .5, JSON.stringify(b));
  }
  const wx = await box(p, '#fb-wx'), pr = await box(p, '#fb-pr'), mt = await box(p, '#fb-mt');
  check('football home: the cards 24 px apart, the games on the right (RTL)', Math.abs(pr.l - wx.r - 24) < 1 && Math.abs(mt.l - pr.r - 24) < 1 && mt.r > pr.r, JSON.stringify([wx, pr, mt]));
  check('football home: text at least 16 px inside each card', !(await crowded(p, '.fbw .fbc', 16)).length, (await crowded(p, '.fbw .fbc', 16)).join(' | '));
  {   // step 28 (the owner's screenshots): the prayer card's last line keeps 16 px from the card's bottom edge, the rows are 40 apart by 8, the games sit centred in their card
    const g = await p.evaluate(() => {
      const r = e => e.getBoundingClientRect(), card = r(document.getElementById('fb-pr-c')), n = r(document.querySelector('.fpn')), li = [...document.querySelectorAll('#fb-pr li')].map(r);
      const mt = r(document.getElementById('fb-mt-c')), ln = [...document.querySelectorAll('#fb-mt-c .fln')].map(r);
      return { below: card.bottom - n.bottom, rowH: li[0].height, step: li[1].top - li[0].top, above: ln[0].top - mt.top, under: mt.bottom - ln[ln.length - 1].bottom };
    });
    const u = 1;
    check('football home: the prayer card\'s last line is 16+ px from its bottom edge, rows 40 high on an 8 gap', g.below >= 16 * u - .5 && Math.abs(g.rowH - 40 * u) < 1 && Math.abs(g.step - 48 * u) < 1, JSON.stringify(g));
    check('football home: the games are centred in their card (the gap above the first = the gap under the last)', Math.abs(g.above - g.under) <= 2, JSON.stringify(g));
  }
  const lines = await p.$$eval('#fb-mt-c .fln', ls => ls.map(l => l.textContent));
  check('football home: three games, the followed team first, live with its score and minute', lines.length === 3 && /الهلال/.test(lines[0]) && /٢ - ١/.test(lines[0]) && /الدقيقة ٦٧/.test(lines[0]), lines.join(' / '));
  checkLineGeo('football home: the match line', await lineGeo(p, '#fb-mt-c .fln'));
  check('football home: a game during a prayer says which, in amber', await p.$$eval('#fb-mt-c .fnote', ns => ns.some(n => /المغرب/.test(n.textContent) && getComputedStyle(n).color !== 'rgb(255, 255, 255)')), lines.join(' / '));
  check('football home: the count and the source over the games', /٤ مباريات TheSportsDB/.test(await p.textContent('#fb-mt h3')), await p.textContent('#fb-mt h3'));
  check('football home: the source tiny and dim (the rule of «مصادر البيانات»: 60% of its line, half its light)', await p.evaluate(() => {
    const s = document.querySelector('#fb-mt-n .srcl'), n = document.getElementById('fb-mt-n');
    return !!s && parseFloat(getComputedStyle(s).fontSize) <= parseFloat(getComputedStyle(n).fontSize) * .61 && +getComputedStyle(s).opacity <= .5; }));
  check('football home: the weather (city, temperature, feels-like, humidity, wind)', await p.evaluate(() => { const t = document.getElementById('fb-wx').textContent; return /الرياض/.test(t) && /٢٨°/.test(t) && /٣٠°/.test(t) && /١٨/.test(t) && /١٢ كم\/س/.test(t); }), await p.textContent('#fb-wx'));
  check('football home: five prayers, the next one lit, its time left under them', await p.$$eval('#fb-pr li', l => l.length === 5 && l.filter(x => x.classList.contains('nx')).length === 1) && /بعد/.test(await p.textContent('.fpn')));
  // 4.4 rc (auto round 29: «بتوقيت الرياض» drawn over «مباريات اليوم»): the launcher measures its header with the zone line at about 354; the page
  // took at most 320, so the titles started under the line. Up to 360 is taken now, and the cards still fit: they end by 572, nothing crowded, nothing cut
  await p.evaluate(() => { const L = ['نيوكاسل يونايتد جتس', 'شانغهاي إس آي بي جي', 'كونغ آن هانوي', 'سنترال كوست مارينرز']; let k = 0;   // 4.4 rc2: the long names of round 32
    document.querySelectorAll('#fb-mt-c .fln .nm').forEach(e => { e.dataset.was = e.textContent; e.textContent = L[k++ % 4]; }); });
  for (const t of [300, 360, 420]) {   // 420: the TV's large text (font 1.3: the line under the clock ended at 395 and the titles stood on it, on every such fake TV)
    await p.evaluate(t => fbTop(t), t); await p.waitForTimeout(150);
    const g = await p.evaluate(() => ['fb-wx', 'fb-pr', 'fb-mt'].map(id => {
      const w = document.getElementById(id), c = w.querySelector('.fbc'), h = w.querySelector('h3');
      return { id, h3: h.getBoundingClientRect().top, b: w.getBoundingClientRect().bottom, cut: c.scrollHeight - c.clientHeight };
    }));
    check(`football home under a ${t} header: the titles start below it (taken as is, up to 420)`, g.every(x => x.h3 >= t - .5), JSON.stringify(g));
    check(`football home under a ${t} header: the cards end by ${t > 360 ? 632 : 572} and nothing in them is cut`, g.every(x => x.b <= (t > 360 ? 632.5 : 572.5) && x.cut <= 1), JSON.stringify(g));
    check(`football home under a ${t} header: text at least 16 px inside each card`, !(await crowded(p, '.fbw .fbc', 16)).length, (await crowded(p, '.fbw .fbc', 16)).join(' | '));
    const det = await p.evaluate(() => [getComputedStyle(document.querySelector('.fws')).display, getComputedStyle(document.querySelector('.fpn')).display, document.querySelectorAll('#fb-pr li.nx').length,
      [...document.querySelectorAll('#fb-mt-c .fln')].filter(l => getComputedStyle(l).display !== 'none').length]);
    check(`football home under a ${t} header: ${t > 300 ? 'each card drops its detail line (the weather\'s row, the time left), the next prayer still lit, two games' : 'every line shown, three games'}`,
      t > 300 ? det[0] === 'none' && det[1] === 'none' && det[2] === 1 && det[3] === 2 : det[0] !== 'none' && det[1] !== 'none' && det[3] === 3, JSON.stringify(det));
    const spill = await p.evaluate(() => [...document.querySelectorAll('#fb-mt-c .fln')].filter(l => getComputedStyle(l).display !== 'none')
      .map(l => Math.max(...[...l.querySelectorAll('*')].map(x => x.getBoundingClientRect().bottom)) - l.getBoundingClientRect().bottom));
    check(`football home under a ${t} header: two-line names never run into the next game`, spill.every(x => x <= 1), JSON.stringify(spill));
    if (t === 360) await shot(p, 'football-home-tall-header.png');
  }
  check('football home: a header taller than 420 is taken as 420 (the cards keep their room, over the opened row)', await p.evaluate(() => { fbTop(480); return FB.top === 420; }));
  await p.evaluate(() => { fbTop(216); document.querySelectorAll('#fb-mt-c .fln .nm').forEach(e => { if (e.dataset.was) e.textContent = e.dataset.was; }); }); await p.waitForTimeout(150);
  await shot(p, 'football-home.png');
  // the focus on the games: the row opens under the prayers and ends by 824, its first card ringed; ◀ ▶ move along it
  const rects = await p.evaluate(() => fbFocus('mt'));
  const row = await box(p, '#fb-row');
  check('football home: focused, the games open into a row from y 640 to 824', Math.abs(row.t - 640) < 1 && row.b <= 824.5 && row.l >= 119.5 && row.r <= 1800.5, JSON.stringify(row));
  check('football home: fbRects names the open row for the launcher\'s focus target', /mt:120\.0,640\.0,1680\.0,184\.0/.test(rects), rects);
  check('football home: the row is under the prayers and the weather (nothing overlaps)', row.t >= Math.max(wx.b, pr.b) + 24, JSON.stringify([row, wx, pr]));
  check('football home: every card of the row carries the broadcast mark of a verified, whole, in-season row', await p.$$eval('#fb-row .fmk', m => m.length === 4 && m.every(x => x.textContent === 'ثمانية')));
  check('football home: the row\'s title says they are all on that channel', /كلها على ثمانية/.test(await p.textContent('#fb-row h3')));
  check('football home: text at least 16 px inside each game card', !(await crowded(p, '#fb-row .fcd', 16)).length, (await crowded(p, '#fb-row .fcd', 16)).join(' | '));
  check('football home: the chosen game is a solid soft white block with dark ink, no ring (R-956)', await p.evaluate(() => { const c = getComputedStyle(document.querySelector('.fcd.sel')); return c.backgroundColor === 'rgb(238, 240, 242)' && c.color === 'rgb(20, 22, 26)' && c.boxShadow === 'none'; }));
  check('football home: the first card is chosen, OK gives its game', await p.evaluate(() => document.querySelector('.fcd.sel').dataset.i === '0' && fbPick() === '1'));
  check('football home: ▶▶ moves on, false at the end', await p.evaluate(() => fbMove(1) && fbMove(1) && fbMove(1) && !fbMove(1) && fbPick() === '4' && fbMove(-1)));
  await shot(p, 'football-home-widgetfocus.png');
  await p.evaluate(() => fbFocus('pr'));
  check('football home: the focus back on the prayers closes the row', await p.evaluate(() => !document.documentElement.classList.contains('fb-open') && document.getElementById('fb-pr').classList.contains('f')));
  await p.evaluate(() => fbLight(true));
  check('football home: the light look turns the ink dark', await p.evaluate(() => getComputedStyle(document.getElementById('fb')).color === 'rgb(27, 31, 29)'));
  await ctx.close();
}
// no mark unless the row is high, whole, verified and in season (and none at all with the shipped table, which has no rows yet)
for (const [why, rows] of [['the shipped table', null], ['medium confidence', [{ ...ROWS[0], confidence: 'medium' }]], ['only some games', [{ ...ROWS[0], whole: false }]],
  ['not verified', [{ ...ROWS[0], verified: '' }]], ['its season over', [{ ...ROWS[0], until: '2025-26' }]], ['no source', [{ ...ROWS[0], source: '' }]]]) {
  const { p, ctx } = await open('teams=136013&widget=1&football=1', { rows: rows || [] });
  await p.evaluate(() => { fbFocus('mt'); fbRender(); });
  check(`marks: none for ${why}`, (await p.$$('.fmk')).length === 0);
  await ctx.close();
}

// ---- a wrong score (a user's report on 4.2): the same event in three sources: the team's eventsnext copy kept as «not played», eventslast answering an older game, the league's file with the final 1-2.
// The finished copy with the score wins and the game is shown once (fresher()).
{
  const { p, ctx } = await open('teams=133739&leagues=Spanish La Liga&matchpage=1', { rows: ROWS, height: 1080 });
  await p.waitForTimeout(800);
  const got = await p.evaluate(() => {
    const mk = extra => Object.assign({ idEvent: '2506279', idLeague: '4335', idHomeTeam: '133729', idAwayTeam: '133739', strHomeTeam: 'Atletico Madrid', strAwayTeam: 'Barcelona', strTimestamp: '2026-11-03T20:00:00', dateEvent: '2026-11-03', strTime: '20:00:00', strSport: 'Soccer' }, extra);
    MATCHES['133739'] = mk({ strStatus: 'NS' });
    RESULTS['133739'] = [mk({ idEvent: '999', strStatus: 'FT', intHomeScore: '0', intAwayScore: '0', strTimestamp: '2026-10-20T20:00:00', dateEvent: '2026-10-20' })];
    LEAGUE_DATA['Spanish La Liga'] = { updated: new Date().toISOString(), events: [mk({ strStatus: 'FT', intHomeScore: '1', intAwayScore: '2' })] };
    return matchEvents().filter(e => e.idEvent === '2506279').map(e => [e.strStatus, e.intHomeScore, e.intAwayScore]);
  });
  check('score: one event in three sources (stale «not played» copy, an older game from eventslast, the league\'s final 1-2): shown once, as the final with its score', JSON.stringify(got) === '[["FT","1","2"]]', JSON.stringify(got));
  await ctx.close();
}
// ---- 4.3.2 «فرقي», a report: three followed teams, the page showed one team's games. The chain was read end to end (Prefs.teams -> fragment &teams= -> the page's CONFIG.teamIds
// -> matchEvents -> «فرقك» in mpGroups) and carries every team; not reproduced. Pinned here: a team the server refused the first time arrives with the retry (20 s later),
// and the page of the games is drawn with it (renderPanel draws it after every run of loadMatches), three more games than the first run had.
{
  const { p, ctx } = await open('teams=136013,136137,136020&matchpage=1', { rows: ROWS, height: 1080 });
  await p.waitForSelector('#mp-list', { timeout: 15000 }).catch(() => {});
  await p.waitForTimeout(500);
  const before = await p.$$eval('#mp-list .mpg', r => r.length);   // the first run: the server gave nothing for these teams
  const GAME = { '136013': ['Al-Hilal', '136011', 'Al-Fateh'], '136137': ['Al-Nassr', '136017', 'Al-Shabab'], '136020': ['Al-Ettifaq', '147445', 'Al-Riyadh'] };
  await ctx.route(/eventsnext\.php\?id=\d+/, r => {   // the retry: now it answers, a game for each team
    const id = r.request().url().match(/id=(\d+)/)[1], g = GAME[id];
    return r.fulfill({ json: { events: g ? [ev('70' + id.slice(-2), g[0], id, g[2], g[1], '2026-11-04T17:00:00')] : null }, headers: { 'Access-Control-Allow-Origin': '*' } });
  });
  const after = await p.evaluate(async () => { await loadMatches(); return document.querySelectorAll('#mp-list .mpg').length; });   // no mpRender() by hand
  check('«المباريات» is drawn again when a run of loadMatches ends: the games of all three followed teams are on the page (three more than the first run had)', after === before + 3, [before, after]);
  await ctx.close();
}
// ---- 4.3.1 «البطولات الكبرى»: leagues/tournaments.json, one request, after the person's own rows; the 36 h rule; off = no request; unticked ones left out; the card's cap
const tev = (id, home, hid, away, aid, iso, lid, extra = {}) => ev(id, home, hid, away, aid, iso, { idLeague: lid, strLeague: 'UEFA Nations League', intRound: '', ...extra });
const TOUR = { updated: '2026-11-04T03:00:00Z', names: { '4490': 'دوري الأمم الأوروبية', '4480': 'دوري أبطال أوروبا' }, events: [
  tev('801', 'France', '134000', 'Italy', '134001', '2026-11-04T19:45:00', '4490'), tev('802', 'Spain', '134002', 'Germany', '134003', '2026-11-04T19:45:00', '4490'),
  tev('803', 'Portugal', '134004', 'Croatia', '134005', '2026-11-04T19:45:00', '4490'), tev('804', 'England', '134006', 'Belgium', '134007', '2026-11-04T19:45:00', '4490'),
  tev('805', 'Real Madrid', '134008', 'Inter', '134009', '2026-11-04T20:00:00', '4480', { strLeague: 'UEFA Champions League' }),
  tev('1', 'Al-Hilal', '136013', 'Al-Ettifaq', '136020', '2026-11-04T03:30:00', '4490') ] };   // the last is a game the Saudi league file has too: never twice
{
  const { p, ctx, errors } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&tour=1', { rows: ROWS, height: 1080, tour: TOUR });
  await p.waitForSelector('#mp-list section h2', { timeout: 20000 }).catch(() => {});
  await p.waitForFunction(() => document.querySelectorAll('#mp-list section[data-g="more"] .mpg').length >= 5, null, { timeout: 15000 }).catch(() => {});
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  check('tournaments: no script error', !errors.length, errors.join(' | '));
  check('tournaments: «فرقك» and the Saudi league exactly as before, then ONE section «مباريات اليوم وبكرة» (no group per tournament)', heads[0] === 'فرقك' && heads[1] === 'دوري روشن الجولة ١٣' && heads[2] === 'مباريات اليوم وبكرة' && heads.length === 3, heads.join(','));
  const list = await p.textContent('#mp-list');
  const more = await p.$$eval('#mp-list section[data-g="more"] .mpg', r => r.length);
  check('tournaments: the section holds the Nations League games and the Champions League game (5), and the game the league file has is not shown twice', more === 5 && (list.match(/الهلال/g) || []).length === 1, more);
  check('tournaments: one request for the file', TOUR_ASKED >= 1 && TOUR_ASKED <= 2, TOUR_ASKED);
  await shot(p, 'football-matches-tournaments.png');
  await ctx.close();
}
{
  const before = TOUR_ASKED;
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1', { rows: ROWS, height: 1080, tour: TOUR });
  await p.waitForTimeout(1500);
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  check('tournaments: the switch off loads nothing extra (no request) and shows no tournament', TOUR_ASKED === before && !heads.some(h => /الأمم الأوروبية|أبطال أوروبا/.test(h)) && (await p.$$eval('#mp-list section[data-g="more"] .mpg', r => r.length)) === 0, heads.join(',') + ' ' + (TOUR_ASKED - before));
  await ctx.close();
}
{
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&tour=1&tourx=4490', { rows: ROWS, height: 1080, tour: TOUR });
  await p.waitForSelector('#mp-list section[data-g="more"] .mpg', { state: 'attached', timeout: 15000 }).catch(() => {});
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  const left = await p.$$eval('#mp-list section[data-g="more"] .mpg', r => r.length);
  check('tournaments: one unticked one by one (tourx) is left out, the others stay', left === 1, left);
  await ctx.close();
}
{
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&tour=1', { rows: ROWS, height: 1080, tour: { ...TOUR, updated: '2026-11-02T10:00:00Z' } });
  await p.waitForTimeout(1500);
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  check('tournaments: a file older than 36 h shows nothing', (await p.$$eval('#mp-list section[data-g="more"] .mpg', r => r.length)) === 0, heads.join(','));
  await ctx.close();
}
{
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&widget=1&football=1&tour=1', { rows: ROWS, height: 1080, tour: TOUR });
  await p.waitForTimeout(2500);
  const rows = await p.evaluate(() => { try { return matchRows({}).length; } catch (e) { return -1; } });
  const html = await p.evaluate(() => matchRows({}).join(''));
  const tourRows = (html.match(/فرانس|سباين|بورتوجال|إنجلاند/g) || []).length;
  check('tournaments: on a card the teams\' and the leagues\' games come first and the tournaments\' come last, at most 3 rows', rows > 0 && /الهلال/.test(html) && /القادسية/.test(html) && html.indexOf('القادسية') < html.indexOf('فرانس') && tourRows === 3 && !/بلجيكا/.test(html), rows + ' ' + tourRows);
  await ctx.close();
}
{
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&tour=1', { rows: ROWS, height: 1080, tour: { ...TOUR, delay: 6000 } });
  await p.waitForSelector('#mp-list section[data-g="more"]', { timeout: 4000 }).catch(() => {});
  const line = await p.$eval('#mp-list section[data-g="more"]', x => x.textContent).catch(() => '');
  check('tournaments: until the first load answers, the section says «جاري التحميل…»', /مباريات اليوم وبكرة/.test(line) && /جاري التحميل/.test(line), line);
  await ctx.close();
}
// ---- no duplicates, ever: one game in the team's copy, the league's file and the tournaments file (another id for the same day and clubs there), and a league added after a team of it was followed
{
  const { p, ctx } = await open('teams=136013&leagues=Saudi-Arabian Pro League&matchpage=1&tour=1', { rows: ROWS, height: 1080, tour: TOUR });
  await p.waitForTimeout(1500);
  const got = await p.evaluate(() => {
    const g = (id, extra) => Object.assign({ idEvent: id, idLeague: '4668', idHomeTeam: '136013', idAwayTeam: '136020', strHomeTeam: 'Al-Hilal', strAwayTeam: 'Al-Ettifaq', strTimestamp: '2026-11-04T18:00:00', dateEvent: '2026-11-04', strTime: '18:00:00', strSport: 'Soccer', strStatus: 'NS' }, extra);
    MATCHES['136013'] = g('7001'); NEXT_LIST['136013'] = [g('7001')]; RESULTS['136013'] = [];
    LEAGUE_DATA['Saudi-Arabian Pro League'] = { updated: new Date().toISOString(), events: [g('7001')] };
    LEAGUE_DATA.tournaments = { updated: new Date().toISOString(), names: {}, events: [g('9999', { idLeague: '5649' })] };   // the same game under another id
    const all = matchEvents().filter(e => e.idHome === undefined && e.idHomeTeam === '136013' && e.idAwayTeam === '136020' && e.dateEvent === '2026-11-04');
    return { n: all.length, id: all[0] && all[0].idEvent };
  });
  check('no duplicates: one game in the team\'s copy, the league\'s file and the tournaments\' under another id: once, the team\'s copy', got.n === 1 && got.id === '7001', JSON.stringify(got));
  const cardRows = await p.evaluate(() => {
    const g = { idEvent: '5555', idLeague: '4668', idHomeTeam: '136015', idAwayTeam: '136017', strHomeTeam: 'Al-Ittihad', strAwayTeam: 'Al-Shabab', strTimestamp: '2026-11-04T18:00:00', dateEvent: '2026-11-04', strTime: '18:00:00', strSport: 'Soccer', strStatus: 'NS' };
    LEAGUE_DATA['Saudi-Arabian Pro League'].events.push(g);
    const free = leagueShow(Date.now(), new Set()).filter(x => x.ev.idEvent === '5555').length;
    const taken = leagueShow(Date.now(), new Set([evKey(Object.assign({}, g, { idEvent: '8888' }))])).filter(x => x.ev.idEvent === '5555').length;   // a team's game under another id, same day and clubs
    return [free, taken];
  });
  check('no duplicates: on a card the league\'s copy is dropped when the team\'s game (another id, same day and clubs) is already shown', cardRows[0] === 1 && cardRows[1] === 0, JSON.stringify(cardRows));
  const only = await p.evaluate(() => {
    const g = (id, extra) => Object.assign({ idEvent: id, idLeague: '5649', idHomeTeam: '136015', idAwayTeam: '136017', strHomeTeam: 'Al-Ittihad', strAwayTeam: 'Al-Shabab', strTimestamp: '2026-11-04T18:00:00', dateEvent: '2026-11-04', strTime: '18:00:00', strSport: 'Soccer', strStatus: 'NS' }, extra);
    LEAGUE_DATA['Saudi-Arabian Pro League'].events.push(g('7100', { idLeague: '4668' }));
    LEAGUE_DATA.tournaments.events.push(g('7100', { idLeague: '5649' }), g('7101'));   // the same id in two files, and the same day and clubs under another id
    return matchEvents().filter(e => e.idHomeTeam === '136015' && e.idAwayTeam === '136017').length;
  });
  check('no duplicates: a game in a league file and the tournaments file (same id, and another id for the same day and clubs) once', only === 1, only);
  await ctx.close();
}
// ---- «مباريات اليوم وبكرة»: appended after the person's own rows, only leagues not already shown
{
  const { p, ctx } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1', { rows: ROWS, height: 1080, epl: true });
  await p.waitForSelector('#mp-list section[data-g="more"]', { timeout: 20000 }).catch(() => {});
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  check('top leagues: «فرقك» and the Saudi league exactly as before, then «مباريات اليوم وبكرة» last', heads[0] === 'فرقك' && heads[1] === 'دوري روشن الجولة ١٣' && heads[2] === 'مباريات اليوم وبكرة' && heads.length === 3, heads.join(','));
  const more = await p.$eval('#mp-list section[data-g="more"]', x => x.textContent);
  check('top leagues: the section has the Premier League games of today and tomorrow (the day word on tomorrow\'s)', /آرسنال|Arsenal/.test(more) && /إيفرتون|Everton/.test(more) && /بكرة/.test(more), more);
  check('top leagues: the Saudi league is not repeated in the section', !/الهلال|الأهلي|Al-/.test(more), more);
  check('top leagues: the league\'s own rows keep their rows', await p.$$eval('#mp-list section:nth-child(2) .mpg', r => r.length === 3));
  await ctx.close();
}
// ---- «المباريات»
{
  const { p, ctx, errors } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1', { rows: ROWS, height: 1080 });
  await p.evaluate(() => mpRender());
  check('matches page: no script error', !errors.length, errors.join(' | '));
  const days = await wheel(p);
  check('matches page: the days are a wheel: yesterday, today in the middle and chosen, tomorrow and the two after it', days.length === 5 && days[0] === 'أمس' && days[1] === 'اليوم' && days[2] === 'بكرة'
    && await p.$$eval('#mp-btns.st button.on', x => x.length === 1 && x[0].textContent === 'اليوم') && await p.evaluate(() => MP.btns.length) === 7, days.join(','));
  check('matches page: the chosen day is larger and brighter than the ones beside it, and not green', await p.evaluate(() => { const on = getComputedStyle(document.querySelector('#mp-btns .on')), o = getComputedStyle(document.querySelector('#mp-btns span button')), rgb = on.color.match(/[\d.]+/g).map(Number);
    return parseFloat(on.fontSize) > parseFloat(o.fontSize) * 1.3 && on.color !== o.color && Math.max(...rgb.slice(0, 3)) - Math.min(...rgb.slice(0, 3)) < 40; }));
  check('matches page: the words on top: «اليوم» and «فرقي» (no league followed here)', (await p.$$eval('#mp-days li', l => l.map(x => x.textContent))).join() === 'اليوم,فرقي');
  const heads = await p.$$eval('#mp-list h2', h => h.map(x => x.textContent));
  check('matches page: the followed team first, then the league with its round', heads[0] === 'فرقك' && heads[1] === 'دوري روشن الجولة ١٣', heads.join(','));
  check('matches page: a live game shows its minute and score', /الدقيقة ٦٧/.test(await p.textContent('#mp-list section:first-child')) && (await p.$$eval('#mp-list section:first-child .mtm em', e => e.map(x => x.textContent).join())) === '٢,١');
  // 4.4 owner decision (1 Dec): a live game is a red dot and «مباشر», on the focused card too
  const lv = await p.evaluate(() => { const f = document.querySelector('#mp-list .mpg .mpl'); if(!f) return null; const cs = x => getComputedStyle(x), d = f.querySelector('.fld'), c = (d && cs(d).backgroundColor.match(/\d+/g).map(Number)) || [0, 0, 0];
    return { text: f.textContent, word: cs(f.querySelector('b')).color, dot: d && cs(d).backgroundColor, red: c[0] > c[1] * 1.6 && c[0] > c[2] * 1.6, round: d && cs(d).borderRadius }; });
  check('matches page: a live card says «مباشر» with a red dot, the word in the same red', lv && /^مباشر/.test(lv.text) && /الدقيقة ٦٧/.test(lv.text) && lv.red && lv.dot === lv.word && lv.round !== '0px', JSON.stringify(lv));
  check('matches page: the mark on every card of the league', await p.$$eval('#mp-list .mpg .fmk', m => m.length === 4));
  await checkCards('matches page', p);
  await shot(p, 'football-matches-page.png');
  await p.keyboard.press('ArrowDown');
  check('matches page: ▼ goes to the cards under it, the first of them', await p.$$eval('.mpg.f', x => x.length === 1 && /الفتح/.test(x[0].textContent)));
  await p.keyboard.press('ArrowLeft');
  check('matches page: ◀ walks along the cards', await p.$$eval('.mpg.f', x => x.length === 1 && /الأهلي/.test(x[0].textContent)));
  await p.keyboard.press('Enter');
  const card = await p.textContent('#mp-detail');
  check('matches page: OK opens the game\'s page: the round, the venue, the channel, the prayers', /دوري روشن الجولة ١٣/.test(card) && /مدينة الملك عبدالله الرياضية/.test(card)
    && /ثمانية، أو تطبيق ثمانية/.test(card) && /مع الصلاة/.test(card) && /تبدأ بعد وقت العشاء/.test(card), card);
  check('matches page: the game\'s buttons: remind, follow, then each club\'s page', (await p.$$eval('.mdb button', b => b.map(x => x.textContent).join('|'))) === 'ذكّرني قبلها بنصف ساعة|أضف الأهلي لفرقي|صفحة الأهلي|صفحة التعاون', await p.$$eval('.mdb button', b => b.map(x => x.textContent).join('|')));
  check('matches page: the game a bright piece of the prayers\' band, the prayers marked', await p.$$eval('.mpline .mpp', k => k.length >= 1) && (await p.$$('.mpbar')).length === 1);
  await p.evaluate(() => { window.UrtvMatches = { remind: (t, at) => (window.__rem = [t, at], true), follow: (id, n) => (window.__fol = [id, n], true) }; });
  check('matches page: the game opens with one visible focus, its first button', await p.$$eval('#mp-detail .f', b => b.length === 1 && b[0].dataset.k === 'remind'));
  check('matches page: the card\'s buttons cannot take the browser\'s own focus (tabindex -1), so there is one focus: the drawn one', await p.$$eval('.mdb button', b => b.every(x => x.getAttribute('tabindex') === '-1')));
  await p.keyboard.press('ArrowDown'); await p.keyboard.press('ArrowUp'); await p.keyboard.press('ArrowRight');
  check('matches page: ▼ ▲ ▶ from the first button: the focus stays on it', await p.$$eval('#mp-detail .f', b => b.length === 1 && b[0].dataset.k === 'remind'));
  check('matches page: the remote\'s Back closes the game and its card has the focus again', await p.evaluate(() => { const r = mpBack(); return r === 'closed' && document.getElementById('mp-detail').hidden; }) && await p.$$eval('.mpg.f', r => r.length === 1 && /الأهلي/.test(r[0].textContent)));
  await p.keyboard.press('Enter');
  await p.evaluate(() => dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', repeat: true, cancelable: true })));   // the same OK still held down
  check('matches page: the OK that opened the game, still held, adds no reminder and follows no team', await p.evaluate(() => !!MP.detail && window.__rem === undefined && window.__fol === undefined));
  await p.evaluate(() => document.querySelector('.mdb button[data-k="follow"]').focus());   // the browser\'s own focus elsewhere must not change what OK does
  await p.keyboard.press('Enter');
  const rem = await p.evaluate(() => window.__rem);
  check('matches page: «ذكّرني» hands the launcher the task and the kick-off itself (the app reminds 30 minutes ahead)', rem && /الأهلي × التعاون/.test(rem[0]) && rem[1] === Date.parse('2026-11-04T17:00:00Z'), JSON.stringify(rem));
  await p.keyboard.press('ArrowLeft');
  await p.keyboard.press('Enter');
  check('matches page: one OK on «أضف … لفرقي» only asks (nothing followed, the note says to press again)', await p.evaluate(() => window.__fol === undefined && /مرة ثانية/.test(document.getElementById('mp-note').textContent)));
  await p.keyboard.press('Enter');
  check('matches page: OK acts on exactly the focused button: after ◀ the focus is on «أضف … لفرقي» alone', await p.$$eval('.mdb button.f', b => b.length === 1 && b[0].dataset.k === 'follow'));
  check('matches page: «أضف … لفرقي» hands it the club\'s id and name', JSON.stringify(await p.evaluate(() => window.__fol)) === '["137721","Al-Ahli"]');
  check('matches page: after «أضف … لفرقي» the day on screen is kept (the new team\'s games arrive and must not move the list to another day: «فرقك» was lost, step 28b), and a Back on the open card draws nothing of it',
    await p.evaluate(() => MP.picked === true) && !errors.length, errors.join(' | '));
  {   // step 30: a quick reopen whose requests the sports server refuses (each open asks two per team) must not blank the team's games: they are kept on the TV
    const cq = await browser.newContext({ viewport: { width: 1920, height: 1080 }, timezoneId: 'Asia/Riyadh' });
    let refuse = false;
    const only = ev('99', 'Al-Hilal', '136013', 'Al-Fateh', '136011', '2026-11-05T18:00:00');   // in the team's data only, not in the league file
    await cq.route(/^https?:/, r => {
      const u = r.request().url(), h = { 'Access-Control-Allow-Origin': '*' };
      if (u.includes('/data-leagues/')) return r.fulfill({ json: LEAGUE, headers: h });
      if (u.includes('eventsnext.php')) return refuse ? r.fulfill({ status: 429, body: 'Too Many Requests', headers: h }) : r.fulfill({ json: { events: [only] }, headers: h });
      if (u.includes('eventslast.php')) return refuse ? r.fulfill({ status: 429, body: 'Too Many Requests', headers: h }) : r.fulfill({ json: { results: null }, headers: h });
      return r.abort();
    });
    const hash = 'file://' + path.join(ROOT, 'dist', 'tv.html') + '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&gap=0';
    const seen99 = async () => { const q = await cq.newPage(); await q.clock.setFixedTime(NOW); await q.goto(hash); await q.waitForTimeout(2500); const r = await q.evaluate(() => fbGames().some(e => e.idEvent === '99')); await q.close(); return r; };
    const first = await seen99();
    refuse = true;
    const second = await seen99();   // every team request answers 429
    check('matches page: a team\'s game the server stops answering for on a quick reopen is still listed (kept on the TV), as it was on the first open', first === true && second === true, JSON.stringify([first, second]));
    await cq.close();
  }
  {   // step 29: the root cause of the lost «فرقك» — the new team's own copy of the same fixture (another time, another status) used to win over the league file's copy, and the game left its day
    const { p: pf, ctx: cf, errors: ef } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1', { rows: ROWS, height: 1080 });
    await pf.evaluate(() => mpRender());
    const before = await pf.$$eval('#mp-list h2', h => h.map(x => x.textContent));
    await pf.evaluate(() => {
      const bad = { ...fbGames().find(e => e.idEvent === '1'), strStatus: 'Match Postponed', dateEvent: '2026-11-09', strTimestamp: '2026-11-09T17:00:00' };
      CONFIG.teamIds.push('136020'); MATCHES['136020'] = bad; NEXT_LIST['136020'] = [bad]; mpRender();
    });
    const after = await pf.$$eval('#mp-list h2', h => h.map(x => x.textContent));
    check('matches page: a followed team\'s own copy of a league game (another day, postponed) does not take the game, nor «فرقك», away: the league file\'s copy is the one read', before[0] === 'فرقك' && after[0] === 'فرقك' && await pf.evaluate(() => fbGames().find(e => e.idEvent === '1').dateEvent === '2026-11-04') && !ef.length, JSON.stringify([before, after, ef]));
    await cf.close();
  }
  await shot(p, 'football-matches-detail.png');
  // the «مع الصلاة» line: the game's range and the prayers' names never overlap, whatever the kick-off (within 30 minutes of a prayer included), and the header and the ground are said properly
  const lineBoxes = await p.evaluate(() => {
    const keep = MP.detail, out = [], hit = (a, b) => a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom;
    const day = fbDayOf(fbKick(keep)), list = fbPrayers(day);
    for (const pr of list) for (const off of [-30, -20, -10, 0, 10, 20, 30]) {
      const ev = { ...keep, idEvent: 'x', strTimestamp: new Date(pr.at + off * 60000).toISOString().slice(0, 19), strStatus: 'NS', intHomeScore: null, intAwayScore: null };
      MP.detail = ev; mpDetailRender();
      const boxes = [...document.querySelectorAll('#mp-detail .mpp b, #mp-detail .mpgl')].map(e => [e.className || 'prayer', e.getBoundingClientRect()]);
      let bad = '';
      for (let i = 0; i < boxes.length; i++) for (let j = i + 1; j < boxes.length; j++) if (hit(boxes[i][1], boxes[j][1])) bad += `${boxes[i][0]}×${boxes[j][0]} `;
      out.push([pr.name, off, boxes.length, bad.trim()]);
    }
    MP.detail = keep; mpDetailRender();
    return out;
  });
  check('matches page: the «مع الصلاة» labels never overlap, with the kick-off from 30 minutes before to 30 after each prayer (' + lineBoxes.length + ' cases)', lineBoxes.length > 20 && lineBoxes.every(c => !c[3]), JSON.stringify(lineBoxes.filter(c => c[3]).slice(0, 3)));
  const head = await p.evaluate(() => { const keep = MP.detail;
    const say = o => { MP.detail = { ...keep, idEvent: 'x', ...o }; mpDetailRender(); const d = [...document.querySelectorAll('#mp-detail .mdk > div')]; return [d[0].textContent, d[d.length - 1].textContent]; };
    const r = [say({ strLeague: 'International Friendlies', idLeague: '99999', intRound: '0', strVenue: 'Prince Faisal bin Fahd Stadium' }), say({ strLeague: 'International Friendlies', idLeague: '99999', intRound: null, strVenue: 'Some Unknown Ground' }), say({ strLeague: 'International Friendlies', idLeague: '99999', intRound: '3', strVenue: 'Prince Faisal bin Fahd Stadium' })];
    MP.detail = keep; mpDetailRender(); return r; });
  check('matches page: «International Friendlies» is «مباريات ودية دولية», round 0 or unknown is not shown, a known ground is in Arabic and an unknown one is between left-to-right marks',
    head[0][0] === 'مباريات ودية دولية' && head[0][1].split('، ')[0] === 'استاد الأمير فيصل بن فهد' && head[1][0] === 'مباريات ودية دولية' && head[1][1].split('، ')[0] === '\u200ESome Unknown Ground\u200E' && head[2][0] === 'مباريات ودية دولية الجولة ٣' && !/،/.test(head[2][0]), JSON.stringify(head));
  // a live game's "with prayer" line says the minute, not «تبدأ بعد العشاء…»; the hyphen of a Latin club name does not break
  const liveLine = await p.evaluate(() => { const ev = { ...MP.detail, idEvent: 'x', strStatus: '2H', strProgress: '67', intHomeScore: '1', intAwayScore: '0', dateEvent: MP.detail.dateEvent, strTimestamp: new Date(Date.now() - 67 * 60000).toISOString().slice(0, 19) };
    const keep = MP.detail; MP.detail = ev; mpDetailRender(); const t = document.querySelector('#mp-detail .mdk').textContent + document.querySelector('#mp-detail .mdp h2').textContent; MP.detail = keep; mpDetailRender(); return t; });
  check('matches page: a live game reads its minute, and its prayers\' line does not say «تبدأ بعد…»', /الدقيقة/.test(liveLine) && !/تبدأ/.test(liveLine), liveLine);
  check('matches page: a Latin club name is kept whole at its hyphen (a word joiner after the font\'s own hyphen)', await p.evaluate(() => nbName('Shabab Al-Ahli Dubai') === 'Shabab Al-\u2060Ahli Dubai' && nbName('Al-Hilal') === 'Al-\u2060Hilal' && nbName('الأهلي') === 'الأهلي'));
  // «شاهد على ثمانية»: only with a verified row for the competition AND the broadcaster's app installed; first, ringed by default; OK opens the app and adds nothing else
  const watchCase = async (installed, ev) => p.evaluate(([installed, ev]) => {
    window.__open = []; window.__rem = undefined; window.__fol = undefined; window.__unf = undefined;
    window.UrtvMatches = { appOf: csv => installed ? csv.split(',')[0] : '', open: csv => (window.__open.push(csv), true), remind: (t, at) => (window.__rem = [t, at], true), follow: (id, n) => (window.__fol = [id, n], true), unfollow: id => (window.__unf = id, true) };
    mpOpen(ev || MP.detail);
    return { ks: [...document.querySelectorAll('.mdb button')].map(b => b.dataset.k).filter(k => !/^club/.test(k)), texts: [...document.querySelectorAll('.mdb button')].map(b => b.textContent.trim()), ringed: [...document.querySelectorAll('.mdb button.f')].map(b => b.dataset.k) };
  }, [installed, ev || null]);
  const w1 = await watchCase(true);
  check('matches page: with the verified row and the app installed: «شاهد على ثمانية» first, then remind, then «أضف … لفرقي»; it has the focus', JSON.stringify(w1.ks) === '["watch","remind","follow"]' && w1.texts[0] === 'شاهد على ثمانية' && JSON.stringify(w1.ringed) === '["watch"]', JSON.stringify(w1));
  await p.keyboard.press('Enter');
  check('matches page: OK on «شاهد على …» opens the app (the TV build first) and adds no reminder and follows no team', await p.evaluate(() => JSON.stringify(window.__open) === '["com.thmanyah.shasha.tv,com.thmanyah.shasha"]' && window.__rem === undefined && window.__fol === undefined));
  const w2 = await watchCase(false);
  check('matches page: the app not installed: no «شاهد على …» button (hidden), remind and follow as before, the first has the focus', JSON.stringify(w2.ks) === '["remind","follow"]' && JSON.stringify(w2.ringed) === '["remind"]', JSON.stringify(w2));
  const w3 = await p.evaluate(() => { const ev = { ...MP.detail, idEvent: 'x', idLeague: '4328' }; window.UrtvMatches = { appOf: () => 'x', open: () => true, follow: () => true, remind: () => true, unfollow: () => true }; mpOpen(ev); return [...document.querySelectorAll('.mdb button')].map(b => b.dataset.k).filter(k => !/^club/.test(k)); });
  check('matches page: a competition with no verified row (the Premier League here) never shows «شاهد على …», installed or not', JSON.stringify(w3) === '["remind","follow"]', JSON.stringify(w3));
  const w4 = await p.evaluate(() => { CONFIG.teamIds.push(String(MP.detail.idHomeTeam), String(MP.detail.idAwayTeam)); window.UrtvMatches = { appOf: () => '', unfollow: id => (window.__unf = id, true), remind: () => true, follow: () => true, open: () => true }; mpOpen(MP.detail); return [...document.querySelectorAll('.mdb button')].map(b => [b.dataset.k, b.textContent.trim()]).filter(b => !/^club/.test(b[0])); });
  check('matches page: both teams already followed: «شيل … من فرقي» instead of the add button', w4.length === 2 && w4[1][0] === 'unfollow' && /^شيل .+ من فرقي$/.test(w4[1][1]), JSON.stringify(w4));
  await p.keyboard.press('ArrowLeft'); await p.keyboard.press('Enter'); await p.keyboard.press('Enter');   // the first OK asks, the second removes
  check('matches page: OK on the focused «شيل … من فرقي» removes exactly that team (nothing else)', await p.evaluate(() => window.__unf === String(MP.detail.idHomeTeam) && window.__fol === undefined), '');
  await p.evaluate(() => { CONFIG.teamIds = CONFIG.teamIds.filter(x => x !== String(MP.detail.idAwayTeam) && x !== String(MP.detail.idHomeTeam)); delete window.UrtvMatches; });
  check('matches page: Back closes the game first, then leaves', await p.evaluate(() => mpBack() === 'closed' && mpBack() === 'out'));
  for (let i = 0; i < 4 && await p.evaluate(() => MP.zone !== 'btns'); i++) await p.keyboard.press('ArrowUp');
  await p.keyboard.press('ArrowLeft');
  check('matches page: ◀ on the wheel turns it to tomorrow, its games under it', (await p.textContent('#mp-btns.st button.on')) === 'بكرة' && await p.$$eval('#mp-list .mpg', r => r.length === 1 && MP.rows[0].idEvent === '5' && r[0].querySelector('.mpk').textContent === '٩:٠٠ م'), await p.textContent('#mp-btns.st button.on'));
    // «صفحات الأسهم والمباريات داكنة»: #pagedark=1 is the dark look; every text keeps 4.5:1 against what it stands on, the focus is a solid soft white block
  {
    const { p: pd, ctx: cd, errors: ed } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1&pagedark=1', { rows: ROWS, height: 1080 });
    await pd.evaluate(() => mpRender());
    const contrast = async () => pd.evaluate(() => {
      const parse = c => { const m = c.match(/[\d.]+/g).map(Number); return { r: m[0], g: m[1], b: m[2], a: m.length > 3 ? m[3] : 1 }; };
      const lum = ({ r, g, b }) => { const f = v => { v /= 255; return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }; return .2126 * f(r) + .7152 * f(g) + .0722 * f(b); };
      const bgOf = el => { let layers = []; for (let n = el; n; n = n.parentElement) { const c = parse(getComputedStyle(n).backgroundColor); if (c.a > 0) layers.push(c); if (c.a >= 1) break; }
        let base = { r: 23, g: 24, b: 27 }; for (let k = layers.length - 1; k >= 0; k--) { const c = layers[k]; base = { r: c.r * c.a + base.r * (1 - c.a), g: c.g * c.a + base.g * (1 - c.a), b: c.b * c.a + base.b * (1 - c.a) }; } return base; };
      const bad = [], root = document.querySelector('#mp'), det = document.querySelector('#mp-detail');
      for (const scope of [root, det]) {
        if (scope.hidden) continue;
        const w = document.createTreeWalker(scope, NodeFilter.SHOW_TEXT);
        for (let n; (n = w.nextNode());) {
          if (!n.textContent.trim()) continue;
          const el = n.parentElement, fg = parse(getComputedStyle(el).color), bg = bgOf(el), L1 = lum({ r: fg.r, g: fg.g, b: fg.b }), L2 = lum(bg), ratio = (Math.max(L1, L2) + .05) / (Math.min(L1, L2) + .05);
          if (ratio < 4.5) bad.push(n.textContent.trim().slice(0, 20) + ' ' + ratio.toFixed(2));
        }
      }
      return bad;
    });
    check('matches page, dark: the soft dark is on (#1E2126 page, soft white text; docs/design/THEME.md), no script error', await pd.evaluate(() => document.documentElement.classList.contains('mpdark') && getComputedStyle(document.body).backgroundColor === 'rgb(30, 33, 38)' && getComputedStyle(document.querySelector('#mp')).color === 'rgb(238, 240, 242)') && !ed.length, ed.join(' | '));
    const lowList = await contrast();
    check('matches page, dark: every text of the list keeps 4.5:1 against what it stands on', !lowList.length, lowList.join(' | '));
    check('matches page, dark: the focused card is a solid soft white block with dark ink, no ring and no line', await pd.evaluate(() => { const f = document.querySelector('.mpg.f'), c = f && getComputedStyle(f); return !!f && c.backgroundColor === 'rgb(238, 240, 242)' && c.boxShadow === 'none' && c.outlineStyle === 'none' && c.borderTopWidth === '0px' && [...f.querySelectorAll('.nm,.mpk')].every(x => getComputedStyle(x).color.match(/\d+/g).slice(0, 3).every(v => +v < 120)); }));
    await pd.keyboard.press('Enter');
    const lowCard = await contrast();
    check('matches page, dark: the game\'s page keeps 4.5:1 too (its buttons, rows and prayers\' line)', !lowCard.length && await pd.$$eval('#mp-detail .mdm', c => c.length === 1), lowCard.join(' | '));
    await shot(pd, 'football-matches-page-dark.png');
    const { p: pl, ctx: cl } = await open('city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&teams=136013&matchpage=1', { rows: ROWS, height: 1080 });
    check('matches page: with the setting off (no #pagedark) the page is the sand look as before', await pl.evaluate(() => !document.documentElement.classList.contains('mpdark') && getComputedStyle(document.body).backgroundColor === 'rgb(244, 242, 236)'));
    await cl.close();
    await cd.close();
  }
  await ctx.close();
}
// English: the same page laid out left to right, none of its own words in Arabic
{
  const { p, ctx, errors } = await open('teams=136013&matchpage=1&lang=en', { file: 'tv-en.html', rows: ROWS, height: 1080 });
  await p.evaluate(() => mpRender());
  const own = await p.evaluate(() => [...document.querySelectorAll('#mp-days li, #mp-btns button, #mp-list h2, #mp h1, #mp-age')].map(x => x.textContent).filter(t => /[؀-ۿ]/.test(t) && !/الجولة/.test(t)));
  const enLine = await p.evaluate(() => {
    const ev0 = (MP.rows && MP.rows[0] && (MP.rows[0].ev || MP.rows[0])) || null;
    if (!ev0 || !ev0.idHomeTeam) return null;
    const hit = (a, b) => a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom, out = [];
    const list = fbPrayers(fbDayOf(fbKick(ev0)));
    for (const pr of list) for (const off of [-30, -10, 0, 10, 30]) {
      MP.detail = { ...ev0, idEvent: 'x', strTimestamp: new Date(pr.at + off * 60000).toISOString().slice(0, 19), strStatus: 'NS', intHomeScore: null, intAwayScore: null }; mpDetailRender();
      const boxes = [...document.querySelectorAll('#mp-detail .mpp b, #mp-detail .mpgl')].map(e => e.getBoundingClientRect());
      for (let i = 0; i < boxes.length; i++) for (let j = i + 1; j < boxes.length; j++) if (hit(boxes[i], boxes[j])) out.push([pr.name, off]);
    }
    return out;
  });
  check('English matches page: the «With prayer» labels never overlap either', enLine !== null && enLine.length === 0, JSON.stringify(enLine));
  await p.evaluate(() => { MP.detail = null; document.getElementById('mp-detail').hidden = true; mpRender(); });
  await checkCards('English matches page (left to right)', p);
  check('English matches page: no script error, its own words in English', !errors.length && !own.length, errors.join(' | ') + own.join(','));
  await ctx.close();
}
{
  // English, the football home: the row of games opens at the start (left) edge, whole, with the fade at its far (right) end only (the mask was mirrored twice: the cards at x 120 came up clipped and faded)
  const { p, ctx } = await open('teams=136013&widget=1&football=1&lang=en', { file: 'tv-en.html', rows: ROWS });
  await p.evaluate(() => fbFocus('mt'));
  await p.waitForTimeout(500);
  const g = await p.evaluate(() => ({ mask: getComputedStyle(document.querySelector('.fbv')).maskImage, first: document.querySelector('.fcd').getBoundingClientRect().left, view: document.querySelector('.fbv').getBoundingClientRect().left }));
  check('English football home: the row\'s fade is at its right end (to right), the first card starts at the row\'s left edge, not shifted', /to right/.test(g.mask) && !/to left/.test(g.mask) && Math.abs(g.first - g.view) < 1, JSON.stringify(g));
  // 4.4 (fake TV, Android 8 in English): «PM» was cut off in the prayers' second column and in a game's day and time
  const cut = await p.evaluate(() => {
    document.documentElement.classList.add('frost');
    document.querySelectorAll('#fb .fpt').forEach(e => { e.textContent = '12:58 PM'; });
    const t = document.querySelector('#fb-mt-c .fln .mlw'); if(t) t.textContent = 'Wednesday 10:30 PM';
    const card = document.getElementById('fb-pr-c').getBoundingClientRect(), li = [...document.querySelectorAll('#fb .fpl li')];
    return { n: li.length, game: !!t && t.scrollWidth <= t.clientWidth, out: li.filter(l => { const r = l.getBoundingClientRect(), x = l.querySelector('.fpt').getBoundingClientRect(), b = l.querySelector('b');
      return x.right > r.right + .5 || r.right > card.right || b.scrollWidth > b.clientWidth + 1; }).map(l => l.textContent) };
  });
  check('English football home: every prayer time and the game\'s day and time are whole, «PM» too', cut.n >= 5 && !cut.out.length && cut.game, JSON.stringify(cut));
  await ctx.close();
}
{
  // 4.3.3 «المباريات المنتهية» (#fbhide=1): the football home leaves out the games that ended; with none left today it shows the next day's
  const { p, ctx, errors } = await open('teams=136013&widget=1&football=1&fbhide=1', { rows: ROWS });
  const r = await p.evaluate(() => {
    const ids = now => fbHome(now).map(e => e.idEvent).sort().join(',');
    const evening = Date.parse('2026-11-04T17:30:00Z'), night = Date.parse('2026-11-04T20:40:00Z');
    const on = CONFIG.fbHide, hidden = [ids(evening), ids(night)];
    CONFIG.fbHide = false;
    const shown = [ids(evening), ids(night)];
    CONFIG.fbHide = on;
    return { on, hidden, shown };
  });
  check('#fbhide=1 is read; the games that ended leave the football home (17:30: 1 and 3 ended, 2 live, 4 to come), and with all of today\'s ended the next day\'s show',
    r.on === true && r.hidden[0] === '2,4' && r.hidden[1] === '5' && !errors.length, JSON.stringify(r) + errors.join(' | '));
  check('without it the football home is as it was: today\'s games, ended ones too', r.shown[0] === '1,2,3,4' && r.shown[1] === '1,2,3,4', JSON.stringify(r));
  await ctx.close();
}
// 4.3.8: a game over with no score yet (the league file lags) says «انتهت» with no × and no placeholder; a score shows as before; a game not begun keeps its ×
{
  const { p, ctx } = await open('teams=136013&widget=1&football=1', { rows: ROWS });
  const w = await p.evaluate(() => { const o = { idEvent: 'x', strSport: 'Soccer', strStatus: 'FT', strTimestamp: '2026-11-03T15:00:00', dateEvent: '2026-11-03', strTime: '15:00:00' };
    const sc = Object.assign({}, o, { intHomeScore: '1', intAwayScore: '0' }), now = Date.now(), ns = Object.assign({}, o, { strStatus: 'NS', strTimestamp: '2999-01-01T15:00:00', dateEvent: '2999-01-01' });
    return [fbWhen(o, now), fbMid(o, now), fbWhen(sc, now), fbMid(sc, now), fbMid(ns, now)]; });
  check('a finished game with no score: «انتهت», empty middle (no ×, no «قريباً»)', w[0] === 'انتهت' && !/×|قريباً/.test(w[1]) && /fx/.test(w[1]), JSON.stringify(w));
  check('with a score «انتهت» and the score; a game not begun keeps ×', w[2] === 'انتهت' && /١ - ٠/.test(w[3]) && /×/.test(w[4]), JSON.stringify(w));
  await ctx.close();
}
await browser.close();
console.log(failed ? `${failed} failed` : 'all football page tests passed');
process.exit(failed ? 1 : 0);
