package sa.urtv.home.phone;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/** The TV's address on the home network, by Wi-Fi or by cable, from the network interfaces and the system's default network (Guard.homeAddress picks). Asks the system: never on the UI thread. */
final class PhoneNet {
    private PhoneNet() { }

    static byte[] home(Context c) {
        String route = null;
        boolean wired = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (lp != null && nc != null && !nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                route = lp.getInterfaceName();
                wired = nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            }
        } catch (RuntimeException ignored) { }   // not known: the names alone decide
        List<Guard.Candidate> all = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                boolean up = ni.isUp();
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address) all.add(new Guard.Candidate(ni.getName(), a.getAddress(), up));
                }
            }
        } catch (java.net.SocketException e) {
            return null;
        }
        return Guard.homeAddress(all, route, wired);
    }
}
