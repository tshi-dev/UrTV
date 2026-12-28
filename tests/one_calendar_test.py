#!/usr/bin/env python3
"""4.5: one calendar in the house. The answer to «العيد بكرة؟» (EidRule.house in the home, houseHijri on the page) decides which day it is for everything that counts the days of Ramadan: the
iftar's evening and its cannon, the imsak, التراويح or العشاء, the day's part, «إلى نهاية رمضان» of the family's khatma, and the date written under the clock. The home's rule (EidRule,
IftarPlan, KhatmaDays) and the page's own functions (src/template.html, src/iftar.js) are run side by side over the end of nine Ramadans with every answer and every correction; then the
promises are said by name: "no" gives the thirtieth evening everything a Ramadan evening has, "yes" gives the next day nothing of Ramadan. And every place is really asked through it.
Run: python3 tests/one_calendar_test.py"""
import datetime
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:700]))
    failed += not ok


def read(p): return Path(p).read_text(encoding="utf-8")


page, iftar = read(ROOT / "src/template.html"), read(ROOT / "src/iftar.js")
day, home, call, dua, main = read(H / "tilawah/RamadanDay.java"), read(H / "IftarHome.java"), read(H / "KhatmaCall.java"), read(H / "tilawah/DuaDays.java"), read(H / "MainActivity.java")
# ---- every place asks the one calendar
check("Ramadan's day and the day after it are the house's (the countdown, its boxes, the cannon and the settings' page all read this one)",
      "Eid.house(c, fragment, n), Eid.house(c, fragment, n + 1)[1]" in day and "islamic" not in day)
check("the kept day is read again the moment they answer", 'IftarPlan.kept(ms, tz.getID(), Eid.said(a), cfg.fragment)' in home)
check("the khatma's Ramadan too, when it is chosen and when it is said later", "EidRule.house(d.toEpochDay(), shift, said)[1]" in call and "KhatmaDays.house(state.goal, shift, said)" in call and "islamic" not in call)
check("the duas' Hijri day, and their alarm is set again after an answer", "Eid.moved(c, fragment, d)" in dua and "AdhanSync.duas(app)" in read(H / "Eid.java"))
check("the date in words, in numbers, in English and on «كنبة»", main.count(", moved, ") >= 3 and "Eid.moved(this, cfg.fragment, now)" in main and all("Eid.moved(" in read(H / f) for f in ("HomeMini.java", "KhatmaActivity.java")))
left = [l.strip()[:120] for l in (page + iftar).split("\n") if "hijriOf(" in l and "const hijriOf" not in l and "raw ? hijriOf" not in l]
check("the page: nothing reads the calendar past the house's day (but Isha's thirty minutes, which are Umm al-Qura's own table)", not left, left)
if not shutil.which("javac") or not shutil.which("node"):
    print("SKIP the days themselves: no javac or no node here")
    sys.exit(1 if failed else 0)

E = lambda y, m, d: (datetime.date(y, m, d) - datetime.date(1970, 1, 1)).days
D = lambda n: datetime.date(1970, 1, 1) + datetime.timedelta(days=n)


def cut(a, b, s=page): return s[s.index(a):s.index(b, s.index(a))]


JS = ("let DAY = 0, SHIFT = 0; const CONFIG = {hijri: 0, taraweeh: ''}, _Q = new URLSearchParams(''), pad = n => String(n).padStart(2, '0'), ar = String, fmtTime = (h, m) => h + ':' + pad(m);\n"
      "const riyadhParts = () => { const [y, mo, d] = dayOf(DAY); return {y, mo, d}; }, khDay = d => d, cdToday = () => DAY * 864e5 + 432e5, computePrayers = () => ({Fajr: '05:00'});\n"   # the dawn's own minute is iftar's own test
      + cut("const UQ = [", "const hijriOf = d =>") + cut("const dayNo = (y, mo, d)", "// what is drawn, and when, is dist/eid.js").replace("const EID_SAID", "let EID_SAID")
      + cut("const khAt = ", "const khDay") + cut("function khLast(", "// thirty equal pieces") + cut("const IFT_AFTER =", "function iftarDay(", iftar) + cut("function iftarKhatma(", "function iftarDraw(", iftar) + r"""
process.stdout.write(JSON.parse(require('fs').readFileSync(0, 'utf8')).map(([n, k, said, goal]) => {
  DAY = n; CONFIG.hijri = k; EID_SAID = said;
  const h = hijriToday(), mid = n * 864e5, f = mid + 18e6, m = mid + 648e5, d = {date: new Date(mid).toISOString().slice(0, 10), f: {h: 5, mi: 0}, m: {h: 18, mi: 0}, i: {h: 20, mi: 0}};
  const ev = iftarPhase(m - 3e5, f, m, h.m, 15, 30), nt = iftarPhase(f - 3e5, f, m, h.m, 15, 30), w = ev && iftarWords(ev, d, h).b;
  const last = khLast(khAt(goal) / 864e5 - .5), said1 = khGoal('r' + goal, goal);
  if(!!said1 !== (last >= n)) return 'the goal is said past its day';
  return [h.y + '-' + h.m + '-' + h.d, ev || 'none', nt || 'none', !ev ? '-' : w[0][0] === 'التراويح' ? 'taraweeh' : 'isha', !ev ? '-' : w[2][1].split(' ')[1], 'r' + new Date(last * 864e5).toISOString().slice(0, 10)].join(' ');
}).join('\n'));
""")
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(H / f) for f in ("EidRule.java", "IftarPlan.java", "KhatmaDays.java")], str(ROOT / "tests/OneCalendarRun.java")], check=True)
    (Path(tmp) / "one.js").write_text(JS, encoding="utf-8")

    def java(rows):
        return subprocess.run(["java", "-cp", tmp, "sa.urtv.home.OneCalendarRun"], input="\n".join("\t".join(map(str, r)) for r in rows) + "\n", check=True, capture_output=True, encoding="utf-8").stdout.splitlines()

    def js(rows):
        return subprocess.run(["node", str(Path(tmp) / "one.js")], input=json.dumps(rows), check=True, capture_output=True, encoding="utf-8").stdout.split("\n")

    # the first of Shawwal of 1448 to 1456 by the calendar, and the thirtieth or twenty-ninth before it
    span = range(E(2027, 1, 1), E(2034, 12, 31))
    cal = {n: tuple(map(int, r.split()[0].split("-"))) for n, r in zip(span, java([[n, 0, 0, "2027-03-08"] for n in span]))}
    fitr = [n for n in span if cal[n][1:] == (10, 1)]
    lens = {n: cal[n - 1][2] for n in fitr}
    check("nine Ramadans, of 29 and of 30 days", len(fitr) == 9 and set(lens.values()) == {29, 30}, lens)
    rows = [[n, k, s and f - k + s - 9, str(D(f - 1))] for f in fitr for k in (-2, -1, 0, 1, 2) for s in (0, 8, 9, 10, 11) for n in range(f - 34, f + 8)]
    a, b = java(rows), js(rows)
    short = [" ".join(x.split()[:5] + x.split()[6:7]) for x in a]
    check(f"the home and the page say the same in {len(rows)} cases: the day, the evening, the night, التراويح, the part, the khatma's last day", short == b, [(r, x, y) for r, x, y in zip(rows, short, b) if x != y][:3])
    check("the cannon goes with the evening, always and only", all(("cannon" in x) == (" iftar " in x) for x in a), next((x for x in a if ("cannon" in x) != (" iftar " in x)), ""))
    check("a date line is written by hand only where the calendar cannot say it", all(x.endswith(("own", "moved!")) for x in a) and not [x for r, x in zip(rows, a) if not r[2] and "moved" in x])

    # ---- the promises, by name
    def one(n, said=0, goal=None): return java([[n, 0, said, goal or str(D(n))]])[0].split()
    f29, f30 = next(f for f in fitr if lens[f] == 29), next(f for f in fitr if lens[f] == 30)   # 1448: 29 days; 1451: 30
    check("29 days, nobody was asked: the evening of the 29th is Ramadan's last, the next day has nothing", one(f29 - 1)[:5] == ["1448-9-29", "iftar", "suhoor", "isha", "29"] and one(f29)[:6] == ["1448-10-1", "none", "none", "-", "-", "quiet"], (one(f29 - 1), one(f29)))
    no = f29 + 1   # «لا، بكرة صيام» on the 29th: the Eid is the day after tomorrow
    check("«no»: the 29th is not the last evening any more", one(f29 - 1, no)[:5] == ["1448-9-29", "iftar", "suhoor", "taraweeh", "29"], one(f29 - 1, no))
    check("«no»: the thirtieth has its imsak, its countdown, its cannon and its part, and is the last", one(f29, no)[:6] == ["1448-9-30", "iftar", "suhoor", "isha", "30", "cannon"], one(f29, no))
    check("«no»: the day after it is the Eid", one(f29 + 1, no)[0] == "1448-10-1" and one(f29 + 1, no)[1] == "none", one(f29 + 1, no))
    yes = f30 - 1   # a Ramadan of 30 days by the calendar, and on the 29th they say that the Eid is tomorrow
    check("«yes» on the 29th of thirty days: that evening is the last", one(f30 - 2, yes)[:5] == ["1451-9-29", "iftar", "suhoor", "isha", "29"], one(f30 - 2, yes))
    check("«yes»: the next day has no imsak, no countdown and no cannon", one(f30 - 1, yes)[:6] == ["1451-10-1", "none", "none", "-", "-", "quiet"], one(f30 - 1, yes))
    check("the khatma's goal ends with the Ramadan they fasted, a day later or earlier", one(f29, no, str(D(f29 - 1)))[6] == "r" + str(D(f29)) and one(f30 - 2, yes, str(D(f30 - 1)))[6] == "r" + str(D(f30 - 2)) and one(f29 - 20, 0, str(D(f29 - 1)))[6] == "r" + str(D(f29 - 1)))
print("one calendar: " + ("all good" if not failed else f"{failed} failed"))
sys.exit(1 if failed else 0)
