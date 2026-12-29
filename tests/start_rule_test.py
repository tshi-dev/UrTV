#!/usr/bin/env python3
"""4.4 «يفتح على طول»: what the person chose opens by itself when the TV starts or wakes on our home, after a box any button stops. StartRule runs for real
(tests/StartRuleRun.java), then the home's side of it in the source.
Run: python3 tests/start_rule_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: (ROOT / p).read_text(encoding="utf-8")
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "StartRule.java"), str(ROOT / "tests/StartRuleRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.StartRuleRun"], check=True, capture_output=True).stdout.decode()
    rows = [l.split("\t") for l in out.split("\n") if l]
    for name, res in rows:
        check(name, res == "ok", res)
    want = read("tests/StartRuleRun.java").count('        check("')
    check(f"every check ran ({len(rows)} of {want})", len(rows) == want)
else:
    print("SKIP the rule itself: no javac here")
H = "android/launcher/src/main/java/sa/urtv/home/"
main, app, box, mute = read(H + "MainActivity.java"), read(H + "StartApp.java"), read(H + "StartHome.java"), read(H + "MuteKeep.java")
body = lambda s, name: s.split(name, 1)[1].split("\n    }\n", 1)[0]
check("no Android in the rule", "import android" not in read(H + "StartRule.java"))
check("nothing chosen, nothing done: the start, the sleep and the wake look at the choice first",
      "if (chosen(app) == null) return;" in body(app, "static void started(") and "if (chosen(app) == null) return;" in body(app, "static void off(") and "if (!asleep) return;" in body(app, "static void on("))
check("the sleep and the wake are MuteKeep's (no receiver of its own)", "StartApp.on(app); else StartApp.off(app);" in mute and "StartApp.started(app);" in mute and "registerReceiver" not in app + box)
check("a home brought after the start by ourselves is said first", "StartApp.brought();" in read(H + "BootHome.java").split("ExtrasTrust.call(", 1)[0])
never = body(main, "@Override public boolean never()").split("}", 1)[0]
check("never: the light start, a start that failed, kids mode, guests, the watching time over, a setup, a setup's first question",
      all(w in never for w in ("LightStart.on()", "CrashLoopStore.suspect()", ".kids", "guests != null", "Guests.on(", "WatchTime.over(", "setupRunning()", "startSeen()")), never)
busy = body(main, "@Override public boolean busy()").split("}", 1)[0]
check("it waits for a page over the home, an iftar whose time is there, a question, an arranging, a card, a goal and the home's own first picture",
      all(w in busy for w in ("!appsShown", "page()", "iftar.due()", "!hasWindowFocus()", "edit != null", "appsEdit != null", "snapOverlay != null", "reminder.showing()", "KickoffOverlay.showing()")), busy)
check("R-1590 and for the Eid's takbeer card: one of the two at a time, whichever came first", "takbeer != null && takbeer.up()" in busy
      and "(up || (start == null || !start.box()) && eid.still()" in body(main, "private void showTakbeer("), busy)
check("the prayer is the bar's own rule, from a minute before the adhan to the iqama", "AdhanBarText.text(" in body(read(H + "AdhanBar.java"), "static boolean prayer(") and "false, 1, " in body(read(H + "AdhanBar.java"), "static boolean prayer("))
opens = main.split("private StartHome.Host startHost(", 1)[1].split("\n    }\n", 1)[0].split("public boolean open(", 1)[1].split("@Override", 1)[0]
check("it opens as OK on its box does: the family's lock asks", "guarded(ParentalPolicy.TILE, entry, name, () -> openPackage(entry))" in opens and "openFavouriteInput(in)" in opens and "startActivity" not in box + app, opens)
keys = body(main, "private boolean dispatchKey(KeyEvent e)")
check("any button is the box's, after the adhan's and before every other", keys.index("adhanTakes(e)") < keys.index("start.key(e)") < keys.index("reminder.key(e)") < keys.index("VoiceKeys.is("))
check("so is a click and a touch", main.count("start != null && start.touch(e) ||") == 2)
check("Home with the box up only takes it away", "start.home() && sa.urtv.home.setup.HomeDoor.homePress(intent)) return;" in body(main, "protected void onNewIntent("))
check("a light start makes no box at all", "if (!LightStart.on()) start = new StartHome(" in main)
check("one choice: another one takes its place", body(app, "static void choose(").count("putString(APP, entry)") == 1 and "e.clear()" in body(app, "static void choose("))
check("it is offered on a box of the favourites, never in kids mode nor with guests there", "if (!kids && !games && guests == null && (inDock || pkg.equals(StartApp.chosen(this)))) startChoice(" in main)
check("a source is off only in its device's own word", "stateOf(tim, d.getId()) == TvInputManager.INPUT_STATE_CONNECTED_STANDBY" in body(read(H + "InputLabels.java"), "static boolean asleep(") and "InputLabels.asleep(" in app)
check("what is read is read on a thread", 'new Thread(() -> {\n            final StartApp.Thing got = StartApp.look(app, entry);' in box and "StartApp.look(" not in main)
check("the five seconds are the clock's, not an animation's", "w.gone(SystemClock.elapsedRealtime())" in box and "Animator" not in box)
check("the choice is this TV's alone: no backup carries it", "start_app" not in read(H + "BackupRule.java") + read(H + "Backup.java") + read(H + "SaverSettingsCopy.java"))
saver = "android/app/src/main/java/sa/urtv/screensaver/"
check("the settings say what is chosen and where it cannot work, and turn it off", "إذا بدأ التلفزيون من شاشتنا" in body(read(saver + "SettingsActivity.java"), "private String startAppLabel()") and "ما يفتح شي" in body(read(saver + "SettingsActivity.java"), "private void pickStartApp()"))
check("only our settings may change it", "READ_NOW_PLAYING" in read(H + "tilawah/NowPlayingProvider.java").split('"start_app".equals(method)', 1)[1][:200])
check("the dead remote's way out comes first: after a power cut with no key, and with its line in the bar, nothing opens; and a start that opened something by itself is counted as a good one after ten minutes, also when our process ended",
      "HomeState.cutsLeft(app) > 0" in body(app, "static void started(") and "nudgeIsRemote" in never and "HomeState.CUTS_MS" in body(app, "static void opens(") and "StartApp.opens(a);" in box and '".StartApp$Later"' in read("android/launcher/src/main/AndroidManifest.xml"))
check("the page of what is new waits for it", "!StartRule.waits(StartApp.wake())" in body(main, "private boolean whatsNewCalm("))
check("the PIN page has no box over it", "return PinPrompt.showing();" in opens and "if (host.open(entry, name(entry))) close();" in box)
check("«الألعاب» is a page of ours, no app and no source: it is not offered", "!games && guests == null && (inDock" in main and "row.remove(GamesTile.PKG)" in body(app, "static String[][] choices("))
check("no outline, no line and no clip of the views: the time is the box itself, a lighter ground that grows over all of it from where the words begin", "setStroke" not in box and "ClipToOutline" not in box and "GOLD" not in box and "class Line" not in box
      and box.count("c.drawRoundRect(all, radius, radius, p);") == 2 and "if (Dir.rtl()) c.clipRect(getWidth() - x, 0, getWidth(), getHeight()); else c.clipRect(0, 0, x, getHeight());" in box)
check("the house is asleep: nothing opens by itself", "Asleep.on(MainActivity.this)" in never)
check("R-1312: a prayer that is heard and not shown holds it too", "NowPlaying.unsaid(c)" in body(read(H + "AdhanBar.java"), "static boolean prayer(") and "if (!soundOff(i) || i == PrayerSound.DHUHR && fridayDhuhr()) m &= ~(1 << i);" in read(H + "tilawah/Prefs.java"))
check("R-1313: the chosen one is looked at each second, also while the five seconds run", "(thing == null || now - readAt >= READ)" in box)
check("a TV whose sources throw is asked again, and the home stands", "catch (RuntimeException e) { t.there = StartRule.AWAY; }   // the TV's sources" in app)
check("R-1310: Home with the box up is for the box, also in the first seconds of a start; what we brought ourselves counts once", "StartApp.person(intent, !away, start != null && start.box())" in main and "if (home && ours) broughtAt = -1;" in app)
check("R-1314: the settings show what the home answered", '!entry.equals(now.getString("chosen"))' in body(read(saver + "SettingsActivity.java"), "private void pickStartApp()"))
check("nothing of it in the add-on", "StartApp" not in "".join(p.read_text(encoding="utf-8") for p in (ROOT / "android/extras/src/main").rglob("*.java")))
check("tests/run.sh runs this test", "tests/start_rule_test.py" in read("tests/run.sh"))
sys.exit(1 if failed else 0)
