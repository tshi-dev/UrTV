#!/usr/bin/env python3
"""4.4 (R-475, the launcher research §5: UrTV had no runtime keeper of the screensaver) the home keeps the screensaver the person chose: while
OWNED (set only by our own hand-off) a reset by the TV is put back once (WRITE_SECURE_SETTINGS only), else said once; a choice the person makes
clears the flag and is never fought. The rule on a JVM (tests/SaverKeepRun.java), then every place it is wired.
Run: python3 tests/saver_keep_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def read(p):
    return Path(p).read_text(encoding="utf-8")


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "setup/SaverKeepRule.java"), str(ROOT / "tests/SaverKeepRun.java")], capture_output=True, text=True)
        check("SaverKeepRule compiles on a plain JVM", r.returncode == 0, r.stderr[-400:])
        if r.returncode == 0:
            o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.setup.SaverKeepRun"], capture_output=True)
            out = o.stdout.decode("utf-8")
            print(out, end="")
            check("every case of the rule (owned and reset, not owned, the person's change, no permission, no loop)", o.returncode == 0 and "BAD" not in out and out.count("ok ") >= 9, out[-300:])
else:
    print("SKIP the JVM part: no javac here")
keep, eng = read(HOME / "setup/SaverKeep.java"), read(HOME / "setup/SetupEngine.java")
check("it writes only with WRITE_SECURE_SETTINGS, once per run, and logs fixed words",
      "android.Manifest.permission.WRITE_SECURE_SETTINGS" in keep and "restored = true;" in keep and keep.count("Settings.Secure.putString(") == 1
      and 'Settings.Secure.putString(cr, COMPS, SaverKeepRule.OURS)' in keep and 'TAG = "UrTVSaverKeep"' in keep)
check("read at boot, at the home's start and live (one observer per process on the two settings)",
      "SaverKeep.atBoot(app);" in read(HOME / "setup/SetupBootReceiver.java") and "SaverKeep.atHomeStart(app);" in read(HOME / "setup/SetupHook.java")
      and "if (watching) return;" in keep and "Settings.Secure.getUriFor(COMPS)" in keep and "Settings.Secure.getUriFor(ENABLED)" in keep)
check("the flag comes only from our own hand-off: the setup's screensaver step sets it, its undo clears it",
      'OWNED = "saver-owned.txt"' in keep and 'store.put("saver-owned.txt", "1");' in eng
      and eng.index('store.put("saver-owned.txt", "1");') < eng.index('return done("فعّلنا شاشة التوقف.");') and 'store.put("saver-owned.txt", "");' in eng)
sh, rs, ins, dock = read(ROOT / "optimize/saver.sh"), read(ROOT / "optimize/reset.sh"), read(ROOT / "optimize/install.sh"), read(ROOT / "optimize/dock.sh")
off = sh.split("\n  off)\n", 1)[1]
check("the computer's hand-offs: saver.sh on and install.sh saver set it; saver.sh off and reset.sh clear it BEFORE they change the screensaver",
      "keeper on" in sh.split("\n  on)\n", 1)[1].split(";;", 1)[0] and off.index("keeper off") < off.index("screensaver_components")
      and "sa.urtv.home.SAVER_KEEP --es mode on" in ins and rs.index("SAVER_KEEP --es mode off") < rs.index('"settings delete secure screensaver_components"'))
check("dock.sh saver-keep on|off|status reaches the home", 'send SAVER_KEEP "--es mode $2"' in dock and 'case "sa.urtv.home.SAVER_KEEP"' in read(HOME / "DockReceiver.java"))
ma = read(HOME / "MainActivity.java")
check("the notice is shown once by the home, never over the adhan, a kick-off or another notice",
      "sa.urtv.home.setup.SaverKeep.shown();" in ma and "private void saverKeepNotice()" in ma and "RoleNotice.pending() != null) return;" in ma.split("private void saverKeepNotice()")[1][:600])
text = keep.split('static final String TEXT = sa.urtv.home.S.n("', 1)[1].split('"', 1)[0]
check("the notice: one plain line, at most 8 words, no «·»", len(text.split()) <= 8 and "·" not in text and "\n" not in text, text)
check("documented for agents", "dock.sh saver-keep" in read(ROOT / "docs/SETTINGS.md"))
sys.exit(1 if failed else 0)
