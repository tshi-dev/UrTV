package sa.urtv.home;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 4.5 «العيدية», just for fun: what is on the hidden cards. A grown-up writes them, they are mixed, and each child opens one with the remote. No money moves and nothing leaves the TV. The
 * cards are that day's only, or the Eid's first day's when they are written on the evenings before it: read on any other day they are none. No Android in here (tests/eid_gifts_test.py).
 */
final class EidGifts {
    /** cards at the most; letters of a card's own words at the most */
    static final int MOST = 8, LONG = 24;
    /** a card that is not an amount: a present; and the mark before the grown-up's own words */
    static final String GIFT = "gift", OWN = "=";
    /** what OK goes through, an empty card first: riyals, then a present */
    private static final String[] READY = {"", "10", "20", "50", "100", "200", "500", GIFT};

    final long day;
    /** while they are written: {@link #MOST} places, "" an empty one; hidden: only the written ones, mixed */
    final List<String> cards;
    final boolean hidden;
    final boolean[] open;

    private EidGifts(long day, List<String> cards, boolean hidden, boolean[] open) {
        this.day = day;
        this.cards = Collections.unmodifiableList(cards);
        this.hidden = hidden;
        this.open = open;
    }

    static EidGifts none(long day) { return new EidGifts(day, new ArrayList<>(Collections.nCopies(MOST, "")), false, new boolean[MOST]); }

    int written() { int n = 0; for (String c : cards) if (!c.isEmpty()) n++; return n; }
    int opened() { int n = 0; for (boolean o : open) if (o) n++; return n; }
    boolean over() { return hidden && opened() == cards.size(); }

    /** the next ready one after {@code now}; after the grown-up's own words, an empty card */
    static String step(String now) {
        for (int i = 0; i < READY.length; i++) if (READY[i].equals(now)) return READY[(i + 1) % READY.length];
        return "";
    }

    /** the words as a card keeps them: one line, no more than fits; "" for nothing */
    static String own(String typed) {
        String s = typed == null ? "" : typed.replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ").trim();
        if (s.codePointCount(0, s.length()) > LONG) s = s.substring(0, s.offsetByCodePoints(0, LONG)).trim();
        return s.isEmpty() ? "" : OWN + s;
    }

    EidGifts write(int i, String card) {
        if (hidden || i < 0 || i >= cards.size()) return this;
        List<String> c = new ArrayList<>(cards);
        c.set(i, card);
        return new EidGifts(day, c, false, new boolean[c.size()]);
    }

    /** hidden and mixed: nobody knows any more which is which; with nothing written, as they were */
    EidGifts hide(Random r) {
        List<String> c = new ArrayList<>();
        for (String s : cards) if (!s.isEmpty()) c.add(s);
        if (hidden || c.isEmpty()) return this;
        Collections.shuffle(c, r);
        return new EidGifts(day, c, true, new boolean[c.size()]);
    }

    EidGifts open(int i) {
        if (!hidden || i < 0 || i >= open.length || open[i]) return this;
        boolean[] o = open.clone();
        o[i] = true;
        return new EidGifts(day, cards, true, o);
    }

    // ---------------------------------------------------------------- how they stand, px of 1920 x 1080

    /** the row reaches from one edge of the title to the other */
    static final int ROOM = 1700;

    /** one row whatever their number: how wide an envelope is */
    static int wide(int n) { return n <= 6 ? 240 : n == 7 ? 208 : 184; }

    /** and the room between two */
    static float gap(int n) { return n < 2 ? 0 : Math.min(110f, (ROOM - n * wide(n)) / (n - 1f)); }

    /** the middle of envelope {@code i} of {@code n}, from the side the reading starts at */
    static float middle(int i, int n) { return 960 + (i - (n - 1) / 2f) * (wide(n) + gap(n)); }

    /** the line they stand on: fewer are larger, and stand a little lower */
    static int foot(int n) { return n <= 6 ? 902 : 880; }

    /** the first one that is still closed; the first of all when none is */
    int next() { for (int i = 0; i < open.length; i++) if (hidden && !open[i]) return i; return 0; }

    // ---------------------------------------------------------------- the gold that falls when one is opened

    /** all of it lies still after this */
    static final long FALL_MS = 2000;

    /** one piece: where it comes to lie, how large it is, and when it starts */
    static final class Piece {
        final float x, y, half, light, turn;
        final int gold, wait;
        Piece(float x, float y, float half, float light, float turn, int gold, int wait) { this.x = x; this.y = y; this.half = half; this.light = light; this.turn = turn; this.gold = gold; this.wait = wait; }
        /** how far of its way it is {@code ms} after the start, 0 to 1: slower towards its place */
        float at(long ms) { float p = Math.max(0, Math.min(1, (ms - wait) / 1300f)); return 1 - (1 - p) * (1 - p) * (1 - p); }
    }

    /** the same places every time, beside the card and not on the words under it; none on another */
    static Piece[] pieces() {
        Random r = new Random(11);
        List<Piece> all = new ArrayList<>();
        int[] turns = {0, 12, -18, 30}, sizes = {6, 8, 11, 14};
        for (int k = 0; k < 4000 && all.size() < 56; k++) {
            float x = 40 + r.nextInt(1840), y = 24 + r.nextInt(900);
            boolean free = !(x > 550 && x < 1370 && y > 120) && !(x > 1380 && y > 830);
            for (Piece p : all) free &= Math.hypot(p.x - x, p.y - y) > 84;
            if (free) all.add(new Piece(x, y, sizes[r.nextInt(4)], .6f + r.nextFloat() * .4f, turns[r.nextInt(4)], r.nextInt(4), r.nextInt(700)));
        }
        return all.toArray(new Piece[0]);
    }

    /** kept from a day before {@code today}: to be taken away. Of a later day it stays: then it is the clock that is wrong (a TV after a power cut starts years back until it has the time) */
    static boolean gone(String kept, long today) {
        String day = kept.split("\n", 2)[0];
        return !kept.isEmpty() && (!day.matches("-?\\d{1,9}") || Long.parseLong(day) < today);
    }

    String pack() {
        StringBuilder b = new StringBuilder().append(day).append('\n').append(hidden ? 'h' : 'w');
        for (boolean o : open) b.append(o ? '1' : '0');
        for (String c : cards) b.append('\n').append(c);
        return b.toString();
    }

    /** the day they are for: written up to three days before the Eid they wait for its first day, else today's */
    static long forDay(long today, long first) { return first > today && first - today <= 3 ? first : today; }

    /** what was kept for that day; also when the moon has moved the Eid by one day since. A day gone by is none */
    static EidGifts read(String kept, long today, long first) {
        long to = forDay(today, first);
        for (long d = to - 1; d <= to + 1; d++) {
            if (d == to || d < today) continue;
            EidGifts g = read(kept, d);
            if (g.written() > 0) return new EidGifts(to, g.cards, g.hidden, g.open);
        }
        return read(kept, to);
    }

    /** what was kept, when it is {@code today}'s and whole; else none */
    static EidGifts read(String kept, long today) {
        String[] l = kept == null ? new String[0] : kept.split("\n", -1);
        int n = l.length - 2;
        if (n < 1 || n > MOST || !l[0].equals(String.valueOf(today)) || !l[1].matches("[hw][01]{" + n + "}") || l[1].charAt(0) == 'w' && n != MOST) return none(today);
        boolean hidden = l[1].charAt(0) == 'h';
        List<String> c = new ArrayList<>();
        boolean[] o = new boolean[n];
        for (int i = 0; i < n; i++) {
            String s = l[i + 2];
            boolean ready = java.util.Arrays.asList(READY).contains(s), own = s.startsWith(OWN) && own(s.substring(1)).equals(s);
            if (!ready && !own || hidden && s.isEmpty()) return none(today);
            c.add(s);
            o[i] = hidden && l[1].charAt(i + 1) == '1';
        }
        return new EidGifts(today, c, hidden, o);
    }
}
