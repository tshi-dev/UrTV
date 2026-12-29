package sa.urtv.home.setup;

/**
 * R-1462: when the fallback home (FallbackHomeActivity) puts itself aside for the TV's own home. That one being turned on is no proof: one that crashes would leave the TV with nothing.
 * This app has no adb and may not read which window is in front (no Android lets it), so it opens the TV's home itself and goes by its own screen: covered with the TV on, and not back
 * in front for {@link #STAYS_MS}, the TV's home works and the fallback goes for good. Back before that: it does not work, the fallback stays. Tried by itself at most {@link #TRIES} times
 * in one start of the TV, so it never loops; a person can press for it as often as they like. Anything not known: it stays on, and never brings itself in front.
 * No Android in here (tests/StepAsideRun.java).
 */
final class StepAside {
    static final long STAYS_MS = 15_000;
    static final int TRIES = 2;

    enum Do { STAY, OPEN, GONE }

    private int boot, tries;
    private boolean open;      // the TV's own home was opened from here, and nothing else since
    private long left;         // when our screen was covered after that; 0: it was not

    /** {@code kept}: {@link #text()} of before; {@code boot}: which start of the TV this is (-1 not known); {@code now}: the time since that start */
    StepAside(String kept, int boot, long now) {
        this.boot = boot;
        String[] f = String.valueOf(kept).split(" ");
        try {
            if (f.length != 5 || Integer.parseInt(f[0]) != boot || Long.parseLong(f[4]) > now) return;   // another start of the TV (its clock is behind the kept one): from the beginning
            tries = Integer.parseInt(f[1]);
            open = f[2].equals("1");
            left = Long.parseLong(f[3]);
        } catch (NumberFormatException e) { tries = 0; open = false; left = 0; }
    }

    String text(long now) { return boot + " " + tries + " " + (open ? 1 : 0) + " " + left + " " + now; }

    /** our screen came in front. {@code on}: a home of the TV's own is turned on. OPEN: open it now ({@link #opened} first) */
    Do front(boolean on, long now) {
        boolean stood = on && stands(now);
        open = false;
        left = 0;
        if (!on) { tries = 0; return Do.STAY; }
        return stood ? Do.GONE : tries < TRIES ? Do.OPEN : Do.STAY;
    }

    /** the TV's own home is being opened, by itself or by a press */
    void opened(boolean person) { if (!person) tries++; open = true; left = 0; }

    /** the person opened something else from our screen: what covers it is not the TV's home */
    void other() { open = false; left = 0; }

    /** our screen is covered; a TV that only went to sleep ({@code awake} false) says nothing about its home */
    void covered(boolean awake, long now) { if (open && awake && left == 0) left = Math.max(1, now); }

    boolean stands(long now) { return open && left > 0 && now - left >= STAYS_MS; }

    /** it is on and was tried enough: the page says so */
    boolean shut(boolean on) { return on && tries >= TRIES; }
}
