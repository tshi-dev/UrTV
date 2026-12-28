package sa.urtv.home;

/** LiteOffer's rule on a fake clock (tests/lite_offer_test.py) */
public class LiteOfferRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    public static void main(String[] a) {
        long t = 1_800_000_000_000L, day = 86_400_000L;
        check("R-1246 weak parts and its own signs together: little memory or few cores, a slow processor, or OpenGL ES 2.0 only",
            LiteOffer.weak(true, false, 0x30002, true) && LiteOffer.weak(false, true, 0x30002, true) && LiteOffer.weak(false, false, 0x20000, true));
        check("R-1246 a TV that runs well is never asked, whatever its parts; nor a strong one with signs", !LiteOffer.weak(true, true, 0x20000, false) && !LiteOffer.weak(true, false, 0x30002, false)
            && !LiteOffer.weak(false, false, 0x30002, true) && !LiteOffer.weak(false, false, 0, true) && !LiteOffer.weak(false, false, 0, false));
        check("due on «تلقائي» on a weak TV, never shown", LiteOffer.due("auto", false, true, false, 0, 0, t));
        check("never where the person chose, where it is on already, or on a TV that is not weak",
            !LiteOffer.due("on", false, true, false, 0, 0, t) && !LiteOffer.due("off", false, true, false, 0, 0, t) && !LiteOffer.due("auto", true, true, false, 0, 0, t) && !LiteOffer.due("auto", false, false, false, 0, 0, t));
        check("never after an answer, whatever the count", !LiteOffer.due("auto", false, true, true, 0, 0, t) && !LiteOffer.due("auto", false, true, true, 1, t - 99 * day, t));
        check("the second time only 3 days after the first", !LiteOffer.due("auto", false, true, false, 1, t - 2 * day, t) && LiteOffer.due("auto", false, true, false, 1, t - 3 * day, t));
        check("twice ever: never a third, also with a clock that went back", !LiteOffer.due("auto", false, true, false, 2, t - 900 * day, t) && !LiteOffer.due("auto", false, true, false, 2, t + day, t) && LiteOffer.due("auto", false, true, false, 1, t + day, t));
        int[] shown = {0}; long at = 0; for (long n = t; n < t + 400 * day; n += day / 4) if (LiteOffer.due("auto", false, true, false, shown[0], at, n)) { shown[0]++; at = n; }
        check("a year of returns four times a day without an answer: shown " + shown[0] + " times", shown[0] == 2);
        check("light mode: on = light; auto and off never by themselves (the memory cuts stay); auto where it was on before the update stays light",
            Ram.liteTier(Ram.NORMAL, "on", false) == Ram.LOW && Ram.liteTier(Ram.LOW, "auto", false) == Ram.MID && Ram.liteTier(Ram.LOW, "off", true) == Ram.MID && Ram.liteTier(Ram.LOW, "auto", true) == Ram.LOW
            && Ram.liteTier(Ram.NORMAL, "auto", true) == Ram.NORMAL && Ram.liteTier(Ram.MID, "auto", false) == Ram.MID);
        System.exit(bad == 0 ? 0 : 1);
    }
}
