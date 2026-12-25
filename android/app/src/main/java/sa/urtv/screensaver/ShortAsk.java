package sa.urtv.screensaver;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 4.4 the safety net: a question to the home that a caller waits for, but never long. The page's own calls (NowPlayingBridge) stop its whole script until they are
 * answered: with the home stuck, or starting again and again, the page never painted, or its clock stood still. The question goes on a thread; no answer in time: null,
 * and while that one is still out nobody asks again (one thread at most). No Android in it (tests/SaverNetRun.java).
 */
final class ShortAsk<T> {
    interface From<T> { T get(); }

    private final AtomicBoolean out = new AtomicBoolean();

    T ask(final From<T> from, long ms) {
        if (!out.compareAndSet(false, true)) return null;
        final CountDownLatch done = new CountDownLatch(1);
        final Object[] answer = new Object[1];
        Thread t = new Thread(() -> {
            try { answer[0] = from.get(); }
            catch (RuntimeException ignored) { /* no answer */ }
            finally { out.set(false); done.countDown(); }
        }, "ask-home");
        t.setDaemon(true);
        t.start();
        try { if (!done.await(ms, TimeUnit.MILLISECONDS)) return null; }
        catch (InterruptedException e) { return null; }
        @SuppressWarnings("unchecked") T got = (T) answer[0];
        return got;
    }
}
