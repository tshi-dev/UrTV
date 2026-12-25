package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import sa.urtv.screensaver.games.charades.CharadesGame;
import sa.urtv.screensaver.games.charades.CharadesWords;

/** For tests/remote_modes_test.py: the rules of the one-remote modes («على جبيني» behind the back; «واحد يكذب» is in NewGamesTest) on a plain JVM. Prints PASS/FAIL lines. */
public final class RemoteModesTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static long[] now = {1_000_000L};


    public static void main(String[] a) throws Exception {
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
