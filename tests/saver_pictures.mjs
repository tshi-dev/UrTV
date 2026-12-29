// 4.4 «شاشتك»: the small still pictures of the screensaver's choices (android/app/src/main/assets/savers), taken from the real page: each design (info is the clock's large size too), the clock's two smaller sizes, and the page
// without the ayah. The settings show them under the large screen, and as the large screen on a weak TV, where no live page runs.   python3 src/build.py && node tests/saver_pictures.mjs   (and once more with «en»: savers/en, R-1479)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { mkdirSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), EN = process.argv[2] === 'en', OUT = path.join(ROOT, 'android/app/src/main/assets/savers', EN ? 'en' : '');
const PICS = {   // name: the page's settings, the photo under it (assets/backgrounds)
  clean: ['design=clean&panel=none', 'XDtzu1D2P8c'], info: ['design=info&panel=prayers', '9hWJs7iblh8'], big: ['design=big&panel=none', 'LAj90eAXOZA'],
  frame: ['design=frame&panel=none', 'f5ZB0LHwi0s'], dayline: ['design=dayline&panel=none', 't3dlLOhdEzs'], noayah: ['design=clean&panel=none&ayah=0', 'XDtzu1D2P8c'],
  medium: ['design=info&panel=prayers&clocksize=medium', '9hWJs7iblh8'], small: ['design=info&panel=prayers&clocksize=small', '9hWJs7iblh8'],
};
mkdirSync(OUT, { recursive: true });
const b = await chromium.launch(), ctx = await b.newContext({ viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1120 / 1920, timezoneId: 'Asia/Riyadh' });
let photo = '';
await ctx.route(/^https?:/, r => {
  const u = r.request().url(), m = u.match(/\/master\/(assets\/fonts\/.+)$/);
  if (m) return r.fulfill({ path: path.join(ROOT, m[1]), headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => r.abort());
  return /\.(jpe?g|webp|png)/.test(u) && !/masks/.test(u) ? r.fulfill({ path: path.join(ROOT, 'assets/backgrounds', photo + '.jpg'), contentType: 'image/jpeg', headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort();
});
for (const [name, [hash, bg]] of Object.entries(PICS)) {
  photo = bg;
  const p = await ctx.newPage();
  await p.clock.setFixedTime(Date.parse('2026-12-27T15:36:00+03:00'));
  await p.goto('file://' + path.join(ROOT, EN ? 'dist/tv-en.html' : 'dist/tv.html') + '#city=' + encodeURIComponent(EN ? 'Riyadh' : 'الرياض') + (EN ? '&lang=en' : '') + '&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&motion=0&nightdim=0&mkbar=off&off=matches' + (EN ? '' : '&digits=hindi') + '&' + hash);
  await p.waitForTimeout(6000);
  await p.screenshot({ path: path.join(OUT, name + '.jpg'), type: 'jpeg', quality: 76 });
  await p.close();
}
await b.close();
