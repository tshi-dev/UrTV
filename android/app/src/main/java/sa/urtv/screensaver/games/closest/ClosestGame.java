package sa.urtv.screensaver.games.closest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import sa.urtv.screensaver.games.AskRound;

/**
 * «أقرب رقم»: the items and the rules (no Android, tests/NewGamesTest.java). A question whose answer is a whole number; everyone types a guess on their phone; the
 * closest wins 3 points (5 for the exact number), the next 2, the next 1 (with two people the closest alone); guesses at the same distance share the same points. The file:
 * Someone alone gets a point for a guess that is NEAR. On the one remote the nearest of four numbers is picked (`options`).
 * {"v":1,"items":[{"i","q":["ar","en"],"v":86400,"u":["ثانية","seconds"],"d":1,"k":1,"s":"source"}]}; an unusable item is skipped, not the file. docs/GAMES-NEW.md.
 */
public final class ClosestGame implements AskRound {
    public static final int MIN_PLAYERS = 1, MAX_PLAYERS = 10, ITEMS_MIN = 40, EXACT = 5;
    public static final int[] QUESTIONS = {8, 10, 12}, SECONDS = {20, 30, 60, 0};   // 0: no time
    public static final long VALUE_MAX = 9_999_999_999_999L;

    public static final class Item {
        public final String id; public final String[] q, u; public final long value; public final boolean kids; public final int diff;
        Item(String id, String qa, String qe, long value, String ua, String ue, int diff, boolean kids) { this.id = id; q = new String[] {qa, qe}; u = new String[] {ua, ue}; this.value = value; this.diff = diff; this.kids = kids; }
        public String text(boolean en) { return en && !q[1].isEmpty() ? q[1] : q[0]; }
        public String unit(boolean en) { return en && !u[1].isEmpty() ? u[1] : u[0]; }
    }

    public static List<Item> parse(Object tree) {
        if (!(tree instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) tree;
        if (!(m.get("v") instanceof Number) || ((Number) m.get("v")).intValue() != 1 || !(m.get("items") instanceof List)) return null;
        List<Item> out = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (Object o : (List<?>) m.get("items")) {
            if (!(o instanceof Map)) continue;
            Map<?, ?> p = (Map<?, ?>) o;
            Object id = p.get("i"), q = p.get("q"), v = p.get("v"), u = p.get("u"), d = p.get("d"), k = p.get("k");
            if (!(id instanceof String) || !ids.add((String) id) || !(q instanceof List) || ((List<?>) q).size() < 1 || !(((List<?>) q).get(0) instanceof String) || !(v instanceof Number)) continue;
            double dv = ((Number) v).doubleValue();
            if (dv != Math.rint(dv) || dv < 0 || dv > VALUE_MAX) continue;
            List<?> ql = (List<?>) q, ul = u instanceof List ? (List<?>) u : new ArrayList<>();
            String qa = ((String) ql.get(0)).trim(), qe = ql.size() > 1 && ql.get(1) instanceof String ? ((String) ql.get(1)).trim() : "";
            String ua = ul.size() > 0 && ul.get(0) instanceof String ? (String) ul.get(0) : "", ue = ul.size() > 1 && ul.get(1) instanceof String ? (String) ul.get(1) : "";
            if (qa.isEmpty() || qa.length() > 200 || qe.length() > 240 || (qa + qe + ua + ue).indexOf('·') >= 0) continue;
            out.add(new Item((String) id, qa, qe, (long) dv, ua, ue, d instanceof Number ? ((Number) d).intValue() : 2, k instanceof Number && ((Number) k).intValue() == 1));
        }
        return out.size() >= ITEMS_MIN ? out : null;
    }

    /** the kinds of the choice: everything, what is not a country's area, how large the countries are */
    public static final int ALL = 0, KNOWLEDGE = 1, AREAS = 2;
    /** the items of a kind and a level (1 to 3; 0: any) */
    public static List<Item> of(List<Item> all, int kind, int level) {
        List<Item> v = new ArrayList<>();
        for (Item p : all) if ((level == 0 || p.diff == level) && (kind == ALL || (kind == AREAS) == p.u[1].equals("km2"))) v.add(p);
        return v;
    }

    public static List<Item> pick(List<Item> all, int n, boolean kids, Set<String> recent, Random rnd) {
        List<Item> fresh = new ArrayList<>(), old = new ArrayList<>();
        for (Item p : all) if (!kids || p.kids) (recent.contains(p.id) ? old : fresh).add(p);
        Collections.shuffle(fresh, rnd); Collections.shuffle(old, rnd);
        fresh.addAll(old);
        return new ArrayList<>(fresh.subList(0, Math.min(n, fresh.size())));
    }

    /** three digits and no fourth stand after the comma: «86,400», not «2,5» */
    private static boolean thousands(String s, int at) { for (int k = 0; k < 4; k++) if ((at + k < s.length() && Character.isDigit(s.charAt(at + k))) != (k < 3)) return false; return true; }
    /** what a phone typed as a number: Arabic-Indic or Latin digits, spaces and group marks ignored, at most 13 digits; null when it is not a whole number */
    public static Long number(String raw) {
        if (raw == null) return null;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            int d = Character.digit(c, 10);   // Latin, Arabic-Indic and Persian digits alike: no conversion by hand
            if (d >= 0 && c < 0x1000) b.append((char) ('0' + d));
            else if (c == ' ' || c == '٬' || (c == ',' || c == '،') && thousands(raw, i + 1)) continue;
            else return null;
        }
        if (b.length() == 0 || b.length() > 13) return null;
        return Long.parseLong(b.toString());
    }

    /**
     * Four numbers for the one remote, from small to big; one of them is the nearest to the answer, at any place. A small answer stands among them as it is, each step an eighth of it; from ten
     * thousand up all four are round numbers, each more than half as big again as the one before.
     */
    public static long[] options(long value, Random r) {
        long[] o = new long[4]; boolean big = value >= 10_000; long step = Math.max(1, Math.round(value / 8.0)); int k = r.nextInt(4); if (!big) k = (int) Math.min(k, Math.max(0, (value - 1) / step));
        for (int i = 0; i < 4; i++) o[i] = big ? round2(value * Math.pow(1.6, i - k)) : value + (i - k) * step;
        return o;
    }
    /** two digits that count, then zeros: 2381741 -> 2400000 */
    static long round2(double v) { long u = 1; while (v / u >= 100) u *= 10; return Math.round(v / u) * u; }
    /** the place of the option that is nearest to `value` */
    public static int nearest(long[] o, long value) { int b = 0; for (int i = 1; i < o.length; i++) if (Math.abs(o[i] - value) < Math.abs(o[b] - value)) b = i; return b; }
    /** near enough for someone alone: a fifth of the answer away at most */
    public static boolean near(long guess, long value) { return Math.abs(guess - value) * 5 <= value; }

    // ---------------------------------------------------------------- the game

    public enum Phase { ASK, REVEAL, END }
    public final int players, total; public final List<Item> items; public final int[] score, gained;
    public Phase phase; public int index;
    private final Long[] guess; private List<Integer> ranking = new ArrayList<>();

    public ClosestGame(int players, List<Item> items) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players");
        this.players = players; this.items = items; total = items.size(); score = new int[players]; gained = new int[players]; guess = new Long[players];
        phase = total == 0 ? Phase.END : Phase.ASK;
    }
    public Item item() { return phase == Phase.END ? null : items.get(index); }

    /** a player's guess (once); false when it is not a number or the question is over */
    public boolean submit(int p, String text) {
        Long g = number(text);
        if (phase != Phase.ASK || p < 0 || p >= players || guess[p] != null || g == null) return false;
        guess[p] = g; return true;
    }
    public int answered() { int n = 0; for (Long g : guess) if (g != null) n++; return n; }
    public boolean allIn() { return answered() == players; }
    public Long guessOf(int p) { return guess[p]; }

    /** the answer is shown: the guesses ranked by distance; 3, 2, 1 points to the first three distances (5 for the exact one), ties share; of two people the nearer one alone scores */
    @Override public void reveal() {
        if (phase != Phase.ASK) return;
        long v = item().value;
        java.util.Arrays.fill(gained, 0);
        ranking = new ArrayList<>();
        for (int p = 0; p < players; p++) if (guess[p] != null) ranking.add(p);
        java.util.Collections.sort(ranking, (a, b) -> Long.compare(Math.abs(guess[a] - v), Math.abs(guess[b] - v)));
        int place = 0; long last = -1;
        for (int p : ranking) {
            long d = Math.abs(guess[p] - v);
            if (d != last) { place++; last = d; }
            if (place > (players == 2 ? 1 : 3)) break;   // two people: the nearer one alone, or both when they are as near (R-1842)
            gained[p] = players == 1 ? near(guess[p], v) ? 1 : 0 : place == 1 ? (d == 0 ? EXACT : 3) : place == 2 ? 2 : 1;
        }
        for (int p = 0; p < players; p++) score[p] += gained[p];
        phase = Phase.REVEAL;
    }
    /** the players with a guess, the closest first */
    public List<Integer> ranking() { return ranking; }
    public long distance(int p) { return guess[p] == null ? -1 : Math.abs(guess[p] - item().value); }

    @Override public void next() {
        if (phase != Phase.REVEAL) return;
        index++; java.util.Arrays.fill(guess, null);
        phase = index >= total ? Phase.END : Phase.ASK;
    }
    @Override public void finish() { phase = Phase.END; }
    @Override public int players() { return players; }
    @Override public int total() { return total; }
    @Override public int index() { return index; }
    @Override public boolean over() { return phase == Phase.END; }
    @Override public boolean give(int p, int act, String text, long atMs) { return submit(p, text); }
    @Override public boolean gave(int p) { return guess[p] != null; }
    @Override public int score(int p) { return score[p]; }
    @Override public int gained(int p) { return gained[p]; }
    /** the side of the nearest guess */
    @Override public boolean right(int[] team, int side) { if (!ranking.isEmpty() && players > 1) for (int p : ranking) if (team[p] == side && distance(p) == distance(ranking.get(0))) return true; return false; }
    public List<String> asked() { List<String> v = new ArrayList<>(); for (int i = 0; i < Math.min(total, index + 1); i++) v.add(items.get(i).id); return v; }
}
