package sa.urtv.home;

import android.content.Context;
import android.os.PowerManager;

/** The Android half of {@link NetGate}: whether the display is on. */
public final class NetGateAndroid {
    private NetGateAndroid() { }

    /** what Android says of the network now: none (or one without internet), one that should have it, one Android has tried and found it on */
    static final int NONE = 0, NETWORK = 1, VALIDATED = 2;

    static int network(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkCapabilities nc = cm == null || cm.getActiveNetwork() == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
            if (nc == null || !nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NONE;
            return nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? VALIDATED : NETWORK;
        } catch (RuntimeException e) {
            return NONE;
        }
    }

    /** has this TV's Android ever found the internet on a network? Some makers' never says so, and then a network it has not tried counts as one that works. Kept once and for good */
    static boolean validates(Context c, int network) {
        android.content.SharedPreferences p = c.getSharedPreferences("home_nudge", Context.MODE_PRIVATE);
        if (p.getBoolean("net_validates", false)) return true;
        if (network != VALIDATED) return false;
        p.edit().putBoolean("net_validates", true).apply();
        return true;
    }

    /** PowerManager.isInteractive(): false in standby (the display is off). When it cannot be read, true: a fetch is not lost for that. */
    public static boolean displayOn(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (RuntimeException e) {
            return true;
        }
    }
}
