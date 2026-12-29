package sa.urtv.home.phone;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * R-1670: one file of the update over a weak line. A line that breaks does not throw away what came: after a short wait the rest is asked for (Range), and only
 * a server that cannot give the rest, or a file that changed meanwhile, begins it again. It gives up after TRIES breaks in a row with no new byte.
 * No Android in it (tests/ApkFetchRun.java runs it against a server that breaks). What came is checked as before (PhoneUpdater.verify: the signature and the build).
 */
public final class ApkFetch {
    /** The waits between the tries, in milliseconds: a router that restarts needs about two minutes. Any new byte starts them again. */
    static final long[] WAITS = {2_000, 4_000, 8_000, 15_000, 30_000, 30_000, 30_000, 30_000};
    static final int TRIES = WAITS.length;

    /** Told of the bytes (negative when the file begins again) and of a wait for the line. */
    public interface Watcher {
        void bytes(int n);
        void waiting(boolean on);
        void sleep(long ms) throws InterruptedException;
    }

    private ApkFetch() { }

    /** Whether a «206» gives exactly what is missing: "bytes 500-999/1000" when 500 bytes are here. */
    static boolean continues(String contentRange, long have) {
        return contentRange != null && contentRange.startsWith("bytes " + have + "-");
    }

    /** The whole size a "bytes 500-999/1000" names, or -1. */
    static long whole(String contentRange) {
        if (contentRange == null || !contentRange.matches("bytes [0-9]{1,12}-[0-9]{1,12}/[0-9]{1,12}")) return -1;
        return Long.parseLong(contentRange.substring(contentRange.indexOf('/') + 1));
    }

    /** An answer that may be better in a moment (the server is busy or broken); any other «no» is final. */
    static boolean again(int code) { return code == 408 || code == 429 || code >= 500; }

    /** The file at url, whole, in out. False: the server said no, it is too big, or the line did not come back. */
    public static boolean get(String url, File out, long max, Watcher w) throws IOException, InterruptedException {
        long have = 0, size = -1;
        String tag = null;
        int broken = 0;
        while (true) {
            boolean came = false;
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL(url).openConnection();   // the release's own address each time: the one it leads to ends after some minutes
                con.setConnectTimeout(10000);
                con.setReadTimeout(30000);
                con.setRequestProperty("Accept-Encoding", "identity");
                if (have > 0) {
                    con.setRequestProperty("Range", "bytes=" + have + "-");
                    if (tag != null) con.setRequestProperty("If-Range", tag);
                }
                int code = con.getResponseCode();
                String range = con.getHeaderField("Content-Range");
                boolean rest = have > 0 && code == 206 && continues(range, have) && (size < 0 || whole(range) < 0 || whole(range) == size);
                if (!rest && have > 0 && (code == 200 || code == 206 || code == 416)) {   // the rest is not to be had: from the start
                    w.bytes((int) -have);
                    have = 0;
                    if (code != 200) { size = -1; tag = null; if (++broken > TRIES) return false; continue; }
                }
                if (!rest && code != 200) {
                    if (!again(code)) return false;
                } else {
                    if (rest) { if (size < 0) size = whole(range); }
                    else {
                        String l = con.getHeaderField("Content-Length");
                        size = l != null && l.matches("[0-9]{1,12}") ? Long.parseLong(l) : -1;
                        String t = con.getHeaderField("ETag");
                        tag = t != null && t.startsWith("\"") ? t : null;   // a weak one (W/) may not be used for this
                    }
                    if (size > max) return false;
                    InputStream in = con.getInputStream();
                    OutputStream o = file(out, rest);
                    try {
                        byte[] buf = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            if (have + n > max) return false;
                            o.write(buf, 0, n);   // a full disk throws Disk: no use in trying again
                            have += n;
                            if (!came) { came = true; broken = 0; w.waiting(false); }
                            w.bytes(n);
                        }
                    } finally {
                        o.close();
                        try { in.close(); } catch (IOException ignored) { }
                    }
                    if (have > 0 && (size < 0 || have == size)) return true;
                    if (size >= 0 && have > size) return false;
                }
            } catch (Disk e) {
                throw e;
            } catch (IOException e) {
                // the line broke: what came stays
            } finally {
                if (con != null) con.disconnect();
            }
            if (broken >= TRIES) return false;
            w.waiting(true);
            w.sleep(WAITS[broken++]);
        }
    }

    /** Writing failed, not the line. */
    static final class Disk extends IOException {
        Disk(IOException e) { super(e); }
    }

    private static OutputStream file(File f, boolean append) throws IOException {
        final OutputStream o;
        try { o = new FileOutputStream(f, append); } catch (IOException e) { throw new Disk(e); }
        return new OutputStream() {
            @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
            @Override public void write(byte[] b, int at, int n) throws IOException { try { o.write(b, at, n); } catch (IOException e) { throw new Disk(e); } }
            @Override public void close() throws IOException { try { o.close(); } catch (IOException e) { throw new Disk(e); } }
        };
    }
}
