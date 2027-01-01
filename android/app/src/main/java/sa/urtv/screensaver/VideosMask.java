package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

/** R-1890 «مقترحات» as this app sees it: only whether the home has a list, so that the settings show its row; the word comes with the Eid's answer (EidMask asks the home) */
final class VideosMask {
    private VideosMask() { }

    private static final String KEPT = "videos_here";

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("hub_seen", Context.MODE_PRIVATE); }

    static boolean here(Context c) { return prefs(c).getBoolean(KEPT, false); }

    static void keep(Context c, boolean here) { if (here != here(c)) prefs(c).edit().putBoolean(KEPT, here).apply(); }
}
