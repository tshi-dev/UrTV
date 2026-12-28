package sa.urtv.home;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

/** For tests/tvos_plan_test.py: «tvOS»'s numbers and the shade behind its words (TvosPlan), one line each. a[0]: the 16 scenes, small, one under the other. */
public final class TvosPlanRun {
    private static final int W = 240, H = 135;

    /** what a card can have on the photo, in the page's own places, mirrored in English: a label, the strong line (short, and as wide as the place), the line under it, five columns */
    private static TvosPlan.Line[] words(boolean rtl, boolean wide) {
        float[][] b = {{0, 322, 180, 352, 0.88f}, {0, 368, wide ? 1000 : 440, 450, 1f}, {0, 476, wide ? 620 : 320, 504, 0.86f}, {0, 542, wide ? 1000 : 456, 566, 0.8f}, {0, 574, wide ? 1000 : 456, 606, 0.9f}};
        TvosPlan.Line[] out = new TvosPlan.Line[b.length + 2];
        for (int i = 0; i < b.length; i++) out[i] = line(b[i][0] + TvosPlan.SIDE, b[i][1], b[i][2] + TvosPlan.SIDE, b[i][3], b[i][4], TvosPlan.WORDS_ASK, rtl);
        out[b.length] = line(1920 - TvosPlan.SIDE - 80, 78, 1920 - TvosPlan.SIDE, 106, 1f, TvosPlan.WORDS_ASK, rtl);   // the clock
        int[] d = TvosPlan.dots(3, 0, rtl)[0];
        out[b.length + 1] = new TvosPlan.Line(d[0], TvosPlan.DOTS_TOP, d[0] + d[1], TvosPlan.DOTS_TOP + TvosPlan.DOT, 1f, TvosPlan.MARK_ASK);
        return out;
    }

    private static TvosPlan.Line line(float l, float t, float r, float b, float white, float ask, boolean rtl) { return rtl ? new TvosPlan.Line(1920 - r, t, 1920 - l, b, white, ask) : new TvosPlan.Line(l, t, r, b, white, ask); }

    /** the contrast of a line on the finished picture: what 95 of 100 of its pixels have at least */
    private static float least(int[] px, TvosPlan.Line n) {
        int x0 = (int) (n.l * W / 1920), x1 = Math.max(x0 + 1, (int) Math.ceil(n.r * W / 1920)), y0 = (int) (n.t * H / 1080), y1 = Math.max(y0 + 1, (int) Math.ceil(n.b * H / 1080)), c = 0;
        float[] all = new float[(x1 - x0) * (y1 - y0)];
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) all[c++] = TvosPlan.reads(px[y * W + x], n.white);
        java.util.Arrays.sort(all);
        return all[c / 20];
    }

    private static void shade(String name, int[] photo, boolean rtl, boolean wide) {
        int[] seen = TvosPlan.shaded(photo, W, H, rtl), done = seen.clone();
        TvosPlan.Line[] lines = words(rtl, wide);
        byte[] p = TvosPlan.patches(seen, W, H, lines);
        long sum = 0;
        float before = 99, after = 99, step = 0;
        if (p != null) for (int i = 0; i < p.length; i++) { done[i] = TvosPlan.mix(seen[i], TvosPlan.TINT, (p[i] & 255) / 255f); sum += p[i] & 255; if (i % W > 0) step = Math.max(step, Math.abs((p[i] & 255) - (p[i - 1] & 255))); if (i >= W) step = Math.max(step, Math.abs((p[i] & 255) - (p[i - W] & 255))); }
        int spots = 0;   // places where the dark grows again on its way from the start side, or in the middle of its way down
        if (p != null) for (int y = 0; y < H; y++) for (int x = 1; x < W; x++) if (((p[y * W + x] & 255) - (p[y * W + x - 1] & 255)) * (rtl ? -1 : 1) > 0) spots++;
        if (p != null) for (int x = 0; x < W; x++) { int low = 255, high = 0; for (int y = 0; y < H; y++) { int v = p[y * W + x] & 255; if (v < low) { low = v; high = v; } high = Math.max(high, v); if (high > low + 1 && v < high - 1) spots++; } }   // (one step of 255 is rounding)
        for (TvosPlan.Line n : lines) { float want = n.ask == TvosPlan.MARK_ASK ? 1.5f : 1f; before = Math.min(before, least(seen, n) * want); after = Math.min(after, least(done, n) * want); }   // a mark needs 3 where words need 4.5
        System.out.println(String.format(Locale.ROOT, "shade\t%s\t%d\t%d\t%.2f\t%.2f\t%.3f\t%.0f\t%d", name, rtl ? 1 : 0, wide ? 1 : 0, before, after, sum / 255f / (W * H), step, spots));
    }

    public static void main(String[] a) throws Exception {
        String[] names = a[1].split(",");
        int[] fine = {0x102030, 0xFFFFFF, 0x102030, 0x102030, 0x102030, 0x102030, 0x102030, 0x102030}, best = TvosPlan.brightest(fine, 4, 2);
        System.out.println(String.format(Locale.ROOT, "bright\t%06x\t%06x", best[0], best[1]));
        BufferedImage all = javax.imageio.ImageIO.read(new File(a[0]));
        for (int i = 0; i < names.length; i++) {
            int[] px = all.getRGB(0, i * H, W, H, null, 0, W);
            for (int k = 0; k < 4; k++) shade(names[i], px, k % 2 == 1, k > 1);
        }
        for (int g : new int[] {0, 60, 110, 160, 200, 230, 255}) {
            int[] px = new int[W * H];
            java.util.Arrays.fill(px, g * 0x010101);
            for (int k = 0; k < 4; k++) shade("grey" + g, px, k % 2 == 1, k > 1);
            float[] box = {TvosPlan.SIDE, TvosPlan.TOP, TvosPlan.SIDE + 264, TvosPlan.TOP + TvosPlan.BAR};   // the temperature's glass
            float u = TvosPlan.under(px, W, H, box, TvosPlan.fill(TvosPlan.PILL, false), 0.8f, TvosPlan.WORDS_ASK);
            int on = TvosPlan.mix(TvosPlan.mix(g * 0x010101, TvosPlan.TINT, u), 0xFFFFFF, (TvosPlan.fill(TvosPlan.PILL, false) >>> 24) / 255f);
            for (int l = 0; l < 2; l++) {   // R-1024: the large card with the focus, in the dark and in the light look: the page's white words on the glass that comes under them
                float[] card = {TvosPlan.SIDE - 32, TvosPlan.CARD_TOP - 22, TvosPlan.SIDE + 660, TvosPlan.CARD_TOP + 312};
                boolean light = TvosPlan.light(TvosPlan.CARD, l == 1);
                int fill = TvosPlan.fill(TvosPlan.CARD, light);
                float w = light ? 0f : TvosPlan.under(px, W, H, card, fill, 0.86f, TvosPlan.WORDS_ASK);
                System.out.println(String.format(Locale.ROOT, "held\t%d\t%d\t%.2f", g, l, TvosPlan.reads(TvosPlan.mix(TvosPlan.mix(g * 0x010101, TvosPlan.TINT, w), 0xFFFFFF, (fill >>> 24) / 255f), 0.8f)));
            }
            System.out.println(String.format(Locale.ROOT, "pill\t%d\t%.2f\t%.2f", g, u, TvosPlan.reads(on, 0.8f)));
        }
        for (int n = 1; n <= 3; n++) for (int at = 0; at < n; at++) for (int rtl = 0; rtl < 2; rtl++) {
            StringBuilder b = new StringBuilder("dots\t" + n + "\t" + at + "\t" + rtl);
            for (int[] d : TvosPlan.dots(n, at, rtl == 1)) b.append('\t').append(d[0]).append(',').append(d[1]);
            System.out.println(b);
        }
        for (int n = 0; n <= 12; n++) { StringBuilder b = new StringBuilder("few\t" + n); for (int at = 0; at < Math.max(1, n); at++) { int[] f = TvosPlan.few(n, at); b.append('\t').append(f[0]).append(',').append(f[1]); } System.out.println(b); }
        for (int m = 0; m < 32; m++) System.out.println("turns\t" + m + "\t" + TvosPlan.turns((m & 1) != 0 ? 3 : 1, (m & 2) != 0, (m & 4) != 0, (m & 8) != 0, (m & 16) != 0 ? TvosPlan.TURN_MS : TvosPlan.TURN_MS - 1));
        System.out.println("numbers\t" + TvosPlan.SIDE + "\t" + TvosPlan.TILE_W + "\t" + TvosPlan.TILE_H + "\t" + TvosPlan.TILE_GAP + "\t" + TvosPlan.TILES + "\t" + TvosPlan.TRAY_X + "\t" + TvosPlan.TRAY_TOP + "\t" + TvosPlan.TRAY_H + "\t" + TvosPlan.TRAY_BOTTOM
                + "\t" + TvosPlan.ROW2_TOP + "\t" + TvosPlan.CARD_TOP + "\t" + TvosPlan.CARD_H + "\t" + TvosPlan.DOTS_TOP + "\t" + TvosPlan.TURN_MS + "\t" + Math.round(TvosPlan.TILE_W * TvosPlan.FOCUS));
    }
}
