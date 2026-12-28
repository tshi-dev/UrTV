package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import sa.urtv.home.tilawah.MusicService;

/**
 * «مؤقت النوم» for the whole TV, which grew into «وقت المشاهدة» (WatchTime, WatchRule): there is one time, never two side by side. This is the door for what
 * asked it before (the phone, `optimize/dock.sh sleep`, the control centre's gold line), and the way the TV goes to sleep.
 *
 * What happens at the end, in this order:
 *  1. whatever is playing (the Quran, the radio) is stopped; an adhan is waited for first (WatchRule);
 *  2. if the sleep service is on (SleepService, an accessibility service), the screen is turned off like the power key;
 *  3. otherwise the screensaver is brought up with no wake lock, so the TV's own idle timer takes over from there. Android 10 and
 *     later may refuse that from the background when another app is in front.
 * A grown-ups' time does not survive a restart of the TV; the children's does (WatchRule).
 */
final class SleepTimer {
    static final String ACTION = "sa.urtv.home.SLEEP_NOW";
    /** sent to our own screens when the timer starts, ends or is cancelled */
    static final String CHANGED = "sa.urtv.home.SLEEP_CHANGED";
    static final int[] MINUTES = {15, 30, 60, 90};

    private SleepTimer() { }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("sleep", Context.MODE_PRIVATE); }

    /** minutes from now; 0 or less cancels. */
    static void start(Context c, int minutes) {
        if (minutes <= 0) WatchTime.stop(c); else WatchTime.start(c, minutes, false);
    }

    /** when it ends, in millis; 0 when no timer is running (or the TV restarted and lost it) */
    static long endsAt(Context c) {
        long left = WatchTime.left(c);
        return left == 0 ? 0 : System.currentTimeMillis() + left;
    }

    /** The TV has started again: no alarm survived it. A grown-ups' time is forgotten and never begins late; the children's goes on (WatchRule), its alarm set again. */
    static void forgetAfterBoot(Context c, Runnable end) { WatchTime.look(c, end); }

    /** whole minutes left, rounded up; 0 when none */
    static int minutesLeft(Context c) { return WatchRule.minutes(WatchTime.left(c)); }

    /** The time is up: the TV goes to sleep. {@code end} runs when the thread that asks the add-on has finished (SleepReceiver's goAsync().finish(): 4.4 review F6); null: nothing to finish */
    static String fire(Context c, Runnable end) {
        String done = turnOff(c, end);   // what it did is written to «last» when it is known (off the UI thread)
        c.sendBroadcast(new Intent(CHANGED).setPackage(c.getPackageName()));
        return done;
    }

    /**
     * The TV goes to sleep now, the way the timer's end does it (and «أطفئ الآن» in «مركز التحكم»): the sound stops, then the screen is
     * turned off by the sleep service, or the screensaver comes up without the service. Returns «asked»; «screen off», «screensaver» or «sound stopped only» is written to «last» (dock.sh sleep).
     */
    static String turnOff(Context c) { return turnOff(c, null); }

    /** As turnOff(c); `end` (may be null) runs once the add-on has answered and the last step is done, on the thread or the main thread that did it */
    static String turnOff(Context c, final Runnable end) {
        try { MusicService.stopIfPlaying(c); } catch (RuntimeException ignored) { }
        final Context app = c.getApplicationContext();
        // 4.4 (QA-6, R1): the add-on is asked on a thread (a TCL that killed it starts it here: never on a key or the alarm's UI thread);
        // without it, the screensaver comes up from the main thread, as before
        new Thread(() -> {
            String done;
            boolean later = false;
            try {
            if (Extras.sleepNow()) {
                done = "screen off";
            } else {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    String d = "screensaver";
                    try {
                        app.startActivity(new Intent(Intent.ACTION_MAIN).setClassName("sa.urtv.screensaver", "sa.urtv.screensaver.MainActivity")
                            .putExtra("sleeping", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException e) {
                        d = "sound stopped only";
                    }
                    prefs(app).edit().putString("last", d).apply();
                    if (end != null) end.run();
                });
                later = true;
                return;
            }
            prefs(app).edit().putString("last", done).apply();
            } finally {
                if (!later && end != null) end.run();   // the receiver's goAsync() ends here, not before: the process stays alive until the add-on has answered
            }
        }, "sleep-off").start();
        return "asked";   // «screen off», «screensaver» or «sound stopped only» lands in «last» a moment later
    }

    /** One line for `optimize/dock.sh sleep`: the time left, and what the end will do. */
    static String status(Context c) {
        int left = minutesLeft(c);
        String last = prefs(c).getString("last", "");
        return "sleep: " + (left == 0 ? "off" : left + " minutes left") + (WatchTime.over(c) ? " (the children's time is over: until 04:00, eight hours at most, or the PIN)" : left > 0 && WatchTime.kids(c) ? " (for the children)" : "")
            + " | at the end: " + (Extras.enabled() ? "the screen turns off" : "the sound stops and the screensaver comes up (UrTV Extras is not installed or its service is off: optimize/dock.sh extras-setup)")
            + (last.isEmpty() ? "" : " | last time: " + last);
    }
}
