package sa.urtv.home;

/**
 * 4.5: how strong the veil over the photo behind a page is (PageGround). The photo is to be seen and every word to be read: the words of the title stand on the photo itself, so the veil is
 * strong over the page's top; everything else stands in a box with a fill of its own, so the veil there is light. Both are as strong as THIS photo needs and no more, worked out from the
 * brightest and the darkest of its strips. Plain numbers: tests/PageVeilRun.java runs it over the photos we ship, a white one and a black one, in every look.
 */
final class PageVeil {
    private PageVeil() { }

    /** the photo in this many strips from the top down */
    static final int STRIPS = 20;
    /** the veil is never lighter: the photo is behind the page and not in front of it */
    static final float LEAST = 0.30f, MOST = 0.95f;
    /** from the strong veil to the light one, a share of the height */
    static final float EASE = 0.12f;

    static final int GOLD_DARK = 0xFFEBC77F, GOLD_LIGHT = 0xFF7A4600;

    /** {brightest, darkest} of each strip, channel by channel (w x h, ARGB) */
    static int[][] strips(int[] px, int w, int h) {
        int[][] out = new int[STRIPS][];
        for (int s = 0; s < STRIPS; s++) {
            int from = s * h / STRIPS, to = Math.max(from + 1, (s + 1) * h / STRIPS);
            out[s] = GlassStyle.bounds(java.util.Arrays.copyOfRange(px, from * w, to * w));
        }
        return out;
    }

    /** a photo of which only its brightest and darkest are known */
    static int[][] one(int hi, int lo) {
        int[][] out = new int[STRIPS][];
        java.util.Arrays.fill(out, new int[] {hi, lo});
        return out;
    }

    /** the brightest and the darkest from the top down to {@code until} (a share of the height) */
    static int[] bounds(int[][] strips, float until) {
        int n = Math.max(1, Math.min(STRIPS, (int) Math.ceil(until * STRIPS)));
        int[] px = new int[2 * n];
        for (int i = 0; i < n; i++) { px[2 * i] = strips[i][0]; px[2 * i + 1] = strips[i][1]; }
        return GlassStyle.bounds(px);
    }

    /** the veil under words that stand on the photo itself, down to {@code until} */
    static float bare(int[][] strips, float until, GlassStyle.Look l) {
        return least(l, bounds(strips, until + EASE), new int[][] {{0, l.text}, {0, l.sub}});
    }

    /** the veil under the page's boxes, over the whole of it */
    static float boxed(int[][] strips, GlassStyle.Look l) {
        return least(l, bounds(strips, 1f), new int[][] {{box(l), l.text}, {box(l), l.sub}, {raised(l), l.text}, {gilt(l), gold(l)}, {gilt(l), l.text}});
    }

    /** a row or a box at rest: the look's own panel, and over a photo that is seen it hides four fifths of it */
    static int box(GlassStyle.Look l) { return Math.max(l.panel >>> 24, 0xCC) << 24 | l.panel & 0xFFFFFF; }

    /** a box that has something in it, beside those that wait */
    static int raised(GlassStyle.Look l) { return onto(l.light ? 0x1F14161A : 0x1FFFFFFF, box(l)); }

    /** a button inside a box: on the white boxes of the light look only the breath of ink, for another white over them is not seen */
    static int within(GlassStyle.Look l) { return l.light ? 0x1F14161A : raised(l); }

    static int gold(GlassStyle.Look l) { return l.light ? GOLD_LIGHT : GOLD_DARK; }

    /** a box that is done: a breath of gold in it */
    static int gilt(GlassStyle.Look l) { return onto(gold(l) & 0xFFFFFF | 0x24000000, box(l)); }

    /** one see-through colour over another, as one see-through colour */
    static int onto(int top, int under) {
        float a = (top >>> 24) / 255f, b = (under >>> 24) / 255f, all = a + b * (1 - a);
        if (all <= 0) return 0;
        int out = Math.round(all * 255) << 24;
        for (int s = 16; s >= 0; s -= 8) out |= Math.round((((top >> s) & 255) * a + ((under >> s) & 255) * b * (1 - a)) / all) << s;
        return out;
    }

    /** the lightest veil under which each {fill, words} reads at GlassStyle.MIN_CONTRAST over every pixel between the two bounds */
    private static float least(GlassStyle.Look l, int[] hiLo, int[][] pairs) {
        for (int step = Math.round(LEAST * 100); step < Math.round(MOST * 100); step++) if (reads(l, step / 100f, hiLo, pairs)) return Math.min(MOST, step / 100f + 0.02f);
        return MOST;
    }

    /** the contrast over every colour from {@code a} to {@code b}: 1 when the text's own lightness is between them */
    static double between(int text, int a, int b) {
        double top = GlassStyle.contrast(text, 0xFF000000), ca = GlassStyle.contrast(a, 0xFF000000), cb = GlassStyle.contrast(b, 0xFF000000);   // each one's lightness, by its contrast with black
        return (top - ca) * (top - cb) < 0 ? 1 : Math.min(GlassStyle.contrast(text, a), GlassStyle.contrast(text, b));
    }

    private static boolean reads(GlassStyle.Look l, float veil, int[] hiLo, int[][] pairs) {
        int s = GlassStyle.scrimColor(l, veil), hi = GlassStyle.over(s, hiLo[0]), lo = GlassStyle.over(s, hiLo[1]);
        for (int[] p : pairs) if (between(p[1], GlassStyle.over(p[0], hi), GlassStyle.over(p[0], lo)) < GlassStyle.MIN_CONTRAST) return false;
        return true;
    }
}
