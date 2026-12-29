package sa.urtv.home;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** tests/eid_gifts_test.py: the cards of «العيدية» (EidGifts), what is promised about them */
public final class EidGiftsRun {
    private static int bad;

    private static void check(String name, boolean ok, Object detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + detail));
        if (!ok) bad++;
    }

    private static List<String> sorted(List<String> l) { List<String> s = new ArrayList<>(l); Collections.sort(s); return s; }
    private static List<String> written(EidGifts g) { List<String> s = new ArrayList<>(); for (String c : g.cards) if (!c.isEmpty()) s.add(c); return s; }

    public static void main(String[] a) {
        final long day = 20886;
        EidGifts none = EidGifts.none(day);
        check("a new page: eight empty cards, nothing hidden", none.cards.size() == 8 && none.written() == 0 && !none.hidden && !none.over(), none.pack());

        StringBuilder round = new StringBuilder();
        String c = "";
        for (int i = 0; i < 8; i++) { c = EidGifts.step(c); round.append(c).append(' '); }
        check("OK goes through the ready ones and back to an empty card", round.toString().equals("10 20 50 100 200 500 gift  "), round);
        check("after the grown-up's own words OK empties the card", EidGifts.step("=بحر").isEmpty(), EidGifts.step("=بحر"));

        String big = "1234567890123456789012345678", faces = String.join("", Collections.nCopies(30, "\uD83C\uDF81"));
        check("own words: one line, trimmed", EidGifts.own("  مشوار\n\tللبحر \r\n").equals("=مشوار للبحر"), EidGifts.own("  مشوار\n\tللبحر \r\n"));
        check("own words: no more than a card holds, and no letter cut in two", EidGifts.own(big).length() == 25 && EidGifts.own(faces).equals("=" + faces.substring(0, 48)), EidGifts.own(faces).length());
        check("nothing typed is an empty card", EidGifts.own(null).isEmpty() && EidGifts.own(" \n ").isEmpty(), "");

        EidGifts w = none.write(0, "50").write(1, "100").write(2, EidGifts.GIFT).write(5, EidGifts.own("مشوار للبحر")).write(7, "20");
        check("writing changes one card and leaves what was there", w.written() == 5 && none.written() == 0 && w.write(-1, "10") == w && w.write(8, "10") == w, w.pack());
        check("with nothing written there is nothing to hide", none.hide(new Random(1)) == none, "");
        boolean same = true, moved = false;
        for (int s = 0; s < 200; s++) {
            EidGifts h = w.hide(new Random(s));
            same &= h.hidden && h.cards.size() == 5 && h.opened() == 0 && sorted(h.cards).equals(sorted(written(w)));
            moved |= !h.cards.equals(written(w));
        }
        check("hidden: every written card once, no empty one, none open", same, "");
        check("and mixed", moved, "");

        EidGifts h = w.hide(new Random(3));
        check("hidden cards cannot be written on, or mixed again", h.write(0, "10") == h && h.hide(new Random(4)) == h, "");
        check("a card that is not hidden cannot be opened", w.open(0) == w, "");
        EidGifts one = h.open(2);
        check("a press opens one card, and only that one", one.opened() == 1 && one.open[2] && h.opened() == 0 && one.cards.equals(h.cards), one.pack());
        check("opened again, or outside, it is as it was", one.open(2) == one && one.open(5) == one && one.open(-1) == one, "");
        EidGifts all = one;
        for (int i = 0; i < 5; i++) { check("not over before the last card (" + all.opened() + ")", !all.over(), ""); all = all.open(i == 2 ? 4 : i == 4 ? 2 : i); if (all.over()) break; }
        check("over when the last one is open", all.over() && all.opened() == 5, all.pack());

        for (EidGifts g : new EidGifts[] {none, w, h, one, all}) {
            EidGifts r = EidGifts.read(g.pack(), day);
            check("kept and read again it is the same (" + g.opened() + " open, " + (g.hidden ? "hidden" : "written") + ")", r.pack().equals(g.pack()) && r.hidden == g.hidden && r.opened() == g.opened(), r.pack());
            check("on another day there are none of them", EidGifts.read(g.pack(), day + 1).pack().equals(EidGifts.none(day + 1).pack()) && EidGifts.read(g.pack(), day - 1).written() == 0, "");
        }
        String[] broken = {null, "", "x", "20886", "20886\n", "20886\nh", "20886\nh0\n", "20886\nh0\n999", "20886\nh0\n50\n50", "20886\nh00\n50", "20886\nw0\n50", "20886\nh2\n50", "20886\nq0\n50", "20886\nh0\n=",
                "20886\nh0\n= بحر", "20886\nh0\n=" + big, "20886\nh000000000\n10\n10\n10\n10\n10\n10\n10\n10\n10", w.pack() + "\n10", w.pack().substring(0, w.pack().length() - 3)};
        for (String s : broken) { EidGifts r = EidGifts.read(s, day); check("not whole: an empty page, no error (" + (s == null ? "null" : s.replace("\n", "/")) + ")", r.pack().equals(none.pack()), r.pack()); }

        // a power cut: the clock starts years back, and the day's cards wait for the right time; what is of a day gone by goes
        EidGifts eve = EidGifts.read("", day - 1, day).write(0, "50").hide(new java.util.Random(1));
        check("written on the evening before: for the Eid's first day, and there in the morning", eve.day == day && EidGifts.read(eve.pack(), day - 1, day).pack().equals(eve.pack()) && EidGifts.read(eve.pack(), day, day).pack().equals(eve.pack()) && !EidGifts.gone(eve.pack(), day), eve.pack());
        check("the moon moved the Eid a day on, or back: still there", EidGifts.read(eve.pack(), day, day + 1).written() == 1 && EidGifts.read(eve.pack(), day, day + 1).day == day + 1 && EidGifts.read(eve.pack(), day - 1, day - 1).written() == 1, "");
        check("the second day of the Eid: gone", EidGifts.read(eve.pack(), day + 1, day).written() == 0 && EidGifts.gone(eve.pack(), day + 1), "");
        check("weeks before: that day's only", EidGifts.read("", day - 40, day).day == day - 40 && EidGifts.forDay(day - 3, day) == day && EidGifts.forDay(day - 4, day) == day - 4, "");
        check("kept of a day gone by: taken away", EidGifts.gone(h.pack(), day + 1) && EidGifts.gone(w.pack(), day + 400), "");
        check("of today, or of a later day (the clock is wrong after a power cut): it stays", !EidGifts.gone(h.pack(), day) && !EidGifts.gone(h.pack(), day - 1) && !EidGifts.gone(one.pack(), 0), "");
        check("and what is no day at all goes, nothing kept is left alone", EidGifts.gone("x\nh0\n50", day) && EidGifts.gone("99999999999999999999\nh0\n50", day) && !EidGifts.gone("", day), "");
        check("opened, then the wrong clock, then the right one: open still, the others closed still", EidGifts.read(one.pack(), 0).written() == 0 && EidGifts.read(one.pack(), day).pack().equals(one.pack()), "");

        // one row of up to eight
        for (int n = 1; n <= 8; n++) {
            float first = EidGifts.middle(0, n) - EidGifts.wide(n) / 2f, last = EidGifts.middle(n - 1, n) + EidGifts.wide(n) / 2f;
            boolean apart = true;
            for (int i = 1; i < n; i++) apart &= EidGifts.middle(i, n) - EidGifts.middle(i - 1, n) >= EidGifts.wide(n) + 28;
            check("one row of " + n + ": inside the page's sides, the same room at both, and never one on the other", first >= 109.5f && last <= 1810.5f && Math.abs(first + last - 1920) < .5f && apart, first + " " + last);
        }
        check("fewer are never smaller", EidGifts.wide(1) == EidGifts.wide(6) && EidGifts.wide(6) > EidGifts.wide(7) && EidGifts.wide(7) > EidGifts.wide(8), "");
        check("the focus starts on the first closed one", h.next() == 0 && h.open(0).open(1).next() == 2 && all.next() == 0 && w.next() == 0 && one.open(0).next() == 1, h.open(0).open(1).next());

        // the gold: once, and it lies still
        EidGifts.Piece[] p = EidGifts.pieces(), q = EidGifts.pieces();
        boolean still = true, starts = true, back = true, free = true, twice = p.length == q.length;
        for (int i = 0; i < p.length; i++) {
            still &= p[i].at(EidGifts.FALL_MS) == 1 && p[i].at(EidGifts.FALL_MS * 50) == 1;
            starts &= p[i].at(0) == 0 && p[i].at(-5) == 0;
            for (long t = 0; t < EidGifts.FALL_MS; t += 50) back &= p[i].at(t + 50) >= p[i].at(t);
            free &= p[i].x > 0 && p[i].x < 1920 && p[i].y > 0 && p[i].y < 1080 && !(p[i].x > 600 && p[i].x < 1320 && p[i].y > 150) && !(p[i].x > 1400 && p[i].y > 850);
            twice &= p[i].x == q[i].x && p[i].y == q[i].y;
        }
        check("the gold: a few pieces, the same places every time", p.length >= 30 && p.length <= 60 && twice, p.length);
        check("every one comes down once, never up again, and lies still after two seconds", still && starts && back && EidGifts.FALL_MS <= 2000, "");
        check("none on the card, none on the words under it", free, "");
        System.exit(bad == 0 ? 0 : 1);
    }
}
