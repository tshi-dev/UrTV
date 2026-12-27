// 4.4 «شكل الساعة: عقارب» (#clockface=hands, a7medghazy's idea): the screensaver's dial. Every minute of the day: the hands where they should be and never over a
// numeral; every design and size: whole, over nothing; two attributes a minute and nothing between; absent, the page is what it was.
//   node tests/hands.test.mjs      (SHOTS=<dir> writes a picture of each)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { existsSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(hash, { file = 'tv.html', at = '2026-12-27T10:09:00', w = 960, h = 540, old = false } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const f = r.request().url().split('/').pop();
    if (/\.woff2$/.test(f) && existsSync(path.join(ROOT, 'assets/fonts', f))) return r.fulfill({ path: path.join(ROOT, 'assets/fonts', f), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  if (old) await p.addInitScript(() => { delete window.ResizeObserver; });
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(Date.parse(at + '+03:00'));
  await p.goto('file://' + path.join(DIST, file) + '#city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&motion=0&' + hash);
  await p.waitForFunction(() => typeof HANDS !== 'undefined' && PRAYERS.length && document.getElementById('ck-h').textContent !== '--', null, { timeout: 8000 }).catch(() => {});
  await p.evaluate(() => document.fonts && document.fonts.ready);
  await p.waitForTimeout(300);
  return { p, ctx, errors };
}
const near = (a, b) => Math.abs(a - b) < .02;

{   // ---- every minute of the day
  for (const digits of ['hindi', 'latin']) {
    const { p, ctx, errors } = await open('clockface=hands&panel=none&digits=' + digits);
    const r = await p.evaluate(() => {
      const nums = [...document.querySelectorAll('.aface text')].map(t => { const b = t.getBBox(); return { t: t.textContent, x: +t.getAttribute('x'), y: +t.getAttribute('y') - (t.classList.contains('la') ? 7.6 : 8.6), b: [b.x, b.y, b.x + b.width, b.y + b.height] }; });
      const turn = g => +/rotate\(([-\d.]+)/.exec(g.getAttribute('transform'))[1], bad = [];
      const cap = g => { const l = g.querySelector('line:last-child'); return { len: 100 - l.y2.baseVal.value, half: parseFloat(getComputedStyle(l).strokeWidth) / 2 }; };
      const H = cap(HANDS.h), M = cap(HANDS.m);
      // a numeral's ink: its width without the side bearings and its cap height, the corners round (4) as a 0's are
      const hits = (deg, k) => { const a = deg * Math.PI / 180, x = 100 + k.len * Math.sin(a), y = 100 - k.len * Math.cos(a); return nums.some(n => { const dx = Math.max(n.b[0] + 5.5 - x, 0, x - n.b[2] + 5.5), dy = Math.max(n.y - 4.6 - y, 0, y - n.y - 4.6); return Math.hypot(dx, dy) < k.half + 4; }); };
      for (let m = 0; m < 1440; m++) {
        handsMinute({ h: Math.floor(m / 60), mi: m % 60 });
        const h = turn(HANDS.h), mi = turn(HANDS.m);
        if (Math.abs(h - m % 720 / 2) > 1e-6 || mi !== m % 60 * 6 || hits(h, H) || hits(mi, M)) bad.push([m, h, mi, hits(h, H), hits(mi, M)]);
      }
      return { nums, bad, H, M, digits: document.querySelector('.clock').offsetParent };
    });
    const ring = digits === 'latin' ? 71 : 70;
    const want = digits === 'latin' ? '1 2 3 4 5 6 7 8 9 10 11 12' : '١ ٢ ٣ ٤ ٥ ٦ ٧ ٨ ٩ ١٠ ١١ ١٢';
    check(`${digits}: twelve numerals in their places, the digits' clock not shown`, r.nums.map(n => n.t).join(' ') === want && !r.digits
      && r.nums.every((n, i) => near(n.x, 100 + ring * Math.sin((i + 1) * Math.PI / 6)) && near(n.y, 100 - ring * Math.cos((i + 1) * Math.PI / 6))), JSON.stringify(r.nums));
    check(`${digits}: 1440 minutes: both hands at their angle, and no numeral under either of them`, !r.bad.length && !errors.length, JSON.stringify([r.bad.length, r.bad.slice(0, 3), r.H, r.M, errors]));
    check(`${digits}: the hour hand is the short thick one`, r.H.len < r.M.len * .75 && r.H.half > r.M.half * 1.5, JSON.stringify([r.H, r.M]));
    await ctx.close();
  }
}
{   // ---- it reads over any photo: its ink on its disc, over pure white (WCAG)
  const { p, ctx } = await open('clockface=hands&panel=none');
  const c = await p.evaluate(() => { const g = (q, k) => getComputedStyle(document.querySelector('.aface ' + q))[k].match(/[\d.]+/g).map(Number); return { disc: g('.dk', 'fill'), ink: g('text', 'fill'), hand: g('.mh', 'stroke') }; });
  const lum = v => { const f = v.map(x => (x /= 255) <= .03928 ? x / 12.92 : ((x + .055) / 1.055) ** 2.4); return .2126 * f[0] + .7152 * f[1] + .0722 * f[2]; };
  const over = c.disc.slice(0, 3).map(v => v * c.disc[3] + 255 * (1 - c.disc[3])), ratio = v => (lum(v.slice(0, 3)) + .05) / (lum(over) + .05);
  check('numerals and hands: contrast of 4.5 and more over a white photo', ratio(c.ink) >= 4.5 && ratio(c.hand) >= 4.5, JSON.stringify([c, ratio(c.ink)]));
  await ctx.close();
}
{   // ---- the bead: the next prayer, where the hour hand will be
  const bead = p => p.evaluate(() => ({ on: HANDS.mk.style.display !== 'none', at: +(/rotate\(([-\d.]+)/.exec(HANDS.mk.getAttribute('transform') || '') || [])[1], next: PRAYERS.map(x => x.h * 60 + x.mi) }));
  for (const [at, i] of [['2026-12-27T10:09:00', 1], ['2026-12-27T15:30:00', 3], ['2026-12-27T21:00:00', 0], ['2026-12-28T03:00:00', 0]]) {
    const { p, ctx } = await open('clockface=hands&panel=none', { at });
    const b = await bead(p);
    check(`the bead at ${at.slice(11, 16)}: prayer ${i + 1} of the five`, b.on && near(b.at, b.next[i] % 720 / 2), JSON.stringify(b));
    await ctx.close();
  }
  {
    const { p, ctx } = await open('clockface=hands&panel=none&adhanbar=0');
    const h = await p.evaluate(() => { const say = hide => { window.UrtvNative = { adhan: () => JSON.stringify({ live: false, hide }) }; adhanLiveTick(); return HANDS.mk.style.display === 'none' ? '' : HANDS.at; };
      const at = k => { const x = PRAYERS.find(q => q.key === k); return (x.h * 60 + x.mi) % 720; }, out = [say(0) === at('Dhuhr'), say(4) === at('Asr'), say(61) === '', HANDS.at]; say(0);
      PRAYERS = [{ key: 'Asr', h: 15, mi: 0 }]; handsMark({ h: 15, mi: 0 }); out.push(HANDS.mk.style.display); return out; });
    check('a prayer that does not show has no bead, the next one that shows has it; none shown: none; nor at the only one\'s own minute (as the home)', JSON.stringify(h) === '[true,true,true,-1,"none"]', JSON.stringify(h));
    await ctx.close();
  }
  const { p, ctx } = await open('clockface=hands&panel=none');
  const far = await p.evaluate(() => { PRAYERS = [{ key: 'Fajr', h: 5, mi: 0 }]; handsMark({ h: 12, mi: 0 }); const a = HANDS.mk.style.display; handsMark({ h: 17, mi: 1 }); const b = HANDS.mk.style.display; PRAYERS = []; handsMark({ h: 4, mi: 0 }); return [a, b, HANDS.mk.style.display]; });
  check('no bead for a prayer a whole turn of the dial away, nor with no times', far[0] === 'none' && far[1] === '' && far[2] === 'none', JSON.stringify(far));
  await ctx.close();
  const o = await open('clockface=hands&panel=none&off=prayer');
  check('no bead with the prayer part off', !(await bead(o.p)).on);
  await o.ctx.close();
}
{   // ---- what it costs
  const { p, ctx } = await open('clockface=hands&panel=none');
  const n = await p.evaluate(async () => {
    let n = 0; const seen = new MutationObserver(l => { n += l.length; }); seen.observe(HANDS.box, { attributes: true, childList: true, subtree: true });
    const wait = () => new Promise(r => { const m = new MessageChannel(); m.port1.onmessage = r; m.port2.postMessage(0); });
    for (let i = 0; i < 30; i++) tickClock();
    tickPrayer(); await wait(); const same = n; n = 0;
    tickClock.last = ''; tickClock(); await wait();
    return { same, minute: n };
  });
  check('nothing is written between the minutes, two attributes at a minute', n.same === 0 && n.minute === 2, JSON.stringify(n));
  await ctx.close();
  for (const [hash, on] of [['', false], ['&seconds=1', true], ['&seconds=1&lowram=1', false]]) {
    const o = await open('clockface=hands&panel=none' + hash, { at: '2026-12-27T10:09:20' });
    const s = await o.p.evaluate(() => { const e = document.querySelector('.aface i'); return e && { t: e.style.transform, layer: getComputedStyle(e).willChange, digits: !!document.getElementById('ck-s') }; });
    check(`the second hand${hash || ', by itself'}: ${on ? 'a layer of its own at its second' : 'none'}`, on ? !!s && s.t === 'rotate(120deg)' && s.layer === 'transform' && !s.digits : !s, JSON.stringify(s));
    await o.ctx.close();
  }
}
{   // ---- every design and size: whole, and over nothing else
  const boxes = p => p.evaluate(() => {
    const seen = e => { const r = e.getBoundingClientRect(); return r.width && r.height && getComputedStyle(e).visibility !== 'hidden' ? [r.left, r.top, r.right, r.bottom].map(v => +v.toFixed(1)) : null; }, d = seen(HANDS.box), out = [];
    const all = '.top .dates,.top .mk,.top .wx,.week,.p-prayer,.p-mid,.p-match,.subline,.ystrip,.sd-line>div,.sd-big-d,.sd-fdate,.sd-ay,.sd-dl .left,.sd-dl .p,.sd-bar,.sd-wx';
    const cx = (d[0] + d[2]) / 2, cy = (d[1] + d[3]) / 2, r = (d[2] - d[0]) / 2;
    document.querySelectorAll(all).forEach(e => { const b = seen(e); if (b && Math.hypot(Math.max(b[0] - cx, 0, cx - b[2]), Math.max(b[1] - cy, 0, cy - b[3])) < r - 1) out.push([e.className || e.id, b]); });
    return { d, out, round: Math.abs(d[2] - d[0] - d[3] + d[1]) < 1, inside: d[0] >= 0 && d[1] >= 0 && d[2] <= innerWidth && d[3] <= innerHeight, big: (d[3] - d[1]) / innerHeight };
  });
  for (const [w, h] of [[960, 540], [1920, 1080], [1280, 720]]) for (const [name, hash, least] of [['large', 'panel=prayers&yearstrip=1', .55], ['medium', 'panel=prayers&clocksize=medium', .44], ['small, two cards', 'panel=verse&panel2=prayers&clocksize=small', .34],
    ['no card', 'panel=none', .55], ['clean', 'panel=none&design=clean&bar=prayers&wx=clock', .5], ['big', 'panel=none&design=big', .7], ['frame', 'panel=none&design=frame', .2], ['dayline', 'panel=none&design=dayline', .32],
    ['the simple page', 'panel=prayers&clean=2', .55]]) {
    const { p, ctx, errors } = await open('clockface=hands&slot=weather&teams=136013&' + hash, { w, h }), b = await boxes(p);
    check(`${name} at ${w}: whole, round, large, over nothing`, b.inside && b.round && b.big >= least && !b.out.length && !errors.length, JSON.stringify([b, errors]));
    if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `hands-${name.replace(/\W+/g, '-')}-${w}.png`) });
    if (name === 'clean' && w === 960) {   // out of the page's stage: it moves with the same small shift, so nothing is burnt in
      const m = await p.evaluate(() => { const a = HANDS.box.style.transform; pixelShift(); return [a, HANDS.box.style.transform, document.querySelector('.stage').style.transform, !!document.querySelector('html.sd-glass')]; });
      check('the designs that take the clock out of the stage move it with the same shift; no glass is made for digits that are not there', m[0] !== m[1] && m[1] === m[2] && !m[3], JSON.stringify(m));
    }
    await ctx.close();
  }
}
{   // ---- R-1171: the rows above and below are whole, however high they are: the dial takes what is left. k: the letters of both rows so many times larger
  for (const [w, h] of [[960, 540], [1920, 1080], [1280, 720], [3840, 2160]]) for (const size of ['large', 'medium', 'small']) for (const k of [1, 1.15, 1.3]) {
    if (w > 1920 && k !== 1.3) continue;
    const { p, ctx, errors } = await open('clockface=hands&panel=verse&slot=matches&teams=136013&wxmore=1&markets=tasi,spx,btc,gold&clocksize=' + size, { w, h });
    const r = await p.evaluate(async k => {
      const put = (id, t) => { const e = document.getElementById(id); e.hidden = false; e.textContent = t; };
      put('wx-temp', '١٥°'); put('wx-desc', 'غائم'); put('wx-range', '٢٣° / ١١°'); put('wx-src', 'Open-Meteo، الآن'); put('wx-more', 'الرطوبة ٤٠٪'); put('occ-days', '٤٣'); put('occ-sub', 'الاثنين ٨ فبراير، متوقع');
      if (k > 1) document.querySelectorAll('.top *,.bottom *').forEach(e => { e.dataset.fs = parseFloat(getComputedStyle(e).fontSize); });
      document.querySelectorAll('[data-fs]').forEach(e => { e.style.fontSize = e.dataset.fs * k + 'px'; });
      const rows = () => HANDS.box.getBoundingClientRect().bottom <= document.querySelector('.bottom').getBoundingClientRect().top + .5;
      for (let i = 0, ok = 0; i < 100 && ok < 3; i++) { await new Promise(r => setTimeout(r, 50)); ok = rows() ? ok + 1 : 0; }   // until the dial has settled, 5 s at most (F191: a fixed wait was short on a busy machine)
      const b = q => document.querySelector(q).getBoundingClientRect(), d = HANDS.box.getBoundingClientRect(), low = Math.max(...[...document.querySelectorAll('.bottom .panel *')].filter(e => e.offsetHeight).map(e => e.getBoundingClientRect().bottom));
      return { h: innerHeight, low, bar: b('.bottom').top, top: d.top - b('.top').bottom, dial: [d.top, d.bottom, d.width / innerHeight], card: b('.mid > .week').bottom };
    }, k);
    check(`R-1171 ${size} at ${w}, letters ${k}: the bottom row is whole on the screen, the dial between the two rows`, r.low <= r.h * .97 && r.dial[1] <= r.bar + .5 && r.card <= r.bar + .5 && (size === 'small' || r.top >= -.5) && r.dial[2] >= { large: .42, medium: .4, small: .34 }[size] && !errors.length, JSON.stringify([r, errors]));
    if (process.env.SHOTS && k !== 1.15) await p.screenshot({ path: path.join(process.env.SHOTS, `rows-${size}-${w}-${k}.png`) });
    await ctx.close();
  }
}
{   // ---- R-1174: without ResizeObserver (Android 8) the dial still follows a row that grew in the middle of a minute
  const { p, ctx } = await open('clockface=hands&panel=verse&slot=matches&teams=136013&clocksize=large', { old: true });
  await p.evaluate(() => { document.querySelector('.bottom').style.paddingTop = '80px'; });
  const over = () => HANDS.box.getBoundingClientRect().bottom <= document.querySelector('.bottom').getBoundingClientRect().top + .5;
  const was = await p.evaluate(over), then = await p.waitForFunction(over, null, { timeout: 9000 }).then(() => true, () => false);
  check('R-1174 without ResizeObserver the dial leaves the grown row within seconds', !was && then, JSON.stringify([was, then]));
  await ctx.close();
}
{   // ---- not chosen
  for (const hash of ['panel=none', 'panel=none&clockface=digits', 'panel=none&clockface=x', 'widget=1&home_panel=nextprayer&couch=1&clockface=hands']) {
    const { p, ctx, errors } = await open(hash);
    check(`#${hash}: no dial`, await p.evaluate(() => !document.querySelector('.aface') && !document.documentElement.classList.contains('ck-hands') && HANDS === null) && !errors.length, errors.join());
    await ctx.close();
  }
}
await browser.close();
console.log(failed ? failed + ' failed' : 'all passed');
process.exit(failed ? 1 : 0);
