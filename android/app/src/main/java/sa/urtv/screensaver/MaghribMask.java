package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 4.5 «قبل المغرب» as this app sees it: the home owns it (its tilawah.MaghribSettings). Kept here: 0 off, 1 on, 2 on with the line of the last ten minutes, which the page then shows for Maghrib
 * even where «تنبيه قبل الأذان» is off. The word comes with the Eid's answer (EidMask asks the home). Off, nothing of it is in the page's address.
 */
final class MaghribMask {
    private MaghribMask() { }

    private static final String KEPT = "maghrib_on";

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getInt(KEPT, 0) > 0; }

    static String fragment(Context c) { return prefs(c).getInt(KEPT, 0) == 2 ? "&maghribcount=1" : ""; }

    static void keep(Context c, int state) {
        if (state < 0 || state > 2 || state == prefs(c).getInt(KEPT, 0)) return;
        prefs(c).edit().putInt(KEPT, state).apply();   // before the broadcast: the next fragment() is this one
        c.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(c.getPackageName()));
    }
}
