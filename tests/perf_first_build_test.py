#!/usr/bin/env python3
"""4.4 speed 2: a cold start builds the apps row once, whatever its way, its glass size, the light and the layout; a setting changed since the last
start still builds it again. The home's own lines (firstLook, updateClock's part about the row) are run and the builds counted.   python3 tests/perf_first_build_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

read = lambda n: (H / n).read_text(encoding="utf-8")
main, cfg = read("MainActivity.java"), read("ConfigSnapshot.java")
def body(s, sig):
    i = s.index(sig); return s[i:s.index("\n    }\n", i) + 7]
create = body(main, "protected void onCreate(Bundle b)")
check("onCreate: the kept look first, then one build", create.count("buildApps();") == 1 and "firstLook();\n        buildApps();" in create)
first = body(main, "private void firstLook()")
check("firstLook never asks the screensaver", "ConfigSnapshot.read" not in first and "getContentResolver" not in first)
load = body(main, "private List<App> loadApps(")
check("an old load stops at the next app when a newer build was asked", "if (gen != appsGen) return null;" in load and load.index("for (ResolveInfo ri") < load.index("gen != appsGen") < load.index("appOf(ri")
      and "private volatile int appsGen;" in main and "if (all == null) return;" in main)
kept, keep = body(cfg, "private static ConfigSnapshot kept(Context c)"), body(cfg, "private static void keepValues(")
names = re.findall(r'putString\("(\w+)"', keep)
check("every value kept on disk is read back at the next cold start, the glass bar's size, its rows, the alignment and the smooth switch too",
      all(f'"{n}"' in kept for n in names) and {"glass_size", "glass_rows", "apps_align", "ui_smooth"} <= set(names), [n for n in names if f'"{n}"' not in kept])
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
clock = body(main, "private void updateClock(ConfigSnapshot cfg)")
row = clock[clock.index("        String wayNow = "):clock.index("        String cal = ")]
CASES = [("the default home", "tiles,classic,100,1,d", "tiles,classic,100,1,d", 1), ("a light home", "tiles,classic,100,1,l", "tiles,classic,100,1,l", 1),
         ("icons", "icons,classic,100,1,d", "icons,classic,100,1,d", 1), ("«زجاجي» at 80 %, two rows, light", "glass,classic,80,2,l", "glass,classic,80,2,l", 1),
         ("«كنبة» with banners", "banners,couch,100,1,d", "banners,couch,100,1,d", 1),
         ("«كنبة» in light", "glass,couch,100,1,l", "glass,couch,100,1,l", 1),
         ("«tvOS» with icons", "icons,tvos,100,1,d", "icons,tvos,100,1,d", 1), ("«tvOS» in light", "glass,tvos,80,2,l", "glass,tvos,80,2,l", 1),
         ("changed: «tvOS» left", "icons,tvos,100,1,d", "icons,classic,100,1,d", 2), ("changed: «tvOS» chosen", "tiles,classic,100,1,d", "tiles,tvos,100,1,d", 2),
         ("changed: another way", "tiles,classic,100,1,d", "icons,classic,100,1,d", 2), ("changed: another size", "glass,classic,80,2,d", "glass,classic,120,1,d", 2),
         ("changed: the light", "tiles,classic,100,1,d", "tiles,classic,100,1,l", 2), ("changed: «كنبة» left", "tiles,couch,100,1,d", "tiles,classic,100,1,d", 2),
         ("changed: «كنبة» chosen", "tiles,classic,100,1,d", "tiles,couch,100,1,d", 2),
         ("«رَحب» with choices of its own (R-1561)", "icons,couch,100,1,d,,icons=wide;bar=fit;", "icons,couch,100,1,d,,icons=wide;bar=fit;", 1),
         ("changed: the bar's width and the clock of «رَحب»: the same row, laid again", "icons,couch,100,1,d", "icons,couch,100,1,d,,bar=fit;clock=natural;", 1),
         ("changed: the wide icons of «رَحب»", "icons,couch,100,1,d", "icons,couch,100,1,d,,icons=wide;", 2),
         ("the icons calm", "icons,classic,100,1,d,calm", "icons,classic,100,1,d,calm", 1), ("changed: the icons calm", "icons,classic,100,1,d", "icons,classic,100,1,d,calm", 2)]
with tempfile.TemporaryDirectory() as tmp:
    src = (ROOT / "tests/PerfFirstBuildRun.java.txt").read_text(encoding="utf-8").replace("@FIRSTLOOK@", first).replace("@ROW@", row).replace("@OWNWAY@", next(l for l in main.splitlines() if "private String ownWay(" in l))
    (Path(tmp) / "PerfFirstBuildRun.java").write_text(src, encoding="utf-8")
    (Path(tmp) / "S.java").write_text("package sa.urtv.home; final class S { static String n(String s) { return s; } static String t(String s) { return s; } static boolean english() { return false; } }", encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/S.java", str(H / "RoomPlan.java"), str(H / "CouchPlan.java"), str(H / "NightPics.java"), str(H / "FavBar.java"), str(H / "CalmIcon.java"), tmp + "/PerfFirstBuildRun.java"], capture_output=True, text=True)
    check("the home's own lines compile in the counter", r.returncode == 0, r.stderr[-900:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfFirstBuildRun", *[x for c in CASES for x in c[1:3]]], capture_output=True, text=True).stdout.split("\n")
        glass = {"tiles": "tiles"}
        for (name, was, fresh, want), got in zip(CASES, out):
            g = got.split(); way, layout, size, rows, light = fresh.split(",")[:5]
            if layout == "couch": way, light = "icons", "d"   # 4.4: «كنبة» is one glass tray of icons whatever the other looks' way is, and its light mode is its own
            if layout == "tvos": way, light = "squares", "d"   # and «tvOS» one glass tray of the glass bar's squares (R-1494)
            ok = len(g) == 6 and int(g[0]) == want and g[1] == way and g[4] == str(layout == "couch").lower() and g[5] == str(light == "l").lower() and (way != "glass" or (abs(float(g[2]) - int(size) / 100) < .001 and g[3] == rows))
            check(f"{name}: built {want} time(s), and it shows the setting of now", ok, got)
sys.exit(1 if failed else 0)
