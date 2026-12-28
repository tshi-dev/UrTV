package sa.urtv.home;

/**
 * R-1144: the quiet shade over the photo behind «الملعب»'s cards (SportGlass), as a small picture this class counts out (no Android, tests/football_test.py): {@link #WIDE} wide and as high as
 * the page, laid side by side. As a gradient of the graphics chip (four stops, dithered) with the cards' blocks over it, it ended a whole fake TV (Android 13, 1 GB) at the first picture; nothing
 * is asked of the chip now but to show a picture. A fine grain hides the steps, as the chip's dither did.
 */
final class SportShade {
    static final int WIDE = 32;
    /** how dark, from the top down: 0x6B falling to 0x1F at 45 %, the same to 76 %, then to nothing at the foot */
    static final int TOP = 0x6B, MIDDLE = 0x1F;
    static final float FALLEN = 0.45f, FROM = 0.76f;

    private SportShade() { }

    /** the shade's strength at a height, 0 the top, 1 the foot; 0 to 255 */
    static float alpha(float t) { return t < FALLEN ? TOP + (MIDDLE - TOP) * t / FALLEN : t < FROM ? MIDDLE : MIDDLE * (1 - t) / (1 - FROM); }

    /** {@code rgb}: the shade's colour, without its alpha */
    static int[] picture(int high, int rgb) {
        int[] px = new int[WIDE * high];
        for (int y = 0; y < high; y++) {
            float a = alpha((y + 0.5f) / high);
            for (int x = 0; x < WIDE; x++) px[y * WIDE + x] = (int) (a + grain(x & 7, y & 7)) << 24 | rgb & 0xFFFFFF;
        }
        return px;
    }

    /** an even order of 64 steps in each 8 x 8 square, above 0 and under 1 */
    static float grain(int x, int y) {
        int v = 0;
        for (int bit = 0; bit < 3; bit++) v |= ((x ^ y) >> bit & 1) << (5 - 2 * bit) | (y >> bit & 1) << (4 - 2 * bit);
        return (v + 0.5f) / 64;
    }
}
