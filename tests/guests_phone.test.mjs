// 4.5 «وضع الضيوف»: the phone's page for it (/g, assets/phone/guests.html) in a real browser, offline, both languages. The TV's answers are stubs that keep what the
// page sent. The Wi-Fi's name and password go once to /api/guests and are gone from the page after; the page never shows, keeps or asks for the saved ones.
//   SHOTS=folder CHROMIUM=/path/to/chromium node tests/guests_phone.test.mjs
import { chromium } from 'playwright';
import { mkdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), HTML = readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone/guests.html'), 'utf8');
const NONCE = 'n0nce123', CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
const NAME = 'Test "Guest"; net', PASS = 'a b\\c;d:e"12';
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

async function boot({ en = false, w = 390, scheme = 'dark', tv = {}, session = true, hash = '' } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: 844 }, deviceScaleFactor: 2 }), S = { posts: [], errors: [], ctx, tv: { on: false, wifi: false, pin: '', ...tv } };
  await ctx.route('**/*', async r => {
    const u = new URL(r.request().url()), body = r.request().postData();
    const json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/g') return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: (en ? HTML.replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : HTML).replace('__NONCE__', NONCE) });
    if (u.pathname.startsWith('/fonts/') && process.env.FONTS_DIR) return r.fulfill({ path: path.join(process.env.FONTS_DIR, path.basename(u.pathname)) }).catch(() => r.abort());
    if (!u.pathname.startsWith('/api/')) return r.abort();
    if (body !== null) S.posts.push({ path: u.pathname, body: JSON.parse(body) });
    if (u.pathname === '/api/pair') return json({ ok: true, id: 'x' });
    if (u.pathname === '/api/pair/status') return json({ ok: true, status: 'approved', session: 's1' });
    if (r.request().headers()['x-urtv-session'] !== 's1') return json({ ok: false, error: 'no_session' });
    if (u.pathname === '/api/launch') { if (S.tv.on && S.tv.pin) return json({ ok: true, result: 'pin_on_tv' }); S.tv.on = !S.tv.on; return json({ ok: true, result: 'opened' }); }
    if (u.pathname === '/api/guests' && body !== null) {
      const b = JSON.parse(body);
      if (S.tv.pin && b.pin !== S.tv.pin) return json({ ok: false, error: b.pin ? 'pin_wrong' : 'pin_required' });
      S.tv.wifi = b.op !== 'clear'; return json({ ok: true, result: 'ok' });
    }
    return json({ ok: true, on: S.tv.on, wifi: S.tv.wifi });
  });
  const p = S.p = await ctx.newPage();
  p.on('pageerror', e => S.errors.push(e.message));
  await p.addInitScript(([s, t]) => { try { if (s) sessionStorage.setItem('urtv', 's1'); localStorage.setItem('urtvTheme', t); } catch (e) { } }, [session, scheme]);
  await p.goto('http://tv.test/g' + hash);
  await p.waitForTimeout(250);
  return S;
}
const shot = (S, n) => process.env.SHOTS ? S.p.screenshot({ path: path.join(process.env.SHOTS, n + '.png'), fullPage: true }) : null;
const text = (S, id) => S.p.textContent('#' + id);

for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', S = await boot({ en }), { p } = S;
  check(`${l}: off, one button that turns it on, and the Wi-Fi's boxes under it`, await text(S, 'go') === (en ? 'Turn on guests mode' : 'شغّل وضع الضيوف') && await p.isVisible('#name') && await p.isVisible('#pw') && !(await p.isVisible('#clear')));
  check(`${l}: nothing runs off the page, every button and box is at least 44 px`, await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('button, input[type=text], label.sw')].filter(e => e.offsetParent).every(e => e.getBoundingClientRect().height >= 44)));
  check(`${l}: one language on the page`, en ? !/[؀-ۿ]/.test(await p.evaluate(() => document.body.innerText)) : !/[A-Za-z]{3}/.test(await p.evaluate(() => document.body.innerText)), await p.evaluate(() => document.body.innerText));
  await shot(S, `phone-guests-${l}`);
  await p.click('#save');
  check(`${l}: no name: it says so and sends nothing`, S.posts.length === 0 && await p.evaluate(() => document.getElementById('state').classList.contains('bad')));
  await p.fill('#name', NAME); await p.fill('#pw', '1234567'); await p.click('#save');
  check(`${l}: a short password: it says so and sends nothing`, S.posts.length === 0 && /8|٨/.test(await text(S, 'state')));
  await p.fill('#pw', PASS); await p.click('#save'); await p.waitForTimeout(250);
  check(`${l}: the network goes as it was typed, once`, S.posts.length === 1 && S.posts[0].path === '/api/guests' && JSON.stringify(S.posts[0].body) === JSON.stringify({ op: 'wifi', name: NAME, open: false, hidden: false, password: PASS }), JSON.stringify(S.posts));
  check(`${l}: after it is saved nothing of it is left on the page or in the phone's storage`, await p.evaluate(([n, w]) => document.getElementById('name').value === '' && document.getElementById('pw').value === '' && !document.documentElement.outerHTML.includes(w)
    && !document.documentElement.outerHTML.includes(n) && !JSON.stringify([{ ...localStorage }, { ...sessionStorage }]).includes(w.slice(0, 3)), [NAME, PASS]) && !p.url().includes('a'.repeat(9)));
  check(`${l}: it says there is one, and can take it away`, await p.isVisible('#clear') && await text(S, 'state') === (en ? 'Saved on the TV ✓' : 'انحفظت في التلفزيون ✓'));
  await shot(S, `phone-guests-saved-${l}`);
  await p.check('#open');
  check(`${l}: a network with no password has no box for one`, !(await p.isVisible('#pw')));
  await p.fill('#name', 'open'); await p.check('#hid'); await p.click('#save'); await p.waitForTimeout(200);
  check(`${l}: an open, hidden one goes without a password`, JSON.stringify(S.posts[1].body) === JSON.stringify({ op: 'wifi', name: 'open', open: true, hidden: true }), JSON.stringify(S.posts[1]));
  await p.click('#clear'); await p.waitForTimeout(200);
  check(`${l}: and it is taken off the TV`, S.posts[2].body.op === 'clear' && !(await p.isVisible('#clear')));
  await p.click('#go'); await p.waitForTimeout(1300);
  check(`${l}: one press turns it on, and the button becomes the way back`, S.posts[3].path === '/api/launch' && S.posts[3].body.target === '@guests' && await text(S, 'go') === (en ? 'The guests left' : 'الضيوف راحوا'));
  await shot(S, `phone-guests-on-${l}`);
  check(`${l}: no script error`, S.errors.length === 0, S.errors.join());
  await S.ctx.close();
}
{
  const S = await boot({ tv: { on: true, wifi: true, pin: '4821' } }), { p } = S, asked = [];
  p.on('dialog', d => { asked.push(d.message()); d.accept(asked.length === 1 ? '1111' : '4821'); });
  await p.click('#go'); await p.waitForTimeout(250);
  check('a family PIN: the way out is asked for on the TV, not opened from the phone', S.tv.on && await text(S, 'state') === 'اكتب رمز الرقابة على التلفزيون.');
  await p.waitForTimeout(900);
  await p.fill('#name', 'n'); await p.fill('#pw', '12345678'); await p.click('#save'); await p.waitForTimeout(500);
  check('a family PIN: the network waits for it, a wrong one is asked again', asked.length === 2 && S.posts.at(-1).body.pin === '4821' && await text(S, 'state') === 'انحفظت في التلفزيون ✓', JSON.stringify([asked, S.posts.length]));
  await S.ctx.close();
}
{
  const S = await boot({ session: false }), { p } = S;
  check('a phone the TV does not know sees no buttons and no boxes', !(await p.isVisible('#go')) && !(await p.isVisible('#name')) && await p.isVisible('#none'));
  await S.ctx.close();
  const T = await boot({ session: false, hash: '#0123456789abcdef0123456789abcdef' });
  await T.p.waitForTimeout(1700);
  check('the QR on the TV pairs it, and the code is off the address', await T.p.isVisible('#go') && T.p.url() === 'http://tv.test/g' && T.posts[0].path === '/api/pair', T.p.url());
  await T.ctx.close();
  const N = await boot({ w: 320, scheme: 'light' });
  check('a narrow, light phone: nothing runs off the page', await N.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
  await shot(N, 'phone-guests-ar-light-320');
  await N.ctx.close();
}
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
