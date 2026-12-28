// The supporter card (docs/SUPPORT.md): the site's own rules (UrTV/website/relay/support.mjs, beside this repo) sign, the TV's Support.java checks. No network.
import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, existsSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..'), SITE = join(process.env.RELAY || join(ROOT, '../website/relay'), 'support.mjs'), APP = join(ROOT, 'android/app/src/main/java/sa/urtv/screensaver');
let bad = 0; const check = (w, ok, x) => { console.log((ok ? 'PASS ' : 'FAIL ') + w + (ok ? '' : ' -> ' + JSON.stringify(x))); if (!ok) bad++; };
const src = (n) => readFileSync(join(APP, n + '.java'), 'utf8'), tmp = mkdtempSync(join(tmpdir(), 'support-'));
try {
  const c = spawnSync('javac', ['-nowarn', '-encoding', 'UTF-8', '-d', tmp, join(APP, 'Support.java'), join(ROOT, 'tests/SupportRun.java')], { encoding: 'utf8' });
  check('the rules compile on a plain JVM', c.status === 0, c.stderr);
  const run = (...a) => spawnSync('java', ['-cp', tmp, 'sa.urtv.screensaver.SupportRun', ...a], { encoding: 'utf8' }).stdout.trim();
  const [x, y, on] = run('random').split(' ');
  check('the numbers are 32 letters and never the same', /^[0-9a-f]{32}$/.test(x) && /^[0-9a-f]{32}$/.test(y) && x !== y);
  check('it is on with our own site and its whole public key, and every part still asks Support.on() first: no row, no page, no question to the network without them', on === 'true' && /SITE = "https:\/\/urtv\.tv", KEY = "3059301306072a8648ce3d020106082a8648ce3d030107034200[0-9a-f]{130}"/.test(src('Support')) && /return !SITE\.isEmpty\(\) && !KEY\.isEmpty\(\)/.test(src('Support')) && /if \(Support\.on\(\) && !NowPlayingBridge\.kidsOn\(this\)\) row/.test(src('SettingsActivity')) && /if \(!Support\.on\(\)\) \{ finish\(\); return; \}/.test(src('SupportActivity')));
  check('a typed code is cleaned, a broken one is nothing', run('clean', 'k7m4 p2xd') === '[K7M4P2XD]' && run('clean', 'k7m4') === '[]');
  const at = (n, step) => Array.from({ length: n }, (_, i) => String(i * step));
  check('R-1216: the heading is one line that fits in both languages, and the code\'s field has no padding that cuts its letters', (src('SupportActivity').match(/page\.put\(heading\(/g) || []).length === 2 && /v\.setSingleLine\(true\);\s*while \(size > 60/.test(src('SupportActivity')) && /in\.setPadding\(0, 0, 0, 0\)/.test(src('SupportActivity')));
  check('the kind question comes after the fifth game and after every five more', run('games', ...at(16, 600)) === '5 10 15', run('games', ...at(16, 600)));
  check('a round with one remote counts as a game too (R-1244)', ['QuizActivity', 'AskActivity'].every(f => /turns\.result\([^;]*\); play\(QuizSound\.FANFARE\);/.test(src(f))));
  check('two fanfares of one game are one game', run('games', '0', '10', '600', '610', '1200', '1210', '1800', '2400') === '8');
  check('…not for a supporter, not with kids mode or the lock, never twice', /static boolean askNow\(Context c\) \{\s*if \(!Support\.on\(\) \|\| supporter\(c\)/.test(src('SupportActivity')) && /putInt\("games", 0\)\.apply\(\);\s*c\.startActivity/.test(src('SupportActivity')) && /\(a\.takka \|\| a\.zadhm\) && front && drawn > 0 && SupportActivity\.askNow/.test(src('QuizGamesActivity')) && /FANFARE\) SupportActivity\.gameEnded/.test(src('GameActivity')));
  if (existsSync(SITE)) {
    const { claim } = await import(SITE), pair = await crypto.subtle.generateKey({ name: 'ECDSA', namedCurve: 'P-256' }, true, ['sign', 'verify']);
    const key = Buffer.from(await crypto.subtle.exportKey('spki', pair.publicKey)).toString('hex'), kv = { get: async (k) => k === 'c:K7M4P2XD' ? { tvs: [] } : undefined, put: async () => {} };
    const all = []; for (let i = 0; i < 12; i++) { const j = JSON.stringify(await claim({ code: 'K7M4-P2XD', tv: x }, kv, { SIGN_KEY: pair.privateKey })); all.push(run('paid', j, x, key)); if (!i) { check('another TV cannot use this TV\'s yes', run('paid', j, y, key) === 'null'); check('a changed signature is refused', run('paid', j.replace(/"sign":"../, '"sign":"00'), x, key) === 'null'); } }
    check('the site\'s yes is read by the TV, twelve times out of twelve', all.every((r) => r === 'K7M4-P2XD'), all);
    check('a no says why', run('why', JSON.stringify(await claim({ code: '22222222', tv: x }, kv, {}))) === 'code');
  } else console.log('SKIP the site\'s side: no website folder here');
} finally { rmSync(tmp, { recursive: true, force: true }); }
console.log(bad ? bad + ' failed' : 'all good'); process.exit(bad ? 1 : 0);
