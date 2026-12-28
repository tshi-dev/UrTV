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
 * drawn once. It goes softly by itself when the time is over, with no alarm and nothing said. The same file is in both apps (tests/asleep_test.py), each with its own Asleep.
 */
final class AsleepVeil extends View implements Application.ActivityLifecycleCallbacks {
    /** a step darker, never so dark that words are lost */
    static final int DARK = 0x59000000;
    private static final long FADE_MS = 600;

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
        for (Activity a : PAGES) { left = Asleep.dark(a); put((ViewGroup) a.getWindow().getDecorView(), left > 0); }
        for (ViewGroup v : OTHERS) { left = Asleep.dark(v.getContext()); put(v, left > 0); }
        if (left > 0) MAIN.postDelayed(END, left + 50);
    }

    static AsleepVeil on(ViewGroup window) {
        for (int i = window.getChildCount() - 1; i >= 0; i--) if (window.getChildAt(i) instanceof AsleepVeil && window.getChildAt(i).getTag() == null) return (AsleepVeil) window.getChildAt(i);
        return null;
    }

    private static void put(final ViewGroup window, boolean asleep) {
        final AsleepVeil v = on(window);
        if (asleep && v == null) window.addView(new AsleepVeil(window.getContext()), new ViewGroup.LayoutParams(-1, -1));
        else if (asleep) v.bringToFront();   // what came over the page after it (a plain clock) is a step darker too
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
