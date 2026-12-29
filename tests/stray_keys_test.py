#!/usr/bin/env python3
"""R-1482: a remote's call key ended the home on Android 12 and later (a pretend TV, every key 1 to 40): nobody used it, and Android's own last answer closes the
system's windows, which an app for Android 12 may not. Those keys now end with us, in every window of both apps, and only when nobody used them.
tests/StrayKeysRun.java runs the rule; the key itself is pressed in tester/auto/ci/matrix/s32. Run: python3 tests/stray_keys_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, A = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8")

for f in ("StrayKeys.java", "StrayNet.java"):
    check(f + " is the same file in both apps", read(H / f).split("\n", 1)[1] == read(A / f).split("\n", 1)[1])
app, net = read(H / "HomeApp.java"), read(H / "StrayNet.java")
check("every page of the home has it, also in a bare start", 0 < app.find("StrayNet.start(this)") < app.index("if (CrashLoopStore.bare(this))"))
check("every page of the screensaver app has it", "StrayNet.start(this)" in read(A / "SaverApp.java"))
check("a page's window is asked for after its onCreate (its own window features come first)", "onActivityStarted(Activity a) { window(a.getWindow()); }" in net and "onActivityCreated(Activity a, Bundle b) { }" in net and "getDecorView" not in net.replace("peekDecorView", ""))
check("heard only when nobody used the key: no key path of ours is changed", "OnUnhandledKeyEventListener" in net and "setCallback" not in net and "setOnKeyListener" not in net)
for d in (H, A):
    g = read(d / "FocusGuard.java")
    check(d.name + ": dialogs and popups too (focus_loop_test: all go through FocusGuard)", g.count("StrayNet.dialog(d);") == 1 and "if (!ON) { StrayNet.view(v); return v; }" in g and "StrayNet.view(f);\n        return f;" in g)

if not shutil.which("javac"):
    print("SKIP StrayKeysRun: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "StrayKeys.java"), str(ROOT / "tests/StrayKeysRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.StrayKeysRun"], capture_output=True, text=True).stdout
    print(out.strip())
    check("every case of StrayKeysRun ran", "ALL PASS" in out, out[-200:])
print("failed" if failed else "ok")
raise SystemExit(1 if failed else 0)
