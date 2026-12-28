package sa.urtv.screensaver.games.link;

import java.util.Locale;

/**
 * May the captain give this word (no Android, tests/LinkRulesTest.java)? One word, and not one that still lies on the board, nor the same with an article or an ending on it. In both
 * languages, since the phones read their own. It is a help and no judge: the family decides about words that only sound alike.
 */
public final class LinkClue {
    private LinkClue() {}
    public enum Say { FINE, EMPTY, TWO_WORDS, ON_BOARD }

    public static Say check(String clue, LinkGame g) {
        String c = plain(clue); if (c.isEmpty()) return Say.EMPTY;
        if (c.indexOf(' ') >= 0) return Say.TWO_WORDS;
        for (int i = 0; i < LinkGame.CELLS; i++) if (!g.shown[i]) for (int l = 0; l < 2; l++) for (String w : plain(g.words.get(i)[l]).split(" ")) if (same(c, w)) return Say.ON_BOARD;
        return Say.FINE;
    }

    private static final String[] BEFORE = {"", "ال", "وال", "بال", "لل", "و", "ب"}, AFTER = {"", "ه", "ي", "يه", "ات", "ين", "ون", "ان", "ها", "نا", "كم", "ك", "s", "es"};
    /** the same word, one of them perhaps with an article or an ending */
    static boolean same(String a, String b) { return a.equals(b) || dressed(a, b) || dressed(b, a); }
    private static boolean dressed(String big, String small) {
        if (small.length() < 2 || big.length() <= small.length()) return false;
        String stem = small.endsWith("ه") && small.length() > 3 ? small.substring(0, small.length() - 1) : small;
        for (String s : new String[] {small, stem}) for (String p : BEFORE) for (String e : AFTER) if (big.equals(p + s + e)) return true;
        return false;
    }
    /** small letters, no marks, one form of alef, ه for ة, ي for ى, single spaces */
    static String plain(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c >= 0x64B && c <= 0x65F || c == 0x670 || c == 0x640) continue;
            if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ') c = 'ا'; else if (c == 'ة') c = 'ه'; else if (c == 'ى') c = 'ي';
            if (Character.isLetterOrDigit(c)) b.append(c); else if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
        }
        return b.toString().trim();
    }
}
