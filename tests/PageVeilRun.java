package sa.urtv.home;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * For tests/page_photo_test.py: PageVeil over photos we ship, a white one and a black one, in every look, light and dark: "PHOTO LOOK bare=A boxed=B words=W boxes=X", the two veils and the
 * lowest contrast of the words over every pixel of the photo as the TV draws it (PageGround), first on the photo itself, then in the boxes.
 */
public final class PageVeilRun {
    public static void main(String[] args) throws Exception {
        for (String a : args) {
            BufferedImage im = ImageIO.read(new File(a));
            if (im == null) continue;
            BufferedImage s = new BufferedImage(GlassStyle.W, GlassStyle.H, BufferedImage.TYPE_INT_RGB);
            double k = Math.max(GlassStyle.W / (double) im.getWidth(), GlassStyle.H / (double) im.getHeight());
            Graphics2D g = s.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = (int) Math.ceil(im.getWidth() * k), h = (int) Math.ceil(im.getHeight() * k);
            g.drawImage(im, (GlassStyle.W - w) / 2, (GlassStyle.H - h) / 2, w, h, null);
            g.dispose();
            int[] px = s.getRGB(0, 0, GlassStyle.W, GlassStyle.H, null, 0, GlassStyle.W);
            for (int i = 0; i < px.length; i++) px[i] |= 0xFF000000;
            line(new File(a).getName(), px);
        }
        for (int c : new int[] {0xFFFFFFFF, 0xFF000000, 0xFF808080}) {
            int[] flat = new int[GlassStyle.W * GlassStyle.H];
            Arrays.fill(flat, c);
            line(String.format("plain-%06X", c & 0xFFFFFF), flat);
        }
    }

    private static void line(String name, int[] px) {
        int[][] strips = PageVeil.strips(px, GlassStyle.W, GlassStyle.H);
        final float until = 0.22f;
        for (String look : GlassStyle.LOOKS) for (boolean light : new boolean[] {false, true}) {
            GlassStyle.Look l = GlassStyle.of(look, light);
            float bare = PageVeil.bare(strips, until, l), boxed = PageVeil.boxed(strips, l);
            double words = 99, boxes = 99;
            for (int i = 0; i < px.length; i++) {
                if (i / GlassStyle.W < until * GlassStyle.H) {
                    int on = GlassStyle.over(GlassStyle.scrimColor(l, bare), px[i]);
                    words = Math.min(words, Math.min(GlassStyle.contrast(l.text, on), GlassStyle.contrast(l.sub, on)));
                }
                int on = GlassStyle.over(GlassStyle.scrimColor(l, boxed), px[i]);
                int[][] pairs = {{PageVeil.box(l), l.text}, {PageVeil.box(l), l.sub}, {PageVeil.raised(l), l.text}, {PageVeil.gilt(l), PageVeil.gold(l)}, {PageVeil.gilt(l), l.text}};
                for (int[] p : pairs) boxes = Math.min(boxes, GlassStyle.contrast(p[1], GlassStyle.over(p[0], on)));
            }
            System.out.println(name + " " + look + (light ? "-light" : "-dark") + String.format(java.util.Locale.US, " bare=%.2f boxed=%.2f words=%.2f boxes=%.2f", bare, boxed, words, boxes));
        }
    }
}
