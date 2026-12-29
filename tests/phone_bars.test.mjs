// R-1305 to R-1307: a phone page fills the screen. Safari paints its bars (and what shows when a page is pulled) with theme-color, html's and body's background colour: every state of the
// two games' phone pages (assets/quiz/play.html, game.html), the home's phone pages and the two small pages of QuizServer must have ONE colour there, and the page's own first and last row of
// pixels must be it. The full and the simple look, a light and a dark phone, 320x568, 390x844, 430x932 and 844x390, the safe areas of an iPhone, and a browser without CSS variables.
//   node tests/phone_bars.test.mjs            SHOTS=<folder> writes the pictures and bars.json (what each page tells the browser), SIZE=390x701 one other size, PAGE_LANG=en the page in English; PAGES=<another checkout> looks at its pages (no safe areas, nothing fails: the pictures from before)
import { person } from './people_files.mjs';
import { chromium, webkit } from 'playwright';
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { foreign } from './our_letters.mjs';
const HERE = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), ROOT = process.env.PAGES || HERE, SHOTS = process.env.SHOTS || '';
const read = f => readFileSync(path.join(ROOT, f), 'utf8'), PEOPLE = readFileSync(path.join(HERE, 'assets/art/people.json'), 'utf8').trim();
let failed = 0, passed = 0; const bad = {};
const check = (what, ok, extra = '') => { if (ok) { passed++; return; } failed++; console.log('FAIL ' + what + '  -> ' + (typeof extra === 'string' ? extra : JSON.stringify(extra))); };
const SIZES = process.env.SIZE ? [process.env.SIZE.split('x').map(Number)] : [[320, 568], [390, 844], [430, 932], [844, 390]], seen = {};
const wk = existsSync(webkit.executablePath()), browser = await (wk ? webkit : chromium).launch();
console.log('browser: ' + (wk ? 'WebKit' : 'Chromium (WebKit is not installed here)'));
if (SHOTS) mkdirSync(SHOTS, { recursive: true });

// ---- the states
const me = { n: 'ريم', k: 3, p: 'reem', s: 2480, r: 2, of: 6, left: false };
const q = { i: 2, n: 10, x: 'a', t: 'كم عدد أضلاع المسدّس؟', o: ['أربعة', 'خمسة', 'ستة', 'ثمانية'], ms: 14000, dur: 20000, ans: 2, of: 6, pick: -1, wait: false };
const game = (ph, o = {}) => ({ ok: true, v: 1, ph, me, pl: 6, ...o }), rv = o => ({ q: { ...q, ms: 0, pick: 2 }, rv: { c: 2, p: 820, r: 2, d: 1, st: 3, cnt: [1, 1, 3, 1], ...o } });
const HOME = [{ i: 'a', n: 'سارة', p: 'reem' }, { i: 'b', n: 'فهد', p: 'fahd' }];
const QUIZ = {
  join: { edge: '#101A3A' }, who: { home: HOME, edge: '#101A3A' }, loading: { st: 'hang', edge: '#101A3A' }, lobby: { st: game('lobby'), edge: '#101A3A' },
  question: { st: game('question', { q }), edge: '#1F4A80' }, locked: { st: game('question', { q: { ...q, pick: 2 } }), edge: '#1F4A80' }, team: { st: game('question', { q, me: { ...me, tm: 'فريق سارة' } }), edge: '#1F4A80' },
  long: { st: game('question', { q: { ...q, t: 'أي مدينة سعودية تشتهر بمهرجان الورد كل ربيع، وتقع على جبال السروات على ارتفاع يقارب ألفًا وسبعمئة متر فوق البحر؟', o: ['الطائف', 'خميس مشيط والقرى التي حولها', 'الباحة', 'أبها'] } }), edge: '#1F4A80' },
  wait: { st: game('question', { q: { ...q, wait: true } }), edge: '#1F4A80' }, right: { st: game('reveal', rv({ ok: true, f: { me: true } })), edge: '#12664F' }, wrong: { st: game('reveal', rv({ ok: false, p: 0, d: -2, st: 0, f: { n: 'فهد' } })), edge: '#8F3120' },
  timeup: { st: game('reveal', rv({ ok: null, p: 0, d: 0, st: 0 })), edge: '#1F4A80' }, paused: { st: game('paused'), edge: '#1F4A80' }, first: { st: game('end', { end: { r: 1, s: 4100, of: 6 } }), edge: '#12664F' }, end: { st: game('end', { end: { r: 3, s: 2480, of: 6 } }), edge: '#1F4A80' },
  lost: { st: game('question', { q }), lost: true, edge: '#1F4A80' }, closed: { st: { ok: false, e: 'closed' }, edge: '#101A3A' }, bad: { st: { ok: false, e: 'code' }, edge: '#101A3A' }
};
const NAMES = ['سارة', 'فهد', 'نورة', 'خالد', 'ريم'], WHO = ['reem', 'fahd', 'saad', 'reem', 'fahd'], card = (kind, o, gd = '#1b2f6b,#4a3f8f') => ({ ok: true, ph: 'card', me, pl: 5, gd, card: { id: 7, kind, title: '', text: '', note: '', opts: [], acts: [], self: -1, ...o } });
const G = '#1B2F6B', W = '#543521', WOOD = '#543521,#543521', LK = '1n2n12x12n11n21n22112n1n2', NONE = '.'.repeat(25), LINK = { title: 'كلمات فريقك بالأزرق', opts: 'بحر,سيارة,قمر,تفاح,مفتاح,جسر,مدرسة,ساعة,نخلة,قهوة,مكيّف,باب,طيّارة,قلم,صحراء,ملعب,خيمة,مروحة,جمل,عطر,سمكة,جريدة,مطبخ,نجمة,بطارية'.split(',') };   // «الكلمة المخفية»: the wood's one brown
const PARTY = {
  join: { edge: '#101A3A' }, who: { home: HOME, edge: '#101A3A' }, lobby: { st: { ok: true, ph: 'lobby', me, pl: 5 }, edge: '#101A3A' }, wait: { st: card('wait', { text: 'اختاروا حرفًا' }), edge: G }, secret: { st: card('secret', { text: 'وردة', title: 'كلمتك' }), edge: G },
  vote: { st: card('vote', { text: 'مين قالها؟', opts: NAMES }), edge: G }, act: { st: card('act', { title: 'مثّل', text: 'فراشة', acts: [0, 1, 2] }), edge: G }, buzz: { st: card('act', { title: 'السرعة', text: 'جاهزين؟', acts: [3] }), edge: G }, linkkey: { st: card('key', { ...LINK, note: 'كلمة وحدة تربط كلماتكم، وكم كلمة؟', text: LK, acts: [1, 2, 3, 4, 5, 6, 7, 8, 9, 0, 10], x: { lk: 1, st: 1, o: NONE } }, WOOD), edge: W }, linkwait: { st: card('key', { ...LINK, note: 'فريقك يختار، لا تلمّح', text: LK, x: { lk: 2, st: 2, o: '1.n' + NONE.slice(3) } }, WOOD), edge: W },
  linkpoint: { st: card('keys', { ...LINK, note: 'باقي محاولتين', text: 'سفر  2', acts: [...Array(27).keys()], x: { lk: 1, st: 1, o: '1.n' + NONE.slice(3), m: [{ c: 12, p: 'fahd', k: 1 }, { c: 18, p: 'reem', k: 2 }], me: 12, go: 0, e: 1, w: 'باقي ريم' } }, WOOD), edge: W },
  tilt: { st: card('tilt', { title: 'على جبيني', text: 'جمل' }), edge: G }, draw: { st: card('draw', { title: 'ارسم', text: 'بيت' }), edge: G }, order: { st: card('order', { text: 'رتّب من الأصغر', opts: ['نملة', 'قطة', 'جمل'] }), edge: G },
  pick: { st: card('pick', { text: 'كم عدد الكواكب؟', opts: ['سبعة', 'ثمانية', 'تسعة', 'عشرة'], acts: [0, 1, 2, 3] }), edge: G }, text: { st: card('text', { text: 'خمّن الرسمة' }), edge: G }, keys: { st: card('keys', { text: 'خمّن الكلمة', x: { l: 'كتا', k: '0'.repeat(31), r: [['كتابة', '31211']], m: '' } }), edge: G },
  tiles: { st: card('tiles', { title: 'دورك', note: 'اختر حجرًا', x: { on: 1, w: 'reem', l: 3, r: 5, h: [[3, 4, 1], [5, 5, 2], [1, 2, 0], [6, 0, 0], [3, 5, 3]], b: 'سحب' } }), edge: '#0C4C3A' }, hold: { st: card('hold', { title: 'كلمتك', text: 'وردة', x: {} }), edge: '#8E2A22', plain: '#B8432E' },
  role: { st: card('hold', { title: 'دورك', text: 'الحارس', x: { gr: 'night', b: 'عرفت', d: 'تمام', h: 'اضغط وشوف', l: 'لا أحد يشوفها', n: 'تحمي واحدًا كل ليلة' } }), edge: '#101A3A' }, night: { st: card('pick', { text: 'مين تحمي؟', opts: NAMES, acts: [0, 1, 2, 3, 4], x: { gr: 'night', who: WHO, b: 'اختر', h: 'دورك', my: { t: 'الحارس', n: '' } } }), edge: '#101A3A' },
  say: { st: card('say', { title: 'دورك تسأل فهد', text: 'اسأله عن شي في البيت', opts: ['سألته'], acts: [0], x: { gr: 'brick', w: 'fahd', f: 'n' } }), edge: '#8E2A22', plain: '#B8432E' }, faces: { st: card('vote', { text: 'مين الدخيل؟', opts: NAMES, self: 4, x: { who: WHO } }), edge: '#8E2A22', plain: '#B8432E' },
  lost: { st: card('wait', { text: 'لحظة' }), lost: true, edge: G }, closed: { st: { ok: false, e: 'closed' }, edge: '#101A3A' }, bad: { st: { ok: false, e: 'code' }, edge: '#101A3A' }
};

// ---- a page's rows of pixels, read by the browser itself
const eyeCtx = await browser.newContext(), eye = await eyeCtx.newPage();
const rows = png => eye.evaluate(async src => {
  const i = new Image(); i.src = src; await i.decode(); const c = document.createElement('canvas'), W = c.width = i.width, H = c.height = i.height, g = c.getContext('2d'); g.drawImage(i, 0, 0);
  return [0, H - 2].map(y => { const d = g.getImageData(0, y, W, 2).data, lo = [255, 255, 255], hi = [0, 0, 0]; for (let k = 0; k < d.length; k++) if (k % 4 < 3) { lo[k % 4] = Math.min(lo[k % 4], d[k]); hi[k % 4] = Math.max(hi[k % 4], d[k]); } return { lo, hi }; });
}, 'data:image/png;base64,' + png.toString('base64'));
const rgb = c => { const m = /^#(..)(..)(..)$/.exec(c.trim()); return m ? m.slice(1).map(x => parseInt(x, 16)) : (c.match(/[\d.]+/g) || []).slice(0, 3).map(Number); };
const same = (a, b, t = 0) => a.length === 3 && a.every((x, i) => Math.abs(x - b[i]) <= t);
const row = (r, e) => same(r.lo, e, 3) && same(r.hi, e, 3);   // the light begins right under the edge: three steps of 255 are not seen
const facts = p => p.evaluate(() => { const m = document.querySelector('meta[name=theme-color]'), d = document.documentElement, b = getComputedStyle(document.body);
  return { theme: m ? m.content : '', html: getComputedStyle(d).backgroundColor, body: b.backgroundColor, wide: d.scrollWidth - innerWidth, tall: d.scrollHeight - innerHeight, over: getComputedStyle(d).overscrollBehaviorY }; });

/** a browser window with a small TV behind it */
async function phone(file, w, h, { theme = 'dark', simple = false, old = false } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 1, hasTouch: true, isMobile: !wk, colorScheme: theme, reducedMotion: 'reduce', locale: 'ar-SA' });
  const it = { ctx, state: null, home: null, errors: [] };
  await ctx.route(/.*/, async r => {
    const u = new URL(r.request().url()), json = o => r.fulfill({ contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/api/state') return it.state === 'hang' ? undefined : it.lost ? r.abort('failed') : json(it.state && it.state.ok && simple ? { ...it.state, sm: 1 } : it.state);
    if (u.pathname === '/1234') {
      let b = read(file).replace('"@people@"', () => PEOPLE).replace('"@room@"', () => JSON.stringify({ sm: simple ? 1 : 0, g: 'اللعبة', ...(it.home ? { h: it.home } : {}) }));
      if (old) b = b.replace(/var\(--/g, 'nothing(--').replace(/env\(/g, 'nothing(').replace(/:[^;{}]*\b\d+dvh/g, ':nothing').replace(/overscroll-behavior/g, 'x-none').replace(/clamp\(/g, 'nothing(');   // a phone that knows none of the new words
      return r.fulfill({ contentType: 'text/html; charset=utf-8', body: b });
    }
    const man = person(u.pathname); if (man) return r.fulfill({ contentType: 'image/webp', body: man });
    const f = /^\/f\/([\w-]+\.woff2)$/.exec(u.pathname), at = f && [path.join(HERE, 'assets/fonts', f[1]), path.join(HERE, '../urtv-fonts/web', f[1])].find(existsSync);
    return at ? r.fulfill({ contentType: 'font/woff2', body: readFileSync(at) }) : r.fulfill({ status: 404, body: '' });
  });
  it.p = await ctx.newPage(); it.p.on('pageerror', e => it.errors.push(e.message));
  it.safe = async s => { if (!wk) await (await ctx.newCDPSession(it.p)).send('Emulation.setSafeAreaInsetsOverride', { insets: s }); };
  it.show = async s => {
    it.state = s.st || null; it.home = s.home || null; it.lost = false;
    await it.p.goto('http://bars.test/1234?l=' + (process.env.PAGE_LANG || 'ar'), { waitUntil: 'commit' });
    await it.p.evaluate(on => { localStorage.clear(); if (on) for (const k of ['urtv.quiz.t.1234', 'urtv.game.t.1234']) localStorage.setItem(k, 'TOK'); }, !!s.st);
    await it.p.reload();
    if (s.st && s.st !== 'hang') await it.p.waitForFunction(() => { const a = document.getElementById('app').getAttribute('data-s'); return a && a !== 'loading' && a !== 'join'; }, null, { timeout: 8000 });
    if (s.lost) { it.lost = true; await it.p.waitForFunction(() => getComputedStyle(document.getElementById('net')).display === 'block', null, { timeout: 15000 }); }
    await it.p.evaluate(() => document.fonts.ready);
  };
  return it;
}
/** our letters, as the TV serves them (/f/ from the games' server, /fonts/ from the home's) */
const letters = r => { const f = /^\/(?:f|fonts)\/([\w-]+\.woff2)$/.exec(new URL(r.request().url()).pathname), at = f && [path.join(HERE, 'assets/fonts', f[1]), path.join(HERE, '../urtv-fonts/web', f[1])].find(existsSync); return at ? readFileSync(at) : null; };
async function look(tag, it, edge, shot) {
  if (/ join /.test(tag)) check(tag + ': it opens at its top', await it.p.evaluate(() => scrollY === 0 && getComputedStyle(document.documentElement).overflowAnchor !== 'auto'));   // R-1358
  const e = rgb(edge), png = await it.p.screenshot(), f = await facts(it.p), [t, b] = await rows(png);
  if (shot && SHOTS) { writeFileSync(path.join(SHOTS, shot + '.png'), png); seen[shot] = f; writeFileSync(path.join(SHOTS, 'bars.json'), JSON.stringify(seen)); }
  if (process.env.PAGES) return f;
  const other = await foreign(it.p); check(tag + ': every word in our letters (R-1368)', !other.length, other.slice(0, 5));
  check(tag + ': html, body and theme-color are the state\'s one colour', same(rgb(f.html), e) && same(rgb(f.body), e) && same(rgb(f.theme), e), [edge, f.html, f.body, f.theme]);
  check(tag + ': the first row of pixels is that colour', row(t, e), t); if (f.tall <= 0) check(tag + ': the last row of pixels is that colour', row(b, e), b);   // a longer page goes on under the lower bar: its end is looked at below
  check(tag + ': nothing wider than the phone', f.wide <= 0, f.wide); check(tag + ': pulling the page shows nothing else', f.over === 'none' || f.over === undefined || !!it.old, f.over);
  if (f.tall > 0) { await it.p.evaluate(() => scrollTo(0, 1e6)); const [, z] = await rows(await it.p.screenshot()); check(tag + ': scrolled to its end, the last row is that colour', row(z, e), z); }
  return f;
}

const only = process.env.ONLY ? new RegExp(process.env.ONLY) : /./, scrolls = [];
for (const [file, name, STATES] of [['assets/quiz/play.html', 'quiz', QUIZ], ['assets/quiz/game.html', 'party', PARTY]]) for (const simple of [false, true]) for (const [w, h] of SIZES) {
  const it = await phone(file, w, h, { simple, theme: simple ? 'light' : 'dark' });
  for (const [s, o] of Object.entries(STATES)) {
    const tag = `${name}${simple ? ' simple' : ''} ${s} ${w}x${h}`; if (!only.test(tag)) continue;
    try {
      await it.show(o); const edge = !simple ? o.edge : name === 'quiz' ? o.edge : /^#(101A3A|0C4C3A)$/.test(o.edge) ? '#14735A' : o.plain || o.edge;
      const f = await look(tag, it, edge, `${name}${simple ? '-simple' : ''}-${s}-${w}`); if (f.tall > 0) scrolls.push(`${tag} +${f.tall}`);
    } catch (e) { check(tag, false, e.message.split('\n')[0]); }
  }
  check(`${name}${simple ? ' simple' : ''} ${w}x${h}: no script error`, !it.errors.length, it.errors); await it.ctx.close();
}
const all = !process.env.PAGES && !process.env.SIZE && !process.env.ONLY;   // one size or one state: the pictures only

// ---- the phone set to light, a browser that knows neither variables nor env() nor dvh, and the state changing under the open page
if (all) for (const [tag, o] of [['a light phone', { theme: 'light' }], ['an old phone', { old: true }]]) for (const [file, STATES] of [['assets/quiz/play.html', QUIZ], ['assets/quiz/game.html', PARTY]]) {
  const it = await phone(file, 390, 844, o); it.old = o.old; for (const s of Object.keys(STATES).filter(x => /^(join|lobby|question|right|wrong|end|vote|say|linkpoint)$/.test(x))) { await it.show(STATES[s]); await look(`${tag}: ${path.basename(file)} ${s}`, it, STATES[s].edge); } await it.ctx.close();
}
if (all) { const it = await phone('assets/quiz/play.html', 390, 844); await it.show(QUIZ.question);
  for (const s of ['right', 'question', 'wrong', 'end', 'first', 'closed']) { it.state = { ...QUIZ[s].st, v: 'v' + s }; await it.p.waitForFunction(c => document.querySelector('meta[name=theme-color]').content === c, QUIZ[s].edge, { timeout: 5000 }); await look('the game goes on, ' + s, it, QUIZ[s].edge); }
  await it.ctx.close(); }

// ---- an iPhone's safe areas: nothing to tap under the home bar or the notch, standing and lying
if (all && !wk) for (const [file, name, STATES] of [['assets/quiz/play.html', 'quiz', QUIZ], ['assets/quiz/game.html', 'party', PARTY]]) for (const [w, h, s] of [[390, 844, { top: 59, bottom: 34, left: 0, right: 0 }], [844, 390, { top: 0, bottom: 21, left: 59, right: 59 }]]) {
  const it = await phone(file, w, h); await it.safe(s);
  for (const [k, o] of Object.entries(STATES)) {
    await it.show(o); const f = await look(`${name} ${k} ${w}x${h} with safe areas`, it, o.edge, w === 844 || k === 'join' || k === 'question' ? `${name}-safe-${k}-${w}` : '');
    const under = await it.p.evaluate(s => { const out = [], add = (e, why) => out.push((e.id || e.className) + ' ' + why); const all = [...document.querySelectorAll('.app button, .app input, #net')].filter(e => e.offsetWidth);
      for (const e of all) { const r = e.getBoundingClientRect(); if (r.left < s.left - 6 || r.right > innerWidth - s.right + 6) add(e, 'beside'); }
      const y0 = scrollY; scrollTo(0, 1e6); for (const e of all) if (e.getBoundingClientRect().bottom > innerHeight - s.bottom + .5) add(e, 'under the home bar'); scrollTo(0, 0); for (const e of all) if (e.getBoundingClientRect().top < s.top - .5) add(e, 'under the clock'); const go = document.querySelector('.stick .go2'); if (go && go.getBoundingClientRect().bottom > innerHeight - s.bottom + .5) add(go, 'under the home bar, the page not scrolled'); return out; }, s);
    check(`${name} ${k} ${w}x${h}: nothing to tap under the home bar, the clock or the notch`, !under.length, under.slice(0, 4));
  }
  await it.ctx.close();
}

// ---- R-1340: the TV is gone: the line that says so is over nothing one can tap; «خروج» still takes the finger
if (all) for (const [file, name, STATES] of [['assets/quiz/play.html', 'quiz', QUIZ], ['assets/quiz/game.html', 'party', PARTY]]) {
  const it = await phone(file, 390, 844);
  for (const [k, o] of Object.entries(STATES).filter(([, o]) => o.st && o.st.ok)) {
    it.lost = false; await it.show(o); if (!await it.p.$('#leave')) continue;
    it.lost = true; await it.p.waitForFunction(() => { const n = document.getElementById('net'); return n.style.display === 'block' && n.textContent; }, null, { timeout: 15000 });
    const hit = await it.p.evaluate(() => { const b = document.getElementById('leave'), n = document.getElementById('net'); b.scrollIntoView({ block: 'nearest' }); const r = b.getBoundingClientRect(), q = n.getBoundingClientRect(), at = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2); return { taps: at === b || b.contains(at), seen: q.bottom <= r.top || q.top >= r.bottom }; });
    const over = await it.p.evaluate(() => { scrollTo(0, 0); return document.getElementById('app').getBoundingClientRect().top >= document.getElementById('net').getBoundingClientRect().bottom - .5; });
    check(`${name} ${k}: the line of a lost connection lies over nothing (R-1369)`, over);
    check(`${name} ${k}: with the TV gone «خروج» is seen and takes the finger`, hit.taps && hit.seen, hit);
  }
  await it.ctx.close();
}

// ---- R-1369: a message alone on the page stands in its middle, and a wrong code says what to do
if (all) for (const [file, name, STATES] of [['assets/quiz/play.html', 'quiz', QUIZ], ['assets/quiz/game.html', 'party', PARTY]]) for (const k of ['bad', 'closed']) {
  const it = await phone(file, 390, 844); await it.show(STATES[k]);
  const r = await it.p.evaluate(() => { const a = [...document.querySelector('.mid').children].filter(e => e.offsetHeight).map(e => e.getBoundingClientRect()); return { at: (a[0].top + a[a.length - 1].bottom) / 2 / innerHeight, t: document.querySelector('.mid').textContent }; });
  check(`${name} ${k}: the words are in the middle of the page`, r.at > .4 && r.at < .6 && (k !== 'bad' || /صوّر رمز التلفزيون/.test(r.t)), r); await it.ctx.close();
}

// ---- the home's own phone pages (PhoneApi), in the soft dark and in the light the person chose
const DIR = 'android/launcher/src/main/assets/phone';
for (const f of readdirSync(path.join(ROOT, DIR)).filter(x => x.endsWith('.html'))) for (const theme of ['dark', 'light']) for (const [w, h] of SIZES) {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 1, isMobile: !wk, colorScheme: theme === 'dark' ? 'light' : 'dark' });
  await ctx.addInitScript(t => { try { localStorage.setItem('urtvTheme', t); } catch (e) {} }, theme);
  await ctx.route(/.*/, r => new URL(r.request().url()).pathname === '/p' ? r.fulfill({ contentType: 'text/html; charset=utf-8', body: read(DIR + '/' + f) }) : letters(r) ? r.fulfill({ contentType: 'font/woff2', body: letters(r) }) : r.fulfill({ status: 404, contentType: 'application/json', body: '{}' }));
  const it = { p: await ctx.newPage(), old: true }; await it.p.goto('http://bars.test/p'); await it.p.waitForTimeout(60);
  await look(`${f} ${theme} ${w}x${h}`, it, /^index/.test(f) ? (theme === 'dark' ? '#070e0b' : '#f4f0e8') : theme === 'dark' ? '#1e2126' : '#ecedef', w === 390 ? `home-${f.replace('.html', '')}-${theme}` : ''); await ctx.close();
}
// ---- the two small pages of the games' server: a wrong code, too many tries
for (const name of ['LOCKED_PAGE', 'WRONG_CODE']) { const src = new RegExp(name + ' = "(.*)";').exec(read('android/app/src/main/java/sa/urtv/screensaver/QuizServer.java'))[1].replace(/\\"/g, '"');
  for (const [w, h] of SIZES) { const ctx = await browser.newContext({ viewport: { width: w, height: h }, isMobile: !wk, colorScheme: 'dark' }), it = { p: await ctx.newPage(), old: true }; await ctx.route(/.*/, r => new URL(r.request().url()).pathname === '/1234' ? r.fulfill({ contentType: 'text/html; charset=utf-8', body: src }) : letters(r) ? r.fulfill({ contentType: 'font/woff2', body: letters(r) }) : r.fulfill({ status: 404, body: '' }));
    await it.p.goto('http://bars.test/1234'); await it.p.evaluate(() => document.fonts.ready); await look(`${name} ${w}x${h}`, it, '#101A3A', w === 390 ? 'small-' + name : ''); await ctx.close(); } }

console.log(`longer than the phone, so they scroll (${scrolls.length}): ` + scrolls.join(', '));
if (process.env.PAGES) { console.log('pictures only'); process.exit(0); }
console.log(failed ? `${failed} failed, ${passed} passed` : `all passed (${passed})`);
await browser.close(); process.exit(failed ? 1 : 0);
