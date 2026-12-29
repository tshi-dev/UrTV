package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * How long somebody took for an answer (R-1602): from the moment the question came up to the press, without the pauses that lay between. A press during a pause counts to where the pause began.
 * Each pause is kept with its two ends, because a press from before it is often read only after it. No Android: tests/GamesFairClockTest.java.
 */
final class AnswerClock {
    private final List<long[]> pauses = new ArrayList<>(); private long from, since;   // since: a pause that is on now began then, 0: none

    /** a question comes up */
    void start(long now) { from = now; pauses.clear(); if (since != 0) since = now; }
    void pause(long now) { if (since == 0) since = now; }
    void resume(long now) { if (since != 0) pauses.add(new long[] {since, now}); since = 0; }
    /** the time to a press at `at` (the TV's clock), never below 0 */
    long elapsed(long at) {
        long t = at - from; for (long[] p : pauses) if (at > p[0]) t -= Math.min(at, p[1]) - p[0];
        if (since != 0 && at > since) t -= at - since;
        return Math.max(0, t);
    }
}
