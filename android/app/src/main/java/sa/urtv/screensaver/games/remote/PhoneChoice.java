package sa.urtv.screensaver.games.remote;

/**
 * A choice game on the phones (docs/GAMES-REMOTE.md; no Android): everyone picks one of the options on their own phone. Everyone for themselves: the first right one 3, the second 2, the others 1 (someone alone:
 * 1 for each). Teams: a team's answer is what most of it chose; when two are chosen as often, the one of them that was chosen first; a point for each team that is right. The game asks nothing of the content: it says how
 * many options there are and which is right (`ask`). `ReciterGame` and `WhoSaidGame` are two of it; on one remote the turns are TeamTurns.
 */
public class PhoneChoice {
    public static final int MAX_SEATS = 10;

    /** the team of each seat, split evenly in the order they came: 0, 1, 0, 1 …; `teams` 0 = everyone alone */
    public static int[] split(int players, int teams) { int[] t = new int[players]; for (int i = 0; i < players; i++) t[i] = teams == 0 ? i : i % teams; return t; }

    public enum Phase { ASK, ANSWER, END }
    public final int players, teams, sides, total; public final int[] team, score, gained;
    public Phase phase = Phase.ASK; public int index; private int options, right; private boolean held;
    /** a draw is played out: only these sides can win a point, and it is one (null: everybody, as always) */
    public boolean[] drawn;
    private final int[] chosen; private final long[] at;

    /** `teams` 0: everyone alone. `points` (one for each side) and `index` go on from another way of playing. */
    public PhoneChoice(int players, int teams, int total, int[] points, int index) {
        if (players < 1 || players > MAX_SEATS || teams < 0 || teams == 1 || teams > 4) throw new IllegalArgumentException("players");
        this.players = players; this.teams = teams; this.total = total; this.index = index; sides = teams == 0 ? players : teams; team = split(players, teams);
        score = new int[sides]; gained = new int[sides]; chosen = new int[players]; at = new long[players];
        if (points != null) System.arraycopy(points, 0, score, 0, Math.min(sides, points.length));
    }
    /** the question in hand: how many options and which is right; `hold`: the answer waits until something is heard to its end */
    public void ask(int options, int right, boolean hold) { this.options = options; this.right = right; held = hold; java.util.Arrays.fill(gained, 0); java.util.Arrays.fill(chosen, -1); phase = Phase.ASK; }

    /** a phone's pick, once; it counts also while the answer is held, and shows nothing */
    public void answer(int player, int option, long when) {
        if (phase != Phase.ASK || player < 0 || player >= players || chosen[player] >= 0 || option < 0 || option >= options) return;
        chosen[player] = option; at[player] = when;
    }
    public boolean answered(int player) { return chosen[player] >= 0; }
    public int chosen(int player) { return chosen[player]; }
    public int answers() { int n = 0; for (int c : chosen) if (c >= 0) n++; return n; }
    /** what had to be heard is over (or is heard again: false) */
    public void heard(boolean v) { held = !v; }
    public boolean heard() { return !held; }

    /** what a side answered: -1 nothing */
    public int sideAnswer(int side) {
        int best = -1, most = 0; long first = 0;
        for (int o = 0; o < options; o++) {
            int n = 0; long t = Long.MAX_VALUE;
            for (int p = 0; p < players; p++) if (team[p] == side && chosen[p] == o) { n++; t = Math.min(t, at[p]); }
            if (n > most || (n == most && n > 0 && t < first)) { best = o; most = n; first = t; }
        }
        return best;
    }
    public boolean sideRight(int side) { return sideAnswer(side) == right; }
    /** the player who was right first, -1: nobody */
    public int fastest() { int f = -1; for (int k = 0; k < players; k++) { int p = (k + index) % players; if (chosen[p] == right && (f < 0 || at[p] < at[f])) f = p; } return f; }
    /** when `player` answered, on the clock of `answer` */
    public long when(int player) { return at[player]; }
    /** the answer comes: false while it is held */
    public boolean reveal() {
        if (phase != Phase.ASK || held) return false;
        phase = Phase.ANSWER;
        if (teams > 0) { for (int s = 0; s < sides; s++) if (sideRight(s)) gained[s] = 1; }
        else for (int p = 0; p < players; p++) if (chosen[p] == right) {
            int before = 0; for (int o = 0; o < players; o++) if (o != p && chosen[o] == right && (at[o] < at[p] || (at[o] == at[p] && Math.floorMod(o - index, players) < Math.floorMod(p - index, players)))) before++;
            gained[p] = players == 1 ? 1 : before == 0 ? 3 : before == 1 ? 2 : 1;
        }
        if (drawn != null) for (int s = 0; s < sides; s++) gained[s] = drawn[s] ? Math.min(1, gained[s]) : 0;
        for (int s = 0; s < sides; s++) score[s] += gained[s];
        return true;
    }
    public void next() { if (phase == Phase.ANSWER) { index++; phase = index >= total ? Phase.END : Phase.ASK; } }
    public void finish() { phase = Phase.END; }

    /** from the phones to the remote and back (the points stay): how many questions each side still gets when `left` are left for everybody, and the other way round; the one in hand is among them */
    public static int eachFrom(int left, int sides) { return Math.max(1, (left + sides - 1) / sides); }
}
