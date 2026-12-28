package sa.urtv.home;

import java.util.Arrays;

/** tests/football_test.py, R-1110: the words of «الملعب» (src/sports.js, #fs) on its glass (ControlTint with no veil, as ControlGlass.home makes it), over photos that are dark, bright, coloured and mixed. Each line: name=the quiet words' worst, the ink's worst on the own team's lit row. */
public final class SportGlassRun {
    static final int INK = 0xFFFBF7EF, QUIET = 0xC7FBF7EF, ROW = 0x21FBF7EF, INK_LIGHT = 0xFF14161A, QUIET_LIGHT = 0xFF3A3E46, ROW_LIGHT = 0x1A14161A, BLOCK = 0xE61E1D21, BLOCK_LIGHT = 0xEBF7F6F4;   // (the last two: SportGlass)

    public static void main(String[] a) {
        String[] names = {"night", "white", "cloud", "sky", "sun", "sand", "mixed"};
        int[] of = {0xFF000000, 0xFFFFFFFF, 0xFFF4F6F8, 0xFF4F9ADF, 0xFFF2C200, 0xFFE8A070, 0};
        for (int i = 0; i < names.length; i++) for (boolean light : new boolean[] {false, true}) {
            int[] px = new int[2000];
            if (of[i] != 0) Arrays.fill(px, of[i]);
            else { java.util.Random r = new java.util.Random(7); for (int k = 0; k < px.length; k++) px[k] = 0xFF000000 | r.nextInt(0x1000000); }
            double quiet = 99, row = 99;
            for (int g : ControlTint.glass(px, ControlTint.sport(light), 0)) for (int fall : ControlTint.FALL) {
                int on = GlassStyle.over(fall, g);
                quiet = Math.min(quiet, GlassStyle.contrast(GlassStyle.over(light ? QUIET_LIGHT : QUIET, on), on));
                if (fall != ControlTint.FALL[0]) row = Math.min(row, GlassStyle.contrast(light ? INK_LIGHT : INK, GlassStyle.over(light ? ROW_LIGHT : ROW, on)));   // the table's rows are never at the bright corner
            }
            say(names[i] + (light ? "-light" : "-dark"), quiet, row);
        }
        for (int under : new int[] {0xFF000000, 0xFFFFFFFF}) for (boolean light : new boolean[] {false, true}) {
            int on = GlassStyle.over(light ? BLOCK_LIGHT : BLOCK, under);
            say("block-" + (under == 0xFF000000 ? "black" : "white") + (light ? "-light" : "-dark"), GlassStyle.contrast(GlassStyle.over(light ? QUIET_LIGHT : QUIET, on), on), GlassStyle.contrast(light ? INK_LIGHT : INK, GlassStyle.over(light ? ROW_LIGHT : ROW, on)));
        }
        for (int[] of1 : new int[][] {{1920, 1080, 1920, 1080}, {1280, 720, 1280, 720}, {1920, 1080, 3840, 2160}}) {   // R-1127: a cropped scene's own corner and far side stand at the screen's edges
            float[] u = ScenePlan.under(of1[0], of1[1], new int[] {240, 60, 1500}, of1[2], of1[3]), all = ScenePlan.under(of1[0], of1[1], ScenePlan.WHOLE, of1[2], of1[3]);
            float k = (u[2] - u[0]) / 1920f;
            System.out.println("crop-" + of1[2] + "=" + (Math.abs(u[0] + 240 * k) < 0.5 && Math.abs(u[1] + 60 * k) < 0.5 && Math.abs(u[0] + 1740 * k - of1[2]) < 0.5 && all[0] == 0 && all[1] == 0 && all[2] == of1[2] && all[3] == of1[3]));
        }
        float[] tall = ScenePlan.under(1000, 1000, null, 1920, 1080);
        System.out.println("tall=" + (tall[0] == 0 && tall[2] == 1920 && tall[1] == -420 && tall[3] == 1500));
        int g = ControlTint.glass(new int[] {0xFF808080}, ControlTint.sport(false), 0)[0];
        System.out.println("grey=" + ((g >> 16 & 255) == (g >> 8 & 255) && (g >> 8 & 255) == (g & 255)));
    }

    private static void say(String n, double q, double r) { System.out.printf(java.util.Locale.US, "%s=%.2f %.2f%n", n, q, r); }
}
