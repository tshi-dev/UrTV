package sa.urtv.home;

/** For tests/screen_fit_test.py: each argument «w,h,dpi»: the density a screen of ours gets, then the screen's width and height in its dp, then a box page's density. */
public final class ScreenFitRun {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("letters")) { for (int i = 1; i < args.length; i++) System.out.println(ScreenFit.letters(Float.parseFloat(args[i]))); return; }
        for (String a : args) {
            String[] f = a.split(",");
            int w = Integer.parseInt(f[0]), h = Integer.parseInt(f[1]), dpi = Integer.parseInt(f[2]), d = ScreenFit.density(w, h, dpi);
            System.out.println(d + " " + ScreenFit.dp(w * 160 / dpi, dpi, d) + " " + ScreenFit.dp(h * 160 / dpi, dpi, d) + " box " + ScreenFit.boxDensity(w, h, dpi));
        }
    }
}
