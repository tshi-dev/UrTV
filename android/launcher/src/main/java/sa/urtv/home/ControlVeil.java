package sa.urtv.home;

/**
 * R-1775 «مركز التحكم», the second page: the names under the round buttons stand on the photo itself, not on a block. This says how strong the page's own veil has to
 * be behind them, from the photo that is there, so that the name and the line under it read at {@link GlassStyle#MIN_CONTRAST} or more. A photo
 * that is dark there keeps the veil it had. Plain Java (tests/ControlVeilRun.java).
 */
final class ControlVeil {
    private ControlVeil() { }

    /** the veil the page has there anyway */
    static final float LEAST = 0.5f, MOST = 0.94f;
    /** the part of the page behind the words is looked at in a picture of a quarter of the size; it takes some of the photo's points and not all: this much more on both sides */
    static final int SMALLER = 4;
    static final float SPOTS = 0.04f;

    /** the name's ink while its button has no focus: the look's words, a little quieter */
    static int quiet(GlassStyle.Look l) { return l.text & 0x00FFFFFF | 0xE0000000; }

    /** the veil for words over this small picture ({@code px}, w x h) of what is behind them: a letter's own neighbourhood (3 x 3 of it) at a time, so one bright speck does not darken the page */
    static float need(GlassStyle.Look l, int[] px, int w, int h) {
        if (w < 3 || h < 3) return need(l, 0xFFFFFFFF, 0xFF000000);
        int[] near = new int[(w - 2) * (h - 2)];
        for (int y = 0, i = 0; y < h - 2; y++) for (int x = 0; x < w - 2; x++) {
            int r = 0, g = 0, b = 0;
            for (int k = 0; k < 9; k++) { int p = px[(y + k / 3) * w + x + k % 3]; r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255; }
            near[i++] = 0xFF000000 | r / 9 << 16 | g / 9 << 8 | b / 9;
        }
        int[] b = GlassStyle.bounds(near);
        int more = Math.round(SPOTS * 255) << 24;
        return need(l, GlassStyle.over(more | 0xFFFFFF, b[0]), GlassStyle.over(more, b[1]));
    }

    /** …for words over everything between these two colours */
    static float need(GlassStyle.Look l, int hi, int lo) {
        for (int a = Math.round(LEAST * 100); a < Math.round(MOST * 100); a++)
            if (Math.min(worst(l, a / 100f, hi), worst(l, a / 100f, lo)) >= GlassStyle.MIN_CONTRAST) return a / 100f;
        return MOST;
    }

    /** the harder to read of the two lines, over this colour of the photo under this veil */
    static double worst(GlassStyle.Look l, float veil, int photo) {
        int ground = GlassStyle.over(GlassStyle.scrimColor(l, veil), photo);
        return Math.min(GlassStyle.contrast(GlassStyle.over(quiet(l), ground), ground), GlassStyle.contrast(l.sub, ground));
    }
}
