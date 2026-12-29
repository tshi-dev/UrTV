#!/usr/bin/env python3
"""4.4 (F1's fake TVs, Android 8.0: the remote dead, «Input dispatching timed out» in FocusFinder.findNextUserSpecifiedFocus): Android 8.0 follows
nextFocusUpId (Down, Left, Right) from view to view with no check for a circle; 8.1 and later have one. FocusLoop and FocusGuard run here against Android
8.0's own FocusFinder, View and ScrollView (tests/FocusLoopRun.java.txt, the framework's classes, no copy), then the source: every activity, dialog and
popup has the guard, and no button that closes is anybody's way. SKIP of the first part without javac or the jar.   Run: python3 tests/focus_loop_test.py"""
import hashlib, os, re, shutil, subprocess, sys, tempfile, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
A = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
VER, SHA1 = "8.0.0_r4-robolectric-r1", "30f97bebb50be3a1af9e12cb999360e1cdd2aaa5"   # as tests/api26_compile_test.py
URL = f"https://maven-central.storage-download.googleapis.com/maven2/org/robolectric/android-all/{VER}/android-all-{VER}.jar"
CACHE = Path(os.environ.get("URTV_CACHE") or Path(os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache") / "urtv")
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

def read(p): return p.read_text(encoding="utf-8")
def code(p): return re.sub(r'("(?:\\.|[^"\\\n])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", read(p), flags=re.S)   # no comments

def inorder(s, *parts):
    at = [s.find(x) for x in parts]
    return -1 not in at and at == sorted(at)

def framework():
    """the jar of Android 8.0, or None"""
    jar = CACHE / f"android-all-{VER}.jar"
    good = lambda p: hashlib.sha1(p.read_bytes()).hexdigest() == SHA1
    if jar.is_file() and good(jar): return jar
    try:
        CACHE.mkdir(parents=True, exist_ok=True)
        part = CACHE / (jar.name + ".part2")
        urllib.request.urlretrieve(URL, part)
        if not good(part):
            part.unlink(); check("the downloaded android-all is the pinned one", False); return None
        part.replace(jar)
        return jar
    except Exception as e:
        print(f"SKIP Android 8.0's own FocusFinder: android-all {VER} is not cached and could not be fetched ({type(e).__name__})"); return None

# what these classes ask of the machine (native in android-all): the version, a clock, the log
STUBS = {
    "Build": 'package android.os;\npublic class Build { public static final String TYPE = "user"; public static class VERSION { public static final int SDK_INT = Integer.getInteger("sdk", 26); }'
             ' public static class VERSION_CODES { public static final int O = 26; } }',
    "SystemClock": "package android.os;\npublic final class SystemClock { public static long uptimeMillis() { return 1; } }",
    "VMRuntime": "package dalvik.system;\npublic final class VMRuntime { public static VMRuntime getRuntime() { return new VMRuntime(); } public Object newUnpaddedArray(Class c, int n) { return java.lang.reflect.Array.newInstance(c, n); } }",
    "StrayNet": "package sa.urtv.home;\nfinal class StrayNet { static void dialog(android.app.Dialog d) { } static void view(android.view.View v) { } }",   # R-1482 has its own test
    "Binder": "package android.os;\npublic abstract class Binder implements IBinder { public void attachInterface(IInterface o, String d) { } }",
    "MotionEvent": "package android.view;\npublic abstract class MotionEvent extends InputEvent { }",
    "Log": "package android.util;\npublic final class Log { public static boolean isLoggable(String a, int b) { return false; } "
           + " ".join(f"public static int {m}(String a, String b) {{ return 0; }}" for m in "vdiwe") + " public static int w(String a, String b, Throwable t) { return 0; } }",
}
jar = framework() if shutil.which("javac") and shutil.which("java") else print("SKIP Android 8.0's own FocusFinder: no javac")
if jar:
    with tempfile.TemporaryDirectory() as tmp:
        t = Path(tmp); (t / "out").mkdir()
        for n, s in STUBS.items(): (t / f"{n}.java").write_text(s, encoding="utf-8")
        shutil.copy(ROOT / "tests/FocusLoopRun.java.txt", t / "FocusLoopRun.java")
        r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-proc:none", "-cp", str(jar), "-d", str(t / "out"), *[str(t / f"{n}.java") for n in STUBS],
                            str(H / "FocusLoop.java"), str(H / "FocusGuard.java"), str(t / "FocusLoopRun.java")], capture_output=True, text=True)
        check("the guard and its cases compile against Android 8.0", r.returncode == 0, r.stderr[-1500:])
        later = CACHE / "android-all-9-robolectric-4913185-2.jar"
        runs = [("8.0", jar, 26), ("off", jar, 27)] + ([("later", later, 28)] if later.is_file() else [])
        for what, j, sdk in runs if r.returncode == 0 else []:
            o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", f"-Dsdk={sdk}", "-cp", f"{t / 'out'}{os.pathsep}{j}", "sa.urtv.home.FocusLoopRun", what], capture_output=True, text=True, timeout=300)
            for line in o.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")): print(line); failed += line.startswith("FAIL ")
            check(f"every case ran ({what})", "ALL PASS" in o.stdout, (o.stdout + o.stderr)[-800:])

# ---- one guard, both apps
for f in ("FocusLoop.java", "FocusGuard.java"):
    check(f"{f} is the same file in both apps", read(H / f).split("\n", 1)[1] == read(A / f).split("\n", 1)[1])
check("only Android 8.0 (API 26) has the guard", "ON = Build.VERSION.SDK_INT == Build.VERSION_CODES.O;" in read(H / "FocusGuard.java"))
check("every activity of the home has it from the process's start", "FocusGuard.start(this);" in read(H / "HomeApp.java") and 'android:name=".HomeApp"' in read(ROOT / "android/launcher/src/main/AndroidManifest.xml"))
check("every activity of the screensaver app too", "FocusGuard.start(this);" in read(A / "SaverApp.java") and 'android:name=".SaverApp"' in read(ROOT / "android/app/src/main/AndroidManifest.xml"))
main_src = [p for m in ("launcher", "app") for p in sorted((ROOT / f"android/{m}/src/main/java").rglob("*.java"))]
bare, forward, setcb = [], [], []
for p in main_src:
    s = code(p)
    if p.name == "FocusGuard.java": continue
    for m in re.finditer(r"new (?:android\.app\.)?(Dialog|AlertDialog\.Builder|(?:Date|Time)PickerDialog|ProgressDialog)\(|new (?:android\.widget\.)?(PopupWindow|PopupMenu|ListPopupWindow)\(", s):
        line = s[s.rfind("\n", 0, m.start()) + 1:s.find("\n", m.end())]
        if "FocusGuard.dialog(" in line or "FocusGuard.box(" in line: continue
        if m.group(2) == "PopupWindow" and "new PopupWindow(root," in line and "FrameLayout root = FocusGuard.frame(" in s: continue
        v = re.match(r"\s*(\w+) = new AlertDialog\.Builder\(", line)   # made here, shown later
        if v and s.count(f"FocusGuard.dialog({v.group(1)}).show();") == 1 and f"{v.group(1)}.show();" not in s: continue
        bare.append(f"{p.name}: {line.strip()[:90]}")
    if "setNextFocusForwardId" in s and p.name != "FocusLoop.java": forward.append(p.name)
    if re.search(r"getWindow\(\)\.setCallback\(", s): setcb.append(p.name)
check("every dialog and popup of both apps goes through FocusGuard (dialog, box or frame)", not bare, bare)
check("the screensaver app's builder does it for all its dialogs", "AlertDialog d = FocusGuard.dialog(super.create());" in read(A / "WordsBuilder.java"))
check("nothing takes a window's callback away from the guard", not setcb, setcb)
check("no TAB chain of ours (its way back is searched by another method, which the guard does not walk)", not forward, forward)
others = [str(p.relative_to(ROOT)) for m in ("extras", "rescue") for p in (ROOT / f"android/{m}/src").rglob("*.java") if "setNextFocus" in read(p)]
xml = [str(p.relative_to(ROOT)) for p in (ROOT / "android").glob("*/src/**/res/**/*.xml") if "nextFocus" in read(p)]
check("the add-on and the rescue app, which have no guard, wire no focus; nor does any layout file", not others and not xml, others + xml)
check("the phone's arrows go straight to the screen, so they ask the guard themselves", re.search(r"FocusGuard\.key\([^\n]*\n\s*a\.dispatchKeyEvent\(new KeyEvent\(t, t, KeyEvent\.ACTION_DOWN", read(H / "phone/PhoneActions.java")) is not None)

# ---- the causes on the home («كنبة»'s closed row keeps one button, PillBar.anchor: stays() says that one)
main, card, bar = read(H / "MainActivity.java"), read(H / "HomeCard.java"), read(H / "PillBar.java")
up = main[main.index("    private View upPill() {"):]; up = up[:up.index("\n    }\n")]
check("▲ from below is never a button that closes: «مركز التحكم», else one that stays, else no button by name",
      "if (onTopRow(centerPill)) return centerPill;" in up and "if (onTopRow(p) && pillBar.stays(p)) return p;" in up and "return pillRow;" in up and "pills.get(" not in up
      and "        if (couch == null) return mains.contains(v);\n        View a = anchor();\n        return v == a || a != only && mains.contains(v);" in bar and "pillRow.setId(" not in main and "right.setId(" not in main)
first = [l.strip() for l in main.split("\n") if re.search(r"setNextFocus\w+Id\([^;]*pills\.get\(0\)|= pills\.get\(0\)\.getId\(\)", l)]
check("the first button (closed as a rule) is a way only from its neighbour «يُتلى الآن», where the row is open", len(first) == 1 and first[0].startswith("nowCard.setNextFocusLeftId("), first)
check("with every button hidden the row is empty: nothing asks an empty list for its first button (the home crashed)",
      "nowCard.setNextFocusLeftId(pills.isEmpty() ? View.NO_ID : pills.get(0).getId());" in main
      and all("isEmpty()" in l or "isEmpty()" in p for p, l in zip([""] + main.split("\n"), main.split("\n")) if re.search(r"(?<!\w)pills\.get\(0\)", l)), [l.strip()[:120] for l in main.split("\n") if "pills.get(0)" in l and "isEmpty()" not in l])
check("a card's ▲ is the button it came from only when that one stays", "pillBar.stays(v)) for (View card : homeCard.targets()) card.setNextFocusUpId(v.getId());" in main)
ref = card[card.index("    void refresh() {"):]; ref = ref[:ref.index("\n    }\n")]
check("the cards come on a later turn than onResume's wiring: the home is told, and wires the new ones (they had no ▲ of their own)",
      inorder(ref, "final WebView before = web;", "applyUrl(want);", "if (web != before) live.changed();") and "@Override public void changed() { if (!isDestroyed()) wireFocus(); }" in main)
clean = main[main.index("    private void applyClean() {"):]; clean = clean[:clean.index("\n    }\n")]
check("«الوضع البسيط» hides buttons: the ways are wired again as it comes on", inorder(clean, "boolean wire = pillBar != null && (pillBar.getVisibility() !=", "pillBar.setVisibility(", "if (wire) wireFocus();"))
sys.exit(1 if failed else 0)
