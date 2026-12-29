package sa.urtv.screensaver;

/**
 * 4.4 «مكان جلوسك» (the owner, 26 Dec 2026: «let's link it with how far are you»): one setting for the size of everything of ours, asked as how far the person sits
 * from the TV. No scale of its own: the words follow through the font scale every page of ours already reads and is tested with up to 1.3 (S.wrap), the
 * home's icons and tiles through FavBar.sit, the cards through their size step («حجم البطاقات»), the page through #sit=. «المعتاد» is today's size to the pixel:
 * every number is 1 and nothing is touched. No Android but the last method (tests/SitSizeRun.java). The screensaver's copy is the same file.
 */
public final class SitSize {
    private SitSize() { }

    /** nearer than two metres, two to three, three to four, farther */
    public static final String NEAR = "near", USUAL = "usual", FAR = "far", FARTHER = "farther";
    static final String[] ALL = {NEAR, USUAL, FAR, FARTHER};
    /** the largest words of ours the pages are drawn for; the TV's own setting may already ask for more */
    static final float MOST = 1.3f;

    /** a stored or sent word as one of the four; anything else is «المعتاد» */
    public static String of(String v) { for (String s : ALL) if (s.equals(v)) return s; return USUAL; }

    /** the word in a fragment («&sit=far»); «المعتاد» is never sent */
    static String fromFragment(String f) {
        int at = f == null ? -1 : f.startsWith("sit=") ? 0 : f.indexOf("&sit=") + 1;
        if (at < 0 || at == 0 && !f.startsWith("sit=")) return USUAL;
        int end = f.indexOf('&', at);
        return of(f.substring(at + 4, end < 0 ? f.length() : end));
    }

    static float words(String v) { return NEAR.equals(v) ? 0.9f : FAR.equals(v) ? 1.15f : FARTHER.equals(v) ? MOST : 1f; }

    /** icons, tiles and the apps' row */
    static float things(String v) { return NEAR.equals(v) ? 0.88f : FAR.equals(v) ? 1.1f : FARTHER.equals(v) ? 1.2f : 1f; }

    /** the font scale of a page of ours on a TV whose own is {@code tv}: both together, never over MOST for ours, and never smaller than the person set it on the TV itself */
    static float font(float tv, String v) {
        float k = words(v);
        if (k == 1f || tv <= 0f) return tv;
        if (k < 1f) return tv > 1f ? tv : tv * k;   // large letters were asked for on the TV: a near seat does not take them away
        return Math.max(tv, Math.min(MOST, tv * k));
    }

    /** the context with our font scale; the very same one at «المعتاد» */
    static android.content.Context fit(android.content.Context c, String v) {
        android.content.res.Configuration now = c.getResources().getConfiguration();
        float f = font(now.fontScale, v);
        if (f == now.fontScale) return c;
        android.content.res.Configuration cfg = new android.content.res.Configuration(now);
        cfg.fontScale = f;
        return c.createConfigurationContext(cfg);
    }
}
