// «طريقة اللعب» on the phones (docs/GAMES-KIT.md, R-1259) in a real browser against the real server (tests/HowToServe.java): the small «!» while there is time to read, the three
// steps, ◀ ▶, the whole rules, the file fetched only on the press, gone when the TV has no such file or the question comes up. SHOTS=<folder> keeps a picture of every step.
//
//   NODE_PATH=$(npm root -g) CHROMIUM=/opt/pw-browsers/chromium node tests/howto_phone.test.mjs
import { chromium } from 'playwright';
import { spawn, execFileSync } from 'node:child_process';
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), APP = path.join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver'), SHOTS = process.env.SHOTS, FONTS = process.env.FONTS;
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if (!ok) failed++; };
const out = mkdtempSync(path.join(tmpdir(), 'howtophone-'));
execFileSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', out, ...['PhoneRoom', 'GamePhoneRoom', 'FirstPress', 'PhoneTurn', 'LinkCaptains', 'GamePeople', 'QuizRoom', 'QuizServer', 'DigitsText', 'PhoneHowTo', 'HowToScript', 'HowToShow', 'GameHowTo', 'GameRegistry', 'MiniJson'].map(n => path.join(APP, n + '.java')), path.join(ROOT, 'tests/HowToServe.java')]);
const serve = async game => {
  const p = spawn('java', ['-cp', out, 'sa.urtv.screensaver.HowToServe', ROOT, game, ...(FONTS ? [FONTS] : [])]); let buf = ''; const wait = [], got = [];
  p.stdout.on('data', d => { buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i); buf = buf.slice(i + 1); wait.length ? wait.shift()(l) : got.push(l); } });
  const line = () => got.length ? Promise.resolve(got.shift()) : new Promise(r => wait.push(r));
  const port = (await line()).split(' ')[1]; return { p, url: `http://127.0.0.1:${port}/4321`, say: async l => { const r = line(); p.stdin.write(l + '\n'); return +(await r).split(' ')[1]; } };
};
const browser = await chromium.launch({ ...(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {}), args: ['--no-proxy-server'] });
const seen = pg => pg.evaluate(() => { const b = document.getElementById('how'); return !!b && getComputedStyle(b).display !== 'none'; });
const opened = pg => pg.evaluate(() => !!document.getElementById('uh'));
const cut = pg => pg.evaluate(() => { const w = innerWidth, bad = [...document.querySelectorAll('#uh .in *:not(g):not(path)')].filter(e => { const r = e.getBoundingClientRect(); return r.width && (r.left < -1 || r.right > w + 1); }).map(e => e.className || e.tagName); return { bad, side: document.documentElement.scrollWidth > w, fits: document.getElementById('uh').scrollHeight <= innerHeight + 1 }; });
const place = pg => pg.evaluate(() => JSON.stringify([...document.querySelectorAll('#uh .tv,#uh .ph,#uh .hwd,#uh .nm2')].map(e => { const r = e.getBoundingClientRect(); return [r.left, r.top, r.width, r.height].map(Math.round); })));
const servers = [];
try {
  for (const game of ['quiz', 'letter-hive']) for (const l of ['ar', 'en']) {
    const s = await serve(game); servers.push(s); const tag = `${game}, ${l}`, ctx = await browser.newContext({ viewport: { width: 390, height: 780 }, deviceScaleFactor: SHOTS ? 2 : 1, locale: 'ar-SA' }), pg = await ctx.newPage(), errs = [];
    pg.on('pageerror', e => errs.push(e.message)); pg.on('console', m => m.type() === 'error' && /Content Security|Refused/.test(m.text()) && errs.push(m.text()));
    await pg.goto(s.url + '?l=' + l); await pg.waitForSelector('[data-s="join"],[data-s="who"]', { timeout: 8000 });
    check(`${tag}: at joining the small «!» is there, the panel is not open and the file was not asked for`, await seen(pg) && !await opened(pg) && await s.say('x') === 0);
    if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-join.png` });
    await pg.fill('#nm', 'Sara'); await pg.click('#go'); await pg.waitForSelector('[data-s="lobby"]', { timeout: 8000 });
    const over = await pg.evaluate(() => { const r = document.getElementById('how').getBoundingClientRect(); return [...document.querySelectorAll('#app button,#app .ttl')].filter(e => { const q = e.getBoundingClientRect(), d = document.createRange(); d.selectNodeContents(e); const t = e.tagName === 'BUTTON' ? q : d.getBoundingClientRect(); return t.width && t.left < r.right && t.right > r.left && t.top < r.bottom && t.bottom > r.top; }).length + (r.width === 48 && r.height === 48 ? 0 : 100); });
    check(`${tag}: in the lobby too, 48 x 48, over no button and no title`, await seen(pg) && over === 0, over);
    if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-lobby.png` });
    await pg.click('#how'); await pg.waitForSelector('#uh .say', { timeout: 5000 }); const lines = [], fit = [];
    for (let i = 0; i < 3; i++) {
      if (i) await pg.click('#uh .bar button:last-child');
      lines.push(await pg.textContent('#uh .say')); await pg.waitForTimeout(SHOTS ? 2250 : 60); fit.push(await cut(pg)); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-${i + 1}.png` });
    }
    check(`${tag}: a press opens three steps, a line each, in the page's language, nothing cut and all on one screen`, new Set(lines).size === 3 && lines.every(x => /[؀-ۿ]/.test(x) === (l === 'ar') && !/MISSING/.test(x)) && fit.every(f => !f.bad.length && !f.side && f.fits), JSON.stringify([lines, fit]));
    await pg.click('#uh .go2'); await pg.click('#how'); await pg.waitForSelector('#uh .say'); const places = new Set(), names = await pg.evaluate(() => [...document.querySelectorAll('#uh .nm2')].map(e => e.textContent)), many = SHOTS ? 80 : 60; for (let i = 0; i < many; i++) { places.add(await place(pg)); if (i % 12 === 11) await pg.click('#uh .bar button:last-child'); await pg.waitForTimeout(90); }
    check(`${tag}: a TV and a phone, each with its name over it, and neither changes its size or its place from one beat or step to the next`, places.size === 1 && names.length === 2 && new Set(names).size === 2, JSON.stringify([...places].slice(0, 3)) + names);
    while (await pg.textContent('#uh .say') !== lines[2]) await pg.click('#uh .bar button:last-child');
    await pg.click('#uh .bar button:first-child'); check(`${tag}: the other arrow goes a step back`, await pg.textContent('#uh .say') === lines[1]);
    await pg.click('#uh .more'); const rules = await pg.textContent('#uh .rl'), c1 = await cut(pg); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-rules.png` });
    check(`${tag}: under it the whole rules, and a button back to the steps`, rules.length > 200 && !/MISSING/.test(rules) && !c1.bad.length && !c1.side, rules.slice(0, 80)); await pg.click('#uh .go2'); await pg.waitForSelector('#uh .say');
    await pg.click('#uh .go2'); await pg.click('#how'); await pg.waitForSelector('#uh .say'); await pg.keyboard.press('Escape');
    check(`${tag}: it closes, opens again without a second fetch, and Escape closes it`, !await opened(pg) && await s.say('x') === 1);
    await pg.setViewportSize({ width: 320, height: 568 }); await pg.click('#how'); const small = []; for (let i = 0; i < 3; i++) { small.push(await cut(pg)); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-320-${i + 1}.png` }); await pg.click('#uh .bar button:last-child'); }
    check(`${tag}: on a phone 320 wide nothing is cut either, the button is on the screen`, small.every(f => !f.bad.length && !f.side && f.fits), JSON.stringify(small)); await pg.setViewportSize({ width: 390, height: 780 });
    if (game === 'quiz') {
      await s.say('start'); await pg.waitForSelector('[data-s="question"]', { timeout: 8000 }); check(`${tag}: when the question comes the panel closes by itself and the «!» is gone`, !await opened(pg) && !await seen(pg));
      await s.say('pause'); await pg.waitForSelector('[data-s="paused"]', { timeout: 8000 }); check(`${tag}: at the pause it is there again`, await seen(pg)); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-paused.png` });
    } else {
      await s.say('start'); await pg.waitForSelector('[data-s="card-wait"]', { timeout: 8000 }); check(`${tag}: while the phone waits the «!» is there`, await seen(pg)); if (SHOTS) await pg.screenshot({ path: `${SHOTS}/${game}-${l}-wait.png` });
      if (!await opened(pg)) await pg.click('#how'); await s.say('act'); await pg.waitForSelector('[data-s="card-act"]', { timeout: 8000 }); check(`${tag}: when the button comes the panel closes by itself and the «!» is gone`, !await opened(pg) && !await seen(pg));
    }
    check(`${tag}: no error on the page`, !errs.length, errs.join(' | ')); await ctx.close();
    if (l === 'ar') {
      await s.say('simple'); const c2 = await browser.newContext({ viewport: { width: 390, height: 780 }, reducedMotion: 'reduce' }), p2 = await c2.newPage(); await p2.goto(s.url + '?l=ar'); await p2.waitForSelector('#how');
      if (await seen(p2)) { await p2.click('#how'); await p2.waitForSelector('#uh .say'); check(`${tag}: in the simple look, or for whoever asked for less movement, nothing moves`, await p2.evaluate(() => document.getAnimations().length === 0)); if (SHOTS) await p2.screenshot({ path: `${SHOTS}/${game}-${l}-still.png` }); } else check(`${tag}: a phone that comes late sees the «!»`, false, await p2.getAttribute('#app', 'data-s'));
      await c2.close(); await s.say('nofile'); const c3 = await browser.newContext(), p3 = await c3.newPage(); await p3.goto(s.url + '?l=ar'); await p3.waitForSelector('#how'); await p3.click('#how'); await p3.waitForFunction(() => document.getElementById('how').style.display === 'none', null, { timeout: 5000 }).catch(() => {});
      check(`${tag}: a TV without the file: the «!» goes away and the page goes on`, !await seen(p3) && !await opened(p3)); await c3.close();
    }
  }
} finally { await browser.close(); for (const s of servers) s.p.kill(); rmSync(out, { recursive: true, force: true }); }
process.exit(failed ? 1 : 0);
