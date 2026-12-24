package sa.urtv.home;

import android.app.Activity;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.nio.charset.StandardCharsets;

/**
 * Debug builds only (the fake TVs): breaks our home on purpose, as files/break.txt says, so what the person sees then can be watched (tester/auto/ci/matrix/s14_broken.py). One line, «what when who»:
 * what: crash (an exception), native (the process dies outside Java), freeze (the page's thread stops); when: create (the home's onCreate), process (before any screen), or that many
 * milliseconds after the home came to the front; who: always, full (only the full home, a light start is whole: LightStart), once (the file is deleted first).
 */
public final class DebugBreak extends ContentProvider implements Application.ActivityLifecycleCallbacks {
    private String what, when, who;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public boolean onCreate() {
        try {
            String[] p = new String(java.nio.file.Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).trim().split(" ");
            what = p[0]; when = p[1]; who = p[2];
        } catch (Exception none) { return true; }
        if ("process".equals(when)) new Thread(() -> { SystemClock.sleep(200); if (!CrashLoopStore.bare(getContext())) act(); }, "debug-break").start();
        else ((Application) getContext().getApplicationContext()).registerActivityLifecycleCallbacks(this);
        return true;
    }

    private File file() { return new File(getContext().getFilesDir(), "break.txt"); }

    private void act() {
        if (!file().exists()) return;   // the fault was taken away while this process waited behind another home
        if ("full".equals(who) && LightStart.on()) return;
        if ("once".equals(who) && !file().delete()) return;
        android.util.Log.w("UrTVBreak", what + " now, on purpose");
        if ("freeze".equals(what)) while (true) SystemClock.sleep(1_000);
        if ("native".equals(what)) { android.os.Process.sendSignal(android.os.Process.myPid(), 11); SystemClock.sleep(500); android.os.Process.sendSignal(android.os.Process.myPid(), 9); }
        throw new IllegalStateException("broken on purpose");
    }

    private final Runnable later = this::act;

    @Override public void onActivityCreated(Activity a, Bundle b) { if ("create".equals(when) && a instanceof MainActivity) main.postAtFrontOfQueue(later); }   // after the screen was made, before its first picture
    @Override public void onActivityResumed(Activity a) { if (!"create".equals(when) && a instanceof MainActivity) { main.removeCallbacks(later); main.postDelayed(later, Long.parseLong(when)); } }
    @Override public void onActivityPaused(Activity a) { if (a instanceof MainActivity) main.removeCallbacks(later); }
    @Override public void onActivityStarted(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
