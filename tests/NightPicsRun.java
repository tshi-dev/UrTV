package sa.urtv.home;

import java.util.Arrays;

/** NightPics' rule and sums (tests/night_pics_test.py); "light FILE..." prints each picture's mean light as the TV measures it (64 x 36) */
public class NightPicsRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    static boolean n(String said, int min) { long d = 1_800_000_000_000L; return NightPics.night(said, d + min * 60_000L, d + 310 * 60_000L, d + 1120 * 60_000L, min); }
    public static void main(String[] a) throws Exception {
        if (a.length > 0) {
            for (String f : a) {
                java.awt.image.BufferedImage i = javax.imageio.ImageIO.read(new java.io.File(f)), s = new java.awt.image.BufferedImage(64, 36, 1);
                java.awt.Graphics2D g = s.createGraphics(); g.drawImage(i.getScaledInstance(64, 36, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
                System.out.println("LIGHT " + new java.io.File(f).getName() + " " + NightPics.light(s.getRGB(0, 0, 64, 36, null, 0, 64)));
            }
            return;
        }
        check("off, or an older screensaver: never night", !n(null, 0) && !n(NightPics.said("city=x&nightdim=1"), 1300) && NightPics.said("&nightpics=9") == null);
        check("by the city's times: night from Isha (18:40) on the minute, day from Fajr (05:10) on the minute", !n("1", 1119) && n("1", 1120) && n("1", 1439) && n("1", 0) && n("1", 309) && !n("1", 310) && !n("1", 720));
        check("no city: 20:00 to 05:00", !n("2", 1199) && n("2", 1200) && n("2", 0) && n("2", 299) && !n("2", 300));
        check("times that could not be worked out: by the clock", NightPics.night("1", 5, 0, 0, 1210) && !NightPics.night("1", 5, 0, 0, 600) && !NightPics.night("1", 5, 900, 800, 600));
        StringBuilder t = new StringBuilder(); for (int m = 0; m < 1440; m += 5) t.append(n("1", m) ? '1' : '0'); System.out.println("DAY1 " + t);
        t.setLength(0); for (int m = 0; m < 1440; m += 5) t.append(n("2", m) ? '1' : '0'); System.out.println("DAY2 " + t);
        check("the light: black 0, white 1, nothing read is bright", NightPics.light(new int[] {0xFF000000}) == 0 && Math.abs(NightPics.light(new int[] {0xFFFFFFFF}) - 1) < 1e-9 && NightPics.light(null) == 1 && !NightPics.dark(NightPics.light(new int[0])));
        check("their own alone only when they asked for theirs alone and enough are dark (three, or all they have)",
            NightPics.alone(3, 40, true) && NightPics.alone(1, 1, true) && !NightPics.alone(2, 40, true) && !NightPics.alone(0, 0, true) && !NightPics.alone(9, 9, false));
        check("the list of dark ones: numbers in range, anything else left out", Arrays.equals(NightPics.numbers("1,4, 7,x,0,99,-2", 9), new int[] {1, 4, 7}) && NightPics.numbers(null, 3).length == 0);
        check("the clock over a photo as light as a dark one may be: 4.5 to 1 and more", (l(NightPics.INK) + .05) / (NightPics.DARK + .05) >= 4.5);
        System.exit(bad == 0 ? 0 : 1);
    }
    static double l(int c) { return NightPics.light(new int[] {c}); }
}
