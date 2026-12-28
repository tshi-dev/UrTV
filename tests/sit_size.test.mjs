// 4.4 «مكان جلوسك» (#sit=near|far|farther), R-1251: the page's own words grow or shrink by one number, in every screensaver design; the usual place is the
// page as it always was, to the pixel; at the largest no text is cut, leaves the screen or stands on another, whichever ayah or hadith the turn brings.
//   python3 src/build.py && node tests/sit_size.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(hash, h, page) {
  const ctx = await browser.newContext({ viewport: { width: h * 16 / 9, height: h }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => { const m = r.request().url().match(/\/master\/(assets\/fonts\/.+)$/); return m ? r.fulfill({ path: path.join(ROOT, m[1]), headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => r.abort()) : r.abort(); });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date('2026-12-23T08:20:00Z'));
  await p.goto('file://' + path.join(ROOT, 'dist', page) + '#city=' + encodeURIComponent('الرياض') + '&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&motion=0&panel=prayers&off=matches&' + hash);
  await p.waitForFunction(() => typeof DAY_TIMES !== 'undefined' && DAY_TIMES && document.getElementById('prayer-time').textContent && VERSES.length, null, { timeout: 15000 }).catch(() => errors.push('no prayer times'));
  await p.evaluate(() => document.fonts.ready.then(() => { tickPrayer(); designTick(); }));
  return { p, ctx, errors };
}
const sizes = p => p.evaluate(() => [...document.querySelectorAll('body *')].filter(e => e.getBoundingClientRect().width).map(e => { const r = e.getBoundingClientRect(); return e.className + ' ' + getComputedStyle(e).fontSize + ' ' + [r.left, r.top, r.width, r.height].map(Math.round); }).join('\n'));
const same = (a, b) => { const x = a.split('\n'), y = b.split('\n'); return x.length > 9 && x.length === y.length && x.every((l, i) => { const m = l.lastIndexOf(' '), n = y[i].lastIndexOf(' '); return l.slice(0, m) === y[i].slice(0, n) && l.slice(m).split(',').every((v, k) => Math.abs(v - y[i].slice(n).split(',')[k]) <= 2); }); };   // 2 px: the page moves itself by that against burn-in
const word = { clean: '.sd-line .d', big: '.sd-big-d', frame: '.sd-fdate', dayline: '.sd-dl .p b', info: '.greg' };
for (const [page, h] of [['tv.html', 1080], ['tv.html', 720], ['tv-en.html', 1080]]) for (const d of Object.keys(word)) {
  if (process.env.ONLY && !process.env.ONLY.split(',').includes(page + d)) continue;
  const at = page.replace('.html', '') + ' ' + h + ' ' + d;
  const px = async hash => { const o = await open('design=' + d + hash, h, page), r = [await sizes(o.p), await o.p.evaluate(s => parseFloat(getComputedStyle(document.querySelector(s)).fontSize), word[d]), o]; return r; };
  const a = await px('');
  await a[2].ctx.close();
  if (h === 1080 && page === 'tv.html') { const u = await px('&sit=usual'); check(at + ': the usual place is the page as it was', same(a[0], u[0]), a[0].split('\n').map((x, i) => [x, u[0].split('\n')[i]]).filter(([x, y]) => x !== y).slice(0, 6).join(' // ')); await u[2].ctx.close(); }
  for (const [sit, f] of [['near', .9], ['far', 1.12], ['farther', 1.25]]) {
    const b = await px('&sit=' + sit), { p, ctx, errors } = b[2];
    const bad = await p.evaluate(f => {
      const out = new Set(), box = e => {   // the words themselves, not their blocks
        const w = document.createTreeWalker(e, NodeFilter.SHOW_TEXT), b = { left: 1e9, top: 1e9, right: -1e9, bottom: -1e9, width: 0 }; let t;
        while ((t = w.nextNode())) { if (!t.data.trim()) continue; const g = document.createRange(); g.selectNodeContents(t); const q = g.getBoundingClientRect(); if (!q.width) continue; b.left = Math.min(b.left, q.left); b.top = Math.min(b.top, q.top); b.right = Math.max(b.right, q.right); b.bottom = Math.max(b.bottom, q.bottom); b.width = b.right - b.left; }
        return b; };
      const others = ['.sd-line', '.sd-big-d', '.sd-fdate', '.clockwrap', '.hijri', '.greg', '.wxline', '.wxsub', '.markets', '.sd-dl .til', '.panel', '.week'].flatMap(s => [...document.querySelectorAll(s)]).filter(e => !e.hidden && e.getBoundingClientRect().width && getComputedStyle(e).display !== 'none');
      const hit = (a, b) => Math.min(a.right, b.right) - Math.max(a.left, b.left) > 2 && Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top) > innerHeight / 150;
      const names = [...document.querySelectorAll('.sd-dl .p')];
      for (const x of names) { const r = x.getBoundingClientRect(); if (r.left < 0 || r.right > innerWidth || r.top < 0 || r.bottom > innerHeight) out.add('out: ' + x.textContent); for (const y of names) if (x !== y && hit(r, y.getBoundingClientRect())) out.add(x.textContent + ' on ' + y.textContent); }
      for (const o of others) { const r = box(o); if (r.width && (r.left < -1 || r.right > innerWidth + 1 || r.bottom > innerHeight + 1)) out.add('out: ' + o.className); }
      for (const kind of ['verse', 'hadith']) { CONFIG.verseKind = kind; let seen = 0;
        for (let n = 0; n < 60; n++) { sdAyah(n); const q = document.querySelector('.sd-ay'); if (!q || q.hidden || !q.textContent) continue; const r = box(q); if (r.width > 0) seen++;
          if (r.left < -1 || r.top < -1 || r.right > innerWidth + 1 || r.bottom > innerHeight + 1) out.add(kind + ' ' + n + ' out ' + [r.left, r.top, r.right, r.bottom].map(Math.round));
          for (const o of others) if (hit(r, o.classList.contains('clockwrap') ? o.querySelector('.clock').getBoundingClientRect() : box(o))) out.add(kind + ' ' + n + ' on ' + o.className + ' ' + [r.left, r.right, r.bottom, box(o).left, box(o).right, box(o).top].map(Math.round)); } if (document.querySelector('.sd-ay') && !seen) out.add(kind + ': none was ever seen'); }
      return [...out];
    }, f);
    check(`${at} ${sit}: the words are ${f} of their size, nothing cut, out or on another`, Math.abs(b[1] / a[1] - f) < .02 && !bad.length && !errors.length, b[1] / a[1] + ' ' + bad.slice(0, 9).join('; ') + errors.join('; '));
    await ctx.close();
  }
}
await browser.close();
process.exit(failed ? 1 : 0);
