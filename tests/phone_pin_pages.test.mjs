// R-788: with a family PIN on the TV, «صوري» and «صوتياتي» on the phone ask for it before they delete something or make a sound the adhan. Both pages as
// they are in the APK, with the server's own answers (pin_required, pin_wrong), Arabic and English, the page's own CSP. Offline.
//   node tests/phone_pin_pages.test.mjs [folder for pictures]
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), SHOTS = process.argv[2];
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const html = f => fs.readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone', f), 'utf8');

// typed: what the person answers to each question for the PIN, in turn (null: «إلغاء»)
async function run(file, lang, locked, typed, act) {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });
  let photos = ['1:11', '2:22', '3:33'], sounds = [{ id: 1, name: 'دعاء السفر.mp3', size: '1.2 MB', use: 'none' }, { id: 2, name: 'أذان الحي.mp3', size: '3 MB', use: 'none' }];
  const sent = [], asked = [], errors = [];
  await ctx.route('http://tv.test/**', async r => {
    const u = new URL(r.request().url()), say = (status, o) => r.fulfill({ status, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/x') return r.fulfill({ status: 200, headers: { 'content-type': 'text/html; charset=utf-8', 'content-security-policy': "default-src 'none'; script-src 'nonce-abc'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'" },
      body: html(file).replace('__NONCE__', 'abc').replace('<html lang="ar" dir="rtl">', lang === 'en' ? '<html lang="en" dir="ltr">' : '<html lang="ar" dir="rtl">') });
    const change = r.request().method() === 'POST' ? JSON.parse(r.request().postData()) : null;
    if (change) {
      sent.push(change);
      if (locked && change.pin !== '1234') return say(403, { ok: false, error: change.pin ? 'pin_wrong' : 'pin_required' });
      if (u.pathname === '/api/photo_del') photos = photos.filter(x => x !== change.id);
      else if (change.op === 'delete') sounds = sounds.filter(x => x.id !== change.id);
      else sounds.find(x => x.id === change.id).use = change.as;
      return say(200, { ok: true });
    }
    if (u.pathname === '/api/photos') return say(200, { ok: true, ids: photos, count: photos.length, max: 10 });
    if (u.pathname === '/api/audio') return say(200, { ok: true, chunk: 524288, file_max: '20 MB', total_max: '200 MB', used: '4 MB', items: sounds });
    return r.fulfill({ status: 404, body: '' });
  });
  const p = await ctx.newPage();
  p.on('pageerror', e => errors.push(e.message));
  p.on('console', m => { if (/Refused|Content Security Policy/.test(m.text())) errors.push(m.text()); });
  p.on('dialog', async d => {
    if (d.type() === 'confirm') return d.accept();
    asked.push(d.message());
    const a = typed.shift();
    return a == null ? d.dismiss() : d.accept(a);
  });
  await p.addInitScript(() => sessionStorage.setItem('urtv', 's1'));
  await p.goto('http://tv.test/x');
  await p.waitForSelector(file === 'photos.html' ? '.ph button' : '.use button');
  const state = async () => { await p.waitForTimeout(250); return p.evaluate(() => document.getElementById('state').textContent); };
  const out = await act(p, state);
  if (SHOTS) await p.screenshot({ path: path.join(SHOTS, `phone-pin-${file.replace('.html', '')}-${lang}.png`) });
  Object.assign(out, { sent, asked, errors, photos, sounds });
  await ctx.close();
  return out;
}
const arabic = /[\u0600-\u06ff]/;

const two = async (p, state) => { await p.click('.ph button >> nth=0'); const one = await state(); await p.click('.ph button >> nth=0'); return { one, two: await state() }; };
const a = await run('photos.html', 'ar', true, ['1111', '١٢٣٤'], two);
check('«صوري»: a delete asks for the family PIN; a wrong one says so and asks again; Arabic digits are fine', a.asked.length === 2 && /رمز الرقابة الأبوية/.test(a.asked[0]) && /الرمز غلط/.test(a.asked[1]) && /انحذفت/.test(a.one), JSON.stringify(a));
check('«صوري»: the next photo does not ask again on the same page', a.photos.length === 1 && /انحذفت/.test(a.two) && a.sent.at(-1).pin === '1234' && !a.errors.length, JSON.stringify(a));
const one = async (p, state) => { await p.click('.ph button >> nth=0'); return { one: await state() }; };
const b = await run('photos.html', 'ar', true, [null], one);
check('«صوري»: «إلغاء» deletes nothing and says so', b.photos.length === 3 && b.one === 'ما حذفنا شيء.' && b.asked.length === 1, JSON.stringify(b));
const c = await run('photos.html', 'en', true, ['1234'], one);
check('My photos in English', c.photos.length === 2 && /family PIN/.test(c.asked[0]) && !arabic.test(c.asked[0] + c.one) && /Deleted/.test(c.one), JSON.stringify(c));
const d = await run('photos.html', 'ar', false, [], one);
check('without a PIN on the TV nothing is asked', d.photos.length === 2 && !d.asked.length && !('pin' in d.sent[0]), JSON.stringify(d));

const DUA = 0, OWN = 1, DEL = 4;   // the buttons of one sound
const press = (i, b) => async (p, state) => { await p.click(`.f >> nth=${i} >> .use button >> nth=${b}`); return { one: await state() }; };
const e = await run('audio.html', 'ar', true, ['12', '1234'], press(0, DEL));
check('«صوتياتي»: a delete asks for the PIN, three or two digits are asked for again here', e.sounds.length === 1 && e.asked.length === 2 && e.sent.length === 2 && !e.errors.length, JSON.stringify(e));
const f = await run('audio.html', 'ar', true, ['1234'], press(1, OWN));
check('«صوتياتي»: making a sound the adhan asks too', f.sounds[1].use === 'own' && f.asked.length === 1, JSON.stringify(f));
const g = await run('audio.html', 'ar', true, [null], press(0, DUA));
check('«صوتياتي»: «إلغاء» changes nothing, and does not go on to say how to set its time', g.sounds[0].use === 'none' && g.one === 'ما غيّرنا شيء.', JSON.stringify(g));
const h = await run('audio.html', 'en', true, [null], press(0, DEL));
check('My sounds in English', h.sounds.length === 2 && /family PIN/.test(h.asked[0]) && h.one === 'Nothing was changed.', JSON.stringify(h));
const i = await run('audio.html', 'ar', false, [], press(0, DUA));
check('without a PIN: the dua is set and the page says where its time is', i.sounds[0].use === 'dua' && !i.asked.length && /اضبط وقته/.test(i.one), JSON.stringify(i));

await browser.close();
console.log(failed ? '\n' + failed + ' failed' : '\nall passed');
process.exit(failed ? 1 : 0);
