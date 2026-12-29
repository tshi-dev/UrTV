// R-1483: «الأسرع» on the phone: an answer the TV did not take (it was paused at that moment) still said «سجّلنا جوابك», and the buttons stayed shut. The page's own
// answer() is run here with the TV's possible replies. Run: node tests/quiz_answer_refused.test.mjs
import { readFileSync } from 'node:fs';
const page = readFileSync(new URL('../assets/quiz/play.html', import.meta.url), 'utf8');
const cut = n => { const a = page.indexOf('function ' + n + '('); const z = page.indexOf('\n}\n', a), one = page.indexOf('\n', a); return page.slice(a, page.slice(a, one).trimEnd().endsWith('}') ? one : z + 2); };
let failed = 0;
const check = (what, ok, x) => { console.log((ok ? 'PASS ' : 'FAIL ') + what + (ok ? '' : '  -> ' + JSON.stringify(x))); if (!ok) failed++; };
const run = async reply => {
  const make = new Function('reply', `
    var st = { ph: 'question', q: { x: 'n1', i: 0, pick: -1 } }, locked = {}, code = 'c', token = 't', sent = 0, drawn = 0;
    function remaining() { return 9000; } function render() { drawn++; }
    function api() { sent++; return reply === 'net' ? Promise.reject(new Error('net')) : Promise.resolve(reply); }
    ${cut('pickOf')} ${cut('answer')}
    return { tap: answer, pick: function () { return pickOf(st.q); }, sent: function () { return sent; } };`);
  const p = make(reply); p.tap(2); const at = p.pick(); await new Promise(r => setTimeout(r, 5)); const after = p.pick(); p.tap(1); return { at, after, sent: p.sent() };
};
let r = await run({ ok: true });
check('an answer the TV took stays, and a second tap sends nothing', r.at === 2 && r.after === 2 && r.sent === 1, r);
r = await run({ ok: false, e: 'done' });
check('the TV holds an earlier answer (done): it stays, and a second tap sends nothing', r.after === 2 && r.sent === 1, r);
for (const [what, reply] of [['closed (the TV is paused)', { ok: false, e: 'closed' }], ['too fast', { ok: false, e: 'rate' }], ['the seat is not known', { ok: false, e: 'token' }], ['an empty reply', null], ['no network', 'net']]) {
  r = await run(reply);
  check(what + ': nothing is said to be saved, and the person can press again', r.at === 2 && r.after === -1 && r.sent === 2, r);
}
process.exit(failed ? 1 : 0);
