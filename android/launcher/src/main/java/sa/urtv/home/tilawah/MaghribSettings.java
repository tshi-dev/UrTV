package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

/** «قبل المغرب»: its four switches (off until somebody says yes), the next Maghrib, and the order of a linked phone (CONTRACT-45 B1 and B2). */
public final class MaghribSettings {
    private MaghribSettings() { }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("tilawah", Context.MODE_PRIVATE); }

    public static boolean on(Context c) { return sp(c).getBoolean("maghrib_on", false); }
    static boolean count(Context c) { return sp(c).getBoolean("maghrib_count", true); }
    static boolean hush(Context c) { return sp(c).getBoolean("maghrib_hush", true); }
    static boolean back(Context c) { return hush(c) && sp(c).getBoolean("maghrib_back", true); }

    /** the line before Maghrib stands even where the one before every adhan is off */
    public static boolean counts(Context c) { return on(c) && count(c); }

    /** kept as asked, on the disk; false when it does not fit or was not written. What it means for a quiet that runs, and for the alarm, follows at once */
    static boolean set(Context c, boolean on, boolean count, boolean hush, boolean back) {
        if (!MaghribRule.fits(on, count, hush, back)) return false;
        if (!sp(c).edit().putBoolean("maghrib_on", on).putBoolean("maghrib_count", count).putBoolean("maghrib_hush", hush).putBoolean("maghrib_back", back).commit()) return false;
        if (!on || !hush) MaghribQuiet.stop(c);
        final Context app = c.getApplicationContext();
        new Thread(() -> { try { MaghribReceiver.schedule(app, Place.get(app)); } catch (RuntimeException ignored) { } }, "maghrib-schedule").start();
        return true;
    }

    /** the next Maghrib of the prayer card, with the person's corrections */
    static long next(Context c, Place p) {
        return MaghribRule.next(System.currentTimeMillis(), PrayerTimes.today(c, p).at[PrayerTimes.MAGHRIB], PrayerTimes.tomorrow(c, p).at[PrayerTimes.MAGHRIB]);
    }

    /** the whole state as it is kept: what a phone is told */
    private static Map<String, Object> state(Context c, boolean known) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("on", on(c)); m.put("count", count(c)); m.put("hush", hush(c)); m.put("back", back(c));
        m.put("over", false);   // no line over other apps in the first version
        Place p = known ? Place.get(c) : null;
        long at = p == null ? 0 : next(c, p);
        m.put("at", p == null ? null : (Object) at);
        m.put("zone", p == null ? null : (Object) (long) (sa.urtv.home.ZoneFix.zone(p.tz).getOffset(at) / 60_000));
        return m;
    }

    /**
     * A linked phone asks (ask null) or changes: {on, count, hush, back}. The answer is the state, or one word of B2: "city", "clock", "busy", "failed". Turning off is refused for none of them.
     * Off the UI thread: the city is a question to the screensaver.
     */
    public static Object order(Context c, boolean[] ask, boolean busy) {
        boolean city = sa.urtv.home.MaghribNow.city(c), clock = !sa.urtv.home.MaghribNow.clockOff(c);
        if (ask != null) {
            if (ask[0]) {
                if (!city) return "city";
                if (!clock) return "clock";
                if (busy) return "busy";
            }
            if (!set(c, ask[0], ask[1], ask[2], ask[3])) return "failed";
        }
        return state(c, city && clock);
    }

    /** the adhan tab's line */
    static String summary(Context c) {
        if (!on(c)) return sa.urtv.home.S.t("متوقف");
        return count(c) && hush(c) ? sa.urtv.home.S.t("مفعّل: عدّ قبله، وهدوء وقته") : count(c) ? sa.urtv.home.S.t("مفعّل: عدّ قبله") : sa.urtv.home.S.t("مفعّل: هدوء وقته");
    }
}
