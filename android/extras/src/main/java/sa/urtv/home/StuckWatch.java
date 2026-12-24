package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * R-730: while the add-on's key filter is on, Android asks our main thread about every key and waits about half a second for a thread that does not answer: a frozen add-on made the whole
 * remote slow, and nothing ended it. A thread of its own asks the main thread now and then; no answer for {@link #DEAD_MS} ends our process, and Android binds the service again.
 * Only the ticks that came on time are counted: a late one says that the whole TV was busy. Three ends in ten minutes: the key filter stays off for the rest of this start of the TV.
 * No Android in here: tests/StuckWatchRun.java.
 */
final class StuckWatch {
    /** the pause between two ticks, how much later one may come, and how long the main thread may be silent */
    static final long TICK_MS = 3_000, LATE_MS = 1_000, DEAD_MS = 8_000;
    static final int MAX_ENDS = 3;
    static final long WINDOW_MS = 10 * 60_000L;
    /** what a tick asks for: nothing; a question to the main thread; the end */
    static final int WAIT = 0, ASK = 1, END = 2;

    private boolean asked;
    private long silent;

    /** {@code since}: how long after the tick before this one */
    synchronized int tick(long since) {
        if (!asked) { asked = true; silent = 0; return ASK; }
        if (since <= TICK_MS + LATE_MS) silent += since;
        if (silent < DEAD_MS) return WAIT;
        silent = 0;   // an end that was not allowed is looked at again after as long
        return END;
    }

    /** the main thread's answer */
    synchronized void answered() { asked = false; }

    /** a question is still without an answer */
    synchronized boolean silent() { return asked; }

    // ---------------------------------------------------------------- the ends, kept as one line: the number of this start of the TV, then the time of each end (since that start)

    private static List<Long> ends(String kept, long boot, long now) {
        List<Long> out = new ArrayList<>();
        String[] p = kept == null ? new String[0] : kept.trim().split(" ");
        try {
            if (p.length == 0 || Long.parseLong(p[0]) != boot) return new ArrayList<>();
            for (int i = 1; i < p.length; i++) {
                long t = Long.parseLong(p[i]);
                if (t > now) return new ArrayList<>();   // another start of the TV, on one that does not count them
                out.add(t);
            }
        } catch (NumberFormatException e) { return new ArrayList<>(); }
        return out;
    }

    /** the line with one more end; the ones that are too old to count leave it */
    static String ended(String kept, long boot, long now) {
        StringBuilder b = new StringBuilder().append(boot);
        for (long t : ends(kept, boot, now)) if (now - t < WINDOW_MS) b.append(' ').append(t);
        return b.append(' ').append(now).toString();
    }

    /** no key filter any more in this start of the TV */
    static boolean rests(String kept, long boot, long now) { return ends(kept, boot, now).size() >= MAX_ENDS; }

    /** an end that could not be written down (the storage is full or stuck) is allowed only to a process that lived for the whole window: never one after the other */
    static boolean mayEnd(boolean written, long aliveMs) { return written || aliveMs >= WINDOW_MS; }

    /** for the log: where the main thread stands, the innermost first; names of classes and methods only */
    static String line(StackTraceElement[] at) {
        StringBuilder b = new StringBuilder("main thread stuck");
        for (int i = 0; i < at.length && i < 12; i++) b.append(i == 0 ? " at " : " < ").append(at[i].getClassName()).append('.').append(at[i].getMethodName());
        return b.toString();
    }
}
