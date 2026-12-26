#!/usr/bin/env python3
"""4.4, on fake TVs with Android 9: thin white lines crossed the home's big glass clock (R-1124). A letter over 256 px is a path to the GPU, and the drawing of Android 8 and 9 cuts a
path in triangles whose edges show. Every clock of ours that large is a finished picture made by the CPU, and its view only copies it: the glass clock (off the UI thread, the old
minute stays until the new one is ready), the safe page's, the opening of the screensaver, and the plain clock; «كنبة»'s was one already.
Run: python3 tests/big_digits_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def body(s, sig):
    s = s[s.index(sig):]
    depth = 0
    for i, c in enumerate(s):
        depth += (c == "{") - (c == "}")
        if c == "}" and depth == 0:
            return s[:i + 1]

glass, safe, couch = ((HOME / f).read_text(encoding="utf-8") for f in ("SceneClock.java", "SafePage.java", "CouchClock.java"))
opening, plain = ((APP / f).read_text(encoding="utf-8") for f in ("SaverOpening.java", "PlainClock.java"))

draw = body(glass, "protected void onDraw(Canvas c)")
check("the glass clock's view copies its picture; letters only when there was no memory for one", "drawText" not in draw and "drawPath" not in draw
      and "if (shown.bm != null) c.drawBitmap(shown.bm, shown.left, shown.top, null);" in draw and "else shown.paint(c);" in draw, draw)
again = body(glass, "private void again()")
check("it is made on a thread, only the newest is shown, and the minute before stays on the screen until then", again.index("new Thread(") < again.index("d.make();") < again.index("if (g == gen) { shown = d; invalidate(); tell(); }")
      and again.count("shown = null") == 1 and "if (glass == null || box == null || text.isEmpty()) { gen++; shown = null;" in again, again)
check("all that changes in one turn makes it once", "if (asked) return;" in again and glass.count(".make()") == 1 and glass.count("new Digits(") == 1)
for m in ("setTypeface", "setTime", "setFrame", "setLight", "setScene", "setSoft", "onSizeChanged"):
    b = body(glass, f"void {m}(")
    check(f"…and {m} asks for it", "again();" in b and "invalidate()" not in b, b)
make = body(glass, "void make()")
check("the picture is the digits' own box with the shadow's room, never the screen", "bounds.left) - pad" in make and "Bitmap.createBitmap(right - left, foot - top," in make and "catch (RuntimeException | OutOfMemoryError e)" in make, make)

face = safe[safe.index("private final class Face extends View"):]
draw = body(face, "protected void onDraw(Canvas g)")
check("the safe page's digits: the picture, made once with the minute", draw.index("if (drawn != null) { g.drawBitmap(drawn,") < draw.index("return; }") < draw.index("g.drawPath(digits, ink);") and "createBitmap(" in body(face, "private void shape()"))
check("«كنبة»'s clock too", "drawPath" not in body(couch, "protected void onDraw(Canvas c)") and "drawText" not in body(couch, "protected void onDraw(Canvas c)"))

ready = body(glass, "void whenReady(Runnable r)")
scene = (HOME / "SceneHome.java").read_text(encoding="utf-8")
cut = body(scene, "else if (!ScenePlan.fade(tier))")
check("R-1139: with no fade the scene before stands, clock and all, until the new clock's digits are finished", "back.box.setAlpha(0f);" in cut.split("whenReady")[0]
      and "back.box.setAlpha(1f); was.box.setAlpha(0f); was.release();" in cut.split("whenReady")[1] and "invalidate(); tell(); }" in again, cut)
check("…at once when no clock is drawn, and never longer than a second", "tell(); return;" in ready and "text.isEmpty()" in ready and "tell(); }, 1000);" in ready, ready)

big = body(opening, "private void digits(Canvas g")
frm = float(re.search(r"FROM = (\d+)", opening).group(1))
check("the screensaver's opening: a letter over 200 px is its two small masks, never text", frm <= 256 and big.index("if (l.size > Stamp.FROM)") < big.index("s.draw(g, l, ink); continue;") < big.index("g.drawText("), big)
stamp = body(opening, "static final class Stamp")
check("…the masks hold no colour", stamp.count("ALPHA_8") == 2 and "ARGB_8888" not in stamp and "drawText" not in stamp)
check("…and this minute's are made on the thread that reads the rest, before the first frame", "if (l.size > Stamp.FROM) stamp(s, l);" in body(opening, "static Seen load("))
drawn = body(plain, "private static final class Drawn extends TextView")
check("the plain clock: the same, and its words' own scroll is kept (else an Arabic line is out of the picture)", "px > 200 ? new Drawn(getContext())" in plain and "own.translate(-x, -y);" in drawn and "c.drawBitmap(done, x, y, null);" in drawn, drawn)
sys.exit(1 if failed else 0)
