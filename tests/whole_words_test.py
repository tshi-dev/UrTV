#!/usr/bin/env python3
"""R-1520: the words of our pages are drawn whole. In our face the arm of a first «ك» and the tail of a last «ر», «ج» or «ي» stand outside the width Android measures, and a TextView cuts its
drawing at its padding, so «كيف تلعبون؟» lost its arm on every game's page. The two apps' own WordsText.java run here against a small stand-in for Android's TextView (it cuts as
Android's does): the plain one must lose ink, WordsText none, in the same place; words that do not fit, or that move, are Android's as before. Then: every page makes its words with it.
Run: python3 tests/whole_words_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
read = lambda p: p.read_text(encoding="utf-8") if p.exists() else ""

STUBS = {
 "android/content/Context.java": "package android.content; public class Context {}",
 "android/util/AttributeSet.java": "package android.util; public interface AttributeSet {}",
 "android/text/TextUtils.java": "package android.text; public class TextUtils { public enum TruncateAt { START, MIDDLE, END, MARQUEE } }",
 "android/graphics/drawable/Drawable.java": "package android.graphics.drawable; public class Drawable {}",
 "android/graphics/Paint.java": "package android.graphics; public class Paint { public int[] drawableState; public int color; public void setColor(int c) { color = c; } }",
 # one line of pixels: what was painted, inside the clip
 "android/graphics/Canvas.java": """package android.graphics; public class Canvas { public final boolean[] on = new boolean[400]; float tx = 100; int l = 0, r = 400; java.util.ArrayDeque<float[]> kept = new java.util.ArrayDeque<>();
   public int save() { kept.push(new float[] {tx, l, r}); return 0; } public void restore() { float[] k = kept.pop(); tx = k[0]; l = (int) k[1]; r = (int) k[2]; } public void translate(float x, float y) { tx += x; }
   public void clip(float a, float b) { l = Math.max(l, Math.round(tx + a)); r = Math.min(r, Math.round(tx + b)); } public void fill(float a, float b) { for (int x = Math.max(l, Math.round(tx + a)); x < Math.min(r, Math.round(tx + b)); x++) on[x] = true; }
   public String seen() { int a = 0, b = 399; while (a < 399 && !on[a]) a++; while (b > 0 && !on[b]) b--; return (a - 100) + ".." + (b + 1 - 100); } }""",
 # words of `wide` px whose ink stands 7 px out on both sides
 "android/text/Layout.java": "package android.text; public class Layout { public float wide = 100; public int lines = 1; public int getHeight() { return 40 * lines; } public int getLineCount() { return lines; } public float getLineWidth(int i) { return wide; } public void draw(android.graphics.Canvas c) { c.fill(-7, wide + 7); } }",
 "android/view/View.java": "package android.view; public class View { ViewGroup up; public View(android.content.Context c) {} public ViewGroup getParent() { return up; } protected void onAttachedToWindow() {} public void attach() { onAttachedToWindow(); } }",
 "android/view/ViewGroup.java": "package android.view; import java.util.*; public class ViewGroup extends View { final List<View> in = new ArrayList<>(); boolean cut = true; public ViewGroup(android.content.Context c) { super(c); } public ViewGroup add(View... v) { for (View x : v) { x.up = this; in.add(x); } return this; } public int getChildCount() { return in.size(); } public View getChildAt(int i) { return in.get(i); } public boolean getClipChildren() { return cut; } public void setClipChildren(boolean c) { cut = c; } }",
 "android/widget/ImageView.java": "package android.widget; public class ImageView extends android.view.View { public enum ScaleType { FIT_CENTER, CENTER_INSIDE, FIT_XY, CENTER_CROP, CENTER, MATRIX } public ScaleType t = ScaleType.FIT_CENTER; public ImageView(android.content.Context c) { super(c); } public ScaleType getScaleType() { return t; } }",
 "android/widget/TextView.java": """package android.widget; import android.graphics.*; import android.graphics.drawable.Drawable; import android.text.*;
  public class TextView extends android.view.View { public Layout l = new Layout(); public int w = 100, h = 40, pad = 0, long_ = 4; public TextUtils.TruncateAt cut; public Object moves; public Drawable beside; final Paint p = new Paint();
   public TextView(android.content.Context c) { super(c); } public TextView(android.content.Context c, android.util.AttributeSet a) { super(c); }
   public Layout getLayout() { return l; } public int length() { return long_; } public TextUtils.TruncateAt getEllipsize() { return cut; } public Object getMovementMethod() { return moves; } public Drawable[] getCompoundDrawables() { return new Drawable[] {null, null, beside, null}; }
   public int getWidth() { return w + 2 * pad; } public int getHeight() { return h; } public int getCompoundPaddingLeft() { return pad; } public int getCompoundPaddingRight() { return pad; } public int getCompoundPaddingTop() { return 0; } public int getCompoundPaddingBottom() { return 0; }
   public int getTotalPaddingTop() { return 0; } public Paint getPaint() { return p; } public int getCurrentTextColor() { return 5; } public int[] getDrawableState() { return new int[0]; }
   protected void onDraw(Canvas c) { c.save(); c.clip(pad, pad + w); c.translate(pad, 0); l.draw(c); c.restore(); } public String show() { Canvas c = new Canvas(); onDraw(c); return c.seen(); } }""",
}
RUN = """package PKG; import android.widget.*; import android.view.*; import android.text.TextUtils;
public class Run { static void say(String n, Object v) { System.out.println(n + "\\t" + v); }
 public static void main(String[] a) { TextView p = new TextView(null), t = new WordsText(null); say("plain", p.show()); say("whole", t.show()); t.pad = p.pad = 24; say("plain in a padded box", p.show()); say("whole in a padded box", t.show());
  t = new WordsText(null, null); t.l.wide = 130; say("too wide", t.show()); t = new WordsText(null); t.l.lines = 2; say("too tall", t.show()); t = new WordsText(null); t.cut = TextUtils.TruncateAt.MARQUEE; say("it runs", t.show()); t = new WordsText(null); t.moves = ""; say("it scrolls", t.show());
  t = new WordsText(null); t.cut = TextUtils.TruncateAt.END; say("it may end in dots, and fits", t.show());
  ViewGroup g; t = new WordsText(null); g = new ViewGroup(null).add(t, new TextView(null), new View(null), new ImageView(null)); t.attach(); say("a row of words", g.getClipChildren());
  t = new WordsText(null); g = new ViewGroup(null).add(t, new ViewGroup(null)); t.attach(); say("a row with a list", g.getClipChildren());
  ImageView i = new ImageView(null); i.t = ImageView.ScaleType.CENTER_CROP; t = new WordsText(null); g = new ViewGroup(null).add(t, i); t.attach(); say("a row with a photo that fills its box", g.getClipChildren()); } }"""
WANT = {"plain": "0..100", "whole": "-7..107", "plain in a padded box": "24..124", "whole in a padded box": "17..131", "too wide": "0..100", "too tall": "0..100", "it runs": "0..100", "it scrolls": "0..100",
        "it may end in dots, and fits": "-7..107", "a row of words": "false", "a row with a list": "true", "a row with a photo that fills its box": "true"}
if not shutil.which("javac"): check("javac is there", False)
else:
    for pkg, src in (("sa.urtv.screensaver", APP), ("sa.urtv.home", HOME)):
        if not (src / "WordsText.java").exists(): check(pkg + ": WordsText is there", False); continue
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            for n, s in {**STUBS, "Run.java": RUN.replace("PKG", pkg)}.items():
                (t / "s" / n).parent.mkdir(parents=True, exist_ok=True); (t / "s" / n).write_text(s, encoding="utf-8")
            c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", str(t / "o")] + [str(p) for p in (t / "s").rglob("*.java")] + [str(src / "WordsText.java")], capture_output=True, text=True)
            if c.returncode: check(pkg + ": WordsText compiles against the stand-in", False, c.stderr); continue
            r = subprocess.run(["java", "-cp", str(t / "o"), pkg + ".Run"], capture_output=True, text=True)
            got = dict(l.split("\t") for l in r.stdout.splitlines())
            for k, v in WANT.items(): check(f"{pkg}: {k}: {v}", got.get(k) == v, got.get(k, r.stderr))
code = lambda s: re.sub(r"^\s*(/?\*|//).*$", "", s, flags=re.M)
check("the two apps' WordsText are one", code(read(APP / "WordsText.java")).split("\n", 1)[-1] == code(read(HOME / "WordsText.java")).split("\n", 1)[-1] != "")

# ---- every page asks it. The rest: clocks and bars that centre their own line, the home's rows and cards, and the page that must open when all else fails
KEEP = {"PlainClock", "Say", "TakkaStrip", "TvosHub", "KickoffTry", "AppOptions", "Box", "ControlCenter", "CouchHome", "HomeNotice", "MainActivity", "MarketBoard", "NowCard", "Pill", "PinUi", "PlainLook", "SafePage", "SideCol", "SportTop", "TvosHome"}
plain = {p.stem for d in (APP, HOME) for p in d.rglob("*.java") if "new TextView(" in read(p)}
check("no other page makes a plain TextView", plain <= KEEP, sorted(plain - KEEP))
lay = [p.name for p in (ROOT / "android/launcher/src/main/res/layout").glob("*.xml") if re.search(r"<TextView\b", read(p))]
check("nor do the layout files", not lay, lay)
ga, box = read(APP / "GameActivity.java"), read(HOME / "Box.java")
check("a game's words that begin at the page's edge have room on both sides, in the same place", "atEdge(" in ga and ga.count("atEdge(") >= 5)
check("the setup's box: its title is whole, and the words that scroll keep their own cut", "title = new WordsText(c);" in box and "box.setClipChildren(false);" in box and "setClipBounds(new android.graphics.Rect(0, 0, w, h));" in box)
check("the rescue app, which takes the box, takes WordsText with it", "'WordsText.java'" in read(ROOT / "android/rescue/build.gradle"))
check("InkText (a letter alone) is a WordsText for the words it does not centre", all("class InkText extends WordsText" in read(d / "InkText.java") for d in (APP, HOME)))
print("ok" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
