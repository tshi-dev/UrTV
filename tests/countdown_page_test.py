#!/usr/bin/env python3
"""4.4 «العدّ التنازلي» set on the TV (CountdownActivity, from its card in «بطاقاتك»): a day and a month are the next time that date comes, today included; the words for a number of days are the
page's own; the date goes to the settings app by its own checks; nothing is written before the last row.

    python3 tests/countdown_page_test.py      (CountdownPlan runs on a JVM: needs javac)"""
import re, subprocess, sys, tempfile
from datetime import date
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

r = lambda p: p.read_text(encoding="utf-8")
act, cards, prov, recv, phone = r(HOME / "CountdownActivity.java"), r(HOME / "CardsActivity.java"), r(APP / "ConfigProvider.java"), r(APP / "SaverReceiver.java"), r(HOME / "phone/PhoneActions.java")
manifest = r(ROOT / "android/launcher/src/main/AndroidManifest.xml")
check("opened from «بطاقاتك» only", 'android:exported="false"' in manifest[manifest.index('".CountdownActivity"'):][:80] and cards.count("CountdownActivity.class") == 1)
check("OK on the countdown's card opens its page, on any other card it is the choice itself; the page under it stays", "if (COUNTDOWN.equals(c.kind)) ownDate(); else choose(c.kind);" in cards and "FLAG_ACTIVITY_NO_USER_ACTION" in cards)
check("back changes nothing; a card that is there already is not taken out by a new date", "res == RESULT_CANCELED) return;" in cards and "if (there == (res == CountdownActivity.GONE)) choose(COUNTDOWN);" in cards)
check("one write, by the settings app's own checks (a real date, a name of 40 at most, no name without a date), and no other", act.count("LayoutsActivity.write(") == 1 and '"cards_place", "countdown", "cdname"}' in prov
      and '!isDate(cd)' in recv and "cdName.length() > 40" in recv and "cdname" not in phone)
check("a typed name is cleaned as an input's name is; the keyboard's dictionary does not keep it", "InputNames.clean(" in act and "q.field(" in act and "TYPE_TEXT_FLAG_NO_SUGGESTIONS" in r(HOME / "Ask.java") and int(re.search(r"MAX_LEN = (\d+)", r(HOME / "InputNames.java"))[1]) <= 40)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
