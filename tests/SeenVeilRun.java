package sa.urtv.home;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** For tests/page_ground_test.py: SeenVeil over photos, blurred as the home's own copy, in every look: "PHOTO LOOK veil=A words=W" (the lowest contrast of any word over any pixel). */
public final class SeenVeilRun {
    public static void main(String[] args) throws Exception {
        for (String a : args) {
            BufferedImage im = ImageIO.read(new File(a));
            if (im == null) continue;
            BufferedImage s = new BufferedImage(GlassStyle.W, GlassStyle.H, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = s.createGraphics();
            g.drawImage(im.getScaledInstance(GlassStyle.W, GlassStyle.H, Image.SCALE_AREA_AVERAGING), 0, 0, null);
            g.dispose();
            int[] px = s.getRGB(0, 0, GlassStyle.W, GlassStyle.H, null, 0, GlassStyle.W);
            for (int i = 0; i < px.length; i++) px[i] |= 0xFF000000;
            line(new File(a).getName(), GlassStyle.blur(px, GlassStyle.W, GlassStyle.H));
        }
        for (int c : new int[] {0xFFFFFFFF, 0xFF000000, 0xFF808080}) {
            int[] flat = new int[GlassStyle.W * GlassStyle.H];
            Arrays.fill(flat, c);
            line(String.format("plain-%06X", c & 0xFFFFFF), flat);
        }
    }

    private static void line(String name, int[] px) {
        int[] b = GlassStyle.bounds(px);
        for (String look : GlassStyle.LOOKS) for (boolean light : new boolean[] {false, true}) {
            GlassStyle.Look l = GlassStyle.of(look, light);
            float veil = SeenVeil.least(l, b[0], b[1]);
            double words = 99;
            for (int p : px) for (int f : new int[] {0, l.panel, SeenVeil.row(l)}) for (int ink : new int[] {l.text, l.sub})
                words = Math.min(words, GlassStyle.contrast(ink, GlassStyle.over(f, GlassStyle.over(GlassStyle.scrimColor(l, veil), p))));
            System.out.println(name + " " + look + (light ? "-light" : "-dark") + String.format(java.util.Locale.US, " veil=%.2f words=%.2f", veil, words));
        }
    }
}
