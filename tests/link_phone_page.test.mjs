// «الكلمة المخفية» on the phones (assets/quiz/game.html) in a real browser against the REAL room and server (tests/PhoneRoomTest.java `serve`, on the loopback): the captain's key in its stand,
// the clue typed or only its number, a clue the TV gives back, the team that points and sees the others, opening and ending with two taps, small phones, a phone reloaded into the same place.
// SHOTS=<folder> keeps the pictures (FONTS=<folder with the woff2 files> in the real letters).
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { mkdtempSync, existsSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const out = mkdtempSync(path.join(tmpdir(), 'linkphone-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/PhoneRoomTest.java')], { stdio: ['ignore', 'ignore', 'inherit'] });
const jv = spawn('java', ['-cp', out, 'sa.urtv.screensaver.PhoneRoomTest', 'serve', path.join(ROOT, 'assets/quiz/game.html'), path.join(ROOT, 'assets/art/people.json')]);
let buf = ''; const waiters = [];
jv.stdout.on('data', d => { buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i); buf = buf.slice(i + 1); const w = waiters.shift(); if (w) w(l); } });
const nextLine = () => new Promise(r => waiters.push(r)), send = l => jv.stdin.write(l + '\n'), ask = async l => { const p = nextLine(); send(l); return p; };
const port = (await nextLine()).split(' ')[1];
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server'] });
const phone = async (name, who, l) => {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 780 }, deviceScaleFactor: process.env.SHOTS ? 2 : 1 }), pg = await ctx.newPage(), errs = [];
  if (process.env.FONTS) await pg.route('**/f/*', r => { const f = path.join(process.env.FONTS, path.basename(new URL(r.request().url()).pathname)); return existsSync(f) ? r.fulfill({ path: f, contentType: 'font/woff2' }) : r.continue(); });
  pg.on('pageerror', e => errs.push(e.message)); await pg.goto(`http://127.0.0.1:${port}/4321?l=${l}`);
  await pg.fill('#nm', name); await pg.click(`.pc[data-v="${who}"]`); await pg.click('#go'); await pg.waitForSelector('[data-s="lobby"]', { timeout: 5000 }); return { pg, errs };
};
const AR = 'بحر,سيارة,قمر,تفاح,مفتاح,جسر,مدرسة,ساعة,نخلة,قهوة,مكيّف,باب,طيّارة,قلم,صحراء,ملعب,خيمة,مروحة,جمل,عطر,سمكة,جريدة,مطبخ,نجمة,بطارية'.split(',');
const EN = 'Sea,Car,Moon,Apple,Key,Bridge,School,Watch,Palm tree,Coffee,Air conditioner,Door,Aeroplane,Pen,Desert,Playground,Tent,Fan,Camel,Perfume,Fish,Newspaper,Kitchen,Star,Battery'.split(',');
const both = (a, e) => `\uE000${a}\uE001${e}\uE002`, WORDS = AR.map((w, i) => both(w, EN[i])).join(','), KEYS = '1n2n12x12n11n21n22112n1n2', shut = '.'.repeat(25);
const open = (...c) => [...shut].map((x, i) => c.includes(i) ? KEYS[i] : x).join('');
const key = (seat, acts, x, note = both('كلمة وحدة تربط كلماتكم، وكم كلمة؟', 'One word that links your words, and how many?')) => send(`key ${seat} ${both('كلمات فريقك بالأزرق', 'Your team’s words are blue')}~${KEYS}~${note}~${WORDS}~${acts}~${JSON.stringify({ lk: 1, o: shut, st: 1, ...x })}`);
const X = o => JSON.stringify({ lk: 1, o: open(2, 0), st: 1, m: [], me: -1, go: 0, e: 0, ...o });
const point = (seat, x) => send(`point ${seat} ${both('الصقور', 'Falcons')}~سفر  2~${both('باقي محاولتين', '2 tries left')}~${WORDS}~${x}`);
const until = async (l, want) => { let v = ''; for (let i = 0; i < 40; i++) { v = (await ask(l)).replace(/\|+$/, ''); if (v === want) return true; await new Promise(r => setTimeout(r, 100)); } console.log('     ' + l + ': ' + v); return false; };   // a busy computer may need a moment
const NUM = '1,2,3,4,5,6,7,8,9,0,10';
const size = p => p.evaluate(() => ({ tap: [...document.querySelectorAll('button:not([disabled])')].map(e => e.getBoundingClientRect()).filter(r => r.width < 47.9 || r.height < 45.9).length,
  text: [...document.querySelectorAll('.app *')].filter(e => [...e.childNodes].some(n => n.nodeType === 3 && n.data.trim()) && !e.closest('svg') && parseFloat(getComputedStyle(e).fontSize) < 13).length,
  cut: [...document.querySelectorAll('.wc>span:last-of-type')].filter(e => e.scrollWidth > e.clientWidth + 1).length, wide: document.documentElement.scrollWidth > innerWidth }));
const good = s => !s.tap && !s.text && !s.cut && !s.wide;
try {
  const cap = await phone('Sara', 'reem', 'ar'), one = await phone('Omar', 'fahd', 'ar'), two = await phone('Lama', 'lama', 'en');
  const shot = async (p, n) => { if (process.env.SHOTS) { await p.pg.evaluate(() => document.fonts.ready); await p.pg.waitForTimeout(250); await p.pg.screenshot({ path: `${process.env.SHOTS}/phone-${n}.png`, fullPage: true }); } };
  send('start'); send('ground 1');
  // ---- R-1733: a TV of the first betas of 4.4 (public 763), whose captain's card has no `lk`: the 25 words with their marks and 1 to 9, one tap sends
  send(`key 0 ${both('الأزرق', 'Blue')}~${KEYS}~${both('قل التلميح', 'Say the clue')}~${WORDS}~1,2,3,4,5,6,7,8,9~{}`); await cap.pg.waitForSelector('[data-s="card-key"] .nr');
  const old = await cap.pg.evaluate(k => ({ words: document.querySelectorAll('.wc').length, marks: [...document.querySelectorAll('.wc')].every((e, i) => e.classList.contains('a' + k[i])), n: [...document.querySelectorAll('.nr button')].map(b => b.dataset.n).join(''), raw: document.body.textContent.includes(k) }), KEYS);
  await shot(cap, 'old-tv'); const oldSize = await size(cap.pg);
  await cap.pg.click('.nr [data-n="3"]'); await cap.pg.waitForFunction(() => document.querySelector('.nr button').disabled); const sentOld = await cap.pg.evaluate(() => +document.querySelector('.nr [aria-checked="true"]').dataset.n);
  check('an older TV\'s captain: 25 words in their colours, the numbers 1 to 9, one tap sends (R-1733)', old.words === 25 && old.marks && old.n === '123456789' && !old.raw && !oldSize.cut && !oldSize.wide && sentOld === 3, JSON.stringify([old, oldSize, sentOld]));
  // ---- the captain
  key(0, NUM, {}); await cap.pg.waitForSelector('#lkw', { timeout: 5000 });
  check('key: 25 words, each in the colour of its kind and with that kind\'s mark', await cap.pg.$$eval('.kst .wc', (v, k) => v.length === 25 && v.every((e, i) => e.classList.contains('a' + k[i]) && e.querySelector('svg.mk') && e.getAttribute('aria-label').includes(',')), KEYS));
  check('key: four lights at the edges in the starting team\'s colour', await cap.pg.$$eval('.lt', v => v.length === 4 && new Set(v.map(e => getComputedStyle(e).backgroundColor)).size === 1));
  check('key: the first word stands on the right as on the Arabic TV', await cap.pg.$$eval('.kst .wc', v => v[0].getBoundingClientRect().x > v[4].getBoundingClientRect().x));
  check('clue: 1 to 9, none and open; nothing is sent before a number', (await cap.pg.$$('.nr button')).length === 11 && await cap.pg.$eval('#lkgo', b => b.disabled));
  await shot(cap, 'key');
  await cap.pg.fill('#lkw', 'بحر'); await cap.pg.click('.nr [data-v="2"]'); await shot(cap, 'key-typed');
  check('clue: the number that was chosen is marked and the word stays', await cap.pg.$eval('.nr [data-v="2"]', b => b.getAttribute('aria-checked') === 'true') && await cap.pg.inputValue('#lkw') === 'بحر');
  await cap.pg.click('#lkgo'); await cap.pg.waitForTimeout(500); check('clue: the word and the number arrive in one post', await until('reply 0', 'REPLY 2') && await until('typed 0', 'TYPED بحر'));
  send('again 0 ' + both('هالكلمة على اللوحة، اختر غيرها', 'That word is on the board, choose another')); await cap.pg.waitForSelector('.oops', { timeout: 5000 });
  check('clue: given back with the reason, the word and the number are still there', (await cap.pg.textContent('.oops')).includes('على اللوحة') && await cap.pg.inputValue('#lkw') === 'بحر' && !(await cap.pg.$eval('#lkgo', b => b.disabled)));
  await cap.pg.fill('#lkw', ''); await cap.pg.click('.nr [data-v="10"]'); await cap.pg.waitForTimeout(700); await cap.pg.click('#lkgo'); await cap.pg.waitForTimeout(500);
  check('clue: only a number (said aloud), «مفتوح» is 10', await until('reply 0', 'REPLY 10') && await until('typed 0', 'TYPED none'));
  key(0, '', { o: open(0, 2) }, both('فريقك يختار، لا تلمّح', 'Your team chooses, no hints')); await cap.pg.waitForFunction(() => !document.querySelector('#lkw'), null, { timeout: 5000 });
  check('key: while the team chooses there is nothing to send, opened words step back', (await cap.pg.$$('.wc.off')).length === 2); await shot(cap, 'key-wait');
  key(0, NUM, { ltr: 1 }); await cap.pg.waitForSelector('#lkw', { timeout: 5000 });
  check('key: a new clue starts empty; beside an English TV the first word stands on the left', await cap.pg.inputValue('#lkw') === '' && await cap.pg.$eval('#lkgo', b => b.disabled) && await cap.pg.$$eval('.kst .wc', v => v[0].getBoundingClientRect().x < v[4].getBoundingClientRect().x));
  await cap.pg.fill('#lkw', '!!'); await cap.pg.click('.nr [data-v="3"]'); await cap.pg.click('#lkgo'); await cap.pg.waitForTimeout(500);
  check('R-1328: signs alone do not pass for a clue that was said aloud: the TV hears that something was typed, and asks for a word', await until('reply 0', 'REPLY 3') && await until('typed 0', 'TYPED ?'));
  // ---- the team points
  point(1, X({})); point(2, X({})); await one.pg.waitForSelector('.wd.p', { timeout: 5000 }); await two.pg.waitForSelector('.wd.p', { timeout: 5000 });
  check('point: the clue and its number are on top, an opened word is off, nothing can be opened yet', (await one.pg.textContent('.big')).includes('سفر') && await one.pg.textContent('.nmr') === '2' && await one.pg.$eval('[data-a="0"]', b => b.disabled) && await one.pg.$eval('#lkgo', b => b.disabled) && await one.pg.$eval('#lkstop', b => b.disabled));
  check('point: no phone of the team ever holds the key', !(await one.pg.evaluate(async () => (await (await fetch('/api/state?c=4321&t=' + localStorage.getItem('urtv.game.t.4321') + '&l=ar')).text()))).includes(KEYS));
  await one.pg.evaluate(() => { document.querySelector('[data-a="12"]')._mine = 1; }); await one.pg.click('[data-a="12"]');
  check('point: a tap marks the word at once', await one.pg.$eval('[data-a="12"]', b => b.classList.contains('me'))); await one.pg.waitForTimeout(400); check('point: and goes to the TV', await until('take 1', 'TAKE [12]'));
  const m = [{ c: 12, p: 'fahd', k: 1 }, { c: 18, p: 'lama', k: 2 }];
  send('more 1 ' + X({ me: 12, m, w: both('باقي Lama', 'Waiting for Lama') })); send('more 2 ' + X({ me: 18, m, w: both('باقي Omar', 'Waiting for Omar') }));
  await one.pg.waitForFunction(() => document.querySelector('[data-a="18"] .on i'), null, { timeout: 5000 });
  check('point: the other\'s finger is seen on their word, the page is not built anew under yours', await one.pg.$eval('[data-a="12"]', b => b._mine === 1) && (await one.pg.textContent('#lkgo')).includes('Lama') && await one.pg.$eval('#lkgo', b => b.disabled)); await shot(one, 'point-wait');
  await two.pg.waitForFunction(() => document.querySelector('#lkgo').textContent.includes('Omar'), null, { timeout: 5000 }); check('point: an English phone reads English words in the same places', (await two.pg.textContent('[data-a="12"]')).includes('Aeroplane')); await shot(two, 'point-en');
  const all = m.map(x => ({ ...x, c: 12 })); send('more 1 ' + X({ me: 12, m: all, go: 1, e: 1 })); await one.pg.waitForFunction(() => !document.querySelector('#lkgo').disabled, null, { timeout: 5000 }); await shot(one, 'point');
  check('point: agreed, the button names the word', (await one.pg.textContent('#lkgo')) === 'افتح: طيّارة' && (await one.pg.$$('[data-a="12"] .on i')).length === 2);
  await one.pg.click('#lkgo'); await one.pg.waitForTimeout(400); check('point: opening goes to the TV', await until('take 1', 'TAKE [25]'));
  await one.pg.click('#lkstop'); await one.pg.waitForTimeout(400); const first = await ask('take 1'); await one.pg.click('#lkstop'); await one.pg.waitForTimeout(400);
  check('stop: one tap only asks, the second ends the turn', first === 'TAKE []' && await until('take 1', 'TAKE [26]'), first);
  // ---- small phones, the simple look, a phone that comes back
  for (const [w, hh] of [[390, 780], [360, 640], [320, 568], [844, 390]]) {
    for (const p of [cap, one, two]) await p.pg.setViewportSize({ width: w, height: hh }); await cap.pg.waitForTimeout(200); key(0, NUM, {}); point(1, X({ me: 12, m: all, go: 1, e: 1 })); point(2, X({ ltr: 1, me: 12, m: all, go: 1, e: 1 })); await cap.pg.waitForTimeout(1300);
    const v = [await size(cap.pg), await size(one.pg), await size(two.pg)]; check(`sizes at ${w}: every tap big enough, every word whole, nothing wider than the phone`, v.every(good), JSON.stringify(v));
    if (w === 320) { await shot(cap, 'key-320'); await shot(two, 'point-320'); }
  }
  for (const p of [cap, one, two]) await p.pg.setViewportSize({ width: 390, height: 780 });
  await cap.pg.waitForFunction(() => innerHeight === 780 && document.documentElement.scrollHeight <= innerHeight, null, { timeout: 5000 }).catch(() => {});   // laid out in its new size; if it never fits, the look below says so
  const edge = await cap.pg.evaluate(() => { const h = getComputedStyle(document.documentElement).backgroundColor, b = getComputedStyle(document.body).backgroundColor; return { h, b, t: document.querySelector('meta[name=theme-color]').content, tall: document.documentElement.scrollHeight - innerHeight }; });
  check('one brown to the very edges: html, body and the browser\'s own bars (R-1296), and no scrolling where it fits', edge.h === 'rgb(84, 53, 33)' && edge.b === edge.h && edge.t.toLowerCase() === '#543521' && edge.tall <= 0, JSON.stringify(edge));
  send('simple 1'); await one.pg.waitForFunction(() => document.documentElement.classList.contains('sm'), null, { timeout: 5000 }); await one.pg.waitForTimeout(300);
  check('simple look: colours instead of faces, the same words and buttons', (await one.pg.$$('.man')).length === 0 && (await one.pg.$$('[data-a="12"] .on i')).length === 2 && (await one.pg.$$('.wc')).length === 25); await shot(one, 'point-simple'); send('simple 0');
  await one.pg.waitForTimeout(1200); await one.pg.reload(); await one.pg.waitForSelector('.wd.p', { timeout: 5000 }); check('leaving and returning: the reloaded phone points on, its word still marked', await one.pg.$eval('[data-a="12"]', b => b.classList.contains('me')) && await until('count', 'COUNT 3'));
  const errs = [cap, one, two].flatMap(p => p.errs); check('no script error on any phone', errs.length === 0, errs.join(' | '));
} catch (e) { check('the run', false, e.message); } finally { await browser.close(); jv.kill(); rmSync(out, { recursive: true, force: true }); }
console.log(failed ? `${failed} failed` : 'all passed'); process.exit(failed ? 1 : 0);
