package sa.urtv.home;

/** tests/football_test.py: the soft glass's tone on photos that are dark, bright, coloured and mixed. Each line: name=worst contrast of the quiet words (the light at its strongest and at its end), of the ink on the lit row, the most of the photo left, its greenest point against its own hue. */
public final class SoftToneRun {
    public static void main(String[] a) {
        int[][] photos = {flat(0xFF000000), flat(0xFFFFFFFF), flat(0xFFF4F6F8), flat(0xFF4F9ADF), flat(0xFFF2C200), flat(0xFFE8A070), mix(7), mix(8), mix(9)};
        String[] names = {"night", "white", "cloud", "sky", "sun", "sand", "mix1", "mix2", "mix3"};
        for (int i = 0; i < photos.length; i++) for (int light = 0; light < 2; light++) {
            int[] out = SoftTone.tone(photos[i], light == 1);
            double quiet = 99, row = 99;
            for (int g : out) {
                for (float l : new float[] {SoftTone.LIGHT_TOP, SoftTone.LIGHT_MID, SoftTone.LIGHT_END}) {
                    int on = GlassStyle.over(Math.round(l * 255) << 24 | 0xFFFFFF, g), q = light == 1 ? SoftTone.QUIET_LIGHT : SoftTone.QUIET;
                    quiet = Math.min(quiet, GlassStyle.contrast(GlassStyle.over(q, on), on));
                    if (l == SoftTone.LIGHT_TOP) continue;
                    int lit = GlassStyle.over(light == 1 ? 0x1A14161A : Math.round(SoftTone.ROW * 255) << 24 | 0xFFFFFF, on);
                    row = Math.min(row, GlassStyle.contrast(light == 1 ? SoftTone.INK_LIGHT : SoftTone.INK, lit));
                }
            }
            System.out.printf(java.util.Locale.US, "%s-%s=%.2f %.2f %.2f%n", names[i], light == 1 ? "light" : "dark", quiet, row, SoftTone.strength(photos[i][0], light == 1));
        }
        int g = SoftTone.tone(flat(0xFF808080), false)[0];
        System.out.println("grey=" + (((g >> 16 & 255) == (g >> 8 & 255)) && ((g >> 8 & 255) == (g & 255))));
        for (int light = 0; light < 2; light++) for (int under : new int[] {0xFF000000, 0xFFFFFFFF}) {
            int on = GlassStyle.over(light == 1 ? SoftTone.BLOCK_LIGHT : SoftTone.BLOCK, under);
            System.out.printf(java.util.Locale.US, "block-%d-%08X=%.2f%n", light, under, GlassStyle.contrast(GlassStyle.over(light == 1 ? SoftTone.QUIET_LIGHT : SoftTone.QUIET, on), on));
        }
    }

    private static int[] flat(int c) { int[] p = new int[64]; java.util.Arrays.fill(p, c); return p; }

    private static int[] mix(int seed) { java.util.Random r = new java.util.Random(seed); int[] p = new int[4000]; for (int i = 0; i < p.length; i++) p[i] = 0xFF000000 | r.nextInt(0x1000000); return p; }
}
