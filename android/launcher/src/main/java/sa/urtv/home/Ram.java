package sa.urtv.home;

import android.app.ActivityManager;
import android.content.Context;

/**
 * A weak TV (a user report on 4.1: heavy lag after the update; 1.5–2 GB of memory is common): Android's own low-RAM flag, or under LOW_MB of memory
 * in all. On such a TV the home does less: the remote's keys outside the home are not filtered (TypeService), the markets' live mode starts off and
 * asks at most every 60 s, the home card page gets «lowram=1» (slower timers, no shadows), and the home lets its pictures and its card page go when
 * another app is in front (MainActivity.onTrimMemory). Read once: neither changes while the app runs.
 * Three tiers (LOW, MID, NORMAL) since step 47: see tier().
 */
public final class Ram {
    private Ram() { }

    /** the tiers: LOW does every cut, MID only the cheap memory ones, NORMAL none */
    public static final int LOW = 0, MID = 1, NORMAL = 2;

    /**
     * Under 2000 MB in all (the 1.5–1.9 GB sets: a «2 GB» Skyworth 1.68, Haier 1.83, Changhong are the ones that really struggle) is LOW, as is Android's own
     * low-RAM flag; 2000 to under 2600 MB (a TCL at 2394) is MID; 2600 and up is NORMAL. A «3 GB» TV reports about 2.8 GB. The saver app has the same numbers
     * (Prefs.ramTier; tests/ram_tier_test.py keeps the two the same).
     */
    static final long LOW_MB = 2000, MID_MB = 2600;

    private static volatile int tier = -1;

    /** The rule, with no Android in it (tests/RamRun.java): the low-RAM flag, or a known total under LOW_MB is LOW; under MID_MB MID. 0 = unknown: NORMAL (as before). */
    static int tier(boolean lowRamFlag, long totalMb) {
        if (lowRamFlag || (totalMb > 0 && totalMb < LOW_MB)) return LOW;
        return totalMb > 0 && totalMb < MID_MB ? MID : NORMAL;
    }

    /** A14 (4.3.3): this many cores or fewer is LOW whatever the memory (the saver's Prefs.LITE_CORES is the same) */
    static final int LITE_CORES = 2;

    /** the rule with the cores (0 = not known): few cores is LOW too */
    static int tier(boolean lowRamFlag, long totalMb, int cores) { return cores > 0 && cores <= LITE_CORES ? LOW : tier(lowRamFlag, totalMb); }

    /** A14 «الوضع الخفيف» (set in the screensaver's settings, read through ConfigSnapshot): "on" is LOW, "off" never LOW (MID's memory cuts stay), "auto" the same as "off" since 4.4 (it never turns itself on: LiteOffer asks), but a TV that was light on "auto" before that keeps it ({@code kept}) */
    static int liteTier(int found, String lite, boolean kept) { return "on".equals(lite) ? LOW : "auto".equals(lite) && kept ? found : Math.max(found, MID); }

    /** was this app here before the update that stopped the automatic light mode? Decided once, at its first start, and kept: a new install is never «kept» */
    private static boolean kept(Context c, android.content.SharedPreferences sp) {
        if (sp.contains("kept")) return sp.getBoolean("kept", false);
        boolean was = false;
        try {
            android.content.pm.PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            was = i.lastUpdateTime > i.firstInstallTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) { }
        sp.edit().putBoolean("kept", was).apply();
        return was;
    }

    private static volatile int found = -1;

    /** the tier the TV itself has (its memory and cores), whatever «الوضع الخفيف» says; read once */
    static int found(Context c) {
        int t = found;
        if (t < 0) {
            boolean flag = false;
            long mb = 0;
            try {
                ActivityManager am = (ActivityManager) c.getApplicationContext().getSystemService(Context.ACTIVITY_SERVICE);
                flag = am.isLowRamDevice();
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                mb = mi.totalMem / (1024 * 1024);
            } catch (RuntimeException ignored) { }
            found = t = tier(flag, mb, Runtime.getRuntime().availableProcessors());
        }
        return t;
    }

    /**
     * the tier for what nobody sees (memory given back behind another app, the add-on's key filter): on "auto" the TV's own, so a 1 GB TV is not
     * asked for more while light mode waits for a yes
     */
    public static int memory(Context c) {
        int t = tier(c);
        try {
            android.content.SharedPreferences sp = c.getApplicationContext().getSharedPreferences("ram", Context.MODE_PRIVATE);
            if ("auto".equals(sp.getString("lite", "auto")) && named(sp.getString("force", "")) < 0) return Math.min(t, found(c));
        } catch (RuntimeException ignored) { }
        return t;
    }

    /** the screensaver's «الوضع الخفيف» as the last read of its settings said; a change counts at once for what asks the tier from then on (the rest from the next start of the home) */
    static void lite(Context c, String v) {
        String lite = "on".equals(v) || "off".equals(v) ? v : "auto";
        try {
            android.content.SharedPreferences sp = c.getApplicationContext().getSharedPreferences("ram", Context.MODE_PRIVATE);
            if (lite.equals(sp.getString("lite", "auto"))) return;
            sp.edit().putString("lite", lite).apply();
            tier = -1;
        } catch (RuntimeException ignored) { }
    }

    /** a forced tier by name (the debug switch, `dock.sh ramtier`); -1 = none */
    static int named(String n) { return "low".equals(n) ? LOW : "mid".equals(n) ? MID : "normal".equals(n) ? NORMAL : -1; }

    /** This TV: read once (a forced tier from `dock.sh ramtier` wins, from the next start of the app). The one place that decides. */
    public static int tier(Context c) {
        int t = tier;
        if (t < 0) {
            t = found(c);
            // review F141 (the owner, 1 Dec): a slow processor never turns «الوضع الخفيف» on by itself: the screensaver's settings suggest it once
            try {
                android.content.SharedPreferences sp = c.getApplicationContext().getSharedPreferences("ram", Context.MODE_PRIVATE);
                t = liteTier(t, sp.getString("lite", "auto"), kept(c, sp));   // A14 «الوضع الخفيف»
                // review F141 (the owner, 1 Dec): the weak-TV signs (LiteAuto) never turn «الوضع الخفيف» on by themselves: the row and the home say it is SUGGESTED, the person says yes
                int f = named(sp.getString("force", ""));
                if (f >= 0) t = f;   // the tester's switch wins
            } catch (RuntimeException ignored) { }
            tier = t;
        }
        return t;
    }

    /** the debug switch: "low", "mid", "normal" or "auto" (back to the real tier); true when it was understood */
    public static boolean force(Context c, String name) {
        if (!"auto".equals(name) && named(name) < 0) return false;
        c.getApplicationContext().getSharedPreferences("ram", Context.MODE_PRIVATE).edit().putString("force", "auto".equals(name) ? "" : name).commit();
        return true;
    }

    /** LOW: every cut (the key filter, the markets' live mode, the page's slower timers, no transitions, one photo layer) */
    public static boolean low(Context c) { return tier(c) == LOW; }

    /** ComponentCallbacks2's levels: TRIM_MEMORY_UI_HIDDEN and TRIM_MEMORY_MODERATE (the home in the background, the system short of memory) */
    static final int TRIM_UI_HIDDEN = 20, TRIM_MODERATE = 60;

    /**
     * Hotfix 4.3 (a user: the picture goes soft for a few seconds on the way back): the home lets its photos and its card page go only when the system really asks. LOW: as the app goes behind another
     * (UI_HIDDEN); MID: only from MODERATE on; NORMAL: never. (tests/RamRun.java)
     */
    static boolean trimNow(int tier, int level) { return tier == LOW ? level >= TRIM_UI_HIDDEN : tier == MID && level >= TRIM_MODERATE; }

    /** LOW or MID: the cheap memory cuts (the pictures and the card page let go behind another app, the markets a little slower) */
    public static boolean tight(Context c) { return tier(c) != NORMAL; }
}
