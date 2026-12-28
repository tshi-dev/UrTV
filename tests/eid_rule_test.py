#!/usr/bin/env python3
"""4.5 «تهنئة العيد»: which day of which Eid it is in this house. The home has the rule in Java (EidRule), the screensaver's page the same in JavaScript (src/template.html: houseHijri;
src/eid.js: eidAt, eidStrip): the two are run side by side over every day of eight years, with every correction and every answer to «العيد بكرة؟». Then the promises themselves: the 29th of Ramadan is
never the eve by itself, "no" leaves the 30th without a word of the Eid, an answer is that year's only, the correction is not touched, and the days of the Adha have their own names' order.
Run: python3 tests/eid_rule_test.py"""
import datetime
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


page, rule = (ROOT / "src/template.html").read_text(encoding="utf-8"), (HOME / "EidRule.java").read_text(encoding="utf-8")
check("no Android in the rule", "import android" not in rule)
check("the home's months are the page's own table", re.search(r"const UQ = \['([0-9a-f]+)', (\d+)\]", page).groups() == re.search(r'MONTHS = "([0-9a-f]+)";\s*static final long FIRST = (\d+)L', rule).groups())
if not shutil.which("javac") or not shutil.which("node"):
    print("SKIP the rule itself: no javac or no node here")
    sys.exit(1 if failed else 0)

E = lambda y, m, d: (datetime.date(y, m, d) - datetime.date(1970, 1, 1)).days
D = lambda n: datetime.date(1970, 1, 1) + datetime.timedelta(days=n)
tmp = tempfile.TemporaryDirectory()
subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp.name, str(HOME / "EidRule.java"), str(ROOT / "tests/EidRuleRun.java")], check=True)
def java(rows):
    out = subprocess.run(["java", "-cp", tmp.name, "sa.urtv.home.EidRuleRun"], input="\n".join("\t".join(map(str, r)) for r in rows) + "\n", check=True, capture_output=True, encoding="utf-8").stdout.splitlines()
    assert len(out) == len(rows), (len(out), len(rows))
    return out
look = (ROOT / "src/eid.js").read_text(encoding="utf-8")
def cut(a, b, s=page): return s[s.index(a):s.index(b, s.index(a))]
JS = ("const CONFIG = {hijri: 0}, _Q = new URLSearchParams('');\n" + cut("const UQ = [", "const hijriOf = d =>") + cut("const dayNo = (y, mo, d)", "// what is drawn, and when, is dist/eid.js")
      + cut("const EID_ON", "// ---- the look", look) + cut("function eidAt(", "const EID_DAYS = {", look) + "const near = h => " + cut("(h.m === 9 && h.d > 28", " && EID_HOUR") + ";" + """
const rows = JSON.parse(require('fs').readFileSync(0, 'utf8'));
process.stdout.write(rows.map(r => {
  if(r[0] === 'house'){ const h = houseHijri(+r[1], +r[2], +r[3]); return h.y + '-' + h.m + '-' + h.d; }
  if(r[0] === 'read'){ const h = houseHijri(+r[1], +r[5], +r[6]); return String(!eidAt(+r[1], +r[2], +r[3], r[7] === 1, r[8], +r[5], +r[6]) || near(h)); }
  if(r[0] === 'now'){ const e = eidAt(+r[1], +r[2], +r[3], r[7] === 1, r[8], +r[5], +r[6]); return e ? (e.n ? 'day ' : 'eve ') + e.y + '-' + e.eid + '-' + e.n + ' ' + e.first : 'none'; }
  const s = eidStrip(r[2] ? r[2].split(',').map(Number) : [], +r[1]);
  return s.own + s.w.map(x => ' ' + x.toFixed(4)).join('');
}).join('\\n'));
""")
(Path(tmp.name) / "eid.js").write_text(JS, encoding="utf-8")
def js(rows): return subprocess.run(["node", str(Path(tmp.name) / "eid.js")], input=json.dumps(rows), check=True, capture_output=True, encoding="utf-8").stdout.split("\n")

# ---- the two side by side: from 2025 to 2032 (Eids of 1446 to 1453)
days = range(E(2025, 1, 1), E(2033, 1, 1))
plain = java([["house", n, 0, 0] for n in days])
cal = {n: tuple(map(int, h.split("-"))) for n, h in zip(days, plain)}
fitr = [n for n in days if cal[n][1:] == (10, 1)]
adha = [n for n in days if cal[n][1:] == (12, 10)]
check("eight years: the Eids are found", len(fitr) == 8 and len(adha) == 8, (len(fitr), len(adha)))
check("the ones the world has seen are on their days", D(fitr[0]) == datetime.date(2025, 3, 30) and D(fitr[1]) == datetime.date(2026, 3, 20) and D(adha[0]) == datetime.date(2025, 6, 6) and D(adha[1]) == datetime.date(2026, 5, 27), [D(n).isoformat() for n in fitr + adha])
rows = [["house", n, k, 0] for n in days for k in (-2, -1, 0, 1, 2)]
near = [n for f in fitr for n in range(f - 6, f + 9)]
rows += [["house", n, k, f - k + s] for f in fitr for n in range(f - 6, f + 9) for k in (-2, -1, 0, 1, 2) for s in (-3, -2, -1, 0, 1, 2, 3)]
a, b = java(rows), js(rows)
check(f"the Hijri day of the house: Java and the page say the same in {len(rows)} cases", a == b, [(r, x, y) for r, x, y in zip(rows, a, b) if x != y][:3])
T = (0, 300, 1086, 1087, 1206, 1207, 1439)   # midnight, before dawn, Maghrib and Isha of that month (18:07, 20:07) and the minute before each
rows = [["now", n, m, 1087, 1207, k, said, 1, off] for f in fitr for n in range(f - 4, f + 6) for m in T for k in (-1, 0, 1) for said in (0, f - 1, f, f + 1, f - k, f - k + 1) for off in ("", "%d-10" % cal[f][0])]
rows += [["now", n, m, x, x + 90 if x > 0 else -1, k, 0, on, off] for f in adha for n in range(f - 4, f + 7) for m in T for k in (-1, 0, 2) for x in (1125, -1) for on in (0, 1) for off in ("", "%d-12" % cal[f][0], "%d-10" % cal[f][0])]
a, b = java(rows), js(rows)
check(f"what shows: Java and the page say the same in {len(rows)} cases (the question is the home's alone: the page shows nothing then)", ["none" if x.startswith("ask") else x for x in a] == b, [(r, x, y) for r, x, y in zip(rows, a, b) if x != y and not x.startswith("ask")][:3])

missed = [r for r, x in zip(rows, js([["read", *r[1:]] for r in rows])) if x != "true"]
check("the page has read its script (dist/eid.js) on every day it is needed", not missed, missed[:3])

# ---- the promises
def now(n, m, said=0, k=0, off="", on=1, mg=1087, isha=1207): return ["now", n, m, mg, isha, k, said, on, off]
out = java([now(f - 1, m) for f in fitr for m in range(0, 1440, 13)])
by = [out[i:i + len(range(0, 1440, 13))] for i in range(0, len(out), len(range(0, 1440, 13)))]
long29 = [cal[f - 1][2] == 29 for f in fitr]
check("both kinds of Ramadan are among them: of 29 days and of 30", any(long29) and not all(long29), long29)
check("the 29th of Ramadan is never the eve by itself: before Isha nothing, after it the one question", all(set(x.split()[0] for x in d) == {"none", "ask"} for d, short in zip(by, long29) if short), by[0][-3:])
check("the 30th is the eve from Maghrib, without a question", all(set(x.split()[0] for x in d) == {"none", "eve"} for d, short in zip(by, long29) if not short))
f29, f30 = fitr[long29.index(True)], fitr[long29.index(False)]
yes, no = int(java([["said", f29 - 1, 1]])[0]), int(java([["said", f29 - 1, 0]])[0])
check("yes is the day after, no the day after that", (yes, no) == (f29, f29 + 1))
check("yes: the eve at once, and the Eid tomorrow", java([now(f29 - 1, 1300, yes), now(f29, 480, yes)]) == [f"eve {cal[f29][0]}-10-0 {f29}", f"day {cal[f29][0]}-10-1 {f29}"])
def word(said, first):   # 8:00 and 21:40 of the day before the Eid and the five days from it
    return [x.split()[0] + (" " + x.split()[1].split("-")[2] if x[:3] in ("eve", "day") else "") for x in java([now(first + i, m, said) for i in range(-1, 5) for m in (480, 1300)])]
check("no: nothing of the Eid on the evening of the 29th nor all the 30th until its Maghrib, then the eve and three days", word(no, f29) == ["none", "none", "none", "eve 0", "day 1", "day 1", "day 2", "day 2", "day 3", "day 3", "none", "none"], word(no, f29))
check("yes on a year whose calendar has thirty: the eve and three days, not a fourth", word(f30 - 1, f30 - 1) == ["none", "eve 0", "day 1", "day 1", "day 2", "day 2", "day 3", "day 3", "none", "none", "none", "none"], word(f30 - 1, f30 - 1))
check("the same three days with no answer at all", word(0, f29)[2:] == ["day 1", "day 1", "day 2", "day 2", "day 3", "day 3", "none", "none", "none", "none"], word(0, f29))
year = [n for n in days if not f29 - 2 < n < f29 + 5]
check("an answer is for that Eid alone: every other day of the eight years is the calendar's", java([["house", n, 0, no] for n in year]) == [plain[n - days[0]] for n in year])
check("and one that does not fit the calendar (a wrong clock when it was given) is not used", java([["house", f29 + i, 0, f29 + s] for i in range(-3, 6) for s in (-5, -3, 3, 5)]) == [plain[f29 + i - days[0]] for i in range(-3, 6) for _ in range(4)])
check("the house's 30th of Ramadan after no is the 30th for every card", java([["house", f29 + i, 0, no] for i in (-1, 0, 1, 2, 3)]) == [f"{cal[f29][0]}-{x}" for x in ("9-29", "9-30", "10-1", "10-2", "10-3")])
check("with a correction of the person's too (theirs is a day behind)", java([["house", f29 + 1 + i, -1, f29 + 2] for i in (-1, 0, 1)]) == [f"{cal[f29][0]}-{x}" for x in ("9-29", "9-30", "10-1")])
A = adha[1]
y = cal[A][0]
check("the Adha: from Maghrib of the day of Arafah, its day and the three of Tashreeq, and no question", java([now(A - 1, 1086), now(A - 1, 1087), now(A, 0), now(A + 1, 600), now(A + 2, 600), now(A + 3, 1439), now(A + 4, 0)])
      == ["none", f"eve {y}-12-0 {A}", f"day {y}-12-1 {A}", f"day {y}-12-2 {A}", f"day {y}-12-3 {A}", f"day {y}-12-4 {A}", "none"])
check("one press turns this Eid off, not the next one", java([now(A, 600, off=f"{y}-12"), now(A - 1, 1300, off=f"{y}-12"), now(fitr[2], 600, off=f"{y}-12")]) == ["none", "none", f"day {cal[fitr[2]][0]}-10-1 {fitr[2]}"])
check("the switch: nothing at all, and no question", set(java([now(n, m, on=0) for n in (A, f29 - 1, f29) for m in T])) == {"none"})
check("no city's times yet: no eve and no question, the days themselves stay", java([now(f29 - 1, 1300, mg=-1, isha=-1), now(A - 1, 1300, mg=-1, isha=-1), now(f29, 600, mg=-1, isha=-1)]) == ["none", "none", f"day {cal[f29][0]}-10-1 {f29}"])
check("Isha not known: an hour and a half after Maghrib", [x.split()[0] for x in java([now(f29 - 1, 1176, isha=-1), now(f29 - 1, 1177, isha=-1)])] == ["none", "ask"])

# ---- the question, the greeting's coming and going, the settings
H = 3600_000
check("asked at most twice in an evening, an hour apart; a clock that went back does not silence it", java([["asks", 0, 0, 5 * H], ["asks", 1, 5 * H, 5 * H + 60000], ["asks", 1, 5 * H, 6 * H], ["asks", 2, 5 * H, 9 * H], ["asks", 1, 5 * H, 4 * H]]) == ["true", "false", "true", "false", "true"])
check("put aside: back by itself with the next part, or six hours later", java([["greets", "1448-10-1", "1448-10-0", 5 * H, 5 * H], ["greets", "1448-10-1", "1448-10-1", 5 * H, 10 * H], ["greets", "1448-10-1", "1448-10-1", 5 * H, 11 * H], ["greets", "1448-10-0", "", 0, 0]]) == ["true", "false", "true", "true"])
check("the two days to choose from: from the 28th to the third day, the same two whatever was answered; none in the rest of the year",
      java([["choices", f29 - 2, 0], ["choices", f29 - 1, 0], ["choices", f29 + 2, 0], ["choices", f29 - 3, 0], ["choices", f29 + 3, 0], ["choices", A, 0]]) == [f"{f29} {f29 + 1}"] * 3 + ["null"] * 3)
check("in a Ramadan of thirty the two days are the thirtieth and the one after", java([["choices", f30 - 1, 0], ["choices", f30 + 1, 0]]) == [f"{f30 - 1} {f30}"] * 2)
check("the next Eid from any day, and the one that is here while it lasts", java([["next", 10, f29 - 100, 0, 0], ["next", 10, f29 + 2, 0, 0], ["next", 10, f29 + 3, 0, 0], ["next", 12, A + 3, 0, 0], ["next", 10, f29 - 1, 0, no]])
      == [f"{f29} {cal[f29][0]}", f"{f29} {cal[f29][0]}", f"{fitr[fitr.index(f29) + 1]} {cal[f29][0] + 1}", f"{A} {y}", f"{no} {cal[f29][0]}"])
check("the settings' switch shows off for the Eid that was turned off, and on again when it is over", java([["offnow", f"{y}-12", A - 1, 0, 0], ["offnow", f"{y}-12", A + 3, 0, 0], ["offnow", f"{y}-12", A + 4, 0, 0], ["offnow", "", A, 0, 0]]) == ["true", "true", "false", "false"])
check("its light: dark from Maghrib to the sunrise", java([["dark", 367, 368, 1087], ["dark", 368, 368, 1087], ["dark", 1086, 368, 1087], ["dark", 1087, 368, 1087], ["dark", 700, -1, -1]]) == ["true", "false", "false", "true", "false"])

# ---- the photos
rows = [["strip", b, ",".join(map(str, s))] for b in (3.019, 1.6, 4) for s in ([], [1.5], [0.75], [1.5, 1.5], [1.33, .75, 1.33, 1.5], [.75] * 9, [9, .1, 1], [1.78, 1.78, 1.78], [2.4])]
a, b = java(rows), js(rows)
check("the photos' widths: Java and the page say the same", a == b, [(r, x, y) for r, x, y in zip(rows, a, b) if x != y][:3])
W = [[float(v) for v in x.split()[1:]] for x in a]
check("they always fill the band, and none is a sliver", all(abs(sum(w) - 1) < .001 and min(w) > .1 for w in W), a)
check("none of theirs: one of ours alone; one of theirs: beside one of ours; five at the most", a[0] == "0 1.0000" and a[1].startswith("1 0.49") and len(W[1]) == 2 and max(len(w) for w in W) <= 5, a[:6])
print(f"{failed} failed" if failed else "all passed")
sys.exit(1 if failed else 0)
