#!/usr/bin/env python3
"""R-1771: a held volume key runs on again: at a step of the level the add-on's key filter rests a few seconds. The real rule over pretend TVs (VolumeRestRun), and its wiring in the add-on: where it may
rest, what comes first, and that the filter always comes back.   python3 tests/volume_rest_test.py"""
import pathlib
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "android/extras/src/main/java/sa/urtv/home"
svc = (SRC / "ExtrasA11yService.java").read_text(encoding="utf-8")
failed = 0


def check(name, ok):
    global failed
    print(("ok   " if ok else "FAIL ") + name)
    failed += not ok


def body(head):
    return svc.split(head)[1].split("\n    }\n")[0]


moved, look, keys = body("private void volumeMoved(int was, int is) {"), body("private void volumeLook() {"), body("private void filterKeys() {")
check("never on a TV off the list, a Xiaomi or TCL's Android 11 (KeyFilterRule)", "!KeyButton.mayFilter() || !KeyButton.filterSafe()) return;" in body("private void watchVolume() {"))
check("only the music's level", "!= android.media.AudioManager.STREAM_MUSIC) return;" in svc)
check("a press of ours comes first, teaching a button too; and only while the filter is on and the screen as well", "awake && homeKeyFiltering() && !teaching() && !held.held(now)" in moved)
check("where Home is caught, only while the window watch would bring ours", "(!caught || watchOn(this) && !watch.paused(System.currentTimeMillis()))" in moved)
check("the one place that sets the filter asks the rest, before the person's own switch", 0 < keys.find("!volumeRest.resting(") < keys.find("KeyFilterSwitch.want(") < keys.find("setServiceInfo("))
check("it always comes back: a look at its end, which waits while the level moves, and after a fault", "main.postAtTime(this::volumeLook, VOLUME_LOOK, now + volumeRest.left(now) + 10);" in svc and "if (volumeRest.resting(now)) { volumeLater(now); return; }" in look and look.rstrip().endswith("filterKeys();")
      and moved.index("if (volumeRest.resting(now)) volumeLater(now);") > moved.index("filterKeys();") and "volumeStop();\n            filterKeys();" in moved)
check("the TV's own home in front (Home was pressed meanwhile) brings it back sooner", "if (volumeRest.home(android.os.SystemClock.uptimeMillis())) volumeLook();" in svc.split("if (!stockPackages.contains(pkg)) return;")[1].split("boolean bring = ")[0])
check("the screen off and the service's end end it", "awake = false; filterKeys(); volumeStop();" in svc and "volumeStop();" in svc.split("public boolean onUnbind(Intent i) {")[1].split("\n    }\n")[0] and "unregisterReceiver(volumeTold)" in svc)
if not shutil.which("javac"):
    print("SKIP the rule over pretend TVs: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SRC / "VolumeRest.java"), str(ROOT / "tests/VolumeRestRun.java")], check=True)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.VolumeRestRun"], capture_output=True, encoding="utf-8")
print(r.stdout, end="")
check("every pretend TV ran", "ALL PASS" in r.stdout and r.stdout.count("ok   ") == 17)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
