package sa.urtv.screensaver;

/** For tests/asr_hanafi_test.py (R-1031): the settings' side: every calculation can be chosen by hand, and the Hanafi Asr. */
public final class AsrChoiceRun {
    static int failed;
    static void check(String n, boolean ok, String d) { System.out.println((ok ? "PASS " : "FAIL ") + n + (ok ? "" : "  -> " + d)); if (!ok) failed++; }

    public static void main(String[] a) {
        java.util.Set<String> names = new java.util.HashSet<>(); StringBuilder bad = new StringBuilder();
        for (String c : PrayerMethod.CHOICES) {
            String label = PrayerMethod.label(c, "Asia/Karachi", "PK");
            if (!c.equals(PrayerMethod.parse(c)) || !names.add(label) || label.isEmpty()) bad.append(c).append('=').append(label).append("; ");
            if (!"auto".equals(c) && !PrayerMethod.fragment(c, "PK", "Asia/Karachi").equals("&pm=" + c)) bad.append(c).append(" -> ").append(PrayerMethod.fragment(c, "PK", "Asia/Karachi")).append("; ");
        }
        check("settings: each of the " + PrayerMethod.CHOICES.length + " choices has a name of its own and is sent as chosen, whatever the country", bad.length() == 0 && PrayerMethod.CHOICES.length == 24, bad.toString());
        java.util.Set<Integer> can = new java.util.HashSet<>();
        for (String c : PrayerMethod.CHOICES) if (c.matches("\\d+")) can.add(Integer.parseInt(c));
        can.add(8);   // «الخليج»
        StringBuilder none = new StringBuilder();
        for (Cities.Region r : Cities.REGIONS) if (!can.contains(r.method)) none.append(r.country).append(' ').append(r.method).append("; ");
        for (String z : java.util.TimeZone.getAvailableIDs()) if (z.indexOf('/') > 0 && !can.contains(PrayerMethod.methodId("", z))) none.append(z).append(' ').append(PrayerMethod.methodId("", z)).append("; ");
        check("settings: every country's own calculation can also be chosen by hand in any other country", none.length() == 0, none.toString());
        check("settings: automatic is still the country's own", PrayerMethod.fragment("auto", "SA", "Asia/Riyadh").equals("&pm=4") && PrayerMethod.fragment("auto", "PK", "Asia/Karachi").equals("&pm=1")
                && PrayerMethod.fragment("auto", "BH", "Asia/Bahrain").equals("&pm=8"), "");
        check("settings: the Hanafi Asr is sent only when it is chosen, and never with the Ja'fari", PrayerMethod.asrFragment("hanafi", "auto").equals("&asr=2") && PrayerMethod.asrFragment("hanafi", "1").equals("&asr=2")
                && PrayerMethod.asrFragment("standard", "auto").isEmpty() && PrayerMethod.asrFragment(null, null).isEmpty() && PrayerMethod.asrFragment("hanafi", "jafari").isEmpty(), "");
        System.exit(failed == 0 ? 0 : 1);
    }
}
