// Phone page of the live quiz (assets/quiz/play.html), in a real browser, with NO TV: the page is served by page.route()
// and a scripted fake server answers /api/join, /api/state, /api/answer and /api/leave.
//
//   NODE_PATH=$(npm root -g) node tests/quiz_phone.test.mjs        (or from a checkout that has node_modules)
import { chromium } from 'playwright';
import { person, drawn } from './people_files.mjs';
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const FILE = path.join(ROOT, 'assets/quiz/play.html');
const HTML = readFileSync(FILE, 'utf8');
// the page as the TV sends it (GamePeople.page): its drawings and its look inside. HTML alone is what a phone gets when the drawings cannot be read: names and colours.
const PEOPLE = readFileSync(path.join(ROOT, 'assets/art/people.json'), 'utf8').trim();
const FULL = (sm = 0) => HTML.replace('"@people@"', () => PEOPLE).replace('"@room@"', () => JSON.stringify({ sm, g: 'الأسرع' }));
let failed = 0;
const check = (name, ok, detail = '') => {
  console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail));
  if (!ok) failed++;
};
const run = async (name, fn) => { try { await fn(); } catch (e) { check(name, false, 'threw: ' + e.message.split('\n')[0] + ' @' + [...e.stack.matchAll(/quiz_phone.test.mjs:(\d+)/g)].map(m=>m[1]).join(',')); } };

const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});
const ORIGIN = 'http://quiz.test';
const AD = s => String(s).replace(/\d/g, d => '٠١٢٣٤٥٦٧٨٩'[d]);

// ---------- the fake server ----------
function makeServer() {
  const s = { calls: [], men: [], hosts: new Set(), ver: 0, fail: false, joinReply: { ok: true, t: 'TOK1', n: 'Reem', k: 3 }, answerReply: { ok: true }, state: null };
  s.set = (ph, extra = {}) => { s.t0 = Date.now(); s.state = { ok: true, v: ++s.ver, ph, me: { n: 'Reem', k: 3, s: 0, r: 0, of: 6, left: false }, pl: 6, ...extra }; };
  s.live = () => {   // like the TV: the milliseconds left go down with the time
    const x = s.state;
    if (x && x.ok && x.q && x.q.ms != null) { s.base = s.base && s.base.v === x.v ? s.base : { v: x.v, ms: x.q.ms, t: s.t0 }; return { ...x, q: { ...x.q, ms: Math.max(0, s.base.ms - (Date.now() - s.base.t)) } }; }
    return x;
  };
  s.set('lobby');
  s.err = e => { s.state = { ok: false, e }; };
  s.of = pathname => s.calls.filter(c => c.path === pathname);
  return s;
}
const QA = { i: 2, n: 10, t: 'كم عدد أضلاع المسدّس؟', o: ['أربعة', 'خمسة', 'ستة', 'ثمانية'], ms: 14000, dur: 20000, ans: 2, of: 6, pick: -1, wait: false };
const QE = { ...QA, t: 'How many sides does a hexagon have?', o: ['Four', 'Five', 'Six', 'Eight'] };

async function open({ lang = 'ar', theme = 'light', width = 360, height = 740, reduced = false, query = null, locale = null, server = makeServer(), url = '/1234', page = HTML } = {}) {
  const ctx = await browser.newContext({
    viewport: { width, height }, deviceScaleFactor: 2, hasTouch: true, isMobile: true,
    colorScheme: theme, reducedMotion: reduced ? 'reduce' : 'no-preference', ...(locale ? { locale } : {})
  });
  await ctx.route(/.*/, async r => {
    const u = new URL(r.request().url());
    server.hosts.add(u.host);
    if (u.host !== 'quiz.test') return r.abort();
    const font = process.env.FONTS && u.pathname.startsWith('/f/') && process.env.FONTS + '/' + u.pathname.slice(3).replace(/[^\w.-]/g, '');   // the real letters, as the TV serves them
    if (font && existsSync(font)) return r.fulfill({ path: font, contentType: 'font/woff2' });
    const body = r.request().postData() || '';
    const form = Object.fromEntries(new URLSearchParams(body));
    if (u.pathname.startsWith('/api/')) {
      server.calls.push({ path: u.pathname, form, query: Object.fromEntries(u.searchParams), type: r.request().headers()['content-type'] || '', method: r.request().method() });
      const json = o => r.fulfill({ contentType: 'application/json', body: JSON.stringify(o) });
      if (u.pathname === '/api/join') return json(server.joinReply);
      if (u.pathname === '/api/answer') return json(server.answerReply);
      if (u.pathname === '/api/leave') return json({ ok: true });
      if (u.pathname === '/api/state') return server.fail ? r.abort('failed') : json(server.live() || { ok: false, e: 'token' });
    }
    const f = /^\/f\/([\w-]+\.woff2)$/.exec(u.pathname), at = f && [path.join(ROOT, 'assets/fonts', f[1]), path.join(ROOT, '../urtv-fonts/web', f[1])].find(existsSync); if (at) return r.fulfill({ contentType: 'font/woff2', body: readFileSync(at) });
    if (u.pathname.startsWith('/p/')) { const man = person(u.pathname); server.men.push(u.pathname.slice(3)); return man ? r.fulfill({ contentType: 'image/webp', body: man }) : r.fulfill({ status: 404, body: '' }); }
    if (/^\/\d{4}\/?$/.test(u.pathname)) return r.fulfill({ contentType: 'text/html; charset=utf-8', body: page });
    return r.fulfill({ status: 404, body: '' });
  });
  const p = await ctx.newPage();
  const errors = [];
  p.on('pageerror', e => errors.push(e.message));
  const qs = query != null ? query : `?l=${lang}&theme=${theme}`;
  await p.goto(ORIGIN + url + qs);
  return { p, ctx, server, errors };
}
// the texts on the page that the phone drew with a font of its own (only where the TV's font files are: they are not in the repository)
const OURS = [path.join(ROOT, 'assets/fonts'), path.join(ROOT, '../urtv-fonts/web')].some(d => existsSync(path.join(d, 'Thmanyah-Regular.woff2')));
const foreign = async p => {
  await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(300); const c = await p.context().newCDPSession(p), out = []; await c.send('DOM.enable'); await c.send('CSS.enable');
  const { root } = await c.send('DOM.getDocument'), { nodeIds } = await c.send('DOM.querySelectorAll', { nodeId: root.nodeId, selector: 'body *' });
  for (const nodeId of nodeIds) for (const f of (await c.send('CSS.getPlatformFontsForNode', { nodeId }).catch(() => ({ fonts: [] }))).fonts) if (!f.isCustomFont) out.push(f.familyName + ' ' + f.glyphCount);
  await c.detach(); return out;
};
const at = (p, name, t = 5000) => p.waitForFunction(n => document.getElementById('app').getAttribute('data-s') === n, name, { timeout: t });
const txt = p => p.evaluate(() => document.body.innerText);

// ---------- what every screen must satisfy ----------
const audit = p => p.evaluate(() => {
  const out = [], W = innerWidth;
  if (document.documentElement.scrollWidth > W) out.push('page scrolls sideways (' + document.documentElement.scrollWidth + ')');
  for (const el of document.querySelectorAll('body *')) {
    const cs = getComputedStyle(el);
    if (cs.display === 'none') continue;
    const r = el.getBoundingClientRect();
    if (r.width && (r.right > W + 0.5 || r.left < -0.5)) out.push('too wide: ' + el.tagName + '.' + el.className);
  }
  const w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  for (let n; (n = w.nextNode());) {
    if (!n.nodeValue.trim()) continue;
    const el = n.parentElement, cs = getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden' || !el.getClientRects().length) continue;
    if (parseFloat(cs.fontSize) < 18) out.push('small text ' + cs.fontSize + ': ' + n.nodeValue.trim().slice(0, 20));
  }
  if (document.body.textContent.includes('·')) out.push('middle dot in the text');
  return out;
});
const stampCheck = (p, n = 4) => p.evaluate(n => {
  const s = [...document.querySelectorAll('.stamp')].map(e => e.getBoundingClientRect()), out = [];
  if (s.length !== n) return ['stamps: ' + s.length];
  const col = (innerWidth - 32 - 12) / 2;
  s.forEach((r, i) => {
    if (r.height < 56) out.push('stamp ' + i + ' height ' + r.height);
    if (Math.abs(r.width - col) > 1.5) out.push('stamp ' + i + ' width ' + r.width + ' vs ' + col);
  });
  if (Math.abs(s[0].top - s[1].top) > 1 || Math.abs(s[2].top - s[3].top) > 1 || s[2].top < s[0].bottom) out.push('not a 2x2 grid');
  if (s[0].left < 15.5 && s[1].left < 15.5) out.push('gutter');
  return out;
}, n);

// ======================================================================================
// 1. the whole game, for ar/en x dark/light at 360x740
// ======================================================================================
const STR = {
  ar: { inn: 'أنت داخل', saved: 'سجّلنا جوابك', right: 'صح', wrong: 'غلط', pts: '+' + AD(820), end: 'أنت الثالث', score: AD(2480), closed: 'أُغلقت الغرفة', bad: 'الرمز غلط', paused: 'اللعبة متوقفة', wait: 'انتظر السؤال الجاي', timeup: 'خلص الوقت', cnt: [AD(1), AD(1), AD(3), AD(1)], q: QA },
  en: { inn: "You're in", saved: 'Answer saved', right: 'Right', wrong: 'Wrong', pts: '+820', end: "You're 3rd", score: '2480', closed: 'The room is closed', bad: 'The code is not right', paused: 'Game paused', wait: 'Wait for the next question', timeup: "Time's up", cnt: ['1', '1', '3', '1'], q: QE }
};
for (const lang of ['ar', 'en']) for (const theme of ['dark', 'light']) {
  const tag = `${lang}/${theme}: `, X = STR[lang];
  await run(tag + 'game', async () => {
    const { p, ctx, server, errors } = await open({ lang, theme });
    const wrong = lang === 'ar' ? 'خاطئ' : 'x';
    check(tag + 'direction and language', await p.evaluate(() => [document.documentElement.dir, document.documentElement.lang].join()) === (lang === 'ar' ? 'rtl,ar' : 'ltr,en'));
    await at(p, 'join');
    check(tag + "the games' own night ground, whatever the phone is set to", await p.evaluate(() => getComputedStyle(document.body).backgroundColor) === 'rgb(16, 26, 58)');
    let a = await audit(p); check(tag + 'join screen: fits, text >= 18px, no middle dot', !a.length, a.join('; '));
    check(tag + 'join: 8 colour swatches, each >= 44px', await p.evaluate(() => { const s = [...document.querySelectorAll('.swb')]; return s.length === 8 && s.every(b => { const r = b.getBoundingClientRect(); return r.width >= 44 && r.height >= 44; }); }));

    // join form
    await p.fill('#nm', 'Reem');
    await p.locator('.swb').nth(3).click();
    await p.click('#go');
    await at(p, 'loading', 3000).catch(() => {});
    server.set('lobby');
    await at(p, 'lobby');
    const shot = (await p.screenshot({ clip: await p.evaluate(() => { const r = document.querySelector('.nmtag').getBoundingClientRect(); return { x: r.x, y: r.y, width: r.width, height: r.height }; }) })).toString('base64');   // the letters as they are drawn, not their line box
    const low = await p.evaluate(async src => { const i = new Image(); i.src = 'data:image/png;base64,' + src; await i.decode(); const c = document.createElement('canvas'); c.width = i.width; c.height = i.height; const g = c.getContext('2d'); g.drawImage(i, 0, 0); const d = g.getImageData(0, 0, c.width, c.height).data, z = c.width / document.querySelector('.nmtag').offsetWidth; let u = c.height, v = 0;
      for (let y = 3; y < c.height - 3; y++) for (let x = Math.round(24 * z); x < c.width - 24 * z; x++) if (d[4 * (y * c.width + x)] < 100) { u = Math.min(u, y); v = Math.max(v, y); } return ((u + v + 1) / 2 - c.height / 2) / z; }, shot);
    check(tag + 'R-1435: the name stands in the middle of its box by its own shape', Math.abs(low) <= 1.5, String(low));
    const j = server.of('/api/join')[0];
    check(tag + 'join posts c,n,k,t,l form-encoded', j && j.method === 'POST' && /x-www-form-urlencoded/.test(j.type) && j.form.c === '1234' && j.form.n === 'Reem' && j.form.k === '3' && j.form.t === '' && j.form.l === lang, JSON.stringify(j));
    check(tag + 'waiting screen says you are in', (await txt(p)).includes(X.inn));
    a = await audit(p); check(tag + 'lobby screen audit', !a.length, a.join('; '));
    const sc = server.of('/api/state')[0];
    check(tag + 'state polled with c and the token', sc && sc.query.c === '1234' && sc.query.t === 'TOK1', JSON.stringify(sc));

    // question
    server.set('question', { q: X.q });
    await at(p, 'question');
    a = await audit(p); check(tag + 'question screen audit', !a.length, a.join('; '));
    a = await stampCheck(p); check(tag + 'stamps: 2x2, full column, >= 56px tall', !a.length, a.join('; '));
    check(tag + 'letter tabs', await p.evaluate(() => [...document.querySelectorAll('.tab')].map(e => e.textContent).join('')) === (lang === 'ar' ? 'أبجد' : 'ABCD'));
    check(tag + '20 ticks, some on', await p.evaluate(() => document.querySelectorAll('.tk').length === 20 && document.querySelectorAll('.tk.on').length > 10));
    check(tag + 'question text and seconds shown', await p.evaluate(q => document.querySelector('.qt').textContent === q, X.q.t) && /\d|[٠-٩]/.test(await p.textContent('.timer')));
    if (lang === 'ar') check(tag + 'Arabic digits in Arabic', !/[0-9]/.test(await p.evaluate(() => document.querySelector('.qn').textContent + document.querySelector('.timer').textContent)));
    else check(tag + 'Latin digits in English', !/[٠-٩]/.test(await txt(p)));

    // lock on tap
    await p.locator('.stamp').nth(2).click();
    await at(p, 'locked');
    check(tag + 'locked screen says the answer is saved', (await txt(p)).includes(X.saved));
    check(tag + 'one stamp ink-filled, the others dashed', await p.evaluate(() => document.querySelectorAll('.stamp.pick').length === 1 && document.querySelectorAll('.stamp.off').length === 3));
    a = await audit(p); check(tag + 'locked screen audit', !a.length, a.join('; '));
    server.set('question', { q: { ...X.q, pick: 2, ans: 3 } });
    await p.waitForTimeout(1000);
    check(tag + 'still locked after the server confirms', await p.getAttribute('#app', 'data-s') === 'locked');

    // reveal, right
    server.set('reveal', { q: { ...X.q, ms: undefined, pick: 2 }, rv: { c: 2, ok: true, p: 820, st: 3, r: 2, d: 1, cnt: [1, 1, 3, 1] }, me: { n: 'Reem', k: 3, s: 820, r: 2, of: 6, left: false } });
    await at(p, 'reveal');
    let t = await txt(p);
    check(tag + 'reveal right: word, points, rank', t.includes(X.right) && t.includes(X.pts) && t.includes(lang === 'ar' ? AD(2) : '2'), t.slice(0, 80));
    check(tag + 'reveal: right stamp green, 4 vote counts', await p.evaluate(c => document.querySelectorAll('.stamp.ok').length === 1 && [...document.querySelectorAll('.cnt')].map(e => e.textContent).join() === c.join(), X.cnt));
    a = await audit(p); check(tag + 'reveal (right) audit', !a.length, a.join('; '));
    const off = await p.evaluate(() => { const c = document.querySelector('.rank'), k = [...c.children].map(e => e.getBoundingClientRect()), r = c.getBoundingClientRect(); return (Math.min(...k.map(b => b.left)) + Math.max(...k.map(b => b.right)) - r.left - r.right) / 2; });
    check(tag + 'R-1435: the rank stands in the middle of its card', Math.abs(off) <= 1, String(off));

    // reveal, wrong (picked 0, right answer 2)
    server.set('reveal', { q: { ...X.q, ms: undefined, pick: 0 }, rv: { c: 2, ok: false, p: 0, st: 0, r: 4, d: -1, cnt: [2, 1, 2, 1] }, me: { n: 'Reem', k: 3, s: 820, r: 4, of: 6, left: false } });
    await p.waitForFunction(w => document.body.innerText.includes(w), X.wrong);
    check(tag + 'reveal wrong: picked stamp ink, right one green', await p.evaluate(() => document.querySelectorAll('.stamp.ok').length === 1 && document.querySelectorAll('.stamp.pick').length === 1 && document.querySelectorAll('.arr.d').length === 1));
    a = await audit(p); check(tag + 'reveal (wrong) audit', !a.length, a.join('; '));

    // reveal, no answer
    server.set('reveal', { q: { ...X.q, ms: undefined, pick: -1 }, rv: { c: 2, ok: null, p: 0, st: 0, r: 4, d: 0, cnt: [2, 1, 2, 1] } });
    await p.waitForFunction(w => document.querySelector('.hero.n') && document.body.innerText.includes(w), X.timeup);
    a = await audit(p); check(tag + 'reveal (no answer) audit', !a.length, a.join('; '));

    // late join, paused
    server.set('question', { q: { ...X.q, i: 3, wait: true } });
    await at(p, 'wait');
    check(tag + 'late joiner: wait text and no stamps', (await txt(p)).includes(X.wait) && !(await p.$('.stamp')));
    a = await audit(p); check(tag + 'wait screen audit', !a.length, a.join('; '));
    server.set('paused');
    await at(p, 'paused');
    check(tag + 'paused text', (await txt(p)).includes(X.paused));
    a = await audit(p); check(tag + 'paused screen audit', !a.length, a.join('; '));

    // end
    server.set('end', { end: { r: 3, of: 6, s: 2480 }, me: { n: 'Reem', k: 3, s: 2480, r: 3, of: 6, left: false } });
    await at(p, 'end');
    t = await txt(p);
    check(tag + 'end: ordinal, score, leave button', t.includes(X.end) && t.includes(X.score) && !!(await p.$('#leave')), t.slice(0, 120));
    a = await audit(p); check(tag + 'end screen audit', !a.length, a.join('; '));

    // closed
    server.set('closed');
    await at(p, 'closed');
    check(tag + 'closed text', (await txt(p)).includes(X.closed));
    a = await audit(p); check(tag + 'closed screen audit', !a.length, a.join('; '));
    const n0 = server.of('/api/state').length; await p.waitForTimeout(1600);
    check(tag + 'polling stops when closed', server.of('/api/state').length === n0);

    // wrong code
    server.err('code');
    await p.reload(); await at(p, 'bad');
    check(tag + 'wrong code: message and nothing else to do', (await txt(p)).includes(X.bad) && !(await p.$('button, input, a')));
    a = await audit(p); check(tag + 'wrong code audit', !a.length, a.join('; '));
    check(tag + 'no script errors', !errors.length, errors.join('; '));
    check(tag + 'only same-origin requests', [...server.hosts].every(h => h === 'quiz.test'), [...server.hosts].join());
    await ctx.close();
  });
}

// ======================================================================================
// 2. lock on first tap
// ======================================================================================
await run('lock', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go');
  server.set('question', { q: QA });
  await at(p, 'question');
  await p.locator('.stamp').nth(1).click();
  await p.locator('.stamp').nth(1).click();
  await p.locator('.stamp').nth(3).click();
  await p.waitForTimeout(500);
  const a = server.of('/api/answer');
  check('lock: exactly ONE /api/answer after three taps', a.length === 1, String(a.length));
  check('lock: answer body c,t,q,a', a[0] && a[0].form.c === '1234' && a[0].form.t === 'TOK1' && a[0].form.q === '2' && a[0].form.a === '1' && /x-www-form-urlencoded/.test(a[0].type), JSON.stringify(a[0]));
  check('lock: first tap stays highlighted', await p.evaluate(() => document.querySelectorAll('.stamp.pick').length === 1 && document.querySelectorAll('.stamp')[1].classList.contains('pick')));
  await ctx.close();
});
for (const e of ['done', 'closed']) await run('lock ' + e, async () => {
  const { p, ctx, server } = await open({});
  server.answerReply = { ok: false, e };
  await p.fill('#nm', 'Reem'); await p.click('#go');
  server.set('question', { q: QA });
  await at(p, 'question');
  await p.locator('.stamp').nth(0).click();
  await p.waitForTimeout(500);
  // «done»: the TV holds an earlier answer. «closed»: it took none (paused, or too late): never said to be saved (R-1483)
  check(`lock: server says ${e}, ${e === 'done' ? 'still shown as locked' : 'not shown as saved'} and not resent`, await p.getAttribute('#app', 'data-s') === (e === 'done' ? 'locked' : 'question') && server.of('/api/answer').length === 1);
  await ctx.close();
});
await run('a second game', async () => {   // R-1242
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go');
  server.set('question', { q: { ...QA, x: 'game1' } });
  await at(p, 'question');
  await p.locator('.stamp').nth(1).click(); await at(p, 'locked');
  server.set('end', { rank: [] }); await p.waitForTimeout(700);
  server.set('question', { q: { ...QA, x: 'game2' } });   // «العب من جديد»: the same number, another question
  await p.waitForTimeout(900);
  check('a second game: its question of the same number is open, not answered by the game before', await p.getAttribute('#app', 'data-s') === 'question');
  await p.locator('.stamp').nth(3).click({ timeout: 1500 }).catch(() => {}); await p.waitForTimeout(400);
  const a = server.of('/api/answer');
  check('a second game: the new answer is sent with the new mark', a.length === 2 && a[1].form.x === 'game2' && a[1].form.a === '3', JSON.stringify(a.map(z => z.form)));
  await ctx.close();
});
await run('time over', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go');
  server.set('question', { q: { ...QA, ms: 600 } });
  await at(p, 'question');
  await p.waitForFunction(() => document.body.innerText.includes('خلص الوقت'), null, { timeout: 3000 });
  await p.locator('.stamp').nth(0).click();
  await p.waitForTimeout(300);
  check('time over: text shown and a tap sends nothing', server.of('/api/answer').length === 0);
  await ctx.close();
});

// ======================================================================================
// 3. join: errors, name limit, leave
// ======================================================================================
await run('join errors', async () => {
  const { p, ctx, server } = await open({});
  await p.click('#go');
  check('join: empty name is refused before any request', server.of('/api/join').length === 0 && (await txt(p)).includes('اكتب اسمك أول'));
  await p.fill('#nm', 'ABCDEFGHIJKLMNOP');
  check('join: name field stops at 12 characters', await p.inputValue('#nm') === 'ABCDEFGHIJKL');
  for (const [e, w] of [['full', 'الغرفة ممتلئة'], ['locked', 'انتظر دقيقة'], ['name', 'اكتب اسمًا آخر'], ['rate', 'حاول مرة ثانية']]) {
    server.joinReply = { ok: false, e };
    await p.click('#go');
    await p.waitForFunction(w => document.body.innerText.includes(w), w);
    check('join error ' + e + ': message shown, form stays', !!(await p.$('#nm')));
  }
  server.joinReply = { ok: false, e: 'code' }; await p.click('#go'); await at(p, 'bad');
  check('join error code: wrong code screen', (await txt(p)).includes('الرمز غلط'));
  await ctx.close();
});
await run('remember', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.locator('.swb').nth(5).click(); server.joinReply = { ok: true, t: 'TOK9', n: 'Reem', k: 5 };
  await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  check('remember: token kept per code, name and colour kept', await p.evaluate(() => localStorage.getItem('urtv.quiz.t.1234') === 'TOK9' && JSON.parse(localStorage.getItem('urtv.quiz.me')).k === 5));
  await ctx.close();
});
await run('leave', async () => {
  const { p, ctx, server } = await open({ lang: 'en' });
  await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  await p.click('#leave');
  check('leave: first tap only asks again, no dialog, nothing sent', (await p.textContent('#leave')) === 'Tap again to leave' && server.of('/api/leave').length === 0);
  await p.click('#leave');
  await at(p, 'join');
  const l = server.of('/api/leave');
  check('leave: second tap posts c and t, back to the join form', l.length === 1 && l[0].form.c === '1234' && l[0].form.t === 'TOK1' && (await p.evaluate(() => localStorage.getItem('urtv.quiz.t.1234'))) === null, JSON.stringify(l));
  check('leave: name remembered for the next join', await p.inputValue('#nm') === 'Reem');
  await ctx.close();
});

// ======================================================================================
// 4. reconnect, connection loss
// ======================================================================================
await run('reconnect', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  server.calls.length = 0;
  server.set('question', { q: QA });
  await p.reload();
  await at(p, 'question');
  check('reconnect: reload does not show the join form', !(await p.$('#nm')));
  const s = server.of('/api/state')[0];
  check('reconnect: first state call carries the stored token', s && s.query.t === 'TOK1' && s.query.c === '1234', JSON.stringify(s));
  check('reconnect: no join call needed', server.of('/api/join').length === 0);
  server.err('token');
  await at(p, 'join');
  check('reconnect: a refused token falls back to the join form', !!(await p.$('#nm')) && (await p.evaluate(() => localStorage.getItem('urtv.quiz.t.1234'))) === null);
  await ctx.close();
});
await run('lost connection', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  server.fail = true;
  await p.waitForFunction(() => { const n = document.getElementById('net'); return n.style.display === 'block' && n.textContent.startsWith('انقطع'); }, null, { timeout: 5000 });
  check('lost: banner says انقطع', true);
  const a = await audit(p); check('lost: banner passes the audit', !a.length, a.join('; '));
  const n0 = server.of('/api/state').length; await p.waitForTimeout(1500);
  check('lost: keeps retrying', server.of('/api/state').length > n0 + 1);
  server.fail = false;
  await p.waitForFunction(() => document.getElementById('net').textContent === 'رجعنا', null, { timeout: 5000 });
  check('lost: comes back by itself and says رجعنا', true);
  await p.waitForFunction(() => document.getElementById('net').style.display === 'none', null, { timeout: 4000 });
  check('lost: the رجعنا line goes away after about 2 s', true);
  await ctx.close();
});
await run('lost connection en', async () => {
  const { p, ctx, server } = await open({ lang: 'en' });
  await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  server.fail = true;
  await p.waitForFunction(() => document.getElementById('net').textContent === 'Connection lost', null, { timeout: 5000 });
  server.fail = false;
  await p.waitForFunction(() => document.getElementById('net').textContent === 'Back', null, { timeout: 5000 });
  check('lost (en): Connection lost, then Back', true);
  await ctx.close();
});
await run('wake from background', async () => {
  const { p, ctx, server } = await open({});
  await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('lobby'); await at(p, 'lobby');
  await p.evaluate(() => { Object.defineProperty(document, 'hidden', { configurable: true, get: () => true }); document.dispatchEvent(new Event('visibilitychange')); });
  await p.waitForTimeout(300); const n0 = server.of('/api/state').length; await p.waitForTimeout(1500);
  check('background: no polling while hidden', server.of('/api/state').length === n0);
  await p.evaluate(() => { Object.defineProperty(document, 'hidden', { configurable: true, get: () => false }); document.dispatchEvent(new Event('visibilitychange')); });
  await p.waitForFunction(() => document.getElementById('net').textContent === 'رجعنا', null, { timeout: 2000 });
  await p.waitForTimeout(300);
  check('background: polls at once on return and says رجعنا', server.of('/api/state').length > n0);
  await ctx.close();
});
await run('wake lock', async () => {
  const { p, ctx } = await open({});
  const ok = await p.evaluate(() => new Promise(res => {
    // the page asks at load; ask again through a visibility change with a stub installed
    let n = 0; Object.defineProperty(navigator, 'wakeLock', { configurable: true, value: { request: k => { n += k === 'screen' ? 1 : 0; return Promise.reject(new Error('no')); } } });
    document.dispatchEvent(new Event('visibilitychange')); setTimeout(() => res(n), 100);
  }));
  check('wake lock: requested again on visibilitychange, errors ignored', ok === 1, String(ok));
  await ctx.close();
});

// ======================================================================================
// 5. motion, long answers, widths, language and theme
// ======================================================================================
await run('reduced motion', async () => {
  for (const reduced of [true, false]) {
    const { p, ctx, server } = await open({ reduced });
    await p.fill('#nm', 'Reem'); await p.click('#go'); server.set('question', { q: QA }); await at(p, 'question');
    await p.locator('.stamp').nth(2).click();
    const r = await p.evaluate(() => {
      const ms = v => v.split(',').map(x => x.trim()).map(x => x.endsWith('ms') ? parseFloat(x) : parseFloat(x) * 1000);
      let maxT = 0, maxA = 0;
      for (const el of document.querySelectorAll('*')) { const cs = getComputedStyle(el); maxT = Math.max(maxT, ...ms(cs.transitionDuration)); maxA = Math.max(maxA, ...ms(cs.animationDuration)); }
      return { maxT, maxA, running: document.getAnimations().length };
    });
    if (reduced) check('reduced motion: no transition or animation durations, no running animation', r.maxT === 0 && r.maxA === 0 && r.running === 0, JSON.stringify(r));
    else check('normal motion: every duration under 400 ms', r.maxT < 400 && r.maxA < 400, JSON.stringify(r));
    await ctx.close();
  }
});
const LONG1 = 'هذه إجابة طويلة جدًا تتجاوز ستين حرفًا لنرى كيف تتصرف ورقة'.padEnd(60, 'ا').slice(0, 60);
const LONG2 = 'W'.repeat(60);
for (const width of [320, 360, 412]) await run('long answers ' + width, async () => {
  for (const lang of ['ar', 'en']) {
    const { p, ctx, server } = await open({ lang, width, height: 740, theme: 'dark' });
    await p.fill('#nm', 'Reem'); await p.click('#go');
    server.set('question', { q: { ...QA, t: 'س'.repeat(2) + ' ' + 'سؤال طويل '.repeat(8), o: [LONG1, LONG2, 'ستة', 'ثمانية'] } });
    await at(p, 'question'); await p.waitForTimeout(150);
    const r = await p.evaluate(() => {
      const out = [], W = innerWidth;
      if (document.documentElement.scrollWidth > W) out.push('page scrolls sideways');
      document.querySelectorAll('.stamp').forEach((s, i) => {
        const a = s.querySelector('.at'), sr = s.getBoundingClientRect(), ar = a.getBoundingClientRect(), fs = parseFloat(getComputedStyle(a).fontSize);
        if (ar.left < sr.left || ar.right > sr.right || ar.bottom > sr.bottom || ar.top < sr.top) out.push('text outside stamp ' + i);
        if (a.scrollWidth > a.clientWidth + 1) out.push('text wider than its box ' + i);
        if (fs < 18) out.push('font ' + fs);
        if (sr.right > W) out.push('stamp past the edge');
        if (i < 2 && fs > 28) out.push('font above 28');
      });
      return { out, fs: [...document.querySelectorAll('.at')].map(a => parseFloat(getComputedStyle(a).fontSize)) };
    });
    check(`long answers ${lang} @${width}: fit their stamps, font 18..28`, !r.out.length, r.out.join('; ') + ' ' + r.fs);
    const a = await audit(p); check(`long answers ${lang} @${width}: audit`, !a.length, a.join('; '));
    const sc = await stampCheck(p); check(`long answers ${lang} @${width}: stamps 2x2 and tall enough`, !sc.length, sc.join('; '));
    if (width === 360 && lang === 'ar') {
      await p.locator('.stamp').nth(0).click(); await p.waitForTimeout(100);
      const b = await audit(p); check('long answers: locked screen audit', !b.length, b.join('; '));
    }
    await ctx.close();
  }
});
await run('language and theme', async () => {
  const get = async o => { const x = await open(o); const r = await x.p.evaluate(() => [document.documentElement.lang, document.documentElement.dir, getComputedStyle(document.body).backgroundColor, document.title].join('|')); await x.ctx.close(); return r; };
  check('language: ?l=en wins', (await get({ query: '?l=en', locale: 'ar-SA' })).startsWith('en|ltr'));
  check('language: browser en-US without ?l', (await get({ query: '', locale: 'en-US' })).startsWith('en|ltr'));
  check('language: other browser language falls back to Arabic', (await get({ query: '', locale: 'fr-FR' })).startsWith('ar|rtl'));
  check('language: browser Arabic', (await get({ query: '', locale: 'ar-SA' })).startsWith('ar|rtl'));
  check('language: ?l=ar wins over an English browser', (await get({ query: '?l=ar', locale: 'en-US' })).startsWith('ar|rtl'));
  check('name constant gives the title', (await get({ query: '?l=ar' })).endsWith('|الأسرع') && (await get({ query: '?l=en' })).endsWith('|Fastest'));
  // the games have one look of their own (docs/GAMES-LOOK.md): the paper themes no longer reach this page, and a dark or a light phone shows the same
  check('ground: the same with ?theme=dark, ?theme=light and none, on a dark and on a light phone', (await Promise.all([['?theme=dark', 'light'], ['?theme=light', 'dark'], ['?l=ar', 'dark'], ['?l=ar', 'light']].map(([query, theme]) => get({ query, theme })))).every(x => x.includes('rgb(16, 26, 58)')));
});
// ---------- the full look: the characters, their skin, the taken one, the simple switch ----------
for (const lang of ['ar', 'en']) await run('characters ' + lang, async () => {
  const { p, ctx, server, errors } = await open({ lang, page: FULL() }), tag = `characters ${lang}: `;
  await at(p, 'join');
  const n = JSON.parse(PEOPLE).people.length;
  check(tag + 'all of them, each a big target, and no colour squares', await p.evaluate(n => { const c = [...document.querySelectorAll('.pc')]; return c.length === n && !document.querySelector('.swb') && c.every(b => { const r = b.getBoundingClientRect(); return r.width >= 80 && r.height >= 100; }); }, n));
  const two = await p.evaluate(() => { const w = [...document.querySelectorAll('.pc.w')], y = b => b.getBoundingClientRect(); return { n: w.length, side: w.every((b, i) => i % 2 || (y(b).top === y(w[i + 1]).top && y(b).width > 130)), cut: [...document.querySelectorAll('.pc span')].filter(e => e.scrollWidth > e.clientWidth + 1).map(e => e.textContent), same: document.querySelectorAll('.pc').length - new Set([...document.querySelectorAll('.pc')].map(b => b.getAttribute('aria-label'))).size, said: w.slice(0, 2).map(b => b.getAttribute('aria-label')).join() }; });
  check(tag + 'R-1428, R-1429: the two of each career side by side, every name whole, and no two sound the same', two.n === 24 && two.side && !two.cut.length && two.same === 0 && (lang === 'ar' || two.said === 'Engineer, man,Engineer, woman'), JSON.stringify(two));
  let a = await audit(p); check(tag + 'join audit', !a.length, a.join('; '));
  if (OURS) { const x = await foreign(p); check(tag + 'every letter and sign is in our own fonts, none in the phone\'s', !x.length, x.join()); }
  check(tag + 'the join button is under the thumb', await p.evaluate(() => { const r = document.querySelector('#go').getBoundingClientRect(); return r.bottom <= innerHeight && r.top > innerHeight * 0.7; }));
  check(tag + 'the characters on the screen have their pictures', await p.waitForFunction(drawn, null, { timeout: 8000 }).then(() => true, () => false));
  await p.waitForTimeout(300); const first = server.men.slice();
  check(tag + 'only the pictures that are seen are asked for, the small ones, each once', first.length < n / 2 + 6 && first.filter(f => !f.startsWith('small/')).length <= 2 && new Set(first).size === first.length, first.join(' '));
  await p.evaluate(() => scrollTo(0, 1e5)); const rest = await p.waitForFunction(() => [...document.querySelectorAll('.pc .man')].slice(-3).every(e => e.dataset.on), null, { timeout: 25000 }).then(() => true, () => false);
  check(tag + 'the rest come as the page is moved', rest && server.men.length > first.length, await p.evaluate(() => scrollY + ' ' + document.documentElement.scrollHeight + ' ' + [...document.querySelectorAll('.pc .man')].filter(e => !e.dataset.on).map(e => e.dataset.p).join()) + ' ' + first.length + ' ' + server.men.length); await p.evaluate(() => scrollTo(0, 0));
  const air = await p.evaluate(() => [...document.querySelectorAll('.pc:not(.w)')].map(c => { const m = c.querySelector('.man'), n = c.querySelector('span'); if (!m || !n || !m.offsetWidth) return null; const a = m.getBoundingClientRect(), b = n.getBoundingClientRect(), k = c.getBoundingClientRect(); return [b.top - a.bottom, a.top - k.top, (a.left + a.right - k.left - k.right) / 2]; }).filter(Boolean));
  check(tag + 'R-1437: everybody on the choosing page stands on the strip with their name, whole and in the middle', air.length > 8 && air.every(([g, t, x]) => g <= .5 && t >= 0 && Math.abs(x) <= 1), JSON.stringify(air.slice(0, 3)) + ' ' + air.length);
  const ids = await p.evaluate(() => { const i = [...document.querySelectorAll('svg [id]')].map(e => e.id); return i.length - new Set(i).size; });
  check(tag + 'no drawing id twice', ids === 0, String(ids));
  await p.fill('#nm', 'Reem');
  await p.click('.pc[data-v="noura"]'); await p.click('.tn[data-v="3"]');
  server.joinReply = { ok: false, e: 'taken', tk: ['noura', 'saad'] };
  await p.click('#go'); await p.waitForFunction(() => document.querySelector('.pc[data-v="noura"]') && document.querySelector('.pc[data-v="noura"]').disabled);
  check(tag + 'the character and its tone are sent', server.of('/api/join')[0].form.p === 'noura.3', JSON.stringify(server.of('/api/join')[0].form));
  check(tag + 'a taken one is off and another is chosen', await p.evaluate(() => { const c = document.querySelector('.pc[aria-checked="true"]'); return c && !c.disabled && document.querySelector('.err').textContent.length > 5; }));
  check(tag + 'the name is still there', await p.inputValue('#nm') === 'Reem');
  await p.click('.pc[data-v="majed"]'); server.joinReply = { ok: true, t: 'TOK1', n: 'Reem', k: 3 };
  const me = { n: 'Reem', k: 3, p: 'majed', s: 0, r: 0, of: 6, left: false }, X = STR[lang];
  server.set('lobby', { me }); await p.click('#go'); await at(p, 'lobby');
  const face = () => p.evaluate(() => document.querySelectorAll('.man').length);
  check(tag + 'the room shows my character', await face() === 1); a = await audit(p); check(tag + 'room audit', !a.length, a.join('; '));
  const step = async (name, ph, extra, want) => { server.set(ph, { me, ...extra }); await at(p, want || ph); if (extra.rv && !extra.rv.ok) await p.waitForSelector('.hero.w'); const a = await audit(p); check(tag + name + ' audit', !a.length, a.join('; ')); if (OURS) { const x = await foreign(p); check(tag + name + ': our own fonts', !x.length, x.join()); } };
  await step('question', 'question', { q: X.q });
  check(tag + 'the four answers are in the lower half and big', await p.evaluate(() => [...document.querySelectorAll('.stamp')].every(e => { const r = e.getBoundingClientRect(); return r.height >= 110 && r.top > innerHeight * 0.35 && r.bottom <= innerHeight; })));
  const rv = { c: 2, pick: 2, ok: true, p: 820, cnt: [1, 1, 3, 1], r: 2, d: 1, st: 3, f: { n: 'سعد', k: 1, p: 'saad', me: false } };
  await step('right', 'reveal', { q: { ...X.q, pick: 2 }, rv });
  check(tag + 'right: green ground, my character, who was first', await face() === 1 && await p.evaluate(() => document.body.className) === 'b-right' && (await txt(p)).includes('سعد'));
  await step('wrong', 'reveal', { q: { ...X.q, i: 3, pick: 0 }, rv: { ...rv, pick: 0, ok: false, p: 0, f: null } });
  check(tag + 'wrong: brick ground and a sign that is not a colour', await p.evaluate(() => document.body.className === 'b-wrong' && document.querySelectorAll('.sg svg').length === 2));
  server.set('lobby', { me, sm: 1 }); await at(p, 'lobby');
  check(tag + 'the simple look, switched on the TV: no drawing, a flat ground', await face() === 0 && await p.evaluate(() => getComputedStyle(document.body).backgroundImage === 'none' && getComputedStyle(document.body, '::before').backgroundImage === 'none' && !document.querySelector('.sadu rect, .sadu path')));
  a = await audit(p); check(tag + 'simple room audit', !a.length, a.join('; '));
  check(tag + 'no script errors, nothing from outside', !errors.length && [...server.hosts].every(h => h === 'quiz.test'), errors.join('; '));
  await ctx.close();
});
if (process.env.SHOTS) for (const [lang, sm, w, hh] of [['ar', 0, 390, 844], ['en', 0, 390, 844], ['ar', 1, 390, 844], ['ar', 0, 320, 568]]) {
  const { p, ctx, server } = await open({ lang, page: FULL(sm), width: w, height: hh }), X = STR[lang], me = { n: lang === 'ar' ? 'ريم' : 'Reem', k: 3, p: 'reem', s: 0, r: 0, of: 6, left: false };
  const snap = async n => (await p.evaluate(() => document.fonts.ready), await p.waitForTimeout(250), p).screenshot({ path: `${process.env.SHOTS}/quiz-${lang}${sm ? '-sm' : ''}-${w}-${n}.png` });
  await at(p, 'join'); await p.fill('#nm', me.n); await snap(1); server.set('lobby', { me, sm }); await p.click('#go'); await at(p, 'lobby'); await snap(2);
  server.set('question', { me, sm, q: X.q }); await at(p, 'question'); await snap(3); await p.click('.stamp >> nth=2'); await at(p, 'locked'); await snap(4);
  const rv = { c: 2, pick: 2, ok: true, p: 820, cnt: [1, 1, 3, 1], r: 2, d: 1, st: 3, f: { n: lang === 'ar' ? 'سعد' : 'Saad', k: 1, p: 'saad', me: false } };
  server.set('reveal', { me, sm, q: { ...X.q, pick: 2 }, rv }); await at(p, 'reveal'); await snap(5);
  server.set('reveal', { me, sm, q: { ...X.q, i: 4, pick: 0 }, rv: { ...rv, pick: 0, ok: false, p: 0, r: 4, d: -2, st: 0 } }); await p.waitForFunction(() => document.querySelector('.hero.w')); await snap(6);
  server.set('end', { me, sm, end: { r: 1, of: 6, s: 2480 } }); await at(p, 'end'); await snap(7); await ctx.close();
}
await run('no code', async () => {
  const { p, ctx } = await open({ url: '/', query: '?l=ar' });
  // the fake server serves the page only for a four digit path, so serve it for this one too
  await ctx.close();
  const c2 = await browser.newContext(); await c2.route(/.*/, r => r.fulfill({ contentType: 'text/html', body: HTML })); const q = await c2.newPage(); await q.goto(ORIGIN + '/abc?l=ar');
  await at(q, 'bad'); check('no four digit code in the address: wrong code screen', true); await c2.close();
});

// ======================================================================================
// 6. the file itself
// ======================================================================================
check('file: under 40 KB', Buffer.byteLength(HTML) < 40 * 1024, String(Buffer.byteLength(HTML)));
// the one address in the file is the name SVG goes by (createElementNS): a name, never asked for. «only same-origin requests» above proves it in the browser
const NOSVG = HTML.replace(/'http:\/\/www\.w3\.org\/2000\/svg'/, '');
check('file: no http anywhere (relative paths only)', !/https?:/i.test(NOSVG) && !/\/\/[a-z]/i.test(NOSVG.replace(/<\/?[a-z][^>]*>/gi, '')));
check('file: every url() and src is a /f/ font, or a pattern of the drawing itself', [...HTML.matchAll(/url\(([^)]*)\)/g)].every(m => /^\/f\/[\w.-]+\.woff2$/.test(m[1]) || m[1] === "#' + id + '") && !/\ssrc=|<link|@import|<img|<iframe/i.test(HTML.replace(/src:url/g, '')));
check('file: no middle dot, no blur', !HTML.includes('·') && !/backdrop-filter|blur\(/i.test(HTML));
// the full look has grounds of its own; the simple look stays flat: every gradient of the css is under html:not(.sm)
const CSS = HTML.split('<style>')[1].split('</style>')[0];
check('file: no gradient in the simple look', CSS.split('\n').filter(l => /gradient\(/.test(l)).every(l => l.split('}').filter(x => /gradient\(/.test(x)).every(x => x.trim().startsWith('html:not(.sm)'))));
check('file: the name is one constant', (HTML.match(/الأسرع/g) || []).length === 1 && (HTML.match(/Fastest/g) || []).length === 1);
check('file: the three fonts from the TV server', ['Thmanyah-Regular', 'Thmanyah-Medium', 'ThmanyahDisplay-Bold'].every(f => HTML.includes('/f/' + f + '.woff2')));
check('file: every corner of the look is rounded, none is a lonely circle in percent', [...CSS.matchAll(/border-radius:\s*(\d+)px/g)].length > 15 && !/border-radius:[^;}]*%/.test(CSS));

await browser.close();
console.log(failed ? `\n${failed} FAILED` : '\nall passed');
process.exit(failed ? 1 : 0);
