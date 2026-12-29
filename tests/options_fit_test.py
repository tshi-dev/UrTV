#!/usr/bin/env python3
"""4.3.4: a long OK on an app showed its options box with the words cut off. The box was exactly the app's width (AppOptions), each row is one
line, and «صفحته في المتجر», «إلغاء التثبيت», «افتح القفل» need more than a small tile (more again with the TV's font made bigger); its rows
were a fixed 36 dp too. Now (OptionsFit; R-1560 for both menus): as wide as its widest row, never past the screen, kept on the screen,
and a row as tall as its line. The rule runs on a JVM; the box is checked to use it.
Run: python3 tests/options_fit_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

box = (HOME / "MenuBox.java").read_text(encoding="utf-8")
opts, main = (HOME / "AppOptions.java").read_text(encoding="utf-8"), (HOME / "MainActivity.java").read_text(encoding="utf-8")
show = box.split("static PopupWindow show(")[1].split("\n    }\n")[0]
row = box.split("private static LinearLayout row(")[1].split("\n    }\n")[0]

# R-1560 (the owner, 29 December 2026: "fit the text. But also have some space to look good"): one builder for both menus; until then the app's box was never narrower than the app and the card's always 230 dp
check("R-1560: one builder: the app's menu, the card's and the hidden apps' list are the same box", opts.count("MenuBox.show(") == 1 and main.count("MenuBox.show(") == 2 and "MenuBox.show(this, hiddenCard," in main.split("private void showHiddenList()")[1].split("\n    }\n")[0] and "new PopupWindow" not in opts
      and "MenuBox.show(" in main.split("private void cardMenu(")[1].split("\n    }\n")[0] and main.count("cardMenu(") >= 4 and "dp(230)" not in main)
num = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+) = (\d+)", "PAD" + box.split("static final int PAD", 1)[1].split(";")[0])}
check("R-1560: the approved measures: 10 round the rows, 4 between them, 18 at the icon's side, 30 at the words' end, corners 16 (its rows' 6 and the 10)",
      (num["PAD"], num["GAP"], num["SIGN_PAD"], num["END_PAD"], num["BOX_RADIUS"], num["RADIUS"]) == (10, 4, 18, 30, 16, 6), num)
check("the rows are one line each (so the box must fit them)", "t.setSingleLine(true);" in row)
check("the box's width comes from its widest row, measured in the font it is drawn with, its pads, its icon and the gap", "t.getPaint().measureText(t.getText().toString())" in show and "px(SIGN_PAD + END_PAD + SIGN_GAP, d) + px(SIGN * k, d)" in show
      and "OptionsFit.width(Math.max(widest," in show and "r.setPaddingRelative(px(SIGN_PAD, d), 0, px(END_PAD, d), 0);" in row and "gp.setMarginEnd(px(SIGN_GAP, d));" in row and "new LinearLayout.LayoutParams(px(SIGN * k, d), px(SIGN * k, d))" in row)
check("R-1560: an icon in every row of every menu", "a.getDrawable(one.icon)" in row and not re.search(r"new MenuBox\.Line\((?!R\.drawable\.|[a-zA-Z.]+ \? R\.drawable\.)", opts + main), re.findall(r"new MenuBox\.Line\([^,]{0,40}", opts + main))
check("the box is placed by OptionsFit.place (never off the screen)", "OptionsFit.place(left, top, right, foot, w, h, screenW, screenH, px(OFF, d), margin, Dir.rtl())" in show and "showAtLocation(on, Gravity.NO_GRAVITY, at3[0], at3[1])" in show)
check("rows take the measured height; the box's height adds them up", "h = 2 * pad + count * rowH + Math.max(0, count - 1) * gap" in show)
check("R-1560: more rows than the screen holds scroll (the page scrolls to the one in focus)", "new ScrollView(a)" in show and "scroll.addView(list" in show and "new PopupWindow(FocusGuard.box(scroll), w, at3[2], true)" in show)
check("R-1560: short words: «يفتح مع التلفزيون» and its opposite", 'START = S.n("يفتح مع التلفزيون"), NO_START = S.n("لا يفتح مع التلفزيون")' in opts and "أول ما يشتغل التلفزيون" not in opts)

if not shutil.which("javac"):
    print("SKIP the rule on a JVM: no javac")
    sys.exit(1 if failed else 0)
cases = [
    ("width 330 1920 32", "330", "as wide as its longest line and its pads, whatever it belongs to"),
    ("width 5000 1920 32", "1856", "never past the screen less its margins"),
    ("width 0 0 32", "1", "a screen not measured yet: never zero or less"),
    ("left 960 300 1920 32", "810", "centred on the app"),
    ("left 100 330 1920 32", "32", "an app at the start: moved in to the margin"),
    ("left 1880 330 1920 32", "1558", "an app at the end: moved in to the margin"),
    ("row 1 2 40 16", "76", "38 dp at the usual letters"),
    ("row 1.4 2 56 16", "94", "larger letters: the row grows with its line"),
    ("row 0.85 1 16 8", "35", "720p and small letters"),
    ("row 1 2 70 16", "86", "a font whose own line is taller gets it whole"),
    ("place 900 860 1020 980 300 500 1920 1080 24 32 1", "810,336,500", "over the app"),
    ("place 900 100 1020 220 300 500 1920 1080 24 32 1", "810,244,500", "no room over it: under it"),
    ("place 900 480 1020 600 300 800 1920 1080 24 32 1", "576,140,800", "neither: beside it, where the reading goes (Arabic: the left)"),
    ("place 900 480 1020 600 300 800 1920 1080 24 32 0", "1044,140,800", "the same in English: the right"),
    ("place 900 480 1020 600 300 2000 1920 1080 24 32 1", "576,32,1016", "taller than the screen: as tall as the screen, its rows scroll"),
    ("place 100 480 1820 600 300 2000 1920 1080 24 32 1", "810,32,1016", "room nowhere: over it, whole on the screen"),
]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-d", tmp, str(HOME / "OptionsFit.java"), str(ROOT / "tests/OptionsFitRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.OptionsFitRun"] + [c[0] for c in cases], check=True, capture_output=True, text=True).stdout.split()
for (arg, want, name), got in zip(cases, out):
    check(f"{name} ({arg} -> {want})", got == want, got)
check("an answer for every case", len(out) == len(cases), out)
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
