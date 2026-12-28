#!/usr/bin/env python3
"""R-843 to R-852: what a second pair of eyes found on the new pages of 4.5, each kept as a number: the Eid's photos cut alike on the home and the screensaver, the date read over a white
photo, English that fits its box, the watching time's sheet in line and its hour whole, a question without a line, a button inside a white box, sister pages of one width, the iftar's words clear of the man.
   Run: python3 tests/eyes_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:400]))
    failed += not ok


def src(n): return (HOME / n).read_text(encoding="utf-8")


# ---- the Eid's photos: one cut on both sides
photos, page = src("EidPhotos.java"), (ROOT / "src/eid.js").read_text(encoding="utf-8")
low = photos.split("float low(String ours) {")[1].split("\n    }")[0]
java_low = {a: round(float(v) * 100) for a, v in re.findall(r'ours\.contains\("(\w+)"\) \? (\.\d+)f', low)}
night, rest = (round(float(v) * 100) for v in re.search(r'startsWith\("night/"\) \? (\.\d+)f : (\.\d+)f', low).groups())
js_low = {a: int(v) for a, v in re.findall(r"'?(\w{11})'?: (\d+)", page.split("EID_LOW = {")[1].split("}")[0])}
names = set(re.findall(r'"((?:night|scenes|eid|wallpapers|bg)[\w/]*/([\w-]{11})[^"]*)"', photos))
for whole, name in sorted(names):
    home = next((v for k, v in java_low.items() if k in name), night if whole.startswith("night/") else rest)
    check(f"R-843: {name} is cut on the screensaver as on the home", js_low.get(name, 50) == home, (home, js_low.get(name, 50)))
check("R-843: every photo of the Eid was looked at", len(names) >= 6, names)


# ---- the date over a photo: a white one is the worst there is
def lum(c):
    c /= 255
    return c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4


eid = src("EidScreen.java")
veil = [int(x, 16) for x in re.search(r"TOP_BOTTOM, new int\[\] \{(0x\w+), (0x\w+), (0x\w+)\}", eid).groups()]
tall = int(re.search(r"view\.addView\(veil, at\(1920, (\d+)", eid).group(1))
half, foot = tall / 2, 72 + 56   # the date's own line, from y 72
a0, a1, a2 = (v >> 24 for v in veil)
a = (a0 + (a1 - a0) * foot / half if foot <= half else a1 + (a2 - a1) * (foot - half) / half) / 255
ground = sum(k * lum(255 * (1 - a) + a * (veil[0] >> s & 255)) for k, s in ((.2126, 16), (.7152, 8), (.0722, 0)))
ink = re.search(r'day = text\("", 40, regular, (\w+)\)', eid).group(1)
check("R-844: the date is read over a white photo of theirs on the Eid (4.5 or more)", ink == "WHITE" and 1.05 / (ground + .05) >= 4.5, (ink, round(1.05 / (ground + .05), 2)))
check("R-844: the date over the guests' sky is white too, as the clock beside it", re.search(r'day = text\("", 40, regular, WHITE\)', src("GuestsScreen.java")) is not None)

# ---- English in half a box: as large as its neighbour, not shrunk to fit
english = dict(x.split("\t")[:2] for x in (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8").splitlines() if x.count("\t"))
for arabic, most in (("أوقف تهنئة العيد", 12), ("للصغار، بس للوناسة", 21), ("شاشتك مثل ما هي", 21), ("وترجع العيد الجاي", 21), ("صوّر المربع بجوالك وتتصل على طول", 27)):
    check(f"R-845: the English of {arabic} is short enough for its box", 0 < len(english.get(arabic, "")) <= most, english.get(arabic))

# ---- the watching time's sheet
sheet = src("WatchTimeActivity.java")
turn, today, pick = sheet.split("        Turn() {")[1].split("\n        }")[0], sheet.split("private void today(")[1].split("\n    }")[0], sheet.split("private void pick() {")[1].split("\n    }\n")[0]
check("R-846: the switch stands under the first box in Arabic too: its small side is where the reading starts", "setPaddingRelative(ui.px(14), 0, ui.px(28), 0)" in turn)
pad = int(re.search(r"t\.setPadding\(ui\.px\((\d+)\)", today).group(1))
check("R-846: what is left of their day ends under the last box", f"fp.setMarginEnd(ui.px(-{pad}))" in sheet)
check("R-846: the white field of a line that reaches past the boxes is whole", "panel.setClipToPadding(false)" in sheet)
check("R-846: the hour's box grows with the large font: no letter of the hour is cut", "box.setMinimumHeight(ui.px(150))" in pick and re.search(r"p = new LinearLayout\.LayoutParams\(-1, -2\);\n\s*p\.topMargin = ui\.px\(38\);\n\s*panel\.addView\(box, p\)", pick) is not None)

# ---- a question with an empty line
check("R-847: a question without a line keeps no empty room for it: the title is beside its icon", 'if (line != null && !line.isEmpty()) box.content.addView(' in src("Ask.java"))


# ---- a button inside a box, in the light look: seen as a button (the box is white glass, four fifths of white over whatever photo)
veils = src("PageVeil.java")
tint = re.search(r"static int within\(GlassStyle\.Look l\) \{ return l\.light \? 0x(\w\w)(\w\w)(\w\w)(\w\w) :", veils)
least = 0
if tint:
    t = [int(x, 16) for x in tint.groups()]
    for photo in (0, 128, 255):
        box = .8 * 255 + .2 * photo
        on = [box * (1 - t[0] / 255) + k * t[0] / 255 for k in t[1:]]
        ratio = (lum(box) + .05) / (.2126 * lum(on[0]) + .7152 * lum(on[1]) + .0722 * lum(on[2]) + .05)
        least = min(least or ratio, ratio)
check("R-852: a button inside a white box is seen, whatever the photo", least >= 1.2 and "within ? PageVeil.within(look)" in src("MiniPage.java")
      and "mode == EMPTY ? PageVeil.within(look)" in src("KhatmaActivity.java"), round(least, 2))


# ---- sister pages
def num(text, *names): return tuple(int((re.search(r"\b" + n + r" = (\d+)", text) or [0, -1])[1]) for n in names)


want = num(src("KidsTimeActivity.java"), "EDGE", "TOP", "ROWS_W", "SIDE_W")
for f, side in (("EidActivity", "SIDE_W"), ("GuestsActivity", "SIDE_W"), ("RamadanActivity", "SHOT_W")):
    t = src(f + ".java")
    check(f"R-848: {f} has the columns of its sisters", num(t, "EDGE", "TOP", "ROWS_W", side) == want and "Dir.start(), TITLE_EDGE, top" not in t, (num(t, "EDGE", "TOP", "ROWS_W", side), want))

# ---- the iftar on the home
iftar = src("IftarScreen.java")
wide = re.search(r"&& after\) fit\(words, w \* (\d+) / 100", iftar)
check("R-849: the words after the iftar begin past the man on the photo (at 25 of 100), whatever their language", wide is not None and (100 - int(wide.group(1))) / 2 >= 27, wide)
check("R-849: the adhan's line has air over the boxes", int(re.search(r"view\.addView\(line, at\(-1, Gravity\.TOP, (\d+)", iftar).group(1)) <= 722)
check("tests/run.sh runs this test", "tests/eyes_test.py" in (ROOT / "tests/run.sh").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
