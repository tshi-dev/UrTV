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
check("the home is asked on a thread, and no answer does nothing but the fixed word", 'PINS.execute(() -> {' in svc and 'new Thread(r, "extras-pin")' in svc and 'if (d == PinWatch.NO_ANSWER) log("pin watch=noanswer");' in svc
      and "b == null || !b.containsKey(ExtrasWords.NEEDS_PIN) ? null" in svc)
changes = svc[svc.index("private void watchChanges()"):svc.index("private void endSession()")]
check("the screen off, the app or our home installed again: the PIN's word ends here and in the home, before any later question (one thread)",
      "pinWatch.sleep(); endSession(); return; }" in changes and "pinWatch.replaced(pkg);" in changes and "HOME_PKG.equals(pkg)) pinWatch.sleep();" in changes
      and "askHome(this, ExtrasWords.SESSION_END, null, null)" in svc and "if (sessionEnded()) main.post(() -> pinWatch.ended(end));" in svc and "Parental.SESSION.clear();" in read(HOME / "ExtrasBridge.java") and "unregisterReceiver(changes)" in svc)
check("an app that turns a part of itself on or off is not a new app (no PIN in the middle of a film)", "!Intent.ACTION_PACKAGE_CHANGED.equals(a) && pinWatch.locks(pkg)" in changes)
check("the screen on: the app in front is looked at again, with no window event", "SCREEN_ON_LOOKS) main.postAtTime(" in changes and "pinWatch.window(pkg) == PinWatch.ASK) askPin(pkg);" in svc[svc.index("private void inFront("):][:500])
look = svc[svc.index("private void lookFront(int wake)"):svc.index("private void inFront(")]
check("the window in front is read on a worker, and used only in the same wake with no other app come meanwhile", look.index("LOOKS.execute(") < look.index("getRootInActiveWindow()") < look.index("main.post(() -> { if (pinWatch.still(wake) && pinWatch.visit() == visit) inFront(seen); });"))
check("a keyboard over a locked app at a wake: the app under it is asked about; the keyboard's name is read on a worker", "if (top != null && !over(top)) pkg = top;" in svc
      and "private boolean keyboard(String pkg) { return pkg.equals(imePkg); }" in svc and "watchIme();" in svc and "LOOKS.execute" in svc[svc.index("private void readIme()"):][:80]
      and "unregisterContentObserver(imeChanged)" in svc)
check("what the PIN opened is kept by the home's process alone, so it ends with it; the TV's keyboard is not a new visit", "passed" not in read(HOME / "PinWatch.java")
      and "SESSION = new ParentalPolicy.Session()" in par and "else if (!keyboard && pinWatch.window(pkg) == PinWatch.ASK) askPin(pkg);" in svc)
check("only the home's clear yes, or its own screen in front, ends the doubt; the question goes after a second try", "b != null && b.getBoolean(ExtrasWords.RESULT, false)" in svc
      and 'cls.equals(HOME_PKG + ".MainActivity")) pinWatch.ended(pinWatch.unsure());' in svc and "final boolean yes = end != 0 && sessionEnded();" in svc and "if (yes) pinWatch.ended(end); pinAnswer(" in svc
      and "Parental.SESSION.clear();" in main[main.index("protected void onResume()"):main.index("protected void onNewIntent(")])
def first(sig, n=420): i = svc.index(sig); return svc[i:i + n]
check("the screen off cancels the looks, and our home is never brought up on a dark screen: PIN, stock home, Home key", "removeCallbacksAndMessages(WAKE_LOOK); pinWatch.sleep();" in changes and "p.isInteractive()" in svc
      and "!pinWatch.still(wake) || !screenOn()) return;" in first("private void lookFront(int wake)") and "if (running != this || !screenOn()) return;" in first("private void pinAnswer(")
      and "if (!screenOn()) {" in first("private boolean bringOurs(int said)", 120) and "if (!screenOn()) {" in first("private boolean homeKeyCaught(", 200))
check("a stock home that came in the dark is answered when the screen is on", "if (owed && mayTake() && lastPkg != null && stockPackages.contains(lastPkg)) bringOurs(21);" in svc)
check("an answer is for its own visit", "final int visit = pinWatch.visit();" in svc and "pinWatch.answer(pkg, visit, needs," in svc and "pinWatch.again(pkg, visit)" in svc)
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
check("every rule ran", len(out) == 37, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
