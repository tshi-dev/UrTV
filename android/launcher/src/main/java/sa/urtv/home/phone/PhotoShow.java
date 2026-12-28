package sa.urtv.home.phone;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * 4.4 «اعرضها على التلفزيون»: the photos of the one show that is on, and which of them. They are in one file of the app's cache whose name is taken away before the first byte is
 * written: nobody can open it, it is in no list and no backup, and the TV frees it by itself at the end, when the app falls, and at the next start after a power cut. No name from the phone is
 * ever a file's name. The page on the TV (ShowActivity) and the phone's calls (PhoneActions) both come here; nothing here draws.
 */
public final class PhotoShow {
    public static final PhotoShow TV = new PhotoShow();

    private ShowRule.State s;
    private RandomAccessFile file;
    private final long[] from = new long[ShowRule.MAX];
    private final int[] size = new int[ShowRule.MAX];
    private final String[] day = new String[ShowRule.MAX];
    private final boolean[] kept = new boolean[ShowRule.MAX];
    private volatile Runnable screen;
    private int shows;

    PhotoShow() { }

    /** the page on the TV, told of every change (on any thread); null when it goes */
    public void screen(Runnable r) { screen = r; }

    private void changed() {
        Runnable r = screen;
        if (r != null) r.run();
    }

    public synchronized boolean on() { return s != null; }

    synchronized boolean mine(String owner) { return s != null && s.owner.equals(owner); }

    public synchronized boolean guest() { return s != null && s.guest; }

    public synchronized String name() { return s == null ? "" : s.name; }

    public synchronized int at() { return s == null ? 0 : s.at; }

    synchronized int got() { return s == null ? 0 : s.got; }

    /** another number for every show: photo 0 of a new one is not photo 0 of the one before it */
    public synchronized int version() { return shows; }

    public synchronized int count(long now) { return s == null ? 0 : ShowRule.count(s, now); }

    public synchronized boolean idle(long now) { return s == null || ShowRule.idle(s, now); }

    /** it was covered by the adhan and is back: its minutes begin again */
    public synchronized void used(long now) { if (s != null) s.used = now; }

    /** A photo from a phone ({@code owner}: its address on the Wi-Fi, which its session is bound to, so the same phone let in again is still itself): "first" (the page is to come up), "more", or why it was not taken. */
    String put(File cache, String owner, boolean guest, int n, int total, String name, String taken, byte[] jpeg, long now) {
        String r;
        synchronized (this) {
            r = ShowRule.piece(s, owner, n, total);
            if (r.equals("have")) return "more";
            if (!r.equals("new") && !r.equals("add")) return r;
            if (ShowRule.size(jpeg) == null) return "show_refused";
            if (cache.getUsableSpace() < ShowRule.ROOM + jpeg.length) return "show_full";
            try {
                if (r.equals("new")) {
                    shut();
                    File f = File.createTempFile("show", null, cache);
                    file = new RandomAccessFile(f, "rw");
                    if (!f.delete()) throw new IOException("it kept its name");   // before the first byte: the photos never have a name on the disk
                    s = new ShowRule.State(owner, guest, name, total, now);
                    shows++;
                }
                long end = n == 0 ? 0 : from[n - 1] + size[n - 1];
                file.seek(end);
                file.write(jpeg);
                from[n] = end;
                size[n] = jpeg.length;
                day[n] = taken;
                kept[n] = false;
                s.got = n + 1;
                s.came = s.used = now;
            } catch (IOException e) {
                shut();
                r = "show_full";
            }
        }
        changed();
        return r.equals("new") ? "first" : r.equals("add") ? "more" : r;
    }

    /** a photo's bytes as they came; null when it is not there (any more) */
    public synchronized byte[] read(int n) {
        if (s == null || n < 0 || n >= s.got) return null;
        try {
            byte[] b = new byte[size[n]];
            file.seek(from[n]);
            file.readFully(b);
            return b;
        } catch (IOException e) {
            return null;
        }
    }

    /** the day a photo was taken, "" when the phone did not know it */
    synchronized String day(int n) { return s == null || n < 0 || n >= s.got ? "" : day[n]; }

    /** «خلّها عندنا» once for each photo: false when it is in the album already */
    synchronized boolean keeps(int n) { return s != null && n >= 0 && n < s.got && !kept[n]; }

    synchronized void kept(int n) { if (s != null && n >= 0 && n < s.got) kept[n] = true; }

    /** is one of them in the album now? The phone's last page then does not say that none is left */
    synchronized boolean anyKept() {
        for (int i = 0; s != null && i < s.got; i++) if (kept[i]) return true;
        return false;
    }

    /** a press on the remote or the phone: next, prev, go with a number, or play and pause */
    public void go(String op, int n, long now) {
        synchronized (this) {
            if (s == null) return;
            s.used = s.turned = now;
            s.quiet = false;
            if (op.equals("play")) s.auto = true; else if (op.equals("pause")) s.auto = false;
            s.at = ShowRule.after(s, op, n, now);
        }
        changed();
    }

    /** «تمشي وحدها»: the next one when its time has come (the page asks every two seconds); never counted as a press */
    public void turn(long now) {
        synchronized (this) {
            if (s == null || !ShowRule.turns(s, now)) return;
            s.turned = now;
            s.quiet = true;
            s.at = ShowRule.after(s, "next", -1, now);
        }
        changed();
    }

    public synchronized boolean auto() { return s != null && s.auto; }

    /** the photo came by itself: the name and the number are not said again */
    public synchronized boolean quiet() { return s != null && s.quiet; }

    /** the end, whoever asked for it: nothing of the photos is left */
    public void end() {
        synchronized (this) {
            if (s == null) return;
            shut();
        }
        changed();
    }

    private void shut() {
        s = null;
        if (file != null) try { file.close(); } catch (IOException ignored) { }
        file = null;
    }
}
