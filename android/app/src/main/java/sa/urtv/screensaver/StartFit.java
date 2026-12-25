package sa.urtv.screensaver;

/**
 * 4.4 (the emulator matrix, the TV's font at 1.3): «ابدأ بـ» is one page with no scrolling, and with a large font its last lines fell off the screen. When
 * the page is taller than the screen its words grow a little less, never under the size they have at the normal font; only then its pictures get smaller, and
 * they are always whole (R-980: they gave way first, and lost their top and their foot). A page that fits is left as it is. No Android in it (tests/start_fit_test.py).
 */
final class StartFit {
    private StartFit() { }

    /** the pictures' least height, dp */
    static final int PIC_LEAST = 56;

    /** a whole 16:9 picture as wide as its tile: {@code screenW} and the page's sides in dp, {@code n} tiles with {@code gap} after each */
    static int whole(float screenW, float side, int n, int gap) { return (int) (((screenW - 2 * side) / n - gap) * 9 / 16); }

    /** the page's height in px with these pictures (dp) and its words at this share of their size */
    interface Page { int height(int pic, float words); }

    /** {the pictures' height in dp, the words' share}: the largest of each with which the page is no taller than the screen */
    static float[] fit(int screenH, float fontScale, int whole, Page page) {
        float least = fontScale > 1f ? 1f / fontScale : 1f;
        for (float w = 1f; w > least; w -= 0.05f) if (page.height(whole, w) <= screenH) return new float[] {whole, w};
        for (int pic = whole; pic > PIC_LEAST; pic -= 2) if (page.height(pic, least) <= screenH) return new float[] {pic, least};
        page.height(PIC_LEAST, least);   // the last one asked is the one that stays
        return new float[] {PIC_LEAST, least};
    }
}
