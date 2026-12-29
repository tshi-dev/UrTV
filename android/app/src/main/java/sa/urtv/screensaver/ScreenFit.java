package sa.urtv.screensaver;

import android.content.Context;
import android.content.res.Configuration;

/**
 * 4.4 (a TV whose 1080p screen comes back from every restart at density 640): our screens are laid out in dp for a screen about 540 dp high
 * (1080p at density 320, 720p at 213). A TV that says twice the density leaves them 480 x 270 dp, and everything overlaps. When the screen's short
 * side is under 480 dp, a screen of ours gets a context with the density that makes it 540 dp. At 480 dp and above it gets the very context it had.
 * A page that is one wide box (4.4, R-753) also gets it the other way ({@link #box}): 1080p at density 240 is 1280 x 720 dp, and there a box as wide as a
 * usual TV's safe area took two thirds of the screen, with small words, and left both sides empty.
 * Each app has its own copy (the screensaver's is the same file, tests/screen_fit_test.py); the rescue app takes the home's.
 */
public final class ScreenFit {
    private ScreenFit() { }

    static final int LEAST_DP = 480, WANT_DP = 540, MOST_DP = 600;

    /** R-1476: the largest letters our pages are drawn for, and the largest a TV offers in its own settings; an adb command or a new Android goes to 2.0, and there the home's words lay on each other */
    static final float MOST_LETTERS = 1.5f;

    /** the font scale our screens get: the TV's own, up to MOST_LETTERS */
    static float letters(float tv) { return Math.min(MOST_LETTERS, tv); }

    /** the density for a screen of w x h px that says dpi: dpi itself, unless its short side is under LEAST_DP */
    public static int density(int w, int h, int dpi) {
        int s = Math.min(w, h);
        if (s <= 0 || dpi <= 0 || s * 160L >= (long) LEAST_DP * dpi) return dpi;
        return Math.max(1, s * 160 / WANT_DP);
    }

    /** the same for a page that is one wide box: a short side over MOST_DP gets WANT_DP too, the size these pages were drawn for */
    public static int boxDensity(int w, int h, int dpi) {
        int s = Math.min(w, h);
        if (s <= 0 || dpi <= 0 || s * 160L <= (long) MOST_DP * dpi) return density(w, h, dpi);
        return Math.max(1, s * 160 / WANT_DP);
    }

    /** a side of dp at density from, in the dp of density to (the same px) */
    static int dp(int dp, int from, int to) { return dp <= 0 || to <= 0 ? dp : (int) ((long) dp * from / to); }

    /** base itself on a screen of a usual density, else one whose dp fit the screen */
    public static Context fit(Context base) { return at(base, wanted(base, false)); }

    /** fit for a page that is one wide box */
    public static Context box(Context base) { return at(base, wanted(base, true)); }

    private static Context at(Context base, int d) {
        Configuration now = base.getResources().getConfiguration();
        float letters = letters(now.fontScale);
        if (d == now.densityDpi && letters == now.fontScale) return base;
        Configuration cfg = new Configuration(now);
        cfg.fontScale = letters;
        if (d == now.densityDpi) return base.createConfigurationContext(cfg);
        cfg.densityDpi = d;
        cfg.screenWidthDp = dp(now.screenWidthDp, now.densityDpi, d);
        cfg.screenHeightDp = dp(now.screenHeightDp, now.densityDpi, d);
        cfg.smallestScreenWidthDp = dp(now.smallestScreenWidthDp, now.densityDpi, d);
        // the framework's dialogs take their widths from the size class
        cfg.screenLayout = now.screenLayout & ~Configuration.SCREENLAYOUT_SIZE_MASK | Configuration.SCREENLAYOUT_SIZE_LARGE;
        return base.createConfigurationContext(cfg);
    }

    private static int wanted(Context c, boolean box) {
        int dpi = c.getResources().getConfiguration().densityDpi;
        android.graphics.Point p = new android.graphics.Point();
        try {   // the whole screen: a system bar takes dp from the configuration, not from the TV
            ((android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p);
        } catch (RuntimeException e) {
            android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
            p.set(m.widthPixels, m.heightPixels);
        }
        return box ? boxDensity(p.x, p.y, dpi) : density(p.x, p.y, dpi);
    }

    /**
     * A web view counts its page's px in the TV's own density, whatever its context says. On a fitted screen the page is told the density it is drawn
     * for (&fit=, read in the page's head), and the view lets the page set its scale. Any other screen: the address as it is.
     */
    public static String page(android.webkit.WebView web, String url) {
        float d = web.getResources().getDisplayMetrics().density;
        android.content.Context app = web.getContext().getApplicationContext();
        if (app == null || wanted(app, false) == app.getResources().getConfiguration().densityDpi) return url;
        web.getSettings().setTextZoom(100);   // as every page of ours: never the TV's font size
        web.getSettings().setUseWideViewPort(true);
        return url + (url.indexOf('#') < 0 ? "#" : "&") + "fit=" + d;
    }
}
