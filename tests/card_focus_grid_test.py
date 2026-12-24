#!/usr/bin/env python3
"""4.4 beta 4, two reports on the home's look:
1. The matches card (the football home's widget cards) looked smaller with the focus: its focus was an inset ring 3 units into every side. The
   owner's focus is the size and a shadow: now a 3 % scale and a deeper drop shadow, no ring (tests/fb_focus.test.mjs in a browser).
2. The «كل التطبيقات» grid was cut at the top: a grid of any height showed the row above the focused one cut once it scrolled. The rows a key brings are whole
   (GridFit), no faded edge. R-778 (the owner's TV): it was a narrow box with 10 of 28 apps, an empty band under them and no sign of the others. Now it is as
   wide as our other wide boxes, seven columns, the title and the search on one line, and the next row looks in at the foot while there are more.
Run: python3 tests/card_focus_grid_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

for page in ("src/template.html", "dist/tv.html"):
    s = (ROOT / page).read_text(encoding="utf-8")
    check(f"{page}: the football widget's focus is a scale and a shadow, no inset ring", ".fbw.f .fbc{transform:scale(1.03);box-shadow:inset 0 1px 0 var(--fhl),0 22px 44px rgba(0,0,0,.42)}" in s
          and ".fbw.f .fbc{box-shadow:inset 0 0 0" not in s)
aa = (H / "AllAppsActivity.java").read_text(encoding="utf-8")
fit = aa[aa.index("    private void fit(int apps) {"):].split("\n    }\n")[0] if "private void fit(int apps)" in aa else ""
check("R-778 «كل التطبيقات»: as wide as the other wide boxes (Box.width), as low as what it shows, in the middle, inside the 5 % safe area", "new FrameLayout.LayoutParams(Box.width(this), -2, Gravity.CENTER)" in aa and "dm.heightPixels * 0.05f" in fit)
check("seven columns, and the room of the rows is asked of GridFit with every app there is, not with what the search leaves (the sheet stands still while the person types)",
      "static final int COLS = 7" in aa and "GridFit.sheet(room, cell.getMeasuredHeight(), dp(GAP), rim, foot, apps / COLS + (apps % COLS == 0 ? 0 : 1))" in fit and "fit(got.size());" in aa and "fit(shown" not in aa)
check("the search beside the title and the count, one ▲ from the first row", "head.addView(search, sp);" in aa and "grid.setNextFocusUpId(search.getId());" in aa and "head.addView(count, cp);" in aa)
check("a name that does not fit its column in one line has two, in every cell the same", "nameLines = 2;" in aa and "name.setLines(nameLines);" in aa)
one = aa[aa.index("for (int i = 0; i < got.size() && alive; i++) {"):].split("if (i % 10 == 9")[0]
check("«كل التطبيقات»: one app's broken icon never stops the ones after it: every read of it is inside the try", one.index("try {") < one.index("IconStore.read(") and "loadIcon(" not in one[:one.index("try {")]
      and one.rindex("loadIcon(") < one.index("} catch (RuntimeException | OutOfMemoryError e) { it.icon = null; }"))
check("«كل التطبيقات»: no faded top row", "grid.setVerticalFadingEdgeEnabled(false);" in aa)
check("tests/run.sh runs the browser half", "node tests/fb_focus.test.mjs" in (ROOT / "tests/run.sh").read_text(encoding="utf-8"))

if not shutil.which("javac"):
    print("SKIP grid fit: no javac here")
    sys.exit(1 if failed else 0)
CASES = [
    ("four rows in the room for them: all of them, the sheet as low as they are", "900,120,20,12,14,4", f"{12 + 4 * 120 + 3 * 20 + 14},14"),
    ("one row of apps: one row", "900,120,20,12,14,1", f"{12 + 120 + 14},14"),
    ("no row laid out yet: the room as it is", "500,0,20,12,14,4", "500,14"),
]
SWEEP = [(room, cell, gap, 12, 14, rows) for room in range(300, 1900, 37) for cell in (90, 124, 163, 253) for gap in (8, 16) for rows in range(1, 13)]


def looks(case, got):
    """what is wrong with the sheet: more rows than it shows must be seen to be there, no empty band, and every whole row whole"""
    room, cell, gap, top, foot, rows = case
    height, pad = map(int, got.split(","))
    every = top + rows * cell + (rows - 1) * gap + foot
    if every <= room: return "" if (height, pad) == (every, foot) else "they fit, and are not shown as they are"
    if height > room and height > top + cell: return "higher than the room"
    whole, rest = divmod(height - pad - top + gap, cell + gap)
    if rest or whole < 1: return "the focused row is not whole"
    next_ = pad - gap
    return "" if room < top + cell + gap + cell / 4 or cell / 4 - 1 <= next_ <= cell / 2 else f"the next row shows {next_} of {cell}"


with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-d", tmp, str(H / "GridFit.java"), str(ROOT / "tests/GridFitRun.java")], capture_output=True, text=True)
    check("GridFit compiles alone", r.returncode == 0, r.stderr[-500:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.GridFitRun", *[c[1] for c in CASES], *[",".join(map(str, c)) for c in SWEEP]], capture_output=True, text=True).stdout.split()
        for (name, _, want), got in zip(CASES, out + [""] * len(CASES)):
            check(name, got == want, f"{got!r}, wanted {want!r}")
        bad = [(c, g, looks(c, g)) for c, g in zip(SWEEP, out[len(CASES):]) if looks(c, g)]
        check(f"whole rows, and a quarter to a half of the next one looks in while there are more ({len(SWEEP)} sheets)", len(out) == len(CASES) + len(SWEEP) and not bad, bad[:3])
sys.exit(1 if failed else 0)
