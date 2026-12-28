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
    /** the page wrote a line on its console, between two looks */
    static void said(String what, String line) {
        if (web.client != null) web.client.onConsoleMessage(new android.webkit.ConsoleMessage(line));
        System.out.println(what + "=" + (frost.dirty ? 1 : 0));
        if (frost.dirty) { frost.dirty = false; frost.onDraw(new Canvas()); }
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
        GlassStyle.level = 1; run("level-chosen", 1); run("level-idle", 15);
        CardGlass.word = "b"; run("level-photo", 1);
        GlassStyle.level = -1; run("level-gone", 1);
        web.answer = "10,10,100,190"; said("data-came", "UrTVRects {\"id\":\"cards\"}");
        int before = web.asked;
        said("other-lines", "hello");
        if (web.asked != before) System.out.println("other-lines=asked");
        said("said-the-same", "UrTVRects {}");
    }
}
