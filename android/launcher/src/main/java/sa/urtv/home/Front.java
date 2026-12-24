package sa.urtv.home;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** R-711: is a page of this app the resumed one, whichever it is? The add-on asks (ExtrasWords.HOME_FRONT) before its watch brings our home: a list of the TV's own home over such a page was opened by the person. */
final class Front implements Application.ActivityLifecycleCallbacks {
    private static volatile Activity on;   // let go at its pause, which always comes before its end

    static boolean is() { return on != null; }

    /** R-714: a page that is being made is watched too, before it is in front (StuckWatch); its number, 0 for none */
    private static volatile Activity making;

    static int page() { Activity a = on != null ? on : making; return a == null ? 0 : System.identityHashCode(a) | 1; }

    /** the page in front (or being made) is the home screen */
    static boolean home() { return (on != null ? on : making) instanceof MainActivity; }

    @Override public void onActivityResumed(Activity a) { on = a; making = null; StuckWatch.ring(); if (a instanceof MainActivity) CrashLoopStore.left(a, false); }
    @Override public void onActivityPaused(Activity a) { if (on == a) on = null; if (a instanceof MainActivity) CrashLoopStore.left(a, true); }   // the next page may have resumed already
    @Override public void onActivityCreated(Activity a, Bundle b) { making = a; StuckWatch.ring(); }
    @Override public void onActivityStarted(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { if (on == a) on = null; if (making == a) making = null; }
}
