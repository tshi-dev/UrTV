package sa.urtv.home.phone;

import android.app.Activity;
import android.app.Application;
import java.net.*;
import java.util.Arrays;
import java.util.Base64;
import java.util.function.Function;

/** Separate listener for encrypted orders only. No cookies, pages, LAN tokens or proxy headers. */
public final class LinkHost {
    private static final String SITE = "https://urtv.tv";
    private final Application app;
    private final Guard.Rate rate = new Guard.Rate(25, 1000);
    /** 4.5 (CONTRACT-45 A5): asking to be linked: 5 a second from one address, 10 from all of them */
    private final Guard.Rate pair = new Guard.Rate(5, 1000), pairs = new Guard.Rate(10, 1000);
    private final Function<byte[], byte[]> answer;
    private PhoneServer server;
    private byte[] bound;
    private boolean closed;
    public final Actions actions;

    public LinkHost(Application app, Activity now, Function<byte[], byte[]> answer) {
        this.app = app; this.answer = answer;
        actions = PhoneHost.linked(app, now, true);
    }
    public static boolean privateScreen() { return PhoneHost.privateScreen(); }
    // Resolve again on a state request after a network change, including a boot before Wi-Fi.
    public synchronized String address() {
        if (closed) return null;
        byte[] ip = PhoneNet.home(app);
        if (server != null && !Arrays.equals(ip, bound)) { server.close(); server = null; }
        if (ip == null) return null;
        if (server != null) return "http://" + Guard.text(ip) + ":" + server.port();
        try {
            InetAddress local = InetAddress.getByAddress(ip);
            ServerSocket sock = new PhoneServer.DefaultBinder().bind(local, 0);
            int port = sock.getLocalPort();
            server = new PhoneServer(sock, r -> handle(r, local, port), Guard::privateClient);
            server.start();
            bound = ip;
            return "http://" + Guard.text(ip) + ":" + port;
        } catch (java.io.IOException | RuntimeException ignored) { return null; }
    }
    /** the door's port now, 0 while there is none */
    public synchronized int port() { return closed || server == null ? 0 : server.port(); }
    private PhoneServer.Response handle(PhoneServer.Request r, InetAddress local, int port) {
        PhoneServer.Response no = new PhoneServer.Response(403, null, new byte[0]);
        if (!"POST".equals(r.method) || !"/linked".equals(r.path) || !SITE.equals(r.header("origin"))
                || !Guard.hostOk(r.header("host"), local.getHostAddress(), port)
                || !rate.allow(r.client, android.os.SystemClock.elapsedRealtime())) return no;
        try {
            if (!Arrays.equals(local.getAddress(), PhoneNet.home(app))) return no;
            NetworkInterface net = NetworkInterface.getByInetAddress(local);
            InetAddress peer = InetAddress.getByName(r.client); // numeric socket address from PhoneServer
            boolean home = false;
            if (net != null) for (InterfaceAddress a : net.getInterfaceAddresses()) {
                if (local.equals(a.getAddress()) && Guard.onSubnet(local, peer, a.getNetworkPrefixLength())) home = true;
            }
            if (!home) return no;
            byte[] b = Base64.getDecoder().decode(r.body);
            if (b.length == 0 || b[0] != 0 && b[0] != 2) return no;   // 0: an order, 2: asks to be linked (LinkedPhones: only while the code is in front). 1, an order that waits, never comes this way
            long now = android.os.SystemClock.elapsedRealtime();
            if (b[0] == 2 && (!pair.allow(r.client, now) || !pairs.allow("", now))) return no;
            byte[] reply = answer.apply(b);
            if (reply == null) return no;
            PhoneServer.Response ok = new PhoneServer.Response(200, "text/plain", Base64.getEncoder().encode(reply));
            ok.headers.put("Access-Control-Allow-Origin", SITE);
            ok.headers.put("Cache-Control", "no-store");
            return ok;
        } catch (java.io.IOException | RuntimeException e) { return no; }
    }
    public synchronized void close() {
        closed = true;
        if (server != null) server.close();
        PhoneHost.linked(app, null, false);
    }
}
