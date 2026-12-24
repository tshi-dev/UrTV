#!/usr/bin/env python3
"""Android 14 (the screensaver targets 34) throws SecurityException for a run-time receiver registered without an export flag, and the TV's language
must never change what we compare or send. Source checks: every receiver of our own actions is registered through InternalReceivers (NOT_EXPORTED
from API 33), and no String.format builds text from numbers without a locale. R-784: below API 33 only this app itself may send them: both
InternalReceivers run here on a small stand-in for Android's classes (skipped without javac), and no script of ours sends one of these from adb."""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


files = sorted((ROOT / "android").rglob("*.java"))
for mod, pkg in (("app", "screensaver"), ("launcher", "home")):
    h = (ROOT / f"android/{mod}/src/main/java/sa/urtv/{pkg}/InternalReceivers.java").read_text(encoding="utf-8")
    check(f"{mod}: InternalReceivers registers NOT_EXPORTED on API 33+ and behind its own permission below", "SDK_INT >= 33" in h and "Context.RECEIVER_NOT_EXPORTED" in h and "c.registerReceiver(r, f, INTERNAL, null);" in h)

# ---- R-784: Android 12 and older. The door as Android keeps it: who may send to a receiver registered this way
STUBS = {
    "android/content/BroadcastReceiver.java": "package android.content; public abstract class BroadcastReceiver { }",
    "android/content/IntentFilter.java": "package android.content; public class IntentFilter { }",
    "android/os/Handler.java": "package android.os; public class Handler { }",
    "android/os/Build.java": "package android.os; public class Build { public static class VERSION { public static int SDK_INT; } }",
    "android/content/pm/PackageManager.java": "package android.content.pm; public class PackageManager { public static final int PERMISSION_GRANTED = 0; public static String held; "
                                              "public int checkPermission(String p, String pkg) { return p.equals(held) ? 0 : -1; } }",
    "android/content/Context.java": """package android.content;
public class Context {
    public static final int RECEIVER_EXPORTED = 2, RECEIVER_NOT_EXPORTED = 4;
    public String asks; public int flags; public boolean on;
    public String getPackageName() { return "ours"; }
    public android.content.pm.PackageManager getPackageManager() { return new android.content.pm.PackageManager(); }
    public void registerReceiver(BroadcastReceiver r, IntentFilter f) { on = true; }
    public void registerReceiver(BroadcastReceiver r, IntentFilter f, int fl) { on = true; flags = fl; }
    public void registerReceiver(BroadcastReceiver r, IntentFilter f, String p, android.os.Handler h) { on = true; asks = p; }
    public void registerReceiver(BroadcastReceiver r, IntentFilter f, String p, android.os.Handler h, int fl) { on = true; asks = p; flags = fl; }
}""",
}
RUN = """package PKG;
public class DoorRun {
    public static void main(String[] a) {
        for (int api : new int[] {21, 26, 30, 31, 32, 33, 34}) for (boolean held : new boolean[] {true, false}) {
            android.os.Build.VERSION.SDK_INT = api;
            android.content.pm.PackageManager.held = held ? "PKG.INTERNAL" : null;
            android.content.Context c = new android.content.Context();
            InternalReceivers.register(c, new android.content.BroadcastReceiver() { }, new android.content.IntentFilter());
            boolean flag = api >= 33 && c.flags == android.content.Context.RECEIVER_NOT_EXPORTED;
            boolean others = c.on && !flag && c.asks == null;   // another app holds no permission of ours
            boolean us = c.on && (c.asks == null || c.asks.equals(android.content.pm.PackageManager.held));   // our own, and Android's installer in our name
            System.out.println(api + " " + (held ? "held" : "not") + " others=" + others + " us=" + us);
        }
    }
}"""
if shutil.which("javac"):
    for mod, pkg in (("app", "screensaver"), ("launcher", "home")):
        with tempfile.TemporaryDirectory() as tmp:
            tmp, name = Path(tmp), f"sa.urtv.{pkg}"
            for rel, src in {**STUBS, "DoorRun.java": RUN.replace("PKG", name)}.items():
                (tmp / "src" / rel).parent.mkdir(parents=True, exist_ok=True)
                (tmp / "src" / rel).write_text(src, encoding="utf-8")
            srcs = [str(p) for p in (tmp / "src").rglob("*.java")] + [str(ROOT / f"android/{mod}/src/main/java/sa/urtv/{pkg}/InternalReceivers.java")]
            r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp / "out"), *srcs], capture_output=True, text=True)
            check(f"{mod}: InternalReceivers compiles on the stand-ins", r.returncode == 0, r.stderr[-400:])
            out = subprocess.run(["java", "-cp", str(tmp / "out"), name + ".DoorRun"], capture_output=True, text=True).stdout.splitlines()
            held = [l for l in out if " held " in l]
            check(f"{mod}: from API 21 to 34 no other app reaches our own receivers", len(held) == 7 and all("others=false" in l for l in held), held)
            check(f"{mod}: and our own messages always arrive, also were the permission not held", len(out) == 14 and all("us=true" in l for l in out), out)
else:
    print("SKIP the receivers' doors: no javac here")
for mod, name in (("app", "sa.urtv.screensaver.INTERNAL"), ("launcher", "sa.urtv.home.INTERNAL")):
    mans = {m: (ROOT / f"android/{m}/src/main/AndroidManifest.xml").read_text(encoding="utf-8") for m in ("app", "launcher", "extras", "rescue")}
    check(f"{name}: a signature permission that {mod} alone declares and holds (one two apps declare goes with the first of them that is removed)",
          re.search(r'<permission\s+android:name="' + re.escape(name) + r'"\s+android:protectionLevel="signature" />', mans[mod]) is not None
          and f'<uses-permission android:name="{name}" />' in mans[mod] and not any(name in t for m, t in mans.items() if m != mod))
actions = set()
for f in files:
    src = f.read_text(encoding="utf-8")
    for owner, const in re.findall(r"InternalReceivers\.register\(this, \w+, new (?:android\.content\.)?IntentFilter\((?:(\w+)\.)?(\w+)\)\)", src):
        where = next((g for g in files if g.stem == owner and g.parts[g.parts.index("android") + 1] == f.parts[f.parts.index("android") + 1]), f) if owner else f
        actions |= set(re.findall(r"\b" + const + r' = "([\w.]+)"', where.read_text(encoding="utf-8")))
sent = [f"{p.relative_to(ROOT)}: {a}" for d in ("optimize", "tester", "docs") for p in (ROOT / d).rglob("*") if p.suffix in (".sh", ".py", ".md", ".txt") and "docs/dev" not in str(p) and "venv" not in p.parts
        for a in actions if re.search(r"(?<![\w.])" + re.escape(a) + r"(?![\w.])", p.read_text(encoding="utf-8", errors="replace"))]
check("no script or guide sends one of them from adb (the shell holds no permission of ours; what scripts send goes to the receivers of the manifest)", len(actions) >= 12 and not sent, (sorted(actions), sent))
loose = [f"{p.relative_to(ROOT)}" for p in sorted((ROOT / "optimize").iterdir()) if p.suffix in (".sh", ".py")
         and re.search(r"am broadcast (?!-n )", p.read_text(encoding="utf-8"))]
check("each broadcast of optimize/ names its receiver (am broadcast -n)", not loose, loose)

direct = []
for f in files:
    if f.name == "InternalReceivers.java":
        continue
    for n, line in enumerate(f.read_text(encoding="utf-8").split("\n"), 1):
        if re.search(r"(?<![.\w])registerReceiver\(", line) or re.search(r"\.registerReceiver\(", line):
            direct.append((f.name, n, line.strip()))
bad = [d for d in direct if "CHANGED" in d[2] and "ACTION_" not in d[2] or 'IntentFilter("' in d[2]]
check("no direct registerReceiver of one of our own actions (an app action goes through InternalReceivers.register)", not bad, bad)
system_only = [d for d in direct if d[2].startswith("registerReceiver(") and not re.search(r"registerReceiver\(\w+, (tf|pf|new IntentFilter\(Intent\.ACTION_\w+\))\)", d[2])]
check("what is still registered directly is a system broadcast (the minute tick, the packages, the screen off)", not system_only, system_only)
uses = "".join(f.read_text(encoding="utf-8") for f in files)
check("each of our own broadcast receivers is registered through the helper", uses.count("InternalReceivers.register(") >= 5, uses.count("InternalReceivers.register("))
unlocaled = []
for f in files:
    for n, line in enumerate(f.read_text(encoding="utf-8").split("\n"), 1):
        if re.search(r'String\.format\(\s*"', line):
            unlocaled.append((f.name, n))
check("no String.format with the TV's own locale (Arabic and Persian TVs would print their own digits into codes, ids and JSON)", not unlocaled, unlocaled)
sys.exit(1 if failed else 0)
