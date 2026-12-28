// «الجوال والأذان»: its page on the phone (/n, assets/phone/adhan.html) in a real browser, offline, both languages, on a small phone too. The TV is a stub with AdhanPhone's answers.
// Asked once on the TV; the five prayers with their times; nothing is sent before «save», one press brings it back; a recording cut (an mp3 between its own frames, a wav anew), named and
// given to a prayer; a refused file changes nothing; the tilawah and what is kept for later; and the same page as a linked phone has it: small pieces, an answer that got lost.
//   SHOTS=folder CHROMIUM=/path/to/chromium node tests/adhan_phone.test.mjs
import { chromium } from 'playwright';
import { mkdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), HTML = readFileSync(path.join(ROOT, 'android/launcher/src/main/assets/phone/adhan.html'), 'utf8');
const NONCE = 'n0nce123', CSP = `default-src 'none'; script-src 'nonce-${NONCE}'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; font-src 'self'`;   // PhoneApi's
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
if (process.env.SHOTS) mkdirSync(process.env.SHOTS, { recursive: true });
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--autoplay-policy=no-user-gesture-required'] });

// ---- sounds made here: tones, no recording of anybody
const sine = (rate, s) => Float32Array.from({ length: rate * s }, (_, i) => Math.sin(i / rate * 2 * Math.PI * 330) * (.25 + .7 * Math.abs(Math.sin(i / rate * 1.3))));
const wavFile = s => { const d = sine(8000, s), b = Buffer.alloc(44 + d.length * 2); b.write('RIFF', 0); b.writeUInt32LE(36 + d.length * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(8000, 24); b.writeUInt32LE(16000, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(d.length * 2, 40); d.forEach((x, i) => b.writeInt16LE(x * 32767, 44 + i * 2)); return b; };
/** silent MPEG-1 layer III frames, 128 kbit/s at 44.1 kHz (417 bytes, 26.1 ms), after an ID3 tag; each carries its number so a cut can be read */
const mp3File = n => { const id3 = Buffer.concat([Buffer.from('ID3\x03\0\0\0\0\0\x14', 'latin1'), Buffer.alloc(20)]); const f = i => { const b = Buffer.alloc(417); b.set([0xff, 0xfb, 0x90, 0xc4]); b.writeUInt32BE(i, 413); return b; }; const info = f(0); info.write('Info', 21); return Buffer.concat([id3, info, ...Array.from({ length: n }, (_, i) => f(i + 1))]); };

function tv(en, more = {}) {
  const T = { en, may: 'yes', files: [], later: [], posts: [], pieces: [], got: Buffer.alloc(0), up: '', lose: 0, s: { on: true, times: [306, 713, 898, 1023, 1113], adj: '0,0,0,0,0', iqama: '25,20,20,10,20', volume: '60', vol: ['', '', '', '', ''], sound: ['', '', '', '', ''] }, undo: null, playing: false, shown: '', ...more };
  const names = en ? ['Muezzin one', 'Muezzin two', 'Fajr muezzin'] : ['المؤذن الأول', 'المؤذن الثاني', 'مؤذن الفجر'];
  T.title = i => i.startsWith('a:') ? T.files.find(f => 'a:' + f[0] === i)?.[1] : (en ? 'Surah ' : 'سورة ') + i.split(':')[2];
  T.state = () => ({ ok: true, can: 'yes', ...T.s, usual: names[0], fajr: names[2], voices: [[1, names[0], false], [2, names[1], false], [10, names[2], true]], files: T.files, later: T.later.map(i => [i, T.title(i)]), undo: T.undo ? 1 : 0, up: T.up, playing: T.playing, shown: T.shown, piece: 2700, max: T.linked ? 3 << 20 : 60 << 20, linked: !!T.linked });
  T.keep = name => { const id = 7 + T.files.length; T.files.push([id, name.replace(/\.\w+$/, ''), 12, T.got.length]); return id; };
  T.do = o => {
    T.posts.push(o);
    if (T.guests) return { ok: false, e: 'guests' };
    if (o.op === 'ask' && T.may === 'ask') { T.may = 'wait'; return { ok: true, can: 'wait' }; }
    if (T.may !== 'yes') return { ok: true, can: T.may };
    if (o.op === 'save') { T.undo = JSON.stringify(T.s); const adj = T.s.adj.split(',').map(Number); if (o.adj) { T.s.times = T.s.times.map((t, i) => t - adj[i] + +o.adj.split(',')[i]); T.s.adj = o.adj; } if (o.iqama) T.s.iqama = o.iqama; if (o.vol !== undefined) T.s.vol = o.vol.split(','); if (o.sound !== undefined) T.s.sound = o.sound.split(','); }
    if (o.op === 'undo') { T.s = JSON.parse(T.undo); T.undo = null; }
    if (o.op === 'reciters') return { ok: true, r: [['one', en ? 'First reciter' : 'القارئ الأول', ''], ['two', en ? 'Second reciter' : 'القارئ الثاني', '1,3']], s: Array.from({ length: 114 }, (_, i) => (en ? 'Name ' : 'اسم ') + (i + 1)) };
    if (o.op === 'later') T.later = o.list ? o.list.split('|') : [];
    if (o.op === 'play') { T.playing = true; T.shown = T.title(o.item === 'later' ? T.later[0] : o.item); return { ok: true }; }
    if (o.op === 'player') { T.playing = o.do === 'resume'; return { ok: true }; }
    if (o.op === 'delete') T.files = T.files.filter(f => f[0] !== o.id);
    if (o.op === 'piece') {
      const d = Buffer.from(o.d, 'base64'); T.pieces.push(o.at);
      if (o.at !== T.got.length) { if (o.at) return { ok: false, e: 'order', have: T.got.length }; T.got = Buffer.alloc(0); }
      if (T.refuse) return { ok: false, e: T.refuse };
      T.got = Buffer.concat([T.got, d]);
      const last = T.got.length >= o.size; if (last) { T.up = 'check'; setTimeout(() => { T.up = T.bad ? 'format' : 'done:' + T.keep(o.name); }, 300); }
      if (T.lose && T.pieces.length === T.lose) return null;   // it arrived, its answer did not
      return last ? { ok: true, up: 'check' } : { ok: true, have: T.got.length };
    }
    return T.state();
  };
  return T;
}
async function boot(T, { w = 390, h = 844, scheme = 'dark', session = true } = {}) {
  const ctx = await browser.newContext({ viewport: { width: w, height: h }, deviceScaleFactor: 2 }), S = { errors: [], ctx, T };
  let html = T.en ? HTML.replace('<html lang="ar" dir="rtl">', '<html lang="en" dir="ltr">') : HTML;
  if (T.linked) html = html.replace('ADHAN($(\'ad\'), { send: send, upload: upload, en: EN });', 'ADHAN($(\'ad\'), { send: send, en: EN });');
  await ctx.route('**/*', async r => {
    const u = new URL(r.request().url()), q = r.request(), json = o => r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(o) });
    if (u.pathname === '/n') return r.fulfill({ status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': CSP }, body: html.replace('__NONCE__', NONCE) });
    if (u.pathname.startsWith('/fonts/') && process.env.FONTS_DIR) return r.fulfill({ path: path.join(process.env.FONTS_DIR, path.basename(u.pathname)) }).catch(() => r.abort());
    if (!u.pathname.startsWith('/api/') || T.off) return r.abort();
    if (q.headers()['x-urtv-session'] !== 's1') return json({ ok: false, error: 'no_session' });
    if (u.pathname === '/api/audio_piece') {
      const at = +q.headers()['x-urtv-offset'], all = +q.headers()['x-urtv-total'], d = q.postDataBuffer(); if (!at) T.got = Buffer.alloc(0); T.got = Buffer.concat([T.got, d]);
      if (T.refuse) return json({ ok: false, error: 'audio_' + T.refuse });
      if (T.got.length < all) return json({ ok: true, result: 'more' }); const id = T.keep(decodeURIComponent(q.headers()['x-urtv-name'])); T.files.push([id + 90, 'another phone\'s', 9, 9]); return json({ ok: true, result: 'done:' + id });
    }
    const b = JSON.parse(q.postData()); if (T.pin && !['get', 'ask', 'reciters'].includes(b.op) && b.pin !== T.pin) return json({ ok: false, error: b.pin ? 'pin_wrong' : 'pin_required' });
    const said = T.do(b); return said ? json(said) : r.abort();
  });
  const p = S.p = await ctx.newPage(); p.on('pageerror', e => S.errors.push(e.message));
  await p.addInitScript(([s, t]) => { try { if (s) sessionStorage.setItem('urtv', 's1'); localStorage.setItem('urtvTheme', t); } catch (e) { } }, [session, scheme]);
  await p.goto('http://tv.test/n'); await p.waitForTimeout(350);
  return S;
}
const shot = (S, n) => process.env.SHOTS ? S.p.screenshot({ path: path.join(process.env.SHOTS, n + '.png'), fullPage: true }) : null;
const rest = (S, n = 250) => S.p.waitForTimeout(n), press = async (S, t) => { await S.p.locator('#ad button', { hasText: t }).first().click(); await rest(S); };
const status = S => S.p.locator('.bar p[role=status]').textContent();
const good = S => S.p.evaluate(() => document.documentElement.scrollWidth <= innerWidth && [...document.querySelectorAll('button, input:not(.file), select')].every(b => !b.offsetParent || b.getBoundingClientRect().height >= 44));
const set = (S, n, v) => S.p.locator('#ad input[type=range]').nth(n).evaluate((x, v) => { x.value = v; x.oninput(); x.onchange(); }, v);

for (const en of [false, true]) {
  const l = en ? 'en' : 'ar', say = (a, e) => en ? e : a;
  let S = await boot(tv(en, { may: 'ask' })), { p, T } = S;
  check(`${l}: before the yes only the question is there`, await p.locator('#ad .big').count() === 1 && !(await p.locator('#ad').textContent()).includes(say('الفجر', 'Fajr')));
  await shot(S, l + '-1-ask'); await press(S, say('اسأل التلفزيون', 'Ask the TV'));
  check(`${l}: asked, and it waits for the TV`, T.posts.at(-1).op === 'ask' && (await p.locator('#ad').textContent()).includes(say('شف التلفزيون', 'Look at the TV'))); await shot(S, l + '-2-wait');
  T.may = 'yes'; await rest(S, 2900);
  check(`${l}: yes on the TV, and the five are here`, await p.locator('#ad .p').count() === 5 && (await p.locator('#ad .p').nth(1).textContent()).includes(say('١١:٥٣', '11:53')) && (await p.locator('#ad .p').nth(1).textContent()).includes(say('١٢:١٣', '12:13')), await p.locator('#ad .p').nth(1).textContent());
  check(`${l}: nothing wider than the phone, every key is a thumb's`, await good(S)); await shot(S, l + '-3-prayers');
  await p.locator('#ad .ph').nth(1).click(); const n = T.posts.length;
  await p.locator('#ad .st button').nth(1).click(); await p.locator('#ad .st button').nth(1).click(); await p.locator('#ad .st button').nth(2).click();
  await p.locator('#ad .pb select').nth(0).selectOption('v2'); await p.locator('#ad .pb select').nth(1).selectOption('30'); await rest(S);
  check(`${l}: two minutes later, the iqama one earlier, seen at once`, (await p.locator('#ad .p').nth(1).textContent()).includes(say('١١:٥٥', '11:55')) && (await p.locator('#ad .p').nth(1).textContent()).includes(say('١٢:١٤', '12:14')));
  check(`${l}: the TV heard nothing before «save»`, T.posts.length === n && await status(S) === say('ما وصل التلفزيون للحين', 'Not on the TV yet')); check(`${l}: open, it still fits`, await good(S)); await shot(S, l + '-4-change');
  await press(S, say('احفظ على التلفزيون', 'Save on the TV'));
  check(`${l}: one order with only what changed`, JSON.stringify(T.posts.at(-1)) === JSON.stringify({ op: 'save', adj: '0,2,0,0,0', iqama: '25,19,20,10,20', vol: ',30,,,', sound: ',v2,,,' }) || JSON.stringify(Object.keys(T.posts.at(-1)).sort()) === '["adj","iqama","op","sound","vol"]' && T.posts.at(-1).adj === '0,2,0,0,0', JSON.stringify(T.posts.at(-1)));
  check(`${l}: it says that it is there`, await status(S) === say('وصل للتلفزيون', 'It is on the TV')); await shot(S, l + '-5-saved');
  await press(S, say('رجّعه مثل ما كان', 'Put it back as it was'));
  check(`${l}: one press and it is as before`, T.s.adj === '0,0,0,0,0' && T.s.sound.join() === ',,,,' && (await p.locator('#ad .p').nth(1).textContent()).includes(say('١١:٥٣', '11:53')) && await status(S) === say('رجع مثل ما كان', 'Back as it was'));

  await p.locator('#ad .file').setInputFiles({ name: say('أذان الحي', 'Our mosque') + '.wav', mimeType: 'audio/wav', buffer: wavFile(12) }); await rest(S, 700);
  await set(S, 0, 2); await set(S, 1, 9); check(`${l}: the beginning and the end`, (await p.locator('#ad').textContent()).includes(say('يبدأ من ٠:٠٢', 'Starts at 0:02')) && (await p.locator('#ad').textContent()).includes(say('ينتهي عند ٠:٠٩', 'Ends at 0:09')));
  await press(S, say('اسمعه', 'Listen')); check(`${l}: heard on the phone, and it can be stopped`, await p.locator('#ad button', { hasText: say('وقّف', 'Stop') }).count() > 0); 
  await p.locator('.chips button').nth(0).click(); await p.locator('.chips button').nth(3).click(); check(`${l}: the cutting fits`, await good(S)); await shot(S, l + '-6-cut');
  await press(S, say('أرسله للتلفزيون', 'Send to the TV')); await rest(S, 1200);
  check(`${l}: seven seconds arrived as a sound`, T.got.toString('latin1', 0, 4) === 'RIFF' && Math.abs((T.got.length - 44) / 2 / T.got.readUInt32LE(24) - 7) < .15, T.got.length);
  check(`${l}: the two prayers have it, the others stay`, T.s.sound.join() === 'f7,,,f7,' && (await status(S)).includes(say('وصار أذان الفجر والمغرب', 'for Fajr, Maghrib')), T.s.sound.join() + ' ' + await status(S));

  await p.locator('#ad .file').setInputFiles({ name: 'x.mp3', mimeType: 'audio/mpeg', buffer: mp3File(400) }); await rest(S, 700);
  if (await p.locator('#ad input[type=range]').count()) {
    await set(S, 0, 2); await set(S, 1, 6); T.got = Buffer.alloc(0); await press(S, say('أرسله للتلفزيون', 'Send to the TV')); await rest(S, 700);
    check(`${l}: an mp3 is cut between its own frames, nothing made anew`, T.got.length % 417 === 0 && T.got[0] === 255 && T.got.readUInt32BE(413) === 78 && Math.abs(T.got.length / 417 - 153) <= 2, `${T.got.length} ${T.got.readUInt32BE(413)}`);
    check(`${l}: with no prayer it is only kept`, T.s.sound.join() === 'f7,,,f7,' && T.files.filter(f => f[1] !== "another phone's").length === 2);
  } else check(`${l}: the browser opens an mp3`, false);
  T.refuse = 'format'; await p.locator('#ad .file').setInputFiles({ name: 'x.wav', mimeType: 'audio/wav', buffer: wavFile(3) }); await rest(S, 500); await p.locator('.chips button').nth(0).click(); await press(S, say('أرسله للتلفزيون', 'Send to the TV')); await rest(S);
  check(`${l}: refused by the TV: said, and no prayer changed`, T.s.sound.join() === 'f7,,,f7,' && (await status(S)).includes(say('باقي مثل ما هو', 'stays')), await status(S)); T.refuse = '';
  check(`${l}: a broken file opens nothing here and goes whole`, await (async () => { await p.locator('#ad .file').setInputFiles({ name: 'x.ogg', mimeType: 'audio/ogg', buffer: Buffer.from('not a sound') }); await rest(S, 400); return await p.locator('#ad input[type=range]').count() === 0 && (await p.locator('#ad').textContent()).includes(say('فينرسل كامل', 'goes whole')); })());

  const sel = p.locator('#ad .box').last().locator('select'); await p.locator(`[placeholder="${say('دوّر قارئ', 'Find a reciter')}"]`).fill(say('الثاني', 'second')); await rest(S);
  check(`${l}: found, and only the surahs that reciter has`, await sel.nth(0).inputValue() === 'two' && await sel.nth(1).locator('option').count() === 112);
  await sel.nth(1).selectOption('36'); await press(S, say('لوقت لاحق', 'Keep for later')); check(`${l}: kept for later`, T.later.join() === 'r:two:36' && await p.locator('#ad .i').count() === 1 + T.files.length);
  await press(S, say('شغّلها الحين', 'Play now')); await rest(S, 1600); check(`${l}: the TV plays it, and it can be paused from here`, T.posts.some(o => o.op === 'play' && o.item === 'r:two:36') && await p.locator('#ad button', { hasText: say('وقّف مؤقتًا', 'Pause') }).count() === 1); await shot(S, l + '-7-tilawah');
  check(`${l}: no error in the page`, !S.errors.length, S.errors.join('; ')); await S.ctx.close();

  S = await boot(tv(en, { linked: true, lose: 3 }), { w: 320, h: 640 }); ({ p, T } = S);
  check(`${l}, linked: it says what stays for home, on a small phone too`, (await p.locator('#ad').textContent()).includes(say('واي فاي البيت', 'home Wi-Fi')) && await good(S)); await shot(S, l + '-8-small');
  await p.locator('#ad .file').setInputFiles({ name: 'a.wav', mimeType: 'audio/wav', buffer: wavFile(1) }); await rest(S, 500); await p.locator('.chips button').nth(4).click(); await press(S, say('أرسله للتلفزيون', 'Send to the TV')); await rest(S, 3500);
  check(`${l}, linked: small pieces, a lost answer costs nothing, the file is whole`, T.got.equals(wavFile(1)) && T.pieces.filter(x => x === 5400).length === 2 && T.s.sound[4] === 'f7', `${T.got.length} ${T.pieces} ${T.s.sound}`);
  const big = { name: 'b.wav', mimeType: 'audio/wav', buffer: Buffer.alloc(3200000, 1) }; T.pieces = []; await p.locator('#ad .file').setInputFiles(big); await rest(S, 500); await press(S, say('أرسله للتلفزيون', 'Send to the TV')); await rest(S);
  check(`${l}, linked: too large from outside is said before a byte leaves`, !T.pieces.length && (await status(S)).includes(say('من برّا البيت', 'From outside')), await status(S)); await S.ctx.close();
}
{
  const S = await boot(tv(false, { pin: '4321' })), { p, T } = S; let asked = 0; p.on('dialog', d => d.accept(asked++ ? '٤٣٢١' : '1111'));
  await p.locator('#ad .ph').first().click(); await p.locator('#ad .st button').nth(1).click(); await press(S, 'احفظ على التلفزيون'); await rest(S, 400);
  check('the family PIN is asked for a change, never for looking', asked === 2 && T.s.adj === '1,0,0,0,0', asked + ' ' + T.s.adj); await S.ctx.close();
  const G = await boot(tv(false, { guests: true })); check('guests: one kind line, nothing else', (await G.p.locator('#ad').textContent()).includes('وضع الضيوف') && await G.p.locator('#ad .p').count() === 0); await G.ctx.close();
  const O = await boot(tv(false, { off: true })); check('a TV that is off is said', (await O.p.locator('#ad').textContent()).includes('ما وصلنا رد')); await O.ctx.close();
  const N = await boot(tv(false), { session: false }); check('without a session: where to begin', await N.p.locator('#none').isVisible() && !await N.p.locator('#ad').isVisible()); await N.ctx.close();
  const L = await boot(tv(false), { scheme: 'light' }); await L.p.locator('#ad .ph').nth(2).click(); await shot(L, 'ar-9-light'); await L.ctx.close();
}
await browser.close();
console.log(failed ? 'FAILED ' + failed : 'all passed');
process.exit(failed ? 1 : 0);
