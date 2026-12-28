package sa.urtv.screensaver;

import android.app.Application;

/** The process of the screensaver app: the net under its screens' focus on Android 8.0 (FocusGuard), and «البيت نايم» on its pages (AsleepVeil). */
public final class SaverApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        try { FocusGuard.start(this); } catch (RuntimeException e) { android.util.Log.w("UrTVFocus", "no guard: " + e.getClass().getName()); }
        try { registerActivityLifecycleCallbacks(new AsleepVeil(this)); } catch (RuntimeException e) { android.util.Log.w("UrTVAsleep", "no veil: " + e.getClass().getName()); }
    }
}
