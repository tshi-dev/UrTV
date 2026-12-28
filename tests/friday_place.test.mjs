// 4.5, the two small ones on the page: «مكان الصورة», one small line for a photo whose list has its place (none for any other photo, for the person's own, or with the switch off), over no
// other word in any design; and Friday's quiet line for Surah al-Kahf in the adhkar card, from Fajr to Maghrib of the city's Friday only, in every form of the card. Offline.
//   SHOTS=folder node tests/friday_place.test.mjs
import { chromium } from 'playwright';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist'), OPEN = { 'Access-Control-Allow-Origin': '*' };
const LIST = JSON.parse(readFileSync(path.join(ROOT, 'photos/index.json'), 'utf8')), HERE = LIST.find(p => p.f === 'f5ZB0LHwi0s.jpg');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

async function open(hash0, { size = [1920, 1080], en = false, at = '2026-12-25T06:20:00Z', photo = 'f5ZB0LHwi0s', app = false, shot = '' } = {}) {
  const hash = /kahf=/.test(hash0) ? hash0 : hash0 + '&kahf=1';   // «تذكير سورة الكهف» is off until the person turns it on
  const ctx = await browser.newContext({ viewport: { width: size[0], height: size[1] }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? decodeURIComponent(u.slice(i + 8)) : '', any = path.join(ROOT, 'photos', HERE.f);
    const font = process.env.WEBFONTS && /\.woff2$/.test(u) && path.join(process.env.WEBFONTS, u.split('/').pop());
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: OPEN });
    if (rel === 'photos/index.json') return r.fulfill({ contentType: 'application/json', headers: OPEN, body: JSON.stringify(LIST.filter(p => p.f === photo + '.jpg')) });
    if (/^https:\/\/(own|packs)\.urtv\.invalid\//.test(u)) return /\.jpg$/.test(u) ? r.fulfill({ path: any, headers: OPEN }) : r.fulfill({ contentType: 'application/json', headers: OPEN, body: '{}' });
    if (/^(assets\/(backgrounds|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: OPEN });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  if (app) await p.addInitScript(() => { window.UrtvNative = {}; });
  await p.clock.setFixedTime(new Date(at));
  await p.goto('file://' + path.join(DIST, en ? 'tv-en.html' : 'tv.html') + `#city=${en ? 'Riyadh' : 'الرياض'}&lat=24.6877&lon=46.7219&tz=Asia/Riyadh&gap=0&` + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 9000 }).catch(() => errors.push('never revealed'));
  await p.waitForFunction(() => { const b = document.querySelector('.photo'); return !b || b.style.backgroundImage; }, null, { timeout: 5000 }).catch(() => {});
  await p.waitForTimeout(700);
  if (shot && process.env.SHOTS && /widget=1/.test(hash)) await p.addStyleTag({ content: 'html{background:#2a3b44!important}' });   // the home's cards are drawn over its photo
  if (shot && process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, shot + '.png') });
  const got = await p.evaluate(() => {
    const e = document.getElementById('place'), b = e.getBoundingClientRect(), hit = [], r = document.createRange();
    if (e.textContent) for (const w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT); w.nextNode();) {   // every other word on the screen, where its letters are
      const n = w.currentNode, q = n.parentElement;
      if (!n.data.trim() || e.contains(n) || /^(SCRIPT|STYLE)$/.test(q.tagName) || getComputedStyle(q).visibility === 'hidden') continue;
      r.selectNodeContents(n);
      for (const c of r.getClientRects()) if (c.width && c.left < b.right && c.right > b.left && c.top < b.bottom - b.height * .15 && c.bottom > b.top + b.height * .15) hit.push(n.data.trim());
    }
    const adk = document.querySelector('.adk'), a = adk && adk.getBoundingClientRect(), box = adk && adk.closest('.week').getBoundingClientRect();
    return { place: e.textContent, inside: b.left >= 0 && b.right <= innerWidth && b.bottom <= innerHeight && e.scrollWidth <= e.clientWidth + 1, px: b.height, hit,
      adk: adk ? adk.textContent : '', whole: !adk || adk.scrollWidth <= adk.clientWidth + 1 && a.left >= box.left && a.right <= box.right && a.bottom <= box.bottom + 1,
      label: [...document.querySelectorAll('.cfl,.hl')].map(x => x.textContent.replace(/\s+/g, ' ')).join('|'), fits: [...document.querySelectorAll('.cfl,.hl')].every(x => x.scrollWidth <= x.clientWidth + 1) };
  });
  await ctx.close();
  return { ...got, errors };
}
const say = x => JSON.stringify(x);

// ---- the place
for (const [d, extra] of [['info', '&panel=prayers'], ['clean', ''], ['big', ''], ['frame', ''], ['dayline', '']]) for (const size of [[1920, 1080], [1280, 720], [960, 540]]) {
  const g = await open(`design=${d}${extra}&place=1&prayerbar=1&adhanbar=1`, { size, shot: `place-${d}-${size[1]}` });
  check(`${d} ${size[1]}: the photo's place, whole, on the screen and over no other word`, g.place === HERE.p && g.inside && !g.hit.length && g.px <= size[1] * .035 && !g.errors.length, say(g));
}
for (const h of ['panel=matches&panel2=stocks&year=1&wxmore=1', 'panel=none&bar=prayers', 'panel=verse&slot=none', 'panel=adhkar&clocksize=small&panel2=prayers', 'panel=countdown&bar=next&barat=bottom&wx=bottom']) {
  const g = await open(h + '&place=1', { shot: '' });
  check(`with ${h}: over no other word`, g.place === HERE.p && g.inside && !g.hit.length && !g.errors.length, say(g));
}
{
  const en = await open('panel=prayers&place=1', { en: true, shot: 'place-en-1080' });
  check('English: the same place in English, on its own side, over no other word', en.place === HERE.pe && en.inside && !en.hit.length, say(en));
  const none = LIST.find(p => !p.p), g = await open('panel=prayers&place=1', { photo: none.f.replace('.jpg', '') });
  check('a photo with no place in the list has no line', g.place === '' && !g.errors.length, say(g));
  check('the switch off (or an app that does not know it): no line', (await open('panel=prayers')).place === '' && (await open('panel=prayers&place=0')).place === '');
  check("the person's own photos never have one", (await open('panel=prayers&place=1&own=3&ownmode=only', { app: true })).place === '');
  const pack = await open('panel=prayers&place=1&ours=0&packs=haramain:1', { app: true }), city = await open('panel=prayers&place=1&ours=0&packs=ksa-cities:1', { app: true, en: true }), sea = await open('panel=prayers&place=1&ours=0&packs=sea:3', { app: true });
  check("a photo of a Saudi pack says its own title's place, one of another pack nothing", pack.place === 'المسجد النبوي، المدينة المنورة' && city.place === 'Riyadh' && sea.place === '', say([pack.place, city.place, sea.place]));
  check('«الوضع البسيط» and the home stay without it', (await open('clean=1&place=1')).px === 0 && (await open('widget=1&row=1&home_panel=prayers&place=1')).place === '');
}

// ---- Friday
const KAHF = 'سورة الكهف يوم الجمعة';
for (const [name, at, on] of [['Friday morning', '2026-12-25T06:20:00Z', 1], ['Friday after Dhuhr', '2026-12-25T10:00:00Z', 1], ['Friday after Asr', '2026-12-25T13:00:00Z', 1], ['Friday after Maghrib', '2026-12-25T14:40:00Z', 0], ['Friday night', '2026-12-25T17:00:00Z', 0],
  ['Friday before Fajr', '2026-12-25T00:30:00Z', 0], ['Thursday morning', '2026-12-24T06:20:00Z', 0], ['Thursday night', '2026-12-24T17:00:00Z', 0], ['Saturday morning', '2026-12-26T06:20:00Z', 0], ['the first Friday of a year', '2027-01-01T06:20:00Z', 1]]) {
  const g = await open('panel=adhkar', { at, shot: on ? 'friday-' + at.slice(5, 13) : '' });
  check(`${name}: ${on ? 'one quiet line, whole, inside the card' : 'no line'}`, g.adk === (on ? KAHF : '') && g.whole && !g.errors.length, say(g));
}
for (const size of [[1920, 1080], [1280, 720], [960, 540]]) {
  const g = await open('panel=adhkar&clocksize=small&panel2=prayers', { size, shot: `friday-pair-${size[1]}` });
  check(`beside another card at ${size[1]}: the line is whole`, g.adk === KAHF && g.whole, say(g));
}
{
  const g = await open('panel=verse'), en = await open('panel=adhkar', { en: true, shot: 'friday-en' });
  check('off until the person turns it on: no line on a Friday', (await open('panel=adhkar&kahf=0')).adk === '' && (await open('panel=adhkar&kahf=')).adk === '');
  check('no adhkar card on the screen: no line of it anywhere', g.adk === '' && !g.errors.length);
  check('English: the reminder in English', en.adk === 'Surah Al-Kahf on Friday' && en.whole, say(en));
  for (const [form, h] of [['«كنبة»', 'widget=1&live=1&row=1&couch=1&u=1&home_panel=adhkar,prayers'], ['tvOS', 'widget=1&live=1&hero=1&u=1&home_panel=adhkar']]) {
    const f = await open(h, { size: form === 'tvOS' ? [1920, 620] : [1548, 150], shot: 'friday-' + (form === 'tvOS' ? 'tvos' : 'couch') }), t = await open(h, { size: form === 'tvOS' ? [1920, 620] : [1548, 150], at: '2026-12-26T06:20:00Z' });
    check(`${form}: the reminder is in the card's label on Friday, whole, and only then`, f.label.includes(KAHF) && f.fits && !t.label.includes(KAHF) && !f.errors.length, say([f, t.label]));
  }
}
await browser.close();
console.log(failed ? `${failed} FAILED` : 'ALL PASS');
process.exit(failed ? 1 : 0);
