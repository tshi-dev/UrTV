// 4.5 «وضع الضيوف» on the pages themselves: an address full of the family (their tasks, a reminder, their shares, their own date and salary, their photos and album) goes
// through GuestsRule.strip, the real one, and the screensaver's page and the home's cards are opened with what is left: nothing of it is drawn or asked for, and the prayers, the
// weather and the matches are where they were. The same address before the rule shows that the page would have drawn it. Offline.   node tests/guests_page.test.mjs
import { chromium } from 'playwright';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { existsSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist'), HOME = path.join(ROOT, 'android/launcher/src/main/java/sa/urtv/home');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const tmp = mkdtempSync(path.join(os.tmpdir(), 'guests-'));
const b64 = s => Buffer.from(s, 'utf8').toString('base64');
let strip;
try {
  execFileSync('javac', ['-encoding', 'UTF-8', '-d', tmp, ...['GuestsRule.java', 'WifiQr.java', 'phone/QrCode.java'].map(f => path.join(HOME, f)), path.join(ROOT, 'tests/GuestsRuleRun.java')], { stdio: 'pipe' });
  strip = a => Buffer.from(execFileSync('java', ['-cp', tmp, 'sa.urtv.home.GuestsRuleRun'], { input: 'strip\t' + b64(a) + '\n' }).toString().trim(), 'base64').toString('utf8');
} catch (e) {
  if (e.code !== 'ENOENT') throw e;
  console.log('SKIP guests page: no javac here'); process.exit(0);
}
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const PLACE = 'city=الرياض&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&teams=136013', TASKS = encodeURIComponent('موعد الأسنان\nنشتري حليب'), WORDS = /الأسنان|حليب|زواجي|عائلتنا|الراتب|حساب المواطن|2222|أرامكو|المهام/;
const FAMILY = `&tasks=${TASKS}&rem=${encodeURIComponent('1767250800000|موعد الأسنان')}&taskspill=1&stocks=2222,1120&cd=2027-03-01&cdname=زواجي&cdmore=salary-25,citizen&own=4&ownmode=album&albumtitle=عائلتنا&albumdate=1`;
async function open(hash, { width = 1920, height = 1080, shot = '' } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, timezoneId: 'Asia/Riyadh' }), asked = [];
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '';
    asked.push(u);
    const font = process.env.WEBFONTS && /\.woff2$/.test(u) && path.join(process.env.WEBFONTS, u.split('/').pop());
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('request', q => { if (!/^https?:/.test(q.url())) asked.push(q.url()); });
  p.on('pageerror', e => errors.push(e.message));
  await p.clock.setFixedTime(new Date('2026-12-24T17:00:00Z'));
  await p.goto('file://' + path.join(DIST, 'tv.html') + '#' + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 8000 }).catch(() => errors.push('never revealed'));
  await p.waitForTimeout(900);
  if (shot && process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, shot + '.png') });
  const got = { text: await p.evaluate(() => document.body.innerText), own: asked.filter(u => /own/i.test(u.split('#')[0].replace(DIST, ''))), size: await p.evaluate(() => CONFIG.own), panels: await p.evaluate(() => [CONFIG.panel, CONFIG.panel2].join()), errors };
  await ctx.close();
  return got;
}

// ---- each hidden card alone beside the clock, and on the home
for (const card of ['tasks', 'today', 'countdown', 'album', 'stocks']) {
  const a = PLACE + `&panel=${card}` + FAMILY, before = await open(a), after = await open(strip(a), { shot: 'guests-saver-' + card });
  if (card !== 'album' && card !== 'stocks') check(`${card}: the page would have drawn the family's words`, WORDS.test(before.text), before.text.slice(0, 200));
  check(`${card}: nothing of them is drawn for a guest`, !WORDS.test(after.text) && after.size === 0 && !after.own.length && !after.errors.length, JSON.stringify([after.text.match(WORDS), after.own, after.errors]));
  check(`${card}: ` + (card === 'countdown' ? 'the countdown stays with its occasions' : 'the verse is in its place'), after.panels === (card === 'countdown' ? 'countdown,none' : 'verse,none'), after.panels);
}
for (const [w, h] of [[1920, 1080], [1280, 720]]) {
  const a = PLACE + '&widget=1&row=1&home_panel=tasks,prayers,today' + FAMILY + '&taskspill=1', before = await open(a, { width: w, height: h }), after = await open(strip(a), { width: w, height: h, shot: `guests-home-${h}` });
  check(`the home's cards at ${h}: the family's before, the prayers alone after`, WORDS.test(before.text) && !WORDS.test(after.text) && /العصر/.test(after.text) && !after.errors.length, JSON.stringify([before.text.slice(0, 80), after.text.slice(0, 200), after.errors]));
}
{
  const a = PLACE + '&panel=prayers&panel2=tasks&prayerbar=1&adhanbar=1' + FAMILY, after = await open(strip(a), { shot: 'guests-saver' });
  check('the screensaver keeps its clock, its date and its prayers', /العصر/.test(after.text) && /ديسمبر/.test(after.text) && !WORDS.test(after.text), after.text.slice(0, 300));
}
await browser.close();
rmSync(tmp, { recursive: true, force: true });
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
