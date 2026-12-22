package sa.urtv.home.setup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;

import sa.urtv.home.StockHome;

/**
 * 4.4, the pass-through: MainActivity stays the HOME entry (nothing of ours is ever turned off, so an update is not touched), but while our home may not be the TV's home
 * (HomeTrust) a press of Home that reaches it opens the TV's own home by its name, at once: nothing drawn, no WebView, no adb and no permission needed.
 */
public final class HomeDoor {
    private HomeDoor() { }

    static final String TRIES = "home-pass.txt";

    private static boolean homePress(Intent i) { return i != null && Intent.ACTION_MAIN.equals(i.getAction()) && i.hasCategory(Intent.CATEGORY_HOME); }

    /** true: this start of our home was answered elsewhere, and the caller draws nothing */
    public static boolean handled(Activity a, Intent i) {
        try {
            HomeTrust t = HomeState.read(a);
            HomeState.settleSoon(a);
            FileStore f = new FileStore(a);
            if (t.state == HomeTrust.State.FAILED && HomeTrust.parse(f.get(HomeTrust.FILE)).state == HomeTrust.State.TRIAL) failSoon(a, t.get("why"));   // a trial nobody finished: the rescue says so
            ComponentName stock = stock(a);
            long now = android.os.SystemClock.elapsedRealtime();
            int tries = PassRule.tries(f.get(TRIES), now);
            int d = PassRule.decide(homePress(i), t, t.mayTake() && HomeState.held(a), stock != null, tries);
            if (d == PassRule.SHOW) return false;
            if (d == PassRule.PASS) {
                try { f.put(TRIES, PassRule.after(tries, now)); } catch (java.io.IOException ignored) { }
                try { a.startActivity(intent(stock)); return true; } catch (RuntimeException e) { d = PassRule.PAGE; }   // it cannot be opened: the page
            }
            a.startActivity(new Intent(a, RescueActivity.class).putExtra(RescueActivity.WHY, d == PassRule.HELD ? RescueActivity.STARTS : RescueActivity.NO_STOCK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (RuntimeException e) {
            return false;   // the home screen comes first
        }
    }

    /** our home is in front again: the state is read on a thread, and only when ours may not be the home (or is held back) is the press looked at as in onCreate */
    public static void resumed(final Activity a, final java.util.function.BooleanSupplier still) {
        new Thread(new Runnable() { @Override public void run() {
            try { if (HomeState.mayTake(a) && !HomeState.held(a)) return; } catch (RuntimeException e) { return; }
            a.runOnUiThread(new Runnable() { @Override public void run() { if (still.getAsBoolean() && !a.isFinishing()) handled(a, a.getIntent()); } });
        } }, "home-door").start();
    }

    /** our home died twice right after starting (CrashLoop): in a trial, that trial failed */
    public static void crashed(Context c) {
        try { if (HomeState.read(c).state == HomeTrust.State.TRIAL) failSoon(c, "crash"); } catch (RuntimeException ignored) { }
    }

    private static void failSoon(Context c, final String why) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { HomeState.fail(app, why); } }, "home-rescue").start();
    }

    static Intent intent(ComponentName stock) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(stock).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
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
}
