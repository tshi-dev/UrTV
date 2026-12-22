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
        int[] sky = new int[96];
        for (int peak : new int[] {1080, 440, 365, 349, 330, 180}) {
            java.util.Arrays.fill(sky, peak);
            System.out.println("top\t" + peak + "\t" + CouchPlan.clockTop(sky, 560, 1360));
        }
        for (int k = 0; k < 3; k++) for (int light = 0; light < 2; light++)
            System.out.println("fill\t" + k + "\t" + light + "\t" + Integer.toHexString(CouchPlan.fill(k, 0x14101e, light == 1)) + "\t" + Integer.toHexString(CouchPlan.flat(k, 0x14101e, light == 1)));
        int[] s = CouchPlan.shade(0x14101e);
        System.out.println("shade\t" + Integer.toHexString(s[0]) + "\t" + Integer.toHexString(s[1]) + "\t" + Integer.toHexString(s[2]) + "\t" + Integer.toHexString(s[3]));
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
