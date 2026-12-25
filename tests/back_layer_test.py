#!/usr/bin/env python3
"""R-775: the home's backdrop as one ready picture (BackLayer.java), so that a frame of the tray's move does not draw the photo, the clock and the shades
again: always on a TV with room, only while the home is in front and quiet on the MID tier (the owner's TV: 23 ms of the graphics chip a picture without it),
never on the LOW tier or a low-RAM TV; let go when the home is left or memory runs short. The real class runs over small stand-ins of Android's classes.
Needs javac; without it that part is skipped with a note.   Run: python3 tests/back_layer_test.py"""
import os, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
def fn(sig): return main.split(sig)[1].split("\n    }\n")[0]
check("the backdrop has one owner of its layer", "backLayer = new BackLayer(this, backdrop, handler);" in main and "backdrop.setLayerType" not in main and "sceneBackdrop.setLayerType" not in main)
check("the photos, the look's own picture, the dimming and the shades all stand in it", all(f"backdrop.addView({v}," in main for v in ("wallBack", "wallFront", "wallDimView", "scrim", "gridShade")) and "sceneBackdrop = backdrop;" in main)
check("it comes with the home's return and goes when the home is left, not at a dialog over it (onPause)", "backLayer.came();" in fn("protected void onResume() {") and "backLayer.left();" in fn("protected void onStop() {") and "backLayer" not in fn("protected void onPause() {"))
check("memory runs short with the home in front: it hears of it before the line that ends for a home in front", (lambda t: t.index("backLayer.trim(level);") < t.index("if (resumed ||"))(fn("public void onTrimMemory(int level) {")))

STUBS = {
    "android/app/ActivityManager.java": "package android.app; public class ActivityManager { public static boolean low; public boolean isLowRamDevice() { return low; } }",
    "android/content/ComponentCallbacks2.java": "package android.content; public interface ComponentCallbacks2 { int TRIM_MEMORY_RUNNING_LOW = 10, TRIM_MEMORY_UI_HIDDEN = 20; }",
    "android/content/Context.java": 'package android.content; public class Context { public static final String ACTIVITY_SERVICE = "activity"; public Object getSystemService(String n) { return new android.app.ActivityManager(); } }',
    "android/os/Handler.java": """package android.os; public class Handler {
        private final java.util.TreeMap<Long, java.util.List<Runnable>> q = new java.util.TreeMap<>(); private long now;
        public boolean postDelayed(Runnable r, long ms) { q.computeIfAbsent(now + ms, k -> new java.util.ArrayList<>()).add(r); return true; }
        public void removeCallbacks(Runnable r) { for (java.util.List<Runnable> l : q.values()) l.remove(r); }
        public void pass(long ms) { now += ms; while (!q.isEmpty() && q.firstKey() <= now) for (Runnable r : q.pollFirstEntry().getValue()) r.run(); } }""",
    "android/view/View.java": """package android.view; public class View { public static final int LAYER_TYPE_NONE = 0, LAYER_TYPE_HARDWARE = 2; public int type, sets;
        public int getLayerType() { return type; } public void setLayerType(int t, Object p) { type = t; sets++; } }""",
    "sa/urtv/home/DebugFlags.java": "package sa.urtv.home; class DebugFlags { static boolean on(android.content.Context c, String n) { return false; } }",
    "sa/urtv/home/Ram.java": "package sa.urtv.home; class Ram { static final int LOW = 0, MID = 1, NORMAL = 2; static int now; static int tier(android.content.Context c) { return now; } }",
}
ram = (HOME / "Ram.java").read_text(encoding="utf-8")
check("the tiers' numbers are Ram's", "public static final int LOW = 0, MID = 1, NORMAL = 2;" in ram)
if not shutil.which("javac"):
    print("SKIP back layer: no javac here")
    sys.exit(1 if failed or os.environ.get("CI") else 0)
with tempfile.TemporaryDirectory() as tmp:
    src = []
    for f, body in STUBS.items():
        p = Path(tmp) / "src" / f
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(body, encoding="utf-8")
        src.append(str(p))
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *src, str(HOME / "BackLayer.java"), str(ROOT / "tests/BackLayerRun.java")], check=True)
    out = dict(l.split("=", 1) for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.BackLayerRun"], check=True, capture_output=True, text=True).stdout.split("\n") if l)
check("LOW never, MID in front, NORMAL always; a low-RAM TV or a tester's switch: never", out["modes"] == "00 10 20", out["modes"])
check("LOW: the backdrop is drawn as before, nothing is ever set", out["tier0"] == "-" * 13 + " sets=0", out["tier0"])
check("MID: the first pictures as before, ready after 1.5 s of quiet, gone when the home is left, never late, let go when memory runs short and not again", out["tier1"] == "---HH---HHH-- sets=1", out["tier1"])
check("NORMAL: always, set once", out["tier2"] == "H" * 13 + " sets=1", out["tier2"])
print("\n" + (f"{failed} failed" if failed else "back layer: all passed"))
sys.exit(1 if failed else 0)
