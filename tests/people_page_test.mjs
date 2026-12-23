// Four ideas from people on GitHub on the page, each off until it is chosen: «منتصف الليل» (#nline), «دعاء الوسيلة» (#duaadhan), «الذهب بالعيار»
// (#gold) and the live game big (#mbig). Offline, in a real browser.
//
//   node tests/people_page_test.mjs          SHOTS=<folder>: the pictures too
import { chromium } from 'playwright';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), SHOTS = process.env.SHOTS || '';
const INDEX = readFileSync(path.join(ROOT, 'photos/index.json'), 'utf8');
let failed = 0;
const bare = s => s.replace(/[\u064b-\u0652\u0670]/g, '');
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch({ args: ['--allow-file-access-from-files'], ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) });
const ok = (r, j) => r.fulfill({ contentType: 'application/json', headers: { 'Access-Control-Allow-Origin': '*' }, body: JSON.stringify(j) });

const iso = (now, min) => new Date(Date.parse(now) + min * 60000).toISOString().replace('.000', '');
const game = (id, h, hid, a, aid, at, more = {}) => Object.assign({ idEvent: id, strHomeTeam: h, idHomeTeam: hid, strAwayTeam: a, idAwayTeam: aid, strSport: 'Soccer', idLeague: '4668', strLeague: 'Saudi Pro League', strTimestamp: at, strStatus: 'NS' }, more);
const LIVE = { strStatus: '2H', strProgress: '67', intHomeScore: '2', intAwayScore: '1' };
async function open(hash, { now, width = 1920, height = 1080, file = 'tv.html', next = [], fx = null, native = null, store = null } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height } });
  await ctx.route(/^https?:/, r => {
    const u = new URL(r.request().url()), i = u.pathname.indexOf('/master/'), rel = i > 0 ? u.pathname.slice(i + 8) : '';
    if (/^(assets\/(backgrounds|fonts)|photos)\//.test(rel)) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (u.pathname.endsWith('/markets.json')) return ok(r, { updated: now, quotes: { 'GC=F': { p: 4146.8, v: 4121.2, c: [4120, 4131, 4128, 4139, 4142, 4146.8], t: now }, '2222.SR': { p: 24.5, v: 24.3, c: [24.3, 24.4, 24.5], t: now }, 'AAPL': { p: 270.1, v: 272, c: [272, 271, 270.1], t: now } } });
    if (u.pathname.endsWith('/fx.json')) return fx ? ok(r, { updated: now, rates: fx }) : r.abort();
    if (/thesportsdb/.test(u.host)) return ok(r, u.pathname.endsWith('eventsnext.php') ? { events: next.filter(g => [g.idHomeTeam, g.idAwayTeam].includes(u.searchParams.get('id'))) } : {});
    return r.abort();
  });
  await ctx.addInitScript(([i, n, s]) => { try { localStorage.setItem('photoIndex', i); if (s) Object.keys(s).forEach(k => localStorage.setItem(k, s[k])); } catch (e) {} if (n) { window.__calls = []; window.__adhan = n.adhan || ''; window.UrtvNative = { adhan: () => window.__adhan, reminderShown: v => window.__calls.push(v), nowPlaying: () => '' }; } }, [INDEX, native, store]);
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date(now));
  await p.goto('file://' + path.join(ROOT, 'dist', file) + '#' + hash + (/widget=1/.test(hash) ? '&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,0.8)' : '') + '&gap=0');
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 5000 }).catch(() => errors.push('never revealed'));
  await p.waitForTimeout(700);
  if (SHOTS && /widget=1/.test(hash)) await p.addStyleTag({ content: 'html{background:#2b3440!important}' });
  return { p, errors, shot: async name => { if (SHOTS) { await p.waitForTimeout(600); await p.screenshot({ path: path.join(SHOTS, name + '.png') }); } }, close: () => ctx.close() };
}
const cardText = (p, kind) => p.evaluate(k => { const c = CARDS.find(x => x.kind === k); return (c.el.textContent || '').replace(/\s+/g, ' ').trim(); }, kind);
const cut = p => p.evaluate(() => { const bad = []; document.querySelectorAll('.week li,.week li *,.week .hd > span').forEach(e => { if (e.clientWidth && e.scrollWidth > e.clientWidth + 1) bad.push(e.textContent.trim().slice(0, 40)); }); document.querySelectorAll('.week').forEach(w => { const b = w.getBoundingClientRect(); if (b.width && (b.bottom > innerHeight + 1 || b.top < -1)) bad.push('card ' + b.top + ' ' + b.bottom); }); return bad; });
const RUH = 'city=' + encodeURIComponent('الرياض') + '&lat=24.6877&lon=46.7219&tz=Asia/Riyadh&teams=';
const EVE = '2026-12-27T17:47:00Z';   // 20:47 in Riyadh

// ---- 2: the night's line
{
  const o = await open(RUH + '&panel=prayers&nline=mid', { now: EVE });
  const r = await o.p.evaluate(() => { const min = k => { const [h, m] = DAY_TIMES[k].split(':').map(Number); return h * 60 + m; }, n = nightMark(); return { f: min('Fajr'), m: min('Maghrib'), at: n.h * 60 + n.mi, boxes: document.querySelectorAll('.pgrid li:not(.nl)').length, line: document.querySelector('.pgrid li.nl').textContent.trim() }; });
  check('«منتصف الليل»: one line under the six boxes, half way from Maghrib to the next Fajr', r.boxes === 6 && /^منتصف الليل/.test(r.line) && Math.abs(r.at - (r.m + (r.f + 1440 - r.m) / 2)) <= 1 && !o.errors.length, JSON.stringify([r, o.errors]));
  check('the line is whole on the card', !(await cut(o.p)).length, JSON.stringify(await cut(o.p)));
  await o.shot('550-midnight'); await o.close();
  const adj = await open(RUH + '&panel=prayers&nline=mid&adj=0,0,0,10,0', { now: EVE });
  const a = await adj.p.evaluate(() => { const n = nightMark(); return n.h * 60 + n.mi; });
  check('«تعديل وقت الصلاة»: Maghrib 10 minutes later moves it by 5', a - r.at === 5, `${a} ${r.at}`);
  await adj.close();
  const off = await open(RUH + '&panel=prayers', { now: EVE });
  check('off (the default): no line', await off.p.evaluate(() => !document.querySelector('.nl') && document.querySelectorAll('.pgrid li').length === 6)); await off.close();
}
{
  const o = await open(RUH + '&panel=prayers&nline=third', { now: '2026-12-27T23:30:00Z' });   // 02:30, the night that began yesterday
  const r = await o.p.evaluate(() => ({ n: nightMark(), line: document.querySelector('.nl').textContent, day: riyadhParts() }));
  check('«الثلث الأخير»: after midnight it is the night that is passing, and «الآن» while it lasts', r.n.now && r.n.at < Date.parse('2026-12-27T23:30:00Z') && r.n.h === 1 && /الثلث الأخير/.test(r.line) && /الآن/.test(r.line), JSON.stringify(r));
  await o.shot('551-last-third'); await o.close();
}
{   // London, the night of 25 October 2026: the clock goes back an hour at 02:00, so the night has an hour more than its clock says
  const o = await open('city=London&lat=51.5074&lon=-0.1278&tz=Europe/London&teams=&panel=prayers&nline=mid', { now: '2026-10-24T20:00:00Z' });
  const r = await o.p.evaluate(() => { const min = t => { const [h, m] = t.split(':').map(Number); return h * 60 + m; };
    const f = computePrayers({ y: 2026, mo: 10, d: 25 }).Fajr, m = BASE_DAY_TIMES.Maghrib; return { at: nightMark().at, want: (Date.UTC(2026, 9, 24) + (min(m) - 60) * 60000 + Date.UTC(2026, 9, 25) + min(f) * 60000) / 2 }; });
  check('a night when the city\'s clock changes: half of the real night', Math.abs(r.at - r.want) <= 60000, JSON.stringify(r)); await o.close();
}
for (const [name, q, w, h] of [['row', '&widget=1&frost=1&row=1&u=1', 1500, 190], ['side', '&widget=1&frost=1&side=1&u=1', 520, 700], ['boxes', '&widget=1&cardstyle=boxes', 900, 260], ['boxes in the strip', '&widget=1&cardstyle=boxes&row=1', 912, 108], ['strip', '&widget=1&row=1', 912, 108], ['couch', '&widget=1&row=1&couch=1&u=1', 1548, 142], ['tvos', '&widget=1&hero=1&u=1', 1100, 420]]) {
  const o = await open(RUH + '&home_panel=prayers&nline=mid' + q, { now: EVE, width: w, height: h });
  const t = await o.p.evaluate(() => document.body.innerText.replace(/\s+/g, ' '));
  check(`home, ${name}: the line is there and nothing is cut`, /منتصف الليل/.test(t) && !(await cut(o.p)).length && !o.errors.length, t.slice(0, 200) + JSON.stringify([await cut(o.p), o.errors]));
  await o.shot('x-night-' + name); await o.close();
}

// ---- 5: gold by the carat
{
  const now = '2026-12-28T09:30:00Z';
  const o = await open(RUH + '&panel=stocks&gold=only&goldcc=SA', { now }), t = await cardText(o.p, 'stocks');
  const px = await o.p.evaluate(() => [...document.querySelectorAll('li.stk .px')].map(e => +e.textContent.replace(/[٠-٩]/g, d => '٠١٢٣٤٥٦٧٨٩'.indexOf(d)).replace('٫', '.')));
  const g = 4146.8 / 31.1035 * 3.75;
  check('gold alone: 24, 22, 21 and 18, a gram in riyals, 22/24 and 18/24 of the 24', px.length === 4 && [1, 22 / 24, 21 / 24, 18 / 24].every((k, i) => Math.abs(px[i] - g * k) < .011), JSON.stringify([px, g]));
  check('its heading: «الذهب», the gram and the currency, «تقريبي»', /^الذهب/.test(t) && /الجرام بالريال/.test(t) && /تقريبي/.test(t) && !(await cut(o.p)).length, t);
  await o.shot('552-gold'); await o.close();
  const w = await open(RUH + '&panel=stocks&stocks=2222,AAPL&gold=with&goldcc=KW', { now, fx: { KWD: .307 } }), wt = await cardText(w.p, 'stocks');
  const all = await w.p.evaluate(() => stocksCard().rows.join(' ').replace(/<[^>]*>/g, ' '));
  check('with the watchlist, in dinars by CI\'s rate: the stocks first, then the four', /أرامكو.*AAPL.*ذهب ٢٤.*ذهب ٢٢.*ذهب ٢١.*ذهب ١٨/.test(all) && /الجرام بالدينار/.test(wt) && /٤٠٫٩٣/.test(all), all + wt);
  await w.shot('x-gold-with'); await w.close();
  const d = await open(RUH + '&panel=stocks&gold=only&goldcc=KW', { now }), dt = await cardText(d.p, 'stocks');
  check('no rate known: in dollars, and it says so', /الجرام بالدولار/.test(dt) && /١٣٣٫٣٢/.test(dt), dt); await d.close();
  const none = await open(RUH + '&panel=stocks&gold=only&goldcc=', { now }), nt = await cardText(none.p, 'stocks');
  check('a city whose country is not known: dollars, not riyals', /الجرام بالدولار/.test(nt) && !/بالريال/.test(nt), nt); await none.close();
  const cs = await open(RUH + '&home_panel=stocks&stocks=2222&gold=with&goldcc=SA&widget=1&row=1&couch=1&u=1', { now, width: 1548, height: 142 }), cl = await cs.p.evaluate(() => { return couchForm(CARDS[0]).l; });
  check('«كنبة» with a stock first: no «الجرام» over a share\'s price', /^الأسهم والذهب/.test(cl) && !/الجرام/.test(cl), cl); await cs.close();
  const off = await open(RUH + '&panel=stocks&stocks=2222', { now }), ot = await cardText(off.p, 'stocks');
  check('off (the default): the stocks card as before', /^الأسهم/.test(ot) && !/ذهب|الجرام/.test(ot), ot); await off.close();
  const en = await open(RUH + '&panel=stocks&gold=only&goldcc=SA&digits=latin', { now, file: 'tv-en.html', width: 1280, height: 720 }), et = await cardText(en.p, 'stocks');
  check('English: «Gold», riyals per gram', /^Gold/.test(et) && /Riyals per gram/.test(et) && /Gold 22/.test(et) && /approx/.test(et) && !/[\u0621-\u064a]/.test(et) && !(await cut(en.p)).length, et); await en.shot('553-gold-en-720'); await en.close();
  for (const [name, q, ww, h] of [['row', '&widget=1&frost=1&row=1&u=1', 1500, 190], ['side', '&widget=1&frost=1&side=1&u=1', 520, 700], ['couch', '&widget=1&row=1&couch=1&u=1', 1548, 142], ['tvos', '&widget=1&hero=1&u=1', 1100, 420]]) {
    const s = await open(RUH + '&home_panel=stocks&gold=only&goldcc=SA' + q, { now, width: ww, height: h }), st = await s.p.evaluate(() => document.body.innerText.replace(/\s+/g, ' '));
    check(`home, ${name}: the gold is there and nothing is cut`, /ذهب ٢٤/.test(st) && !(await cut(s.p)).length && !s.errors.length, st.slice(0, 200) + JSON.stringify([await cut(s.p), s.errors])); await s.shot('x-gold-' + name); await s.close();
  }
}

// ---- 6: the live game big, the card's others under it
{
  const next = [game('1', 'Al-Hilal', '136013', 'Al-Nassr', '136022', iso(EVE, -80), LIVE), game('2', 'Al-Ahli', '137721', 'Al-Ittihad', '136018', iso(EVE, -30), { strStatus: '1H', strProgress: '30', intHomeScore: '0', intAwayScore: '0' }),
    game('3', 'Al-Qadsiah', '136015', 'Al-Fateh', '136017', iso(EVE, 100)), game('4', 'Al-Shabab', '136020', 'Al-Taawoun', '136021', iso(EVE, 1420)), game('5', 'Al-Ahli', '137721', 'Al-Fateh', '136017', iso(EVE, 4000)), game('6', 'Al-Shabab', '136020', 'Al-Nassr', '136022', iso(EVE, 5000))];
  const T = 'teams=136013,137721,136015,136020&' + RUH.replace('&teams=', '');
  const o = await open(T + '&panel=matches&mbig=1', { now: EVE, next });
  const pages = await o.p.evaluate(() => { const c = CARDS.find(x => x.kind === 'matches'), out = []; for (let i = 0; i < 3; i++) { c.page = i; renderCard(c, false); out.push([...c.ul.children].map(l => l.className + ':' + l.textContent.replace(/\s+/g, ' '))); } c.page = 0; renderCard(c, false); fitCards(); return out; });
  check('the first club\'s live game big, the card\'s others under it, the big one on every page', pages.every(p => /^lv bg:.*الهلال.*٢ - ١.*النصر/.test(p[0]) && p.slice(1).every(x => /^mg/.test(x))) && pages[0].length === 4 && /الأهلي.*الاتحاد/.test(pages[0][1]) && pages[1].length === 3, JSON.stringify(pages));
  check('nothing of it is cut', !(await cut(o.p)).length && !o.errors.length, JSON.stringify([await cut(o.p), o.errors])); await o.shot('554-match-big'); await o.close();
  const off = await open(T + '&panel=matches', { now: EVE, next });
  check('off (the default): the live games alone, as before', await off.p.evaluate(() => { const l = [...CARDS[0].ul.children]; return l.length === 2 && l.every(x => x.className === 'lv'); })); await off.close();
  for (const [name, q, w, h] of [['row', '&widget=1&frost=1&row=1&u=1', 1500, 190], ['side', '&widget=1&frost=1&side=1&u=1', 520, 700], ['couch', '&widget=1&row=1&couch=1&u=1', 1548, 142], ['tvos', '&widget=1&hero=1&u=1', 1100, 420]]) {
    const s = await open(T + '&home_panel=matches&mbig=1' + q, { now: EVE, next, width: w, height: h }), t = await s.p.evaluate(() => document.body.innerText.replace(/\s+/g, ' '));
    check(`home, ${name}: the big game is there${name === 'tvos' ? ', the others as its pairs' : ''}, nothing cut`, /الهلال/.test(t) && /النصر/.test(t) && (name !== 'tvos' || /القادسية/.test(t)) && !(await cut(s.p)).length && !s.errors.length, t.slice(0, 260) + JSON.stringify([await cut(s.p), s.errors])); await s.shot('x-match-' + name); await s.close();
  }
  const one = await open(T + '&panel=matches&mbig=1', { now: EVE, next });
  check('room for one game only: no line under it', await one.p.evaluate(() => { const c = CARDS[0]; c.cap = 1; renderCard(c, false, true); const l = [...c.ul.children]; return l.length === 1 && parseFloat(getComputedStyle(l[0]).borderBottomWidth) === 0; })); await one.close();
  const nm = await open(T + '&home_panel=nextmatch&mbig=1&widget=1&hero=1&u=1', { now: EVE, next, width: 1100, height: 420 }), nx = await nm.p.evaluate(() => JSON.stringify(heroForm(CARDS[0])));
  check('tvOS, «مباراة فريقك القادمة»: the team\'s own card, no other clubs\' games in it', /الهلال/.test(nx) && !/القادسية|الشباب/.test(nx), nx); await nm.close();
  for (const top of [216, 340]) {
    const f = await open(T + '&widget=1&football=1&mbig=1', { now: EVE, next });
    const r = await f.p.evaluate(y => { fbTop(y); fbRender(); const c = document.getElementById('fb-mt-c').getBoundingClientRect(), l = [...document.querySelectorAll('#fb-mt-c li')].filter(x => x.offsetHeight); return { cls: l.map(x => x.className), big: l[0].textContent.replace(/\s+/g, ' '), inside: l.every(x => { const b = x.getBoundingClientRect(); return b.top >= c.top - 1 && b.bottom <= c.bottom + 1 && [...x.querySelectorAll('*')].every(e => { const q = e.getBoundingClientRect(); return !q.height || q.top >= b.top - 2 && q.bottom <= b.bottom + 2; }); }) }; }, top);
    check(`football home (header ${top}): the live game big, ${top > 300 ? 'one' : 'two'} under it, all inside the card`, r.cls[0] === 'fbg' && r.cls.length === (top > 300 ? 2 : 3) && /الهلال.*٢ - ١.*النصر/.test(r.big) && r.inside && !f.errors.length, JSON.stringify([r, f.errors])); await f.shot('x-fb-' + top); await f.close();
  }
}

// ---- 4: the dua after the adhan
{
  const DUA = JSON.parse(readFileSync(path.join(ROOT, 'dist/dua.json'), 'utf8')), H = JSON.parse(readFileSync(path.join(ROOT, 'assets/shared/hadith.json'), 'utf8')).find(h => h.full && h.full.number === 614 && h.full.book === 'صحيح البخاري');
  check('the words are a piece of the app\'s own al-Bukhari 614, whole from «اللهم رب» to «وعدته»', H.full.text.split(DUA.text).length === 2 && H.full.text.split(DUA.text)[1].startsWith('،') && bare(H.full.text.split(DUA.text)[0]).endsWith('النداء '), DUA.text);
  const probe = await open(RUH, { now: EVE }), mag = await probe.p.evaluate(() => { const [h, m] = DAY_TIMES.Maghrib.split(':').map(Number); return h * 60 + m; }); await probe.close();
  const at = min => new Date(Date.UTC(2026, 11, 27) + (mag - 180 + min) * 60000).toISOString();
  const shown = p => p.evaluate(() => { duaDraw(); const e = document.getElementById('du'); return e.hidden ? '' : e.innerText.replace(/\s+/g, ' ').trim(); });
  const o = await open(RUH + '&duaadhan=1&adhanbar=1', { now: at(1), native: { adhan: '{"live":true,"prayer":4,"any":true}' } });
  await o.p.evaluate(() => adhanLiveTick());
  check('while the adhan plays there is no card', await shown(o.p) === '');
  await o.p.clock.setFixedTime(new Date(at(2.5))); await o.p.evaluate(() => { window.__adhan = ''; adhanLiveTick(); });
  const t = await shown(o.p), box = await o.p.evaluate(() => ({ text: document.getElementById('du-x').textContent, snd: document.getElementById('du-snd').offsetHeight, calls: window.__calls, clock: (() => { const a = document.getElementById('du').getBoundingClientRect(), b = document.querySelector('.clock').getBoundingClientRect(); return a.right > b.left && a.left < b.right && a.bottom > b.top && a.top < b.bottom; })() }));
  check('the adhan ends: the card, with its text, the prayer and the source', box.text === DUA.text && /دعاء الوسيلة/.test(t) && /بعد أذان المغرب/.test(t) && /رواه البخاري، ٦١٤/.test(t), t);
  check('no sound button while there is no file, the app is told to give it the keys, and it is not over the clock', box.snd === 0 && box.calls.pop() === true && !box.clock, JSON.stringify(box));
  const wide = await o.p.evaluate(() => { const r = s => document.querySelector(s).getBoundingClientRect(), b = r('#du'), x = r('#du-x'), k = r('#du-ok'); return { wide: b.width >= innerWidth * .85, low: b.height <= b.width / 5, beside: k.right <= x.left && k.bottom <= b.bottom && x.bottom <= b.bottom }; });
  check('the dua\'s card is a low wide box, its button beside the dua (the owner, 24 Dec)', Object.values(wide).every(Boolean), JSON.stringify(wide));
  // the bar is looked at every 3 s and the panel every 15: they said «٨» and «٩» together until the panel's turn (4.3.8 too)
  const both = () => o.p.evaluate(() => { const n = id => document.getElementById(id).textContent.match(/بعد (.*)/)[1]; return [n('adbar'), n('prayer-count')]; }), pairs = [await both()];
  for (const m of [2.95, 3.02, 8.98, 9.05]) { await o.p.clock.setFixedTime(new Date(at(m))); await o.p.evaluate(() => adhanLiveTick()); pairs.push(await both()); }
  check('to the iqama: the bar and the panel say the same minutes in the same moment', pairs.every(x => x[0] === x[1]) && new Set(pairs.map(x => x[0])).size > 2, JSON.stringify(pairs));
  await o.p.clock.setFixedTime(new Date(at(2.5))); await o.p.evaluate(() => adhanLiveTick());
  await o.shot('555-dua');
  const took = await o.p.evaluate(() => [reminderKey('away'), document.getElementById('du').hidden, window.__calls.pop()]);
  check('any key closes it, and it does not come back for this prayer', took[0] === true && took[1] && took[2] === false && await shown(o.p) === '', JSON.stringify(took));
  check('after it is closed the keys are the screen\'s again', await o.p.evaluate(() => reminderKey('away')) === false && !o.errors.length, JSON.stringify(o.errors)); await o.close();
  const q = await open(RUH + '&duaadhan=1', { now: at(3), native: {} });
  const seq = []; for (const m of [3, 4.5, 8.5, 9.5]) { await q.p.clock.setFixedTime(new Date(at(m))); seq.push(!!(await shown(q.p))); }
  check('no adhan on this TV: from 4 minutes past the prayer, for 5 minutes', JSON.stringify(seq) === '[false,true,true,false]', JSON.stringify(seq)); await q.close();
  for (const [why, hash, native] of [['kids mode', '&duaadhan=1&kids=1', {}], ['off (the default)', '', {}], ['a prayer that does not show', '&duaadhan=1', { adhan: '{"live":false,"hide":16}' }], ['the home\'s own cards page', '&duaadhan=1&widget=1&home_panel=year', {}]]) {
    const n = await open(RUH + hash, { now: at(6), native }); await n.p.evaluate(() => adhanLiveTick());
    check(`no card: ${why}`, await shown(n.p) === ''); await n.close();
  }
  const po = await open(RUH + '&duaadhan=1&off=prayer', { now: at(6), native: {} });
  check('no card: the prayer part is off', await shown(po.p) === ''); await po.close();
  const left = await open(RUH, { now: at(6), native: {} });
  check('a key with no card up: not taken, and the app\'s mark is cleared', await left.p.evaluate(() => { __calls.length = 0; return JSON.stringify([reminderKey('ok'), __calls]); }) === '[false,[false]]'); await left.close();
  {   // Isha just before midnight: 23:50 to 00:10, each minute, with an adhan of so many minutes and without one
    const n = await open(RUH + '&duaadhan=1', { now: '2026-12-27T20:49:00Z', native: {} }), bad = [];
    for (const isha of [1432, 1435, 1438]) for (const end of [0, 3, 6]) {
      await n.p.evaluate(m => { PRAYERS = PRAYERS.filter(x => x.key !== 'Isha').concat({ key: 'Isha', h: Math.floor(m / 60), mi: m % 60 }); DUA_END = null; localStorage.removeItem('duaShut'); }, isha);
      const ids = new Set(), from = isha + (end || 4);
      for (let m = 1430; m <= 1450; m++) {
        const ms = Date.UTC(2026, 11, 27) + (m - 180) * 60000; await n.p.clock.setFixedTime(new Date(ms));
        const id = await n.p.evaluate(([m, isha, end, ms]) => { ADHAN_LIVE = end && m >= isha && m < isha + end ? { prayer: 5, any: true, name: '' } : null; if (end && m === isha + end) DUA_END = { k: 5, at: ms }; const d = duaCurrent(Date.now()); return d && d.id; }, [m, isha, end, ms]);
        if (!!id !== (m >= from && m < from + 5)) bad.push([isha, end, m, id]);
        if (id) ids.add(id);
      }
      if (ids.size !== 1) bad.push([isha, end, [...ids]]);
    }
    check('Isha before midnight, 23:50 to 00:10 minute by minute: the card in its five minutes, one card on both sides of midnight', !bad.length, JSON.stringify(bad.slice(0, 6))); await n.close();
  }
  const rem = await open(RUH + '&duaadhan=1&rem=' + encodeURIComponent(`7|${Date.parse(at(5))}|${Date.parse(at(5))}|0|0||موعد`), { now: at(6), native: {} });
  check('a task\'s card is up: the dua waits', await shown(rem.p) === '' && await rem.p.evaluate(() => { remDraw(); return !document.getElementById('rm').hidden; })); await rem.close();
  const s = await open(RUH + '&duaadhan=1', { now: at(5), native: {} });
  const snd = await s.p.evaluate(() => { window.Audio = class { constructor(u) { window.__audio = u; } play() { window.__on = 1; } pause() { window.__on = 0; } }; SOUNDS.waseela = 'x.mp3'; duaHide(); duaDraw(); const b = document.getElementById('du-snd'), a = [!b.hidden, b.textContent]; reminderKey('move'); reminderKey('ok'); a.push(window.__on, b.textContent, !document.getElementById('du').hidden); reminderKey('away'); a.push(window.__on, document.getElementById('du').hidden); return a; });
  check('with a file: «شغّل الصوت», OK on it plays and stops, closing the card stops it', JSON.stringify(snd) === JSON.stringify([true, 'شغّل الصوت', 1, 'أوقف الصوت', true, 0, true]), JSON.stringify(snd)); await s.close();
  const en = await open(RUH + '&duaadhan=1&digits=latin', { now: at(5), native: {}, file: 'tv-en.html', width: 1280, height: 720 }), et = await shown(en.p);
  check('English: its own words round the same Arabic text, inside the screen', et.includes(DUA.text) && /After the adhan of Maghrib/.test(et) && /Sahih al-Bukhari.*614/.test(et) && await en.p.evaluate(() => { const b = document.getElementById('du').getBoundingClientRect(); return b.bottom < innerHeight && b.right <= innerWidth && b.left >= 0; }), et); await en.shot('556-dua-en-720'); await en.close();
}
await browser.close();
if (failed) { console.log(failed + ' failed'); process.exit(1); }
