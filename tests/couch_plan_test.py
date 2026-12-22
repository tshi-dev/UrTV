#!/usr/bin/env python3
"""4.4 the look «كنبة» (docs/design/LAYOUT.md §10): its numbers are the four approved pictures' own, and what the home draws keeps to them.

    python3 tests/couch_plan_test.py      (CouchPlan and CouchDepth run on a JVM: needs javac)"""
import subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "android/launcher/src/main"
HOME = MAIN / "java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(HOME / f) for f in ("CouchPlan.java", "CouchDepth.java", "ScenePlan.java")), str(ROOT / "tests/CouchPlanRun.java")], check=True)
    out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CouchPlanRun", str(MAIN / "assets/scenes/couch-clock.tsv")], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]

SIDE, WIDTH, ICON, PAD = 186, 1548, 112, 28
for icons, cards, left, width, gap in (map(int, r) for r in get("tray")):
    own = icons * ICON + (icons - 1) * gap + 2 * PAD
    ok = left >= SIDE and left * 2 + width == 1920 and width <= WIDTH and gap >= 26 and (own <= width or gap == 26 and width == WIDTH)
    if cards >= 2: ok = ok and (left, width) == (SIDE, WIDTH)
    elif own <= WIDTH: ok = ok and own == width
    if not ok: check(f"the tray of {icons} icons over {cards} cards", False, (left, width, gap))
check("the tray: the row's two edges with two or three cards, round its icons with one or none, more than eleven icons scroll", not failed)
full = next(r for r in get("tray") if r[0] == "11" and r[1] == "3")
check("eleven icons are the approved tray exactly (186, 1548 wide, 26 between)", full[2:] == ["186", "1548", "26"], full)

cards = [tuple(map(int, r)) for r in get("card")]
for n in (1, 2, 3):
    for rtl in (0, 1):
        row = sorted((x, w) for k, d, i, x, w in cards if k == n and d == rtl)
        gaps = [b[0] - a[0] - a[1] for a, b in zip(row, row[1:])]
        edges = (row[0][0], row[-1][0] + row[-1][1])
        check(f"{n} card(s), {'Arabic' if rtl else 'English'}: 28 between, {'the edges of the tray' if n > 1 else 'one card of the three in the middle'}",
              all(27 <= g <= 29 for g in gaps) and (abs(edges[0] - SIDE) <= 1 and edges[1] == SIDE + WIDTH if n > 1 else abs(edges[0] + edges[1] - 1920) <= 1 and row[0][1] == 497), (row, edges))
first = [x for k, d, i, x, w in cards if k == 3 and i == 0]
check("the first card stands at the start side: the right in Arabic, the left in English", first[0] < 300 and first[1] > 1200, first)
check("three cards at most, the notice in the last place", [r[1:] for r in get("page")] == [["0", "0"], ["1", "1"], ["2", "2"], ["3", "2"], ["3", "2"], ["3", "2"]], get("page"))

tops = {int(r[0]): int(r[1]) for r in get("top")}
check("the digits' top: 137, higher for a mountain, never under 112; a scenery that covers more than a fifth even there: the clock in front (-1)",
      tops == {1080: 137, 440: 137, 365: 134, 349: 118, 330: -1, 180: -1}, tops)
f = {(r[0], r[1]): r[2:] for r in get("fill")}
check("the glass: the approved tints (cards .5, tray .46), light glass in the light mode, a weak TV's flat tint stronger", f[("0", "0")][0] == "8014101e" and f[("1", "0")][0] == "7514101e"
      and f[("0", "1")][0].endswith("ffffff") and all(int(v[1][:2], 16) > int(v[0][:2], 16) for v in f.values()), f)
check("the shade over the photo: the top .38 and the bottom .78 of the scene's own dark, nothing in the middle", get("shade")[0] == ["6114101e", "14101e", "14101e", "c714101e"], get("shade"))
d = get("depth")
check("the clock's table is read; another photo under the same name: the clock in front, no cut-out", d[0][2:] == ["118", "night-cut.webp", str(0x120e1c)] and d[1][2:] == ["137", "null", "-1"], d)
check("a broken line of the table is left out, never a crash", get("bad")[0] == ["0", "0"], get("bad"))

# ---- the wiring, in the source
r = lambda n: (HOME / n).read_text(encoding="utf-8")
stage, clock, glass, main, page = r("CouchStage.java"), r("CouchClock.java"), r("CouchGlass.java"), r("MainActivity.java"), r("CouchHome.java")
make = stage[stage.index("public CouchShow.Shot make("):stage.index("private static CouchShow.Shot miss(")]
check("the mountain is cut out of the clock's own bitmap (DST_OUT), no view of its own; no cut-out read: no scene", "PorterDuff.Mode.DST_OUT" in clock and 'return miss(s, "cut-out")' in make and "ImageView mask" not in stage)
check("the weak TV has the mountain too: the tier decides the photo's size alone", make.count("tier") == 2 and "decodeWidth(tier, w), tier != ScenePlan.NORMAL" in make, make.count("tier"))
draw = clock[clock.index("protected void onDraw"):]
check("the finished bitmap is copied to the screen pixel for pixel: no scale, no text on the GPU", "c.drawBitmap(art.bm, art.left, art.top, copy)" in draw and "drawText" not in clock and "scale(" not in draw)
check("the digits are drawn off the UI thread only", main.count("CouchClock.draw(") == 0 and page.count("CouchClock.draw(") == 0 and stage.count("CouchClock.draw(") == 1 and "io.execute" in stage)
check("the blur is made once a scene (bake), never in a draw", glass.count("GlassStyle.blur(") == 1 and "blur(" not in glass[glass.index("final class Pane"):])
check("the focus on the tray does not dim the scene", "fadeGlow(1f);" in main[main.index("private void couchFocus("):main.index("private GradientDrawable couchRing(")])
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
