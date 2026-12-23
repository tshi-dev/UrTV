package sa.urtv.screensaver.games.night;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * «الذيب بيننا»: the rules (no Android, tests/NewGamesTest.java). Secret roles: the villagers, the wolves (1 up to 6 players, 2 up to 9, 3 for ten), a guard (from 4 players)
 * and a tracker. Every living player chooses someone every night: the wolves take the one they chose most, the guard keeps one player safe, the tracker learns whether one is a
 * wolf, a villager's choice is only a guess. In a small game (3 or 4) the wolf takes nobody the first night, so there is always a talk with everyone in it. Day: the village
 * learns who was taken, talks, then votes; the most votes leaves (a tie, or no vote, nobody). The village wins when no wolf is left; the wolves win when they are as many as the
 * others. With three the tracker knows the wolf after one night and the wolf says «no, I am the tracker»: the third one decides. docs/GAMES-NEW.md.
 */
public final class NightGame {
    public static final int MIN_PLAYERS = 3, MAX_PLAYERS = 10;
    public static final int VILLAGER = 0, WOLF = 1, GUARD = 2, TRACKER = 3;
    public static final int VILLAGE_WINS = 1, WOLVES_WIN = 2;
    private static final int NONE = -1, DONT_KNOW = -2;

    public enum Phase { NIGHT, DAY, VOTE, VOTED, END }
    public final int players; public final int[] role; public final boolean[] alive;
    /** who was taken last night, who left by the vote (-1 nobody), and what the tracker asked last night with the answer */
    public Phase phase = Phase.NIGHT; public int night = 1, winner, outLast = NONE, voteOut = NONE, asked = NONE; public boolean askedWolf;
    private final boolean[] stands; private final int[] pick, vote; private int lastGuarded = NONE; private final Random rnd;

    /** one wolf at every size: with two from seven and three for ten the village won only 2 to 15 of 100 games of chance (tests/NewGamesTest), with one 40 to 59 */
    public static int wolvesFor(int n) { return 1; }
    public static boolean guardFor(int n) { return n >= 4; }
    /** the first night of a small game: the wolf takes nobody */
    public static boolean quietFirst(int n) { return n <= 4; }

    public NightGame(int players, Random rnd) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players");
        this.players = players; this.rnd = rnd; role = new int[players]; alive = new boolean[players]; stands = new boolean[players]; pick = new int[players]; vote = new int[players];
        List<Integer> order = new ArrayList<>(); for (int i = 0; i < players; i++) order.add(i);
        Collections.shuffle(order, rnd);
        int k = 0, w = wolvesFor(players);
        for (int i = 0; i < w; i++) role[order.get(k++)] = WOLF;
        role[order.get(k++)] = TRACKER; if (guardFor(players)) role[order.get(k)] = GUARD;
        Arrays.fill(alive, true); Arrays.fill(pick, NONE); Arrays.fill(vote, NONE);
    }
    public int aliveCount() { int n = 0; for (boolean a : alive) if (a) n++; return n; }
    public int wolvesAlive() { int n = 0; for (int i = 0; i < players; i++) if (alive[i] && role[i] == WOLF) n++; return n; }
    private boolean alive(int t) { return t >= 0 && t < players && alive[t]; }
    /** the wolf takes nobody tonight, whatever is chosen */
    public boolean quiet() { return night == 1 && quietFirst(players); }

    // ---------------------------------------------------------------- the night

    /** whether `p` may choose `target` tonight: a wolf not a wolf, the guard not the same player twice running, the tracker not themselves; a villager anyone */
    public boolean may(int p, int target) {
        if (phase != Phase.NIGHT || !alive(p) || !alive(target)) return false;
        return role[p] == WOLF ? role[target] != WOLF : role[p] == GUARD ? target != lastGuarded : role[p] != TRACKER || target != p;
    }
    /** tonight's choice of a living player; it can be changed until the night ends. False: refused, and what was chosen before stays */
    public boolean choose(int p, int target) { boolean ok = may(p, target); if (p >= 0 && p < players) stands[p] = ok; if (ok) pick[p] = target; return ok; }
    /** `p` chooses again: the night waits for them, and what was chosen before counts if they do not come back in time */
    public void change(int p) { stands[p] = false; }
    /** the last choice of `p` was taken and is not being changed: nothing of theirs is waited for */
    public boolean stands(int p) { return stands[p]; }
    public int choice(int p) { return pick[p]; }
    /** who the guard kept safe last night (-1 nobody): not again tonight */
    public int lastGuarded() { return lastGuarded; }

    /** the night ends: the one most wolves chose (a tie by chance) is taken, unless the guard chose the same player */
    public void endNight() {
        if (phase != Phase.NIGHT) return;
        int[] c = new int[players]; int best = 0, guarded = NONE; asked = NONE; askedWolf = false;
        for (int i = 0; i < players; i++) {
            if (!alive[i] || pick[i] < 0) continue;
            if (role[i] == WOLF) best = Math.max(best, ++c[pick[i]]);
            else if (role[i] == GUARD) guarded = pick[i];
            else if (role[i] == TRACKER) { asked = pick[i]; askedWolf = role[asked] == WOLF; }
        }
        List<Integer> top = new ArrayList<>(); if (best > 0) for (int i = 0; i < players; i++) if (c[i] == best) top.add(i);
        int victim = top.isEmpty() || quiet() ? NONE : top.get(rnd.nextInt(top.size()));
        outLast = victim == guarded ? NONE : victim;
        if (outLast >= 0) alive[outLast] = false;
        lastGuarded = quiet() ? NONE : guarded; Arrays.fill(pick, NONE);
        phase = check() ? Phase.END : Phase.DAY;
    }

    // ---------------------------------------------------------------- the day

    public void startVote() { if (phase == Phase.DAY) { phase = Phase.VOTE; Arrays.fill(vote, NONE); } }
    /** a vote, once: a living player names another living player, never themselves */
    public boolean vote(int p, int target) { if (!mayVote(p) || !alive(target) || target == p) return false; vote[p] = target; return true; }
    /** «ما أدري»: a vote for nobody */
    public boolean pass(int p) { if (!mayVote(p)) return false; vote[p] = DONT_KNOW; return true; }
    private boolean mayVote(int p) { return phase == Phase.VOTE && alive(p) && vote[p] == NONE; }
    public boolean voted(int p) { return vote[p] != NONE; }

    /** the votes are counted: a clear most-voted player leaves; a tie or no vote leaves nobody */
    public void endVote() {
        if (phase != Phase.VOTE) return;
        int[] c = new int[players]; int best = 0, who = NONE; boolean tie = false;
        for (int i = 0; i < players; i++) if (alive[i] && vote[i] >= 0) c[vote[i]]++;
        for (int i = 0; i < players; i++) { if (c[i] > best) { best = c[i]; who = i; tie = false; } else if (c[i] == best && best > 0) tie = true; }
        voteOut = best > 0 && !tie ? who : NONE;
        if (voteOut >= 0) alive[voteOut] = false;
        phase = check() ? Phase.END : Phase.VOTED;
    }
    public void nextNight() { if (phase == Phase.VOTED) { night++; phase = Phase.NIGHT; Arrays.fill(pick, NONE); Arrays.fill(stands, false); } }
    /** ended from the pause card: nobody won */
    public void finish() { phase = Phase.END; }

    private boolean check() {
        int w = wolvesAlive(), others = aliveCount() - w;
        if (w == 0) { winner = VILLAGE_WINS; return true; }
        if (w >= others) { winner = WOLVES_WIN; return true; }
        return false;
    }
}
