// 4.5 «تكبير العيد» on the screensaver's own page (src/eid.js): its card after the prayer and its turn of the whole page, on the right days and minutes, with the file's words and no others;
// any key puts it away until the next prayer; never over an adhan, a task's card or the iftar; off without its word. Offline; SHOTS=dir keeps the pictures.   node tests/takbeer_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist'), SHOTS = process.env.SHOTS;
const WORDS = JSON.parse(readFileSync(path.join(ROOT, 'assets/shared/takbeer.json'), 'utf8')).text;
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + String(detail).slice(0, 600))); if (!ok) failed++; };
if (SHOTS) mkdirSync(SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const PLACE = 'city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0', J = JSON.stringify;
async function open(day, hash = '&takbeer=1', { en = false, width = 1920, height = 1080, at = '10:00', place = PLACE, zone = '+03:00' } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '';
    const font = process.env.WEBFONTS && /\.woff2$/.test(u) && path.join(process.env.WEBFONTS, u.split('/').pop());
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/\/master\/dist\/(eid|iftar)(-en)?\.js$/.test(u)) return r.fulfill({ path: path.join(DIST, u.split('/').pop()), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|night|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date(day + 'T' + at + ':00' + zone));
  await p.addInitScript(() => { window.TOLD = []; window.UrtvNative = { nowPlaying: () => '', adhan: () => window.PLAYS || '', reminderShown: x => window.TOLD.push(x) }; });
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + '#' + place + hash);
  await p.waitForFunction(() => EID_READY, null, { timeout: 12000 }).catch(() => errors.push('never ready'));
  await p.waitForFunction(() => EID, null, { timeout: /takbeer=1/.test(hash) ? 9000 : 500 }).catch(() => { if (/takbeer=1/.test(hash)) errors.push('eid.js never came'); });
  /** the page at a minute: 'Asr+30' is that prayer and so many minutes, else a clock's own */
  const go = async (when, wait = 60) => {
    const m = await p.evaluate(w => { const [k, a] = w.split('+'), x = PRAYERS.find(q => q.key === k); return x ? x.h * 60 + x.mi + +a : +w.split(':')[0] * 60 + +w.split(':')[1]; }, when);
    await p.clock.setFixedTime(new Date(new Date(day + 'T00:00:00' + zone).getTime() + m * 60000));
    await p.evaluate(() => { eidTick(); });
    await p.waitForTimeout(wait);
    return p.evaluate(() => {
      const c = document.querySelector('.tk-card'), e = document.querySelector('.eid.tk.on'), t = x => x ? x.textContent : '', W = innerWidth, H = innerHeight, bad = [];
      const card = !!c && !c.hidden && getComputedStyle(c).display !== 'none', root = card ? c : e;
      if (root) for (const x of root.querySelectorAll('.tk-words,.tk-name,button,.eid-over,.tk-foot>span,.tk-now b')) { const g = document.createRange(); g.selectNodeContents(x); const r = g.getBoundingClientRect(); if (r.left < 0 || r.right > W || r.top < 0 || r.bottom > H) bad.push(x.className + ' ' + [r.left, r.top, r.right, r.bottom].map(Math.round)); }
      if (card) { const a = c.querySelector('.tk-words').getBoundingClientRect(), b = c.querySelector('button').getBoundingClientRect(); if (a.left < b.right && b.left < a.right) bad.push('the words and the button run together'); }
      return { card, page: !!e, words: root ? t(root.querySelector('.tk-words')).replace(/\n/g, ' ') : '', lines: root ? t(root.querySelector('.tk-words')).split('\n').length : 0, line: t(e && e.querySelector('.eid-over')), foot: t(e && e.querySelector('.tk-foot>span')), clock: t(e && e.querySelector('.tk-now')),
        name: t(c && c.querySelector('.tk-name')), bad, greeting: !!document.querySelector('body > .eid.on:not(.tk)'), told: window.TOLD.slice() };
    });
  };
  /** the next minute that is the page's turn, from that one on */
  const turn = async from => { const m = await p.evaluate(w => { const [k, a] = w.split('+'), x = PRAYERS.find(q => q.key === k); let n = x.h * 60 + x.mi + +a; while (n % 30 !== 21) n++; return n; }, from); return Math.floor(m / 60) + ':' + m % 60; };
  const shot = async name => { if (SHOTS) { await p.waitForTimeout(1000); await p.screenshot({ path: path.join(SHOTS, name + '.png') }); } };
  return { p, go, turn, shot, errors, close: () => ctx.close() };
}
const nothing = r => !r.card && !r.page;

// ---- the card, on the days of the Adha (the day of Arafah is 15 May 2027)
let t = await open('2027-05-17'), r = await t.go('Asr+29');
check('a minute before its time: nothing', nothing(r), J(r));
r = await t.go('Asr+30'); await t.shot('saver-card-ar-1080');
check('after the iqama and the prayer its card, with the file’s words letter by letter in two lines', r.card && !r.page && r.words === WORDS && r.lines === 2 && r.name === 'تكبير العيد' && !r.bad.length, J(r));
check('the app is told a card has the keys', r.told[r.told.length - 1] === true, J(r.told));
r = await t.go('Asr+34');
check('five minutes', r.card, J(r));
r = await t.go('Asr+35');
check('and not one more', !r.card && r.told[r.told.length - 1] === false, J(r));
r = await t.go('Maghrib+20');
check('the next prayer has its own', r.card, J(r));
await t.p.keyboard.press('ArrowLeft'); r = await t.go('Maghrib+21');
check('any key puts it away, and it is not back for this prayer', nothing(r) && r.told[r.told.length - 1] === false, J(r));
r = await t.go('Isha+30');
check('but for the next one', r.card, J(r));
await t.p.evaluate(() => { window.PLAYS = JSON.stringify({ live: true, prayer: 5 }); adhanLiveTick(); }); r = await t.go('Isha+31');
check('never over an adhan', nothing(r), J(r));
await t.p.evaluate(() => { window.PLAYS = ''; adhanLiveTick(); }); r = await t.go('Isha+32');
check('and it is back when the adhan is over', r.card, J(r));
await t.p.evaluate(() => { REM_NOW = { id: 'x', text: 'x' }; EID.hush(); }); r = await t.go('Isha+33');
check('one card at a time: a task’s goes first', nothing(r), J(r));
check('no error on the page', !t.errors.length, J(t.errors));
await t.close();

// ---- the whole page, one turn of five minutes after the prayer's card
t = await open('2027-05-17'); r = await t.go(await t.turn('Maghrib+25')); await t.shot('saver-page-adha-ar-1080');
check('the days of Tashreeq: the whole page by its name, the words large, until when, and the clock', r.page && !r.card && r.words === WORDS && r.lines === 2 && r.line === 'أيام التشريق، بعد الصلاة' && r.foot === 'من فجر عرفة إلى عصر اليوم الثالث عشر' && /[٠-٩]:[٠-٩]{2}/.test(r.clock) && !r.bad.length, J(r));
check('the page has no button and takes no key', !r.told.includes(true), J(r.told));
await t.close();
t = await open('2027-05-15'); r = await t.go(await t.turn('Asr+35'));
check('the day of Arafah by its own name', r.page && r.line === 'يوم عرفة، بعد الصلاة', J(r));
check('and not before its dawn', nothing(await t.go('2:21')), '');
await t.close();
t = await open('2027-05-19'); r = await t.go('Asr+30');   // the 13th
const last = r.card; r = await t.go('Maghrib+20');
check('the thirteenth: after its Asr the last one', last && nothing(r), J(r));
await t.close();
t = await open('2027-05-14'); check('the eighth: nothing', nothing(await t.go('Asr+30')), '');
await t.close();

// ---- R-1633: last night's Isha is last night's own, not today's a day earlier (a summer in the north, where its card comes after midnight)
for (const [day, place] of [['2025-06-08', 'lat=43.4&lon=-8.4&tz=Europe/Madrid&pm=3'], ['2025-06-08', 'lat=43.4&lon=-8.4&tz=Europe/Madrid&pm=3&adj=0,0,0,0,7']]) {
  const o = await open(day, '&takbeer=1', { place, zone: '+02:00' });
  const m = await o.p.evaluate(() => { const p = riyadhParts(), y = new Date(Date.UTC(p.y, p.mo - 1, p.d - 1)), of = t => { const [h, mi] = adjustedTimes(t).Isha.split(':').map(Number); return h * 60 + mi; };
    return { last: of(computePrayers({ y: y.getUTCFullYear(), mo: y.getUTCMonth() + 1, d: y.getUTCDate() })), today: of(computePrayers()) }; });
  const from = m.last - 1440 + 30, clock = n => Math.floor(n / 60) + ':' + n % 60;
  const a = await o.go(clock(from - 1)), b = await o.go(clock(from)), c = await o.go(clock(from + 4)), d = await o.go(clock(from + 5));
  check(`R-1633: ${day}: last night's Isha ${clock(m.last)}, today's ${clock(m.today)}: the card from its own minute and five of them`, m.today > m.last && from > 0 && nothing(a) && b.card && c.card && nothing(d), J([m, a.card, b.card, c.card, d.card]));
  await o.close();
}

// ---- the Fitr: only when it is sure
t = await open('2027-03-08'); r = await t.go(await t.turn('Isha+35'));
check('the 29th of Ramadan with no answer: nothing, not its card either', nothing(r) && nothing(await t.go('Isha+30')), J(r));
await t.close();
t = await open('2027-03-08', '&eidsaid=2027-03-09&takbeer=1'); r = await t.go(await t.turn('Isha+35')); await t.shot('saver-page-fitr-ar-1080');
check('they said: tomorrow. The eve, until the Eid prayer, with no hour', r.page && r.line === 'ليلة العيد، وقت التكبير' && r.foot === 'إلى صلاة العيد' && !r.bad.length, J(r));
check('and after its Isha the card; the greeting that is off stays off', (r = await t.go('Isha+30')).card && !r.greeting, J(r));
await t.close();
t = await open('2027-03-09'); r = await t.go('Fajr+35');
check('the morning after the dawn', r.card, J(r));
check('after the Dhuhr the Eid was prayed', nothing(await t.go('Dhuhr+30')), '');
await t.close();

// ---- beside the greeting, and what it is not in
t = await open('2027-05-17', '&eid=1&takbeer=1'); r = await t.go(await t.turn('Asr+35'), 1100);
check('the greeting has its twenty minutes and the takbeer its five: never both', r.page && !r.greeting, J(r));
r = await t.go('16:35', 1100);
check('then the greeting again', !r.page && r.greeting, J(r));
await t.close();
for (const h of ['', '&eid=1', '&takbeer=0']) { t = await open('2027-05-17', h); r = await t.go('Asr+30'); check('off by itself: ' + (h || 'no word'), nothing(r), J(r)); await t.close(); }
t = await open('2027-05-17', '&off=prayer&takbeer=1'); check('and with the prayers’ part off', nothing(await t.go('Asr+30')), ''); await t.close();
t = await open('2027-05-17', '&clean=1&takbeer=1'); r = await t.go(await t.turn('Asr+35')); check('the clean page keeps its photo: no whole page there', !r.page, J(r)); await t.close();

// ---- English, small, weak
for (const [en, w, h] of [[true, 1920, 1080], [false, 1280, 720], [true, 1280, 720]]) {
  const n = (en ? 'en-' : 'ar-') + h;
  t = await open('2027-05-17', '&takbeer=1', { en, width: w, height: h }); r = await t.go('Asr+30'); await t.shot('saver-card-' + n);
  check(`${n}: the card, its words the same Arabic, nothing cut`, r.card && r.words === WORDS && !r.bad.length && (!en || r.name === 'Eid takbir'), J(r));
  r = await t.go(await t.turn('Asr+35')); await t.shot('saver-page-adha-' + n);
  check(`${n}: the page too`, r.page && r.words === WORDS && !r.bad.length && (!en || !/[\u0600-\u06FF]/.test(r.line + r.foot + r.clock)), J(r));
  await t.close();
  t = await open('2027-03-08', '&eidsaid=2027-03-09&takbeer=1', { en, width: w, height: h }); r = await t.go(await t.turn('Isha+35')); await t.shot('saver-page-fitr-' + n);
  check(`${n}: the eve of the Fitr`, r.page && !r.bad.length && !t.errors.length, J(r));
  await t.close();
}
t = await open('2027-05-17', '&lowram=1&takbeer=1'); r = await t.go(await t.turn('Asr+35')); check('a weak TV: the same, at once', r.page && !t.errors.length, J(r)); r = await t.go('Isha+0'); check('and gone at once', nothing(r) && !await t.p.evaluate(() => document.documentElement.classList.contains('eidup')), J(r)); await t.close();
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
