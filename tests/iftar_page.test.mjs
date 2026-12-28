// 4.5 «رمضان في البيت» on the screensaver (#iftar, #suhoor, #taraweeh): the page's own copy of the rule on the cases IftarPlan.java runs (tests/iftar_cases.tsv), then the page itself with
// its own prayer times and calendar: a first and a last evening of 29 and of 30 days, the person's «فرق التاريخ الهجري», a wrong clock, a TV turned on two minutes late, the keys, and that a
// second changes a digit and nothing else. Its code is dist/iftar.js, read by the page only in Ramadan and only from its own build. Offline.
//   node tests/iftar_page.test.mjs      (SHOTS=<dir> writes a picture of each; WEBFONTS=<dir> the TV's fonts for them)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { hear, heard } from './our_letters.mjs';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const SHOTS = process.env.SHOTS;
if (SHOTS) mkdirSync(SHOTS, { recursive: true });

// ---- the rule alone, on the shared cases
const src = readFileSync(path.join(ROOT, 'src/iftar.js'), 'utf8');
const cut = src.slice(src.indexOf('const IFT_AFTER ='), src.indexOf('function iftarDay('));
const rule = new Function('pad', cut + '; return (now, f, m, month, lead, suhoor) => { const ph = iftarPhase(now, f, m, month, lead, suhoor); return !ph ? "-" : ph === "after" ? ph : ph + " " + iftarDigits(iftarLeft(now, ph === "suhoor" ? f : m), ph === "last"); };')(n => String(n).padStart(2, '0'));
let same = 0, cases = readFileSync(path.join(ROOT, 'tests/iftar_cases.tsv'), 'utf8').split('\n').filter(l => l && l[0] !== '#').map(l => l.split('\t'));
for (const [now, f, m, month, lead, suhoor, want, note] of cases) {
  const day = now.slice(0, 10), at = t => t === '-' ? 0 : Date.parse(`${day}T${t}${t.length < 6 ? ':00' : ''}+03:00`), got = rule(at(now.slice(11)), at(f), at(m), +month, +lead, +suhoor);
  if (got === want) same++; else check('the page and the home agree: ' + note, false, `${got}, wanted ${want}`);
}
check(`the page's rule gives the home's answer in all ${cases.length} cases`, same === cases.length && same > 30, String(same));

// ---- the page
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(at, hash, { en = false, width = 1920, height = 1080, native = '', part = null } = {}) {
  const asked = [];
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '', name = u.split('/').pop();
    const font = process.env.WEBFONTS && /\.woff2$/.test(name) && path.join(process.env.WEBFONTS, name);
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|fonts|night)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    const own = /^dist\/((?:iftar|eid)(?:-en)?\.js)$/.exec(rel);   // the test's browser reads no file: XHR (the TV's WebView does, before it asks the repository)
    if (own) { if (own[1].startsWith('iftar')) asked.push(own[1]); return r.fulfill({ body: part === null || own[1].startsWith('eid') ? readFileSync(path.join(DIST, own[1]), 'utf8') : part, contentType: 'text/javascript', headers: { 'Access-Control-Allow-Origin': '*' } }); }
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  if (native) await p.addInitScript(native);
  await p.clock.install({ time: new Date(at) });
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + `#city=${en ? 'Riyadh' : 'الرياض'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&formstyle=letters&design=clean&adhanbar=1&` + hash);
  await p.clock.pauseAt(new Date(Date.parse(at) + 20000));   // the page has its own time to load; from here the clock moves only when the test says
  await p.clock.runFor(1000);
  await hear(p);
  return { p, ctx, errors, asked, tick: ms => p.clock.runFor(ms), read: () => p.evaluate(() => {
    const e = document.querySelector('.ift'), q = c => e.querySelector(c).textContent;
    return e && { ph: e.className.split(' ')[1], n: q('.ift-n'), l: q('.ift-l'), a: q('.ift-a'), w: q('.ift-w'), d: q('.ift-d'), c: q('.ift-c'), b: [...e.querySelectorAll('.ift-bx div')].map(x => x.children[0].textContent + '=' + x.children[1].textContent) };
  }), maghrib: () => p.evaluate(() => { const x = PRAYERS.find(q => q.key === 'Maghrib'), f = PRAYERS.find(q => q.key === 'Fajr'), i = PRAYERS.find(q => q.key === 'Isha'); return [x, f, i].map(t => pad(t.h) + ':' + pad(t.mi)); }) };
}
// the city's own times of a day, asked of the page itself: the cases below count from them
const times = {};
async function day(date) {
  if (times[date]) return times[date];
  const o = await open(date + 'T09:00:00Z', 'digits=hindi');
  times[date] = await o.maghrib();
  await o.ctx.close();
  return times[date];
}
const at = async (date, before) => new Date(Date.parse(`${date}T${(await day(date))[0]}:00+03:00`) - before * 1000 - 21000).toISOString();   // the page is read 21 s after it opens
const shot = async (o, name) => { if (SHOTS) { await o.p.waitForTimeout(700); await o.p.screenshot({ path: path.join(SHOTS, name + '.png') }); } };
const hindi = s => s.replace(/\d/g, d => '٠١٢٣٤٥٦٧٨٩'[d]);
const ON = 'iftar=15';

{   // an evening in the middle of Ramadan 1448, second by second
  const o = await open(await at('2027-02-19', 252), ON), [m, , i] = await day('2027-02-19'), [, f] = await day('2027-02-20');
  let r = await o.read();
  check('four minutes and twelve seconds before Maghrib: the countdown', r && r.ph === 'iftar' && r.n === '٠٤:١٢' && r.l === 'باقي على الإفطار', JSON.stringify(r));
  const t = s => { const [h, mi] = s.split(':'); return hindi(`${+h % 12 || 12}:${mi}`); };
  check('the adhan with its time, the day and the city', r.a === `أذان المغرب ${t(m)} م` && r.d === '١٢ رمضان ١٤٤٨' && r.c.startsWith('الرياض'), JSON.stringify(r));
  check('the three boxes: التراويح after Isha with Isha\'s time, الإمساك tomorrow\'s Fajr, ورد اليوم the day\'s part', r.b.join('|') === `التراويح=بعد العشاء ${t(i)} م|الإمساك=${t(f)} ص|ورد اليوم=الجزء ١٢`, r.b.join('|'));
  check('the thin bar does not say the same adhan', await o.p.evaluate(() => document.getElementById('adbar').hidden));
  await shot(o, 'saver-iftar-ar-1080');
  // only a digit changes: what is written in ten seconds
  await o.p.evaluate(() => { window.__m = []; new MutationObserver(l => l.forEach(x => window.__m.push((x.target.nodeType === 3 ? x.target.parentNode : x.target).tagName + '.' + ((x.target.closest || (() => null)).call(x.target, '.ift-n') ? 'n' : x.target.parentElement && x.target.parentElement.closest('.ift-n') ? 'n' : '?')))).observe(document.querySelector('.ift'), { subtree: true, childList: true, characterData: true, attributes: true }); });
  const boxes = () => o.p.evaluate(() => JSON.stringify([...document.querySelectorAll('.ift-n i')].map(x => { const r = x.getBoundingClientRect(); return [r.left, r.width].map(Math.round); })));
  const before = await boxes();
  await o.tick(10000);
  r = await o.read();
  const wrote = await o.p.evaluate(() => window.__m);
  check('ten seconds later ten less; only digits were written, at most one or two a second', r.n === '٠٤:٠٢' && wrote.length >= 10 && wrote.length <= 14 && wrote.every(x => x.endsWith('n')), r.n + ' ' + JSON.stringify(wrote));
  check('no digit moved', await boxes() === before);
  await o.tick(183000);
  r = await o.read();
  check('the last minute: the seconds alone, no boxes', r.ph === 'last' && /^[٠-٩]{1,2}$/.test(r.n) && await o.p.evaluate(() => getComputedStyle(document.querySelector('.ift-bx')).display === 'none'), JSON.stringify(r));
  await o.tick(32000);
  await shot(o, 'saver-last-ar-1080');
  await o.tick(33000);
  r = await o.read();
  check('Maghrib: one calm line, no digits', r && r.ph === 'after' && r.w === 'تقبّل الله' && await o.p.evaluate(() => getComputedStyle(document.querySelector('.ift-n')).display === 'none' && getComputedStyle(document.querySelector('.ift-w')).display !== 'none'), JSON.stringify(r));
  await shot(o, 'saver-after-ar-1080');
  await o.tick(10 * 60000);
  check('ten minutes after: gone, and the screensaver as it was', await o.read() === null && await o.p.evaluate(() => !document.documentElement.classList.contains('iftar') && getComputedStyle(document.querySelector('.stage')).visibility === 'visible'));
  check('no error on the page', !o.errors.length, o.errors.join(' | '));
  await o.ctx.close();
}
const seen = async (name, date, before, hash, want, opt) => {
  const o = await open(await at(date, before), hash, opt), r = await o.read();
  check(name, want(r) && !o.errors.length, JSON.stringify(r) + o.errors.join('|'));
  if (opt && opt.shot) await shot(o, opt.shot);
  await o.ctx.close();
};
const none = r => r === null, up = (ph, d) => r => !!r && r.ph === ph && (!d || r.d === d);
await seen('sixteen minutes before: not yet', '2027-02-19', 960, ON, none);
await seen('no word in the address (off, or no city chosen): never', '2027-02-19', 300, 'digits=hindi', none);
await seen('a number that is not offered: never', '2027-02-19', 300, 'iftar=600', none);
await seen('the night before day 1 has no iftar', '2027-02-07', 300, ON, none);
await seen('the first evening', '2027-02-08', 300, ON, r => up('iftar', '١ رمضان ١٤٤٨')(r) && r.b[2] === 'ورد اليوم=الجزء ١');
await seen('the last evening of 29 days says العشاء and الفجر, no taraweeh and no imsak', '2027-03-08', 300, ON, r => up('iftar', '٢٩ رمضان ١٤٤٨')(r) && r.b[0].startsWith('العشاء=') && r.b[1].startsWith('الفجر=') && r.b[2].endsWith('الجزء ٢٩'), { shot: 'saver-last-evening-ar-1080' });
await seen('the day after 29: nothing', '2027-03-09', 300, ON, none);
await seen('the 29th of a Ramadan of 30 days is not its last evening', '2030-02-02', 300, ON, r => up('iftar', '٢٩ رمضان ١٤٥١')(r) && r.b[0].startsWith('التراويح='));
await seen('the last evening of 30 days: part 30', '2030-02-03', 300, ON, r => up('iftar', '٣٠ رمضان ١٤٥١')(r) && r.b[0].startsWith('العشاء=') && r.b[2].endsWith('الجزء ٣٠'));
await seen('the person\'s own day (one more): the evening before day 1 is their first', '2027-02-07', 300, ON + '&hijri=1', up('iftar', '١ رمضان ١٤٤٨'));
await seen('the person\'s own day (one less): the calendar\'s first is still Shaaban', '2027-02-08', 300, ON + '&hijri=-1', none);
// one calendar: what the family answered to «العيد بكرة؟» (#eidsaid, EidRule.house) decides these evenings (tests/one_calendar_test.py runs every one of them beside the home's rule)
await seen('they said no on the 29th: another night of Ramadan comes, التراويح and الإمساك', '2027-03-08', 300, ON + '&eidsaid=2027-03-10', r => up('iftar', '٢٩ رمضان ١٤٤٨')(r) && r.b[0].startsWith('التراويح=') && r.b[1].startsWith('الإمساك='));
await seen('they said no: the thirtieth evening has its countdown, and is the last', '2027-03-09', 300, ON + '&eidsaid=2027-03-10', r => up('iftar', '٣٠ رمضان ١٤٤٨')(r) && r.b[0].startsWith('العشاء=') && r.b[2].endsWith('الجزء ٣٠'), { shot: 'saver-thirtieth-ar-1080' });
await seen('they said no: nothing on the evening of their Eid', '2027-03-10', 300, ON + '&eidsaid=2027-03-10', none);
await seen('they said yes on the 29th of thirty days: that evening is the last', '2030-02-02', 300, ON + '&eidsaid=2030-02-03', r => up('iftar', '٢٩ رمضان ١٤٥١')(r) && r.b[0].startsWith('العشاء='));
await seen('they said yes: the next day has no countdown', '2030-02-03', 300, ON + '&eidsaid=2030-02-03', none);
{   // the date line, and Ramadan's own card, on the same evenings
  const line = async (at, hash) => {
    const o = await open(at, hash), r = await o.p.evaluate(() => { tickDates(); tickOccasion(); const t = i => document.getElementById(i).textContent; return [t('hijri'), t('occ-label')]; });
    await o.ctx.close();
    return r;
  };
  let r = await line('2027-03-09T18:00:00Z', 'digits=hindi&eidsaid=2027-03-10');
  check('the thirtieth in words, and after its iftar the card waits for the Eid, not for an imsak that does not come', r[0].includes('٣٠ رمضان ١٤٤٨') && r[1].startsWith('عيد الفطر'), r.join(' | '));
  r = await line('2027-03-09T18:00:00Z', 'digits=hindi&datenum=1&eidsaid=2027-03-10');
  check('and in numbers', r[0].includes('٣٠/٠٩/١٤٤٨'), r[0]);
  r = await line('2027-03-08T18:00:00Z', 'digits=hindi&eidsaid=2027-03-10');
  check('after the 29th iftar of a house that fasts tomorrow: the imsak', r[1] === 'الإمساك', r.join(' | '));
  r = await line('2027-03-09T18:00:00Z', 'digits=hindi');
  check('nobody answered: the calendar, as always', r[0].includes('١ شوال ١٤٤٨'), r[0]);
}
await seen('a TV turned on two minutes after Maghrib: the calm line, no countdown', '2027-02-19', -120, ON, up('after'));
await seen('a clock of a factory\'s year: nothing', '2024-03-15', 300, ON, none);
await seen('a clock the app knows is wrong: nothing', '2027-02-19', 300, ON, none, { native: 'window.UrtvNative = {clockOff: () => "1"};' });
await seen('Maghrib does not show on this TV\'s screen: nothing', '2027-02-19', 300, 'digits=hindi&' + ON, none, { native: 'window.UrtvNative = {adhan: () => JSON.stringify({live: false, hide: 16})};' });
await seen('closed on the home this evening: not here either', '2027-02-19', 300, ON, none, { native: 'window.UrtvNative = {adhan: () => JSON.stringify({live: false, iftar_off: "2027-02-19"})};' });
await seen('closed yesterday: it comes', '2027-02-19', 300, ON, up('iftar'), { native: 'window.UrtvNative = {adhan: () => JSON.stringify({live: false, iftar_off: "2027-02-18"})};' });
await seen('the prayer part is off: nothing', '2027-02-19', 300, ON + '&off=prayer', none);
await seen('the mosque\'s own time', '2027-02-19', 300, ON + '&taraweeh=20:15', r => !!r && r.b[0] === 'التراويح=٨:١٥ م');
await seen('English, and it fits', '2027-02-19', 300, ON, r => !!r && r.l === 'Time left to iftar' && /^After Isha /.test(r.b[0].split('=')[1]) && r.b[2] === 'Daily Quran=Juz 12', { en: true, shot: 'saver-iftar-en-1080' });
await seen('720 lines', '2027-02-19', 300, ON, up('iftar'), { width: 1280, height: 720, shot: 'saver-iftar-ar-720' });
await seen('English at 720', '2027-02-19', 300, ON, up('iftar'), { en: true, width: 1280, height: 720, shot: 'saver-iftar-en-720' });
await seen('a weak TV', '2027-02-19', 300, ON + '&lowram=1', up('iftar'));

{   // the part's file: read only when it can be needed, never another build's, and without it the screensaver is as it was
  let o = await open(await at('2027-02-07', 300), ON);
  check('before Ramadan its code is not even read', !o.asked.length);
  await o.ctx.close();
  o = await open(await at('2027-02-19', 300), 'digits=hindi');
  check('off: its code is not read in Ramadan either', !o.asked.length);
  await o.ctx.close();
  o = await open(await at('2027-02-19', 300), ON, { part: "'IFTAR_BUILD:19990101000000:'; IFTAR = {tick(){ document.body.innerHTML = 'WRONG'; }};" });
  check('another build\'s code is never run; the screensaver goes on with its own bar', o.asked.length === 1 && await o.read() === null && !o.errors.length && await o.p.evaluate(() => !IFTAR && !/WRONG/.test(document.body.textContent) && !document.getElementById('adbar').hidden), o.asked.join() + o.errors.join('|'));
  await o.tick(290000);
  check('…and it is asked for again after five minutes, not every few seconds', o.asked.length === 2, String(o.asked.length));
  await o.ctx.close();
  o = await open('2027-02-07T20:59:00.000Z', ON);
  const early = o.asked.length;
  await o.tick(60000);
  check('a screensaver that is on as Ramadan begins reads it then', !early && o.asked.length === 1, early + ' ' + o.asked.length);
  await o.ctx.close();
}
{   // before the imsak, only when asked for
  const [, f] = await day('2027-02-19'), t = new Date(Date.parse(`2027-02-19T${f}:00+03:00`) - 25 * 60000 - 21000).toISOString();
  let o = await open(t, ON), r = await o.read();
  check('before the imsak: nothing as a rule', r === null, JSON.stringify(r));
  await o.ctx.close();
  o = await open(t, 'suhoor=30'); r = await o.read();
  check('before the imsak, when asked for', r && r.ph === 'suhoor' && r.n === '٢٥:٠٠' && r.l === 'باقي على الإمساك' && r.b[0].startsWith('الإفطار=') && /^مدة الصيام=١٢:\S\S ساعة$/.test(r.b[1]), JSON.stringify(r));
  await shot(o, 'saver-suhoor-ar-1080');
  await o.tick(25 * 60000 + 2000);
  check('at the imsak it goes', await o.read() === null);
  await o.ctx.close();
}
{   // the keys, with the app's own bridge
  const native = 'window.__c = []; window.UrtvNative = {reminderShown: v => __c.push("shown " + v), iftarClosed: k => __c.push("closed " + k)};';
  const o = await open(await at('2027-02-19', 300), ON, { native });
  const said = () => o.p.evaluate(() => __c.splice(0).join(','));
  check('it takes the keys while it is up', await said() === 'shown true');
  check('OK and an arrow are the screensaver\'s own: it ends, and the evening is not closed', await o.p.evaluate(() => [reminderKey('ok'), reminderKey('move'), reminderKey('away')].join()) === 'false,false,false' && await said() === '' && await o.read() !== null);
  check('Back closes it and the screensaver stays', await o.p.evaluate(() => reminderKey('back')) === true && await o.read() === null);
  check('the home is told which evening', await said() === 'closed 2027-02-19,shown false');
  await o.tick(40000);
  check('it does not come back that evening', await o.read() === null);
  await o.p.reload(); await o.tick(3000);
  check('nor after a restart', await o.read() === null);
  await o.ctx.close();
}
{   // the adhan's bar and a task's card lie over it
  const o = await open(await at('2027-02-19', -30), ON, { native: 'window.UrtvNative = {adhan: () => JSON.stringify({live: true, prayer: 4, any: true, hide: 0}), reminderShown: () => 0};' });
  await o.tick(4000);
  const z = await o.p.evaluate(() => { const n = c => +getComputedStyle(document.querySelector(c)).zIndex; return [document.getElementById('adbar').hidden, n('.ift'), n('.adbar'), n('.rm'), n('.dimmer')]; });
  check('while the adhan sounds its bar is over the calm line, a card over both, the night\'s dimmer over all', z[0] === false && z[1] < z[2] && z[2] < z[3] && z[3] < z[4], z.join());
  await o.ctx.close();
}
{   // R-825: the third box and the family's khatma, asked of the app
  const native = n => `window.UrtvNative = {khatmaNext: () => '${n}'};`;
  for (const [n, want, what] of [['7', 'ختمة البيت=الجزء ٧', 'a khatma runs: its next part nobody has read'], ['', 'ورد اليوم=الجزء ١٢', 'none runs (or guests are there): the day\'s part'], ['31', 'ورد اليوم=الجزء ١٢', 'a word that is no part: the day\'s']]) {
    const o = await open(await at('2027-02-19', 300), ON, { native: native(n) }), r = await o.read();
    check(what, r && r.b[2] === want, JSON.stringify(r));
    if (n === '7') await shot(o, 'saver-iftar-khatma-ar-1080');
    await o.ctx.close();
  }
}
{   // R-826: the source's own times come while it counts: the digits and the words follow
  const o = await open(await at('2027-02-19', 300), ON), a = await o.read();
  await o.p.evaluate(() => { const x = PRAYERS.find(q => q.key === 'Maghrib'); x.mi += 2; if (x.mi > 59) { x.mi -= 60; x.h++; } });
  await o.tick(1000);
  const b = await o.read();
  check('two minutes later in the source: two minutes more, and the adhan\'s new time under them', a.n === '٠٥:٠٠' && b.n === '٠٦:٥٩' && a.a !== b.a && /^أذان المغرب ٥:٥/.test(b.a), JSON.stringify([a.n, a.a, b.n, b.a]));
  await o.ctx.close();
}
{   // 4.5: one full page at a time. On the last evening the countdown and its calm line are first; the Eid's greeting comes the moment they have gone
  const eid = o => o.p.evaluate(() => { const e = document.querySelector('body > .eid'); return e ? e.querySelector('.eid-title').textContent : ''; });
  for (const [date, said, which] of [['2027-03-08', '2027-03-09', 'the 29th, and they said the Eid is tomorrow'], ['2027-03-09', '2027-03-10', 'the 30th they said they fast']]) {
    const o = await open(await at(date, 40), ON + '&eid=1&eidsaid=' + said);
    let r = await o.read();
    check(which + ': the countdown alone', r && r.ph === 'last' && await eid(o) === '', JSON.stringify(r));
    await o.tick(90000);
    r = await o.read();
    check(which + ': after the adhan its calm line, and no greeting over it', r && r.ph === 'after' && await eid(o) === '' && await o.p.evaluate(() => EID !== null && !EID_UP), JSON.stringify([r, await eid(o)]));
    await o.tick(9 * 60000 + 20000);
    check(which + ': when it goes the greeting is there', await o.read() === null && await eid(o) === 'بكرة العيد', await eid(o));
    await o.ctx.close();
  }
  const o = await open(await at('2027-03-08', -120), ON + '&eid=1&eidsaid=2027-03-09');   // turned on two minutes after Maghrib
  const r = await o.read();
  check('turned on in between: the calm line, never the two over each other', r && r.ph === 'after' && await eid(o) === '', JSON.stringify([r, await eid(o)]));
  check('Back closes the line and the greeting comes', await o.p.evaluate(() => reminderKey('back')) === true && await o.read() === null && await eid(o) === 'بكرة العيد', await eid(o));
  await o.ctx.close();
}
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
process.exit(failed ? 1 : 0);
