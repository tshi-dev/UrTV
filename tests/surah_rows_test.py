#!/usr/bin/env python3
"""R-1830: the surah page showed three rows and a cut fourth. Whole rows only, on every screen and with every size of letters: the room says how many rows there are and how high a
cell is (SurahRows, no Android), and the grid asks it before it makes the first cell (SurahGrid).
R-1831: the pictures of «مركز التحكم» in «الجديد» are not larger than the ones before, and as wide as the others.
Run: python3 tests/surah_rows_test.py"""
import shutil
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "android/launcher/src/main"
T = MAIN / "java/sa/urtv/home/tilawah"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

page, act, grid = [p.read_text(encoding="utf-8") for p in (MAIN / "res/layout/activity_surah.xml", T / "SurahActivity.java", T / "SurahGrid.java")]
box = page[page.index("<sa.urtv.home.tilawah.SurahGrid"):].split("/>")[0]
check("R-1830: the page's grid is SurahGrid, with nothing of a next row drawn under it", "clipToPadding" not in box and "paddingBottom" not in box and "<GridView" not in page)
check("R-1830: the cell's height is known before the first cell is made", grid.index("SurahRows.fit(") < grid.index("super.onMeasure(w, h)"))
check("R-1830: every cell, a used one too, takes that height", "p.height = grid.cell()" in act)
check("R-1830: the least height is the cell's own words, measured with the TV's letters", "cells.least()" in act and "view.measure(free, free)" in act)

# room, gap, wanted and least height as the rig measured them (px): 1080p, 720p, and 1080p with letters of 1.3; then a sweep
REAL = [((595, 16, 156, 100), "4,136"), ((394, 10, 104, 66), "4,91"), ((546, 16, 156, 130), "3,171")]
SWEEP = [(r, g, w, l) for r in range(0, 1300, 7) for g, w, l in ((8, 78, 48), (16, 156, 96), (16, 156, 150), (24, 234, 300))]
if not shutil.which("javac"):
    print("SKIP no javac: the rule itself is not run")
else:
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(T / "SurahRows.java"), str(ROOT / "tests/SurahRowsRun.java")], capture_output=True, text=True)
        check("SurahRows compiles alone", r.returncode == 0, r.stderr[-500:])
        cases = [c for c, _ in REAL] + SWEEP
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.tilawah.SurahRowsRun", *[",".join(map(str, c)) for c in cases]], capture_output=True, text=True).stdout.split()
    check("every case answered", len(out) == len(cases), len(out))
    for (c, want), got in zip(REAL, out):
        check(f"a room of {c[0]} px: {want}", got == want, got)
    bad = []
    for (room, gap, want, least), line in zip(SWEEP, out[len(REAL):]):
        rows, cell = map(int, line.split(","))
        used = rows * cell + (rows - 1) * gap
        if room > least and not (cell >= least and used <= room and room - used < rows <= room): bad.append((room, gap, want, least, line))
        if rows < 1 or cell < 1: bad.append((room, line))
    check("whole rows fill any room: never a cut one, never an empty band, no cell lower than its words", not bad, bad[:4])

def webp(p):
    b = p.read_bytes()
    i = b.index(b"\x9d\x01\x2a")
    return len(b), *[v & 0x3FFF for v in struct.unpack("<HH", b[i + 3:i + 7])]
for name, most in (("center-ar", 39066), ("center-en", 42308)):
    size = webp(MAIN / f"assets/whatsnew/{name}.webp")
    check(f"R-1831: {name}.webp is 1040 x 585 and not larger than it was", size[0] <= most and size[1:] == (1040, 585), size)
check("tests/run.sh runs this", "python3 tests/surah_rows_test.py" in (ROOT / "tests/run.sh").read_text(encoding="utf-8"))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
