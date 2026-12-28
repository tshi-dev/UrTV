// 4.5 «تهنئة العيد» on the screensaver's own page: when its greeting is over the page and when it is not (the 29th of Ramadan, an answer of yes or no, turned off, a wrong clock), what it
// says, whose photos are over it, and that what may come over the page (the adhan's bar, a reminder) still does. Offline; SHOTS=dir keeps the pictures.   node tests/eid_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import { existsSync, mkdirSync } from 'node:fs';
import path from 'node:path';
import { hear, heard } from './our_letters.mjs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 500))); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
let asked = [];
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const PLACE = 'city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0', THEIRS = ['3DPaL6XDcZE', 'AC3T7tvwPrY', 'ARpmY5qq7Lk', 'XDtzu1D2P8c'];
async function open(at, hash = '', { en = false, width = 1920, height = 1080, shot = '', name = null, then = null } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), own = /^https:\/\/own\.urtv\.invalid\/(\d+)\.jpg/.exec(u), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '';
    const font = process.env.WEBFONTS && /\.woff2$/.test(u) && path.join(process.env.WEBFONTS, u.split('/').pop());
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/\/master\/dist\/eid(-en)?\.js$/.test(u)) { asked.push(u); return r.fulfill({ path: path.join(DIST, u.split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } }); }   // beside the page (the test's browser reads no file: XHR, the TV's WebView does)
    if (own) return r.fulfill({ path: path.join(ROOT, 'photos', THEIRS[(own[1] - 1) % THEIRS.length] + '.jpg') });   // any four of ours stand in for a family's album
    if (/^(assets\/(backgrounds|night|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date(at + ':00+03:00'));
  if (name !== null) await p.addInitScript(n => { window.UrtvNative = { eidName: () => n, nowPlaying: () => '' }; }, name);
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + '#' + PLACE + (/&eid=/.test(hash) ? '' : '&eid=1') + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 8000 }).catch(() => errors.push('never revealed'));
  await p.waitForFunction(() => EID_READY, null, { timeout: 9000 }).catch(() => errors.push('never ready'));
  if (await p.evaluate(() => { const h = houseHijri(dayNo(riyadhParts().y, riyadhParts().mo, riyadhParts().d)); return h.m === 9 && h.d > 28 || h.m === 10 && h.d < 4 || h.m === 12 && h.d > 8 && h.d < 14; })) await p.waitForFunction(() => EID, null, { timeout: 9000 }).catch(() => errors.push('eid.js never came'));
  await p.waitForTimeout(1300);
  const more = then ? await then(p) : null;
  if (shot && process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, shot + '.png') });
  await hear(p);
  const got = await p.evaluate(() => {
    const e = document.querySelector('body > .eid'), q = c => { const x = e && e.querySelector('.eid-' + c); return x ? x.textContent.replace(/[\u2068\u2069]/g, '') : ''; }, W = innerWidth, H = innerHeight;
    const bad = [], boxes = e ? [...e.querySelectorAll('.eid-over,.eid-title,.eid-under,.eid-date,.eid-clock,.eid-next')].filter(x => x.textContent).map(x => ({ c: x.className, r: x.getBoundingClientRect(), cut: x.scrollWidth > x.clientWidth + 1 })) : [];
    for (const b of boxes) if (b.cut || b.r.left < 0 || b.r.right > W || b.r.bottom > H || b.r.top < H * .58) bad.push(b.c);
    if (e) { const a = e.querySelector('.eid-say').getBoundingClientRect(), b = e.querySelector('.eid-now').getBoundingClientRect(); if (a.left < b.right && b.left < a.right) bad.push('the greeting and the clock run together'); }
    return { up: !!e && document.documentElement.classList.contains('eidup'), over: q('over'), title: q('title'), under: q('under'), date: q('date'), clock: q('clock'), next: q('next'), bad,
      photos: e ? [...e.querySelectorAll('.eid-band i')].map(i => (/([^/]+)\.jpg/.exec(i.style.backgroundImage) || [])[1] || '') : [], occ: document.getElementById('occ-days').textContent + ' ' + document.getElementById('occ-label').textContent,
      stage: getComputedStyle(document.querySelector('.stage')).visibility };
  });
  await ctx.close();
  return { ...got, errors, more };
}
const J = JSON.stringify;

// ---- when: Ramadan 1448 has 29 days in the calendar (8 March 2027), Ramadan 1447 has thirty (19 March 2026)
let r = await open('2027-03-08T21:40');
check('the 29th of Ramadan after Isha with no answer: the usual page, nothing of the Eid', !r.up && !r.title && !r.errors.length, J(r));
r = await open('2027-03-08T21:40', '&eidsaid=2027-03-09', { shot: 'page-fitr-eve' });
check('they said yes: «بكرة العيد», its date, the dawn and the sunrise of tomorrow', r.up && r.title === 'بكرة العيد' && r.over === 'عيد الفطر، الثلاثاء ٩ مارس، ١ شوال' && /^الفجر ٤:٥[٠-٩] ص، الشروق ٦:٠[٠-٩] ص$/.test(r.under) && !r.next && r.date === 'الاثنين ٨ مارس، ٢٩ رمضان' && /٩:٤٠/.test(r.clock), J(r));
check('nothing is cut, nothing runs into another, and the page under it is not drawn', !r.bad.length && r.stage === 'hidden' && !r.errors.length, J([r.bad, r.stage, r.errors]));
r = await open('2027-03-09T09:10', '&eidsaid=2027-03-10');
check('they said no: on the 30th nothing of the Eid, and the page counts the iftar', !r.up && !/عيد/.test(r.occ) && /الإفطار/.test(r.occ), J(r));
const cards = p => p.evaluate(() => { const f = fastAhead(0, new Date()), c = countdownList().find(x => /الفطر/.test(x.name)); return { why: f.why[0] || '', day: f.h.d, fast: Object.values(fastCard()).filter(x => typeof x === 'string').join(' '), fitr: c && c.n }; });
r = await open('2027-03-09T09:10', '&eidsaid=2027-03-10', { then: cards });
check('the fasting card and the countdown ask the same day: the 30th is a fast, the Fitr is tomorrow', r.more.why === 'ramadan' && r.more.day === 30 && !/عيد/.test(r.more.fast) && r.more.fitr === 1, J(r.more));
r = await open('2027-03-08T09:10', '', { then: cards });
check('and with no answer they are as they were', r.more.why === 'ramadan' && r.more.day === 29 && r.more.fitr === 1, J(r.more));
r = await open('2027-03-09T19:05', '&eidsaid=2027-03-10');
check('and from its Maghrib the eve, of the day they said', r.up && r.title === 'بكرة العيد' && /الأربعاء ١٠ مارس، ١ شوال/.test(r.over) && /٣٠ رمضان/.test(r.date), J(r));
r = await open('2027-03-10T10:05', '&eidsaid=2027-03-10');
check('their first day is the first day', r.up && r.over === 'أول أيام عيد الفطر' && /١ شوال/.test(r.date), J(r));
r = await open('2026-03-19T19:05');
check('thirty days are full: the eve is sure with no question', r.up && r.title === 'بكرة العيد' && /الجمعة ٢٠ مارس/.test(r.over), J(r));
r = await open('2027-03-09T05:35', '', { name: 'أبو فهد' });
check('the first morning before the sun: its sunrise is in the small line, under its own name', r.up && /^أول أيام عيد الفطر، الشروق ٦:٠[٠-٩] ص$/.test(r.over) && r.under === 'كل عام وأنتم بخير، أبو فهد', J(r));
r = await open('2027-03-09T10:05', '', { shot: 'page-fitr-day', name: 'أبو فهد' });
check('the first day: «عيدكم مبارك», which day it is, their name, the next prayer', r.up && r.title === 'عيدكم مبارك' && r.over === 'أول أيام عيد الفطر' && r.under === 'كل عام وأنتم بخير، أبو فهد' && /^الظهر/.test(r.next) && !r.bad.length, J(r));
r = await open('2027-03-09T10:25');
check('a third of every half hour is the usual page (its cards; and no picture stands on the panel all day)', !r.up && r.stage === 'visible', J(r));
for (const [at, h] of [['2027-03-09T10:05', '&eid=0'], ['2027-03-09T10:05', '&eid='], ['2027-03-09T10:05', '&eidoff=1448-10'], ['2027-03-09T10:05', '&occasion=0'], ['2027-03-09T10:05', '&clean=1'], ['2027-03-12T10:05', ''], ['2027-03-09T10:05', '&widget=1&home_panel=prayers']]) {
  r = await open(at, h).catch(e => ({ up: 'error ' + e.message }));
  check(`not there: ${h || 'the fourth of Shawwal'}`, !r.up, J(r));
}
asked = [];
r = await open('2027-02-20T19:05');
check('a day no Eid can be in: its script is not even read', !r.up && !asked.length && !r.errors.length, J([r, asked]));
r = await open('2027-05-16T10:05', '&eidoff=1448-10', { shot: 'page-adha-day' });
check('the Fitr that was turned off says nothing of the Adha', r.up && r.over === 'أول أيام عيد الأضحى' && r.title === 'عيدكم مبارك', J(r));
r = await open('2027-05-15T19:05', '', { shot: 'page-adha-eve' });
check('the eve of the Adha, from Maghrib of the day of Arafah', r.up && r.title === 'بكرة العيد' && /^عيد الأضحى، الأحد ١٦ مايو، ١٠ ذو الحجة$/.test(r.over) && !r.bad.length, J(r));
r = await open('2027-05-18T19:35', '&own=4&ownmode=mix', { shot: 'page-tashreeq-evening-album', name: 'أبو فهد' });
check('the days of Tashreeq have their names', r.up && r.over === 'ثاني أيام التشريق', J(r));

// ---- the photos
check('their own photos side by side, each whole', r.photos.length >= 2 && r.photos.every(f => /^[1-4]$/.test(f)), J(r.photos));
r = await open('2027-03-09T10:05', '&own=4&ownmode=album', { shot: 'page-fitr-day-album', name: 'أبو فهد' });
check('an album that is only for its card too', r.up && r.photos.filter(f => /^[1-4]$/.test(f)).length >= 2 && !r.bad.length, J(r));
r = await open('2027-03-09T10:05', '&own=0', { name: '' });
check('none of theirs (or guests in the house: their photos are not in the address then, and the app says no name): one of ours, chosen for the day', r.photos.length === 1 && r.photos[0] === 'f5ZB0LHwi0s' && r.under === 'كل عام وأنتم بخير', J(r));

// ---- what comes over it, English, small screens
r = await open('2027-03-09T12:01', '&adhanbar=1', { shot: 'page-adhan-bar', then: p => p.evaluate(() => { const b = document.getElementById('adbar'); b.hidden = false; b.textContent = 'أذان الظهر'; const x = b.getBoundingClientRect(), t = document.elementFromPoint(x.left + x.width / 2, x.top + x.height / 2); return [getComputedStyle(b).visibility, +getComputedStyle(b).zIndex > +getComputedStyle(document.querySelector('.eid')).zIndex]; }) });
check('the bar of an adhan stands over the greeting', r.up && r.more[0] === 'visible' && r.more[1], J(r.more));
for (const [w, h] of [[1920, 1080], [1280, 720]]) for (const [at, hash, n] of [['2027-03-08T21:40', '&eidsaid=2027-03-09', 'fitr-eve'], ['2027-03-09T10:05', '&own=4', 'fitr-day'], ['2027-05-17T10:05', '&clock=24', 'adha-day'], ['2027-05-15T21:05', '', 'adha-eve']]) {
  r = await open(at, hash, { en: true, width: w, height: h, shot: `page-en-${n}-${h}`, name: 'Abu Fahd' });
  check(`English ${h}, ${n}: said whole, in English, nothing cut`, r.up && !/[\u0600-\u06FF]/.test(r.over + r.title + r.under + r.date + r.next + r.clock) && !r.bad.length && !r.errors.length, J(r));
}
// the parapet's gold dots stand inside its points, as on the home (EidScreen.dots) and in the drawing he approved, never in the gaps between them (R-843)
const dots = p => p.evaluate(() => { const s = document.querySelector('.eid svg'), all = [...s.querySelectorAll('path')], gold = all.filter(x => /^#(C98A2B|EBC77F)$/i.test(x.getAttribute('fill'))), wall = all.filter(x => !gold.includes(x));
  const at = (x, y) => Object.assign(s.createSVGPoint(), { x, y }); let out = 0;
  for (const g of gold) { const b = g.getBBox(), cx = b.x + b.width / 2, cy = b.y + b.height / 2; for (const [x, y] of [[cx, b.y], [b.x, cy], [b.x + b.width, cy], [cx, b.y + b.height]]) if (!wall.some(w => w.isPointInFill(at(x, y)))) out++; }
  return { gold: gold.length, points: wall.length, out }; });
for (const at of ['2027-03-09T10:05', '2027-03-09T19:05']) {
  r = await open(at, '', { then: dots });
  check('a gold dot inside every point of the parapet, none in the gaps', r.up && r.more.points === 21 && r.more.gold === 21 && r.more.out === 0, J(r.more));
}
// with the 24-hour clock nothing follows the figures: the clock ends where the date over it ends (R-850)
const ends = p => p.evaluate(() => { const q = s => document.querySelector(s), t = document.createRange(); t.selectNodeContents(q('.eid-clock span')); const d = document.createRange(); d.selectNodeContents(q('.eid-date'));
  const a = t.getBoundingClientRect(), b = d.getBoundingClientRect(); return document.documentElement.lang === 'en' ? a.right - b.right : a.left - b.left; });
for (const en of [false, true]) {
  r = await open('2027-05-17T10:05', '&clock=24', { en, then: ends });
  check(`the 24-hour clock stands at the page's own edge${en ? ', English' : ''}`, r.up && Math.abs(r.more) <= 2, J(r.more));
}
r = await open('2027-03-08T21:40', '&eidsaid=2027-03-09', { width: 1280, height: 720, shot: 'page-fitr-eve-720' });
check('Arabic at 1280 x 720 too', r.up && !r.bad.length, J(r.bad));
r = await open('2027-03-09T10:05', '&lowram=1&own=4&ownmode=only', { name: 'عائلة عبدالرحمن بن عبدالله' });
check('a weak TV, a long name: whole, three photos of theirs at the most', r.up && !r.bad.length && r.photos.length <= 4, J(r));
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
