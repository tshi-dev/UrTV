package sa.urtv.home;

public final class BlindRun {
    static int bad;
    static void t(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }

    public static void main(String[] a) {
        t("believed off, the TV on: blind", BlindRule.blind(true, true, false, true));
        t("believed on: never", !BlindRule.blind(false, true, false, true));
        t("the display is really off, or nobody is there: not blind", !BlindRule.blind(true, true, true, true) && !BlindRule.blind(true, true, false, false));
        t("a window that is gone: not blind", !BlindRule.blind(true, false, false, true));
        t("both looks agree, in front, never done: made new", BlindRule.anew(true, true, true, 5000, 0));
        t("one look alone, or not in front: left alone", !BlindRule.anew(true, false, true, 5000, 0) && !BlindRule.anew(false, true, true, 5000, 0) && !BlindRule.anew(true, true, false, 5000, 0));
        t("not again within a minute, and again after it", !BlindRule.anew(true, true, true, 64_999, 5000) && BlindRule.anew(true, true, true, 65_000, 5000));
        System.out.println(bad == 0 ? "ALL PASS" : "BAD " + bad);
    }
}
