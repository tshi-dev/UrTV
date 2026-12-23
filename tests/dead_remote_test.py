#!/usr/bin/env python3
"""R-594 (4.4): a person whose remote does not answer has at most a mouse. «ريموتي ما يشتغل» is on every page of the setup and in the settings, the home offers it in one line when a mouse is
used and no key ever came, and its page asks before it changes anything. A phone's keys never count in the remote's trial. The wiring is read here; the rule runs in tests/HomeNudgeRun.java.
Run: python3 tests/dead_remote_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
L = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}")); failed += not ok
read = lambda p: p.read_text(encoding="utf-8")
setup, trial, page, main = read(L / "setup/SetupActivity.java"), read(L / "setup/TrialActivity.java"), read(L / "setup/RescueActivity.java"), read(L / "MainActivity.java")
phone, saver = read(L / "phone/PhoneActions.java"), read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java")
man = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")

create = setup[setup.index("protected void onCreate(Bundle b)"):setup.index("private void deadRemote()")]
clear = setup[setup.index("private void clear()"):setup.index("private void hero(String title")]
shown = setup[setup.index("private void show()"):setup.index("private String decide(")]
check("the setup: one button under every page (its foot, outside the words that scroll; every page is made after clear()), a click, so a mouse works", 'under(S.t("ريموتي ما يشتغل"))' in clear and "dead.setOnClickListener(" in clear and "words.addView(foot," in create and "foot.addView(t," in setup
      and shown.index("clear();") < shown.index("buildPlan(r)") and setup.count("foot.removeAllViews()") == 1 and "foot.setVisibility" not in setup)
check("... in the trial it ends the trial, else it opens the page that asks", "if (HomeTrial.LIVE.live()) { HomeTrial.LIVE.no(); return; }" in setup and "SetupGate.guard(this, () -> RescueActivity.open(this), () -> { });" in setup)
check("the settings' row opens it through the setup screen", 'row("ريموتي ما يشتغل", "رجّع شاشة التلفزيون الأصلية"' in saver and 'putExtra("deadRemote", deadRemote)' in saver and setup.count('getBooleanExtra("deadRemote", false)') == 2)
rescue = page[page.index("private void rescue()"):]
check("the page changes nothing before its button is pressed", 'button(S.t("رجّع الشاشة الأصلية"), v -> rescue())' in page and page.count("HomeState.fail") == 1 and "HomeState.failByPerson(" in rescue)
check("... and lives in the rescue's own process, closed to other apps", re.search(r'\.setup\.RescueActivity"\s+android:exported="false"[^>]*android:process=":rescue"', man) is not None)
nudge = main[main.index("private void updateHomeNudge("):]
check("the home: mouse moves and clicks are seen, a key of any kind ends it", "dispatchGenericMotionEvent(MotionEvent e) { mouseUsed(e);" in main and "dispatchTouchEvent(MotionEvent e) { mouseUsed(e);" in main
      and "if (!remoteKeyed) { remoteKeyed = true;" in main[main.index("public boolean dispatchKeyEvent(KeyEvent e)"):][:900])
check("... only where our home may be the TV's home, and never by itself: the bar asks, its button opens the page", "HomeState.mayTake(app)" in main[main.index("private void mouseUsed("):][:1400]
      and "nudgeIsRemote = remoteAsk && !remoteKeyed;" in nudge and "if (nudgeIsRemote) { SetupGate.guard(this, () -> sa.urtv.home.setup.RescueActivity.open(this), () -> { }); return; }" in main)
check("a phone's keys never reach the trial's page, nor its Home", "implements sa.urtv.home.phone.PrivateScreen" in trial and phone.index('if (a instanceof PrivateScreen) return Result.fail("private_screen")') < phone.index("a.dispatchKeyEvent(")
      and 'if (sa.urtv.home.setup.TrialActivity.live()) return Result.fail("private_screen");' in phone[phone.index('case "home":'):][:200])
sys.exit(1 if failed else 0)
