// «الأسرع» with a full house: twelve real browsers on the real phone page against the real room and server, seven on the house's Wi-Fi and five from outside through the
// link (the site's own page urtv.tv/play from website/relay/play-page, OutsideRoom, and the relay's rules with 60 ms on every message's way; without the website's folder beside this repo
// all twelve are on the Wi-Fi). Six questions: everybody in the
// same moment, a slow phone, a page loaded again, a phone with no internet for a while, the relay's line cut, a turned phone. The scores must be the same on the TV and on every phone.
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { existsSync, mkdtempSync } from 'node:fs';
import net from 'node:net';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { playSite } from './play_site.mjs';

const root = join(dirname(fileURLToPath(import.meta.url)), '..'), app = join(root, 'android/app/src/main/java/sa/urtv/screensaver');
const RELAY = process.env.RELAY || join(root, '../website/relay'), linked = existsSync(join(RELAY, 'play-page/play.html'));
let failed = 0;
const check = (what, ok, extra = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + what + (ok ? '' : '  -> ' + (typeof extra === 'string' ? extra : JSON.stringify(extra)).slice(0, 600))); if (!ok) failed++; };
const sleep = ms => new Promise(r => setTimeout(r, ms));
const kid = (cmd, args, env = {}) => {
  const p = spawn(cmd, args, { env: { ...process.env, ...env } }), lines = [], waits = []; let b = '';
  p.stdout.on('data', d => { b += d; let i; while ((i = b.indexOf('\n')) >= 0) { const l = b.slice(0, i); b = b.slice(i + 1); waits.length ? waits.shift()(l) : lines.push(l); } });
  p.stderr.on('data', d => process.stderr.write(d));
  p.line = () => lines.length ? Promise.resolve(lines.shift()) : new Promise(r => waits.push(r));
  p.ask = l => { p.stdin.write(l + '\n'); return p.line(); };
  return p;
};
const out = mkdtempSync(join(tmpdir(), 'quiz-crowd-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-sourcepath', join(app, '../../..'), '-d', out, join(root, 'tests/QuizServe.java')], { stdio: 'pipe' });
const tv = kid('java', ['-cp', out, 'sa.urtv.screensaver.QuizServe', join(root, 'assets/quiz/play.html')]);
const port = +(await tv.line()).split(' ')[1], site = `http://127.0.0.1:${port}`;
let relay = null, key = '', at = '', web = null;
if (linked) {
  web = await playSite(RELAY); relay = kid('node', [join(RELAY, 'local.mjs')], { SITE: web.url, LAG: '60' });
  web.relay = +(await relay.line()).split(' ')[1]; at = 'ws://127.0.0.1:' + web.relay;
  key = (await tv.ask('link ' + at)).split(' ')[1];
  check('the TV is on the relay', (await tv.ask('up')) === 'ok');
}
const b = await chromium.launch({ args: ['--no-proxy-server'] });
const names = ['أحمد', 'نورة', 'سعد', 'ريم', 'فهد', 'سارة', 'خالد', 'منى', 'Omar', 'Layla', 'يوسف', 'جود'];
const phones = [];
// the server lets one address hold four lines at once: every phone of the house has its own address, as at home
const own = i => new Promise(ok => { const d = net.createServer(c => { const u = net.connect({ port, host: '127.0.0.1', localAddress: `127.0.0.${20 + i}` }); c.on('error', () => u.destroy()); u.on('error', () => c.destroy()); c.pipe(u); u.pipe(c); }); d.unref(); d.listen(0, '127.0.0.1', () => ok(d.address().port)); });
const make = async (name, i) => {
  const far = linked && i >= 7, ctx = await b.newContext({ viewport: { width: i % 2 ? 360 : 412, height: 780 }, hasTouch: true, isMobile: true, serviceWorkers: 'block' }), pg = await ctx.newPage(), errs = [];
  pg.on('pageerror', e => errs.push(e.message));
  // the state the page itself was given last, to read its score from
  await ctx.addInitScript(() => { const f = window.fetch; window.fetch = (u, o) => f(u, o).then(r => String(u).startsWith('/api/state') ? r.json().then(j => { window.heard = j; return { json: async () => j }; }) : r);
    let room; Object.defineProperty(window, 'URTV_ROOM', { get: () => room, set: v => { const a = v.api; v.api = (u, o) => a(u, o).then(j => { if (u.startsWith('/api/state')) window.heard = j; return j; }); room = v; } }); });
  const l = i === 8 || i === 9 ? 'en' : 'ar'; await pg.goto(far ? `${web.url}/play?l=${l}#${key}` : `http://127.0.0.1:${await own(i)}/4321?l=${l}`); await pg.waitForSelector('#app[data-s="join"]', { timeout: 20000 });
  return { name, far, ctx, pg, errs };
};
const enter = async p => { await p.pg.fill('input', p.name); if (p.far) await p.pg.click('.pc >> nth=' + names.indexOf(p.name));   // each a character of their own
  await p.pg.click('button.go, button[type=submit], .join button, button:has-text("ادخل"), button:has-text("Join")'); };
const shown = p => p.pg.evaluate(() => document.getElementById('app').getAttribute('data-s'));
const wait = (p, s, t = 12000) => p.pg.waitForFunction(n => document.getElementById('app').getAttribute('data-s') === n, s, { timeout: t }).then(() => true, () => false);
const all = async (s, who = phones) => { const r = await Promise.all(who.map(p => wait(p, s))); return who.filter((_, i) => !r[i]).map(p => p.name); };
const tap = (p, a) => p.pg.locator('.stamp').nth(a).tap({ timeout: 5000 });
const table = async () => new Map((await tv.ask('scores')).split('|').slice(1).map(x => { const [n, s, r, g] = x.split(':'); return [n, { s: +s, r: +r, g: +g }]; }));
/** every phone's own score and place are the TV's */
const same = async what => {
  const t = await table(), got = await Promise.all(phones.map(p => p.pg.evaluate(() => window.heard)));
  const off = phones.map((p, i) => { const m = got[i] && got[i].me; const w = t.get(p.name); return m && w && m.s === w.s && m.r === w.r ? null : { n: p.name, phone: m, tv: w }; }).filter(Boolean);
  check(`${what}: score and place on all ${phones.length} phones are the TV's`, off.length === 0, off);
  return t;
};
try {
  for (const [i, n] of names.entries()) phones.push(await make(n, i));
  await Promise.all(phones.map(enter));
  check(`twelve phones come in at the same moment${linked ? ', five of them from outside' : ''}`, (await all('lobby')).length === 0 && (await tv.ask('players')) === 'players 12', (await Promise.all(phones.map(shown))).join(' '));
  const late = await make('متأخر', 6); await enter(late); await sleep(1500);
  check('the thirteenth is told that the room is full, and stays outside', (await shown(late)) === 'join' && (await tv.ask('players')) === 'players 12', await shown(late)); await late.ctx.close();
  await tv.ask('start6');

  check('question 1 reaches everybody', (await all('question')).length === 0);
  let t0 = Date.now(); await Promise.all(phones.map(p => tap(p, 0)));
  let lost = await all('reveal'); check('1: all twelve press in the same moment, nobody is lost, and it closes at once', lost.length === 0, lost); console.log(`     from the first press to the answer on all twelve: ${Date.now() - t0} ms`);
  let t = await same('1'); check('1: everybody was right and has points', [...t.values()].every(x => x.s >= 500 && x.s <= 1000), [...t]);

  await tv.ask('next'); await all('question');
  await Promise.all(phones.map(async (p, i) => { await sleep(i === 3 ? 3500 : i * 90); await tap(p, i % 3 === 0 ? 2 : 1); }));
  lost = await all('reveal'); check('2: one after another, one phone 3.5 s late, a third of them wrong', lost.length === 0, lost); const t2 = await same('2');
  check('2: the wrong ones got nothing, the late right ones less than the early ones', phones.every((p, i) => (t2.get(p.name).g > 0) === (i % 3 !== 0)) && t2.get(names[1]).g > t2.get(names[11]).g, [...t2]);

  await tv.ask('next'); await all('question');
  await Promise.all([phones[1].pg.reload(), phones[8].pg.reload()]);
  const back = await all('question', [phones[1], phones[8]]); check('3: two pages opened again in the middle of a question are in it again, same seat, no name to type', back.length === 0 && (await tv.ask('players')) === 'players 12', back);
  await Promise.all(phones.map(p => tap(p, 2))); lost = await all('reveal'); check('3: and their answers count', lost.length === 0, lost); await same('3');

  await tv.ask('next'); await all('question');
  await phones[2].ctx.setOffline(true); if (relay) relay.stdin.write('drop\n');
  await Promise.all(phones.filter((_, i) => i !== 2 && i < 7).map(p => tap(p, 3))); await sleep(2500);
  await phones[2].ctx.setOffline(false); if (relay) check('4: the relay\'s line was cut and the TV is back on it by itself', (await tv.ask('up')) === 'ok');
  await sleep(2500);
  for (const p of phones.filter((_, i) => i === 2 || i >= 7)) for (let k = 0; k < 4; k++) {   // a person presses again when the page says it has not gone
    if (await shown(p) !== 'question') break;
    await tap(p, 3).catch(() => {}); await sleep(900);
    if (await p.pg.evaluate(() => window.heard && heard.q && heard.q.pick >= 0)) break;
  }
  lost = await all('reveal', phones); check('4: a phone with no internet for a while and the ones outside after the cut all answer in time', lost.length === 0, lost); const t4 = await same('4');
  check('4: all twelve were counted', [...t4.values()].every(x => x.g > 0), [...t4]);

  await tv.ask('next'); await all('question');
  await phones[0].pg.setViewportSize({ width: 780, height: 360 }); await phones[9].pg.setViewportSize({ width: 780, height: 360 });
  const cut = await Promise.all([phones[0], phones[9]].map(p => p.pg.evaluate(() => { const v = [...document.querySelectorAll('.stamp')].map(e => e.getBoundingClientRect()); return { n: v.length, wide: document.documentElement.scrollWidth <= innerWidth, small: v.some(r => r.width < 48 || r.height < 48) }; })));
  check('5: a phone turned on its side has all four answers, nothing wider than the screen, each big enough for a finger', cut.every(c => c.n === 4 && c.wide && !c.small), cut);
  await Promise.all(phones.map(async p => { const s = p.pg.locator('.stamp').nth(0); await Promise.all([s.tap({ timeout: 5000 }), s.tap({ timeout: 5000 }).catch(() => {})]); }));   // two presses each
  lost = await all('reveal'); check('5: two presses in one moment count once', lost.length === 0, lost); const t5 = await same('5'); check('5: nobody has more than one answer\'s points', [...t5.values()].every(x => x.g > 0 && x.g < 1300), [...t5]);

  await tv.ask('next'); await all('question');
  await Promise.all(phones.slice(0, 11).map((p, i) => tap(p, i % 4)));
  await tv.ask('reveal'); await all('reveal'); await same('6'); await tv.ask('next');
  if (await shown(phones[0]) !== 'end') await tv.ask('finish');
  lost = await all('end'); check('the end is on every phone', lost.length === 0, lost); const end = await same('the end');
  check('the places are 1 to 12 in the order of the points', [...end.values()].every((x, i, v) => i === 0 || v[i - 1].s >= x.s && v[i - 1].r <= x.r) && [...end.values()][0].r === 1, [...end]);
  const bad = phones.filter(p => p.errs.length).map(p => p.name + ': ' + p.errs[0]); check('no script error on any phone', bad.length === 0, bad);
  await tv.ask('close'); lost = await all('closed'); check('the TV leaves the game: every phone is told so', lost.length === 0, lost);
} catch (e) { check('the whole game', false, String(e)); }
finally { await b.close(); tv.kill(); if (relay) relay.kill(); if (web) web.close(); }
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
