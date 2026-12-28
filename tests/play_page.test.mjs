// urtv.tv/play (website/relay/play-page) in real browsers: the party games' phone page for a phone that is not in the house, against a real room (tests/OutsideServe.java) through the real
// OutsideRoom, the relay's rules (local.mjs, LAG=60) and a small site (tests/play_site.mjs). Names, a secret, a vote, writing, drawing, loading the page again, leaving and coming back, the
// TV's line cut, the room over, a wrong code, no code; nothing asked of another address, no word of the home. SHOTS=<folder> writes the pictures. «الأسرع» is in tests/quiz_crowd.test.mjs.
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { playSite } from './play_site.mjs';
import { drawn } from './people_files.mjs';
const root = join(dirname(fileURLToPath(import.meta.url)), '..'), app = join(root, 'android/app/src/main/java');
const RELAY = process.env.RELAY || join(root, '../website/relay');
if (!existsSync(join(RELAY, 'play-page/play.html'))) { console.log('SKIP the play page: no relay folder (it lives with the website)'); process.exit(0); }
let failed = 0;
const check = (what, ok, extra = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + what + (ok ? '' : '  -> ' + (typeof extra === 'string' ? extra : JSON.stringify(extra)).slice(0, 600))); if (!ok) failed++; };
const sleep = ms => new Promise(r => setTimeout(r, ms));
const kid = (cmd, args, env = {}) => {
  const p = spawn(cmd, args, { env: { ...process.env, ...env } }), lines = [], waits = []; let b = '';
  p.stdout.on('data', d => { b += d; let i; while ((i = b.indexOf('\n')) >= 0) { const l = b.slice(0, i); b = b.slice(i + 1); waits.length ? waits.shift()(l) : lines.push(l); } });
  p.stderr.on('data', d => process.stderr.write(d)); p.line = () => lines.length ? Promise.resolve(lines.shift()) : new Promise(r => waits.push(r)); p.say = l => p.stdin.write(l + '\n'); p.ask = l => { p.say(l); return p.line(); };
  return p;
};
let current = true; try { execFileSync('node', [join(RELAY, 'play-page/build.mjs'), root, '--check'], { stdio: 'pipe' }); } catch (e) { current = String(e.stdout); }
check("the site's page is made from the TV's own pages as they are now (node build.mjs)", current === true, current);
const out = mkdtempSync(join(tmpdir(), 'play-page-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-sourcepath', app, '-d', out, join(root, 'tests/OutsideServe.java')], { stdio: 'pipe' });
const site = await playSite(RELAY), relay = kid('node', [join(RELAY, 'local.mjs')], { SITE: site.url, LAG: '60' });
site.relay = +(await relay.line()).split(' ')[1];
const tv = kid('java', ['-cp', out, 'sa.urtv.screensaver.OutsideServe', 'ws://127.0.0.1:' + site.relay]), K = (await tv.line()).split(' ')[1];
check('the TV is on the relay', (await tv.ask('up')) === 'UP 2');
const browser = await chromium.launch({ args: ['--no-proxy-server'] }), errs = [];
const open = async (hash, lang = 'ar', o = {}) => {
  const ctx = o.ctx || await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true, locale: lang === 'en' ? 'en-GB' : 'ar-SA' }), pg = await ctx.newPage();
  pg.on('pageerror', e => errs.push(e.message)); pg.on('console', m => { if (/Content Security|Refused/.test(m.text())) errs.push(m.text()); });
  pg.on('request', r => { if (!r.url().startsWith(site.url + '/')) errs.push('elsewhere: ' + r.url()); });
  await pg.goto(`${site.url}/play${hash}`); return { ctx, pg };
};
const at = (p, s, t = 15000) => p.pg.waitForSelector(`#app[data-s="${s}"]`, { timeout: t }).then(() => true, () => false);
const shot = async (p, n) => { if (process.env.SHOTS) { await p.pg.evaluate(() => document.fonts.ready); await sleep(250); await p.pg.screenshot({ path: `${process.env.SHOTS}/out-${n}.png` }); } };
const enter = async (p, name, who) => { await p.pg.fill('#nm', name); if (who) await p.pg.click(`.pc[data-v="${who}"]`); await p.pg.click('#go'); return at(p, 'lobby'); };
const fits = p => p.pg.evaluate(() => document.documentElement.scrollWidth <= innerWidth);
try {
  const a = await open('#' + K), b = await open('#' + K, 'en');
  check('the page finds the game and asks for a name, in the phone\'s own language', await at(a, 'join') && await at(b, 'join') && await a.pg.evaluate(() => document.documentElement.lang) === 'ar' && await b.pg.evaluate(() => document.documentElement.lang) === 'en');
  check('no people of the home on it, no way to them', !(await a.pg.$('.hp')) && await a.pg.evaluate(() => !('h' in URTV_ROOM.room)));
  check('the photo is behind, and nothing is wider than the phone', await a.pg.evaluate(() => getComputedStyle(document.body, '::before').backgroundImage.includes('p-dusk-p.webp')) && await fits(a) && await fits(b));
  check('the characters on the screen have their pictures, from the site\'s own folder', await a.pg.waitForFunction(drawn, null, { timeout: 10000 }).then(() => true, () => false) && site.asked.some(u => u.startsWith('/play-people/small/'))); await shot(a, 'join-ar'); await shot(b, 'join-en');
  check('two names come in', await enter(a, 'سارة', 'reem') && await enter(b, 'Omar', 'fahd') && (await tv.ask('count')) === 'COUNT 2'); await shot(a, 'lobby-ar');
  tv.say('start'); tv.say('secret 0 وردة'); tv.say('wait 1 انتظر');
  check('a secret goes to its own phone alone', await at(a, 'card-secret') && await at(b, 'card-wait') && (await a.pg.textContent('.secret')) === 'وردة' && !(await b.pg.textContent('#app')).includes('وردة')); await shot(a, 'secret-ar');
  await a.pg.click('#seen'); await sleep(700); check('…and its answer comes back', (await tv.ask('reply 0')) === 'REPLY 0');
  tv.say('draw 1 جمل'); check('drawing: the canvas is there', await at(b, 'card-draw'));
  const box = await (await b.pg.waitForSelector('#cv')).boundingBox();
  for (const y of [60, 120, 180]) { await b.pg.mouse.move(box.x + 40, box.y + y); await b.pg.mouse.down(); for (let i = 1; i < 14; i++) await b.pg.mouse.move(box.x + 40 + i * 15, box.y + y + (i % 3) * 12); await b.pg.mouse.up(); await sleep(260); }
  await sleep(900); check('drawing: every stroke reaches the TV', (await tv.ask('strokes 1')) === 'STROKES 3', await tv.ask('strokes 1')); await shot(b, 'draw-en');
  tv.say('text 0'); await at(a, 'card-text'); await a.pg.fill('.inp2', 'جمل'); await a.pg.click('#sendtext'); await sleep(700); check('writing: the words reach the TV', (await tv.ask('typed 0')) === 'TYPED جمل');
  tv.say('vote 0'); await at(a, 'card-vote'); await shot(a, 'vote-ar'); await a.pg.reload();
  check('the page loaded again is in the same card, no name to type', await at(a, 'card-vote') && (await tv.ask('count')) === 'COUNT 2');
  await a.pg.click('.vb:not([disabled]), .fc:not([disabled])'); await sleep(900); check('…and answers it', (await tv.ask('reply 0')) !== 'REPLY -1');
  await a.pg.close(); const back = await open('#' + K, 'ar', { ctx: a.ctx }); check('closed and scanned again: the same seat', await at(back, 'card-vote') && (await tv.ask('count')) === 'COUNT 2');

  relay.say('drop'); await sleep(400); tv.say('wait 0 رجعنا'); check('the TV\'s line cut: it comes back by itself with the same code, and the phones go on', (await tv.ask('up')) === 'UP 2' && await at(back, 'card-wait') && await at(b, 'card-draw'));
  site.cut(); tv.say('wait 1 again'); check('the phones\' own lines cut: they come back by themselves', await at(b, 'card-wait'));
  await b.pg.click('#leave'); await b.pg.click('#leave'); check('leaving frees the seat', await at(b, 'join') && (await sleep(700), await tv.ask('count')) === 'COUNT 1');

  const wrong = await open('#' + 'A'.repeat(22)), none = await open('');
  check('a code of no room says so calmly, with a way to try again', await at(wrong, 'gone', 20000) && !!(await wrong.pg.$('.say button'))); await shot(wrong, 'gone-ar');
  check('no code at all: scan it', await at(none, 'none')); await shot(none, 'none-ar');
  const wrongEn = await open('#' + 'B'.repeat(22), 'en'); await at(wrongEn, 'gone', 20000); await shot(wrongEn, 'gone-en');
  site.off = true; site.cut(); const p = await back.pg.waitForFunction(() => document.getElementById('net').style.display === 'block', null, { timeout: 15000 }).then(() => true, () => false); site.off = false;
  check('a phone that lost its internet says so in a line and goes on', p && !/واي فاي/.test(await back.pg.textContent('#net')) && await back.pg.waitForFunction(() => document.getElementById('net').style.display === 'none', null, { timeout: 15000 }).then(() => true, () => false));

  tv.say('close'); check('the TV leaves the game: the phone is told the room is closed', await at(back, 'closed')); await shot(back, 'closed-ar');
  await back.pg.reload(); check('…and the page loaded after it says that the room is not there', await at(back, 'gone', 20000));
  check('only the page\'s own files were asked for, and the key was never sent to the site', !site.asked.some(u => u.includes(K)) && site.asked.every(u => /^\/(play|play-(link|quiz|game)\.(js|css)|play\.(js|css)|play-people\.json|play-people\/(small\/)?[a-z]+(-[a-z])?(\.m)?\.webp\?v=\w+|fonts\/[\w-]+\.ttf|img\/p-dusk-p\.webp|r\/[0-9a-f]{32}\/ph|favicon\.(ico|png)|still\.js|logo\.svg)$/.test(u)), [...new Set(site.asked)].join(' '));
  check('no script error, nothing refused by the page\'s own rules', errs.length === 0, errs);
} catch (e) { check('the whole way', false, String(e.stack)); }
finally { await browser.close(); tv.kill(); relay.kill(); site.close(); }
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
