#!/usr/bin/env python3
"""4.4 speed 8: an idle home does not draw the frost behind its cards every 20 seconds; a new look, photo, place or card size is drawn at the next look.
The home's CardFrost runs on small stand-ins of Android and its drawings are counted.   python3 tests/perf_frost_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

STUBS = {
 "android/content/Context": "package android.content; public class Context { public android.content.res.Resources getResources() { return new android.content.res.Resources(); } public Context getApplicationContext() { return this; } }",
 "android/content/res/Resources": "package android.content.res; public class Resources { public android.util.DisplayMetrics getDisplayMetrics() { return new android.util.DisplayMetrics(); } }",
 "android/util/DisplayMetrics": "package android.util; public class DisplayMetrics { public float density = 2f; public int heightPixels = 1080; }",
 "android/util/Log": "package android.util; public class Log { public static int i(String a, String b) { return 0; } }",
 "android/graphics/Bitmap": "package android.graphics; public class Bitmap { public int getWidth() { return 240; } public int getHeight() { return 135; } }",
 "android/graphics/Shader": "package android.graphics; public class Shader { public enum TileMode { CLAMP } public void setLocalMatrix(Matrix m) {} }",
 "android/graphics/BitmapShader": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b, TileMode x, TileMode y) {} }",
 "android/graphics/Matrix": "package android.graphics; public class Matrix { public void setScale(float x, float y) {} public boolean postTranslate(float x, float y) { return true; } }",
 "android/graphics/RectF": "package android.graphics; public class RectF { public void set(float a, float b, float c, float d) {} public void inset(float x, float y) {} }",
 "android/graphics/Canvas": "package android.graphics; public class Canvas { public void drawRoundRect(RectF r, float x, float y, Paint p) {} }",
 "android/graphics/Paint": "package android.graphics; public class Paint { public static final int FILTER_BITMAP_FLAG = 1, ANTI_ALIAS_FLAG = 2, DITHER_FLAG = 4; public enum Style { STROKE } int color = 0xFF000000; float w; public Paint(int f) {} public void setColor(int c) { color = c; } public int getColor() { return color; } public void setStyle(Style s) {} public void setStrokeWidth(float x) { w = x; } public float getStrokeWidth() { return w; } public Shader setShader(Shader s) { return s; } }",
 "android/view/View": "package android.view; public class View { public static final int IMPORTANT_FOR_ACCESSIBILITY_NO = 2; public Runnable next; public boolean dirty; public int y; ViewGroup parent; ViewGroup.LayoutParams lp; int vis; android.content.Context c; public View() { this(new android.content.Context()); } public View(android.content.Context c) { this.c = c; } public interface OnLayoutChangeListener { void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob); } public void addOnLayoutChangeListener(OnLayoutChangeListener l) {} public ViewGroup getParent() { return parent; } public android.content.Context getContext() { return c; } public ViewGroup.LayoutParams getLayoutParams() { return lp; } public void setLayoutParams(ViewGroup.LayoutParams p) { lp = p; } public void setFocusable(boolean f) {} public void setImportantForAccessibility(int i) {} public void setWillNotDraw(boolean b) {} public void invalidate() { dirty = true; } public boolean post(Runnable r) { next = r; return true; } public boolean postDelayed(Runnable r, long ms) { next = r; return true; } public boolean removeCallbacks(Runnable r) { next = null; return true; } public boolean isAttachedToWindow() { return true; } protected void onDetachedFromWindow() {} protected void onDraw(android.graphics.Canvas c) {} public int getVisibility() { return vis; } public void setVisibility(int v) { vis = v; } public void getLocationInWindow(int[] at) { at[0] = 0; at[1] = y; } public View getRootView() { return this; } public int getWidth() { return 1920; } public int getHeight() { return 1080; } }",
 "android/view/ViewGroup": "package android.view; public class ViewGroup extends View { public static class LayoutParams { public int width, height; public LayoutParams() {} public LayoutParams(LayoutParams p) {} } public static class MarginLayoutParams extends LayoutParams { public int leftMargin, topMargin, rightMargin, bottomMargin; public MarginLayoutParams() {} public MarginLayoutParams(MarginLayoutParams p) {} } public int indexOfChild(View v) { return 0; } public void addView(View v, int i, LayoutParams p) { v.parent = this; v.lp = p; } }",
 "android/widget/FrameLayout": "package android.widget; public class FrameLayout extends android.view.ViewGroup { public static class LayoutParams extends android.view.ViewGroup.MarginLayoutParams { public int gravity; public LayoutParams() {} public LayoutParams(LayoutParams p) {} } }",
 "android/webkit/WebView": "package android.webkit; public class WebView extends android.view.View { public interface Got { void onReceiveValue(String v); } public String answer; public int asked; public WebChromeClient client; public void setWebChromeClient(WebChromeClient c) { client = c; } public void evaluateJavascript(String js, Got g) { asked++; g.onReceiveValue(answer); } }",
 "android/webkit/WebChromeClient": "package android.webkit; public class WebChromeClient { public boolean onConsoleMessage(ConsoleMessage m) { return false; } }",
 "android/webkit/ConsoleMessage": "package android.webkit; public class ConsoleMessage { final String m; public ConsoleMessage(String m) { this.m = m; } public String message() { return m; } }",
 "sa/urtv/home/BuildConfig": "package sa.urtv.home; class BuildConfig { static final boolean DEBUG = false; }",
 "sa/urtv/home/FavBar": "package sa.urtv.home; class FavBar { static int px(int v, int h) { return v; } }",
 "sa/urtv/home/HomeGrid": "package sa.urtv.home; class HomeGrid { static final int RADIUS = 24; }",
 "sa/urtv/home/Ram": "package sa.urtv.home; class Ram { static boolean low(android.content.Context c) { return false; } }",
 "sa/urtv/home/LayoutProbe": "package sa.urtv.home; class LayoutProbe { static final String TAG = \"\"; static void frost(CardFrost f) { f.cardsInWindow(); } }",
 "sa/urtv/home/GlassSource": "package sa.urtv.home; class GlassSource { static android.graphics.Bitmap known; static String lookName(android.content.Context c) { return \"glass\"; } static boolean light(android.content.Context c) { return false; } static android.graphics.Bitmap backdropKnown() { return known; } static android.graphics.Bitmap backdrop(android.content.Context c) { return known; } }",
 "sa/urtv/home/CardGlass": "package sa.urtv.home; class CardGlass { static String word = \"a\"; static int told; static CardGlass home(android.view.View v, Runnable made) { return new CardGlass(); } String key() { return word; } void only(int n) {} void trim() {} void draw(android.graphics.Canvas c, int i, android.graphics.RectF r, float radius, int level) {} static void tell(android.webkit.WebView w, android.view.View v, CardGlass g, float[][] k) { told++; } }",
 "sa/urtv/home/GlassStyle": "package sa.urtv.home; class GlassStyle { static int level = -1; static int cardGlass() { return level; } static final int CARDS = 1; static int fill = 0x10FFFFFF, line = 0x20FFFFFF; static class Material { int fill, line; } static Material material(String l, boolean light, int part) { Material m = new Material(); m.fill = fill; m.line = line; return m; } }",
}
WANT = {"first": ("the first look draws it", 1), "idle-five-minutes": ("five idle minutes: nothing drawn (it was 15 times)", 0), "look-changed": ("another look: drawn at once", 1),
        "line-changed": ("another line alone: drawn too", 1), "photo-changed": ("another photo behind it", 1), "cards-changed": ("a card of another size", 1),
        "moved": ("it slid with its parent, with no layout: the photo's piece is right again", 1), "after-a-trim": ("the backdrop taken back after a trim", 1), "idle-again": ("idle again: nothing", 0),
        "data-came": ("a card's data came late: its glass is drawn round it at the page's own word, no waiting for the next look (20 s)", 1), "other-lines": ("the page's other console lines ask nothing", 0),
        "level-chosen": ("R-1420 a level of «زجاج البطاقات»: drawn at the next look", 1), "level-idle": ("five idle minutes in it: nothing drawn", 0), "level-photo": ("another photo behind that glass", 1), "level-gone": ("each look's own again", 1),
        "said-the-same": ("said again with nothing moved: nothing drawn", 0)}
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    src = []
    for n, body in STUBS.items():
        p = Path(tmp) / "s" / f"{n}.java"; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(body, encoding="utf-8"); src.append(str(p))
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp + "/o", *src, str(H / "CardFrost.java"), str(ROOT / "tests/PerfFrostRun.java")], capture_output=True, text=True)
    check("the home's CardFrost compiles on the stand-ins", r.returncode == 0, r.stderr[-900:])
    out = subprocess.run(["java", "-cp", tmp + "/o", "sa.urtv.home.PerfFrostRun"], capture_output=True, text=True, timeout=60) if r.returncode == 0 else None
got = dict(l.split("=", 1) for l in out.stdout.split("\n") if "=" in l) if out else {}
for k, (what, v) in WANT.items(): check(what, got.get(k) == str(v), got.get(k) or (out.stderr[-400:] if out else ""))
sys.exit(1 if failed else 0)
