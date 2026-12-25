// Reports 841/845 (an Android 9 Xiaomi on 4.3.7, «مدن السعودية» on): the screensaver showed the clock, the weather and the hadith but never a
// photo, reloaded or reinstalled. 4.3.7's page placed the photo with `.photo{position:fixed;inset:0}`; `inset` is Chrome 87, and the setup lets
// a WebView from 80 through (optimize/precheck.py), so on WebView 80-86 the declaration is dropped and the photo is a box of no size: set, loaded,
// never seen. 4.4 gives each side its own value (R-112, tests/webview66_test.py reads the source). Here the built page runs in a real browser as
// such an engine sees it (every `inset:` declaration taken out of its CSS) with a pack chosen: the photo must cover the screen, be the pack's,
// and its dimming layer must not cover it black.   node tests/photo_old_engine.test.mjs [page.html]  (another page: the built page of a release)
import { chromium } from 'playwright';
import { readFileSync, writeFileSync, mkdtempSync, rmSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import os from 'node:os';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const JPEG = Buffer.from('/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=', 'base64');

// what an engine before Chrome 87 keeps of the page: the same CSS without its `inset:` declarations (inset-inline and the like stay: not ours to test here)
const src = readFileSync(process.argv[2] || path.join(ROOT, 'dist/tv.html'), 'utf8');
const old = src.replace(/<style[^>]*>[\s\S]*?<\/style>/g, s => s.replace(/(^|[;{\s])inset\s*:[^;}]*;?/g, '$1'));
const dir = mkdtempSync(path.join(os.tmpdir(), 'urtv-old-engine-'));
const page = path.join(dir, 'tv.html');
writeFileSync(page, old);

const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) });
try {
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 720 } });
  await ctx.route('**/*', r => {
    const u = r.request().url();
    if (u.startsWith('https://packs.urtv.invalid/')) return u.endsWith('.jpg') ? r.fulfill({ contentType: 'image/jpeg', body: JPEG }) : r.abort();
    if (u.startsWith('file:') || u.startsWith('data:')) return r.continue();
    return r.abort();   // offline: no hosted photos, no data
  });
  const p = await ctx.newPage();
  const errors = [];
  p.on('pageerror', e => errors.push(String(e)));
  await p.goto('file://' + page + '#tz=Asia/Riyadh&gap=0&ours=0');
  await p.waitForTimeout(800);
  await p.evaluate(() => { CONFIG.packs = [['ksa-cities', 3]]; CONFIG.ours = false; applyBackground(true); });   // as the app sends #packs= (window.UrtvNative)
  let bg = '';
  for (let i = 0; i < 40 && !bg.includes('packs.urtv.invalid'); i++) { await p.waitForTimeout(250); bg = await p.evaluate(() => document.querySelector('.photo').style.backgroundImage); }
  const box = await p.evaluate(() => {
    const ph = document.querySelector('.photo'), r = ph.getBoundingClientRect(), a = getComputedStyle(ph, '::after');
    return { w: r.width, h: r.height, vw: innerWidth, vh: innerHeight, shade: +a.opacity, aw: a.width, ah: a.height };
  });
  check('a pack chosen: its photo is the background', bg.includes('packs.urtv.invalid/ksa-cities/'), bg);
  check('without `inset` (WebView 80-86): the photo still covers the whole screen', box.w >= box.vw && box.h >= box.vh, JSON.stringify(box));
  check('…and its dimming layer covers it too, never black (the photo\'s own few percent)', box.shade < 0.5 && parseFloat(box.aw) >= box.vw && parseFloat(box.ah) >= box.vh, JSON.stringify(box));
  check('no page error', !errors.length, errors.join(' | '));
  await ctx.close();
} finally {
  await browser.close();
  rmSync(dir, { recursive: true, force: true });
}
process.exit(failed ? 1 : 0);
