package sa.urtv.home;

import android.app.Application;

/** The process of the home: starts what must live as long as it does (MuteKeep's screen and shutdown receivers). */
public final class HomeApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        CrashLoopStore.hook(this);   // 4.3.5 (R7): first, so a crash anywhere after it is counted (CrashLoop, SafeActivity)
        // 4.3.8 (backport of 4.4's R-567, reports 832/833: a black screen after restarts): a throw here, before any screen opened, is never a quick crash for
        // CrashLoop, so a step that failed at every start would kill the home at every start with no safe page. Each step after the hook is held on its own
        // (the home then starts without that part) and only the step and the class name are logged (UrTVCrash)
        try { MuteKeep.start(this); } catch (RuntimeException e) { startStep("mutekeep", e); }
        try { BetaNotes.hookCrashes(this); } catch (RuntimeException e) { startStep("betanotes", e); }   // 4.3.3: the class name of a crash, for the beta note (BetaNotes)
        ZoneFix.logger = line -> android.util.Log.i("UrTVZone", line);   // issue #55: one line when the page corrects the TV's zone data
    }

    /** a start step that threw: the step and the class name only (never the message: it may hold a path or a name) */
    private static void startStep(String step, RuntimeException e) {
        try { android.util.Log.w("UrTVCrash", "start step failed: " + step + " " + e.getClass().getName()); } catch (RuntimeException ignored) { }
    }
}
