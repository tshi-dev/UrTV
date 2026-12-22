package sa.urtv.screensaver;

import android.app.Application;

/** The process of the screensaver app: only the net under its screens' focus on Android 8.0 (FocusGuard); on any other Android it does nothing. */
public final class SaverApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        try { FocusGuard.start(this); } catch (RuntimeException e) { android.util.Log.w("UrTVFocus", "no guard: " + e.getClass().getName()); }
    }
}
