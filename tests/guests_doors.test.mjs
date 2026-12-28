// R-813: with guests in the house a phone that is connected already gets nothing of the family's by its other pages: the copy (/b) and «صوري» (/u) say one kind line,
// in both languages, and no picture. The TV's answers are stubs (what PhoneActions says then: tests/guests_test.py).   node tests/guests_doors.test.mjs
import { chromium } from 'playwright';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), NONCE = 'n0nce123';
const page = n => readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone', n + '.html'), 'utf8').replace('__NONCE__', NONCE);
const CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

async function boot(name, en, tv) {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 844 } }), S = { ctx, asked: [], errors: [], tv };
  const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==', 'base64');
  await ctx.route('**/*', async r => {
    const u = new URL(r.request().url()), json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/x') return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: en ? page(name).replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : page(name) });
    if (!u.pathname.startsWith('/api/')) return r.abort();
    S.asked.push(u.pathname);
    const no = { ok: false, error: 'guests_on' };
    if (u.pathname === '/api/backup') return json(tv.guests ? no : { ok: true, name: 'urtv-backup-1.json', backup: '{}' });
    if (u.pathname === '/api/restore') return json(tv.guests ? no : { ok: true, result: 'on_tv' });
    if (u.pathname === '/api/photos') return json(tv.guests ? { ok: true, ids: [], guests: true } : { ok: true, ids: ['1:1', '2:2'], count: 2, max: 50 });
    if (u.pathname === '/api/photo_del') return json(tv.guests ? no : { ok: true, result: 'photo_deleted' });
    if (u.pathname.startsWith('/api/photo_thumb/')) return tv.guests ? r.fulfill({ status: 404, body: '' }) : r.fulfill({ status: 200, contentType: 'image/png', body: PNG });
    return json({ ok: false, error: 'failed' });
  });
  const p = S.p = await ctx.newPage();
  p.on('pageerror', e => S.errors.push(e.message));
  p.on('dialog', d => d.accept());
  await p.addInitScript(() => { try { sessionStorage.setItem('urtv', 's1'); } catch (e) { } });
  await p.goto('http://tv.test/x');
  await p.waitForTimeout(250);
  S.said = () => p.evaluate(() => document.body.innerText);
  return S;
}

for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', here = en ? /You have guests now/ : /عندكم ضيوف الحين/;
  let S = await boot('backup', en, { guests: true });
  await S.p.click('#down'); await S.p.waitForTimeout(200);
  check(`${l} /b: the copy is not given, and the page says why`, here.test(await S.p.textContent('#state')) && S.asked.includes('/api/backup'), await S.p.textContent('#state'));
  await S.p.evaluate(() => { document.getElementById('state').textContent = ''; });
  await S.p.setInputFiles('#file', { name: 'a.json', mimeType: 'application/json', buffer: Buffer.from('{}') }); await S.p.waitForTimeout(250);
  check(`${l} /b: a file sent back is refused with the same line`, here.test(await S.p.textContent('#state')) && S.asked.includes('/api/restore'), await S.p.textContent('#state'));
  check(`${l} /b: no fault on the page`, !S.errors.length, S.errors.join(' | '));
  await S.ctx.close();

  S = await boot('photos', en, { guests: true });
  check(`${l} /u: one kind line where the photos were, no picture and no count`, here.test(await S.said()) && await S.p.evaluate(() => !document.querySelector('#grid img')) && !/undefined|0 (من|of) 0/.test(await S.said()) && !S.asked.some(a => a.includes('thumb')), await S.said());
  S.tv.guests = false; await S.p.reload(); await S.p.waitForTimeout(300);
  check(`${l} /u: they left: the photos are there as before`, !here.test(await S.said()) && await S.p.evaluate(() => document.querySelectorAll('#grid img').length === 2) && /2 (من|of) 50/.test(await S.said()), await S.said());
  S.tv.guests = true; await S.p.click('#grid button'); await S.p.waitForTimeout(300);
  check(`${l} /u: a delete from a page that was open before is refused with the line, and the photos go from it`, here.test(await S.p.textContent('#state')) && await S.p.evaluate(() => !document.querySelector('#grid img')) && !S.errors.length, await S.said() + S.errors.join(' | '));
  await S.ctx.close();
}
await browser.close();
console.log(failed ? 'FAILED: ' + failed : 'all passed');
process.exit(failed ? 1 : 0);
