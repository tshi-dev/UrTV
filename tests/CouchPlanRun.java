package sa.urtv.home;

import java.util.List;

/** For tests/couch_plan_test.py: «كنبة»'s numbers (CouchPlan) and what the clock's table says (CouchDepth), one line each. */
public final class CouchPlanRun {
    public static void main(String[] a) throws Exception {
        for (int icons = 1; icons <= 16; icons++) for (int cards = 0; cards <= 3; cards++) {
            int[] t = CouchPlan.tray(icons, cards);
            System.out.println("tray\t" + icons + "\t" + cards + "\t" + t[0] + "\t" + t[1] + "\t" + t[2]);
        }
        for (int n = 1; n <= 3; n++) for (int rtl = 0; rtl < 2; rtl++) for (int i = 0; i < n; i++)
            System.out.println("card\t" + n + "\t" + rtl + "\t" + i + "\t" + CouchPlan.cardLeft(i, n, rtl == 1) + "\t" + CouchPlan.card(n));
        for (int c = 0; c <= 5; c++) System.out.println("page\t" + c + "\t" + CouchPlan.pageCards(c, false) + "\t" + CouchPlan.pageCards(c, true));
        for (String place : new String[] {CouchPlan.ROW, CouchPlan.ONE, CouchPlan.SIDES}) for (int n = 1; n <= 3; n++) {   // the focus targets: where a card's box ends up, and its glass
            int[] b = CouchPlan.page(place, n, false, true);
            for (int[] p : CouchPlan.panes(place, n, false, true))
                System.out.println("under\t" + place + "\t" + n + "\t" + (1080 - CouchPlan.under(1080 - b[1] - b[3], b[3], p[1] - b[1], p[3]) - p[3]) + "\t" + p[1]);
        }
        int[] sky = new int[96];
        for (int peak : new int[] {1080, 440, 365, 349, 330, 180}) {
            java.util.Arrays.fill(sky, peak);
            System.out.println("top\t" + peak + "\t" + CouchPlan.clockTop(sky, 560, 1360));
        }
        for (int k = 0; k < 3; k++) for (int light = 0; light < 2; light++)
            System.out.println("fill\t" + k + "\t" + light + "\t" + Integer.toHexString(CouchPlan.fill(k, 0x14101e, light == 1)) + "\t" + Integer.toHexString(CouchPlan.flat(k, 0x14101e, light == 1)));
        int[] s = CouchPlan.shade(0x14101e, CouchPlan.SHADE_TOP);
        System.out.println("shade\t" + Integer.toHexString(s[0]) + "\t" + Integer.toHexString(s[1]) + "\t" + Integer.toHexString(s[2]) + "\t" + Integer.toHexString(s[3]));
        for (int n = 1; n <= 5; n++) for (int w = 200; w <= 1600; w += 50) for (int t = 0; t < 7; t++) {   // the cards that show, beside the page's own rule
            StringBuilder on = new StringBuilder();
            int k = CouchPlan.places(w, n);
            for (int i = 0; i < n; i++) if (CouchPlan.shown(i, n, k, t)) on.append(i);
            System.out.println("turn\t" + n + "\t" + w + "\t" + t + "\t" + k + "\t" + on);
        }
        for (int m = 0; m < 512; m++) {   // three buttons: there or not, a main one or not, and which is the one that stays
            boolean[] there = new boolean[3], main = new boolean[3];
            for (int i = 0; i < 3; i++) { there[i] = (m >> i & 1) == 1; main[i] = (m >> 3 + i & 1) == 1; }
            int only = (m >> 6) - 1;
            if (only < 3) System.out.println("stays\t" + there[0] + there[1] + there[2] + "\t" + main[0] + main[1] + main[2] + "\t" + only + "\t" + CouchPlan.stays(there, main, only));
        }
        for (float strip : new float[] {0, 52}) for (float top : new float[] {101, 112, 126, 137, 150}) for (float beside : new float[] {-5, 60, 400}) { float[] r = CouchPlan.row(72, 50, strip, top, beside); System.out.println("row\t" + strip + "\t" + top + "\t" + beside + "\t" + r[0] + "\t" + r[1]); }
        for (float top : new float[] {112, 118, 137, 150}) System.out.println("lift\t" + top + "\t" + CouchPlan.rowLift(122, top, -5) + "\t" + CouchPlan.rowLift(122, top, 200));
        java.awt.image.BufferedImage bands = javax.imageio.ImageIO.read(new java.io.File(a[1]));   // every scene's top, 240 x 13 each, one under the other
        String[] ids = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[2])), "UTF-8").trim().split("\n");
        java.awt.image.BufferedImage zone = javax.imageio.ImageIO.read(new java.io.File(a[3]));   // where the digits stand in every scene (x 560 to 1360, y 112 to 432): the photo and the glass copy side by side, 100 x 40 each
        java.util.Map<String, Integer> tops = new java.util.HashMap<>();
        for (String l : new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[0])), "UTF-8").split("\n")) if (!l.startsWith("#") && l.contains("\t")) tops.put(l.split("\t")[1], Integer.parseInt(l.split("\t")[3]));
        for (int i = 0; i < ids.length; i++) {
            String[] id = ids[i].split("\t");
            int[] px = new int[240 * 135];
            bands.getRGB(0, i * 13, 240, 13, px, 0, 240);
            int tint = Integer.parseInt(id[1], 16);
            int[] glass = new int[240 * 135];
            for (int y = 0; y < 40; y++) { zone.getRGB(0, i * 40 + y, 100, 1, px, (y + 14) * 240 + 70, 240); zone.getRGB(100, i * 40 + y, 100, 1, glass, (y + 14) * 240 + 70, 240); }
            boolean pale = id[0].equals("fog");
            int at = tops.get(id[0]);
            for (int rtl = 0; rtl < 2; rtl++) {
                float[] up = CouchPlan.sky(px, glass, 240, 135, tint, at, pale, rtl == 1), t = {up[1], up[2]};
                System.out.println("digits\t" + id[0] + "\t" + rtl + "\t" + up[0] + "\t" + CouchPlan.digitsRead(px, glass, 240, 135, tint, at, pale, up[0], up[2]) + "\t" + CouchPlan.digitsRead(px, glass, 240, 135, tint, at, pale, 0, CouchPlan.SHADE_TOP));
                int[] under = CouchPlan.dimmed(px, 240, 135, tint, up[0]);
                System.out.println("ink\t" + id[0] + "\t" + rtl + "\t" + (int) t[0] + "\t" + t[1] + "\t" + CouchPlan.reads(under, 240, 135, tint, rtl == 1, t[0] > 0, t[1]));
            }
        }
        for (int g : new int[] {0, 90, 128, 160, 184, 200, 230, 255}) {   // the person's own photos: an even sky of each grey, white digits whatever it is
            int[] px = new int[240 * 135];
            java.util.Arrays.fill(px, 0xFF000000 | g * 0x10101);
            float[] up = CouchPlan.sky(px, px, 240, 135, CouchPlan.tint(px), CouchPlan.CLOCK_TOP, false, true);
            System.out.println("grey\t" + g + "\t" + up[0] + "\t" + CouchPlan.digitsRead(px, px, 240, 135, CouchPlan.tint(px), CouchPlan.CLOCK_TOP, false, up[0], up[2]));
        }
        String tsv = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[0])), "UTF-8");
        java.util.Map<String, CouchDepth> m = CouchDepth.parse(tsv);
        List<ScenePlan.Scene> one = ScenePlan.parse("couch", "night\tليل\tNight\t266\t542\t-\t0\tx\n");
        for (long bytes : new long[] {237883, 1}) {
            CouchDepth d = CouchDepth.of(m, one.get(0), bytes);
            System.out.println("depth\t" + m.size() + "\t" + bytes + "\t" + d.top + "\t" + d.cut + "\t" + d.tint);
        }
        System.out.println("bad\t" + CouchDepth.parse("couch\tnight\tx\ty\tz\tw\ncouch\tb\t1\t2\tc.webp\t1,2\n").size() + "\t" + CouchDepth.parse(null).size());
    }
}
