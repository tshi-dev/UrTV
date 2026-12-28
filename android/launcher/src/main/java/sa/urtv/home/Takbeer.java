package sa.urtv.home;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Calendar;
import java.util.concurrent.Executor;

import sa.urtv.home.tilawah.DayParts;
import sa.urtv.home.tilawah.PrayerScreen;

/**
 * 4.5 «تكبير العيد»: a quiet reminder of it after the prayer, off until the family says yes. Its switch is kept beside the greeting's (Eid), so the screensaver hears of it the same way. The
 * words are one file (assets/shared/takbeer.json), copied letter by letter from binbaz.org.sa/fatwas/8774 and never written in the code; they are the same in every language of the app.
 */
final class Takbeer {
    private Takbeer() { }

    private static final String ON = "takbeer", SHUT = "takbeer_shut", OFFERED = "takbeer_offered";

    static boolean on(Context c) { return Eid.prefs(c).getBoolean(ON, false); }

    /** the one way to turn it on or off: its row in the settings, and whoever asks the family */
    static void set(Context c, boolean yes) { Eid.prefs(c).edit().putBoolean(ON, yes).putBoolean(OFFERED, true).apply(); Eid.tell(c); }

    /** may it be offered now: once in this TV's life, and never to a family that has already turned it on or off itself. The answer is kept before it is asked */
    static boolean offer(Context c) {
        if (Eid.prefs(c).getBoolean(OFFERED, false)) return false;
        Eid.prefs(c).edit().putBoolean(OFFERED, true).apply();
        return true;
    }

    /** the prayer whose card shows now (DuaAfter.id), null for none: outside the days of the two Eids nothing is worked out */
    static String due(Context c, ConfigSnapshot cfg) {
        if (!on(c) || cfg.partOff("prayer") || IftarPlan.clockOff(cfg.fragment)) return null;
        long now = System.currentTimeMillis();
        String[] zone = cfg.cityZone();
        Calendar city = ClockZone.at(now, zone == null ? java.util.TimeZone.getDefault().getID() : zone[1]);
        long day = Eid.dayOf(city);
        int[] h = Eid.house(c, cfg.fragment, day);
        if (!TakbeerRule.near(h[1], h[2])) return null;
        DayParts d = DayParts.now(c, cfg.placeFragment(), cfg.placeTicket());
        long[] at = {d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha, d.ishaBefore};
        int hidden = PrayerScreen.mask(c);   // this home's iqama minutes are read with it
        int i = TakbeerRule.due(now, at, AdhanBarText.iqama, d.friday, h[1], h[2], h[1] == 9 && Eid.sure(c, cfg.fragment, day));
        if (i < 0) return null;
        int prayer = DuaAfter.IDS[Math.min(i, 4)];
        String id = DuaAfter.id(prayer, at[i]);
        return (hidden >> prayer & 1) != 0 || DuaAfter.same(id, nudges(c).getString(SHUT, null)) ? null : id;
    }

    /** «تم»: not again for this prayer, also when the home is made again */
    static void shut(Context c, String id) { nudges(c).edit().putString(SHUT, id).apply(); }

    private static android.content.SharedPreferences nudges(Context c) { return c.getSharedPreferences("home_nudge", Context.MODE_PRIVATE); }

    private static volatile String text;

    /** its words, in two lines after the comma. The first time null: they are read on {@code io} and {@code here} runs there after; "" when the file is not in this build: no card then */
    static String text(Context c, Executor io, Runnable here) {
        if (text != null) return text;
        final Context app = c.getApplicationContext();
        io.execute(() -> { text = read(app); here.run(); });
        return null;
    }

    private static String read(Context app) {
        try (InputStream in = app.getAssets().open("web/takbeer.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new org.json.JSONObject(b.toString("UTF-8")).getString("text").replace((char) 0x60C + " ", (char) 0x60C + "\n");
        } catch (Exception e) { return ""; }
    }
}
