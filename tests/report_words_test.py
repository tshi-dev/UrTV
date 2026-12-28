#!/usr/bin/env python3
"""4.3 B10: the report page (docs/share/, opened from the QR code of «أرسل تقرير» and of optimize/share.sh) asks what happened in the owner's own
words and does not send without them (5 characters at least, 500 at most), unless the summary already carries them («From the owner:», from
share.sh --owner). What is sent is the summary, then «From the owner:» and the words. Run on node with a stand-in page (no browser).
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
check("the page has the box, required by default, and «أرسل» starts off", '<textarea id="words" maxlength="500"' in html and 'id="send" type="button" disabled>' in html)
if not shutil.which("node"):
    print("SKIP the page's script: no node")
    sys.exit(1 if failed else 0)
script = html[html.index("<script>") + 8:html.index("</script>")]
harness = r"""
const els = {}; const el = id => els[id] || (els[id] = {id, hidden: true, disabled: id === 'send', textContent: '', value: '', handlers: {},
  addEventListener(k, f) { this.handlers[k] = f; }});
global.document = { getElementById: el };
let sent = [], answers = [], wake = {}, kept = {}, urls = new Set();
global.window = { addEventListener(k, f) { wake[k] = f; } };
Object.defineProperty(global, 'localStorage', { configurable: true, get() { if (kept === null) throw new Error('private'); return { getItem: k => kept[k] ?? null, setItem(k, v) { kept[k] = v; }, removeItem(k) { delete kept[k]; } }; } });
global.fetch = (u, o) => { urls.add(u); sent.push({ ...JSON.parse(o.body), type: o.headers['Content-Type'], cookies: o.credentials }); const a = answers.length ? answers.shift() : 204; return a ? Promise.resolve({ status: a }) : Promise.reject(new Error('no net')); };
const cases = JSON.parse(process.argv[process.argv.length - 1]), out = [], tick = () => new Promise(r => setTimeout(r, 10));
const open = async hash => { for (const k of Object.keys(els)) delete els[k]; global.location = { hash }; new Function(SCRIPT)(); await tick(); };
const press = async w => { el('words').value = w; if (el('words').handlers.input) el('words').handlers.input(); if (!el('send').disabled) { el('send').handlers.click.call(el('send')); await tick(); } };
(async () => {
for (const c of cases) {
  sent = []; answers = c.answers || []; kept = c.private ? null : {};
  await open('#' + (c.packed ? 'z.' + require('zlib').deflateRawSync(c.summary, { level: 9 }).toString('base64url') : encodeURIComponent(c.summary)));
  const r = { start: el('send').disabled };
  await press(c.words); r.after = el('send').disabled; r.said = el('done').textContent; r.waits = kept && kept['urtv-report'] || null;
  if (c.again) await press(c.again);
  if (c.online) { wake.online(); await tick(); }
  if (c.reopen !== undefined) await open(c.reopen);
  r.sent = sent; r.label = el('words-label').textContent; r.end = el('done').textContent; r.left = kept && kept['urtv-report'] || null; r.box = el('words').value; r.hidden = el('send').hidden;
  out.push(r);
}
console.log(JSON.stringify({ out, urls: [...urls] }));
})();
""".replace("SCRIPT", json.dumps(script))
S = "home: 4.3 (900)\nandroid: 14\n"
W = "the adhan did not play at Fajr"
cases = [{"summary": S, "words": ""}, {"summary": S, "words": " ok "}, {"summary": S, "words": W + " " + "x" * 600},
         {"summary": "home: 4.3\nFrom the owner:\nthe USB stick is not read\n", "words": "", "packed": True},
         {"summary": S, "words": W, "answers": [0, 204], "again": W}, {"summary": S, "words": W, "answers": [429], "online": True}, {"summary": S, "words": W, "answers": [503], "reopen": ""},
         {"summary": S, "words": W, "answers": [0, 0], "again": W + " today"}, {"summary": S, "words": W, "answers": [400]}, {"summary": S, "words": W, "answers": [0], "private": True},
         {"summary": "UrTV problem report, x\n" + "a line of it\n" * 2000, "words": W, "packed": True}]
r = subprocess.run(["node", "-e", harness, json.dumps(cases)], capture_output=True, text=True)
try:
    got = json.loads(r.stdout)
except ValueError:
    got = None
check("the page's script runs", got is not None and len(got["out"]) == len(cases), r.stderr[-400:])
check("nothing of Google in the page, one address, ours", "google" not in html.lower() and re.findall(r'"(https?://[^"]+)"', script) == ["https://c.urtv.tv/s"] and (got is None or got["urls"] == ["https://c.urtv.tv/s"]))
if got:
    a, b, c, d, again, online, reopen, changed, never, private, long = got["out"]
    check("no words: «أرسل» stays off and nothing is sent", a["start"] and a["after"] and not a["sent"], a)
    check("fewer than 5 characters: still off, nothing sent", b["after"] and not b["sent"], b)
    t = c["sent"][0]["t"] if c["sent"] else ""
    check("words: «أرسل» comes on; the summary is sent, then «From the owner:» and the words, cut at 500",
          t.startswith("home: 4.3 (900)\nandroid: 14\n\nFrom the owner:\n" + W + " ") and len(t.split("From the owner:\n")[1].rstrip("\n")) == 500, c)
    check("as JSON, with a number of eight digits and no cookie; then nothing stays on the phone", c["sent"][0]["v"] == 1 and re.fullmatch(r"[0-9]{8}", c["sent"][0]["id"]) is not None and c["sent"][0]["type"] == "application/json"
          and c["sent"][0]["cookies"] == "omit" and c["left"] is None and c["hidden"] and c["sent"][0]["id"] in c["said"], c)
    check("the summary already has the owner's words: the box is optional, it sends as it is; a packed code of an older version reads the same", not d["start"] and d["sent"][0]["t"] == "home: 4.3\nFrom the owner:\nthe USB stick is not read\n"
          and "اختياري" in d["label"], d)
    same = lambda r: len(r["sent"]) == 2 and r["sent"][0]["id"] == r["sent"][1]["id"] and r["sent"][0]["t"] == r["sent"][1]["t"]
    check("no internet: the words stay in the box and on the phone, «أرسل» is on again; pressed again it is the same report", not again["after"] and again["waits"] and "محفوظ" in again["said"] and same(again) and again["left"] is None and again["hidden"], again)
    check("too many now: it goes when the internet is back", same(online) and online["left"] is None and "وصل بلاغك" in online["end"], online)
    check("the page closed: it goes at the next opening, also without a code", same(reopen) and reopen["left"] is None and "وصل بلاغك" in reopen["end"], reopen)
    check("other words after a failure are another report, and the last one waits", len(changed["sent"]) == 2 and changed["sent"][0]["id"] != changed["sent"][1]["id"] and "today" in (changed["left"] or ""), changed)
    check("one the service will never take does not wait for ever", never["left"] is None and "ما قدرنا نقرأ" in never["said"], never)
    check("a private window: nothing can be kept, the words stay in the box", private["box"] == W and not private["after"] and len(private["sent"]) == 1, private)
    check("a very long summary: the words arrive whole, never over what the service takes", len(long["sent"][0]["t"]) == 12000 and long["sent"][0]["t"].endswith("From the owner:\n" + W + "\n"), len(long["sent"][0]["t"]))
sys.exit(1 if failed else 0)
