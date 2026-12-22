package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/** For tests/perf_frost_test.py: the home's CardFrost on small stand-ins of Android; its drawings are counted, 20 s at a time. */
public final class PerfFrostRun {
    static android.webkit.WebView web;
    static CardFrost frost;
    /** n polls, each followed by the drawing it asked for (if it did) */
    static void run(String what, int n) {
        int drawn = 0;
        for (int i = 0; i < n; i++) {
            Runnable r = frost.next; frost.next = null; r.run();
            if (frost.dirty) { frost.dirty = false; frost.onDraw(new Canvas()); drawn++; }
        }
        System.out.println(what + "=" + drawn);
    }
    public static void main(String[] a) {
        web = new android.webkit.WebView();
        new android.widget.FrameLayout().addView(web, 0, new android.widget.FrameLayout.LayoutParams());
        GlassSource.known = new Bitmap();
        web.answer = "10,10,100,100;110,10,200,100";
        frost = CardFrost.behind(web);
        frost.watch(web);
        run("first", 1);
        run("idle-five-minutes", 15);
        GlassStyle.fill = 0x20FFFFFF; run("look-changed", 1);
        GlassStyle.line = 0x30FFFFFF; run("line-changed", 1);
        GlassSource.known = new Bitmap(); run("photo-changed", 1);
        web.answer = "10,10,100,140"; run("cards-changed", 1);
        frost.y = 40; run("moved", 1);
        frost.trim(); run("after-a-trim", 1);
        run("idle-again", 15);
    }
}
