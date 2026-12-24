package sa.urtv.home;

/** For tests/card_focus_grid_test.py: each argument «room,cell,gap,padTop,padBottom,rows» printed as GridFit.sheet, «height,foot», one per line. */
public final class GridFitRun {
    public static void main(String[] args) {
        for (String a : args) {
            int[] f = java.util.Arrays.stream(a.split(",")).mapToInt(Integer::parseInt).toArray(), g = GridFit.sheet(f[0], f[1], f[2], f[3], f[4], f[5]);
            System.out.println(g[0] + "," + g[1]);
        }
    }
}
