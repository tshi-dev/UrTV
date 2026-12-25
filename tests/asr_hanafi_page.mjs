// R-1031 «وقت العصر» الحنفي on the page (src/template.html, built into dist/tv.html): #asr=2 against Aladhan's own answer with school=1 (tests/asr_hanafi.tsv), the five
// other times as without it, and nothing at all without it.   node tests/asr_hanafi_page.mjs   (CHROMIUM=/path/to/chromium if Playwright has no browser of its own)
import { chromium } from 'playwright';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const rows = readFileSync(path.join(ROOT, 'tests/asr_hanafi.tsv'), 'utf8').split(/\r?\n/).filter(l => l && !l.startsWith('#')).map(l => l.split('\t'));
const min = t => +t.slice(0, 2) * 60 + +t.slice(3, 5);
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };

async function open(hash, asked) {
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 720 } });
  await ctx.route(/^https?:/, r => { if (asked) asked.push(r.request().url()); return r.abort(); });
  const p = await ctx.newPage();
  await p.clock.setFixedTime(new Date('2027-01-05T09:00:00Z'));
  await p.goto('file://' + path.join(ROOT, 'dist/tv.html') + hash + '&gap=0');
  await p.waitForFunction(() => typeof computePrayers === 'function' && typeof CONFIG === 'object', null, { timeout: 8000 });
  return { p, ctx };
}
const times = (p, la, lo) => p.evaluate(([a, b]) => { CONFIG.latitude = +a; CONFIG.longitude = +b; const t = computePrayers(); return [t.Fajr, t.Sunrise, t.Dhuhr, t.Asr, t.Maghrib, t.Isha]; }, [la, lo]);

let n = 0, worst = 0;
const bad = [];
for (const zone of new Set(rows.map(r => r[0]))) {
  const list = rows.filter(r => r[0] === zone), hash = '#tz=' + encodeURIComponent(zone) + '&pm=' + list[0][5];
  const a = await open(hash + '&asr=2'), b = await open(hash);
  for (const [, name, la, lo, day, , want] of list) {
    for (const x of [a, b]) await x.p.clock.setFixedTime(new Date(day + 'T09:00:00Z'));
    const h = await times(a.p, la, lo), s = await times(b.p, la, lo), off = Math.abs(min(h[3]) - min(want.split(' ')[3]));
    n++; worst = Math.max(worst, off);
    if (off > 1) bad.push(`${name} ${day}: ${h[3]} for ${want.split(' ')[3]}`);
    if (h.some((t, i) => i !== 3 && t !== s[i]) || min(h[3]) - min(s[3]) < 20) bad.push(`${name} ${day}: ${h.join(' ')} beside ${s.join(' ')}`);
  }
  await a.ctx.close(); await b.ctx.close();
}
check(`page: the Hanafi Asr of twelve countries is Aladhan's to a minute (${n} days, the worst ${worst}), the other times stay`, n === 372 && !bad.length, bad.slice(0, 5).join('; '));
{
  const asked = [], plain = [];
  const a = await open('#tz=Asia%2FKarachi&lat=31.558&lon=74.3507&pm=1&asr=2', asked), b = await open('#tz=Asia%2FKarachi&lat=31.558&lon=74.3507&pm=1', plain);
  await a.p.waitForTimeout(1500); await b.p.waitForTimeout(200);
  const pray = l => l.filter(u => /aladhan/.test(u));
  check('page: Aladhan is asked for the Hanafi Asr only when it is chosen', pray(asked).length > 0 && pray(asked).every(u => /[?&]school=1(&|$)/.test(u)) && pray(plain).length > 0 && !pray(plain).some(u => /school=/.test(u)),
    JSON.stringify([pray(asked)[0], pray(plain)[0]]));
  const j = await open('#tz=Asia%2FRiyadh&pm=jafari&asr=2');
  check("page: never with the Ja'fari", await j.p.evaluate(() => CONFIG.asrShadow) === 1);
  for (const x of [a, b, j]) await x.ctx.close();
}
await browser.close();
process.exit(failed ? 1 : 0);
