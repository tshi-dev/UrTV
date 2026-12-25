package sa.urtv.screensaver;

/**
 * 4.4 «صور ليلية» (docs/FEATURES.md): from Isha to Fajr by the city's own prayer times, or from 20:00 to 05:00 while no city was chosen or its times are not
 * known, the home and the screensaver show only pictures that are dark themselves, with the words in a soft warm white. Off by default. Our own dark
 * photos are assets/night (tests/night_pics_test.py measures them); a person's are measured once each (OwnDark). The page has the same rule (nightNow).
 * No Android in here; the same file in the screensaver and the home (tests/night_pics_test.py compares them).
 */
public final class NightPics {
    private NightPics() { }

    /** the page's address says it only while it is on: 1 by the city's prayer times, 2 by the clock (no city was ever chosen) */
    public static final String KEY = "nightpics", TIMES = "1", CLOCK = "2";
    /** by the clock: from 20:00 to 05:00, minutes of the day */
    public static final int FROM = 20 * 60, TO = 5 * 60;
    /** the clock and the words, and the quieter second words */
    public static final int INK = 0xFFC9C1B4, SOFT = 0xFFB8B0A3;
    /** black over an app's tile: 72 percent of its light is left */
    public static final int TILE = 0x47000000;
    /** a photo is dark when the mean of its pixels' own light (0 black, 1 white, linear) is not over this */
    public static final double DARK = 0.07;
    /** as many dark photos of a person's own are enough to show theirs alone (or all of them, when they have fewer) */
    public static final int ENOUGH = 3;

    /** what a settings fragment says: TIMES, CLOCK or null (off, or an older screensaver) */
    public static String said(String fragment) {
        if (fragment == null) return null;
        for (String p : fragment.split("&")) if (p.startsWith(KEY + "=")) { String v = p.substring(KEY.length() + 1); return TIMES.equals(v) || CLOCK.equals(v) ? v : null; }
        return null;
    }

    /** is it night at {@code now}? {@code fajr} and {@code isha}: today's in the city, epoch millis (0: not known); {@code minute}: the city's minute of the day */
    public static boolean night(String said, long now, long fajr, long isha, int minute) {
        if (said == null) return false;
        if (TIMES.equals(said) && fajr > 0 && isha > fajr) return now < fajr || now >= isha;
        return minute >= FROM || minute < TO;
    }

    /** the mean light of a picture (ARGB pixels), 0 to 1 */
    public static double light(int[] px) {
        if (px == null || px.length == 0) return 1;
        double sum = 0;
        for (int p : px) sum += 0.2126 * LINEAR[(p >> 16) & 255] + 0.7152 * LINEAR[(p >> 8) & 255] + 0.0722 * LINEAR[p & 255];
        return sum / px.length;
    }
    private static final double[] LINEAR = new double[256];
    static { for (int c = 0; c < 256; c++) { double v = c / 255.0; LINEAR[c] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); } }

    public static boolean dark(double light) { return light <= DARK; }

    /** only their own dark photos: they asked for theirs alone, and enough of them are dark; else ours come with them, never a bright one */
    public static boolean alone(int dark, int all, boolean only) { return only && dark > 0 && (dark >= ENOUGH || dark == all); }

    /** "1,4,7" as numbers from 1 to {@code all}; anything else is left out */
    public static int[] numbers(String list, int all) {
        int[] out = new int[Math.max(0, all)];
        int n = 0;
        if (list != null) for (String s : list.split(",")) {
            int v;
            try { v = Integer.parseInt(s.trim()); } catch (NumberFormatException e) { continue; }
            if (v >= 1 && v <= all && n < out.length) out[n++] = v;
        }
        return java.util.Arrays.copyOf(out, n);
    }
}
