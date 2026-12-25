package sa.urtv.home;

/** For tests/couch_rows_test.py: each line of the input «h;top,bottom ...;top,foot,bottom ...;at» answered with CouchPlan.rowsY, one per line. */
public final class CouchRowsRun {
    public static void main(String[] a) throws Exception {
        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
        for (String l; (l = in.readLine()) != null; ) {
            String[] f = l.split(";");
            int[][] over = pairs(f[1]), rows = pairs(f[2]);
            int[] top = new int[rows.length], foot = new int[top.length], bottom = new int[top.length];
            for (int i = 0; i < top.length; i++) { top[i] = rows[i][0]; foot[i] = rows[i][1]; bottom[i] = rows[i][2]; }
            System.out.println(CouchPlan.rowsY(over, top, foot, bottom, Integer.parseInt(f[3]), Integer.parseInt(f[0])));
        }
    }

    private static int[][] pairs(String s) {
        String[] p = s.split(" ");
        int[][] o = new int[p.length][];
        for (int i = 0; i < p.length; i++) o[i] = java.util.Arrays.stream(p[i].split(",")).mapToInt(Integer::parseInt).toArray();
        return o;
    }
}
