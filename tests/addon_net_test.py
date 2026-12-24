#!/usr/bin/env python3
"""The add-on's part of the safety net (never a dead remote). R-730: while its key filter is on, Android waits about half a second at every key for an add-on that is frozen: it ends
itself and Android starts it again, three times in ten minutes at most, then without the key filter. The rules run on a JVM (StuckWatchRun), then the
wiring is read from the source.   Run: python3 tests/addon_net_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
EXT = ROOT / "android/extras/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def read(p): return p.read_text(encoding="utf-8")
def order(t, *parts):
    """each part is there, one after the other"""
    at = [t.find(p) for p in parts]
    return -1 not in at and at == sorted(at)
def body(head):
    """a method's text, from its header to its closing brace"""
    i = svc.index(head)
    return svc[i:svc.index("\n    }\n", i)]


svc = read(EXT / "ExtrasA11yService.java")

# R-730: the watcher
watched, end = body("private void mainWatched() {"), body("private void endStuck(StuckWatch w) {")
check("R-730: the watcher runs only while the service is connected, its key filter is wanted and the screen is on, on one thread of its own",
      "return running == this && filtering && awake;" in svc and "if (keysWait() && watching.compareAndSet(false, true)) new Thread(this::mainWatched," in svc
      and "if (!keysWait() || !watching.compareAndSet(false, true)) return;" in watched)
fk = body("private void filterKeys() {")
check("R-730: it follows every judgement of the filter, also one that changes nothing", order(fk, "want = KeyFilterSwitch.want(", "watchMain(want);", "if (has == want) return;"))
check("R-730: the main thread is asked by a post, the time between two ticks is measured, never guessed", "main.post(w::answered);" in watched and "w.tick(now - last);" in watched and "uptimeMillis()" in watched)
check("R-730: the end is written with commit before it, not waited for without end, and allowed by the rule; nothing else in the add-on ends its process",
      order(end, ".commit();", "}, WRITE_MS);", "w.silent() && StuckWatch.mayEnd(Boolean.TRUE.equals(written)", "Process.killProcess(")
      and sum(read(f).count("killProcess(") + read(f).count("System.exit(") for f in EXT.rglob("*.java")) == 1)
check("R-730: the log says where the main thread stands by the rule's own line (names of classes and methods)", 'Log.w("UrTVWatch", StuckWatch.line(main.getLooper().getThread().getStackTrace()));' in end)
ask = body("private void askTrust(")
check("R-730: after three ends the filter's yes is a no for the rest of this start of the TV, read off the main thread with every question; the watch and the catch's own rules stay",
      order(ask, "new Thread(() -> {", "final boolean rest = rests();", "main.post(() -> {") and "filter = !rest && (older || said && b.getBoolean(ExtrasWords.FILTER));" in ask
      and "take = older || said && b.getBoolean(ExtrasWords.TAKE)" in ask and svc.count("rests()") == 2 and "Settings.Global.BOOT_COUNT" in svc)
ev = body("@Override public void onAccessibilityEvent(AccessibilityEvent e) {")
check("R-730: an error in a window event never takes the service down, as in onKeyEvent; the log has its class only",
      order(ev, "if (system(pkg)) return;", "try {", "boolean keyboard =") and "} catch (RuntimeException x) {" in ev.split("lookLater();")[-1]
      and '"window event error " + x.getClass().getName()' in ev and "getMessage" not in ev and len(ev.split("try {")[0].splitlines()) == 6, ev[:900])   # its header, four lines that cannot fail, the try

if not shutil.which("javac"):
    print("SKIP the rules: no javac here")
    sys.exit(1 if failed else 0)
RUNS = {"StuckWatch": 15}
for name, n in RUNS.items():
    check(f"{name} has no Android in it", "import android" not in read(EXT / f"{name}.java"))
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(EXT / f"{name}.java"), str(ROOT / f"tests/{name}Run.java")], check=True)
        out = subprocess.run(["java", "-cp", tmp, f"sa.urtv.home.{name}Run"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
    print("\n".join(out))
    failed += sum(not l.startswith("PASS ") for l in out)
    check(f"every rule of {name} ran", len(out) == n, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
