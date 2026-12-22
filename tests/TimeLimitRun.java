package sa.urtv.home.setup;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;

public final class TimeLimitRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    public static void main(String[] a) throws Exception {
        check("an answer comes through", "x".equals(TimeLimit.call(() -> "x", 5000)));
        check("no answer (null) comes through", TimeLimit.call(() -> null, 5000) == null);
        CountDownLatch go = new CountDownLatch(1);
        long t = System.nanoTime(); String why = "";
        try { TimeLimit.call(() -> { while (true) { try { go.await(); return null; } catch (InterruptedException e) { /* a call that cannot be stopped */ } } }, 200); } catch (IOException e) { why = e.getMessage(); }
        check("a call that never ends and cannot be stopped lets the caller go", why.equals("no answer in time") && System.nanoTime() - t < 4_000_000_000L);
        check("it still counts as going on", TimeLimit.pending());
        go.countDown(); for (int i = 0; i < 100 && TimeLimit.pending(); i++) Thread.sleep(20);
        check("and no more once it has ended", !TimeLimit.pending());
        why = "";
        try { TimeLimit.call(() -> { throw new IllegalStateException("x"); }, 5000); } catch (IOException e) { why = e.getMessage(); }
        check("a call that fails is an error, never a crash", why.equals("the call failed"));
        System.exit(bad == 0 ? 0 : 1);
    }
}
