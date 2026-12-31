#!/usr/bin/env python3
"""4.3: «خلّ تلفزيونك يفتح على UrTV»: while the home app is not the TV's Home (a Downloader install that was only opened), one card at the top opens «إعداد تلفزيوني»;
«لاحقاً» hides it for 7 days, then 30, then for good; never once we are the Home or in kids mode. The rules (HomeNudgeRule) run in Java; the wiring is pinned.

    python3 tests/home_nudge_test.py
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


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "HomeNudgeRule.java"), str(ROOT / "tests/HomeNudgeRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.HomeNudgeRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every rule ran", "ALL PASS" in out, out[-200:])
if shutil.which("javac") and shutil.which("java"):   # R-978: the strip between the open row and the weather
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "NudgeFit.java"), str(ROOT / "tests/NudgeFitRun.java")], capture_output=True, text=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.NudgeFitRun"], capture_output=True, text=True).stdout if r.returncode == 0 else ""
        for line in out.splitlines():
            if line.startswith(("PASS ", "FAIL ")):
                print(line)
                failed += line.startswith("FAIL ")
        check("R-978: every case of the strip's room ran", "ALL PASS" in out, r.stderr + out[-200:])
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
tsv = (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8")
HS = Path(__file__).resolve().parents[1] / "android/launcher/src/main/java/sa/urtv/home"
_host, _hook, _state, _main = ((HS / f).read_text(encoding="utf-8") for f in ("setup/SetupHost.java", "setup/SetupHook.java", "setup/HomeState.java", "MainActivity.java"))
check("R-1018: whoever went through the setup, its undo or the way back to the TV's own home has answered: the bar does not ask again",
      "HomeState.answered(app);" in _host.split("public void finished() {")[1][:80] and "HomeState.answered(c);" in _hook.split("public static void stockTaken(Context c) {")[1][:80]
      and 'getSharedPreferences("home_nudge", Context.MODE_PRIVATE).edit().putInt("home_offer", 99)' in _state and 'NUDGE_PREFS = "home_nudge"' in _main
      and "REFUSED = 99;" in (HS / "HomeNudgeRule.java").read_text(encoding="utf-8"))
check("R-1018: it never takes the place of a notice already on the screen, nor the focus of someone who is moving",
      "&& !whatsNewOnScreen && noticeOnScreen == null &&" in _main.split("private boolean homeAsk(")[1][:300] and "homeDue = true; updateHomeNudge(!keyedSinceHome);" in _main)
check("4.4: the bar is built and asked from onResume; it asks once whether the TV should open on UrTV (R-1018: most TVs come from 4.3.8), after what is wrong and the city, and switches nothing by itself; «لاحقاً» still snoozes what it shows",
      "buildHomeNudge(root);" in main and "updateHomeNudge(!kept);" in main and "final boolean kept = last != null;" in main and "HomeNudgeRule.show(isDefaultHome()" not in main and "this::checkHomeOffer" in main
      and "boolean askHome = homeAsk(show, kids, quiet);" in main and main.index("|| askCity || askDoctor;") < main.index("boolean askHome = homeAsk(") < main.index("boolean askWhatsNew = whatsNewAsk(")
      and "if (nudgeIsHome) { homeDue = homeOnScreen = false; homeOffered(true); updateHomeNudge(false); return; }" in main
      and "clockReads.execute(() -> {" in main.split("private void checkHomeOffer()", 1)[1][:300]
      and 't.state == HomeTrust.State.NONE && !"1".equals(t.get("wait"))' in (HOME / "setup/HomeState.java").read_text(encoding="utf-8")
      and "sa.urtv.home.setup.SetupActivity.class" in main.split("private void buildHomeNudge", 1)[1][:2700] and "HomeNudgeRule.laterUntil(System.currentTimeMillis(), presses)" in main)
check("its words are in the English table, and the bar is ONE short line in the top-centre slot (it never covers a card: the first version was a two-line card with a button under it)",
      all(w in tsv for w in ("خلّ تلفزيونك يفتح على UrTV\t", "لاحقاً\t")) and "lp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(30), 0, 0));" in main.split("private void buildHomeNudge", 1)[1][:6000]
      and "nudgeCard.setSingleLine(true);" in main and "nudge.setOrientation(LinearLayout.HORIZONTAL);" in main and "dp(48)" not in main.split("private void buildHomeNudge", 1)[1][:2000])
wire = main.split("private void wireNudge()", 1)[1].split("private void updateHomeNudge", 1)[0]
check("reachable with the remote (hotfix 4.3): UP from every top-row button reaches the bar while it shows (the buttons' own UP was themselves), DOWN goes back, the two buttons are side by side in the screen's direction (RTL and LTR)",
      "for (View p : pills) p.setNextFocusUpId(on ? nudgeCard.getId() : p.getId());" in wire and "nudgeCard.setNextFocusDownId(pill0);" in wire and "nudgeLater.setNextFocusDownId(pill0);" in wire
      and "boolean rtl = Dir.rtl();" in wire and "nudgeCard.setNextFocusRightId(rtl ? nudgeCard.getId() : nudgeLater.getId());" in wire and "nudgeLater.setNextFocusLeftId(rtl ? nudgeLater.getId() : nudgeCard.getId());" in wire
      and main.count("wireNudge();") >= 3 and main.index("wireNudge();   // the bar above the top row") < main.index("int topId = card == null"))
check("it takes the focus the first time it shows, after the home has laid out (posted), once per run; OK opens «إعداد تلفزيوني», «لاحقاً» and Back on the bar snooze it",
      "nudge.post(() -> { if (nudge.getVisibility() == View.VISIBLE && !nudgeFocused) { nudgeFocused = true; nudgeCard.requestFocus(); } });" in main and "nudgeLater.setOnClickListener(v -> snoozeNudge());" in main
      and "if (nudge != null && nudge.getVisibility() == View.VISIBLE && (nudgeCard.hasFocus() || nudgeLater.hasFocus())) { snoozeNudge(); return; }" in main
      and 'putInt(k + "later_count", presses + 1)' in main)
# the bar is new in 4.3 (4.2 had none): in 4.3 the top-row buttons' UP was themselves and nothing wired the bar; its one focus request came before the home's own
check("a debug shot starts it without a setup (DebugNudgeShot, declared in the debug manifest only)",
      (ROOT / "android/launcher/src/debug/java/sa/urtv/home/DebugNudgeShot.java").is_file() and "DebugNudgeShot" in (ROOT / "android/launcher/src/debug/AndroidManifest.xml").read_text(encoding="utf-8")
      and "DebugNudgeShot" not in (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8"))
saver = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java").read_text(encoding="utf-8")
check("settings: one row (4.5), «إعداد تلفزيوني», opens the launcher's setup, says «خلّ UrTV هي الشاشة الرئيسية» when we are not the Home and «✓ UrTV هو الشاشة الرئيسية» when we are; the manifest lets the app see the Home resolver",
      'row("إعداد تلفزيوني", isHome ? "✓ UrTV هو الشاشة الرئيسية، ' in saver and ' : "خلّ UrTV هي الشاشة الرئيسية، ' in saver and 'row("خلّ UrTV' not in saver and '"sa.urtv.home.setup.SetupActivity"' in saver and "openSetup(\"إعداد تلفزيوني\");" in saver
      and "android.intent.category.HOME" in (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8"))
# ---- 4.3.1 the city question: the same bar, one at a time
tail = main.split("private void updateHomeNudge", 1)[1].split("\n    }\n", 1)[0]   # the whole method
cc = (HOME / "ControlCenter.java").read_text(encoding="utf-8")
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "HomeNudgeRule.java"), str(HOME / "CityAskRule.java"), str(HOME / "VersionMismatchRule.java"), str(ROOT / "tests/CityAskRun.java")], capture_output=True, text=True)
        check("CityAskRule compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.CityAskRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every city rule ran", "ALL PASS" in out, out[-200:])
check("the question is the nudge's bar: due only while no city was chosen (the screensaver's city_chosen), never together with the nudge (the city first), its own snooze count, OK opens the chooser",
      "CityAskRule.show(isInstalled(SAVER_PKG), cityChosenNow, java.util.TimeZone.getDefault().getID(), kids" in tail and "boolean show = askStock || askUpdate || askExtras || askOverlay || askResume || askCity || askDoctor;" in tail
      and "nudgeIsCity = askCity;" in tail and 'String k = nudgeIsCity ? "city_" : nudgeIsExtras ? "extras_" : "";' in main and "if (nudgeIsCity) { openCity(); return; }" in main
      and "cfg.cityChosen != cityChosenNow" in main)
check("the home asks the screensaver (city_chosen column; an older one says nothing = chosen, nobody is asked), and its words are in the English table",
      '"city_chosen"' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/ConfigProvider.java").read_text(encoding="utf-8") and "boolean cityChosen = true;" in (HOME / "ConfigSnapshot.java").read_text(encoding="utf-8")
      and all(w in tsv for w in ("اختر مدينتك للطقس والصلاة\t", "اختر المدينة\t", "للطقس والصلاة\t")))
check("the screensaver app opens the chooser on the extra (onCreate and onNewIntent), on the one city row (4.4 beta 4: «اللغة والموقع», whose button shows the current city)",
      'getBooleanExtra("pickCity", false)' in saver and "onNewIntent" in saver and "pickCity();" in saver.split("onNewIntent", 1)[1][:300]
      and (SAVER_HUB := (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsHub.java").read_text(encoding="utf-8")).split("CATEGORIES = {", 1)[1].count("{LANG, \"اللغة والموقع\"") == 1 and '{"المدينة", LANG}' in SAVER_HUB
      and 'case SettingsHub.LANG: return langLabel() + "، " + Words.city(prefs.city());' in saver)
L_ = lambda p: (ROOT / "android/launcher/src/main/java/sa/urtv/home" / p).read_text(encoding="utf-8")
A_ = lambda p: (ROOT / "android/app/src/main/java/sa/urtv/screensaver" / p).read_text(encoding="utf-8")
# R-969: what the pictures of the fake TVs showed (round 34)
check("R-969: the strip goes with the top row before each picture, and is away while the person is down in the rows (it lay over the apps' cards)",
      "nudge.getViewTreeObserver().addOnPreDrawListener(() -> { nudgeFollows(); return true; });" in main and "nudgeAway(y); });" in main
      and "private boolean nudgeBelow(int y) { return couch == null && y > dp(60); }" in main and "!show ? View.GONE : nudgeBelow(" in main
      and "wireNudge();" in main.split("private void nudgeAway(int y)", 1)[1][:500])
check("R-971: back on the screen the strip is placed again (its numbers forgotten), whatever moved while it was away",
      "java.util.Arrays.fill(nudgeBeside, -1);" in main.split("private void nudgeAway(int y)", 1)[1][:600])
side = main.split("private boolean moveFocusSideways(", 1)[1].split("/** 16:9 container. */", 1)[0]
check("R-1364: ◀ ▶ go on from the notice strip to the row of buttons and back, past the words and a card that is not there; ▲ on the strip goes to the buttons too",
      "if ((row == pillRow || row == nudge) && couch == null) {" in side and "overTheEnd(row == nudge, right)" in side and "NudgeFit.toward(fromStrip, barLeft, right)" in side and "NudgeFit.door(x, can, right)" in side
      and "nudgeCard.setNextFocusUpId(first == nudgeCard ? nudgeCard.getId() : pill0);" in main and "nudgeLater.setNextFocusUpId(first == nudgeCard ? nudgeLater.getId() : pill0);" in main)
check("R-1366: «the TV did not start the add-on» is asked of a second look, from a new answer, and looked at again while it stands; nothing runs behind another app",
      "HomeNudgeRule.stuckSays(stuckSince, fresh || nudgeIsExtras, upMs)" in main and "HomeNudgeRule.stuckLookIn(stuckSince, fresh, says, wanted, upMs)" in main and "boolean askExtras = stuckStill(kids, extrasWanted, upMs) && extrasWanted;" in main and "Extras.ask(() -> { if (this.resumed" in main
      and "handler.removeCallbacks(stuckLook);" in main.split("protected void onPause()", 1)[1][:3000])
clear = main.split("private void keepNudgeClear()", 1)[1].split("\n    }\n", 1)[0]
check("R-978: the strip takes the way that fits between the open row and the greeting, the weather or «tvOS»'s temperature, and is never pushed back over the buttons; the same words keep the way they took",
      "NudgeFit.pick(nudgeFit, NudgeFit.room(bar, words, screenW" in clear and "new View[] {tv.pill} : new View[] {weatherLine, (View) greeting.getParent()}" in clear and "if (!of.equals(nudgeFitOf)) { nudgeFitOf = of; nudgeFit = NudgeFit.WHOLE; }" in clear
      and "} else if (words != null) {" in clear and "nudgeFit == NudgeFit.UNDER" in clear)
check("R-969: its colours are the home's of now each time it shows (it stayed dark on a home that had turned light)", "        else if (show) {   // each time" in main and "couchLeft" not in main)
check("R-969: the microphone stands beside its word: the button is as wide as the two", "new LinearLayout.LayoutParams(-2, dp(40));" in L_("TasksActivity.java") and "t.setPaddingRelative(dp(22), 0, dp(26), 0);" in L_("TasksActivity.java"))
paints = [L_("GlassPaint.java"), A_("GlassPaint.java")]
check("R-969: the typing line has the focus ink in every text field of ours (Android's own is teal)",
      all("if (card instanceof android.widget.EditText) cursor((android.widget.EditText) card, l);" in p and "in.setTextCursorDrawable(bar);" in p for p in paints) and "GlassPaint.cursor(search, look);" in L_("AllAppsActivity.java"))
check("R-969: «جاري التحديث…» of the screensaver app has our photo behind it; its second line begins with a capital in English",
      'page.setBackground(PhotoGround.dusk(this, "cover", null));' in A_("UpdateCover.java") and "Character.toUpperCase(then.charAt(0))" in A_("UpdateCover.java"))
check("R-969: the volume's bar stands after the bracket; a box's words keep clear of the scroll bar; a phone's message keeps clear of the strip",
      'MainActivity.percent(all)) + "  " + LevelBar.mark(all)' in L_("tilawah/AdhanVolumeActivity.java") and "content.setPaddingRelative(0, 0, dp(d, 14), 0);" in L_("Box.java") and "lp.topMargin = dp(84);" in L_("MessageActivity.java"))
import re as _re
uk = [f.name + ": " + l.split("\t", 1)[1][:60] for f in (ROOT / "i18n/en").glob("*.tsv") for l in f.read_text(encoding="utf-8").split("\n") if "\t" in l and _re.search(r"colour|favourite|\bcentre|\bgrey|licence|cancelled|customis|organis", l.split("\t", 1)[1], _re.I)]
check("R-969: one spelling in the English words (American)", not uk, uk[:5])
straight = [f.name + ": " + l.split("\t", 1)[1][:60] for f in (ROOT / "i18n/en").glob("*.tsv") for l in f.read_text(encoding="utf-8").split("\n") if "\t" in l and not l.startswith("#") and _re.search(r"[A-Za-z0-9]'[A-Za-z]|s' [a-z]", l.split("\t", 1)[1])]
check("R-969: one apostrophe in the English words (’)", not straight, straight[:5])
sys.exit(1 if failed else 0)
