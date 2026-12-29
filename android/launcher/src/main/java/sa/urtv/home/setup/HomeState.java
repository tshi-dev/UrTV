package sa.urtv.home.setup;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * 4.4 (HomeTrust on the TV): read anywhere from its small file; written only by asking {@link HomeStateProvider}, which lives in the rescue's own process, so the add-on
 * gets an answer, and the rescue its file, also while our home hangs.
 */
public final class HomeState {
    private HomeState() { }

    static final String AUTHORITY = sa.urtv.home.ExtrasWords.TRUST_AUTHORITY;
    /** the provider's words: TRUST is the add-on's question; the others are this app's own */
    static final String TRUST = sa.urtv.home.ExtrasWords.TRUST, SETTLE = "settle", START = "start", EXTEND = "extend", FIELD = "field", PASS = "pass", FAIL = "fail", DUE = "due", PAID = "paid", ASKED = "asked", CLEAR = "clear", LIVES = "lives";
    static final String TAKE = sa.urtv.home.ExtrasWords.TAKE, FILTER = sa.urtv.home.ExtrasWords.FILTER, RESULT = "result", FOR = "for", ID = "id", KEY = "key", VALUE = "value";

    /** Android's own number of this start of the TV; -1 when it does not say (before Android 7) */
    public static long boot(Context c) {
        try { return Settings.Global.getInt(c.getContentResolver(), "boot_count", -1); } catch (RuntimeException e) { return -1; }
    }

    /** the state as it counts now: a trial that nobody finished reads as FAILED */
    static HomeTrust read(Context c) {
        FileStore f = new FileStore(c);
        String debt = f.get(HomeTrust.DEBT), t = f.get(HomeTrust.FILE);
        return HomeTrust.read(debt, t, t != null || HomeTrust.open(debt) ? null : first(c, f)).at(boot(c), SystemClock.elapsedRealtime());
    }

    /** the first look on this TV (HomeTrust.first), before any file is there */
    static HomeTrust first(Context c, FileStore f) {
        boolean updated = false;
        try {
            android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            updated = p.lastUpdateTime > p.firstInstallTime;
        } catch (Exception ignored) { }
        return HomeTrust.first(updated, holder(c), SetupHook.journalState(f));
    }

    /** who holds Home now */
    static HomeTrust.Holder holder(Context c) {
        if (SetupHook.oursIsDefault(c) || sa.urtv.home.ExtrasWords.ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(c))) return HomeTrust.Holder.OURS;
        try {
            android.content.pm.ResolveInfo r = c.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return r == null || r.activityInfo == null || !SetupEngine.realHome(r.activityInfo.packageName + "/" + r.activityInfo.name) ? HomeTrust.Holder.UNKNOWN : HomeTrust.Holder.OTHER;
        } catch (RuntimeException e) { return HomeTrust.Holder.UNKNOWN; }
    }

    /** nothing was ever tried here: an app and a screensaver beside the TV's own home (R-1018); not while Android does not say yet who Home is */
    public static boolean untried(Context c) { try { HomeTrust t = read(c); return t.state == HomeTrust.State.NONE && !"1".equals(t.get("wait")) && !"1".equals(t.get("lost")); } catch (RuntimeException e) { return false; } }
    /** R-1018: the person went through the setup, its undo or the way back to the TV's own home: that is their answer, the home does not ask about it again (the settings' row stays) */
    public static void answered(Context c) {
        try { c.getApplicationContext().getSharedPreferences("home_nudge", Context.MODE_PRIVATE).edit().putInt("home_offer", 99).apply(); } catch (RuntimeException ignored) { }   // HomeNudgeRule.REFUSED
    }

    /** our home may take Home and keep it (never throws; not readable = no) */
    public static boolean mayTake(Context c) { try { return read(c).mayTake(); } catch (RuntimeException e) { return false; } }

    /** the line of the problem report (HomeTrust.reportLine), also after a rescue with no adb */
    public static String reportLine(Context c) {
        try { FileStore f = new FileStore(c); return HomeTrust.reportLine(read(c), f.get(ShortStarts.FILE)) + "\n" + SetupHook.lostLine(c) + "\n" + SetupHook.stockReport(c); } catch (RuntimeException e) { return "- Home trial: not readable"; }
    }

    /** the first look is written down, once, and a debt that somebody settled is paid; blocks (never on the UI thread) */
    static void settle(Context c) {
        FileStore f = new FileStore(c);
        if (f.get(HomeTrust.FILE) == null || f.trust().owed()) call(c, SETTLE, null, null);
    }

    private static HomeBook book;

    /** what may be written, with this TV's clock and alarms; only the rescue's process uses it to write. One for the process: it counts its own late tries */
    static synchronized HomeBook book(final Context c) {
        if (book != null) return book;
        final Context app = c.getApplicationContext() == null ? c : c.getApplicationContext();
        return book = new HomeBook(new FileStore(app), new HomeBook.Tv() {
            @Override public long boot() { return HomeState.boot(app); }
            @Override public long elapsed() { return SystemClock.elapsedRealtime(); }
            @Override public long now() { return System.currentTimeMillis(); }
            @Override public int build() { return sa.urtv.home.BuildConfig.VERSION_CODE; }
            @Override public String firmware() { return android.os.Build.FINGERPRINT; }
            @Override public boolean armTrial(int seconds, String id) { return new SetupDeadman(app).armTrial(seconds, id); }
            @Override public void disarmTrial() { new SetupDeadman(app).disarmTrial(); }
            @Override public boolean armRecovery(int seconds, String word) { return new SetupDeadman(app).armRecovery(seconds, word); }
            @Override public void disarmRecovery() { new SetupDeadman(app).disarm(); }
        });
    }

    /** the rescue's process: HomeSwitch.pay with what Android says here. An app this one may not see counts as off: the give-back over adb takes it out of the list */
    static boolean pay(final Context c) {
        final android.content.pm.PackageManager pm = c.getPackageManager();
        return HomeSwitch.pay(new FileStore(c), book(c), new HomeSwitch.Tv() {
            @Override public String home() {
                if (sa.urtv.home.ExtrasWords.ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(c))) return SetupEngine.HOME_ACTIVITY;   // R-611: another home may open while the role is still ours
                android.content.pm.ResolveInfo r = pm.resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
                return r == null || r.activityInfo == null ? "" : r.activityInfo.packageName + "/" + r.activityInfo.name;
            }
            @Override public boolean on(String pkg) { try { return pm.getApplicationInfo(pkg, 0).enabled; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; } }
        });
    }

    private static Bundle time(long ms) { Bundle b = new Bundle(); b.putLong(FOR, ms); return b; }

    /** a new trial, only after the person's own OK: its number, "" when it was not written (then nothing may be switched). The rescue comes when {@code ms} pass without another word */
    static String begin(Context c, long ms) { Bundle b = call(c, START, null, time(ms)); return ok(b) ? b.getString(ID, "") : ""; }

    /** the trial with this number goes on to its next stage */
    static boolean extend(Context c, String id, long ms) { return ok(call(c, EXTEND, id, time(ms))); }

    /** one more word in the state's record (watch, step, ready) */
    static boolean field(Context c, String id, String key, String value) {
        Bundle b = new Bundle();
        b.putString(KEY, key); b.putString(VALUE, value);
        return ok(call(c, FIELD, id, b));
    }

    static boolean pass(Context c, String id) { return ok(call(c, PASS, id, null)); }

    /** the rescue: FAILED is written, the add-on told, the TV's own home opened and given Home back (Rescue). Never waits for the whole of it */
    static boolean fail(Context c, String id, String why) { Bundle b = new Bundle(); b.putString(VALUE, why); return ok(call(c, FAIL, id, b)); }

    /** R-716: our home rests after it failed (HomeRest): a small file, read where the state is read */
    static HomeRest rest(Context c) { return HomeRest.parse(new FileStore(c).get(HomeRest.FILE), sa.urtv.home.BuildConfig.VERSION_CODE); }

    static boolean resting(Context c) { return rest(c).resting(System.currentTimeMillis()); }

    /** R-716: our home drew and lived a minute: what it rested for is over, and the add-on may watch again. On a thread; nothing is asked when nothing was written */
    public static void lives(final Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { try { if (rest(app).open()) call(app, LIVES, null, null); } catch (RuntimeException ignored) { } } }, "home-lives").start();
    }

    /** the person says the remote is dead: whatever the state is */
    public static boolean failByPerson(Context c) { return fail(c, "", "person"); }

    /** a trial that nobody finished was found: the rescue, if it is still so */
    static boolean due(Context c, String id) { return ok(call(c, DUE, id, null)); }

    /** the TV was restored: the debt is paid when the check says so */
    static boolean paid(Context c) { return ok(call(c, PAID, null, null)); }

    static boolean asked(Context c) { return ok(call(c, ASKED, null, null)); }

    /** «تراجع», or the person took the TV's own home themselves: nothing is tried any more (a failed trial stays failed) */
    static void clear(Context c) { call(c, CLEAR, null, null); }

    private static boolean ok(Bundle b) { return b != null && b.getBoolean(RESULT, false); }

    private static Bundle call(Context c, String method, String arg, Bundle extras) {
        try { return c.getContentResolver().call(Uri.parse("content://" + AUTHORITY), method, arg, extras); }
        catch (RuntimeException e) { android.util.Log.w("UrTVRescue", "home state: no answer"); return null; }
    }

    // ---- ShortStarts: starts of the TV that ended at once

    /** at the start of the home's process: ten minutes after the TV's start this start is a good one, key or no key */
    public static void startIsFineLater(final Context c) {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { fine(c, false); } }, Math.max(0, ShortStarts.LONG_ENOUGH_MS - SystemClock.elapsedRealtime()));
    }

    private static volatile long okWritten = -2;

    /** a key came to one of our screens, or the TV is on long enough: this start is a good one. Cheap after the first time; written on a thread */
    public static void startIsFine(final Context c) { fine(c, true); }

    /** R-736: the page after short starts opened the TV's own home by itself: from here only a key makes this start a good one. A TV that is on for ten minutes with its own home says nothing about the remote on ours, and the next start would be dead again */
    static void nobodyCame(Context c) { SetupHook.lostNote(c, HomeLost.SHORT_STARTS); try { new FileStore(c).put(ShortStarts.ALONE_FILE, boot(c) + "\n"); HomeStateProvider.changed(c); } catch (java.io.IOException ignored) { } }

    /** R-747: that was in this start of the TV: ours stays held back for all of it, not for ten minutes, or the add-on's watch brought the dead remote back */
    static boolean alone(Context c) { long b = boot(c); return b >= 0 && number(new FileStore(c), ShortStarts.ALONE_FILE) == b; }

    /** R-751: our home failed and did not live since, or it was repaired after {@code since}: for an Android that cannot say how a process ended */
    static boolean broke(Context c, long since) { HomeRest r = rest(c); return r.open() || r.repairedAt > since && since > HomeRest.CLOCK_SET; }

    private static void fine(final Context c, final boolean key) {
        final Context app = c.getApplicationContext();
        if (okWritten != -2) return;
        okWritten = -1;
        new Thread(new Runnable() {
            @Override public void run() {
                try { long b = boot(app); boolean was = heldStart(app); boolean good = key || !alone(app); if (good) new FileStore(app).put(ShortStarts.OK_FILE, b + "\n"); okWritten = good ? b : -2; HomeDoor.refresh(app); if (was) { SetupHook.tellWatchNow(app); sa.urtv.home.Extras.trustChanged(app); } }
                catch (Exception e) { okWritten = -2; }
            }
        }, "home-starts").start();
    }

    /** this start is counted (once per start of the TV, whoever asks first); true: our home, its watch, catch and filter are held back now */
    static boolean held(Context c) { return heldStart(c) && ShortStarts.holds(SystemClock.elapsedRealtime(), alone(c)); }

    /** the same whatever the time: at the ten minutes' end the hold is over, and those who were held must hear it (R-668) */
    private static boolean heldStart(Context c) {
        try {
            FileStore f = new FileStore(c);
            long boot = boot(c), ok = number(f, ShortStarts.OK_FILE);
            ShortStarts last = ShortStarts.parse(f.get(ShortStarts.FILE)), now = ShortStarts.at(last, ok, boot);
            if (now != last) f.put(ShortStarts.FILE, now.text());
            return now.held(ok);
        } catch (Exception e) {
            return false;
        }
    }

    public static final long CUTS_MS = ShortStarts.LONG_ENOUGH_MS;   // this long on, a start counts as a good one and the count begins again

    /**
     * R-1022: the power was cut just before this start and no key came in that one or this one, on a TV whose home is ours: how often more it must go before the page that gives the TV's
     * own home back comes by itself ({@link ShortStarts}); 0: nothing to say. Reads files: not on the UI thread.
     */
    public static int cutsLeft(Context c) {
        try {
            if (SystemClock.elapsedRealtime() >= CUTS_MS || !mayTake(c) || heldStart(c) || HomeDoor.stock(c) == null) return 0;   // no home of the TV's own is on: the words would promise it
            FileStore f = new FileStore(c);
            ShortStarts now = ShortStarts.parse(f.get(ShortStarts.FILE));
            return now.boot == boot(c) && number(f, ShortStarts.OK_FILE) != now.boot ? now.left() : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static long number(FileStore f, String file) { try { return Long.parseLong(SetupHook.trim(f.get(file))); } catch (NumberFormatException e) { return -1; } }
}
