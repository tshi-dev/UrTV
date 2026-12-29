package sa.urtv.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 4.4 «مركز التحكم» as one page (the owner, 26 Dec 2026: «good, but just too much, the sliding»): which block stands where, with no Android in it
 * (tests/ControlShapeRun.java runs it). Four large blocks, then one line of eight round ones under them, all on the screen at once; what this TV has
 * beyond those is on the second page. R-1072: the first four places of the person's order are the large ones, so any block can stand in any place. The
 * order and what they hid are two short lists; the ones of the panel before this page are read too.
 */
final class ControlShape {
    private ControlShape() { }

    /** the blocks that stand large and the round ones, in the order of the approved picture; what comes after the eighth round one is on the second page */
    static final String[] BIG = {"games", "matches", "saver", "settings"};
    static final String[] SMALL = {"net", "sound", "bluetooth", "sleep", "speed", "city", "tv", "off", "room", "adhan", "guests", "mirror", "restart", "apps", "asleep"};
    /** the large places, the round ones on the first page, and to a line */
    static final int LARGE = 4, PLACES = 8, ROUNDS = 8;

    /** the rows of the panel before this page, in the order it had (4.3 to 4.4 beta): saved in that order they were never moved by anybody */
    static final String[] OLD_ROWS = {"net", "sound", "speed", "games", "city", "adhan", "tv", "restart", "apps", "saver", "black"};
    /** …and before 4.3.1 */
    static final String OLD_DEFAULT = "net,sound,speed,tv,ours,saver";

    static boolean big(String key) { return Arrays.asList(BIG).contains(key); }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        if (s != null) for (String k : s.split(",")) if (!k.trim().isEmpty()) out.add(k.trim());
        return out;
    }

    /** every block in the person's order: {@code blocks} as this page saved it, else the old panel's {@code rows} read into it, else the picture's own order */
    static List<String> order(String blocks, String rows) {
        Set<String> all = new LinkedHashSet<>(Arrays.asList(BIG));
        all.addAll(Arrays.asList(SMALL));
        if (blocks != null && !blocks.isEmpty()) {
            Set<String> out = new LinkedHashSet<>(split(blocks));
            out.retainAll(all);
            out.addAll(all);   // a block newer than what was saved comes after the ones they placed
            return new ArrayList<>(out);
        }
        List<String> out = new ArrayList<>(all), theirs = split(rows);
        if (OLD_DEFAULT.equals(rows) || sorted(theirs)) return out;
        // the old panel moved its rows only: they take the rows' places here in the person's order, everything else stays where it is
        theirs.removeIf(k -> big(k) || !out.contains(k));
        List<Integer> places = new ArrayList<>();
        for (String k : theirs) places.add(out.indexOf(k));
        places.sort(null);
        for (int i = 0; i < theirs.size(); i++) out.set(places.get(i), theirs.get(i));
        return out;
    }

    /** in the old panel's own order: saved with it, never moved */
    private static boolean sorted(List<String> rows) {
        int last = -1;
        for (String k : rows) {
            int at = Arrays.asList(OLD_ROWS).indexOf(k);
            if (at < 0) continue;
            if (at < last) return false;
            last = at;
        }
        return true;
    }

    /**
     * What the person hid. The old panel started with «شاشة التوقف» off (its button is on the home) and wrote that down as if it were a choice, so an
     * old list says nothing about it; everything else in it stays hidden. «الإعدادات» is never hidden.
     */
    static Set<String> hidden(String blocks, String off) {
        Set<String> out = new LinkedHashSet<>(split(off));
        if (blocks == null || blocks.isEmpty()) out.remove("saver");
        out.remove("settings");
        return out;
    }

    /** the large blocks to show, in order: what stands in the first LARGE places; one hidden, or one this TV does not have, and the others close up */
    static List<String> bigs(List<String> order, Set<String> hidden, Collection<String> here) { return shown(order.subList(0, Math.min(LARGE, order.size())), hidden, here); }

    private static List<String> smalls(List<String> order, Set<String> hidden, Collection<String> here) { return shown(order.subList(Math.min(LARGE, order.size()), order.size()), hidden, here); }

    private static List<String> shown(List<String> of, Set<String> hidden, Collection<String> here) {
        List<String> out = new ArrayList<>();
        for (String k : of) if (here.contains(k) && !hidden.contains(k)) out.add(k);
        return out;
    }

    /** the first page's round blocks, at most PLACES: one hidden, or one this TV does not have, and the next one takes its place */
    static List<String> first(List<String> order, Set<String> hidden, Collection<String> here) {
        List<String> s = smalls(order, hidden, here);
        return new ArrayList<>(s.subList(0, Math.min(PLACES, s.size())));
    }

    /** the second page: the round blocks after those */
    static List<String> rest(List<String> order, Set<String> hidden, Collection<String> here) {
        List<String> s = smalls(order, hidden, here);
        return new ArrayList<>(s.subList(Math.min(PLACES, s.size()), s.size()));
    }

    /** …and after them the ones that are hidden, to be brought back */
    static List<String> away(List<String> order, Set<String> hidden, Collection<String> here) {
        List<String> out = new ArrayList<>();
        for (String k : order) if (here.contains(k) && hidden.contains(k)) out.add(k);
        return out;
    }

    /** the two change places */
    static List<String> swapped(List<String> order, String a, String b) {
        List<String> out = new ArrayList<>(order);
        int i = out.indexOf(a), j = out.indexOf(b);
        if (i < 0 || j < 0) return out;
        out.set(i, b);
        out.set(j, a);
        return out;
    }

    /** {@code n} blocks as lines of ROUNDS at most, the first the longer: 9 is 5 and 4, never one alone under eight */
    static int[] lines(int n) {
        int rows = (n + ROUNDS - 1) / ROUNDS;
        int[] out = new int[rows];
        for (int i = 0, left = n; i < rows; i++) { out[i] = (left + rows - i - 1) / (rows - i); left -= out[i]; }
        return out;
    }

    /** a line of blocks across {@code w} px with {@code gap} between them, the share of each by its weight: {start, width} of every one, from the start side; together they fill the line */
    static int[][] across(float[] weights, int w, int gap) {
        float sum = 0;
        for (float x : weights) sum += x;
        int[][] out = new int[weights.length][];
        float room = w - gap * (weights.length - 1), at = 0;
        for (int i = 0; i < weights.length; i++) {
            float wide = room * weights[i] / sum;
            int from = Math.round(at) + gap * i;
            out[i] = new int[] {from, Math.round(at + wide) + gap * i - from};
            at += wide;
        }
        return out;
    }

    /**
     * The large blocks' places, {start, top, width, height} of each in a room of {@code w} x {@code h}, as the approved picture has them: one tall, the wide one
     * in the middle, and the last two over each other at the end side. Three stand tall with the middle one wide; two share the room; one has all of it.
     */
    static int[][] large(int n, int w, int h, int gap) {
        if (n <= 0) return new int[0][];
        int[][] at = across(n == 1 ? new float[] {1} : n == 2 ? new float[] {1, 1} : new float[] {488, 704, 488}, w, gap), out = new int[n][];
        for (int i = 0; i < Math.min(n, 3); i++) out[i] = new int[] {at[i][0], 0, at[i][1], h};
        if (n == 4) {
            int upper = Math.round((h - gap) * 300f / 496);
            out[2] = new int[] {at[2][0], 0, at[2][1], upper};
            out[3] = new int[] {at[2][0], upper + gap, at[2][1], h - gap - upper};
        }
        return out;
    }

    static final int BEFORE = 0, AFTER = 1, UP = 2, DOWN = 3;

    /**
     * An arrow from the block {@code me} ({start, top, width, height}): to the side, the nearest one that stands beside it (of two, the one nearer to its middle);
     * up and down, the nearest line there and in it the block whose middle is nearest. Its number in {@code all}, or -1: nothing there, and nothing wraps.
     */
    static int to(int[] me, int[][] all, int dir) {
        boolean side = dir == BEFORE || dir == AFTER;
        int a = side ? 0 : 1, b = side ? 1 : 0, best = -1;
        long least = Long.MAX_VALUE;
        for (int i = 0; i < all.length; i++) {
            int[] o = all[i];
            int gap = dir == BEFORE || dir == UP ? me[a] - (o[a] + o[a + 2]) : o[a] - (me[a] + me[a + 2]);
            if (gap < 0 || side && (o[b] >= me[b] + me[b + 2] || me[b] >= o[b] + o[b + 2])) continue;
            long d = gap * 100_000L + Math.abs((2L * me[b] + me[b + 2]) - (2L * o[b] + o[b + 2]));
            if (d < least) { least = d; best = i; }
        }
        return best;
    }

    /** «الأذان والإقامة» comes up to the first page's head while the next prayer is this near */
    static final long ADHAN_NEAR_MS = 60 * 60_000L;
    static boolean adhanNear(long at, long now) { return at > now && at - now <= ADHAN_NEAR_MS; }
}
