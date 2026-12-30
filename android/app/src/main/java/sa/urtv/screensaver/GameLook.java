package sa.urtv.screensaver;

import android.content.Context;

/**
 * The colours of the family games, the «ورقة» look (design/43 quiz-B*, docs/GAMES-KIT.md): paper, ink, deep green, saffron, a coral for «wrong» and the
 * last seconds, a green for «right». Two sets: PAPER (day; the approved look, the one «الأسرع» has always had) and NIGHT (the same paper at night: ink
 * ground, bone words, the same green block and saffron). A game never writes a colour of its own: it reads `L.paper`, `L.ink`… from its base class.
 * Which set a TV shows is decided in ONE place, `of`.
 */
final class GameLook {
    final boolean night;
    /** the ground, the words and lines, a raised tile, the question block, the block's quiet ticks */
    final int paper, ink, tile, deep, tickOff;
    /** saffron (picked, the timer), what is written on saffron, on the green block and on an ink-filled (focused) shape */
    final int saff, onSaff, onDeep, onInk;
    /** right, wrong / hurry */
    final int ok, pink;
    /** the sides' colours (teams or players): ten */
    final int[] sides;

    private GameLook(boolean night, int paper, int ink, int tile, int deep, int tickOff, int saff, int onSaff, int onDeep, int ok, int pink, int[] sides) {
        this.night = night; this.paper = paper; this.ink = ink; this.tile = tile; this.deep = deep; this.tickOff = tickOff; this.saff = saff; this.onSaff = onSaff; this.onDeep = onDeep;
        this.onInk = paper; this.ok = ok; this.pink = pink; this.sides = sides;
    }

    /** the sides' colours by day: the eight of «الأسرع», then two more for a tenth player */
    static final int[] SIDES = {0xFF5AA9F0, 0xFFF2705A, 0xFF7BD88F, 0xFFC28BFF, 0xFFFFD15C, 0xFF4FD1C5, 0xFFFFB86B, 0xFF8FD6FF, 0xFFE58FB8, 0xFFB7C76A};
    /** the same ten dimmed a step for the night (still ten different hues, each at least 5:1 on every night ground) */
    static final int[] SIDES_NIGHT = {0xFF6FA3D4, 0xFFDE7B66, 0xFF7FC08C, 0xFFB195DE, 0xFFE0C06A, 0xFF5BBDB3, 0xFFE0A56E, 0xFF8DBFDE, 0xFFD595B4, 0xFFAEBB72};

    /** the day look: the approved paper (design/43 quiz-B*) */
    static final GameLook PAPER = new GameLook(false, 0xFFECEDEF, 0xFF14161A, 0xFFFCFCFD, 0xFF0E5A45, 0xFF0A4A39, 0xFFF2A93B, 0xFF16140F, 0xFFFFFFFF, 0xFF17A673, 0xFFE4572E, SIDES);
    /** the night looks (games/design/night-4-palettes.png, games/PLAN-NIGHT-PHONE.md): A warm charcoal (the default), B blue-black, C dim sepia; not pure black on white */
    static final GameLook[] NIGHTS = {
        new GameLook(true, 0xFF1E2126, 0xFFEEF0F2, 0xFF25292F, 0xFF11503F, 0xFF0C3C30, 0xFFE3A33F, 0xFF1A160F, 0xFFFFFFFF, 0xFF25805F, 0xFFD9694C, SIDES_NIGHT),
        new GameLook(true, 0xFF12161C, 0xFFE6E9EE, 0xFF1E242C, 0xFF0F4D4A, 0xFF0B3A38, 0xFFE0A83E, 0xFF14120E, 0xFFF1F4F7, 0xFF217257, 0xFFD9694C, SIDES_NIGHT),
        new GameLook(true, 0xFF24201A, 0xFFE8DCC4, 0xFF332D25, 0xFF1F5A43, 0xFF174632, 0xFFD99A3A, 0xFF1A1409, 0xFFF3EBDA, 0xFF23785C, 0xFFD2694A, SIDES_NIGHT)};

    /** rc7 (the owner: one theme everywhere): the games' default when the person never chose «ليلي» — the soft dark of docs/design/THEME.md (slate #1E2126, box #25292F, soft white), with «الإضاءة» light giving the paper; not one of the three night palettes of the picker */
    static final GameLook SLATE = new GameLook(true, 0xFF1E2126, 0xFFEEF0F2, 0xFF25292F, 0xFF11503F, 0xFF0C3C30, 0xFFE3A33F, 0xFF1A160F, 0xFFFFFFFF, 0xFF25805F, 0xFFD9694C, SIDES_NIGHT);

    /** the approved look of the page, the joining and the whole-phone games (docs/GAMES-LOOK.md): the same by day and by night, a place has its own light */
    static final int SAND = 0xFFEFE8DA, CARD = 0xFFFBF8F1, WORD = 0xFF16140F, GOLD = 0xFFF2A93B, WHITE = 0xFFFFFFFF, FELT = 0xFF14735A, FELT_DARK = 0xFF0F5B47, PALE = 0xFFD6EBE2, STONE = 0xFFE4DAC6,
        BRICK = 0xFFB8432E, BRICK_DARK = 0xFF8F3120, FLOOR = 0xFF6E211B, NIGHT_GROUND = 0xFF24201A, SWITCH_ON = 0xFF1F7A5C, LAMP = 0xFFFFD15C, FOOT = 0xFFCFC4AC, LEAF = 0xFF7BD88F, PIN = 0xFFC98A1E,
        VILLAGE_NIGHT = 0xFF241A3C, VILLAGE_DAY = 0xFF7E4A22, MOON = 0xFFFFE9B8,   // «الذيب بيننا»: the dune by night, and its shadow in the morning (white words stand on both)
        GREEN_DEEP = 0xFF0A3027, CLAY_DEEP = 0xFF4A200C;   // the cards on the ground of «من القارئ؟» and of «من قالها؟»
    /** «دومينو»: the plain ground under the wooden table, the other players' cards, the tray and its edge, a stone's side, its line, the side of the chosen one, a stone that does not fit and its side, the back of a stone, its side and its mark */
    static final int WOOD = 0xFF5A371E, SEAT = 0xFF8C3227, TRAY = 0xFF4A2A15, TRAY_EDGE = 0xFF8A5A35, STONE_SIDE = 0xFFC9BB9F, STONE_LINE = 0xFF8E8268, STONE_ON = 0xFFB97511, STONE_OFF = 0xFFB9AC97, STONE_OFF_SIDE = 0xFF8D7F66, STONE_BACK = 0xFFEADFC8, STONE_BACK_SIDE = 0xFF8F8065, STONE_MARK = 0xFFB94632;
    /** «خلية الحروف»: the dark between the cells, the teams' cards, paper with its foot, the foot of saffron, a button with its foot, the band's ground */
    static final int HIVE_GAP = 0xFF16202E, HIVE_BLUE = 0xFF2E78BD, HIVE_RED = 0xFFB94632, HIVE_PAPER = 0xFFFFFDF8, HIVE_PAPER_FOOT = 0xFFD8CDB8, HIVE_GOLD_FOOT = 0xFFB97511, HIVE_TILE = 0xFF235887, HIVE_TILE_FOOT = 0xFF143A5D, HIVE_BAND = 0xFF7A1F17;
    /** its cells {face, soft edge, foot}: free, team 1's, team 2's, the one in focus; then the outer ones {face, edge}: right and left, above and below, and a letter's place behind the kit's pages. At the end the same go dark round the chain: {face, edge, letter} and {face, edge} */
    static final int[][] HIVE_CELL = {{0xFFFFFDF8, 0xFFE3D8C2, 0xFFBFB299}, {0xFF2E8BE6, 0xFF7DBBF7, 0xFF1B5EA3}, {0xFFE4573F, 0xFFF79A86, 0xFF9C3322}, {0xFFF6AE3C, 0xFFFFE3AE, 0xFFB97511}},
        HIVE_OUT = {{0xFF1D4E80, 0xFF2C639B}, {0xFF9E3A2A, 0xFFB64B38}, {0xFF22303F, 0xFF465A70}},
        HIVE_WON = {{0xFF22303F, 0xFF465A70, 0xFF9FB0C2}, {0xFF1F5A94, 0xFF3F7DBB, 0xFFA9CBEE}, {0xFF6B2A2A, 0xFF98463F, 0xFFE3ABA0}}, HIVE_OUT_WON = {{0xFF143A60, 0xFF1D4B78}, {0xFF4A2027, 0xFF5E2A31}};
    /** the light round the winning chain, and the card of the team that lost, team 1's and team 2's */
    static final int[] HIVE_GLOW = {0xFF8CC6FF, 0xFFFFB3A3}, HIVE_LOST = {0xFF1F4A78, 0xFF7A3029};
    /** «الكلمة المخفية»: the table seen from above {plank, plank, plank, the gap between them}, a word card and the edge under it, the one in focus */
    static final int[] LINK_WOOD = {0xFF5A3A24, 0xFF543521, 0xFF5F3E27, 0xFF3E2616};
    static final int LINK_CARD = 0xFFE6DAC0, LINK_EDGE = 0xFFB8A683, LINK_SMALL = 0xFF9A8762;
    /** its cards by LinkGame's kinds (a passer-by, team 1, team 2, the forbidden one): {face, deeper, light, words} */
    static final int[][] LINK_KIND = {{0xFFC9AE7C, 0xFFA88B58, 0xFFF3E6C8, 0xFF16140F}, {0xFF2B6CB0, 0xFF1B4A80, 0xFFBFE0FF, 0xFFFFFFFF}, {0xFFC0432F, 0xFF8C2A1D, 0xFFFFD2C4, 0xFFFFFFFF}, {0xFF17151A, 0xFF050506, 0xFFB9B4C4, 0xFFFFFFFF}};
    /** «ركلات الترجيح»: the night sky from above to the horizon, the ground {far, near}, the glass of a plate, the people far away, the lamps, the dark edge, the two sides {right, left}, the stars and the shade of the ball, and one's foot */
    static final int[] KICK_SKY = {0xFF070C24, 0xFF18235A, 0xFF33438F}, KICK_GROUND = {0xFF27346F, 0xFF141B45}, KICK_SIDES = {0xFF2F6DB0, 0xFFB5402E}, KICK_BALL = {0xFFFFFFFF, 0xFFF3EDE0, 0xFFA9A091, 0xFF24357F, 0xFF8D8575};
    static final int KICK_GLASS = 0xFF33458F, KICK_CROWD = 0xFFAEBCFF, KICK_LAMP = 0xFFEAF0FF, KICK_EDGE = 0xFF0B1130, KICK_SLEEVE = 0xFFF6F1E6;
    /** a colour with an alpha 0..255 */
    static int soft(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

    /** from `a` to `b`, `f` 0..1, no alpha */
    static int mix(int a, int b, float f) { int r = 0xFF000000; for (int k = 0; k <= 16; k += 8) { int x = a >> k & 255, y = b >> k & 255; r |= Math.round(x + (y - x) * f) << k; } return r; }

    /** the colour an engine game names for its accent («saff», «ok», «pink», «deep», «ink», «side0» to «side9») in this look */
    static int accent(GameLook l, String name) {
        switch (name) { case "ok": return l.ok; case "pink": return l.pink; case "deep": return l.deep; case "ink": return l.ink; case "saff": return l.saff; default: }
        if (name.startsWith("side")) { try { return l.sides[Integer.parseInt(name.substring(4)) % l.sides.length]; } catch (RuntimeException e) { return l.saff; } }
        return l.saff;
    }

    /** the ink at an alpha 0..255 (quiet words, dashed lines) */
    int ink(int alpha) { return (ink & 0x00FFFFFF) | (alpha << 24); }

    /**
     * The set for this TV, in ONE place: the night look (the palette the person chose) when «وضع ليلي» is on, or automatic and the sun is down at the TV's city
     * (GamePrefs.nightNow); else the paper. It is read when a screen opens, so the switch on the games list redraws that screen and every game opened after it.
     */
    static GameLook of(Context c) {
        if (GlassSource.light(c)) return PAPER;   // «الإضاءة» light: THEME.md's light page (#ECEDEF, ink #14161A), whatever the night switch says
        return GamePrefs.chose(c) && GamePrefs.nightNow(c) ? NIGHTS[GamePrefs.palette(c)] : SLATE;   // dark: the soft dark, or the night palette the person chose
    }
}
