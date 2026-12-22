package sa.urtv.screensaver;

/**
 * 4.4 (the emulator matrix, the TV's font at 1.3): «ابدأ بـ» is one page with no scrolling, and with a large font its last lines fell off the screen. When
 * the page is taller than the screen its pictures give way first, then its words, never under the size they have at the normal font; a page that fits is
 * left as it is. No Android in it (tests/start_fit_test.py).
 */
final class StartFit {
    private StartFit() { }

    /** the tiles' pictures, dp: as drawn, the least before the words give way, and the least at all */
    static final int PIC = 130, PIC_LOW = 84, PIC_LEAST = 56;

    /** the page's height in px with these pictures (dp) and its words at this share of their size */
    interface Page { int height(int pic, float words); }

    /** {the pictures' height in dp, the words' share}: the largest of each with which the page is no taller than the screen */
    static float[] fit(int screenH, float fontScale, Page page) {
        float least = fontScale > 1f ? 1f / fontScale : 1f;
        for (int pic = PIC; pic >= PIC_LOW; pic -= 2) if (page.height(pic, 1f) <= screenH) return new float[] {pic, 1f};
        for (float w = 0.95f; w > least; w -= 0.05f) if (page.height(PIC_LOW, w) <= screenH) return new float[] {PIC_LOW, w};
        for (int pic = PIC_LOW; pic > PIC_LEAST; pic -= 2) if (page.height(pic, least) <= screenH) return new float[] {pic, least};
        page.height(PIC_LEAST, least);   // the last one asked is the one that stays
        return new float[] {PIC_LEAST, least};
    }
}
