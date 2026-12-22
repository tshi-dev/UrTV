#!/usr/bin/env python3
"""4.4 speed 5: the screensaver makes ONE picture of itself for a start, not one every 3 minutes (480 a day); a start with a reminder's card or a slow page
still gets its picture, a little later. The two ticks (the dream, the preview) are run with a clock of their own.   python3 tests/perf_saver_snapshot_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

snap = (A / "SaverSnapshot.java").read_text(encoding="utf-8")
const = re.search(r"static final long FIRST_MS = [^;]+; static final int TRIES = \d+;", snap)
check("the picture is still made 10 s after the start, and drawn only in its own minute", const and "FIRST_MS = 10_000" in const[0] and "madeAt / SAME_MINUTE_MS == now / SAME_MINUTE_MS" in snap)
WANT = {"day": ("a whole day of the screensaver: 1 picture (it was 480), and no timer left", "1 1 false"),
        "slow": ("a page that paints after 35 s gets its picture at the next try", "2 1 false"),
        "card": ("a reminder's card is never in the picture; it is made after the card is gone", "1 1 false"),
        "flat": ("a flat first copy is not the end: the next one is saved", "2 1 false"),
        "never": ("a copy that always fails: 6 tries, not for ever", "6 0 false"),
        "blank": ("a page that never paints: 6 looks, not for ever", "6 0 false"),
        "left": ("a screensaver that ended first makes none", "0 0 false")}
cap = snap.split("static boolean capture(")[1].split("\n    }\n")[0]
check("a picture counts only once it is written: the copy's failure, a flat one, no memory and a failed write all say so", "final boolean kept = save(app, b, key(url, w, h)); ui.post(() -> done.kept(kept));" in cap
      and "else { b.recycle(); done.kept(false); }" in cap and "OutOfMemoryError e) { done.kept(false); }" in cap and "return true; }" in snap.split("private static boolean save(")[1] and "ignored) { }" not in cap)
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
for name in ("ScreenDream", "MainActivity"):
    src = (A / f"{name}.java").read_text(encoding="utf-8")
    tick = src[src.index("    private final Runnable snapTick"):]; tick = tick[:tick.index("\n    };\n") + 7]
    check(f"{name}: each start has its tries again", "snapTries = 0;\n            snapHandler.postDelayed(snapTick, SaverSnapshot.FIRST_MS);" in src)
    code = (ROOT / "tests/PerfSaverRun.java.txt").read_text(encoding="utf-8").replace("@SCREEN@", name).replace("@CONST@", const[0]).replace("@TICK@", tick)
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "PerfSaverRun.java").write_text(code, encoding="utf-8")
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/PerfSaverRun.java"], capture_output=True, text=True)
        check(f"{name}: its own tick compiles in the counter", r.returncode == 0, r.stderr[-900:])
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.PerfSaverRun"], capture_output=True, text=True, timeout=60).stdout if r.returncode == 0 else ""
    got = dict(l.split("=", 1) for l in out.split("\n") if "=" in l)
    for k, (what, v) in WANT.items(): check(f"{name}: {what}", got.get(k) == v, got.get(k))
sys.exit(1 if failed else 0)
