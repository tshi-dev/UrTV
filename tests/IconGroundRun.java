package sa.urtv.home;

import java.util.Arrays;

/** For tests/icon_ground_test.py: shapes drawn as pixels, TileArt's answer for each, one per line. */
public final class IconGroundRun {
    static final int W = 160, H = 90, N = 100, RED = 0xFFE52D27, WHITE = 0xFFFFFFFF, GREY = 0xFF343434;

    static int[] flat(int n, int c) { int[] p = new int[n]; Arrays.fill(p, c); return p; }
    static void box(int[] p, int w, int l, int t, int r, int b, int c) { for (int y = t; y < b; y++) for (int x = l; x < r; x++) p[y * w + x] = c; }
    static void ground(String n, int[] p) { System.out.println(n + "\t" + Integer.toHexString(TileArt.ground(p, N, N))); }
    static void emblem(String n, int[] p) { float[] e = TileArt.emblem(p, W, H); System.out.println(n + "\t" + (e == null ? "as it is" : Math.round(e[0] * 100) + "," + Math.round(e[1] * 100) + "," + Math.round(e[2] * 100))); }

    static void within(String n, int w, int h) { int[] s = TileArt.within(w, h, 480); System.out.println(n + "\t" + s[0] + "," + s[1]); }

    public static void main(String[] args) {
        int[] tv = flat(N * N, 0);   // a red TV with a white letter, and a bar under it
        box(tv, N, 0, 10, 100, 78, RED); box(tv, N, 42, 25, 58, 62, WHITE); box(tv, N, 14, 84, 86, 90, RED);
        ground("a TV and its bar", tv);
        int[] pale = tv.clone();
        for (int i = 0; i < pale.length; i++) if (pale[i] != 0) pale[i] = WHITE;
        ground("the same all white", pale);
        int[] full = flat(N * N, RED);
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) { int dx = Math.max(0, Math.max(20 - x, x - 79)), dy = Math.max(0, Math.max(20 - y, y - 79)); if (dx * dx + dy * dy > 400) full[y * N + x] = 0; }
        ground("a full square, round corners", full);
        int[] round = flat(N * N, 0), ring = flat(N * N, 0);
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) if ((x - 49.5) * (x - 49.5) + (y - 49.5) * (y - 49.5) <= 2500) round[y * N + x] = RED;
        ground("a circle", round);
        box(ring, N, 45, 0, 55, 100, WHITE); box(ring, N, 0, 45, 100, 55, WHITE);
        ground("a bare glyph", ring);
        ground("nothing", flat(N * N, 0));

        int[] small = flat(W * H, GREY); box(small, W, 40, 15, 120, 75, RED);
        emblem("a small emblem on one colour", small);
        int[] word = flat(W * H, WHITE); box(word, W, 40, 35, 120, 55, RED);
        emblem("a wordmark", word);
        int[] large = flat(W * H, GREY); box(large, W, 40, 9, 120, 81, RED);
        emblem("a large emblem", large);
        int[] art = small.clone(); box(art, W, 0, 80, 160, 90, RED);
        emblem("art to the edge", art);
        int[] fade = small.clone(); for (int x = 0; x < W; x++) for (int y = 0; y < H; y++) if (fade[y * W + x] == GREY) fade[y * W + x] = 0xFF000000 | (52 + x / 4) * 0x010101;
        emblem("a ground that fades", fade);
        emblem("one colour alone", flat(W * H, GREY));
        int[] clear = small.clone(); clear[0] = 0;
        emblem("a transparent corner", clear);
        within("860 x 483 in 480", 860, 483); within("483 x 860 in 480", 483, 860); within("300 x 200 in 480", 300, 200); within("no size of its own", -1, -1); within("a line", 4000, 1);
    }
}
