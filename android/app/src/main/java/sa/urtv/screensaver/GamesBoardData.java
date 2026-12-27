package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sa.urtv.screensaver.games.hive.HiveBank;
import sa.urtv.screensaver.games.word5.Word5Words;

/**
 * «خلية الحروف» and «خمّن الكلمة»: their published files (docs/GAMES-DATA.md) turned into what the two engines play with (no Android; tests/HiveTest.java and
 * tests/Word5Test.java read the bundled starters through it). The same code reads a downloaded file and a bundled starter. Anything that is not the documented
 * form gives null, and the caller keeps what it had.
 */
public final class GamesBoardData {
    private GamesBoardData() {}

    private static final String[] NEVER = {"إسرائيل", "اسرائيل", "الصحراء الغربية", "israel", "western sahara"};   // never offered as a country
    private static final String[] HINT_BOXES = {"animal", "country", "city"};

    private static Map<?, ?> object(byte[] raw, int max) {
        if (raw == null || raw.length == 0 || raw.length > max) return null;
        Object o;
        try { o = MiniJson.parse(new String(raw, StandardCharsets.UTF_8)); } catch (RuntimeException e) { return null; }
        if (!(o instanceof Map)) return null;
        Object v = ((Map<?, ?>) o).get("v");
        return v instanceof Double && (Double) v == 1 ? (Map<?, ?>) o : null;
    }

    /**
     * The hive's questions: the quiz bank (quiz.json or its starter, checked by QuizBankCheck), letter-hive.json (which quiz ids start with which letter: «a» by
     * the Arabic answer, «e» by the English one; a starter may embed more items in «q») and, when there, khanat.json for the category question's sample answers (animals, countries, cities).
     */
    public static HiveBank hive(byte[] quiz, byte[] index, byte[] khanat) { return hive(QuizBankCheck.parse(quiz), hiveIndex(index), samples(khanat)); }
    /** the same with hive-near.json */
    public static HiveBank hive(byte[] quiz, byte[] index, byte[] khanat, byte[] near) { return near(hive(quiz, index, khanat), near); }

    public static final int HIVE_BYTES = 250_000, KHANAT_BYTES = 200_000, ANSWERS_BYTES = 120_000, GUESSES_BYTES = 700_000;
    /** GameData's whole-file checks: the parsed file, or null */
    static Map<?, ?> hiveIndex(byte[] raw) {
        Map<?, ?> ix = object(raw, HIVE_BYTES);
        return ix != null && HiveBank.AR.equals(ix.get("L")) && ix.get("a") instanceof Map && ix.get("e") instanceof Map && letters((Map<?, ?>) ix.get("a"), HiveBank.AR) != null
            && letters((Map<?, ?>) ix.get("e"), HiveBank.EN) != null ? ix : null;
    }
    static Map<?, ?> samples(byte[] raw) { Map<?, ?> m = object(raw, KHANAT_BYTES); return m != null && m.get("s") instanceof Map ? m : null; }
    static Map<?, ?> answers(byte[] raw) { Map<?, ?> m = object(raw, ANSWERS_BYTES); return m != null && m.get("w") instanceof List ? m : null; }
    static Map<?, ?> guesses(byte[] raw) { Map<?, ?> m = object(raw, GUESSES_BYTES); return m != null && m.get("A") instanceof String && m.get("w") instanceof String ? m : null; }

    /** the same from what GameData and QuizBank loaded; `kh` may be null (no hints) */
    static HiveBank hive(List<QuizPick.Item> items, Map<?, ?> ix, Map<?, ?> kh) {
        if (items == null || ix == null) return null;
        Map<String, Character> ar = letters((Map<?, ?>) ix.get("a"), HiveBank.AR), en = letters((Map<?, ?>) ix.get("e"), HiveBank.EN);
        if (ar == null || en == null) return null;
        HiveBank bank = new HiveBank();
        if (ix.get("q") instanceof Map) {   // a starter embeds the items its index names that the quiz starter does not hold: the quiz bank first, then these
            java.util.Set<String> have = new java.util.HashSet<>();
            for (QuizPick.Item it : items) have.add(it.id);
            items = new ArrayList<>(items);
            for (Map.Entry<?, ?> e : ((Map<?, ?>) ix.get("q")).entrySet()) {
                QuizPick.Item it = QuizBankCheck.item(e.getValue());
                if (it == null || !it.id.equals(e.getKey())) return null;
                if (have.add(it.id)) items.add(it);
            }
        }
        for (QuizPick.Item it : items) {
            Character a = ar.get(it.id), e = en.get(it.id);
            if (a != null && !HiveBank.starts(a, it.a[0])) a = letterOf(it.a[0], HiveBank.AR, a);   // a slip of the index («ألمانيا» under م): the answer's own letter
            if (e != null && !HiveBank.starts(e, it.a[1])) e = letterOf(it.a[1], HiveBank.EN, e);
            if (a == null && e == null) continue;
            if (!bank.add(it.id, a == null ? 0 : a, e == null || !QuizPick.playable(it, true) ? 0 : e, it.diff, it.kids, it.cat, it.q, it.a, it.w)) return null;
        }
        if (bank.size() == 0) return null;
        if (kh != null) {
            Map<?, ?> samples = (Map<?, ?>) kh.get("s");
            for (int n = 0; n < 6; n++) for (String box : HINT_BOXES) for (Map.Entry<?, ?> letter : samples.entrySet()) {   // in turn from each box, so a hint line mixes them
                if (!(letter.getValue() instanceof Map) || !(((Map<?, ?>) letter.getValue()).get(box) instanceof List)) continue;
                List<?> list = (List<?>) ((Map<?, ?>) letter.getValue()).get(box);
                if (n >= list.size() || !(list.get(n) instanceof List) || ((List<?>) list.get(n)).size() != 2) continue;
                Object a = ((List<?>) list.get(n)).get(0), e = ((List<?>) list.get(n)).get(1);
                String key = String.valueOf(letter.getKey());
                if (a instanceof String && key.length() == 1 && allowed((String) a)) bank.hint(key.charAt(0), (String) a);
                if (e instanceof String && !((String) e).isEmpty() && allowed((String) e)) {
                    String s = (String) e;
                    bank.hint(Character.toUpperCase(s.charAt(0)), Character.toUpperCase(s.charAt(0)) + s.substring(1));
                }
            }
        }
        return bank;
    }

    private static Character letterOf(String answer, String alphabet, Character was) {
        for (int i = 0; i < alphabet.length(); i++) if (HiveBank.starts(alphabet.charAt(i), answer)) return alphabet.charAt(i);
        return was;
    }

    /** the words for the wrong choices (assets/games/hive-near.json, of the app itself); a file that cannot be read changes nothing */
    static HiveBank near(HiveBank bank, byte[] raw) {
        Map<?, ?> m = object(raw, HIVE_BYTES);
        if (bank == null || m == null || !(m.get("kind") instanceof Map) || !(m.get("words") instanceof Map) || !(m.get("own") instanceof Map)) return bank;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) m.get("kind")).entrySet()) bank.kind(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
        for (Map.Entry<?, ?> e : ((Map<?, ?>) m.get("words")).entrySet()) for (Object o : (List<?>) e.getValue()) bank.word(String.valueOf(e.getKey()), String.valueOf(((List<?>) o).get(0)), String.valueOf(((List<?>) o).get(1)));
        for (Map.Entry<?, ?> e : ((Map<?, ?>) m.get("own")).entrySet()) bank.own(String.valueOf(e.getKey()), strings(((List<?>) e.getValue()).get(0)), strings(((List<?>) e.getValue()).get(1)));
        return bank;
    }
    private static String[] strings(Object list) { List<String> v = new ArrayList<>(); for (Object o : (List<?>) list) v.add(String.valueOf(o)); return v.toArray(new String[0]); }

    private static boolean allowed(String s) {
        String low = s.toLowerCase(java.util.Locale.ROOT);
        for (String n : NEVER) if (low.contains(n)) return false;
        return true;
    }

    /** id -> its letter; null when the index is not letters of this alphabet over lists of ids */
    private static Map<String, Character> letters(Map<?, ?> byLetter, String alphabet) {
        Map<String, Character> out = new HashMap<>();
        for (Map.Entry<?, ?> e : byLetter.entrySet()) {
            String l = String.valueOf(e.getKey());
            if (l.length() != 1 || alphabet.indexOf(l.charAt(0)) < 0 || !(e.getValue() instanceof List)) return null;
            for (Object id : (List<?>) e.getValue()) {
                if (!(id instanceof String) || out.size() > 12_000) return null;
                out.put((String) id, l.charAt(0));
            }
        }
        return out;
    }

    /** word5-answers.json and word5-guesses.json */
    public static Word5Words word5(byte[] answers, byte[] guesses) {
        return word5(answers(answers), guesses(guesses));
    }
    static Word5Words word5(Map<?, ?> a, Map<?, ?> g) {
        if (a == null || g == null) return null;
        List<Word5Words.Answer> list = new ArrayList<>();
        for (Object o : (List<?>) a.get("w")) {
            if (!(o instanceof List) || ((List<?>) o).size() != 5) return null;
            List<?> f = (List<?>) o;
            if (!(f.get(0) instanceof String) || !(f.get(1) instanceof String) || !(f.get(2) instanceof String) || !(f.get(3) instanceof Double) || !(f.get(4) instanceof Double)) return null;
            list.add(new Word5Words.Answer((String) f.get(0), (String) f.get(1), (String) f.get(2), ((Double) f.get(3)).intValue(), (Double) f.get(4) == 1));
        }
        return Word5Words.of((String) g.get("A"), (String) g.get("w"), list);
    }
}
