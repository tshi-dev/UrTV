// The party games' phone page (assets/quiz/game.html) in a real browser against the REAL room and server (tests/PhoneRoomTest.java `serve`, on the loopback):
// join with a character, the lobby, a secret card seen by its own phone only, a vote, an actor's buttons, a hand of dominoes and its two ends, the word under the finger,
// the vote by faces, the simple look switched on the TV, the phone reloaded into the same seat.
//
//   NODE_PATH=$(npm root -g) CHROMIUM=/opt/pw-browsers/chromium node tests/game_phone_page.test.mjs
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { drawn } from './people_files.mjs';
import { mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };

const out = mkdtempSync(path.join(tmpdir(), 'gamephone-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/PhoneRoomTest.java')], { stdio: 'pipe' });
const jv = spawn('java', ['-cp', out, 'sa.urtv.screensaver.PhoneRoomTest', 'serve', path.join(ROOT, 'assets/quiz/game.html'), path.join(ROOT, 'assets/art/people.json')]);
let buf = '';
const waiters = [];
jv.stdout.on('data', d => { buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i); buf = buf.slice(i + 1); const w = waiters.shift(); if (w) w(l); } });
const nextLine = () => new Promise(r => waiters.push(r));
const send = l => jv.stdin.write(l + '\n');
const ask = async l => { const p = nextLine(); send(l); return p; };
const port = (await nextLine()).split(' ')[1];

const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server'] });   // the loopback is never behind a proxy
const url = `http://127.0.0.1:${port}/4321?l=ar`;
const inEnglish = url.replace('?l=ar', '?l=en');
const phone = async (name, who, wait = true) => {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 780 } });
  const pg = await ctx.newPage();
  const errs = [];
  pg.on('pageerror', e => errs.push(e.message));
  await pg.goto(url);
  pg.on('request', r => { if (!r.url().startsWith(`http://127.0.0.1:${port}/`)) errs.push('outside: ' + r.url()); });
  await pg.fill('#nm', name);
  if (who) await pg.click(`.pc[data-v="${who}"]`);
  await pg.click('#go');
  if (wait) await pg.waitForSelector('[data-s="lobby"]', { timeout: 5000 });
  return { pg, errs };
};
try {
  { const ctx = await browser.newContext({ viewport: { width: 390, height: 780 } }), pg = await ctx.newPage(); const name = async u => { await pg.goto(u); await pg.waitForSelector('.ttl', { timeout: 5000 }); return pg.textContent('.ttl'); };
    send('simple 1'); await ask('count'); const en = await name(inEnglish), ar = await name(url); send('simple 0'); await ask('count');   // the simple look's form has the name on top
    check('language: the game\'s name over the join form is in the phone\'s language', en === 'Dominoes' && ar === 'دومينو', en + ' / ' + ar); await ctx.close(); }
  const speaks = async (locale, q) => { const ctx = await browser.newContext({ locale }), pg = await ctx.newPage(); await pg.goto(url.replace('?l=ar', q)); const l = await pg.evaluate(() => document.documentElement.lang); await ctx.close(); return l; };
  const said = [await speaks('en-GB', ''), await speaks('ar-SA', ''), await speaks('ar-SA', '?tv=en'), await speaks('en-US', '?tv=en'), await speaks('fr-FR', '?tv=en'), await speaks('fr-FR', '')].join();
  check('language: the page is in the phone\'s language whatever the TV\'s is (the code beside an English TV too); a phone in neither reads the TV\'s', said === 'en,ar,ar,en,en,ar', said);
  const a = await phone('Sara', 'reem'), b = await phone('Omar', 'reem', false);
  // two people on the same character: the second one is told, and the taken one is off
  await b.pg.waitForFunction(() => document.querySelector('.oops') && document.querySelector('.oops').textContent, null, { timeout: 5000 });
  check('join: all 40 characters are offered; one that is taken says so and is off, and another one is chosen already', (await b.pg.$$('.pc')).length === 40 && await b.pg.$eval('.pc[data-v="reem"]', x => x.disabled) && (await b.pg.$eval('.pc[aria-checked="true"]', x => x.dataset.v)) !== 'reem' && (await b.pg.inputValue('#nm')) === 'Omar');
  const ids = await b.pg.evaluate(() => { const v = [...document.querySelectorAll('svg [id]')].map(e => e.id); const used = [...document.querySelectorAll('svg *')].flatMap(e => [...e.attributes].map(a => (a.value.match(/^url\(#(.+)\)$/) || [])[1]).filter(Boolean)); return { n: v.length, u: new Set(v).size, lost: used.filter(x => !v.includes(x)).length }; });
  check('join: every pattern and gradient id is there once on the page, and every one that is used exists', ids.n > 0 && ids.n === ids.u && ids.lost === 0, JSON.stringify(ids));
  await b.pg.click('.pc[data-v="qattu"]'); const none = await b.pg.isVisible('#tones'); await b.pg.click('.pc[data-v="fahd"]');
  const big = async () => { await b.pg.waitForFunction(() => { const c = document.querySelector('.big1 .man'); return c && c.dataset.on; }, null, { timeout: 8000 }); return b.pg.$eval('.big1 .man', c => {
    const W = c.width, H = c.height, d = c.getContext('2d').getImageData(0, 0, W, H).data, mean = (x0, y0, x1, y1) => { const v = [0, 0, 0]; let n = 0; for (let y = Math.round(y0 * H); y < y1 * H; y++) for (let x = Math.round(x0 * W); x < x1 * W; x++, n++) for (let k = 0; k < 3; k++) v[k] += d[4 * (y * W + x) + k]; return v.map(z => Math.round(z / n)); }; return { id: c.dataset.p, face: mean(.4, .28, .6, .42), cloth: mean(.45, .9, .55, .99) }; }); };
  const own = await big(); await b.pg.click('.tn[data-v="5"]'); const deep = await big(), sum = v => v[0] + v[1] + v[2], far = (x, y) => Math.max(...x.map((v, i) => Math.abs(v - y[i])));
  check('skin tone: seven to choose from (the first is the character\'s own) and none for the cat; a tap changes the big picture at once', !none && (await b.pg.$$('.tn')).length === 7 && sum(deep.face) < sum(own.face) - 90 && far(own.cloth, deep.cloth) < 6 && deep.id === 'fahd.5' && (await b.pg.$$('.tn[aria-checked="true"]')).length === 1, JSON.stringify([own, deep]));
  if (process.env.SHOT) { await b.pg.waitForTimeout(300); await b.pg.screenshot({ path: process.env.SHOT }); }
  await b.pg.click('#go'); await b.pg.waitForSelector('[data-s="lobby"]', { timeout: 5000 }); await b.pg.waitForSelector('.big1 .man');
  check('skin tone: it is in the lobby after joining, and the phone keeps it for the next game', (await b.pg.getAttribute('.big1 .man', 'data-p')) === 'fahd.5' && JSON.parse(await b.pg.evaluate(() => localStorage.getItem('urtv.quiz.me'))).s === 5);
  check('join: two phones reach the lobby and are two seats, each with its character', (await ask('count')) === 'COUNT 2' && (await ask('person 0')).startsWith('PERSON reem') && (await ask('person 1')).startsWith('PERSON fahd'));
  await a.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('٢'), null, { timeout: 5000 });
  check('lobby: the phone says it is in, with the number of players', true);
  send('start'); send('secret 0 وردة'); send('wait 1 انتظر');
  await a.pg.waitForSelector('[data-s="card-secret"]', { timeout: 5000 });
  check('secret: the first phone shows its word', (await a.pg.textContent('.secret')) === 'وردة');
  await b.pg.waitForSelector('[data-s="card-wait"]', { timeout: 5000 });
  check('secret: the other phone never gets the word', !(await b.pg.textContent('.app')).includes('وردة'));
  await a.pg.click('#seen');
  await a.pg.waitForSelector('.msg', { timeout: 5000 });
  check('secret: «شفتها» reaches the TV as answer 0', (await ask('reply 0')) === 'REPLY 0');
  send('vote 0'); send('vote 1');
  await a.pg.waitForSelector('.vb', { timeout: 5000 });
  const dis = await a.pg.$$eval('.vb', xs => xs.map(x => x.disabled));
  check('vote: the names and «ما أدري»; your own name cannot be picked', dis.length === 3 && dis[0] === true && dis[1] === false && dis[2] === false, JSON.stringify(dis));
  await a.pg.click('.vb[data-i="1"]');
  await a.pg.waitForSelector('.vb.pick', { timeout: 5000 });
  check('vote: the tap is the TV\'s answer and the choice stays marked', (await ask('reply 0')) === 'REPLY 1');
  send('act 0 قلم');
  await a.pg.waitForSelector('[data-s="card-act"]', { timeout: 5000 });
  check('act: the word and the three buttons', (await a.pg.textContent('.actw')) === 'قلم' && (await a.pg.$$('button[data-a]')).length === 3);
  await a.pg.click('button[data-a="0"]');
  await a.pg.click('button[data-a="1"]');
  await a.pg.waitForTimeout(400);
  check('act: صح then تخطّي arrive in order', (await ask('take 0')) === 'TAKE [0, 1]');
  send('pick 0');
  await a.pg.waitForSelector('[data-s="card-pick"]', { timeout: 5000 });
  const pdis = await a.pg.$$eval('.vb', xs => xs.map(x => x.disabled));
  check('pick: the choices are buttons, the ones the card does not offer are off', pdis.length === 3 && !pdis[0] && pdis[1] && !pdis[2], JSON.stringify(pdis));
  await a.pg.waitForTimeout(1100);
  await a.pg.click('.vb[data-i="2"]');
  await a.pg.waitForSelector('.vb.pick', { timeout: 5000 });
  check('pick: the tap is the TV\'s answer', (await ask('reply 0')) === 'REPLY 2');
  send('text 0 one,two');
  await a.pg.waitForSelector('[data-s="card-text"]', { timeout: 5000 });
  const ins = await a.pg.$$('input[data-f]');
  await ins[0].fill('وردة');
  await ins[1].fill('نخلة');
  await a.pg.waitForTimeout(1100);   // the room allows 5 answers a second per phone
  await a.pg.click('#sendtext');
  await a.pg.waitForSelector('.msg', { timeout: 5000 });
  const got = await ask('typed 0'); check('text: two fields typed on the phone arrive as one post, cleaned', ins.length === 2 && got === 'TYPED وردة|نخلة', ins.length + ' ' + got);
  send('order 0');
  await a.pg.waitForSelector('[data-s="card-order"]', { timeout: 5000 });
  check('order: the things are buttons, send is off until all are chosen', (await a.pg.$$('.vb')).length === 3 && await a.pg.$eval('#ordsend', x => x.disabled));
  await a.pg.click('.vb[data-i="2"]'); await a.pg.click('.vb[data-i="0"]'); await a.pg.click('#ordundo'); await a.pg.click('.vb[data-i="1"]'); await a.pg.click('.vb[data-i="0"]');
  check('order: tapped things are numbered, undo takes the last one back, send is on when all three are chosen', !(await a.pg.$eval('#ordsend', x => x.disabled)));
  await a.pg.click('#ordsend');
  await a.pg.waitForSelector('.msg', { timeout: 5000 });
  check('order: the order arrives as one post 2,1,0', (await ask('typed 0')).startsWith('TYPED 2,1,0'));
  // ---- every plain card in the new look: big taps, readable words, the ground of the game on the TV
  const size0 = p => p.evaluate(() => ({ tap: [...document.querySelectorAll('button:not([disabled])')].map(e => e.getBoundingClientRect()).filter(r => r.width < 48 || r.height < 48).length, text: [...document.querySelectorAll('.app *')].filter(e => [...e.childNodes].some(n => n.nodeType === 3 && n.data.trim()) && !e.closest('svg') && parseFloat(getComputedStyle(e).fontSize) < 16).length, wide: document.documentElement.scrollWidth > innerWidth }));
  const shot = async n => { if (process.env.SHOTS) { await a.pg.waitForTimeout(150); await a.pg.screenshot({ path: `${process.env.SHOTS}/card-${n}.png` }); } };
  send('ground');
  for (const [cmd, sel, n] of [['secret 0 وردة', '.secret', 'secret'], ['act 0 فراشة', '.actw', 'act'], ['pick 0', '.vb', 'pick'], ['text 0 حيوان,نبات,جماد,بلاد', '#sendtext', 'text'], ['order 0', '#ordsend', 'order'], ['vote 0', '.vb', 'vote'], ['wait 0 اختاروا حرفًا من الخلية', '.msg', 'wait']]) {
    send(cmd); await a.pg.waitForSelector(`[data-s="card-${n}"]`, { timeout: 5000 }); await a.pg.waitForSelector(sel);
    for (const w of [390, 320]) { await a.pg.setViewportSize({ width: w, height: w === 390 ? 780 : 568 }); const s = await size0(a.pg); check(`${n} at ${w}: taps 48 px or more, words 16 px or more, nothing wider than the phone`, s.tap === 0 && s.text === 0 && !s.wide, JSON.stringify(s)); }
    await a.pg.setViewportSize({ width: 390, height: 780 }); await shot(n);
  }
  check('the ground is the one the TV has in this game', (await a.pg.evaluate(() => getComputedStyle(document.body, '::before').backgroundImage)).includes('rgb(12, 62, 46)'));
  // ---- «خمّن الكلمة»: one line for everyone
  const KX = o => JSON.stringify({ l: '', k: '0'.repeat(31), r: [['كتابة', '31211']], m: '', ...o });
  send('keys 0 ' + KX({})); send('keys 1 ' + KX({})); await a.pg.waitForSelector('#kb'); await b.pg.waitForSelector('#kb');
  check('keys: all 31 letters, «إدخال» and «حذف» on both phones', (await a.pg.$$('#kb button')).length === 33 && (await b.pg.$$('#kb button')).length === 33);
  await a.pg.waitForTimeout(1100); for (const k of [21, 2, 0]) { await a.pg.click(`#kb button[data-a="${k}"]`); await a.pg.waitForTimeout(90); }
  await a.pg.waitForTimeout(300); check('keys: the taps reach the TV in their order, on one card', (await ask('take 0')) === 'TAKE [21, 2, 0]');
  send('more 0 ' + KX({ l: 'كتا', k: '1'.repeat(8) + '2'.repeat(4) + '3'.repeat(4) + '0'.repeat(15) })); send('more 1 ' + KX({ l: 'كتا' }));
  await b.pg.waitForFunction(() => document.querySelector('.rw.me').textContent === 'كتا', null, { timeout: 5000 }); check('keys: the letters of one phone stand on the other one too', true);
  await b.pg.click('#kb button[data-a="32"]'); await b.pg.waitForTimeout(300); check('keys: the other phone deletes in the same line', (await ask('take 1')) === 'TAKE [32]');
  for (const w of [390, 360, 320]) { await a.pg.setViewportSize({ width: w, height: w === 320 ? 568 : 780 }); const s = await size0(a.pg); check(`keys at ${w}: every key 48 px or more, nothing wider than the phone, «إدخال» is on the screen`, s.tap === 0 && s.text === 0 && !s.wide && await a.pg.evaluate(() => document.querySelector('#kb button[data-a="31"]').getBoundingClientRect().bottom <= innerHeight), JSON.stringify(s)); if (w !== 360) await shot('keys-' + w); }
  await a.pg.setViewportSize({ width: 390, height: 780 }); send('more 0 ' + KX({ l: 'كتاثج', m: 'مو في قائمة الكلمات، إدخال مرة ثانية إذا أنت متأكد' })); await a.pg.waitForSelector('.oops'); await shot('keys-note');
  // ---- the whole domino hand
  const small = p => p.evaluate(() => ({ tap: [...document.querySelectorAll('button:not([disabled]),[role=button]')].map(e => e.getBoundingClientRect()).filter(r => r.width < 48 || r.height < 48).length,
    text: [...document.querySelectorAll('.app *')].filter(e => [...e.childNodes].some(n => n.nodeType === 3 && n.data.trim()) && !e.closest('svg') && parseFloat(getComputedStyle(e).fontSize) < 16).length, wide: document.documentElement.scrollWidth > innerWidth }));
  const good = s => s.tap === 0 && s.text === 0 && !s.wide;
  const X = o => JSON.stringify(o);
  await a.pg.waitForTimeout(1100);
  send('tiles 0 دورك~~~0,5,6,12~' + X({ w: 'reem', f: 'n', k: 1, on: 1, l: 6, r: 3, h: [[6, 6, 4], [3, 6, 3], [1, 1, 0], [3, 5, 2]] }));
  send('tiles 1 دور Sara~~~~' + X({ w: 'reem', f: 't', k: 1, on: 0, l: 6, r: 3, h: [[2, 2, 0], [4, 5, 0]] }));
  await a.pg.waitForSelector('#hand .tl', { timeout: 5000 }); await b.pg.waitForSelector('#hand .tl', { timeout: 5000 });
  const st = await a.pg.$$eval('#hand .tl', xs => xs.map(x => [x.classList.contains('up'), x.disabled]));
  check('tiles: the whole hand is there, the ones that fit light up and the others are off', JSON.stringify(st) === '[[true,false],[true,false],[false,true],[true,false]]', JSON.stringify(st));
  check('tiles: a waiting phone keeps its tiles in front of it, none can be tapped', (await b.pg.$$eval('#hand .tl', xs => xs.length === 2 && xs.every(x => x.disabled))));
  const other = await ask('state 1'), page1 = await b.pg.evaluate(() => document.documentElement.outerHTML);
  check('tiles: what the TV sends the other phone holds none of this hand', !other.includes('[6,6') && !other.includes('[3,6') && !other.includes('[3,5') && !page1.includes('"[6,6'));
  let s1 = await small(a.pg); check('tiles: every tap is 48 px or more, words 16 px or more, nothing is wider than the phone', good(s1), JSON.stringify(s1));
  await a.pg.click('#hand .tl[data-i="1"]'); await a.pg.waitForSelector('.endb', { timeout: 5000 });
  check('tiles: a tile that fits both ends asks which, and nothing is sent yet', (await a.pg.$$('.endb')).length === 2 && (await ask('reply 0')) === 'REPLY -1');
  s1 = await small(a.pg); check('tiles: the question about the ends has the same sizes', good(s1), JSON.stringify(s1));
  await a.pg.click('#backt'); check('tiles: back from the question to the hand', (await a.pg.$$('#hand .tl')).length === 4);
  await a.pg.click('#hand .tl[data-i="1"]'); await a.pg.dblclick('.endb[data-e="2"]').catch(() => {});
  await a.pg.waitForTimeout(400); check('tiles: the end that was tapped is the answer, once, also on a double tap', (await ask('take 0')) === 'TAKE [6]');
  // ---- asleep, the Wi-Fi gone, and back
  await a.pg.context().setOffline(true); await a.pg.waitForFunction(() => getComputedStyle(document.getElementById('net')).display === 'block', null, { timeout: 20000 });
  check('net: the phone says that the connection is lost', true);
  send('tiles 0 دورك~~~1000~' + X({ w: 'reem', f: 'n', k: 1, on: 1, l: 6, r: 3, b: 'سحب', h: [[1, 1, 0]] }));
  await a.pg.context().setOffline(false); await a.pg.waitForSelector('#press', { timeout: 10000 });
  check('net: back on the Wi-Fi it is in the same seat with the card of now', (await ask('count')) === 'COUNT 2' && (await a.pg.textContent('#press')) === 'سحب');
  await a.pg.reload(); await a.pg.waitForSelector('#press', { timeout: 10000 });
  check('rejoin: the page opened again is in the same seat, with no name to type', (await ask('count')) === 'COUNT 2' && (await a.pg.$$('#hand .tl')).length === 1);
  await a.pg.click('#press'); await a.pg.waitForTimeout(400); check('tiles: «سحب» is its own answer', (await ask('reply 0')) === 'REPLY 1000');
  // ---- the word under the finger
  send('hold 0 Sara~برتقالة~~~' + X({ s: 'لا تبيّن!' })); send('hold 1 Omar~أنت اللي مو معنا~~~' + X({ s: 'لا تبيّن!' }));
  await a.pg.waitForSelector('#pad', { timeout: 5000 }); await b.pg.waitForSelector('#pad', { timeout: 5000 });
  const has = p => p.evaluate(() => document.documentElement.outerHTML.includes('برتقالة'));
  check('hold: the word is nowhere in the page until the finger holds the box, and «شفتها» is off', !(await has(a.pg)) && await a.pg.$eval('#seen', x => x.disabled));
  const box = await (await a.pg.$('#pad')).boundingBox(); await a.pg.mouse.move(box.x + 60, box.y + 60); await a.pg.mouse.down();
  check('hold: under the finger the word shows', await has(a.pg) && (await a.pg.textContent('#pad .w')) === 'برتقالة');
  s1 = await small(a.pg); check('hold: the sizes hold here too', good(s1), JSON.stringify(s1));
  { const bx = await (await b.pg.$('#pad')).boundingBox(); await b.pg.mouse.move(bx.x + 60, bx.y + 60); await b.pg.mouse.down();
    const look = p => p.evaluate(() => { const o = [document.body, document.getElementById('pad'), ...document.querySelectorAll('#pad *')].map(e => { const s = getComputedStyle(e); return [e.className, s.backgroundColor, s.backgroundImage, s.color, s.fontSize, s.boxShadow, e.className === "w" ? Math.round(e.getBoundingClientRect().height) : 0].join('|'); }); o.push(document.querySelector('#pad .q').textContent, Math.round(document.getElementById('pad').getBoundingClientRect().height)); return JSON.stringify(o); });
    const la = await look(a.pg), lb = await look(b.pg); check('hold: a glance tells nothing: the outsider\'s open card has the same colours, sizes and line as everyone\'s', la === lb, la + ' / ' + lb); await b.pg.mouse.up(); }
  await a.pg.mouse.up(); check('hold: the finger lifts and the word is gone from the page', !(await has(a.pg)) && !(await a.pg.$eval('#seen', x => x.disabled)));
  await a.pg.mouse.down(); await a.pg.evaluate(() => window.dispatchEvent(new Event('blur'))); check('hold: the phone asleep or another app in front hides it too', !(await has(a.pg))); await a.pg.mouse.up();
  check('hold: the other phone never has the word, and this one never learns who is out', !(await has(b.pg)) && !(await ask('state 1')).includes('برتقالة'));
  await a.pg.click('#seen'); await a.pg.waitForTimeout(400); check('hold: «شفتها» reaches the TV', (await ask('reply 0')) === 'REPLY 0');
  // ---- the talk: buttons with their own words, the own word still under the finger
  await a.pg.waitForTimeout(1100);
  send('say 0 اسأل Omar~بصوت عالي~وين تلقاه؟,تحبه؟,خلصنا~10,13,9~' + X({ w: 'fahd', f: 'n', k: 2, gr: 'brick', my: { t: 'برتقالة', o: 0 } }));
  await a.pg.waitForSelector('[data-a="13"]', { timeout: 5000 });
  check('say: the questions and «خلصنا» are buttons and the own word is only a box to hold', (await a.pg.$$('[data-a]')).length === 3 && !(await has(a.pg)) && !!(await a.pg.$('#pad')));
  s1 = await small(a.pg); check('say: the sizes hold here too', good(s1), JSON.stringify(s1));
  await a.pg.click('[data-a="13"]'); await a.pg.waitForTimeout(400); check('say: a question\'s own number is the answer', (await ask('reply 0')) === 'REPLY 13');
  // ---- «واحد مو معنا»: the box of the own word is the same for the one outside, closed and open, on every size of phone and in both languages
  for (const [w, hh] of [[320, 568], [360, 640], [390, 780], [430, 932], [780, 360]]) for (const [word, out] of [['قلم', 'أنت اللي مو معنا'], ['Pen', 'You are the odd one'], ['فرشاة أسنان كهربائية', 'أنت اللي مو معنا']]) {
    await a.pg.setViewportSize({ width: w, height: hh }); await b.pg.setViewportSize({ width: w, height: hh });
    const at = p => p.evaluate(() => { const r = e => { const x = e.getBoundingClientRect(); return [x.x, x.y, x.width, x.height].map(Math.round).join(); }; return [r(document.getElementById('pad')), r(document.getElementById('leave')), document.documentElement.scrollHeight].join(' '); });
    const press = async p => { const r = await (await p.$('#pad')).boundingBox(); await p.mouse.move(r.x + 40, r.y + 30); await p.mouse.down(); };
    for (const kind of ['hold', 'say']) {
      const x = my => kind === 'hold' ? 'Sara~' + my + '~~~' + X({ s: 'لا تبيّن!' }) : 'اسمعوا الجواب زين~x~~~' + X({ w: 'fahd', f: 'n', k: 2, gr: 'brick', my: { t: my } });
      send(kind + ' 0 ' + x(word)); send(kind + ' 1 ' + x(out)); for (const p of [a.pg, b.pg]) await p.waitForFunction(k => document.querySelector('[data-s="card-' + k + '"]') && document.getElementById('pad') && !document.querySelector('#pad .w'), kind, { timeout: 5000 }); await a.pg.waitForTimeout(700);
      const shut = [await at(a.pg), await at(b.pg)]; await press(a.pg); await press(b.pg); const open = [await at(a.pg), await at(b.pg)];
      const whole = await b.pg.$eval('#pad .w', e => e.scrollWidth <= e.clientWidth + 1); await a.pg.mouse.up(); await b.pg.mouse.up();
      check(`one box: ${kind} ${w}x${hh} «${word}»: nothing moves under the finger, for anyone`, new Set(shut.concat(open)).size === 1 && whole, shut.concat(open).join(' / '));
    }
  }
  await a.pg.setViewportSize({ width: 390, height: 780 }); await b.pg.setViewportSize({ width: 390, height: 780 });
  // ---- «من القارئ؟»: four names; what was chosen stays lit until the answer comes, and can not be changed
  await a.pg.waitForTimeout(1100);
  send('say 0 من القارئ؟~~سعود الشريم,ماهر المعيقلي,ياسر الدوسري,مشاري العفاسي~0,1,2,3~' + X({ w: 'reem', f: 'n', k: 0, gr: 'felt', pk: 1 })); await a.pg.waitForFunction(() => document.querySelectorAll('[data-a]').length === 4, null, { timeout: 5000 });
  s1 = await small(a.pg); check('pick: four names, none lit, the sizes hold', good(s1) && (await a.pg.$$('.go2.on')).length === 0, JSON.stringify(s1));
  await a.pg.click('[data-a="1"]'); await a.pg.waitForSelector('.go2.on', { timeout: 5000 });
  check('pick: the one that was chosen stays lit, all four are off, and it went to the TV', (await ask('reply 0')) === 'REPLY 1' && (await a.pg.$$('.go2.on')).length === 1 && await a.pg.$eval('.go2.on', x => x.dataset.a === '1' && x.disabled && x.getAttribute('aria-pressed') === 'true') && (await a.pg.$$('.go2[data-a][disabled]')).length === 4);
  // ---- the vote by faces
  await a.pg.waitForTimeout(1100);
  send('faces 0 ~مين اللي مو معنا؟~Sara,Omar~~' + X({ who: ['reem', 'fahd'], ks: [1, 2] })); await a.pg.waitForSelector('.fc', { timeout: 5000 });
  check('faces: everyone but yourself, and nothing is sent before «صوّت»', (await a.pg.$$('.fc')).length === 1 && await a.pg.$eval('#vote', x => x.disabled));
  await a.pg.click('.fc[data-v="1"]'); check('faces: a tap marks a face only', (await ask('reply 0')) === 'REPLY -1' && !(await a.pg.$eval('#vote', x => x.disabled)));
  await a.pg.click('#vote'); await a.pg.waitForTimeout(400); check('faces: «صوّت» sends it', (await ask('reply 0')) === 'REPLY 1');
  // ---- «الذيب بيننا»: two roles, one look. Everything on the page is compared (place, size, colour, letters' size), only the words may differ, and those only under the finger
  const glance = p => p.evaluate(() => [...document.querySelectorAll('body, .app *')].filter(e => !e.closest('svg') || e.tagName === 'svg').map(e => { const s = getComputedStyle(e), r = e.getBoundingClientRect(); return [e.tagName, e.className.baseVal === undefined ? e.className : '', Math.round(r.x), Math.round(r.y), Math.round(r.width), Math.round(r.height), s.color, s.backgroundColor, s.backgroundImage, s.fontSize, s.opacity, !!e.disabled].join('|'); }));
  const same = async what => { const x = await glance(a.pg), y = await glance(b.pg), i = x.findIndex((v, k) => v !== y[k]); check('two roles: ' + what, x.length === y.length && i < 0, i + ': ' + x[i] + ' / ' + y[i]); };
  const down = async p => { const r = await (await p.$('#pad')).boundingBox(); await p.mouse.move(r.x + 60, r.y + 40); await p.mouse.down(); };
  const both = async f => { await f(a.pg); await f(b.pg); };
  const role = (t, n, more) => 'hold %~' + t + '~~~' + X({ s: 'لا تبيّن!', n, h: 'اضغط مطوّلًا وشوف دورك', b: 'شفته', d: 'تمام، ننتظر الباقين', l: 'ارفع إصبعك ويختفي', o: 0, gr: 'night', ...more });
  const to = (s, l) => send(l.replace(' %', ' ' + s + ' '));
  const roles = { wolf: ['أنت الذيب', 'كل ليلة تاخذ واحد من القرية'], pack: ['أنت ذيب', 'معك: عبدالرحمن، عبدالعزيز'], guard: ['أنت الحارس', 'كل ليلة تحمي واحد من الذيب'], tracker: ['أنت قصّاص الأثر', 'كل ليلة تسأل عن واحد: ذيب ولا لا؟'], villager: ['أنت من أهل القرية', 'اعرف مين الذيب بالسوالف'] };
  await a.pg.waitForTimeout(1100);
  for (const [x, y] of [['wolf', 'villager'], ['guard', 'tracker'], ['pack', 'villager']]) {
    to(0, role(...roles[x])); to(1, role(...roles[y])); await both(p => p.waitForSelector('[data-s="card-role"] #seen[disabled]', { timeout: 5000 })); await a.pg.waitForTimeout(600);
    await same(`${x} and ${y}, the closed card`); check(`two roles: ${x}: nothing of the role is in the page while no finger holds it`, !(await a.pg.content()).includes(roles[x][0]));
    await both(down); check(`two roles: ${x}: under the finger the role and its line, each whole on one line`, (await a.pg.textContent('#pad .w')) === roles[x][0] && await a.pg.evaluate(() => [...document.querySelectorAll('#pad .w, #pad .n')].every(e => e.scrollWidth <= e.clientWidth)));
    await same(`${x} and ${y}, under the finger`); await both(p => p.mouse.up()); await same(`${x} and ${y}, the finger lifted`);
  }
  s1 = await small(a.pg); check('role: the sizes hold here too', good(s1), JSON.stringify(s1));
  const pick = (acts, my) => 'picks %~اختر واحد الليلة~' + (acts[1] === 0 ? 'أنا,Omar' : 'Sara,أنا') + '~' + acts.join(',') + '~' + X({ who: ['reem', 'fahd'], ks: [1, 2], b: 'تم', h: 'اضغط مطوّلًا لو نسيت دورك', my: { t: my[0], n: my[1] }, gr: 'night' });
  to(0, pick([1, 0], roles.wolf)); to(1, pick([0, 1], roles.villager)); await both(p => p.waitForSelector('[data-s="card-pick"] .fc', { timeout: 5000 })); await a.pg.waitForTimeout(600);
  check('night: everyone else with their face and yourself last as «أنا»; «تم» waits for a choice', (await a.pg.$$eval('.fc', xs => xs.map(x => x.textContent).join())) === 'Omar,أنا' && await a.pg.$eval('#vote', x => x.disabled));
  await same('the night\'s card of a wolf and of a villager'); await both(down); check('night: the role is there again under the finger', (await a.pg.textContent('#pad .w')) === roles.wolf[0]); await same('the night\'s card with the finger on the role'); await both(p => p.mouse.up());
  await both(p => p.click('.fc >> nth=0')); await same('a face chosen'); check('night: nothing is sent before «تم»', (await ask('reply 0')) === 'REPLY -1');
  s1 = await small(a.pg); check('night: the sizes hold here too', good(s1), JSON.stringify(s1));
  await both(p => p.click('#vote')); await a.pg.waitForTimeout(400); check('night: the answer is the seat', (await ask('reply 0')) === 'REPLY 1' && (await ask('reply 1')) === 'REPLY 0'); await same('the choice sent');
  const answer = { h: 'اضغط مطوّلًا وشوف اختيارك', b: 'أغيّر اختياري', d: 'لحظة', o: 1 };
  to(0, role('ما ينفع الليلة', 'ذيب معك، غيّر اختيارك', answer)); to(1, role('اخترت Sara', 'تقدر تغيّره قبل الصباح', answer)); await both(p => p.waitForSelector('[data-s="card-role"] #seen:not([disabled])', { timeout: 5000 })); await a.pg.waitForTimeout(600);
  await same('a refused choice and a good one, closed'); await both(down); await same('a refused choice and a good one, under the finger'); await both(p => p.mouse.up());
  await a.pg.waitForTimeout(700); await both(p => p.click('#seen')); await a.pg.waitForTimeout(400); check('night: «أغيّر اختياري» needs no look first and reaches the TV', (await ask('reply 0')) === 'REPLY 0');
  // ---- R-799: one phone in English and one in Arabic at the same table
  await b.pg.goto(inEnglish); send('both 0 دورك يا Sara~Your turn, Sara~اضغط حجر مضوّي~Tap a lit tile~كمّل~Go on'); send('both 1 دور Sara~Sara is playing~أحجارك قدامك~Your tiles are in front of you~كمّل~Go on');
  await both(p => p.waitForSelector('[data-a="3"]', { timeout: 5000 })); await b.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('Sara is playing'), null, { timeout: 5000 });
  const words = await b.pg.textContent('.app'), arWords = await a.pg.textContent('.app');
  check('language: at the same table the phone in English reads English only and the one in Arabic Arabic only', words.includes('Your tiles are in front of you') && words.includes('Go on') && !/[\u0600-\u06FF\uE000-\uE002]/.test(words) && arWords.includes('اضغط حجر مضوّي') && !/Tap|Go on|[\uE000-\uE002]/.test(arWords), words + ' / ' + arWords);
  await b.pg.goto(url); await b.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('أحجارك قدامك'), null, { timeout: 5000 });
  check('language: the same phone in Arabic again gets the Arabic words of the same card', true);
  // ---- R-1353: the first press, and whose turn it is
  send('buzz 0'); await both(p => p.waitForFunction(() => document.querySelector('.app').textContent.includes('مين يعرف؟'), null, { timeout: 5000 })); await b.pg.click('[data-a="3"]'); await b.pg.waitForTimeout(300); await a.pg.click('[data-a="3"]'); await a.pg.waitForTimeout(300);
  const who1 = await ask('first'); check('first press: the later one changes nothing', who1 === 'FIRST 1', who1 + ' ' + await ask('reply 0') + ' ' + await ask('reply 1'));
  send('turn 1'); const turnPage = p => p.evaluate(() => ({ lit: document.body.className.includes('b-mine') || !!document.querySelector('.b-mine'), t: document.querySelector('.app').textContent, n: [...document.querySelectorAll('.app button')].filter(x => x.getBoundingClientRect().height > 0 && !x.disabled && x.dataset.a !== undefined).length }));
  await b.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('جاوب بصوت عالي'), null, { timeout: 5000 }); await a.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('الجواب عند'), null, { timeout: 5000 });
  let mine = await turnPage(b.pg), rest = await turnPage(a.pg);
  check('turn: the phone of the first one is lit as a whole; the other names them, is not lit and has no button', mine.lit && !rest.lit && rest.t.includes('Omar') && mine.n === 0 && rest.n === 0, JSON.stringify([mine, rest]));
  await a.pg.reload(); await a.pg.waitForFunction(() => document.querySelector('.app').textContent.includes('الجواب عند'), null, { timeout: 5000 }); rest = await turnPage(a.pg);
  check('turn: a reload gives the same closed page, never a second try', !rest.lit && rest.t.includes('Omar') && rest.n === 0, JSON.stringify(rest));
  // ---- «الشكل البسيط» switched on the TV while the phones are in
  send('say 0 دورك~x~كمّل~1~' + X({ w: 'fahd', f: 'n', k: 2, gr: 'felt' })); await a.pg.waitForSelector('[data-a="1"]', { timeout: 5000 });
  const full = (await a.pg.$$('.big1 .man')).length; send('simple 1'); await a.pg.waitForFunction(() => document.documentElement.className === 'sm', null, { timeout: 5000 });
  const plain = await a.pg.evaluate(() => [...document.querySelectorAll('.big1 .man, .big1 svg')].filter(e => e.getBoundingClientRect().width > 0).length);
  check('simple: the phone follows the TV at once: the character is gone, the same card and its button stay', full === 1 && plain === 0 && !!(await a.pg.$('[data-a="1"]')), full + ' ' + plain);
  send('simple 0'); await a.pg.waitForFunction(() => document.documentElement.className === '', null, { timeout: 5000 });
  check('simple: switched back, the character is the same one', await a.pg.waitForFunction(drawn, null, { timeout: 5000 }).then(() => true, () => false) && (await a.pg.$$('.big1 .man')).length === 1 && (await ask('person 0')).startsWith('PERSON reem'));
  await a.pg.setViewportSize({ width: 800, height: 390 }); s1 = await small(a.pg); check('turned: the phone on its side has the same sizes and no sideways scroll', good(s1), JSON.stringify(s1));
  check('no script error on either phone', a.errs.length === 0 && b.errs.length === 0, a.errs.concat(b.errs).join('|'));
  const html = await a.pg.content();
  check('the page loads nothing from outside and builds text with text nodes only', !/https?:\/\/(?!127)/.test(html.replace(/http:\/\/www\.w3\.org\/2000\/svg/g, '')) && !/innerHTML|eval\(/.test(html));
} catch (e) { check('the page test ran to the end', false, e.message.split('\n')[0]); }
await browser.close();
jv.stdin.end();
jv.kill();
process.exit(failed ? 1 : 0);
