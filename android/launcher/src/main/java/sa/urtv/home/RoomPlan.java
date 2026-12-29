package sa.urtv.home;

import java.util.Arrays;

/**
 * R-1561 (the owner, 29 Dec 2026): the choices of the one look «رَحب» (stored as «couch»; CouchPlan has its numbers) as this home draws them. The screensaver app
 * keeps each of them once (its OneLook and Prefs.room) and says them in one line, ConfigProvider's «room»: only what is not as the look always was, so "" is that
 * look to the pixel. Here too are the words of «شكل الشاشة» (RoomBox), the same as in the app's own OneLook: tests/one_look_test.py compares the two.
 * Numbers are px of the 1920 x 1080 screen, the approved pictures' own. No Android in here.
 */
final class RoomPlan {
    /** the look that was «tvOS» in the betas ("tvos"), as an app that still says it is read: no cards, the clock in its letters' own shape, a bar as wide as its apps */
    static final String KEY = "couch", OLD = "tvos", MOVED = "line=1;clock=natural;bar=fit;", NAME = S.n("رَحب"), TITLE = S.n("شكل الشاشة"), RESET = "reset", RESET_NAME = S.n("رجّع الأصل");

    static final String[] ROWS = {"cards", "clock", "bar", "glass", "icons"};
    static final String[][] VALUES = {{"shown", "hidden"}, {"tall", "natural"}, {"wide", "fit"}, {"dark", "clear", "liquid"}, {"wide", "square"}};
    static final String[] NAMES = {S.n("البطاقات"), S.n("الساعة"), S.n("عرض الشريط"), S.n("زجاج الشريط"), S.n("الأيقونات")};
    static final String[][] SAID = {{S.n("ظاهرة"), S.n("مخفية")}, {S.n("طويلة"), S.n("عادية")}, {S.n("عريض"), S.n("على قد التطبيقات")}, {S.n("داكن"), S.n("شفاف"), S.n("سائل")}, {S.n("عريضة"), S.n("مربعة")}};
    static final String[][] LINES = {
        {S.n("بطاقاتك فوق التطبيقات"), S.n("الطقس والصلاة الجاية فوق الساعة")}, {S.n("أرقام طويلة وكبيرة"), S.n("أرقام بشكلها العادي")}, {S.n("من أول الشاشة إلى آخرها"), S.n("بعرض تطبيقاتك بس")},
        {S.n("زجاج داكن هادي"), S.n("صورتك تبان من وراه"), S.n("أصفى زجاج، وحوافه تلمع")}, {S.n("كل تطبيق بصورته العريضة"), S.n("كل تطبيق في مربع")}};
    static final String[] WEAK = {S.n("لون داكن سادة"), S.n("لون سادة أفتح شوي"), S.n("أفتح لون سادة")};
    static final String GLASS_OWN = S.n("زجاج الشكل نفسه"), WITH_CARDS = S.n("%s، والبطاقات مثله"), GLASS_NONE = S.n("حسب الشكل");

    static String line(int row, int k, boolean weak) { return k < 0 ? GLASS_OWN : row == 3 && weak ? WEAK[k] : LINES[row][k]; }
    /** the value after the one that is number {@code k} of its row (-1: none is chosen), the first after the last */
    static String after(int row, int k) { return VALUES[row][(k + 1) % VALUES[row].length]; }

    /**
     * Which value of each row is on now, by its number (-1: none is chosen). {@code place}: where the cards are, {@code cards}: how many there are, {@code level}: the
     * cards' glass (GlassStyle.cardGlass). A bar nobody chose is what the look makes of it now: its two edges with two cards or more on it.
     */
    int[] on(String place, int cards, int level) {
        boolean hidden = CouchPlan.NONE.equals(place) || cards == 0;
        return new int[] {hidden ? 1 : 0, natural ? 1 : 0, bar.isEmpty() ? !hidden && cards > 1 ? 0 : 1 : fit() ? 1 : 0, glass ? level : -1, wide ? 0 : 1};
    }

    // ---- as this home draws it

    /** the cards were hidden in «شكل الشاشة»: the weather and the next prayer go in the line above the clock, and the bar is the approved picture's lower one */
    final boolean line;
    /** the clock in its letters' own shape */
    final boolean natural;
    /** the apps in their wide pictures */
    final boolean wide;
    /** the bar wears the glass the person chose (the cards' one setting) */
    final boolean glass;
    /** "wide", "fit", or "" as the look always was: its two edges with two cards or more over it, else as wide as its apps */
    final String bar;
    private final String said;

    private RoomPlan(String said) {
        this.said = said == null ? "" : said;
        line = has("line=1");
        natural = has("clock=natural");
        wide = has("icons=wide");
        glass = has("glass=1");
        bar = has("bar=wide") ? "wide" : has("bar=fit") ? "fit" : "";
    }

    private boolean has(String one) { return Arrays.asList(said.split(";")).contains(one); }

    /** the look as it always was */
    static final RoomPlan WAS = new RoomPlan("");
    static RoomPlan of(String said) { return said == null || said.isEmpty() ? WAS : new RoomPlan(said); }

    boolean fit() { return "fit".equals(bar); }
    /** another look of the backdrop, the clock and the words over it: the home's look is made again for it; anything else is the bar's own */
    boolean sameScene(RoomPlan o) { return natural == o.natural && line == o.line; }
    boolean same(RoomPlan o) { return sameScene(o) && wide == o.wide && glass == o.glass && bar.equals(o.bar); }

    // ---- the bar. With the cards over it: the look's own measures (CouchPlan); alone: the approved picture's (a.png)

    int trayH() { return line ? 148 : CouchPlan.TRAY_H; }
    int trayBottom() { return line ? 32 : CouchPlan.TRAY_BOTTOM; }
    int trayX() { return line ? 24 : CouchPlan.TRAY_X; }
    int gap() { return line ? 22 : CouchPlan.ICON_GAP; }
    int radius() { return line ? 27 : CouchPlan.ICON_RADIUS; }
    float focus() { return line ? 1.2f : CouchPlan.FOCUS; }
    int lift() { return line ? 6 : CouchPlan.lift(); }
    /** the ring round the focused icon: with its name over it the size and the shadow are enough */
    boolean ring() { return !line; }
    /** a square; at the largest «مكان جلوسك» the grown one still stands inside the bar */
    int icon() { return line ? Math.round(108 * Math.min(1.04f, CouchPlan.sit)) : CouchPlan.icon(); }
    /** an app's cell: its square, or its picture 16 wide and 9 high */
    int cell() { return wide ? Math.round(icon() * 16 / 9f) : icon(); }
    float trayY() { return (trayH() - icon()) / 2f; }

    /** the bar's box for {@code apps} apps and {@code own} squares of its own after them (settings, all apps) over {@code cards} cards: {left, width, gap} on a 1920 wide screen; more than it holds scroll in it */
    int[] tray(int apps, int own, int cards) {
        int n = Math.max(1, apps + own), icons = apps + own < 1 ? icon() : apps * cell() + own * icon(), all = icons + (n - 1) * gap() + 2 * trayX();
        int w = "wide".equals(bar) || bar.isEmpty() && cards >= 2 ? CouchPlan.WIDTH : Math.min(CouchPlan.WIDTH, all), g = gap();
        if (n > 1 && all < w) g = Math.min(CouchPlan.ICON_GAP_MAX, (w - 2 * trayX() - icons) / (n - 1));
        return new int[] {(1920 - w) / 2, w, g};
    }

    // ---- the top and the clock

    /** the one button: its size, how far from the edge, how far from the top; the words' line height, and their middle */
    static final int BUTTON = 80, SIDE = 84, BUTTON_TOP = 58, WORDS = 30, WORDS_PITCH = 40, WORDS_MID = BUTTON_TOP + BUTTON / 2;
    int button() { return natural ? BUTTON : CouchPlan.BUTTON; }
    int side() { return natural ? SIDE : CouchPlan.SIDE; }
    int buttonTop() { return natural ? BUTTON_TOP : CouchPlan.BUTTON_TOP; }

    /** the digits' box {left, top, right, bottom} on a w x h screen until they are drawn */
    int[] clockBox(int w, int h, int aside) {
        if (!natural) return CouchPlan.clockBox(w, h, aside);
        int half = CouchPlan.px(CouchPlan.NATURAL_HALF, h), mid = w / 2 + CouchPlan.px(aside, h);
        return new int[] {mid - half, CouchPlan.px(CouchPlan.NATURAL_TOP - 24, h), mid + half, CouchPlan.px(CouchPlan.NATURAL_TOP + CouchPlan.NATURAL + 12, h)};
    }
}
