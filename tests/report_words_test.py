#!/usr/bin/env python3
"""4.3 B10: the page behind the code on the TV («أرسل تقرير», the setup, optimize/share.sh) asks what happened in the owner's own words and does not send without them (5 characters at least),
unless the summary already carries them («From the owner:», share.sh --owner). docs/share is a door to urtv.tv/report and, when that cannot be opened, the small form itself. Both are made in the
website's repository (tools/door.mjs), where a real browser walks through them; here the page's own scripts run on node with a stand-in page.
    python3 tests/report_words_test.py"""
import json, re, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

html = (ROOT / "docs/share/index.html").read_text(encoding="utf-8")
hosts = set(re.findall(r"https?://([a-z0-9.-]+)", html)) - {"www.w3.org"}
check("nothing of Google in the page; our own addresses and GitHub's issues only", "google" not in html.lower() and hosts == {"urtv.tv", "c.urtv.tv", "github.com"}, hosts)
check("no quote marks around names, no font file inside", not re.search("[«»]", re.sub(r"<!--.*?-->|<script>.*?</script>", "", html, flags=re.S)) and "data:font" not in html and "base64,AAEAAA" not in html)
if not shutil.which("node"):
    print("SKIP the page's scripts: no node")
    sys.exit(1 if failed else 0)
scripts = re.findall(r"<script>(.*?)</script>", html, re.S)
form, door = next(x for x in scripts if "const TO=" in x), next(x for x in scripts if "door.png" in x)
harness = r"""
const tick = (n = 15) => new Promise(r => setTimeout(r, n)), zlib = require('zlib'), out = [];
function world() { return { kept: {}, sent: [], answers: [], urls: new Set(), keeps: true }; }
async function open(w, hash) {
  const els = {}, on = {}, el = k => els[k] || (els[k] = { hidden: false, disabled: false, textContent: '', value: k === '[name=kind]:checked' ? 'problem' : '', focus() { }, dataset: {} });
  const store = o => ({ getItem: k => o[k] ?? null, setItem(k, v) { o[k] = String(v); }, removeItem(k) { delete o[k]; } }), tab = {}, window = {};
  const env = { document: { documentElement: {}, querySelector: el, querySelectorAll: () => [] }, location: { hash, search: '', pathname: '/UrTV/share/', hostname: 'tshi-dev.github.io' }, history: { replaceState() { } }, navigator: { language: 'ar' }, window, scrollTo() { },
    addEventListener(k, f) { on[k] = f; }, fetch: async (u, o) => { w.urls.add(u); w.sent.push(JSON.parse(o.body)); const a = w.answers.length ? w.answers.shift() : 204; if (!a) throw new Error('no net'); return { status: a }; } };
  const f = new Function(...Object.keys(env), 'localStorage', 'sessionStorage', FORM);
  const shut = new Proxy({}, { get() { throw new Error('private'); } }); f(...Object.values(env), w.keeps ? store(w.kept) : shut, w.keeps ? store(tab) : shut);
  await tick(); return { el, on, press: async words => { el('#words').value = words; el('#words').oninput(); await el('#form').onsubmit({ preventDefault() { } }); await tick(); }, said: () => el('#said').textContent, thanks: () => el('#thanks').hidden === false };
}
const z = t => '#z.' + zlib.deflateRawSync(t, { level: 9 }).toString('base64url'), S = 'UrTV problem report, x\nandroid: 14\n', W = 'the adhan did not play at Fajr', r = {};
(async () => {
  let w = world(), p = await open(w, z(S)); await p.press(''); await p.press(' ok '); r.none = [w.sent.length, p.said()]; await p.press(W); r.words = [w.sent, p.thanks(), w.kept, p.el('#number').textContent]; r.urls = [...w.urls];
  w = world(); p = await open(w, '#' + encodeURIComponent(S)); await p.press(W); r.quoted = w.sent;
  w = world(); p = await open(w, z(S + 'From the owner:\nthe USB stick is not read\n')); r.label = p.el('#wlabel').textContent; await p.press(''); r.owner = w.sent;
  w = world(); w.answers = [0, 0]; p = await open(w, z(S)); await p.press('first words'); p = await open(w, z(S)); w.sent.length = 0; w.answers = [0, 0, 204]; await p.press('second words'); r.two = [p.said(), JSON.parse(w.kept['urtv-waits'] || '[]').length]; w.sent.length = 0; w.answers = []; p = await open(w, ''); r.both = [w.sent, w.kept['urtv-waits'] || null, p.said()];
  w = world(); w.answers = Array(60).fill(0); p = await open(w, z(S)); for (let i = 1; i <= 6; i++) await p.press('words number ' + i); r.six = [p.said(), JSON.parse(w.kept['urtv-waits']).map(x => x.t.trim().slice(-1)).join('')];
  w = world(); w.answers = [429, 204]; p = await open(w, z(S)); await p.press(W); p.on.online(); p.on.online(); await tick(); r.online = [w.sent, w.kept['urtv-waits'] || null, p.thanks()];
  w = world(); w.answers = [400]; p = await open(w, z(S)); await p.press(W); r.never = [w.kept['urtv-waits'] || null, p.said()];
  w = world(); w.keeps = false; w.answers = [0, 204]; p = await open(w, z(S)); await p.press(W); r.nothing = [p.said(), p.el('#words').value]; await p.press(W); r.nothing.push(w.sent.map(x => x.id), p.thanks());
  // the door: open, shut, no answer at all; the code behind the # goes along
  for (const how of ['open', 'shut', 'silent']) { let to = '', img, t; const root = { className: 'door' }; new Function('document', 'location', 'Image', 'window', 'CODE', 'setTimeout', door)({ documentElement: root }, { replace: u => { to = u; } }, function () { img = this; }, {}, '#z.abc', f => { t = f; }); if (how === 'open') img.onload(); if (how === 'shut') img.onerror(); const before = [to, root.className]; t(); r[how] = [before, [to, root.className], img.src.split('?')[0]]; }
  console.log(JSON.stringify(r)); process.exit(0);
})();
""".replace("FORM)", json.dumps(form) + ")").replace("'setTimeout', door)", "'setTimeout', " + json.dumps(door) + ")")
r = subprocess.run(["node", "--input-type=commonjs", "-"], input=harness, capture_output=True, text=True)
try:
    g = json.loads(r.stdout)
except ValueError:
    g = None
check("the page's scripts run", g is not None, r.stderr[-600:])
if g:
    W = "the adhan did not play at Fajr"
    check("no words, or fewer than 5 characters: nothing is sent, and it says why", g["none"][0] == 0 and "سطر" in g["none"][1], g["none"])
    sent, thanks, kept, number = g["words"]
    check("words: the summary, then «From the owner:» and the words, with a number of eight digits", len(sent) == 1 and sorted(sent[0]) == ["id", "t", "v"] and sent[0]["v"] == 1 and re.fullmatch(r"[0-9]{8}", sent[0]["id"]) and sent[0]["t"] == "UrTV problem report, x\nandroid: 14\n\nFrom the owner:\n" + W + "\n", sent)
    check("then it says thanks with the number, and nothing stays on the phone", thanks and sent[0]["id"] in number and not {"urtv-waits", "urtv-draft"} & set(kept), [number, kept])
    check("one address, ours", g["urls"] == ["https://c.urtv.tv/s"], g["urls"])
    check("a quoted code of an older version reads the same", g["quoted"][0]["t"] == sent[0]["t"], g["quoted"])
    check("the summary already has the owner's words: the box is optional, it goes as it is", "اختياري" in g["label"] and len(g["owner"]) == 1 and g["owner"][0]["t"].endswith("the USB stick is not read"), g["owner"])
    check("two reports that did not go: both are kept", "محفوظ" in g["two"][0] and g["two"][1] == 2, g["two"])
    both, left, said = g["both"]
    check("and both go at the next opening, each once, also without a code", [x["t"].split("owner:\n")[1].strip() for x in both] == ["first words", "second words"] and both[0]["id"] != both[1]["id"] and left is None and "وصلتنا" in said, g["both"])
    check("five wait at most: the oldest goes, and the page says so", g["six"][1] == "23456" and "راح أقدمها" in g["six"][0], g["six"])
    check("the internet is back: it goes once, with the same number", len(g["online"][0]) == 2 and g["online"][0][0] == g["online"][0][1] and g["online"][1] is None and g["online"][2], g["online"])
    check("one the service will never take does not wait for ever", g["never"][0] is None and "ما قدرنا نقرأ" in g["never"][1], g["never"])
    said, box, ids, thanks = g["nothing"]
    check("a browser that keeps nothing: it does not say saved, the words stay in the box, the same report again", "محفوظ" not in said and "ما دامت الصفحة مفتوحة" in said and box == W and len(ids) == 2 and ids[0] == ids[1] and thanks, g["nothing"])
    go = "https://urtv.tv/report#z.abc"
    check("the door: open, it hands over with everything behind the #", g["open"][0][0] == go and g["open"][2] == "https://urtv.tv/door.png", g["open"])
    check("shut or silent for three seconds: the small form stays", g["shut"] == [["", ""], ["", ""], "https://urtv.tv/door.png"] and g["silent"] == [["", "door"], ["", ""], "https://urtv.tv/door.png"], [g["shut"], g["silent"]])
sys.exit(1 if failed else 0)
