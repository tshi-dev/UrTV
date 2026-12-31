// «ركلات الترجيح» on the phone (assets/quiz/game.html) in a real browser against the REAL room and server (tests/PhoneRoomTest.java `serve`): the three parts, 1 on the left in both
// languages, one press alone sends nothing, nothing is left of the choice after «جاهز», small phones, a long name and text at 200 %, the simple look, a page from before this game.
//   SHOT=<folder> keeps pictures
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let failed = 0; const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const out = mkdtempSync(path.join(tmpdir(), 'penalty-')), PAGE = path.join(ROOT, 'assets/quiz/game.html'), page = readFileSync(PAGE, 'utf8');
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/PhoneRoomTest.java')], { stdio: 'pipe' });
// a page from before this game: the same one without the line that knows its card (OLD=<file> tries a real one)
const line = "  if (c.kind === 'pick' && c.x && c.x.goal) return goalCard(c, got);\n", old = path.join(out, 'old.html'); check('the page has one line that knows the card', page.split(line).length === 2); writeFileSync(old, page.replace(line, ''));
const serve = async file => {
  const jv = spawn('java', ['-cp', out, 'sa.urtv.screensaver.PhoneRoomTest', 'serve', file, path.join(ROOT, 'assets/art/people.json')]), waiters = []; let buf = '';
  jv.stdout.on('data', d => { buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i); buf = buf.slice(i + 1); const w = waiters.shift(); if (w) w(l); } });
  const ask = l => { const p = new Promise(r => waiters.push(r)); if (l) jv.stdin.write(l + '\n'); return p; }; const port = (await ask()).split(' ')[1]; return { jv, ask, send: l => jv.stdin.write(l + '\n'), url: `http://127.0.0.1:${port}/4321?l=` };
};
const card = (goal, side, q, ar = true) => `picks 0 ~${q}~${ar ? '١,٢,٣' : '1,2,3'}~0,1,2~{"goal":"${goal}","side":${side}}`;
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server', '--no-sandbox'] }), errs = [];
const join = async (s, name, { w = 390, h = 844, l = 'ar' } = {}) => {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 2 }), pg = await ctx.newPage(); pg.on('pageerror', e => errs.push(e.message)); pg.on('request', r => { if (!r.url().startsWith(s.url.split('/4321')[0])) errs.push('outside: ' + r.url()); });
  await pg.goto(s.url + l); await pg.fill('#nm', name); await pg.click('#go'); await pg.waitForSelector('[data-s="lobby"]', { timeout: 5000 }); return pg;
};
const shot = async (pg, n) => { if (process.env.SHOT) { await pg.waitForTimeout(350); await pg.screenshot({ path: path.join(process.env.SHOT, n + '.png') }); } };
const xs = pg => pg.$$eval('.gp', v => v.map(b => { const r = b.getBoundingClientRect(); return [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)]; }));
const fits = pg => pg.evaluate(() => { const W = innerWidth, bad = []; document.querySelectorAll('.gk b,.gp span,.ttl,#kick,.gk .bx,.gp').forEach(e => { const r = e.getBoundingClientRect(); if (r.left < -1 || r.right > W + 1 || e.scrollWidth > e.clientWidth + 2) bad.push(e.className + ' ' + e.textContent.slice(0, 12) + ' ' + [r.left, r.right, e.scrollWidth, e.clientWidth].map(Math.round)); }); return { bad, wide: document.documentElement.scrollWidth > W, high: document.documentElement.scrollHeight - innerHeight }; });
const servers = [];
try {
  const s = await serve(PAGE), o = await serve(process.env.OLD || old), q = await serve(PAGE); servers.push(s, o, q);
  const a = await join(s, 'سعد'), sent = []; a.on('request', r => { if (r.url().includes('/api/answer')) sent.push(r.postData()); });
  s.send('ground 0'); s.send('start'); s.send(card('k', 0, 'وين يوقف الحارس؟')); await a.waitForSelector('[data-s="card-goal"] .gp');
  let p = await xs(a); check('three parts of one size, 1 on the left, 2 in the middle, 3 on the right', p.length === 3 && p[0][0] < p[1][0] && p[1][0] < p[2][0] && new Set(p.map(x => x.slice(1).join())).size === 1 && (await a.$$eval('.gp', v => v.map(b => b.textContent).join(''))) === '١٢٣', JSON.stringify(p));
  check('the name, its colour and the question; «جاهز» waits until a part is chosen', (await a.textContent('.gk b')) === 'سعد' && (await a.textContent('.ttl')) === 'وين يوقف الحارس؟' && await a.isDisabled('#kick')); await shot(a, 'keeper-0');
  const before = JSON.stringify([p, await a.$eval('#kick', e => { const r = e.getBoundingClientRect(); return [r.top, r.height, r.width]; })]);
  await a.click('.gp[data-v="0"]'); await a.waitForTimeout(900); p = await xs(a); const after = JSON.stringify([p, await a.$eval('#kick', e => { const r = e.getBoundingClientRect(); return [r.top, r.height, r.width]; })]);
  check('a tap chooses and sends nothing; nothing changes its size or place', sent.length === 0 && (await a.getAttribute('.gp[data-v="0"]', 'aria-checked')) === 'true' && before === after && (await s.ask('reply 0')).endsWith('-1'), before + after + sent); await shot(a, 'keeper-1');
  await a.click('.gp[data-v="2"]'); check('another tap changes the choice', (await a.$$eval('.gp', v => v.map(b => b.getAttribute('aria-checked')).join())) === 'false,false,true');
  await a.click('#kick'); await a.waitForFunction(() => !document.querySelector('.gp')); const gone = await a.$$eval('.app [aria-checked], .app .gp', v => v.length), told = await s.ask('reply 0');
  check('«جاهز» sends it once, and it goes from the phone too: no part, no number, no picked mark anywhere', told.endsWith(' 2') && sent.length === 1 && gone === 0 && !/[١٢٣]/.test(await a.textContent('.app')), told + ' ' + await a.textContent('.app')); await shot(a, 'sent');
  await a.reload(); await a.waitForSelector('[data-s]:not([data-s="loading"])'); await a.waitForTimeout(600); check('the page opened again shows no choice either: the TV never sends one back', !(await a.$('.app [aria-checked="true"]')) && !(await s.ask('state 0')).includes('"a":'));
  s.send(card('b', 1, 'وين تروح الكرة؟')); await a.waitForFunction(() => /الكرة/.test((document.querySelector('.ttl') || {}).textContent || '')); await a.click('.gp[data-v="2"]'); check('the next card begins with nothing sent; the ball, on the other side\'s colour', !await a.isDisabled('#kick') && await a.$eval('.gk', e => e.className) === 'gk s1'); await shot(a, 'ball-1');
  s.send('simple 1'); await a.waitForFunction(() => document.documentElement.className === 'sm' && !document.querySelector('.gk .man')); let f = await fits(a); check('the simple look: the same card without the character', (await a.$$('.gp')).length === 3 && !f.bad.length && !f.wide, JSON.stringify(f)); await shot(a, 'simple'); s.send('simple 0');

  // small phones, twelve letters, 200 % text, English
  q.send('ground 0'); const l = await join(q, 'Abdulrahmans', { w: 320, h: 568, l: 'en' }); q.send('start'); q.send(card('k', 0, 'Where does the keeper stand?', false)); await l.waitForSelector('.gp'); f = await fits(l);
  check('320 x 568, English, a name of twelve letters: nothing cut, nothing wider than the phone', !f.bad.length && !f.wide, JSON.stringify(f)); p = await xs(l); check('English: 1 is on the left there too, and a part is large enough for a thumb', p[0][0] < p[2][0] && p.every(x => x[2] >= 60 && x[3] >= 120), JSON.stringify(p)); await shot(l, 'en-320');
  for (const [w, h] of [[390, 844], [360, 640], [844, 390]]) { await l.setViewportSize({ width: w, height: h }); await l.waitForTimeout(80); f = await fits(l); check(`${w} x ${h}: nothing cut`, !f.bad.length && !f.wide, JSON.stringify(f)); }
  await l.setViewportSize({ width: 390, height: 844 });
  await l.evaluate(() => { const v = [...document.querySelectorAll('.app *')].filter(e => !e.closest('svg')).map(e => [e, parseFloat(getComputedStyle(e).fontSize)]); v.forEach(([e, s]) => e.style.setProperty('font-size', s * 2 + 'px', 'important')); }); f = await fits(l);
  check('text at 200 %: nothing cut, the page scrolls down and never to the side, «Ready» can be pressed', !f.bad.length && !f.wide, JSON.stringify(f)); await shot(l, 'en-200'); await l.click('.gp[data-v="1"]'); await l.click('#kick'); await l.waitForTimeout(300); check('… and the choice arrives', (await q.ask('reply 0')).endsWith(' 1'));

  // a phone page from before this game (urtv.tv/play keeps its own copy): three ordinary buttons that work
  o.send('ground 0'); const b = await join(o, 'ريم'); o.send('start'); o.send(card('b', 1, 'وين تروح الكرة؟')); await b.waitForSelector('[data-s="card-pick"] .vb'); const v = await b.$$eval('.vb', e => e.map(x => x.textContent + (x.disabled ? '-' : '')).join('|'));
  check('an older page: the question over three plain buttons', v === '١|٢|٣' && (await b.textContent('.app')).includes('وين تروح الكرة؟'), v); await shot(b, 'older-page'); await b.click('.vb[data-i="2"]'); await b.waitForTimeout(400); check('… and its answer counts', (await o.ask('reply 0')).endsWith(' 2'));
  o.send('wait 0 شوفوا التلفزيون'); await b.waitForSelector('[data-s="card-wait"]'); check('… and the TV\'s next card takes the choice off that page too', !(await b.$('.vb')));
  check('no error on any page, no address outside the TV', errs.length === 0, errs.join(' | '));
} catch (e) { check('the test ran to the end', false, e.stack); }
await browser.close(); servers.forEach(s => s.jv.kill()); process.exit(failed ? 1 : 0);
