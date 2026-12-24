package sa.urtv.screensaver;

import java.io.File;
import java.nio.file.Files;

/** For tests/saver_net_test.py: SaverNet, SaverNetRule, MainWatch and ShortAsk on a plain JVM, with a made-up main thread, page and clock (the stubs in SaverNetStubs.txt; the times are the app's, 25 times shorter). Prints PASS/FAIL lines. */
public final class SaverNetRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }
    interface Is { boolean yes(); }
    static boolean until(long ms, Is is) throws Exception {
        for (long end = System.currentTimeMillis() + ms; System.currentTimeMillis() < end; Thread.sleep(5)) if (is.yes()) return true;
        return is.yes();
    }

    static final android.content.Context C = new android.content.Context();
    static final String OWN = "file:///android_asset/tv.html#x";

    /** a window with one page in it */
    static final class Win implements SaverNet.Host {
        volatile android.webkit.WebView page = new android.webkit.WebView();
        volatile android.view.View plain;
        volatile int again;
        final SaverNet net = new SaverNet(this, true);
        public android.content.Context context() { return C; }
        public void put(android.view.View v) { v.up = new android.view.ViewGroup(); v.gone = false; plain = v; }
        public android.webkit.WebView page() { return page; }
        public void again() { net.dropped(false); again++; }
        boolean covered() { return net.covered() && plain != null && !plain.gone; }
        void up(String url) throws Exception { ui(() -> { net.start(); net.begins(url); }); }
        void down() throws Exception { ui(net::stop); Thread.sleep(60); }
    }
    static void ui(Runnable r) throws Exception { android.os.Looper.UI.submit(r).get(); }
    static String count() throws Exception {
        File f = new File(C.getFilesDir(), "saver_net");
        return f.isFile() ? new String(Files.readAllBytes(f.toPath()), "US-ASCII").split(" ")[0] : "none";
    }

    public static void main(String[] a) throws Exception {
        final long LOOK = SaverNetRule.LOOK_MS, GONE = SaverNetRule.GONE_MS;

        // ---- the rule, on its own clock (looks at 6, 11, 16 s ... as the app has them)
        SaverNetRule r = new SaverNetRule();
        r.begins(0);
        check("a page still on its way is given its time", r.look(SaverNetRule.LATE_MS - 1) == SaverNetRule.NOTHING && !r.covered());
        check("not there in time: the plain clock, once", r.look(SaverNetRule.LATE_MS) == SaverNetRule.COVER && r.look(SaverNetRule.LATE_MS + 1) == SaverNetRule.NOTHING && r.covered());
        r.alive(SaverNetRule.LATE_MS + 2);
        check("it comes after all: the plain clock goes", r.look(SaverNetRule.LATE_MS + 3) == SaverNetRule.UNCOVER && !r.covered());
        check("a page that lived and is silent: away with it, the plain clock in its place", r.look(SaverNetRule.LATE_MS + 2 + GONE) == SaverNetRule.AGAIN && r.covered());
        r.begins(SaverNetRule.LATE_MS + 3 + GONE);
        check("the new page is on its way: the plain clock stays until it lives", r.look(SaverNetRule.LATE_MS + 4 + GONE) == SaverNetRule.NOTHING && r.covered() && !r.lived());
        r.only();
        check("no more pages: nothing is asked again, the plain clock stays", r.look(Long.MAX_VALUE / 2) == SaverNetRule.NOTHING && r.covered());
        long hour = 3600_000L;
        check("starts: none failed or one: the page", SaverNetRule.start(0, hour) == SaverNetRule.PAGE && SaverNetRule.start(1, 0) == SaverNetRule.PAGE);
        check("two or three failed: the plain clock alone", SaverNetRule.start(2, 1) == SaverNetRule.PLAIN && SaverNetRule.start(3, hour) == SaverNetRule.PLAIN);
        check("four: the dream ends at once", SaverNetRule.start(4, hour) == SaverNetRule.END && SaverNetRule.start(99, hour) == SaverNetRule.END);
        check("after six hours the page has a try again, and a clock that jumped back gives one too", SaverNetRule.start(4, 6 * hour) == SaverNetRule.PAGE && SaverNetRule.start(4, -1) == SaverNetRule.PAGE);
        boolean moves = true, near = true;
        for (long m = 0; m < 60; m++) {
            int[] p = SaverNetRule.shift(m), q = SaverNetRule.shift(m + 1);
            moves &= Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]) >= 5;
            near &= Math.abs(p[0]) <= 5 && Math.abs(p[1]) <= 6;
        }
        check("the plain clock stands in another place every minute, and never near an edge", moves && near && SaverNetRule.shift(-5) != null);

        // ---- a page that lives
        Win w = new Win();
        w.page.answer = "1";
        check("a first start: the page", SaverNet.opened(C) == SaverNetRule.PAGE && count().equals("1"));
        w.up(OWN);
        Thread.sleep(SaverNetRule.LATE_MS + 3 * LOOK);
        check("a page that lives: no plain clock, and the start is counted as good", !w.covered() && count().equals("0"));
        w.page.answer = null;   // it stands still now: no answer at all
        check("it stands still after a while: the plain clock, and the page is made again", until(GONE + 6 * LOOK, () -> w.again == 1) && w.covered());
        w.down();
        check("the end of a dream that had its picture is no failure", count().equals("0"));

        // ---- a page whose script died: a downloaded one is not used again
        File bad = new File(C.getFilesDir(), "tv.html");
        Files.write(bad.toPath(), new byte[] {1});
        bad.setLastModified(1_700_000_000_000L);
        Win d = new Win();
        d.page.answer = "0";
        SaverNet.opened(C);
        d.up("file://" + bad.getPath() + "#city=x");
        check("a dead page: the plain clock is there in time", until(SaverNetRule.LATE_MS + 4 * LOOK, d::covered) && d.again == 0 && !SaverNet.bad(C, bad));
        ui(d.net::contentSet);
        check("a new content of the window: the plain clock is put on top of it again", d.covered());
        check("still dead: away with it, and that download is not used again", until(GONE + 6 * LOOK, () -> d.again == 1) && SaverNet.bad(C, bad));
        ui(() -> d.net.begins(OWN));
        d.page.answer = "1";
        check("the app's own page lives: the plain clock goes, the start is good", until(6 * LOOK, () -> !d.covered() && !d.net.covered()) && until(1000, () -> { try { return count().equals("0"); } catch (Exception x) { return false; } }));
        d.down();
        bad.setLastModified(1_700_000_100_000L);
        check("another download has its try", !SaverNet.bad(C, bad));

        ui(() -> { d.net.start(); d.net.begins("file://" + bad.getPath()); d.net.dropped(true); });
        check("R-750: Android took its renderer for memory before its first picture: that download is still used", !SaverNet.bad(C, bad));
        d.down();
        SaverNet.opened(C); d.page.answer = "1"; ui(() -> { d.net.start(); d.net.begins(OWN); });
        check("(the count is as it was)", until(6 * LOOK, () -> { try { return count().equals("0"); } catch (Exception x) { return false; } }));
        d.down();

        // ---- no web view on this TV
        Win n = new Win();
        n.page = null;
        SaverNet.opened(C);
        n.up(OWN);
        ui(() -> n.net.noPage(new RuntimeException("MissingWebViewPackageException")));
        check("no web view: the plain clock at once", n.covered());
        check("and another try after a while", until(GONE + 6 * LOOK, () -> n.again == 1));
        n.down();
        check("no web view is no failure of the page: the next start tries it at once", count().equals("0"));
        Win e = new Win();
        SaverNet.opened(C);
        e.up(OWN);
        check("a page that never answers: the plain clock", until(SaverNetRule.LATE_MS + 4 * LOOK, e::covered));
        e.down();
        check("R-750: a key while the plain clock stood in for a slow page is no failure", count().equals("0"));
        SaverNet.opened(C);
        e.up(OWN);
        check("a page that never answers for a whole minute", until(GONE + 6 * LOOK, () -> e.again == 1));
        e.down();
        check("a dream that never had its page counts", count().equals("1"));

        // ---- R-757 the opening (a soft picture and the real clock) is still over the page that is late
        Win o = new Win();
        SaverOpening.up = new SaverOpening(true);
        SaverNet.opened(C);
        o.up(OWN);
        check("a late page under the opening: its clock stands, no plain clock over it", until(SaverNetRule.LATE_MS + 4 * LOOK, o.net::covered) && !o.covered());
        check("a page that never comes: the plain clock then, and a new page", until(GONE + 6 * LOOK, () -> o.again == 1) && o.covered());
        o.down();
        SaverNet.opened(C);
        Win g = new Win();
        g.up(OWN);
        boolean stood = until(SaverNetRule.LATE_MS + 4 * LOOK, g.net::covered) && !g.covered();
        SaverOpening.up = null;
        check("R-760: the opening that stood for it is gone and the page under it does not tick: the plain clock, not a dead page", stood && until(3 * LOOK, g::covered) && g.again == 0);
        g.down();
        SaverOpening.up = new SaverOpening(false);   // a picture with no clock (a design seen for the first time)
        Win z = new Win();
        z.up(OWN);
        check("an opening with no clock on it: the plain clock in time", until(SaverNetRule.LATE_MS + 4 * LOOK, z::covered));
        z.down();
        SaverOpening.up = null;
        SaverNet.opened(C); z.page.answer = "1"; ui(() -> { z.net.start(); z.net.begins(OWN); });
        check("(the count is back)", until(6 * LOOK, () -> { try { return count().equals("0"); } catch (Exception x) { return false; } }));
        z.down();
        SaverNet.opened(C);

        // ---- a key before the page was there
        Win k = new Win();
        SaverNet.opened(C);
        k.up(OWN);
        k.down();
        check("a key at once is no failure: the count is as it was", count().equals("1"));

        // ---- the dream dies at every start
        SaverNet.opened(C);
        check("two starts that died: the plain clock alone", SaverNet.opened(C) == SaverNetRule.PLAIN && count().equals("3"));
        Win b = new Win();
        b.page = null;
        ui(() -> { b.net.start(); b.net.bare(); });
        check("it is up at once and never asks for a page", b.covered());
        b.down();
        check("a key on it at once is no failure either", count().equals("2"));
        SaverNet.opened(C);
        Win b2 = new Win();
        b2.page = null;
        ui(() -> { b2.net.start(); b2.net.bare(); });
        check("up and well: the next start is the plain clock again, not the end", until(4 * LOOK, () -> { try { return count().equals("2"); } catch (Exception x) { return false; } }) && b2.again == 0);
        b2.down();
        SaverNet.opened(C); SaverNet.opened(C);
        check("the plain clock's starts die too: the dream ends at once", SaverNet.opened(C) == SaverNetRule.END);
        BuildConfig.VERSION_CODE = 2;
        check("another build of ours starts from the beginning", SaverNet.opened(C) == SaverNetRule.PAGE && count().equals("1"));

        // ---- the main thread
        final int[] looks = {0};
        MainWatch m = new MainWatch(() -> looks[0]++);
        m.start();
        for (int i = 0; i < 3; i++) { ui(() -> { try { Thread.sleep(2 * LOOK - LOOK / 4); } catch (InterruptedException x) { } }); Thread.sleep(LOOK / 2); }
        check("a slow main thread that still takes its looks is left alone", android.os.Process.killed == 0 && looks[0] > 0);
        android.os.Looper.UI.submit(() -> { try { Thread.sleep((SaverNetRule.STUCK + 4) * LOOK); } catch (InterruptedException x) { } });
        check("stuck: the app ends itself, so its window goes", until((SaverNetRule.STUCK + 3) * LOOK, () -> android.os.Process.killed == 1));
        ui(() -> { });
        MainWatch s = new MainWatch(() -> { });
        s.start(); s.stop();
        android.os.Looper.UI.submit(() -> { try { Thread.sleep((SaverNetRule.STUCK + 3) * LOOK); } catch (InterruptedException x) { } });
        Thread.sleep((SaverNetRule.STUCK + 3) * LOOK);
        check("a screen that is gone is not watched", android.os.Process.killed == 1);

        // ---- a question to the home
        ShortAsk<String> q = new ShortAsk<>();
        check("the home answers: its word", "x".equals(q.ask(() -> "x", 2000)));
        check("the home breaks: no word", q.ask(() -> { throw new RuntimeException(); }, 2000) == null);
        final int[] asked = {0};
        final java.util.concurrent.CountDownLatch free = new java.util.concurrent.CountDownLatch(1);
        ShortAsk.From<String> hung = () -> { asked[0]++; try { free.await(); } catch (InterruptedException x) { } return "late"; };
        long t = System.nanoTime();
        String none = q.ask(hung, 100);
        long one = (System.nanoTime() - t) / 1_000_000;
        for (int i = 0; i < 50; i++) q.ask(hung, 5000);
        long all = (System.nanoTime() - t) / 1_000_000;
        check("the home is stuck: no word after the wait, and nobody waits again while that question is out", none == null && one >= 90 && all < 3000 && asked[0] == 1);
        free.countDown();
        check("it answers again: asked as before", until(2000, () -> "y".equals(q.ask(() -> "y", 1000))));
        System.exit(failed == 0 ? 0 : 1);
    }
}
