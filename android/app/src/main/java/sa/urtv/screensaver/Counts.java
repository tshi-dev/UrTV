package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * «إحصائية الاستخدام» (docs/COUNTS.md): the day's sums (CountRule), kept on this TV and sent once a day to our own small service, which only adds them up. No id of the
 * TV, no name, no time of anything. The switch in the settings: off throws away what is here and sends nothing.
 */
final class Counts {
    private Counts() { }

    static final String HOST = "https://c.zadhm.com";
    private static final String ON = "on", BAG = "bag", DAY = "day", TRY = "try", ZADHM_SHOWN = "zshown", ZADHM_OPEN = "zopen", ZADHM_NEW = "zfrom";
    private static final Object LOCK = new Object(), HOME = new Object();
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static int turn;   // each touch of the switch: what was on its way before it neither goes out nor takes anything from the new sums
    private static boolean still(int mine) { synchronized (LOCK) { return mine == turn; } }

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("counts", Context.MODE_PRIVATE); }
    static boolean on(Context c) { return sp(c).getBoolean(ON, true); }
    static void setOn(Context c, boolean on) {
        final int mine;
        synchronized (LOCK) { mine = ++turn; sp(c).edit().clear().putBoolean(ON, on).putBoolean(ZADHM_NEW, true).apply(); }   // what the home app counted while it was off is not taken afterwards
        final Context app = c.getApplicationContext();
        Thread t = new Thread(() -> { if (on) zadhm(app, sp(app)); else homeOff(app, mine); }, "counts");
        t.setDaemon(true); t.start();
    }
    /** the home app's two sums go as well */
    private static void homeOff(Context app, int mine) {
        synchronized (HOME) { if (still(mine)) try { app.getContentResolver().call(Uri.parse("content://sa.urtv.home.nowplaying"), "counts_off", null, null); } catch (RuntimeException ignored) { } }   // no home app, or an older one
    }
    private static long today() { long now = System.currentTimeMillis(); return CountRule.day(now, ZoneFix.tvZone().getOffset(now)); }

    static void add(Context c, String name, int n) {
        synchronized (LOCK) {
            SharedPreferences sp = sp(c);
            if (!sp.getBoolean(ON, true)) return;
            Map<String, Integer> bag = CountRule.read(sp.getString(BAG, ""));
            CountRule.put(bag, name, n);
            SharedPreferences.Editor e = sp.edit().putString(BAG, CountRule.write(bag));
            if (!sp.contains(DAY) && CountRule.real(today())) e.putLong(DAY, today());   // the first day is sent when it is over
            e.apply();
        }
    }
    /** a game began; `phones`: how many phones are in it, 0 with the remote alone */
    static void played(Context c, String game, int phones) { synchronized (LOCK) { add(c, "play." + game, 1); add(c, "people." + game, phones); } }
    /** where an ad's QR code leads: our service counts the scan and sends the phone on to the website; with the switch off, the website itself */
    static String link(Context c, String ad, String site) { return on(c) ? HOST + "/a/" + ad : site; }

    /** when the screensaver starts or the games page opens (the display is on then): on a thread, once a day */
    static void sendIfDue(Context c) {
        final Context app = c.getApplicationContext();
        SharedPreferences sp = sp(app);
        if (!on(app) || !Updater.displayOn(app)) return;
        if (!sp.contains(DAY)) { if (CountRule.real(today())) sp.edit().putLong(DAY, today()).apply(); return; }
        if (!CountRule.due(today(), sp.getLong(DAY, 0), System.currentTimeMillis(), sp.getLong(TRY, 0)) || !BUSY.compareAndSet(false, true)) return;
        Thread t = new Thread(() -> { try { send(app); } catch (RuntimeException ignored) { } finally { BUSY.set(false); } }, "counts");
        t.setDaemon(true); t.start();
    }
    private static void send(Context app) {
        SharedPreferences sp = sp(app);
        zadhm(app, sp);
        Map<String, Integer> bag; final int mine;
        synchronized (LOCK) {
            if (!on(app)) return;
            mine = turn;
            sp.edit().putLong(TRY, System.currentTimeMillis()).apply();
            bag = CountRule.read(sp.getString(BAG, ""));
        }
        int code = bag.isEmpty() ? 204 : post(CountRule.body(bag), mine);
        if (code != 204 && code != 400 && code != 413) return;   // it stays, for the next try; a bag the service will never take does not
        synchronized (LOCK) {
            if (mine != turn) return;
            Map<String, Integer> now = CountRule.read(sp.getString(BAG, ""));
            CountRule.take(now, bag);
            sp.edit().putString(BAG, CountRule.write(now)).putLong(DAY, today()).remove(TRY).apply();
        }
    }
    /** Zadhm's banner and page are in the home app, which keeps two sums that only grow: what is new in them comes into the bag */
    private static void zadhm(Context app, SharedPreferences sp) { synchronized (HOME) { zadhmNow(app, sp); } }   // one reading at a time: an older answer never lands after a newer one
    private static void zadhmNow(Context app, SharedPreferences sp) {
        final int mine; synchronized (LOCK) { mine = turn; }
        try (Cursor q = app.getContentResolver().query(Uri.parse("content://sa.urtv.home.nowplaying/ads"), null, null, null, null)) {
            if (q == null || q.getColumnIndex("zadhm_shown") < 0 || q.getColumnIndex("zadhm_open") < 0 || !q.moveToFirst()) return;
            int shown = q.getInt(q.getColumnIndexOrThrow("zadhm_shown")), open = q.getInt(q.getColumnIndexOrThrow("zadhm_open"));
            synchronized (LOCK) {
                if (mine != turn || !on(app)) return;
                if (!sp.getBoolean(ZADHM_NEW, false)) {
                    add(app, "ad.zadhm.shown", CountRule.grown(shown, sp.getInt(ZADHM_SHOWN, 0)));
                    add(app, "ad.zadhm.open", CountRule.grown(open, sp.getInt(ZADHM_OPEN, 0)));
                }
                sp.edit().putInt(ZADHM_SHOWN, shown).putInt(ZADHM_OPEN, open).remove(ZADHM_NEW).apply();
            }
        } catch (RuntimeException ignored) { }   // no home app, or an older one
    }
    private static int post(String body, int mine) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(HOST + "/c").openConnection();
            NetLog.count(String.valueOf(con.getURL()));
            byte[] b = body.getBytes("UTF-8");
            con.setConnectTimeout(8000); con.setReadTimeout(8000);
            con.setInstanceFollowRedirects(false); con.setUseCaches(false);
            con.setRequestMethod("POST"); con.setDoOutput(true); con.setFixedLengthStreamingMode(b.length);
            con.setRequestProperty("Content-Type", "application/json");
            con.setRequestProperty("User-Agent", "urtv/2 (Android TV)");   // not the TV's own: that one names its model
            con.connect();
            if (!still(mine)) return -1;
            try (java.io.OutputStream o = con.getOutputStream()) { o.write(b); }
            return con.getResponseCode();
        } catch (Exception e) {
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
