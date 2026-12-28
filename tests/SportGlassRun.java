package sa.urtv.home;

/** tests/football_test.py, R-1127: the place of a scene, and of a photo of another shape, under the cards' glass (CardGlass.small). The words on it: tests/LiquidGlassRun.java. */
public final class SportGlassRun {
    public static void main(String[] a) {
        for (int[] of1 : new int[][] {{1920, 1080, 1920, 1080}, {1280, 720, 1280, 720}, {1920, 1080, 3840, 2160}}) {   // R-1127: a cropped scene's own corner and far side stand at the screen's edges
            float[] u = ScenePlan.under(of1[0], of1[1], new int[] {240, 60, 1500}, of1[2], of1[3]), all = ScenePlan.under(of1[0], of1[1], ScenePlan.WHOLE, of1[2], of1[3]);
            float k = (u[2] - u[0]) / 1920f;
            System.out.println("crop-" + of1[2] + "=" + (Math.abs(u[0] + 240 * k) < 0.5 && Math.abs(u[1] + 60 * k) < 0.5 && Math.abs(u[0] + 1740 * k - of1[2]) < 0.5 && all[0] == 0 && all[1] == 0 && all[2] == of1[2] && all[3] == of1[3]));
        }
        float[] tall = ScenePlan.under(1000, 1000, null, 1920, 1080);
        System.out.println("tall=" + (tall[0] == 0 && tall[2] == 1920 && tall[1] == -420 && tall[3] == 1500));
    }

}
