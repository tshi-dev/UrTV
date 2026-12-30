package sa.urtv.screensaver;

import java.util.Map;

/**
 * R-1561 (the owner, 29 Dec 2026): «كنبة» and «tvOS» are ONE look of the home, «رَحب», and what differed between them are choices inside it. Its stored key is
 * «couch», as it was, so a TV that is on it keeps every pixel. A TV that a beta put on the other key ("tvos") moves once to the one look with the choices
 * nearest to what it had (MOVED): in its settings, in the looks kept beside them (LookKeep, «lookPrev») and in a backup made before.
 * Each choice is stored once: here, and for two of them in the setting that was there already (cardsPlace, cardGlass). No Android in here.
 */
final class OneLook {
    private OneLook() { }

    /** the stored key, the one it took in, and the name everywhere it shows (the fatha belongs to it) */
    static final String KEY = "couch", OLD = "tvos", NAME = S.n("رَحب");

    /** the settings of its own: where the cards were before they were hidden; the weather and the prayer in the line above the clock while they are; the clock; the bar; its icons; the bar in the cards' glass */
    static final String WERE = "cardsWere", LINE = "cardsLine", CLOCK = "roomClock", BAR = "roomBar", ICONS = "roomIcons", GLASS = "barGlass";
    /** all of them, for the looks that are kept (LookKeep.MORE, Prefs.PREV_KEYS) */
    static final String[] KEYS = {LINE, WERE, CLOCK, BAR, ICONS, GLASS};

    /** the rows, in their order: the key a row is written by ("room_" + it: ConfigProvider, SaverReceiver), and its values; the glass has the cards' three */
    static final String[] ROWS = {"cards", "clock", "bar", "glass", "icons"};
    static final String[][] VALUES = {{"shown", "hidden"}, {"tall", "natural"}, {"wide", "fit"}, {"dark", "clear", "liquid"}, {"wide", "square"}};
    /** the names of the rows and of the values, as the approved picture has them */
    static final String[] NAMES = {S.n("البطاقات"), S.n("الساعة"), S.n("عرض الشريط"), S.n("زجاج الشريط"), S.n("الأيقونات")};
    static final String[][] SAID = {{S.n("ظاهرة"), S.n("مخفية")}, {S.n("طويلة"), S.n("عادية")}, {S.n("عريض"), S.n("على قد التطبيقات")}, {S.n("داكن"), S.n("شفاف"), S.n("سائل")}, {S.n("عريضة"), S.n("مربعة")}};
    /** what the row in focus does, one plain line for each value; the glass on a weak TV is one plain colour (WEAK) */
    static final String[][] LINES = {
        {S.n("بطاقاتك فوق التطبيقات"), S.n("الطقس والصلاة الجاية فوق الساعة")}, {S.n("أرقام طويلة وكبيرة"), S.n("أرقام بشكلها العادي")}, {S.n("من أول الشاشة إلى آخرها"), S.n("بعرض تطبيقاتك بس")},
        {S.n("زجاج داكن هادي"), S.n("صورتك تبان من وراه"), S.n("أصفى زجاج، وحوافه تلمع")}, {S.n("كل تطبيق بصورته العريضة"), S.n("كل تطبيق في مربع")}};
    static final String[] WEAK = {S.n("لون داكن سادة"), S.n("لون سادة أفتح شوي"), S.n("أفتح لون سادة")};
    /** the bar's glass until one is chosen, and with the cards on the screen: they have the same */
    static final String GLASS_OWN = S.n("زجاج الشكل نفسه"), WITH_CARDS = S.n("%s، والبطاقات مثله"), GLASS_NONE = S.n("حسب الشكل");
    /** the row's line for the value {@code k} (-1: none is chosen); what is joined with a card's name is said by the caller (S.t) */
    static String line(int row, int k, boolean weak) { return k < 0 ? GLASS_OWN : row == 3 && weak ? WEAK[k] : LINES[row][k]; }
    /** the value after this one, the first after the last */
    static String after(int row, String value) { return VALUES[row][(java.util.Arrays.asList(VALUES[row]).indexOf(value) + 1) % VALUES[row].length]; }

    /** «رجّع الأصل» */
    static final String RESET = "reset";

    /** what the look that was «tvOS» becomes: no cards (the weather and the prayer in the line), the clock in its letters' own shape, a bar as wide as its apps */
    static final String[][] MOVED = {{"cardsPlace", "none"}, {LINE, "on"}, {CLOCK, "natural"}, {BAR, "fit"}};

    static int number(String key) { return java.util.Arrays.asList(ROWS).indexOf(key); }
    static boolean may(String row, String value) { int i = number(row); return RESET.equals(row) || i >= 0 && java.util.Arrays.asList(VALUES[i]).contains(value); }

    /** a stored key of a look as it is called now */
    static String now(String key) { return OLD.equals(key) ? KEY : key; }
    private static String lines(String v) { return ("\n" + v).replace("\nlayout=" + OLD, "\nlayout=" + KEY).substring(1); }

    /** R-1766: the old look is the person's own home under another look that is on: its choices are noted now (only this look reads them), and that home comes back as it was. With this very look on, its screen stays as it is */
    private static boolean under(String before, String layout) { return before != null && ("\n" + before + "\n").contains("\nlayout=" + OLD + "\n") && !KEY.equals(layout); }

    /** a look as its settings (their names in {@code layout} and {@code preset}) said in today's words; true: it was the old one and is moved */
    static boolean move(Map<String, String> v, String layout, String preset) {
        boolean on = OLD.equals(v.get(layout)) || OLD.equals(v.get(preset));
        String before = v.get("presetBefore");
        if (OLD.equals(v.get(layout))) v.put(layout, KEY);
        if (OLD.equals(v.get(preset))) v.put(preset, KEY);
        for (String k : new String[] {"presetApplied", "presetBefore"}) if (v.get(k) != null) v.put(k, lines(v.get(k)));
        String were = v.get("cardsPlace");
        boolean under = !on && under(before, v.get(layout));
        if ((on || under) && were != null && !"none".equals(were)) v.put(WERE, were);
        if (on || under) for (String[] m : MOVED) v.put(m[0], m[1]);
        return on;
    }

    /** the look before this one as Prefs keeps it («lookPrev»: a line each, "#" before a stored setting, its own new lines written \n) */
    static String moveBefore(String whole) {
        if (whole == null || !whole.contains("=" + OLD)) return whole;
        boolean on = ("\n" + whole + "\n").contains("\n#preset=" + OLD + "\n") || ("\n" + whole).contains("\nlayout=" + OLD + "\n");
        String own = null, layout = null, were = null;
        for (String l : whole.split("\n")) {
            if (l.startsWith("#presetBefore=")) own = l.substring(14).replace("\\n", "\n");
            if (l.startsWith("layout=")) layout = l.substring(7);
            if (l.startsWith("#cardsPlace=")) were = l.substring(12);
        }
        on |= under(own, layout);
        StringBuilder b = new StringBuilder();
        String said = ("\n" + whole).replace("layout=" + OLD, "layout=" + KEY).replace("\n#preset=" + OLD, "\n#preset=" + KEY).substring(1);
        for (String l : said.split("\n")) {   // R-1766: each setting once, or the look that is on would never be the same as this one («الشكل السابق» stayed there)
            boolean again = l.startsWith("#" + WERE + "=");
            for (String[] m : MOVED) again |= l.startsWith("#" + m[0] + "=");
            if (!on || !again) b.append(b.length() == 0 ? "" : "\n").append(l);
        }
        if (on) for (String[] m : MOVED) b.append("\n#").append(m[0]).append('=').append(m[1]);
        if (on && were != null && !"none".equals(were) && !"\u0000".equals(were)) b.append("\n#").append(WERE).append('=').append(were);
        return b.toString();
    }
}
