package sa.urtv.home;

import android.content.Context;

/** «الوضع البسيط» for the provider the screensaver app asks (tilawah.NowPlayingProvider «clean_on», read only): is it on, and does the next prayer stay */
public final class SimpleNow {
    private SimpleNow() { }

    public static boolean on(Context c) { return CleanMode.on(c); }

    public static boolean prayer(Context c) { return CleanMode.keep(c).contains(CleanKeep.PRAYER); }
}
