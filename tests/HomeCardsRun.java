package sa.urtv.home;

/** R-1826 and R-1827 without Android: when the update's card may stand up again, how long it was in view, and which key is too early to be an answer. tests/home_cards_test.py runs it */
public final class HomeCardsRun {
    private static int failed;
    private static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }

    public static void main(String[] a) {
        long h = 3600_000L, d = 24 * h, at = 10 * d;
        check("R-1826 the card never stood: it may stand up", UpdateNoticeRule.mayStand(305, 0, 0, -1, at));
        check("R-1826 it stands: Home and every other look at the bar leave it", UpdateNoticeRule.mayStand(305, 305, at, 305, at + 1) && UpdateNoticeRule.cardDue(1, 305, 0, 0, 305, at + 1));
        check("R-1826 passed by: not again within the hour, then again", !UpdateNoticeRule.mayStand(305, 305, at, -1, at + 1) && !UpdateNoticeRule.mayStand(305, 305, at, -1, at + h - 1) && UpdateNoticeRule.mayStand(305, 305, at, -1, at + h));
        check("R-1826 passed by is not used up: the 3 days do not start", UpdateNoticeRule.cardDue(1, 305, 0, 0, -1, at + h));
        check("R-1826 a newer build does not wait the hour; a clock gone back counts as old", UpdateNoticeRule.mayStand(306, 305, at, -1, at + 1) && UpdateNoticeRule.mayStand(305, 305, at, -1, at - 1));
        HomeNudgeRule.Read r = new HomeNudgeRule.Read();
        r.look(true, 1000); r.look(false, 5000);
        check("R-1826 the look at it stops while a dialog or another screen is over it", r.soFar(90_000) == 4000);
        r.look(true, 100_000);
        check("R-1826 and goes on after it", r.soFar(106_000) == UpdateNoticeRule.SEEN_MS && r.soFar(105_999) < UpdateNoticeRule.SEEN_MS);
        check("R-1827 pressed before the question, or in its first half second: no answer", FreshAsk.early(900, 1100, 1000) && FreshAsk.early(1499, 1600, 1000));
        check("R-1827 held from before it: its repeats and its release a long time later are no answer either", FreshAsk.early(900, 9000, 1000));
        check("R-1827 half a second later it is one", !FreshAsk.early(1500, 1500, 1000));
        check("R-1827 not drawn yet: nothing answers it; a key without its time counts from now", FreshAsk.early(5000, 5000, 0) && FreshAsk.early(0, 1200, 1000) && !FreshAsk.early(0, 1500, 1000));
        check("R-1827 the keys that press: OK, Enter, the number pad's, a gamepad's A; no arrow, no Back", FreshAsk.ok(23) && FreshAsk.ok(66) && FreshAsk.ok(160) && FreshAsk.ok(96) && !FreshAsk.ok(4) && !FreshAsk.ok(19) && !FreshAsk.ok(21));
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
