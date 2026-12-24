package sa.urtv.home;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** R-711: is a page of this app the resumed one, whichever it is? The add-on asks (ExtrasWords.HOME_FRONT) before its watch brings our home: a list of the TV's own home over such a page was opened by the person. */
final class Front implements Application.ActivityLifecycleCallbacks {
    private static volatile Activity on;   // let go at its pause, which always comes before its end

    static boolean is() { return on != null; }

    @Override public void onActivityResumed(Activity a) { on = a; }
    @Override public void onActivityPaused(Activity a) { if (on == a) on = null; }   // the next page may have resumed already
    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityStarted(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { if (on == a) on = null; }
}
