// «أرقام البيت» on the two phone pages (assets/quiz/play.html, assets/quiz/game.html; docs/GAMES-NUMBERS.md): the known people first, a new person, a guest; one touch joins a known
// person with their fixed name and character; the phone remembers who plays on it; nothing of it on a page whose TV sent no people. Against a small fake of the TV; the rooms
// themselves are in tests/HomePeopleTest.java. SHOTS=<folder> also writes the pictures.
import { chromium } from 'playwright';
import { person, drawn } from './people_files.mjs';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..'), PEOPLE = readFileSync(join(ROOT, 'assets/art/people.json'), 'utf8');
let bad = 0, n = 0;
const check = (name, ok, extra) => { n++; if (!ok) bad++; console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok || extra == null ? '' : '  -> ' + extra)); };
const people = lang => (lang === 'ar' ? ['ريم', 'عبدالرحمن', 'فهد', 'لمى', 'جدّي'] : ['Reem', 'Abdulrahman', 'Fahd', 'Lama', 'Grandpa']).map((x, i) => ({ i: 'h' + i, n: x, p: ['reem', 'fahd', 'sultan.2', 'lama', 'jad'][i] }));
const browser = await chromium.launch();
async function open(file, lang, home, { w = 390, hh = 844, sm = 0, store = {}, answer } = {}) {
  const html = readFileSync(join(ROOT, 'assets/quiz', file), 'utf8').replace('"@people@"', () => PEOPLE).replace('"@room@"', () => JSON.stringify({ sm, g: 'من أنا', ...(home ? { h: home } : {}) }));
  const ctx = await browser.newContext({ viewport: { width: w, height: hh }, deviceScaleFactor: 2, isMobile: true, hasTouch: true }), joins = [], errors = [];
  await ctx.addInitScript(s => { for (const k in s) if (localStorage.getItem(k) == null) localStorage.setItem(k, s[k]); }, store);
  await ctx.route(/.*/, r => {
    const u = new URL(r.request().url());
    if (u.pathname === '/api/join') { const d = r.request().postData(), b = d[0] === '{' ? JSON.parse(d) : Object.fromEntries(new URLSearchParams(d)); joins.push(b); return r.fulfill({ contentType: 'application/json', body: JSON.stringify(answer ? answer(b) : { ok: true, t: 'tok', n: b.n, k: b.k, ...(b.h ? { h: b.h === 'new' ? 'h9' : b.h } : {}) }) }); }
    if (u.pathname === '/api/state') return r.fulfill({ contentType: 'application/json', body: JSON.stringify({ ok: true, v: 1, ph: 'lobby', pl: 3, sm, me: { n: joins.length ? joins[joins.length - 1].n : '', k: 1, p: 'reem' } }) });
    if (u.pathname.startsWith('/api/')) return r.fulfill({ contentType: 'application/json', body: '{"ok":true}' });
    if (/^\/\d{4}$/.test(u.pathname)) return r.fulfill({ contentType: 'text/html', body: html });
    if (u.pathname.endsWith('.woff2')) { try { return r.fulfill({ contentType: 'font/woff2', body: readFileSync(join(ROOT, 'assets/fonts', u.pathname.split('/').pop())) }); } catch (e) { return r.abort(); } }
    const man = person(u.pathname); if (man) return r.fulfill({ contentType: 'image/webp', body: man });
    return r.abort();
  });
  const p = await ctx.newPage(); p.on('pageerror', e => errors.push(e.message));
  await p.goto('http://home.test/4821?l=' + lang);
  return { p, ctx, joins, errors, at: s => p.waitForSelector(`#app[data-s="${s}"]`, { timeout: 6000 }) };
}
const shot = async (p, name) => { if (process.env.SHOTS) { await p.evaluate(() => document.fonts.ready); await p.screenshot({ path: `${process.env.SHOTS}/${name}.png` }); } };
for (const [file, tag] of [['play.html', 'quiz'], ['game.html', 'game']]) for (const lang of ['ar', 'en']) {
  const t = `${tag} ${lang}: `, H = people(lang), words = lang === 'ar' ? ['شخص جديد', 'ضيف'] : ['New person', 'Guest'];
  try {
    let S = await open(file, lang, H, { store: { 'urtv.home': 'h2' } }); await S.at('who');
    const names = await S.p.$$eval('.hp', b => b.map(x => x.textContent));
    check(t + 'the person of this phone first, then the others, a new person, a guest', JSON.stringify(names) === JSON.stringify([H[2].n, H[0].n, H[1].n, H[3].n, H[4].n, ...words]), names);
    check(t + 'big enough to touch, inside the screen, no word cut', await S.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('.hp')].every(b => b.offsetHeight >= 84 && b.scrollWidth <= b.clientWidth + 1)));
    check(t + 'every known person with their picture, a new person and a guest without', await S.p.waitForFunction(drawn, null, { timeout: 8000 }).then(() => true, () => false) && await S.p.$$eval('.hp', b => b.filter(x => x.querySelector('.man')).length) === 5);
    check(t + 'no underline', await S.p.evaluate(() => [...document.querySelectorAll('button')].every(b => !getComputedStyle(b).textDecorationLine.includes('underline'))));
    await shot(S.p, `who-${tag}-${lang}`);
    await S.p.click('[data-h=h1]'); await S.at('lobby');
    check(t + 'one touch joins with the fixed name and character', S.joins.length === 1 && S.joins[0].h === 'h1' && S.joins[0].n === H[1].n && S.joins[0].p === 'fahd', JSON.stringify(S.joins));
    check(t + 'the phone remembers its person, and its own guest name is left alone', await S.p.evaluate(() => localStorage.getItem('urtv.home') === 'h1' && localStorage.getItem('urtv.quiz.me') === null));
    check(t + 'no script error', !S.errors.length, S.errors.join()); await S.ctx.close();

    S = await open(file, lang, H, { store: { 'urtv.quiz.me': JSON.stringify({ n: 'X', k: 1 }) } }); await S.at('who');
    await S.p.click('[data-h=new]'); await S.at('join');
    const said = await S.p.textContent('#app');
    check(t + 'a new person: an empty name and the one line about keeping it', await S.p.inputValue('#nm') === '' && said.includes(lang === 'ar' ? 'خلّ نفس الاسم' : 'Keep the same name'));
    await shot(S.p, `new-${tag}-${lang}`);
    await S.p.fill('#nm', 'Sara'); await S.p.click('#go'); await S.at('lobby');
    check(t + 'joins as new, and is known from now on', S.joins[0].h === 'new' && S.joins[0].n === 'Sara' && await S.p.evaluate(() => localStorage.getItem('urtv.home')) === 'h9', JSON.stringify(S.joins)); await S.ctx.close();

    S = await open(file, lang, H); await S.at('who'); await S.p.click('[data-h=guest]'); await S.at('join');
    check(t + 'a guest hears nothing about numbers', !(await S.p.textContent('#app')).includes(lang === 'ar' ? 'أرقامك' : 'numbers'));
    await S.p.click('form .lang'); await S.at('who'); await S.p.click('[data-h=guest]'); await S.at('join');
    await S.p.fill('#nm', 'Ali'); await S.p.click('#go'); await S.at('lobby');
    check(t + 'the names and back again work, and a guest joins without an id', S.joins[0].h === '', JSON.stringify(S.joins)); await S.ctx.close();

    S = await open(file, lang, H, { answer: () => ({ ok: false, e: 'in' }) }); await S.at('who'); await S.p.click('[data-h=h0]');
    await S.p.waitForFunction(() => { const a = document.querySelector('[role=alert]'); return a && a.textContent; });
    check(t + 'somebody else came in with that name: said calmly, the names stay', (await S.p.textContent('[role=alert]')).length > 5 && await S.p.$$eval('.hp', b => b.length) === 7); await S.ctx.close();

    S = await open(file, lang, null); await S.at('join'); await S.p.fill('#nm', 'Ali'); await S.p.click('#go'); await S.at('lobby');
    check(t + 'a TV with the numbers off: the join page as it was, no id sent', !('h' in S.joins[0])); await S.ctx.close();

    S = await open(file, lang, H, { w: 320, hh: 568, sm: 1 }); await S.at('who');
    check(t + 'a small phone, the simple look: names only, nothing over the edge', await S.p.evaluate(() => !document.querySelector('.hp .man, .hp svg') && document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('.hp')].every(b => b.scrollWidth <= b.clientWidth + 1)));
    await shot(S.p, `who-${tag}-${lang}-sm`); await S.ctx.close();
  } catch (e) { check(t + 'no failure', false, e.message.split('\n')[0]); }
}
await browser.close();
console.log(bad ? `${bad} FAILED` : `all ${n} passed`); process.exit(bad ? 1 : 0);
