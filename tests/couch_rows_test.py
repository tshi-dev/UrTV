#!/usr/bin/env python3
"""R-776, R-777: the rows ▼ brings under «كنبة»'s tray («كمّل المشاهدة» and the apps by kind). On the owner's TV the second one was cut by the screen's foot and
its focused app had no name (it stood under the screen); the cards that had moved up stood on the big clock; the rows began left of the tray.
Now: the focused row is whole with its title and its app's name, nothing at the top is cut either, the clock leaves as the page goes down, one pair of edges.

    python3 tests/couch_rows_test.py      (CouchPlan runs on a JVM: needs javac)"""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda n: (HOME / n).read_text(encoding="utf-8")
main, plan, stage, clock, home = read("MainActivity.java"), read("CouchPlan.java"), read("CouchStage.java"), read("CouchClock.java"), read("CouchHome.java")
fn = lambda src, name: src[src.index(name):].split("\n    }\n")[0] if name in src else ""
num = lambda k: int((re.search(r"\b%s = (\d+)" % k, plan) or [0, 0])[1])

# ---- the page's place for a row, over every size, font, number of cards and of rows
SIDE, GAP = num("SIDE"), num("CELL_GAP")
cases = []
for h in (720, 1080, 2160):
    k = h / 1080
    for font in (1, 1.15, 1.3):
        for cells in range(4, 11):
            for count in range(1, 7):
                for over in ([(576, 802), (870, 1026)], [(870, 1026)], [(160, 400), (420, 660), (680, 800), (870, 1026)]):   # the cards in their row, none, three beside the clock; and the tray
                    title, name = 32 * font, 30 * font
                    card = (1920 - 2 * SIDE - (cells - 1) * GAP) / cells * 9 / 16
                    y, rows = 1080, []
                    for i in range(count):
                        top = y + num("ROW_TOP")
                        foot = top + title + num("ROW_TITLE_GAP") + card
                        y = foot + num("ROW_NAME_GAP") + name
                        rows.append((top, foot, y))
                    px = lambda v: tuple(round(x * k) for x in v)
                    for at in range(count): cases.append((h, [px(o) for o in over], [px(r) for r in rows], at))
line = lambda c: f"{c[0]};{' '.join('%d,%d' % o for o in c[1])};{' '.join('%d,%d,%d' % r for r in c[2])};{c[3]}"


def cut(c, y):
    """what is wrong on the screen with the page at y: the row itself first, then anything cut by the top edge"""
    h, over, rows, at = c
    safe = 54 * h // 1080
    if rows[at][2] > y + h - safe + 2: return "the row's name is under the safe edge"
    if rows[at][0] < y + safe // 3: return "the row's title is cut"
    for top, bottom in over + [r[:2] for r in rows[:at]]:
        if top < y < bottom - 1: return "something is cut at the top"
    return "" if y >= 0 else "over the page's start"


with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "CouchPlan.java"), str(HOME / "NightPics.java"), str(ROOT / "tests/CouchRowsRun.java")], capture_output=True, text=True)
    check("the page's rule compiles alone", r.returncode == 0, r.stderr[:300])
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.CouchRowsRun"], input="\n".join(map(line, cases)), capture_output=True, text=True).stdout.split() if r.returncode == 0 else []
wrong = [(cut(c, int(y)), y, c) for c, y in zip(cases, out) if cut(c, int(y))]
check(f"R-776: the focused row is whole with its title and its app's name, the last one too, and nothing is cut at the top ({len(cases)} cases: 720 to 2160, large letters, 4 to 10 cards, 1 to 6 rows)",
      len(out) == len(cases) and not wrong, (len(out), len(wrong), wrong[:2]))
was = [c for c in cases if c[0] == 1080 and len(c[2]) == 2 and c[3] == 1]
end = lambda c: c[2][-1][1]   # the page ended with its last row's cards
check("the same look at the rule before (the row 42 % down the screen, the page no longer than its rows) finds the fault", was and all(cut(c, min(c[2][1][0] - 454, end(c) - 1080)) for c in was))
back = [(int(a), int(b)) for (c, a), (d, b) in zip(zip(cases, out), list(zip(cases, out))[1:]) if d[3] == c[3] + 1]
check("each ▼ takes the page further down, never back", back and all(b >= a for a, b in back), [x for x in back if x[1] < x[0]][:3])

# ---- the home does it
rows = fn(main, "private boolean scrollToCouchRow(View line)")
for f in ("private void scrollToTvRow(View line)", "private void scrollToKindRow(View line)"):
    b = fn(main, f)
    check(f"{f.split('void ')[1]}: «كنبة»'s own rule before the other looks'", "if (scrollToCouchRow(line)) return;" in b and b.index("if (scrollToCouchRow(line)) return;") < b.index("0.42f"))
check("it asks the plan with what is really laid out: the cards, the tray, every row's title, cards and name", "CouchPlan.rowsY(couch.over(), top, foot, bottom, at, sh())" in rows and "tvRowsBox, kindRowsBox" in rows
      and "cards.at" in fn(home, "int[][] over()") and "CouchPlan.TRAY_BOTTOM + CouchPlan.TRAY_H" in fn(home, "int[][] over()"))
check("the page can go far enough for the last row", "bar(CouchPlan.ROWS_FOOT)" in fn(main, "private void rowsRoom()") and "rowsRoom();" in fn(main, "private void showKindRows()"))
card = fn(main, "private View kindCard(")
check("the focused app's name is under its card, laid out with the row and only shown by the focus", "stage() == null ? null : rowName(app.label)" in card and "if (under != null) under.animate().alpha(has ? 1f : 0f)" in card and "t.setAlpha(0f);" in fn(main, "private TextView rowName("))

first = fn(main, "private void scrollToTvRow(View line)")
check("R-793: «كمّل المشاهدة» built again under the focus: its place is asked for after the layout, once, and only while the focus is still there",
      first.index("if (!line.isLaidOut()) {") < first.index("removeOnGlobalLayoutListener(this);") < first.index("if (!isDestroyed() && line.hasFocus()) scrollToTvRow(line);") < first.index("return;") < first.index("if (scrollToCouchRow(line)) return;"))
again = fn(main, "private void tvRowsAgain()")
check("R-796: it is built again only when its cells change (what it was cut into, not how many favourites there are), and then its pictures are asked for again",
      "tvCells != filmCells()) tvRowsAgain();" in main and "tvCells != dockCards" not in main and main.count("showTvRows(tvShown)") == 1 and again.index("showTvRows(tvShown);") < again.index("loadTvRows();"))

# ---- the clock, and the edges
check("R-777: the page's way down takes the clock with it, its way up brings it back, however the page moves", "couchAway(y);" in fn(main, "private void glideTo(int y)") and "if (!scrollGliding) couchAway(y);" in main
      and "couch.away(y > 0, motionOn() ? Motion.move(this) : 0);" in main and "couchAway(scroll.getScrollY());" in main)
away = fn(stage, "void away(boolean on, long ms)")
check("every clock there is: the scene's, the one that comes after it, the photo's", "{slots[0].clock, slots[1].clock, wallClock}" in away and "if (on == away) return;" in away and "ms <= 0" in away)
check("a fade of the clock makes no picture of the whole screen", "@Override public boolean hasOverlappingRendering() { return false; }" in clock)
check("a home without its clock is never kept as the picture of the home", "|| away ||" in fn(stage, "boolean settled()") and "wallClock.getAlpha() < 1f" in fn(stage, "boolean settled()"))
check("the rows stand between the tray's own edges (they began left of it), in cells of one width", "if (couch != null) l = r = bar(CouchPlan.SIDE);" in main and "if (couch == null) return dockCell(i, n, dockCards.size());" in fn(main, "private LinearLayout.LayoutParams underCell(")
      and "int side = couch != null ? 0 : bar(FavBar.PAD_SIDE)" in main)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
