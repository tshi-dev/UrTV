#!/usr/bin/env python3
"""R-1387 and R-1388, the cards' glass of the home (CardGlass) run on small stand-ins of Android: the colours the page is told are read on the glass's own thread, once for a card's picture and
never on the screen's thread; and when the memory is short every picture is really let go, in every look.   python3 tests/card_glass_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
read = lambda n: (H / f"{n}.java").read_text(encoding="utf-8")
def body(s, head):
    if head not in s: return ""
    i = s.index(head) + len(head); n = 1; j = i
    while n and j < len(s): n += {"{": 1, "}": -1}.get(s[j], 0); j += 1
    return s[i:j]

STUBS = {
 "android/content/Context": "package android.content; public class Context { public android.content.res.Resources getResources() { return new android.content.res.Resources(); } public Context getApplicationContext() { return this; } }",
 "android/content/res/Resources": "package android.content.res; public class Resources { public android.util.DisplayMetrics getDisplayMetrics() { return new android.util.DisplayMetrics(); } }",
 "android/util/DisplayMetrics": "package android.util; public class DisplayMetrics { public float density = 2f; public int widthPixels = 1920, heightPixels = 1080; }",
 "android/os/SystemClock": "package android.os; public class SystemClock { public static long uptimeMillis() { return System.nanoTime() / 1000000; } }",
 "android/graphics/Bitmap": "package android.graphics; public class Bitmap { public enum Config { ARGB_8888, RGB_565 } public static int read; public static Bitmap last; int[] px; int w = 240, h = 135; public Bitmap() {} "
   "public static Bitmap createBitmap(int[] p, int w, int h, Config c) { Bitmap b = new Bitmap(); b.px = p.clone(); b.w = w; b.h = h; last = b; return b; } public static Bitmap createBitmap(int w, int h, Config c) { return createBitmap(new int[w * h], w, h, c); } "
   "public static Bitmap createScaledBitmap(Bitmap b, int w, int h, boolean f) { return createBitmap(w, h, Config.ARGB_8888); } public int getWidth() { return w; } public int getHeight() { return h; } public int getGenerationId() { return 1; } public boolean isRecycled() { return false; } public void recycle() {} "
   "public void getPixels(int[] o, int off, int st, int x, int y, int cw, int ch) { if (!Thread.currentThread().getName().equals(\"card-glass\")) read++; for (int j = 0; j < ch; j++) for (int i = 0; i < cw; i++) o[off + j * st + i] = px == null ? 0 : px[(y + j) * w + x + i]; } }",
 "android/graphics/BitmapFactory": "package android.graphics; public class BitmapFactory { public static class Options { public Bitmap.Config inPreferredConfig; } public static Bitmap decodeFile(String f, Options o) { return null; } }",
 "android/graphics/Shader": "package android.graphics; public class Shader { public enum TileMode { CLAMP, REPEAT } public void setLocalMatrix(Matrix m) {} }",
 "android/graphics/BitmapShader": "package android.graphics; public class BitmapShader extends Shader { public static Object last; final Bitmap held; public BitmapShader(Bitmap b, TileMode x, TileMode y) { held = b; last = this; } }",
 "android/graphics/Matrix": "package android.graphics; public class Matrix { public void setScale(float x, float y) {} public boolean postTranslate(float x, float y) { return true; } }",
 "android/graphics/RectF": "package android.graphics; public class RectF { public float left, top, right, bottom; public RectF() {} public RectF(float a, float b, float c, float d) { left = a; top = b; right = c; bottom = d; } public float width() { return right - left; } public float height() { return bottom - top; } }",
 "android/graphics/Canvas": "package android.graphics; public class Canvas { public Canvas() {} public Canvas(Bitmap b) {} public void drawRoundRect(RectF r, float x, float y, Paint p) {} public void drawColor(int c) {} public void drawBitmap(Bitmap b, Object s, RectF r, Paint p) {} }",
 "android/graphics/Paint": "package android.graphics; public class Paint { public static final int FILTER_BITMAP_FLAG = 1, ANTI_ALIAS_FLAG = 2, DITHER_FLAG = 4; Shader s; public Paint(int f) {} public void setColor(int c) {} public void setAlpha(int a) {} public Shader setShader(Shader x) { return s = x; } }",
 "android/view/View": "package android.view; public class View { final java.util.concurrent.LinkedBlockingQueue<Runnable> q = new java.util.concurrent.LinkedBlockingQueue<>(); android.content.Context c; public View(android.content.Context c) { this.c = c; } public android.content.Context getContext() { return c; } "
   "public android.content.res.Resources getResources() { return c.getResources(); } public View getRootView() { return this; } public int getWidth() { return 1920; } public int getHeight() { return 1080; } public void getLocationInWindow(int[] a) { a[0] = a[1] = 0; } public boolean isShown() { return true; } "
   "public void invalidate() {} public void postInvalidateOnAnimation() {} public boolean post(Runnable r) { q.add(r); return true; } public boolean postDelayed(Runnable r, long ms) { return post(r); } public int run() { int n = 0; Runnable r; while ((r = q.poll()) != null) { r.run(); n++; } return n; } }",
 "android/webkit/WebView": "package android.webkit; public class WebView extends android.view.View { public String last = \"\"; public WebView() { super(new android.content.Context()); } public void evaluateJavascript(String js, Object got) { last = js; } }",
 "sa/urtv/home/Ram": "package sa.urtv.home; class Ram { static boolean low(android.content.Context c) { return false; } }",
 "sa/urtv/home/ScenePlan": "package sa.urtv.home; class ScenePlan { static float[] under(int w, int h, int[] f, int sw, int sh) { return null; } }",
 "sa/urtv/home/SportGlass": "package sa.urtv.home; class SportGlass { interface Scene { android.graphics.Bitmap picture(); int[] frame(); } }",
 "sa/urtv/home/GlassSource": "package sa.urtv.home; class GlassSource { static String stamp(android.content.Context c) { return \"s\"; } static java.io.File photo(android.content.Context c) { return new java.io.File(\"none\"); } static android.graphics.Bitmap backdrop(android.content.Context c) { return null; } }",
}
WANT = {"read": ("R-1387 the page is told the colours with no picture read on the screen's thread", "0 told=2 copies=1"),
        "colours": ("... and they are the colours of each card's glass; before a picture is there, its block's", "True block=true"),
        "trimmed": ("R-1388 a trim lets the last drawn picture go, and what stands behind it", "True let=true"),
        "again": ("... and the next drawing makes it again", "True copies=2"),
        "scene": ("... a scene that left the screen is not held by the glass", "True true 0")}
got = {}
if not shutil.which("javac"): print("SKIP the run: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        src = []
        for n, text in STUBS.items():
            p = Path(tmp) / "s" / f"{n}.java"; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(text, encoding="utf-8"); src.append(str(p))
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp + "/o", *src, *(str(H / f"{n}.java") for n in ("CardGlass", "LiquidGlass", "GlassStyle")), str(ROOT / "tests/CardGlassRun.java")], capture_output=True, text=True)
        check("the home's CardGlass compiles on the stand-ins", r.returncode == 0, r.stderr[-1500:])
        out = subprocess.run(["java", "-cp", tmp + "/o", "sa.urtv.home.CardGlassRun"], capture_output=True, text=True, timeout=120) if r.returncode == 0 else None
        if out: got = dict(l.split("=", 1) for l in out.stdout.splitlines() if "=" in l)
        for k, (what, v) in WANT.items(): check(what, got.get(k, "").lower() == v.lower(), got.get(k) or (out.stderr[-600:] if out else ""))
card, couch, main = read("CardGlass"), read("CouchGlass"), read("MainActivity")
check("R-1387 what the page is told reads no picture: only words already made", "getPixels" not in body(card, "static void tell(android.webkit.WebView page, View host, CardGlass glass, float[][] cards) {") + body(card, "private String ground(int i, int level) {") and card.count("getPixels(") == 1)
check("R-1388 every look's cards let go when the memory is short, not only the side cards' page", "p.liquid.trim();" in body(couch, "void trim() {") and "if (couch != null) couch.glass.trim(); if (tv != null) tv.glass.trim();" in body(main, "public void onTrimMemory(int level) {"))
print(f"\n{failed} failed" if failed else "\nall passed")
sys.exit(1 if failed else 0)
