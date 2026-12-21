package sa.urtv.home;

/**
 * docs/design/LAYOUT.md §8, «no placeholder ever reaches the screen» (the owner, 1 Dec 2026, on the Android robot tiles: «Nothing should be like this.
 * Never.»): an app that ships no icon and no banner is drawn as its name's first letter, large, on the theme's box (AppArt), never as the system's
 * default robot nor an empty square. The choices are plain Java: tests/MonogramRun.java runs them.
 */
final class Monogram {
    private Monogram() { }

    /**
     * the letter a name is drawn as: its first letter or digit (an Arabic name's article «ال» skipped when a letter follows it, so «الجزيرة» is «ج»,
     * as a person says it), upper case in Latin; «؟» never: a name with no letter at all gives its first visible character, and an empty one «•»
     */
    static String letter(String label) {
        if (label == null) return "•";
        String s = label.trim();
        if (s.startsWith("ال") && s.length() > 2 && Character.isLetter(s.charAt(2))) s = s.substring(2);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return new String(Character.toChars(Character.toUpperCase(cp)));
            i += Character.charCount(cp);
        }
        return s.isEmpty() ? "•" : new String(Character.toChars(s.codePointAt(0)));
    }

    /** the theme's box (THEME.md §2): the tile's fill, and its ink for the letter and the name */
    static int fill(boolean light) { return light ? 0xFFFCFCFD : 0xFF25292F; }
    static int ink(boolean light) { return light ? 0xFF14161A : 0xFFEEF0F2; }
    static int sub(boolean light) { return light ? 0xFF3A3E46 : 0xFFC4C9D0; }

    /** the letter's size and the name's, as parts of the tile's height; a square tile (an icon) has the letter alone */
    static final float LETTER = 0.46f, NAME = 0.13f;
    static boolean withName(int w, int h) { return w >= h * 1.4f; }
}
