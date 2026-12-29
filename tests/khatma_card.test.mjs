// 4.5 «ختمة البيت», the card (#khatma=, KhatmaRule.card): how many of the thirty parts are read, what is left in the counted words, the ring of thirty equal pieces, who has what;
// no khatma yet, a finished one, a goal ahead and a goal gone by (never said: nobody is late), names of every kind, a broken word; the same on the screensaver, the home's glass
// card, its light look, the couch row and the large card, Arabic and English. Offline, and still: nothing in it moves.
//   node tests/khatma_card.test.mjs      (SHOTS=<dir> writes a picture of each; WEBFONTS=<dir> the TV's fonts for them)
import { chromium } from 'playwright';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { existsSync, mkdirSync } from 'node:fs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), DIST = process.env.URTV_DIST || path.join(ROOT, 'dist');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
async function open(hash, { file = 'tv.html', at = '2026-12-24T09:00:00Z', width = 1920, height = 1080, scale = 1 } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, deviceScaleFactor: scale, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => {
    const u = r.request().url(), i = u.indexOf('/master/'), rel = i > 0 ? u.slice(i + 8) : '', name = u.split('/').pop();
    const font = process.env.WEBFONTS && /\.woff2$/.test(name) && path.join(process.env.WEBFONTS, name);
    if (font && existsSync(font)) return r.fulfill({ path: font, headers: { 'Access-Control-Allow-Origin': '*' } });
    if (/^(assets\/(backgrounds|fonts)|photos)\//.test(rel) && existsSync(path.join(ROOT, rel))) return r.fulfill({ path: path.join(ROOT, rel), headers: { 'Access-Control-Allow-Origin': '*' } });
    return r.abort();
  });
  const p = await ctx.newPage(), errors = [];
  p.on('pageerror', e => errors.push(e.message));
  p.on('console', m => { if (m.type() === 'error' && /UrTV card/.test(m.text())) errors.push(m.text()); });
  await p.clock.setFixedTime(new Date(at));
  await p.goto('file://' + path.join(DIST, file) + `#city=${file === 'tv.html' ? 'الرياض' : 'Riyadh'}&lat=24.7136&lon=46.6753&tz=Asia/Riyadh&gap=0&` + hash);
  await p.waitForFunction(() => document.documentElement.classList.contains('ready'), null, { timeout: 8000 }).catch(() => errors.push('never revealed'));
  await p.waitForTimeout(500);
  return { p, ctx, errors };
}
const kh = s => 'khatma=' + encodeURIComponent(s);
const FAMILY = kh('12;r2027-03-08;;أبوي~1~12~d,نورة~1~13~t,سارة~1~18~t'), LONG = kh('17;m2026-12-31;;جدتي أم عبدالرحمن وفاطمة~1~27~d,نورة~2~13~t,Abdulrahman Al Mutlaq~1~30~t');
const words = p => p.evaluate(() => { const t = q => [...document.querySelectorAll(q)].map(e => e.textContent.replace(/\s+/g, ' ').trim()); return {
  hd: t('.week .hd')[0], v: t('.khb .v')[0], r: t('.khb .r')[0] || '', who: t('.khn .k'), what: t('.khn > :last-child'), gold: [...document.querySelectorAll('.khn > :last-child')].map(e => e.classList.contains('on')),
  ring: document.querySelectorAll('.khb .khr line').length, on: document.querySelectorAll('.khb .khr .on').length }; });

{   // ---- the words
  const say = async (h, o) => { const r = await open('panel=khatma&' + h, o); const w = await words(r.p); check(`${h.slice(0, 40)}: no script errors`, !r.errors.length, r.errors.join('; ')); await r.ctx.close(); return w; };
  let w = await say(FAMILY);
  check('the card: its name, twelve of thirty, eighteen left and by when', w.hd === 'ختمة البيت' && w.v === '١٢ من ٣٠' && w.r === 'باقي ١٨ جزء، إلى نهاية رمضان', JSON.stringify(w));
  check('thirty pieces, twelve of them lit', w.ring === 30 && w.on === 12);
  check('who has what: a part that was read in gold, the others as they are, nobody counted', JSON.stringify([w.who, w.what, w.gold]) === JSON.stringify([['أبوي', 'نورة', 'سارة'], ['خلص الجزء ١٢', 'الجزء ١٣', 'الجزء ١٨'], [true, false, false]]), JSON.stringify(w));
  const left = {}; for (const n of [0, 19, 20, 27, 28, 29]) left[n] = (await say(kh(n + ';;;'))).r;
  check('what is left, in the counted words', JSON.stringify(Object.values(left)) === JSON.stringify(['باقي ٣٠ جزء', 'باقي ١١ جزء', 'باقي ١٠ أجزاء', 'باقي ٣ أجزاء', 'باقي جزأين', 'باقي جزء واحد']), JSON.stringify(left));
  w = await say(kh('5;m2026-12-24;;'));
  check('a goal is said on its day too', w.r === 'باقي ٢٥ جزء، إلى ٢٤ ديسمبر', w.r);
  w = await say(kh('5;m2026-12-23;;'));
  check('a goal that went by is not said, and nothing is said about it', w.r === 'باقي ٢٥ جزء', w.r);
  w = await say(kh('30;r2027-03-08;2026-12-24;'));
  check('all thirty: done, its day, the ring whole, no names', w.v === 'تمّت ختمتكم' && w.r === '٢٤ ديسمبر' && w.on === 30 && !w.who.length, JSON.stringify(w));
  w = await say(kh('30;;-;!'));
  check('done on a TV whose clock was not right: no day', w.v === 'تمّت ختمتكم' && w.r === '' && w.on === 30, JSON.stringify(w));
  w = await say('x=1');
  check('no khatma yet: the card asks them to start one', w.v === 'ابدأوها سوا' && w.on === 0 && w.ring === 30, JSON.stringify(w));
  for (const bad of ['', '31;;;', 'x;;;', '5;;', '<b>1</b>;;;']) { w = await say(kh(bad)); check(`a broken word «${bad}» is no khatma`, w.v === 'ابدأوها سوا' && w.ring === 30, JSON.stringify(w)); }
  w = await say(kh('3;;;a%2Cb%3B<img src=x onerror=alert(1)>~1~2~d,%E0%A4%A~1~3~t,x~1~31~t,نورة~3~4~t'));
  check('a name with signs of its own is only a name', w.who[0] === 'a,b;<img src=x onerror=alert(1)>' && w.who.length === 3 && w.who[2] === 'نورة ٣', JSON.stringify(w));
}
const shot = async (p, name) => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') }); };
const cut = p => p.evaluate(() => [...document.querySelectorAll('.week')].filter(w => w.offsetParent).flatMap(w => { const b = w.getBoundingClientRect(); return [...w.querySelectorAll('span,.cfl,.cfm,.cfs div,.cfg i,.hl,.hm,.hs,.hx b,.khr,.cfg svg')].filter(e => (e.offsetParent || e.ownerSVGElement !== undefined) && (e.textContent.trim() || e.tagName === 'svg')).filter(e => {
  const g = document.createRange(); g.selectNodeContents(e); const q = e.tagName === 'svg' ? e.getBoundingClientRect() : g.getBoundingClientRect(); return q.width && (q.left < b.left - 1 || q.right > b.right + 1 || q.bottom > b.bottom + 1.5 || q.top < b.top - 1.5 || getComputedStyle(e).textOverflow === 'ellipsis' && e.scrollWidth > e.clientWidth + 1); }).map(e => (e.className.baseVal === undefined ? e.className : 'svg') + ':' + e.textContent.trim()); }));
const crossed = p => p.evaluate(() => { const s = [...document.querySelectorAll('.khr,.cfg.rg svg')].find(e => e.getBoundingClientRect().width); if (!s) return ['no ring']; const a = s.getBoundingClientRect(); return [...document.querySelectorAll('.week span,.cfl,.cfm,.cfg i,.hl,.hm,.hs,.hx b,.hx span')].filter(e => {
  if (!e.offsetParent || !e.textContent.trim() || e.querySelector('span')) return false; const g = document.createRange(); g.selectNodeContents(e); const q = g.getBoundingClientRect(); return q.left < a.right - 1 && q.right > a.left + 1 && q.top < a.bottom - 1 && q.bottom > a.top + 1; }).map(e => e.textContent); });
// seen by an eye: the card and all it stands in are painted (a page that has not faded in yet is laid out, and nothing would be cut in it)
const seen = p => p.waitForFunction(() => { let e = [...document.querySelectorAll('.khr,.cfg.rg svg')].find(x => x.getBoundingClientRect().width); if (!e) return false;
  for (; e; e = e.parentElement) { const c = getComputedStyle(e); if (+c.opacity < .5 || c.visibility === 'hidden') return false; } return true; }, null, { timeout: 15000 }).then(() => true, () => false);
const LIGHT = 'hpanel=rgba(255,255,255,0.62)&hline=rgba(20,22,26,0.12)&hink=rgba(20,22,26,1)&hsub=rgba(58,62,70,1)&hacc=rgba(150,86,0,1)', DARK = 'hpanel=rgba(18,19,22,0.62)&hline=rgba(255,255,255,0.12)';
for (const file of ['tv.html', 'tv-en.html']) for (const [width, height] of [[1920, 1080], [1280, 720]]) {
  const ar = file === 'tv.html', tag = `${ar ? 'ar' : 'en'}-${height}`, u = height / 1080;
  const good = async (what, h, o, bg) => {
    const { p, ctx, errors } = await open(h, Object.assign({ file }, o));
    if (bg) await p.evaluate(c => { document.documentElement.style.background = c; }, bg);
    check(`${tag} ${what}: it is there to be seen`, await seen(p));
    check(`${tag} ${what}: nothing cut, nothing over the ring, no errors`, !errors.length && !(await cut(p)).length && !(await crossed(p)).length, JSON.stringify([errors, await cut(p), await crossed(p)]));
    check(`${tag} ${what}: still, no animation`, await p.evaluate(() => !document.getAnimations().some(a => a.effect && a.effect.target && a.effect.target.closest('.khr,.rg'))));
    await shot(p, `card-${what.replace(/\W+/g, '-')}-${tag}`);
    const r = await p.evaluate(() => { const s = [...document.querySelectorAll('.khr,.cfg.rg svg')].find(e => e.getBoundingClientRect().width); return s ? s.getBoundingClientRect().width : 0; });
    await ctx.close();
    return r;
  };
  await good('screensaver', 'panel=khatma&' + FAMILY, { width, height });
  await good('screensaver long names', 'panel=khatma&' + LONG, { width, height });
  await good('screensaver done', 'panel=khatma&' + kh('30;;2026-12-24;'), { width, height });
  await good('screensaver none', 'panel=khatma', { width, height });
  for (const [n, h] of [['family', FAMILY], ['long', LONG], ['done', kh('30;;2026-12-24;')], ['none', '']]) {
    const glass = { width: Math.round(560 * u), height: Math.round(420 * u) };
    await good('glass dark ' + n, `widget=1&live=1&frost=1&u=${u}&home_panel=khatma&${DARK}&${h}`, glass, '#3a3f38');
    if (n === 'family' || n === 'long') await good('glass light ' + n, `widget=1&live=1&frost=1&u=${u}&home_panel=khatma&${LIGHT}&${h}`, glass, '#d8d2c4');
    const c = await good('couch ' + n, `widget=1&live=1&row=1&couch=1&u=${u}&home_panel=khatma&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,0.8)&${h}`, { width: Math.round(497 * u), height: Math.round(128 * u) }, '#2b2a27');
    if (n === 'family' || n === 'none') await good('couch big ' + n, `widget=1&live=1&row=1&couch=1&big=1&u=${u}&home_panel=khatma,nextprayer&hink=rgba(255,255,255,1)&hsub=rgba(255,255,255,0.8)&${h}`, { width: Math.round(1548 * u), height: Math.round(168 * u) }, '#2b2a27');
    const t = await good('large ' + n, `widget=1&live=1&hero=1&u=${u}&home_panel=khatma&${h}`, { width: Math.round(1000 * u), height: Math.round(388 * u) }, '#3a3f38');
    if (n === 'family') check(`${tag}: a piece of the ring is seen from the sofa (at least 4 px on a 720p screen)`, c / 210 * 11 * (720 / height) >= 3.4 && t / 210 * 11 * (720 / height) >= 6, JSON.stringify([c, t]));
  }
}
{   // ---- the couch row's words for the launcher's small pictures, and the classic home's focus
  const r = await open(`widget=1&live=1&row=1&couch=1&u=1&home_panel=khatma&${FAMILY}`, { width: 497, height: 128 });
  const w = JSON.parse(await r.p.evaluate(() => cardWords()));
  check('the card in the small pictures: its words and its ring', JSON.stringify(w) === JSON.stringify([{ k: 'khatma', l: 'ختمة البيت', m: '١٢ من ٣٠', s: ['باقي ١٨ جزء', 'إلى نهاية رمضان'], g: { r: 12, c: 'باقي ١٨ جزء' } }]), JSON.stringify(w));
  check('«كنبة»: under the focus it is the solid block every card is there, no line round it (R-1383)', await r.p.evaluate(() => { setLiveFocus(true, 'khatma'); const s = getComputedStyle(CARDS[0].el); return s.backgroundColor + ' ' + s.boxShadow; }) === 'rgb(238, 240, 242) none');
  await r.ctx.close();
  const c = await open(`widget=1&live=1&frost=1&u=1&home_panel=khatma,tasks&tasks=x&${DARK}&${FAMILY}`, { width: 900, height: 420 });
  const f = await c.p.evaluate(() => { setLiveFocus(true, 'khatma'); return [liveRect('khatma').split(',').length, document.querySelectorAll('.week.lf').length, document.querySelectorAll('.week.tap').length]; });
  check('the classic home: the card takes the focus, so OK opens its page', JSON.stringify(f) === '[4,1,1]', JSON.stringify(f));
  await c.ctx.close();
}
await browser.close();
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
