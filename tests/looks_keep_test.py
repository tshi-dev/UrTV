#!/usr/bin/env python3
"""R-1083 to R-1085, R-1115 to R-1117 (the owner, 26 Dec 2026: «bring all my stuff»): a ready look changes the drawing, the person's things stay. The seven looks and
the four mixes, each after each, on a TV of 4.3.8 (tests/looks_438_tv.tsv, written by 4.3.8's own code) and on a TV of 4.4 with every row chosen
(tests/LooksKeepRun.java, on Prefs itself); and the home's app keeps nothing of the person's by the look.
Run: python3 tests/looks_keep_test.py"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


# the apps row, the names and pictures of the apps, the hidden apps, the games' tile, the wallet, the inputs' names, the control centre's order: written and read with no word of the look
KEEPERS = ("Dock.java", "GamesTile.java", "Holdings.java", "ControlShape.java", "FavEdit.java", "AppsEdit.java", "InputFav.java", "AppNames.java", "IconStore.java", "AppArt.java")
says = {f: re.findall(r'homeLayout|home_layout|"couch"|"tvos"|"football"', (HOME / f).read_text(encoding="utf-8")) for f in KEEPERS}
check("the home's own stores (the apps row, the hidden apps, the games' tile, the wallet, the control centre) do not know the look", not any(says.values()), {k: v for k, v in says.items() if v})
main, dock = ((HOME / f).read_text(encoding="utf-8") for f in ("MainActivity.java", "Dock.java"))
check("R-1085: «tvOS» fills the row up to its six tiles only while the person has saved no row: never an app they did not pick, which the next edit would have kept",
      "tv != null && !Dock.chosen(this) ? TvosPlan.tiles() : GamesTile.floor(" in main and 'static boolean chosen(Context c) { return prefs(c).contains("dock"); }' in dock
      and not re.search(r'putString\("dock"', main))

of = main[main.index("private App appOf("):main.index("private App monogramApp(")]
check("R-1086, R-1087: an app's own name and picture are taken before anything asks what the look or the row's kind is", 0 < of.index("AppNames.label(this, ri, given)") < of.index("if (ownArt(a)) return a;")
      and "appsLook" not in of[:of.index("if (ownArt(a)) return a;")])

cache = Path(os.environ.get("URTV_CACHE") or os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache") / ("" if os.environ.get("URTV_CACHE") else "urtv")
jars = sorted(cache.glob("android-all-*.jar")) if cache.is_dir() else []
jar = os.environ.get("URTV_ANDROID_JAR") or (str(jars[-1]) if jars else "")
if not (shutil.which("javac") and shutil.which("java") and jar and Path(jar).is_file()):
    print("SKIP the walk through the looks: no javac or no cached android-all jar (run tests/android_compile.sh once online)")
    sys.exit(1 if failed else 0)
tmp = tempfile.mkdtemp()
src = Path(tmp) / "src/sa/urtv/screensaver"
src.mkdir(parents=True)
(src / "BuildConfig.java").write_text('package sa.urtv.screensaver; public class BuildConfig { public static final String VERSION_NAME = "t", MARKETING = "4.4", BRANCH = "x"; public static final int VERSION_CODE = 1; }')
for f in ("SaverCardsRun.java", "LooksKeepRun.java"):
    shutil.copy(ROOT / "tests" / f, src / f)
hsrc = Path(tmp) / "src/sa/urtv/home"   # the home's own backup rule, as tests/backup_test.py builds it
(hsrc / "phone").mkdir(parents=True)
for f in (ROOT / "tests/i18n_home_stub/S.java", HOME / "Tr.java", HOME / "DigitsText.java", HOME / "BackupRule.java", HOME / "KhatmaRule.java", ROOT / "tests/LooksBackupRun.java"):
    shutil.copy(f, hsrc / f.name)
shutil.copy(HOME / "phone/Json.java", hsrc / "phone/Json.java")
(Path(tmp) / "src/android/util").mkdir(parents=True)
(Path(tmp) / "src/android/util/Log.java").write_text("package android.util; public final class Log { public static int i(String t, String s) { return 0; } public static int w(String t, String s) { return 0; } public static int w(String t, String s, Throwable e) { return 0; } public static int e(String t, String s) { return 0; } public static int e(String t, String s, Throwable e) { return 0; } public static int d(String t, String s) { return 0; } }")
(Path(tmp) / "src/android/os").mkdir(parents=True)   # the real clock is native code; the pages' address asks it how long ago something was read
(Path(tmp) / "src/android/os/SystemClock.java").write_text("package android.os; public final class SystemClock { public static long elapsedRealtime() { return 1000000; } public static long uptimeMillis() { return 1000000; } public static long elapsedRealtimeNanos() { return 1L; } public static void sleep(long ms) { } }")
sdks = [Path(d) / "platforms/android-34/android.jar" for d in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")) if d]
sdk = next((str(p) for p in sdks if p.is_file()), jar)
r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", sdk, "-d", tmp + "/out", "-sourcepath", f"{ROOT}/android/app/src/main/java:{tmp}/src", str(src / "LooksKeepRun.java")], capture_output=True, text=True)
if r.returncode:
    print("FAIL the walk does not compile\n" + r.stderr[-1500:])
    sys.exit(1)
r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", f"{tmp}/out:{jar}", "sa.urtv.screensaver.LooksKeepRun", str(ROOT / "tests/looks_438_tv.tsv"), tmp + "/files"],
                   capture_output=True, text=True, encoding="utf-8")
print(r.stdout.rstrip())
walks = [l for l in r.stdout.splitlines() if l.startswith(("PASS ", "FAIL "))]
check("every walk ran", len(walks) == 17 and r.returncode == 0, (len(walks), r.stderr[-900:]))
shutil.rmtree(tmp, ignore_errors=True)
sys.exit(1 if failed or any(l.startswith("FAIL ") for l in walks) else 0)
