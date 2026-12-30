#!/usr/bin/env python3
"""R-1768, R-1769 (Codex's second reading, 30 December 2026): a broken answer does not hide the next match, a clock that goes back holds no check and no alarm up, a slow TV's screen is still shown.
Run: python3 tests/small_points45_test.py"""
import os, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A, H = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: Path(p).read_text(encoding="utf-8")
nm, up, dead, page = read(A / "NextMatch.java"), read(A / "Updater.java"), read(H / "setup/SetupDeadman.java"), read(A / "ScreenPage.java")
check("R-1768: the next match is written only when it may be", "broken |= !answers(j);" in nm and nm.index("if (keep(broken, best,") < nm.index('.putString("key", key).putLong("got", now)'))
check("R-1769: both places that ask for an update ask the one rule", up.count("!due(") == 2 and up.count("< INTERVAL_MS") == 0)
check("R-1769: the alarm that gives the TV's home back is on the time since the start, not on the clock", "SystemClock.elapsedRealtime() + seconds * 1000L" in dead and "RTC_WAKEUP" not in dead and dead.count("ELAPSED_REALTIME_WAKEUP") == 2)
live = page[page.index("private void live() {"):page.index("private static final String DRAWN")]
check("R-1768: the screensaver's page in «شاشتك» is waited for as long as it is looked at, slower after 12 s", "tries < 30 ? 400 : 3000" in live and "|| !showing()) return;" in live and "> 30) return" not in live)

tmp = Path(tempfile.mkdtemp())
cache = Path(os.environ.get("URTV_CACHE") or os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache") / ("" if os.environ.get("URTV_CACHE") else "urtv")
jars = sorted(cache.glob("android-all-*.jar")) if cache.is_dir() else []
jar = os.environ.get("URTV_ANDROID_JAR") or (str(jars[-1]) if jars else "")
if not (shutil.which("javac") and jar and Path(jar).is_file()):
    print("SKIP the rules' own run: no javac or no cached android-all jar (run tests/android_compile.sh once online)")
else:
    src = tmp / "src/sa/urtv/screensaver"; src.mkdir(parents=True)
    (src / "BuildConfig.java").write_text('package sa.urtv.screensaver; public class BuildConfig { public static final String VERSION_NAME = "t", MARKETING = "4.5", BRANCH = "x"; public static final int VERSION_CODE = 1; }')
    shutil.copy(ROOT / "tests/SmallPointsRun.java", src / "SmallPointsRun.java")
    sdks = [Path(d) / "platforms/android-34/android.jar" for d in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")) if d]
    sdk = next((str(p) for p in sdks if p.is_file()), jar)
    r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", sdk, "-d", str(tmp / "a"), "-sourcepath", f"{ROOT}/android/app/src/main/java:{tmp}/src", str(src / "SmallPointsRun.java")], capture_output=True, text=True)
    check("the rules compile", r.returncode == 0, r.stderr[-1200:])
    if r.returncode == 0:
        o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", f"{tmp}/a:{jar}", "sa.urtv.screensaver.SmallPointsRun"], capture_output=True, text=True, encoding="utf-8")
        print(o.stdout.rstrip())
        failed += o.stdout.count("FAIL ")
        check("every rule ran", o.stdout.count("PASS ") + o.stdout.count("FAIL ") == 4, o.stderr[-600:])
shutil.rmtree(tmp, ignore_errors=True)
sys.exit(1 if failed else 0)
