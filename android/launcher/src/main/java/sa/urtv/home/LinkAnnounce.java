package sa.urtv.home;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;

import java.security.SecureRandom;

/**
 * 4.5 (CONTRACT-45 A4): while the linked phones are switched on, the phone app on the same network may find the door by itself: «_urtv._tcp», the port and «v=1». The name is a random word, new each
 * time it is said: no TV name, no room, no person. Whoever hears it learns that a UrTV is here, and the door answers only a phone that is linked. Nothing of it is logged.
 */
final class LinkAnnounce {
    private static final String TYPE = "_urtv._tcp";
    private final Context app;
    private final Runnable moved;
    private final SecureRandom random = new SecureRandom();
    private NsdManager.RegistrationListener said;
    private ConnectivityManager.NetworkCallback watch;
    private int port;
    private boolean closed;

    /** moved: the network came, went or changed, on a thread of Android's */
    LinkAnnounce(Context app, Runnable moved) { this.app = app; this.moved = moved; }

    synchronized void start() {
        if (closed || watch != null) return;
        ConnectivityManager.NetworkCallback w = new ConnectivityManager.NetworkCallback() {
            @Override public void onLinkPropertiesChanged(Network n, LinkProperties p) { moved.run(); }
            @Override public void onLost(Network n) { moved.run(); }
        };
        try { ((ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE)).registerDefaultNetworkCallback(w); watch = w; } catch (RuntimeException ignored) { }   // a TV that refuses it: the next question by the site opens the door, as before
    }

    /** the door stands at this port now (0: there is none). The same port again says nothing new */
    synchronized void at(int now) {
        if (closed || now == port && (now == 0 || said != null)) return;
        quiet();
        port = now;
        if (now <= 0) return;
        NsdServiceInfo i = new NsdServiceInfo();
        i.setServiceName(word());
        i.setServiceType(TYPE);
        i.setPort(now);
        i.setAttribute("v", "1");
        NsdManager.RegistrationListener l = new NsdManager.RegistrationListener() {
            @Override public void onRegistrationFailed(NsdServiceInfo s, int e) { synchronized (LinkAnnounce.this) { if (said == this) said = null; } }   // tried again at the next change or question
            @Override public void onUnregistrationFailed(NsdServiceInfo s, int e) { }
            @Override public void onServiceRegistered(NsdServiceInfo s) { }
            @Override public void onServiceUnregistered(NsdServiceInfo s) { }
        };
        try { nsd().registerService(i, NsdManager.PROTOCOL_DNS_SD, l); said = l; } catch (RuntimeException ignored) { }   // no such service on this TV: phones come by the site
    }

    synchronized void stop() {
        closed = true;
        quiet();
        port = 0;
        if (watch != null) try { ((ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback(watch); } catch (RuntimeException ignored) { }
        watch = null;
    }

    private void quiet() {
        NsdManager.RegistrationListener l = said;
        said = null;
        if (l != null) try { nsd().unregisterService(l); } catch (RuntimeException ignored) { }
    }

    private NsdManager nsd() { return (NsdManager) app.getSystemService(Context.NSD_SERVICE); }

    /** ten letters by chance */
    private String word() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10; i++) b.append((char) ('a' + random.nextInt(26)));
        return b.toString();
    }
}
