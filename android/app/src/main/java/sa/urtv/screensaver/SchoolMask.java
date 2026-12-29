package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 4.5 «صباح المدرسة» as this app sees it: the home owns it (its School) and this app keeps one word, that it is on, for the page's address. The word comes with the Eid's answer (EidMask asks
 * the home) and at once when it is pressed there (ConfigProvider «school_mask»). While it is off nothing of it is in the address and the page does nothing for it.
 */
final class SchoolMask {
    private SchoolMask() { }

    private static final String KEPT = "school_on";

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getBoolean(KEPT, false); }

    static String fragment(Context c) { return on(c) ? "&school=1" : ""; }

    private static long told;   // when the home last said it by itself

    /** the home says it was pressed there */
    static synchronized void told(Context c, boolean on) { told = android.os.SystemClock.elapsedRealtime(); keep(c, on); }

    /** its answer to a question that went out at {@code since}: older than what it said meanwhile, it changes nothing */
    static synchronized void heard(Context c, boolean on, long since) { if (since > told) keep(c, on); }

    private static void keep(Context c, boolean on) {
        if (on == on(c)) return;
        prefs(c).edit().putBoolean(KEPT, on).apply();   // before the broadcast: the next fragment() is this one
        c.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(c.getPackageName()));
    }
}
