#!/usr/bin/env python3
"""4.5 «تكبير العيد»: after which prayers of which days its card shows, minute by minute. The home has the rule in Java (TakbeerRule), the screensaver's page the same in JavaScript (src/eid.js:
tkCounts, tkAt, tkDue): the two are run side by side over every minute of every day near an Eid. Then the promises: the Fitr from Maghrib of its sure eve to the Eid prayer, the Adha after every
prayer from the dawn of Arafah to the Asr of the thirteenth and not one more, never in the minutes of an adhan or its prayer; and the page's own turn beside the greeting's.
Run: python3 tests/takbeer_rule_test.py"""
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


page, look, rule = [(ROOT / p).read_text(encoding="utf-8") for p in ("src/template.html", "src/eid.js", "android/launcher/src/main/java/sa/urtv/home/TakbeerRule.java")]
check("no Android in the rule", "import android" not in rule)
iqama = re.search(r"iqama: \{Fajr:(\d+), Dhuhr:(\d+), Asr:(\d+), Maghrib:(\d+), Isha:(\d+)\}", page).groups()
check("the home and the page know the same iqama", re.search(r"IQAMA = \{([^}]+)\}", (HOME / "AdhanBarText.java").read_text(encoding="utf-8")).group(1).replace(" ", "").split(",") == list(iqama)
      == re.search(r"IQAMA = \{([^}]+)\}", (ROOT / "tests/TakbeerRuleRun.java").read_text(encoding="utf-8")).group(1).replace(" ", "").split(","), iqama)
if not shutil.which("javac") or not shutil.which("node"):
    print("SKIP the rule itself: no javac or no node here")
    sys.exit(1 if failed else 0)

tmp = tempfile.TemporaryDirectory()
subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp.name, str(HOME / "TakbeerRule.java"), str(ROOT / "tests/TakbeerRuleRun.java")], check=True)
def java(rows):
    return [int(x) for x in subprocess.run(["java", "-cp", tmp.name, "sa.urtv.home.TakbeerRuleRun"], input="\n".join("\t".join(map(str, r)) for r in rows) + "\n", check=True, capture_output=True, encoding="utf-8").stdout.split()]
def cut(a, b, s=look): return s[s.index(a):s.index(b, s.index(a))]
(Path(tmp.name) / "tk.js").write_text("const CONFIG = {" + cut("iqama: {", "\n", page) + "};\n" + cut("const EID_SHOW", "\n") + "\n" + cut("const TAKBEER", "\nlet TK_NOW").replace("__TAKBEER__", "''") + "\n" + cut("function tkCounts(", "function tkHide(") + """
const near = h => (""" + cut("h.m === 9 && h.d > 28", ") && EID_HOUR", page) + """);
const rows = JSON.parse(require('fs').readFileSync(0, 'utf8'));
process.stdout.write(rows.map(([m, d, eve, min, fri, ...t]) => { const h = {m, d}; return tkDue(h, !!eve, min, t, !!fri) + '|' + tkTurn(h, !!eve, min, t, 365, !!fri) + '|' + near(h); }).join('\\n'));
""", encoding="utf-8")
def js(rows): return [x.split("|") for x in subprocess.run(["node", str(Path(tmp.name) / "tk.js")], input=json.dumps(rows), check=True, capture_output=True, encoding="utf-8").stdout.split("\n")]

FAJR, DHUHR, ASR, MAGHRIB, ISHA = T = (290, 725, 926, 1087, 1207)
LATE = (170, 790, 1030, 1290, 1425)   # a summer in the north: Isha at 23:45, its card in the new day
DAYS = [(9, d, 0) for d in (1, 28, 29, 30)] + [(9, d, 1) for d in (29, 30)] + [(10, d, 0) for d in (1, 2, 3, 4)] + [(11, 9, 0), (1, 1, 0), (8, 30, 0)] + [(12, d, 0) for d in range(7, 16)]
rows = [[m, d, eve, n, fri, *t] for m, d, eve in DAYS for fri in (0, 1) for t in (T, LATE) for n in range(1440)]
a, b = java(rows), js(rows)
check(f"Java and the page say the same in {len(rows)} minutes", a == [int(x[0]) for x in b], [(r, x, y) for r, x, y in zip(rows, a, b) if x != int(y[0])][:3])
missed = [r for r, x in zip(rows, b) if (x[0] != "-1" or x[1]) and x[2] != "true"]
check("the page has read its script on every day it is needed", not missed, missed[:3])

NAMES = ("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha", "last Isha")
def cards(m, d, eve=0, fri=0, t=T):   # {which prayer: (its first minute, how long)}
    out = {}
    for n, i in enumerate(java([[m, d, eve, n, fri, *t] for n in range(1440)])):
        if i >= 0: out[NAMES[i]] = (out.get(NAMES[i], (n, 0))[0], out.get(NAMES[i], (n, 0))[1] + 1)
    return out
five = {"Fajr": (FAJR + 35, 5), "Dhuhr": (DHUHR + 30, 5), "Asr": (ASR + 30, 5), "Maghrib": (MAGHRIB + 20, 5), "Isha": (ISHA + 30, 5)}
check("R-905: the 29th of Ramadan, nobody said it is the Eid: nothing, all day", cards(9, 29) == {} and cards(9, 30) == {})
check("the sure eve of the Fitr: after its Maghrib and its Isha, and no prayer of that day before", cards(9, 29, 1) == cards(9, 30, 1) == {k: five[k] for k in ("Maghrib", "Isha")}, cards(9, 30, 1))
check("the morning of the Fitr: after the dawn alone, then the Eid is prayed", cards(10, 1) == {"Fajr": five["Fajr"]} and cards(10, 2) == cards(10, 3) == {}, cards(10, 1))
check("the Adha: the five prayers of Arafah, of its day and of two days after it", all(cards(12, d) == five for d in (9, 10, 11, 12)), [cards(12, d) for d in (9, 10, 11, 12)])
check("the thirteenth: to its Asr, and not one more; the eighth and the fourteenth: none", cards(12, 13) == {k: five[k] for k in ("Fajr", "Dhuhr", "Asr")} and cards(12, 8) == cards(12, 14) == cards(12, 7) == {}, cards(12, 13))
check("on a Friday the Dhuhr's waits for the sermon and the prayer", cards(12, 11, fri=1)["Dhuhr"] == (DHUHR + 40, 5))
check("five minutes each, after the iqama and the prayer, never in the minutes of the adhan", all(k == 5 and s >= t + int(q) + 10 for (s, k), t, q in zip(five.values(), T, iqama)))
late = {d: cards(12, d, t=LATE).get("last Isha") for d in range(9, 15)}
check("an Isha just before midnight has its card in the new day, for the prayers that count", late == {9: None, 10: (15, 5), 11: (15, 5), 12: (15, 5), 13: (15, 5), 14: None}, late)
check("the late Isha of the Fitr's eve too, and none after its own evening", cards(10, 1, t=LATE)["last Isha"] == (15, 5) and cards(10, 2, t=LATE) == {})

# ---- the page's turn
def turns(m, d, eve=0, fri=0, t=T):   # [(its first minute, its words)]
    out = [x[1] for x in js([[m, d, eve, n, fri, *t] for n in range(1440)])]
    return [(n, w) for n, w in enumerate(out) if w and (n == 0 or out[n - 1] != w)], sum(1 for w in out if w)
every = js([[m, d, eve, n, 0, *T] for m, d, eve in DAYS for n in range(1440)])
check("only in minutes 20 to 25 of the half hour: the greeting has the twenty before it, the usual page the rest", all(20 <= n % 1440 % 30 < 25 for n, x in enumerate(every) if x[1]))
got, n = turns(9, 30, 1)
check("the Fitr's eve from its Maghrib, every half hour", got[0][0] == 1100 and n == 5 * 12 and {w for _, w in got} == {"ليلة العيد، وقت التكبير"} and turns(9, 29) == turns(9, 30) == ([], 0), got[:3])
got, n = turns(10, 1)
check("its morning by its own name from the dawn, until 20 minutes after the sunrise", got[-1][0] + 5 <= 365 + 20 and got[-1][0] >= 350 and got[-1][1] == "صباح العيد، وقت التكبير" and got[0] == (20, "ليلة العيد، وقت التكبير") and turns(10, 2) == ([], 0), got)
got, n = turns(12, 9)
check("Arafah: once after each prayer, after its card, by the day's name; the evening is the Eid's eve", [w for _, w in got] == ["يوم عرفة، بعد الصلاة"] * 3 + ["ليلة العيد، بعد الصلاة"] * 2 and n == 25
      and all(five[k][0] + 5 <= s < five[k][0] + 35 for (s, _), k in zip(got, five)), got)
check("the Eid's day and the days of Tashreeq have their names, the thirteenth ends with its Asr", {w for _, w in turns(12, 10)[0]} == {"يوم العيد، بعد الصلاة"} and [w for _, w in turns(12, 13)[0]] == ["أيام التشريق، بعد الصلاة"] * 3 and turns(12, 14) == turns(12, 8) == ([], 0), turns(12, 13))
print(f"{failed} failed" if failed else "all passed")
sys.exit(1 if failed else 0)
