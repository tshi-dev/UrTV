package sa.urtv.home;

/**
 * R-1731: a volume key held down. While the add-on asks for the remote's keys, Android passes each one through us and hands it back, and on some TVs (a TCL, Android 14) a held volume key
 * then gives one step and no more. The key still goes back untouched; this only looks at the level while it stays down, and goes on with the steps where the TV does not. It ends at the
 * first step that is not ours (the TV goes on by itself), at the first of ours that moves nothing (an amplifier), and on a muted TV. No Android in here: tests/VolumeHoldRun.java.
 */
final class VolumeHold {
    interface Tv {
        int level();
        int min();
        int max();
        boolean muted();
        /** the sound goes out at one fixed level: nothing to move */
        boolean fixed();
        /** one step, as the remote does it, with the TV's own bar */
        void adjust(boolean up);
    }

    static final int UP = 24, DOWN = 25;
    /** the first look; the time a TV gets to show that it moves by itself (Android's repeats start after 400 ms, one each 50); our steps; a look slower than SLOW is the last one */
    static final long FIRST = 430, LOOK = 170, STEP = 50, SLOW = 100;
    /** an end if the release never comes: soon for louder, later for quieter */
    static final long LONGEST_UP = 3_000, LONGEST_DOWN = 6_000;
    static final int END = -1;
    private static final int NONE = Integer.MIN_VALUE;

    /** the key that is down (0: none); it stays known after our part ended, so its repeats start nothing anew */
    private int key;
    private boolean over, asked;
    private int last = NONE;
    private long since;

    static boolean is(int code) { return code == UP || code == DOWN; }

    /** a press that goes back to the TV. True: look after {@link #FIRST} */
    boolean down(int code, long now, Tv tv) {
        if (is(code) && code == key) return false;
        stop();
        if (!is(code) || tv.fixed()) return false;
        key = code; since = now;
        return true;
    }

    /** the release, or another key */
    void stop() { key = 0; over = asked = false; last = NONE; }

    boolean on() { return key != 0; }

    /** the key is still down: the time until the next look, or END */
    long tick(long now, Tv tv) {
        boolean up = key == UP;
        if (key == 0 || over) return end("over");
        if (tv.muted()) return end("muted");
        if (now - since >= (up ? LONGEST_UP : LONGEST_DOWN)) return end("long enough");
        int l = tv.level();
        if (last == NONE) { last = l; why = "look"; return LOOK; }
        if (asked ? up ? l <= last : l >= last : l != last) return end(asked ? "ours moved nothing" : "the TV goes on");   // or somebody turned it back; before ours: the TV goes on by itself
        if (asked && l != after) return end("the TV moves too");   // it moved further than our step did
        if (up ? l >= tv.max() : l <= tv.min()) return end("the end of the scale");
        last = l;
        tv.adjust(up);
        asked = true;
        after = tv.level();
        if (after == l) after = up ? l + 1 : l - 1;   // read too early: one step is awaited
        why = "step";
        return STEP;
    }

    /** where our own step left the level */
    private int after;

    /** what the last look did, in fixed words */
    String why = "";

    private long end(String word) { why = word; over = true; return END; }
}
