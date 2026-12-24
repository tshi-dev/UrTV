package sa.urtv.home;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** R-711: is a page of this app the resumed one, whichever it is? The add-on asks (ExtrasWords.HOME_FRONT) before its watch brings our home: a list of the TV's own home over such a page was opened by the person. */
final class Front implements Application.ActivityLifecycleCallbacks {
    private static volatile Activity on;   // let go at its pause, which always comes before its end

    static boolean is() { return on != null; }

    /** the page of ours that is in front now, null when another app is (WatchNotice puts its bar in it) */
    static Activity now() { return on; }

    /** R-714: a page that is being made is watched too, before it is in front (StuckWatch); its number, 0 for none */
    private static volatile Activity making;

    static int page() { Activity a = on != null ? on : making; return a == null ? 0 : System.identityHashCode(a) | 1; }

    /** an end now is the home's: no page is there yet, or it is the home, or the door the home goes through */
    static boolean homeFalls() { Activity a = on != null ? on : making; return a == null || a instanceof MainActivity || a instanceof sa.urtv.home.setup.DoorActivity; }

    /** the process is ending by itself (CrashLoopStore): another page than the home is closed, or Android would open it again */
    static void closeOther() { Activity a = on != null ? on : making; if (a != null && !homeFalls()) a.finish(); }

    /** the page in front (or being made) is the home screen, or the empty door it comes through (R-754: as dark, and nothing was counted there) */
    static boolean home() { Activity a = on != null ? on : making; return a instanceof MainActivity || a instanceof sa.urtv.home.setup.DoorActivity; }

    /** «وضع الضيوف»: a page that is the family's own is never in front, whatever opened it */
    private static void guests(Activity a) { if (Guests.on(a) && GuestsRule.closes(a.getClass().getName())) a.finish(); }

    @Override public void onActivityResumed(Activity a) { on = a; making = null; StuckWatch.ring(); if (a instanceof MainActivity) CrashLoopStore.left(a, false); CrashLoopStore.front(a, a instanceof MainActivity); }
    @Override public void onActivityPaused(Activity a) { if (on == a) on = null; if (a instanceof MainActivity) CrashLoopStore.left(a, true); }   // the next page may have resumed already
    @Override public void onActivityCreated(Activity a, Bundle b) {
        making = a;
        StuckWatch.ring();
        guests(a);
    }
    @Override public void onActivityStarted(Activity a) { guests(a); }   // one that was left open before the guests came, and is brought back in front
    @Override public void onActivityStopped(Activity a) { if (making == a) making = null; }   // covered before it was ever in front: nobody looks at it
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { if (on == a) on = null; if (making == a) making = null; }
}
