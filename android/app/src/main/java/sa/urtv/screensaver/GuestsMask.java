package sa.urtv.screensaver;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/**
 * «وضع الضيوف» as this app sees it, the same way as «الوضع البسيط» (CleanMask): a switch the home owns (Guests) and this app only READS. While it is on, the screensaver's page is
 * opened with an address that holds nothing of the family (GuestsRule.strip) and the games show no kept names; not one setting is written, so off is exactly as before, after a
 * restart too. What the home said last is kept, so a screensaver that starts before the home has answered is still the guests'.
 */
final class GuestsMask {
    private GuestsMask() { }

    private static final String KEPT = "guests_mask";
    private static volatile boolean busy;

    /** never a query here (it is read on the UI thread): the home is asked again on a thread, and the screens that are up are told when the answer is another */
    static boolean on(Context c) {
        final Context app = c.getApplicationContext();
        final boolean kept = kept(app);
        if (!busy) {
            busy = true;
            final int before = said;
            Thread t = new Thread(() -> {
                try {
                    int now = ask(app);
                    if (now >= 0) answer(app, now, before);
                } catch (RuntimeException ignored) { /* the last answer stays */ }
                finally { busy = false; }
            }, "guests-mask");
            t.setPriority(Thread.MIN_PRIORITY); t.setDaemon(true); t.start();
        }
        return kept;
    }

    private static boolean kept(Context app) { return app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).getInt(KEPT, 0) == 1; }

    /** the home's word (its answer, or its own call when the switch is pressed: ConfigProvider «guests_mask»), 1 or 0 */
    static synchronized void keep(Context app, int now) { said++; put(app, now); }
    private static volatile int said;
    /** an answer that was asked for before the home's own call is older than it: it changes nothing */
    private static synchronized void answer(Context app, int now, int before) { if (before == said) put(app, now); }
    private static void put(Context app, int now) {
        if (now < 0 || now > 1 || (now == 1) == kept(app)) return;
        app.getSharedPreferences("hub_seen", Context.MODE_PRIVATE).edit().putInt(KEPT, now).apply();   // before the broadcast: the next on() is this one
        app.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(app.getPackageName()));
    }

    static boolean homeHere(Context c) {
        try { c.getPackageManager().getPackageInfo("sa.urtv.home", 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }

    /** surely no guests now (only on a thread); no answer: no */
    static boolean clearForPlay(Context app) { return ask(app) == 0 && !kept(app); }

    /** the home's answer (a query to its process: only on a thread); -1 when it did not answer: as it last said */
    private static int ask(Context c) {
        Cursor q = null;
        try {
            q = c.getContentResolver().query(Uri.parse("content://sa.urtv.home.nowplaying/guests"), null, null, null, null);
            if (q == null) return homeHere(c) ? -1 : 0;   // it is here and cannot answer now (it is being updated, or could not start): as it last said
            return !q.moveToFirst() || q.getColumnIndex("guests") < 0 ? 0 : q.getInt(q.getColumnIndex("guests")) == 1 ? 1 : 0;   // an older home: there is no such mode
        } catch (RuntimeException e) {
            return -1;
        } finally { if (q != null) q.close(); }
    }
}
