package sa.urtv.screensaver;

/**
 * 4.4 couch-tv's rows (CouchStyle): how one of our values is shown. A short one at the row's far end; a long one on a line under the name; an
 * on/off one is the toggle's ring, its words after «مفعّل» or «متوقف» under the name, without the «·» or the brackets around them. Plain Java
 * (tests/settings_couch_test.py runs it).
 */
final class CouchText {
    private CouchText() { }

    /** at most this many characters at the row's far end; a longer value goes under the name */
    static final int SHORT = 26;

    /** puts one part into the screen's language (Android 5 has no java.util.function, R-1260) */
    interface Put { String apply(String part); }

    static boolean short_(String v) { return v != null && !v.isEmpty() && v.length() <= SHORT && v.indexOf('\n') < 0; }

    /**
     * What stands at a row's far end: the value in the screen's language ({@code words}), of an on/off one only what follows its state word (the ring says
     * that), then where the row shows. Each part is put into the language whole, before it is cut or joined: a piece has no entry of its own, and the
     * English settings showed eleven of them in Arabic (4.4, the emulator matrix). Null for nothing.
     */
    static String rowValue(String value, boolean onOff, String where, Put words, String sep) {
        String v = value == null ? "" : words.apply(value);
        if (onOff) {
            v = after(v, OnOff.wordEnd(v));
            if (!v.isEmpty() && v.charAt(0) >= 'a' && v.charAt(0) <= 'z') v = Character.toUpperCase(v.charAt(0)) + v.substring(1);
        }
        String w = where == null || where.isEmpty() ? "" : words.apply(where);
        String all = v.isEmpty() ? w : w.isEmpty() ? v : v + sep + w;
        return all.isEmpty() ? null : all;
    }

    /** A row's list of names (clubs, leagues, shows): as many as two lines hold, then how many more, so the row says it whole (R-836). */
    static String names(java.util.List<String> v, String sep) {
        int n = 0, all = v.size();
        for (int len = 0; n < all && (n == 0 || len + v.get(n).length() <= 60); n++) len += v.get(n).length() + sep.length();
        if (n == all) return String.join(sep, v);
        if (n > 1 && n == all - 1) n--;   // «و٢ غيرها», never one name left out alone
        java.util.List<String> said = new java.util.ArrayList<>(v.subList(0, n));
        said.add(String.format(java.util.Locale.ROOT, "و%s غيرها", all - n));
        return String.join(sep, said);
    }

    /** the words after the state word: «مفعّل (أفق الليل من المغرب إلى الفجر)» gives «أفق الليل من المغرب إلى الفجر»; nothing when there are none */
    static String after(String v, int wordEnd) {
        if (v == null || wordEnd >= v.length()) return "";
        String s = v.substring(Math.max(0, wordEnd)).trim();
        while (s.startsWith("·") || s.startsWith("•") || s.startsWith("،") || s.startsWith(",") || s.startsWith(":")) s = s.substring(1).trim();
        if (s.startsWith("(") && s.endsWith(")")) s = s.substring(1, s.length() - 1).trim();
        return s;
    }
}
