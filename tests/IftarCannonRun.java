package sa.urtv.home.tilawah;

import java.util.ArrayList;
import java.util.List;

/** For tests/iftar_test.py: whatever the cannon does, the adhan starts once and on time (IftarCannon.java, with sounds that fail and a clock of our own). */
public final class IftarCannonRun {
    private static final long MS = sa.urtv.home.IftarPlan.CANNON_MS;
    private static final class Clock implements IftarCannon.Clock {
        long now; boolean refuses;
        final List<Object[]> waiting = new ArrayList<>();
        @Override public boolean in(Runnable r, long ms) { if (refuses) return false; waiting.add(new Object[] {r, now + ms}); return true; }
        @Override public void cancel(Runnable r) { waiting.removeIf(w -> w[0] == r); }
        void run(long until) {
            for (;;) {
                Object[] first = null;
                for (Object[] w : waiting) if ((long) w[1] <= until && (first == null || (long) w[1] < (long) first[1])) first = w;
                if (first == null) { now = until; return; }
                waiting.remove(first);
                now = (long) first[1];
                ((Runnable) first[0]).run();
            }
        }
    }
    private static class Sound implements IftarCannon.Sound {
        int started, stopped;
        @Override public void start() throws Exception { started++; }
        @Override public void stop() { stopped++; }
    }

    private static void out(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); }

    /** what the service does: the cannon, and the adhan at once when it says no */
    private static List<Long> play(Clock clock, IftarCannon c, IftarCannon.Sound s) {
        List<Long> adhan = new ArrayList<>();
        Runnable start = () -> adhan.add(clock.now);
        if (!c.fire(s, start, MS)) start.run();
        return adhan;
    }

    public static void main(String[] a) {
        Clock k = new Clock(); IftarCannon c = new IftarCannon(k); Sound good = new Sound();
        List<Long> adhan = play(k, c, good);
        out("the cannon sounds first, once, and the adhan waits behind it", good.started == 1 && adhan.isEmpty() && c.waiting());
        k.run(60_000);
        out("the adhan starts " + MS + " ms later, once, and the cannon's player is let go", adhan.size() == 1 && adhan.get(0) == MS && good.stopped == 1 && !c.waiting());
        out("those are two or three seconds, no more", MS >= 2000 && MS <= 3000);

        k = new Clock(); c = new IftarCannon(k);
        adhan = play(k, c, new Sound() { @Override public void start() throws Exception { throw new java.io.IOException("no file"); } });
        k.run(60_000);
        out("a file that cannot be opened: the adhan at once, and only once", adhan.size() == 1 && adhan.get(0) == 0);

        k = new Clock(); c = new IftarCannon(k);
        adhan = play(k, c, new Sound() { @Override public void start() { throw new IllegalStateException("the player"); } });
        k.run(60_000);
        out("a player that throws: the adhan at once, and only once", adhan.size() == 1 && adhan.get(0) == 0);

        k = new Clock(); c = new IftarCannon(k);
        adhan = play(k, c, new Sound() { @Override public void start() { throw new UnsatisfiedLinkError("no codec"); } @Override public void stop() { throw new IllegalStateException("release"); } });
        k.run(60_000);
        out("a TV without the player, whose release fails too: the adhan at once, and only once", adhan.size() == 1 && adhan.get(0) == 0);

        k = new Clock(); c = new IftarCannon(k);
        adhan = play(k, c, new Sound() { @Override public void stop() { throw new IllegalStateException("release"); } });   // never says it is ready, never ends
        k.run(60_000);
        out("a player that hangs silent and cannot be let go: the adhan at its time all the same", adhan.size() == 1 && adhan.get(0) == MS);

        k = new Clock(); k.refuses = true; c = new IftarCannon(k); Sound s = new Sound();
        adhan = play(k, c, s);
        out("a handler that takes nothing: no cannon, the adhan at once", adhan.size() == 1 && adhan.get(0) == 0 && s.started == 0);

        k = new Clock(); c = new IftarCannon(k); s = new Sound();
        adhan = play(k, c, s); k.run(1000); c.drop(); k.run(60_000);
        out("the adhan stopped during the cannon: both are quiet, nothing comes after", adhan.isEmpty() && s.stopped == 1 && !c.waiting());

        k = new Clock(); c = new IftarCannon(k); s = new Sound(); Sound s2 = new Sound();
        adhan = play(k, c, s); k.run(1000); List<Long> second = play(k, c, s2); k.run(60_000);
        out("a second one takes the first one's place: one adhan", adhan.isEmpty() && second.size() == 1 && s.stopped == 1 && s2.stopped == 1);
        c.drop(); c.drop();
        out("dropping nothing is nothing", !c.waiting());
    }
}
