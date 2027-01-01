#!/usr/bin/env python3
"""4.6 «تنظيف التلفزيون»: clear the temporary files of every app, close the open ones the person picks, turn on again what the setup turned off.
R-1540: nothing is said that was not measured: `pm trim-caches` answers «fine» also when it freed nothing. R-1541: never the home, the keyboard, the remote, the sound or what plays.
R-1542: an app leaves our list only when the TV says it is on. R-1543: an add-on older than the home refuses the new command: said plainly.
R-1740..R-1748 (a reading of 30 Dec 2026): a question that failed is no answer and nothing is closed; what plays is asked again before each one; once is once, also over a restart;
the code is for one visit; a refused clearing is no clearing; what stayed open is said.
R-1544: off until chosen: the setup's box is empty, the home's button is not there. R-1545: no word of ours promises a faster TV.
The engine runs on a JVM against the setup's fake TV (tests/TvCleanRun.java); the wiring is read from the source.   python3 tests/tv_clean_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SETUP = HOME / "setup"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: p.read_text(encoding="utf-8") if p.exists() else ""
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def body(src, head):
    if head not in src: return ""
    i = src.index(head)
    line = src[i:src.index("\n", i)]
    return line if line.count("{") == line.count("}") and "{" in line else src[i:src.index("\n    }\n", i)]


code = lambda s: re.sub(r"//[^\n]*", "", re.sub(r"/\*.*?\*/", "", s, flags=re.S))
engine, cleaner, page = read(SETUP / "TvClean.java"), read(SETUP / "TvCleaner.java"), read(HOME / "TvCleanActivity.java")
pill, main_, runner, act = read(HOME / "TvCleanPill.java"), read(HOME / "MainActivity.java"), read(SETUP / "SetupRunner.java"), read(SETUP / "SetupActivity.java")

# ---- the engine
if not shutil.which("javac"):
    print("SKIP the engine on a JVM: no javac here")
else:
    got = {}
    with tempfile.TemporaryDirectory() as tmp:
        pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in read(p)] + [HOME / n for n in ("phone/UpdateRules.java", "SuggestedApps.java", "ExtrasWords.java", "RoleBootRule.java", "StockHome.java")]
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java"), str(ROOT / "tests/AdbClientRun.java"), str(ROOT / "tests/SetupRunnerRun.java"), str(ROOT / "tests/CleanOnceRun.java"), str(ROOT / "tests/TvCleanRun.java")], capture_output=True, text=True)
        check("the engine compiles without Android", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.TvCleanRun"], capture_output=True, text=True, encoding="utf-8")
            check("the scenarios end", r.returncode == 0, r.stderr[-600:])
            got = dict(l.split("\t", 1) for l in r.stdout.splitlines() if "\t" in l)
            r = subprocess.run(["java", "-Dassets=" + str(ROOT / "android/launcher/src/main/assets"), "-cp", tmp, "sa.urtv.home.setup.CleanOnceRun"], capture_output=True, text=True, encoding="utf-8")
            check("the setup's one cleaning: the scenarios end", r.returncode == 0, r.stderr[-600:])
            got.update(l.split("\t", 1) for l in r.stdout.splitlines() if "\t" in l)
            r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, "-cp", tmp, str(HOME / "CleanGate.java"), str(ROOT / "tests/TvCleanUseRun.java")], capture_output=True, text=True)
            check("what is in use and the code of a visit are rules without Android", r.returncode == 0, r.stderr[-300:])
            r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.TvCleanUseRun"], capture_output=True, text=True, encoding="utf-8")
            got.update(l.split("\t", 1) for l in r.stdout.splitlines() if "\t" in l)
    A, B, C, M = "com.shahid.example", "com.films.example", "com.game.example", "com.music.example"
    want = {
        "both": ("one press: the files and the open apps; an open app without an icon and our own are not touched", f"trimmed=true space=700000 closed=2 end=DONE kills=[{A}, {B}]"),
        "order": ("the space is read first and last, and what plays before anything is closed", "true"),
        "trim_lies": ("R-1540: the TV says «fine» and frees nothing: the space did not change", "trimmed=true space=0 closed=-1 end=DONE"),
        "df_mute": ("the TV does not say its space: no number", "trimmed=true space=? closed=-1 end=DONE"),
        "ps_mute": ("half a list of what is open is no list: nothing is closed, no count", "trimmed=true space=700000 closed=-1 end=DONE kills=[]"),
        "media_mute": ("the TV does not say what plays: nothing is closed", "trimmed=true space=700000 closed=-1 end=DONE kills=[]"),
        "media_fails": ("R-1740: the question what plays fails and the end marker comes all the same: nothing is closed", "trimmed=false space=? closed=-1 end=DONE kills=[]"),
        "media_cut": ("R-1740: the TV says two players and names one: nothing is closed", "[]"),
        "media_no_state": ("R-1740: a player whose state did not come: nothing is closed", "[]"),
        "media_users": ("R-1740: two users, one player that has not said it plays: a whole answer", f"[{A}, {B}]"),
        "media_global": ("R-1740: the player Android names above the lists counts too", f"[{A}]"),
        "ps_fails": ("R-1740: the question what runs fails: not «nothing is open», but no answer", "trimmed=false space=? closed=-1 end=DONE kills=[]"),
        "starts_playing": ("R-1741: one that begins to play after the first was closed is left, and counted as left", f"trimmed=false space=? closed=1 end=DONE wanted=2 kills=[{A}]"),
        "silent_midway": ("R-1741: the TV does not say any more what plays: the closing ends there", f"trimmed=false space=? closed=1 end=DONE wanted=2 kills=[{A}]"),
        "in_use_unread": ("R-1742: the keyboard, the key services or the homes could not be read: the files are cleared, nothing is closed", "trimmed=true space=700000 closed=-1 end=DONE kills=[]"),
        "use_all": ("R-1742: the keyboards, the services and the homes, by their packages", "[com.board.one, com.keys, com.reader, com.board.two, sa.urtv.home, com.maker.start]"),
        "use_plain": ("R-1742: no accessibility service is an answer", "[com.board.one, sa.urtv.home, com.maker.start]"),
        "use_no_board_set": ("R-1742: no keyboard named, the turned on ones known: those", "[com.board.one, com.board.two, sa.urtv.home, com.maker.start]"),
        "use_board_unread": ("R-1742: neither the keyboard nor the list of them: no answer", "null null"),
        "use_services_unread": ("R-1742: the accessibility list not read: no answer", "null"),
        "use_homes_unread": ("R-1742: the homes not read (this app is one, so none is no answer)", "null null"),
        "once_first": ("R-1743: the setup's box ticked: one cleaning", "trims=1"),
        "once_again": ("R-1743: the power goes in the middle of it: the setup goes on after the start, without a second cleaning", "resumed=true trims=0 ended=true"),
        "once_unwritten": ("R-1743: it cannot be written that the one time is used: no cleaning", "trims=0"),
        "once_unticked": ("… and never without the tick", "trims=0"),
        "ask_cancel": ("R-1750: «إلغاء» on Android's question: the wait ends six seconds after it went, not after a minute", "true falsefalsetrue"),
        "ask_over": ("… and a question that is over ends nothing", "false false"),
        "ask_waits": ("… while it stands there it is waited for", "false"),
        "ask_never_came": ("… one that never came: half a minute, as in the setup", "falsetrue"),
        "ask_twice": ("… and one that came again is waited for again", "false"),
        "never_more": ("R-1754: live TV, the makers' settings, what takes a phone's screen, a VPN and our own player are never closed", "none closed"),
        "never_not_more": ("R-1754: … and the apps for watching and listening still may be", "all may be closed"),
        "gate": ("R-1744: the code opens the page for one visit; one typed for the visit before opens nothing", "falsefalsetrue false truefalse true false"),
        "trim_refused": ("R-1745: the TV refuses to clear the files: not said as done", "trimmed=false space=0 closed=-1 end=DONE"),
        "trim_unsaid": ("R-1745: … nor when it did not say how it went", "trimmed=false space=700000 closed=-1 end=DONE"),
        "comes_back": ("an app Android opens again at once is not counted", f"trimmed=false space=? closed=1 end=DONE kills=[{A}, {B}]"),
        "playing_3": ("R-1541: what plays is left (Android 8 to 12)", f"[{A}, {B}]"), "playing_PLAYING(3)": ("… and as 13 and 14 say it", f"[{A}, {B}]"),
        "playing_6": ("… also while it loads", f"[{A}, {B}]"), "playing_BUFFERING(6)": ("… also while it loads (13, 14)", f"[{A}, {B}]"),
        "stopped": ("a player that stopped is an app like the others", f"[{A}, {B}, {M}]"),
        "open": ("the list to pick from: the open apps with an icon, without the ones the home names", f"[{A}]"),
        "chosen": ("only the picked ones, and never one of the never-list, one without an icon, or words that are no app", f"trimmed=false space=? closed=1 end=DONE kills=[{A}]"),
        "nothing_chosen": ("nothing picked: nothing closed", "trimmed=false space=? closed=0 end=DONE kills=[]"),
        "never": ("R-1541: every name of the never-list is refused, one by one; the ones a person may pick are refused too when nobody picked them", "none closed"),
        "shown": ("R-1547: YouTube and Prime Video stand apart, to be picked; what plays is told apart and not offered; the remote's own part is not there at all", f"open=[{A}, {B}] asked=[com.google.android.youtube.tv, com.amazon.amazonvideo.livingroom] playing=[{M}, com.netflix.ninja]"),
        "kept_unpicked": ("R-1547: the setup, and the home's button until «الكل» was pressed once, never close them", f"[{A}, {B}]"),
        "kept_picked": ("R-1547: the person picked them: YouTube closes, Netflix plays and stays, the remote's part stays", "[com.google.android.youtube.tv]"),
        "kept_in_use": ("one the TV uses now (a keyboard, a key service) stays, picked or not", "[]"),
        "last_kept": ("R-1548: the last picks are kept as names of apps, each once, and nothing else", "[com.netflix.ninja, com.google.android.youtube.tv, com.shahid.example] [][]"),
        "last_now": ("R-1548: what it closes now: only those of them that are open and do not play", "[com.google.android.youtube.tv, com.shahid.example]"),
        "last_closes": ("R-1548: «like last time» closes those and not one more", "trimmed=false space=? closed=2 end=DONE wanted=2 kills=[com.shahid.example, com.google.android.youtube.tv]"),
        "last_none_open": ("R-1548: none of them is open: nothing else is closed instead", "trimmed=false space=? closed=0 end=DONE wanted=0 kills=[] []"),
        "last_never": ("R-1548: a name of the TV's own part in the kept list closes nothing", "wanted=0 kills=[]"),
        "way": ("R-1549: the home's button: the first time what it always did, after «الكل» all, after picks the picks", "FIRST FIRST ALL PICKS"),
        "all": ("R-1681 (the owner's word, 29 Dec 2026): «الكل» closes YouTube and Prime Video too; what plays, the remote's part and what the TV uses stay", f"trimmed=false space=? closed=4 end=DONE wanted=4 kills=[{A}, {B}, com.google.android.youtube.tv, com.amazon.amazonvideo.livingroom]"),
        "all_never": ("R-1681: of the whole never-list «الكل» closes only the apps a person opens, and no part of the TV or app of ours", f"[{A}] trimmed=true kept=true"),
        "kept_list": ("the ones to pick are all of the setup's keep list, which stays as it is", "all on the keep list"),
        "cuts": ("the line breaks at each command in turn: what was done is said, no number that was not read", "0-1c 0-1c 1-1c 1-1c 1-1c 1-1c 1-1c 1-1c 1-1c 12c 12ds"),
        "old_addon": ("R-1543: an older add-on clears the files (it knows that command) and refuses the rest: its own end", "trimmed=true space=700000 closed=-1 end=OLD_ADDON"),
        "extra": ("the extra apps: ours that are off, without the TV's own home and its helper; one a TV update turned on again is counted apart", "off=[com.ads.example, com.stuck.example, com.more.example] back=1"),
        "on": ("one is on again: read back, then it leaves both lists", "[] ledger=[com.stuck.example, com.maker.home, com.tcl.tv.tclhome_passive, com.came.back] applied=[com.more.example]"),
        "on_refused": ("R-1542: the TV refuses: it stays in our list and is said", "[com.stuck.example] ledger=[com.stuck.example, com.maker.home, com.tcl.tv.tclhome_passive, com.came.back]"),
        "on_not_ours": ("not ours, the TV's own home, its helper: not touched", "[] off=truetruetrue"),
        "all_on": ("all of them: the refused one stays, the TV's own home stays with the home's switch", "[com.stuck.example] ledger=[com.stuck.example, com.maker.home, com.tcl.tv.tclhome_passive, com.came.back] applied=[]"),
        "on_cut": ("R-1542: the line breaks before the TV said it is on: it stays in our list", "cut ledger=[com.stuck.example]"),
        "extra_none": ("nothing of ours is off: the TV is not even asked", "[] asked=0"),
        "hurts": ("no command of it uninstalls, force-stops, turns off or clears an app's own data", "none"),
    }
    for k, (name, w) in want.items():
        check(name, got.get(k) == w, got.get(k))
check("R-1541 in the code too: no uninstall, no force-stop, no turning off anywhere in the new files",
      engine and cleaner and page and not re.search(r"uninstall|force-stop|disable|pm clear|pm hide|suspend", code(engine) + code(cleaner) + code(page) + code(pill)))

check("R-1742: what is in use is asked of Android each time, and a failed question is told on", "return TvClean.inUse(board, boards, services, homes);" in cleaner and "if (also == null) return null;" in engine
      and "A11yHeal.services(c)" in cleaner and "return q == null ? null :" in read(HOME / "A11yHeal.java") and "names in use it leaves; null: they could not be read" in runner)
stop = body(page, "@Override protected void onStop()")
check("R-1744: left: the code is asked for again, the list is gone, a keypad left open too; a turn of the screen is no leaving",
      "gate.left();" in stop and "if (list) page(true);" in stop and "isChangingConfigurations() || isFinishing()" in stop and "Parental.SESSION.clear();" in stop and "PinPrompt.dismiss(this);" in body(page, "@Override protected void onPause()"))
check("R-1744: every press that does something asks first, those inside the lists and the question's «رجّعها» too; an answer of the visit before opens nothing",
      "pin(() -> work(go, app -> {" in page and "pin(() -> on(r, Collections.singletonList(p)))" in page and "pin(() -> on(all, which));" in page and "(gate.same(visit) || !coded())) then.run();" in page
      and "gate.opened(visit); if (gate.same(visit)) go.run();" in page and "gate.asks(Parental.state(this).pinSet, Parental.SESSION.has(ParentalPolicy.OWN_SETTINGS))" in page)
check("R-1745: the day of the last cleaning moves only when the TV said it cleared, and a refusal is said", 'if (d.trimmed) prefs(c).edit().putLong("last"' in cleaner and 'if (r.refused) d.sorry = S.t("ما قدرنا نمسح الملفات المؤقتة. جرّب مرة ثانية.");' in cleaner)
words = read(HOME / "TvCleanWords.java")
if shutil.which("javac"):
    m = re.search(r"    static String stayed\(int closed, int wanted\) \{.*?\n    \}\n", words, re.S)
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "Stay.java").write_text("public class Stay { static class S { static String t(String s, Object... a) { return String.format(s, a); } } static String n(int n) { return \"\" + n; }\n" + (m[0] if m else "static String stayed(int a, int b) { return null; }")
            + "public static void main(String[] a) { System.out.print(stayed(4, 4) + \"|\" + stayed(3, 4) + \"|\" + stayed(0, 2) + \"|\" + stayed(1, 6) + \"|\" + stayed(-1, 4) + \"|\" + stayed(0, 0)); } }", encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/Stay.java"], check=True)
        said = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "Stay"], capture_output=True, text=True, encoding="utf-8").stdout
    check("R-1747: how many stayed open is said, for the page, «الكل» and the home's button; nothing when none did or nobody read it", said == "|باقي واحد مفتوح|باقي اثنين مفتوحة|باقي 5 مفتوحة||", said)
check("R-1747: … in the one line all three use", "stayed(d.closed, d.wanted)" in body(words, "static String did(") and "TvCleanWords.did(d)" in page and "TvCleanWords.did(d)" in pill)

# ---- a second reading of 30 Dec 2026
back, resume, reads = body(page, "@Override public void onBackPressed()"), body(page, "@Override protected void onResume()"), body(page, "private void read(final boolean ask")
check("R-1749: Android's question over the page: the page stays, its return starts no other reading, and the press goes on after the yes",
      "if (!TvCleaner.asking()) super.onUserLeaveHint();" in page and "if (!list && !busy) read(false, null);" in resume and "(gate.same(visit) || !coded())" in reads and "return ASKED.on();" in cleaner)
check("R-1750: the page and the home tell of the window's focus, and the wait asks for it", "TvCleaner.focus(has);" in page and "TvCleaner.focus(has);" in main_ and "return ASKED.cancelled(" in cleaner and "ASKED.over();" in cleaner)
check("R-1751: nothing is opened by a page on its way out, and a row that is gone is not written in", reads.count("isDestroyed() || isFinishing()") == 1 and "isDestroyed() || isFinishing()" in body(page, "private void work(") and 'if (at != null) at.say("");' in page)
check("R-1752: Back while something is being closed: the page is there once, no second time over the person's focus; a press then says «لحظات», and what went wrong is said on the other page too",
      "if (!busy) read(false, null);" in back and "said(d); if (list) page(true);" in page and 'if (busy) { toast(S.t("لحظات")); return; }' in body(page, "private void pin(") and "if (!list && !busy && line == (files == null)) page(line);" in reads
      and "if (close == null || close.under.getPaint()" in page)
check("R-1752: each of the two lists needs only its own answer", "off ? seen.off != null : seen.open != null" in page and "again(close, false, this::pick)" in page and "again(extra, true, this::extras)" in page and "again(all, true, this::allBack)" in page)
check("R-1747: files cleared but no app closed, for the TV did not say what plays: said, on the home's button too, and never with the check",
      'if (closes && r.wanted < 0) d.sorry = S.t("ما سكّرنا شي، التلفزيون ما قال لنا وش يشتغل الحين.");' in cleaner and "setImageResource(well ? R.drawable.ic_check" in pill and "d.sorry, null, true, false);" in pill)
check("R-1753: every kept pick is removed from the TV: the button is what it was before the first time", 'if (here.isEmpty()) e.remove("how");' in cleaner)
here = body(main_, "boolean cleanLineHere()")
check("R-1755: the button's line only over the home's first screen: not another screen, the apps below, the guests, the children", all(w in here for w in ("resumed", "hasWindowFocus()", "cleanPillWanted()", "Guests.on(this)", "OverHome.HOME", "getScrollY()"))
      and pill.index("if (!home.cleanLineHere()) return;") < pill.index("home.askPass();") and "if (!has && cleaner != null) cleaner.hide();" in main_ and "if (cleaner != null && y > dp(60)) cleaner.hide();" in main_ and "if (TvCleaner.pill(home)) go();" in pill)
check("the button's row: its line is there before a screen reader is told of it", page.index("pill.under.setText(!TvCleaner.pill(this)") < page.index("pill.say(TvCleaner.pill(this)"))
check("R-1748: apps this TV needs were turned on again here: the home looks anew before it says they are off", "if (left != null) MainActivity.healAgain();" in page and "static void healAgain() { healDue = healChecked = false; }" in main_)

# ---- the paired route
shapes = read(HOME / "PairCommandShapes.java")
check("R-1543: the add-on knows the new commands (the shared list), and an older one that refuses is told apart from a line that broke",
      '"am kill P"' in shapes and "ps -A -o NAME" in shapes and "dumpsys media_session" in shapes
      and 'r != null && "not_allowed".equals(r.getString(ExtrasWords.ERROR)) ? "not_allowed" : "the paired connection failed"' in read(SETUP / "PairRoute.java") and 'S.t("حدّث إضافات تلفزيونك، وجرّب مرة ثانية")' in cleaner)

# ---- off until chosen
check("R-1544: the home's button is not there until the person turns it on, on this page; it is the home's own choice",
      'getBoolean("pill", false)' in body(cleaner, "static boolean pill(") and "TvCleaner.pill(this)" in main_ and "TvCleaner.setPill(" in page)
check("R-1544: the setup's box is empty until the person ticks it, and goes with the run over a restart",
      "private boolean cleanToo;" in act and "SetupRunner.get().alsoClean(cleanToo);" in act and "boolean clean;" in body(runner, "static final class Options {") + runner[runner.index("static final class Options {"):][:1500]
      and '(o.clean ? "\\nclean=1" : "")' in runner and 'o.clean = "1".equals(saved.get("clean"));' in runner)
check("the setup cleans last, only after the remote passed, and a failure there is no failure of the setup",
      'p.add(new Def("after", true, c -> SetupClean.then(c, measureOrGoOn(c, "after"))));' in runner and runner.index('new Def("after"') > runner.index('new Def("extras"')
      and "if (!c.options.clean) return r;" in read(SETUP / "SetupClean.java") and "c.engine.trust().mayTake()" in read(SETUP / "SetupClean.java") and code(read(SETUP / "SetupClean.java")).count("return r;") == 4 and "FAILED" not in read(SETUP / "SetupClean.java"))
check("hidden from children and guests, and in «الوضع البسيط»; the family's code is asked", "guests == null" in body(main_, "private boolean cleanPillWanted(") and "kids" in body(main_, "private boolean cleanPillWanted(") and "!cleanShown" in body(main_, "private boolean cleanPillWanted(")
      and "guarded(ParentalPolicy.OUR_SETTINGS" in main_[main_.index("cleanPill = pill("):][:400] if "cleanPill = pill(" in main_ else False)
check("the first press of the button says what it does and asks, once; the answer «لا» changes nothing", 'getBoolean("asked", false)' in cleaner and "new Ask(" in pill and "TvCleaner.setAsked(" in pill)
check("the page asks for the family's code before it does a thing", "Parental.confirm(" in page and page.count("pin(") >= 5)

# ---- the two never at once, and off the screen's thread
check("one cleaning at a time, and never while the setup runs or the remote is being tried", "compareAndSet(false, true)" in cleaner and "SetupRunner.get().running()" in cleaner and "HomeTrust.State.TRIAL" in cleaner)
check("the page has its state without debugging: the space, our own two apps' files, and the way to the setup's steps",
      'S.t("تصحيح USB مطفي")' in page and "CacheSweep.clear(" in cleaner and '"clear_cache"' in cleaner and "SetupActivity.class" in page)

# ---- the ways in
man, hub = read(ROOT / "android/launcher/src/main/AndroidManifest.xml"), read(APP / "SettingsHub.java")
i = man.find('".TvCleanActivity"')
check("opened only by our own apps: the signature permission", i > 0 and "sa.urtv.home.OPEN_CLEAN" in man[i:man.index("/>", i)])
check("no new permission (28 in beta 3, UPDATE_PACKAGES_WITHOUT_USER_ACTION of R-1550 with them)", man.count("<uses-permission") == 28)
check("a row in the settings, under «التحديثات» beside the temporary files", '{"تنظيف التلفزيون", UPDATE}' in hub and 'openHomePage("TvCleanActivity")' in read(APP / "SettingsActivity.java"))
for t in (HOME / "GuestsRule.java", APP / "GuestsRule.java"):
    check(f"the guests' table names the page and the button ({t.parent.name})", '{"page:TvCleanActivity", HIDDEN, "which apps' in read(t) and '{"pill:clean", HIDDEN' in read(t))

# ---- R-1547: the keep list's apps on the page
pick = body(page, "private void pick(")
keep = [l.split("#")[0].strip() for l in read(ROOT / "optimize/lists/keep.txt").splitlines()]
check("R-1547: the setup's keep list still has them", all(n in keep for n in ("com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom")))
# changed with the owner's word of 29 Dec 2026: «all» left the list and is really all (R-1681), so no row says «only if you pick it»; and the picks of the last time stand ticked
check("R-1681: the list is only for picking: the last picks that are open are ticked, no «all» and no «like last time» in it", "new LinkedHashSet<>(TvCleaner.lastNow(this, seen))" in pick and "r.tick(picked.contains(p));\n" in pick and "closeAll" not in pick and "كلها" not in pick and "آخر مرة" not in pick and "ما نسكّره إلا إذا اخترته" not in page)
two = body(page, "private void choices(")
check("R-1681: the row has two choices at its end; up and down always land on «مخصّص»", 'S.t("مخصّص")' in two and 'S.t("الكل")' in two and "files.setNextFocusDownId(custom.getId());" in page and "extra.setNextFocusUpId(custom.getId());" in page and "close.setFocusable(false);" in two)
check("R-1682: the two choices end the row: an arrow outward from either stays where it is", "side(custom, true);" in page and "side(every, false);" in page and "v.setNextFocusRightId(v.getId());" in body(page, "private static void side(") and "v.setNextFocusLeftId(v.getId());" in body(page, "private static void side("))
check("R-1683: Android's own faint square stays out of every row and choice of the page", page.count("setDefaultFocusHighlightEnabled(false);") == len(re.findall(r"(?<!\.)setFocusable\(true\);", page)) == 2)
check("R-1681: «الكل» closes at once, without the list and without a question, and says it in the row", "TvCleaner.closeAll(app)" in page and "tell(" in body(page, "private void everything(") and "new Ask(" not in body(page, "private void everything(") and "pick(" not in body(page, "private void everything("))
check("R-1681: its line says how many, and that what plays stays", 'S.t("يسكّر %s بضغطة وحدة، واللي يشتغل الحين يبقى.", TvCleanWords.apps(n))' in page and "ونتفلكس ويوتيوب تبقى." not in two + body(page, "private String allLine("))
check("R-1681: the setup does not change: it still asks for the open ones without the keep list's apps", "clean(true, null, c.host.cleanable(), c.host.leaveOpen())" in read(SETUP / "SetupClean.java"))
check("R-1547: what plays is shown as playing and cannot be picked", 'S.t("يشتغل الحين")' in pick and "r.setFocusable(false);" in pick and "l.playing" in cleaner)

# ---- R-1548, R-1549: the last time
check("R-1548: «all» is kept as «all», never as picks; a line that broke keeps nothing", "TvCleaner.closeAll(" in page and "TvCleaner.closePicked(" in pick and 'putString("how", TvCleanLast.ALL).apply()' in cleaner and "d.closed >= 0" in cleaner)
check("R-1548: an app removed since is dropped from the kept picks", "NameNotFoundException" in body(cleaner, "public static List<String> picks("))
check("R-1549: the button does what was done last, and its name says which", "TvCleaner.cleanAsLast(app)" in pill and "TvCleaner.way(this)" in main_ and 'S.t("تنظيف الكل")' in main_ and 'S.t("تنظيف مثل آخر مرة")' in main_)
backup = read(HOME / "Backup.java") + read(HOME / "BackupRule.java")
check("R-1680: the picks stay on this TV: no backup, no move, no report carries them", "tv_clean" not in backup and 'allowBackup="false"' in read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
      and [p.name for d in ("launcher", "app", "extras", "rescue") for p in (ROOT / "android" / d / "src/main/java").rglob("*.java") if '"tv_clean"' in read(p)] == ["TvCleaner.java"] and not re.search(r"Log\.\w+\([^\n]*(picks|chosen)", cleaner + page + pill))

# ---- R-1545: no promise of speed
speed = re.compile(r"أسرع|تسريع|سرّع|نسرّع|يسرّع|تسرع|faster|speed up|speeds up|speeding", re.I)
ours = {p.name: read(p) for p in list(SETUP.glob("*.java")) + [HOME / "TvCleanActivity.java", HOME / "TvCleanPill.java"]}
bad = [f"{n}: {s}" for n, t in ours.items() for s in re.findall(r'"((?:[^"\\]|\\.)*)"', code(t)) if speed.search(s)]
check("R-1545: neither the setup nor the page promises a faster TV: they say what was done", not bad, bad)
tsv = [l for f in ("setup.tsv", "home.tsv") for l in read(ROOT / "i18n/en" / f).splitlines() if "\t" in l]
bad = [l for l in tsv if re.search(r"تلفزيون|TV", l) and re.search(r"\bfaster\b|\bspeed(s|ing)? up\b|أسرع|نسرّع|تسريع", l)]
check("… nor in English", not bad, bad)

# ---- R-1546: the letters whole, the picked box seen
check("R-1546: every line without the font's own room has room of its own above and below: the dots of a last ya and the tail of a ha are never cut",
      "t.setPadding(0, px(LETTERS), 0, px(LETTERS))" in page and "t.setPadding(0, px(LETTERS), 0, px(LETTERS))" in pill and page.count("t.setPadding(0, px(LETTERS)") == page.count("setIncludeFontPadding(false)") == 2 and "px(6 - 2 * LETTERS)" in page and "px(8 - 2 * LETTERS)" in pill)
check("R-1546: the title is as wide as its own words, not as the line under it", "head.addView(t, new LinearLayout.LayoutParams(-2, -2));" in page)
check("R-1546: the line of the home is never narrower than the row under it", "left = Math.min(left, at[0]); right = Math.max(right, at[0] + tray.getWidth());" in body(main_, "android.graphics.RectF cardsPlace("))
check("R-1546: one card alone is covered whole by the line", "line.union(r);" in body(main_, "android.graphics.RectF cardsPlace("))
check("R-1546: a picked box on the white row under the focus is dark with a white check", "ticked ? (has ? look.onFocus : look.accent)" in page and "box.setColorFilter(GlassStyle.contrast(0xFFFFFFFF, full)" in page)

print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
