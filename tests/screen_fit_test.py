#!/usr/bin/env python3
"""4.4: a 1080p TV that comes back from every restart at density 640 left our screens 480 x 270 dp, everything on top of each other. ScreenFit: a short
side under 480 dp gets the density that makes it 540 dp, and 480 dp and above change nothing. Then the wiring: every screen of ours, the screensaver,
the rescue app and each web view go through it; the home compares the TV's own numbers with the TV's own. The page's side: screen_fit_page.test.mjs.
Run: python3 tests/screen_fit_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP, HOME, RESCUE = (ROOT / "android" / p for p in ("app/src/main/java/sa/urtv/screensaver", "launcher/src/main/java/sa/urtv/home", "rescue/src/main/java/sa/urtv/home/setup"))
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return p.read_text(encoding="utf-8")

home = text(HOME / "ScreenFit.java")
check("the screensaver's ScreenFit is the home's", text(APP / "ScreenFit.java") == home.replace("package sa.urtv.home;", "package sa.urtv.screensaver;", 1))
check("the rescue app takes the home's", "'ScreenFit.java'" in text(ROOT / "android/rescue/build.gradle"))
for d in (HOME, APP):
    check(f"{d.name}: S.wrap fits the screen, then the language", "base = ScreenFit.fit(base);" in text(d / "S.java").split("static Context wrap(")[1].split("if (!en())")[0])

# every Activity and the dream: its own attachBaseContext, or its parent's
srcs = {p.stem + "@" + str(p.parent): text(p) for d in (APP, HOME, RESCUE) for p in d.rglob("*.java")}
kinds = {}
for key, s in srcs.items():
    m = re.search(r"\bclass (\w+) extends (\w+)", s)
    if m and m[1] == key.split("@")[0]: kinds[key] = m[2]
def screen(key, seen=0):
    up = kinds.get(key)
    if up in ("Activity", "DreamService"): return True
    return seen < 5 and any(screen(k, seen + 1) for k in kinds if k.split("@") == [up, key.split("@")[1]])
def fitted(key):
    m = re.search(r"void attachBaseContext\([^\n]*\}[^\n]*\n|void attachBaseContext\(.*?\n    \}\n", srcs[key], re.S)   # on one line, or to its own end
    if m: return any(w in m[0] for w in ("S.wrap(b", "S.box(b", "ScreenFit.fit(b", "ScreenFit.box(b")), m[0]
    return any(fitted(k)[0] for k in kinds if k.split("@") == [kinds.get(key), key.split("@")[1]]), "none"
all_ = [k for k in kinds if screen(k)]
bad = [k.split("@")[0] for k in all_ if not fitted(k)[0] and not k.startswith("DoorActivity@")]   # DoorActivity draws nothing
check(f"each of the {len(all_)} screens has a fitted context", len(all_) > 60 and not bad, bad)
raw = [k.split("@")[0] for k in all_ if "base.createConfigurationContext" in srcs[k] or "base.getResources()" in srcs[k]]
check("none makes its Arabic context from the TV's own again", not raw, raw)
# R-753: a page that is one wide box is as large on a TV that says a low density; the home, the players and the pages with a web view keep the TV's own
boxes = {k for k in all_ if re.search(r"\b(Box\.make|Wide\.(page|big|box|column)|WideBox\.question)\b", srcs[k])}
small = sorted(k.split("@")[0] for k in boxes if not re.search(r"(S|ScreenFit)\.box\(b", srcs[k]))
check(f"each of the {len(boxes)} box pages is fitted both ways", len(boxes) >= 20 and not small, small)
# R-761: every other page that counts in dp too (its words were half the size on such a TV): who is not, and why
def boxed(key):
    return bool(re.search(r"(S|ScreenFit)\.box\(b", srcs[key])) if "attachBaseContext(" in srcs[key] else any(boxed(k) for k in kinds if k.split("@") == [kinds.get(key), key.split("@")[1]])
def game(key): return any(k.split("@")[0] == "GameActivity" or game(k) for k in kinds if k.split("@") == [kinds.get(key), key.split("@")[1]])
OWN = {"MainActivity": "the home and the screensaver", "ScreenDream": "the screensaver", "DoorActivity": "draws nothing", "MiniPage": "counts in px of the 1920 x 1080 picture", "MatchesActivity": "a web view",
    "SettingsActivity": "a web view, its words by TextScale", "AppearanceActivity": "its words by TextScale", "GameActivity": "counts in px of the picture", "QuizGamesActivity": "the same", "PlayPickActivity": "the same", "TakkaActivity": "the same", "SupportActivity": "the same", "NumbersActivity": "the same", "ZadhmActivity": "the same", "LookPanelActivity": "counts in px of the screen", "WatchTimeActivity": "the same, its words by the TV's own text size (WatchChip.Ui)", "BlackScreenActivity": "black"}
def why(key): n = key.split("@")[0]; return n in OWN and not (n == "MainActivity" and key.endswith("tilawah")) or game(key) or any(why(k) for k in kinds if k.split("@") == [kinds.get(key), key.split("@")[1]])
left = sorted(k.split("@")[0] for k in all_ if not boxed(k) and not why(k))
check("every page that counts in dp is fitted both ways", not left, left)
narrow = [(k.split("@")[0], l.strip()) for k, s in srcs.items() for l in s.split("\n") if re.search(r"widthPixels - dp\(\d+\), dp\((9|1\d)\d\d\)", l)]
check("no page of the screensaver stops at a number of dp only", not narrow and "S.box(b)" in text(HOME / "SuggestedAppsActivity.java"), narrow)
wrong = sorted(k.split("@")[0] for k in all_ if re.search(r"(S|ScreenFit)\.box\(b", srcs[k]) and ".loadUrl(" in srcs[k])
check("no page with a web view is (its page counts in the TV's own density)", not wrong, wrong)
check("S.box: the box's fit, then the language as everywhere", "public static Context box(Context base) { return wrap(ScreenFit.box(base)); }" in text(HOME / "S.java"))
check("a box over the home on such a TV: at least 80 % of the screen", "Math.round(sw * 0.8f)" in text(HOME / "Box.java") and "Math.round(screenW * 0.8f)" in text(APP / "DialogFit.java"))
loads = [(k.split("@")[0], l.strip()) for k, s in srcs.items() for l in s.split("\n") if ".loadUrl(" in l]
check(f"each web view's page is told ({len(loads)})", len(loads) >= 5 and all("ScreenFit.page(" in l for _, l in loads), loads)
main = text(HOME / "MainActivity.java")
at = main.split("void attachBaseContext(")[1].split("\n    }\n")[0]
check("the home keeps the TV's own size and density, before the fit", at.index("b.getResources().getConfiguration()") < at.index("S.wrap(b)") and at.count("= tv.") == 3)

if not shutil.which("javac"):
    print("SKIP screen fit: no javac here"); sys.exit(1 if failed else 0)
STUBS = {"android/content/Context.java": "package android.content; public class Context { public static final String WINDOW_SERVICE = \"\"; public android.content.res.Resources getResources() { return null; } public Object getSystemService(String s) { return null; } public Context createConfigurationContext(android.content.res.Configuration c) { return null; } public Context getApplicationContext() { return null; } }",
    "android/content/res/Configuration.java": "package android.content.res; public class Configuration { public int densityDpi, screenWidthDp, screenHeightDp, smallestScreenWidthDp, screenLayout; public float fontScale; public static final int SCREENLAYOUT_SIZE_MASK = 15, SCREENLAYOUT_SIZE_LARGE = 3; public Configuration(Configuration c) { } }",
    "android/content/res/Resources.java": "package android.content.res; public class Resources { public Configuration getConfiguration() { return null; } public android.util.DisplayMetrics getDisplayMetrics() { return null; } }",
    "android/util/DisplayMetrics.java": "package android.util; public class DisplayMetrics { public int widthPixels, heightPixels; public float density; }",
    "android/graphics/Point.java": "package android.graphics; public class Point { public int x, y; public void set(int a, int b) { } }",
    "android/view/WindowManager.java": "package android.view; public interface WindowManager { Display getDefaultDisplay(); }",
    "android/view/Display.java": "package android.view; public class Display { public void getRealSize(android.graphics.Point p) { } }",
    "android/webkit/WebSettings.java": "package android.webkit; public class WebSettings { public void setUseWideViewPort(boolean b) { } public void setTextZoom(int z) { } }",
    "android/webkit/WebView.java": "package android.webkit; public class WebView { public WebSettings getSettings() { return null; } public android.content.Context getContext() { return null; } public android.content.res.Resources getResources() { return null; } }"}
# (w, h, the TV's density) -> the density, width and height in dp our screens get
CASES = {
    (1920, 1080, 640): "320 960 540", (1280, 720, 320): "213 961 540", (3840, 2160, 1280): "640 960 540", (1920, 1080, 480): "320 960 540", (1280, 720, 241): "213",
    (1920, 1080, 320): "320 960 540", (1280, 720, 213): "213 961 540", (1280, 720, 240): "240 853 480", (1280, 720, 160): "160 1280 720", (3840, 2160, 640): "640 960 540",
    (3840, 2160, 320): "320 1920 1080", (1920, 1080, 240): "240 1280 720", (1920, 1080, 360): "360 853 480", (1080, 1920, 640): "320 540 960", (0, 0, 320): "320", (1920, 1080, 0): None}
# the same for a page that is one wide box: only the density
BOXES = {(1920, 1080, 320): 320, (1920, 1080, 240): 320, (1920, 1080, 213): 320, (1920, 1080, 160): 320, (1280, 720, 160): 213, (1280, 720, 213): 213, (1280, 720, 240): 240, (3840, 2160, 640): 640,
    (3840, 2160, 480): 640, (3840, 2160, 320): 640, (1920, 1080, 640): 320, (1920, 1080, 360): 360, (1920, 1080, 288): 288, (1366, 768, 160): 227, (0, 0, 320): 320, (1920, 1080, 0): 0}
with tempfile.TemporaryDirectory() as tmp:
    t = Path(tmp)
    for n, s in STUBS.items(): (t / n).parent.mkdir(parents=True, exist_ok=True); (t / n).write_text(s)
    r = subprocess.run(["javac", "-nowarn", "-d", tmp, "-sourcepath", tmp, str(HOME / "ScreenFit.java"), str(ROOT / "tests/ScreenFitRun.java")], capture_output=True, text=True)
    check("ScreenFit compiles on a plain JVM", r.returncode == 0, r.stderr[-800:])
    if r.returncode == 0:
        c = [k for k, v in CASES.items() if v]
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ScreenFitRun"] + [",".join(map(str, k)) for k in c], capture_output=True, text=True).stdout.strip().split("\n")
        for k, got in zip(c, out):
            check(f"{k[0]}x{k[1]} at {k[2]}: {CASES[k]}", (got + " ").startswith(CASES[k] + " "), got)
            if k in BOXES: check(f"a box page, {k[0]}x{k[1]} at {k[2]}: {BOXES[k]}", got.split()[-1] == str(BOXES[k]), got)
        rest = [k for k in BOXES if k not in c and k[2]]
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ScreenFitRun"] + [",".join(map(str, k)) for k in rest], capture_output=True, text=True).stdout.strip().split("\n")
        for k, got in zip(rest, out): check(f"a box page, {k[0]}x{k[1]} at {k[2]}: {BOXES[k]}", got.split()[-1] == str(BOXES[k]), got)
        # R-1476: letters at 2.0 (adb, a new Android) drew the home's words over each other; 1.5, the largest a TV offers itself, stands
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ScreenFitRun", "letters", "0.85", "1.0", "1.3", "1.5", "1.51", "2.0", "3.0"], capture_output=True, text=True).stdout.split()
        check("our letters follow the TV's up to 1.5, and no further", out == ["0.85", "1.0", "1.3", "1.5", "1.5", "1.5", "1.5"], out)
at = home.split("private static Context at(")[1].split("\n    }\n")[0]
check("…on every page of ours, at a usual density too; nothing is made when both are the TV's own", "if (d == now.densityDpi && letters == now.fontScale) return base;" in at and at.index("cfg.fontScale = letters;") < at.index("if (d == now.densityDpi) return base.createConfigurationContext(cfg);"))
sys.exit(1 if failed else 0)
