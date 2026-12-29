package sa.urtv.screensaver.games.whosaid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * «من قالها؟», the questions (docs/GAMES-WHO-SAID.md; no Android, tests/WhoSaidTest.java): a known saying or a line of verse and four names. The turns and the points are games/remote/TeamTurns (one remote) and
 * games/remote/PhoneChoice (phones). The bank is the bundle who-said: {"v":1,"w":[[id, kind, ask, words, who, wrong, wrong, wrong, about], …]}; an item that is not as it must be is left out, so a newer bank may add
 * fields at the end of a row without breaking an older app.
 */
public final class WhoSaidGame {
    private WhoSaidGame() {}

    public static final int MIN_PLAYERS = 1, MAX_PLAYERS = 10, OPTIONS = 4, LEAST = 20, WORDS_MAX = 100, NAME_MAX = 30, ABOUT_MAX = 70;
    public static final int[] QUESTIONS = {5, 10, 15, 20}, EACH = {3, 5, 8}, SECONDS = {20, 40, 0};   // 0: no time
    /** what is asked: everything, words said in this country, verse, proverbs, the world */
    public static final int ALL = 0, SAUDI = 1, POEM = 2, PROVERB = 3, WORLD = 4, KINDS = 5;
    /** how an item is asked, by what it is: someone said it, a verse has its poet, a proverb has at most a first speaker in the old books, a song has who wrote its words, a book its author */
    public static final int SAID = 0, VERSE = 1, FIRST = 2, LYRICS = 3, WROTE = 4, ASKS = 5;

    public static final class Item {
        public final String id, words, who, about; public final int kind, ask; public final List<String> wrong;
        public Item(String id, int kind, int ask, String words, String who, List<String> wrong, String about) { this.id = id; this.kind = kind; this.ask = ask; this.words = words; this.who = who; this.wrong = wrong; this.about = about; }
    }
    /** an item and its four names in the order they are shown */
    public static final class Question {
        public final Item item; public final List<String> options; public final int right;
        public Question(Item item, List<String> options, int right) { this.item = item; this.options = options; this.right = right; }
    }

    private static String text(Object o, int max) {
        if (!(o instanceof String)) return null;
        String s = ((String) o).trim(); if (s.isEmpty() || s.length() > max) return null;
        for (int i = 0; i < s.length(); i++) if (Character.isISOControl(s.charAt(i)) || s.charAt(i) == '·' || s.charAt(i) == '•') return null;
        return s;
    }
    private static int whole(Object o, int lo, int hi) { if (!(o instanceof Double)) return -1; double d = (Double) o; return d == Math.rint(d) && d >= lo && d <= hi ? (int) d : -1; }

    /** the parsed JSON tree → the items; null when it is no bank of this game or holds too few */
    public static List<Item> parse(Object tree) {
        if (!(tree instanceof Map) || !Double.valueOf(1).equals(((Map<?, ?>) tree).get("v")) || !(((Map<?, ?>) tree).get("w") instanceof List)) return null;
        List<Item> out = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (Object o : (List<?>) ((Map<?, ?>) tree).get("w")) {
            if (!(o instanceof List) || ((List<?>) o).size() < 9) continue;
            List<?> r = (List<?>) o; String id = text(r.get(0), 16), words = text(r.get(3), WORDS_MAX), who = text(r.get(4), NAME_MAX), about = text(r.get(8), ABOUT_MAX); int kind = whole(r.get(1), SAUDI, WORLD), ask = whole(r.get(2), SAID, WROTE);
            List<String> wrong = new ArrayList<>(); for (int i = 5; i < 8; i++) { String w = text(r.get(i), NAME_MAX); if (w != null && !w.equals(who) && !wrong.contains(w)) wrong.add(w); }
            if (id == null || !id.matches("[a-z0-9]+") || words == null || who == null || about == null || kind < 0 || ask < 0 || wrong.size() != OPTIONS - 1 || !ids.add(id)) continue;
            out.add(new Item(id, kind, ask, words, who, Collections.unmodifiableList(wrong), about));
        }
        return out.size() < LEAST ? null : out;
    }
    public static List<Item> of(List<Item> all, int kind) { if (kind == ALL) return all; List<Item> v = new ArrayList<>(); for (Item i : all) if (i.kind == kind) v.add(i); return v; }

    /**
     * The questions of one round. Never the same one again before the others of what was chosen were asked: first those this TV has not asked (`recent`: what it asked, the newest first), then the one asked longest ago.
     * One person is the answer once in a round while what was chosen still has somebody else, even if somebody else's question then comes back sooner; after that, not twice in a row. The right name comes in all four places as often as in any other: a bag of the four, shuffled, and a new one when it is empty.
     */
    public static final class Deal {
        private final List<Item> left; private final List<String> recent; private final Random rnd; private final List<Integer> places = new ArrayList<>(); private final Set<String> asked = new HashSet<>(); private String last = "";
        public Deal(List<Item> all, int kind, List<String> recent, Random rnd) { left = new ArrayList<>(of(all, kind)); this.recent = new ArrayList<>(recent); this.rnd = rnd; }
        public int left() { return left.size(); }
        /** the next question, null when all of them were asked in this round */
        public Question next() {
            List<Item> from = new ArrayList<>(); for (Item i : left) if (!asked.contains(i.who)) from.add(i);
            if (from.isEmpty()) for (Item i : left) if (!i.who.equals(last)) from.add(i);
            if (from.isEmpty()) from = left;
            List<Item> fresh = new ArrayList<>(); Item oldest = null; int at = -1;
            for (Item i : from) { int r = recent.indexOf(i.id); if (r < 0) fresh.add(i); else if (r > at) { at = r; oldest = i; } }
            Item it = fresh.isEmpty() ? oldest : fresh.get(rnd.nextInt(fresh.size())); if (it == null) return null;
            left.remove(it); last = it.who; asked.add(it.who);
            if (places.isEmpty()) { for (int i = 0; i < OPTIONS; i++) places.add(i); Collections.shuffle(places, rnd); }
            List<String> o = new ArrayList<>(it.wrong); Collections.shuffle(o, rnd); int place = places.remove(0); o.add(place, it.who);
            return new Question(it, o, place);
        }
    }

    /** how many questions a side gets when it chose `each`: never more than the bank has for all of them, with one over for each side (a draw asks one more) */
    public static int eachOf(int each, int sides, int bank) { return Math.max(1, Math.min(each, sides == 1 ? bank : bank / sides - 1)); }
}
