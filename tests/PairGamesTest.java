package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.author.AuthorGame;
import sa.urtv.screensaver.games.draw.DrawPair;
import sa.urtv.screensaver.games.liar.LiarGame;
import sa.urtv.screensaver.games.liar.LiarPair;

/** The two-person forms of «ارسم وخمّن» and «واحد يكذب» (docs/GAMES-NEW.md), run by tests/pair_games_test.py. Three to ten people are NewGamesTest's. */
final class PairGamesTest {
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }

    static void draw() {
        DrawPair g = new DrawPair(1, true); g.setWord("وردة", "Rose");
        check("draw for two: one turn of drawing each; the drawer cannot guess, a wrong word is refused, the spelling is forgiving", g.rounds() == 2 && g.drawer() == 0 && g.guesser() == 1 && !g.guess(0, "وردة") && !g.guess(1, "نخلة") && !g.guess(1, "") && !g.guess(1, null) && g.known == 0 && g.guess(1, "الوَرْدَه"));
        check("draw for two: a right word is one point for both, once, and another word comes at once", g.known == 1 && !g.guess(1, "وردة") && g.known == 1 && g.another());
        boolean on = true; for (int i = 0; i < 30; i++) { g.setWord("بيت", "House"); on &= i % 2 == 0 ? g.guess(1, "house") && g.another() : g.another(); }
        check("draw for two: against the time there is no end to the words, and «كلمة ثانية» costs nothing", on && g.known == 16 && g.phase == DrawPair.Phase.DRAW);
        g.setWord("باب", ""); check("draw for two: a word without English takes no empty guess", !g.guess(1, "  ") && g.guess(1, "باب"));
        g.endTurn(); check("draw for two: nothing counts after the time", g.phase == DrawPair.Phase.REVEAL && !g.last() && !g.guess(1, "باب"));
        g.next(); check("draw for two: then they change places, the points stay", g.phase == DrawPair.Phase.DRAW && g.drawer() == 1 && g.guesser() == 0 && g.known == 17 && g.word.isEmpty() && g.last());
        g.setWord("شمس", "Sun"); check("draw for two: the other one guesses now", !g.guess(1, "شمس") && g.guess(0, "شمس")); g.endTurn(); g.next(); check("draw for two: then it is over", g.phase == DrawPair.Phase.END && g.known == 18);
        DrawPair n = new DrawPair(2, false); int out = 0; boolean said = true; do { n.setWord("كلمة", ""); out++; said &= n.lastWord() == (out == DrawPair.WORDS); } while (n.another()); DrawPair clock = new DrawPair(1, true); for (int i = 0; i < 9; i++) clock.setWord("كلمة", "");
        check("draw for two without a time: a turn is five words, so it has an end; two turns each are four", out == DrawPair.WORDS && out == 5 && n.rounds() == 4);
        check("draw for two: the fifth word is the last one, and only without a time (R-1849)", said && !clock.lastWord());
        n.endTurn(); n.next(); n.setWord("كلمة", ""); check("draw for two: the next turn has its own five", n.out == 1 && n.another());
    }

    static List<AuthorGame.Prompt> topics(int n) { List<AuthorGame.Prompt> v = new ArrayList<>(); for (int i = 0; i < n; i++) v.add(new AuthorGame.Prompt("t" + i, "موضوع " + i, "Topic " + i, true)); return v; }
    static void liar(String bundle) throws Exception {
        LiarPair g = new LiarPair(5, topics(20));
        check("liar for two: both tell as often: 3, 5 and 6 rounds are 2, 4 and 6", g.total == 4 && new LiarPair(LiarGame.ROUNDS[0], topics(9)).total == 2 && new LiarPair(LiarGame.ROUNDS[2], topics(9)).total == 6);
        String a = g.topic(0).id; HashSet<String> three = new HashSet<>(); for (int i = 0; i < 3; i++) three.add(g.topic(i).id); g.others(); boolean fresh = true; for (int i = 0; i < 3; i++) fresh &= three.add(g.topic(i).id);
        check("liar for two: three different topics, and «مواضيع ثانية» brings three others", three.size() == 6 && fresh && !g.topic(0).id.equals(a));
        check("liar for two: nobody guesses before the stories, and there are only three to choose from", !g.guess(1, 0) && !g.invent(3) && !g.invent(-1) && g.invent(1) && !g.invent(2) && !g.guess(1, 1) && g.invented() == -1);
        g.others(); check("liar for two: after the choice the topics stay", g.phase == LiarPair.Phase.TELL && g.asked().contains(g.topic(0).id));
        g.endTelling(); check("liar for two: only the other one guesses, once", !g.guess(0, 1) && g.guess(1, 1) && !g.guess(1, 0) && g.invented() == -1);
        g.reveal(); check("liar for two: found is 2 for whoever guessed", g.found() && g.invented() == 1 && g.score[1] == 2 && g.score[0] == 0 && g.winner() == 1);
        g.next(); check("liar for two: then the other one tells", g.teller() == 1 && g.other() == 0 && g.phase == LiarPair.Phase.PICK && !g.asked().contains(g.topic(0).id));
        g.invent(0); g.endTelling(); g.guess(0, 2); g.reveal(); check("liar for two: not found is 1 for whoever told", !g.found() && g.score[1] == 3 && g.score[0] == 0 && g.winner() == 1);
        g.next(); g.invent(2); g.endTelling(); g.reveal(); check("liar for two: no guess at all counts as not found", g.score[0] == 1); g.next(); g.invent(0); g.endTelling(); g.reveal(); g.next();
        check("liar for two: over after its rounds, told twice each; only told topics are remembered", g.phase == LiarPair.Phase.END && g.asked().size() == 12 && !g.asked().contains("t0"));
        Random r = new Random(5); LiarPair b = new LiarPair(6, topics(400)); int[] sum = new int[2]; for (int k = 0; k < 4000; k++) { LiarPair x = new LiarPair(6, topics(12)); while (x.phase != LiarPair.Phase.END) { x.invent(r.nextInt(3)); x.endTelling(); x.guess(x.other(), r.nextInt(3)); x.reveal(); sum[0] += x.gained[x.teller()]; sum[1] += x.gained[x.other()]; x.next(); } }
        check("liar for two is fair: with blind guesses telling and guessing bring the same (" + sum[0] + " and " + sum[1] + ")", Math.abs(sum[0] - sum[1]) < sum[0] / 20);
        LiarPair w = new LiarPair(6, topics(4)); boolean ok = true; for (int i = 0; i < 50; i++) { w.others(); ok &= !w.topic(0).id.equals(w.topic(1).id) && !w.topic(1).id.equals(w.topic(2).id) && !w.topic(0).id.equals(w.topic(2).id); }
        check("liar for two: asking for other topics never runs out, and the three always differ", ok);
        List<AuthorGame.Prompt> real = AuthorGame.parse(MiniJson.parse(new String(GameBundle.open("liar", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(bundle))), java.nio.charset.StandardCharsets.UTF_8)));
        int kids = AuthorGame.pick(real, real.size(), true, new HashSet<>(), r).size();
        check("liar for two: the bank is enough for a whole game without a topic twice, for children too (" + kids + " of " + real.size() + ")", kids >= 18);
    }

    public static void main(String[] a) throws Exception { draw(); liar(a[0]); System.exit(failed == 0 ? 0 : 1); }
}
