#!/usr/bin/env python3
"""R-1185 / R-1186: a letter (or a short number) alone in a box stands in the middle by its ink, dots included, in the two apps.

1. The apps' own InkText.java is compiled against a small stand-in for Android's drawing (java.awt) and draws every letter into a picture: at most 1 px or 3 % of the box off,
   28 letters with ة ى ء أ, English letters and numbers, letter sizes 1.0 and 1.3, 720p and 1080p, with every Arabic font of this computer it is tried with. The same measure on
   a plain TextView (the font's line box) must be red.
2. The two files keep the same way to measure (the apps share no source), and every box with one letter in it asks InkText.
The phones' pages and the TV page: tests/letters.test.mjs.     LETTER_FONT=<an .otf> adds that font."""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
app = lambda n: (APP / (n + ".java")).read_text(encoding="utf-8")
home = lambda n: (HOME / (n + ".java")).read_text(encoding="utf-8")

# ---- 1. the drawing itself
STUBS = {
 "android/os/Build.java": "package android.os; public class Build { public static class VERSION { public static final int SDK_INT = Integer.getInteger(\"sdk\", 34); } }",
 "android/content/Context.java": "package android.content; public class Context {}",
 "android/graphics/Typeface.java": "package android.graphics; public class Typeface { public final java.awt.Font f; public Typeface(java.awt.Font f) { this.f = f; } public static Typeface DEFAULT; }",
 "android/graphics/Rect.java": "package android.graphics; public class Rect { public int left, top, right, bottom; }",
 "android/graphics/Path.java": """package android.graphics; import java.awt.geom.*; import java.util.*;
  public class Path { java.awt.Shape s; public boolean isEmpty() { return s == null || s.getBounds2D().isEmpty(); }
   public float[] approximate(float e) { if (android.os.Build.VERSION.SDK_INT < 26) throw new NoSuchMethodError("Path.approximate"); List<Float> o = new ArrayList<>(); float[] c = new float[6]; for (PathIterator i = s.getPathIterator(null, e); !i.isDone(); i.next()) if (i.currentSegment(c) != PathIterator.SEG_CLOSE) { o.add(0f); o.add(c[0]); o.add(c[1]); }
    float[] r = new float[o.size()]; for (int i = 0; i < r.length; i++) r[i] = o.get(i); return r; } }""",
 "android/graphics/Paint.java": """package android.graphics; import java.awt.*; import java.awt.font.*;
  public class Paint { public enum Align { LEFT, CENTER, RIGHT } Align a = Align.LEFT; float z = 12; Typeface t; static final FontRenderContext FRC = new FontRenderContext(null, true, true);
   public void setTextAlign(Align a) { this.a = a; } public Align getTextAlign() { return a; } public void setTextSize(float z) { this.z = z; } public float getTextSize() { return z; } public void setTypeface(Typeface t) { this.t = t; } public Typeface getTypeface() { return t; }
   public void setColor(int c) {} public void setSubpixelText(boolean b) {}
   Shape shape(String s) { return new TextLayout(s, t.f.deriveFont(z), FRC).getOutline(null); } float width(String s) { return new TextLayout(s, t.f.deriveFont(z), FRC).getAdvance(); }
   public LineMetrics line(String s) { return t.f.deriveFont(z).getLineMetrics(s, FRC); }
   public void getTextPath(String s, int a, int b, float x, float y, Path p) { p.s = shape(s); } public void getTextBounds(String s, int a, int b, Rect r) { java.awt.Rectangle q = shape(s).getBounds(); r.left = q.x; r.top = q.y; r.right = q.x + q.width; r.bottom = q.y + q.height; } }""",
 "android/graphics/Canvas.java": """package android.graphics; import java.awt.*; import java.awt.image.*; import java.awt.geom.*;
  public class Canvas { public final BufferedImage i; final Graphics2D g; float tx, ty; public Canvas(int w, int h) { i = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY); g = i.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); }
   public void scrolled(float x, float y) { g.translate(-x, -y); }
   public void drawText(String s, float x, float y, Paint p) { float w = p.width(s); if (p.a == Paint.Align.CENTER) x -= w / 2; if (p.a == Paint.Align.RIGHT) x -= w; g.fill(AffineTransform.getTranslateInstance(x, y).createTransformedShape(p.shape(s))); } }""",
 "android/widget/TextView.java": """package android.widget; import android.graphics.*;
  public class TextView { public int w, h, sx, sy; public final Paint p = new Paint(); CharSequence t = ""; public TextView(android.content.Context c) {} public void setText(CharSequence s) { t = s; } public CharSequence getText() { return t; } public Paint getPaint() { return p; } public int getCurrentTextColor() { return -1; }
   public int getWidth() { return w; } public int getHeight() { return h; } public int getScrollX() { return sx; } public int getScrollY() { return sy; }
   protected void onDraw(Canvas c) { String s = t.toString(); java.awt.font.LineMetrics m = p.line(s); p.setTextAlign(Paint.Align.CENTER); c.drawText(s, sx + w / 2f, sy + h / 2f + (m.getAscent() - m.getDescent()) / 2f, p); p.setTextAlign(Paint.Align.LEFT); }   // by the line box, as Android does
   public void show(Canvas c) { c.scrolled(sx, sy); onDraw(c); } }""",
 "android/widget/Button.java": "package android.widget; public class Button extends TextView { public Button(android.content.Context c) { super(c); } }",
}
RUN = """package PKG; import android.graphics.*; import android.widget.*; import java.awt.image.*; import java.util.*;
public class Run { static double[] off(TextView v) { Canvas c = new Canvas(v.w, v.h); v.show(c); Raster r = c.i.getRaster(); int[] col = new int[v.w], row = new int[v.h]; for (int y = 0; y < v.h; y++) for (int x = 0; x < v.w; x++) { int q = r.getSample(x, y, 0); col[x] = Math.max(col[x], q); row[y] = Math.max(row[y], q); } return new double[] {mid(col) - v.w / 2.0, mid(row) - v.h / 2.0}; }
 static double mid(int[] a) { int p = 0, q = a.length - 1; while (p < q && a[p] < 25) p++; while (q > p && a[q] < 25) q--; return (p + 1 - a[p] / 255.0 + q + a[q] / 255.0) / 2; }
 public static void main(String[] x) throws Exception { List<String> all = new ArrayList<>(); for (char c : "ابتثجحخدذرزسشصضطظعغفقكلمنهويةىءأWDLABCQgj؟٠٧".toCharArray()) all.add("" + c); all.add("١٢"); all.add("10");
  for (String f : x) { java.awt.Font face = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(f)); Typeface t = new Typeface(face); int n = 0; double worst = 0, plain = 0; StringBuilder bad = new StringBuilder();
   for (String s : all) { if (face.canDisplayUpTo(s) >= 0) continue; for (float tv : new float[] {1, 2 / 3f}) for (float letters : new float[] {1, 1.3f}) for (int box : new int[] {48, 93, 160}) for (int kind = 0; kind < KINDS; kind++) {
     TextView[] two = {kind == 1 ? new KEY(null) : new InkText(null), new TextView(null)}; double[][] o = new double[2][]; float side = Math.round(box * tv * letters);
     for (int i = 0; i < 2; i++) { TextView v = two[i]; v.w = v.h = (int) side; v.sx = 700; v.sy = 3; v.p.setTypeface(t); v.p.setTextSize(side * .5f); v.setText(s); o[i] = off(v); }
     double lim = Math.max(1, .03 * side), a = Math.max(Math.abs(o[0][0]), Math.abs(o[0][1])), b = Math.max(Math.abs(o[1][0]), Math.abs(o[1][1])); n++; worst = Math.max(worst, a); if (a > lim) bad.append(s + side + ":" + a + " "); if (b > lim) plain++; } }
   System.out.println(n + "\\t" + String.format(Locale.ROOT, "%.2f", worst) + "\\t" + (int) plain + "\\t" + bad); } } }"""
fonts = [os.environ[k] for k in ("LETTER_FONT",) if os.environ.get(k)]
fonts += sorted(str(p) for p in (ROOT / "android").glob("*/src/main/assets/fonts/Thmanyah*.otf"))[:4]
if shutil.which("fc-match"):
    for name in ("Noto Sans Arabic:lang=ar", "DejaVu Sans:lang=ar", "sans:lang=ar"):
        f = subprocess.run(["fc-match", "-f", "%{file}", name], capture_output=True, text=True).stdout.strip()
        if f.lower().endswith((".ttf", ".otf")) and f not in fonts: fonts.append(f)
if not shutil.which("javac"): check("javac is there", False)
elif not fonts: check("an Arabic font is there to draw with (fonts-noto-core, fonts-dejavu or the private Thmanyah)", False)
else:
    for pkg, src, key, kinds in (("sa.urtv.screensaver", APP, "InkText", 1), ("sa.urtv.home", HOME, "InkText.Key", 2)):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            for n, s in {**STUBS, pkg.replace(".", "/") + "/WordsText.java": f"package {pkg}; public class WordsText extends android.widget.TextView {{ public WordsText(android.content.Context c) {{ super(c); }} }}",   # R-1520: InkText's own parent; its drawing is tests/whole_words_test.py
                         pkg.replace(".", "/") + "/Run.java": RUN.replace("PKG", pkg).replace("KINDS", str(kinds)).replace("KEY", key)}.items():
                (t / "s" / n).parent.mkdir(parents=True, exist_ok=True); (t / "s" / n).write_text(s, encoding="utf-8")
            c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", str(t / "o")] + [str(p) for p in (t / "s").rglob("*.java")] + [str(src / "InkText.java")] + ([str(src / "GlyphCentre.java")] if (src / "GlyphCentre.java").exists() else []), capture_output=True, text=True)
            if c.returncode: check(pkg + ": InkText compiles against the stand-in", False, c.stderr); continue
            r = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", str(t / "o"), pkg + ".Run"] + fonts, capture_output=True, text=True)
            rows = [l.split("\t") for l in r.stdout.splitlines()]
            check(f"{pkg}: the drawing ran with {len(fonts)} fonts", r.returncode == 0 and len(rows) == len(fonts) and any(int(q[0]) >= 400 for q in rows), r.stderr)
            old = subprocess.run(["java", "-Dsdk=22", "-Djava.awt.headless=true", "-cp", str(t / "o"), pkg + ".Run"] + fonts, capture_output=True, text=True)
            worst5 = max([float(l.split("\t")[1]) for l in old.stdout.splitlines()] or [99])
            check(f"R-1200 {pkg}: Android 5 to 7 has no Path.approximate, the letters are drawn all the same ({worst5} px at most)", old.returncode == 0 and worst5 < 12, old.stderr[:300])
            for f, (n, worst, plain, bad) in zip(fonts, rows):
                if int(n) < 400: continue   # a font without most of the letters
                check(f"{pkg}, {Path(f).stem}: {n} boxes, the ink at most {worst} px off its middle", not bad, bad)
                check(f"{pkg}, {Path(f).stem}: the same measure is red for a plain TextView ({plain} boxes)", int(plain) > 30, plain)

# ---- 2. one way in both apps, and everyone asks it
body = lambda s, head: s[s.index(head):s.index("\n    }\n", s.index(head))]
a, h = app("InkText"), home("InkText")
check("the two InkText files measure a letter with the same words", all(body(a, x) == body(h, x) for x in ("static boolean alone(", "private static synchronized float[] ink(")))
check("a letter is measured once for a face and kept; nothing is measured while a page draws", "float[] k = of.get(s); if (k != null) return k;" in a and "of.put(s, k); return k;" in a)
g = app("GameActivity")
for what, ok in {
    "GameActivity.boxed makes an InkText, centred as `centered` is": "TextView boxed(CharSequence s, float size, int color) { return middle(worded(new InkText(this)," in g,
    "the names keyboard, the seconds, the places on the board, the podium and the stage": all(x in g for x in ("TextView v = boxed(s, 48,", 'numView = boxed("",', "rk = boxed(num(rank),", "boxed(num(s.rank(side))", "rk = boxed(num(rank[p])")),
    "a setup page's numbers, and the arrows in the hints' keys": "TextView tv = boxed(row.opts[i], f," in g and "key = middle(worded(new InkText(this), kv[i], 30, words, false))" in g,
    "the letters of tiles and keys (GlyphView)": "InkText.middle(paint, s, getWidth(), getHeight())" in g,
    "the answers' letters (InkLetter)": "InkText.middle(p, t, getWidth(), getHeight())" in app("QuizActivity"),
    "the small pictures' letters (the hive, «خمّن الكلمة», «خانات»): the middle of the box is written, the TV puts the ink there": "s.mid ? InkText.middle(paint, s.text, 0, 0)" in app("GameArt") and (ROOT / "assets/art/scenes.json").read_text(encoding="utf-8").count('"i":1') >= 15,
    "the hive's letters": "InkText.middle(ink, s, 0, 0)" in app("LetterHiveActivity"),
    "the seconds in four games": all("secs = boxed(" in app(n) for n in ("QuizActivity", "AskActivity", "CharadesActivity", "ForeheadActivity")),
    "«رابط»: the words left and the numbers 1-9": "boxed(num(game.remaining(t + 1))" in app("LinkActivity") and "boxed(num(n), 46" in app("LinkActivity"),
    "the steps of how to play; the question mark; the code's six boxes": "a.boxed(a.num(i + 1)" in app("GameHowToView") and 'InkText.middle(t, "؟"' in app("EngineIcons") and "c = new InkText(this)" in app("SettingsActivity"),
    "home: an app's letter icon (tiles, all apps, the icon editor, the phone's page)": "InkText.draw(cv, Monogram.letter(label)" in home("AppArt"),
    "home: the safe page's letters and seconds": "InkText.draw(g, Monogram.letter(app.name), at.centerX(), at.centerY(), p)" in home("SafePage") and "InkText.draw(g, Digits.of(" in home("SafePage"),
    "home: the suggested apps, the PIN's keys, the reciters' letters": "dress(new InkText(this), a.name.substring(0, 1)" in home("SuggestedAppsActivity") and "new InkText.Key(c)" in home("PinUi") and "sa.urtv.home.InkText.draw(" in home("tilawah/MainActivity"),
}.items(): check(what, ok)
left = [p.name + ": " + l.strip()[:90] for d in (APP, HOME) for p in d.rglob("*.java") for l in p.read_text(encoding="utf-8").splitlines()
        if re.search(r"centered\((letter\(|num\(rank|String\.valueOf\([a-z]+\.charAt|\"[^\"\\▲▼◀▶✓×+−]\"|\"[؀-ۿ]\")", l)
        and "centered(num(rank), size, words, true)" not in l]   # a list row's place: on the line of the row's words, no box
check("no letter, place or sign alone in a box is left to the line box", not left, left)
print("ok" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
