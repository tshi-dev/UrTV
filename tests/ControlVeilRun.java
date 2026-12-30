package sa.urtv.home;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** For tests/tv770_small_test.py, R-1775: the words of the control centre's second page over made and real photos, measured on the photo itself at 1920 x 1080. One line per photo and look. */
public final class ControlVeilRun {
    static final int W = 1920, H = 1080;

    /** args: the words' part in px of 1920 x 1080 (left top right bottom), then real photos */
    public static void main(String[] a) throws Exception {
        int[] box = new int[4];
        for (int i = 0; i < 4; i++) box[i] = Integer.parseInt(a[i]);
        for (String name : new String[] {"white", "black", "lightSky", "darkNight", "rock", "stripes"}) one(name, made(name), box);
        for (int i = 4; i < a.length; i++) {
            BufferedImage in = ImageIO.read(new File(a[i])), full = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = full.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(in, 0, 0, W, H, null);
            one(new File(a[i]).getName(), full.getRGB(0, 0, W, H, null, 0, W), box);
        }
    }

    static int[] made(String name) {
        int[] px = new int[W * H];
        java.util.Random r = new java.util.Random(7);
        for (int y = 0; y < H; y += 6) for (int x = 0; x < W; x += 6) {   // grains of 6 px, as small stones and leaves are
            int v;
            switch (name) {
                case "white": v = 255; break;
                case "black": v = 0; break;
                case "lightSky": v = 225 + r.nextInt(20); break;
                case "darkNight": v = 14 + r.nextInt(16); break;
                case "rock": v = y < 380 ? 215 : 120 + r.nextInt(70); break;   // a bright sky over a rock, the edge behind the words
                default: v = x / 240 % 2 == 0 ? 240 : 20;
            }
            for (int j = y; j < Math.min(H, y + 6); j++) for (int i = x; i < x + 6; i++) px[j * W + i] = 0xFF000000 | v << 16 | v << 8 | v;
        }
        return px;
    }

    static void one(String name, int[] px, int[] b) {
        int s = ControlVeil.SMALLER, w = (b[2] - b[0]) / s, h = (b[3] - b[1]) / s;
        int[] small = new int[w * h];   // as Android draws a picture smaller: the mean of the four points nearest to each place
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int at = (b[1] + y * s + s / 2 - 1) * W + b[0] + x * s + s / 2 - 1, r = 0, g = 0, u = 0;
            for (int p : new int[] {px[at], px[at + 1], px[at + W], px[at + W + 1]}) { r += p >> 16 & 255; g += p >> 8 & 255; u += p & 255; }
            small[y * w + x] = 0xFF000000 | r / 4 << 16 | g / 4 << 8 | u / 4;
        }
        for (String k : GlassStyle.LOOKS) for (int light = 0; light < 2; light++) {
            GlassStyle.Look l = GlassStyle.of(k, light == 1);
            float veil = ControlVeil.need(l, small, w, h);
            System.out.println(name + "\t" + k + (light == 1 ? "-light" : "-dark") + "\t" + veil + "\t" + least(l, px, b, veil) + "\t" + least(l, px, b, 0.45f));
        }
    }

    /** the least contrast of either line over the photo itself, a letter's own neighbourhood (12 px) at a time */
    static double least(GlassStyle.Look l, int[] px, int[] b, float veil) {
        double out = 21;
        for (int y = b[1]; y + 12 <= b[3]; y += 6) for (int x = b[0]; x + 12 <= b[2]; x += 6) {
            int r = 0, g = 0, u = 0;
            for (int j = y; j < y + 12; j++) for (int i = x; i < x + 12; i++) { int p = px[j * W + i]; r += p >> 16 & 255; g += p >> 8 & 255; u += p & 255; }
            out = Math.min(out, ControlVeil.worst(l, veil, 0xFF000000 | r / 144 << 16 | g / 144 << 8 | u / 144));
        }
        return Math.round(out * 100) / 100.0;
    }
}
