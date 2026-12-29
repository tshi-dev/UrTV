package sa.urtv.home.setup;

/** For tests/rescue_home_test.py (R-1462): the fallback home and the TV's own home, step by step; one "PASS|FAIL name" line per check. Times in ms since the TV's start. */
public final class StepAsideRun {
    private static void ok(String name, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + name); }
    private static final StepAside.Do STAY = StepAside.Do.STAY, OPEN = StepAside.Do.OPEN, GONE = StepAside.Do.GONE;

    public static void main(String[] x) {
        StepAside a = new StepAside("", 7, 1000);
        ok("no home of the TV's own is on: it stays, nothing is opened", a.front(false, 1000) == STAY && !a.shut(false));
        ok("one is on: it is opened, and nothing is put away yet", a.front(true, 2000) == OPEN && !a.stands(2000));
        a.opened(false); a.covered(true, 3000);
        ok("covered by it: only after it stood for a while", !a.stands(3000 + StepAside.STAYS_MS - 1) && a.stands(3000 + StepAside.STAYS_MS));
        ok("... also when this app slept meanwhile, or was ended and started again: the next look says so", new StepAside(a.text(4000), 7, 60_000).front(true, 60_000) == GONE);

        // one that crashes, for ever
        StepAside c = new StepAside(null, 7, 0);
        long t = 1000; int opened = 0, gone = 0;
        for (int i = 0; i < 200; i++, t += 900) {
            StepAside.Do d = c.front(true, t);
            if (d == GONE) gone++;
            if (d == OPEN) { opened++; c.opened(false); if (i % 2 == 0) c.covered(true, t + 300); }
            c = new StepAside(c.text(t + 400), 7, t + 400);   // ended and started again each time
        }
        ok("a home that crashes: tried twice, never more, and the fallback never goes", opened == StepAside.TRIES && gone == 0 && c.shut(true));
        c.opened(true); c.covered(true, t);
        ok("... a person can press for it, and when it works then it is believed", !c.stands(t + 5000) && c.front(true, t + StepAside.STAYS_MS + 1) == GONE);
        c = new StepAside(c.text(t), 7, t); c.opened(true);
        ok("... a press that fails too opens nothing by itself", c.front(true, t + 2000) == STAY && c.front(true, t + 4000) == STAY);
        ok("the next start of the TV tries again", new StepAside(c.text(t), 8, 500).front(true, 500) == OPEN && new StepAside(new StepAside("-1 2 0 0 900000", -1, 900_000).text(900_000), -1, 500).front(true, 500) == OPEN);
        ok("it was turned off and on again: tried anew", c.front(false, t) == STAY && c.front(true, t) == OPEN);

        StepAside s = new StepAside("", 7, 0);
        s.front(true, 10); s.opened(false); s.covered(false, 100);
        ok("the TV went to sleep over our screen: that proves nothing", !s.stands(9_000_000) && s.front(true, 9_000_000) != GONE);
        StepAside o = new StepAside("", 7, 0);
        o.front(true, 10); o.opened(false); o.other(); o.covered(true, 100);
        ok("the person opened an app or the settings from here: what covers us is not the TV's home", !o.stands(9_000_000) && o.front(true, 9_000_000) != GONE);
        StepAside w = new StepAside("", 7, 0);
        w.front(true, 10); w.opened(false); w.covered(true, 100);
        ok("a home that works and Home pressed too soon: it is opened again, not kept from the person; it stands and the fallback goes", w.front(true, 6000) == OPEN && go(w));
        boolean whole = true;
        for (String k : new String[] {"", "x", "7 9", "7 a 1 5 6", "7 1 1 5", "7 1 1 5 99999999999999999999", null}) whole &= new StepAside(k, 7, 1000).front(true, 1000) == OPEN;
        ok("a broken record is the beginning, never a yes", whole);
    }
    private static boolean go(StepAside w) { w.opened(false); w.covered(true, 6100); return w.stands(6100 + StepAside.STAYS_MS); }
}
