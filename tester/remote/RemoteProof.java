import java.io.*;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.security.*;
import java.security.cert.*;
import java.security.interfaces.RSAPublicKey;
import javax.net.ssl.*;

/**
 * A proof, not a part of the app: can a program ON the TV pair with the TV's own "Android TV Remote Service" (protocol v2) and press keys through it?
 * The messages follow the public description in tronikos/androidtvremote2 (Apache-2.0). Usage: RemoteProof address folder; it writes "ready" when the TV should be showing
 * the code and waits for a file "code"; then it takes keys from the lines of a file "keys" (numbers) until "end".
 */
public final class RemoteProof {
    static void say(String s) { System.out.println(s); System.out.flush(); }

    // protobuf, only what is needed
    static byte[] cat(byte[]... p) { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] b : p) o.write(b, 0, b.length); return o.toByteArray(); }
    static byte[] var(long v) { ByteArrayOutputStream o = new ByteArrayOutputStream(); while ((v & ~0x7FL) != 0) { o.write((int) (v & 0x7F) | 0x80); v >>>= 7; } o.write((int) v); return o.toByteArray(); }
    static byte[] num(int f, long v) { return cat(var(f << 3), var(v)); }
    static byte[] bin(int f, byte[] b) { return cat(var(f << 3 | 2), var(b.length), b); }
    static byte[] str(int f, String s) throws IOException { return bin(f, s.getBytes("UTF-8")); }
    static long readVar(InputStream in) throws IOException { long v = 0; for (int s = 0; s < 64; s += 7) { int b = in.read(); if (b < 0) throw new EOFException("closed by the TV"); v |= (long) (b & 0x7F) << s; if (b < 0x80) return v; } throw new IOException("varint"); }
    static byte[] take(InputStream in) throws IOException { byte[] b = new byte[(int) readVar(in)]; new DataInputStream(in).readFully(b); return b; }
    static synchronized void send(OutputStream out, byte[] m) throws IOException { out.write(cat(var(m.length), m)); out.flush(); }
    /** a field's value: Long or byte[]; null when it is not there */
    static Object field(byte[] m, int want) throws IOException {
        ByteArrayInputStream in = new ByteArrayInputStream(m);
        while (in.available() > 0) {
            int k = (int) readVar(in), t = k & 7; Object v;
            if (t == 0) v = readVar(in); else if (t == 2) v = take(in); else { in.skip(t == 1 ? 8 : 4); v = null; }
            if (k >> 3 == want) return v;
        }
        return null;
    }
    static String fields(byte[] m) throws IOException { StringBuilder s = new StringBuilder(); ByteArrayInputStream in = new ByteArrayInputStream(m); while (in.available() > 0) { int k = (int) readVar(in), t = k & 7; Object v = t == 0 ? (Object) readVar(in) : t == 2 ? (Object) take(in) : null; s.append(k >> 3).append(v instanceof Long ? "=" + v : "").append(' '); } return s.toString(); }

    static byte[] pair(byte[] body) { return cat(num(1, 2), num(2, 200), body); }
    static byte[] bare(BigInteger i) { byte[] b = i.toByteArray(); return b[0] == 0 && b.length > 1 ? java.util.Arrays.copyOfRange(b, 1, b.length) : b; }

    static SSLSocket open(SSLContext c, String host, int port) throws Exception {
        SSLSocket s = (SSLSocket) c.getSocketFactory().createSocket();
        s.connect(new InetSocketAddress(host, port), 5000); s.setSoTimeout(20000); s.startHandshake();
        say(port + ": connected, " + s.getSession().getProtocol());
        return s;
    }
    static String waitFor(File f) throws Exception { for (int i = 0; i < 100; i++) { if (f.exists()) { BufferedReader r = new BufferedReader(new FileReader(f)); String l = r.readLine(); r.close(); if (l != null && !l.trim().isEmpty()) return l.trim(); } Thread.sleep(500); } throw new IOException("no " + f.getName()); }

    public static void main(String[] a) {
        try { run(a[0], new File(a[1])); say("PROOF OK"); } catch (Throwable t) { say("PROOF FAILED: " + t); t.printStackTrace(System.out); }
        System.exit(0);
    }
    static void run(String host, final File dir) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12"); ks.load(new FileInputStream(new File(dir, "me.p12")), "proofproof".toCharArray());
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()); kmf.init(ks, "proofproof".toCharArray());
        TrustManager any = new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] c, String s) { } public void checkServerTrusted(X509Certificate[] c, String s) { } public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; } };
        SSLContext c = SSLContext.getInstance("TLS"); c.init(kmf.getKeyManagers(), new TrustManager[]{ any }, null);

        SSLSocket s = open(c, host, 6467);
        InputStream in = s.getInputStream(); OutputStream out = s.getOutputStream();
        send(out, pair(bin(10, cat(str(1, "atvremote"), str(2, "UrTV")))));
        byte[] enc = cat(num(1, 3), num(2, 6));
        while (true) {
            byte[] m = take(in); say("pairing answer: " + fields(m));
            Object st = field(m, 2); if (!(st instanceof Long) || (Long) st != 200) throw new IOException("status " + st);
            if (field(m, 11) != null) send(out, pair(bin(20, cat(bin(1, enc), num(3, 1)))));
            else if (field(m, 20) != null) send(out, pair(bin(30, cat(bin(1, enc), num(2, 1)))));
            else if (field(m, 31) != null) break;
        }
        s.setSoTimeout(60000);
        new FileOutputStream(new File(dir, "ready")).close(); say("the TV should show the code now");
        String code = waitFor(new File(dir, "code"));
        RSAPublicKey me = (RSAPublicKey) ks.getCertificate(ks.aliases().nextElement()).getPublicKey(), tv = (RSAPublicKey) s.getSession().getPeerCertificates()[0].getPublicKey();
        MessageDigest h = MessageDigest.getInstance("SHA-256");
        h.update(bare(me.getModulus())); h.update(bare(me.getPublicExponent())); h.update(bare(tv.getModulus())); h.update(bare(tv.getPublicExponent()));
        h.update(new byte[]{ (byte) Integer.parseInt(code.substring(2, 4), 16), (byte) Integer.parseInt(code.substring(4, 6), 16) });
        byte[] sec = h.digest();
        say("the code " + ((sec[0] & 255) == Integer.parseInt(code.substring(0, 2), 16) ? "fits" : "does NOT fit"));
        send(out, pair(bin(40, bin(1, sec))));
        byte[] m = take(in); say("secret answer: " + fields(m));
        if (field(m, 41) == null) throw new IOException("not paired");
        s.close(); say("PAIRED");

        // the TV's service starts its key door again after a pairing: asked until it answers
        SSLSocket first = null; long began = System.nanoTime();
        for (int i = 0; first == null; i++) try { first = open(c, host, 6466); } catch (IOException e) { say("6466, try " + (i + 1) + ": " + e); if (i == 14) throw e; Thread.sleep(1500); }
        say("6466 answered " + (System.nanoTime() - began) / 1000000 + " ms after the pairing");
        final SSLSocket r = first; final InputStream rin = r.getInputStream(); final OutputStream rout = r.getOutputStream();
        final boolean[] on = { false };
        Thread t = new Thread(() -> {
            try { while (true) {
                byte[] x = take(rin); Object v;
                if (!fields(x).startsWith("8")) say("remote: " + fields(x));
                if ((v = field(x, 1)) != null) { Object f = field((byte[]) v, 1); say("features " + f); send(rout, bin(1, cat(num(1, 622 & (Long) f), bin(2, cat(num(3, 1), str(4, "1"), str(5, "atvremote"), str(6, "1.0.0")))))); }
                else if (field(x, 2) != null) send(rout, bin(2, num(1, 622)));
                else if ((v = field(x, 8)) != null) { Object p = field((byte[]) v, 1); send(rout, bin(9, num(1, p instanceof Long ? (Long) p : 0))); }
                else if (field(x, 40) != null) on[0] = true;
            } } catch (Exception e) { say("remote closed: " + e); }
        }); t.setDaemon(true); t.start();
        for (int i = 0; i < 40 && !on[0]; i++) Thread.sleep(250);
        say(on[0] ? "REMOTE READY" : "no start message");
        File keys = new File(dir, "keys"); int done = 0;
        for (int i = 0; i < 600; i++) {
            if (keys.exists()) {
                BufferedReader b = new BufferedReader(new FileReader(keys)); String l; int n = 0;
                while ((l = b.readLine()) != null) if (++n > done) { done = n; if (l.trim().equals("end")) { b.close(); r.close(); return; } long at = System.nanoTime(); send(rout, bin(10, cat(num(1, Integer.parseInt(l.trim())), num(2, 3)))); say("key " + l + " sent in " + (System.nanoTime() - at) / 1000 + " us"); }
                b.close();
            }
            Thread.sleep(100);
        }
    }
}
