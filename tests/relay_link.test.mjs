// The link (docs/LINK.md): the real room and RelayLink on a JVM, the relay's own rules and the phone's own script (UrTV/website/relay, beside this repo:
// RELAY=<folder>), all on this computer. SPY makes the local relay print what it sees, to prove it cannot read it.
import { spawn, spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, existsSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';
const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..'), RELAY = process.env.RELAY || join(ROOT, '../website/relay');
if (!existsSync(join(RELAY, 'local.mjs'))) { console.log('SKIP relay link: no relay folder (it lives with the website)'); process.exit(0); }
let bad = 0; const check = (what, ok, x) => { console.log((ok ? 'PASS ' : 'FAIL ') + what + (ok ? '' : '  -> ' + JSON.stringify(x))); if (!ok) bad++; };
const kids = [], tmp = mkdtempSync(join(tmpdir(), 'relay-'));
const kid = (cmd, args, env) => {
  const p = spawn(cmd, args, { env: { ...process.env, ...env } }), lines = [], waits = []; p.all = ''; let b = ''; kids.push(p);
  p.stdout.on('data', (d) => { p.all += d; b += d; let i; while ((i = b.indexOf('\n')) >= 0) { const l = b.slice(0, i); b = b.slice(i + 1); if (l.startsWith('SPY ')) continue; waits.length ? waits.shift()(l) : lines.push(l); } });
  p.stderr.on('data', (d) => process.stderr.write(d));
  p.line = () => lines.length ? Promise.resolve(lines.shift()) : new Promise((r) => waits.push(r));
  p.ask = (l) => { p.stdin.write(l + '\n'); return p.line(); };
  return p;
};
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
try {
  const APP = join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
  const c = spawnSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', tmp, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText', 'Net', 'NetLog', 'RelayLink'].map((n) => join(APP, n + '.java')), join(ROOT, 'tests/RelayServe.java')], { encoding: 'utf8' });
  check('the link compiles on a plain JVM', c.status === 0, c.stderr.slice(-900));
  if (c.status === 0) {
    const SITE = 'https://urtv.tv', relay = kid('node', [join(RELAY, 'local.mjs')], { SITE, SPY: '1' }), port = (await relay.line()).split(' ')[1];
    const tv = kid('java', ['-cp', tmp, 'sa.urtv.screensaver.RelayServe', 'ws://127.0.0.1:' + port]), key = (await tv.line()).split(' ')[1];
    check('the TV reaches the relay by itself', (await tv.ask('up')) === 'ok');
    // the phone's script as a browser on the site runs it: node's own WebSocket sends the Origin given here
    const Plain = globalThis.WebSocket; let origin = SITE; const seen = [];
    globalThis.WebSocket = class extends Plain { constructor(u) { super(u, { headers: { Origin: origin } }); } send(d) { seen.push(new Uint8Array(d)); super.send(d); } };
    const LINK = createRequire(import.meta.url)(join(RELAY, 'link.js')), at = 'ws://127.0.0.1:' + port, no = (p) => p.then(() => 'in', (e) => e.message);
    const one = await LINK.open(at, key), hi = await one.hello();
    check('a phone with the code hears the room', hi.ok && hi.c === '4321', hi);
    const j = await one.api('/api/join', { c: '4321', n: 'سارة', k: 2 });
    check('it joins by its Arabic name, and the TV has it', j.ok && j.n === 'سارة' && (await tv.ask('count')) === '1', j);
    const st = await one.api('/api/state?c=4321&t=' + j.t + '&l=ar');
    check('it hears its own state', st.ok === true, st);
    const two = await LINK.open(at, key), j2 = await two.api('/api/join', { c: '4321', n: 'Omar', k: 3 });
    check('a second phone joins beside it', j2.ok && (await tv.ask('count')) === '2', j2);
    const both = await Promise.all([1, 2, 3, 4, 5].map(() => one.api('/api/state?c=4321&t=' + j.t + '&l=ar')).concat(two.api('/api/state?c=4321&t=' + j2.t + '&l=en')));
    check('six questions at once: each has its own answer', both.every((r) => r.ok), both.map((r) => r.ok));
    check('nothing else of the TV is there', (await one.api('/api/settings')).e === 'route' && (await one.api('/')).e === 'route' && (await one.api('/api/key', { k: 'home' })).e === 'route');
    const sizes = []; for (let n = 0; n < 90; n++) { await sleep(70); sizes.push(await one.api('/api/hello?x=' + 'a'.repeat(n)).then((r) => r.ok, () => false)); }   // R-1214: past 125 bytes a frame says its length in another way
    check('an envelope of any size passes, also one of exactly 127 bytes', sizes.every((x) => x === true), sizes.map((x, i) => x ? '' : i).join(' '));
    await sleep(1100);
    const many = await Promise.all(Array.from({ length: 40 }, () => two.api('/api/hello')));
    check('a phone that asks too fast is told so', many.some((r) => r.e === 'rate') && many.some((r) => r.ok));
    // what the relay saw
    const spy = Buffer.from(relay.all.split('\n').filter((l) => l.startsWith('SPY ')).map((l) => l.slice(4)).join(''), 'hex');
    check('the relay sees no name, no path, no room number and no key', spy.length > 1000 && !['سارة', 'Omar', '/api', '4321', key].some((w) => spy.includes(Buffer.from(w))));
    // an old envelope, played again by whoever holds the line
    const raw = new globalThis.WebSocket(at + '/r/' + (await roomOf(key)) + '/ph'); raw.binaryType = 'arraybuffer'; let heard = 0; raw.onmessage = () => heard++;
    await new Promise((r) => { raw.onopen = r; }); await sleep(1100); raw.send(seen[1]); raw.send(new Uint8Array(60)); await sleep(500);
    check('an old envelope played again, or a made-up one, gets no answer', heard === 0 && (await tv.ask('count')) === '2'); raw.close();
    // who may come in
    const wrong = 'A'.repeat(21) + (key.endsWith('A') ? 'Q' : 'A'), stranger = await LINK.open(at, wrong);
    check('a wrong code finds no room', (await no(stranger.hello())) === 'net');
    check('a broken code is refused on the phone', (await no(LINK.open(at, 'abc'))) === 'link');
    origin = 'https://example.com'; check('a page of another site is refused', (await no((await LINK.open(at, key)).hello())) === 'net'); origin = SITE;
    // the line breaks
    relay.stdin.write('drop\n'); check('the TV sees the cut', (await tv.ask('down')) === 'ok'); check('and comes back by itself to the same room', (await tv.ask('up')) === 'ok');
    check('the phone goes on with its place', (await one.api('/api/state?c=4321&t=' + j.t + '&l=ar')).ok === true);
    // the end
    await tv.ask('stop'); await sleep(400);
    check('the room is over: the phone is told so', (await one.api('/api/state?c=4321&t=' + j.t + '&l=ar')).e === 'closed');
    check('and nobody can come back into it', (await no((await LINK.open(at, key)).hello())) === 'net');
  }
} finally { kids.forEach((k) => k.kill()); rmSync(tmp, { recursive: true, force: true }); }
async function roomOf(k) { const h = await crypto.subtle.digest('SHA-256', Buffer.concat([Buffer.from('urtv1 room'), Buffer.from(k, 'base64url')])); return Buffer.from(h).subarray(0, 16).toString('hex'); }
console.log(bad ? bad + ' failed' : 'all good'); process.exit(bad ? 1 : 0);
