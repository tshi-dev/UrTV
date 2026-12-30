package sa.urtv.home;

public final class HomeNudgeRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }

    public static void main(String[] a) {
        long d = 24 * 3600_000L, now = 100 * d;
        check("not the Home, no «لاحقاً»: the card shows", HomeNudgeRule.show(false, false, 0, now));
        check("once we are the Home it never shows, whatever was pressed", !HomeNudgeRule.show(true, false, 0, now) && !HomeNudgeRule.show(true, false, now - d, now));
        check("kids mode never shows it", !HomeNudgeRule.show(false, true, 0, now));
        check("«لاحقاً» the first time hides it for 7 days, not a minute more", !HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 0), now) && !HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 0), now + 7 * d - 1000)
            && HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 0), now + 7 * d));
        check("a second «لاحقاً» hides it for 30 days", !HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 1), now + 29 * d) && HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 1), now + 30 * d));
        check("a third «لاحقاً» hides it for good (the settings' row stays the way in)", HomeNudgeRule.laterUntil(now, 2) == HomeNudgeRule.NEVER && !HomeNudgeRule.show(false, false, HomeNudgeRule.NEVER, now + 5000 * d) && HomeNudgeRule.laterUntil(now, 9) == HomeNudgeRule.NEVER);
        check("the one-argument form is the first press", HomeNudgeRule.laterUntil(now) == HomeNudgeRule.laterUntil(now, 0));
        check("a clock set far back does not hide it for ever", HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 0), now - 30 * d) && HomeNudgeRule.show(false, false, HomeNudgeRule.laterUntil(now, 1), now - 60 * d));
        check("R-1018: a TV that opens on its own home, where nothing was ever tried: asked on three visits, not on a fourth", HomeNudgeRule.offer(false, true, 0, 0) && HomeNudgeRule.offer(false, true, 2, now) && !HomeNudgeRule.offer(false, true, 3, 0));
        check("R-1018: UrTV is the home, a trial was made here before, «لا», or 4.3's third «لاحقاً»: never", !HomeNudgeRule.offer(true, true, 0, 0) && !HomeNudgeRule.offer(false, false, 0, 0) && !HomeNudgeRule.offer(false, true, HomeNudgeRule.REFUSED, 0)
            && !HomeNudgeRule.offer(false, true, 0, HomeNudgeRule.NEVER));
        long s = 1000L;
        check("R-594: a mouse for 20 s and no key ever: the bar offers the TV's own home", HomeNudgeRule.remoteDead(5 * s, false, false, 25 * s) && !HomeNudgeRule.remoteDead(5 * s, false, false, 24 * s));
        check("R-594: one key, no mouse, or «لاحقاً» on it before: never", !HomeNudgeRule.remoteDead(5 * s, true, false, 90 * s) && !HomeNudgeRule.remoteDead(0, false, false, 90 * s) && !HomeNudgeRule.remoteDead(5 * s, false, true, 90 * s));
        long m = 60 * s, t0 = 180 * s;   // R-1366: three minutes after an update
        long first = HomeNudgeRule.stuckSince(0, true, t0);
        check("R-1366: the add-on is found stopped once: nothing is said, a second look is due two minutes later", first == t0 && !HomeNudgeRule.stuckSays(first, true, t0) && !HomeNudgeRule.stuckSays(first, true, t0 + 2 * m - 1)
            && HomeNudgeRule.stuckLookIn(first, true, false, true, t0) == 2 * m);
        check("R-1366: it runs in between (the owner's TV: under a minute): forgotten, and a later stop waits its own two minutes", HomeNudgeRule.stuckSince(first, false, t0 + m) == 0 && HomeNudgeRule.stuckSince(0, true, t0 + 5 * m) == t0 + 5 * m);
        check("R-1366: still stopped at the second look: said, but only from a new answer", HomeNudgeRule.stuckSince(first, true, t0 + 2 * m) == first && HomeNudgeRule.stuckSays(first, true, t0 + 2 * m) && !HomeNudgeRule.stuckSays(first, false, t0 + 2 * m)
            && HomeNudgeRule.stuckLookIn(first, false, false, true, t0 + 2 * m) < s);
        check("R-1366: while the line stands it is looked at every few seconds, and goes when the service runs", HomeNudgeRule.stuckLookIn(first, true, true, true, t0 + 3 * m) == 5 * s && !HomeNudgeRule.stuckSays(HomeNudgeRule.stuckSince(first, false, t0 + 3 * m), true, t0 + 3 * m));
        check("R-1759: after «لاحقاً», or with another line there: each minute, not every five seconds, and no question at once", HomeNudgeRule.stuckLookIn(first, true, true, false, t0 + 3 * m) == m && HomeNudgeRule.stuckLookIn(first, false, false, false, t0 + 3 * m) == m
            && HomeNudgeRule.stuckLookIn(first, true, false, false, t0) == 2 * m);
        HomeNudgeRule.Read r = new HomeNudgeRule.Read();
        r.look(true, 1000); r.look(false, 2000); r.look(false, 9000); r.look(true, 60_000); r.look(true, 60_500);
        check("R-1591 the time a line was on the screen: the pieces together, without what lay between them; the end begins anew", r.end(62_000) == 3000 && r.end(99_000) == 0);
        r.look(false, 100_000);
        check("R-1591 scrolled away at once: ten seconds later still not read", r.end(110_000) == 0);
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
