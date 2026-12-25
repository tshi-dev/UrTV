package sa.urtv.home;

/**
 * 4.4: «الوضع الخفيف» never turns itself on. A TV that looks weak is offered it with one small message on the home's own bar («شغّله» / «مو الحين»):
 * at most MAX times ever, never again after an answer (here or in the screensaver's settings), never over the adhan, our recitation or anything that plays,
 * and it never takes the focus. No Android in here (tests/LiteOfferRun.java); LiteOfferStore reads the TV and keeps the count.
 */
final class LiteOffer {
    private LiteOffer() { }

    /** shown this many times at most, the second one GAP after the first */
    static final int MAX = 2;
    static final long GAP = 3 * 86_400_000L;
    /** a graphics chip that knows nothing newer than OpenGL ES 2.0 (Mali-400, 450 and 470, and their age) */
    static final int GLES3 = 0x30000;

    /** does this TV look weak: little memory or few cores (Ram.found is LOW), a slow processor (CpuClass), an old graphics chip ({@code gles}: 0 = not known), or its own signs (LiteAuto) */
    static boolean weak(boolean foundLow, boolean slowCpu, int gles, boolean signs) { return foundLow || slowCpu || gles > 0 && gles < GLES3 || signs; }

    /** is it due: the row is on «تلقائي», the TV is not light already, it looks weak, nobody answered, and it may still be shown */
    static boolean due(String lite, boolean lightNow, boolean weak, boolean answered, int shown, long shownAt, long now) {
        if (!"auto".equals(lite) || lightNow || !weak || answered || shown >= MAX) return false;
        return shown <= 0 || now - shownAt >= GAP || now < shownAt;   // the clock went back: the count still holds
    }
}
