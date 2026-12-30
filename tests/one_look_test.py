#!/usr/bin/env python3
"""R-1560 to R-1562 (the owner, 29 December 2026: «كنبة» and «tvOS» "set them both as one ... the other changes as customization"): the one look «رَحب».
Nobody's screen changes by itself; the betas' «tvOS» moves once; each choice is one setting shown in two places; the name is one constant with its fatha.
Run: python3 tests/one_look_test.py"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A, H = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: Path(p).read_text(encoding="utf-8")
app, home, prefs = read(A / "OneLook.java"), read(H / "RoomPlan.java"), read(A / "Prefs.java")
main, box, cfg = read(H / "MainActivity.java"), read(H / "RoomBox.java"), read(H / "ConfigSnapshot.java")
st, rooms, hub = read(A / "SettingsActivity.java"), read(A / "ScreenRooms.java"), read(A / "SettingsHub.java")
code = lambda s: re.sub(r"/\*.*?\*/|(?<!:)//[^\n]*", "", s, flags=re.S)
NAME = "ر\u064eحب"

# ---- R-1675, R-1677 (found by reading, 30 December 2026)
check("R-1675: «خلّ بطاقاتي» for this look shows cards that were hidden in it, as one step that can be taken back", "OneLook.KEY.equals(key) && !prefs.homePanels().isEmpty()) prefs.chooseWithCards();" in st
      and prefs.index("String was = lookWhole();") < prefs.index("if (hid) cardsBack();") < prefs.index('putString("lookPrev", was)'))
check("R-1675: with no cards chosen at all neither place says the weather is over the clock", "if (row == 0 && prefs.roomBare()) return" in st and "bare = !cards && !cfg.room().line;" in box and "i == 0 && at == 1 && bare ?" in box)
put = prefs[prefs.index("private void lookPut(String whole) {"):][:1600]
check("R-1675: a look kept by a version that did not know the choices comes back without them", all("OneLook." + k in put for k in ("LINE", "WERE", "CLOCK", "BAR", "ICONS", "GLASS")) and "e.remove(k);" in put)
check("R-1677: the bar is measured on this very screen, whatever was chosen", "if (couch.room.fit()" not in main and "if (Math.abs(w - want) <= dockRow.getChildCount() * 2 && (w > want || want < bar(CouchPlan.WIDTH))) want = w;" in main)

# ---- one name, one set of words
def table(src, name):
    m = re.search(r"static final String\[\](?:\[\])? " + name + r" = (\{.*?\});", src, re.S)
    return re.findall(r'"([^"]*)"', m.group(1))
check("the two apps say the same rows, values, names and lines", all(table(app, t) == table(home, t) != [] for t in ("ROWS", "VALUES", "NAMES", "SAID", "LINES", "WEAK")),
      [t for t in ("ROWS", "VALUES", "NAMES", "SAID", "LINES", "WEAK") if table(app, t) != table(home, t)])
check("...and the same words for a glass nobody chose", all(re.search(k + r' = (S\.n\("[^"]+"\))', app).group(1) == re.search(k + r' = (S\.n\("[^"]+"\))', home).group(1) for k in ("GLASS_OWN", "WITH_CARDS", "GLASS_NONE")))
check("the name is one constant in each app, written with the fatha", f'NAME = S.n("{NAME}")' in app and f'NAME = S.n("{NAME}")' in home)
bare = []
for d in (A, H):
    for f in sorted(d.rglob("*.java")):
        for lit in re.findall(r'"((?:[^"\\\n]|\\.)*)"', code(read(f))):
            if re.search(r"(?<![\u0621-\u064A])رحب(?![\u0621-\u064A])", lit) and f.name != "SettingsHub.java": bare.append((f.name, lit[:60]))
check("nowhere on the screen without it (only the settings' search knows the bare word)", not bare, bare)
en = "\n".join(read(p) for p in sorted((ROOT / "i18n/en").glob("*.tsv")))
check("Rahb in English", f"\n{NAME}\tRahb\n" in "\n" + en and not re.search(r"\n[^\t\n]*" + NAME + r"[^\t\n]*\t(?![^\n]*Rahb)", en), re.findall(r"\n([^\t\n]*" + NAME + r"[^\t\n]*\t(?![^\n]*Rahb)[^\n]*)", en)[:3])

# ---- «tvOS» and «كنبة» are out of what people see
def words(src, start, end): return src[src.index(start):src.index(end, src.index(start))]
seen = words(prefs, "PRESETS = {", "};") + words(prefs, "HOME_LAYOUT_NAMES = {", "};") + words(prefs, "LOOKS = {", "};") + words(prefs, "SETTINGS_STYLE_NAMES = {", "};")
check("the chooser, the layouts and the settings' styles name neither «tvOS» nor «كنبة»", "tvOS" not in seen and "كنبة" not in seen and '{"tvos"' not in seen)
said = []
for d in (A, H):
    for f in sorted(d.rglob("*.java")):
        for lit in re.findall(r'(?:S\.[tn]|row|w)\("((?:[^"\\\n]|\\.)*)"', code(read(f))):
            if "tvOS" in lit or re.search(r"(?<![\u0621-\u064A])كنبة", lit): said.append((f.name, lit[:70]))
check("no sentence, row or help line says them either", not said, said[:6])
check("the search still finds the look by its old name, by the name with no fatha and in Latin letters", all(f'{{"{w}", "أشكال جاهزة"}}' in hub for w in ("رحب", "rahb", "كنبة")))
check("the preset picture of «tvOS» is gone, the look's own is there", not (ROOT / "android/app/src/main/assets/presets/tvos.jpg").exists() and (ROOT / "android/app/src/main/assets/presets/couch.jpg").exists())

# ---- an app and a home of two versions
one = cfg[cfg.index("private static ConfigSnapshot oneLook("):]; one = one[:one.index("\n    }\n")]
check("an older app that still says «tvos»: the home reads the one look with what that one had", all(x in one for x in ("RoomPlan.OLD.equals(c.homeLayout)", "c.homeLayout = RoomPlan.KEY;", "c.cardsPlace = CouchPlan.NONE;", "c.room = RoomPlan.MOVED;")))
moved = dict(re.findall(r'\{"?(\w+)"?, "(\w+)"\}', words(app, "MOVED = {", "};")))
check("...and that is what the app moves its own settings to", moved == {"cardsPlace": "none", "LINE": "on", "CLOCK": "natural", "BAR": "fit"} and 'MOVED = "line=1;clock=natural;bar=fit;"' in home, moved)
prov = read(A / "ConfigProvider.java")
check("an older home does not know the column, which is the last one: it reads the others as before", '"look_id", "room"});' in prov and re.search(r'getColumnIndex\("room"\)|"room"', cfg) is not None)
check("the backup carries the choices", all(k in read(H / "BackupRule.java") for k in ("cardsLine", "cardsWere", "roomClock", "roomBar", "roomIcons", "barGlass")))

# ---- two places, one truth
rec, sh = read(A / "SaverReceiver.java"), read(ROOT / "optimize/saver.sh")
check("the box writes by the settings app's own door, and the settings by the same function", '"room_" +' in box and 'k.startsWith("room_")' in prov and "p.setRoom(r.getKey(), r.getValue());" in rec and "prefs.setRoom(" in st)
check("both are there only while this look is on", 'if (roomy()) row("شكل الشاشة"' in st and '"شكل الشاشة"' in rooms and 'if (host.roomHere()) tile("room", RoomPlan.TITLE' in read(H / "ControlCenter.java"))
check("the command refuses a word it does not know", 'room)     case "${2:-} ${3:-}" in' in sh and "OneLook.may(r.getKey(), r.getValue())" in rec)
if shutil.which("bash"):
    r = subprocess.run(["bash", "optimize/saver.sh", "room", "clock", "round"], cwd=ROOT, capture_output=True, text=True)
    check("saver.sh room clock round: its usage, and nothing is sent", r.returncode == 1 and "usage: optimize/saver.sh room" in r.stdout + r.stderr, r.stdout[-200:] + r.stderr[-200:])
check("a weak TV: no live blur in the box, a plain ground and plain words", "RenderEffect" not in box and "setBlurRadius" not in box and "PLAIN" in box and "RoomPlan.line(" in box)

# ---- on a JVM
if not (shutil.which("javac") and shutil.which("java")):
    print("SKIP the runs: no javac here"); sys.exit(1 if failed else 0)
tmp = Path(tempfile.mkdtemp())


def walks(out, want):
    global failed
    print(out.stdout.rstrip())
    got = [l for l in out.stdout.splitlines() if l.startswith(("PASS ", "FAIL "))]
    failed += sum(l.startswith("FAIL ") for l in got)
    check("every part ran", len(got) == want and out.returncode == 0, (len(got), out.stderr[-900:]))


r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp / "h"), str(ROOT / "tests/i18n_home_stub/S.java"), str(H / "Tr.java"), str(H / "NightPics.java"), str(H / "CouchPlan.java"), str(H / "RoomPlan.java"), str(ROOT / "tests/RoomPlanRun.java")], capture_output=True, text=True)
check("the home's numbers compile alone (no Android in them)", r.returncode == 0, r.stderr[-900:])
if r.returncode == 0:
    walks(subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", str(tmp / "h"), "sa.urtv.home.RoomPlanRun"], capture_output=True, text=True, encoding="utf-8"), 3)

cache = Path(os.environ.get("URTV_CACHE") or os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache") / ("" if os.environ.get("URTV_CACHE") else "urtv")
jars = sorted(cache.glob("android-all-*.jar")) if cache.is_dir() else []
jar = os.environ.get("URTV_ANDROID_JAR") or (str(jars[-1]) if jars else "")
if not (jar and Path(jar).is_file()):
    print("SKIP the settings' own run: no cached android-all jar (run tests/android_compile.sh once online)")
else:
    src = tmp / "src/sa/urtv/screensaver"; src.mkdir(parents=True)
    (src / "BuildConfig.java").write_text('package sa.urtv.screensaver; public class BuildConfig { public static final String VERSION_NAME = "t", MARKETING = "4.4", BRANCH = "x"; public static final int VERSION_CODE = 1; }')
    for f in ("SaverCardsRun.java", "OneLookRun.java"): shutil.copy(ROOT / "tests" / f, src / f)
    (tmp / "src/android/util").mkdir(parents=True)
    (tmp / "src/android/util/Log.java").write_text("package android.util; public final class Log { public static int i(String t, String s) { return 0; } public static int d(String t, String s) { return 0; } public static int e(String t, String s) { return 0; } public static int e(String t, String s, Throwable x) { return 0; } public static int w(String t, String s) { return 0; } public static int w(String t, String s, Throwable x) { return 0; } }")
    sdks = [Path(d) / "platforms/android-34/android.jar" for d in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")) if d]
    sdk = next((str(p) for p in sdks if p.is_file()), jar)
    r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", sdk, "-d", str(tmp / "a"), "-sourcepath", f"{ROOT}/android/app/src/main/java:{tmp}/src", str(src / "OneLookRun.java")], capture_output=True, text=True)
    check("the settings compile", r.returncode == 0, r.stderr[-1200:])
    if r.returncode == 0:
        walks(subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", f"{tmp}/a:{jar}", "sa.urtv.screensaver.OneLookRun", str(tmp / "files")], capture_output=True, text=True, encoding="utf-8"), 3)
shutil.rmtree(tmp, ignore_errors=True)
sys.exit(1 if failed else 0)
