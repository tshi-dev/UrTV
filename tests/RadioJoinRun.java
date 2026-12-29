package sa.urtv.home.tilawah;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** For tests/radio_join_test.py: reads a station for so many ms as the player does and writes what it got. Arguments: address, ms, file, join|plain. */
public final class RadioJoinRun {
    static HttpURLConnection c;
    static InputStream in;

    static void open(String address) throws IOException {
        c = (HttpURLConnection) new URL(StreamUrl.resolve(address, 10_000, h -> true)).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(4_000);   // the app's is 15 s; the test's troubles are shorter in the same measure
        if (c.getResponseCode() != 200) throw new IOException("status " + c.getResponseCode());
        in = c.getInputStream();
    }

    public static void main(String[] a) throws Exception {
        final String address = a[0];
        open(address);
        RadioJoin.Line line = new RadioJoin.Line() {
            @Override public void join() throws IOException { open(address); }
            @Override public int read(byte[] b, int at, int n) throws IOException { return in.read(b, at, n); }
            @Override public void leave() { if (c != null) c.disconnect(); }
        };
        RadioJoin join = new RadioJoin(line);
        long end = System.nanoTime() + Long.parseLong(a[1]) * 1_000_000L, last = System.nanoTime(), gap = 0;
        String why = "time";
        if (a[3].equals("left")) {   // the player lets go while it waits for a new connection: the reading ends at once
            Thread t = Thread.currentThread();
            new Thread(() -> { try { Thread.sleep(3_000); } catch (InterruptedException ignored) { } t.interrupt(); }).start();
        }
        try (FileOutputStream out = new FileOutputStream(a[2])) {
            byte[] b = new byte[4096];
            while (System.nanoTime() < end) {
                int k = a[3].equals("plain") ? line.read(b, 0, b.length) : join.read(b, 0, b.length);
                if (k < 0) { why = "end"; break; }
                out.write(b, 0, k);
                gap = Math.max(gap, System.nanoTime() - last);
                last = System.nanoTime();
            }
        } catch (IOException e) { why = e.getClass().getSimpleName(); }
        System.out.println(why + " joins=" + join.joins() + " gap=" + gap / 1_000_000);
        System.exit(0);
    }
}
