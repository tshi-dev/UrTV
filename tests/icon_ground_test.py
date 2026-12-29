#!/usr/bin/env python3
"""4.4, the owner on his TV: «SmartTube's icon on the home is bad» (R-1061). Its banner is a small red TV in the middle of a grey box, and its icon (a red TV
and a bar under it) lay on its own red on the glass bar, so only the letter was left. Two rules by the picture's own shape, never by an app's name: a banner
that is one flat colour with a small emblem is drawn as large as an icon is; an icon of separate pieces gets the light or the dark ground it stands out from.
Every other kind of picture is drawn as it was. The rules on shapes, then the wiring.
Run: python3 tests/icon_ground_test.py"""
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

main, glass, art = ((H / f).read_text(encoding="utf-8") for f in ("MainActivity.java", "GlassArt.java", "TileArt.java"))
fit = main[main.index("private Drawable fitted(Drawable d, boolean banner)"):]
fit = fit[:fit.index("\n    }\n")]
check("a banner that fills its tile is asked for its emblem, and only then drawn larger on its own ground", "if (banner && !whole) {" in fit and "TileArt.emblem(px, 160, 90)" in fit and "bm.eraseColor(px[0]);" in fit
      and fit.index("TileArt.emblem(") < fit.index("if (f >= 1f && !whole) return d;"))
comp = main[main.index("private Drawable composeTile(Drawable icon, int w, int h, String name)"):]
comp = comp[:comp.index("\n    }\n")]
check("the composed tile: the icon's own ground before its edge's colour", "int own = TileArt.ground(px, gw, gh);" in comp and "if (own != 0) bg = own;" in comp)
edge = glass[glass.index("static int edgeColor(Bitmap b)"):]
edge = edge[:edge.index("\n    }\n")]
check("the glass bar and the icon editor: the same ground, and such an icon is whole, not cropped to fill", "int own = ground(b);" in edge and "if (own != 0) return own;" in edge and "> 200 && ground(b) == 0;" in glass)
check("R-1592 a picture larger than asked is made smaller by one factor", "TileArt.within(d.getIntrinsicWidth(), d.getIntrinsicHeight(), max)" in glass[glass.index("static Bitmap bitmapOf("):][:700])
check("a rule by the picture, not by an app's name", "smarttube" not in (main[main.index("private App appOf("):main.index("private void showApps(")] + fit + glass + art.replace("SmartTube's", "")).lower())

if not shutil.which("javac"):
    print("SKIP the rules: no javac here")
    sys.exit(1 if failed else 0)
LIGHT, DARK = "ffece9e3", "ff2b2e36"
WANT = {"a TV and its bar": LIGHT, "the same all white": DARK, "a full square, round corners": "0", "a circle": "0", "a bare glyph": "0", "nothing": "0",
        "a small emblem on one colour": "11,11,78", "a wordmark": "as it is", "a large emblem": "as it is", "art to the edge": "as it is", "a ground that fades": "as it is",
        "860 x 483 in 480": "480,270", "483 x 860 in 480": "270,480", "300 x 200 in 480": "300,200", "no size of its own": "480,480", "a line": "480,1",
        "one colour alone": "as it is", "a transparent corner": "as it is"}
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "TileArt.java"), str(ROOT / "tests/IconGroundRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.IconGroundRun"], check=True, capture_output=True, text=True).stdout
got = dict(l.split("\t") for l in out.splitlines())
for name, want in WANT.items():
    check(f"{name}: {want}", got.get(name) == want, got.get(name))
sys.exit(1 if failed else 0)
