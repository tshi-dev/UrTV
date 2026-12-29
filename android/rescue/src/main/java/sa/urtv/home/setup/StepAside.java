package sa.urtv.home.setup;

/**
 * R-1462, R-1470: how the fallback home (FallbackHomeActivity) stands beside a home of the TV's own that is on again. This app has no adb and may not read which window is in front, and its own
 * screen being covered proves nothing: another app or Android's own «has stopped» window covers it too. So it never turns itself off; only a look over adb does that (RescueActivity, and
 * UrTV's HomeSwitch), once the TV's home was seen and seen again. Until then it is a door: each time it comes in front it opens the TV's own home at once, so a home that works is what the
 * person gets. One that throws our screen back within {@link #STAYS_MS} is tried {@link #TRIES} times in one start of the TV, then this screen stays with a button for it. Never a loop: one
 * that lives less than {@link #LONG_MS} each time is opened by itself {@link #SHORT} times more at most. No Android in here (tests/StepAsideRun.java).
 */
final class StepAside {
    static final long STAYS_MS = 15_000, LONG_MS = 60_000;
    static final int TRIES = 2, SHORT = 8;

    enum Do { STAY, OPEN }

    private int boot, tries, shorts;
    private boolean open;      // the TV's own home was opened from here, and nothing else since
    private long left;         // when our screen was covered after that; 0: it was not

    /** {@code kept}: {@link #text()} of before; {@code boot}: which start of the TV this is (-1 not known); {@code now}: the time since that start */
    StepAside(String kept, int boot, long now) {
        this.boot = boot;
        String[] f = String.valueOf(kept).split(" ");
        try {
            if (f.length != 6 || Integer.parseInt(f[0]) != boot || Long.parseLong(f[5]) > now) return;   // another start of the TV (its clock is behind the kept one): from the beginning
            tries = Integer.parseInt(f[1]);
            shorts = Integer.parseInt(f[2]);
            open = f[3].equals("1");
            left = Long.parseLong(f[4]);
        } catch (NumberFormatException e) { tries = 0; shorts = 0; open = false; left = 0; }
    }

    private static StepAside one;

    /**
     * R-1500: the one record of this app. Android may keep two of our screens at once (one it opened as the home, one opened by name), and each with a record of its own wrote an older count
     * over the newer one when it went: the TV's home was then opened at every return to our screen, and a home that works again was still taken for shut.
     */
    static synchronized StepAside of(String kept, int boot, long now) {
        if (one == null || one.boot != boot) one = new StepAside(kept, boot, now);
        return one;
    }

    String text(long now) { return boot + " " + tries + " " + shorts + " " + (open ? 1 : 0) + " " + left + " " + now; }

    Do front(boolean on, long now) { return front(on, now, false); }

    /**
     * our screen came in front. {@code on}: a home of the TV's own is turned on. OPEN: open it now ({@link #opened} first). {@code press}: Android sent our screen a new Home, as a press of
     * the key does (R-1529): that says nothing against the home that stood, however short; the few more times are counted all the same, for a home that ends may bring a new Home too
     */
    Do front(boolean on, long now, boolean press) {
        long stood = open && left > 0 ? now - left : 0;
        open = false;
        left = 0;
        if (!on) { tries = 0; shorts = 0; return Do.STAY; }
        if (stood >= LONG_MS) { tries = 0; shorts = 0; }
        else if ((stood >= STAYS_MS || press && stood > 0) && ++shorts <= SHORT) tries = 0;
        return tries < TRIES ? Do.OPEN : Do.STAY;
    }

    /** the TV's own home is being opened, by itself or by a press */
    void opened(boolean person) { if (person) shorts = 0; else tries++; open = true; left = 0; }

    /** the person opened something else from our screen: what covers it is not the TV's home */
    void other() { open = false; left = 0; }

    /** our screen is covered; a TV that only went to sleep ({@code awake} false) says nothing about its home */
    void covered(boolean awake, long now) { if (open && awake && left == 0) left = Math.max(1, now); }

    /** it is on and was tried enough: the page says so */
    boolean shut(boolean on) { return on && tries >= TRIES; }
}
