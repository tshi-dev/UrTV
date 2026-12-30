package sa.urtv.screensaver.games.quran;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import sa.urtv.screensaver.games.emoji.EmojiGame;

/**
 * The items of «كمّل الآية» (no Android, tests/NewGamesTest.java), made for the multiple-choice engine EmojiGame («من القارئ؟» has its own: games/reciter).
 * «كمّل الآية»: a verse of assets/shared/verses.json (the mushaf text the project verifies against the KFGQPC / QPC Hafs text in CI) is cut at a word; the phone picks the
 * rest among the rests of other verses of about the same length. The text is only ever cut at a space and shown as it is stored, never edited, shortened or re-spelled.
 */
public final class QuranItems {
    private QuranItems() {}
    public static final int WORDS_MIN = 6, WORDS_MAX = 24, VERSES_MIN = 100;

    /** the verses of verses.json as puzzles: the start is the prompt, the rest the answer */
    public static List<EmojiGame.Puzzle> verses(Object tree) {
        List<EmojiGame.Puzzle> out = new ArrayList<>();
        if (!(tree instanceof List)) return null;
        for (Object o : (List<?>) tree) {
            if (!(o instanceof Map)) continue;
            Map<?, ?> m = (Map<?, ?>) o; Object ref = m.get("ref"), u = m.get("uthmani"), sr = m.get("surah");
            if (!(ref instanceof String) || !(u instanceof String) || !(sr instanceof String) || ((String) ref).matches(".*[-,].*")) continue;   // a single verse only, not a range
            String text = ((String) u).trim(); String[] w = text.split(" ");
            if (w.length < WORDS_MIN || w.length > WORDS_MAX || text.indexOf('·') >= 0) continue;
            int cut = Math.max(3, Math.min(8, Math.round(w.length * 0.45f)));
            if (w.length - cut < 2) continue;
            StringBuilder a = new StringBuilder(), b = new StringBuilder();
            for (int i = 0; i < w.length; i++) { StringBuilder t = i < cut ? a : b; if (t.length() > 0) t.append(' '); t.append(w[i]); }
            String name = ((String) sr).replaceFirst("^سُورَةُ\\s*", "");
            out.add(EmojiGame.make((String) ref, a.toString(), b.toString(), "w" + Math.min(10, (w.length - cut) / 2)));
            pieces.add(a.toString()); pieces.add(b.toString());
            refs.put((String) ref, name + " " + ((String) ref).substring(((String) ref).indexOf(':') + 1));
        }
        return out.size() >= VERSES_MIN ? out : null;
    }
    /** the verses of the first fifteen juz (up to 18:74), or of the last fifteen */
    public static List<EmojiGame.Puzzle> half(List<EmojiGame.Puzzle> all, boolean first) {
        List<EmojiGame.Puzzle> v = new ArrayList<>();
        for (EmojiGame.Puzzle p : all) { int c = p.id.indexOf(':'), s = Integer.parseInt(p.id.substring(0, c)), a = Integer.parseInt(p.id.substring(c + 1)); if ((s < 18 || s == 18 && a <= 74) == first) v.add(p); }
        return v;
    }
    private static final java.util.Set<String> pieces = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    /** R-1731: is this exactly a start or an end that `verses` cut? Such words are drawn in the mushaf's own letters (MushafText), and nothing else is */
    public static boolean isVerse(CharSequence s) { return s != null && pieces.contains(s.toString()); }
    private static final java.util.Map<String, String> refs = new java.util.concurrent.ConcurrentHashMap<>();
    /** «name ayah» of a verse id, for the reveal («الرعد ٢٨» in the person's digits is the caller's job) */
    public static String where(String id) { return refs.get(id); }
}
