package sa.urtv.home;

/** The tone of the soft glass (SoftGlass, R-1110): what is left of the photo behind it, so that every word on it reads. No Android in here: tests/SoftToneRun.java runs it. */
final class SoftTone {
    private SoftTone() {}

    /** the words on it: the page's inks (src/sports.js, #fs) */
    static final int INK = 0xFFFBF7EF, QUIET = 0xC7FBF7EF, INK_LIGHT = 0xFF1B1D21, QUIET_LIGHT = 0xFF4B4E54;
    /** the light on it from the top corner to the bottom, and the row of the own team over that */
    static final float LIGHT_TOP = 0.20f, LIGHT_MID = 0.08f, LIGHT_END = 0.14f, ROW = 0.13f;
    /** with no picture */
    static final int BLOCK = 0xE61E1D21, BLOCK_LIGHT = 0xEBF7F6F4;

    static int white(float a) { return Math.round(a * 255) << 24 | 0xFFFFFF; }

    /** the blurred photo as the glass shows it: its colours a little fuller, then darker (or lighter) by as much as its brightest (darkest) point needs */
    static int[] tone(int[] px, boolean light) {
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) out[i] = fuller(px[i], light ? 1.3f : 1.55f);
        int hard = 0;   // the point where the words read worst: the brightest under light words, the darkest under dark ones
        for (int i = 1; i < out.length; i++) if (lum(out[i]) > lum(out[hard]) != light && out[i] != out[hard]) hard = i;
        float k = strength(out.length == 0 ? 0 : out[hard], light);
        for (int i = 0; i < out.length; i++) out[i] = under(out[i], k, light);
        return out;
    }

    /** how much of the photo is left: 0.56 of its light at the most (0.38 in the light look), down until the quiet words read over its hardest point, on the lit row too */
    static float strength(int hard, boolean light) {
        int most = light ? 38 : 56;
        for (int k = most; k > 4; k -= 2) if (reads(under(hard, k / 100f, light), light)) return k / 100f;
        return 0.04f;
    }

    static boolean reads(int ground, boolean light) {
        int top = GlassStyle.over(white(LIGHT_TOP), ground), end = GlassStyle.over(white(LIGHT_END), ground), mid = GlassStyle.over(white(LIGHT_MID), ground);
        int row = light ? GlassStyle.over(0x1A14161A, mid) : GlassStyle.over(white(ROW), end);
        int quiet = light ? QUIET_LIGHT : QUIET, ink = light ? INK_LIGHT : INK;
        for (int g : new int[] {top, mid, end}) if (GlassStyle.contrast(GlassStyle.over(quiet, g), g) < GlassStyle.MIN_CONTRAST) return false;
        return GlassStyle.contrast(ink, row) >= GlassStyle.MIN_CONTRAST;
    }

    private static int under(int c, float k, boolean light) { return GlassStyle.over(Math.round((1 - k) * 255) << 24 | (light ? 0xFFFFFF : 0x000000), c); }

    private static int fuller(int c, float s) {
        float r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, l = 0.213f * r + 0.715f * g + 0.072f * b;
        return 0xFF000000 | in(l + (r - l) * s) << 16 | in(l + (g - l) * s) << 8 | in(l + (b - l) * s);
    }

    private static int in(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    private static double lum(int c) { return GlassStyle.contrast(c, 0xFF000000); }
}
