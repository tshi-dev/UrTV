// R-1731, R-1732: what a browser really does with the Quran on the phone's page and with the marked «الله» in the hadith and the adhkar of the TV's page.
//   python3 src/build.py && node tests/quran_letters.test.mjs        SHOTS=<folder> a picture of each
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const shot = async (p, n) => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, n + '.png') }); };
const font = r => { const f = path.join(ROOT, 'assets/fonts', r.request().url().split('/').pop()); return /\.woff2$/.test(f) && existsSync(f) ? r.fulfill({ path: f, headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort(); };
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server'] });

{   // the phone, against the real room
  const out = mkdtempSync(path.join(tmpdir(), 'quranphone-'));
  execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/PhoneRoomTest.java')], { stdio: 'inherit' });
  const jv = spawn('java', ['-cp', out, 'sa.urtv.screensaver.PhoneRoomTest', 'serve', path.join(ROOT, 'assets/quiz/game.html'), path.join(ROOT, 'assets/art/people.json')]);
  const port = await new Promise(r => jv.stdout.once('data', d => r(String(d).split('\n')[0].split(' ')[1])));
  const verse = ref => { const w = JSON.parse(readFileSync(path.join(ROOT, 'assets/shared/verses.json'), 'utf8')).find(v => v.ref === ref).uthmani.trim().split(' '), cut = Math.max(3, Math.min(8, Math.round(w.length * .45))); return [w.slice(0, cut).join(' '), w.slice(cut).join(' ')]; };
  const four = ['13:28', '39:18', '40:55', '25:74'].map(verse);
  const sizes = [[390, 780], [320, 568], [820, 1100], [780, 360]], phones = [];
  // each phone chooses a character of its own: left to chance two of the four meet in about one run of ten, and the second one is asked to choose again
  for (const [w, h] of sizes) {
    const ctx = await browser.newContext({ viewport: { width: w, height: h } }), p = await ctx.newPage(), errs = []; p.on('pageerror', e => errs.push(e.message));
    await ctx.route(/\/f\//, font); await p.goto(`http://127.0.0.1:${port}/4321?l=ar`); await p.waitForTimeout(500); await shot(p, 'join-' + w); await p.fill('#nm', 'Q' + w); await p.click(`.pc[data-v="${['saad', 'reem', 'fahd', 'lama'][phones.length]}"]`); await p.click('#go'); await p.waitForSelector('[data-s="lobby"]', { timeout: 30000 }); phones.push([ctx, p, errs, w]);
  }
  jv.stdin.write('start\n');
  for (const [seat, [ctx, p, errs, w]] of phones.entries()) {
    jv.stdin.write(`picks ${seat} ~${four[0][0]}~${four.map(v => v[1]).join(',')}~0,1,2,3~{}\n`);
    await p.waitForSelector('.vb', { timeout: 8000 }); await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(400);
    const r = await p.evaluate(() => { const all = [document.querySelector('.actw'), ...document.querySelectorAll('.vb')]; return { n: all.length, face: all.every(e => /^"?UthmanicHafs/.test(getComputedStyle(e).fontFamily) && getComputedStyle(e).fontWeight === '400'),
      loaded: [...document.fonts].some(f => /UthmanicHafs/.test(f.family) && f.status === 'loaded'), text: all.map(e => e.textContent), wide: document.documentElement.scrollWidth - innerWidth, line: Math.min(...all.map(e => parseFloat(getComputedStyle(e).lineHeight) / parseFloat(getComputedStyle(e).fontSize))) }; });
    check(`the phone ${w} wide: the verse and its four ends stand in the mushaf's letters, as they are stored, with room for the marks, nothing wider than the screen`, r.n === 5 && r.face && r.loaded && r.text.join('|') === [four[0][0], ...four.map(v => v[1])].join('|') && r.wide <= 0 && r.line >= 1.8 && !errs.length, JSON.stringify({ ...r, text: 0 }) + errs.join());
    await shot(p, 'phone-' + w);
    jv.stdin.write(`say ${seat} شوف الجواب~~~~{"w":"reem","f":"n"}~${four[0][1]}\n`); await p.waitForSelector('[data-s="card-say"]', { timeout: 8000 });
    const note = await p.evaluate(v => { const e = [...document.querySelectorAll('.sml')].find(x => x.textContent === v); return e && e.className + ' ' + getComputedStyle(e).fontFamily; }, four[0][1]);
    check(`the phone ${w} wide: the answer after the question is in the mushaf's letters too`, /hafs.*UthmanicHafs/.test(note), note); await shot(p, 'say-' + w);
    jv.stdin.write(`picks ${seat} ~سؤال~الله,لا,نعم,ربما~0,1,2,3~{}\n`); await p.waitForFunction(() => (document.querySelector('.actw') || {}).textContent === 'سؤال', null, { timeout: 8000 });
    check(`the phone ${w} wide: any other question stays in our letters`, !await p.$('.hafs')); await ctx.close();
  }
  jv.kill();
}
{   // the TV's page: every hadith and every one of the adhkar
  const ctx = await browser.newContext({ viewport: { width: 1920, height: 1080 } }), p = await ctx.newPage(), errs = []; p.on('pageerror', e => errs.push(e.message)); await ctx.route(/^https?:/, font);
  await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + '#gap=0&panel=hadith'); await p.waitForFunction(() => typeof CARDS !== 'undefined' && CARDS.length && document.querySelector('.quote'), null, { timeout: 9000 });
  const said = n => { const v = []; (function walk(o, k) { if (typeof o === 'string') { if (k !== 'uthmani') v.push(o); } else if (o && typeof o === 'object') for (const i in o) walk(o[i], Array.isArray(o) ? k : i); })(JSON.parse(readFileSync(path.join(ROOT, 'assets/shared', n), 'utf8')), ''); return v; };
  const r = await p.evaluate(([texts, adhkar]) => {
    const bare = s => s.replace(/[^\u0621-\u063a\u0641-\u064a]/g, ''), marked = { test: s => s.split(/[^\u0621-\u0671]+/).some(w => /لله$/.test(bare(w)) && /\u0651/.test(w)) }, out = { n: 0, left: 0, same: 0, odd: [] };
    for (const t of [...texts, ...adhkar]) { const d = document.createElement('div'); d.innerHTML = lz(esc(t)); if (d.textContent !== t) out.same++; d.querySelectorAll('.lz').forEach(e => { out.n++; if (!marked.test(e.textContent) || /\s/.test(e.textContent)) out.odd.push(e.textContent); e.remove(); }); if (marked.test(d.textContent)) out.left++; }
    return { ...out, texts: texts.length, adhkar: adhkar.length };
  }, [said('hadith.json'), said('adhkar.json')]);
  check(`every marked «الله» of the hadith and the adhkar is written without the ligature, no other word is, and no letter changes (${r.n} in ${r.texts} and ${r.adhkar})`, r.n > 500 && r.adhkar > 5 && !r.left && !r.same && !r.odd.length, JSON.stringify(r));
  const h = await p.evaluate(async () => { await document.fonts.ready; const e = document.createElement('div'); e.style.cssText = 'position:fixed;font:400 100px/2 Thmanyah;white-space:nowrap'; document.body.appendChild(e); await document.fonts.load('400 100px Thmanyah', 'الله');
    const wide = s => { e.innerHTML = '<span>' + s + '</span>'; return e.firstChild.getBoundingClientRect().width; }; const t = 'الل\u0651\u064eه\u064f'; e.className = ''; const v = [wide(t), wide(lz(t).replace(/^<span class="lz">|<\/span>$/g, '')), wide(lz(t))]; const got = getComputedStyle(e.querySelector('.lz')).fontFeatureSettings; e.remove(); return { v, got }; });
  check('the marked word really loses the ligature', /rlig" 0/.test(h.got), JSON.stringify(h));
  check('the TV\'s page has no script error', !errs.length, errs.join('; '));
  for (const [n, hash] of [['tv-hadith', '#gap=0&panel=hadith'], ['tv-hadith-home', '#widget=1&home_panel=hadith,adhkar'], ['tv-design', '#gap=0&design=clean&versekind=hadith']]) if (process.env.SHOTS) { await p.goto('about:blank'); await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + hash); await p.waitForTimeout(2500); await shot(p, n); }
  await ctx.close();
}
await browser.close(); process.exit(failed ? 1 : 0);
