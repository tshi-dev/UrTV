package sa.urtv.home;

/**
 * R-1731: a volume key held down. While the add-on asks for the remote's keys, Android passes each one through us and hands it back, and on some TVs (a TCL, Android 14) a held volume key
 * then gives one step and no more. The key still goes back untouched; this only looks at the level while it stays down, and goes on with the steps where the TV does not:
 * a TV that moves by itself is left alone, and so is one whose volume no app can move. No Android in here: tests/VolumeHoldRun.java.
 */
final class VolumeHold {
    interface Tv {
        int level();
        int min();
        int max();
        /** the sound goes out at one fixed level (an amplifier): nothing to move */
        boolean fixed();
        /** one step, as the remote does it, with the TV's own bar */
        void adjust(boolean up);
        void set(int level);
    }

    static final int UP = 24, DOWN = 25;
    /** first look; the time a TV gets to move by itself (its own repeats start after 400 ms, one each 50); the same once this TV has shown it does not; our steps; an end if the release never comes */
    static final long FIRST = 420, LOOK = 240, KNOWN_LOOK = 60, STEP = 50, LONGEST = 6_000;
    static final int END = -1, TRIES = 3;

    /** this TV was seen standing still, and our step moved it */
    private boolean known;
    private int key, last, extra, still;
    private boolean moving;
    private long since;

    static boolean is(int code) { return code == UP || code == DOWN; }

    /** a press that goes back to the TV. True: look after {@link #FIRST}. A press already down (a repeat) starts nothing anew */
    boolean down(int code, long now, Tv tv) {
        if (is(code) && code == key) return false;
        stop();
        if (!is(code) || tv.fixed()) return false;
        key = code; since = now;
        return true;
    }

    void stop() { key = 0; moving = false; last = Integer.MIN_VALUE; extra = still = 0; }

    boolean on() { return key != 0; }

    /** the key is still down: the time until the next look, or END */
    long tick(long now, Tv tv) {
        if (key == 0) return END;
        if (now - since >= LONGEST) return end();
        int l = tv.level();
        if (last == Integer.MIN_VALUE) { last = l; return known ? KNOWN_LOOK : LOOK; }
        boolean up = key == UP;
        if (!moving) {
            if (l != last) { known = false; return end(); }   // the TV goes on by itself
            moving = true;
        } else if (up ? l < last : l > last) return end();   // somebody turned it the other way
        else if (l != last && ++extra >= TRIES) { known = false; return end(); }   // the TV moves too: not twice
        if (up ? l >= tv.max() : l <= tv.min()) return end();
        tv.adjust(up);
        int n = tv.level();
        if (n == l) { tv.set(up ? l + 1 : l - 1); n = tv.level(); }
        if (n != l) { known = true; still = 0; }
        else if (++still >= TRIES) return end();   // nothing we do moves it
        last = n;
        return STEP;
    }

    private long end() { stop(); return END; }
}
