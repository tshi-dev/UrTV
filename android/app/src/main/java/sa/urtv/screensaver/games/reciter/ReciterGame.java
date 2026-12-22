package sa.urtv.screensaver.games.reciter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * «من القارئ؟» on the phones, the rules (docs/GAMES-QURAN.md; no Android, tests/ReciterTest.java). A whole verse is heard, everyone picks the reciter among four on their phone, and the answer
 * comes when the verse is over, never before, whoever has answered. Everyone for themselves: the first right one 3, the second 2, the others 1 (someone alone: 1 for each). Teams: a team's answer is what most of it chose; when two are
 * chosen as often, the one of them that was chosen first; a point for each team that is right. On one remote the turns are games/remote/TeamTurns.
 */
public final class ReciterGame {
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

    /** the team of each seat, split evenly in the order they came: 0, 1, 0, 1 …; `teams` 0 = everyone alone */
    public static int[] split(int players, int teams) { int[] t = new int[players]; for (int i = 0; i < players; i++) t[i] = teams == 0 ? i : i % teams; return t; }

    public enum Phase { ASK, ANSWER, END }
    public final int players, teams, sides, total; public final int[] team, score, gained;
    public Phase phase = Phase.ASK; public int index; private Question q; private boolean heard;
    private final int[] chosen; private final long[] at;

    /** `teams` 0: everyone alone. `points` (one for each side) and `index` go on from another way of playing. */
    public ReciterGame(int players, int teams, int total, int[] points, int index) {
        if (players < 1 || players > MAX_PLAYERS || teams < 0 || teams == 1 || teams > 4) throw new IllegalArgumentException("players");
        this.players = players; this.teams = teams; this.total = total; this.index = index; sides = teams == 0 ? players : teams; team = split(players, teams);
        score = new int[sides]; gained = new int[sides]; chosen = new int[players]; at = new long[players];
        if (points != null) System.arraycopy(points, 0, score, 0, Math.min(sides, points.length));
    }
    /** the question in hand; the same again after a pause: the answers already given stay */
    public void ask(Question question) { q = question; heard = false; java.util.Arrays.fill(gained, 0); java.util.Arrays.fill(chosen, -1); phase = Phase.ASK; }
    public Question question() { return q; }

    /** a phone's pick, once; it counts also while the verse is still heard, and shows nothing */
    public void answer(int player, int option, long when) {
        if (phase != Phase.ASK || player < 0 || player >= players || chosen[player] >= 0 || option < 0 || option >= q.options.size()) return;
        chosen[player] = option; at[player] = when;
    }
    public boolean answered(int player) { return chosen[player] >= 0; }
    public int chosen(int player) { return chosen[player]; }
    public int answers() { int n = 0; for (int c : chosen) if (c >= 0) n++; return n; }
    /** the verse is over (or is heard again: false) */
    public void heard(boolean v) { heard = v; }
    public boolean heard() { return heard; }

    /** what a side answered: -1 nothing */
    public int sideAnswer(int side) {
        int best = -1, most = 0; long first = 0;
        for (int o = 0; o < q.options.size(); o++) {
            int n = 0; long t = Long.MAX_VALUE;
            for (int p = 0; p < players; p++) if (team[p] == side && chosen[p] == o) { n++; t = Math.min(t, at[p]); }
            if (n > most || (n == most && n > 0 && t < first)) { best = o; most = n; first = t; }
        }
        return best;
    }
    public boolean sideRight(int side) { return sideAnswer(side) == q.right; }
    /** the answer comes: false while the verse is still heard */
    public boolean reveal() {
        if (phase != Phase.ASK || !heard) return false;
        phase = Phase.ANSWER;
        if (teams > 0) { for (int s = 0; s < sides; s++) if (sideRight(s)) gained[s] = 1; }
        else for (int p = 0; p < players; p++) if (chosen[p] == q.right) {
            int before = 0; for (int o = 0; o < players; o++) if (o != p && chosen[o] == q.right && (at[o] < at[p] || (at[o] == at[p] && o < p))) before++;
            gained[p] = players == 1 ? 1 : before == 0 ? 3 : before == 1 ? 2 : 1;
        }
        for (int s = 0; s < sides; s++) score[s] += gained[s];
        return true;
    }
    public void next() { if (phase == Phase.ANSWER) { index++; phase = index >= total ? Phase.END : Phase.ASK; } }
    public void finish() { phase = Phase.END; }

    /** from the phones to the remote and back (the points stay): how many questions each side still gets when `left` are left for everybody, and the other way round; the one in hand is among them */
    public static int eachFrom(int left, int sides) { return Math.max(1, (left + sides - 1) / sides); }
}
