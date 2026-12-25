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
    if r[0] in ("none", "one", "gone", "once", "hold", "hand"): continue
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
h = next(r for r in rows if r[0] == "hold")
check("«الوضع البسيط» without «تبديل المنظر»: one scene stays, its clock goes on, turns come back with a stay; a scene that did not open is still tried again", h[1:] == ["true"] * 3, h)
q = next((r for r in rows if r[0] == "hand"), [])
check("R-775: a scene never changes under a walking hand: the change comes three quiet seconds after the last key, then the turns go on", q[1:] == ["true"] * 3, q)
door = (HOME / "MainActivity.java").read_text(encoding="utf-8").split("public boolean dispatchKeyEvent(KeyEvent e) {")[1]
check("R-775: every key on the home is told to the scenes at the door, before any page answers it",
      0 < door.index("CouchStage.keyAt = e.getEventTime();") < door.index("return dispatchKey(e)"), door[:300])
check("all of those ran", sum(r[0] in ("one", "gone") for r in rows) == 4)
stage = (HOME / "CouchStage.java").read_text(encoding="utf-8")
once = next(r for r in rows if r[0] == "once")
again = stage[stage.index("private void wallAgain()"):stage.index("void keepForSettings()")]
check("over the home's own photos one clock is made for each minute, however often the minute is said; an answer for a photo that has gone is dropped",
      once[1] == "truefalsetruetruefalsetrue" and again.index("if (!minute.ask(of, t)) return;") < again.index("off(() ->") and "wall != of) return;" in again, once)
cut = stage[stage.index("if (p.depth.cut != null) {"):stage.index("p.pale = s.dark;")]
check("no memory for the mountain's cut-out: the scene is skipped, the home goes on", cut.index("try (") < cut.index("extractAlpha()") < cut.index("catch (IOException | RuntimeException | OutOfMemoryError e)") < cut.index('return miss(s, "cut-out")'))
trim = stage[stage.index("void trim()"):stage.index("void shutdown()")]
check("the system asks for memory: only the picture that is not on the screen is let go", "slots[1 - front]" in trim and "s.getVisibility() != VISIBLE" in trim and "slots[front]" not in trim)
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
tick = main[main.index("private boolean couchTick("):main.index("private boolean[] sceneMood(")]
come = tick[tick.index("if (sceneHome != null) {"):tick.index("if (photoGlass != null)")]
check("from the other looks' scenes to this look: the last picture stays as a photo, and with the home's own photos the next one is asked for at once",
      come.index("sceneHome.picture()") < come.index("sceneHome.shutdown()") < come.index("scenesOn = false;") < come.index("photoStays(last);") < come.index('if (!"scenes".equals(cfg.homeBg)) nextWallpaper();'))
left = main[main.index("private void ownLeave("):main.index("private void tvEnter(")]   # «كنبة» and «tvOS» (§11) leave the same way, one to the other too
check("and back the same, and between «كنبة» and «tvOS»", left.index("stage().picture()") < left.index("couch.shutdown()") < left.index("tvLeave()") < left.index("photoStays(last);") < left.index("else if (!photo) nextWallpaper();") and "sceneHome.stand(sceneFrom)" in main
      and tick.index("if (couch != null && (wantTv || moved) || tv != null && want) { ownLeave(cfg);") < tick.index("tvEnter()") and "} else ownLeave(cfg);" in tick)
check("the home passes that request on", "if (stage() != null) stage().trim();" in main)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
