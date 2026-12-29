// 4.5 «صباح المدرسة» on the screensaver (#school=1): what the home says of a minute (its SchoolRule, tests/school_rule_test.py) is drawn as it is and once a minute, the prayer comes first, the
// keys are its button, «ما نبيها» and Back, and off leaves no trace: its code is not read and the home is not asked. Its code is dist/school.js. Offline.
//   node tests/school_page.test.mjs      (SHOTS=<dir> writes a picture of each; WEBFONTS=<dir> the TV's fonts for them)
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

// the home's part, as SchoolNow answers: 45 minutes before 6:30 and five after it, on every day; what this test changes is in window.H
const NATIVE = more => `window.__q = []; window.__c = []; window.H = Object.assign({leave: 390, what: 'رياضة', whose: 'سارة', off: true, kids: false, shut: false, live: false, take: 2}, ${JSON.stringify(more || {})});
window.UrtvNative = {
  school: q => { __q.push(q); if(H.dumb) return ''; const u = new URLSearchParams(q), left = H.leave - u.get('min');
    if(H.shut || left > 45 || left <= -5) return JSON.stringify({wait: H.shut ? 10 : Math.max(1, Math.min(10, left - 45))});
    const o = {left: Math.max(0, left), leave: H.leave, what: H.what, whose: H.whose, off: H.off, kids: H.kids}; if(u.get('temp') !== null) o.take = H.take; return JSON.stringify(o); },
  schoolPress: (what, day, leave) => { __c.push('press ' + what + ' ' + day + ' ' + leave); H.shut = true; },
  reminderShown: v => { __c.push('shown ' + v); },
  adhan: () => JSON.stringify({live: H.live, prayer: 0, any: true, hide: 0}),
  clockOff: () => H.clock ? '1' : '0',
};`;
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(at, hash, { en = false, width = 1920, height = 1080, home = {}, part = null, temp = 14.4, code = 0 } = {}) {
  const asked = [];
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '', name = u.split('/').pop();
    const font = process.env.WEBFONTS && /\.woff2$/.test(name) && path.join(process.env.WEBFONTS, name);
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|fonts|night|school)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) { if (rel.startsWith('assets/school')) asked.push(name); return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } }); }
    const own = /^dist\/((?:school|eid)(?:-en)?\.js)$/.exec(rel);
    if (own) { if (own[1].startsWith('school')) asked.push(own[1]); return r.fulfill({ body: part === null || own[1].startsWith('eid') ? readFileSync(path.join(DIST, own[1]), 'utf8') : part, contentType: 'text/javascript', headers: { 'Access-Control-Allow-Origin': '*' } }); }
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.addInitScript(NATIVE(home));
  await p.clock.install({ time: new Date(at) });
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + `#city=${en ? 'Riyadh' : 'الرياض'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&formstyle=letters&design=clean&adhanbar=1&` + hash);
  if (temp !== null) await p.evaluate(([t, c]) => { Object.assign(WX, { at: Date.now(), temp: t, code: c, where: CONFIG.latitude + ',' + CONFIG.longitude }); }, [temp, code]);
  await p.clock.pauseAt(new Date(Date.parse(at) + 20000));   // the page has its own time to load; from here the clock moves only when the test says
  await p.clock.runFor(1000);
  if (/school=1/.test(hash) && part === null && (+at.slice(11, 13) + 3) % 24 > 3) for (let i = 0; i < 150 && !await p.evaluate(() => !!MORNING); i++) await new Promise(r => setTimeout(r, 100));   // its file comes in real time, which a busy PC has little of
  await p.clock.runFor(100);
  await hear(p);
  return { p, ctx, errors, asked, tick: ms => p.clock.runFor(ms), key: k => p.evaluate(k => reminderKey(k), k), said: () => p.evaluate(() => __c.splice(0).join(',')), asks: () => p.evaluate(() => __q.splice(0)),
    set: o => p.evaluate(o => Object.assign(H, o), o), read: () => p.evaluate(() => {
      const e = document.querySelector('.scm'), q = c => e.querySelector(c), seen = x => getComputedStyle(x).display !== 'none';
      return e && { n: q('.scm-n').textContent, l: seen(q('.scm-l')) ? q('.scm-l').textContent : '', u: seen(q('.scm-u')) ? q('.scm-u').textContent : '', no: seen(q('.scm-no')) ? q('.scm-no').textContent : '',
        b: [...e.querySelectorAll('.scm-bx div')].map(x => x.children[0].textContent + '=' + x.children[1].textContent), on: (e.querySelector('.on') || {}).className || (e.querySelector('.on') ? 'button' : '') };
    }) };
}
const T = hm => `2026-10-11T${hm}:00+03:00`, before = (hm, s = 21) => new Date(Date.parse(T(hm)) - s * 1000).toISOString();   // a Sunday; the page is read 21 s after it opens
const shot = async (o, name) => { if (SHOTS) { await o.p.waitForTimeout(700); await o.p.screenshot({ path: path.join(SHOTS, name + '.png') }); } };
const ON = 'digits=hindi&school=1';
// nothing is cut, nothing lies over another, everything is inside the picture
const whole = o => o.p.evaluate(() => {
  const e = document.querySelector('.scm'), all = [...e.querySelectorAll('.scm-l,.scm-n,.scm-u,.scm-bk,.scm-no,.scm-bx div')].filter(x => getComputedStyle(x).display !== 'none' && !x.hidden), out = [];
  for (const x of e.querySelectorAll('b,p,.scm-l,.scm-n,.scm-u')) if (x.scrollWidth > x.clientWidth + 1) out.push('cut: ' + x.textContent);
  const r = all.map(x => { const g = document.createRange(); g.selectNodeContents(x); const b = x.className === 'scm-n' || x.className === 'scm-l' || x.className === 'scm-u' ? g.getBoundingClientRect() : x.getBoundingClientRect(); return b; });
  r.forEach((a, i) => { if (a.left < -1 || a.top < -1 || a.right > innerWidth + 1 || a.bottom > innerHeight + 1) out.push('out: ' + all[i].textContent); });
  for (let i = 0; i < all.length; i++) for (let j = i + 1; j < all.length; j++) if (![all[i], all[j]].some(x => x.className === 'scm-n') && r[i].left < r[j].right - 1 && r[j].left < r[i].right - 1 && r[i].top < r[j].bottom - 1 && r[j].top < r[i].bottom - 1) out.push('over: ' + all[i].textContent + ' / ' + all[j].textContent);
  return out.join(' | ');
});

{   // a school morning, minute by minute
  const o = await open(before('06:18'), ON);
  let r = await o.read();
  check('R-874: twelve minutes before they leave, with the Eid\'s greeting off: the page', r && r.n === '١٢' && r.l === 'باقي ونطلع' && r.u === 'دقيقة' && r.no === 'ما نبيها', JSON.stringify(r));
  check('the weather with its one word, the word of the day, the button', r && r.b.join('|') === '١٤°=خذوا الجاكيت|اليوم رياضة=سارة|طلعنا=وينطفي التلفزيون' && r.on === 'on', JSON.stringify(r));
  const q = await o.asks();
  check('the home is told the city\'s day and minute, the house\'s Hijri day and this page\'s own weather, and numbers only', q.length && q[q.length - 1] === `day=${Date.UTC(2026, 9, 11) / 86400000}&min=378&hy=1448&hm=4&hd=29&temp=14.4&code=0` || /^day=\d+&min=378&hy=1448&hm=\d+&hd=\d+&temp=14\.4&code=0$/.test(q[q.length - 1]), q.join(' '));
  check('nothing is cut or lies over another', await whole(o) === '', await whole(o));
  check('the screensaver under it is not drawn', await o.p.evaluate(() => getComputedStyle(document.querySelector('.stage')).visibility) === 'hidden');
  await shot(o, 'saver-ar-1080');
  await o.p.evaluate(() => { window.__m = []; new MutationObserver(l => l.forEach(x => __m.push(x.type + ' ' + (x.target.className || x.target.nodeName)))).observe(document.querySelector('.scm'), { subtree: true, childList: true, characterData: true, attributes: true }); });
  await o.tick(38000);
  check('nothing is written between two minutes', (await o.p.evaluate(() => __m.splice(0))).length === 0 && (await o.asks()).length === 0);
  await o.tick(22000);
  r = await o.read();
  const wrote = await o.p.evaluate(() => __m.splice(0));
  check('a minute later one less: one question, and only the number was written', r.n === '١١' && r.u === 'دقيقة' && wrote.length === 1 && /scm-n/.test(wrote[0]) && (await o.asks()).length === 1, r.n + ' ' + wrote.join(','));
  await o.tick(60000);
  r = await o.read();
  check('ten: دقائق', r.n === '١٠' && r.u === 'دقائق', JSON.stringify(r));
  await o.tick(8 * 60000);
  r = await o.read();
  check('two: دقيقتين', r.n === '٢' && r.u === 'دقيقتين', JSON.stringify(r));
  await o.tick(2 * 60000);
  r = await o.read();
  check('at the time: يلا نطلع, no number and no line beside it, the button still there', r && r.n === 'يلا نطلع' && !r.l && !r.u && r.b.length === 3, JSON.stringify(r));
  await shot(o, 'saver-now-ar-1080');
  await o.tick(4 * 60000);
  check('four minutes on it is still there', (await o.read()) !== null);
  await o.tick(60000);
  check('five minutes on it is gone by itself, and the screensaver is as it was', await o.read() === null && await o.p.evaluate(() => !document.documentElement.classList.contains('morning') && getComputedStyle(document.querySelector('.stage')).visibility === 'visible'));
  check('no error on the page', !o.errors.length, o.errors.join(' | '));
  await o.ctx.close();
}
{   // before its time the home is asked as rarely as it says
  const o = await open(before('05:10'), ON);
  await o.asks();
  await o.tick(34 * 60000);
  const n = (await o.asks()).length, none = await o.read();
  check('before its minutes: no page, and the home is asked each ten minutes at the most', none === null && n >= 3 && n <= 5, String(n));
  await o.tick(60000);
  const r = await o.read();
  check('at a quarter to six it is there: ٤٥', r && r.n === '٤٥' && r.u === 'دقيقة', JSON.stringify(r));
  check('its photo and its code are ours, each read once', o.asked.sort().join() === 'dunes.jpg,school.js', o.asked.join());
  await o.ctx.close();
}
const seen = async (name, at, hash, want, opt = {}) => {
  const o = await open(before(at), hash, opt), r = await o.read(), w = r ? await whole(o) : '';
  check(name, want(r, o) && !w && !o.errors.length, JSON.stringify(r) + w + o.errors.join('|'));
  if (opt.shot) await shot(o, opt.shot);
  await o.ctx.close();
};
const none = r => r === null;
{   // R-870: off leaves no trace
  const o = await open(before('06:18'), 'digits=hindi');
  await o.tick(5 * 60000);
  check('off: its code is not read, the home is not asked, nothing shows', await o.read() === null && !o.asked.length && !(await o.asks()).length && !(await o.said()).includes('shown true'), o.asked.join());
  await o.ctx.close();
  const n = await open(before('02:10'), ON);
  await n.tick(20 * 60000);
  check('on, in the night: nothing is read before four', !n.asked.length && !(await n.asks()).length, n.asked.join());
  await n.ctx.close();
}
await seen('no weather that is known: two boxes, no empty place', '06:18', ON, r => r && r.b.join('|') === 'اليوم رياضة=سارة|طلعنا=وينطفي التلفزيون', { temp: null, shot: 'saver-two-ar-1080' });
await seen('no word for the day either: the button alone, over the whole width', '06:18', ON, r => r && r.b.join('|') === 'طلعنا=وينطفي التلفزيون', { temp: null, home: { what: '', whose: '' }, shot: 'saver-one-ar-1080' });
await seen('rain, and heat', '06:18', ON, r => r && r.b[0] === '١٨°=خذوا المظلة', { temp: 18.2, code: 61, home: { take: 1 } });
await seen('heat', '06:18', ON, r => r && r.b[0] === '٣٤°=حر، خذوا موية', { temp: 33.6, home: { take: 3 } });
await seen('neither: how the sky is', '06:18', ON, r => r && /^٢٤°=\S/.test(r.b[0]) && !/خذوا/.test(r.b[0]), { temp: 24, home: { take: 0 } });
await seen('R-872: this TV cannot be turned off from here: the button does not say it', '06:18', ON, r => r && r.b[2] === 'طلعنا=الله يحفظكم', { home: { off: false } });
await seen('the children\'s mode: no «ما نبيها»', '06:18', ON, r => r && r.no === '' && r.on === 'on', { home: { kids: true } });
await seen('a long word is written smaller, whole', '06:18', ON, r => r && r.b[1].includes('اختبار الرياضيات والعلوم'), { home: { what: 'اختبار الرياضيات والعلوم والتجويد', whose: 'سارة وعبدالرحمن ومحمد' }, shot: 'saver-long-ar-1080' });
await seen('a word is text, never a tag', '06:18', ON, r => r && r.b[1] === 'اليوم <img src=x onerror=1>=<b>', { home: { what: '<img src=x onerror=1>', whose: '<b>' } });
await seen('a clock the app knows is wrong: nothing', '06:18', ON, none, { home: { clock: true } });
await seen('the home does not answer: nothing', '06:18', ON, none, { home: { dumb: true } });
await seen('English, and it fits', '06:18', 'school=1', r => r && r.n === '12' && r.l === 'We leave in' && r.u === 'minutes' && r.b.join('|') === '14°=Take a jacket|Today: Sports=Sara|We’re off=Turns the TV off', { en: true, home: { what: 'Sports', whose: 'Sara' }, shot: 'saver-en-1080' });
await seen('English, one minute', '06:29', 'school=1', r => r && r.n === '1' && r.u === 'minute', { en: true });
await seen('720 lines', '06:18', ON, r => r && r.n === '١٢', { width: 1280, height: 720, shot: 'saver-ar-720' });
await seen('English at 720, at the time', '06:30', 'school=1', r => r && r.n === 'Let’s go' && !r.u, { en: true, width: 1280, height: 720, shot: 'saver-now-en-720' });
await seen('a weak TV', '06:18', ON + '&lowram=1', r => r && r.n === '١٢');
await seen('another build\'s code is never run', '06:18', ON, (r, o) => r === null && o.asked.length === 1, { part: "'SCHOOL_BUILD:19990101000000:'; MORNING = {tick(){ document.body.innerHTML = 'WRONG'; }};" });

{   // R-1632: a task's card over it, and OK twice: the second press was meant for the card, and «طلعنا» turns the TV off
  const at = Date.parse(T('06:18')) + 60000, o = await open(before('06:18'), ON + '&rem=' + encodeURIComponent(`7|${at}|${at}|0|0|0:0|واجب`));
  await o.tick(62000); await o.said();
  const card = await o.p.evaluate(() => !document.getElementById('rm').hidden);
  await o.key('ok');
  const gone = await o.p.evaluate(() => document.getElementById('rm').hidden);
  await o.tick(300); await o.key('ok');
  const said = await o.said();
  check('R-1632: the card is closed and OK comes again at once: the page stays and the TV is not turned off', card && gone && !/press/.test(said) && await o.read() !== null, said);
  await o.tick(1000); await o.key('ok');
  check('a second later OK is its button again', /press gone/.test(await o.said()) && await o.read() === null);
  await o.ctx.close();
}
for (const [temp, code] of [[14.4, null], [NaN, 0]]) {   // R-1635: half a weather
  const o = await open(before('06:18'), ON, { temp, code }), q = (await o.asks()).pop(), r = await o.read();
  check(`R-1635: a weather of ${temp} and ${code}: nothing of it is asked, and the page is there`, !/temp|code/.test(q) && r && r.b.length === 2 && !/null|NaN/.test(JSON.stringify(r)), q + JSON.stringify(r));
  await o.ctx.close();
}
{   // R-1636: a name in the other script keeps its own direction: its last mark stands after it
  const o = await open(before('06:18'), ON, { home: { what: 'Sports (A)', whose: 'Adam!' } });
  const at = await o.p.evaluate(() => [...document.querySelectorAll('.scm-bx div')[1].children].map(x => { const w = document.createTreeWalker(x, NodeFilter.SHOW_TEXT); let t, last; while ((t = w.nextNode())) last = t;
    const box = i => { const g = document.createRange(); g.setStart(last, i); g.setEnd(last, i + 1); return g.getBoundingClientRect().left; }, n = last.length; return box(n - 1) > box(n - 2); }));
  const r = await o.read();
  check('R-1636: «Adam!» and «Sports (A)» in the Arabic page end with their own last mark', at.join() === 'true,true' && r.b[1] === 'اليوم Sports (A)=Adam!', at + JSON.stringify(r));
  await o.ctx.close();
}

{   // the home was slow for a minute: the page counts on by itself, and never backwards
  const o = await open(before('06:18'), ON);
  await o.set({ dumb: true });
  await o.tick(60000);
  let r = await o.read();
  check('the home did not answer this once: one less all the same', r && r.n === '١١' && r.b.length === 3, JSON.stringify(r));
  await o.set({ dumb: false, shut: true });
  await o.tick(60000);
  check('put away on the home: gone here at the next minute', await o.read() === null);
  await o.ctx.close();
}
{   // the clock went back while the home was silent: no page with hours on it
  const o = await open(before('06:18'), ON);
  await o.set({ dumb: true });
  await o.p.clock.setSystemTime(new Date(T('04:18')));
  await o.tick(61000);
  const r = await o.read();
  check('a clock that was put back while the home is silent: no page', r === null, JSON.stringify(r));
  await o.ctx.close();
}
{   // the second time of the house, five minutes after the first
  const o = await open(before('06:30'), ON);
  await o.tick(1000);
  await o.key('ok');
  await o.set({ shut: false });   // the home has not written it yet
  await o.tick(60000);
  check('gone: the same time does not come back while the home still writes', await o.read() === null);
  await o.set({ leave: 395 });
  await o.tick(60000);
  const r = await o.read();
  check('and the second time has its page at the next minute', r && r.n === '٣', JSON.stringify(r));
  await o.ctx.close();
}
{   // the prayer first
  const o = await open(before('06:18'), ON);
  await o.said();
  await o.set({ live: true });
  await o.tick(4000);
  check('an adhan sounds: the page is away, the keys are the adhan\'s, its bar is there', await o.read() === null && (await o.said()) === 'shown false' && await o.p.evaluate(() => !document.getElementById('adbar').hidden));
  await o.set({ live: false });
  await o.tick(4000);
  const r = await o.read();
  check('it is over: the page is back with its keys', r && r.n === '١٢' && (await o.said()) === 'shown true', JSON.stringify(r));
  await o.ctx.close();
}
{   // the keys, with the app's own bridge
  const day = Date.UTC(2026, 9, 11) / 86400000;
  let o = await open(before('05:45', 20.4), ON);   // read 0.6 s after it came
  check('it takes the keys while it is up', (await o.said()) === 'shown true');
  check('a key in its first second was meant for what was there: nothing is pressed', await o.key('ok') === true && (await o.said()) === '' && await o.read() !== null);
  await o.tick(1000);
  check('a key of the screensaver\'s own ends it as always', await o.key('away') === false && (await o.said()) === '' && await o.read() !== null);
  check('▲ goes to «ما نبيها», ▼ back to the button', await o.key('up') === true && /scm-no/.test((await o.read()).on) && await o.key('down') === true && (await o.read()).on === 'on');
  await o.key('up');
  await shot(o, 'saver-no-ar-1080');
  await o.key('down');
  check('OK is «طلعنا»: told with the time they left, and the page is gone', await o.key('ok') === true && (await o.said()) === `press gone ${day} 390,shown false` && await o.read() === null);
  await o.tick(5 * 60000);
  check('it does not come back', await o.read() === null);
  await o.ctx.close();
  o = await open(before('06:18'), ON);
  await o.tick(1000); await o.said();
  check('Back: away for today, the screensaver stays', await o.key('back') === true && (await o.said()) === `press today ${day} 390,shown false` && await o.read() === null);
  await o.ctx.close();
  o = await open(before('06:18'), ON);
  await o.tick(1000); await o.said();
  await o.key('move');
  check('OK on «ما نبيها»: off for good', await o.key('ok') === true && (await o.said()) === `press never ${day} 390,shown false` && await o.read() === null);
  await o.ctx.close();
  o = await open(before('06:18'), ON, { home: { kids: true } });
  await o.tick(1000); await o.said();
  await o.key('up'); await o.key('move');
  check('a child\'s arrows find nothing but the button', (await o.read()).on === 'on' && await o.key('ok') === true && (await o.said()).startsWith('press gone'));
  await o.ctx.close();
}
{   // a task's card over it has the keys, then the page again
  const o = await open(before('06:18'), ON);
  await o.tick(1000);
  const z = await o.p.evaluate(() => { const n = c => +getComputedStyle(document.querySelector(c)).zIndex; return [n('.scm'), n('.adbar'), n('.rm'), n('.dimmer')]; });
  check('the adhan\'s bar is over it, a card over both, the night\'s dimmer over all', z[0] < z[1] && z[1] < z[2] && z[2] < z[3], z.join());
  await o.p.evaluate(() => { REM_NOW = { id: 1, text: 'x' }; remNative('reminderShown', true); });
  await o.said();
  const shut = await o.key('up'), heard = await o.said();   // any key puts the card away: the card's own end, nothing called by hand
  check('a card that is up has the keys, not the page under it', shut === true && heard.indexOf('press') < 0 && (await o.read()).on === 'on' && await o.p.evaluate(() => REM_NOW === null));
  check('R-1337: the moment it is gone the keys are this page\'s again, not a minute later', heard.endsWith('shown false,shown true') && await o.key('up') === true && /scm-no/.test((await o.read()).on), heard);
  await o.ctx.close();
}
{   // the clock is put back an hour while it is up (a TV that got the time from the network)
  const o = await open(before('06:18'), ON);
  await o.p.clock.setSystemTime(new Date(T('05:18')));
  await o.tick(61000);
  check('a clock that was put back: asked anew, the page goes', await o.read() === null);
  await o.ctx.close();
}
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
process.exit(failed ? 1 : 0);
