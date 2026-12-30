#!/usr/bin/env python3
"""R-1731: a volume key held while the add-on asks for the remote's keys goes on as without it: the real rule over pretend TVs (VolumeHoldRun), and its wiring in the add-on."""
import pathlib
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "android/extras/src/main/java/sa/urtv/home"
svc = (SRC / "ExtrasA11yService.java").read_text(encoding="utf-8")
keys = svc[svc.index("@Override protected boolean onKeyEvent("):svc.index("private boolean keyEvent(KeyEvent e) {")]
failed = 0


def check(name, ok):
    global failed
    print(("ok   " if ok else "FAIL ") + name)
    failed += not ok


check("a release, or any other key, ends the hold before every gate that gives a key back", keys.index("if (!down || !VolumeHold.is(e.getKeyCode())) volumeStop();") < keys.index("if (held.ours(") < keys.index("if (!KeyButton.mayFilter()) return false;"))
check("the volume key itself still goes back to the TV: only a press we did not take is looked after", "if (down && !took && VolumeHold.is(e.getKeyCode()) && KeyButton.filterSafe()) volumeDown(e.getKeyCode(), now);\n            return took;" in keys)
check("without the filter, in the dark or after the service ended nothing goes on (the release would never reach us)", 'if (running != this || !filtering || !awake) { volumeSaid("no filter"); volume.stop(); return; }' in keys
      and "if (!want) volumeStop();" in svc and "awake = false; filterKeys(); volumeStop();" in svc and "running = null;\n        volumeStop();" in svc)
check("the volume permission is declared, and the word why is said only when asked for", "android.permission.MODIFY_AUDIO_SETTINGS" in (ROOT / "android/extras/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
      and 'if (Log.isLoggable("UrTVVolume", Log.DEBUG)) Log.d("UrTVVolume", word);' in svc)
if not shutil.which("javac"):
    print("SKIP volume hold: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SRC / "VolumeHold.java"), str(ROOT / "tests/VolumeHoldRun.java")], check=True)
    r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.VolumeHoldRun"], capture_output=True, encoding="utf-8")
print(r.stdout, end="")
check("every pretend TV ran", r.returncode == 0 and r.stdout.count("ok   ") == 14)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
