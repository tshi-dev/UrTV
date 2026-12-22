#!/usr/bin/env python3
"""4.4 «كنبة» (docs/design/LAYOUT.md §10; seen in the betas: the mountain left the clock now and then, and the digits flickered): the photo, the digits and the
mountain are one finished picture. The real CouchShow under 250 random events (a minute, another scene, other packs, an app opened and closed, files that
do not open), 50 times over on each memory tier: after every step the picture on the screen is whole.

    python3 tests/couch_show_test.py      (needs javac)"""
import subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, str(HOME / "CouchShow.java"), str(HOME / "ScenePlan.java"), str(ROOT / "tests/CouchShowRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.CouchShowRun"], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
for r in rows:
    if r[0] in ("none", "one", "gone"): continue
    tier, mode, bad, late, shows, minutes, row, first = r
    files = ("every file opens", "one file in five does not open", "one scene never opens, one file in five neither")[int(mode)]
    check(f"{tier}, {files}: 12500 events, the picture whole after each ({shows} scenes, {minutes} minutes)", bad == "0" and int(shows) > 200 and int(minutes) > 200, first)
    if mode == "0": check(f"{tier}: when the work is done the clock says the minute of now", late == "0", late)
    if mode == "2": check(f"{tier}: a scene that does not open is tried twice, then another one has its turn", 1 <= int(row) <= 4, row)
n = next(r for r in rows if r[0] == "none")
check("no scene opens at all: the home's own photos (with the clock in front), each scene tried twice, and another look later", n[1:] == ["true", "4", "true"], n)
for r in rows:
    if r[0] == "one": check("one scene alone that does not open: tried again " + ("after its stay", "after an app was in front", "when another stay was chosen meanwhile")[int(r[1])] + ", shown when it opens, then no timer", r[2:] == ["true"] * 4, r)
    if r[0] == "gone": check("a scene that was let go has no clock to make any more; the next start brings one again", r[1:] == ["true", "true"], r)
check("all of those ran", sum(r[0] in ("one", "gone") for r in rows) == 4)
stage = (HOME / "CouchStage.java").read_text(encoding="utf-8")
trim = stage[stage.index("void trim()"):stage.index("void shutdown()")]
check("the system asks for memory: only the picture that is not on the screen is let go", "slots[1 - front]" in trim and "s.getVisibility() != VISIBLE" in trim and "slots[front]" not in trim)
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
check("the home passes that request on", "couch.stage.trim()" in main)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
