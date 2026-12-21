#!/usr/bin/env python3
"""R-582: a locked app opened by the TV itself (the YouTube button or the YouTube tile of the inputs panel on a TCL G08, Android 14) came up with no family PIN. The add-on's
window watch now brings our home to ask it (PinWatch). The rules run in Java, no loop among them; then the wiring is read from the source.   Run: python3 tests/pin_watch_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
svc = read(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java")
main, dock, par, pol, page = (read(HOME / n) for n in ("MainActivity.java", "Dock.java", "Parental.java", "ParentalPolicy.java", "ParentalActivity.java"))
check("the add-on has the same rules file, with no Android in it", "'PinWatch.java'" in read(ROOT / "android/extras/build.gradle") and "import android" not in read(HOME / "PinWatch.java"))
check("no PIN or no locked app: nothing runs", "if (pinWatch.on() && !pkg.equals(getPackageName()))" in svc and "if (s.pinSet) for (String t : s.locked)" in pol)
check("the home sends only the locked apps' names, never the PIN, and again at every change", "ParentalPolicy.lockedApps(Parental.state(c))" in dock and par.count("Dock.tellExtras(") >= 5
      and not re.search(r"putString\([^;]*(pin|hash|salt)", dock, re.I))
check("the home is asked on a thread, and no answer does nothing but the fixed word", '"extras-pin").start();' in svc and 'if (d == PinWatch.NO_ANSWER) log("pin watch=noanswer");' in svc
      and "b == null || !b.containsKey(ExtrasWords.NEEDS_PIN) ? null" in svc)
check("the log never names the app", not re.search(r'log\("pin watch=[a-z]*" ?\+', svc) and len(set(re.findall(r'log\("pin watch=([a-z]+)"\)', svc))) == 5)
check("our home asks the PIN for a locked app the add-on names, and opens it only after", "ParentalPolicy.lockedApps(Parental.state(this)).contains(pkg)" in main and "putExtra(ExtrasWords.EXTRA_KEY_APP, pkg)" in svc[svc.index("private void pinAnswer("):][:1200])
check("the parental page says the remote's buttons need the add-on, with a way to it while it is off", "«إضافات تلفزيونك» تخلّيها تطلب الرمز." in page and 'Extras.intent(this, "pin")' in page and "if (!Extras.enabled())" in page)

if not shutil.which("javac"):
    print("SKIP pin watch: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f"{n}.java") for n in ("PinWatch", "SettingsKey")], str(ROOT / "tests/PinWatchRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PinWatchRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
print("\n".join(out))
failed += sum(not l.startswith("PASS ") for l in out)
check("every rule ran", len(out) == 18, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
