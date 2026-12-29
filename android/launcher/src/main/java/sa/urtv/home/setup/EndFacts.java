package sa.urtv.home.setup;

/**
 * R-1001: what the setup's end page says of the home and the add-on, from what is true at this look. On Android 8 and 9 (and on a Google TV) Android goes on naming the TV's own home
 * after a passed trial, and the add-on is what brings ours on the Home key: there ours is the home while the add-on runs. No Android in here (tests/EndFactsRun.java).
 */
final class EndFacts {
    /** the add-on counts as stopped only after this many looks in a row without it: a screen reader's test, an update or a slow TV takes it away for a moment */
    static final int PATIENCE = 10;

    /** named: Android itself opens ours for Home; wanted: the person's home is ours and its trial passed; bound: the add-on runs now; on: it stands in the TV's list of services that are on */
    final boolean named, wanted, bound, extras, on;
    /** R-1445: this TV may take Home back at its next start, and the add-on that holds it there is not on (SetupHook.watchOpen) */
    private boolean open;
    EndFacts open(boolean yes) { open = yes; return this; }
    /** how many of the TV's apps are off because of us */
    final int off;

    EndFacts(boolean named, boolean wanted, boolean bound, boolean extras, boolean on, int off) {
        this.named = named; this.wanted = wanted; this.bound = bound; this.extras = extras; this.on = on; this.off = off;
    }

    /** the looks in a row without the add-on, this one counted */
    int missed(int before) { return bound || !extras ? 0 : before + 1; }

    /** Home opens ours. {@code missed}: see {@link #missed} */
    boolean ours(int missed) { return named || wanted && (bound || extras && on && missed < PATIENCE); }

    /** R-1445: the home step is done today and not safe yet: the page says so and offers the add-on */
    boolean left() { return left(open, named, wanted); }

    /** R-1385: the one rule, for the page when it is built and for its look once a second. Home is meant to be ours, or is: whether the add-on ran a moment ago is not asked (that is what is left to do) */
    static boolean left(boolean open, boolean named, boolean wanted) { return open && (named || wanted); }

    /** looks in a row that say something else than the page ({@code page}: how it was built), this one counted; at {@link #TWICE} the page is built again, so one odd look moves nothing */
    int other(boolean page, int before) { return left() == page ? 0 : before + 1; }
    static final int TWICE = 2;

    /** the add-on should run and does not: it is on and stays away, or Home needs it and it is not on. Installed, not on and not needed is no fault */
    boolean stopped(int missed) { return extras && !bound && missed >= PATIENCE && (on || wanted && !named); }
}
