package sa.urtv.home;

/**
 * R-1770: the home's window made new (ScreenTold, R-1725) without the person seeing it: the picture that stands on the TV is held in a window of its own, the home's window is taken out and put in
 * again under it with the same screen in it (nothing is built again, the focus stays), and the picture goes when the new window has really drawn. A window's first drawing proves nothing: Android lets
 * a window that believes in a dark screen draw that one (it is the very picture that stood still). So the second one counts, and the window's own word. Not proven in time, or it could not be done: the
 * old way (window out and in, home built again), and from then on only the old way in this process. No Android in here: tests/CalmAnewRun.java.
 */
final class CalmAnew {
    interface Win {
        /** the window still believes in a dark screen */
        boolean blind();
        /** the keys go to our window: no page, menu or box of ours stands over it */
        boolean alone();
        /** ask for the picture that stands on the TV; the answer comes to {@link #copied} */
        void copy();
        /** the picture in a window over ours; its first drawing comes to {@link #covered}. False: it was refused */
        boolean cover();
        /** the picture goes: softly, or at once */
        void uncover(boolean softly);
        /** our window out and in again; its drawings come to {@link #drew}. False: it never went out */
        boolean swap();
        /** one more drawing, please */
        void redraw();
        /** the old way */
        void old();
        /** {@link #tick} in so many ms, instead of any tick before */
        void wake(long ms);
    }

    /** the longest wait for the picture, for its window, and for the new window's proof (a weak TV sends all its pictures to the screen again); how long a window that drew needs to stand on the TV */
    static final long COPY_MS = 400, COVER_MS = 600, PROOF_MS = 2_500, SHOWN_MS = 120;
    private static final int IDLE = 0, COPY = 1, COVER = 2, SWAPPED = 3, LIVE = 4;

    private final Win w;
    private int step = IDLE, drawings;
    /** the calm way did not work once: this TV gets the old one, as long as this process lives */
    private boolean failed;

    CalmAnew(Win w) { this.w = w; }

    boolean on() { return step != IDLE; }

    /** the picture is waited for (R-1788: one that comes later is nobody's) */
    boolean copying() { return step == COPY; }

    /** false: the old way is the caller's to take. {@code alone}: the keys go to our window, so no page of ours stands over it (it would end with it) */
    boolean begin(boolean alone) {
        if (failed || !alone || on()) return false;
        step = COPY;
        w.wake(COPY_MS);
        w.copy();
        return true;
    }

    void copied(boolean picture) {
        if (step != COPY) return;   // too late, or the person left
        if (!picture || !w.cover()) { swap(); return; }   // without it: a short black, still the same screen after it
        step = COVER;
        w.wake(COVER_MS);
    }

    void covered() { if (step == COVER) w.wake(SHOWN_MS); }

    void tick() {
        if (step == COPY || step == COVER) swap();
        else if (step == SWAPPED) fail();
        else if (step == LIVE) { if (w.blind()) fail(); else { step = IDLE; w.uncover(true); } }
    }

    private void swap() {
        if (!w.blind()) { step = IDLE; w.uncover(true); return; }   // Android's word came after all
        if (!w.alone()) { step = IDLE; w.uncover(false); w.old(); return; }   // R-1787: a menu was opened meanwhile (OK still works): it hangs on the window and would go with it, its button dead. This TV did nothing wrong
        step = SWAPPED;
        drawings = 0;
        w.wake(PROOF_MS);
        if (!w.swap()) fail();
    }

    void drew() {
        if (step != SWAPPED) return;
        if (++drawings < 2) { w.redraw(); return; }
        if (w.blind()) { fail(); return; }
        step = LIVE;
        w.wake(SHOWN_MS);
    }

    private void fail() { step = IDLE; failed = true; w.uncover(false); w.old(); }

    /** the home is left. True: it was cut off, so the next visit looks at once; the window was new but not proven: then the old way */
    boolean left() {
        if (!on()) return false;
        if (step == SWAPPED) failed = true;
        step = IDLE;
        w.uncover(false);
        return true;
    }
}
