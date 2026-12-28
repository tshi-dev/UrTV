package sa.urtv.screensaver;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * «البيت نايم» on our screens: every page a step darker, with a small moon at the top that says why. One view over a page's own window: it takes no key, no focus and no press, and is
 * drawn once. In its last ten minutes it grows lighter, a step a minute, and it is gone when the time is over: no alarm, nothing said. The same file is in both apps (tests/asleep_test.py), each with its own Asleep.
 */
final class AsleepVeil extends View implements Application.ActivityLifecycleCallbacks {
    /** a step darker, never so dark that words are lost */
    static final int DARK = 0x59000000;
    private static final long FADE_MS = 600, DAWN_MS = 10 * 60_000L, STEP_MS = 60_000L;

    /** how much of the dark there is with this much time left: all of it, then less with every minute of the last ten */
    static float share(long left) { return left >= DAWN_MS ? 1f : 0.2f + 0.8f * Math.max(0, (left + STEP_MS - 1) / STEP_MS) * STEP_MS / DAWN_MS; }

    /** when it is looked at again: at the first of those minutes, at each of them, and at the end */
    static long next(long left) { return left > DAWN_MS ? left - DAWN_MS + 50 : (left - 1) % STEP_MS + 51; }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Activity> PAGES = new ArrayList<>();   // the UI thread only; a page leaves it at its stop
    private static final List<ViewGroup> OTHERS = new ArrayList<>();   // what is not an Activity (the screensaver)

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    AsleepVeil(Context c) {
        super(c);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** a lighter veil needs no second layer the size of the screen */
    @Override public boolean hasOverlappingRendering() { return false; }

    @Override protected void onDraw(Canvas g) {
        g.drawColor(DARK);
        float u = getHeight() / 1080f;
        MoonArt.draw(g, p, getWidth() / 2f, 52 * u, 18 * u, true);
    }

    /** no veil on the mode's own page, on one that is black already, or on a sheet that shows the page behind it (that one has its own) */
    private static boolean takes(Activity a) {
        String n = a.getClass().getSimpleName();
        if (n.equals("AsleepActivity") || n.equals("BlackScreenActivity")) return false;
        android.content.res.TypedArray t = a.obtainStyledAttributes(new int[] {android.R.attr.windowIsTranslucent});
        try { return !t.getBoolean(0, false); } finally { t.recycle(); }
    }

    /** the switch was pressed, here or in the other app */
    static void changed() { MAIN.post(AsleepVeil::look); }

    private static final Runnable END = AsleepVeil::look;

    private static void look() {
        MAIN.removeCallbacks(END);
        if (PAGES.isEmpty() && OTHERS.isEmpty()) return;   // nothing of ours is on the screen: nothing runs
        long left = 0;
        for (Activity a : PAGES) { left = Asleep.dark(a); put((ViewGroup) a.getWindow().getDecorView(), left); }
        for (ViewGroup v : OTHERS) { left = Asleep.dark(v.getContext()); put(v, left); }
        if (left > 0) MAIN.postDelayed(END, next(left));
    }

    static AsleepVeil on(ViewGroup window) {
        for (int i = window.getChildCount() - 1; i >= 0; i--) if (window.getChildAt(i) instanceof AsleepVeil && window.getChildAt(i).getTag() == null) return (AsleepVeil) window.getChildAt(i);
        return null;
    }

    private static void put(final ViewGroup window, long left) {
        final boolean asleep = left > 0;
        AsleepVeil had = on(window);
        if (asleep && had == null) window.addView(had = new AsleepVeil(window.getContext()), new ViewGroup.LayoutParams(-1, -1));
        else if (asleep) had.bringToFront();   // what came over the page after it (a plain clock) is a step darker too
        final AsleepVeil v = had;
        if (asleep) v.setAlpha(share(left));
        else if (v != null) {
            v.setTag(Boolean.TRUE);   // it is going: one put meanwhile is another
            v.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> window.post(() -> window.removeView(v))).start();
        }
    }

    /** a window that is no Activity: the screensaver, from its start to its end */
    static void window(ViewGroup w, boolean here) {
        OTHERS.remove(w);
        if (here) OTHERS.add(w);
        look();
    }

    // ---- every page of this app

    @Override public void onActivityStarted(Activity a) {
        try { if (!PAGES.contains(a) && takes(a)) PAGES.add(a); look(); } catch (RuntimeException e) { android.util.Log.w("UrTVAsleep", "no veil: " + e.getClass().getName()); }
    }
    @Override public void onActivityResumed(Activity a) { if (PAGES.contains(a)) look(); }   // the TV was off for a while: its timer stood still
    @Override public void onActivityStopped(Activity a) { PAGES.remove(a); if (PAGES.isEmpty() && OTHERS.isEmpty()) MAIN.removeCallbacks(END); }
    @Override public void onActivityDestroyed(Activity a) { PAGES.remove(a); }
    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityPaused(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
}
