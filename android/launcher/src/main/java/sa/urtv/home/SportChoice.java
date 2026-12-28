package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * What the person changed on «الملعب» with OK held on a card (R-1098): a side card hidden, the league of the table, the next prayer in the top line. Kept in the home's own
 * settings, so it stays when another look is chosen and is in the backup (BackupRule); nothing kept is the home as it always was. No Android in here: tests/SportChoiceRun.java runs it.
 */
final class SportChoice {
    static final String LV = "lv", TB = "tb";   // the two cards of the side (FootballFocus.KEYS)
    static final String HIDE = "sport_hide", LEAGUE = "sport_league", NO_PRAYER = "sport_prayer_off";
    static final int CHANGE_TEAM = 1, HIDE_THIS = 2, PICK_LEAGUE = 3, BACK_LV = 4, BACK_TB = 5, PRAYER_OFF = 6, PRAYER_ON = 7;

    private SportChoice() {}

    /** the hidden cards as kept: only the two of the side, each once; the big game always stays */
    static String hidden(String kept) {
        boolean lv = false, tb = false;
        for (String k : (kept == null ? "" : kept).split(",")) { lv |= LV.equals(k); tb |= TB.equals(k); }
        return lv && tb ? LV + "," + TB : lv ? LV : tb ? TB : "";
    }

    static boolean has(String hidden, String key) { return ("," + hidden + ",").contains("," + key + ","); }

    static String with(String hidden, String key, boolean hide) {
        return hidden((has(hidden, LV) && !LV.equals(key) ? "lv," : "") + (has(hidden, TB) && !TB.equals(key) ? "tb," : "") + (hide ? key : ""));
    }

    static String league(String kept) { return kept != null && kept.matches("\\d{1,6}") ? kept : ""; }

    /**
     * R-1112: a card's left, top, right and bottom in the screen's px, from the page's place of it (its px are {@code density} of the screen's). Each edge is rounded by itself, never a
     * height added to a rounded top: two cards that end on one line in the page end on one line on the screen, on a 720p TV too (the table ended a line under the big game).
     */
    static int[] edges(float l, float t, float w, float h, float density) {
        return new int[] {Math.round(l * density), Math.round(t * density), Math.round((l + w) * density), Math.round((t + h) * density)};
    }

    /** the menu's lines for a card: on the big game the team and the prayer (not while the prayers' part is off), on a side card its own hiding, on the table its league; and what is hidden, to bring back, on each of them */
    static List<Integer> menu(String card, String hidden, int leagues, boolean prayerPart, boolean noPrayer) {
        List<Integer> l = new ArrayList<>();
        boolean side = LV.equals(card) || TB.equals(card);
        if (!side) l.add(CHANGE_TEAM);
        if (TB.equals(card) && leagues > 1) l.add(PICK_LEAGUE);
        if (side) l.add(HIDE_THIS);
        if (has(hidden, LV)) l.add(BACK_LV);
        if (has(hidden, TB)) l.add(BACK_TB);
        if (!side && prayerPart) l.add(noPrayer ? PRAYER_ON : PRAYER_OFF);
        return l;
    }
}
