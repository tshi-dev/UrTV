// 4.4 the screensaver's designs (#design=, #bar=, #barat=, #wx=; the owner approved them: docs/mockups/saver-designs): each one shows what it should and
// hides the rest; the prayer's name and its time never touch (the owner: «المغرب» ran into «٥:٢١»), in every place the page prints them; in «خط اليوم»
// the «now» dot never sits on a time; the default (info) is the page as it always was; the launcher's cards never take a design.
//   python3 src/build.py && node tests/saver_designs.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { hear, heard } from './our_letters.mjs';
import { readFileSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const QUOTES = JSON.parse(readFileSync(path.join(ROOT, 'dist/quotes.json'), 'utf8'));
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const NOW = new Date('2026-10-22T13:58:00Z');   // Thursday 16:58 in Riyadh: Maghrib is next

async function open(hash, w = 1920, h = 1080, page = 'tv.html') {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const m = r.request().url().match(/\/master\/(assets\/fonts\/.+)$/);
    return m ? r.fulfill({ path: path.join(ROOT, m[1]), headers: { 'Access-Control-Allow-Origin': '*' } }).catch(() => r.abort()) : r.abort();
  });
  const p = await ctx.newPage(); await p.clock.setFixedTime(NOW);
  const errors = []; p.on('pageerror', e => errors.push(e.message));
  await p.goto('file://' + path.join(ROOT, 'dist', page) + '#city=' + encodeURIComponent('الرياض') + '&lat=24.7136&lon=46.6753&gap=0&panel=verse&slot=countdown&cd=2026-12-18&cdname=' + encodeURIComponent('إجازة نهاية الفصل') + hash);
  await p.waitForFunction(() => typeof DAY_TIMES !== 'undefined' && DAY_TIMES && document.getElementById('prayer-time').textContent, null, { timeout: 8000 }).catch(() => errors.push('no prayer times'));
  await p.evaluate(() => { tickPrayer(); designTick();
    window.shown = sel => { const e = document.querySelector(sel); return !!e && !e.hidden && getComputedStyle(e).display !== 'none' && e.getBoundingClientRect().width > 0; }; });
  await hear(p);
  return { p, ctx, errors };
}
// two boxes do not overlap, and the gap between them (px) on the line
const apart = (a, b) => a && b && (a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top);

for (const [w, h] of [[1920, 1080], [1280, 720], [960, 540]]) {
  {   // info: the page as it was; its prayer panel's name and time apart
    const { p, ctx, errors } = await open('', w, h);
    const r = await p.evaluate(() => {
      const n = document.getElementById('prayer-name').getBoundingClientRect(), t = document.getElementById('prayer-time').getBoundingClientRect();
      return { cls: [...document.documentElement.classList].filter(c => c.startsWith('sd-')), n: n.toJSON(), t: t.toJSON(), ay: shown('.sd-ay'), extra: document.querySelectorAll('body > .sd-line, body > .sd-bar, body > .sd-dl').length,
        top: getComputedStyle(document.querySelector('.top')).display !== 'none', bottom: getComputedStyle(document.querySelector('.bottom')).display !== 'none' };
    });
    check(`${w}: info (the default): no line, bar or curve added, the top and the bottom row there, its verse card leaves the ayah's area empty; no script errors`,
      r.cls.join() === 'sd-info' && !r.ay && !r.extra && r.top && r.bottom && !errors.length, JSON.stringify(r) + errors.join('; '));
    check(`${w}: info: the next prayer's name and its time do not touch (the prayer panel)`, apart(r.n, r.t) && Math.min(Math.abs(r.n.left - r.t.right), Math.abs(r.t.left - r.n.right)) >= 4, JSON.stringify(r));
    await ctx.close();
  }
  {   // «نظيفة»: the clock, the day, the next prayer; the name and the time apart, the time its own isolated run
    const { p, ctx, errors } = await open('&design=clean', w, h);
    const r = await p.evaluate(() => {
      const b = document.querySelector('.sd-line .n b'), t = document.querySelector('.sd-line .n .pt');
      const gap = b && t ? Math.min(Math.abs(b.getBoundingClientRect().left - t.getBoundingClientRect().right), Math.abs(t.getBoundingClientRect().left - b.getBoundingClientRect().right)) : -1;
      return { b: b && b.getBoundingClientRect().toJSON(), t: t && t.getBoundingClientRect().toJSON(), gap, em: b ? parseFloat(getComputedStyle(b).fontSize) : 0,
        iso: t ? getComputedStyle(t).unicodeBidi : '', text: (document.querySelector('.sd-line') || {}).textContent || '',
        top: getComputedStyle(document.querySelector('.top')).display, bottom: getComputedStyle(document.querySelector('.bottom')).display, clock: document.querySelector('.clockwrap').parentElement === document.body };
    });
    check(`${w}: «نظيفة»: the day and the next prayer under the clock; the top and the bottom row hidden; no script errors`,
      r.text.includes('هـ') && r.text.includes('المغرب') && r.top === 'none' && r.bottom === 'none' && r.clock && !errors.length, JSON.stringify(r) + errors.join('; '));
    check(`${w}: «نظيفة»: «المغرب» and «٥:٢١ م» never touch: the time an isolated run, a gap of a quarter of the text's size at least`,
      apart(r.b, r.t) && r.gap >= r.em * .25 && r.iso === 'isolate', JSON.stringify(r));
    await ctx.close();
  }
  {   // «خط اليوم»: the six times on the line, the «now» dot clear of every time and name
    const { p, ctx, errors } = await open('&design=dayline', w, h);
    const r = await p.evaluate(() => {
      const dot = document.querySelector('.sd-dl .now'), d = dot && dot.getBoundingClientRect();
      const labels = [...document.querySelectorAll('.sd-dl .p b, .sd-dl .p i, .sd-dl .til, .sd-ay, .clock')].map(e => e.getBoundingClientRect());
      const hit = labels.filter(l => !(l.right <= d.left || d.right <= l.left || l.bottom <= d.top || d.bottom <= l.top)).length;
      const over = labels.some((a, i) => labels.some((b, k) => k > i && a.right > b.left + 1 && b.right > a.left + 1 && a.bottom > b.top + 1 && b.bottom > a.top + 1));
      return { over, n: document.querySelectorAll('.sd-dl .p').length, next: (document.querySelector('.sd-dl .p.next b') || {}).textContent, hit };
    });
    check(`${w}: «خط اليوم»: the six prayers on the line, the next one (المغرب) lit, the «now» dot on no name or time, no two names on each other; no script errors`,
      r.n === 6 && r.next === 'المغرب' && r.hit === 0 && !r.over && !errors.length, JSON.stringify(r) + errors.join('; '));
    await ctx.close();
  }
}
{   // R-1213 the English page swaps left and right in the styles: the line under the clock stands in the middle there too
  const { p, ctx, errors } = await open('&design=dayline', 1920, 1080, 'tv-en.html');
  const r = await p.evaluate(() => { const b = document.querySelector('.sd-dl .til').getBoundingClientRect(); return [b.left + b.width / 2, b.top]; });
  check('«خط اليوم» in English: the next prayer stands under the clock, in the middle; no script errors', Math.abs(r[0] - 960) < 3 && r[1] > 600 && !errors.length, r + errors.join('; '));
  await ctx.close();
}
for (const [hash, what, test] of [
  ['&design=big', '«ساعة كبيرة»: the clock alone, the day under it', () => shown('.sd-big-d') && getComputedStyle(document.querySelector('.top')).display === 'none'],
  ['&design=frame', '«لوحة»: the photo in its frame, the time, the day and the ayah on the wall beside it', () => shown('.sd-fdate') && shown('.sd-ay') && document.querySelector('.photo').getBoundingClientRect().right < innerWidth * .7 && document.querySelector('.clockwrap').getBoundingClientRect().right > innerWidth * .8],
  ['&design=clean&bar=prayers', 'the bar: the day\'s six prayers, the next one lit with how long; «نظيفة» then leaves the prayer out of its own line', () => document.querySelectorAll('.sd-bar .c').length === 6 && document.querySelector('.sd-bar .c.next em') && !document.querySelector('.sd-line .n')],
  ['&design=clean&bar=slot', 'the bar: the slot (here the countdown), at the bottom', () => shown('.sd-bar') && document.querySelector('.sd-bar').textContent.includes('إجازة نهاية الفصل') && document.querySelector('.sd-bar').classList.contains('at-bottom')],
  ['&design=clean&bar=prayers&barat=clock', 'the bar under the clock, clear of the day\'s line', () => document.querySelector('.sd-bar.at-clock') && document.querySelector('.sd-bar').getBoundingClientRect().bottom <= document.querySelector('.sd-line').getBoundingClientRect().top],
  ['&design=clean&wx=corner', 'the weather in the corner (here none came: nothing shown, no empty box)', () => { const e = document.querySelector('.sd-wx'); return !!e && (e.hidden || e.textContent.trim().length > 0); }],
  ['&design=info&wx=off', 'info with the weather off: the rest of the top stays', () => document.documentElement.classList.contains('sd-wx-off') && getComputedStyle(document.querySelector('.top')).display !== 'none'],
  ['&design=nonsense&bar=x&wx=y', 'an unknown value: info, no bar, the weather where it was', () => !document.querySelector('body > .sd-bar') && ![...document.documentElement.classList].some(c => c.startsWith('sd-') && c !== 'sd-info')],
  ['&design=clean&bar=slot&panel=none', 'a bar at the bottom has the ayah\'s place', () => !shown('.sd-ay')],
  ['&design=clean&versekind=verse', 'verses only: an ayah and never a hadith', () => { SD_AY.clean[0] = 0; sdAyah(); return !document.querySelector('.sd-ay .q.h'); }],
  ['&design=dayline', 'a day without Asr\'s time: no label at midnight', () => { for (const k of ['Asr']) delete DAY_TIMES[k]; designTick(); return document.querySelectorAll('.sd-dl .p').length === 5; }],
  ['&design=dayline&bar=slot&barat=clock', '«خط اليوم» with a bar under the clock: clear of the next prayer\'s line and of the ayah', () => { const o = (x, y) => { const a = document.querySelector(x), b = document.querySelector(y); if (!a || !b || b.hidden) return false; const m = a.getBoundingClientRect(), n = b.getBoundingClientRect(); return m.left < n.right && n.left < m.right && m.top < n.bottom && n.top < m.bottom; }; return shown('.sd-bar') && !o('.sd-bar', '.sd-dl .til') && !o('.sd-bar', '.sd-ay'); }],
  ['&design=big&ayah=0', '#ayah=0: no ayah', () => !shown('.sd-ay')],
  ['&design=clean&versekind=hadith', 'the hadith: narrator, words, source', () => document.querySelectorAll('.sd-ay .s').length === 2 && shown('.sd-ay .q.h')],
]) {
  const { p, ctx, errors } = await open(hash);
  check(`${what}; no script errors`, await p.evaluate(test) && !errors.length, errors.join('; ') + await p.evaluate(() => document.documentElement.className));
  await ctx.close();
}
for (const [w, h] of [[1920, 1080], [960, 540]]) for (const d of ['info', 'clean', 'big', 'frame', 'dayline']) {   // four hundred days of ayat and hadiths: whole on the screen, over no clock, day or corner, and word for word from the list
  const { p, ctx, errors } = await open('&panel=none&design=' + d, w, h);
  const bad = await p.evaluate(all => {
    VERSES = all.verses; HADITH = all.hadith;
    const out = [], seen = new Set(), box = s => [...document.querySelectorAll(s)].filter(e => getComputedStyle(e).display !== 'none').map(e => { const r = document.createRange(); r.selectNodeContents(e); return r.getBoundingClientRect(); }).filter(r => r.width);
    for (let n = 0; n < 400; n++) {
      try { sdAyah(n); seen.add(document.querySelector('.sd-ay .q').textContent); } catch (e) { return ['' + e]; }
      const a = box('.sd-ay')[0], t = (document.querySelector('.sd-ay .q') || {}).textContent || '';
      if (!a) { out.push(n + ' empty'); continue; }
      if (a.left < 0 || a.right > innerWidth + 1 || a.top < 0 || a.bottom > innerHeight) out.push(n + ' off the screen');
      for (const s of ['.clock', '.sd-line', '.sd-big-d', '.sd-fdate', '.dates', '.markets', '.sd-dl .p', '.sd-dl .til', '.bottom']) for (const b of box(s)) if (a.right > b.left + 1 && b.right > a.left + 1 && a.bottom > b.top + 1 && b.bottom > a.top + 1) out.push(n + ' on ' + s + ' «' + t.slice(0, 30) + '»');
      if (!VERSES.some(v => '﴿' + v.text + '﴾' === t) && !HADITH.some(x => x.parts.some(q => q[1] === t))) out.push(n + ' not word for word');
    }
    if (seen.size < 50) out.push('only ' + seen.size + ' texts');
    return out;
  }, QUOTES);
  check(`${w}x${h} ${d}: four hundred days of ayat and hadiths stand whole and alone, word for word`, !bad.length && !errors.length, bad.slice(0, 6).join('; ') + errors.join('; '));
  await ctx.close();
}
{   // the launcher's card never takes a design
  const { p, ctx, errors } = await open('&widget=1&design=clean&bar=prayers', 461, 250);
  check('the launcher\'s card (#widget=1) never takes a design or a bar', await p.evaluate(() => !document.querySelector('body > .sd-bar, body > .sd-line') && ![...document.documentElement.classList].some(c => c.startsWith('sd-'))), errors.join('; '));
  await ctx.close();
}
check('every word of every page opened here is in our letters (R-1368)', !heard.size, [...heard].slice(0, 8).join(' | '));
await browser.close();
process.exit(failed ? 1 : 0);
