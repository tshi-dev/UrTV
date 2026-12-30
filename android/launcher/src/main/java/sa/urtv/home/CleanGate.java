package sa.urtv.home;

/**
 * R-1744: who may press on «تنظيف التلفزيون» (no Android in here: tests/TvCleanRun.java). The family's code opens the page for one visit: when it is left (the home, another app, the
 * TV turned off) it is closed again, and what was asked for in that visit is not done in the next.
 */
public final class CleanGate {
    private boolean open;
    private int visit;

    /** the page is no longer seen */
    public void left() { open = false; visit++; }
    /** the number of this visit: kept by what waits for an answer, and shown again to {@link #same} */
    public int visit() { return visit; }
    public boolean same(int v) { return v == visit; }
    /** the right code was typed in visit {@code v} */
    public void opened(int v) { if (same(v)) open = true; }
    /** {@code set}: the family has a code; {@code session}: it was typed for our settings and they were not left since */
    public boolean asks(boolean set, boolean session) { return set && !session && !open; }
}
