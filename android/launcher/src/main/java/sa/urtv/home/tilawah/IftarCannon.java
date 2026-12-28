package sa.urtv.home.tilawah;

/**
 * 4.5 «مدفع الإفطار»: one soft boom, then the adhan. The adhan is put on the clock before the cannon is even asked for its sound, and nothing the cannon does or fails to
 * do is waited for: a missing file, a player that hangs or throws costs the cannon alone. No Android in here (tests/IftarCannonRun.java runs it with players that fail).
 */
final class IftarCannon {
    /** the sound: starts by itself when it is ready, never blocks */
    interface Sound { void start() throws Exception; void stop(); }

    /** the service's handler */
    interface Clock { boolean in(Runnable r, long ms); void cancel(Runnable r); }

    private final Clock clock;
    private Sound sound;
    private Runnable next;

    IftarCannon(Clock clock) { this.clock = clock; }

    /** the adhan is on its way behind the cannon */
    boolean waiting() { return next != null; }

    /** False: nothing was started and the caller starts the adhan now. True: {@code adhan} runs once, {@code ms} from now, unless drop() comes first. */
    boolean fire(Sound s, final Runnable adhan, long ms) {
        drop();
        next = new Runnable() {
            @Override public void run() {
                if (next != this) return;   // dropped as its turn came
                next = null;
                quiet();
                adhan.run();
            }
        };
        if (!clock.in(next, ms)) { next = null; return false; }
        sound = s;
        try { s.start(); }
        catch (Exception | LinkageError e) {   // no cannon: then no wait for it either
            clock.cancel(next);
            next = null;
            quiet();
            return false;
        }
        return true;
    }

    /** the end of both: the adhan was stopped, or something else plays now */
    void drop() {
        if (next != null) clock.cancel(next);
        next = null;
        quiet();
    }

    private void quiet() {
        Sound s = sound;
        sound = null;
        if (s != null) try { s.stop(); } catch (RuntimeException | LinkageError ignored) { }
    }
}
