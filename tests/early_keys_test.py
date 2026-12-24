#!/usr/bin/env python3
"""R-769 (the TV test of build 739, twice of twice): our home ended, 1.2 s later three times left: the matches button at the top had the focus, not the apps.
Until the favourites come, only the buttons at the top can take the focus, Android gives it to one of them, and a key pressed then counted as «the person
has moved»: their place, that button, was put back when the apps came. Now the arrows and OK wait (EarlyKeys, run on a plain JVM), the first favourite
has the focus as it comes, and left and right walk the row from it. The same in the three looks: nothing here asks which one it is.

    python3 tests/early_keys_test.py
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
def body(head):
    i = main.find(head)
    return "" if i < 0 else main[i:main.index("\n    }\n", i)]

show, key, go, disp = body("    private void showApps(List<App> all, String[] wanted, int gen) {"), body("    private boolean earlyKey(KeyEvent e) {"), body("    private void earlyGo() {"), body("    private boolean dispatchKey(KeyEvent e) {")
reset = "if (cardByPkg.isEmpty() && !walkedEarly) keyedSinceHome = false;"
check("a key pressed before any app was on the home chose no place: showApps forgets it before it asks for the place to keep, so the first favourite takes the focus",
      reset in show and show.index(reset) < show.index("FocusKeep.keep(keyedSinceHome") < show.index("cardByPkg.clear();"))
check("…only then: with an app on the home (the row or the grid) the person's place is kept as before", show.count("keyedSinceHome = ") == 1)
check("the first favourite is where Android itself looks for a first focus, before the row is said to be there",
      "dockCards.get(0).setFocusedByDefault(true);" in show and show.index("setFocusedByDefault(true)") < show.index("appsShown = true;"))
check("the keys wait only while no app has come, not on the bar while it has the focus, not when the apps' list failed",
      "!appsShown && listFails == 0 && !nudgeCard.hasFocus() && !nudgeLater.hasFocus();" in key)
check("a key that did go through before the apps came (it took too long, the list failed, the bar had the focus) chose a place, and it is kept once",
      "if (!appsShown && e.getAction() == KeyEvent.ACTION_DOWN && EarlyKeys.walks(e.getKeyCode())) walkedEarly = true;" in key and show.index(reset) < show.index("walkedEarly = false;") < show.index("FocusKeep.keep("))
early = "if (earlyKey(e)) return true;"
check("they are asked before anything that acts on a key, after the adhan, a reminder and a card in the hand",
      early in disp and disp.index("if (adhanTakes(e)) return true;") < disp.index("reminder.key(e)") < disp.index("cardKey(e)") < disp.index(early) < disp.index("VoiceKeys.is("))
check("a key that waits draws nothing: the watch for a frozen screen is not for it", "handler.removeCallbacks(frozenCheck);" in key)
check("the steps are walked once the row is laid out, from the app that has the focus, never while the apps are arranged",
      "handler.post(() -> earlyGo());" in show and show.index("dockCards.get(0).requestFocus();") < show.index("earlyGo()")
      and "edit != null || appsEdit != null || !dockRow.hasFocus()) return;" in go and "moveFocusSideways(s > 0);" in go)
check("Home, and leaving the home, forget what waited", all("early.steps();" in body(h) for h in ("    protected void onNewIntent(Intent intent) {", "    protected void onPause() {")))

if not shutil.which("javac"):
    print("SKIP the JVM part: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "EarlyKeys.java"), str(ROOT / "tests/EarlyKeysRun.java")], capture_output=True, text=True)
    check("EarlyKeys compiles on a plain JVM", r.returncode == 0, r.stderr[-500:])
    if r.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.EarlyKeysRun"], capture_output=True, text=True)
        print(r.stdout, end="")
        failed += r.returncode != 0 or r.stdout.count("PASS ") != 12
sys.exit(1 if failed else 0)
