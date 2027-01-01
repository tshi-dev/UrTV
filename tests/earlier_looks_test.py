#!/usr/bin/env python3
"""«شكلك السابق» (the owner, 29 Dec 2026; test44/presets/PLAN.txt): the page of the looks begins with the look of now and the earlier ones, and going back swaps.
The rules on a plain JVM (tests/LookHistoryTest.java), the keeping on Prefs itself (tests/LookKeepRun.java), and how it is wired: one place that keeps, the page, the home's own picture.
Run: python3 tests/earlier_looks_test.py"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def read(p): return p.read_text(encoding="utf-8")


def body(src, head):
    """a method from its head to its closing brace"""
    at = src.index(head)
    return src[at:src.index("\n    }\n", at)]


keep, page, st, prefs, conf, saver = (read(APP / f) for f in ("LookKeep.java", "LooksPage.java", "SettingsActivity.java", "Prefs.java", "ConfigProvider.java", "SaverApp.java"))
snap, glass, main, cfg = (read(HOME / f) for f in ("HomeSnapshot.java", "GlassProvider.java", "MainActivity.java", "ConfigSnapshot.java"))

everywhere = {f.name: read(f) for f in APP.rglob("*.java")}
check("one place keeps the looks: the listener on the settings; nobody else notes one", "LookKeep.start(this)" in saver and [n for n, s in everywhere.items() if "LookKeep.note(" in s] == [] and keep.count("registerOnSharedPreferenceChangeListener") == 1)
stored = {"homeLayout", "homeBg", "homeClock", "appsStyle", "homePanel", "greeting", "pillsHidden", "listenPill", "tasksPill", "searchPill", "appearance", "wallDim", "preset", "presetCombo"}
check("it hears every setting a look is made of", stored <= set(re.findall(r'"(\w+)"', body(keep, "private static Set<String> watch()"))) and "for (String[] m : MORE) s.add(m[0]);" in keep)
run = body(keep, "private static void run(")
check("off the UI thread, and only a moment after the last write", "new Thread(" in run and "pictures(app, p)" in run and "ui.postDelayed(soon, SETTLE)" in keep and "ui.removeCallbacks(soon)" in keep)
never = re.findall(r'"(city\w*|adhan\w*|teams|leagues|dock|pin\w*|parental\w*|account\w*|keyApp\w*|tasks|stocks|lang)"', keep[keep.index("private static final String[][] MORE"):keep.index("// ---------------------------------------------------------------- the list")])
check("never the apps, the city, the adhan, the teams, the accounts or the locks", never == [], never)
check("a sitting is held while the settings are open: opened in onStart, closed in onStop", "LookKeep.opened(this)" in body(st, "protected void onStart()") and "LookKeep.closed(this)" in body(st, "protected void onStop()"))

back = body(st, "private void backLook(")
check("going back is chosen on the same page and leaves by the same way as a ready look: whatever locks the settings (the family's PIN, the children's home) locks both", "this::pickLook, this::backLook" in st and "LookKeep.back(prefs, was," in back and "afterLook(style)" in back
      and [n for n, s in everywhere.items() if "LookKeep.back(" in s] == ["SettingsActivity.java"])
fill = body(page, "private void fill()")
check("the page: now, before, before that, then the ready ones; a place that does not exist is not there", fill.index("شكلك الحين") < fill.index("شكلك السابق") < fill.index("اللي قبله") < fill.index("ready = all.size()") < fill.index("Prefs.PRESETS[i]") and "for (int i = 0; i < was.size(); i++)" in fill)
check("the line under the picture says what OK does for the row in focus", all(w in page for w in ('hint("اضغط اختيار ويرجع مثل ما كان", "وشكلك الحين ينحفظ مكانه")', 'hint("اضغط اختيار ويصير شكل شاشتك", "وترجع لشكلك متى ما بغيت")', 'hint("هذا شكل شاشتك الحين"')))
check("OK on the look of now only closes the page", "if (it.kind == READY) pick.on(it.key); else if (it.kind == WAS) back.on(it.own);" in page)
check("no line and no outline round the focus: one solid block", "setStroke" not in page and "GlassPaint.fill(a, block, 0, 0)" in page)
check("guests never see a picture of the family's own home", "it.own == null || guests ? null : LookKeep.load(a, it.own)" in page and "guests = GuestsMask.on(a)" in page and "if (!guests) new Thread(" in page)
rooms, hub = read(APP / "RoomChoices.java"), read(APP / "SettingsHub.java")
door = rooms[rooms.index('case "home/look":'):rooms.index('case "home/bg":')]
check("R-1922: «شاشتك» has a door to the earlier looks, once there is one, after the ready ones; and the search knows its name",
      door.index("a.pickLook(key)") < door.index('if (!LookKeep.shown(p, System.currentTimeMillis()).isEmpty()) out.add(new Choice("شكلك السابق"') < door.index(".pick(a::looks)")
      and "void looks() { pickPreset(); }" in st and '{"شكلك السابق", "أشكال جاهزة"}' in hub)
load = body(page, "private void pictures(")
check("pictures are read off the UI thread, and a look with none yet shows the ready look's while that has its very cards, never cards the line beside it says are not there (R-1392)", load.index("io.execute") < load.index("LookKeep.load") and 'mine != null ? mine : it.own == null || guests ? read(a, "presets/" + it.key + ".jpg") : standIn(a, it.own)' in load)

at = re.search(r"NO_CARDS_AT = \{(\d+), (\d+)\}", keep)
check("R-1392: a home with no cards is «تلفزيونك»'s own picture with the photo back where its two cards are (72 to 727, 98 to 195), the buttons over them and the clock beside them untouched",
      at and int(at[1]) <= 70 and int(at[1]) + 688 >= 729 and int(at[1]) + 688 < 770 and int(at[2]) > 82 and int(at[2]) + 120 >= 197 and "drawBitmap(piece, LookKeep.NO_CARDS_AT[0], LookKeep.NO_CARDS_AT[1], null)" in page)
check("a picture is under 80 KB, in this app's own folder, and the ones nobody shows go", "MAX = 80 * 1024" in keep and "o.size() <= MAX" in keep and 'new File(c.getFilesDir(), "looks")' in keep and "!want.contains(f.getName()" in keep and "f.delete()" in keep)
check("no new permission and no screenshot: it is the home's own picture, only when it is of that very look", "TvosHub.homePicture(c, 0)" in keep and "!want.contains(id)) return;" in keep and '"look_id", "room"}' in conf and "LookKeep.id(LookKeep.read(p))" in conf)
check("the home says which look its picture is of; a preview, the simple home, the guests' and the night's are nobody's look",
      'new String[] {"stamp", "look_id", "wiped"}' in glass and 'lastCfg == null || cleanShown || guests != null || lookPreview != null ? "" : lastCfg.lookId' in main and "made.lookId = lookId;" in cfg and cfg.count('lookId = "";') == 6)
save = body(snap, "private static boolean save(")
check("...and never the new picture under the old look's name", save.index("of.delete()") < save.index("tmp.renameTo(img)") < save.index("l.write(look"))
check("the wallet deleted: the small pictures of before go too", 'putLong(WIPED, System.currentTimeMillis())' in body(snap, "static void clear(") and "f.lastModified() <= wiped" in keep)
check("another file of settings in place of this one: the list is read again", read(APP / "SettingsCopy.java").count("LookKeep.forget()") == 2)
check("the row of old («رجّع الشكل السابق») still works by its own", "void restorePreviousLook()" in prefs and "p.rememberLook();" in keep)

if not (shutil.which("javac") and shutil.which("java")):
    print("SKIP the rules: no javac")
    sys.exit(1 if failed else 0)
tmp = tempfile.mkdtemp()
c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp + "/r", str(APP / "LookHistory.java"), str(ROOT / "tests/LookHistoryTest.java")], capture_output=True, text=True)
out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp + "/r", "sa.urtv.screensaver.LookHistoryTest"], capture_output=True, text=True, encoding="utf-8").stdout if c.returncode == 0 else ""
print(out.rstrip() or c.stderr[-1500:])
check("every rule ran", out.count("PASS ") >= 25 and "FAIL " not in out, out.count("PASS "))

cache = Path(os.environ.get("URTV_CACHE") or os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache") / ("" if os.environ.get("URTV_CACHE") else "urtv")
jars = sorted(cache.glob("android-all-*.jar")) if cache.is_dir() else []
jar = os.environ.get("URTV_ANDROID_JAR") or (str(jars[-1]) if jars else "")
if not (jar and Path(jar).is_file()):
    print("SKIP the looks on Prefs: no cached android-all jar (run tests/android_compile.sh once online)")
    sys.exit(1 if failed else 0)
src = Path(tmp) / "src/sa/urtv/screensaver"
src.mkdir(parents=True)
(src / "BuildConfig.java").write_text('package sa.urtv.screensaver; public class BuildConfig { public static final String VERSION_NAME = "t", MARKETING = "4.4", BRANCH = "x"; public static final int VERSION_CODE = 1; }')
for f in ("SaverCardsRun.java", "LookKeepRun.java"):
    shutil.copy(ROOT / "tests" / f, src / f)
hsrc = Path(tmp) / "src/sa/urtv/home"   # the home's own backup rule, as tests/looks_keep_test.py builds it
(hsrc / "phone").mkdir(parents=True)
for f in (ROOT / "tests/i18n_home_stub/S.java", HOME / "Tr.java", HOME / "DigitsText.java", HOME / "BackupRule.java", HOME / "KhatmaRule.java", ROOT / "tests/LooksBackupRun.java"):
    shutil.copy(f, hsrc / f.name)
shutil.copy(HOME / "phone/Json.java", hsrc / "phone/Json.java")
STUBS = re.search(r'\(Path\(tmp\) / "src/android/util/Log.java"\).write_text\("(.*?)"\)\n', read(ROOT / "tests/looks_keep_test.py")), re.search(r'\(Path\(tmp\) / "src/android/os/SystemClock.java"\).write_text\("(.*?)"\)\n', read(ROOT / "tests/looks_keep_test.py"))
for name, m in zip(("util/Log.java", "os/SystemClock.java"), STUBS):   # the real ones are native code
    f = Path(tmp) / "src/android" / name
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(m.group(1))
sdks = [Path(d) / "platforms/android-34/android.jar" for d in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")) if d]
sdk = next((str(p) for p in sdks if p.is_file()), jar)
r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", sdk, "-d", tmp + "/out", "-sourcepath", f"{ROOT}/android/app/src/main/java:{tmp}/src", str(src / "LookKeepRun.java")], capture_output=True, text=True)
if r.returncode:
    print("FAIL the looks on Prefs do not compile\n" + r.stderr[-1500:])
    sys.exit(1)
r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", f"{tmp}/out:{jar}", f"-Dassets={ROOT}/android/app/src/main/assets", "sa.urtv.screensaver.LookKeepRun", tmp + "/files"], capture_output=True, text=True, encoding="utf-8")
print(r.stdout.rstrip())
runs = [l for l in r.stdout.splitlines() if l.startswith(("PASS ", "FAIL "))]
check("every walk ran", len(runs) == 11 and r.returncode == 0 and not any(l.startswith("FAIL ") for l in runs), (len(runs), r.stderr[-900:]))
shutil.rmtree(tmp, ignore_errors=True)
sys.exit(1 if failed else 0)
