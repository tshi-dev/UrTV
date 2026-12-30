package sa.urtv.screensaver.games.emoji;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import sa.urtv.screensaver.games.AskRound;

/**
 * «اقرأ الإيموجي»: the puzzles and the rules (no Android, tests/NewGamesTest.java). A line of emoji stands for a word; everyone picks the right one of four on their
 * phone; the first right answer scores 3, the second 2, every other right answer 1 (someone alone: 1 for each). The wrong options are the three
 * a puzzle brings itself ("w", chosen by hand), else other answers of the same category. "l":"ar": it plays with Arabic words and is asked in Arabic only. The file:
 * {"v":1,"items":[{"i","e":"🍚🍗","a":["ar","en"],"c":"food","d":1,"k":1,"w":[["ar","en"],...],"l":"ar"}]}; an unusable item is skipped, not the file. docs/GAMES-NEW.md.
 */
public final class EmojiGame implements AskRound {
    public static final int MIN_PLAYERS = 1, MAX_PLAYERS = 10, ITEMS_MIN = 60, OPTIONS = 4;
    public static final int[] QUESTIONS = {10, 15, 20}, SECONDS = {10, 15, 20};

    public static final class Puzzle {
        public final String id, emoji, cat; public final String[] a; public final int diff; public final boolean kids; public List<String> fixed, fixedEn; public boolean arOnly;   // fixed: the options in order, the right one among them (a puzzle made in code names its own wrong options)
        Puzzle(String id, String emoji, String ar, String en, String cat, int diff, boolean kids) { this.id = id; this.emoji = emoji; a = new String[] {ar, en}; this.cat = cat; this.diff = diff; this.kids = kids; }
        public String answer(boolean en) { return en && !a[1].isEmpty() ? a[1] : a[0]; }
    }

    /** a puzzle built in code (the Quran games reuse this engine: a prompt, the right answer, a category that picks look-alike wrong options) */
    public static Puzzle make(String id, String prompt, String answerAr, String cat) { return new Puzzle(id, prompt, answerAr, "", cat, 1, true); }
    /** a puzzle that names its own options (the logic games): the answer must be one of them */
    public static Puzzle make(String id, String prompt, String answer, String cat, List<String> options) { Puzzle p = new Puzzle(id, prompt, answer, "", cat, 1, true); p.fixed = new ArrayList<>(options); return p; }

    public static List<Puzzle> parse(Object tree) {
        if (!(tree instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) tree;
        if (!(m.get("v") instanceof Number) || ((Number) m.get("v")).intValue() != 1 || !(m.get("items") instanceof List)) return null;
        List<Puzzle> out = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (Object o : (List<?>) m.get("items")) {
            if (!(o instanceof Map)) continue;
            Map<?, ?> p = (Map<?, ?>) o;
            Object id = p.get("i"), e = p.get("e"), a = p.get("a"), c = p.get("c"), d = p.get("d"), k = p.get("k");
            if (!(id instanceof String) || !ids.add((String) id) || !(e instanceof String) || ((String) e).isEmpty() || ((String) e).length() > 40 || !(a instanceof List) || ((List<?>) a).size() < 1 || !(((List<?>) a).get(0) instanceof String) || !(c instanceof String)) continue;
            List<?> al = (List<?>) a; String ar = ((String) al.get(0)).trim(), en = al.size() > 1 && al.get(1) instanceof String ? ((String) al.get(1)).trim() : "";
            if (ar.isEmpty() || ar.length() > 80 || en.length() > 100 || (ar + en).indexOf('·') >= 0) continue;
            Puzzle made = new Puzzle((String) id, (String) e, ar, en, (String) c, d instanceof Number ? ((Number) d).intValue() : 1, k instanceof Number && ((Number) k).intValue() == 1);
            made.fixed = own(p.get("w"), 0, ar); made.fixedEn = own(p.get("w"), 1, en); made.arOnly = "ar".equals(p.get("l")); out.add(made);
        }
        return out.size() >= ITEMS_MIN ? out : null;
    }

    /** a puzzle's own three wrong answers in a language, with its right one; null: not four different ones, they come from the category */
    private static List<String> own(Object w, int lang, String answer) {
        if (!(w instanceof List)) return null;
        Set<String> v = new LinkedHashSet<>(); v.add(answer);
        for (Object o : (List<?>) w) if (o instanceof List && ((List<?>) o).size() > lang && ((List<?>) o).get(lang) instanceof String) v.add(((String) ((List<?>) o).get(lang)).trim());
        return v.size() == OPTIONS && !v.contains("") ? new ArrayList<>(v) : null;
    }

    /** can this TV draw it? One picture at a time */
    public interface Drawer { boolean draws(String picture); }
    /** the pictures of a line that an old TV may lack: joined ones stay together, a skin colour with its picture; signs older than Android are left out */
    public static List<String> pictures(String line) {
        List<String> v = new ArrayList<>(); StringBuilder b = new StringBuilder(); boolean joined = false;
        for (int i = 0, c; i < line.length(); i += Character.charCount(c)) {
            c = line.codePointAt(i);
            if (c == 0xFE0F) continue;
            boolean on = joined || c == 0x200D || c == 0x20E3 || c >= 0x1F3FB && c <= 0x1F3FF;
            if (!on && b.length() > 0) { v.add(b.toString()); b.setLength(0); }
            b.appendCodePoint(c); joined = c == 0x200D;
        }
        if (b.length() > 0) v.add(b.toString());
        for (int i = v.size() - 1; i >= 0; i--) if (!wide(v.get(i))) v.remove(i);
        return v;
    }
    private static boolean wide(String s) { for (int i = 0; i < s.length(); i++) if (Character.isSurrogate(s.charAt(i))) return true; return false; }
    /** the puzzles for this room: only what works in its language and what this TV can draw */
    public static List<Puzzle> playable(List<Puzzle> all, boolean en, Drawer d) {
        List<Puzzle> v = new ArrayList<>(); Map<String, Boolean> known = new HashMap<>();
        for (Puzzle p : all) {
            boolean ok = !en || !p.arOnly;
            if (ok) for (String s : pictures(p.emoji)) { Boolean k = known.get(s); if (k == null) known.put(s, k = d.draws(s)); ok &= k; }
            if (ok) v.add(p);
        }
        return v;
    }

    /** the puzzles of a category (null: every one) and a level (1 to 3; 0: any) */
    public static List<Puzzle> of(List<Puzzle> all, String cat, int level) {
        List<Puzzle> v = new ArrayList<>();
        for (Puzzle p : all) if ((level == 0 || p.diff == level) && (cat == null || p.cat.equals(cat))) v.add(p);
        return v;
    }

    public static List<Puzzle> pick(List<Puzzle> all, int n, boolean kids, Set<String> recent, Random rnd) {
        List<Puzzle> fresh = new ArrayList<>(), old = new ArrayList<>();
        for (Puzzle p : all) if (!kids || p.kids) (recent.contains(p.id) ? old : fresh).add(p);
        Collections.shuffle(fresh, rnd); Collections.shuffle(old, rnd);
        fresh.addAll(old);
        return new ArrayList<>(fresh.subList(0, Math.min(n, fresh.size())));
    }

    /**
     * A mixed round climbs: a fifth easy, two fifths medium, two fifths hard (10: 2, 4, 4), the easy ones first. Question i belongs to side i % `sides`, so each side gets `each` with the same steps;
     * `extras` more for a draw, all hard. A level fills only in whole groups of `sides`; a group it has no fresh puzzles for comes, whole, from one other level: no side gets an easier step than another,
     * and nothing comes twice in an evening because it is hard.
     */
    public static List<Puzzle> ladder(List<Puzzle> all, int each, int sides, int extras, boolean kids, Set<String> recent, Random rnd) {
        int easy = each < 3 ? 0 : Math.max(1, Math.round(each * .2f)), medium = Math.max(0, each - easy - Math.round(each * .4f)), n = each * sides;
        int[] need = {0, easy, medium, each - easy - medium};
        List<Puzzle> v = new ArrayList<>(), more = new ArrayList<>(), order = pick(all, all.size(), kids, recent, rnd);   // the fresh ones first
        for (int pass = 0; pass < 3; pass++) for (int l = 1; l <= 3; l++) while (need[l] > 0 && group(v, order, l, sides, recent, pass)) need[l]--;
        rest(v, order, n);
        Collections.sort(v, (a, b) -> Integer.compare(a.diff, b.diff));
        for (int pass = 0; pass < 3 && more.isEmpty() && extras > 0; pass++) group(more, order, 3, extras, recent, pass);   // one level for the whole draw
        rest(more, order, extras);
        v.addAll(more); return v;
    }
    /** the level a step asks for, then the others, the nearest first */
    private static final int[][] NEAR = {{}, {1, 2, 3}, {2, 3, 1}, {3, 2, 1}};
    /** moves `n` puzzles of ONE level from `from` to `v`, or none (false). Pass 0: fresh ones of `level`; 1: fresh ones of another level too; 2: any, asked before or not */
    private static boolean group(List<Puzzle> v, List<Puzzle> from, int level, int n, Set<String> recent, int pass) {
        for (int l : NEAR[level]) {
            if (pass == 0 && l != level) break;
            List<Puzzle> g = new ArrayList<>();
            for (Puzzle p : from) { if (g.size() == n) break; if (p.diff == l && (pass == 2 || !recent.contains(p.id))) g.add(p); }
            if (g.size() == n) { v.addAll(g); from.removeAll(g); return true; }
        }
        return false;
    }
    /** a kind too small for whole groups: what there is */
    private static void rest(List<Puzzle> v, List<Puzzle> from, int n) { while (v.size() < n && !from.isEmpty()) v.add(from.remove(0)); }

    // ---------------------------------------------------------------- the game

    public enum Phase { ASK, REVEAL, END }
    public final int players, total; public final List<Puzzle> puzzles; public final int[] score, gained; public final boolean en;
    public Phase phase; public int index;
    private final List<Puzzle> pool; private final long seed; private final int[] choice; private final long[] at; private List<String> options = new ArrayList<>(); private int right;

    public EmojiGame(int players, List<Puzzle> puzzles, List<Puzzle> pool, boolean en, Random rnd) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players");
        this.players = players; this.puzzles = puzzles; this.pool = pool; this.en = en; seed = rnd.nextLong(); total = puzzles.size();
        score = new int[players]; gained = new int[players]; choice = new int[players]; at = new long[players];
        phase = total == 0 ? Phase.END : Phase.ASK;
        if (total > 0) deal();
    }
    public Puzzle puzzle() { return phase == Phase.END ? null : puzzles.get(index); }
    /** the four options of this puzzle, in the order every phone sees */
    public List<String> options() { return options; }
    public int rightIndex() { return right; }

    private void deal() {
        Puzzle p = puzzles.get(index); Random rnd = new Random(seed ^ p.id.hashCode() * 0x9E3779B97F4A7C15L);   // its own dice: the same puzzle has the same choices in the same places when a round goes from the phones to the remote and back
        List<String> mine = en && p.fixedEn != null ? p.fixedEn : p.fixed;
        if (mine != null && mine.contains(p.answer(en))) { options = new ArrayList<>(mine); Collections.shuffle(options, rnd); right = options.indexOf(p.answer(en)); java.util.Arrays.fill(choice, -1); java.util.Arrays.fill(gained, 0); return; }
        List<String> wrong = new ArrayList<>(); List<Puzzle> same = new ArrayList<>(), other = new ArrayList<>();
        for (Puzzle q : pool) if (!q.id.equals(p.id) && !q.answer(en).equals(p.answer(en))) (q.fixed == null && q.cat.equals(p.cat) ? same : other).add(q);
        Collections.shuffle(same, rnd); Collections.shuffle(other, rnd); same.addAll(other);
        for (Puzzle q : same) { if (wrong.size() == OPTIONS - 1) break; if (!wrong.contains(q.answer(en))) wrong.add(q.answer(en)); }
        options = new ArrayList<>(wrong); options.add(p.answer(en)); Collections.shuffle(options, rnd);
        right = options.indexOf(p.answer(en));
        java.util.Arrays.fill(choice, -1); java.util.Arrays.fill(gained, 0);
    }

    /** a player's choice (once), with the time it came (ms): earlier right answers score more */
    public boolean answer(int p, int pick, long atMs) {
        if (phase != Phase.ASK || p < 0 || p >= players || choice[p] >= 0 || pick < 0 || pick >= options.size()) return false;
        choice[p] = pick; at[p] = atMs; return true;
    }
    public int answered() { int n = 0; for (int c : choice) if (c >= 0) n++; return n; }
    public boolean allIn() { return answered() == players; }
    public int choiceOf(int p) { return choice[p]; }

    @Override public void reveal() {
        if (phase != Phase.ASK) return;
        List<Integer> okOnes = new ArrayList<>();
        for (int p = 0; p < players; p++) if (choice[p] == right) okOnes.add(p);
        java.util.Collections.sort(okOnes, (a, b) -> at[a] != at[b] ? Long.compare(at[a], at[b]) : Integer.compare(Math.floorMod(a - index, players), Math.floorMod(b - index, players)));   // the same millisecond: the places take turns (FirstPress)
        for (int i = 0; i < okOnes.size(); i++) gained[okOnes.get(i)] = players == 1 ? 1 : i == 0 ? 3 : i == 1 ? 2 : 1;
        for (int p = 0; p < players; p++) score[p] += gained[p];
        phase = Phase.REVEAL;
    }
    public boolean wasRight(int p) { return choice[p] == right; }
    @Override public void next() {
        if (phase != Phase.REVEAL) return;
        index++;
        if (index >= total) phase = Phase.END; else { phase = Phase.ASK; deal(); }
    }
    @Override public void finish() { phase = Phase.END; }
    @Override public int players() { return players; }
    @Override public int total() { return total; }
    @Override public int index() { return index; }
    @Override public boolean over() { return phase == Phase.END; }
    @Override public boolean give(int p, int act, String text, long atMs) { return answer(p, act, atMs); }
    @Override public boolean gave(int p) { return choice[p] >= 0; }
    @Override public int score(int p) { return score[p]; }
    @Override public int gained(int p) { return gained[p]; }
    /** a side's answer is what most of it chose; when two are chosen as often, the one of them that was chosen first (as PhoneChoice) */
    @Override public boolean right(int[] team, int side) {
        int best = -1, most = 0; long first = 0;
        for (int o = 0; o < options.size(); o++) { int n = 0; long t = Long.MAX_VALUE; for (int p = 0; p < players; p++) if (team[p] == side && choice[p] == o) { n++; t = Math.min(t, at[p]); } if (n > most || (n == most && n > 0 && t < first)) { best = o; most = n; first = t; } }
        return best == right;
    }
    public List<String> asked() { List<String> v = new ArrayList<>(); for (int i = 0; i < Math.min(total, index + 1); i++) v.add(puzzles.get(i).id); return v; }
}
