#!/usr/bin/env python3
"""R-1078: the control centre's blocks are glass, one blurred picture for the whole page and made off the main thread, and the clubs' crests stand free on it: the colours
(tests/ControlTintRun.java, over the photos we ship and over plain ones), and what ControlCenter.java and ControlGlass.java do with them.

    python3 tests/control_tint_test.py
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def body(s, head):
    s = s[s.index(head):]
    depth = 0
    for i, c in enumerate(s):
        depth += (c == "{") - (c == "}")
        if c == "}" and depth == 0:
            return s[:i + 1]


cc, glass, tint, main = ((HOME / n).read_text(encoding="utf-8") for n in ("ControlCenter.java", "ControlGlass.java", "ControlTint.java", "MainActivity.java"))
check("no Android in ControlTint", "import android" not in tint)
if shutil.which("javac") and shutil.which("java"):
    photos = [ROOT / "android/launcher/src/main/res/drawable-nodpi/bg.jpg"] + sorted((ROOT / "android/app/src/main/assets/presets").glob("bg-*.jpg"))
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "GlassStyle.java"), str(HOME / "ControlTint.java"), str(ROOT / "tests/ControlTintRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            r = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp, "sa.urtv.home.ControlTintRun", *map(str, photos)], capture_output=True, text=True)
            for line in r.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every rule of the glass ran", "ALL PASS" in r.stdout, r.stdout[-200:] + r.stderr[-400:])
else:
    print("SKIP the glass's colours: no javac here")
sheet, window = body(glass, "static Sheet sheet("), body(glass, "private void light()")
check("one blur for the page: the home's own small copy (GlassSource.backdrop), or a scene's made once by the same hand; no blur of its own, no photo is read", "scene ? photo : GlassSource.backdrop(c)" in sheet and "px = GlassSource.blurred(b);" in sheet and "if (was != null && was.fits(b, l, w, h)) return was;" in sheet and all(x not in glass + tint for x in ("decode", ".blur(", "RenderEffect", "RenderScript")))
check("a block draws its own window of that picture in one pass: no picture of its own", "new BitmapShader(sheet.picture" in window and "createBitmap" not in window and glass.count("createBitmap") == 1 and "photo.setLocalMatrix(m);" in window and "new ComposeShader(photo, fall," in window)
make = body(cc, "private void glass(GlassStyle.Look l,")
check("the glass and the larger crests are made off the main thread, in one line of work that ends with the page", make.index("worker.execute(") < make.index("ControlGlass.sheet(") < make.index("ui.post(") and "if (pw != mine) return;" in make
      and body(cc, "private void make(").index("worker.execute(") < body(cc, "private void make(").index("ControlTint.larger(") and "worker.shutdown();" in cc.split("setOnDismissListener")[1][:1200])
check("a TV with little memory has no glass: the plain soft block", "if (Ram.low(act)) sheet = null;" in cc and "if (!Ram.low(act)) glass(" in cc and "if (sheet == null) glass.setColor(plain);" in window)
cell = cc.split("private final class Cell extends FrameLayout {")[1]
check("every block but the screensaver's photo and the menu's lines is that glass, with no line round it", "fill = new ControlGlass(" in cell and "if (kind != MENU && !night) fill.window(sheet," in cell and "setStroke" not in cell and "ring.setStrokeWidth(0);" in glass)
check("the crests stand free, large, with no disc under them; a soft spot only where one would not be seen", "PITCH" not in cc and "class Pitch" not in cc and "if (c == 0) { crest[i].setBackground(null); continue; }" in cell and "Math.round(room * (tall ? 0.41f : 0.5f))" in cell)
check("R-1120: the app itself asks the network for no crest: the page does, once (control_match.test.mjs)", "http" not in body(cc, "private void crests(") and "http" not in glass)
tick = body(cc, "private void tick()")
check("a game that ended goes: the home's page names no game any more, and what stood there was live", "m != null || game != null && game.live" in tick)
check("a screen reader hears the game that is drawn, whatever its day, and that the page opened", "setContentDescription(item.name + S.sep() + heard());" in cell and 'item.key.equals("matches") ? heard() : v' in cell and "game.h + S.sep() + game.a" in body(cc, "private String heard()")
      and "setAccessibilityPaneTitle(" in cc and "SDK_INT >= 28" in cc.split("setAccessibilityPaneTitle(")[0][-200:])
say, fit = body(cell, "void say(String v)"), body(cc, "private int fit(")
check("a line's letters are measured once: the size that was found is set, not looked for again", "if (one > 0) set(value, s, one, 1, tall); else fit(" in say and "if (at > 0) return set(t, s, at, lines, tall);" in fit and fit.count("largest(") == 1 and "pen.measureText(s) <= w" in body(cc, "private float largest("))
check("no picture is read on the main thread when the page opens", "decode" not in cc and "getDrawable(R.drawable.games" not in cc)
sys.exit(1 if failed else 0)
