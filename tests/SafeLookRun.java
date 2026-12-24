package sa.urtv.home;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.os.Handler;
import android.os.SystemClock;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/** tests/safe_look_test.py: the photo behind the safe pages (PhotoGround, with tests/SafeLookStubs.txt for Android) and the page's measures and D-pad (SafePlan). */
public final class SafeLookRun {
    private static void check(String name, boolean ok, Object got) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + got)); }

    private static final Context C = new Context();
    private static final File MARK = new File(C.files, "photo-t");

    /** the main thread's turns, until the thread that reads has come to its end or stands with its photo, and what it posted is done */
    private static void turn() throws Exception {
        for (int quiet = 0, n = 0; quiet < 3 && n < 4_000; n++) {
            Runnable r = Handler.WAITS.poll(5, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (r != null) { r.run(); quiet = 0; } else if (!reading() || SystemClock.slept > 0) quiet++;
        }
    }

    private static boolean reading() { for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().equals("photo-ground")) return true; return false; }

    /** the thread's end (its two seconds pass at once) */
    private static void over() throws Exception { SystemClock.GO.release(100); for (int i = 0; i < 400 && reading(); i++) Thread.sleep(5); SystemClock.GO.drainPermits(); }

    private static Canvas draw(PhotoGround g) { Canvas c = new Canvas(); g.draw(c); return c; }

    private static PhotoGround fresh(String how, PhotoGround.May may) {
        BitmapFactory.how = how; BitmapFactory.made = null; BitmapFactory.thread = ""; BitmapFactory.meanwhile = null; AssetManager.opened = 0; SystemClock.slept = 0; Handler.WAITS.clear();
        PhotoGround g = PhotoGround.dusk(C, "t", may);
        g.setBounds(0, 0, 1920, 1080);
        return g;
    }

    /** the page's own colours and the shade, and nothing else */
    private static boolean colours(Canvas c) {
        if (c.photos != 0 || c.grounds.size() != 2) return false;
        Paint p = c.grounds.get(0);
        return p.shader instanceof LinearGradient && Arrays.equals(((LinearGradient) p.shader).colors, PhotoGround.DUSK_COLORS);
    }

    private static volatile Throwable fell;   // what no one caught on a thread: on a TV that is the end of the process

    public static void main(String[] a) throws Exception {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> { if (Thread.currentThread().getName().equals("main")) { e.printStackTrace(); System.exit(2); } fell = e; });
        photo();
        plan();
    }

    private static void photo() throws Exception {
        PhotoGround g = fresh("ok", null);
        check("nothing is read before the page's first picture", AssetManager.opened == 0 && Handler.WAITS.isEmpty(), AssetManager.opened);
        Canvas first = draw(g);
        check("the first picture is the colours alone, and still nothing is read while it is drawn", colours(first) && AssetManager.opened == 0, first.photos);
        final boolean[] marked = {false};
        BitmapFactory.meanwhile = () -> marked[0] = MARK.isFile();
        turn();
        Bitmap b = BitmapFactory.made;
        check("then the packed photo is read, on a thread of its own", BitmapFactory.thread.equals("photo-ground") && PhotoGround.DUSK.equals(AssetManager.last), BitmapFactory.thread + " " + AssetManager.last);
        check("a small copy: 960 x 540 at most, two bytes a pixel", b != null && b.w <= 960 && b.h <= 540 && b.w > 480 && b.config == Bitmap.Config.RGB_565, b == null ? null : b.w + "x" + b.h + " " + b.config);
        check("it is on the page", g.hasPhoto() && draw(g).photos == 1, g.hasPhoto());
        check("while it is read and first drawn a mark says so", marked[0] && MARK.isFile() && SystemClock.slept == PhotoGround.PROVEN_MS, marked[0]);
        over();
        check("the mark is gone when the photo has stood there", !MARK.exists(), "still there");
        Canvas c = draw(g);
        check("it comes in over the colours, slowly", c.grounds.size() == 2 && Handler.WAITS.size() > 0, Handler.WAITS.size());
        SystemClock.now += PhotoGround.FADE_MS;
        Handler.WAITS.clear();
        draw(g);
        check("and then nothing is drawn again and again", Handler.WAITS.isEmpty(), Handler.WAITS.size());
        check("it covers the whole screen, also a 4:3 one", covers(g, 1920, 1080) && covers(g, 960, 540) && covers(g, 1440, 1080), "a gap");
        g.shift(0.05f, -0.06f, 1.05f);
        check("moved for the screensaver it still does", covers(g, 1920, 1080) && covers(g, 1440, 1080), "a gap");
        g.setVisible(false, false);
        check("nobody sees the page: the photo is let go", !g.hasPhoto() && colours(draw(g)), g.hasPhoto());
        Handler.WAITS.clear();
        g.setVisible(true, false);

        for (String how : new String[] {"missing", "broken", "half", "memory", "runtime", "library"}) {
            g = fresh(how, null);
            draw(g);
            Throwable t = null;
            try { turn(); over(); turn(); } catch (Throwable e) { t = e; }
            check("a photo that cannot be read (" + how + "): the colours stay, nothing is thrown, no mark is left, and it is not asked for again", t == null && fell == null && AssetManager.opened > 0 && !g.hasPhoto() && colours(draw(g)) && Handler.WAITS.isEmpty() && !MARK.exists() && !reading(), t + " " + fell);
            fell = null;
        }
        g = fresh("ok", null);
        C.files = new File(C.files, "none");
        draw(g); turn(); over(); turn();
        check("a storage that takes no mark: the colours, never a photo without one", !g.hasPhoto() && AssetManager.opened == 0 && colours(draw(g)), g.hasPhoto());
        C.files = C.files.getParentFile();

        g = fresh("ok", null);
        g.photo(false);
        draw(g); turn();
        check("a page that wants no photo (a light home fell): nothing is read at all", AssetManager.opened == 0 && colours(draw(g)), AssetManager.opened);
        g.photo(true);
        draw(g);
        g.photo(false);
        turn();
        check("...nor when it says so right after its first picture", AssetManager.opened == 0 && !g.hasPhoto(), AssetManager.opened);
        g.photo(true);
        draw(g); turn();
        check("...and has it again when it is asked to", g.hasPhoto(), "none");
        over();
        g.photo(false);
        check("a page that had one and wants none lets it go at once", !g.hasPhoto() && colours(draw(g)), g.hasPhoto());

        g = fresh("ok", null);
        BitmapFactory.meanwhile = () -> { };
        draw(g);
        Handler.WAITS.poll().run();   // the thread starts
        for (int i = 0; i < 400 && SystemClock.slept == 0; i++) Thread.sleep(5);
        g.setVisible(false, false);
        turn(); over();
        check("a photo that comes when the page is gone is dropped", !g.hasPhoto(), g.hasPhoto());

        final boolean[] says = {false};
        final String[] on = {""};
        PhotoGround.May may = () -> { on[0] = Thread.currentThread().getName(); return says[0]; };
        g = fresh("ok", may);
        draw(g); turn(); over();
        check("a home that may have none (HomeCare.fell) is asked on the thread, and then nothing is read", on[0].equals("photo-ground") && AssetManager.opened == 0 && !g.hasPhoto(), on[0]);
        g = fresh("ok", () -> { throw new IllegalStateException(); });
        draw(g); turn(); over();
        check("the question fails: the colours", !g.hasPhoto() && AssetManager.opened == 0, g.hasPhoto());

        Files.write(MARK.toPath(), "440 40".getBytes("US-ASCII"));   // another process of this version wrote it and never came to its end
        g = fresh("ok", null);
        draw(g); turn(); over();
        check("the process ended while the photo was read or first drawn: this version draws the colours alone there from then on", !g.hasPhoto() && AssetManager.opened == 0 && MARK.isFile() && colours(draw(g)), g.hasPhoto());
        PhotoGround other = PhotoGround.night(C, "other", null);
        other.setBounds(0, 0, 1920, 1080);
        draw(other); turn();
        check("another page's photo is its own matter", other.hasPhoto() && PhotoGround.NIGHT.equals(AssetManager.last), other.hasPhoto());
        over();
        for (String old : new String[] {"439 40", "", "garbage", "440 41"}) {
            Files.write(MARK.toPath(), old.getBytes("US-ASCII"));
            g = fresh("ok", null);
            draw(g); turn();
            check("a mark of an older version, of nobody or of this process (" + old + ") keeps no photo away", g.hasPhoto(), "none");
            over();
        }
        check("a photo's halving: never larger than the most", PhotoGround.sample(960, 540) == 1 && PhotoGround.sample(961, 540) == 2 && PhotoGround.sample(1920, 1080) == 2 && PhotoGround.sample(3840, 2160) == 4 && PhotoGround.sample(540, 1080) == 2, "");
    }

    private static boolean covers(PhotoGround g, int w, int h) {
        g.setBounds(0, 0, w, h);
        Canvas c = draw(g);
        return c.photos == 1 && c.at.left <= 0.01f && c.at.top <= 0.01f && c.at.right >= w - 0.01f && c.at.bottom >= h - 0.01f;
    }

    private static final int F = SafePlan.FORWARD, B = SafePlan.BACK, U = SafePlan.UP, D = SafePlan.DOWN;

    /** where the focus is after these presses, from the page's first; the page's memory of the last button and app as SafePage keeps it */
    private static String walk(int buttons, int apps, int... keys) {
        int at = SafePlan.first(buttons, apps), lastB = 0, lastA = 0;
        for (int way : keys) {
            if (at >= buttons) lastA = at - buttons; else if (at >= 0) lastB = at;
            at = SafePlan.go(at, way, buttons, apps, lastB, lastA);
        }
        return at < 0 ? "none" : at < buttons ? "button " + at : "app " + (at - buttons);
    }

    private static int[] times(int n, int way, int... after) { int[] out = new int[n + after.length]; Arrays.fill(out, 0, n, way); System.arraycopy(after, 0, out, n, after.length); return out; }

    private static void plan() {
        check("0 apps: the first button has the focus, and up and down keep it", walk(3, 0).equals("button 0") && walk(3, 0, D, U, D).equals("button 0") && walk(3, 0, F, F, F, F).equals("button 2"), walk(3, 0, F, F, F, F));
        check("3 apps: the first app has it; the row ends at the third, never round and never into the buttons", walk(3, 3).equals("app 0") && walk(3, 3, B).equals("app 0") && walk(3, 3, times(9, F)).equals("app 2") && walk(3, 3, D).equals("app 0"), walk(3, 3, times(9, F)));
        check("40 apps: every one is reached, the last too", walk(3, 40, times(39, F)).equals("app 39") && walk(3, 40, times(60, F)).equals("app 39") && walk(3, 40, times(60, F, B)).equals("app 38"), walk(3, 40, times(60, F)));
        check("up goes to the buttons and down back to the same app; the button is remembered too", walk(3, 40, times(17, F, U)).equals("button 0") && walk(3, 40, times(17, F, U, F, F, D)).equals("app 17") && walk(3, 40, F, U, F, D, F, U).equals("button 1"), walk(3, 40, times(17, F, U, F, F, D)));
        check("only «try again» there (a family's PIN hides the others): reached from the row and back", walk(1, 5, F, F, U).equals("button 0") && walk(1, 5, F, F, U, F, B, U, D).equals("app 2"), walk(1, 5, F, F, U, D));
        check("four buttons in one row: along it to both ends", walk(4, 0, F, F, F, F).equals("button 3") && walk(4, 0, F, F, F, B, B, B, B).equals("button 0"), "");
        check("a page with nothing to press: no focus, no crash", walk(0, 0, F, U, D, B).equals("none"), "");
        check("the apps came and the focus was on a button of the page before: the page's first again", SafePlan.go(9, F, 1, 3, 0, 0) == 1 && SafePlan.go(-1, U, 2, 0, 0, 0) == 0, "");

        int all = CouchPlan.WIDTH;
        check("the row is as wide as its apps, in the middle; 40 scroll inside the width of the home's own row", SafePlan.tray(3, all) == 3 * SafePlan.CELL + 2 * CouchPlan.TRAY_X - CouchPlan.ICON_GAP && SafePlan.tray(3, all) < all / 2 && SafePlan.tray(40, all) == all && SafePlan.tray(40, 900) == 900, SafePlan.tray(3, all));
        check("the sheet ends over the row and its icon in focus", SafePlan.SHEET_OVER > CouchPlan.TRAY_BOTTOM + CouchPlan.TRAY_H + (CouchPlan.ICON * (CouchPlan.FOCUS - 1)) / 2 + CouchPlan.LIFT - CouchPlan.TRAY_Y, "");

        check("four buttons: one row, all the same width, its whole length", Arrays.equals(SafePlan.row(new int[] {200, 380, 210, 300}, 1620, 20), new int[] {390, 390, 390, 390}), "");
        check("a hidden one leaves no gap: the others share the row", Arrays.equals(SafePlan.row(new int[] {200, 380}, 1620, 20), new int[] {800, 800}), "");
        int[] r = SafePlan.row(new int[] {300, 700, 250}, 1400, 20);
        check("a long one: each its own width and the rest shared, never over the row", r != null && r[1] > 700 && r[0] > 300 && r[0] + r[1] + r[2] + 40 <= 1400, Arrays.toString(r));
        check("one alone is as wide as its words; words too long for the row say so (they are made smaller)", Arrays.equals(SafePlan.row(new int[] {470}, 1620, 20), new int[] {470}) && SafePlan.row(new int[] {900, 900}, 1620, 20) == null, "");

        boolean up = true; float was = -1;
        for (long ms = 0; ms <= 600_000; ms += 500) { float f = SafePlan.filled(ms); up &= f >= was && f < 0.95f; was = f; }
        check("the gold line only grows and is never full: it never says done before it is", up && SafePlan.filled(0) == 0 && SafePlan.filled(4_000) > 0.2f && SafePlan.filled(-5) == 0, was);
        check("the ring: whole at the start, empty at none, also for the longer count after a key", SafePlan.ring(15, 15) == 1 && SafePlan.ring(60, 60) == 1 && SafePlan.ring(0, 15) == 0 && Math.abs(SafePlan.ring(5, 15) - 1 / 3f) < 0.001f && SafePlan.ring(3, 0) == 0, "");
        check("the clock is as drawn over the usual sheet, smaller over a long message, never gone", SafePlan.digits(700) == 1 && SafePlan.digits(300) < 1 && SafePlan.digits(0) >= 0.45f, SafePlan.digits(0));
    }
}
