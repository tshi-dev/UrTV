// R-757: the opening of the screensaver, the page's side, in a real browser and offline. In an app that covers the start (UrtvNative.pageReady) the page says once that it is
// finished, and only when it is: the clock, the letters and the photo are there; no dash and no «جاري التحميل…» is ever on the screen in its first seconds; its panels come in after
// it. What it says about its clock puts the next start's letters (OpenClock.java, run here) where the page itself has them, at every hour, size and design. In a browser, and in
// an older app, the page starts as it always did.
//   node tests/saver_opening.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const browser = await chromium.launch({ args: ['--allow-file-access-from-files'], ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) });
const BASE = 'city=x&lat=24.6877&lon=46.7219&tz=Asia/Riyadh&formstyle=letters';
const open = async (frag = '', { at = null, bridge = true, photos = true, weather = 0, dies = false, file = 'tv.html', w = 1920, h = 1080, of = null, hosted = null } = {}) => {
  const ctx = await browser.newContext({ viewport: { width: w, height: h } });
  await ctx.route(/^https?:/, async r => {
    if (weather && r.request().url().includes('api.open-meteo')) {
      await new Promise(f => setTimeout(f, weather));
      const d = new Date().toISOString().slice(0, 10);
      return r.fulfill({ status: 200, headers: { 'Access-Control-Allow-Origin': '*' }, contentType: 'application/json', body: JSON.stringify({ current: { temperature_2m: 21, weather_code: 1, is_day: 1, relative_humidity_2m: 30, wind_speed_10m: 9 }, daily: { time: [d], temperature_2m_max: [25], temperature_2m_min: [12] } }) });
    }
    const rel = r.request().url().split('/master/')[1] || '';
    if (hosted && /^photos\/h\d\.jpg$/.test(rel)) return r.fulfill({ path: path.join(ROOT, 'assets/backgrounds/LAj90eAXOZA.jpg'), headers: { 'Access-Control-Allow-Origin': '*' } });
    return /^assets\/(fonts|night|backgrounds)\//.test(rel) && (photos || rel.startsWith('assets/fonts/')) ? r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort();
  });
  await ctx.addInitScript(b => {
    if (b) window.UrtvNative = { adhan: () => '', nowPlaying: () => '', reminderShown() {}, zoneOffset() {}, clockOff: () => '', photoError() {},
      ...(b === 'old' ? {} : { pageReady(...a) { (window.SAID = window.SAID || []).push(a); window.THEN = { photo: getComputedStyle(document.querySelector('.photo')).backgroundImage, clock: document.querySelector('.clock').textContent, font: document.fonts.check('700 50px ThmanyahDisplay'), body: getComputedStyle(document.body).opacity, at: performance.now() }; } }) };
    window.SEEN = [];   // every dash and every «loading» that could be seen
    const shown = e => { for (let x = e; x; x = x.parentElement) { const s = getComputedStyle(x); if (s.display === 'none' || s.visibility === 'hidden' || +s.opacity < .02) return false; } return true; };
    setInterval(() => { if (!document.body || !window.SAID && window.UrtvNative) return;
      for (const e of document.querySelectorAll('.none-week,li.empty,.hijri,.greg,.clock .d,.big,.sub')) if (/جاري التحميل|^\s*(—|--)\s*$/.test(e.textContent) && shown(e)) window.SEEN.push(Math.round(performance.now() - (window.THEN ? window.THEN.at : 0)) + ' ' + e.textContent.trim()); }, 60);
  }, bridge);
  if (dies) await ctx.addInitScript(() => { const real = document.fonts; Object.defineProperty(document, 'fonts', { get() { if (/\bboot\b/.test(new Error().stack) && !window.DIED) { window.DIED = 1; throw new Error('died'); } return real; } }); });
  const p = await ctx.newPage();
  if (!dies) p.on('pageerror', e => check('no script error ' + frag, false, e.message));
  if (at) await p.clock.setFixedTime(at);
  if (of !== null) await p.addInitScript(([of, hosted]) => {   // R-792: the app says whose soft copy its opening is; the page's 25 s are 5 here (after the clock: it brings timers of its own)
    window.UrtvNative.openingPhoto = () => of;
    window.UrtvNative.openingNext = (...a) => { (window.NEXT = window.NEXT || []).push(a); };
    window.ON = [];
    setInterval(() => { const e = document.querySelector('.photo'), u = e && e.style.backgroundImage; if (u && window.ON[window.ON.length - 1] !== u) window.ON.push(u); }, 20);
    const later = window.setTimeout; window.setTimeout = (f, ms, ...a) => later(f, ms === 25000 ? 5000 : ms, ...a);
    if (hosted) localStorage.setItem('photoIndex', JSON.stringify(hosted.map(f => ({ f, d: .9 }))));
  }, [of, hosted]);
  await p.goto('file://' + path.join(ROOT, 'dist', file) + '#' + BASE + frag);
  return p;
};
const said = p => p.waitForFunction(() => window.SAID, null, { timeout: 15000 }).then(() => p.evaluate(() => window.SAID));
const cls = (p, c) => p.evaluate(x => document.documentElement.classList.contains(x), c);

{ // the usual page
  const p = await open(), s = await said(p), then = await p.evaluate(() => window.THEN);
  check('ready is said when the clock, the letters and the photo are there', /[٠-٩]/.test(then.clock) && !then.clock.includes('-') && then.font && /backgrounds\//.test(then.photo) && then.body === '1', JSON.stringify(then));
  // a bright-enough photo is kept as it is (0.99 of its light under a design that keeps a third of that: «0.00»), so the number is compared with the photo's own, not with more than 0
  const shade = await p.evaluate(() => { const r = getComputedStyle(document.documentElement), ph = document.querySelector('.photo'); return ((+ph.style.getPropertyValue('--pdim') || 0) * (parseFloat(r.getPropertyValue('--pk')) || 1)).toFixed(2); });
  check('it says which photo, how dark, and that no shade lies over it (4.5: the photo keeps its light)', /backgrounds\/[\w-]+\.jpg$/.test(s[0][1]) && /^0\.\d\d$/.test(s[0][2]) && s[0][2] === shade && +s[0][2] < .9 && s[0][3] === false, JSON.stringify([s[0], shade]));
  await p.waitForTimeout(1200);
  const mid = await p.evaluate(() => ['.dates', '.bottom'].map(q => +getComputedStyle(document.querySelector(q)).opacity));
  check('the day and the lines below come in one after the other', mid[0] > mid[1], mid.join());
  await p.waitForTimeout(2400);
  check('then they stand, and nothing of the opening is left on them', !(await cls(p, 'opens')) && (await p.evaluate(() => ['.dates', '.mid > .week', '.bottom'].every(q => getComputedStyle(document.querySelector(q)).opacity === '1'))));
  check('nor the markets\' names with no number beside them', await p.evaluate(() => getComputedStyle(document.querySelector('.mk')).opacity === '0'));
  check('a panel with nothing to say yet is not on the screen: no dash, no «loading»', (await p.evaluate(() => window.SEEN)).length === 0, (await p.evaluate(() => window.SEEN)).slice(0, 3).join(' | '));
  await p.waitForTimeout(6500);
  check('after 8 s a panel still without its data says so', await p.evaluate(() => { const e = document.querySelector('.p-match'); return getComputedStyle(e).opacity === '1' && e.textContent.trim().length > 8; }) && !(await cls(p, 'fresh')));
  check('it is said once', (await p.evaluate(() => window.SAID.length)) === 1);
  const layers = await p.evaluate(() => { showBackground(BGS[(BGS.findIndex(b => document.querySelector('.photo').style.backgroundImage.includes(b.u)) + 1) % BGS.length].u, BGS[0]); return document.querySelectorAll('.photo-was').length; });
  await p.waitForTimeout(1600);
  check('a photo gives way to the next softly, and its copy goes', layers === 1 && (await p.evaluate(() => document.querySelectorAll('.photo-was').length)) === 0, layers);
  await p.context().close();
}
for (const frag of ['', '&wxmore=1', '&clocksize=small']) { // the weather comes 2 s after the page
  const p = await open(frag, { weather: 2000 }); await said(p);
  const at = () => p.evaluate(() => ['.clock', '.mid > .week', '.mk'].map(q => Math.round(document.querySelector(q).getBoundingClientRect().top)).join());
  const a = await at(); await p.waitForFunction(() => sdText('wx-temp')); await p.waitForTimeout(300);
  if (!frag) check('R-758: the weather\'s picture is drawn in lines (it was a black dot: filled, no line colour)', await p.evaluate(() => { const s = getComputedStyle(document.querySelector('#wx-ico svg')); return s.fill === 'none' && /^rgb/.test(s.stroke) && document.querySelector('#wx-ico').getBoundingClientRect().height < 40; }));
  check(`${frag || 'the usual page'}: nothing moves when the weather comes`, a === await at(), a + ' ' + await at());
  await p.context().close();
}
{ // a weak TV
  const p = await open('&lowram=1'); await said(p);
  await p.waitForTimeout(250);
  check('a weak TV: all of it at once, no animation', await p.evaluate(() => ['.dates', '.mid > .week', '.bottom'].every(q => getComputedStyle(document.querySelector(q)).opacity === '1') && document.getAnimations().length === 0), await p.evaluate(() => document.getAnimations().length));
  await p.evaluate(() => showBackground(BGS.find(b => !document.querySelector('.photo').style.backgroundImage.includes(b.u)).u, BGS[1]));
  check('a weak TV: never two photos at once', (await p.evaluate(() => document.querySelectorAll('.photo-was').length)) === 0);
  await p.context().close();
}
{ // no photo comes at all
  const p = await open('', { photos: false }), s = await said(p);
  check('no photo at all: the page still says it is ready, within 10 s', s[0][0].startsWith('c,') && (await p.evaluate(() => window.THEN.at)) < 11000, JSON.stringify(s[0]));
  await p.context().close();
}
{ // R-792: the opening is a soft copy of the last photo; the page begins with that photo and turns to the one whose turn it is later
  const turn = async o => { const p = await open('', o), s = await said(p), first = await p.evaluate(() => window.ON.slice()); await p.waitForTimeout(5500); const all = await p.evaluate(() => window.ON.slice()); await p.waitForTimeout(8500); const next = await p.evaluate(() => window.NEXT || []); await p.context().close(); return { s, first, all, next }; };
  const names = a => a.map(u => (/([\w-]+)\.jpg/.exec(u) || [])[1]).join(' '), at = new Date('2026-12-24T10:10:00+03:00'), PH = 'https://raw.githubusercontent.com/tshi-dev/UrTV/master/photos/', set = ['h1.jpg', 'h2.jpg', 'h3.jpg', 'h4.jpg', 'h5.jpg'];
  const own = await turn({ at, of: '', hosted: set }), due = names(own.first), other = set.map(f => f.slice(0, 2)).find(f => f !== due);
  check('no photo said by the app: the one whose turn it is, and no other after it', /^h\d$/.test(due) && names(own.all) === due && !own.next.length, [names(own.all), own.next.length].join());
  const a = await turn({ at, of: PH + other + '.jpg', hosted: set });
  check('the page begins with the opening\'s own photo, and only later turns to the one whose turn it is', names(a.first) === other && names(a.all) === other + ' ' + due, names(a.all));
  check('then the app is told, for the next start: the photo, how dark, its shade', a.next.length === 1 && a.next[0][0] === PH + due + '.jpg' && a.next[0][1] === a.s[0][2] && a.next[0][2] === false, JSON.stringify(a.next));
  const b = await turn({ at, of: PH + due + '.jpg', hosted: set });
  check('the same photo\'s turn still: nothing changes, nothing is made again', names(b.all) === due && !b.next.length, names(b.all));
  const c = await turn({ at, of: '/9hWJs7iblh8.jpg', hosted: set });
  check('the very first start: the app\'s own picture turns sharp, with no download before it', names(c.first) === '9hWJs7iblh8' && names(c.all) === '9hWJs7iblh8 ' + due, names(c.all));
  const d = await turn({ at, of: 'https://own.urtv.invalid/3.jpg', hosted: set });
  check('a photo that is not among the shown ones any more is not brought back', names(d.all) === due, names(d.all));
}
for (const [what, bridge] of [['in a browser', false], ['in an app before this one', 'old']]) {
  const p = await open('', { bridge });
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'));
  check(`${what}: the page starts as it did`, !(await cls(p, 'opens')) && !(await cls(p, 'fresh')) && (await p.evaluate(() => !window.SAID)));
  await p.context().close();
}
{ // the home's cards never open so
  const p = await open('&widget=1'); await p.waitForTimeout(2500);
  check("the home's cards do not say it", !(await cls(p, 'opens')) && (await p.evaluate(() => !window.SAID)));
  await p.context().close();
}

// ---- the clock's place: what the page says at one time of day, and where the app then draws another
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'open-'));
const javac = spawnSync('javac', ['-encoding', 'UTF-8', '-d', tmp, path.join(APP, 'OpenClock.java'), path.join(ROOT, 'tests/OpenClockRun.java')], { encoding: 'utf8' });
{ // R-760: a page whose script dies before its clock's first tick never says it is finished, and the app does not take it for a page that lives
  const late = fs.readFileSync(path.join(APP, 'ScreenView.java'), 'utf8').match(/LATE = (.*);\n/)[1], alive = fs.readFileSync(path.join(APP, 'SaverNet.java'), 'utf8').match(/ALIVE = ([\s\S]*?);\n/)[1];
  const js = s => Function('SaverNet', 'return ' + s)({ ALIVE: Function('return ' + alive)() }), LATE = js(late);
  const p = await open('', { dies: true });
  await p.waitForTimeout(13000);
  check('a script that died: never «finished», not alive', (await p.evaluate(() => !window.SAID)) && (await p.evaluate(LATE)) === 0, JSON.stringify(await p.evaluate(() => [window.SAID, window.tickClock.n])));
  await p.context().close();
  const q = await open();
  await said(q);
  const at = (n, opens, was) => q.evaluate(([n, opens, was, js]) => { const c = document.documentElement.classList; c.toggle('opens', opens); c.toggle('in', was); tickClock.n = n; tickClock.at = performance.now(); return eval(js); }, [n, opens, was, LATE]);
  const seen = [await at(1, true, false), await at(5, true, false), await at(15, true, false), await at(16, true, false), await at(5, true, true), await at(5, false, false)];
  check('a page on its way is not «late» though its clock ticks (15 ticks long), and is once it has said it, or in a page without the opening', seen.join() === '0,0,0,1,1,1', seen.join());
  await q.context().close();
  const r = await open('&design=clean'); await said(r);
  const cut = await r.evaluate(() => { const e = document.createElement('div'); e.className = 'sd-fg'; document.body.appendChild(e); document.documentElement.classList.add('sd-still');
    showBackground(BGS[(BGS.findIndex(b => document.querySelector('.photo').style.backgroundImage.includes(b.u)) + 1) % BGS.length].u, BGS[0]); return !document.querySelector('.sd-fg') && !document.documentElement.classList.contains('sd-still'); });
  check('«نظيفة»: the old photo\'s cut-out goes with it', cut);
  const glass = await r.evaluate(async () => { const g = () => document.documentElement.style.getPropertyValue('--sd-glass'); const of = () => SD_GLASS_OF; designTick(); const now = of(); await new Promise(f => setTimeout(f, 6500)); return [now, of(), g().slice(0, 9)]; });
  check('its photo is read after the change, not in the middle of it, also when the 15 s look comes then', glass[0] === '' && /\.jpg$/.test(glass[1]), glass.join(' | '));
  await r.context().close();
}
if (javac.error) console.log('SKIP the clock\'s place: no javac here');
else {
  check('OpenClock compiles alone', javac.status === 0, javac.stderr);
  const day = t => new Date(`2026-12-24T${t}:20+03:00`);
  const run = lines => spawnSync('java', ['-cp', tmp, 'sa.urtv.screensaver.OpenClockRun'], { input: lines.join('\n') + '\n', encoding: 'utf8' }).stdout.trim().split('\n');
  // where a wide time pushes the page's own column (four Latin digits; a 720p screen) the clock stands a little off at first and glides there (SaverOpening.leave): most px
  for (const [frag, o] of [['', {}], ['&digits=latin', { most: 30 }], ['&clocksize=medium', {}], ['&clocksize=small&seconds=1', {}], ['&clock=24', {}], ['&design=clean', {}], ['&design=big', { most: 4 }], ['&design=frame', {}], ['&design=dayline&seconds=1', {}],
    ['', { w: 1280, h: 720, most: 5 }], ['', { file: 'tv-en.html', most: 60 }]]) {
    const p = await open(frag, { at: day('09:41'), ...o }), W = o.w || 1920, H = o.h || 1080;
    const from = (await said(p))[0][0];
    const wide = await p.evaluate(said => {   // each letter's width in the clock's own letters, as the TV's measureText
      const g = document.createElement('canvas').getContext('2d'), s = getComputedStyle(document.querySelector('.clock'));
      g.font = `${s.fontWeight} 200px ${s.fontFamily}`;
      const probe = document.createElement('span');
      probe.style.cssText = 'position:fixed;font-size:200px;font-variant-numeric:tabular-nums;letter-spacing:0;white-space:nowrap;font-family:' + s.fontFamily + ';font-weight:' + s.fontWeight;
      document.body.appendChild(probe);
      return [...new Set([...'٠١٢٣٤٥٦٧٨٩0123456789:صم', 'AM', 'PM', ...said.split(';').slice(4).map(x => x.slice(0, x.lastIndexOf(',')))])].map(c => { probe.textContent = c; return c + '=' + probe.getBoundingClientRect().width / 200; }).join(' ');
    }, from);
    let worst = 0, where = '';
    for (const t of ['00:07', '04:44', '10:22', '11:11', '12:38', '20:59']) {
      await p.clock.setFixedTime(day(t));
      const now = await p.evaluate(() => { tickClock(); return clockPlace(); });
      const L = now.split(';').slice(4).map(x => [x.slice(0, x.lastIndexOf(',')), +x.slice(x.lastIndexOf(',') + 1)]), D = L.filter(x => /^[0-9٠-٩:]$/.test(x[0])).map(x => x[0]).join('').split(':'), word = (L.find(x => !/^[0-9٠-٩:]$/.test(x[0])) || [''])[0];
      const got = run([['letters', from, D[0], D[1], word, W, H, wide].join('\t')])[0].split(';').map(x => x.split(','));
      if (got.length !== L.length) { worst = 999; where = t + ' ' + got.length; break; }
      got.forEach((g, i) => { const d = Math.abs(+g[1] - L[i][1] * W); if (d > worst) { worst = d; where = `${t} «${g[0]}» ${g[1]} for ${(L[i][1] * W).toFixed(1)}`; } });
    }
    check(`${frag || 'the usual clock'}${o.file ? ' ' + o.file : ''} ${W}: every letter within ${o.most || 3} px of the page's, six times of day`, worst <= (o.most || 3), `${worst.toFixed(1)} px, ${where}`);
    if (!frag && W === 1920) {   // a TV that has not shown the page yet
      const usual = (o.file ? /USUAL_EN = "([^"]*)"/ : /USUAL = "([^"]*)"/).exec(fs.readFileSync(path.join(APP, 'OpenClock.java'), 'utf8'))[1].replace(/\\u([0-9a-f]{4})/gi, (_, x) => String.fromCharCode(parseInt(x, 16)));
      const a = usual.split(';'), b = from.split(';'), far = [0, 1, 2, 3].flatMap(i => a[i].split(',').map((v, k) => isNaN(v) || isNaN(b[i].split(',')[k]) ? (v === b[i].split(',')[k] ? 0 : 1) : Math.abs(v - b[i].split(',')[k])));
      check(`${o.file || 'tv.html'}: the usual clock, for a first start, is this page's own`, Math.max(...far) < .012, `${usual} | ${from}`);
    }
    await p.context().close();
  }
  { const p = await open('&clockface=hands'); const s = (await said(p))[0][0], d = await p.evaluate(() => { const r = HANDS.box.getBoundingClientRect(); return [(r.left + r.right) / 2 / innerWidth, (r.top + r.bottom) / 2 / innerHeight, r.width / 2 / innerHeight]; });
    check('the dial says its centre and radius: the ones it has on the page (R-1171: at most .305, less where the rows are high)', /^h(,0\.\d+){3}$/.test(s) && s.split(',').slice(1).every((v, i) => Math.abs(v - d[i]) < .002) && d[2] <= .3051 && d[2] > .27, s + ' ' + d); await p.context().close(); }
}
await browser.close();
fs.rmSync(tmp, { recursive: true, force: true });
process.exit(failed ? 1 : 0);
