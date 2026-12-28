// R-1030: a card of the home is clear from the page's first byte. On a slow TV (Android 9, 1 GB) the web view showed the page's own dark ground as a box on the
// photo until the big script at the end had run. That time is held here: the page with its first script only.
//   python3 src/build.py && node tests/clear_first.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath, pathToFileURL } from 'node:url';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const DIST = process.env.URTV_DIST || path.join(path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'clear-first-'));
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
for (const file of ['tv.html', 'tv-en.html']) {
  let n = 0;
  const early = path.join(tmp, file);
  fs.writeFileSync(early, fs.readFileSync(path.join(DIST, file), 'utf8').replace(/<script>[\s\S]*?<\/script>/g, s => n++ ? '' : s));
  check(`${file}: more than one script (the rest is held back)`, n > 1, String(n));
  for (const [hash, clear, what] of [
    ['widget=1&panel=nextprayer&row=1', true, 'a card of the home'], ['city=الرياض&lat=24.7136&widget=1', true, 'the same, after other settings'], ['mpage=1&pageglass=1', true, 'a page on the home\'s photo'],
    ['city=الرياض&lat=24.7136', false, 'the screensaver itself'], ['widget=0', false, 'no card'], ['widget=10', false, 'another number'], ['nowidget=1', false, 'another word'], ['', false, 'nothing said']]) {
    const p = await browser.newPage(); const errors = []; p.on('pageerror', e => errors.push(e.message));
    await p.goto(pathToFileURL(early) + '#' + hash);
    const b = await p.evaluate(() => [document.documentElement, document.body].map(e => getComputedStyle(e).backgroundColor));
    check(`${file} ${what}: ${clear ? 'clear' : 'the dark ground'} before the page's script runs`, b.every(c => clear === (c === 'rgba(0, 0, 0, 0)')) && !errors.length, b.join(' ') + errors.join('; '));
    await p.close();
  }
}
await browser.close();
fs.rmSync(tmp, { recursive: true, force: true });
process.exit(failed ? 1 : 0);
