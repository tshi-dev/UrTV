package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;

/**
 * Whether an ad may be shown now, and whether it may move (docs/ADS.md). The home app answers (NowPlayingProvider's ".../ads"): kids mode, the family lock, and what
 * plays. Nothing is shown before its answer; the last answer only keeps the ad's place, so a page does not jump when it comes. What plays is never kept: each move
 * asks anew, and the home app says when it changes. Nothing here goes to the network.
 */
final class AdGate {
    private AdGate() { }

    /** Takka's ad in this release: false leaves out its banner and its page. (Zadhm's switch is in the home app: AdRule.ZADHM.) */
    static final boolean TAKKA = true;

    static final class Answer {
        /** neither kids mode nor the family lock, whatever becomes of the ad: the numbers of the home are changed only then (docs/GAMES-NUMBERS.md) */ final boolean free;
        final boolean takka, zadhm, plays;   // zadhm: its line in the settings; plays: something plays, or nobody can say
        Answer(boolean takka, boolean zadhm, boolean plays) { this.takka = TAKKA && takka; free = takka; this.zadhm = zadhm; this.plays = plays; }
    }
    interface Got { void answer(Answer a); }

    private static final Uri ASK = Uri.parse("content://sa.urtv.home.nowplaying/ads");
    private static final String TAKKA_KEY = "ad_takka", ZADHM_KEY = "ad_zadhm";
    /** one line for the looks: each is begun, answered and ended in its order */
    private static final java.util.concurrent.Executor LOOKS = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "ads-look"); t.setDaemon(true); return t; });

    private static SharedPreferences kept(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }
    static Answer last(Context c) { return new Answer(kept(c).getBoolean(TAKKA_KEY, false), kept(c).getBoolean(ZADHM_KEY, false), true); }

    /** each screen's newest question (the screen's own thread only) */
    private static final java.util.WeakHashMap<Activity, Object> NEWEST = new java.util.WeakHashMap<>();

    /** asks on a thread; the answer comes on the screen's own, unless it was closed or asked again meanwhile: a slow answer from before the lock never lands after it */
    static void ask(final Activity a, final Got got) {
        final Object mine = new Object();
        NEWEST.put(a, mine);
        Thread t = new Thread(() -> {
            final Answer x = read(a.getApplicationContext());
            a.runOnUiThread(() -> { if (NEWEST.get(a) == mine && !a.isFinishing() && !a.isDestroyed()) got.answer(x); });
        }, "ads");
        t.setDaemon(true); t.start();
    }

    /** whether the Quran, the radio or an adhan plays: the home app is asked for each look, after it was told to say when that changes */
    static AdKit.Quiet quiet(Context c) {
        final Context app = c.getApplicationContext();
        return h -> {
            final ContentObserver change = new ContentObserver(null) { @Override public void onChange(boolean self) { h.heard(true); } };
            LOOKS.execute(() -> h.heard(!watch(app, change) || read(app).plays));
            return () -> LOOKS.execute(() -> { try { app.getContentResolver().unregisterContentObserver(change); } catch (RuntimeException ignored) { } });
        };
    }
    /** false: a home app that cannot be listened to; with none on this TV nothing can play */
    private static boolean watch(Context app, ContentObserver change) {
        try { app.getContentResolver().registerContentObserver(ASK, false, change); return true; } catch (RuntimeException e) { return !here(app); }
    }

    /** playing with another home: no kids mode, no lock, no guests, asked now (only on a thread); no answer: no */
    static boolean homes(Context app) { return read(app).free && GuestsMask.clearForPlay(app); }

    /** the home app's answer; no home app on this TV: no kids mode and no lock, so the games' ad alone; no answer: no ad */
    private static Answer read(Context app) {
        final int mine = ASKED.incrementAndGet();
        Cursor q = null;
        try {
            q = app.getContentResolver().query(ASK, null, null, null, null);
            if (q == null) return here(app) ? silent(app, mine) : keep(app, mine, new Answer(true, false, false));
            if (q.getColumnIndex("takka") < 0 || !q.moveToFirst()) return silent(app, mine);   // an older home app
            return keep(app, mine, new Answer(q.getInt(q.getColumnIndexOrThrow("takka")) == 1, q.getInt(q.getColumnIndexOrThrow("zadhm")) == 1, q.getInt(q.getColumnIndexOrThrow("playing")) != 0));
        } catch (RuntimeException e) {
            return silent(app, mine);
        } finally {
            if (q != null) try { q.close(); } catch (RuntimeException ignored) { }
        }
    }
    /** the home app is there and gave no answer: no ad, its place stays as it was, and the people of the home are closed for changes until it says otherwise */
    private static synchronized Answer silent(Context app, int mine) {
        if (mine >= kept) { kept = mine; kept(app).edit().putBoolean(FREE, false).apply(); }
        return new Answer(false, false, true);
    }
    /** what the last question brought: neither kids mode nor the lock, for sure */
    static boolean free(Context c) { return kept(c).getBoolean(FREE, false); }
    private static final String FREE = "ad_free";
    private static final java.util.concurrent.atomic.AtomicInteger ASKED = new java.util.concurrent.atomic.AtomicInteger();
    private static int kept;
    /** a slow answer from before the lock is never kept over a newer one */
    private static synchronized Answer keep(Context app, int mine, Answer a) {
        if (mine < kept) return a;
        kept = mine;
        SharedPreferences sp = kept(app);
        if (sp.getBoolean(FREE, false) != a.free || !sp.contains(FREE)) sp.edit().putBoolean(FREE, a.free).apply();
        if (!sp.contains(TAKKA_KEY) || sp.getBoolean(TAKKA_KEY, false) != a.takka || sp.getBoolean(ZADHM_KEY, false) != a.zadhm) sp.edit().putBoolean(TAKKA_KEY, a.takka).putBoolean(ZADHM_KEY, a.zadhm).apply();
        return a;
    }
    private static boolean here(Context c) {
        try { c.getPackageManager().getPackageInfo(CoverRule.HOME_PKG, 0); return true; } catch (Exception e) { return false; }
    }
}
