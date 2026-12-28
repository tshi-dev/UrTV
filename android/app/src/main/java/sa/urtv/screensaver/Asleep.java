package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * 4.4 «البيت نايم» as this app sees it: the home owns it and this app only READS, as «وضع الضيوف» (GuestsMask). What is kept is its end, by the time since the TV started, which both
 * apps share, and which start of the TV that was: after a power cut the home is asked before anything is believed. It is over by itself, also when the home does not answer.
 */
final class Asleep {
    private Asleep() { }

    private static final String UNTIL = "asleep_until", BOOT = "asleep_boot";
    private static final long MOST = 14 * 3_600_000L, AGAIN = 60_000L;
    private static long until = -1;   // -1: not read yet
    private static int boot = -1, said;
    private static boolean heard;   // the home has answered since we started
    private static long askedAt = Long.MIN_VALUE / 2;

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }

    private static int boot(Context c) {
        if (boot < 0) try { boot = Math.max(0, Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0)); } catch (RuntimeException e) { boot = 0; }
        return boot;
    }

    private static void read(Context c) { if (until < 0) until = prefs(c).getInt(BOOT, -1) == boot(c) && boot(c) != 0 ? prefs(c).getLong(UNTIL, 0) : 0; }

    /** before a sound of ours, on a thread: the first time in this start the home is asked and waited for, so nothing sounds on a guess */
    static boolean sure(Context c) {
        Context app = c.getApplicationContext();
        int before;
        boolean asked;
        synchronized (Asleep.class) { read(app); before = said; asked = heard; }
        if (!asked) { long got = ask(app); if (got >= 0) keep(app, got, before); }
        return on(app);
    }

    /** how long the house still sleeps, in ms, as the home last said; 0: it does not. Never a query here: the home is asked again on a thread */
    static long left(Context c) {
        long now = SystemClock.elapsedRealtime(), l;
        final Context app = c.getApplicationContext();
        final int before;
        boolean ask;
        synchronized (Asleep.class) {
            read(c);
            l = until - now;
            ask = now - askedAt >= AGAIN;
            if (ask) askedAt = now;
            before = said;
        }
        if (ask) {
            Thread t = new Thread(() -> { long got = ask(app); if (got >= 0) keep(app, got, before); }, "asleep-mask");
            t.setPriority(Thread.MIN_PRIORITY); t.setDaemon(true); t.start();
        }
        return l <= 0 || l > MOST + AGAIN ? 0 : l;
    }

    /** …for the veil (AsleepVeil, the same file in both apps) */
    static long dark(Context c) { return left(c); }

    static boolean on(Context c) { return left(c) > 0; }

    /** the home's own word, when the switch is pressed (ConfigProvider «asleep_mask») */
    static void keep(Context c, long to) { keep(c, to, -1); }

    /** {@code before}: what was said when this was asked; an answer older than the home's own word changes nothing */
    private static void keep(Context c, long to, int before) {
        synchronized (Asleep.class) {
            if (before >= 0 && before != said) return;
            if (before < 0) said++;
            heard = true;
            read(c);
            if (to < 0 || Math.abs(to - until) < 1500) return;   // the same end, read a moment later
            until = to;
            prefs(c).edit().putLong(UNTIL, to).putInt(BOOT, boot(c)).apply();
        }
        AsleepVeil.changed();
    }

    /** on a thread; -1: no answer, so what was said last stays. An older home has no such row: it is off */
    private static long ask(Context c) {
        Cursor q = null;
        try {
            q = c.getContentResolver().query(Uri.parse("content://sa.urtv.home.nowplaying/asleep"), null, null, null, null);
            if (q == null) return GuestsMask.homeHere(c) ? -1 : 0;
            int i = q.getColumnIndex("until");
            return i < 0 || !q.moveToFirst() ? 0 : q.getLong(i);
        } catch (RuntimeException e) {
            return -1;
        } finally { if (q != null) q.close(); }
    }
}
