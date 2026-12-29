package sa.urtv.home.tilawah;

import java.util.ArrayList;
import java.util.List;

/**
 * For tests/slow_net_test.py: ten minutes of a station or a surah over a slow or shaky line, a tenth of a second at a time, as ExoPlayer plays them.
 * «before» is the rule until 4.4 written down here (its numbers: START 5 s, RESTART 10 s, the watch at 12 s, a cut station joined again only when dry, a
 * surah's connection given up after 12 tries); «after» asks the app's own SteadyBuffer and StallWatch, and RadioJoin's waits. A model: it counts sound
 * that is in and sound that is heard, not the player's own small delays.
 * One line per case: name TAB old first TAB old silences TAB old silent s TAB old longest TAB the same four now.
 */
public final class SlowNetRun {
    static final int STEP = 100;
    static final long TEN = 600_000;
    static final double NONE = -1e15;

    /** the line; times in ms from the press */
    static class Net {
        double a, b;              // kbps, and what it swings to every 10 s (0: steady)
        long first = 100;         // ms before a connection's first byte
        List<long[]> quiet = new ArrayList<>(), down = new ArrayList<>();   // {from, to}: nothing comes, connections stay; and: every connection breaks, none can be made
        Net(double kbps) { a = kbps; }
        Net swing(double k) { b = k; return this; }
        Net first(long ms) { first = ms; return this; }
        Net stop(long at, long ms) { quiet.add(new long[] {at, at + ms}); return this; }
        Net down(long at, long ms) { down.add(new long[] {at, at + ms}); return this; }
        static boolean in(List<long[]> l, long t) { for (long[] x : l) if (t >= x[0] && t < x[1]) return true; return false; }
        double kbps(long t) { return in(quiet, t) || in(down, t) ? 0 : b > 0 && t / 10_000 % 2 == 1 ? b : a; }
        boolean cut(long t) { return in(down, t); }
    }

    static class Heard { long first = -1, silent, longest; int silences; long skipped; }

    /** a station: `sound` kbps, its server sends the last `burst` ms again, and lets go of who is 512 KB behind */
    static Heard station(Net net, double sound, long burst, boolean now, SteadyBuffer.Line line) {
        Heard h = new Heard();
        double in = 0, pos = 0, had = NONE, skip = 0;      // ms: filled; where the connection reads; the last place got; to be left out
        long queue = (long) (512 * 1024 * 8 / sound), joinAt = 2 * net.first + 200, lastByte = 0, born = 0, rebuffer = 0, silentFrom = -1, waited = 0;
        boolean on = false, plays = false, prepared = false;
        int tries = 0, fails = 0;
        double hadAt20 = 0;
        SteadyBuffer rule = new SteadyBuffer(true, line, 16 << 20);
        StallWatch watch = new StallWatch();
        for (long t = 0; t < TEN; t += STEP) {
            if (on && (net.cut(t) || t - pos > queue || t - lastByte > 15_000)) {
                on = false;
                joinAt = now ? t + RadioJoin.WAITS_MS[Math.min(tries++, RadioJoin.WAITS_MS.length - 1)] + 2 * net.first : Long.MAX_VALUE;
            }
            if (!on && !now && joinAt == Long.MAX_VALUE && in <= 0) joinAt = t + net.first + 100;   // ExoPlayer: joined again when the last second is heard
            if (!on && t >= joinAt) {
                if (net.cut(t)) joinAt = t + (now ? RadioJoin.WAITS_MS[Math.min(tries++, RadioJoin.WAITS_MS.length - 1)] : Math.min(++tries * 1000L, 5000)) + 1000;
                else {
                    on = true; lastByte = t; tries = 0;
                    pos = t - burst;
                    skip = now && had > NONE && had >= pos ? had - pos : 0;
                    if (had > NONE && pos > had) h.skipped += pos - had;
                }
            }
            if (on) {
                double got = Math.min(t - pos, STEP * net.kbps(t) / sound);
                if (got > 0) {
                    lastByte = t;
                    pos += got;
                    double old = Math.min(skip, got);
                    skip -= old;
                    in += got - old;
                    had = Math.max(had, pos);
                }
            }
            if (plays) {
                if (in < STEP) { plays = false; rebuffer = t; silentFrom = t; h.silences++; in = 0; }
                else { in -= STEP; if (now) rule.read((long) in, (long) (in * sound / 8), true, t); }
            }
            if (!plays) {
                boolean go = now ? rule.start((long) in, -1, (long) (in * sound / 8), prepared, t) : in >= (prepared ? 10_000 : 5_000);
                if (go) {
                    if (h.first < 0) h.first = t; else if (silentFrom >= 0) { h.silent += t - silentFrom; h.longest = Math.max(h.longest, t - silentFrom); }
                    silentFrom = -1; plays = prepared = true; rebuffer = 0; fails = 0;
                }
            }
            if (t % 1000 == 0 && !plays) {
                boolean again = false;
                if (prepared) {   // the watch
                    StallWatch.Verdict v = watch.check(1 + t, true, true, true, now ? watch.drySince(1 + t, 1 + rebuffer, (long) in) : 1 + rebuffer, 0);
                    if (v == StallWatch.Verdict.GIVE_UP) { waited = RadioPolicy.retryMs(++fails); watch.reset(); }
                    again = v != StallWatch.Verdict.OK;
                } else if (t - born >= 20_000) {   // 20 s without a start
                    if (now && in > hadAt20) { hadAt20 = in; born = t; }
                    else { again = true; if (++fails > 1) waited = RadioPolicy.retryMs(fails); }
                }
                if (again) {   // a new player: what was in is gone
                    in = 0; had = NONE; on = false; prepared = false; hadAt20 = 0; tries = 0;
                    joinAt = t + waited + 2 * net.first + 200; born = t + waited; waited = 0;
                    rule = new SteadyBuffer(true, line, 16 << 20);
                    watch.newPlayer();
                    skip = 0;
                }
            }
        }
        if (silentFrom >= 0) { h.silent += TEN - silentFrom; h.longest = Math.max(h.longest, TEN - silentFrom); }
        return h;
    }

    /** a surah of `length` ms; early: its answer ends at that ms of sound though it promised more (once; -1: no) */
    static Heard surah(Net net, double sound, long length, long early, boolean now, SteadyBuffer.Line line, long room) {
        Heard h = new Heard();
        double in = 0, got = 0, heard = 0;
        long joinAt = net.first + 100, lastByte = 0, silentFrom = -1;
        boolean on = false, plays = false, reading = true, prepared = false, dead = false;
        int tries = 0;
        SteadyBuffer rule = new SteadyBuffer(false, line, room);
        SurahRecover recover = new SurahRecover();
        for (long t = 0; t < TEN && heard < length - STEP; t += STEP) {
            if (on && (net.cut(t) || reading && t - lastByte > 15_000 || early >= 0 && got >= early)) {
                early = early >= 0 && got >= early ? -1 : early;
                on = false;
                joinAt = t + 100 + net.first;
            }
            if (!on && !dead && t >= joinAt) {
                if (!net.cut(t)) { on = true; lastByte = t; }
                else {
                    tries++;
                    joinAt = t + Math.min((tries - 1) * 1000L, 5000) + 1000;
                    if (!now && tries > 12) dead = true;   // Media3's loader gives up; what is in plays out
                }
            }
            if (dead && in <= 0) {   // before: the failure is met when it is dry, then SurahRecover's wait and a new player
                long w = recover.after(t);
                if (w < 0) w = TEN;
                dead = false; tries = 0; prepared = false; joinAt = t + w + net.first + 100;
            }
            long held = (long) (in * sound / 8);
            reading = now ? rule.read((long) in, held, plays, t) : in < 120_000 || reading && in < 300_000;
            if (!reading) lastByte = t;
            if (on && reading && got < length) {
                double n = Math.min(length - got, STEP * net.kbps(t) / sound);
                if (n > 0) { lastByte = t; got += n; in += n; tries = 0; }
            }
            if (plays) {
                if (in < STEP && got < length) { plays = false; silentFrom = t; h.silences++; }
                else { in = Math.max(0, in - STEP); heard += STEP; }
            }
            if (!plays && (got >= length || (now ? rule.start((long) in, (long) (length - heard), held, prepared, t) : in >= (prepared ? 10_000 : 5_000)))) {
                if (h.first < 0) h.first = t; else if (silentFrom >= 0) { h.silent += t - silentFrom; h.longest = Math.max(h.longest, t - silentFrom); }
                silentFrom = -1; plays = prepared = true;
            }
        }
        if (silentFrom >= 0) { h.silent += TEN - silentFrom; h.longest = Math.max(h.longest, TEN - silentFrom); }
        return h;
    }

    static String row(Heard h) { return (h.first < 0 ? "-1" : String.format(java.util.Locale.US, "%.1f", h.first / 1000.0)) + "\t" + h.silences + "\t" + h.silent / 1000 + "\t" + h.longest / 1000; }

    interface Case { Heard play(boolean now, SteadyBuffer.Line line); }
    static void say(String name, Case c) { System.out.println(name + "\t" + row(c.play(false, new SteadyBuffer.Line())) + "\t" + row(c.play(true, new SteadyBuffer.Line()))); }
    interface Lines { Net make(); }
    static void both(String name, double sound, Lines l) {
        say("radio" + (int) sound + " " + name, (n, k) -> station(l.make(), sound, 8_000, n, k));
        say("surah" + (int) sound + " " + name, (n, k) -> surah(l.make(), sound, 3_600_000, -1, n, k, 16 << 20));
    }

    public static void main(String[] x) {
        for (int s : new int[] {64, 128}) for (int k : new int[] {24, 48, 64, 96, 128, 256, 1000}) both("line " + k, s, () -> new Net(k));
        for (int sec : new int[] {5, 20, 60}) both("stop " + sec, 128, () -> new Net(256).stop(120_000, sec * 1000));
        both("cut", 128, () -> new Net(256).down(120_000, 200));
        both("cut each minute", 128, () -> { Net n = new Net(256); for (int i = 1; i < 10; i++) n.down(i * 60_000, 200); return n; });
        both("first byte 8 s", 128, () -> new Net(256).first(8_000));
        both("swing 64-256", 128, () -> new Net(256).swing(64));
        both("no network 45 s", 128, () -> new Net(256).down(120_000, 45_000));
        both("no network 3 min", 128, () -> new Net(256).down(120_000, 180_000));
        both("stop 15 s each minute", 128, () -> { Net n = new Net(256); for (int i = 1; i < 10; i++) n.stop(i * 60_000, 15_000); return n; });
        say("surah128 ends early", (n, k) -> surah(new Net(256), 128, 3_600_000, 60_000, n, k, 16 << 20));
        say("short surah128 line 96", (n, k) -> surah(new Net(96), 128, 180_000, -1, n, k, 16 << 20));
        say("small TV surah128 line 96", (n, k) -> surah(new Net(96), 128, 3_600_000, -1, n, k, 5 << 20));
        say("small TV surah128 stop 60", (n, k) -> surah(new Net(256).stop(120_000, 60_000), 128, 3_600_000, -1, n, k, 5 << 20));
    }
}
