package sa.urtv.home;

/** Prints the home's grid (HomeGrid) and where the strip and the dock's focus land, at 1080p and 720p, for tests/layout_grid_test.py. */
public class LayoutGridRun {
    public static void main(String[] a) {
        StringBuilder o = new StringBuilder();
        o.append("grid ").append(HomeGrid.EDGE).append(' ').append(HomeGrid.WIDTH).append(' ').append(HomeGrid.COLS * HomeGrid.COL + (HomeGrid.COLS - 1) * HomeGrid.GUTTER)
         .append(' ').append(HomeGrid.colX(3)).append(' ').append(HomeGrid.span(3)).append(' ').append(HomeGrid.colX(11) + HomeGrid.COL).append('\n');
        for (int h : new int[] {1080, 720}) {
            int w = h * 16 / 9;
            int dockTop = h - FavBar.px(FavBar.REST_BOTTOM, h) - FavBar.px(FavBar.TRAY_H, h);
            int clock = FavBar.px(556, h);
            for (boolean beside : new boolean[] {true, false}) {
                int[] r = CardBox.row(w, h, 2f * h / 1080, dockTop - 46, clock, dockTop, beside);
                o.append("strip ").append(h).append(' ').append(beside ? 1 : 0).append(' ').append(r[3]).append(' ').append(r[3] + r[0])
                 .append(' ').append(h - r[2]).append(' ').append(dockTop).append('\n');
            }
            // the focused tile (the first of five) as drawn: grown about its centre and lifted, against the tray
            int tw = FavBar.tileW(h), th = FavBar.px(FavBar.TILE_H, h), padS = FavBar.px(FavBar.PAD_SIDE, h), padT = FavBar.px(FavBar.PAD_TOP, h);
            float s = Math.max(FavBar.FOCUS_SCALE, FavBar.ZOOM_SCALE);
            float side = padS - tw * (s - 1) / 2f, top = padT - th * (s - 1) / 2f - FavBar.lift(h, FavBar.SHOWN);
            o.append("focus ").append(h).append(' ').append(Math.round(side * 1080f / h)).append(' ').append(Math.round(top * 1080f / h)).append('\n');
        }
        System.out.print(o);
    }
}
