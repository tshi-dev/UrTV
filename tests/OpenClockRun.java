package sa.urtv.screensaver;

/** For tests/saver_opening.test.mjs and saver_opening_test.py: a line of the standard input each, printed as OpenClock's answer. No Android. */
public final class OpenClockRun {
    public static void main(String[] a) throws java.io.IOException {
        java.io.PrintStream out = new java.io.PrintStream(System.out, true, "UTF-8");
        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, "UTF-8"));
        for (String line; (line = in.readLine()) != null; ) {
            String[] f = line.split("\t", -1);
            if (f[0].equals("letters")) {   // the page's words, hour, minute, «ص», w, h, the widths («ص=0.31 ٠=0.2»)
                OpenClock c = OpenClock.parse(f[1]);
                java.util.Map<String, Float> wide = new java.util.HashMap<>();
                for (String s : f[7].split(" ")) wide.put(s.substring(0, s.lastIndexOf('=')), Float.parseFloat(s.substring(s.lastIndexOf('=') + 1)));
                StringBuilder b = new StringBuilder();
                for (OpenClock.Letter l : c.letters(f[2], f[3], f[4], Integer.parseInt(f[5]), Integer.parseInt(f[6]), wide::get))
                    b.append(b.length() > 0 ? ";" : "").append(l.text).append(',').append(l.x).append(',').append(l.base).append(',').append(l.size).append(',').append(Integer.toHexString(l.color));
                out.println(b);
            } else if (f[0].equals("parse")) { OpenClock c = OpenClock.parse(f[1]); out.println(c == null ? "null" : c.dial ? "dial" : c.font); }
            else if (f[0].equals("dim")) out.println(OpenClock.dim(f[1], Integer.parseInt(f[2])));
            else if (f[0].equals("dimpass")) out.println(OpenClock.dimPass(f[1], Integer.parseInt(f[2])));
            else if (f[0].equals("look")) out.println(OpenClock.look(f[1], 1920, 1080).equals(OpenClock.look(f[2], 1920, 1080)));
            else if (f[0].equals("usual")) out.println(OpenClock.usual(f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3])) != null);
        }
    }
}
