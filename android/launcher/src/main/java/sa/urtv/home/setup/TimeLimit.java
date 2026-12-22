package sa.urtv.home.setup;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/** A call into another app that may never answer: after {@code ms} the caller goes on with an error (and lets go of what it holds, above all the lock of Home); the stuck call is left to its own thread. */
final class TimeLimit {
    private TimeLimit() { }

    private static final AtomicInteger RUNNING = new AtomicInteger();

    /** a call that ran out of time is still going on somewhere: what it asked for may yet happen */
    static boolean pending() { return RUNNING.get() > 0; }

    static <T> T call(Callable<T> work, long ms) throws IOException {
        FutureTask<T> t = new FutureTask<>(work);
        Thread th = new Thread(() -> { try { t.run(); } finally { RUNNING.decrementAndGet(); } }, "urtv-time-limit");
        th.setDaemon(true);
        RUNNING.incrementAndGet();
        try { th.start(); } catch (Throwable e) { RUNNING.decrementAndGet(); throw new IOException("no thread", e); }
        try { return t.get(ms, TimeUnit.MILLISECONDS); }
        catch (TimeoutException e) { t.cancel(true); throw new IOException("no answer in time"); }
        catch (InterruptedException e) { t.cancel(true); Thread.currentThread().interrupt(); throw new IOException("interrupted"); }
        catch (ExecutionException e) { throw new IOException("the call failed", e.getCause()); }
    }
}
