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
    /** a colour with an alpha 0..255 */
    static int soft(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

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
