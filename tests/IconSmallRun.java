package sa.urtv.home;

/** For tests/tv745_test.py: TileArt.small on drawn layers, one answer a line. */
public final class IconSmallRun {
    static final int N = 108;
    static void say(String n, int l, int t, int r, int b) {
        int[] p = new int[N * N];
        for (int y = t; y < b; y++) for (int x = l; x < r; x++) p[y * N + x] = 0xFF2050C0;
        float[] a = TileArt.small(p, N);
        System.out.println(n + "\t" + (a == null ? "as it was" : Math.round(a[0] * N) + "," + Math.round(a[1] * N) + "," + Math.round(a[2] * N) + "," + Math.round(a[3] * N)));
    }
    public static void main(String[] x) {
        say("a logo of 44 in 108", 32, 32, 76, 76);
        say("a logo of 60 in 108", 24, 24, 84, 84);
        say("a wide logo", 20, 46, 88, 62);
        say("art to the edges", 0, 0, 108, 108);
        say("nothing", 0, 0, 0, 0);
        System.out.println("height\t" + Math.round(TileArt.NAMED_H * 100) + "\t" + Math.round(TileArt.SMALL * 100));
    }
}
