package sa.urtv.home;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/** R-1078: the control centre's glass and a crest standing free on it (ControlTint), over the photos given and over plain ones; run by tests/control_tint_test.py */
public final class ControlTintRun {
    private static int failed;

    private static void check(String name, boolean ok, String detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + detail));
        if (!ok) failed++;
    }

    private static int[] plain(int c) { int[] p = new int[GlassStyle.W * GlassStyle.H]; Arrays.fill(p, c); return p; }

    /** small as the home's copy is, and not blurred: harder than the real one */
    private static int[] photo(String path) throws Exception {
        BufferedImage in = ImageIO.read(new File(path)), out = new BufferedImage(GlassStyle.W, GlassStyle.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(in.getScaledInstance(GlassStyle.W, GlassStyle.H, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.dispose();
        return out.getRGB(0, 0, GlassStyle.W, GlassStyle.H, null, 0, GlassStyle.W);
    }

    /** a round crest of 48 points: its colour, and a middle of another */
    private static int[] crest(int colour, int middle) {
        int[] p = new int[48 * 48];
        for (int i = 0; i < p.length; i++) {
            double r = Math.hypot(i % 48 - 23.5, i / 48 - 23.5);
            p[i] = r < 9 ? 0xFF000000 | middle : r < 22 ? 0xFF000000 | colour : 0;
        }
        return p;
    }

    private static double mean(int[] px) { double s = 0; for (int c : px) s += 0.213 * (c >> 16 & 255) + 0.715 * (c >> 8 & 255) + 0.072 * (c & 255); return s / px.length; }

    public static void main(String[] a) throws Exception {
        List<int[]> photos = new ArrayList<>(Arrays.asList(plain(0xFFFFFFFF), plain(0xFF000000), plain(0xFF808080), plain(0xFFFFE000), plain(0xFF0030FF)));
        List<String> names = new ArrayList<>(Arrays.asList("white", "black", "grey", "yellow", "blue"));
        for (String f : a) { photos.add(photo(f)); names.add(new File(f).getName()); }
        double worst = 99;
        String at = "";
        boolean same = true;
        for (String look : GlassStyle.LOOKS) for (boolean light : new boolean[] {false, true}) {
            GlassStyle.Look l = GlassStyle.of(look, light);
            for (int i = 0; i < photos.size(); i++) {
                int[] px = photos.get(i).clone(), g = ControlTint.glass(px, l);
                same &= Arrays.equals(px, photos.get(i));   // the home's own copy is never written to
                for (int c : GlassStyle.bounds(g)) for (int over : ControlTint.FALL) {
                    int ground = GlassStyle.over(over, c);
                    double k = Math.min(GlassStyle.contrast(l.sub, ground), GlassStyle.contrast(l.text, ground));
                    if (k < worst) { worst = k; at = look + (light ? " light " : " dark ") + names.get(i); }
                }
            }
        }
        check("the words on the glass, the quiet ones too, have " + GlassStyle.MIN_CONTRAST + " in every look, dark and light, over every photo, also under the light in its corner", worst >= GlassStyle.MIN_CONTRAST, worst + " " + at);
        check("the home's small copy is only read", same, "");
        GlassStyle.Look dark = GlassStyle.of("glass", false), light = GlassStyle.of("glass", true);
        double[] m = {mean(ControlTint.glass(plain(0xFF000000), dark)), mean(ControlTint.glass(plain(0xFF808080), dark)), mean(ControlTint.glass(plain(0xFF808080), light))};
        check("dark glass stays dark and still follows the photo, a light look's is pale", m[0] < m[1] && m[1] < 110 && m[2] > 170, Arrays.toString(m));

        int night = 0xFF26221F, pale = 0xFFCBC3BB, navy = 0xFF0A1E48;
        check("a club's colours are seen as they are, with nothing under them: al-Hilal's blue and al-Ittihad's yellow and black on dark glass, both on pale glass",
              ControlTint.spot(crest(0x0028FF, 0xFFFFFF), night) == 0 && ControlTint.spot(crest(0xFFE600, 0x101010), night) == 0 && ControlTint.spot(crest(0x0028FF, 0xFFFFFF), pale) == 0, "");
        int[][] hard = {crest(0x101010, 0x101010), crest(0x1A1A1A, 0x303030), crest(0x101C40, 0x101C40), crest(0xD8D0C8, 0xFFFFFF)};
        int[] grounds = {night, night, navy, pale};
        for (int i = 0; i < hard.length; i++) {
            int s = ControlTint.spot(hard[i], grounds[i]);
            check("a crest of nearly the glass's own colour gets a soft spot, no stronger than half, and is seen (" + i + ")", s >>> 24 > 0 && s >>> 24 <= 0x80 && ControlTint.seen(hard[i], GlassStyle.over(s, grounds[i])) >= ControlTint.SEEN, Integer.toHexString(s));
        }
        check("an empty crest asks for nothing", ControlTint.spot(new int[48 * 48], night) == 0, "");

        int[] small = crest(0x0028FF, 0xFFE600), big = ControlTint.larger(small, 48, 3);
        check("a crest three times larger: its size, its two colours, nothing round it, a firm edge", big.length == 144 * 144 && big[0] == 0 && big[72 * 144 + 72] == 0xFFFFE600 && big[72 * 144 + 16] == 0xFF0028FF && big[72 * 144 + 1] >>> 24 == 0, Integer.toHexString(big[72 * 144 + 16]));
        int part = 0, dirty = 0;
        for (int c : big) if (c >>> 24 > 0) {
            if (c >>> 24 < 255) part++;
            if (c >>> 24 > 40 && (c >> 8 & 255) < 20 && (c & 255) < 200) dirty++;   // a dark rim round the blue
        }
        check("no dark rim: a point half inside keeps the club's colour", dirty == 0 && part < 144 * 14, part + " soft, " + dirty + " dark");
        int[] line = new int[8 * 4];
        Arrays.fill(line, 0xFFFF0000);
        check("not a square, and at the picture's own rim", ControlTint.larger(line, 8, 3).length == 24 * 12 && ControlTint.larger(line, 8, 3)[12 * 12] == 0xFFFF0000, "");
        if (failed == 0) System.out.println("ALL PASS");
    }
}
