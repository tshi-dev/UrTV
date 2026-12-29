package sa.urtv.home.setup;

import android.content.Context;

import java.io.File;

/**
 * R-716: what the page after a failed home (SafeActivity) does to bring a picture back by itself, in the rescue's process: what broke is not here. Never on the UI thread. HomeRest has the rules.
 */
public final class HomeCare {
    private HomeCare() { }

    /** repair ours and try it once more; the TV's own home, and ours rests; the TV's own home at once: ours may not be the home now (HomeTrust), or its trial just failed (HomeDoor.crashed) */
    public static final int REPAIR = 0, OWN = 1, PASS = 2;
    /** the first rest: what the page keeps to by itself where the storage is full and no rest can be written */
    public static final long FIRST_REST_MS = HomeRest.RESTS[0];

    /** {@code home}: a press of Home reached the home that failed; {@code tried}: it failed on the try after a repair */
    public static int plan(Context c, boolean home, boolean tried) {
        try {
            HomeTrust t = HomeState.read(c);
            if (t.state == HomeTrust.State.TRIAL || home && !t.mayAnswer() && !"1".equals(t.get("wait")) && HomeDoor.stock(c) != null) return PASS;
            if (HomeState.resting(c)) return OWN;   // it rests already (the page was made again, or our icon was pressed): no other repair
        } catch (RuntimeException ignored) { }
        return tried ? OWN : REPAIR;
    }

    /** our home's process is ended (nothing of it is kept in memory), what can be made again is deleted, never a setting or a favourite: @return how long the home is light from here */
    public static long repair(Context c) {
        Rescue.endHome(c);
        clean(c);
        HomeRest r = HomeState.rest(c);
        long light = r.repaired(System.currentTimeMillis());
        HomeStateProvider.write(c, r);
        return light;
    }

    /** ours rests from now on (one that rests already goes on resting, not longer), and the add-on hears it: @return how long the home is light when it comes back */
    public static long rest(Context c) {
        Rescue.endHome(c);
        HomeRest r = HomeState.rest(c);
        long now = System.currentTimeMillis();
        boolean rested = r.resting(now);
        if (!r.resting(now)) { r.rest(now); HomeStateProvider.write(c, r); }
        HomeStateProvider.changed(c);
        if (!rested) SetupHook.lostNote(c, HomeLost.RESTS);   // R-1442: last, the reports only
        Rescue.tellAddon(c);
        RestOverReceiver.in(c, r.until - now);
        return r.until - now + HomeRest.HOUR;
    }

    /** ours is wanted now: @return how long the home is light from here */
    public static long wake(Context c) {
        Rescue.endHome(c);
        HomeRest r = HomeState.rest(c);
        r.wake();
        HomeStateProvider.write(c, r);
        HomeStateProvider.changed(c);
        Rescue.tellAddon(c);
        return HomeRest.HOUR;
    }

    /** how long ours still rests; 0: it may be tried */
    public static long left(Context c) {
        HomeRest r = HomeState.rest(c);
        long now = System.currentTimeMillis();
        return r.resting(now) ? r.until - now : 0;
    }

    /** our home's process is ended (CrashLoopStore.again) */
    public static void end(Context c) { Rescue.endHome(c); }

    /** a light home fell and none of ours has lived since: the next light one goes without what this one had more than the clock and the apps, its photo (R-716's file, read as the state is) */
    public static boolean fell(Context c) { return HomeState.rest(c).rests > 0; }

    /** our home's process is there */
    public static boolean homeRuns(Context c) { return Rescue.homeProcess(c) != 0; }

    /** the caches of the app and of its web pages, and the kept copy of the photo: all of it is made again by itself. A full storage gets room too */
    private static void clean(Context c) {
        try {
            empty(c.getCacheDir());
            empty(c.getCodeCacheDir());
            new File(c.getFilesDir(), "wall-small.webp").delete();
            caches(new File(c.getApplicationInfo().dataDir, "app_webview"), 3);
        } catch (RuntimeException ignored) { }
    }

    private static void caches(File dir, int deep) {
        File[] all = dir.listFiles();
        if (all == null || deep == 0) return;
        for (File f : all) if (f.isDirectory()) { if (f.getName().matches(".*Cache.*")) empty(f); else caches(f, deep - 1); }
    }

    /** a link is taken away, never followed */
    private static void empty(File dir) {
        File[] all = dir == null ? null : dir.listFiles();
        if (all == null) return;
        for (File f : all) {
            if (f.isDirectory() && !java.nio.file.Files.isSymbolicLink(f.toPath())) empty(f);
            f.delete();
        }
    }
}
