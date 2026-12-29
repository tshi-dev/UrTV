// «طريقة اللعب» of EVERY game on the phones (R-1265, R-1267): howto.js with each game's own words and pictures (tests/HowToServe.java, `files`) in a real browser, Arabic and English, each beat one after the
// other. The TV and the phone keep their size and place, no text leaves its box or its screen, and a sentence mark (! ? . :) never stands at the side where the sentence starts.
//
//   NODE_PATH=$(npm root -g) CHROMIUM=/opt/pw-browsers/chromium node tests/howto_pages.test.mjs        FONTS=<urtv-fonts/web> with the real letters, SHOTS=<folder> a picture of every beat
import { chromium } from 'playwright';
import { execFileSync } from 'node:child_process';
import { mkdtempSync, rmSync, readdirSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver'), { SHOTS, FONTS, ONLY } = process.env;
let failed = 0; const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const out = mkdtempSync(path.join(tmpdir(), 'howtopages-')), files = mkdtempSync(path.join(tmpdir(), 'howtofiles-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText', 'PhoneHowTo', 'HowToScript', 'HowToShow', 'GameHowTo', 'GameRegistry', 'MiniJson'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/HowToServe.java')]);
execFileSync('java', ['-cp', out, 'sa.urtv.screensaver.HowToServe', ROOT, 'files', files]);
const page = readFileSync(path.join(ROOT, 'assets/quiz/game.html'), 'utf8'), css = (page.match(/<style[^>]*>([\s\S]*?)<\/style>/) || ['', ''])[1];
const font = FONTS ? readdirSync(FONTS).filter(f => f.endsWith('.woff2')) : [];
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server'] });
/* where the last mark of every text stands: against the first letter of the sentence, by the letters' own boxes */
const look = () => {
  const ar = document.documentElement.lang !== 'en', bad = [], w = innerWidth, box = e => { const r = e.getBoundingClientRect(); return [r.left, r.top, r.width, r.height].map(Math.round); };
  for (const e of document.querySelectorAll('#uh .hwd b,#uh .say,#uh h2,#uh .nm2,#uh .rl p,#uh .rl h3,#uh button')) {
    const it = document.createTreeWalker(e, NodeFilter.SHOW_TEXT); let n, t = null; while ((n = it.nextNode())) if (n.data.trim()) t = n; if (!t) continue;
    const s = t.data.trimEnd(), letters = /\p{L}/u, at = i => { const r = document.createRange(); r.setStart(t, i); r.setEnd(t, i + 1); return r.getBoundingClientRect(); };
    if (letters.test(s) && /[!?؟.:،…]$/.test(s)) { const m = at(s.length - 1); let i = s.length - 2; while (i > 0 && !letters.test(s[i])) i--; const l = at(i), c = (m.left + m.right) / 2, k = (l.left + l.right) / 2; if (Math.abs(m.top - l.top) < 6 && (ar ? c > k : c < k)) bad.push('mark: ' + s); }
    const host = e.closest('.scr1'); if (!host) continue; const r = document.createRange(); r.selectNodeContents(e); const q = r.getBoundingClientRect(), h = host.getBoundingClientRect();
    if (q.width && (q.left < h.left - 2 || q.right > h.right + 2 || q.top < h.top - 4 || q.bottom > h.bottom + 4)) bad.push('out: ' + s);
  }
  const m = /MISSING.{0,40}/.exec(document.getElementById('uh').textContent); if (m) bad.push(m[0]); if (document.documentElement.scrollWidth > w) bad.push('wide'); const u = document.getElementById('uh'); if (document.querySelector('#uh .tv') && u.scrollHeight > u.clientHeight + 1) bad.push('scrolls ' + (u.scrollHeight - u.clientHeight));
  return { bad, place: JSON.stringify([...document.querySelectorAll('#uh .tv,#uh .ph,#uh .nm2,#uh .bar,#uh .go2')].map(box)), step: [...document.querySelectorAll('#uh .dots span')].findIndex(x => x.className === 'on'), line: document.querySelector('#uh .say') && document.querySelector('#uh .say').textContent };
};
try {
  const all = readdirSync(files).map(f => f.slice(0, -3)).filter(g => !ONLY || ONLY.split(',').includes(g)).sort(); let beats = 0;
  for (const l of ['ar', 'en']) {
    const ctx = await browser.newContext({ viewport: { width: 390, height: 780 }, deviceScaleFactor: SHOTS ? 2 : 1 }), pg = await ctx.newPage(), errs = []; pg.on('pageerror', e => errs.push(e.message));
    await pg.route('**/*', r => { const u = new URL(r.request().url()).pathname, f = font.find(x => u.endsWith(x)); return f ? r.fulfill({ path: path.join(FONTS, f), contentType: 'font/woff2' }) : u === '/' ? r.fulfill({ contentType: 'text/html', body: `<!doctype html><html lang="${l}" dir="${l === 'ar' ? 'rtl' : 'ltr'}"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><style>${css}</style><body></body></html>` }) : r.fulfill({ status: 404, body: '' }); });
    for (const g of all) {
      await pg.goto('http://127.0.0.1/'); await pg.evaluate(() => { window.setTimeout = f => { window.turnOn = f; return 1; }; window.clearTimeout = () => {}; });
      await pg.addScriptTag({ content: readFileSync(path.join(files, g + '.js'), 'utf8') }); await pg.evaluate(() => urHow(1)); if (font.length) await pg.evaluate(() => document.fonts.ready);
      const places = new Set(), bad = new Set(), steps = new Set(), lines = new Set(); let i = 0, last = -1;
      for (; i < 40; i++) { const v = await pg.evaluate(look); if (last === 2 && v.step === 0) break; last = v.step; steps.add(v.step); lines.add(v.line); places.add(v.place); v.bad.forEach(b => bad.add(b)); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${g}-${l}-${v.step + 1}${String.fromCharCode(97 + i)}.png`, animations: 'disabled' }); await pg.evaluate(() => turnOn()); }
      beats += i; await pg.click('#uh .more'); (await pg.evaluate(look)).bad.forEach(b => bad.add(b));
      check(`${g}, ${l}: three steps (${i} pictures), one size and place, every text inside its screen, the marks at the end`, steps.size === 3 && lines.size === 3 && places.size === 1 && !bad.size && !errs.length, JSON.stringify([steps.size, lines.size, [...places].slice(0, 2), [...bad].slice(0, 6), errs]));
    }
    await ctx.close();
  }
  console.log(all.length + ' games and kinds, ' + beats + ' pictures'); check('every game of the phones is here', ONLY || all.length >= 70, all.length);
  // the test sees the fault it is for: a sentence whose direction is turned round
  const ctx = await browser.newContext(), pg = await ctx.newPage(); await pg.setContent('<html lang="ar" dir="rtl"><body><div id="uh"><div class="say" dir="ltr" style="width:300px">فزتوا!</div></div></body></html>');
  check('a mark on the wrong side is found', (await pg.evaluate(look)).bad.length === 1); await ctx.close();
} finally { await browser.close(); rmSync(out, { recursive: true, force: true }); rmSync(files, { recursive: true, force: true }); }
process.exit(failed ? 1 : 0);
