// report 842 (R-560): the phone page «صوري» said only «احذف بعضها» when the TV refused a photo as full, on a TV with gigabytes free. «full» is the
// count of «صوري» (Own.max: 10, 25 or 50 by the TV's memory), not its space: the page now says the number and that it is not the space, keeps
// the ones that did arrive in the line, and shows the list again (with its delete buttons). The TV's routes stubbed. Offline.   node tests/photo_full_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const SRC = fs.readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone/photos.html'), 'utf8');
const PHOTO = fs.readFileSync(path.join(ROOT, 'photos', fs.readdirSync(path.join(ROOT, 'photos')).find(f => f.endsWith('.jpg'))));

// a TV of `max` photos holding `have`: each /api/photo adds one until it is full
async function run(lang, max, have, picks) {
  const ctx = await browser.newContext({ viewport: { width: 400, height: 900 } });
  let n = have, lists = 0;
  const errors = [];
  await ctx.route('http://tv.test/**', async r => {
    const u = new URL(r.request().url());
    if (u.pathname === '/u') {
      const nonce = 'abc123';
      return r.fulfill({ status: 200, headers: { 'content-type': 'text/html; charset=utf-8', 'content-security-policy': "default-src 'none'; script-src 'nonce-" + nonce + "'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'" },
        body: SRC.replace('__NONCE__', nonce).replace('<html lang="ar"', '<html lang="' + lang + '"') });
    }
    if (u.pathname === '/api/photos') {
      lists++;
      return r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ ok: true, ids: Array.from({ length: n }, (_, i) => (i + 1) + '-1'), count: n, max }) });
    }
    if (u.pathname === '/api/photo') {
      if (n >= max) return r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ ok: false, error: 'photo_full' }) });
      n++;
      return r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ ok: true, result: 'photo_added' }) });
    }
    return r.fulfill({ status: 404, body: '' });
  });
  const p = await ctx.newPage();
  p.on('console', m => { if (/Refused|Content Security Policy/.test(m.text())) errors.push(m.text()); });
  p.on('pageerror', e => errors.push(e.message));
  await p.addInitScript(() => sessionStorage.setItem('urtv', 's1'));
  await p.goto('http://tv.test/u');
  await p.waitForFunction(() => /\d/.test(document.getElementById('tvHead').textContent) || document.getElementById('onTv').classList.contains('hidden'), null, { timeout: 5000 }).catch(() => {});
  const before = lists;
  await p.setInputFiles('#pick', Array.from({ length: picks }, (_, i) => ({ name: 'p' + i + '.jpg', mimeType: 'image/jpeg', buffer: PHOTO })));
  await p.waitForFunction(() => /[0-9٠-٩].*(صورة|photos)/.test(document.getElementById('state').textContent) && !/يرسل|Sending/.test(document.getElementById('state').textContent), null, { timeout: 15000 }).catch(() => {});
  await p.waitForTimeout(300);
  const r = await p.evaluate(() => ({ state: document.getElementById('state').textContent, head: document.getElementById('tvHead').textContent }));
  r.relisted = lists > before; r.errors = errors; r.n = n;
  await ctx.close();
  return r;
}

const a = await run('ar', 10, 10, 1);
check('full: the line names the number of «صوري» and says the limit is the count, not the space', /10/.test(a.state) && /عدد/.test(a.state) && /مساحة/.test(a.state), JSON.stringify(a));
check('full: the list on the TV is shown again (to delete from it)', a.relisted && /10 من 10/.test(a.head) && !a.errors.length, JSON.stringify(a));
const b = await run('ar', 10, 8, 4);
check('two of four arrive, then full: the line keeps «وصلت 2» before why the rest did not', b.n === 10 && /وصلت 2/.test(b.state) && /10 صورة/.test(b.state), JSON.stringify(b));
check('the list shows the two new ones (10 of 10)', b.relisted && /10 من 10/.test(b.head), JSON.stringify(b));
const e = await run('en', 25, 25, 1);
check('English: the number and «not the space»', /25/.test(e.state) && /not the space/.test(e.state) && !e.errors.length, JSON.stringify(e));

await browser.close();
console.log(failed ? '\n' + failed + ' failed' : '\nall passed');
process.exit(failed ? 1 : 0);
