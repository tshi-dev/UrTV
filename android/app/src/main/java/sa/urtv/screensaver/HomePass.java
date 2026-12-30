package sa.urtv.screensaver;

/**
 * R-1450 from the home to the screensaver as one screen: which of the page's addresses is the photo the home shows, and whether the page would show it now. The home's name for a
 * photo is checked as anything from outside is. "": not this one, so the screensaver opens as it always did. No Android in it (tests/HomePassRun.java).
 */
final class HomePass {
    private HomePass() { }
    /** the page's own address for our photos, whatever the build (PhotoCache answers it from the disk) */
    static final String REPO = "https://raw.githubusercontent.com/tshi-dev/UrTV/master/";

    /**
     * name: «n» while it is night at the home by «صور ليلية» (the page has the same rule), else «d»; today's Fajr and Isha as the home has them (epoch millis, 0: none);
     * then the home's key of the photo: «d:0:0:photo:h1.jpg»
     */
    private static java.util.regex.Matcher parts(String name) { return name == null || name.length() > 160 ? null : match("([nd]):([0-9]{1,13}):([0-9]{1,13}):(.+)", name); }

    /**
     * the saver's own sum of the night, at the moment it shows, against what the home said: false when the two differ, or it cannot be known here. said: the page's nightpics;
     * minute: the city's minute of the day
     */
    static boolean now(String name, String url, long now, int minute) {
        java.util.regex.Matcher m = parts(name);
        if (m == null || url == null) return false;
        String said = NightPics.said(url.substring(url.indexOf('#') + 1));
        long fajr = Long.parseLong(m.group(2)), isha = Long.parseLong(m.group(3));
        if (NightPics.TIMES.equals(said) && (isha <= fajr || !today(fajr, now, minute) || !today(isha, now, minute))) return false;   // no times, or another day's: the page goes by the clock then
        return NightPics.night(said, now, fajr, isha, minute) == m.group(1).equals("n");
    }

    private static boolean today(long at, long now, int minute) { long m = minute + (at - now) / 60_000; return at > 0 && m >= 0 && m < 24 * 60; }

    static String address(String name, String url) {
        java.util.regex.Matcher all = parts(name);
        if (all == null || url == null) return "";
        String key = all.group(4);
        if ("frame".equals(OpenClock.value(url, "design"))) return "";   // its photo is a picture on a wall
        String mode = OpenClock.value(url, "ownmode");
        int own = number(OpenClock.value(url, "own"));
        boolean night = all.group(1).equals("n"), only = own > 0 && "only".equals(mode), ours = !"0".equals(OpenClock.value(url, "ours"));
        if (night && !OpenClock.value(url, "nightpics").matches("[12]")) return "";   // the two do not agree
        int[] dark = night && !"album".equals(mode) ? NightPics.numbers(OpenClock.value(url, "owndark"), own) : new int[0];
        if (night) only = NightPics.alone(dark.length, own, only);
        java.util.regex.Matcher m = match("bundled:night/([A-Za-z0-9_-]{1,60}\\.jpg)", key);
        if (m != null) return night && !only ? REPO + "assets/night/" + m.group(1) : "";
        m = match("own:([1-9][0-9]{0,2}):[0-9-]{1,20}", key);
        if (m != null) {
            int n = Integer.parseInt(m.group(1));
            boolean in = !night && own >= n && !"album".equals(mode);
            for (int d : dark) in |= d == n;   // at night only their dark ones
            return in ? PhotoCache.OWN + n + ".jpg" : "";
        }
        if (only || night) return "";   // the packs and our day photos rest at night
        m = match("bundled:wallpapers/([A-Za-z0-9_-]{1,60}\\.jpg)", key);
        if (m != null) return ours ? "/" + m.group(1) : "";   // the page finds its own bundled ones by the end of the address
        m = match("photo:([A-Za-z0-9_-]{1,60}\\.jpg)", key);
        if (m != null) return ours ? REPO + "photos/" + m.group(1) : "";
        m = match("pack:([a-z][a-z0-9-]{1,30}):([1-9][0-9]{0,2})", key);
        if (m == null) return "";
        for (String p : OpenClock.value(url, "packs").split(",")) {
            int c = p.indexOf(':');
            if (c > 0 && p.substring(0, c).equals(m.group(1)) && number(p.substring(c + 1)) >= Integer.parseInt(m.group(2))) return PhotoCache.PACKS + m.group(1) + "/" + m.group(2) + ".jpg";
        }
        return "";
    }

    /** the address before the settings are read, to begin with its photo at once; address() has the last word */
    static String likely(String name) {
        String[] p = name == null ? new String[0] : name.split(":", 6);
        return address(name, "#own=999&nightpics=1" + (p.length == 6 && p[3].equals("pack") ? "&packs=" + p[4] + ":999" : "") + (p.length == 6 && p[3].equals("own") ? "&owndark=" + p[4] : ""));
    }

    /** the revision of the person's photos this name was given under; null: not one of theirs. After a photo is deleted the others move up: the same number is another photo */
    static String revision(String name) {
        java.util.regex.Matcher all = parts(name), m = all == null ? null : match("own:[0-9]{1,3}:([0-9-]{1,20})", all.group(4));
        return m == null ? null : m.group(1);
    }

    private static java.util.regex.Matcher match(String p, String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(p).matcher(s);
        return m.matches() ? m : null;
    }

    private static int number(String s) { return s.matches("[0-9]{1,4}") ? Integer.parseInt(s) : 0; }

    /** how black, and the shade: from the note of the last picture («address dark veil»); null: this TV has not shown the page yet, or it cannot be read */
    static float[] shade(String made) {
        String[] p = made == null ? new String[0] : made.split(" ");
        if (p.length < 3 || !p[p.length - 2].matches("[01](\\.[0-9]{1,6})?") || !p[p.length - 1].matches("true|false")) return null;
        return new float[] {Float.parseFloat(p[p.length - 2]), "true".equals(p[p.length - 1]) ? 1 : 0};
    }
}
