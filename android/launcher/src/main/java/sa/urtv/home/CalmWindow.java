package sa.urtv.home;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.ImageView;

/** R-1770: Android's part of {@link CalmAnew}: the picture that stands on the TV, its window over ours, our window out and in again with the same screen in it. */
final class CalmWindow implements CalmAnew.Win {
    interface Home {
        /** the home's own views, for the look whether the copy is of them (SnapshotOwn) */
        View root();
        ScreenTold told();
        /** the window goes out now, as if another app came in front; it is in again */
        void out();
        void in();
    }

    static final int FADE_MS = 180;
    private final Activity a;
    private final Handler ui;
    private final Home home;
    final CalmAnew steps = new CalmAnew(this);
    private final Runnable tick = steps::tick;
    private Bitmap picture;
    private ImageView cover;
    private long since;
    private int asked;   // the number of the picture asked for last

    CalmWindow(Activity a, Handler ui, Home home) { this.a = a; this.ui = ui; this.home = home; }

    /** false: ScreenTold.anew, please */
    boolean begin() {
        since = SystemClock.elapsedRealtime();
        return steps.begin(alone());
    }

    @Override public boolean alone() { return a.hasWindowFocus(); }

    boolean left() { ui.removeCallbacks(tick); return steps.left(); }

    @Override public boolean blind() { ScreenTold t = home.told(); return t != null && t.blind(); }

    @Override public void wake(long ms) { ui.removeCallbacks(tick); ui.postDelayed(tick, ms); }

    @Override public void copy() {
        final View root = home.root();
        final int w = root == null ? 0 : root.getWidth(), h = root == null ? 0 : root.getHeight();
        if (w <= 0 || h <= 0) { steps.copied(false); return; }
        try {
            final float s = Math.min(1f, (Ram.low(a) ? 960f : 1920f) / w);
            final Bitmap b = Bitmap.createBitmap(Math.round(w * s), Math.round(h * s), Bitmap.Config.ARGB_8888);
            final int[] own = HomeSnapshot.ownGrid(root);
            final int mine = ++asked;
            PixelCopy.request(a.getWindow(), null, b, r -> {
                if (mine != asked || !steps.copying()) return;   // R-1788: too late: up to 8 MB that nobody would let go
                boolean ours = r == PixelCopy.SUCCESS && (own == null || SnapshotOwn.same(HomeSnapshot.grid(b), own));   // some TVs give another app's screen here
                if (!ours) Log.i("UrTVHome", "calm window: no picture to hold (" + r + ")");
                picture = ours ? b : null;
                steps.copied(ours);
            }, ui);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.i("UrTVHome", "calm window: no picture to hold (" + e.getClass().getSimpleName() + ")");
            steps.copied(false);
        }
    }

    /** a window of the same screen as a dialog's: Android keeps the screen's own window under it, also one that comes later. It takes no key and has no movement of its own */
    @Override public boolean cover() {
        Bitmap b = picture;
        picture = null;
        if (b == null) return false;
        ImageView v = new ImageView(a);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setImageBitmap(b);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        v.setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility());
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        p.setTitle("UrTV still");
        try { a.getWindowManager().addView(v, p); } catch (RuntimeException e) { Log.w("UrTVHome", "calm window: the picture was refused", e); return false; }
        cover = v;
        drawn(v, () -> { if (cover == v) steps.covered(); }, true);
        return true;
    }

    /** {@code then}: after each drawing of this window, or its first one only; never inside the drawing itself */
    private void drawn(final View v, final Runnable then, final boolean once) {
        v.getViewTreeObserver().addOnDrawListener(new ViewTreeObserver.OnDrawListener() {
            private boolean over;
            @Override public void onDraw() {
                if (over) return;
                over = once || !steps.on();
                if (over) ui.post(() -> { ViewTreeObserver o = v.getViewTreeObserver(); if (o.isAlive()) o.removeOnDrawListener(this); });
                ui.post(then);
            }
        });
    }

    @Override public void uncover(boolean softly) {
        picture = null;
        if (softly) Log.i("UrTVHome", "calm window: live after " + (SystemClock.elapsedRealtime() - since) + " ms" + (cover == null ? " (no picture held)" : ""));
        final ImageView v = cover;
        if (v == null) return;
        if (!softly) { v.animate().cancel(); gone(v); return; }
        v.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> gone(v)).start();
        ui.postDelayed(() -> gone(v), FADE_MS + 400);   // a fade's end needs frames
    }

    /** the picture never outlives the visit, faded or not */
    private void gone(ImageView v) {
        if (cover != v) return;
        cover = null;
        try { a.getWindowManager().removeViewImmediate(v); } catch (RuntimeException e) { Log.w("UrTVHome", "calm window: the picture was gone already", e); }
    }

    void close() { if (cover != null) { cover.animate().cancel(); gone(cover); } }

    @Override public boolean swap() {
        WindowManager wm = a.getWindowManager();
        View decor = a.getWindow().getDecorView();
        home.out();
        try { wm.removeViewImmediate(decor); } catch (RuntimeException e) { Log.w("UrTVHome", "calm window: ours did not go out", e); return false; }
        try { wm.addView(decor, a.getWindow().getAttributes()); }
        catch (RuntimeException e) {   // as ScreenTold.anew: out and not in, Android starts a home that ends in front again
            Log.w("UrTVHome", "calm window: ours was not put in again", e);
            android.os.Process.killProcess(android.os.Process.myPid());
            return true;
        }
        home.in();
        drawn(decor, steps::drew, false);
        return true;
    }

    @Override public void redraw() { a.getWindow().getDecorView().invalidate(); }

    @Override public void old() {
        Log.w("UrTVHome", "calm window: not proven, the home is built again");
        if (!a.isFinishing() && !a.isDestroyed()) ScreenTold.anew(a);
    }
}
