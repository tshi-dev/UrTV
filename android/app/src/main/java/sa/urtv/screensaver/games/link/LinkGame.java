package sa.urtv.screensaver.games.link;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * «الكلمة المخفية»: the board and the rules (no Android, tests/NewGamesTest.java, tests/LinkRulesTest.java). 25 words and a secret key. Two teams: 9 words for the team that starts, 8 for the
 * other, 7 passers-by and the one forbidden word. Together (`together`, everybody against the clock): 9 words, 15 passers-by, the forbidden one.
 * The captain sees the key and gives one word and a number. The team opens words: its own goes on, up to the number plus one; after 0 or UNLIMITED as many as they like. A passer-by ends the
 * turn, the other team's word counts for that team and ends the turn, the forbidden word loses the game at once. A team opens at least one word before it may stop.
 * The file: {"v":1,"words":[["ar","en","k","root"],...]}: "k" a word children know, "root" the same for words of one root or one stem; the last two may be missing.
 */
public final class LinkGame {
    /** two captains and at least one who guesses for each; together: one captain and one who guesses */
    public static final int MIN_PLAYERS = 4, MIN_TOGETHER = 2, MAX_PLAYERS = 10;
    /** two teams were picked (`teams`), but `phones` are too few for a captain and somebody who guesses in each: everybody plays together */
    public static boolean tooFew(boolean teams, int phones) { return teams && phones < MIN_PLAYERS; }
    public static final int CELLS = 25, WORDS_MIN = 120;
    public static final int NONE = 0, TEAM1 = 1, TEAM2 = 2, END = 3;
    /** a clue without a number: the team opens as many as it likes */
    public static final int UNLIMITED = 10;

    /** each word as {ar, en, "k" or "", root or ""} */
    public static List<String[]> parse(Object tree) {
        if (!(tree instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) tree;
        if (!(m.get("v") instanceof Number) || ((Number) m.get("v")).intValue() != 1 || !(m.get("words") instanceof List)) return null;
        List<String[]> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        for (Object o : (List<?>) m.get("words")) {
            if (!(o instanceof List)) continue;
            List<?> l = (List<?>) o; String ar = part(l, 0), en = part(l, 1);
            if (ar.isEmpty() || en.isEmpty() || ar.length() > 30 || en.length() > 40 || (ar + en).indexOf('·') >= 0 || !seen.add(ar)) continue;
            out.add(new String[] {ar, en, part(l, 2), part(l, 3)});
        }
        return out.size() >= WORDS_MIN ? out : null;
    }
    private static String part(List<?> l, int i) { return i < l.size() && l.get(i) instanceof String ? ((String) l.get(i)).trim() : ""; }

    /** the words children know; all of them when the file marks too few */
    public static List<String[]> kids(List<String[]> all) {
        List<String[]> r = new ArrayList<>(); for (String[] w : all) if (w[2].equals("k")) r.add(w);
        return r.size() >= WORDS_MIN ? r : all;
    }

    /** 25 words, first the ones this TV has not had, then the ones it had longest ago (`recent`: the newest first); no two of one root while there are others */
    public static List<String[]> pick(List<String[]> all, Set<String> recent, Random rnd) {
        List<String> had = new ArrayList<>(recent); List<String[]> line = new ArrayList<>(), old = new ArrayList<>();
        for (String[] w : all) (recent.contains(w[0]) ? old : line).add(w);
        Collections.shuffle(line, rnd);
        final java.util.Map<String, Integer> at = new java.util.HashMap<>(); for (int i = 0; i < had.size(); i++) at.put(had.get(i), i);
        Collections.sort(old, (a, b) -> at.get(b[0]) - at.get(a[0]));
        line.addAll(old);
        List<String[]> out = new ArrayList<>(), twin = new ArrayList<>(); Set<String> roots = new HashSet<>();
        for (String[] w : line) { if (out.size() == CELLS) break; if (!w[3].isEmpty() && !roots.add(w[3])) twin.add(w); else out.add(w); }
        for (String[] w : twin) if (out.size() < CELLS) out.add(w);
        Collections.shuffle(out, rnd);
        return out;
    }

    public enum Phase { CLUE, GUESS, END }
    public final List<String[]> words; public final int[] key = new int[CELLS]; public final boolean[] shown = new boolean[CELLS];
    public final int starter; public final boolean together;
    public int turn; public Phase phase = Phase.CLUE; public int guessesLeft, winner, clueNumber; public boolean lostByEnd, lostByTime;
    /** the captain's word when it was typed (else ""), the words opened after it, and how many clues there were */
    public String clueWord = ""; public int opened, clues;

    public LinkGame(List<String[]> words, Random rnd) { this(words, rnd, 0, false); }
    /** `first`: the team that starts, 0 for either */
    public LinkGame(List<String[]> words, Random rnd, int first, boolean together) {
        if (words.size() != CELLS) throw new IllegalArgumentException("words");
        this.words = words; this.together = together; starter = together ? TEAM1 : first == TEAM1 || first == TEAM2 ? first : rnd.nextBoolean() ? TEAM1 : TEAM2; turn = starter;
        List<Integer> cells = new ArrayList<>(); for (int i = 0; i < CELLS; i++) cells.add(i);
        Collections.shuffle(cells, rnd);
        int k = 0;
        for (int i = 0; i < 9; i++) key[cells.get(k++)] = starter;
        if (!together) for (int i = 0; i < 8; i++) key[cells.get(k++)] = other(starter);
        key[cells.get(k++)] = END;
        // the others stay NONE
    }
    public int remaining(int team) { int n = 0; for (int i = 0; i < CELLS; i++) if (key[i] == team && !shown[i]) n++; return n; }
    public int other(int team) { return team == TEAM1 ? TEAM2 : TEAM1; }
    private int next() { return together ? TEAM1 : other(turn); }

    public boolean clue(int n) { return clue(n, ""); }
    /** the captain's clue: 1 to 9 words (the team may open that many and one more), 0 (none of ours is like this one) or UNLIMITED: as many as they like */
    public boolean clue(int n, String word) {
        if (phase != Phase.CLUE || n < 0 || n > UNLIMITED) return false;
        clueNumber = n; clueWord = word == null ? "" : word; guessesLeft = open(n) ? CELLS : n + 1; opened = 0; clues++; phase = Phase.GUESS; return true;
    }
    private static boolean open(int n) { return n == 0 || n == UNLIMITED; }
    /** this turn has no last guess */
    public boolean open() { return phase == Phase.GUESS && open(clueNumber); }

    /** the team opens a word; true when it counted */
    public boolean guess(int cell) {
        if (phase != Phase.GUESS || cell < 0 || cell >= CELLS || shown[cell]) return false;
        shown[cell] = true; opened++; int k = key[cell];
        if (k == END) { lostByEnd = true; winner = together ? 0 : other(turn); phase = Phase.END; return true; }
        if (remaining(TEAM1) == 0) { winner = TEAM1; phase = Phase.END; return true; }
        if (!together && remaining(TEAM2) == 0) { winner = TEAM2; phase = Phase.END; return true; }
        if (k != turn) { pass(); return true; }
        if (!open(clueNumber) && --guessesLeft <= 0) pass();
        return true;
    }
    /** the team may stop: it has opened a word since the clue */
    public boolean mayStop() { return phase == Phase.GUESS && opened > 0; }
    /** the turn ends (the team stopped, a wrong word, the time): the next clue */
    public void pass() { if (phase == Phase.END) return; turn = next(); phase = Phase.CLUE; guessesLeft = 0; clueNumber = 0; clueWord = ""; opened = 0; }
    /** together: the clock is at the end */
    public void timeUp() { if (phase != Phase.END) { lostByTime = true; winner = 0; phase = Phase.END; } }
    public void finish() { if (phase != Phase.END) { winner = 0; phase = Phase.END; } }

    /** the key as the captains' phones get it: one character a cell, '1' team 1, '2' team 2, 'n' a passer-by, 'x' the forbidden word */
    public String keyString() { StringBuilder b = new StringBuilder(); for (int k : key) b.append(k == TEAM1 ? '1' : k == TEAM2 ? '2' : k == END ? 'x' : 'n'); return b.toString(); }
    /** what everybody sees: the same characters for the words that are open, '.' for the others */
    public String openString() { String k = keyString(); StringBuilder b = new StringBuilder(); for (int i = 0; i < CELLS; i++) b.append(shown[i] ? k.charAt(i) : '.'); return b.toString(); }
}
