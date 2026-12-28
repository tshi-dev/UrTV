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

        StringBuilder lines = new StringBuilder();
        for (int n = 1; n <= 8; n++) lines.append(EidGifts.across(n));
        check("up to four beside each other, more in two lines", lines.toString().equals("12343344"), lines);
        System.exit(bad == 0 ? 0 : 1);
    }
}
