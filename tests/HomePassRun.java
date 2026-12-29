package sa.urtv.screensaver;

/** For tests/home_to_saver_test.py: a line of the standard input each, printed as the app's answer. No Android. */
public final class HomePassRun {
    public static void main(String[] a) throws java.io.IOException {
        java.io.PrintStream out = new java.io.PrintStream(System.out, true, "UTF-8");
        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, "UTF-8"));
        for (String line; (line = in.readLine()) != null; ) {
            String[] f = line.split("\t", -1);
            if (f[0].equals("address")) out.println(HomePass.address(f[1].equals("null") ? null : f[1], f[2]));
            else if (f[0].equals("likely")) out.println(HomePass.likely(f[1].equals("null") ? null : f[1]));
            else if (f[0].equals("revision")) out.println(HomePass.revision(f[1]));
            else if (f[0].equals("now")) out.println(HomePass.now(f[1], f[2], Long.parseLong(f[3]), Integer.parseInt(f[4])));
            else if (f[0].equals("shade")) { float[] s = HomePass.shade(f[1].equals("null") ? null : f[1]); out.println(s == null ? "null" : s[0] + " " + s[1]); }
        }
    }
}
