package sa.urtv.home;

/** tests/football_test.py, R-1144: the shade behind «الملعب»'s cards is what the chip's gradient was, to one step, with an even grain. */
public final class SportShadeRun {
    public static void main(String[] a) {
        boolean[] seen = new boolean[64];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) seen[(int) (SportShade.grain(x, y) * 64)] = true;
        boolean all = true;
        for (boolean s : seen) all &= s;
        System.out.println("grain=" + all);
        for (int high : new int[] {1, 555, 832, 1664}) {
            int[] px = SportShade.picture(high, 0xF4F3F1);
            boolean near = px.length == high * SportShade.WIDE, colour = true, falls = true;
            double before = 999;
            for (int y = 0; y < high; y++) {
                float t = (y + 0.5f) / high, want = t < 0.45f ? 107 - 76 * t / 0.45f : t < 0.76f ? 31 : 31 * (1 - t) / 0.24f;
                double sum = 0;
                for (int x = 0; x < SportShade.WIDE; x++) { int p = px[y * SportShade.WIDE + x]; near &= Math.abs((p >>> 24) - want) <= 1.01; colour &= (p & 0xFFFFFF) == 0xF4F3F1; sum += p >>> 24; }
                if (y % 8 == 7) { double mean = 0; for (int k = y - 7; k <= y; k++) for (int x = 0; x < SportShade.WIDE; x++) mean += px[k * SportShade.WIDE + x] >>> 24; mean /= 8 * SportShade.WIDE; falls &= mean <= before + 0.02; before = mean; }
            }
            System.out.println(high + "=" + near + " " + colour + " " + falls);
        }
    }
}
