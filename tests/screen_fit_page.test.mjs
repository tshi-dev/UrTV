// 4.4 a TV that says twice its density (1080p at 640): the web view counts the page's px in the TV's density, so the cards were drawn for half the
// screen. With &fit= (ScreenFit.page) the page is laid out as at the app's own density. A phone-style viewport stands in for the web view here.
//   python3 src/build.py && node tests/screen_fit_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const DIST = process.env.URTV_DIST || path.join(path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const HASH = '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&widget=1&panel=nextprayer&row=1';
async function look(file, w, h, dpr, hash) {
  const ctx = await browser.newContext({ viewport: { width: Math.round(w / dpr), height: Math.round(h / dpr) }, deviceScaleFactor: dpr, isMobile: true, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage(); const errors = []; p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(Date.parse('2026-12-22T20:47:00+03:00'));
  await p.goto('file://' + path.join(DIST, file) + hash); await p.waitForTimeout(2500);
  const r = await p.evaluate(() => ({ w: innerWidth, h: innerHeight, meta: document.querySelector('meta[name=viewport]').content,
    boxes: [...document.querySelectorAll('.mid *')].filter(e => e.getClientRects().length).map(e => { const b = e.getBoundingClientRect(); return [b.x, b.y, b.width, b.height]; }) }));
  await ctx.close(); return { ...r, errors };
}
const near = (a, b) => a.length === b.length && a.length > 3 && a.every((x, i) => x.every((v, k) => Math.abs(v - b[i][k]) < 1));
for (const [file, w, h, own, tv, label] of [['tv.html', 1676, 196, 2, 4, '1080p at 640'], ['tv-en.html', 1676, 196, 2, 4, '1080p at 640'], ['tv.html', 1120, 132, 1.33125, 2, '720p at 320'], ['tv.html', 1920, 1080, 2, 3, '1080p at 480, the whole screen']]) {
  const normal = await look(file, w, h, own, HASH), fitted = await look(file, w, h, tv, HASH + '&fit=' + own), was = await look(file, w, h, tv, HASH);
  check(`${file} ${label}: every box where the usual TV has it`, near(normal.boxes, fitted.boxes) && Math.abs(fitted.w - normal.w) <= 1, JSON.stringify([normal.w, fitted.w, normal.boxes.length, fitted.boxes.length]));
  check(`${file} ${label}: without it the page is drawn for ${was.w} px (this test sees the fault)`, was.w < normal.w - 100);
  check(`${file} ${label}: no script error`, !fitted.errors.length, fitted.errors.join('; '));
}
const plain = 'width=device-width, initial-scale=1, viewport-fit=cover';
for (const f of ['', '&fit=2', '&fit=2.01', '&fit=0', '&fit=abc', '&fit=99']) { const r = await look('tv.html', 1676, 196, 2, HASH + f); check(`density 2, «${f}»: the viewport is left alone`, r.meta === plain && !r.errors.length, r.meta); }
await browser.close();
process.exit(failed ? 1 : 0);
