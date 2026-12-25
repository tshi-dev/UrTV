package sa.urtv.screensaver;

import android.content.Context;
import android.os.SystemClock;
import android.webkit.WebView;

import java.io.File;
import java.io.RandomAccessFile;

/**
 * 4.4 the safety net of the screensaver (the owner: never a blank screen), one for each window that shows our page (ScreenDream, MainActivity). It asks the page every
 * few seconds whether its clock ticks and does what SaverNetRule says: the plain clock over a page that did not paint in time, away again when it lives; a page that
 * stays silent is thrown away and made again by the host (RenderGuard counts); with no page at all the plain clock stays. Its thread ends the app when the main
 * thread is stuck (MainWatch). A key ends the screensaver in all of these.
 */
final class SaverNet {
    interface Host {
        Context context();
        /** over whatever the window shows */
        void put(android.view.View plain);
        /** the page's view now, or null */
        WebView page();
        /** the page is silent (or its view could not be made): away with it, and another if the guard allows, else net.plain() */
        void again();
    }

    /**
     * Does the page live? Its clock ticks by itself (tickClock.n and .at in the page). A page that does not count its ticks: its hour has digits. Before the page runs, after
     * its script died, or when it never loaded, there is neither.
     */
    static final String ALIVE = "(function(){try{var t=window.tickClock,e=document.getElementById('ck-h');"
            + "if(t&&t.n)return t.n>2&&(document.hidden||performance.now()-t.at<10000)?1:0;"
            + "return e&&/[0-9\\u0660-\\u0669]/.test(e.textContent)?1:0}catch(x){return 0}})()";

    private final Host host;
    private final boolean dream;   // the dream: its starts are counted (opened)
    private final SaverNetRule rule = new SaverNetRule();
    private final MainWatch watch = new MainWatch(this::look);
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable judge = this::judge;
    private PlainClock plain;
    private String url = "";
    private boolean on, good, late, bare;   // good: a picture was there; late: a page of ours did not come up in a whole minute, or its renderer died, so this start failed (a slow TV's page that needs twenty seconds is no failure, R-750; no web view on the TV is no failure of the page: the next start tries it at once); bare: this start has no page at all (opened said so)

    SaverNet(Host host, boolean dream) { this.host = host; this.dream = dream; }

    /** the window is up */
    void start() {
        on = true; good = false; late = false; bare = false;
        rule.begins(SystemClock.uptimeMillis());
        watch.start();
    }

    /** a page is on its way, at this address */
    void begins(String address) { url = address; rule.begins(SystemClock.uptimeMillis()); }

    /** the window got a new content: the plain clock stays on top of it while it is on */
    void contentSet() { if (rule.covered()) cover(); }

    /** the page's view could not be made (the TV's WebView is missing, off, or being updated): the plain clock now, another try in a minute (Host.again) */
    void noPage(Throwable why) {
        android.util.Log.w("UrTVSaver", "net: the page's view could not be made (" + why.getClass().getSimpleName() + "): the plain clock");
        rule.cover();
        cover();
    }

    /** no page any more for this dream: the plain clock alone */
    void plain() {
        android.util.Log.w("UrTVSaver", "net: no page now, the plain clock alone");
        rule.only();
        cover();
    }

    /** a start after starts that never got to a picture (opened): the plain clock and nothing else */
    void bare() { bare = true; plain(); }

    boolean covered() { return rule.covered(); }

    /** the window goes */
    void stop() {
        if (!on) return;
        on = false;
        watch.stop();
        ui.removeCallbacks(judge);
        if (dream && !good && (bare || !late)) closed(host.context(), -1);   // a key before the picture was there: no failure
        uncover();
    }

    private void look() {
        if (!on) return;
        final WebView w = host.page();
        if (w != null) w.evaluateJavascript(ALIVE, r -> {
            if (!on || w != host.page() || !"1".equals(r)) return;
            rule.alive(SystemClock.uptimeMillis());
            if (!good) { good = true; if (dream) closed(host.context(), 0); }
        });
        ui.postDelayed(judge, SaverNetRule.ANSWER_MS);
        if (bare && !good) { good = true; closed(host.context(), SaverNetRule.PLAIN_AFTER); }   // the plain clock is up and well: that is this start's picture
    }

    private void judge() {
        if (!on) return;
        int what = rule.look(SystemClock.uptimeMillis());
        if (what == SaverNetRule.UNCOVER) { android.util.Log.i("UrTVSaver", "net: the page is there, the plain clock goes"); uncover(); }
        if (what == SaverNetRule.COVER) {
            SaverOpening o = SaverOpening.over(host.page());   // R-757: the opening has the real clock on a picture: better than the plain one while the page may still come
            boolean stands = o != null && o.hasClock();
            android.util.Log.w("UrTVSaver", "net: no page in time, " + (stands ? "the opening with its clock stands" : "the plain clock over it"));
            if (!stands) cover();
        }
        if (what == SaverNetRule.NOTHING && rule.covered() && !rule.lived() && plain == null && SaverOpening.over(host.page()) == null) cover();   // R-760: the opening that stood for the plain clock is gone and the page under it does not tick
        if (what == SaverNetRule.AGAIN) { android.util.Log.w("UrTVSaver", "net: the page is silent, away with it"); cover(); host.again(); }
    }

    private void cover() {
        NowPlayingBridge.clearCard();   // no card of the page is seen now: the next key ends the screensaver
        if (plain == null) plain = new PlainClock(host.context());
        if (plain.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) plain.getParent()).removeView(plain);
        host.put(plain);
    }

    private void uncover() {
        if (plain != null && plain.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) plain.getParent()).removeView(plain);
        plain = null;
    }

    // ---- a downloaded page that never came up: the app's own page from now on, until another one is downloaded (Updater)

    /** the page now is about to be thrown away (the host's gone): one that never lived and was downloaded is not used again. {@code killed}: Android took its renderer for memory: that says nothing about the page (R-750) */
    void dropped(boolean killed) {
        if (rule.lived() || host.page() == null) return;
        late = true;
        if (killed || url.isEmpty() || url.startsWith("file:///android_asset/")) return;
        String path = android.net.Uri.parse(url).getPath();
        long made = path == null ? 0 : new File(path).lastModified();
        if (made == 0) return;
        android.util.Log.w("UrTVSaver", "net: the downloaded page never came up: the app's own page from now on");
        notes(host.context()).edit().putLong("badPage", made).apply();
    }

    /** this very download never came up on this TV */
    static boolean bad(Context c, File page) { return page.lastModified() != 0 && page.lastModified() == notes(c).getLong("badPage", 0); }

    private static android.content.SharedPreferences notes(Context c) { return c.getSharedPreferences("saver_net", Context.MODE_PRIVATE); }

    // ---- the starts in a row that never got to a picture, in a small file written in place (a full storage still takes it): "failed when build"

    private static final Object FILE = new Object();

    /** a dream starts: how (SaverNetRule.start), and it counts as failed until it closes well. Reads and writes: on a thread, before anything that can crash. */
    static int opened(Context c) {
        synchronized (FILE) {
            long[] was = read(c);
            long now = System.currentTimeMillis();
            int how = was[2] != BuildConfig.VERSION_CODE ? SaverNetRule.PAGE : SaverNetRule.start((int) was[0], now - was[1]);
            if (was[2] != BuildConfig.VERSION_CODE) was[0] = 0;   // another build of ours: from the start
            write(c, was[0] + 1, how == SaverNetRule.PAGE ? now : was[1]);
            if (how != SaverNetRule.PAGE) android.util.Log.w("UrTVSaver", "net: " + was[0] + " starts in a row with no picture: " + (how == SaverNetRule.PLAIN ? "the plain clock" : "the dream ends"));
            return how;
        }
    }

    /** a dream got to its picture or ended well: failed is the new count, or -1 for one less (this start was no failure) */
    private static void closed(Context c, final int failed) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (FILE) {
                long[] was = read(app);
                write(app, failed >= 0 ? failed : Math.max(0, was[0] - 1), was[1]);
            }
        }, "saver-net").start();
    }

    private static long[] read(Context c) {
        try (RandomAccessFile f = new RandomAccessFile(new File(c.getFilesDir(), "saver_net"), "r")) {
            String[] p = f.readLine().trim().split(" ");
            return new long[] {Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])};
        } catch (java.io.IOException | RuntimeException e) { return new long[] {0, 0, 0}; }
    }

    private static void write(Context c, long failed, long at) {
        try (RandomAccessFile f = new RandomAccessFile(new File(c.getFilesDir(), "saver_net"), "rw")) {
            f.write(String.format(java.util.Locale.ROOT, "%d %d %-24d\n", failed, at, BuildConfig.VERSION_CODE).getBytes("US-ASCII"));
            f.getFD().sync();
        } catch (java.io.IOException | RuntimeException ignored) { }
    }
}
