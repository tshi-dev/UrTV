package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/** R-1771: the real VolumeRest over pretend TVs, 10 ms by 10 ms: a remote, Android's volume with and without a filter, the add-on's word of the level that comes a little later */
public final class VolumeRestRun {
    static int bad;
    static void ok(String n, boolean b, Object saw) { System.out.println((b ? "ok   " : "FAIL ") + n + (b ? "" : ": " + saw)); if (!b) bad++; }

    static class Tv {
        final VolumeRest r = new VolumeRest();
        long now = 1000; int level = 20, max = 100, flips, drops, wordMs = 80; boolean filter = true, may = true, built = true;
        long movedAt = -1; int takenWhileMoving; long restMs;
        final List<long[]> words = new ArrayList<>();
        // the key: down since, and whether Android repeats it (only a press that began with no filter on, and no filter change since)
        long down = -1; boolean repeats;

        void step(int d) { int to = Math.max(0, Math.min(max, level + d)); if (to != level) { words.add(new long[] {now + wordMs, level, to}); level = to; movedAt = now; } }
        void set(boolean on) { if (on == filter) return; filter = on; flips++; if (!on) drops++; repeats = false; if (on && movedAt >= 0 && now - movedAt < 100) takenWhileMoving++; }
        void tick(int d) {
            while (!words.isEmpty() && words.get(0)[0] <= now) { long[] w = words.remove(0); if (built && r.moved((int) w[1], (int) w[2], filter && may, now)) set(false); }
            if (!filter && !r.resting(now)) set(true);
            if (!filter) restMs += 10;
            if (down >= 0 && repeats && now - down >= 400 && (now - down) % 50 == 0) step(d);
            now += 10;
        }
        void press(int d, long ms) { down = now; repeats = !filter; step(d); for (long end = now + ms; now < end; ) tick(d); down = -1; }
        void idle(long ms) { for (long end = now + ms; now < end; ) tick(0); }
    }

    public static void main(String[] a) {
        Tv t = new Tv(); t.built = false; t.press(1, 2000); t.idle(800); t.press(1, 2000);
        ok("the fault: with the filter on each hold is one step", t.level == 22, t.level);
        t = new Tv(); t.press(1, 1200); int one = t.level; t.idle(700); t.press(1, 2000);
        ok("the first hold is still one step, the second one runs on by itself", one == 21 && t.level >= 50, one + " " + t.level);
        t.idle(5000);
        ok("the filter is back a little after it, one change each way, never while the level moved", t.filter && t.flips == 2 && t.takenWhileMoving == 0, t.flips);
        t = new Tv(); t.press(1, 300); t.idle(500); t.press(1, 6000); int up = t.level; t.idle(500); t.press(-1, 5000);
        ok("louder to the end of the scale, then quieter, all in one rest", up == 100 && t.level < 20 && t.drops == 1 && t.takenWhileMoving == 0, up + " " + t.level + " " + t.drops);
        t = new Tv(); t.press(1, 300); t.idle(500); t.press(1, 12_000); boolean back = t.filter; t.idle(500); t.press(-1, 1000); one = t.level; t.idle(500); t.press(-1, 2000);
        ok("held on for long after the end of the scale: the filter is back meanwhile, and it goes again at the next step", back && one == 99 && t.level < 80, one + " " + t.level);
        t = new Tv(); for (int i = 0; i < 12; i++) { t.press(1, 100); t.idle(150); }
        ok("twelve short presses: twelve steps, one rest", t.level == 32 && t.drops == 1, t.level + " " + t.drops);
        t.idle(6000); ok("and it is over", t.filter && t.flips == 2, t.flips);
        t = new Tv(); t.press(1, 100); t.idle(8000); long rest = t.restMs;
        ok("one short press costs about four seconds", rest <= 4100 && rest >= 3500, rest);
        t = new Tv(); t.wordMs = 600; t.press(1, 1000); t.idle(900); t.press(1, 2000);
        ok("a TV whose word of the level is late: the next hold still runs on", t.level > 40 && t.takenWhileMoving == 0, t.level);

        VolumeRest r = new VolumeRest();
        ok("the adhan or an app sets its level in one jump: no rest", !r.moved(20, 45, true, 1000) && !r.moved(45, 20, true, 2000) && !r.resting(2000), "");
        ok("a word without a change, or without a level: none", !r.moved(20, 20, true, 3000) && !r.moved(-1, 20, true, 3000), "");
        ok("a TV where it may not, no filter, or a press of ours is down: none", !r.moved(20, 21, false, 3000) && !r.resting(3000), "");
        r.moved(20, 21, true, 10_000);
        ok("Home meanwhile: the filter is back in less than a second, not at once (the key is still down)", r.home(11_000) && r.resting(11_600) && !r.resting(11_700), r.left(11_000));
        r = new VolumeRest(); r.moved(20, 21, true, 10_000);
        ok("Home at the very end of it does not make it longer", !r.home(13_800) && !r.resting(14_000), "");
        r = new VolumeRest(); r.moved(20, 21, true, 10_000); r.stop(); ok("the screen off ends it", !r.resting(10_001) && r.left(10_001) == 0, "");

        r = new VolumeRest(); long end = 0; int starts = 0;
        for (long n = 1000; n < 1000 + 3_600_000; n += 200) { if (r.moved((int) (n / 200) % 2, (int) (n / 200 + 1) % 2, true, n)) starts++; if (r.resting(n) && starts == 1) end = n; }
        ok("an app that moves the level without end: 45 seconds, then ten minutes with the filter on", end <= 46_100 && starts <= 6, end + " " + starts);
        r = new VolumeRest(); starts = 0; long off = 0;
        for (long n = 1000; n < 1000 + 3_600_000; n += 100) { if (n % 6000 == 1000 && r.moved(20, 21, true, n)) starts++; if (r.resting(n)) off += 100; }
        ok("a step every six seconds for an hour: at most eight rests in ten minutes, the filter is on nearly all the time", starts <= 48 && off <= 200_000, starts + " " + off);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
