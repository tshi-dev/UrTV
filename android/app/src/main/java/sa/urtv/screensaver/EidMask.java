package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

/**
 * 4.5 «تهنئة العيد» as this app sees it, the same way as «وضع الضيوف» (GuestsMask): the home owns it (its Eid) and this app keeps a copy of the words its page is told (EidNow): on, an Eid
 * that was turned off, the day they said the Eid is, and «تكبير العيد» when they want it (Takbeer). No word is off: until the person turns it on, with no home here, or with an older one.
 */
final class EidMask {
    private EidMask() { }

    private static final String KEPT = "eid_words", OFF = "eidoff=\\d{4}-1[02]", SAID = "eidsaid=\\d{4}-\\d{2}-\\d{2}", TAKBEER = "takbeer=1";
    private static final long ASK_MS = 60_000;   // the settings are read many times a minute; the home tells a change by itself
    private static volatile boolean busy;
    private static volatile long asked = -ASK_MS;

    /** what the page's address says of it: "" (off) or "&eid=1", "&eid=1&eidoff=1448-10&eidsaid=2027-03-10". Never a query here (UI thread): the home is asked again on a thread */
    static String fragment(Context c) {
        final Context app = c.getApplicationContext();
        final String kept = kept(app);
        long at = android.os.SystemClock.elapsedRealtime();
        if (!busy && at - asked >= ASK_MS) {
            busy = true;
            asked = at;
            Thread t = new Thread(() -> {
                try { keep(app, ask(app)); } catch (RuntimeException ignored) { /* the last answer stays */ }
                finally { busy = false; }
            }, "eid-mask");
            t.setPriority(Thread.MIN_PRIORITY); t.setDaemon(true); t.start();
        }
        return kept.isEmpty() ? "" : "&" + kept;
    }

    static boolean on(Context c) { return fragment(c).contains("eid=1"); }

    private static String kept(Context app) { return prefs(app).getString(KEPT, ""); }
    private static SharedPreferences prefs(Context app) { return app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }

    /** «تكبير العيد» after the prayers of the Eid (the home's Takbeer): off without the home's word */
    static boolean takbeer(Context c) { return fragment(c).endsWith(TAKBEER); }

    /** only these four words, in this shape: what comes from another process goes into an address */
    static boolean valid(String s) { return s != null && s.matches("|eid=1(&" + OFF + ")?(&" + SAID + ")?(&" + TAKBEER + ")?|(" + SAID + "&)?" + TAKBEER); }

    /** the home's word (its answer, or its own call when something was pressed: ConfigProvider «eid_mask»); null or anything else changes nothing */
    static synchronized void keep(Context app, String words) {
        if (!valid(words) || words.equals(kept(app))) return;
        prefs(app).edit().putString(KEPT, words).apply();   // before the broadcast: the next fragment() is this one
        app.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(app.getPackageName()));
    }

    /** the home's answer (a query to its process: only on a thread); null when it did not answer: as it last said */
    private static String ask(Context c) {
        Cursor q = null;
        final long since = android.os.SystemClock.elapsedRealtime();
        try {
            q = c.getContentResolver().query(Uri.parse("content://sa.urtv.home.nowplaying/eid"), null, null, null, null);
            if (q == null) return GuestsMask.homeHere(c) ? null : "";   // it is here and cannot answer now (it is being updated, or could not start): as it last said
            boolean row = q.moveToFirst();
            SchoolMask.heard(c, row && q.getColumnIndex("school") >= 0 && q.getInt(q.getColumnIndex("school")) == 1, since);   // «صباح المدرسة» comes with it: one question a minute, not two
            VideosMask.keep(c, row && q.getColumnIndex("videos") >= 0 && q.getInt(q.getColumnIndex("videos")) == 1);   // R-1890 «مقترحات»: the same
            MaghribMask.keep(c, row && q.getColumnIndex("maghrib") >= 0 ? q.getInt(q.getColumnIndex("maghrib")) : 0);   // 4.5 «قبل المغرب»: the same
            return !row || q.getColumnIndex("eid") < 0 ? "" : q.getString(q.getColumnIndex("eid"));
        } catch (RuntimeException e) {
            return null;
        } finally { if (q != null) q.close(); }
    }
}
