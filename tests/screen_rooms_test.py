#!/usr/bin/env python3
"""4.4 «شاشتك»: one place for the home and the screensaver (ScreenRooms, ScreenPage). No row of the settings is lost: every row of the sections «شاشتك» and «شاشة التوقف» stands
in a room, by its own key, with the action SettingsActivity gives it; the search finds every one, and it, a link and the page of what is new land on it; the arrows never get stuck
(ScreenRooms.next walked for real, tests/ScreenRoomsRun.java).   python3 tests/screen_rooms_test.py   (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda n: (APP / n).read_text(encoding="utf-8")
fails = 0


def check(name, ok, extra=""):
    global fails
    fails += not ok
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {extra}"))


if not shutil.which("javac"):
    print("SKIP screen rooms: no javac here")
    sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(APP / f) for f in ("ScreenRooms.java", "SettingsHub.java", "FocusKey.java")), str(ROOT / "tests/ScreenRoomsRun.java")], check=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.ScreenRoomsRun"], check=True, capture_output=True).stdout.decode("utf-8")
lines = [x.split("\t") for x in out.split("\n") if x]
rows = [x[1:] for x in lines if x[0] == "row"]
find = {x[1]: x[2:] for x in lines if x[0] == "find"}
walk = next(x for x in lines if x[0] == "walk")

check("two rooms of six rows, in the order and with the names the owner approved",
      [r[2] for r in rows if r[0] == "home"] == ["الشكل", "الخلفية", "الساعة", "البطاقات", "التطبيقات", "الألوان"]
      and [r[2] for r in rows if r[0] == "saver"] == ["التصميم", "الصور", "الساعة", "الآية والحديث", "حول الساعة", "متى تبدأ"], [r[2] for r in rows])
theirs = {k: v for k, v in find.items() if v[0] in ("look", "saver")}
check("no old row was lost: every row of the look's and the screensaver's sections has its place in a room", len(theirs) >= 50 and all(v[1] != "-" for v in theirs.values()),
      [k for k, v in theirs.items() if v[1] == "-"])
check("a row of a section is found in that section's own room (a search, an old link)", all(v[1].startswith("saver/" if v[0] == "saver" else "home/") for k, v in theirs.items() if k not in ("تعتيم الليل",)),
      [(k, v) for k, v in theirs.items() if not v[1].startswith("saver/" if v[0] == "saver" else "home/")])
check("the search finds every row of the settings by its name (but its own)", [k for k, v in find.items() if v[2] != "true"] == ["بحث في الإعدادات"], [k for k, v in find.items() if v[2] != "true"])
used = [k for r in rows for k in [r[3], *r[4].split("|"), *r[5].split("|")] if k]
check("every row a room names is a row of the settings (no stale name)", all(k in find for k in used), [k for k in used if k not in find])
inroom = {room: [k for r in rows if r[0] == room for k in [r[3], *r[4].split("|"), *r[5].split("|")] if k and k != "الألوان والإضاءة"] for room in ("home", "saver")}
check("no row stands twice in one room", all(len(v) == len(set(v)) for v in inroom.values()), {r: [k for k in v if v.count(k) > 1] for r, v in inroom.items()})
check("the arrows: every place answers every key with a real place, none leaves the page, every picture and row is reached, Back always gets out", int(walk[1]) > 100000 and not (walk[2:] and walk[2]), walk)
print(f"\n{fails} failed" if fails else "\nall passed")
sys.exit(bool(fails))
