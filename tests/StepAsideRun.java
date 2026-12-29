package sa.urtv.home.setup;

/** For tests/rescue_home_test.py (R-1462, R-1470): the fallback home and the TV's own home, step by step; one "PASS|FAIL name" line per check. Times in ms since the TV's start. */
public final class StepAsideRun {
    private static void ok(String name, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + name); }
    private static final StepAside.Do STAY = StepAside.Do.STAY, OPEN = StepAside.Do.OPEN;

    /** the TV's home is opened by itself each time our screen comes back, {@code lives} after it covered ours, for {@code n} times: how often it was opened */
    private static int opened(StepAside c, long t, long lives, int n) {
        int opened = 0;
        for (int i = 0; i < n; i++) {
            if (c.front(true, t) == OPEN) { opened++; c.opened(false); c.covered(true, t + 300); }
            t += 300 + lives;
            c = new StepAside(c.text(t), 7, t);   // ended and started again each time
        }
        return opened;
    }

    public static void main(String[] x) {
        StepAside a = new StepAside("", 7, 1000);
        ok("no home of the TV's own is on: it stays, nothing is opened", a.front(false, 1000) == STAY && !a.shut(false));
        ok("one is on: it is opened", a.front(true, 2000) == OPEN);
        boolean only = StepAside.Do.values().length == 2;
        for (StepAside.Do d : StepAside.Do.values()) only &= d == STAY || d == OPEN;
        ok("covered, however long, is no proof that this home works: there is no answer that turns the fallback off", only);
        ok("a home that works: every Home press that comes to our screen goes on to it, all day, and the page never says it is shut", opened(new StepAside("", 7, 0), 1000, 5 * 60_000, 300) == 300);

        ok("a home that crashes at once: tried twice in one start of the TV, never more", opened(new StepAside(null, 7, 0), 1000, 600, 300) == StepAside.TRIES);
        int some = opened(new StepAside(null, 7, 0), 1000, 20_000, 300);
        ok("one that dies after twenty seconds each time (or that something else covers meanwhile): a few more times, then no loop", some > StepAside.TRIES && some <= StepAside.TRIES + StepAside.SHORT + 1);

        StepAside c = new StepAside("", 7, 0); long t = 1000;
        for (int i = 0; i < 3; i++, t += 900) if (c.front(true, t) == OPEN) { c.opened(false); c.covered(true, t + 300); }
        ok("... then the page says so", c.shut(true) && !c.shut(false));
        c.opened(true); c.covered(true, t);
        ok("... a person can press for it, and when it stays then it is opened by itself again", c.front(true, t + StepAside.STAYS_MS + 1) == OPEN && !c.shut(true));
        for (int i = 0; i < 3; i++, t += 900) if (c.front(true, t) == OPEN) c.opened(false);
        c.opened(true);
        ok("... a press that fails too opens nothing by itself", c.front(true, t + 2000) == STAY && c.front(true, t + 4000) == STAY);
        ok("the next start of the TV tries again", new StepAside(c.text(t), 8, 500).front(true, 500) == OPEN && new StepAside(new StepAside("-1 2 0 0 0 900000", -1, 900_000).text(900_000), -1, 500).front(true, 500) == OPEN);
        ok("it was turned off and on again: tried anew", c.front(false, t) == STAY && c.front(true, t) == OPEN);

        StepAside s = new StepAside("7 2 0 0 0 5", 7, 10);
        s.opened(true); s.covered(false, 100);
        ok("the TV went to sleep over our screen: that says nothing", s.front(true, 9_000_000) == STAY);
        StepAside o = new StepAside("7 2 0 0 0 5", 7, 10);
        o.opened(true); o.other(); o.covered(true, 100);
        ok("the person opened an app or the settings from here: what covers us is not the TV's home", o.front(true, 9_000_000) == STAY);
        // R-1500: Android 8 kept two of our screens (one opened as the home, one by name). Each reads what is kept when it is made, and writes when it goes; the older one goes last
        String[] kept = {""}; long u = 1000; int opened = 0;
        StepAside home = StepAside.of(kept[0], 9, u);
        for (int i = 0; i < 16; i++, u += 3000) {
            StepAside named = StepAside.of(kept[0], 9, u);
            if (named.front(true, u) == OPEN) { opened++; named.opened(false); kept[0] = named.text(u); }
            home.covered(true, u + 200); kept[0] = home.text(u + 200);
        }
        ok("R-1500: two of our screens at once: the home that crashes at once is still opened twice, never more", opened == StepAside.TRIES);
        StepAside.of(kept[0], 9, u).front(false, u); u += 100;
        ok("... and one that was turned off and on again is tried anew from the other screen", StepAside.of(kept[0], 9, u).front(true, u) == OPEN);
        // R-1529: a person presses Home again before a home that works stood fifteen seconds: Android opens our screen, for ours is still the TV's home by name, and it goes on to that home
        StepAside q = new StepAside("", 12, 0); long v = 1000; int through = 0;
        for (int i = 0; i < 6; i++, v += 2300) if (q.front(true, v, i > 0) == OPEN) { through++; q.opened(false); q.covered(true, v + 300); }
        ok("R-1529: quick presses of Home do not make a home that works one that does not stay: each of six goes on to it", through == 6 && !q.shut(true));
        int left = 0; q = new StepAside("", 13, 0); v = 1000;
        for (int i = 0; i < 60; i++, v += 900) if (q.front(true, v, i > 0) == OPEN) { left++; q.opened(false); q.covered(true, v + 300); }
        ok("... and pressed on and on over one that throws our screen back each time: a few more times, then our screen stays", left > StepAside.TRIES && left <= StepAside.TRIES + StepAside.SHORT + 1 && q.shut(true));
        q = new StepAside("", 14, 0); v = 1000; left = 0;
        for (int i = 0; i < 5; i++, v += 900) if (q.front(true, v, true) == OPEN) { left++; q.opened(false); }
        ok("... a press that comes while nothing covered our screen says nothing about that home", left == StepAside.TRIES);
        boolean whole = true;
        for (String k : new String[] {"", "x", "7 9", "7 a 1 0 5 6", "7 1 1 5", "7 2 0 0 5", "7 1 0 1 5 99999999999999999999", null}) whole &= new StepAside(k, 7, 1000).front(true, 1000) == OPEN;
        ok("a broken record, or one of an older build, is the beginning", whole);
    }
}
