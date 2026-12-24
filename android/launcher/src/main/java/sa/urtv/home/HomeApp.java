package sa.urtv.home;

import android.app.Application;

/** The process of the home: starts what must live as long as it does (MuteKeep's screen and shutdown receivers). */
public final class HomeApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        if (rescue()) return;   // 4.4: the rescue's own process: nothing of the home starts there
        CrashLoopStore.hook(this);   // 4.3.5 (R7): first, so a crash anywhere after it is counted (CrashLoop, SafeActivity)
        try { sa.urtv.home.setup.HomeDoor.warm(this); } catch (RuntimeException e) { startStep("door", e); }   // 4.4: may ours be the home: read on a thread now, so the first screen only looks
        // R-567 (reports 832/833, a black screen after restarts): a throw here, before any screen opened, is never a quick crash for CrashLoop (review F3),
        // so a step that failed at every start would kill the home at every start with no safe page. Each step after the hook is held on its own (the
        // home then starts without that part) and only the step and the class name are logged (UrTVCrash)
        try { sa.urtv.home.setup.HomeState.startIsFineLater(this); } catch (RuntimeException e) { startStep("starts", e); }   // 4.4: on for ten minutes: not a short start
        try { if (BuildConfig.DEBUG) strict(); } catch (RuntimeException e) { startStep("strict", e); }   // 4.4 beta 4 (lag switching apps): a debug build logs disk and slow work on the main thread (tag StrictMode), never a release
        registerActivityLifecycleCallbacks(new Front());   // 4.4 (R-711)
        try { FocusGuard.start(this); } catch (RuntimeException e) { startStep("focus", e); }   // 4.4: Android 8.0's focus search can go round for ever
        try { Extras.init(this); } catch (RuntimeException e) { startStep("extras", e); }   // 4.3.3 «إضافات تلفزيونك»: the add-on is asked with this process's context
        try { MuteKeep.start(this); } catch (RuntimeException e) { startStep("mutekeep", e); }
        try { sa.urtv.home.setup.LedgerPush.maybe(this); } catch (RuntimeException e) { startStep("ledger", e); }   // the ledger of what the setup turned off, copied to the rescue app when it changed (LedgerKeep)
        try { SaverSettingsCopy.refreshSoon(this); } catch (RuntimeException e) { startStep("settingscopy", e); }   // 4.4: a copy of the screensaver's settings, for a reinstall of it (on a thread)
        try { BetaNotes.hookCrashes(this); } catch (RuntimeException e) { startStep("betanotes", e); }   // 4.3.3: the class name of a crash, for the beta note (BetaNotes)
        ZoneFix.logger = line -> android.util.Log.i("UrTVZone", line);   // issue #55: one line when the page corrects the TV's zone data
        NetLog.logger = new NetLogcat();   // G3: one line per 10 minutes of requests (tag UrTVNet)
    }

    /** this is the ":rescue" process (HomeStateProvider, Rescue) */
    private static boolean rescue() {
        if (android.os.Build.VERSION.SDK_INT >= 28) return String.valueOf(getProcessName()).endsWith(":rescue");
        try (java.io.FileInputStream in = new java.io.FileInputStream("/proc/self/cmdline")) {
            byte[] b = new byte[256];
            int n = in.read(b);
            return n > 0 && new String(b, 0, n, java.nio.charset.StandardCharsets.US_ASCII).trim().endsWith(":rescue");
        } catch (java.io.IOException e) { return false; }
    }

    /** R-567: a start step that threw: the step and the class name only (never the message: it may hold a path or a name) */
    private static void startStep(String step, RuntimeException e) {
        try { android.util.Log.w("UrTVCrash", "start step failed: " + step + " " + e.getClass().getName()); } catch (RuntimeException ignored) { }
    }

    /** debug builds only: the main thread's disk reads and writes, network and custom slow calls, and leaked closables and activities, logged (never a crash) */
    private static void strict() {
        android.os.StrictMode.setThreadPolicy(new android.os.StrictMode.ThreadPolicy.Builder()
                .detectDiskReads().detectDiskWrites().detectNetwork().detectCustomSlowCalls().penaltyLog().build());
        android.os.StrictMode.setVmPolicy(new android.os.StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects().detectActivityLeaks().detectLeakedRegistrationObjects().penaltyLog().build());
    }
}
