package sa.urtv.home.tilawah;

/** For tests/surah_rows_test.py: each argument «room,gap,want,least» printed as SurahRows.fit, «rows,cell», one per line. */
public final class SurahRowsRun {
    public static void main(String[] args) {
        for (String a : args) {
            int[] f = java.util.Arrays.stream(a.split(",")).mapToInt(Integer::parseInt).toArray(), g = SurahRows.fit(f[0], f[1], f[2], f[3]);
            System.out.println(g[0] + "," + g[1]);
        }
    }
}
