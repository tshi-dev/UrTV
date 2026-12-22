#!/usr/bin/env python3
"""The words of the two ads (docs/ADS.md) as small vector pictures, so no font is shipped for them: the outlines are taken from Lemonada, Zain and
Tajawal (SIL Open Font License 1.1, THIRD_PARTY_NOTICES.md), shaped by HarfBuzz as a browser shapes them. Each picture is the ink of its words, and its
place in the approved drawing (1920 x 1080, from the right edge) is printed: the numbers in the ads' screens come from here.
Needs uharfbuzz, fonttools and brotli, and a folder with Lemonada.woff2 (Arabic, 700), Zain-ar.woff2, Zain-la.woff2 (900), Tajawal-Bold.ttf and
Tajawal-Regular.ttf (the fonts stay out of the repo).   Run: python3 .github/tools/make_ad_words.py FONTS_DIR"""
import io, sys
from pathlib import Path
import uharfbuzz as hb
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parents[2]
APP, HOME = ROOT / "android/app/src/main/res/drawable", ROOT / "android/launcher/src/main/res/drawable"
K = 10   # units of a picture for one pixel of the drawing
GOLD, GREEN = "#FFB8913A", "#FF1F4D33"
# name, where, colour (white is tinted by the screen), the lines: font, px, right edge (or left, for Latin), baseline, words
WORDS = [
    ("ad_takka_slogan", [APP], None, [("zain", 140, 1810, 485, "العاب تفهمك")]),
    ("ad_takka_games", [APP], None, [("zain", 34, 1138, 384, "تَكّة فيود، كلمة اليوم، السعر الصح")]),
    ("ad_takka_play", [APP], None, [("zain", 38, 429.4, 341, "العبها بجوالك")]),
    ("ad_takka_tag", [APP], None, [("zain", 28, 1146.1, 242.3, "إعلان")]),
    ("ad_takka_g1", [APP], None, [("zain", 38, 1775, 639, "تَكّة فيود")]),
    ("ad_takka_g2", [APP], None, [("zain", 38, 1528.9, 639, "كلمة اليوم")]),
    ("ad_takka_g3", [APP], None, [("zain", 38, 1248, 639, "السعر الصح")]),
    ("ad_takka_g4", [APP], None, [("zain", 38, 1775, 742.4, "خمّن الإيموجي")]),
    ("ad_takka_g5", [APP], None, [("zain", 38, 1438.1, 742.4, "خذ وخل")]),
    ("ad_takka_more", [APP], None, [("zain", 46, 1806, 900, "وغيرها كثير")]),
    ("ad_takka_scan", [APP], None, [("zain", 52, 733.3, 794, "صوّر الكود بجوالك")]),
    ("ad_takka_site", [APP], None, [("zain-latin", 46, 344.2, 884, "takkagames.com")]),
    ("ad_takka_name", [APP], None, [("lemonada", 62, 1844.5, 83.3, "تَكّة")]),   # games3.html: the light end's right edge at 1920, its top at 0
    ("ad_zadhm_slogan", [APP, HOME], None, [("tajawal-b", 46, 842, 156, "مكتبة باسم من تحب")]),
    ("ad_zadhm_tag", [APP, HOME], None, [("tajawal", 21, 230.6, 135, "إعلان")]),
    ("ad_zadhm_line", [APP], None, [("tajawal", 28, 1380, 100, "مصحف وأذكار ومواقيت الصلاة على الجوال، من زادهم")]),
    ("ad_zadhm_what", [HOME], None, [("tajawal", 29, 842, 209, "زادهم: المصحف والتفسير الميسر والأذكار")]),
    ("ad_zadhm_name", [HOME], None, [("tajawal-b", 58, 1674, 171, "زادهم")]),
    ("ad_zadhm_big", [HOME], None, [("tajawal-b", 100, 1810, 396, "مكتبة باسم"), ("tajawal-b", 100, 1810, 521, "من تحب")]),
    ("ad_zadhm_about", [HOME], None, [("tajawal", 36, 1810, 668, "مصحف المدينة والتفسير الميسر،"), ("tajawal", 36, 1810, 727.4, "ومشاركة الآيات، ومواقيت الصلاة، في"),
                                      ("tajawal", 36, 1810, 786.8, "تطبيق هادئ على الجوال.")]),
    ("ad_zadhm_facts", [HOME], GREEN, [("square", 15, 1808, 889, ""), ("tajawal", 30, 1784, 891, "بدون إعلانات"), ("square", 15, 1808, 940, ""),
                                       ("tajawal", 30, 1784, 942, "تُفتح على الآيفون والأندرويد")]),
    ("ad_zadhm_scan", [HOME], None, [("tajawal-b", 44, 549.7, 716, "صوّر الكود بجوالك")]),
    ("ad_zadhm_site", [HOME], None, [("tajawal-latin", 38, 290, 820, "zadhm.com")]),
]
FILES = {"lemonada": "Lemonada.woff2", "zain": "Zain-ar.woff2", "zain-latin": "Zain-la.woff2", "tajawal": "Tajawal-Regular.ttf", "tajawal-b": "Tajawal-Bold.ttf", "tajawal-latin": "Tajawal-Bold.ttf"}
fonts = {}

def shape(folder, font, text):
    """[(glyph outline, x, y)] and the width, in font units / em"""
    if font not in fonts:
        t = TTFont(folder / FILES[font]); t.flavor = None; b = io.BytesIO(); t.save(b)
        fonts[font] = hb.Font(hb.Face(b.getvalue()))
    f = fonts[font]; buf = hb.Buffer(); buf.add_str(text); buf.guess_segment_properties()
    if "latin" not in font: buf.direction = "rtl"; buf.script = "Arab"; buf.language = "ar"
    hb.shape(f, buf)
    x = 0; out = []
    for i, p in zip(buf.glyph_infos, buf.glyph_positions):
        if i.codepoint == 0: sys.exit(f"{font}: a letter of «{text}» is not in the font")
        out.append((f.draw_glyph_with_pen, i.codepoint, x + p.x_offset, p.y_offset)); x += p.x_advance
    return f, out, x

class Pen:
    """a fontTools style pen that keeps the path in the drawing's units"""
    def __init__(self, k, ox, oy): self.k, self.ox, self.oy, self.ops, self.dx, self.dy = k, ox, oy, [], 0, 0
    def at(self, p): return (self.ox + (p[0] + self.dx) * self.k, self.oy - (p[1] + self.dy) * self.k)
    def moveTo(self, p): self.ops.append(("M", [self.at(p)]))
    def lineTo(self, p): self.ops.append(("L", [self.at(p)]))
    def qCurveTo(self, *p): self.ops.append(("Q", [self.at(q) for q in p]))
    def curveTo(self, *p): self.ops.append(("C", [self.at(q) for q in p]))
    def closePath(self): self.ops.append(("Z", []))
    endPath = closePath

def line(folder, font, px, edge, base, text):
    f, glyphs, width = shape(folder, font, text)
    k = px / f.face.upem
    pen = Pen(k, edge if "latin" in font else edge - width * k, base)
    for draw, gid, x, y in glyphs:
        pen.dx, pen.dy = x, y
        draw(gid, pen)
    return pen.ops

def path(ops, x0, y0, k=K):
    """relative, whole numbers: short"""
    n = lambda p: (round((p[0] - x0) * k), round((p[1] - y0) * k))
    s, at, start = "", (0, 0), (0, 0)
    for o, pts in ops:
        if o == "Z": s += "z"; at = start; continue
        pts = [n(p) for p in pts]
        if o == "M": s += f"M{pts[0][0]},{pts[0][1]}"; at = start = pts[0]; continue
        d = " ".join(f"{p[0] - at[0]},{p[1] - at[1]}" for p in pts)
        if o == "L" and pts[0] == at: continue
        s += o.lower() + d; at = pts[-1]
    return s

def main():
    folder = Path(sys.argv[1])
    for name, places, colour, lines in WORDS:
        parts = []
        for font, px, edge, base, text in lines:
            if font == "square": parts.append((GOLD, [("M", [(edge - px, base - px)]), ("L", [(edge, base - px)]), ("L", [(edge, base)]), ("L", [(edge - px, base)]), ("Z", [])]))
            else: parts.append((colour or "#FFFFFFFF", line(folder, font, px, edge, base, text)))
        pts = [p for _, ops in parts for _, q in ops for p in q]
        x0, x1 = min(p[0] for p in pts), max(p[0] for p in pts); y0, y1 = min(p[1] for p in pts), max(p[1] for p in pts)
        w, h = x1 - x0, y1 - y0
        body = "".join(f'    <path android:fillColor="{c}" android:pathData="{path(ops, x0, y0)}" />\n' for c, ops in parts)
        words = " / ".join(l[4] for l in lines if l[4])
        xml = (f'<!-- «{words}», made by .github/tools/make_ad_words.py (docs/ADS.md) -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{w / 2:.1f}dp" android:height="{h / 2:.1f}dp"'
               f' android:viewportWidth="{round(w * K)}" android:viewportHeight="{round(h * K)}">\n{body}</vector>\n')
        longest = max(len(path(ops, x0, y0)) for _, ops in parts)
        if longest > 30000: sys.exit(f"{name}: too long for one resource string ({longest})")
        for d in places: (d / f"{name}.xml").write_text(xml, encoding="utf-8")
        print(f"{name}: x {x0:.1f} (from the right {1920 - x1:.1f}) y {y0:.1f} w {w:.1f} h {h:.1f}   {len(xml)} bytes")
    # Takka's own word: a path in the code (TakkaLogo), because the logo is drawn at two sizes; 1000 units = the font's size, the origin on the baseline at the word's right edge
    ops = line(folder, "lemonada", 1000, 0, 0, "تَكّـ")
    print("TakkaLogo.WORD =", path(ops, 0, 0, 1))

if __name__ == "__main__": main()
