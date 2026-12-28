package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import sa.urtv.screensaver.games.charades.CharadesGame;
import sa.urtv.screensaver.games.charades.CharadesWords;
import sa.urtv.screensaver.games.domino.DominoGame;
import sa.urtv.screensaver.games.domino.Tile;
import sa.urtv.screensaver.games.forehead.ForeheadGame;
import sa.urtv.screensaver.games.oddone.OddOneGame;
import sa.urtv.screensaver.games.oddone.OddOneWords;

/** The switch between the phones and the remote in the middle of a round (R-920 to R-924), the rules on a plain JVM: play, points, switch, the same points under the same names, and back. */
public class SwitchPointsRun {
    static final long[] now = {1_000_000}; static int failed;
    static void check(String what, boolean ok, Object extra) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + extra)); if (!ok) failed++; }
    static List<QuizRoom.Q> qs(int from, int n) { List<QuizRoom.Q> v = new ArrayList<>(); for (int i = from; i < from + n; i++) v.add(new QuizRoom.Q("q" + i, new String[] {"a", "b", "c", "d"}, i % 4)); return v; }
    static QuizRoom room() { return new QuizRoom("1234", () -> now[0], new Random(5)); }
    static QuizRoom.Player in(QuizRoom r, String name) { now[0] += 4000; return r.join("1234", name, 0, null).player; }
    static int score(QuizRoom r, String name) { for (QuizRoom.Player p : r.players()) if (p.name.equals(name)) return p.score; return -1; }
    static void answer(QuizRoom r, String name, boolean right) { now[0] += 1000; for (QuizRoom.Player p : r.players()) if (p.name.equals(name)) r.answer(p.token, r.index, right ? r.current().correct : (r.current().correct + 1) % 4); }
    static void open(QuizRoom r) { if (r.phase == QuizRoom.Phase.QUESTION) { now[0] += QuizRoom.QUESTION_MS; r.tick(); } }

    static Object json(String f) throws Exception { return MiniJson.parse(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(f)), "UTF-8")); }
    /** `a`: the bundled words of «واحد مو معنا» and «بدون كلام» */
    public static void main(String[] a) throws Exception {
        List<OddOneWords.Topic> topics = OddOneWords.parse(json(a[0])); List<CharadesWords.Word> words = CharadesWords.parse(json(a[1]));
        people(); teams(); draws(); turns(); seats(); odd(topics); domino(); heads(words); quizTrips();
        if (failed > 0) { System.out.println(failed + " FAILED"); System.exit(1); } System.out.println("ok");
    }

    /** «الأسرع»: people who came from the remote, phones in another order, one who is not back yet */
    static void people() {
        QuizRoom r = room(); in(r, "نورة"); in(r, "علي"); in(r, "ضيف");
        String[] seats = r.goOn(qs(0, 10), 4, new String[] {"علي", "سعد", "نورة", "ريم"}, new int[] {7, 5, 3, 1}, 0, true, null, 0);
        check("quiz: a phone gets the points of its own name, whatever order it came in; a new name takes the first free place", score(r, "علي") == 7 && score(r, "نورة") == 3 && score(r, "ضيف") == 5 && score(r, "ريم") == 1, Arrays.toString(seats));
        check("quiz: the question that was open is asked again, the ones before it are over", r.phase == QuizRoom.Phase.QUESTION && r.index == 4 && r.total() == 10 && r.current().text.equals("q4"), r.index);
        answer(r, "علي", true); answer(r, "ضيف", true); answer(r, "نورة", false);
        check("quiz: a round of the remote goes on in small points (3, 2, 1 for the first right ones), and a place without a phone is not waited for", r.phase == QuizRoom.Phase.REVEAL && score(r, "علي") == 10 && score(r, "ضيف") == 7 && score(r, "نورة") == 3 && score(r, "ريم") == 1, r.phase + " " + score(r, "علي") + " " + score(r, "ضيف"));
        QuizRoom.Player late = in(r, "ريم"); check("quiz: who comes late with a name of the round gets its points", late.score == 1 && !late.left && r.players().size() == 4, late.score + " of " + r.players().size());
        check("quiz: after the answer that question is over for the remote", r.leave() == 5, r.leave());
        r.skipReveal(); r.pause(); check("quiz: an open question, also when the card stopped it, is asked again on the remote", r.open() && r.leave() == 5, r.leave());
        r.resume(); while (r.phase != QuizRoom.Phase.END) { if (r.phase == QuizRoom.Phase.QUESTION) for (QuizRoom.Player p : r.players()) answer(r, p.name, false); r.skipReveal(); } check("quiz: the end has who won at the top", r.ranked().get(0).name.equals("علي") && r.ranked().get(0).score == 10, r.ranked().get(0).name);
        r.playAgain(); check("quiz: another round starts from nothing with who is here", r.players().size() == 4 && score(r, "علي") == 0 && r.start(qs(0, 5)) && r.total() == 5, r.players().size());
        for (String n : new String[] {"علي", "ضيف", "نورة", "ريم"}) answer(r, n, true); check("quiz: ... and counts in hundreds again", score(r, "علي") >= 500, score(r, "علي"));
    }
    /** the phones play for the teams of the remote */
    static void teams() {
        QuizRoom r = room(); r.teamNames = new String[] {"فريق الصقور", "فريق النجوم"}; QuizRoom.Player p0 = in(r, "سعد"); in(r, "نورة"); in(r, "علي"); check("quiz: a team needs a phone", room().goOn(qs(0, 4), 0, new String[2], new int[2], 2, true, null, 0) == null, "");
        r.goOn(qs(0, 4), 1, new String[2], new int[] {2, 4}, 2, true, null, 0); check("quiz: every phone has its team's points and reads its team", score(r, "سعد") == 2 && score(r, "علي") == 2 && score(r, "نورة") == 4 && r.stateFor(p0.token).contains("\"tm\":\"فريق الصقور\""), r.stateFor(p0.token));
        answer(r, "سعد", true); answer(r, "علي", true); answer(r, "نورة", false); check("quiz: one point for a team that is right, not one for each of its phones", Arrays.equals(r.teamScore, new int[] {3, 4}) && score(r, "علي") == 3, Arrays.toString(r.teamScore));
        QuizRoom.Player l = in(r, "ريم"); check("quiz: a late phone joins the next team", l.score == 4 && r.team(l) == 1, r.team(l));
        r.skipReveal(); answer(r, "سعد", false); answer(r, "علي", true); answer(r, "نورة", true); open(r); check("quiz: two phones of a team that say different things: what was chosen first", r.teamScore[0] == 3 && r.teamScore[1] == 5, Arrays.toString(r.teamScore));
    }
    static void draws() {
        QuizRoom r = room(); for (String n : new String[] {"سعد", "نورة", "علي"}) in(r, n);
        r.goOn(qs(0, 13), 10, new String[] {"سعد", "نورة", "علي"}, new int[] {5, 5, 2}, 0, true, new boolean[] {true, true, false}, 1);
        answer(r, "علي", true); check("quiz: in a draw only the ones who are level answer", r.phase == QuizRoom.Phase.QUESTION && score(r, "علي") == 2, score(r, "علي"));
        answer(r, "سعد", true); answer(r, "نورة", true); check("quiz: ... for one point each", score(r, "سعد") == 6 && score(r, "نورة") == 6, score(r, "سعد"));
        r.skipReveal(); check("quiz: still level: one more question", r.phase == QuizRoom.Phase.QUESTION, r.phase); answer(r, "سعد", true); answer(r, "نورة", false);
        check("quiz: one is ahead: nothing more is asked, on the remote either", r.leave() == 12 && r.settled && r.drawn() == null, r.settled);
        QuizRoom s = room(); in(s, "سعد"); in(s, "نورة"); s.goOn(qs(0, 13), 10, new String[] {"سعد", "نورة"}, new int[] {5, 5}, 0, true, new boolean[] {true, true}, 1); answer(s, "سعد", true); answer(s, "نورة", false); s.skipReveal(); check("quiz: ... and the phones have the end", s.phase == QuizRoom.Phase.END, s.phase);
    }
    /** the remote's side of a question round (QuizTeams: the quiz and the five question games) */
    static void turns() {
        QuizTeams g = new QuizTeams(new int[] {4, 9, 1}, new int[3], 4, 6, null, 0, qs(4, 20), 0, () -> now[0]);
        check("questions: the remote goes on with the points, the number of the question and the whole round's length", Arrays.equals(g.points, new int[] {4, 9, 1}) && g.number() == 5 && g.total() == 10 && g.current().text.equals("q4"), g.number() + "/" + g.total());
        g.answer(g.current().correct); check("questions: a right answer adds to the points that were there", g.points[0] == 5, g.points[0]);
        check("questions: with its answer shown it is over; one that is open is not", g.over() == 5, g.over()); g.next(); check("questions: ... asked again on the phones", g.over() == 5 && g.forPhones(10) == 5, g.over() + " " + g.forPhones(10));
        int[] n = new int[3]; while (g.phase != QuizTeams.Phase.END) { n[g.side()]++; g.answer((g.current().correct + 1) % 4); g.next(); } check("questions: every side had the same number of its own", Arrays.equals(g.asked, new int[] {2, 2, 2}), Arrays.toString(g.asked));
        QuizTeams h = new QuizTeams(new int[] {1500, 700}, new int[2], 3, 2, null, 0, qs(3, 9), 0, () -> now[0]); h.worth = 500; h.answer(h.current().correct); check("quiz: a round that began on the phones counts in hundreds on the remote too", h.points[0] == 2000, h.points[0]);
        QuizTeams t = new QuizTeams(new int[] {3, 3, 0}, new int[] {2, 2, 2}, 6, 0, new boolean[] {true, true, false}, 1, qs(6, 9), 0, () -> now[0]); check("questions: a draw goes on as a draw", t.extra() && t.side() == 0 && Arrays.equals(t.drawn(), new boolean[] {true, true, false}), t.side());
    }
    static void seats() {
        GamePhoneRoom r = new GamePhoneRoom("4321", () -> now[0], new Random(7)); for (String n : new String[] {"ريم", "ضيف", "سعد"}) { now[0] += 4000; r.join("4321", n, 0, null, null); }
        String[] want = {"سعد", "نورة", "ريم"}; check("rooms: the free seat says whose place it is", r.next(want) == 3, r.next(want)); r.sit(want); String[] in = r.start(3, 3);
        check("rooms: the phones sit where their names sat, a new name in the free place (all the other games)", Arrays.equals(in, new String[] {"سعد", "ضيف", "ريم"}), Arrays.toString(in));
    }
    static void odd(List<OddOneWords.Topic> topics) {
        OddOneGame g = new OddOneGame(topics, 4, 3, 1, false, null, null, () -> now[0], new Random(3)); g.score[2] = 5; int round = g.round; String w = g.word.id; g.show(); g.hide(); g.again();
        check("odd-one: a new word for the same round, the points stay", g.round == round && g.score[2] == 5 && g.phase == OddOneGame.Phase.DEAL && g.dealPlayer() == 0 && !g.word.id.equals(w), g.round + " " + g.word.id);
        g.show(); g.hide(); g.redealAll(); check("odd-one: to the remote the same word goes round to everyone from the start", g.dealPlayer() == 0 && g.phase == OddOneGame.Phase.DEAL, g.dealPlayer());
    }
    static void domino() {
        DominoGame g = new DominoGame(4, 100, new Random(2)); Set<Tile> was = new HashSet<>(g.hand(0)); int round = g.round(); g.redeal(); int tiles = g.boneyard(); for (int p = 0; p < 4; p++) tiles += g.hand(p).size();
        check("domino: other tiles for the same round, the finished rounds' points stay", g.round() == round && !was.equals(new HashSet<>(g.hand(0))) && tiles == 28 && g.score(0) == 0, g.round() + " " + tiles);
    }
    /** «على جبيني» on the phones and «بدون كلام» with the remote are one round */
    static void heads(List<CharadesWords.Word> ws) {
        CharadesWords.Deck d = new CharadesWords.Deck(ws, true, false, null, new Random(1));
        ForeheadGame f = new ForeheadGame(2, 2, 60, () -> d.draw().text(false), () -> now[0]); f.ready(); now[0] += 3000; f.tick(); f.right(); f.right(); f.skip(); now[0] += 20_000; f.pause(); long left = f.rest();
        CharadesGame c = new CharadesGame(d, true, 2, 60, 2, false, () -> now[0]); c.behind = true; c.carry(f.score.clone(), f.turn, f.got, f.skipped, left, false, 0, new int[0], 0); c.ready();
        check("forehead: the remote has the points, the turn, its words and the time that was left", Arrays.equals(c.score, new int[] {2, 0}) && c.team == 0 && c.got == 2 && c.skips == 1 && Math.abs(c.leftMs() - 40_000) < 100, c.leftMs());
        now[0] += 1000; c.correct(); now[0] += 9000; long rest = c.rest(); ForeheadGame b = new ForeheadGame(2, 2, 60, () -> d.draw().text(false), () -> now[0]); b.carry(c.score.clone(), c.turn, c.got, c.skips, rest, false, 0, new int[0], 0); b.ready(); now[0] += 3000; b.tick();
        check("forehead: ... and back on the phones", Arrays.equals(b.score, new int[] {3, 0}) && b.got == 3 && Math.abs(b.leftMs() - 30_000) < 100, b.leftMs());
        now[0] += 30_000; b.tick(); b.nextTurn(); b.ready(); now[0] += 3000; b.tick(); check("forehead: the next turn has its whole time and is the other team's", b.team() == 1 && b.leftMs() == 60_000, b.leftMs());
    }
    /** the quiz moved again and again: no question twice, no point twice */
    static void quizTrips() {
        for (int seed = 0; seed < 40; seed++) {
            Random x = new Random(seed); String[] names = {"سعد", "نورة", "علي"}; int[] pts = new int[3], had = new int[3]; int over = 0, total = 0; Set<Integer> right = new HashSet<>(); boolean phones = x.nextBoolean(), bad = false;
            while (over < 10) {
                int stop = x.nextInt(4), was = Arrays.stream(pts).sum(); total = was;
                if (phones) { QuizRoom r = room(); in(r, names[2]); in(r, names[0]); in(r, names[1]); r.goOn(qs(0, 10), over, names, pts, 0, true, null, 0);
                    for (int i = 0; i < stop && r.phase != QuizRoom.Phase.END; i++) { bad |= !right.add(r.index); for (String n : names) answer(r, n, true); total += 6; if (i + 1 < stop || x.nextBoolean()) r.skipReveal(); }
                    over = r.phase == QuizRoom.Phase.END ? 10 : r.leave(); for (int i = 0; i < 3; i++) pts[i] = score(r, names[i]);
                } else { QuizTeams g = new QuizTeams(pts, had, over, 10 - over, null, 0, qs(over, 30), 0, () -> now[0]); int from = over;
                    for (int i = 0; i < stop && g.over() < 10; i++) { bad |= !right.add(from + g.seen() - 1); g.answer(g.current().correct); total++; if (i + 1 < stop || x.nextBoolean()) g.next(); }
                    over = g.over(); had = g.asked.clone(); if (g.phase == QuizTeams.Phase.ASK) had[g.side()]--; pts = g.points.clone(); }
                bad |= Arrays.stream(pts).sum() != total; phones = !phones;
            }
            if (bad || right.size() < 10) { check("quiz: moved again and again, every question and every point once (seed " + seed + ")", false, right + " " + Arrays.toString(pts) + " " + total); return; }
        }
        check("quiz: moved again and again, every question and every point once", true, "");
    }
}
