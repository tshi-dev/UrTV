package sa.urtv.home;

/** R-1725 (ScreenTold): when the home's window is made new because it believes in a dark screen. No Android in it (tests/BlindRun.java). */
final class BlindRule {
    private BlindRule() { }

    /** the first look after a return or a key, and the second one that has to agree: Android's word may only be a little late */
    static final long LOOK_MS = 500, SURE_MS = 400;
    /** never made new again and again, whatever a TV says */
    static final long AGAIN_MS = 60_000;

    static boolean blind(boolean believesOff, boolean attached, boolean displayOff, boolean interactive) {
        return believesOff && attached && !displayOff && interactive;
    }

    /** lastAt: when it was made new the last time in this process (elapsedRealtime), 0 for never */
    static boolean anew(boolean first, boolean second, boolean inFront, long now, long lastAt) {
        return first && second && inFront && (lastAt == 0 || now - lastAt >= AGAIN_MS);
    }
}
