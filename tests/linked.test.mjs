// Pure JVM and the real browser crypto + local relay + TV transport. Nothing sent off this computer.
import { spawn, execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { createInterface } from 'node:readline';
import { mkdtempSync, rmSync, existsSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import assert from 'node:assert/strict';
const root = dirname(dirname(fileURLToPath(import.meta.url))), relay = process.env.RELAY || resolve(root, '../website/relay');
const dir = mkdtempSync(root + '/.linktest-'), children = [];
function child(cmd, args) {
  const p = spawn(cmd, args, { stdio: ['pipe', 'pipe', 'inherit'], env: { ...process.env, SITE: 'https://urtv.tv', LAG: '60' } });
  children.push(p);
  const lines = createInterface({ input: p.stdout })[Symbol.asyncIterator]();
  return async cmd => {
    if (cmd) p.stdin.write(cmd + '\n');
    const answer = await lines.next();
    assert.ok(!answer.done);
    return answer.value;
  };
}
const wait = ms => new Promise(resolve => setTimeout(resolve, ms));
async function until(ok) { for (let i = 0; i < 150 && !ok(); i++) await wait(40); assert.ok(ok()); }
try {
  const src = root + '/android/launcher/src/main/java/sa/urtv/home/';
  execFileSync('javac', ['-encoding', 'UTF-8', '-d', dir, ...['LinkCrypto', 'LinkedPhones', 'LinkedSocket',
    'phone/Actions', 'phone/Schema', 'phone/Guard', 'phone/Json', 'phone/PhoneDraw', 'phone/PhoneMessage', 'phone/ShowRule'].map(n => src + n + '.java'),
    root + '/tests/LinkedRun.java'], { stdio: 'inherit' });
  const java = ['-cp', dir, 'sa.urtv.home.LinkedRun'];
  execFileSync('java', java, { stdio: 'inherit' });
  if (!existsSync(relay + '/local.mjs')) console.log('SKIP loopback without website relay');
  else {
    const server = child('node', [relay + '/local.mjs']), url = 'ws://127.0.0.1:' + (await server()).split(' ')[1];
    const tv = child('java', [...java, url]), fragment = new URL(await tv()).hash;
    const { client, seal, open } = createRequire(import.meta.url)(relay + '/linked.js');
    const WS = globalThis.WebSocket;
    let ws, saved, state, last, replies = 0;
    globalThis.WebSocket = class extends WS {
      constructor(u) { super(u, { headers: { Origin: 'https://urtv.tv' } }); ws = this; this.addEventListener('message', e => { if (typeof e.data !== 'string') replies++; }); }
      send(b) { last = new Uint8Array(b); super.send(b); }
    };
    const store = async r => { if (r) saved = structuredClone(r); return structuredClone(saved); };
    let phone = client(url, fragment, store);
    await phone.start(s => { state = s; });
    await until(() => state.state === 'pair');
    assert.ok(!saved);
    await tv('approve ' + state.code);
    await until(() => state.state === 'on');
    assert.ok(saved && !saved.out.extractable && !state.remote && !state.parent);
    const key = { key: 'left', at: 'down' };
    assert.equal((await phone.send(key)).e, 'no');
    await tv('grant');
    assert.ok((await phone.send({ state: true })).parent);
    const cut = ws;
    cut.close();
    await until(() => state.state === 'off');
    await until(() => ws !== cut && state.state === 'on');
    console.log('PASS a broken line comes back by itself');
    phone.stop();
    phone = client(url, '', store);
    await phone.start(s => { state = s; });
    await until(() => state.state === 'on');
    assert.ok(state.parent && state.remote);
    console.log('PASS returning phone uses stored non-extractable keys without QR');
    assert.equal((await phone.send({ add: 15 })).e, 'later');
    assert.equal((await phone.send({ text: 'hello' })).code, 'typed');
    assert.equal((await phone.send({ launch: 'example.app' })).code, 'opened');
    assert.ok((await phone.send(key)).ok);
    const count = replies, forged = last.slice();
    forged[forged.length - 1] ^= 1;
    ws.send(last); ws.send(forged);
    await wait(500);
    assert.equal(replies, count);
    assert.equal(await tv('count'), '1');
    assert.equal(await tv('tick'), 'false');
    console.log('PASS loopback pairing, rights, text, launch, later, forged, replay, lost up');
    const at = Date.now() - 86400002;
    const expired = await seal(saved, 1, { v: fragment.slice(1, 33), n: 98, s: '', at, end: at + 86400000, q: { kids: true } });
    await tv('disconnect');
    await until(() => state.state === 'off');
    const receipt = new Promise(resolve => ws.addEventListener('message', e => { if (e.data === 'queued') resolve(); }));
    ws.send(expired);
    await receipt;
    let answer;
    ws.addEventListener('message', async e => { if (typeof e.data !== 'string') { const a = await open(saved, new Uint8Array(e.data)); if (a.n === 98) answer = a.r; } });
    await tv('connect');
    await until(() => answer && state.state === 'on');
    assert.equal(answer.e, 'expired');
    assert.equal(await tv('kids'), 'false');
    await tv('disconnect');
    await until(() => state.state === 'off');
    assert.equal((await phone.send({ stop: true, wait: true })).e, 'no');
    ws.close();
    await until(() => state.state === 'off');
    assert.ok((await phone.send({ kids: true, wait: true })).queued); // the line is opened again first
    const replay = last.slice();
    await tv('connect');
    await until(() => state.state === 'on');
    assert.equal(await tv('kids'), 'true');
    await tv('disconnect');
    await until(() => state.state === 'off');
    const queued = new Promise(resolve => ws.addEventListener('message', e => { if (e.data === 'queued') resolve(); }));
    ws.send(replay);
    await queued;
    await tv('connect');
    await until(() => state.state === 'on');
    assert.equal(await tv('enables'), '1');
    console.log('PASS stop cannot queue and a waiting wish executes only once');
    await tv('remove');
    const before = replies;
    ws.send(last);
    await wait(500);
    assert.equal(replies, before);
    phone.stop();
    console.log('PASS loopback expired wish refused, valid wish delivered, removed phone silent');
  }
} finally { children.forEach(p => p.kill()); rmSync(dir, { recursive: true, force: true }); }
