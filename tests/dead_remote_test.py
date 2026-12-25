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
clear = setup[setup.index("private void clear()"):setup.index("private TextView hero(String title")]
shown = setup[setup.index("private void show()"):setup.index("private String decide(")]
check("the setup: one button under every page (its foot, outside the words that scroll; every page is made after clear()), a click, so a mouse works", 'under(S.t("ريموتي ما يشتغل"))' in clear and "dead.setOnClickListener(" in clear and "words.addView(foot," in create and "foot.addView(t," in setup
      and shown.index("clear();") < shown.index("buildPlan(r)") and setup.count("foot.removeAllViews()") == 1 and "foot.setVisibility" not in setup)
check("... in the trial it ends the trial, else it opens the page that asks", "if (HomeTrial.LIVE.live()) { HomeTrial.LIVE.no(); return; }" in setup and "SetupGate.guard(this, () -> RescueActivity.open(this), () -> { });" in setup)
check("the settings' row opens it through the setup screen", 'row("ريموتي ما يشتغل", "رجّع شاشة التلفزيون الأصلية"' in saver and 'putExtra("deadRemote", deadRemote)' in saver and setup.count('getBooleanExtra("deadRemote", false)') == 2)
rescue = page[page.index("private void rescue()"):]
check("the page changes nothing before its button is pressed", 'button(S.t("رجّع الشاشة الأصلية"), v -> rescue())' in page and page.count("HomeState.fail") == 1 and "HomeState.failByPerson(" in rescue)
check("... and lives in the rescue's own process, closed to other apps", re.search(r'\.setup\.RescueActivity"\s+android:exported="false"[^>]*android:process=":rescue"', man) is not None)
wait = page[page.index("private void waitAlone()"):page.index("private void rescue()")]
check("R-736: three short starts and nobody presses anything: after thirty seconds the TV's own home opens by itself, and the page says so with the seconds; the first focus is the same as before",
      "ALONE_S = 30, AGAIN_S = 10" in page and "if (aloneAt == 0) return ALONE_S;" in page and "return alone < ALONE_TIMES ? AGAIN_S : 0;" in page and 'S.t("إذا ما ضغطت شيء، تفتح الشاشة الأصلية بعد %s ثانية", n)' in page
      and "handler.postDelayed(tick, 1_000);" in page and "if (left > 0) count(); else openAlone();" in page and "buttons.addView(ours); buttons.addView(back);\n            first = ours;" in page)
some = page[page.index("private void somebody()"):page.index("private int patience()")]
check("R-736: ... any key, touch or mouse move ends the wait, and so does another screen over the page", "somebody();\n        HomeState.startIsFine(this);" in page and "dispatchTouchEvent(MotionEvent e) { somebody();" in page
      and "a != MotionEvent.ACTION_HOVER_ENTER && a != MotionEvent.ACTION_HOVER_EXIT) somebody();" in page and "left = 0;" in some and "handler.removeCallbacks(tick);" in some and "here = true;" in some
      and "front = false; left = 0; handler.removeCallbacks(tick);" in page and "if (front && !here && left == 0 && mine.equals(why)" in wait)
check("R-736: ... for this start only: nothing is switched and no failure is written; the add-on stands aside first; with no home of the TV and no fallback the page stays",
      "Rescue.aside(app); Rescue.openStock(app);" in wait and wait.index("HomeDoor.other(app) != null") < wait.index("left = s;") and "HomeState.fail" not in wait and "SetupRecovery" not in wait and "HOME_WANTED" not in wait)
check("R-736: the page of a home that did not open tries it once more after ten seconds, not again and again", "SystemClock.elapsedRealtime() - againAt > AGAIN_REST_MS) ? AGAIN_S : 0" in page and "} else againAt = SystemClock.elapsedRealtime();" in wait)
hs = read(L / "setup/HomeState.java")
check("R-736: ten minutes of the TV's own home after that say nothing about our home's remote: only a key makes that start a good one, so the next dead start has the page at once",
      "if (starts) HomeState.nobodyCame(app);" in wait and "fine(c, false); } }, Math.max(" in hs and "startIsFine(final Context c) { fine(c, true); }" in hs and "boolean good = key || !alone(app); if (good) " in hs and "okWritten = good ? b : -2;" in hs)
door = read(L / "setup/HomeDoor.java")
check("R-747: ... and ours stays held back for that whole start, not for ten minutes (the add-on's watch brought the dead remote back): the door, the add-on's question, and the home's own memory hears of it",
      "ShortStarts.holds(SystemClock.elapsedRealtime(), alone(c))" in hs and "ShortStarts.holds(SystemClock.elapsedRealtime(), alone)" in door and "l.alone = l.held && HomeState.alone(c);" in door
      and "HomeStateProvider.changed(c);" in hs[hs.index("static void nobodyCame("):][:260] and "ShortStarts.LONG_ENOUGH_MS;" not in door)
nudge = main[main.index("private void updateHomeNudge("):]
check("the home: mouse moves and clicks are seen, a key of any kind ends it", "dispatchGenericMotionEvent(MotionEvent e) { mouseUsed(e);" in main and "dispatchTouchEvent(MotionEvent e) { mouseUsed(e);" in main
      and "if (!remoteKeyed) { remoteKeyed = true;" in main[main.index("public boolean dispatchKeyEvent(KeyEvent e)"):][:900])
check("... only where our home may be the TV's home, and never by itself: the bar asks, its button opens the page", "HomeState.mayTake(app)" in main[main.index("private void mouseUsed("):][:1400]
      and "nudgeIsRemote = remoteAsk && !remoteKeyed;" in nudge and "if (nudgeIsRemote) { SetupGate.guard(this, () -> sa.urtv.home.setup.RescueActivity.open(this), () -> { }); return; }" in main)
check("a phone's keys never reach the trial's page, nor its Home", "implements sa.urtv.home.phone.PrivateScreen" in trial and phone.index('if (a instanceof PrivateScreen) return Result.fail("private_screen")') < phone.index("a.dispatchKeyEvent(")
      and 'if (sa.urtv.home.setup.TrialActivity.live()) return Result.fail("private_screen");' in phone[phone.index('case "home":'):][:200])
sys.exit(1 if failed else 0)
