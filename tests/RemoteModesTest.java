package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import sa.urtv.screensaver.games.author.AuthorGame;
import sa.urtv.screensaver.games.charades.CharadesGame;
import sa.urtv.screensaver.games.charades.CharadesWords;
import sa.urtv.screensaver.games.liar.LiarGame;
import sa.urtv.screensaver.games.liar.LiarRemote;

/** For tests/remote_modes_test.py: the rules of the one-remote modes («على الظهر»، «واحد يكذب») on a plain JVM. Prints PASS/FAIL lines. */
public final class RemoteModesTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static long[] now = {1_000_000L};

    /** n made-up items in the files' form ({"v":1,"items":[{"i","q":[ar],"v"}]}): only for the tests */
    static String synthetic(int n, boolean withValue) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"items\":[");
        for (int i = 0; i < n; i++) b.append(i > 0 ? "," : "").append("{\"i\":\"t").append(i).append("\",\"q\":[\"item ").append(i).append("\"]").append(withValue ? ",\"v\":" + (1000 + i) + ",\"d\":1,\"k\":1" : ",\"k\":1").append("}");
        return b.append("]}").toString();
    }

    public static void main(String[] a) throws Exception {
        // ---------------- «واحد يكذب» with one remote
        {
            List<AuthorGame.Prompt> topics = AuthorGame.parse(MiniJson.parse(synthetic(45, false)));
            check("liar: the starter's own topics load", topics != null && topics.size() >= 3);
            check("liar: the fewest players with one remote is 5 (one place to change it: LiarRemote.MIN_PLAYERS); the phone game keeps 4", LiarRemote.MIN_PLAYERS == 5 && LiarGame.MIN_PLAYERS == 4);
            LiarGame g = new LiarGame(5, topics.subList(0, 3), new Random(4)); g.startTelling(); g.endTelling();
            int liar = -1; for (int t : g.tellers()) if (g.liarIs(t)) liar = t;
            LiarRemote.applyRoom(g, liar); g.reveal();
            int voters = 0; for (int p = 0; p < 5; p++) if (!g.isTeller(p)) { voters++; if (g.score[p] != LiarGame.FOUND) voters = -99; }
            check("liar: the room found the liar: every player who did not tell scores FOUND (2), the liar nothing", voters == 2 && g.score[liar] == 0);
            g.next(); g.startTelling(); g.endTelling();
            int liar2 = -1, honest = -1; for (int t : g.tellers()) { if (g.liarIs(t)) liar2 = t; else if (honest < 0) honest = t; }
            LiarRemote.applyRoom(g, honest); g.reveal();
            check("liar: the room chose an honest teller: the liar scores 1 for each voter fooled (2), the voters nothing", g.gained[liar2] == 2);
            g.next(); g.startTelling(); g.endTelling(); int before = g.score.clone().length;
            LiarRemote.applyRoom(g, -1); g.reveal(); int liar3 = -1; for (int t : g.tellers()) if (g.liarIs(t)) liar3 = t;
            check("liar: «ما اتفقنا» counts as not found (NOBODY_FOOLS): the liar scores for the voters", LiarRemote.NOBODY_FOOLS && g.gained[liar3] == 2);
            int votes = 0; LiarGame h = new LiarGame(6, topics.subList(0, 1), new Random(1)); h.startTelling(); h.endTelling(); LiarRemote.applyRoom(h, h.tellers()[0]);
            check("liar: six players, three voters: all of them voted once the room spoke", h.votes() == 3 && h.allVoted());
        }
        // ---------------- «على جبيني» as «على الظهر»
        {
            List<CharadesWords.Word> words = CharadesWords.parse(MiniJson.parse(new String(Files.readAllBytes(Paths.get(a[0], "charades.json")), StandardCharsets.UTF_8)));
            CharadesGame g = new CharadesGame(new CharadesWords.Deck(words, true, false, null, new Random(5)), true, 2, 60, 3, false, () -> now[0]);
            g.behind = true; g.ready();
            check("behind: OK on the cover starts the clock at once and the word is on the TV for the room", g.phase == CharadesGame.Phase.PLAY && g.wordVisible() && g.clockRunning() && g.leftMs() == 60_000);
            now[0] += 3000; String w1 = g.word.text[0]; boolean ok1 = g.correct() && g.got == 1 && g.wordVisible() && !g.covered();
            check("behind: «صح» scores and the next word shows at once (never covered, never hidden)", ok1 && g.score[0] == 1);
            now[0] += 100; boolean quick = g.correct();
            check("behind: a double press is ignored for 0.6 s (the guard stays)", !quick && g.score[0] == 1);
            now[0] += 1000; boolean sk = g.skip();
            check("behind: «تخطّي» gives another word (3 a turn)", sk && g.skips == 1 && g.wordVisible());
            g.hide(); now[0] += 10_000; g.tick();
            check("behind: hide() and the word timer do nothing: the word stays up all the turn", g.wordVisible());
            g.pause(); boolean hid = !g.wordVisible(); g.resume();
            check("behind: pause hides the word, resume brings it back", hid && g.wordVisible());
            now[0] += 60_000; g.tick();
            check("behind: at 0 the turn ends and the word is shown to everyone", g.phase == CharadesGame.Phase.TURN_END);
            CharadesGame o = new CharadesGame(new CharadesWords.Deck(words, true, false, null, new Random(5)), true, 2, 60, 3, false, () -> now[0]); o.ready();
            check("behind: off (the default), the first word waits for the hand-over and the clock has not started", o.wordVisible() && !o.clockRunning());
        }
        System.exit(failed == 0 ? 0 : 1);
    }
}
