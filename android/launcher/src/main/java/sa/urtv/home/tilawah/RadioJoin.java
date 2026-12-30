package sa.urtv.home.tilawah;

import java.io.IOException;
import java.io.InterruptedIOException;

/**
 * 4.5 slow and shaky internet: a station's connection that broke (or that the server closed) is made again under the player, while the player still has
 * sound to play. Before, ExoPlayer joined again only after the last second it had was heard: every short cut was a silence and a new filling.
 * A station's server begins each new connection with the last seconds it sent; what was heard already is found in the last bytes kept here (byte for
 * byte) and left out, so the recitation goes on from the very place, nothing twice and nothing lost when the cut was shorter than that.
 * No Android in it (tests/radio_join_test.py runs it against a real server on this computer that cuts, stalls and redirects).
 */
final class RadioJoin {
    /** one connection of the station, and the way to a new one */
    interface Line {
        /** a new connection to the same station; it blocks */
        void join() throws IOException;
        int read(byte[] b, int at, int n) throws IOException;
        void leave();
    }

    /** the waits between the tries; the last one again and again */
    static final long[] WAITS_MS = {0, 1_000, 2_000, 4_000, 8_000, 10_000};
    /** tries without any sound before it is handed to the player as a failure (about ten minutes; a station with another source is left long before: StallWatch) */
    static final int TRIES = 60;
    /** the last bytes kept: 24 s at 128 kbps, more than a station's server sends again (about 15 s, measured 30 Dec 2026) */
    static final int KEEP = 384 * 1024;
    private static final int NEEDLE = 2048;
    /** a connection that gave this much counts as good: the waits begin again */
    private static final int GOOD = 32 * 1024;

    private final Line line;
    private final byte[] kept = new byte[KEEP];
    private long total;            // bytes given to the player
    private byte[] waiting;        // read from a new connection, not given yet
    private int waitingAt;
    private boolean on = true;     // the first connection was made by the caller
    private int tries, since, joins;

    RadioJoin(Line line) { this.line = line; }

    int joins() { return joins; }

    int read(byte[] b, int at, int n) throws IOException {
        if (n == 0) return 0;
        while (true) {
            if (waiting != null) {
                int k = Math.min(n, waiting.length - waitingAt);
                System.arraycopy(waiting, waitingAt, b, at, k);
                waitingAt += k;
                if (waitingAt == waiting.length) waiting = null;
                return keep(b, at, k);
            }
            if (on) {
                try {
                    int k = line.read(b, at, n);
                    if (k > 0) {
                        since += k;
                        if (since >= GOOD) tries = 0;
                        return keep(b, at, k);
                    }
                    if (k == 0) continue;
                } catch (IOException e) {
                    stopped(e);
                }
                on = false;
                line.leave();
            }
            again();
        }
    }

    private void again() throws IOException {
        if (tries >= TRIES) throw new IOException("opened and closed again and again");   // each connection was made, and none gave sound
        long wait = WAITS_MS[Math.min(tries, WAITS_MS.length - 1)];
        tries++;
        try {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            if (wait > 0) Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("the player left");
        }
        try {
            line.join();
            since = 0;
            waiting = fresh();
            waitingAt = 0;
            on = true;
            joins++;
        } catch (IOException e) {
            waiting = null;
            line.leave();
            stopped(e);
            if (tries >= TRIES) throw e;
        }
    }

    /** the player let go of this source: its reading ends here, no new try */
    private static void stopped(IOException e) throws IOException { if (Thread.currentThread().isInterrupted()) throw e; }

    /** the first bytes of a new connection that were not given to the player yet; null when all that was read was heard already */
    private byte[] fresh() throws IOException {
        byte[] first = new byte[NEEDLE];
        full(first);
        int have = (int) Math.min(total, KEEP);
        byte[] old = new byte[have];
        for (int i = 0; i < have; i++) old[i] = kept[(int) ((total - have + i) % KEEP)];
        int from = find(old, first);
        if (from < 0) return first;   // the cut was longer than what the server sends again: on from here
        for (int i = from + NEEDLE; i < have; ) {
            byte[] more = new byte[Math.min(8192, have - i)];
            full(more);
            for (int k = 0; k < more.length; k++) if (more[k] != old[i + k]) return java.util.Arrays.copyOfRange(more, k, more.length);
            i += more.length;
        }
        return null;
    }

    private void full(byte[] b) throws IOException {
        for (int got = 0; got < b.length; ) {
            int k = line.read(b, got, b.length - got);
            if (k < 0) throw new IOException("closed again");
            got += k;
        }
    }

    /** where the last copy of `what` begins in `in`, -1 when it is not there */
    static int find(byte[] in, byte[] what) {
        for (int i = in.length - what.length; i >= 0; i--) {
            int k = 0;
            while (k < what.length && in[i + k] == what[k]) k++;
            if (k == what.length) return i;
        }
        return -1;
    }

    private int keep(byte[] b, int at, int n) {
        for (int i = 0; i < n; i++) kept[(int) ((total + i) % KEEP)] = b[at + i];
        total += n;
        return n;
    }
}
