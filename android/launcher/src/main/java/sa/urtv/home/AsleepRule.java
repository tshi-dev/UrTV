package sa.urtv.home;

/**
 * 4.4 «البيت نايم», with no Android in it (tests/AsleepRuleRun.java runs it): how long it still holds, and what the adhan does meanwhile. It is counted by the time since the TV
 * started, which nobody can set, so a clock that is moved neither wakes the house nor keeps it asleep. After a power cut that time begins again: then the clock on the wall says
 * it, and a TV whose clock is not right yet (it says a time before the start) holds it for its own length at most. It always ends by itself.
 */
final class AsleepRule {
    private AsleepRule() { }

    static final long MIN = 60_000L, HOUR = 60 * MIN;
    /** never longer than this: a long winter night, from the evening to Fajr */
    static final long MOST = 14 * HOUR;
    /** a clock a little off is not one that was moved */
    private static final long NEAR = 2 * MIN;
    /** the prayer whose time is the end itself is the morning's, and as always */
    static final long EDGE = MIN;

    /** the adhan while it is on: as it always is (nobody was asked, or they said so), a quiet opening, or its card alone */
    static final int ASIS = 0, SOFT = 1, CARD = 2;
    static final String[] WORDS = {"asis", "soft", "card"};
    /** «هادي وقصير»: at most this share of the TV's loudest, and never louder than the family's own level */
    static final int SOFT_LEVEL = 12;

    /** one start of it: when (on the wall, since the TV's start, and which start), for how long, and whether it was asked for until Fajr */
    static final class State {
        long at, up, length;
        int boot;
        boolean fajr;
    }

    static State start(long wall, long up, int boot, long length, boolean fajr) {
        State s = new State();
        s.at = wall; s.up = up; s.boot = boot; s.fajr = fajr;
        s.length = Math.max(0, Math.min(MOST, length));
        return s;
    }

    static String line(State s) { return s == null || s.length <= 0 ? "" : s.at + ";" + s.up + ";" + s.boot + ";" + s.length + (s.fajr ? ";f" : ""); }

    /** null: it is off (nothing kept, or a line that is not ours) */
    static State parse(String line) {
        if (line == null || line.isEmpty()) return null;
        String[] v = line.split(";");
        if (v.length != 4 && !(v.length == 5 && v[4].equals("f"))) return null;
        try {
            State s = new State();
            s.at = Long.parseLong(v[0]); s.up = Long.parseLong(v[1]); s.boot = Integer.parseInt(v[2]); s.length = Long.parseLong(v[3]); s.fajr = v.length == 5;
            return s.length <= 0 || s.length > MOST || s.up < 0 ? null : s;
        } catch (NumberFormatException e) { return null; }
    }

    /** how long it still holds, in ms; 0: it is over. {@code boot} 0: this TV does not count its starts */
    static long left(State s, long wall, long up, int boot) {
        if (s == null) return 0;
        long since;
        if (up >= s.up && s.boot == boot && (boot != 0 || Math.abs((wall - up) - (s.at - s.up)) <= NEAR)) since = up - s.up;   // the same start of the TV
        else if (wall >= s.at - NEAR) since = Math.max(0, wall - s.at);   // it started again: how long it was off, only the wall can say
        else since = Math.max(0, up);   // …and the wall is not right yet
        return since >= s.length ? 0 : s.length - since;
    }

    /** the time until Fajr, when it is one night's sleep away; 0: no such box (no prayer times, too near, or it is the day) */
    static long untilFajr(long fajr, long wall) {
        long l = fajr - wall;
        return fajr <= 0 || l < 10 * MIN || l > MOST ? 0 : l;
    }

    static int mode(String word) {
        for (int i = 0; i < WORDS.length; i++) if (WORDS[i].equals(word)) return i;
        return ASIS;
    }

    /**
     * What the adhan of a prayer due at {@code due} does ({@code due} 0: not known, so now). A sleep until Fajr ({@code toFajr}) never touches that Fajr ({@code dawn}: this prayer is one), also when
     * the times were corrected since and it comes earlier than the end; an hour or two are quiet to their last minute. {@code shows}: this prayer has a card on this TV: with none, «its card alone»
     * would be nothing at all, so the quiet opening is heard
     */
    static int adhan(int mode, long left, long wall, long due, boolean toFajr, boolean dawn, boolean shows) {
        if (left <= 0) return ASIS;
        if (toFajr && (dawn || due > 0 && due >= wall + left - EDGE)) return ASIS;
        return mode == CARD && !shows ? SOFT : mode;
    }

    /** the level of the quiet opening: never above the family's own; {@code own} -1: they left it as the TV's, whose step is {@code tv} of {@code max}. A step of the TV */
    static int softStep(int ownStep, int tv, int max) {
        int soft = Math.max(1, Math.round(max * SOFT_LEVEL / 100f));
        return Math.min(ownStep < 0 ? tv : ownStep, soft);
    }
}
