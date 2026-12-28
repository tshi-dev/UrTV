#!/usr/bin/env python3
"""4.4 «العدّ التنازلي» set on the TV (CountdownActivity, from its card in «بطاقاتك»): a day and a month are the next time that date comes, today included; the words for a number of days are the
page's own; the salary and «حساب المواطن» on their days, moved off a Friday and a Saturday; what is chosen goes to the settings app by its own checks; nothing is written before the
last row.

    python3 tests/countdown_page_test.py      (CountdownPlan runs on a JVM: needs javac)"""
import re, subprocess, sys, tempfile
import calendar
from datetime import date, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "CountdownPlan.java"), str(ROOT / "tests/CountdownPageRun.java")], check=True)
    out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CountdownPageRun"], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]


def want(today, d, m):
    d = min(d, [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][m - 1])
    for y in range(today.year, today.year + 9):
        try: at = date(y, m, d)
        except ValueError: continue   # 29 February
        if at >= today: return at


bad = []
for t, d, m, at, n in get("next"):
    w = want(date.fromisoformat(t), int(d), int(m))
    if at != w.isoformat() or int(n) != (w - date.fromisoformat(t)).days: bad.append((t, d, m, at, n))
check(f"the next time that day comes, today included, a day past the month's end is its last, 29 February waits for its year ({len(get('next'))} dates)", len(get("next")) == 4 * 372 and not bad, bad[:3])
ways = {int(n): int(w) for n, w in get("way")}
check("how many days, as Arabic says it: today, tomorrow, two, 3 to 10 (103 to 110 too), the rest", [ways[n] for n in (0, 1, 2, 3, 10, 11, 100, 102, 103, 110, 111, 203)] == [0, 1, 2, 3, 3, 4, 4, 4, 3, 3, 4, 3], ways)
check("the date and the name kept now are shown when the page opens; a school break, none, a bad date: none", get("kept") == [["2027-02-09", "رحلتي + a&b"], ["null", ""], ["null", ""], ["null", "x"], ["null", ""], ["null", ""]], get("kept"))



def paid(y, m, dom):   # a second reckoning of the weekend rule
    y, m = y + (m - 1) // 12, (m - 1) % 12 + 1
    at = date(y, m, min(dom, calendar.monthrange(y, m)[1]))
    return at + timedelta(days={4: -1, 5: 1}.get(at.weekday(), 0))


pays, bad, seen = get("pay"), [], set()
for dom, t, was, on, done in pays:
    dom, t, was, on = int(dom), date.fromisoformat(t), date.fromisoformat(was), date.fromisoformat(on)
    all_ = [paid(t.year, t.month + i, dom) for i in range(-3, 4)]
    w = min(x for x in all_ if x >= t)
    b = max(x for x in all_ if x < w)
    seen.add(date(t.year, t.month, min(dom, 28)).weekday())
    if (was, on) != (b, w) or abs(int(done) - 100 * (t - b).days / (w - b).days) > 1 or on.weekday() in (4, 5): bad.append((dom, t, was, on, done))
check(f"the salary's day and the 10th from every day of three years, moved off Friday and Saturday, the line between the one before and the next ({len(pays)} days)", len(pays) == 9 * 1096 and len(seen) == 7 and not bad, bad[:3])
known = {("27", "2026-02-01"): "2026-02-26", ("27", "2026-06-01"): "2026-06-28", ("27", "2026-12-28"): "2027-01-27", ("10", "2026-01-01"): "2026-01-11", ("10", "2026-04-01"): "2026-04-09", ("10", "2026-10-11"): "2026-10-11",
         ("1", "2026-12-28"): "2026-12-31", ("31", "2026-10-31"): "2026-11-01"}
check("days that really came, and the year's end", all(next(p[3] for p in pays if (p[0], p[1]) == k) == v for k, v in known.items()))
check("another day's line is its last 30 days", get("line") == [["0", "100"], ["1", "97"], ["15", "50"], ["30", "0"], ["31", "-1"], ["200", "-1"]], get("line"))
check("what is turned on, read and written back; cd=school from before is the school break", get("more") == [["27", "true", "true", "salary,citizen,school"], ["25", "false", "false", "salary-25"], ["0", "false", "true", "school"], ["0", "false", "true", "school"],
      ["0", "false", "false", "none"], ["0", "true", "false", "citizen"], ["0", "false", "false", "none"]], get("more"))

r = lambda p: p.read_text(encoding="utf-8")
act, cards, prov, recv, phone = r(HOME / "CountdownActivity.java"), r(HOME / "CardsActivity.java"), r(APP / "ConfigProvider.java"), r(APP / "SaverReceiver.java"), r(HOME / "phone/PhoneActions.java")
manifest = r(ROOT / "android/launcher/src/main/AndroidManifest.xml")
check("opened from «بطاقاتك» only", 'android:exported="false"' in manifest[manifest.index('".CountdownActivity"'):][:80] and cards.count("CountdownActivity.class") == 1)
check("OK on the countdown's card opens its page, on any other card it is the choice itself; the page under it stays", "if (COUNTDOWN.equals(c.kind)) ownDate(); else choose(c.kind);" in cards and "FLAG_ACTIVITY_NO_USER_ACTION" in cards)
check("back changes nothing; a card that is there already is not taken out by a new date", "res == RESULT_CANCELED) return;" in cards and "if (there == (res == CountdownActivity.GONE)) choose(COUNTDOWN);" in cards)
check("one write, by the settings app's own checks (a real date, a name of 40 at most, no name without a date), and no other", act.count("LayoutsActivity.write(") == 1 and '"cards_place", "countdown", "cdname", "cdmore"}' in prov
      and '!isDate(cd)' in recv and "cdName.length() > 40" in recv and "cdname" not in phone and "cdmore" not in phone and "(cdMore = CountdownText.more(cdMore)) == null" in recv)
check("a typed name is cleaned as an input's name is; the keyboard's dictionary does not keep it", "InputNames.clean(" in act and "q.field(" in act and "TYPE_TEXT_FLAG_NO_SUGGESTIONS" in r(HOME / "Ask.java") and int(re.search(r"MAX_LEN = (\d+)", r(HOME / "InputNames.java"))[1]) <= 40)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
