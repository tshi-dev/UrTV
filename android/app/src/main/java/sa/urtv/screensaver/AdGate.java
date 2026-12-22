package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

/**
 * Whether an ad may be shown now, and whether it may move (docs/ADS.md). The home app answers (NowPlayingProvider's ".../ads"): kids mode, the family lock, and what
 * plays. Nothing is shown before its answer; the last answer only keeps the ad's place, so a page does not jump when it comes. Nothing here goes to the network.
 */
final class AdGate {
    private AdGate() { }

    /** Takka's ad in this release: false leaves out its banner and its page. (Zadhm's switch is in the home app: AdRule.ZADHM.) */
    static final boolean TAKKA = true;

    static final class Answer {
        final boolean takka, zadhm;
        Answer(boolean takka, boolean zadhm) { this.takka = TAKKA && takka; this.zadhm = zadhm; }
    }
    interface Got { void answer(Answer a); }

    private static final Uri ASK = Uri.parse("content://sa.urtv.home.nowplaying/ads");
    private static final String TAKKA_KEY = "ad_takka", ZADHM_KEY = "ad_zadhm";
    private static volatile boolean playing = true, busy;   // before any answer: as if the Quran plays, nothing moves

    private static SharedPreferences kept(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }
    static Answer last(Context c) { return new Answer(kept(c).getBoolean(TAKKA_KEY, false), kept(c).getBoolean(ZADHM_KEY, false)); }

    /** asks on a thread; the answer comes on the screen's own, unless it was closed meanwhile */
    static void ask(final Activity a, final Got got) {
        Thread t = new Thread(() -> {
            final Answer x = read(a.getApplicationContext());
            a.runOnUiThread(() -> { if (!a.isFinishing() && !a.isDestroyed()) got.answer(x); });
        }, "ads");
        t.setDaemon(true); t.start();
    }

    /** true while the Quran, the radio or an adhan plays, as last heard; each look asks again on a thread for the next one */
    static AdKit.Quiet quiet(Context c) {
        final Context app = c.getApplicationContext();
        return () -> {
            if (!busy) { busy = true; Thread t = new Thread(() -> { try { read(app); } finally { busy = false; } }, "ads-quiet"); t.setDaemon(true); t.start(); }
            return playing;
        };
    }

    /** the home app's answer; no home app on this TV: no kids mode and no lock, so the games' ad alone; no answer: no ad */
    private static Answer read(Context app) {
        Cursor q = null;
        try {
            q = app.getContentResolver().query(ASK, null, null, null, null);
            if (q == null) {
                if (here(app)) { playing = true; return new Answer(false, false); }
                playing = false;
                return keep(app, true, false);
            }
            if (q.getColumnIndex("takka") < 0 || !q.moveToFirst()) { playing = true; return new Answer(false, false); }   // an older home app
            playing = q.getInt(q.getColumnIndexOrThrow("playing")) == 1;
            return keep(app, q.getInt(q.getColumnIndexOrThrow("takka")) == 1, q.getInt(q.getColumnIndexOrThrow("zadhm")) == 1);
        } catch (RuntimeException e) {
            playing = true;
            return new Answer(false, false);
        } finally {
            if (q != null) try { q.close(); } catch (RuntimeException ignored) { }
        }
    }
    private static Answer keep(Context app, boolean takka, boolean zadhm) {
        SharedPreferences sp = kept(app);
        if (!sp.contains(TAKKA_KEY) || sp.getBoolean(TAKKA_KEY, false) != takka || sp.getBoolean(ZADHM_KEY, false) != zadhm) sp.edit().putBoolean(TAKKA_KEY, takka).putBoolean(ZADHM_KEY, zadhm).apply();
        return new Answer(takka, zadhm);
    }
    private static boolean here(Context c) {
        try { c.getPackageManager().getPackageInfo(CoverRule.HOME_PKG, 0); return true; } catch (Exception e) { return false; }
    }
}
