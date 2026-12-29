package sa.urtv.screensaver;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;

/**
 * 4.4 (R-1482) StrayKeys on every window of this app, Android 12 and later: heard only when no view, screen or window used the key, by Android's own way for that
 * (OnUnhandledKeyEventListener), so nothing that works today meets it. Activities by themselves (start), dialogs and popups through FocusGuard. The same file in both apps.
 */
final class StrayNet {
    private StrayNet() { }

    private static final boolean ON = StrayKeys.on(Build.VERSION.SDK_INT);

    static void start(Application app) {
        if (!ON) return;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityStarted(Activity a) { window(a.getWindow()); }   // its onCreate is over: asking for the window's root earlier would refuse the screen's own window features
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    /** a dialog: after this message, when it is built and shown (its window features are asked for before that) */
    static void dialog(Dialog d) {
        if (ON && d != null) new Handler(Looper.getMainLooper()).post(() -> window(d.getWindow()));
    }

    /** a popup's outer view */
    static void view(View v) {
        if (!ON || v == null) return;
        v.removeOnUnhandledKeyEventListener(Last.ONE);   // a screen that comes back has it once
        v.addOnUnhandledKeyEventListener(Last.ONE);
    }

    private static void window(Window w) { if (w != null) view(w.peekDecorView()); }

    /** a class of its own: Android before 9 does not know the interface and never loads this */
    private static final class Last implements View.OnUnhandledKeyEventListener {
        static final Last ONE = new Last();
        @Override public boolean onUnhandledKeyEvent(View v, KeyEvent e) { return StrayKeys.stop(Build.VERSION.SDK_INT, e.getKeyCode(), e.getRepeatCount()); }
    }
}
