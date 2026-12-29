// R-1187: a letter alone in a box stands in the middle by its INK, dots included, in both directions. In a real browser, on the real pages' own boxes: the last results' boxes on the
// TV page (Arabic and English, table and outside it), «الأسرع» on a phone (answer letter, count, seconds, place), «خمّن الكلمة» on a phone (keyboard, rows), the remote's app tile.
// Each letter is measured from pictures: the box with its letter and without it. At most 1 px or 3 % of the box off; the same measure without the page's move must find letters
// further off, so this file cannot pass by looking at nothing.
//   node tests/letters.test.mjs        LETTER_FONTS=<a folder with the Thmanyah woff2 files> measures with the real font; SHOTS=<folder> keeps the pictures
import { person } from './people_files.mjs';
import { chromium } from 'playwright';
import { readFileSync, existsSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), read = f => readFileSync(path.join(ROOT, f), 'utf8');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const LETTERS = [...'ابتثجحخدذرزسشصضطظعغفقكلمنهويةىءأ'], LATIN = [...'WDLABCQgj'], WARM = 250;
const fontOf = u => { const f = process.env.LETTER_FONTS && path.join(process.env.LETTER_FONTS, path.basename(new URL(u).pathname)); return f && existsSync(f) ? { path: f, contentType: 'font/woff2', headers: { 'Access-Control-Allow-Origin': '*' } } : null; };

// ---- one text in the three files
const fn = f => { const s = read(f), a = s.indexOf('function ink(e) {'), b = s.indexOf('\n}\n', a); return a < 0 ? '' : s.slice(a, b); };
const three = ['assets/quiz/play.html', 'assets/quiz/game.html', 'src/sports.js'].map(fn);
check('the three pages have the same way to place a letter', three[0].length > 500 && three.every(x => x === three[0]));

const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--font-render-hinting=none'] });   // as on a TV and a phone: Android draws letters without hinting
const eye = await (await browser.newContext()).newPage();   // reads the pictures
// pictures a (with the letters) and b (without): for each box how far the middle of the ink is from the middle of the box, in picture points
const far = (a, b, boxes) => eye.evaluate(async ({ a, b, boxes }) => {
  const px = async s => { const i = new Image(); i.src = 'data:image/png;base64,' + s; await i.decode(); const c = document.createElement('canvas'); c.width = i.width; c.height = i.height; const g = c.getContext('2d'); g.drawImage(i, 0, 0); return g.getImageData(0, 0, i.width, i.height); };
  const A = await px(a), B = await px(b);
  return boxes.map(([x, y, w, h]) => {
    // the box as it is painted: out from its middle to where its colour ends (a row of the table lies on a layer of its own, and that is put on whole points)
    const cx = Math.round(x + w / 2), cy = Math.round(y + h / 2), at = (X, Y) => B.data.subarray((Y * B.width + X) * 4, (Y * B.width + X) * 4 + 3), c0 = at(cx, cy), like = (X, Y) => { const c = at(X, Y); return Math.max(Math.abs(c[0] - c0[0]), Math.abs(c[1] - c0[1]), Math.abs(c[2] - c0[2])) < 9; };
    const go = (dx, dy) => { let n = 0; while (n < 999 && like(cx + dx * (n + 1), cy + dy * (n + 1))) n++; return n; }, L = cx - go(-1, 0), R = cx + go(1, 0) + 1, U = cy - go(0, -1), D = cy + go(0, 1) + 1;
    if (Math.abs(L - x) < 2.5 && Math.abs(U - y) < 2.5 && Math.abs(R - x - w) < 2.5 && Math.abs(D - y - h) < 2.5) { x = L; y = U; w = R - L; h = D - U; }
    const x0 = Math.max(0, Math.floor(x)), y0 = Math.max(0, Math.floor(y)), x1 = Math.min(A.width, Math.ceil(x + w)), y1 = Math.min(A.height, Math.ceil(y + h)), col = {}, row = {}; let top = 0;
    const d = (X, Y) => { const i = (Y * A.width + X) * 4; return Math.max(Math.abs(A.data[i] - B.data[i]), Math.abs(A.data[i + 1] - B.data[i + 1]), Math.abs(A.data[i + 2] - B.data[i + 2])); };
    for (let Y = y0; Y < y1; Y++) for (let X = x0; X < x1; X++) { const v = d(X, Y); if (v > top) top = v; if (v > (col[X] || 0)) col[X] = v; if (v > (row[Y] || 0)) row[Y] = v; }
    if (top < 40) return null;
    // the edge lies inside the outermost point, as far as that point is covered
    const mid = o => { const k = Object.keys(o).map(Number).filter(i => o[i] > top * .12).sort((m, n) => m - n), p = k[0], q = k[k.length - 1]; return (p + 1 - Math.min(1, o[p] / top) + q + Math.min(1, o[q] / top)) / 2; };
    return [mid(col) - (x + w / 2), mid(row) - (y + h / 2)];
  });
}, { a: a.toString('base64'), b: b.toString('base64'), boxes });

// all boxes `sel` of the page as they are painted now (on whole points); the letter is `sel` + `inner`
async function look(p, sel, inner, dpr) {
  const boxes = await p.$$eval(sel, (l, dpr) => l.map(e => { const r = e.getBoundingClientRect(), [l, t, x, y] = [r.left, r.top, r.right, r.bottom].map(n => Math.round(n * dpr)); return { t: e.textContent, at: [l, t, x - l, y - t] }; }), dpr);
  const a = await p.screenshot({ animations: 'disabled' }), hide = await p.addStyleTag({ content: `${sel} ${inner}{visibility:hidden!important}` }), b = await p.screenshot({ animations: 'disabled' });
  await hide.evaluate(e => e.remove());
  const off = await far(a, b, boxes.map(x => x.at));
  return boxes.map((x, i) => ({ t: x.t, off: off[i], side: Math.min(x.at[2], x.at[3]), limit: Math.max(1, .03 * Math.min(x.at[2], x.at[3])), a })).filter(x => x.t);
}
const bad = l => l.filter(x => !x.off || Math.max(Math.abs(x.off[0]), Math.abs(x.off[1])) > x.limit + .05);
const worst = l => l.reduce((m, x) => Math.max(m, x.off ? Math.abs(x.off[0]) : 99, x.off ? Math.abs(x.off[1]) : 99), 0);
const tell = l => bad(l).slice(0, 8).map(x => x.t + ' ' + (x.off ? x.off.map(n => n.toFixed(1)) : 'no ink')).join(' | ');
// the letters put into the page's own boxes, the page told as when its window changes; then the same boxes with the page's move taken away
async function place(name, p, sel, inner, letters, dpr, { set = true, sharp = true } = {}) {
  const all = [], raw = [], n = (await p.$$(sel)).length;
  if (!n) return check(name, false, 'no box');
  for (let i = 0; i < Math.max(1, letters.length); i += n) {
    if (set) { await p.$$eval(`${sel} ${inner}`, (l, t) => { l.forEach((e, i) => e.textContent = t[i % t.length]); window.dispatchEvent(new Event('resize')); }, letters.slice(i, i + n)); await p.waitForTimeout(40); }
    all.push(...await look(p, sel, inner, dpr));
    if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, name.replace(/[^a-z0-9]+/gi, '-') + '-' + i + '.png') });
    const off = await p.addStyleTag({ content: `${sel} ${inner}{transform:none!important;left:0!important;top:0!important}` }); raw.push(...await look(p, sel, inner, dpr)); await off.evaluate(e => e.remove());
    if (!set) break;
  }
  const got = new Set(all.map(x => x.t));
  check(`${name}: ${got.size} signs in the middle (at most ${worst(all).toFixed(1)} px off in boxes of ${Math.round(all[0].side)}; without the repair ${worst(raw).toFixed(1)})`, !bad(all).length && (!set || got.size === letters.length), tell(all));
  if (sharp) check(`${name}: and without the repair the same measure is red`, bad(raw).length > 0, 'worst ' + worst(raw).toFixed(2));
}
const T = async (name, f) => { if (process.env.ONLY && !name.includes(process.env.ONLY)) return; try { await f(); } catch (e) { check(name, false, 'threw: ' + e.message.split('\n')[0]); } };

// ---- the TV page
const F = ['wwdlw', 'wdwww', 'lwwdw', 'wwlww', 'dlwdw'], SPORTS = { v: 1, id: '4668', en: 'Saudi-Arabian Pro League', ar: 'دوري روشن السعودي', season: '2026-2027', updated: 'x', zones: [], last: [], next: [], seasons: ['2026-2027'], champs: [],
  table: Array.from({ length: 18 }, (_, i) => ({ id: String(136000 + i), n: 'Club ' + i, ar: 'نادي ' + i, p: 11, w: 5, d: 3, l: 3, gf: 20, ga: 9, pts: 28 - i, f: F[i % 5] })) };
for (const [page, w, h, size] of [['tv.html', 1920, 1080, 1], ['tv.html', 1920, 1080, 1.3], ['tv.html', 1280, 720, 1], ['tv.html', 1280, 720, 1.3], ['tv-en.html', 1920, 1080, 1], ['tv-en.html', 1280, 720, 1.3]]) await T(page + w, async () => {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, timezoneId: 'Asia/Riyadh' });
  await ctx.route(/^https?:/, r => { const u = r.request().url(), js = /\/master\/dist\/(sports(?:-en)?\.js)$/.exec(u), f = /woff2/.test(u) && fontOf(u);
    if (js) return r.fulfill({ path: path.join(ROOT, 'dist', js[1]), headers: { 'Access-Control-Allow-Origin': '*' } });
    if (f) return r.fulfill(f);
    return /\/sports\/4668\.json$/.test(u) ? r.fulfill({ json: SPORTS, headers: { 'Access-Control-Allow-Origin': '*' } }) : r.abort(); });
  const p = await ctx.newPage(); await p.clock.setFixedTime(Date.parse('2026-11-04T16:30:00Z'));
  await p.goto('file://' + path.join(ROOT, 'dist', page) + '#gap=0&matchpage=1&formstyle=boxes-letters'); await p.waitForTimeout(900);
  if (process.env.LETTER_FONTS) await p.evaluate(async b => { const f = await new FontFace('Thmanyah', `url(data:font/woff2;base64,${b})`, { weight: '500' }).load(); document.fonts.add(f); }, readFileSync(path.join(process.env.LETTER_FONTS, 'Thmanyah-Medium.woff2')).toString('base64'));
  if (size !== 1) await p.evaluate(s => { const r = document.documentElement; r.style.fontSize = parseFloat(getComputedStyle(r).fontSize) * s + 'px'; dispatchEvent(new Event('resize')); }, size);
  await p.evaluate(() => mpGo({ k: 'league', id: '4668', tab: 0 })); await p.waitForTimeout(700);
  // the same boxes outside a table (a game's page, the quick view): the page's own words for them, on the page's own ground
  await p.evaluate(() => { const d = document.createElement('div'); d.id = 'out'; d.style.cssText = 'position:fixed;left:0;top:0;z-index:99999;background:#101a3a;padding:.2rem'; d.innerHTML = formMarks('wdlwd'); document.body.append(d); });
  await p.waitForTimeout(WARM);
  await p.evaluate(() => { const seen = new Set(document.querySelectorAll('#out .fbl')); for (const e of document.querySelectorAll('.mpt .fbl')) { const r = e.getBoundingClientRect(), t = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2); if (t && e.contains(t)) e.classList.add('seen'); } });
  const tag = `${page} ${w}x${h} letters x${size}`;
  await place(tag + ', table', p, '.mpt .fbl.seen', 'span', [], 1, { set: false, sharp: false });
  await place(tag + ', outside a table', p, '#out .fbl', 'span', [], 1, { set: false, sharp: false });
  if (page === 'tv.html' && w === 1920 && size === 1) {   // every letter in the same boxes, placed by the same helper
    const all = [], raw = [];
    for (let i = 0; i < LETTERS.length; i += 5) {
      await p.$$eval('#out .fbl span', (l, t) => l.forEach((e, i) => { e.textContent = t[i % t.length]; e.style.position = 'relative'; ink(e); }), LETTERS.slice(i, i + 5)); all.push(...await look(p, '#out .fbl', 'span', 1));
      await p.$$eval('#out .fbl span', l => l.forEach(e => { e.style.left = e.style.top = 0; })); raw.push(...await look(p, '#out .fbl', 'span', 1));
    }
    check(`${tag}: all ${LETTERS.length} letters in these boxes (at most ${worst(all).toFixed(1)} px off; without the repair ${worst(raw).toFixed(1)})`, !bad(all).length, tell(all));
    check(`${tag}: and without the repair the same measure is red`, bad(raw).length > 0, 'worst ' + worst(raw).toFixed(2));
  }
  await ctx.close();
});

// ---- the games' pages on a phone
const PEOPLE = read('assets/art/people.json').trim(), Q = { i: 2, n: 10, t: 'كم عدد أضلاع المسدّس؟', o: ['أربعة', 'خمسة', 'ستة', 'ثمانية'], ms: 14000, dur: 20000, ans: 2, of: 6, pick: 1, wait: false };
async function phone(html, state, dpr) {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 780 }, deviceScaleFactor: dpr, isMobile: true, hasTouch: true, reducedMotion: 'reduce' });
  await ctx.route(/.*/, r => { const u = new URL(r.request().url()), J = o => r.fulfill({ contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname.startsWith('/f/')) { const f = fontOf(u.href); return f ? r.fulfill(f) : r.fulfill({ status: 404, body: '' }); }
    const man = person(u.pathname); if (man) return r.fulfill({ contentType: 'image/webp', body: man });
    if (u.pathname === '/api/join') return J({ ok: true, t: 'TOK1', n: 'Reem', k: 3 });
    if (u.pathname === '/api/state') return J(state());
    if (u.pathname.startsWith('/api/')) return J({ ok: true });
    return r.fulfill({ contentType: 'text/html; charset=utf-8', body: html }); });
  const p = await ctx.newPage(); await p.goto('http://quiz.test/1234?l=ar');
  await p.waitForSelector('#nm'); await p.click('.pc[data-v="reem"]'); await p.waitForSelector('.tn'); // the star is drawn by us and not a letter of the phone's own font: its shape stands in the middle of its button
  const star = await p.$eval('.tn[data-v="0"]', b => { const c = getComputedStyle(b, '::before'), s = getComputedStyle(b); return { text: b.textContent, shape: c.clipPath, off: ['Left', 'Top'].map((k, i) => parseFloat(c['margin' + k]) + parseFloat(i ? c.height : c.width) / 2 + parseFloat(s['border' + k + 'Width']) + parseFloat(s['padding' + k]) - (i ? b.offsetHeight : b.offsetWidth) / 2) }; });
  check(`the star of the skin colours, dpr ${dpr}: ours, in the middle, on that button alone`, star.text === '' && /polygon/.test(star.shape) && star.off.every(v => Math.abs(v) <= .5) && await p.$eval('.tn[data-v="1"]', b => getComputedStyle(b, '::before').content) === 'none', JSON.stringify(star));
  await p.fill('#nm', 'Reem'); await p.click('#go');
  return { ctx, p };
}
const ME = { n: 'Reem', k: 3, s: 0, r: 0, of: 6, left: false };
for (const dpr of [2, 3]) await T('quiz' + dpr, async () => {
  let st = { ok: true, v: 1, ph: 'question', me: ME, pl: 6, q: Q };
  const { ctx, p } = await phone(read('assets/quiz/play.html').replace('"@people@"', () => PEOPLE).replace('"@room@"', '{"sm":0,"g":"x"}'), () => st, dpr);
  await p.waitForSelector('.tab'); await p.waitForTimeout(WARM);
  await place(`quiz phone, answer letters, dpr ${dpr}`, p, '.tab', '.ink', [...LETTERS, ...LATIN], dpr);
  await p.evaluate(() => { let i = setInterval(() => {}, 1e6); while (i--) clearTimeout(i); window.requestAnimationFrame = () => 0; });   // the seconds stand still
  await place(`quiz phone, seconds, dpr ${dpr}`, p, '.timer', '.ink', ['٠', '٥', '٧', '٢٠', '١٤'], dpr);
  await ctx.close();
});
// the count of each answer, and a team's or a player's place at the end
await T('quiz reveal', async () => {
  let st = { ok: true, v: 1, ph: 'reveal', me: { ...ME, r: 3, s: 2480 }, pl: 6, q: Q, rv: { right: 2, cnt: [1, 0, 4, 1], pts: 0 } };
  const { ctx, p } = await phone(read('assets/quiz/play.html').replace('"@people@"', () => PEOPLE).replace('"@room@"', '{"sm":0,"g":"x"}'), () => st, 3);
  await p.waitForSelector('.cnt'); await p.waitForTimeout(WARM);
  await place('quiz phone, how many chose it', p, '.cnt', '.ink', ['٠', '١', '٤', '٥', '٦', '١٢'], 3, { sharp: false });
  st = { ...st, v: 2, ph: 'end', end: { r: 3, of: 6, s: 2480 } }; await p.waitForSelector('.endn'); await p.waitForTimeout(WARM);
  await place('quiz phone, the place at the end', p, '.endn', '.ink', ['٣', '٥', '٨', '١٢'], 3, { sharp: false });
  await ctx.close();
});
// «خمّن الكلمة»: the card with the keyboard, as the TV sends it; the rows with the letters guessed; the number buttons of the card «key»
for (const dpr of [2, 3]) await T('word' + dpr, async () => {
  const card = (id, o) => ({ id, kind: 'keys', title: '', text: 'خمّنوا', note: '', opts: [], acts: [], self: -1, x: {}, ...o });
  let st = { ok: true, v: 1, ph: 'card', me: { ...ME, p: 'reem' }, pl: 2, sm: 0, card: card(1, { x: { l: 'كتاثج', k: '1'.repeat(8) + '2'.repeat(4) + '3'.repeat(4) + '0'.repeat(15), r: [['كتابة', '31211'], ['مدرسة', '12311']], m: '' } }) };
  const { ctx, p } = await phone(read('assets/quiz/game.html').replace('"@people@"', () => PEOPLE).replace('"@room@"', '{"sm":0,"g":"x"}'), () => st, dpr);
  await p.waitForSelector('#kb'); await p.waitForTimeout(WARM);
  await place(`word game on a phone, its keyboard as it is, dpr ${dpr}`, p, '#kb button:not(.w2) span', '.ink', [], dpr, { set: false });
  await place(`word game on a phone, the line being written, dpr ${dpr}`, p, '.rw.me i', '.ink', LETTERS, dpr);
  await place(`word game on a phone, the lines before, dpr ${dpr}`, p, '.old .rw i', '.ink', LETTERS, dpr);
  st = { ...st, v: 2, card: card(2, { kind: 'key', text: '1'.repeat(9) + '2'.repeat(8) + '3'.repeat(7) + '4', opts: Array.from({ length: 25 }, () => 'كتاب'), acts: [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10], x: { lk: 1, st: 1, o: '.'.repeat(25) } }) }; await p.waitForSelector('.nr button'); await p.waitForTimeout(WARM);
  await place(`the number buttons on a phone, dpr ${dpr}`, p, '.nr button:not(:last-child)', '.ink', [], dpr, { set: false, sharp: false });   // since the captain's page («اربط الكلمات») the number buttons stand there; the last one is the word «open»
  await ctx.close();
});

// ---- the remote on the phone: an app without a picture has its first letter; the names begin with every letter
for (const [file, dpr] of [['index.html', 2], ['index.html', 3], ['index.en.html', 3]]) await T('remote' + file, async () => {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 5000 }, deviceScaleFactor: dpr }), N = 'abc123', signs = [...LETTERS, ...LATIN];
  await ctx.route('**/*', r => { const u = new URL(r.request().url()), J = (o, s = 200) => r.fulfill({ status: s, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname.startsWith('/fonts/')) { const f = fontOf(u.href); return f ? r.fulfill(f) : r.fulfill({ status: 404, body: '' }); }
    if (u.pathname === '/phone/') return r.fulfill({ contentType: 'text/html; charset=utf-8', body: read('android/launcher/src/main/assets/phone/' + file).replace('__NONCE__', N) });
    if (u.pathname === '/api/pair') return J({ ok: true, id: 'p1' });
    if (u.pathname === '/api/pair/status') return r.fulfill({ contentType: 'application/json', headers: { 'Set-Cookie': 'urtv=ck1; Path=/' }, body: '{"ok":true,"status":"approved","session":"S1"}' });
    if (u.pathname === '/api/apps') return J({ ok: true, tools: [], apps: signs.map((s, i) => ({ pkg: 'com.a.x' + i, name: s, locked: false })) });
    if (u.pathname.startsWith('/api/icon/')) return J({ ok: false }, 404);
    return J({ ok: true, settings: true, panels: [], home_cards: [], voices: [], reciters: [], surahs: [], adhan: {}, player: {}, update: {}, foreground: 'own' }); });
  const p = await ctx.newPage(); await p.goto('http://tv.test/phone/'); await p.fill('#code', '123456'); await p.click('#codeGo'); await p.waitForSelector('#app:not(.hidden)');
  await p.waitForTimeout(150); await p.click('#bar button[data-t=apps]'); await p.waitForSelector('.tile'); await p.waitForTimeout(500);
  await place(`the remote's app tiles, ${file}, dpr ${dpr}`, p, '.tile', 'span', [], dpr, { set: false });
  await ctx.close();
});
await browser.close();
if (failed) { console.log(failed + ' FAILED'); process.exit(1); }
console.log('letters: all good');
