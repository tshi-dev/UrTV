package sa.urtv.screensaver;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import sa.urtv.screensaver.games.remote.PhoneChoice;
import sa.urtv.screensaver.games.whosaid.WhoSaidGame;

/** For tests/who_said_test.py: the bundled bank as the TV reads it, and how the questions are dealt. args: who-said.gb. Prints PASS/FAIL lines. */
public final class WhoSaidTest {
    static int bad = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) bad++; }

    /** as GamePrefs.remember keeps it: the newest first, each once */
    static void remember(List<String> recent, String id, int max) { recent.remove(id); recent.add(0, id); while (recent.size() > max) recent.remove(recent.size() - 1); }
    static Object tree(int n, String more) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"w\":["); for (int i = 0; i < n; i++) b.append("[\"a").append(i).append("\",1,0,\"w").append(i).append("\",\"A\",\"B\",\"C\",\"D\",\"x\"],"); return MiniJson.parse(b + more + "]}");
    }

    public static void main(String[] a) throws Exception {
        List<WhoSaidGame.Item> all = WhoSaidGame.parse(MiniJson.parse(new String(GameBundle.open("who-said", Files.readAllBytes(Paths.get(a[0]))), "UTF-8")));
        check("the bundled bank opens and passes the game's own check (" + (all == null ? 0 : all.size()) + " items)", all != null && all.size() >= 60); if (all == null) return;
        int least = 1000; StringBuilder n = new StringBuilder(); for (int k = 1; k < WhoSaidGame.KINDS; k++) { int c = WhoSaidGame.of(all, k).size(); least = Math.min(least, c); n.append(' ').append(c); }
        check("every kind has enough for a round (" + n.toString().trim() + ")", least >= 10);
        boolean asks = true, lines = true; for (WhoSaidGame.Item i : all) { boolean verse = i.words.contains(" / "); asks &= (i.kind == WhoSaidGame.PROVERB) == (i.ask == WhoSaidGame.FIRST) && (i.kind != WhoSaidGame.POEM || i.ask == WhoSaidGame.VERSE) && (i.ask != WhoSaidGame.SAID || !verse); lines &= i.words.split(" / ").length <= 2 && !i.about.isEmpty(); }
        check("asked by what it is: a proverb only for whom it is said to come from first, a verse for its poet, no verse with «who said it?»", asks); check("a verse has at most two lines, and every item has its line for the answer", lines);

        // the deal
        Random rnd = new Random(7); boolean cycle = true, two = true; int same = 0, pairs = 0;
        for (int kind = 0; kind < WhoSaidGame.KINDS; kind++) {
            int size = WhoSaidGame.of(all, kind).size(); List<String> recent = new ArrayList<>(), asked = new ArrayList<>(); String last = "";
            while (asked.size() < size * 3) { WhoSaidGame.Deal d = new WhoSaidGame.Deal(all, kind, recent, rnd); for (int i = 0; i < 7 && asked.size() < size * 3; i++) { WhoSaidGame.Question q = d.next(); asked.add(q.item.id); remember(recent, q.item.id, all.size()); if (i > 0) { pairs++; if (q.item.who.equals(last)) same++; } last = q.item.who; } }
            for (int r = 0; r < 3; r++) cycle &= new HashSet<>(asked.subList(r * size, (r + 1) * size)).size() == size;
        }
        check("over many games on one TV: nothing comes again before all the others of what was chosen", cycle); check("the same answer twice after each other is rare (" + same + " of " + pairs + ")", same * 20 < pairs);
        List<String> recent = new ArrayList<>(); for (WhoSaidGame.Item i : WhoSaidGame.of(all, WhoSaidGame.PROVERB)) recent.add(i.id); WhoSaidGame.Question first = new WhoSaidGame.Deal(all, WhoSaidGame.PROVERB, recent, rnd).next(); check("all were asked: the one asked longest ago comes", first.item.id.equals(recent.get(recent.size() - 1)));
        WhoSaidGame.Deal d = new WhoSaidGame.Deal(all, WhoSaidGame.ALL, Collections.<String>emptyList(), rnd); int[] at = new int[4]; boolean four = true, right = true; Set<String> once = new HashSet<>(); WhoSaidGame.Question q; Set<String> orders = new HashSet<>();
        while ((q = d.next()) != null) { at[q.right]++; four &= q.options.size() == 4 && new HashSet<>(q.options).size() == 4; right &= q.options.get(q.right).equals(q.item.who); two &= once.add(q.item.id); List<Integer> o = new ArrayList<>(); for (String s : q.options) o.add(q.item.wrong.indexOf(s)); orders.add(o.toString()); }
        check("four different names, the right one among them, no question twice in a round", four && right && two && once.size() == all.size());
        int lo = Math.min(Math.min(at[0], at[1]), Math.min(at[2], at[3])), hi = Math.max(Math.max(at[0], at[1]), Math.max(at[2], at[3])); check("the right name stands in each of the four places as often (" + at[0] + " " + at[1] + " " + at[2] + " " + at[3] + "), the others mixed (" + orders.size() + " orders)", hi - lo <= 1 && orders.size() == 24);

        // the size of a round
        boolean fits = true; for (int k = 0; k < WhoSaidGame.KINDS; k++) { int size = WhoSaidGame.of(all, k).size(); for (int s = 2; s <= 4; s++) for (int e : WhoSaidGame.EACH) { int x = WhoSaidGame.eachOf(e, s, size); fits &= x >= 1 && x <= e && (x + 1) * s <= size; } }
        check("a round never needs more than there is: the same number for every team, and one over for each in a draw", fits && WhoSaidGame.eachOf(20, 1, 15) == 15);

        // the bank's form
        check("a newer bank may add fields; a bad row is left out, a bad file refused", WhoSaidGame.parse(tree(25, "[\"zz\",1,0,\"w\",\"A\",\"B\",\"C\",\"D\",\"x\",\"more\"]")).size() == 26 && WhoSaidGame.parse(tree(25, "[\"zz\",1,0,\"w\",\"A\",\"A\",\"C\",\"D\",\"x\"],[\"a1\",1,0,\"w\",\"A\",\"B\",\"C\",\"D\",\"x\"],[\"yy\",9,0,\"w\",\"A\",\"B\",\"C\",\"D\",\"x\"],3")).size() == 25
            && WhoSaidGame.parse(tree(5, "[]")) == null && WhoSaidGame.parse(null) == null && WhoSaidGame.parse(MiniJson.parse("{\"v\":2,\"w\":[]}")) == null);

        // the points on the phones, without anything to hear
        PhoneChoice g = new PhoneChoice(3, 0, 2, null, 0); g.ask(4, 2, false); g.answer(0, 2, 30); g.answer(1, 2, 10); g.answer(2, 1, 5); g.answer(2, 2, 6); check("each alone: the first right one 3, the second 2, a wrong one nothing, the first tap counts", g.reveal() && g.score[1] == 3 && g.score[0] == 2 && g.score[2] == 0);
        PhoneChoice t = new PhoneChoice(5, 2, 2, new int[] {1, 0}, 1); t.ask(4, 0, false); t.answer(0, 0, 1); t.answer(2, 0, 2); t.answer(4, 3, 3); t.answer(1, 1, 4); check("teams: what most of the team chose, one point; a wrong one takes nothing", t.reveal() && t.score[0] == 2 && t.score[1] == 0);
        System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED");
    }
}
