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

    /**
     * 4.5: is there really internet, asked ourselves (never on the UI thread): Android's own small page, as the family's DNS check asks it, and when it does not answer the host our data
     * comes from, so a network that only blocks the first is not called cut. Any answer of either is a yes.
     */
    static boolean reaches(Context c, int ms) {
        if (new FamilyDnsAndroid(c).internetWorks(ms)) return true;
        try { return Net.get(DataHost.NEW, null, ms, ms, 1 << 16).status > 0; } catch (java.io.IOException | RuntimeException e) { return false; }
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
