#!/usr/bin/env python3
"""The add-on's part of the safety net (never a dead remote). R-730: while its key filter is on, Android waits about half a second at every key for an add-on that is frozen: it ends
itself and Android starts it again, three times in ten minutes at most, then without the key filter. R-731: when our home does not answer, the Settings key opens the TV's own
settings and an app button its app, if the home's last word was that no PIN is set. The rules run on a JVM (StuckWatchRun, LockWordRun), then the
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

# R-731: a home that does not answer
word, keep, no_pin, changed = body("private Bundle lockWord("), body("private void askLock() {"), body("private boolean noPin() {"), svc[svc.index("static void lockChanged("):].split("\n")[0]
check("R-731: without our home's answer the Settings key and an app button go on only when no PIN is set; else as before (the home is opened and asks)",
      order(word, "if (!noPin()) return ask.get();", "inTime(ask::get, HOME_MS);", "if (r != null || !noPin()) return r;", "putBoolean(ExtrasWords.NEEDS_PIN, false);", "putBoolean(ExtrasWords.HIDDEN, false);")
      and "lockWord(() -> askHome(this, ExtrasWords.SETTINGS_PIN," in body("private void openTvSettings() {") and "lockWord(() -> askHome(this, ExtrasWords.KEY_APP_CHECK," in body("private void openKeyApp(String pkg) {")
      and svc.count("lockWord(") == 3)
check("R-731: the word is asked for only as our home's screen comes to the front from another app or another page of ours (it has just closed what a PIN opened), never after a question over it, off the main thread, and no answer changes nothing",
      order(ev, "homeFront = front;", "came = front;", 'if (front && !screen && cls != null && cls.endsWith("Activity")) came = true;', "else if (came && screen) { came = false; askLock(); }") and svc.count("came = true;") == 1
      and not re.search(r"class \w*Activity\w* extends (\w+\.)*\w*Dialog", "".join(read(f) for f in HOME.rglob("*.java"))) and svc.count("askLock();") == 1
      and order(keep, "new Thread(() -> {", "LOCK.ask();", "askHome(this, ExtrasWords.SETTINGS_PIN, ANY_LOCK, null);", "!b.containsKey(ExtrasWords.NEEDS_PIN) ? null", "synchronized (LOCK) {", "if (d != LockWord.NOTHING) keepNoPin(this, d == LockWord.OPEN);"))
check("R-731: a lock we were told of, or anything the home sends anew (it does at every change of the PIN and the locks), ends the word at once, on the storage too",
      'sp.getBoolean(NO_PIN, false) && sp.getString(ExtrasWords.LOCKS, "").isEmpty();' in no_pin and "LOCK.changed(); keepNoPin(c, false);" in changed and ".commit();" in body("private static void keepNoPin(")
      and order(read(EXT / "ExtrasCallProvider.java"), "case ExtrasWords.KEY_APPS:", "ExtrasA11yService.lockChanged(getContext());", "ExtrasA11yService.fromHome(getContext(), arg, extras);")
      and read(HOME / "Parental.java").count("Dock.tellExtras(") >= 5)
check("R-731: the name asked about is the family lock's own page", 'PARENTAL = "@parental";' in read(HOME / "ParentalPolicy.java") and 'ANY_LOCK = "@parental";' in svc
      and "ParentalPolicy.targets(ParentalPolicy.REMOTE_SETTINGS, arg)" in read(HOME / "ExtrasBridge.java"))
key = body("private boolean keyEvent(KeyEvent e) {")
check("R-731: a home that was the last in front and is gone: its Settings key opens the TV's settings too, once a press and only with no PIN set",
      order(key, "final boolean first = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;", "if (!first || !noPin()) askHome(this, ExtrasWords.KEY, null, b);", "HOME_MS) == null) openTvSettings();", '"extras-key").start();'))
check("R-731: the add-on is not ended together with a home that dies while it is asked: every question goes over an unstable client",
      "acquireUnstableContentProviderClient(authority)" in svc and not any(re.search(r"getContentResolver\(\)\.(call|query)\(|acquireContentProviderClient", read(f)) for f in EXT.rglob("*.java")))
stuck = body("private void endStuck(StuckWatch w) {")
trust = read(HOME / "ExtrasTrust.java")
check("R-748: the add-on never ends itself while a setup's commands go through it, and what the home asks of it goes over an unstable client too",
      order(stuck, "PairHost.busy()) return;", "putString(ENDS,", "killProcess(") and "acquireUnstableContentProviderClient(ExtrasWords.EXTRAS_AUTHORITY)" in trust and "getContentResolver().call(" not in trust
      and "OPEN.busy(60_000)" in read(EXT / "pair/PairHost.java"))

if not shutil.which("javac"):
    print("SKIP the rules: no javac here")
    sys.exit(1 if failed else 0)
RUNS = {"StuckWatch": (15, []), "LockWord": (8, [HOME / "ParentalPolicy.java"])}
for name, (n, more) in RUNS.items():
    check(f"{name} has no Android in it", "import android" not in read(EXT / f"{name}.java"))
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(EXT / f"{name}.java"), *map(str, more), str(ROOT / f"tests/{name}Run.java")], check=True)
        out = subprocess.run(["java", "-cp", tmp, f"sa.urtv.home.{name}Run"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
    print("\n".join(out))
    failed += sum(not l.startswith("PASS ") for l in out)
    check(f"every rule of {name} ran", len(out) == n, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
