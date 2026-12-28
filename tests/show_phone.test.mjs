// 4.4 «اعرضها على التلفزيون»: its page on the phone (/s, assets/phone/show.html) in a real browser, offline, both languages, a small phone too. The TV is a stub that holds the photos as PhotoShow
// does and keeps what it was sent. Photos are picked, made small here with nothing of the camera in them, asked about once, the first is up before the others are sent, and the remote's presses are
// followed; every no of the TV has its own words. And the day a photo was taken, on this page and on «صوري».   node tests/show_phone.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import { mkdirSync, readFileSync } from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), PHONE = path.join(ROOT, 'android/launcher/src/main/assets/phone');
const HTML = { '/s': readFileSync(path.join(PHONE, 'show.html'), 'utf8'), '/u': readFileSync(path.join(PHONE, 'photos.html'), 'utf8') };
const NONCE = 'n0nce123', CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

// ---- photos as a phone has them: a real JPEG (drawn by the browser), with the camera's own block in it: the day, the hour, the place, the maker
const draw = await browser.newPage();
const plain = async (w, h, a, b) => Buffer.from(await draw.evaluate(([w, h, a, b]) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, w, h); g.addColorStop(0, a); g.addColorStop(1, b); x.fillStyle = g; x.fillRect(0, 0, w, h);
  x.fillStyle = a; x.beginPath(); x.arc(w * .3, h * .35, Math.min(w, h) * .18, 0, 7); x.fill(); return c.toDataURL('image/jpeg', .9).split(',')[1]; }, [w, h, a, b]), 'base64');
function exif(jpeg, when, { le = true, junk = 0 } = {}) {
  const t = Buffer.alloc(200), u16 = (v, o) => le ? t.writeUInt16LE(v, o) : t.writeUInt16BE(v, o), u32 = (v, o) => le ? t.writeUInt32LE(v, o) : t.writeUInt32BE(v, o), tag = (o, id, type, n, v) => { u16(id, o); u16(type, o + 2); u32(n, o + 4); u32(v, o + 8); };
  t.write(le ? 'II' : 'MM', 0); u16(42, 2); u32(8, 4);
  u16(3, 8); tag(10, 0x010F, 2, 10, 80); tag(22, 0x8769, 4, 1, 100); tag(34, 0x8825, 4, 1, 160); u32(0, 46);   // the maker, the camera's block, the place
  t.write('SecretCam\0', 80); u16(2, 100); tag(102, 0x829A, 5, 1, 140); tag(114, 0x9003, 2, 20, 140); u32(0, 126); t.write(when + '\0', 140);
  u16(1, 160); tag(162, 0x0001, 2, 2, 0x4E000000);
  const body = Buffer.concat([Buffer.from('Exif\0\0'), t]), seg = b => Buffer.concat([Buffer.from([0xFF, b.m]), Buffer.from([(b.d.length + 2) >> 8, (b.d.length + 2) & 255]), b.d]);
  return Buffer.concat([jpeg.subarray(0, 2), ...(junk ? [seg({ m: 0xE0, d: Buffer.alloc(junk) })] : []), seg({ m: 0xE1, d: body }), jpeg.subarray(2)]);
}
const real = process.env.PHOTOS ? process.env.PHOTOS.split(':').map(f => readFileSync(f)) : null;   // pictures only: our own photos in place of the drawn ones
const P = [exif(await plain(4000, 3000, '#c98a4b', '#2d4a5e'), '2024:02:29 21:14:03'), exif(await plain(1200, 1600, '#8fb3c9', '#4a3a2c'), '2019:11:05 08:00:00', { le: false, junk: 900 }), await plain(1920, 1080, '#e0c9a0', '#6b4a2f'), exif(await plain(800, 800, '#33475b', '#c7b08a'), '    :  :     :  :  ')];
await draw.close();
const file = (b, i) => ({ name: `IMG ${i} ../../x.jpg`, mimeType: 'image/jpeg', buffer: b }), pics = n => Array.from({ length: n }, (_, i) => file(real ? real[i % real.length] : P[i % P.length], i));

/** the TV: what it holds, and what it was sent */
function tv(more = {}) { return { on: false, at: 0, got: [], total: 0, sent: [], ops: [], keep: true, slow: 0, ...more }; }

async function boot(T, { en = false, w = 390, h = 844, scheme = 'dark', session = true, hash = '', page = '/s' } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 2 }), S = { errors: [], outside: [], ctx, T };
  await ctx.route('**/*', async r => {
    const q = r.request(), u = new URL(q.url()), H = q.headers(), json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.host !== 'tv.test') { S.outside.push(q.url()); return r.abort(); }
    if (HTML[u.pathname]) return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: (en ? HTML[u.pathname].replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : HTML[u.pathname]).replace('__NONCE__', NONCE) });
    if (u.pathname.startsWith('/fonts/') && process.env.FONTS_DIR) return r.fulfill({ path: path.join(process.env.FONTS_DIR, path.basename(u.pathname)) }).catch(() => r.abort());
    if (!u.pathname.startsWith('/api/') || T.off) return r.abort();
    if (u.pathname === '/api/pair') (T.pairs = T.pairs || []).push(JSON.parse(q.postData() || '{}'));
    if (u.pathname === '/api/pair') return json(T.pair || { ok: true, id: 'x' });
    if (u.pathname === '/api/pair/status') return json(T.pairing || { ok: true, status: 'approved', session: 's1' });
    if (H['x-urtv-session'] !== 's1' || T.gone) return json({ ok: false, error: 'no_session' });
    if (u.pathname === '/api/photos') return json({ ok: true, ids: [], max: 50 });
    if (u.pathname === '/api/photo') { T.sent.push({ day: H['x-urtv-taken'], b: q.postDataBuffer() }); return json({ ok: true, result: 'photo_added' }); }
    if (u.pathname.startsWith('/api/show_photo/')) { const b = T.on && T.got[+u.pathname.split('/').pop()]; return b ? r.fulfill({ status: 200, contentType: 'image/jpeg', body: b }) : r.fulfill({ status: 404, body: '{}' }); }
    if (u.pathname === '/api/show' && q.method() === 'POST') {
      const n = +H['x-urtv-offset'], b = q.postDataBuffer();
      if (T.slow) await new Promise(f => setTimeout(f, T.slow));
      if (T.no) return json({ ok: false, error: T.no });
      if (T.drop && T.drop-- > 0) return r.abort();
      if (n > 0 && !T.on) return json({ ok: false, error: 'show_gone' });
      if (n === 0) Object.assign(T, { on: true, at: 0, got: [], total: +H['x-urtv-total'], name: decodeURIComponent(H['x-urtv-name']) });
      T.got[n] = b; T.sent.push({ n, total: +H['x-urtv-total'], name: H['x-urtv-name'], day: H['x-urtv-taken'], b });
      return json({ ok: true, result: n ? 'more' : 'first' });
    }
    if (u.pathname === '/api/show') return json({ ok: true, on: T.on, busy: !!T.busy, keep: T.keep, ...(T.why ? { why: T.why } : {}), ...(T.on ? { at: T.at, got: T.got.length, total: T.total, name: T.name, auto: !!T.auto, kept: !!T.kept } : {}) });
    if (u.pathname === '/api/show_op') {
      const b = JSON.parse(q.postData()); T.ops.push(b);
      if (!T.on) return json({ ok: false, error: 'show_gone' });
      if (T.opNo) return json({ ok: false, error: T.opNo });
      if (b.op === 'keep') T.kept = true; if (b.op === 'end') T.on = false; else if (b.op === 'play' || b.op === 'pause') T.auto = b.op === 'play'; else if (b.op === 'go') T.at = b.n; else if (b.op !== 'keep') T.at = (T.at + (b.op === 'next' ? 1 : -1) + T.got.length) % T.got.length;
      return json({ ok: true, result: b.op === 'keep' ? 'photo_added' : 'done' });
    }
    return r.abort();
  });
  const p = S.p = await ctx.newPage();
  p.on('pageerror', e => S.errors.push(e.message));
  p.on('console', m => { if (m.type() === 'error' && /Content Security Policy/.test(m.text())) S.errors.push(m.text()); });
  await p.addInitScript(([s, t]) => { try { if (s) sessionStorage.setItem('urtv', 's1'); localStorage.setItem('urtvTheme', t); } catch (e) { } }, [session, scheme]);
  await p.goto('http://tv.test' + page + hash);
  await p.waitForTimeout(250);
  return S;
}
const shot = (S, n) => process.env.SHOTS ? S.p.waitForTimeout(150).then(() => S.p.screenshot({ path: path.join(process.env.SHOTS, n + '.png') })) : null;
const seen = (S, id) => S.p.isVisible('#' + id), state = S => S.p.textContent('#state');
const pick = async (S, files) => { await S.p.setInputFiles('#pick', files); await S.p.waitForSelector('#askP:not(.hidden)', { timeout: 60000 }); };
const fits = S => S.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('button, label.go, input[type=text]')].every(b => { if (!b.offsetParent) return true; const r = b.getBoundingClientRect(); return r.height >= 44 && (b.closest('#strip') || r.left >= 0 && r.right <= innerWidth) && b.scrollWidth <= b.clientWidth + 1; }));
const until = async (f, ms = 8000) => { for (const end = Date.now() + ms; Date.now() < end;) { if (await f()) return true; await new Promise(r => setTimeout(r, 60)); } return false; };

for (const [lang, en] of [['ar', false], ['en', true]]) {
  const T = tv(), S = await boot(T, { en });
  check(`${lang}: it opens with one thing to do, and nothing is on the TV`, await seen(S, 'pickP') && !await seen(S, 'askP') && !await seen(S, 'liveP') && T.sent.length === 0 && await fits(S));
  await shot(S, `phone-1-pick-${lang}`);
  await pick(S, pics(4));
  check(`${lang}: what was picked is shown and asked about once; the TV has none of it yet`, await S.p.locator('#grid button').count() === 4 && await seen(S, 'yes') && await seen(S, 'no') && T.sent.length === 0 && await fits(S));
  const two = await S.p.evaluate(() => ['yes', 'no'].map(i => { const r = document.getElementById(i).getBoundingClientRect(), c = getComputedStyle(document.getElementById(i)); return [Math.round(r.width), Math.round(r.height), c.backgroundColor].join(); }));
  check(`${lang}: yes and no are the same box`, two[0] === two[1], two.join(' | '));
  await S.p.locator('#grid button').nth(2).click();
  await S.p.fill('#name', en ? 'Noura' : 'نورة');
  check(`${lang}: one that was tapped is left out`, await S.p.locator('#grid button').nth(2).getAttribute('aria-pressed') === 'false' && /3|٣/.test(await S.p.textContent('#many')));
  await shot(S, `phone-2-ask-${lang}`);
  T.slow = 400;
  await S.p.click('#yes');
  await S.p.waitForSelector('#liveP:not(.hidden)');
  check(`${lang}: after the yes the first is on the TV, before the others are sent`, T.sent.length < 3 && T.on && T.sent[0].n === 0 && T.sent[0].total === 3 && decodeURIComponent(T.sent[0].name) === (en ? 'Noura' : 'نورة'), JSON.stringify(T.sent.map(x => x.n)));
  check(`${lang}: the others follow in their order, the one left out never`, await until(() => T.sent.length === 3) && T.sent.map(x => x.n).join() === '0,1,2');
  const raw = Buffer.concat(T.sent.map(x => x.b));
  check(`${lang}: nothing of the camera is in what was sent: no block, no maker, no place, no hour; the day alone is said beside it, where the phone knew it`,
    real || !raw.includes('Exif') && !raw.includes('SecretCam') && !raw.includes('21:14') && T.sent.every(x => x.b[0] === 0xFF && x.b.length <= 900000) && T.sent[0].day === '2024-02-29' && T.sent[1].day === '2019-11-05' && T.sent[2].day === undefined, JSON.stringify(T.sent.map(x => x.day)));
  check(`${lang}: what goes up is the name and the number, never the file's own name`, !T.sent.some(x => /IMG|x\.jpg/.test(x.name)));
  T.slow = 0;
  await S.p.waitForTimeout(300);
  check(`${lang}: the large one, the small ones, the next one, the album and the end, whole on the screen`, await S.p.locator('#strip button').count() === 3 && await seen(S, 'next') && await seen(S, 'keep') && await seen(S, 'end') && await fits(S)
    && await S.p.evaluate(() => { const c = document.getElementById('bigC'), d = c.getContext('2d').getImageData(c.width / 2, c.height / 2, 1, 1).data; return d[3] === 255 && document.getElementById('end').getBoundingClientRect().bottom <= innerHeight; }));
  await shot(S, `phone-3-live-${lang}`);
  await S.p.click('#next');
  check(`${lang}: the next one, on the TV and here`, await until(async () => T.at === 1 && await S.p.locator('#strip button').nth(1).getAttribute('aria-current') === 'true'));
  await S.p.locator('#strip button').nth(2).click();
  check(`${lang}: a small one is jumped to`, await until(async () => T.at === 2 && await S.p.locator('#strip button').nth(2).getAttribute('aria-current') === 'true'));
  T.at = 0;
  check(`${lang}: a press on the TV's remote is followed here`, await until(async () => await S.p.locator('#strip button').nth(0).getAttribute('aria-current') === 'true'));
  const word = () => S.p.textContent('#auto'), first = await word();
  await S.p.click('#auto');
  check(`${lang}: they go on by themselves when asked, and the same button stops them`, await until(async () => T.auto === true && await word() !== first) && await fits(S), await word());
  await S.p.click('#auto');
  check(`${lang}: stopped, the button is as it was`, await until(async () => T.auto === false && await word() === first), await word());
  await S.p.click('#keep');
  check(`${lang}: the one on the screen goes to the album, only when asked`, await until(async () => (await state(S)).length > 5) && JSON.stringify(T.ops.filter(o => o.op === 'keep')) === '[{"op":"keep","n":0}]');
  await S.p.reload(); await S.p.waitForSelector('#liveP:not(.hidden)');
  check(`${lang}: the page opened again while they are up: they are back from the TV`, await until(async () => await S.p.locator('#strip button').count() === 3) && T.sent.length === 3);
  await S.p.click('#end');
  await S.p.waitForSelector('#byeP:not(.hidden)');
  check(`${lang}: the end: the TV has none, this page has none, and it says so`, !T.on && await S.p.locator('#strip button, #grid button').count() === 0 && await fits(S));
  check(`${lang}: one was put into the album, so it does not say that none is left`, !await seen(S, 't9'));
  await shot(S, `phone-4-bye-${lang}`);
  check(`${lang}: no error, nobody but the TV was asked`, S.errors.length === 0 && S.outside.length === 0, [...S.errors, ...S.outside].join(' | '));
  await S.ctx.close();
}

// ---- the TV ends it, the TV says no
{
  const T = tv(), S = await boot(T);
  await pick(S, pics(12)); T.slow = 250; await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)');
  T.on = false;
  await S.p.waitForSelector('#byeP:not(.hidden)', { timeout: 6000 });
  const n = T.sent.length; await S.p.waitForTimeout(900);
  check('Back on the TV ends it: the page says so and the rest of the photos are not sent', T.sent.length <= n + 1 && !T.on && n < 12, `${n} ${T.sent.length}`);
  await S.ctx.close();
}
{
  const T = tv({ keep: false }), S = await boot(T);
  await pick(S, pics(2)); await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)');
  check('a guest\'s phone has no way to the album', !await seen(S, 'keep') && await seen(S, 'end') && await fits(S));
  await shot(S, 'phone-5-guest-ar');
  await S.ctx.close();
}
const NO = ['show_later', 'show_over', 'show_kids', 'show_guests', 'show_scan', 'show_left', 'show_busy', 'show_off', 'show_adhan', 'open_home', 'show_full', 'show_refused', 'failed', 'slow_down'];
for (const en of [false, true]) {
  const T = tv(), S = await boot(T, { en }), said = new Set();
  await pick(S, pics(2));
  for (const no of NO) { T.no = no; await S.p.click('#yes'); await until(async () => !await S.p.isDisabled('#yes')); said.add(await state(S)); }
  check(`${en ? 'en' : 'ar'}: every no of the TV has its own words, and the photos stay picked for another try`, said.size === NO.length && ![...said].some(x => /undefined|show_|open_home|^$/.test(x)) && await S.p.locator('#grid button').count() === 2, [...said].join(' | '));
  T.no = ''; await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)');
  for (const no of ['photo_full', 'photo_refused', 'photo_camera', 'guests_on', 'show_kids']) { T.opNo = no; await S.p.click('#keep'); await S.p.waitForTimeout(80); check(`${en ? 'en' : 'ar'}: ${no} at the album is said in words`, (await state(S)).length > 8 && !/_/.test(await state(S)), await state(S)); }
  T.opNo = ''; T.gone = true; await S.p.evaluate(() => document.getElementById('next').click()); await S.p.waitForSelector('#none:not(.hidden)');
  check(`${en ? 'en' : 'ar'}: a session that ended: the page says how to come back`, !await seen(S, 'liveP') && (await state(S)).length > 8);
  await S.ctx.close();
}
for (const [why, id] of [['show_kids', 'why'], ['show_over', 'why'], ['show_scan', 'why'], ['', 'busy']]) {
  const S = await boot(tv(id === 'busy' ? { busy: true } : { why }));
  check(`${why || 'another phone shows'}: said before anything is picked`, (await state(S)).length > 8 && await seen(S, 'pickP'));
  if (why === 'show_scan') await shot(S, 'phone-6-no-ar');
  await S.ctx.close();
}
{   // a weak Wi-Fi: one photo is lost twice on its way
  const T = tv(), S = await boot(T);
  await pick(S, pics(3)); await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)'); T.drop = 2;
  check('a photo lost on a weak Wi-Fi is sent again', await until(() => T.got.filter(Boolean).length === 3, 9000), T.got.length);
  await S.ctx.close();
}
// ---- odd files, many of them
{
  const T = tv(), S = await boot(T);
  await S.p.setInputFiles('#pick', [{ name: 'a.jpg', mimeType: 'image/jpeg', buffer: Buffer.from('<html>not a photo</html>') }]);
  check('a file that is no photo: a kind word, and the page stays where it is', await until(async () => (await state(S)).length > 8) && await seen(S, 'pickP') && !await seen(S, 'askP'));
  await pick(S, [{ name: 'a.mp4', mimeType: 'video/mp4', buffer: Buffer.from('0000ftypmp42') }, ...pics(2), { name: 'cut.jpg', mimeType: 'image/jpeg', buffer: P[0].subarray(0, 150) }]);
  check('among good ones it is left out, and said', await S.p.locator('#grid button').count() === 2 && /٢/.test(await state(S)), await state(S));
  await S.p.click('#no');
  check('no: nothing was sent, and the page is as it began', await seen(S, 'pickP') && T.sent.length === 0);
  await pick(S, Array.from({ length: 53 }, (_, i) => file(P[3], i)));
  check('fifty at most, and it says so', await S.p.locator('#grid button').count() === 50 && /٥٠/.test(await state(S)), await state(S));
  await S.p.locator('#grid button').first().click(); await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)');
  check('forty nine go up, one after the other', await until(() => T.sent.length === 49, 20000) && T.sent.every((x, i) => x.n === i && x.total === 49), T.sent.length);
  await S.p.locator('#strip button').nth(40).click();
  check('the small ones move so the one on the screen is seen', await until(async () => await S.p.evaluate(() => { const r = document.querySelectorAll('#strip button')[40].getBoundingClientRect(); return r.left >= 0 && r.right <= innerWidth; })));
  check('no error with odd files', S.errors.length === 0, S.errors.join(' | '));
  await S.ctx.close();
}
// ---- small phones, the light look, a large font; pairing from the TV's code
for (const [w, h, scheme, en] of [[320, 568, 'dark', false], [360, 640, 'light', true], [412, 915, 'light', false]]) {
  const S = await boot(tv(), { w, h, scheme, en });
  const a = await fits(S); await pick(S, pics(5)); const b = await fits(S); await S.p.click('#yes'); await S.p.waitForSelector('#liveP:not(.hidden)'); await S.p.waitForTimeout(200); const c = await fits(S);
  check(`${w} x ${h} ${scheme} ${en ? 'en' : 'ar'}: nothing cut, every button a finger's size`, a && b && c, [a, b, c].join());
  await shot(S, `phone-7-${w}-${scheme}-${en ? 'en' : 'ar'}`);
  await S.ctx.close();
}
{
  const S = await boot(tv(), { session: false, hash: '#' + 'a'.repeat(32) });
  check('the TV\'s code: its token leaves the address bar at once', (await S.p.evaluate(() => location.href)) === 'http://tv.test/s');
  check('after the yes on the TV it is ready', await until(() => seen(S, 'pickP')));
  await S.ctx.close();
  for (const [name, more] of [['the TV said no', { pairing: { ok: true, status: 'denied' } }], ['an old code', { pair: { ok: false, error: 'wrong' } }], ['too many wrong codes', { pair: { ok: false, error: 'locked' } }]]) {
    const D = await boot(tv(more), { session: false, hash: '#' + 'b'.repeat(32) });
    check(`${name}: said in words, and nothing to pick`, await until(async () => (await state(D)).length > 5 && !/_/.test(await state(D)), 4000) && !await seen(D, 'pickP'));
    await D.ctx.close();
  }
  const N = await boot(tv(), { session: false });
  check('no session and no code: where to find one', await seen(N, 'none') && !await seen(N, 'pickP'));
  await N.p.fill('#code', '12 3'); await N.p.click('#codeGo');
  check('R-1325: a code that is not six digits is said here, and the TV is not asked', (await state(N)).includes('ستة') && !(N.T.pairs || []).length);
  N.T.pair = { ok: false, error: 'wrong' }; await N.p.fill('#code', '١٢٣ ٤٥٦'); await N.p.click('#codeGo');
  check('R-1325: the six digits the TV shows are sent as they are, in either numbers; a wrong one is said', await until(async () => (await state(N)).includes('الرمز غلط')) && N.T.pairs[0].code === '123456');
  N.T.pair = null; await N.p.click('#codeGo');
  check('R-1325: and after the yes on the TV it is ready', await until(() => seen(N, 'pickP')) && !await seen(N, 'none'));
  await N.ctx.close();
}
// ---- «صوري»: the same day goes to the album with the photo (R-863), and the one wide way to this page
for (const en of [false, true]) {
  const T = tv(), S = await boot(T, { page: '/u', en });
  await shot(S, `phone-0-photos-${en ? 'en' : 'ar'}`);
  await S.p.setInputFiles('#pick', pics(4));
  await until(() => T.sent.length === 4, 20000);
  check(`R-863 ${en ? 'en' : 'ar'}: «صوري» sends the day each photo was taken, and none where the phone did not know it`, real || T.sent.map(x => x.day || '-').join() === '2024-02-29,2019-11-05,-,-' && !Buffer.concat(T.sent.map(x => x.b)).includes('SecretCam'), T.sent.map(x => x.day).join());
  check(`${en ? 'en' : 'ar'}: its wide button opens the page that shows them`, await seen(S, 't6') && await S.p.getAttribute('#t6', 'href') === '/s' && S.errors.length === 0, S.errors.join());
  await shot(S, `phone-8-photos-${en ? 'en' : 'ar'}`);
  await S.ctx.close();
}
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
