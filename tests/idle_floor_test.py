#!/usr/bin/env python3
"""4.4 (R-474, the launcher research): Google TV ignores an idle delay under 6 minutes (360000 ms): the screensaver never starts. On a Google TV
every way to set the delay keeps it at 6 at least (IdleFloor on a JVM: tests/IdleFloorRun.java); every other TV is as before.
Run: python3 tests/idle_floor_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def read(p):
    return Path(p).read_text(encoding="utf-8")


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "IdleFloor.java"), str(ROOT / "tests/IdleFloorRun.java")], capture_output=True, text=True)
        check("IdleFloor compiles on a plain JVM", r.returncode == 0, r.stderr[-400:])
        if r.returncode == 0:
            o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.IdleFloorRun"], capture_output=True)
            out = o.stdout.decode("utf-8")
            print(out, end="")
            check("every case of the floor", o.returncode == 0 and "BAD" not in out and out.count("ok ") >= 5, out[-300:])
else:
    print("SKIP the JVM part: no javac here")
prefs, st, rec, keep, sh = read(APP / "Prefs.java"), read(APP / "SettingsActivity.java"), read(APP / "SaverReceiver.java"), read(APP / "IdleKeep.java"), read(ROOT / "optimize/saver.sh")
pick = st.split("private void pickIdle() {", 1)[1].split("\n    }\n", 1)[0]
check("Google TV is known by its home (launcherx), once per process", 'getPackageInfo("com.google.android.apps.tv.launcherx", 0)' in prefs and "static boolean googleTv(Context c)" in prefs
      and "return IdleFloor.offered(IDLE_MINUTES, googleTv(c));" in prefs)
check("the row: the shorter choices are shown unavailable, the line is the title, and one of them is never written",
      'IdleFloor.unavailable(offered[i], gtv) ? "، غير متاح" : ""' in pick and "setTitle(gtv ? IdleFloor.LINE :" in pick
      and "if (IdleFloor.unavailable(offered[i], gtv)) { toast(IdleFloor.LINE); return; }" in pick and "setIdle(offered[i]);" in pick)
rooms = (APP / "RoomChoices.java").read_text(encoding="utf-8")
check("R-1220: «شاشتك» shows only the times this TV keeps", "if (IdleFloor.unavailable(m, gtv)) continue;" in rooms)
check("saver.sh idle, the phone page (both through SaverReceiver) and the kept minutes are raised to 6 on a Google TV",
      "idle = IdleFloor.clamp(idle, gtv);" in rec and "idleKept = IdleFloor.clamp(idleKept, gtv);" in rec and "IdleFloor.clamp(kept(c), Prefs.googleTv(c))" in keep)
check("saver.sh idle says it and raises it on the shell's own path too",
      'if [ "$gtv" = yes ] && [ "$min" -lt 6 ]; then' in sh and "«أقل وقت في هالتلفزيون ٦ دقايق»" in sh and "screen_off_timeout $((min * 60000))" in sh)
check("the home's adb path takes the 6 the screensaver sends", 'GTV_FLOOR = "6";' in read(ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/IdleSetRule.java"))
sys.exit(1 if failed else 0)
