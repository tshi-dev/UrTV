package sa.urtv.home;

/** tests/overlay_offer_test.py: the one-time offer of the add-on's «فوق تطبيق آخر» (OverlayOfferRule) on a plain JVM. */
public class OverlayOfferRun {
    static int failed = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }

    public static void main(String[] a) {
        check("due: alert on, over other apps, add-on cannot draw", OverlayOfferRule.due(true, true, false, false, false, 0));
        check("not due: the add-on can draw", !OverlayOfferRule.due(true, true, true, false, false, 0));
        check("not due: «فوق تطبيق آخر» is off", !OverlayOfferRule.due(true, false, false, false, false, 0));
        check("not due: the kick-off alert is off", !OverlayOfferRule.due(false, true, false, false, false, 0));
        check("not due: kids mode", !OverlayOfferRule.due(true, true, false, true, false, 0));
        check("not due: a setup is running", !OverlayOfferRule.due(true, true, false, false, true, 0));
        check("not due: already shown for this version", !OverlayOfferRule.due(true, true, false, false, false, OverlayOfferRule.VERSION));
        check("due again for a later version", OverlayOfferRule.due(true, true, false, false, false, OverlayOfferRule.VERSION - 1));
        // R-564 (report 843): the remote's Settings key inside other apps needs the add-on: told once
        check("key: due on Android 9+, the add-on missing or off, no stock home", OverlayOfferRule.keyDue(28, false, false, false, false, 0));
        check("key: not due below Android 9 (the add-on never catches a key there)", !OverlayOfferRule.keyDue(27, false, false, false, false, 0));
        check("key: not due when the add-on runs", !OverlayOfferRule.keyDue(34, true, false, false, false, 0));
        check("key: not due with a stock home on (it answers the key itself)", !OverlayOfferRule.keyDue(34, false, true, false, false, 0));
        check("key: not due in kids mode", !OverlayOfferRule.keyDue(34, false, false, true, false, 0));
        check("key: not due while a setup runs", !OverlayOfferRule.keyDue(34, false, false, false, true, 0));
        check("key: once: not due after it was shown", !OverlayOfferRule.keyDue(34, false, false, false, false, OverlayOfferRule.KEY_VERSION));
        check("key: its flag is not the overlay offer's", !OverlayOfferRule.KEY_KEY.equals(OverlayOfferRule.KEY));
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }
}
