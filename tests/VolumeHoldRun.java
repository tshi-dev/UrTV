package sa.urtv.home;

/** R-1731: the real VolumeHold over pretend TVs, moment by moment */
public final class VolumeHoldRun {
    static int bad;
    static void ok(String n, boolean b, String saw) { System.out.println((b ? "ok   " : "FAIL ") + n + (b ? "" : ": " + saw)); if (!b) bad++; }

    static class T implements VolumeHold.Tv {
        int level = 20, max = 100, ours, late = -1; boolean fixed, mute, adjusts = true, lazy;
        public int level() { return level; }
        public boolean muted() { return mute; }
        public int min() { return 0; }
        public int max() { return max; }
        public boolean fixed() { return fixed; }
        void move(int to) { level = Math.max(0, Math.min(max, to)); }
        public void adjust(boolean up) { ours++; int to = level + (up ? 1 : -1); if (lazy) late = to; else if (adjusts) move(to); }
    }

    /** the key goes down at 0 and up at {@code ms}; {@code own}: the TV's own repeats, after 400 ms each 50; released false: the release never comes */
    static boolean again;
    static int hold(VolumeHold h, T tv, int key, long ms, boolean own, boolean released) {
        long next = h.down(key, 0, tv) ? VolumeHold.FIRST : -1; boolean once = next > 0;
        int d = key == VolumeHold.UP ? 1 : -1;
        tv.move(tv.level + d);   // the press itself: the TV's
        for (long t = 1; t < 20_000; t++) {
            if (t == ms && released) h.stop();
            if (own && t < ms && t >= 400 && t % 50 == 0) tv.move(tv.level + d);
            if (t % 25 == 0 && tv.late >= 0) { tv.move(tv.late); tv.late = -1; }
            if (t % 90 == 0 && t < ms && h.down(key, t, tv)) { again = once; next = t + VolumeHold.FIRST; }   // repeats seen on the way start nothing anew
            if (t == next) { long n = h.tick(t, tv); next = n < 0 ? -1 : t + n; }
        }
        return tv.level;
    }

    public static void main(String[] a) {
        VolumeHold h = new VolumeHold(); T t = new T();
        int l = hold(h, t, VolumeHold.UP, 200, false, true);
        ok("a short press is one step, all the TV's", l == 21 && t.ours == 0, l + " " + t.ours);
        t = new T(); l = hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("a TV that stands still after the press (the TCL): held 3 seconds it goes on", l >= 60 && l <= 72, "" + l);
        ok("it ends at the release", !h.on(), "");
        t = new T(); t.level = 90; l = hold(h, t, VolumeHold.DOWN, 3000, false, true);
        ok("down as well", l >= 35 && l <= 50, "" + l);
        t = new T(); l = hold(h, t, VolumeHold.DOWN, 3000, false, true);
        ok("down to nothing and no further", l == 0 && t.ours <= 20, l + " " + t.ours);
        t = new T(); t.lazy = true; l = hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("a TV that says its new level a moment later goes on too", l >= 60, "" + l);
        t = new T(); l = hold(h, t, VolumeHold.UP, 3000, true, true);
        ok("a TV that goes on by itself is left alone, also after a hold that needed us", t.ours == 0 && l == 21 + 52, l + " " + t.ours);
        t = new T(); t.fixed = true; hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("one fixed level: nothing asked", t.ours == 0, "" + t.ours);
        t = new T(); t.mute = true; hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("a muted TV: nothing asked", t.ours == 0, "" + t.ours);
        t = new T(); t.adjusts = false; hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("an amplifier whose level cannot be read is asked once, no more", t.ours == 1, "" + t.ours);
        ok("the repeats of a press never start it anew", !again, "");
        t = new T(); t.max = 1000; l = hold(h, t, VolumeHold.UP, 3000, false, false);
        ok("louder, and the release never comes: three seconds at most", l < 21 + 3_000 / 50 && l > 60, "" + l); h.stop();
        t = new T(); h.down(VolumeHold.UP, 0, t); h.tick(430, t); h.tick(600, t); t.move(t.level + 3); int was = t.ours; long n = h.tick(650, t);
        ok("the TV starts to move late: ours end at once", n == VolumeHold.END && t.ours == was, n + " " + t.ours);
        t = new T(); h = new VolumeHold(); h.down(VolumeHold.UP, 0, t);
        ok("the other volume key starts its own hold, another key ends it", h.down(VolumeHold.DOWN, 100, t) && !h.down(19, 200, t) && !h.on(), "");
        System.exit(bad == 0 ? 0 : 1);
    }
}
