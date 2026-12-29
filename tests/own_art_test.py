#!/usr/bin/env python3
"""4.4, the owner on SmartTube's tile: «better design, no beta, nothing, look like it is YouTube, like the original logo» (R-1063). SmartTube and its beta have
one drawing of ours: a red screen on a small foot with a white triangle, the word beside it on the wide tile, on the near white of YouTube's banner. Where it
is drawn, what comes before it (the person's own icon), and the shape of the two vectors.
Run: python3 tests/own_art_test.py"""
import re
import sys
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
RES = ROOT / "android/launcher/src/main/res"
A = "{http://schemas.android.com/apk/res/android}"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return p.read_text(encoding="utf-8")

own = text(H / "OwnArt.java")
num = lambda n: float(re.search(rf"\b{n} = ([0-9.]+)f", own).group(1))
check("SmartTube and its beta, and no other app", "return SuggestedApps.SMARTTUBE.equals(pkg) || BETA.equals(pkg);" in own and 'BETA = "org.smarttube.beta"' in own and len(re.findall(r'"[a-z]+\.[a-z.]+"', own)) == 1)
check("the ground is YouTube's near white", "GROUND = 0xFFF5F5F5" in own and "b.eraseColor(GROUND);" in own and "p.setColor(GROUND);" in own)
check("the wide tile: 78 % of it, the same air on both sides", num("WHOLE") == 0.78 and "x = w * (1 - WHOLE) / 2" in own and "w * (WHOLE - MARK - GAP)" in own)
check("the square: the mark as wide as YouTube's on its own (73 %)", num("SQUARE") == 0.73 and "size * (1 - SQUARE) / 2" in own)

def vector(n):
    r = ET.parse(RES / f"drawable/{n}.xml").getroot()
    return r, [(p.get(A + "fillColor"), p.get(A + "pathData")) for p in r.iter("path")]
def shape(r): return float(r.get(A + "viewportWidth")) / float(r.get(A + "viewportHeight"))
mark, mp = vector("own_mark")
word, wp = vector("own_word")
for n, r in (("mark", mark), ("word", word)):
    size = float(r.get(A + "width")[:-2]) / float(r.get(A + "height")[:-2])
    check(f"the {n}: its size has its drawing's shape (it is placed by it)", abs(size / shape(r) - 1) < 0.01, (size, shape(r)))
check("the mark: red with a white triangle, the foot under the screen", [c for c, _ in mp] == ["#FFE52D27", "#FFFFFFFF"] and mp[0][1].count("z") == 2)
check("the word: one dark path, no font asked for", [c for c, _ in wp] == ["#FF1F1F1F"] and "Typeface" not in own and "drawText" not in own)
tall = (num("WHOLE") - num("MARK") - num("GAP")) / shape(word) * 16 / 9
check("the word is tall enough to be read on a small tile (a sixth of its height)", tall > 1 / 6, tall)
check("each is one vector, no bitmap of it", [p.name for p in RES.rglob("own_*")] and sorted(p.name for p in RES.rglob("own_*")) == ["own_mark.xml", "own_word.xml"])

main = text(H / "MainActivity.java")
of = main[main.index("private App appOf("):main.index("private App monogramApp(")]
check("the home's tile: ours before the app's banner is asked", "OwnArt.is(a.pkg)" in of and of.index("banner = OwnArt.wide(") < of.index("banner = ai.loadBanner(pm)"))
check("the home's icons: ours, to the edges", "if (drawn) q = OwnArt.square(this, side, 0);" in of)
glass = main[main.index("private void glassIcon("):main.index("private App appOf(")]
allapps = text(H / "AllAppsActivity.java")
for n, s in (("the glass bar", glass), ("«كل التطبيقات»", allapps)):
    line = next((l for l in s.splitlines() if "OwnArt.square(" in l), "")
    check(f"{n}: the person's own icon first, then ours", line.strip().startswith("if (own == null && OwnArt.is(") and s.index("own = IconStore.read(this") < s.index("OwnArt.square(") < s.index("own != null ? own :"), line)
art = text(H / "AppArt.java")
icon = art[art.index("static Drawable icon("):]
check("the lists (the bar, the family, the phone): ours, only when it is installed", "if (OwnArt.is(pkg)) return OwnArt.square(c, size, OwnArt.CORNER);" in icon and icon.index("getApplicationInfo(pkg, 0)") < icon.index("OwnArt.is(pkg)") < icon.index("getApplicationIcon("))
check("the icon editor gets the mark on nothing, so the person's colour is its ground", "OwnArt.is(pkg) ? OwnArt.mark(this, 256) : AppArt.icon(" in text(H / "IconEditorActivity.java"))
check("…and «تلقائي» there is our near white, never the mark's own red", "colour == 0 && image == null && OwnArt.is(pkg) ? OwnArt.GROUND : colour" in text(H / "IconEditorActivity.java") and text(H / "IconEditorActivity.java").count("final int bg = ground()") == 2)

names = dict((i.text or "").split("|", 1) for i in ET.parse(RES / "values/app_names.xml").getroot().iter("item"))
check("the name in Arabic is the same for both, without beta", names.get("org.smarttube.stable") == names.get("org.smarttube.beta") == "سمارت تيوب", names)
an = text(H / "AppNames.java")
check("…and in English; a name the owner gave comes first", "if (OwnArt.is(pkg)) return OwnArt.NAME;" in an and 'NAME = "SmartTube"' in own and an.index("if (set != null) return set;") < an.index("return english(c, ri, own);"))
check("R-1362: the screensaver's picture has Arabic letters: in English its tile is its icon and its English name", 'boolean arabic = S.en() && AppNames.SAVER.equals(a.pkg);' in main and 'Drawable banner = arabic ? null : artCache.get("b:" + a.pkg);' in main
      and 'if (banner == null && !arabic) {' in main and main.index('if (banner == null && !arabic) {') < main.index('banner = ai.loadBanner(pm);') and 'if (SAVER.equals(pkg)) return S.t("شاشة تلفزيونك");' in an)
notice = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("Roboto is credited", "Roboto Condensed Bold" in notice and "own_word.xml" in notice)
sys.exit(1 if failed else 0)
