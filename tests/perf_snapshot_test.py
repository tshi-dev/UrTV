#!/usr/bin/env python3
"""4.4 speed 1: leaving the home makes its cold-start picture again only when the last good one is of another home or 10 minutes old: the pictures
made are counted (SnapFresh, no Android), then the wiring: every thing the picture shows is in its word.   python3 tests/perf_snapshot_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

read = lambda n: (H / n).read_text(encoding="utf-8")
main, snap, cfg = read("MainActivity.java"), read("HomeSnapshot.java"), read("ConfigSnapshot.java")
state = main.split("private String snapState() {")[1].split("\n    }\n")[0]
check("the word holds the look, light, size and language, this screen, the favourites as built, the photo, the cards' page, the settings, kids mode, the clean home",
      all(x in state for x in ("HomeSnapshot.key(", "identityHashCode(this)", "appsShownGen", "wallShownKey", "homeCard.shownUrl()", "lastCfg.fragment", "lastCfg.values()", "cleanShown", ".kids")), state)
values = cfg.split("String values() {")[1].split("\n    }\n")[0]
fields = ("appearance look tweaks pagesDark matchApp greetingOn adhanBarOn listenPillOn updateBellOn watchNextOn favBar pillsHidden homeLayout scenePacks sceneStay sceneByTime "
          "sceneByWeather homeBg homeClock appsStyle greetingName cityChosen glassSize glassRows appsAlign uiSmooth").split()
check("values(): every setting the home is drawn from", all(f in values for f in fields), [f for f in fields if f not in values])
check("onPause asks before it copies; the idle picture is always made", "&& !HomeSnapshot.fresh(snapState())) HomeSnapshot.capture(this" in main and main.count("HomeSnapshot.fresh(") == 1)
check("kept only after the file was written; a wipe forgets it, and one written after a wipe goes", "if (save(app, full, key) && !FRESH.kept(state, at, wipes)) clear(app);" in snap
      and "FRESH.forget();" in snap.split("static void clear(Context c) {")[1][:60])
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
want = {"nine-leaves-in-nine-minutes": 1, "ten-minutes-old": 1, "another-look-at-once": 1, "the-first-look-again": 1, "wiped": 1, "two-failures-then-one-good": 3, "written-after-a-wipe": 0}
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "SnapFresh.java"), str(ROOT / "tests/PerfSnapRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfSnapRun"], check=True, capture_output=True, text=True).stdout.split()
got = {k: int(v) for k, v in zip(out[::2], out[1::2])}
for k, v in want.items(): check(f"pictures made, {k}: {v}", got.get(k) == v, got.get(k))
sys.exit(1 if failed else 0)
