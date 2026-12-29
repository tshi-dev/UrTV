#!/usr/bin/env python3
"""4.4 speed 3: one key along the favourites starts no fade of a label that is in no window, no fade of the name from 1 to 1 and no new interpolator; the
name is still the focused app's. The home's own lines are run and counted.   python3 tests/perf_focus_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
A = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

main = (H / "MainActivity.java").read_text(encoding="utf-8")
for d in (H, A):
    m = (d / "Motion.java").read_text(encoding="utf-8")
    check(f"{d.name}: one interpolator, made once", m.count("new PathInterpolator(") == 1 and "static final Interpolator EASE = new PathInterpolator(" in m and "return EASE;" in m)
tile = main[main.index("private View tile(App app, boolean inDock)"):]; tile = tile[:tile.index("\n    }\n")]
check("the favourites' own label is in no window (the name has its place above the tray), so it is not animated; the grid's is",
      "if (!inDock) {\n            box.addView(label" in tile and "if (!inDock) label.animate()" in tile and tile.count("label.animate()") == 1)
check("the name keeps its shadow and its width (the look is not touched)", "title.setShadowLayer(dp(18), 0, 0, 0x66000000);" in main and "titleRow.addView(title, new LinearLayout.LayoutParams(-2, -2));" in main)
check("only the entrance sets the name's alpha by hand, and it says where it goes", main.count("title.setAlpha(") == 1 and main.count("title.animate()") == 2 and "title.setAlpha(0f);\n        titleTo = 1f;" in main)
# R-781 «كنبة» and «tvOS»: an arrow lays nothing out. Two whole layouts of the home at every one: the words of a name nobody sees there, and the box of the one they see
focus = tile[tile.index("if (stage() != null && inDock) {"):].split("return; }")[0]
check("R-781: in the looks with their own stage no words go to the name above the tray (it is not seen there)", "couchFocus(v, has)" in focus and "title" not in focus, focus)
place = main[main.index("    private void placeZoomName(View f) {"):].split("\n    }\n")[0]
check("R-781: the name under «كنبة»'s tray has one box for every name; its words are set only when they are others, and it is measured only where it has no box",
      "private boolean nameBox()" in main and "if (p.width == w && p.height == high && nameOver() == zoomName.getBackground() instanceof NameBubble) return fixed;" in main and "if (said != null && !said.contentEquals(zoomName.getText())) zoomName.setText(said);" in place
      and "if (!fixed) zoomName.measure(" in place and place.count("zoomName.setText(") == 1)
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
code = main[main.index("    private float titleTo = 1f;"):main.index("    private void placeName() {")]
WANT = {"ten-favourites": "0 10 1", "the-same-again": "0 0 1", "into-the-grid": "1 0 0", "back-to-it": "1 0 1", "the-next": "0 1 1"}
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "PerfTitleRun.java").write_text((ROOT / "tests/PerfTitleRun.java.txt").read_text(encoding="utf-8").replace("@CODE@", code), encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/PerfTitleRun.java"], capture_output=True, text=True)
    check("the home's own lines compile in the counter", r.returncode == 0, r.stderr[-900:])
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfTitleRun"], capture_output=True, text=True).stdout.strip().split("\n") if r.returncode == 0 else []
got = dict(l.split(" ", 1) for l in out if l)
for k, v in WANT.items(): check(f"{k}: fades, new names, where the fade goes = {v}", got.get(k) == v, got.get(k))
check("the name shown is the last one focused", "wrong-name" not in got)
sys.exit(1 if failed else 0)
