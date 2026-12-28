package sa.urtv.home;

import android.os.SystemClock;

/**
 * 4.4: the questions the home asks by itself (the morning after the guests, «العيد بكرة؟», the school's time in Ramadan, the beta's note) come one at a start: after one, the next waits for a
 * later visit. Whoever is asked twice in a row stops reading. What follows a person's own «نعم» is not counted, and nothing is lost: a question that waits is asked later.
 */
final class OneAsk {
    private OneAsk() { }

    static final long APART = 30 * 60_000L;
    private static long last = -1;

    static boolean may() { return last < 0 || SystemClock.elapsedRealtime() - last >= APART; }
    static void asked() { last = SystemClock.elapsedRealtime(); }
}
