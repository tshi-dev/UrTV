package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** R-1770: the real CalmAnew over pretend TVs, moment by moment: what stands on the TV's glass at every millisecond */
public final class CalmAnewRun {
    static int bad;
    static void ok(String n, boolean b, Object saw) { System.out.println((b ? "ok   " : "FAIL ") + n + (b ? "" : ": " + saw)); if (!b) bad++; }

    static class Tv implements CalmAnew.Win {
        final CalmAnew c = new CalmAnew(this);
        final TreeMap<Long, List<Runnable>> at = new TreeMap<>();
        long now, wake = -1, inAt = -1;
        // how this TV is
        long copyMs = 30, coverMs = 40, frameMs = 60; boolean copies = true, covers = true, goesOut = true, cures = true, draws = true, healed, menu;
        // what is on it
        boolean window = true, windowDrew = true, blind = true, cover, coverDrew; int olds, swaps, copiesAsked, black, soft, hard, asked;

        void in(long ms, Runnable r) { at.computeIfAbsent(now + ms, k -> new ArrayList<>()).add(r); }
        public boolean blind() { return blind && !healed; }
        public boolean alone() { return !menu; }
        public void copy() { copiesAsked++; if (copyMs >= 0) in(copyMs, () -> c.copied(copies)); }
        public boolean cover() { if (!covers) return false; cover = true; coverDrew = false; if (coverMs >= 0) in(coverMs, () -> { coverDrew = cover; c.covered(); }); return true; }
        public void uncover(boolean softly) { if (softly) soft++; else hard++; cover = coverDrew = false; }
        public boolean swap() {
            if (!goesOut) return false;
            swaps++; windowDrew = false; inAt = now; if (cures) blind = false;
            in(frameMs, () -> { windowDrew = true; c.drew(); });   // the first drawing: Android lets every new window have it, blind or not
            return true;
        }
        public void redraw() { asked++; if (draws && !blind) in(17, () -> c.drew()); }
        public void old() { olds++; blind = false; windowDrew = true; }
        public void wake(long ms) { wake = now + ms; }
        /** black: neither the picture nor a window that drew is on the glass */
        void run(long ms) {
            for (long end = now + ms; now < end; now++) {
                List<Runnable> r = at.remove(now); if (r != null) for (Runnable x : r) x.run();
                if (wake == now) { wake = -1; c.tick(); }
                if (!windowDrew && !coverDrew) black++;
            }
        }
    }

    public static void main(String[] a) {
        Tv t = new Tv(); boolean took = t.c.begin(true); t.run(5000);
        ok("a usual TV: the same screen in a new window, nothing built again, never black, over within half a second", took && t.swaps == 1 && t.olds == 0 && t.black == 0 && t.soft == 1 && !t.c.on() && !t.blind, t.black + " " + t.olds);
        t = new Tv(); t.frameMs = 1500; t.coverMs = 300; t.c.begin(true); t.run(6000);
        ok("a weak TV that needs a second and a half for its first drawing: the picture stands all the time", t.black == 0 && t.olds == 0 && t.soft == 1, t.black + " " + t.olds);
        t = new Tv(); t.copies = false; t.c.begin(true); t.run(5000);
        ok("no picture to hold: a short black, still nothing built again", t.swaps == 1 && t.olds == 0 && t.black <= 61, t.black);
        t = new Tv(); t.covers = false; t.c.begin(true); t.run(5000);
        ok("the picture's window refused: the same", t.swaps == 1 && t.olds == 0 && t.black <= 61, t.black);
        t = new Tv(); t.copyMs = -1; t.c.begin(true); t.run(5000);
        ok("the copy never answers: the cure goes on without it", t.swaps == 1 && t.olds == 0, t.swaps);
        t = new Tv(); t.copyMs = 900; t.c.begin(true); t.run(5000);
        ok("the copy answers too late: no picture over the living home", t.swaps == 1 && !t.cover && t.olds == 0, t.cover);
        t = new Tv(); t.coverMs = -1; t.c.begin(true); t.run(5000);
        ok("the picture's window never draws: the cure goes on", t.swaps == 1 && t.olds == 0 && !t.cover, t.swaps);
        t = new Tv(); t.cures = false; t.c.begin(true); t.run(5000);
        ok("the new window is blind too, though it drew once: the old way, once", t.swaps == 1 && t.olds == 1 && !t.cover && !t.c.on(), t.olds);
        ok("from then on this TV gets the old way at once", !t.c.begin(true), "");
        t = new Tv(); t.draws = false; t.c.begin(true); t.run(5000);
        ok("the new window draws once and no more: the old way", t.olds == 1 && !t.cover, t.olds);
        t = new Tv(); t.goesOut = false; t.c.begin(true); t.run(5000);
        ok("the window does not go out: the old way at once", t.olds == 1 && t.swaps == 0 && !t.cover, t.olds);
        t = new Tv(); ok("a page of ours over the home: the old way is the caller's", !t.c.begin(false) && t.copiesAsked == 0, "");
        for (int open : new int[] {10, 50, 180}) {
            t = new Tv(); t.coverMs = 100; t.c.begin(true); t.run(open); boolean before = t.swaps == 0; t.menu = true; t.run(5000);
            ok("R-1787 a menu opened " + open + " ms after the beginning: our window is not taken out from under it, the old way, once, and the picture is gone", before && t.swaps == 0 && t.olds == 1 && !t.cover && !t.c.on(), t.swaps + " " + t.olds);
            t.menu = false; ok("... and this TV may have the calm way the next time", t.c.begin(true), "");
        }
        t = new Tv(); t.c.begin(true); t.run(20); boolean waits = t.c.copying(); t.run(5000);
        ok("R-1788 the picture is waited for only until it is there", waits && !t.c.copying(), waits);
        t = new Tv(); t.copyMs = 900; t.c.begin(true); t.run(500);
        ok("R-1788 ... or until its time is over", !t.c.copying() && t.c.on(), "");
        t = new Tv(); t.c.begin(true); ok("not twice at the same time", !t.c.begin(true), ""); t.run(20); t.healed = true; t.run(5000);
        ok("Android's word comes while the picture is made: nothing is taken out", t.swaps == 0 && t.olds == 0 && !t.cover, t.swaps);
        t = new Tv(); t.c.begin(true); t.run(50); boolean cut = t.c.left(); t.run(5000);
        ok("the person leaves before the change: the picture goes, nothing happens behind the app, the next visit looks at once", cut && t.swaps == 0 && t.olds == 0 && !t.cover && t.c.begin(true), t.swaps);
        t = new Tv(); t.frameMs = 800; t.c.begin(true); t.run(400); cut = t.c.left(); t.run(5000);
        ok("the person leaves before the new window is proven: the next time the old way", cut && t.swaps == 1 && t.olds == 0 && !t.cover && !t.c.begin(true), t.swaps);
        t = new Tv(); t.c.begin(true); t.run(5000); ok("after a good one the calm way again, and leaving is nothing", !t.c.left() && t.c.begin(true), "");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
