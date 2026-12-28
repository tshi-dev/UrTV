package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

/** 4.5 «رمضان في البيت»: the evening (IftarPlan.key) whose countdown the person closed, one for the home and the screensaver (NowPlayingProvider «iftar_closed», «adhan_prayers»). */
public final class IftarClosed {
    private IftarClosed() { }

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("iftar", Context.MODE_PRIVATE); }

    public static String get(Context c) { return sp(c).getString("closed", ""); }

    public static void set(Context c, String key) { if (IftarPlan.validKey(key)) sp(c).edit().putString("closed", key).apply(); }
}
