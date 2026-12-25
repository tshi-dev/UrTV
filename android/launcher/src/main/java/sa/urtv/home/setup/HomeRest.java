package sa.urtv.home.setup;

/**
 * R-716: our home kept failing (CrashLoop). First it is repaired and tried once more, light (SafeActivity); when that fails too it rests: for a while Home opens the TV's own home at once
 * (HomeDoor) and the add-on brings nothing of ours over it (HomeStateProvider). Nothing is switched and nothing the person chose is changed; when the rest is over the next
 * press of Home tries ours again, and each rest is longer than the one before. A home that lives a minute ends all of it, and so does another version of ours (the update
 * that repairs it). Written only in the rescue's process. No Android in here: tests/HomeRestRun.java.
 */
final class HomeRest {
    static final String FILE = "home-rest.txt";
    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    /** how long it rests: the first time, the second, … */
    static final long[] RESTS = {10 * MIN, 2 * HOUR, 12 * HOUR, DAY};
    /** how long the home stays light after a repair: a passing fault is soon forgotten, one that comes back with the full home is not tried again every hour */
    static final long[] LIGHTS = {HOUR, DAY, 3 * DAY};
    /** repairs older than this are not counted any more */
    static final long REPAIRS_FOR = 7 * DAY;
    /** a time before 2020 was written by a TV whose clock was not set yet: nothing is compared with it */
    static final long CLOCK_SET = 1_577_836_800_000L;

    final long code;
    int repairs, rests;
    long repairedAt, from, until;

    HomeRest(long code) { this.code = code; }

    /** another version than {@code ver}, or a line that cannot be read: nothing happened yet */
    static HomeRest parse(String t, long ver) {
        HomeRest r = new HomeRest(ver);
        try {
            String[] f = t.trim().split(" ");
            if (Long.parseLong(f[0]) != ver) return r;
            int repairs = Integer.parseInt(f[1]), rests = Integer.parseInt(f[3]);
            long at = Long.parseLong(f[2]), from = Long.parseLong(f[4]), until = Long.parseLong(f[5]);
            r.repairs = Math.max(0, repairs); r.repairedAt = at; r.rests = Math.max(0, rests); r.from = from; r.until = until;
        } catch (RuntimeException ignored) { }
        return r;
    }

    String text() { return code + " " + repairs + " " + repairedAt + " " + rests + " " + from + " " + until + "\n"; }

    /** our home does not answer now. A clock that went back behind the beginning (a TV that woke in 1970) ends the rest: ours is tried */
    boolean resting(long now) { return now >= from && now < until; }

    /** something is written that a good home ends */
    boolean open() { return rests > 0 || until > 0; }

    /** repaired now: @return how long the home is light from here */
    long repaired(long now) {
        if (now < repairedAt || now - repairedAt > REPAIRS_FOR) repairs = 0;
        repairedAt = now;
        return LIGHTS[Math.min(repairs++, LIGHTS.length - 1)];
    }

    /** the try after the repair failed too: it rests from now on */
    void rest(long now) {
        from = now;
        until = now + RESTS[Math.min(rests, RESTS.length - 1)];
        rests++;
    }

    /** the person asked for ours: it may be tried now; the next rest is still the longer one */
    void wake() { from = until = 0; }

    /** our home lived: the rests are forgotten (the repairs not: the light time grows when the full home fails again) */
    void lives() { wake(); rests = 0; }
}
