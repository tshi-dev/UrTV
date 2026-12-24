// 4.5 «ختمة البيت»: its page on the phone (/k, assets/phone/khatma.html) in a real browser, offline, both languages, on a small phone too. The TV is a stub that keeps one khatma
// the way KhatmaRule does (a press says what was seen; the first keeps the part). One press takes, one marks, one takes back; the way back; the second of two phones is told; a TV
// that is off is one kind line and the last list stays; the page opened again has it all.
//   SHOTS=folder CHROMIUM=/path/to/chromium node tests/khatma_phone.test.mjs
import { chromium } from 'playwright';
import { mkdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), HTML = readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone/khatma.html'), 'utf8');
const NONCE = 'n0nce123', CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {});

/** the TV: one khatma for every phone of a test */
function tv(names = [], parts = 'f '.repeat(30).trim().split(' '), more = {}) {
  const T = { id: 'k1', active: true, on: '', goal: '', share: 0, next: names.length + 1, people: names.map((name, i) => ({ id: i + 1, name })), parts: [...parts], past: [], off: false, guests: false, known: [], en: false, ...more };
  const twin = p => T.people.filter(x => x.name.toLowerCase() === p.name.toLowerCase() && x.id <= p.id).length;
  T.say = () => { const done = T.parts.filter(p => p[0] === 'd').length, whole = T.active && done === 30;
    return { ok: true, id: T.id, active: T.active, whole, on: whole ? '2026-12-24' : '', done, goal: whole ? '' : T.goal, share: T.share, people: T.people.map(p => ({ ...p, twin: twin(p) })), parts: T.parts, past: T.past,
      until: T.goal && !whole ? (T.goal[0] === 'r' ? (T.en ? 'by the end of Ramadan' : 'إلى نهاية رمضان') : T.en ? 'by 31 December' : 'إلى ٣١ ديسمبر') : '', goalSay: T.goal ? (T.en ? '31 December' : '٣١ ديسمبر') : '',
      onSay: whole ? (T.en ? '24 December 2026' : '٢٤ ديسمبر ٢٠٢٦') : '', before: T.past.length ? (T.en ? '1 khatma before it: 19 March 2026' : 'قبلها ختمة واحدة: ١٩ مارس ٢٠٢٦') : '',
      ...(T.ended && !T.active ? { ended: T.ended.id } : {}), ...(T.out && !T.people.some(p => p.id === T.out.p.id) ? { out: T.out.p } : {}) }; };   // KhatmaJson.back
  T.look = () => ({ ...T.say(), known: T.known, begins: T.parts.map((_, i) => ['سورة', i + 1]), monthSay: T.en ? '31 December' : '٣١ ديسمبر', ramadan: 'r2027-03-08' });
  T.press = b => {
    const was = JSON.stringify([T.parts, T.people, T.goal, T.active, T.share]); let word = 'ok', who = 0;
    if (b.op === 'start') { if (T.active && !T.say().whole) word = 'same'; else { if (T.say().whole) T.past.push('2026-12-24'); T.id += 'x'; T.active = true; T.parts = T.parts.map(() => 'f'); T.goal = ''; T.ended = T.out = null; } }
    else if (b.op === 'unstop') { if (T.ended && T.ended.id === b.id) { Object.assign(T, T.ended, { active: true }); T.ended = null; } else word = T.id === b.id ? 'same' : 'old'; }
    else if (b.op === 'undrop') { if (T.out && T.out.p.id === b.who) { T.people.splice(T.out.at, 0, T.out.p); T.parts = T.out.parts; T.out = null; who = b.who; } else word = 'old'; }
    else if (b.op === 'name') { if (T.people.length >= 12) word = 'full'; else T.people.push({ id: who = T.next++, name: b.name }); }
    else if (b.op === 'rename') T.people.find(p => p.id === b.who).name = b.name;
    else if (b.op === 'drop') { T.out = { at: T.people.findIndex(p => p.id === b.who), p: T.people.find(p => p.id === b.who), parts: [...T.parts] }; T.people = T.people.filter(p => p.id !== b.who); T.parts = T.parts.map(p => p === 't' + b.who ? 'f' : p === 'd' + b.who ? 'd0' : p); }
    else if (b.id !== T.id) word = 'old';
    else if (b.op === 'part') word = T.parts[b.part - 1] === b.to ? 'same' : T.parts[b.part - 1] !== b.was ? 'late' : (T.parts[b.part - 1] = b.to, 'ok');
    else if (b.op === 'share') { T.share = 7; T.given = []; let k = 0; T.parts = T.parts.map((p, i) => p === 'f' ? (T.given.push(i), 't' + T.people[k++ % T.people.length].id) : p); }
    else if (b.op === 'unshare') { T.given.forEach(i => { T.parts[i] = 'f'; }); T.share = 0; }
    else if (b.op === 'goal') T.goal = b.goal === 'month' ? 'm2026-12-31' : b.goal ? 'r2027-03-08' : '';
    else if (b.op === 'stop') { T.ended = { id: T.id, parts: [...T.parts], goal: T.goal }; T.active = false; T.id = ''; T.parts = T.parts.map(() => 'f'); T.goal = ''; }
    return { ...T.say(), word, who, moved: was !== JSON.stringify([T.parts, T.people, T.goal, T.active, T.share]) };
  };
  return T;
}

async function boot(T, { en = false, w = 390, h = 844, scheme = 'dark', session = true, hash = '', me = 0 } = {}) {
  T.en = en;
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 2 }), S = { posts: [], errors: [], ctx, T };
  await ctx.route('**/*', async r => {
    const u = new URL(r.request().url()), body = r.request().postData(), json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/k') return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: (en ? HTML.replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : HTML).replace('__NONCE__', NONCE) });
    if (u.pathname.startsWith('/fonts/') && process.env.FONTS_DIR) return r.fulfill({ path: path.join(process.env.FONTS_DIR, path.basename(u.pathname)) }).catch(() => r.abort());
    if (!u.pathname.startsWith('/api/') || T.off) return r.abort();
    if (u.pathname === '/api/pair') return json({ ok: true, id: 'x' });
    if (u.pathname === '/api/pair/status') return json(T.pairing || { ok: true, status: 'approved', session: 's1' });
    if (r.request().headers()['x-urtv-session'] !== 's1' || T.gone) { S.refused = (S.refused || 0) + 1; return json({ ok: false, error: 'no_session' }); }
    if (T.guests) return json({ ok: false, error: 'guests_on' });
    if (body === null) return json(T.look());
    const b = JSON.parse(body); S.posts.push(b);
    const said = T.press(b);
    if (T.slow) await new Promise(f => setTimeout(f, T.slow));   // a weak Wi-Fi
    return json(said);
  });
  const p = S.p = await ctx.newPage();
  p.on('pageerror', e => S.errors.push(e.message));
  await p.addInitScript(([s, t, m]) => { try { if (s) sessionStorage.setItem('urtv', 's1'); localStorage.setItem('urtvTheme', t); if (m && !localStorage.getItem('urtvKhatma')) localStorage.setItem('urtvKhatma', m); } catch (e) { } }, [session, scheme, me ? String(me) : '']);
  await p.goto('http://tv.test/k' + hash);
  await p.waitForTimeout(250);
  return S;
}
const shot = (S, n, full = true) => process.env.SHOTS ? S.p.screenshot({ path: path.join(process.env.SHOTS, n + '.png'), fullPage: full }) : null;
const text = (S, id) => S.p.textContent('#' + id), tile = (S, n) => S.p.locator('#grid button').nth(n - 1), rest = S => S.p.waitForTimeout(180);
const ok = async S => await S.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('button, input, select')].every(b => !b.offsetParent || b.getBoundingClientRect().height >= 44));
const FAMILY = ['أبو محمد', 'أم محمد', 'سالم', 'نورة', 'فهد'], GOING = [...'111111', ...'222222', ...'3333', ...'4444', ...'555'].map((w, i) => ([0, 1, 2, 3, 4, 6, 7, 8, 9, 12, 13, 16].includes(i) ? 'd' : 't') + w).concat(Array(7).fill('f'));

for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', names = en ? ['Abu Mohammed', 'Um Mohammed', 'Salem', 'Noura', 'Fahad'] : FAMILY;
  let S = await boot(tv(names, GOING, { goal: 'r2027-03-08' }), { en, me: 3 }), { p, T } = S;
  check(`${l}: twelve of thirty, what is left and until when`, await text(S, 'left') === (en ? '18 juz left' : 'باقي ١٨ جزء') && await text(S, 'until') === (en ? 'by the end of Ramadan' : 'إلى نهاية رمضان') && await p.locator('#ring line').count() === 30, await text(S, 'left'));
  check(`${l}: the name this phone presses for is the one it had`, await p.locator('#names button[aria-pressed="true"]').textContent() === names[2]);
  check(`${l}: nothing runs off the page and everything pressed is 44 px or more`, await ok(S));
  const all = await p.evaluate(() => document.body.innerText);
  check(`${l}: one language on the page`, en ? !/[؀-ۿ]/.test(all) : !/[A-Za-z]{3}/.test(all), all.slice(0, 300));
  await shot(S, `phone-khatma-${l}`);
  await tile(S, 25).click(); await rest(S);
  check(`${l}: one press and the part is theirs, one more and it is read, and the page says so`, T.parts[24] === 't3' && /25|٢٥/.test(await text(S, 'state')) && (await text(S, 'state')).includes(names[2]));
  await shot(S, `phone-khatma-took-${l}`, false);
  await tile(S, 25).click(); await rest(S);
  check(`${l}: … read`, T.parts[24] === 'd3' && await text(S, 'left') === (en ? '17 juz left' : 'باقي ١٧ جزء'), T.parts[24]);
  await tile(S, 25).click(); await rest(S);
  check(`${l}: a press too many is taken back by the same press`, T.parts[24] === 't3');
  await p.click('#undo'); await rest(S);
  check(`${l}: and undo gives back what the last press changed`, T.parts[24] === 'd3' && !await p.isVisible('#undo'));
  await tile(S, 25).click(); await rest(S); await p.click('#free'); await rest(S);
  check(`${l}: a part is free again by one press`, T.parts[24] === 'f');
  T.parts[25] = 't4';   // another phone took it, and this one still shows it free
  await tile(S, 26).click(); await rest(S);
  check(`${l}: two phones on one part: the first keeps it, this one is told whose it is and sees the fresh list`, T.parts[25] === 't4' && (await text(S, 'state')).includes(names[3]) && await tile(S, 26).locator('small').textContent() === names[3], await text(S, 'state'));
  await shot(S, `phone-khatma-late-${l}`, false);
  await p.click('#share'); await rest(S);
  check(`${l}: the rest shared out by one press, and taken back by one`, !T.parts.includes('f') && !await p.isVisible('#share'));
  await p.click('#undo'); await rest(S);
  check(`${l}: … back`, T.parts.filter(x => x === 'f').length === 6 && T.parts[25] === 't4', T.parts.join());
  await p.selectOption('#goal', 'month'); await rest(S);
  check(`${l}: a goal by its word`, T.goal === 'm2026-12-31' && S.posts.at(-1).goal === 'month');
  await p.click('#names button[aria-pressed="true"]'); await p.fill('#name', 'Sara'); await p.click('#nameGo'); await rest(S);
  check(`${l}: the chosen name pressed again: it is changed`, T.people[2].name === 'Sara' && await tile(S, 13).locator('small').textContent() === 'Sara');
  await p.click('#names button:last-child'); await p.fill('#name', '  <b>Omar</b>  & sons '); await p.click('#nameGo'); await rest(S);
  check(`${l}: a new name, as text whatever is in it, and the phone presses for it now`, T.people.at(-1).name === '<b>Omar</b> & sons' && await p.locator('#names button[aria-pressed="true"]').textContent() === '<b>Omar</b> & sons' && await p.locator('#names b').count() === 0);
  T.off = true; await tile(S, 30).click(); await rest(S);
  const line = await text(S, 'state');
  check(`${l}: a TV that is off: one kind line, and the last list stays`, /off or out of reach|مطفي أو بعيد/.test(line) && await p.isVisible('#grid'), line);
  await shot(S, `phone-khatma-off-${l}`, false);
  T.off = false; await p.reload(); await rest(S);
  check(`${l}: opened again: it is all there, with the same name chosen`, await p.locator('#names button[aria-pressed="true"]').textContent() === '<b>Omar</b> & sons' && T.parts[29] === 'f' && await tile(S, 1).getAttribute('class') === 'd');
  T.guests = true; await p.reload(); await rest(S);
  check(`${l}: with guests in the house: one line and no name`, !await p.isVisible('#app') && /guests|ضيوف/.test(await text(S, 'state')) && !(await p.evaluate(() => document.body.innerText)).includes(names[0]));
  check(`${l}: no script error`, S.errors.length === 0, S.errors.join()); await S.ctx.close();

  // ---- before one, and at the end of one
  T = tv([], undefined, { active: false, id: '', known: names.slice(0, 2), past: ['2026-03-19'] }); S = await boot(T, { en }); p = S.p;
  check(`${l}: none yet: one press starts it, the names the TV knows are offered`, await p.isVisible('#start') && !await p.isVisible('#grid') && await p.locator('#names button').count() === 3 && await ok(S));
  await shot(S, `phone-khatma-none-${l}`);
  await p.locator('#names button').nth(0).click(); await rest(S); await p.click('#start'); await rest(S);
  check(`${l}: started, with the name that was pressed`, T.active && T.people[0].name === names[0] && await p.isVisible('#grid') && !await p.isVisible('#start'));
  T.parts = T.parts.map((_, i) => i < 29 ? 'd1' : 't1'); await p.reload(); await rest(S); await tile(S, 30).click(); await rest(S);
  check(`${l}: the thirtieth: a calm end with its day, and one press for a new one`, await p.isVisible('#end') && await text(S, 'endD') === (en ? '24 December 2026' : '٢٤ ديسمبر ٢٠٢٦') && await p.isVisible('#start') && !await p.isVisible('#grid') && await p.isVisible('#undo'));
  await shot(S, `phone-khatma-end-${l}`);
  await p.click('#see'); await rest(S); await tile(S, 30).click(); await rest(S);
  check(`${l}: the last press was a mistake: the parts are still there, and it goes on`, T.parts[29] === 't1' && !await p.isVisible('#end') && await p.isVisible('#more'));
  p.on('dialog', d => d.accept());
  await p.click('#stop'); await rest(S);
  check(`${l}: ended on purpose, the names stay`, !T.active && T.people.length === 1 && await p.isVisible('#start'));
  check(`${l}: no script error to the end`, S.errors.length === 0, S.errors.join()); await S.ctx.close();
}

// a small phone, long names, two of one name, light; nobody named; more than one name and none chosen; the TV's code
{
  const LONG = ['عبدالرحمن بن عبدالمجيد', 'Abdulrahman Al-Humaidan', 'أبو محمد', 'أبو محمد', 'سالم', 'نورة', 'فهد', 'ريم', 'لمى', 'خالد', 'الجدة', 'Sara'];
  let S = await boot(tv(LONG, Array.from({ length: 30 }, (_, i) => (i % 3 ? 't' : 'd') + (i % 12 + 1))), { w: 320, h: 568, scheme: 'light', me: 4 });
  check('320 px, twelve long names: nothing runs off, the twelfth is the last', await ok(S) && await S.p.locator('#names button').count() === 12 && await S.p.locator('#names button[aria-pressed="true"]').textContent() === 'أبو محمد ٢');
  await shot(S, 'phone-khatma-small-light'); await S.ctx.close();
  S = await boot(tv(FAMILY)); await tile(S, 4).click(); await rest(S);
  check('nobody chosen yet: the page asks for whom, and nothing is sent', S.posts.length === 0 && await text(S, 'state') === 'تقرأ باسم مين؟'); await S.ctx.close();
  S = await boot(tv()); await tile(S, 4).click(); await rest(S);
  check('no names at all: a press is a part read', S.T.parts[3] === 'd0'); await tile(S, 4).click(); await rest(S); check('… and back', S.T.parts[3] === 'f'); await S.ctx.close();
  S = await boot(tv(FAMILY), { session: false, hash: '#' + 'a'.repeat(32) }); await S.p.waitForTimeout(1500);
  check('the TV’s code pairs and opens the khatma, and is gone from the address', await S.p.isVisible('#grid') && !S.p.url().includes('#')); await S.ctx.close();
  S = await boot(tv(FAMILY), { session: false });
  check('no session: one line that says where the code is', await S.p.isVisible('#none') && !await S.p.isVisible('#app')); await S.ctx.close();
}
// ---- what the review of 24 December found on this page (R-814 to R-817)
for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', names = en ? ['Salem', 'Noura'] : ['سالم', 'نورة'];
  let S = await boot(tv(names, undefined, { pairing: { ok: true, status: 'full' } }), { en, session: false, hash: '#' + 'a'.repeat(32) }); await S.p.waitForTimeout(1500);
  check(`${l}: the TV said yes and holds five phones already: the page says that, not that the request ended (R-814)`, /عدد الجوالات المتصلة وصل حدّه|Too many phones are connected/.test(await text(S, 'state')), await text(S, 'state')); await S.ctx.close();

  S = await boot(tv(names, undefined, { guests: true }), { en });
  check(`${l}: opened while the guests are here: the line, and no khatma`, !await S.p.isVisible('#app') && /guests|ضيوف/.test(await text(S, 'state')));
  S.T.guests = false; await S.p.waitForSelector('#grid', { state: 'visible', timeout: 7000 }).catch(() => { });
  check(`${l}: they left: the khatma is there by itself, and the line is gone (R-815)`, await S.p.isVisible('#grid') && await text(S, 'state') === '', await text(S, 'state')); await S.ctx.close();

  const T = tv([], undefined, { active: false, id: '', known: names, slow: 350 }); S = await boot(T, { en });
  await S.p.locator('#names button').nth(1).dblclick(); await S.p.waitForTimeout(900);
  check(`${l}: a quick double press on a ready name puts it in once (R-816)`, T.people.length === 1 && T.people[0].name === names[1] && await S.p.locator('#names button').count() === 3, JSON.stringify(T.people));
  T.slow = 0; await S.p.locator('#names button').nth(1).click(); await rest(S);
  check(`${l}: … and the next one goes in as before`, T.people.length === 2, JSON.stringify(T.people));
  await S.p.click('#names button:last-child'); await S.p.fill('#name', '');
  await S.p.locator('#name').pressSequentially('Abdulrahman Al Abdulaziz Al Mutlaq');
  check(`${l}: the name's box takes what the TV keeps, twenty four letters (R-817)`, await S.p.inputValue('#name') === 'Abdulrahman Al Abdulaziz', await S.p.inputValue('#name'));
  await S.p.fill('#name', "$& a$`b$'"); await S.p.click('#nameGo'); await rest(S);
  check(`${l}: a name with a dollar sign in it is said as it is`, (await text(S, 'state')).includes("$& a$`b$'"), await text(S, 'state'));
  check(`${l}: no script error in any of it`, S.errors.length === 0, S.errors.join()); await S.ctx.close();
}
// ---- R-818: the two presses that take something away come back by one press too, until a new khatma starts
for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', names = en ? ['Salem', 'Noura', 'Fahad'] : ['سالم', 'نورة', 'فهد'], T = tv(names, ['d1', 't2', ...'f '.repeat(28).trim().split(' ')], { goal: 'r2027-03-08' }), S = await boot(T, { en, me: 1 }), { p } = S;
  p.on('dialog', d => d.accept());
  await p.click('#stop'); await rest(S);
  check(`${l}: the khatma ended by a hasty yes: the page says so with undo beside it`, !T.active && await p.isVisible('#undo') && (await text(S, 'state')).length > 5 && !await p.isVisible('#bring'), await text(S, 'state'));
  await shot(S, `phone-khatma-ended-${l}`, false);
  await p.click('#undo'); await rest(S);
  check(`${l}: … and it is all there again`, T.active && T.parts[0] === 'd1' && T.parts[1] === 't2' && T.goal && await p.isVisible('#grid') && S.posts.at(-1).op === 'unstop' && !await p.isVisible('#undo'), JSON.stringify(S.posts.at(-1)));
  await p.click('#stop'); await rest(S); await p.reload(); await rest(S);
  check(`${l}: the next day, or on another phone, one button brings it back`, await p.isVisible('#bring') && await p.isVisible('#start') && await ok(S) && await text(S, 'bring') === (en ? 'Bring back the khatma you ended' : 'رجّعوا الختمة اللي أنهيتوها'), await text(S, 'bring').catch(() => ''));
  await shot(S, `phone-khatma-bring-${l}`);
  await p.click('#bring'); await rest(S);
  check(`${l}: … by one press, and the button is gone`, T.active && T.parts[0] === 'd1' && !await p.isVisible('#bring'));
  await p.locator('#names button').nth(1).click(); await p.locator('#names button').nth(1).click(); await p.click('#nameOut'); await rest(S);
  check(`${l}: a name taken out: undo beside the line, and no second button for the same thing`, T.people.length === 2 && T.parts[1] === 'f' && await p.isVisible('#undo') && await p.locator('#names button').count() === 3, await p.textContent('#names'));
  await p.click('#undo'); await rest(S);
  check(`${l}: … it is back at its place with its part`, T.people.map(x => x.name).join() === names.join() && T.parts[1] === 't2' && await tile(S, 2).locator('small').textContent() === names[1]);
  await p.locator('#names button').nth(1).click(); await p.click('#nameOut').catch(() => { }); await rest(S);
  if (T.people.length === 3) { await p.locator('#names button').nth(1).click(); await p.click('#nameOut'); await rest(S); }
  await p.reload(); await rest(S);
  const chip = p.locator('#names button').filter({ hasText: en ? 'Bring Noura back' : 'رجّعوا نورة' });
  check(`${l}: after that visit a button among the names brings it back`, await chip.count() === 1 && await ok(S), await p.textContent('#names'));
  await shot(S, `phone-khatma-name-back-${l}`);
  await chip.click(); await rest(S);
  check(`${l}: … by one press`, T.people.length === 3 && T.parts[1] === 't2' && await p.locator('#names button').count() === 4, await p.textContent('#names'));
  await p.click('#stop'); await rest(S); await p.click('#start'); await rest(S);
  check(`${l}: a new khatma starts: nothing of the old one is offered`, T.active && !await p.isVisible('#bring') && !await p.isVisible('#undo') && await p.locator('#names button').count() === 4);
  check(`${l}: no script error in any of that`, S.errors.length === 0, S.errors.join()); await S.ctx.close();
}
{   // a page of yesterday, its session over, and the TV's code read again: the old session's answer never writes over the waiting
  const S = await boot(tv(FAMILY, undefined, { gone: true, pairing: { ok: true, status: 'waiting' } }), { hash: '#' + 'a'.repeat(32) }); await S.p.waitForTimeout(6000);
  check('while the TV is asked, the page only waits (R-815)', !await S.p.isVisible('#none') && /ننتظر/.test(await text(S, 'state')) && !S.refused, await text(S, 'state') + ' ' + S.refused);
  S.T.gone = false; S.T.pairing = null; await S.p.waitForTimeout(1600);
  check('… and the yes opens the khatma', await S.p.isVisible('#grid')); await S.ctx.close();
}
await browser.close();
console.log('khatma phone page:', failed ? failed + ' FAILED' : 'all good');
process.exit(failed ? 1 : 0);
