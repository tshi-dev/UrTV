#!/usr/bin/env python3
"""4.5: one full page at a time over the home. The children's moon, the guests' screen, the iftar's countdown, the school morning and the Eid's greeting each cover it; OverHome says who is seen when more than one
wants it (its order runs here in all its cases, OverHomeRun), and MainActivity.settle is the one place that acts on it: the lower one steps down and comes back, the home rests and is itself
again, the focus is on what is seen. The two that open something by themselves (the end of a khatma, «الضيوف راحوا؟») wait until nothing is over the home (R-822), and Home pressed in another app
only comes back (R-823). The screensaver's own page: tests/iftar_page.test.mjs. Run: python3 tests/over_home_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def code(n): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", (H / n).read_text(encoding="utf-8"), flags=re.S))


def body(s, head):   # a method's text, by its first line
    i = s.find(head)
    if i < 0: return ""
    d = 0
    for k in range(s.index("{", i), len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]
    return ""


main, iftar, eid, school = code("MainActivity.java"), code("IftarHome.java"), code("EidHome.java"), code("SchoolHome.java")

# ---- one place acts on the order
settle, rest, focus = body(main, "private void settle()"), body(main, "private boolean rest(boolean yes)"), body(main, "private void focusTop()")
check("who is seen is asked of OverHome, of the five that are up", "return OverHome.top(watchUp(), guestsUp(), iftarUp(), schoolUp(), eidUp());" in body(main, "private int overHome()"))
check("a lower page steps down for a higher one, and says so nowhere else", "if (iftarUp() && OverHome.comes(top, OverHome.IFTAR)) iftar.hush();" in settle and "if (schoolUp() && OverHome.comes(top, OverHome.SCHOOL)) school.hush();" in settle and "if (eidUp() && OverHome.comes(top, OverHome.EID)) eid.hush();" in settle)
check("the home's rest and its return are in one place", main.count("scroll.setVisibility(") == 2 and rest.count("scroll.setVisibility(") == 2 and rest.count("FOCUS_BLOCK_DESCENDANTS") == 2
      and "homeCard.refresh()" in rest and "refreshSideCards();" in rest and "wireFocus();" in rest)
check("the scroll's own light too", main.count("scroll.setAlpha(") == 1 and "scroll.setAlpha(top == OverHome.IFTAR ? 0f : 1f);" in settle)
for name, call in (("the guests' screen", body(main, "private void guestsFront(boolean up)")), ("the iftar's screen", body(main, "private IftarHome.Host iftarHost(")), ("the Eid's greeting and the school morning", body(main, "private EidHome.Host pageHost(final int page)")),
                   ("the children's moon", body(main, "private void watchLook(boolean back)")), ("the moon's «go on»", body(main, "private void watchOn()"))):
    check(name + " says that it came or went there", "settle();" in call and "scroll." not in call, call[:300])
check("the iftar, the school morning and the greeting come only over what is under them", "OverHome.comes(OverHome.IFTAR, overHome())" in body(main, "private IftarHome.Host iftarHost(") and "OverHome.comes(page, overHome())" in body(main, "private EidHome.Host pageHost(final int page)")
      and "eid = new EidHome(this, pageHost(OverHome.EID));" in main and "school = new SchoolHome(this, pageHost(OverHome.SCHOOL));" in main and main.count("pageHost(OverHome.") == 2)
check("the greeting that waited comes when the last page has gone, not a minute later", "eid.again()" in settle and "screen == null) tick(cfg, at, tz)" in body(eid, "void again()"))
check("the school morning too, before the greeting, and a step down is not «not again today»", 0 < settle.find("school.again()") < settle.find("eid.again()") and "c.setTimeInMillis(System.currentTimeMillis());" in body(school, "void again()") and "tick(cfg, c)" in body(school, "void again()") and "shut" not in body(school, "void hush()") + body(school, "private void down()"))
check("the countdown that stepped down is not closed for the evening, and looks again by itself", "close(false);" in body(iftar, "void hush()") and "postDelayed(look, 1000)" in body(iftar, "void hush()") and "Closed" not in body(iftar, "void hush()"))
check("the focus is on what is seen, and never taken from what stops an adhan or a dua", all(x in focus for x in ("watch.focus()", "guests.focus()", "school.focus()", "eid.focus()")) and "f == adhanBar" in focus and focus.index("adhanBar") < focus.index("watch.focus()"))
keys = body(main, "private boolean dispatchKey(KeyEvent e)")
order = [keys.find(x) for x in ("adhanTakes(e)", "reminder.key(e)", "iftar.key(e)", "watch.key(e, above())", "guests.arrow(e, above())")]
check("the adhan has the keys before any of them, and each reaches its bar with «up»", all(o >= 0 for o in order) and order[0] < order[1] < order[2] and all(p in keys and "above()" in keys[keys.find(p):][:160] for p in ("eid.key(e,", "school.key(e,")) and order[0] < keys.find("school.key(e,") < keys.find("eid.key(e,"), order)
check("the next cold start does not open on a picture of any of them", all(x in body(main, "private boolean snapSettled()") for x in ("eidUp()", "schoolUp()", "iftarUp()", "watchUp()")))
check("the side cards and the bars of the home stay away under all of them", main.count("overHome() != OverHome.HOME") >= 3 and "overHome() != OverHome.HOME" in body(main, "private void refreshSideCards()"))
check("the arranging of the favourites, asked for from the settings, is not under a page", all("homeForEdit();" in body(main, m) for m in ("private void startEdit(String pkg)", "private void startAppsEdit(String pkg)")))

# ---- R-822: what opens by itself
end = body(main, "private void khatmaEnd(ConfigSnapshot cfg)")
wait = end.split("khatmaSaid = true;")[0]
check("R-822: the khatma's end waits for the countdown, the greeting and the children's moon, and comes after them (it is not marked as said)", "!OverHome.quiet(overHome(), false)" in wait and "WatchTime.over(this)" in wait and wait.rstrip().endswith("return;"), wait)
check("the question about the guests stands over their own screen only", "!OverHome.quiet(overHome(), true)" in body(main, "private void askGuestsGone(").split("return;")[0])

# ---- R-823: Home from another app is only the way back
new, stop, back = body(main, "protected void onNewIntent(Intent intent)"), body(main, "protected void onStop()"), body(main, "protected void onResume()")
check("R-823: Home closes the countdown and the greeting only when the home itself was in front", "if (iftar != null && !away) iftar.home();" in new and "if (eidUp() && !away) eid.aside();" in new and "if (schoolUp() && !away) school.aside();" in new and all(new.count(x) == 1 for x in ("iftar.home()", "eid.aside()", "school.aside()")))
check("it was not in front from its stop until it is whole again (Android starts it before it gives it the press)", "away = true;" in stop and back.rstrip("} \n").endswith("away = false;") and main.count("away = false;") == 1 and "away" not in body(main, "protected void onStart()"))

# ---- R-1344: the questions that come by themselves: one at a start
asks = {"EidHome.java": "private void question(final long day)", "SchoolHome.java": "private void question(SchoolRule.Plan p)", "MainActivity.java": "private void askGuestsGone(", "BetaNotes.java": "static void maybeAsk("}
for f, head in asks.items():
    b = body(code(f), head)
    check("R-1344 one question at a start: " + f + " waits for a later visit after another one, and says when it asked", 0 <= b.find("OneAsk.may()") < b.find("OneAsk.asked();") < b.find("new Ask("), b[:300])
games = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/QuizGamesActivity.java").read_text(encoding="utf-8")
check("R-1344 the games page: after the numbers' or the support's question «وش نلعب؟» is not offered as the person comes back from it", games.count("askNow(this)) { opened = false; return; }") == 3)

if not shutil.which("javac"):
    print("SKIP the order itself: no javac here")
elif not (H / "OverHome.java").exists():
    check("the order itself", False, "no OverHome")
else:
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "OverHome.java"), str(ROOT / "tests/OverHomeRun.java")], capture_output=True, text=True)
        check("the order compiles with no Android", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "OverHomeRun"], capture_output=True, text=True)
            print(out.stdout, end="")
            failed += out.returncode != 0
sys.exit(1 if failed else 0)
