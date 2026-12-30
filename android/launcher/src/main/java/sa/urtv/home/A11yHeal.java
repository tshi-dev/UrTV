package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.List;

/**
 * Our accessibility services after an update of this app (the owner's TCL, Android 14): Android unbinds the services of a package that is
 * replaced and binds them again only when it is told the list changed or at the next boot; when nothing else is bound at that moment it also
 * writes accessibility_enabled=0 itself (AccessibilityManagerService.updateAccessibilityEnabledSettingLocked). The TV test saw exactly that:
 * our TypeService still in enabled_accessibility_services, the switch 0, nothing bound, until a reboot.
 *
 * So, after MY_PACKAGE_REPLACED, after a boot and when the home first shows: if one of our services is in the list but Android does not run it,
 * or the switch is not 1, and we hold WRITE_SECURE_SETTINGS (granted with Family DNS), the switch goes to 1 and the list is written again:
 * once without our entries, then exactly as it was, which is a change Android listens to and binds the list again. Other apps' entries are
 * never taken out or added: their text goes back as it was. An entry the list lost since we last saw it is only reported (tag UrTVA11y).
 */
public final class A11yHeal extends BroadcastReceiver {
    static final String TAG = "UrTVA11y";
    /** 4.3.3: the one service is the add-on's («إضافات تلفزيونك», ExtrasWords.SERVICE); the home has none. The check heals it after the add-on's own update too, at the home's next start or boot. */
    static final String TYPE = ExtrasWords.SERVICE, SLEEP = ExtrasWords.SERVICE;
    private static final String LIST = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, SWITCH = Settings.Secure.ACCESSIBILITY_ENABLED;
    /** time for Android to bind a service it is going to bind anyway, before we judge it is not running */
    private static final long SETTLE_MS = 8_000;
    private static boolean checkedThisProcess;

    /** MY_PACKAGE_REPLACED and BOOT_COMPLETED (manifest; only the system sends them). */
    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        if (intent != null && UpdateCarry.actionName().equals(intent.getAction())) {   // an alarm of UpdateCarry (+10 s, +30 s, a retry): the same step, for the generation it was set for
            UpdateCarry.after(app, "alarm", intent.getLongExtra("gen", -1));
            return;
        }
        if (intent != null && BootRecheck.ACTION.equals(intent.getAction())) { BootRecheck.look(app, this); return; }   // R-502: 25 s and 60 s after the boot
        final String why = intent != null && Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()) ? "replaced" : "boot";
        Extras.refresh();   // R-1689: asked now, on its thread: in a new process nobody had asked yet, and the check after the wait read «not known» as «it runs»
        if ("boot".equals(why)) BootRecheck.arm(app);   // R-502: two late looks at HOME and the key service (settings only, nothing brought to the front)
        if ("replaced".equals(why)) UpdateCarry.after(app, "replaced");   // at once, before the wait (arms the alarms)
        if ("replaced".equals(why)) rearm(app, "replaced");   // beta 2: the add-on's Home key catch judged again, now that we are installed
        final PendingResult pending = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if ("replaced".equals(why)) rearm(app, "settled");   // and once more after the install's windows (the role back on ours)
                try { check(app, why); } finally { pending.finish(); }
            }
        }, SETTLE_MS);
    }

    /** beta 2: Extras.rearmHomeKey on its own thread (a call into the add-on); a fixed word in the log */
    static void rearm(final Context app, final String when) {
        try {
            new Thread(() -> Log.i(TAG, "add-on home key " + when + ": " + Extras.rearmHomeKey(app)), "addon-rearm").start();
        } catch (RuntimeException e) {
            Log.w(TAG, "add-on home key " + when + ": not started");
        }
    }

    /** The home's first show in this process: the same check, a moment later. */
    /** beta 2: the add-on asked (its own update): the same check after the settle, on a thread of its own (a «fix-…» why: no UpdateCarry) */
    static void healSoon(Context c, final String why) {
        final Context app = c.getApplicationContext();
        try {
            new Thread(() -> {
                try { Thread.sleep(SETTLE_MS); } catch (InterruptedException e) { return; }
                check(app, why);
            }, "a11y-heal-addon").start();
        } catch (RuntimeException e) {
            Log.w(TAG, "heal " + why + ": not started");
        }
    }

    static void onStart(final Context c) {
        if (checkedThisProcess) return;
        checkedThisProcess = true;
        final Context app = c.getApplicationContext();
        UpdateCarry.after(app, "start");   // the home's first show: the same step, within the lifetime
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { check(app, "start"); } }, SETTLE_MS);
    }

    /** One of our services is in the TV's list but Android does not run it (the phone page says so instead of doing nothing). */
    public static boolean stuck(Context c) {
        String list = read(c, LIST);
        return A11yList.has(list, TYPE) && Boolean.FALSE.equals(Extras.enabledKnown());   // 4.4 (QA-6): only a real «off» (on the UI thread the kept answer, never a call)
    }

    /** 4.4: «إضافات تلفزيونك» is in the TV's list (turned on), bound or not */
    public static boolean listed(Context c) { return A11yList.has(read(c, LIST), TYPE); }

    /** 4.4: we may write the list (WRITE_SECURE_SETTINGS, granted with Family DNS): then a refused or lost bind is healed by us, else the person turns it off and on */
    static boolean canHeal(Context c) { return c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED; }

    /** Our service is in the list AND Android runs it (bound): the carry's accessibility stage is done only then. */
    static boolean listedAndBound(Context c) {
        String list = read(c, LIST);
        return A11yList.has(list, TYPE) && Boolean.TRUE.equals(Extras.enabledKnown());
    }

    static void check(Context c, String why) {
        if (!"boot".equals(why) && !why.startsWith("fix")) {   // (4.4: «fix-…», the add-on's bind healed from the offer or the bar, is no update) our own update: the mute and our entry as they were right before it (UpdateCarry), before the check below
            try { UpdateCarry.after(c, why); } catch (RuntimeException e) { Log.w(TAG, "carry " + why + " failed: " + e.getClass().getSimpleName()); }
        }
        try {
            String list = read(c, LIST), sw = read(c, SWITCH);
            SharedPreferences sp = c.getSharedPreferences("a11y", Context.MODE_PRIVATE);
            List<String> lost = A11yList.lost(sp.getString("seen", null), list);
            if (!lost.isEmpty()) Log.w(TAG, "the list lost entries since we last saw it (not put back by us): " + lost);
            sp.edit().putString("seen", list == null ? "" : list).apply();
            boolean listed = A11yList.has(list, TYPE) || A11yList.has(list, SLEEP);
            boolean running = !stuck(c);   // each of ours that is listed is bound
            boolean canWrite = c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
            String d = A11yList.decide(listed, sw, running, canWrite);
            Log.i(TAG, "check " + why + ": listed=" + listed + " switch=" + sw + " running=" + running + " -> " + d);
            if (!A11yList.HEAL.equals(d)) return;
            if (!"1".equals(sw)) Settings.Secure.putInt(c.getContentResolver(), SWITCH, 1);
            if (!running) {   // the same list again, through a change Android listens to: ours out for a moment, then the list exactly as it was
                Settings.Secure.putString(c.getContentResolver(), LIST, A11yList.without(list, TYPE, SLEEP));
                Settings.Secure.putString(c.getContentResolver(), LIST, list);
            }
            Log.i(TAG, "healed " + why + ": switch=" + read(c, SWITCH) + " list kept=" + list.equals(read(c, LIST)));
        } catch (RuntimeException e) {   // SecurityException: the permission was taken back meanwhile
            Log.w(TAG, "check " + why + " failed: " + e.getClass().getSimpleName());
        }
    }

    /** the services that are on, as Android writes them («package/class:…», "": none, null: the list could not be read, R-1742): for «تنظيف التلفزيون», which leaves them open (TvCleaner). Read only */
    public static String services(Context c) {
        String v = read(c, LIST);
        if (v != null) return v;
        // never written, or not read. Only the list itself tells: no cursor at all is a question that failed, one without a row is a TV that never had a service
        try (android.database.Cursor q = c.getContentResolver().query(Settings.Secure.getUriFor(LIST), new String[] {"value"}, null, null, null)) {
            return q == null ? null : q.moveToFirst() && q.getString(0) != null ? q.getString(0) : "";
        } catch (RuntimeException e) { return null; }
    }

    private static String read(Context c, String key) {
        try { return Settings.Secure.getString(c.getContentResolver(), key); } catch (RuntimeException e) { return null; }
    }
}
