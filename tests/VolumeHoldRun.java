package sa.urtv.home;

/** R-1731: the real VolumeHold over pretend TVs, moment by moment */
public final class VolumeHoldRun {
    static int bad;
    static void ok(String n, boolean b, String saw) { System.out.println((b ? "ok   " : "FAIL ") + n + (b ? "" : ": " + saw)); if (!b) bad++; }

    static class T implements VolumeHold.Tv {
        int level = 20, max = 100, ours; boolean fixed, adjusts = true, sets = true;
        public int level() { return level; }
        public int min() { return 0; }
        public int max() { return max; }
        public boolean fixed() { return fixed; }
        void move(int to) { level = Math.max(0, Math.min(max, to)); }
        public void adjust(boolean up) { ours++; if (adjusts) move(level + (up ? 1 : -1)); }
        public void set(int l) { if (sets) move(l); }
    }

    /** the key goes down at 0 and up at {@code ms}; {@code own}: the TV's own repeats, after 400 ms each 50; released false: the release never comes */
    static int hold(VolumeHold h, T tv, int key, long ms, boolean own, boolean released) {
        long next = h.down(key, 0, tv) ? VolumeHold.FIRST : -1;
        int d = key == VolumeHold.UP ? 1 : -1;
        tv.move(tv.level + d);   // the press itself: the TV's
        for (long t = 1; t < 20_000; t++) {
            if (t == ms && released) h.stop();
            if (own && t < ms && t >= 400 && t % 50 == 0) tv.move(tv.level + d);
            if (h.on() && t % 90 == 0 && t < ms) h.down(key, t, tv);   // repeats seen on the way start nothing anew
            if (h.on() && t == next) { long n = h.tick(t, tv); next = n < 0 ? -1 : t + n; }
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
        t = new T(); h = new VolumeHold(); l = hold(h, t, VolumeHold.UP, 3000, true, true);
        ok("a TV that goes on by itself is left alone", t.ours == 0 && l == 21 + 52, l + " " + t.ours);
        t = new T(); hold(h, t, VolumeHold.UP, 1500, false, true); T u = new T(); l = hold(h, u, VolumeHold.UP, 3000, true, true);
        ok("also when an earlier press had needed us", u.ours <= VolumeHold.TRIES, "" + u.ours);
        t = new T(); t.fixed = true; h = new VolumeHold(); hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("one fixed level (an amplifier): nothing asked", t.ours == 0, "" + t.ours);
        t = new T(); t.adjusts = false; l = hold(h, t, VolumeHold.UP, 2000, false, true);
        ok("a TV that takes only a set level goes on too", l > 40, "" + l);
        t = new T(); t.adjusts = t.sets = false; hold(h, t, VolumeHold.UP, 3000, false, true);
        ok("a TV that takes neither is asked three times, no more", t.ours == VolumeHold.TRIES, "" + t.ours);
        t = new T(); t.max = 1000; h = new VolumeHold(); l = hold(h, t, VolumeHold.UP, 3000, false, false);
        ok("a release that never comes ends after six seconds", !h.on() && l < 21 + 6_000 / 50, "" + l);
        t = new T(); h = new VolumeHold(); h.down(VolumeHold.UP, 0, t);
        ok("the other volume key starts its own hold, another key ends it", h.down(VolumeHold.DOWN, 100, t) && !h.down(19, 200, t) && !h.on(), "");
        System.exit(bad == 0 ? 0 : 1);
    }
}
