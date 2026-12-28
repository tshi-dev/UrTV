package sa.urtv.home;

/**
 * 4.4: «الوضع الخفيف» never turns itself on. A TV that looks weak is offered it with one small message on the home's own bar («شغّله» / «مو الحين»):
 * at most MAX times ever, never again after an answer (here or in the screensaver's settings), never over the adhan, our recitation or anything that plays,
 * and it takes the focus once, on «مو الحين», only after {@link #STILL} without a key (R-1246: his brother saw it and could not press it). No Android in here (tests/LiteOfferRun.java); LiteOfferStore reads the TV and keeps the count.
 */
final class LiteOffer {
    private LiteOffer() { }

    /** shown this many times at most, the second one GAP after the first */
    static final int MAX = 2;
    static final long GAP = 3 * 86_400_000L;
    /** a graphics chip that knows nothing newer than OpenGL ES 2.0 (Mali-400, 450 and 470, and their age) */
    static final int GLES3 = 0x30000;

    /** nobody pressed a key for this long: the message may take the focus (ms) */
    static final long STILL = 3000;

    /**
     * does this TV need it (R-1246, the owner: a good TV was asked): its own signs (LiteAuto: it ran out of memory or started very slowly, twice in a week) AND weak parts: little memory or few cores
     * (Ram.found is LOW), a slow processor (CpuClass) or an old graphics chip ({@code gles}: 0 = not known). Every «2 GB» TV is LOW by its parts, and most of them run well.
     */
    static boolean weak(boolean foundLow, boolean slowCpu, int gles, boolean signs) { return signs && (foundLow || slowCpu || gles > 0 && gles < GLES3); }

    /** is it due: the row is on «تلقائي», the TV is not light already, it needs it, nobody answered, and it may still be shown */
    static boolean due(String lite, boolean lightNow, boolean weak, boolean answered, int shown, long shownAt, long now) {
        if (!"auto".equals(lite) || lightNow || !weak || answered || shown >= MAX) return false;
        return shown <= 0 || now - shownAt >= GAP || now < shownAt;   // the clock went back: the count still holds
    }
}
