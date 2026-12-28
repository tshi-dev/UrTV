// «العدّ التنازلي», the better card (#cdmore=salary,citizen,school beside #cd=): the days of the salary and «حساب المواطن» with their weekend rule, checked against a
// second reckoning written here and against days that really came; several at once, the nearest one big with its thin line; the old settings (cd=, cdname=, cd=school) as
// they were; the same words on the screensaver, the home's card, the couch row and the large card, Arabic and English. Offline.
//   node tests/countdown_card.test.mjs      (SHOTS=<dir> writes a picture of each; WEBFONTS=<dir> the TV's fonts for them)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { existsSync, mkdirSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const SCHOOL = { source: 'test', breaks: [{ name: 'إجازة نص السنة', from: '2027-01-08', to: '2027-01-16' }, { name: 'إجازة العيد', from: '2027-03-05', to: '2027-03-20' }] };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
let asked = [];
async function open(hash, { file = 'tv.html', at = '2026-12-24T09:00:00Z', width = 1920, height = 1080, school = true } = {}) {
  asked = [];
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '', name = u.split('/').pop();
    if (/calendar\/sa-school\.json$/.test(u)) { asked.push(u); return school ? r.fulfill({ json: SCHOOL, headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort(); }
    const font = process.env.WEBFONTS && /\.woff2$/.test(name) && path.join(process.env.WEBFONTS, name);
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  p.on('console', m => { if (m.type() === 'error' && /UrTV card/.test(m.text())) errors.push(m.text()); });
  await p.clock.setFixedTime(new Date(at));
  await p.goto('file://' + path.join(DIST, file) + `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&` + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 8000 }).catch(() => errors.push('never revealed'));
  await p.waitForTimeout(500);
  return { p, ctx, errors };
}
const DAY = 864e5, utc = s => Date.parse(s + 'T12:00:00Z'), iso = t => new Date(t).toISOString().slice(0, 10);

{   // ---- the rule: a second reckoning, every day of the month, every month of five years (every weekday, month ends, February with 28 and 29 days, the year's end)
  const { p, ctx, errors } = await open('panel=countdown');
  const got = await p.evaluate(() => { const o = []; for (let y = 2026; y < 2031; y++) for (let m = 0; m < 12; m++) for (let d = 1; d < 32; d++) o.push([y, m, d, payDay(y, m, d)]); return o; });
  const seen = new Set();
  const bad = got.filter(([y, m, d, t]) => {
    let c = new Date(Date.UTC(y, m, 1, 12));
    while (c.getUTCDate() < d && new Date(c.getTime() + DAY).getUTCMonth() === m) c = new Date(c.getTime() + DAY);
    const w = 'Sun Mon Tue Wed Thu Fri Sat'.split(' ')[c.getUTCDay()];
    seen.add(w);
    return t !== c.getTime() + (w === 'Fri' ? -DAY : w === 'Sat' ? DAY : 0);
  });
  check(`the rule: ${got.length} days, every weekday`, !bad.length && seen.size === 7, JSON.stringify(bad.slice(0, 3)));
  check('never on a Friday or a Saturday', got.every(x => ![5, 6].includes(new Date(x[3]).getUTCDay())));
  // days that came: the salary of 2026 on Thursday 26 February, 26 March and 26 November and on Sunday 28 June; «حساب المواطن» on 11 January, 9 April, 9 July, 11 October
  const real = await p.evaluate(() => [[27, 1], [27, 2], [27, 5], [27, 10], [10, 0], [10, 3], [10, 6], [10, 9]].map(([d, m]) => new Date(payDay(2026, m, d)).toISOString().slice(5, 10)));
  check('the days that came in 2026', real.join() === '02-26,03-26,06-28,11-26,01-11,04-09,07-09,10-11', real.join());
  // the next one from every day of three years: never before today, never a month skipped, the one before it behind today
  const run = await p.evaluate(() => { const o = []; for (const dom of [1, 10, 27, 29, 30, 31]) for (let t = Date.UTC(2026, 0, 1, 12); t < Date.UTC(2029, 0, 1, 12); t += 864e5) { const q = payNext(dom, t); o.push([dom, t, q.on, q.was]); } return o; });
  const off = run.filter(([, t, on, was]) => !(on >= t && was < t && (on - was) / DAY >= 26 && (on - was) / DAY <= 34));
  check(`the next one, from each of ${run.length} days`, !off.length, JSON.stringify(off.slice(0, 2).map(x => [x[0], ...x.slice(1).map(iso)])));
  const at = (dom, day) => p.evaluate(([d, t]) => new Date(payNext(d, t).on).toISOString().slice(0, 10), [dom, utc(day)]);
  check('the day itself is today', await at(27, '2026-12-27') === '2026-12-27');
  check('the day after it: next month, over the year\'s end', await at(27, '2026-12-28') === '2027-01-27');
  check('the 1st on a Friday comes on the last day of the year before', await at(1, '2026-12-31') === '2026-12-31' && await at(1, '2026-12-28') === '2026-12-31');
  check('the 31st on a Saturday comes on the 1st of the next month', await at(31, '2026-10-31') === '2026-11-01' && await at(31, '2026-11-01') === '2026-11-01');
  check('the 31st in a month of 30 days: its last one', await at(31, '2026-11-02') === '2026-11-30');
  check('the 30th in February: its last one, moved the same way (28 February 2026 is a Saturday)', await at(30, '2026-02-10') === '2026-03-01');
  check('the rule: no script errors', !errors.length, errors.join('; '));
  await ctx.close();
}
const list = p => p.evaluate(() => countdownList().slice(0, 5).map(x => [x.name, x.n]));
{   // ---- what is asked for, and nothing else
  const all = 'cd=2027-02-01&cdname=' + encodeURIComponent('رحلة') + '&cdmore=salary,citizen,school';
  let r = await open('panel=countdown&' + all), l = await list(r.p);
  check('several at once, the nearest first', JSON.stringify(l.slice(0, 4)) === JSON.stringify([['الراتب', 3], ['إجازة نص السنة', 15], ['حساب المواطن', 17], ['رحلة', 39]]), JSON.stringify(l));
  check('the school file asked once', asked.length === 1, String(asked.length));
  await r.ctx.close();
  r = await open('panel=countdown&cdmore=salary,citizen'); l = await list(r.p);
  check('the monthly days ask nothing of the network', !asked.length && l[0][0] === 'الراتب' && l[1][0] === 'حساب المواطن', JSON.stringify(l));
  await r.ctx.close();
  r = await open('panel=countdown&cdmore=salary-1'); l = await list(r.p);
  check('a day the person chose: the 1st, a Friday, so Thursday the 31st', JSON.stringify(l[0]) === JSON.stringify(['الراتب', 7]), JSON.stringify(l));
  await r.ctx.close();
  for (const bad of ['cdmore=', 'cdmore=salary-32', 'cdmore=salary-0', 'cdmore=<b>x</b>,rent', 'cdmore=constructor,toString']) {
    r = await open('panel=countdown&' + bad); l = await list(r.p);
    check(`${bad}: as with nothing asked`, l[0][0] === 'رمضان', JSON.stringify(l));
    await r.ctx.close();
  }
  // the old settings: the own date first whatever its day, then the occasions; the school break in its place
  r = await open('panel=countdown&cd=2027-06-01&cdname=' + encodeURIComponent('رحلة')); l = await list(r.p);
  check('cd= alone: the own date first, then the occasions, as before', l[0][0] === 'رحلة' && l[1][0] === 'رمضان', JSON.stringify(l));
  await r.ctx.close();
  r = await open('panel=countdown&cd=school'); l = await list(r.p);
  check('cd=school alone: the next break first', l[0][0] === 'إجازة نص السنة' && l[0][1] === 15, JSON.stringify(l));
  await r.ctx.close();
  r = await open('panel=countdown&cd=school&cdmore=school,salary'); l = await list(r.p);
  check('cd=school and school again: one break, not two', l.filter(x => x[0] === 'إجازة نص السنة').length === 1 && l[0][0] === 'الراتب', JSON.stringify(l));
  await r.ctx.close();
  // the day turns at midnight in Riyadh
  r = await open('panel=countdown&cdmore=salary', { at: '2026-12-26T21:05:00Z' });
  const day = await r.p.evaluate(() => [...document.querySelector('.cdb').children].map(e => e.className + ':' + e.textContent));
  check('after midnight in Riyadh it is «اليوم», its line full', day[1] === 'v:اليوم' && day.length === 3 && await r.p.evaluate(() => document.querySelector('.cdl b').style.width) === '100%', JSON.stringify(day));
  await r.ctx.close();
}
{   // ---- the screensaver's slot shows the nearest one
  let r = await open('slot=countdown&panel=year&cdmore=salary,citizen');
  let t = await r.p.evaluate(() => [slotNow(), document.getElementById('slot-label').textContent, document.getElementById('match-row').textContent]);
  check('the slot: the nearest day by its name', t[0] === 'countdown' && t[1] === 'الراتب' && /٣/.test(t[2]) && /٢٧ ديسمبر/.test(t[2]), JSON.stringify(t));
  await r.ctx.close();
}
const FULL = 'cdmore=salary,citizen,school', shot = async (p, name) => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') }); };
// a word cut, or outside its card
const cut = p => p.evaluate(() => [...document.querySelectorAll('.mid .week')].flatMap(w => { const b = w.getBoundingClientRect(); return [...w.querySelectorAll('span,.cfl,.cfm,.cfs div,.hl,.hm,.hs,.hx b')].filter(e => e.offsetParent && e.textContent.trim()).filter(e => {
  const g = document.createRange(); g.selectNodeContents(e); const q = g.getBoundingClientRect(); return q.left < b.left - 1 || q.right > b.right + 1 || q.bottom > b.bottom + 1.5 || getComputedStyle(e).textOverflow === 'ellipsis' && e.scrollWidth > e.clientWidth + 1; }).map(e => e.className + ':' + e.textContent); }));
for (const file of ['tv.html', 'tv-en.html']) for (const [width, height] of [[1920, 1080], [1280, 720]]) {
  const ar = file === 'tv.html', tag = `${ar ? 'ar' : 'en'}-${height}`, u = height / 1080;
  {   // the card beside the clock
    const { p, ctx, errors } = await open('panel=countdown&' + FULL, { file, width, height });
    const c = await p.evaluate(() => { const b = document.querySelector('li.cdb'), l = b && b.querySelector('.cdl b'); return { k: b.querySelector('.k').textContent, v: b.querySelector('.v').textContent, r: b.querySelector('.r').textContent, w: l && l.style.width, big: parseFloat(getComputedStyle(b.querySelector('.v')).fontSize), row: parseFloat(getComputedStyle(document.querySelector('li.cdr .v')).fontSize), rows: [...document.querySelectorAll('li.cdr')].map(e => e.textContent) }; });
    check(`${tag} the card: the nearest one big with its line, the next ones under it`, c.k === (ar ? 'الراتب' : 'Salary') && (ar ? /^بعد ٣ أيام$/ : /^In 3 days$/).test(c.v) && (ar ? /٢٧ ديسمبر/ : /27/).test(c.r) && c.w === '90%' && c.big > c.row * 1.6 && c.rows.length === 3, JSON.stringify(c));
    check(`${tag} the card: nothing cut, no errors`, !errors.length && !(await cut(p)).length, JSON.stringify([errors, await cut(p)]));
    await shot(p, `countdown-saver-${tag}`);
    await ctx.close();
  }
  for (const [look, w, h, q] of [['couch', 1548, 128, 'row=1&couch=1'], ['hero', 1000, 388, 'hero=1']]) {
    const { p, ctx, errors } = await open(`widget=1&live=1&${q}&u=${u}&home_panel=countdown&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,0.8)&${FULL}`, { file, width: Math.round((look === 'couch' ? 497 : w) * u), height: Math.round(h * u) });
    await p.evaluate(() => { document.documentElement.style.background = '#2b2a27'; });
    const s = await p.evaluate(() => { const t = q => { const e = document.querySelector(q); return e ? e.textContent.trim() : ''; }, l = [...document.querySelectorAll('.cdl')].filter(e => e.offsetParent)[0]; return { l: t('.cfl') || t('.hl'), m: t('.cfm') || t('.hm'), line: l ? [l.offsetWidth, l.offsetHeight, l.firstChild.style.width] : null, x: [...document.querySelectorAll('.hx > div')].map(e => e.textContent) }; });
    check(`${tag} ${look}: its name, its days, its thin line`, s.l === (ar ? 'الراتب' : 'Salary') && (ar ? /٣ أيام/ : /3 days/).test(s.m) && s.line && s.line[0] > 60 * u && s.line[1] >= 2 && s.line[2] === '90%' && (look === 'couch' || s.x.length === 3), JSON.stringify(s));
    check(`${tag} ${look}: nothing cut, no errors`, !errors.length && !(await cut(p)).length, JSON.stringify([errors, await cut(p)]));
    await shot(p, `countdown-${look}-${tag}`);
    await ctx.close();
  }
}
{   // «الشكل السابق»: four lines alike, as before
  const { p, ctx } = await open('panel=countdown&cardstyle=classic&' + FULL);
  check('the previous look: lines alike, no line of progress', await p.evaluate(() => !document.querySelector('.cdb') && !document.querySelector('.cdl') && document.querySelectorAll('li.td').length === 4));
  await ctx.close();
}
await browser.close();
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
