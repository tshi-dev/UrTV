package sa.urtv.home;

/** tests/extras_test.py runs this: the add-on's file follows the TV's update channel (the updater's rule), report 837. One line per case. */
public final class ExtrasChannelRun {
    static int bad;
    static void check(String name, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + name); if (!ok) bad++; }

    public static void main(String[] a) {
        String rel = "https://github.com/tshi-dev/UrTV/releases/download/";
        check("stable (latest): apk-latest's file, as before", ExtrasWords.urlFor("latest").equals(rel + "apk-latest/urtv-extras.apk") && ExtrasWords.urlFor("latest").equals(ExtrasWords.URL));
        check("«النسخ التجريبية» (beta): apk-beta's file, not apk-latest's (a 404 before 4.4)", ExtrasWords.urlFor("beta").equals(rel + "apk-beta/urtv-extras.apk"));
        check("the test channel (next): apk-next's file", ExtrasWords.urlFor("next").equals(rel + "apk-next/urtv-extras.apk"));
        check("an unknown or missing channel: stable", ExtrasWords.urlFor("???").equals(ExtrasWords.URL) && ExtrasWords.urlFor(null).equals(ExtrasWords.URL));
        boolean same = true;
        for (String c : new String[] {"latest", "beta", "next", "???", null}) same &= ExtrasWords.urlFor(c).equals(sa.urtv.home.phone.UpdateRules.baseFor(c) + "urtv-extras.apk");
        check("the same rule as the updater's (UpdateRules.baseFor) for every channel word", same);
        System.out.println(bad == 0 ? "ALL PASS" : "SOME FAILED");
    }
}
