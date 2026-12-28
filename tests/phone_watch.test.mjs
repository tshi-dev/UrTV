// 4.5 «وقت المشاهدة»: the phone's page for it (/w, assets/phone/watch.html) in a real browser, offline, both languages. The TV's answers are stubs that keep
// what the page sent: a time, a time until an hour, more of it and an end to it, the family PIN, the children's switch, and what it says when the TV cannot be turned off.
//   SHOTS=folder CHROMIUM=/path/to/chromium node tests/phone_watch.test.mjs
import { chromium } from 'playwright';
import { mkdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), HTML = readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone/watch.html'), 'utf8');
const NONCE = 'n0nce123', CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

async function boot({ en = false, w = 390, scheme = 'dark', tv = {}, session = true } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: 844 }, deviceScaleFactor: 2 });
  const S = { posts: [], errors: [], ctx, tv: { left: 0, ends: '', kids: false, over: false, pin: '', off: true, gone: false, day: -1, begin: false, ...tv } };
  await ctx.route('**/*', async r => {
    const u = new URL(r.request().url()), body = r.request().postData();
    const json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/w') return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: (en ? HTML.replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : HTML).replace('__NONCE__', NONCE) });
    if (u.pathname.startsWith('/fonts/') && process.env.FONTS_DIR) return r.fulfill({ path: path.join(process.env.FONTS_DIR, path.basename(u.pathname)) }).catch(() => r.abort());
    if (u.pathname !== '/api/watch') return r.abort();
    if (S.tv.gone || r.request().headers()['x-urtv-session'] !== 's1') return json({ ok: false, error: 'no_session' });
    if (body !== null) {
      const b = JSON.parse(body); S.posts.push(b);
      if (S.tv.pin && b.pin !== S.tv.pin) return json({ ok: false, error: b.pin ? 'pin_wrong' : 'pin_required' });
      if (b.op === 'more' && !S.tv.left && !S.tv.over) return json({ ok: false, error: 'not_running' });
      if (b.op === 'day') { S.tv.left = S.tv.day * 60; S.tv.begin = false; S.tv.kids = true; }
      else if (b.op === 'stop') Object.assign(S.tv, { left: 0, over: false, ends: '' });
      else { S.tv.left = b.op === 'more' ? S.tv.left + b.minutes * 60 : (b.minutes || 100) * 60; S.tv.over = false; S.tv.ends = en ? '9:15 PM' : '٩:١٥ م'; S.tv.kids = !!b.kids; }
      return json({ ok: true, result: 'done' });
    }
    return json({ ok: true, left: S.tv.left, ends: S.tv.ends, kids: S.tv.kids, over: S.tv.over, pin: !!S.tv.pin, off: S.tv.off, day: S.tv.day, begin: S.tv.begin, turn: S.tv.turn, after: S.tv.after });
  });
  const p = S.p = await ctx.newPage();
  p.on('pageerror', e => S.errors.push(e.message));
  await p.addInitScript(([s, t]) => { try { if (s) sessionStorage.setItem('urtv', 's1'); localStorage.setItem('urtvTheme', t); } catch (e) { } }, [session, scheme]);
  await p.goto('http://tv.test/w');
  await p.waitForTimeout(250);
  return S;
}
const shot = (S, n) => process.env.SHOTS ? S.p.screenshot({ path: path.join(process.env.SHOTS, n + '.png'), fullPage: true }) : null;
const text = (S, id) => S.p.textContent('#' + id), wait = S => S.p.waitForTimeout(250);
const press = async (S, words) => { await S.p.locator('button:visible', { hasText: words }).first().click(); await wait(S); };
const fits = S => S.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('button, input[type=time], label.sw')].every(b => b.offsetParent === null || b.offsetHeight >= 44));

for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', S = await boot({ en }), { p } = S;
  check(`${l}: no time runs: how long, and nothing to stop`, await text(S, 't3') === (en ? 'How long do we watch?' : 'كم نتفرّج؟') && !(await p.isVisible('#run')) && (await p.$$('#start button')).length === 4);
  check(`${l}: no family PIN: the children's switch is not there, and it says where to make one`, !(await p.isVisible('#kids')) && await p.isVisible('#noPin'));
  check(`${l}: it says the TV turns off by itself`, (await text(S, 't2')).includes(en ? 'the TV turns off by itself' : 'ينطفي التلفزيون وحده'));
  check(`${l}: nothing runs off the page, every button is at least 44 px`, await fits(S));
  check(`${l}: one language on the page`, en ? !/[؀-ۿ]/.test(await p.evaluate(() => document.body.innerText)) : !/[A-Za-z]{3}/.test(await p.evaluate(() => document.body.innerText)), await p.evaluate(() => document.body.innerText));
  await shot(S, `phone-watch-${l}`);
  await press(S, en ? '2 hours' : 'ساعتين');
  check(`${l}: one press starts two hours`, JSON.stringify(S.posts) === '[{"op":"start","minutes":120}]', JSON.stringify(S.posts));
  check(`${l}: now what is left and until when`, await text(S, 'now') === (en ? '2 h left' : 'باقي ساعتين') && (await text(S, 'ends')).includes(en ? '9:15 PM' : '٩:١٥ م') && !(await p.isVisible('#pick')), await text(S, 'now'));
  await press(S, en ? '15 min more' : 'زيادة ربع ساعة');
  check(`${l}: and a quarter more`, JSON.stringify(S.posts[1]) === '{"op":"more","minutes":15}' && await text(S, 'now') === (en ? '2 h 15 min left' : 'باقي ساعتين و١٥ دقيقة'), await text(S, 'now'));
  check(`${l}: it says it is done`, await text(S, 'state') === (en ? 'Done ✓' : 'تم ✓') && await fits(S));
  await shot(S, `phone-watch-on-${l}`);
  await press(S, en ? 'Stop the timer' : 'أوقف الوقت');
  check(`${l}: and it is stopped`, S.posts[2].op === 'stop' && await p.isVisible('#pick') && !(await p.isVisible('#run')));
  await p.click('#until'); await wait(S);
  check(`${l}: an hour with nothing in it: it says so and sends nothing`, S.posts.length === 3 && await p.evaluate(() => document.getElementById('state').classList.contains('bad')));
  await p.fill('#at', '21:20'); await p.click('#until'); await wait(S);
  check(`${l}: until an hour, on a quarter`, JSON.stringify(S.posts[3]) === '{"op":"until","at":1275}', JSON.stringify(S.posts[3]));
  await press(S, en ? 'Stop the timer' : 'أوقف الوقت');
  await p.fill('#at', '23:55'); await p.click('#until'); await wait(S);
  check(`${l}: five to midnight is midnight, never a quarter that is not there`, S.posts.at(-1).at === 0, JSON.stringify(S.posts.at(-1)));
  check(`${l}: no script error`, S.errors.length === 0, S.errors.join());
  await S.ctx.close();
}
{
  const S = await boot({ tv: { pin: '4821' } }), { p } = S, asked = [];
  p.on('dialog', d => { asked.push(d.message()); d.accept(asked.length === 1 ? '1111' : '4821'); });
  check('a family PIN: the children\'s switch is there', await p.isVisible('#kids') && !(await p.isVisible('#noPin')));
  await p.check('#kids'); await press(S, 'نص ساعة'); await wait(S);
  check('a family PIN: every change waits for it, a wrong one is asked again', asked.length === 2 && JSON.stringify(S.posts.at(-1)) === '{"op":"start","minutes":30,"kids":true,"pin":"4821"}', JSON.stringify([asked, S.posts]));
  Object.assign(S.tv, { left: 0, over: true }); await p.reload(); await wait(S);
  check('their time is over: it says so, more time or open the TV', await text(S, 'now') === 'خلص وقتهم اليوم' && await text(S, 'stop') === 'افتح التلفزيون بدون وقت' && await p.isVisible('#more'));
  await shot(S, 'phone-watch-over-ar');
  await S.ctx.close();
  const D = await boot({ tv: { pin: '4821', day: 45, begin: true } });
  D.p.on('dialog', d => d.accept('4821'));
  check('the children\'s every day: what is left of it, and the press that starts it', await text(D, 'dayLeft') === 'باقي للأطفال اليوم ٤٥ دقيقة' && await D.p.isVisible('#day'), await text(D, 'dayLeft'));
  await shot(D, 'phone-watch-day-ar');
  await D.p.click('#day'); await wait(D); await wait(D);
  check('it is started with the PIN, and runs', JSON.stringify(D.posts.at(-1)) === '{"op":"day","pin":"4821"}' && await text(D, 'now') === 'باقي ٤٥ دقيقة', JSON.stringify(D.posts));
  await D.ctx.close();
  const E = await boot({ en: true, tv: { pin: '4821', day: 0 } });
  check('and when it is over it says so, with nothing to start', await text(E, 'dayLeft') === 'The children’s time is over for today.' && !(await E.p.isVisible('#day')));
  await E.ctx.close();
  const C = await boot({ tv: { pin: '4821', left: 60 * 5 } }); let n = 0;
  C.p.on('dialog', d => { n++; d.dismiss(); });
  await press(C, 'أوقف الوقت');
  check('no PIN given: nothing is stopped and it is not asked again', n === 1 && C.posts.length === 1 && C.tv.left === 300 && await C.p.evaluate(() => document.getElementById('state').classList.contains('bad') && document.getElementById('state').textContent !== ''), JSON.stringify([n, C.posts]) + await text(C, 'state'));
  await C.ctx.close();
}
{
  const S = await boot({ tv: { off: false } });
  check('a TV that cannot be turned off is not said to turn off', !(await text(S, 't2')).startsWith('إذا خلص الوقت ينطفي') && (await text(S, 't2')).includes('شاشة التوقف') && (await text(S, 't2')).includes('إضافات تلفزيونك'));
  S.tv.left = 0; await S.p.evaluate(() => 0);
  await S.ctx.close();
  const M = await boot({ tv: { left: 30 } });
  M.tv.left = 0; await press(M, 'زيادة نص ساعة');
  check('it ended while the page was open: it says so and shows the choices again', await text(M, 'state') === 'الوقت خلص قبل شوي.' && await M.p.isVisible('#pick'), await text(M, 'state'));
  M.tv.gone = true; await press(M, 'ساعتين');
  check('the session ended: no buttons, and the way to the phone page', !(await M.p.isVisible('#app')) && await M.p.isVisible('#none') && (await text(M, 'state')).includes('انتهت الجلسة'));
  await M.ctx.close();
  const N = await boot({ session: false });
  check('a phone the TV does not know sees no buttons, only the way to the phone page', !(await N.p.isVisible('#app')) && await N.p.getAttribute('#t10', 'href') === '/');
  await N.ctx.close();
  // R-851: a phone in its light mode with our page in its dark one: the field's own clock mark is the page's kind, not black on black; and three lengths leave no empty half
  const L = await boot({ tv: { left: 7200, ends: '9:15 م' } }), kind = p => p.evaluate(() => getComputedStyle(document.getElementById('at')).colorScheme);
  check('the field of the hour is dark on the dark page, whatever the phone is', await kind(L.p) === 'dark', await kind(L.p));
  check('and light on the light page', await L.p.evaluate(() => { const r = document.documentElement; r.setAttribute('data-theme', 'light'); const k = getComputedStyle(document.getElementById('at')).colorScheme; r.removeAttribute('data-theme'); return k; }) === 'light');
  check('the third length fills its line', await L.p.evaluate(() => { const g = document.getElementById('more'), b = [...g.children]; return b.length === 3 && Math.abs(b[2].getBoundingClientRect().width - g.getBoundingClientRect().width) < 1; }));
  await L.ctx.close();
  const T = await boot({ w: 320, scheme: 'light', tv: { pin: '4821' } });
  check('a narrow, light phone: nothing runs off the page', await fits(T));
  await shot(T, 'phone-watch-ar-light-320');
  await T.ctx.close();
}
for (const en of [false, true]) {   // «دور مين؟»
  const l = en ? 'en' : 'ar', S = await boot({ en, w: 320, tv: { turn: 'سارة', after: 'عبدالرحمن بن خالد' } });
  check(`${l}: whose turn it is and who is next, in one line that stays on a narrow phone`, await S.p.isVisible('#turn') && (await text(S, 'turn')).includes('سارة') && (await text(S, 'turn')).includes('عبدالرحمن بن خالد') && await fits(S), await text(S, 'turn'));
  await shot(S, `phone-watch-turn-${l}`);
  await S.ctx.close();
  const O = await boot({ en, tv: { turn: '', after: '' } }), X = await boot({ en, tv: { turn: '<img src=x>', after: '$1' } });
  check(`${l}: nobody takes turns: no line and no empty place`, !(await O.p.isVisible('#turn')) && await text(O, 'turn') === '');
  check(`${l}: a name is only ever words`, (await text(X, 'turn')).includes('<img src=x>') && (await text(X, 'turn')).includes('$1') && await X.p.evaluate(() => !document.querySelector('#turn img')), await text(X, 'turn'));
  await O.ctx.close(); await X.ctx.close();
}
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
