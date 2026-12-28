package sa.urtv.home;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 4.5 «العيدية», just for fun: what is on the hidden cards. A grown-up writes them, they are mixed, and each child opens one with the remote. No money moves and nothing leaves the TV. The
 * cards are that day's only: read on any other day they are none. No Android in here (tests/eid_gifts_test.py).
 */
final class EidGifts {
    /** the owner wants another «العيدية» (27 Dec 2026) and has not said yes to this one: its button is not drawn, nothing opens its page, and the manifest keeps the page off */
    static final boolean OFFERED = false;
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

    /** the cards beside each other: up to four in one line, more in two */
    static int across(int n) { return n <= 4 ? Math.max(1, n) : (n + 1) / 2; }

    String pack() {
        StringBuilder b = new StringBuilder().append(day).append('\n').append(hidden ? 'h' : 'w');
        for (boolean o : open) b.append(o ? '1' : '0');
        for (String c : cards) b.append('\n').append(c);
        return b.toString();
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
