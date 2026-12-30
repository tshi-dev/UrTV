package sa.urtv.screensaver.games.penalty;

/**
 * «ركلات الترجيح»: two sides, one goal in three parts. One side chooses where the ball goes, the other where the keeper stands, and neither knows the other's choice: the same part is saved,
 * another part is a goal. Five kicks each, in turns, and the two sides change places after every kick. Equal after five: one more each, until one scores and the other does not.
 * No Android here (tests/PenaltyTest.java). What was chosen can be read only after `kick()`, never before: a screen or a phone cannot show by mistake what the rules do not give.
 */
public final class PenaltyGame {
    public static final int KICKS = 5, PARTS = 3, SIDES = 2;
    /** how many can play: with two phones each is a side, with more they are two teams */
    public static final int MIN = 2, MAX = 12;
    public enum Phase { CHOOSE, SHOWN, END }

    private Phase phase = Phase.CHOOSE;
    /** kicks taken by both sides together */
    private int taken;
    /** per side: 1 a goal, 0 a saved kick, one after the other */
    private final StringBuilder[] kicks = {new StringBuilder(), new StringBuilder()};
    /** what each side has chosen for the kick that comes, -1 not yet: nothing outside reads it */
    private final int[] secret = {-1, -1};
    private int ball = -1, keeper = -1;

    public Phase phase() { return phase; }
    /** the side that kicks now (while the result is shown: the one that kicked), and the one that keeps */
    public int shooter() { return (phase == Phase.CHOOSE ? taken : taken - 1) % 2; }
    public int keeper() { return 1 - shooter(); }
    /** how many kicks of both sides are over: the number of the one that is being chosen */
    public int number() { return phase == Phase.CHOOSE ? taken : taken - 1; }

    public boolean chosen(int side) { return secret[side] >= 0; }
    public boolean ready() { return phase == Phase.CHOOSE && chosen(0) && chosen(1); }
    /** a side chooses part 0, 1 or 2, once a kick; false when it is not taken */
    public boolean choose(int side, int part) {
        if (phase != Phase.CHOOSE || side < 0 || side >= SIDES || part < 0 || part >= PARTS || chosen(side)) return false;
        secret[side] = part; return true;
    }
    /** both choices are dropped: the kick is chosen again (the people changed between the phones and the remote) */
    public void again() { if (phase == Phase.CHOOSE) secret[0] = secret[1] = -1; }

    /** both have chosen: the kick is taken, and only now can what they chose be read */
    public boolean kick() {
        if (!ready()) return false;
        int by = shooter(); ball = secret[by]; keeper = secret[1 - by]; secret[0] = secret[1] = -1;
        kicks[by].append(ball == keeper ? '0' : '1'); taken++; phase = Phase.SHOWN; return true;
    }
    /** where the ball went and where the keeper stood in the kick that is shown, -1 in every other moment */
    public int ballPart() { return phase == Phase.SHOWN ? ball : -1; }
    public int keeperPart() { return phase == Phase.SHOWN ? keeper : -1; }
    public boolean goal() { return phase == Phase.SHOWN && ball != keeper; }

    /** after the result: the next kick, or the end */
    public void next() {
        if (phase != Phase.SHOWN) return;
        ball = keeper = -1; phase = decided() ? Phase.END : Phase.CHOOSE;
    }
    /** both have kicked as often, five times at least, and not with the same result */
    private boolean decided() { return taken >= 2 * KICKS && taken % 2 == 0 && score(0) != score(1); }
    /** the people stop here: the result stands as it is, also a tie */
    public void finish() { again(); ball = keeper = -1; phase = Phase.END; }

    public int score(int side) { int n = 0; for (int i = 0; i < kicks[side].length(); i++) if (kicks[side].charAt(i) == '1') n++; return n; }
    public int kicked(int side) { return kicks[side].length(); }
    /** the side that won, -1 while it goes on and for a tie */
    public int winner() { return phase != Phase.END || score(0) == score(1) ? -1 : score(0) > score(1) ? 0 : 1; }
    /** five were not enough: one more each */
    public boolean extra() { return phase == Phase.CHOOSE ? taken >= 2 * KICKS : taken > 2 * KICKS; }

    /** the five places under a name: 1 a goal, 0 saved, -1 to come. After five kicks each they move on, so the last five are always seen. */
    public int[] marks(int side) { return row(side, KICKS); }
    /** the same for the last page: every kick of a longer game too, the last `most` of them at least five places wide */
    public int[] marks(int side, int most) { return row(side, Math.max(KICKS, Math.min(most, Math.max(kicks[0].length(), kicks[1].length())))); }
    private int[] row(int side, int n) {
        int[] m = new int[n]; int round = Math.max(kicks[0].length(), kicks[1].length()); if (phase == Phase.CHOOSE && taken % 2 == 0) round++;
        int from = Math.max(0, round - n);
        for (int i = 0; i < n; i++) m[i] = from + i < kicks[side].length() ? kicks[side].charAt(from + i) - '0' : -1;
        return m;
    }

    /**
     * Who of a side of `n` people has kick `number`: the next person every kick, and in a side with an even number the row moves on by one each time it is through, or the same people would always
     * kick and the others always keep.
     */
    public static int person(int number, int n) { return n < 2 ? 0 : (number + (n % 2 == 0 ? number / n : 0)) % n; }
    /** the side of the phone in seat `i`: in turns, so two sides are never more than one person apart */
    public static int side(int seat) { return seat % 2; }

    /** never what is chosen: a line in a log gives nothing away */
    @Override public String toString() { return "penalty " + phase + " " + score(0) + ":" + score(1) + " after " + taken; }
}
