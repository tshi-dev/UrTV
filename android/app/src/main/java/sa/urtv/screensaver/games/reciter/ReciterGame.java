package sa.urtv.screensaver.games.reciter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import sa.urtv.screensaver.games.remote.PhoneChoice;

/**
 * «من القارئ؟» on the phones, the rules (docs/GAMES-QURAN.md; no Android, tests/ReciterTest.java). A whole verse is heard, everyone picks the reciter among four on their phone, and the answer
 * comes when the verse is over, never before, whoever has answered. The points are games/remote/PhoneChoice; on one remote the turns are games/remote/TeamTurns.
 */
public final class ReciterGame extends PhoneChoice {
    public static final int MIN_PLAYERS = 1, MAX_PLAYERS = 10, OPTIONS = 4;
    public static final int[] QUESTIONS = {5, 10, 15, 20}, EACH = {3, 5, 8}, SECONDS = {15, 30, 0};   // 0: no time

    /** one question: the clip and the four reciters (ids), the right one among them */
    public static final class Question {
        public final ReciterClips.Clip clip; public final List<String> options; public final int right;
        public Question(ReciterClips.Clip clip, List<String> options) { this.clip = clip; this.options = options; right = options.indexOf(clip.reciter); }
    }
    /**
     * Four reciters for a clip. The wrong ones have clips of the same surah too, as far as there are any: the surah alone then says nothing about who it is. `easy`: the best known only; else two of the known ones
     * and one of all, so that a name nobody has heard is never the only strange one on the screen.
     */
    public static Question question(ReciterClips.Clip clip, List<ReciterClips.Clip> all, boolean easy, Random rnd) {
        Set<String> knownHere = new HashSet<>(), here = new HashSet<>(), known = new HashSet<>(), every = new HashSet<>();
        for (ReciterClips.Clip c : all) {
            if (c.reciter.equals(clip.reciter)) continue;
            every.add(c.reciter); if (c.known) known.add(c.reciter);
            if (c.surah == clip.surah) { here.add(c.reciter); if (c.known) knownHere.add(c.reciter); }
        }
        List<String> o = new ArrayList<>(); o.add(clip.reciter);
        take(o, knownHere, easy ? OPTIONS : OPTIONS - 1, rnd); take(o, known, easy ? OPTIONS : OPTIONS - 1, rnd);
        if (!easy) { take(o, here, OPTIONS, rnd); take(o, every, OPTIONS, rnd); }
        Collections.shuffle(o, rnd);
        return new Question(clip, o);
    }
    private static void take(List<String> into, Set<String> from, int upTo, Random rnd) {
        List<String> v = new ArrayList<>(from); v.removeAll(into); Collections.sort(v); Collections.shuffle(v, rnd);
        for (String s : v) if (into.size() < upTo) into.add(s);
    }

    /** `teams` 0: everyone alone. `points` (one for each side) and `index` go on from another way of playing. */
    public ReciterGame(int players, int teams, int total, int[] points, int index) { super(players, teams, total, points, index); }
    /** the question in hand; its answer waits for the end of the verse */
    public void ask(Question q) { ask(q.options.size(), q.right, true); }
}
