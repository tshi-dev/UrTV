package sa.urtv.home.setup;

/**
 * 4.4, the way out when the remote is dead on our home and the person can only pull the plug: three starts of the TV in a row that were each short (no key came to our
 * screens, and the TV was not on for ten minutes) and our home opens the plain page with «رجّع الشاشة الأصلية» instead of itself. Nothing is switched by that alone. Counted by
 * Android's own boot number, at the next start. No Android in here: tests/HomeTrustRun.java.
 */
final class ShortStarts {
    static final String FILE = "home-starts.txt", OK_FILE = "home-starts-ok.txt", ALONE_FILE = "home-starts-alone.txt";
    static final int LIMIT = 3;
    static final long LONG_ENOUGH_MS = 10 * 60_000L;

    final long boot;
    /** how many starts just before this one were short */
    final int shorts;

    ShortStarts(long boot, int shorts) { this.boot = boot; this.shorts = shorts; }

    static ShortStarts parse(String t) {
        try { String[] p = t.trim().split(" "); return new ShortStarts(Long.parseLong(p[0]), Integer.parseInt(p[1])); } catch (RuntimeException e) { return new ShortStarts(-1, 0); }
    }

    String text() { return boot + " " + shorts + "\n"; }

    /** this start of the TV, from the last one's line and the last start that was found fine; the same start again changes nothing */
    static ShortStarts at(ShortStarts last, long okBoot, long boot) {
        if (boot < 0 || last.boot < 0 || boot < last.boot) return new ShortStarts(boot, 0);
        if (boot == last.boot) return last;
        if (okBoot == last.boot || boot != last.boot + 1) return new ShortStarts(boot, 0);   // a start we did not see is not counted
        return new ShortStarts(boot, last.shorts + 1);
    }

    /** our home is held back, with the add-on's watch, catch and filter: until a key comes or the TV is on long enough */
    boolean held(long okBoot) { return shorts >= LIMIT && okBoot != boot; }

    /** R-1022: how often more the power must go, with no key, before the plain page comes by itself; 0: the start before this one was a good one, or the page is here */
    int left() { return shorts < 1 ? 0 : Math.max(0, LIMIT - shorts); }

    /** the hold is not over yet: ten minutes, and for this whole start of the TV when nobody pressed anything on the page (R-747: a TV that stays on with its own home says nothing about the remote on ours) */
    static boolean holds(long onMs, boolean alone) { return alone || onMs < LONG_ENOUGH_MS; }
}
