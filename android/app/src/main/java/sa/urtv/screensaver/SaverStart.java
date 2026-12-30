package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewTreeObserver;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * The start of the screensaver page, the same for the dream (ScreenDream) and for the app's own page (MainActivity): the window gets its content at once (the opening:
 * a soft picture and the real clock, SaverOpening, R-757; where it has no clock to draw, the last picture of the page if it was made in this very minute, SaverSnapshot), the
 * first frame is drawn, and only AFTER it the WebView is created (0.8 to 2.7 s on a cold start, all on the main thread; R-763: after the second one: drawing is done on a thread
 * of Android's own, and the second frame waits there until the first is on the screen; on a slow TV the WebView's start took the processor from it and the screen stayed dark 1 to 2 s more),
 * put under them; they fade when the page says it is finished. One log line each (tag UrTVSaver, «snapshot: ...») says what was found, when the first frame was
 * drawn, how long the view took and when the page was live.
 */
final class SaverStart {
    private SaverStart() { }

    /** what the start needs from the window that shows the page */
    interface Host {
        Context context();
        void setContent(View v);
        /** the page's view, made now (the host keeps it as its own `web`) */
        WebView createPage();
        /** the page's view could not be made (no WebView on this TV now): the plain clock */
        void noPage(Throwable why);
        /** the window is still there (a dream detached, an activity finished: nothing is created) */
        boolean alive();
        /** the first frame is on the screen */
        void drawn();
    }

    /** homePhoto: the photo our home was showing when it started this (HomeSaverActivity, R-1450), or "" */
    static void begin(final Host host, final String url, final String homePhoto, final Runnable afterContent) {
        final long t0 = android.os.SystemClock.elapsedRealtime();
        final Context c = host.context();
        final android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        // 4.4 QA-13: the last picture (a WebP in this app's cache) is decoded on a thread, and the window's own ground colour stands in for the few
        // milliseconds it takes (the dream and the page's window already paint it); the content, with the picture in its first frame, is set when it is here
        new Thread(() -> {
            final SaverOpening.Seen seen = SaverOpening.load(c, url, dm.widthPixels, dm.heightPixels, homePhoto);
            final boolean ready = seen.sharp != null && seen.clock != null;   // R-1450: the opening is whole; the last picture would be read for nothing
            final Bitmap last = ready ? null : SaverSnapshot.load(c, url, dm.widthPixels, dm.heightPixels);
            final String why = ready ? "from the home, its photo and the clock" : SaverSnapshot.why(c, url, dm.widthPixels, dm.heightPixels);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (!host.alive()) return;
                if (!SaverOpening.still(c, seen)) { begin(host, url, "", afterContent); return; }   // R-1450: the night came, or that photo was deleted, in this very moment: the opening of R-757
                show(host, afterContent, t0, seen, last, why);
            });
        }, "saver-picture").start();
    }

    private static void show(final Host host, final Runnable afterContent, final long t0, SaverOpening.Seen seen, final Bitmap last, final String why) {
        final Context c = host.context();
        final FrameLayout box = new FrameLayout(c);
        box.setBackgroundColor(0xFF040E09);
        final ImageView cover = new ImageView(c);
        cover.setScaleType(ImageView.ScaleType.FIT_XY);
        final SaverOpening opening = new SaverOpening(c, seen);
        box.addView(opening, new FrameLayout.LayoutParams(-1, -1));
        final boolean coverOn = last != null && !opening.hasClock();   // the opening's clock goes on, a picture's stands still
        if (coverOn) { cover.setImageBitmap(last); box.addView(cover, new FrameLayout.LayoutParams(-1, -1)); }
        android.util.Log.i("UrTVSaver", "snapshot: " + why + (last != null ? ", decoded " + last.getWidth() + "x" + last.getHeight() : "") + ", ready at " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms");
        host.setContent(box);
        if (afterContent != null) afterContent.run();
        final Runnable once = new Runnable() {
            private boolean done;
            @Override public void run() { if (done) return; done = true; addPage(host, box, cover, coverOn, t0); }
        };
        box.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            private int frames;
            @Override public boolean onPreDraw() {
                if (++frames == 1) {
                    android.util.Log.i("UrTVSaver", "snapshot: first frame (" + (coverOn ? "the picture" : opening.hasClock() ? "the opening, with its clock" : "the opening") + ") at " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms; the page's view is created next");
                    box.post(opening::invalidate);
                    box.postDelayed(once, SECOND_FRAME_MS);
                    return true;
                }
                box.getViewTreeObserver().removeOnPreDrawListener(this);
                box.post(() -> {   // after the second frame, not before it
                    host.drawn();
                    android.util.Log.i("UrTVSaver", "snapshot: that frame is on the screen at " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms");
                    once.run();
                });
                return true;
            }
        });
    }

    /** a window that draws no second frame (it is on its way out, or hidden) does not keep the page waiting */
    private static final long SECOND_FRAME_MS = 1_500;

    private static void addPage(final Host host, final FrameLayout box, final ImageView cover, final boolean coverOn, final long t0) {
        if (!host.alive()) return;
        final long c0 = android.os.SystemClock.elapsedRealtime();
        final WebView page;
        try { page = host.createPage(); }
        catch (RuntimeException | LinkageError | OutOfMemoryError e) { host.noPage(e); return; }   // 4.4 R-720: the TV's WebView is missing, off or being updated; it took the whole app down
        box.addView(page, 0, new FrameLayout.LayoutParams(-1, -1));   // under the opening
        android.util.Log.i("UrTVSaver", "snapshot: the page's view created in " + (android.os.SystemClock.elapsedRealtime() - c0) + " ms");
        if (!coverOn) return;
        final long since = android.os.SystemClock.elapsedRealtime(), shownAt = System.currentTimeMillis();
        cover.postDelayed(new Runnable() {
            @Override public void run() {   // 4.4 beta 4: at most CoverWait.WAIT_MS, and never into the next minute (the picture's clock would be wrong)
                boolean live = CoverWait.done(page.getAlpha() >= 1f, android.os.SystemClock.elapsedRealtime() - since, shownAt, System.currentTimeMillis());
                if (!live) { cover.postDelayed(this, 100); return; }
                android.util.Log.i("UrTVSaver", "snapshot: the page is live at " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms from the start; the picture fades");
                cover.animate().alpha(0f).setDuration(SaverSnapshot.FADE_MS).withEndAction(() -> box.removeView(cover)).start();
            }
        }, 100);
    }
}
