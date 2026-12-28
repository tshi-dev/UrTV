package sa.urtv.home;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** For tests/calm_icon_test.py: CalmIcon on pictures made here and on every face in a[0]. One line each: name, taken (or not), the ground's and the mark's share, the largest colour difference, the ms. */
public final class CalmIconRun {
    interface Draw { void on(Graphics2D g); }

    static void run(String name, int w, int h, Draw d) {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.on(g);
        say(name, b);
    }

    static void say(String name, BufferedImage b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = b.getRGB(0, 0, w, h, null, 0, w), was = px.clone();
        long t = System.nanoTime();
        int[] out = CalmIcon.calm(px, w, h);
        long ms = (System.nanoTime() - t) / 1000000;
        boolean kept = java.util.Arrays.equals(px, was), taken = out != null;
        if (!taken) out = CalmIcon.grey(px, w, h);
        int white = 0, dark = 0, tint = 0, all = 0;
        for (int p : out) {
            if (p >>> 24 < 40) continue;
            all++;
            int r = p >> 16 & 255, g = p >> 8 & 255, bl = p & 255;
            if (g > 200) white++;
            if (g < 80) dark++;
            tint = Math.max(tint, Math.max(r, Math.max(g, bl)) - Math.min(r, Math.min(g, bl)));
        }
        System.out.println(name + "\t" + taken + "\t" + dark / (float) Math.max(1, all) + "\t" + white / (float) Math.max(1, all) + "\t" + tint + "\t" + ms + "\t" + kept + "\t" + (out.length == w * h) + "\t" + Integer.toHexString(out[h / 2 * w + w / 2]));
    }

    public static void main(String[] a) throws Exception {
        run("plain", 320, 180, g -> { g.setColor(new Color(0xE50914)); g.fillRect(0, 0, 320, 180); g.setColor(Color.WHITE); g.fillRect(120, 60, 80, 60); });
        run("dark on light", 320, 180, g -> { g.setColor(Color.WHITE); g.fillRect(0, 0, 320, 180); g.setColor(Color.BLACK); g.fillRect(120, 60, 80, 60); });
        run("gradient", 320, 180, g -> { g.setPaint(new GradientPaint(0, 0, new Color(0x0030A0), 320, 180, new Color(0x10B0D0))); g.fillRect(0, 0, 320, 180); g.setColor(Color.WHITE); g.fillRect(120, 60, 80, 60); });
        run("hole", 320, 180, g -> { g.setColor(Color.WHITE); g.fillRect(0, 0, 320, 180); g.setColor(Color.RED); g.fillRoundRect(90, 40, 140, 100, 30, 30); g.setColor(Color.WHITE); g.fillRect(150, 80, 20, 20); });
        run("bare mark", 200, 200, g -> { g.setColor(new Color(0x20A060)); g.fillOval(60, 60, 80, 80); });
        run("bare plate", 200, 200, g -> { g.setColor(new Color(0x2040C0)); g.fillRoundRect(20, 20, 160, 160, 60, 60); g.setColor(Color.WHITE); g.fillRect(80, 80, 40, 40); });
        run("two colours", 200, 200, g -> { g.setColor(new Color(0x9146FF)); g.fillRect(0, 0, 200, 200); g.setColor(Color.BLACK); g.fillRect(40, 40, 120, 120); g.setColor(Color.WHITE); g.fillRect(70, 70, 60, 60); });
        java.util.Random r = new java.util.Random(4);
        run("scene", 320, 180, g -> { for (int i = 0; i < 900; i++) { g.setColor(new Color(r.nextInt(200), r.nextInt(200), r.nextInt(160))); g.fillOval(r.nextInt(340) - 20, r.nextInt(200) - 20, 60, 60); } });
        run("white on a scene", 320, 180, g -> { for (int i = 0; i < 900; i++) { g.setColor(new Color(r.nextInt(150), r.nextInt(150), r.nextInt(150))); g.fillOval(r.nextInt(340) - 20, r.nextInt(200) - 20, 60, 60); } g.setColor(Color.WHITE); g.fillRect(110, 60, 100, 60); });
        run("one colour", 320, 180, g -> { g.setColor(new Color(0x123456)); g.fillRect(0, 0, 320, 180); });
        run("empty", 64, 64, g -> { });
        run("small", 4, 4, g -> { });
        File[] faces = new File(a[0]).listFiles((d, n) -> n.endsWith(".png"));
        java.util.Arrays.sort(faces);
        for (File f : faces) say("face " + f.getName(), ImageIO.read(f));
    }
}
