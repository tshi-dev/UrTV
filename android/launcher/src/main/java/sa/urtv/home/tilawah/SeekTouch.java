package sa.urtv.home.tilawah;

/**
 * A finger or a mouse on the Player's bar: where in the surah it points. Plain Java: tests/PlayerLogicRun.java runs it.
 * The idea of a player that works by touch: Professor-uae (a fork for a car's screen, MIT).
 */
final class SeekTouch {
    private SeekTouch() { }

    /** 0 (the start) to 1000 (the end); the bar fills from the right in Arabic; a point outside the bar is its nearer end */
    static int per1000(float x, float left, float width, boolean rtl) {
        if (width <= 0) return 0;
        float f = (x - left) / width;
        if (rtl) f = 1f - f;
        return Math.round(Math.max(0f, Math.min(1f, f)) * 1000f);
    }

    /** that place in ms; the very end stays 2 s short of it, so a finger past the bar does not skip to the next surah */
    static int at(int per1000, int durationMs) {
        long at = (long) durationMs * per1000 / 1000;
        return (int) Math.max(0, Math.min(at, durationMs - 2000L));
    }
}
