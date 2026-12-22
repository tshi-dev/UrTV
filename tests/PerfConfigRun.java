package sa.urtv.home;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** For tests/perf_config_once_test.py: a return of the home on the home's own LastGood: the clock, the cards, the side cards and the watch row read at once, on their threads. */
public final class PerfConfigRun {
    static final LastGood<String> LAST = new LastGood<>();
    static final AtomicInteger asked = new AtomicInteger();
    static volatile String saved = "old", down = null;
    static LastGood.Read<String> read(long now) { return LAST.read(now, 3000, () -> { asked.incrementAndGet(); try { Thread.sleep(20); } catch (InterruptedException ignored) { } return down != null ? null : saved; }); }

    /** n readers at once; what each saw */
    static String readers(final long now, int n) throws Exception {
        final String[] got = new String[n]; final CountDownLatch done = new CountDownLatch(n);
        for (int i = 0; i < n; i++) { final int k = i; new Thread(() -> { LastGood.Read<String> r = read(now); got[k] = r.stale ? "(old)" + r.value : r.value; done.countDown(); }).start(); }
        done.await();
        java.util.TreeSet<String> all = new java.util.TreeSet<>(java.util.Arrays.asList(got));
        return asked.getAndSet(0) + " " + all;
    }
    public static void main(String[] a) throws Exception {
        LAST.expire(); System.out.println("return=" + readers(10_000, 4));
        saved = "new"; LAST.expire(); System.out.println("change-1s-later=" + readers(11_000, 4));   // saved and back within the shared 3 seconds
        saved = "cards"; LAST.expire(); System.out.println("phone-changed-cards=" + readers(11_500, 2));
        down = "x"; LAST.expire(); System.out.println("no-answer=" + readers(12_000, 1));
        down = null; System.out.println("answers-again=" + readers(12_100, 2));
    }
}
