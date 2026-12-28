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
clear = setup[setup.index("private void clear()"):setup.index("private void deadButton()")]
shown = setup[setup.index("private void show()"):setup.index("private String decide(")]
mouse = setup[setup.index("private void deadButton()"):][:1500]
check("R-1022: the setup: a dead remote can press nothing, so the button is there only once a mouse moved; then under every page (its foot, outside the words that scroll; every page is made after clear()), a click, so a mouse works",
      "if (mouse) deadButton();" in clear and 'S.t("ريموتي ما يشتغل")' not in clear and 'under(S.t("ريموتي ما يشتغل"))' in mouse and "dead.setOnClickListener(" in mouse
      and "if (mouse || foot == null || !e.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) return;" in mouse and "if (dead == null) deadButton();" in mouse
      and "dispatchGenericMotionEvent(android.view.MotionEvent e) { mouseHere(e);" in mouse and "dispatchTouchEvent(android.view.MotionEvent e) { mouseHere(e);" in mouse
      and "words.addView(foot," in create and "foot.addView(t," in setup and shown.index("clear();") < shown.index("buildPlan(r)") and setup.count("foot.removeAllViews()") == 1 and "foot.setVisibility" not in setup)
check("R-1022: ... the first page says it before anything is changed, and the trial says it with the time that is left, as big as its other words",
      'S.t("بضغطة، ولو ما اشتغل ريموتك ترجع وحدها")' in setup and 'S.t("ريموتك ما يشتغل؟ لا تضغط شي، شاشتك الأصلية ترجع وحدها بعد %s", left)' in trial and 'clock = text("", 17);' in trial)
check("... in the trial it ends the trial, else it opens the page that asks", "if (HomeTrial.LIVE.stage() != HomeTrial.Stage.NONE) { HomeTrial.LIVE.no(); return; }" in setup and "SetupGate.guard(this, () -> RescueActivity.open(this), () -> { });" in setup)
check("the settings' row is named for what it does (R-1022) and opens it through the setup screen", 'row("رجّع شاشة التلفزيون الأصلية", "لو ما ناسبك ريموتك مع تلفزيونك"' in saver and 'putExtra("deadRemote", deadRemote)' in saver and setup.count('getBooleanExtra("deadRemote", false)') == 2)
rescue = page[page.index("private void rescue()"):]
check("the page changes nothing before its button is pressed", 'button(S.t("رجّع الشاشة الأصلية"), v -> rescue())' in page and page.count("HomeState.fail") == 1 and "HomeState.failByPerson(" in rescue)
check("... and lives in the rescue's own process, closed to other apps", re.search(r'\.setup\.RescueActivity"\s+android:exported="false"[^>]*android:process=":rescue"', man) is not None)
wait = page[page.index("private void waitAlone()"):page.index("private void rescue()")]
check("R-736: three short starts and nobody presses anything: after thirty seconds the TV's own home opens by itself, and the page says so with the seconds; the first focus is the same as before",
      "ALONE_S = 30, AGAIN_S = 10" in page and "if (aloneAt == 0) return ALONE_S;" in page and "return alone < ALONE_TIMES ? AGAIN_S : 0;" in page and 'S.t("إذا ما ضغطت شي، تفتح الشاشة الأصلية بعد %s ثانية", n)' in page
      and "handler.postDelayed(tick, 1_000);" in page and "if (left > 0) count(); else openAlone();" in page and "buttons.addView(ours); buttons.addView(back);\n            first = ours;" in page)
some = page[page.index("private void somebody()"):page.index("private int patience()")]
check("R-736: ... any key, touch or mouse move ends the wait, and so does another screen over the page", "somebody();\n        HomeState.startIsFine(this);" in page and "dispatchTouchEvent(MotionEvent e) { somebody();" in page
      and "a != MotionEvent.ACTION_HOVER_ENTER && a != MotionEvent.ACTION_HOVER_EXIT) somebody();" in page and "left = 0;" in some and "handler.removeCallbacks(tick);" in some and "here = true;" in some
      and "front = false; left = 0; handler.removeCallbacks(tick);" in page and "if (front && !here && left == 0 && mine.equals(why)" in wait)
check("R-736: ... for this start only: nothing is switched and no failure is written; the add-on stands aside first; with no home of the TV and no fallback the page stays",
      re.search(r"Rescue\.aside\(app\);\s*Rescue\.openStock\(app\);", wait) and wait.index("none = HomeDoor.other(app) == null;") < wait.index("if (!none || off != null) runOnUiThread(") < wait.index("left = s;") and "HomeState.fail" not in wait and "SetupRecovery" not in wait and "HOME_WANTED" not in wait)
check("R-736: the page of a home that did not open tries it once more after ten seconds, not again and again", "SystemClock.elapsedRealtime() - againAt > AGAIN_REST_MS) ? AGAIN_S : 0" in page and "} else againAt = SystemClock.elapsedRealtime();" in wait)
res, rec, eng, hook = (read(L / f"setup/{n}.java") for n in ("Rescue", "SetupRecovery", "SetupEngine", "SetupHook"))
alone = wait[wait.index("private void openAlone()"):]
check("R-1035: ... where an earlier setup turned the TV's own home off, there is no other to open and nobody comes: it is turned on over our own key first, and only then ours is held back and it is opened; not turned on: again after a while; the page says so, and counts no seconds it cannot keep",
      "final String off = none && AdbKeys.exists(app) ? shut(app) : null;" in wait and "if (shut != null) state.setText(S.t(\"إذا ما ضغطت شي، نشغّل الشاشة الأصلية ونفتحها\"));" in wait and "else state.setText(left <= 2" in wait
      and alone.index("if (off != null && !SetupHook.enableStockHomeStays(app, off)) { runOnUiThread(() -> { if (trying) { trying = false; state.setText(\"\"); } waitAlone(); }); return; }") < alone.index("if (off != null && here) return;") < alone.index("HomeState.nobodyCame(app)") < alone.index("Rescue.openStock(app);") and "HomeDoor.stock(app) != null) return null;" in wait)
stays = eng[eng.index("boolean stockOnHomeStays("):][:420]
check("R-1035: ... and Home stays whose it was: Android 8 and 9 forget the chosen home when a new one appears, and would ask with a chooser no dead remote can answer",
      stays.index("boolean ours = ") < stays.index("StockEnable.run(sh, pkg, known)") < stays.index('if (ours && !resolveHome().startsWith(SELF + "/")) giveUs(seen(pkg));') and "s.engine.stockOnHomeStays(pkg, sa.urtv.home.StockHome.known())" in hook)
check("R-1035: a second press while the give-back works does not begin it again (each beginning ends the one before: pressed every few seconds it never came to its end); one that hangs holds the button for three minutes at most",
      rescue.index("if (works) Rescue.openStock(app);") < rescue.index("else try { Rescue.askMs = off == null ? 0 : ASK_MS; HomeState.failByPerson(app); } finally { Rescue.askMs = 0; }")
      and "synchronized (RescueActivity.class)" in rescue and "finally { if (working == mine) working = null; }" in res and res.index("working = mine;") < res.index('thread("rescue-adb"')
      and "elapsedRealtime() - workingAt < WORKS_MS" in res and "WORKS_MS = 180_000" in res)
check("R-1035: only a person's press may bring the TV's own question about adb, once; the alarms and the TV's start never do, and they open nothing over it", res.count("askMs = 0;") == 1 and "SetupRecovery.attempt(app, ask, " in res
      and "return attempt(c, 0, out);" in rec and "openAny(c, approvalMs, null, out)" in rec and page.count("Rescue.askMs = off") == 1 and "&& !Rescue.working()) Rescue.openStockOnce(app);" in read(L / "setup/SetupRevertReceiver.java"))
check("R-1035: ... the page says what goes on, and when it did not work the way by hand, that ends on this page (a dead remote has no Home key)",
      "ارجع لهذي الصفحة واضغط رجّع الشاشة الأصلية." in rescue and rescue.index("if (Rescue.working()) {") < rescue.index("boolean again = more && off != null;") < rescue.index("if (again) { rescue(); return; }") < rescue.index("ما قدرنا نشغّلها من هنا."))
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
      and "nudgeIsRemote = (remoteAsk || cutWords) && !remoteKeyed;" in nudge and "if (nudgeIsRemote) { SetupGate.guard(this, () -> sa.urtv.home.setup.RescueActivity.open(this), () -> { }); return; }" in main)
cuts, left = main[main.index("private void checkCuts()"):][:1100], hs[hs.index("public static int cutsLeft("):][:800]
check("R-1022: a start after a power cut with no key for twenty seconds: the bar says how the TV's own home comes without one; words only, never the focus, looked up on a thread, gone at the first key",
      "if (remoteKeyed || cutsSeen || cutsAsked) return;" in cuts and "HomeNudgeRule.MOUSE_ONLY_MS" in cuts and "new Thread(" in cuts and "updateHomeNudge(false)" in cuts and "checkCuts();" in main[main.index("protected void onResume()"):][:1800]
      and "boolean cutWords = remoteCuts > 0 && !remoteAsk && !remoteKeyed && !kids && upMs < sa.urtv.home.setup.HomeState.CUTS_MS;" in nudge and "|| cutWords;" in nudge and "notice != null || cutWords ? View.GONE" in nudge and "if (nudgeIsRemote) updateHomeNudge(false);" in main)
check("R-1022: ... only where our home is the TV's home, in its first ten minutes, and not while the page itself is here", "elapsedRealtime() >= CUTS_MS || !mayTake(c) || heldStart(c) || HomeDoor.stock(c) == null) return 0;" in left and "CUTS_MS = ShortStarts.LONG_ENOUGH_MS;" in hs
      and "number(f, ShortStarts.OK_FILE) != now.boot ? now.left() : 0" in left)
check("R-1028: the line goes when the ten minutes are over (the count began again: its number would be wrong), and a home built again looks again",
      "handler.removeCallbacks(cutsOver);" in nudge and "if (cutWords) handler.postDelayed(cutsOver, sa.urtv.home.setup.HomeState.CUTS_MS - upMs + 500);" in nudge
      and "cutsOver = () -> { if (this.nudgeIsRemote && this.resumed && !isDestroyed()) updateHomeNudge(false); };" in main and "private boolean cutsAsked;" in main and "if (nudgeIsRemote) updateHomeNudge(false);" in cuts[:cuts.index("cutsAsked")]
      and "handler.removeCallbacks(cutsOver);" in main[main.index("protected void onDestroy()"):][:400]
      and cuts.index("cutsAsked = false;") < cuts.index("|| !resumed) return;") < cuts.index("cutsSeen = true;"))
check("R-1028: a bar that loses its buttons gives the focus to the first app, before they go",
      0 < nudge.index("if ((noticeFixed && nudgeCard.hasFocus() || (notice != null || cutWords) && nudgeLater.hasFocus()) && !dockCards.isEmpty()) dockCards.get(0).requestFocus();") < nudge.index("nudgeCard.setVisibility(noticeFixed"))
check("a phone's keys never reach the trial's page, nor its Home", "implements sa.urtv.home.phone.PrivateScreen" in trial and phone.index('if (a instanceof PrivateScreen) return Result.fail("private_screen")') < phone.index("a.dispatchKeyEvent(")
      and 'if (sa.urtv.home.setup.TrialActivity.live()) return Result.fail("private_screen");' in phone[phone.index('case "home":'):][:200])
sys.exit(1 if failed else 0)
