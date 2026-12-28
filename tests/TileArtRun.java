package sa.urtv.home;

/** For tests/tile_art_test.py: TileArt's and GridWindow's answers, one line each. */
public final class TileArtRun {
    public static void main(String[] a) {
        StringBuilder o = new StringBuilder();
        o.append("kind\t").append(TileArt.kind(true, true, 100, 100)).append('\t').append(TileArt.kind(false, true, 108, 108)).append('\t')
         .append(TileArt.kind(false, false, 48, 48)).append('\t').append(TileArt.kind(false, false, 400, 100)).append('\n');
        int tw = 340, th = 191;
        int[][] b = {TileArt.box(TileArt.ICON, tw, th, 32, 32), TileArt.box(TileArt.ICON, tw, th, 512, 512), TileArt.box(TileArt.WIDE, tw, th, 400, 100),
                     TileArt.box(TileArt.ADAPTIVE, tw, th, 108, 108), TileArt.box(TileArt.ICON, tw, th, -1, -1)};
        o.append("box");
        for (int[] x : b) o.append('\t').append(x[0]).append('x').append(x[1]);
        o.append('\n');
        int[] white = new int[40], half = new int[40], red = new int[40];
        for (int i = 0; i < 40; i++) { white[i] = 0xFFFFFFFF; half[i] = i % 2 == 0 ? 0xFF102030 : 0x00000000; red[i] = 0xFFE50914; }
        o.append("edge\t").append(Integer.toHexString(TileArt.edgeColour(white))).append('\t').append(Integer.toHexString(TileArt.edgeColour(half))).append('\t')
         .append(Integer.toHexString(TileArt.edgeColour(red))).append('\n');
        o.append("backing\t").append(Integer.toHexString(TileArt.backing(0.98f, 0.9f))).append('\t').append(Integer.toHexString(TileArt.backing(0.10f, 0.15f))).append('\t')
         .append(Integer.toHexString(TileArt.backing(0.95f, 0.12f))).append('\t').append(Integer.toHexString(TileArt.backing(-1f, 0f))).append('\n');
        int[] t1 = TileArt.trim(200, 200, 60, 60, 139, 139), t2 = TileArt.trim(200, 200, 4, 4, 195, 195), t3 = TileArt.trim(200, 200, 0, 0, -1, -1);
        o.append("trim\t").append(t1 == null ? "null" : t1[0] + "," + t1[1] + "," + t1[2] + "," + t1[3]).append('\t').append(t2 == null ? "null" : "cut").append('\t').append(t3 == null ? "null" : "cut").append('\n');
        o.append("lum\t").append(Math.round(TileArt.lum(0xFFFFFFFF) * 100)).append('\t').append(Math.round(TileArt.lum(0xFF000000) * 100)).append('\n');
        int[] tops = {0, 250, 500, 750, 1000, 1250}, bottoms = {220, 470, 720, 970, 1220, 1470};
        int safeTop = 108, safeEnd = 1080 - 86;
        o.append("grid\t").append(GridWindow.first(tops, bottoms, 1, 0, safeTop, safeEnd)).append('\t').append(GridWindow.first(tops, bottoms, 3, 0, safeTop, safeEnd)).append('\t')
         .append(GridWindow.first(tops, bottoms, 4, 1, safeTop, safeEnd)).append('\t').append(GridWindow.first(tops, bottoms, 1, 2, safeTop, safeEnd)).append('\t')
         .append(GridWindow.first(tops, bottoms, 2, 1, safeTop, safeEnd)).append('\n');
        // R-1086: the person's picture on a tile: a flat ground, a photo, a circle, a clear one
        int n = 100;
        int[] flat = new int[n * n], photo = new int[n * n], circle = new int[n * n], clear = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            boolean logo = Math.abs(x - 50) < 30 && Math.abs(y - 50) < 30, in = Math.hypot(x - 49.5, y - 49.5) <= 50;
            flat[y * n + x] = logo ? 0xFFFFFFFF : 0xFFE50914;
            photo[y * n + x] = 0xFF000000 | x * 2 << 16 | y * 2 << 8 | 0x40;
            circle[y * n + x] = in ? photo[y * n + x] : 0;
        }
        o.append("own");
        for (int[] p : new int[][] {flat, photo, circle, clear}) for (int[] t : new int[][] {{340, 191}, {128, 128}}) {
            int[] k = TileArt.own(p, n, n, t[0], t[1]);
            o.append('\t').append(Integer.toHexString(k[0])).append(':').append(k[1]);
        }
        o.append('\n');
        // R-1121: a kept picture cut to each shape as GlassArt.render cuts it; and the same picture, a copy of a backup, another one
        o.append("shape");
        for (int side : new int[] {144, 192, 240}) for (float corner : new float[] {0.06f, 0.24f, 0.5f}) {
            int[] p = new int[side * side];
            double r = side * corner;
            for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
                double cx = Math.max(r, Math.min(side - r, x + 0.5)), cy = Math.max(r, Math.min(side - r, y + 0.5));
                p[y * side + x] = Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r ? 0xFF336699 : 0;
            }
            o.append('\t').append(TileArt.shape(p, side));
        }
        int[] copy = flat.clone();
        for (int i = 0; i < copy.length; i++) copy[i] ^= 0x00030303;
        o.append("\nsame\t").append(TileArt.same(flat, flat)).append('\t').append(TileArt.same(flat, copy)).append('\t').append(TileArt.same(flat, photo)).append('\t').append(TileArt.same(flat, new int[9])).append('\n');
        System.out.print(o);
    }
}
