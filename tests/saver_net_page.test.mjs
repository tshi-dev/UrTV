// R-721: what the app asks the page every few seconds (SaverNet.ALIVE, read here from the app's own source), in a real browser and offline: a page whose clock ticks by
// itself says 1; one that never ran, whose script died before or after its first clock, or whose clock stopped, says 0; a page that does not count its ticks goes by its digits.
//   node tests/saver_net_page.test.mjs
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const java = fs.readFileSync(path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver/SaverNet.java'), 'utf8');
const ALIVE = [.../static final String ALIVE = ([\s\S]*?);\n\n/.exec(java)[1].matchAll(/"((?:[^"\\]|\\.)*)"/g)].map(m => JSON.parse('"' + m[1] + '"')).join('');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'net-'));
const tv = fs.readFileSync(path.join(ROOT, 'dist/tv.html'), 'utf8');
const made = (name, from, to) => { if (tv.split(from).length !== 2) { check(name + ': its place in the page', false, from); return null; } const f = path.join(tmp, name); fs.writeFileSync(f, tv.replace(from, () => to)); return f; };
const browser = await chromium.launch({ args: ['--allow-file-access-from-files'], ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}) });
const open = async (file, frag = '') => {
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 720 } });
  await ctx.route(/^https?:/, r => r.abort());
  const p = await ctx.newPage();
  await p.goto('file://' + file + '#city=x&lat=24.6877&lon=46.7219&tz=Asia/Riyadh' + frag);
  return p;
};
const lives = async p => { for (let i = 0; i < 40; i++) { if (await p.evaluate(ALIVE) === 1) return true; await p.waitForTimeout(250); } return false; };
const stays0 = async p => { for (let i = 0; i < 14; i++) { if (await p.evaluate(ALIVE) !== 0) return false; await p.waitForTimeout(500); } return true; };   // 7 s: any clock that ticks would have said so

for (const [file, frag] of [['tv.html', ''], ['tv-en.html', ''], ['tv.html', '&seconds=1'], ['tv.html', '&clockface=hands'], ['tv.html', '&clean=1']]) {
  const p = await open(path.join(ROOT, 'dist', file), frag);
  check(`${file}${frag}: the page lives`, await lives(p));
  if (!frag && file === 'tv.html') {
    await p.waitForTimeout(3000);
    check('it goes on living', await p.evaluate(ALIVE) === 1);
    await p.evaluate(() => { for (let i = 1; i < 9999; i++) { clearInterval(i); clearTimeout(i); } tickClock.at -= 11000; });
    check('its clock stopped: it does not live', await p.evaluate(ALIVE) === 0);
  }
  await p.context().close();
}
for (const [what, f] of [
  ['its script died before anything', made('a.html', 'function boot(){\n', 'function boot(){ throw new Error("x");\n')],
  ['its script died after its first clock (the time stands still)', made('b.html', '\ntickClock(); tickDates(); tickOccasion(); renderSlot();\n', '\ntickClock(); throw new Error("x");\n')],
  ['a script this web view cannot read', made('c.html', 'function boot(){\n', 'function boot(){ let 1x;\n')]]) {
  if (!f) continue;
  const p = await open(f);
  check(`${what}: it does not live`, await stays0(p));
  await p.context().close();
}
const old = made('d.html', tv.match(/\ntickClock\.n = [^\n]*(?=\n)/)?.[0] || 'no line', '');
if (old) { const p = await open(old); check('an older page that does not count its ticks: it lives by its digits', await lives(p)); await p.context().close(); }
const none = await browser.newPage();
check('no page at all (it never loaded): it does not live', await none.evaluate(ALIVE) === 0);
await browser.close();
fs.rmSync(tmp, { recursive: true, force: true });
process.exit(failed ? 1 : 0);
