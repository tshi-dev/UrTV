package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.tv.TvInputInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import sa.urtv.home.setup.HomeDoor;
import sa.urtv.home.setup.HomeState;

/**
 * 4.4 «يفتح على طول», the Android side of StartRule: the one app or source the person chose (nothing until they do, and then nothing here runs), the TV's sleep and wake as MuteKeep
 * hears them, and how the chosen one stands now. The choice is this TV's own: it is in no backup, so another TV never opens something by itself. StartHome is the box on the home.
 */
public final class StartApp {
    private StartApp() { }

    static final String PREFS = "start_app";
    private static final String APP = "app", NAME = "name", OFF = "off", HERE = "here", BOOT = "boot", UP = "up";
    /** we brought the home ourselves: what comes within this is that */
    private static final long BROUGHT = 10_000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** the package or the source (InputFav's word), null: nothing opens by itself */
    static String chosen(Context c) { return prefs(c).getString(APP, null); }
    /** its name as it was when it was chosen, for when it is gone; "" when nothing is */
    static String name(Context c) { return prefs(c).getString(NAME, ""); }

    /** this one and no other; {@code entry} null: nothing. It counts from the next time the TV wakes */
    static void choose(final Context c, String entry, String name) {
        final Context app = c.getApplicationContext();
        SharedPreferences.Editor e = prefs(app).edit();
        if (entry == null) e.clear(); else e.putString(APP, entry).putString(NAME, name == null ? "" : name);
        e.apply();
        if (entry != null) new Thread(() -> prefs(app).edit().putLong(BOOT, HomeState.boot(app)).putLong(UP, now()).apply(), "start-app").start();
        MAIN.post(() -> wake = null);
        app.sendBroadcast(new Intent(Dock.CHANGED).setPackage(app.getPackageName()));   // the sign on its box
    }

    // ---------------------------------------------------------------- the TV's sleep and wake, all on the UI thread

    private static StartRule.Wake wake;
    private static StartHome home;   // the home in front
    private static long off = -1, leftAt = -1;
    private static boolean here, asleep, leftAsleep;
    private static volatile long broughtAt = -1;

    private static long now() { return SystemClock.elapsedRealtime(); }
    static StartRule.Wake wake() { return wake; }

    /**
     * It opens now. After a start of the TV nobody presses a button on our home then, and a start without one counts as short until ten minutes are over (ShortStarts), which our process
     * may not see on a TV with little memory: three evenings of a TV that is switched off at the wall, and the page of the dead remote would come. So it is started once more then
     */
    static void opens(Context c) {
        if (wake != null && wake.boot) startedAgain(c, HomeState.CUTS_MS + 1_000);
    }

    /** R-1443: the same for every other way our home is left while it works (the TV's own input, an app): evenings without a key on our screens, and our process ended or frozen before the ten minutes */
    public static void fineLater(Context c) {
        if (now() < HomeState.CUTS_MS) startedAgain(c, HomeState.CUTS_MS + 1_000);
    }

    private static void startedAgain(Context c, long at) {
        try {
            ((android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).set(android.app.AlarmManager.ELAPSED_REALTIME, at,
                android.app.PendingIntent.getBroadcast(c, 0, new Intent(c, Later.class), android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));
        } catch (RuntimeException ignored) { }
    }

    /** ten minutes after a start that opened something by itself: the process it wakes looks at the time itself (HomeApp, HomeState.startIsFineLater) */
    public static final class Later extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { }
    }
    static void brought() { broughtAt = now(); }

    /** the process started (never a bare start: MuteKeep.start). With the TV, or again in a TV that is on, or that sleeps: the disk says which */
    static void started(final Context app) {
        new Thread(() -> {
            if (chosen(app) == null) return;
            final SharedPreferences p = prefs(app);
            final long boot = HomeState.boot(app), at = now();
            final boolean known = boot >= 0 ? p.getLong(BOOT, -1) == boot : p.contains(UP) && at >= p.getLong(UP, 0);   // an Android 6 TV does not count its starts
            final boolean sleeps = known && p.contains(OFF) && !NetGateAndroid.displayOn(app), was = p.getBoolean(HERE, false);
            final long since = p.getLong(OFF, -1);
            final boolean cuts = !known && HomeState.cutsLeft(app) > 0;
            p.edit().putLong(BOOT, boot).putLong(UP, at).apply();
            MAIN.post(() -> {
                if (wake != null || asleep) return;   // it was heard meanwhile
                if (sleeps) { asleep = true; off = since; here = was; }
                else begin(StartRule.started(known, cuts, at));
            });
        }, "start-app").start();
    }

    static void off(Context app) {
        if (chosen(app) == null) return;
        long now = now(), since = StartRule.slept(wake, off, now);
        if (since == now) here = home != null || leftAsleep && now - leftAt < BROUGHT;   // the screen that sleeps leaves the front a moment before we hear it
        off = since;
        asleep = true;
        wake = null;
        if (home != null) home.look();
        prefs(app).edit().putLong(OFF, off).putBoolean(HERE, here).putLong(UP, now).apply();
    }

    static void on(Context app) {
        if (!asleep) return;
        asleep = false;
        prefs(app).edit().remove(OFF).apply();
        if (chosen(app) != null) begin(StartRule.woke(off, here, now()));
    }

    private static void begin(StartRule.Wake w) {
        wake = w;
        if (w == null || home == null) return;
        StartRule.front(w, false, now());
        home.look();
    }

    static void front(StartHome h, boolean person) { home = h; StartRule.front(wake, person, now()); }

    /** its screen is gone for good */
    static void forget(StartHome h) { if (home == h) home = null; }

    static void left(StartHome h, boolean sleeps) {
        if (home == h) home = null;
        StartRule.left(wake);
        leftAt = now();
        leftAsleep = sleeps;
    }

    /** this ask for our home is a person's, not the TV's; {@code front}: it was in front already */
    static boolean person(Intent i, boolean front, boolean box) {
        long now = now();
        boolean home = HomeDoor.homePress(i), ours = broughtAt >= 0 && now - broughtAt < BROUGHT;
        if (home && ours) broughtAt = -1;   // it comes once: the next one is somebody's press
        return StartRule.person(wake, home, HomeDoor.marked(i), ours, front, box, now);
    }

    // ---------------------------------------------------------------- how it stands now (never on the UI thread)

    static final class Thing {
        int there = StartRule.UNKNOWN;
        boolean source, asleep, needsNet, online;
        String name;
    }

    static Thing look(Context c, String entry) {
        Thing t = new Thing();
        t.source = InputFav.isInput(entry);
        if (t.source) {
            t.there = StartRule.AWAY;
            try { for (TvInputInfo i : InputLabels.reported(c)) if (InputLabels.key(i).equals(InputFav.idOf(entry))) {
                t.there = StartRule.THERE;
                t.name = InputLabels.label(c, i, InputLabels.given(c));
                t.asleep = InputLabels.asleep(c, i);
                break;
            } } catch (RuntimeException e) { t.there = StartRule.AWAY; }   // the TV's sources do not answer now: asked again in a second, and nothing opens meanwhile
            return t;
        }
        PackageManager pm = c.getPackageManager();
        try {
            PackageInfo i = pm.getPackageInfo(entry, PackageManager.GET_PERMISSIONS);
            t.there = pm.getLeanbackLaunchIntentForPackage(entry) != null || pm.getLaunchIntentForPackage(entry) != null ? StartRule.THERE : StartRule.AWAY;   // turned off in the TV's settings: not gone
            t.needsNet = i.requestedPermissions != null && Arrays.asList(i.requestedPermissions).contains(android.Manifest.permission.INTERNET);
            int net = NetGateAndroid.network(c);
            t.online = net == NetGateAndroid.VALIDATED || net == NetGateAndroid.NETWORK && !NetGateAndroid.validates(c, net);   // Android's own word; nothing is asked by us
        } catch (PackageManager.NameNotFoundException e) {
            t.there = kept(pm, entry) ? StartRule.AWAY : StartRule.LOST;
        } catch (RuntimeException e) {   // a busy package manager says nothing about the app
            t.there = StartRule.AWAY;
        }
        return t;
    }

    /** Android still counts it as installed (its storage is not there now) */
    private static boolean kept(PackageManager pm, String pkg) {
        try { return (pm.getApplicationInfo(pkg, PackageManager.GET_UNINSTALLED_PACKAGES).flags & ApplicationInfo.FLAG_INSTALLED) != 0; }
        catch (PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }

    /** for the settings' row: what may be chosen, the favourites as they are named there, {entry, name} each, in their order, then the TV's other sources */
    public static String[][] choices(Context c) {
        List<String[]> out = new ArrayList<>();
        Map<String, String> apps = Dock.launchable(c), given = InputLabels.given(c);
        List<TvInputInfo> inputs = InputLabels.reported(c);
        List<String> row = new ArrayList<>(Dock.saved(c));
        row.remove(GamesTile.PKG);   // a page of ours, not an app or a source
        for (TvInputInfo i : inputs) if (InputFav.usable(InputLabels.key(i)) && !row.contains(InputFav.token(InputLabels.key(i)))) row.add(InputFav.token(InputLabels.key(i)));   // the receiver of most homes is in no favourites
        String now = chosen(c);
        if (now != null && !row.contains(now)) row.add(now);   // it was taken out of the favourites since
        for (String e : row) {
            String name = apps.get(e);
            if (InputFav.isInput(e)) for (TvInputInfo i : inputs) if (InputLabels.key(i).equals(InputFav.idOf(e))) name = InputLabels.label(c, i, given);
            if (name == null && e.equals(now)) name = name(c);
            if (name != null) out.add(new String[] {e, name});
        }
        return out.toArray(new String[0][]);
    }

    /** the settings' row: what is chosen now and its name ("" : nothing) */
    public static String[] now(Context c) { String e = chosen(c); return new String[] {e == null ? "" : e, e == null ? "" : name(c)}; }

    /** the settings' row: only one of the choices, or "" for none */
    public static void set(Context c, String entry) {
        if (entry == null || entry.isEmpty()) { choose(c, null, null); return; }
        for (String[] e : choices(c)) if (e[0].equals(entry)) { choose(c, e[0], e[1]); return; }
    }
}
