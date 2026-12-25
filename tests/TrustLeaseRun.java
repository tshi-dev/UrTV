package sa.urtv.home;

/** For tests/home_trust_test.py: TrustLease (the add-on's yes from our home: it ends by itself, and late answers are dropped). One "PASS|FAIL name" line per check. */
public final class TrustLeaseRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    public static void main(String[] args) {
        TrustLease t = new TrustLease();
        ok("add-on: no yes before an answer", !t.take(0) && !t.filter(0));
        int a = t.ask();
        ok("add-on: a yes counts from its answer, and ends by itself", t.answer(a, true, true, true, 1_000) && t.filter(1_000) && t.take(1_000 + TrustLease.GOOD_MS - 1) && !t.take(1_000 + TrustLease.GOOD_MS) && !t.filter(1_000 + TrustLease.GOOD_MS));
        // the normal case: asked again every RENEW_MS, each answer as late as it may be
        long now = 0; boolean always = true; int asks = 0;
        TrustLease n = new TrustLease(); n.answer(n.ask(), true, true, true, 0);
        for (int i = 0; i < 100; i++) {
            long ask = now + TrustLease.RENEW_MS; int q = n.ask(); asks++;
            for (; now < ask + TrustLease.ANSWER_MS; now += 1_000) always &= n.filter(now) && n.take(now);
            n.answer(q, true, true, true, now);
        }
        ok("add-on: seven hours of renewals, each answer as late as it may be: the filter never flickers, and nothing is asked for a key", always && asks == 100);
        int b = n.ask();
        n.off();   // the home says its state changed
        ok("add-on: an answer that was on its way when the state changed is dropped", !n.answer(b, true, true, true, now) && !n.filter(now) && !n.take(now));
        int c = n.ask();
        ok("add-on: an answer after its time, or of an older question, is dropped", n.late(c) && !n.answer(c, true, true, true, now) && !n.late(c) && !n.answer(n.ask() - 1, true, true, true, now) && !n.take(now));
        TrustLease d = new TrustLease(); d.answer(d.ask(), true, true, true, 0);
        for (long at = TrustLease.RENEW_MS; at < TrustLease.GOOD_MS; at += 20_000) d.late(d.ask());
        ok("add-on: a home that does not answer any more: the yes goes on to its own end, not longer", d.filter(TrustLease.GOOD_MS - 1) && !d.filter(TrustLease.GOOD_MS));
        int e = d.ask(); d.answer(e, true, false, true, 0);
        ok("add-on: the filter's yes without the watch's (an app-only TV of before 4.4)", d.filter(1) && !d.take(1));
        // a press of Home over the end of the yes
        HeldKey k = new HeldKey(); int home = 3; long end = TrustLease.GOOD_MS;
        TrustLease y = new TrustLease(); y.answer(y.ask(), true, true, true, 0);
        boolean down = !k.ours(home, true, end - 50) && y.take(end - 50); k.down(home, true, true, end - 50);
        ok("add-on: Home pressed just before the yes ends and let go just after it: the UP is ours too, and the filter waits for it", down && !y.take(end + 50) && k.held(end + 50) && k.ours(home, false, end + 50) && k.home(home) && k.up(home) && !k.held(end + 60) && !k.ours(home, false, end + 60));
        k.down(home, true, true, 0);
        ok("add-on: a new press is judged afresh, another key is not ours, an UP that never comes holds nothing longer than ten seconds", !k.ours(4, false, 10) && !k.held(HeldKey.LONGEST_MS) && !k.ours(home, false, HeldKey.LONGEST_MS) && !k.ours(home, true, 20) && !k.held(20));
        k.down(home, true, true, 0); k.ours(20, true, 5); k.down(20, true, false, 5);
        ok("add-on: another button taken while Home is held: each UP is its own press's, and the filter waits for both", k.ours(20, false, 6) && !k.home(20) && k.up(20) && k.held(7) && k.ours(home, false, 7) && k.home(home) && k.up(home) && !k.held(8));
        k.down(home, false, false, 30);
        ok("add-on: a press we let through stays the TV's", !k.held(31) && !k.ours(home, false, 31));
        TrustLease s = new TrustLease();
        ok("R-628: no word yet, or a no, has not run out", !s.ranOut(5) && s.answer(s.ask(), true, false, true, 0) && !s.ranOut(TrustLease.GOOD_MS + 1));
        s.answer(s.ask(), true, true, true, 0);
        ok("R-628: a yes that ended by itself in a long sleep is known as one, until the next word", !s.ranOut(TrustLease.GOOD_MS - 1) && s.ranOut(TrustLease.GOOD_MS) && s.answer(s.ask(), true, true, true, TrustLease.GOOD_MS + 5) && !s.ranOut(TrustLease.GOOD_MS + 6));
        s.off();
        ok("R-628: a yes the home took back did not run out", !s.ranOut(Long.MAX_VALUE));
        java.util.List<String> had = java.util.Arrays.asList("sa.urtv.home.lang", "sa.urtv.home.extras"), has = java.util.Arrays.asList("sa.urtv.home.lang", "sa.urtv.home.trust");
        ok("R-632: only a home whose own list lacks the question's provider is an older one; nothing read is not", TrustLease.older(had, "sa.urtv.home.trust") && !TrustLease.older(has, "sa.urtv.home.trust")
            && !TrustLease.older(null, "sa.urtv.home.trust") && !TrustLease.older(new java.util.ArrayList<String>(), "sa.urtv.home.trust"));
        ok("add-on: a no is a no at once", d.answer(d.ask(), true, false, false, 2) && !d.filter(2) && d.left(2) == 0);
    }
}
