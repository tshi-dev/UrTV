package sa.urtv.home.setup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;

import sa.urtv.home.StockHome;

/**
 * 4.4, the pass-through: MainActivity stays the HOME entry (nothing of ours is ever turned off, so an update is not touched), but while our home may not be the TV's home
 * (HomeTrust) a press of Home that reaches it opens the TV's own home by its name, at once: nothing drawn, no WebView, no adb and no permission needed.
 *
 * Our home's own screen asks only what is kept in memory: it is read when the process starts, and again whenever the state is written (the rescue's process says so) or our home
 * comes back. Anything but a clear yes there goes to DoorActivity, an empty page that reads the disk on a thread and decides.
 */
public final class HomeDoor {
    private HomeDoor() { }

    static final String TRIES = "home-pass.txt";
    /** Android's own mark on a HOME that the remote's button started (Android 10 and newer, not on every TV) */
    private static final String FROM_KEY = "android.intent.extra.FROM_HOME_KEY";

    /** what one read of the disk said */
    static final class Look {
        HomeTrust t;
        boolean held, alone, broken, rest, only;
        long boot;
        ComponentName stock;
        int decide(boolean homePress) { return PassRule.decide(homePress, rest, t.at(boot, SystemClock.elapsedRealtime()), held && ShortStarts.holds(SystemClock.elapsedRealtime(), alone), stock != null, broken, only); }
    }

    private static volatile Look last;

    public static boolean homePress(Intent i) { return i != null && Intent.ACTION_MAIN.equals(i.getAction()) && i.hasCategory(Intent.CATEGORY_HOME); }
    public static boolean marked(Intent i) { return i != null && i.getBooleanExtra(FROM_KEY, false); }

    /** at the start of the home's process: the first read, on a thread, and the ear for later changes */
    public static void warm(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            read(app);
            try {
                app.getContentResolver().registerContentObserver(android.net.Uri.parse("content://" + HomeState.AUTHORITY), true, new android.database.ContentObserver(null) {
                    @Override public void onChange(boolean self) { refresh(app); }
                });
            } catch (RuntimeException ignored) { }   // every return of our home reads it again anyway
            try { HomeState.settle(app); if (HomeState.read(app).owed()) HomeState.due(app, ""); } catch (RuntimeException ignored) { }   // still owed: its alarm is set again (a rescue killed at the TV's start had set none)
        } }, "home-door-first").start();
    }

    static void refresh(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { read(app); } }, "home-door-read").start();
    }

    /** reads the disk (never on the UI thread) and keeps it. Where ours may be the home nothing more is asked, so a slow TV's first screen does not wait for the list of its homes */
    static Look read(Context c) {
        Look l = new Look();
        try {
            FileStore f = new FileStore(c);
            l.boot = HomeState.boot(c);
            HomeTrust t = HomeState.read(c);
            l.t = HomeTrial.LIVE.asked(t);
            if (l.t != t) HomeState.asked(c);   // the person's no is not on the disk yet: written again
            l.held = HomeState.held(c);
            l.alone = l.held && HomeState.alone(c);
            if (f.get(HomeTrust.FILE) == null && !"1".equals(t.get("wait"))) HomeState.settle(c);   // Android says now who Home is
            l.rest = HomeState.resting(c);
            if (!l.t.mayAnswer() || l.held || l.rest) {
                l.broken = PassRule.broken(f.get(TRIES), SystemClock.elapsedRealtime());
                l.stock = stock(c);
                l.only = l.stock == null && other(c) == null && RescueActivity.shut(c) == null;   // R-1444
                HomeTrust raw = HomeTrust.parse(f.get(HomeTrust.FILE));
                if (l.t.state == HomeTrust.State.FAILED && !l.t.owed() && raw.state == HomeTrust.State.TRIAL) HomeState.due(c, raw.get("id"));   // a trial nobody finished: the rescue says so
            }
        } catch (RuntimeException e) {
            l.t = HomeTrust.of(HomeTrust.State.SAFE);   // no home of the TV known: ours stays usable
        }
        last = l;
        return l;
    }

    /** UI thread, nothing read: true: this start of our home is answered elsewhere, and the caller draws nothing */
    public static boolean handled(Activity a, Intent i) {
        if (!homePress(i)) return false;   // our tile, the setup, a notification: our home, always
        SetupHook.homePressed(a);
        Look l = last;
        if (l != null && l.decide(true) == PassRule.SHOW) return false;
        return door(a, i);
    }

    private static boolean door(Activity a, Intent i) {
        try {
            a.startActivity(new Intent(a, DoorActivity.class).putExtra(DoorActivity.MARKED, marked(i)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            return true;
        } catch (RuntimeException e) {
            return false;   // the home screen comes first
        }
    }

    /** our home is in front again: the state is read on a thread, and only when ours may not be the home (or is held back) is the press looked at as in onCreate */
    public static void resumed(final Activity a, final java.util.function.BooleanSupplier still) {
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            if (read(app).decide(true) == PassRule.SHOW) return;
            a.runOnUiThread(new Runnable() { @Override public void run() { if (still.getAsBoolean() && !a.isFinishing()) handled(a, a.getIntent()); } });
        } }, "home-door").start();
    }

    /** our home died twice right after starting (CrashLoop): in a trial, that trial failed */
    public static void crashed(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try { HomeTrust t = HomeState.read(app); if (t.state == HomeTrust.State.TRIAL) HomeState.fail(app, t.get("id"), "crash"); } catch (RuntimeException ignored) { }
        } }, "home-rescue").start();
    }

    /** R-1498: never with the HOME category: from Android 11 on it is then taken for the home, and one that dies at its start is started again without end */
    static Intent intent(ComponentName stock) {
        return new Intent(Intent.ACTION_MAIN).setComponent(stock).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    /** the TV's own home that is on: the one the switch wrote down, else the first real one (never ours, the setup wizard or a settings stand-in) */
    static ComponentName stock(Context c) {
        String was = SetupHook.field(String.valueOf(new FileStore(c).get("home-switch.json")), "stock");
        ComponentName first = null;
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            if (r.activityInfo == null || !StockHome.real(r.activityInfo.packageName, r.activityInfo.name)) continue;
            ComponentName n = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            if (n.equals(ComponentName.unflattenFromString(was))) return n;
            if (first == null) first = n;
        }
        return first;
    }

    /**
     * R-735: only for who found no home of the TV ({@link #stock}): the fallback home of «إنقاذ تلفزيونك» (RescueHome), where the setup turned it on before it turned the TV's own off; it
     * shows the person's apps and the ways back. null: not there, or off. It is no home of the TV: StockHome.real never takes it for one. Asks Android: never on the UI thread; never throws
     */
    public static ComponentName fallback(Context c) {
        try {
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(RescueHome.PKG), 0))
                if (r.activityInfo != null && RescueHome.ALIAS_CLASS.equals(r.activityInfo.name)) return new ComponentName(RescueHome.PKG, RescueHome.ALIAS_CLASS);
        } catch (RuntimeException ignored) { }   // a page that found nothing else asks this: it must not die of it
        return null;
    }

    /** the home that is opened in place of ours: the TV's own, else the fallback; null: neither is there. Never throws */
    static ComponentName other(Context c) {
        ComponentName s = null;
        try { s = stock(c); } catch (RuntimeException ignored) { }
        return s != null ? s : fallback(c);
    }
}
