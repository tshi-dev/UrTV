#!/usr/bin/env python3
"""4.6 «تنظيف التلفزيون»: clear the temporary files of every app, close the open ones the person picks, turn on again what the setup turned off.
R-1540: nothing is said that was not measured: `pm trim-caches` answers «fine» also when it freed nothing. R-1541: never the home, the keyboard, the remote, the sound or what plays.
R-1542: an app leaves our list only when the TV says it is on. R-1543: an add-on older than the home refuses the new command: said plainly.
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
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java"), str(ROOT / "tests/TvCleanRun.java")], capture_output=True, text=True)
        check("the engine compiles without Android", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.TvCleanRun"], capture_output=True, text=True, encoding="utf-8")
            check("the scenarios end", r.returncode == 0, r.stderr[-600:])
            got = dict(l.split("\t", 1) for l in r.stdout.splitlines() if "\t" in l)
    A, B, C, M = "com.shahid.example", "com.films.example", "com.game.example", "com.music.example"
    want = {
        "both": ("one press: the files and the open apps; an open app without an icon and our own are not touched", f"trimmed=true space=700000 closed=2 end=DONE kills=[{A}, {B}]"),
        "order": ("the space is read first and last, and what plays before anything is closed", "true"),
        "trim_lies": ("R-1540: the TV says «fine» and frees nothing: the space did not change", "trimmed=true space=0 closed=-1 end=DONE"),
        "df_mute": ("the TV does not say its space: no number", "trimmed=true space=? closed=-1 end=DONE"),
        "ps_mute": ("half a list of what is open is no list: nothing is closed, no count", "trimmed=true space=700000 closed=-1 end=DONE kills=[]"),
        "media_mute": ("the TV does not say what plays: nothing is closed", "trimmed=true space=700000 closed=-1 end=DONE kills=[]"),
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
        "cuts": ("the line breaks at each command in turn: what was done is said, no number that was not read", "0-1c 0-1c 1-1c 1-1c 1-1c 1-1c 1-1c 12c 12ds"),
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
      and "if (!c.options.clean) return r;" in read(SETUP / "SetupClean.java") and "c.engine.trust().mayTake()" in read(SETUP / "SetupClean.java") and code(read(SETUP / "SetupClean.java")).count("return r;") == 3 and "FAILED" not in read(SETUP / "SetupClean.java"))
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
    check(f"the guests' table names the page and the button ({t.parent.name})", '{"page:TvCleanActivity", STAYS, "settings"}' in read(t) and '{"pill:clean", HIDDEN' in read(t))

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
