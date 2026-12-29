package sa.urtv.home;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** tests/liquid_glass_test.py: the cards' glass (LiquidGlass) made from real photos and plain ones, at the football page's own boxes. Each line: photo level = the worst contrast of white, of the page's warm white, of the quiet words, and of white on a lit row. */
public final class LiquidGlassRun {
    static final int INK = 0xFFFFFFFF, WARM = 0xFFFBF7EF, QUIET = 0xE6FFFFFF, ROW = 0x21FFFFFF;
    /** the matches page's three cards, a home's small card, a side card; px of 1920 x 1080 */
    static final float[][] BOXES = {{122, 176, 1216, 716, 36}, {1240, 176, 1798, 316, 36}, {1240, 340, 1798, 716, 36}, {200, 700, 640, 840, 24}, {1500, 60, 1880, 420, 32}, {0, 0, 1920, 200, 24}};

    public static void main(String[] a) throws Exception {
        if (a[0].equals("paint")) { paint(a[1], a[2]); return; }
        if (a[0].equals("time")) { time(a[1]); return; }
        if (a[0].equals("home")) { home(a); return; }
        for (int level = 0; level < 3; level++) {
            for (String f : a) if (new File(f).isFile()) say(new File(f).getName(), read(f), level);
            for (Object[] p : plain()) say((String) p[0], (int[]) p[1], level);
            for (int under : new int[] {0xFF000000, 0xFFFFFFFF}) one("block-" + (under == 0xFF000000 ? "black" : "white"), level, new int[] {GlassStyle.over(GlassStyle.CARD_BLOCKS[level], under)});
        }
    }

    static Object[][] plain() {
        java.util.Random r = new java.util.Random(7);
        int n = LiquidGlass.W * LiquidGlass.H;
        int[] snow = new int[n], sky = new int[n], white = new int[n], black = new int[n], noise = new int[n], half = new int[n], sun = new int[n];
        for (int i = 0; i < n; i++) {
            int x = i % LiquidGlass.W, y = i / LiquidGlass.W, v = 236 + r.nextInt(20);
            snow[i] = 0xFF000000 | v << 16 | v << 8 | Math.min(255, v + 4);
            int s = 255 * y / LiquidGlass.H;
            sky[i] = 0xFF000000 | (110 + s / 2) << 16 | (170 + s / 4) << 8 | 245;
            white[i] = 0xFFFFFFFF;
            black[i] = 0xFF000000;
            noise[i] = 0xFF000000 | r.nextInt(0x1000000);
            half[i] = x / 40 % 2 == 0 ? 0xFFFFFFFF : 0xFF101010;
            sun[i] = 0xFFF2C200;
        }
        return new Object[][] {{"snow", snow}, {"sky", sky}, {"white", white}, {"black", black}, {"noise", noise}, {"stripes", half}, {"yellow", sun}};
    }

    static int[] read(String f) throws Exception {
        BufferedImage in = ImageIO.read(new File(f)), out = new BufferedImage(LiquidGlass.W, LiquidGlass.H, BufferedImage.TYPE_INT_ARGB);
        double k = Math.max(LiquidGlass.W / (double) in.getWidth(), LiquidGlass.H / (double) in.getHeight());
        int w = (int) Math.ceil(in.getWidth() * k), h = (int) Math.ceil(in.getHeight() * k);
        out.createGraphics().drawImage(in.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING), (LiquidGlass.W - w) / 2, (LiquidGlass.H - h) / 2, null);
        return out.getRGB(0, 0, LiquidGlass.W, LiquidGlass.H, null, 0, LiquidGlass.W);
    }

    static void say(String name, int[] px, int level) {
        int[] s = LiquidGlass.sheet(px.clone(), LiquidGlass.W, LiquidGlass.H, level), ground = new int[0];
        for (float[] b : BOXES) {
            int cw = LiquidGlass.size(b[2] - b[0]), ch = LiquidGlass.size(b[3] - b[1]);
            int[] c = LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, b[0], b[1], b[2], b[3], b[4], level, cw, ch);
            int in = 5, at = ground.length, wide = cw - 2 * in, high = ch - 2 * in;   // words stand 20 px in from the edge at the least
            ground = java.util.Arrays.copyOf(ground, at + wide * high);
            for (int y = 0; y < high; y++) System.arraycopy(c, (y + in) * cw + in, ground, at + y * wide, wide);
        }
        one(name, level, ground);
    }

    static void one(String name, int level, int[] ground) {
        double ink = 99, warm = 99, quiet = 99, row = 99;
        for (int g : ground) {
            int lit = GlassStyle.over(ROW, g);
            ink = Math.min(ink, GlassStyle.contrast(INK, g));
            warm = Math.min(warm, GlassStyle.contrast(WARM, g));
            quiet = Math.min(quiet, GlassStyle.contrast(GlassStyle.over(QUIET, g), g));
            row = Math.min(row, GlassStyle.contrast(INK, lit));
        }
        System.out.printf(java.util.Locale.US, "%s %s=%.2f %.2f %.2f %.2f%n", name, GlassStyle.CARD_GLASS[level], ink, warm, quiet, row);
    }

    /**
     * tests/glass_align.test.mjs: home, photo, out, level, the screen's w and h, its density, the cards "l,t,r,b;…" (whole px of that screen, SportChoice.edges), whether the photo is under them (else the cards
     * alone on nothing): the glass as CardGlass draws it there. Says each card's ground as the page is told it (glassGround).
     */
    static void home(String[] a) throws Exception {
        int level = Integer.parseInt(a[3]), w = Integer.parseInt(a[4]), h = Integer.parseInt(a[5]);
        float d = Float.parseFloat(a[6]), to = 1080f / h;
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = b.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (a[8].equals("photo")) { BufferedImage in = ImageIO.read(new File(a[1])); double k = Math.max(w / (double) in.getWidth(), h / (double) in.getHeight()); int pw = (int) Math.ceil(in.getWidth() * k), ph = (int) Math.ceil(in.getHeight() * k); g.drawImage(in, (w - pw) / 2, (h - ph) / 2, pw, ph, null); }
        int[] s = LiquidGlass.sheet(read(a[1]), LiquidGlass.W, LiquidGlass.H, level);
        StringBuilder say = new StringBuilder();
        for (String one : a[7].split(";")) {
            String[] p = one.split(",");
            int l = Integer.parseInt(p[0]), t = Integer.parseInt(p[1]), r = Integer.parseInt(p[2]), z = Integer.parseInt(p[3]);
            int cw = LiquidGlass.size((r - l) * to), ch = LiquidGlass.size((z - t) * to);
            int[] px = LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, l * to, t * to, r * to, z * to, 36, level, cw, ch);
            BufferedImage c = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            c.setRGB(0, 0, cw, ch, px, 0, cw);
            BufferedImage big = new BufferedImage(r - l, z - t, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D q = big.createGraphics();
            q.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            q.drawImage(c, 0, 0, r - l, z - t, null);
            g.setPaint(new java.awt.TexturePaint(big, new java.awt.Rectangle(l, t, r - l, z - t)));
            g.fill(new java.awt.geom.RoundRectangle2D.Float(l, t, r - l, z - t, 72 / to, 72 / to));
            say.append(say.length() == 0 ? "" : ";").append(Math.round(l / d)).append(',').append(Math.round(t / d)).append(',').append(Math.round((r - l) / d)).append(',').append(Math.round((z - t) / d)).append(',');
            for (int y = 0; y < 4; y++) for (int x = 0; x < 8; x++) say.append(String.format("%06x", LiquidGlass.mean(px, cw, ch, x / 8f, y / 4f, (x + 1) / 8f, (y + 1) / 4f) & 0xFFFFFF));
        }
        ImageIO.write(b, "png", new File(a[2]));
        System.out.println(say);
    }

    /** for the eye: the photo with the three cards, in the three levels */
    static void paint(String f, String out) throws Exception {
        for (int level = 0; level < 3; level++) {
            BufferedImage in = ImageIO.read(new File(f)), b = new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = b.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(in, 0, 0, 1920, 1080, null);
            int[] s = LiquidGlass.sheet(read(f), LiquidGlass.W, LiquidGlass.H, level);
            for (int i = 0; i < 3; i++) {
                float[] k = BOXES[i];
                int cw = LiquidGlass.size(k[2] - k[0]), ch = LiquidGlass.size(k[3] - k[1]);
                BufferedImage c = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB);
                c.setRGB(0, 0, cw, ch, LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, k[0], k[1], k[2], k[3], k[4], level, cw, ch), 0, cw);
                g.setClip(new java.awt.geom.RoundRectangle2D.Float(k[0], k[1], k[2] - k[0], k[3] - k[1], 2 * k[4], 2 * k[4]));
                g.drawImage(c, (int) k[0], (int) k[1], (int) (k[2] - k[0]), (int) (k[3] - k[1]), null);
                g.setClip(null);
            }
            ImageIO.write(b, "png", new File(out + "-" + GlassStyle.CARD_GLASS[level] + ".png"));
        }
    }

    /** how long a photo's glass takes here, and what it holds: the sheet and the three cards of the matches */
    static void time(String f) throws Exception {
        int[] px = read(f);
        long best = Long.MAX_VALUE, first = 0;
        int held = 0;
        for (int n = 0; n < 12; n++) {
            long t = System.nanoTime();
            int[] s = LiquidGlass.sheet(px.clone(), LiquidGlass.W, LiquidGlass.H, 2);
            held = 0;
            for (int i = 0; i < 3; i++) { float[] k = BOXES[i]; held += LiquidGlass.card(s, LiquidGlass.W, LiquidGlass.H, k[0], k[1], k[2], k[3], k[4], 2, LiquidGlass.size(k[2] - k[0]), LiquidGlass.size(k[3] - k[1])).length * 4; }
            t = System.nanoTime() - t;
            if (n == 0) first = t;
            best = Math.min(best, t);
        }
        System.out.printf(java.util.Locale.US, "first=%.1f ms best=%.1f ms held=%d%n", first / 1e6, best / 1e6, held);
    }
}
