package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 the owner: a home card that does not suit the look says so on its choice, and when the look changes to one a card does not suit, the card is
 * swapped for the nearest of its own kind (never across kinds), with a short note; the person's own picks come back when the look does. No Android
 * in it (tests/card_fit_test.py runs it).
 *
 * 22 December 2026 (docs/design/LAYOUT.md §10): «كنبة» takes every card. Its row draws each one in one low form (a label, a strong line, two short
 * lines beside it; src/template.html couchForm), so nothing is cut there and nothing is swapped. «tvOS» (§11) too: one card at a time, large (heroForm).
 */
final class CardFit {
    private CardFit() { }

    // ---- 4.4 beta 2 (the owner approved docs/mockups/full-look, §٧): one table, every card with every look and every background

    /** the looks a card is decided for: the home's layouts, and «tvOS» (one card at a time, large, on the photo) */
    static final String[] LOOKS = {"classic", "football", "couch", "tvos"};
    static final String[] LOOK_NAMES = {"تلفزيونك", "كرة القدم", "كنبة", "tvOS"};
    /** the home's backgrounds (Prefs.HOME_BGS) */
    static final String[] BGS = {"photos", "scenes"};
    /** a decision: "" fits as it is; WIDE fits two cards wide; ROW4 fits drawn as a row of four; PICKS fits by picking only cards that fit; NO does not */
    static final String FITS = "", WIDE = "wide", ROW4 = "row4", PICKS = "picks", NO = "no";
    /** what each «fits, but» says, under the card's name */
    static final String[][] HOW = {{WIDE, "بعرض بطاقتين"}, {ROW4, "صف من ٤ أيام"}, {PICKS, "من البطاقات المناسبة"}};
    /** why a card does not fit a look (the one line under the dimmed choice) */
    static final String[][] WHY = {};

    /**
     * The table: each card (Prefs.PANELS' keys, «none» aside), then one decision per look × background, in LOOKS × BGS order
     * (classic/photos, classic/scenes, football/photos, football/scenes, couch/photos, couch/scenes, tvos/photos, tvos/scenes).
     * The background decides nothing today (each card sits on its own glass, a flat fill on a weak TV, readable on both), but it is a column of
     * its own so a future background that cannot host a card says so here. tests/card_fit_test.py: every pair decided, and every card of PANELS in it.
     */
    static final String[][] TABLE = {
        {"nextprayer", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"prayerrow", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"prayers", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"hourly", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"forecast", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"nextmatch", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"matchday", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"livenow", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"matches", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"nextmatches", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"minitable", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"yesterday", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"weekend", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"cuppath", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"formula", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"national", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"verse", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"hadith", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"wisdom", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"adhkar", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"shows", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"stocks", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"tasks", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"year", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"smart", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"countdown", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"khatma", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"fasting", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"today", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
        {"album", FITS, FITS, FITS, FITS, FITS, FITS, FITS, FITS},
    };

    /** the decision for a card on a look and a background; a card, look or background not in the table: FITS (as before 4.4 beta 2), «none» fits */
    static String decide(String card, String look, String bg) {
        int l = java.util.Arrays.asList(LOOKS).indexOf(look), b = java.util.Arrays.asList(BGS).indexOf(bg == null ? BGS[0] : bg);
        if (l < 0 || b < 0 || card == null || "none".equals(card)) return FITS;
        for (String[] r : TABLE) if (r[0].equals(card)) return r[1 + l * BGS.length + b];
        return FITS;
    }
    static boolean fits(String card, String look, String bg) { return !NO.equals(decide(card, look, bg)); }
    /** the one line under the card's name: why it does not fit, or how it fits («بعرض بطاقتين»), or "" */
    static String why(String card, String look, String bg) {
        String d = decide(card, look, bg);
        String[][] from = NO.equals(d) ? WHY : HOW;
        String key = NO.equals(d) ? look : d;
        for (String[] w : from) if (w[0].equals(key)) return w[1];
        return NO.equals(d) ? NOTE : "";
    }

    /** each card's kind, and within a kind the nearest compact card (none: it stays, with its note) */
    static final String[][] NEAREST = {{"prayers", "prayerrow"}, {"forecast", "hourly"}, {"adhkar", "verse"}};

    static final String NOTE = "ما يناسب هذا الشكل";

    /** whether the card suits the home's layout («couch»: the strip) */
    static boolean suits(String card, String layout) { return fits(card, layout, null); }

    /** the note under the card's name in the picker, or "" */
    static String note(String card, String layout) { return suits(card, layout) ? "" : NOTE; }

    static String nearest(String card) { for (String[] n : NEAREST) if (n[0].equals(card)) return n[1]; return null; }

    /** 4.4 «شكلك السابق»: the cards of an earlier look, "a,b,c": one that this version no longer has ({@code known}: Prefs.PANELS) gives its place to the nearest of its kind, else to a card every TV can fill */
    static String standIn(String cards, String[][] known) {
        List<String> all = new ArrayList<>(), out = new ArrayList<>();
        for (String[] k : known) all.add(k[0]);
        List<String> kept = java.util.Arrays.asList(cards.split(","));
        for (String c : kept) {
            if (all.contains(c)) { if (!out.contains(c)) out.add(c); continue; }
            for (String n : new String[] {nearest(c), "nextprayer", "hourly", "nextmatch"}) if (n != null && all.contains(n) && !kept.contains(n) && !out.contains(n)) { out.add(n); break; }
        }
        StringBuilder b = new StringBuilder();
        for (String c : out) b.append(b.length() == 0 ? "" : ",").append(c);
        return b.toString();
    }

    /**
     * the cards the home shows with this layout: each unsuited card swapped for its nearest (when that one is not shown already), the others kept
     * (with their note). {@code out} gets one {X, Y} per swap.
     */
    static List<String> fitted(List<String> cards, String layout, List<String[]> swaps) {
        List<String> out = new ArrayList<>();
        for (String c : cards) {
            String n = suits(c, layout) ? null : nearest(c);
            if (n != null && !cards.contains(n) && !out.contains(n)) { out.add(n); if (swaps != null) swaps.add(new String[] {c, n}); }
            else if (!out.contains(c)) out.add(c);
        }
        return out;
    }

    /** the note for the swaps (shown as the settings' own notice, SettingsActivity.notice) (names from Prefs.PANELS), or null */
    static String swapNote(List<String[]> swaps, String[][] names) {
        if (swaps == null || swaps.isEmpty()) return null;
        StringBuilder b = new StringBuilder("حطّينا ");
        for (int i = 0; i < swaps.size(); i++) {
            if (i > 0) b.append("، ");
            b.append(name(swaps.get(i)[1], names)).append(" مكان ").append(name(swaps.get(i)[0], names));
        }
        return b.append(" لأنها تناسب هذا الشكل أكثر").toString();
    }

    private static String name(String k, String[][] names) { for (String[] n : names) if (n[0].equals(k)) return n[1]; return k; }
}
