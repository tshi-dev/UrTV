#!/usr/bin/env python3
"""4.4 speed 7: the minute tick does not ask the package manager the same questions each minute on the UI thread; an installed, updated or removed app shows
at once, and a lost signal is made good within the hour. AskOnce is run and counted, then the wiring.   python3 tests/perf_ask_once_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

text = lambda n: (H / f"{n}.java").read_text(encoding="utf-8")
un, gs, main = text("UpdateNotice"), text("GlobalSearch"), text("MainActivity")
check("the notice's versions go through it (the check's own look at the add-on stays a fresh one)", un.count("PhoneUpdater.installedCode(") == 2 and "AskOnce.PACKAGES.get(pkg," in un and "if (PhoneUpdater.installedCode(app, pkg) < 0) return Boolean.FALSE;" in un and 'absent(release, ExtrasWords.PACKAGE, "urtv-extras.apk")' in un)
check("the TV's search is resolved through it, and only while the button is wanted", "AskOnce.PACKAGES.get(\"search\"," in gs and gs.count("resolveActivity(") == 1
      and "GlobalSearch.wanted(cfg.fragment, Parental.state(this).kids, cleanShown) && GlobalSearch.intent(" in main)
rec = main[main.index("private final BroadcastReceiver packages"):][:260]
check("an app installed, changed or removed: forgotten first, also while another app is in front", "onReceive(Context c, Intent i) { AskOnce.PACKAGES.forget();" in rec)
pf = main[main.index("IntentFilter pf = new IntentFilter();"):][:420]
check("the signals: added, replaced or changed, removed", all(s in pf for s in ("ACTION_PACKAGE_ADDED", "ACTION_PACKAGE_REMOVED", "ACTION_PACKAGE_CHANGED")), pf)
res = main[main.index("    protected void onResume() {"):].split("updateClock();")[0]
check("every return forgets, before the clock draws; so does an update check that brought an answer", "AskOnce.PACKAGES.forget();" in res and re.search(r"e\.apply\(\);\s+AskOnce\.PACKAGES\.forget\(\);\s+if \(done != null\)", un))
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "AskOnce.java"), str(ROOT / "tests/PerfAskRun.java")], capture_output=True, text=True)
        check("compiles on a plain JVM", r.returncode == 0, r.stderr[-600:])
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfAskRun"], capture_output=True, text=True, timeout=60).stdout if r.returncode == 0 else ""
    got = dict(l.split("=", 1) for l in out.split("\n") if "=" in l)
    for k, v in {"ten-minutes": "4 1/null", "updated": "4 2/s", "within-the-hour": "0 2/s", "after-an-hour": "4 3/s", "forgotten-meanwhile": "2 9"}.items():
        check(f"{k}: questions asked, and what is shown = {v}", got.get(k) == v, got.get(k))
else:
    print("SKIP the count: no javac here")
sys.exit(1 if failed else 0)
