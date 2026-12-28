package sa.urtv.screensaver;

/**
 * 4.5 «رمضان في البيت»: the four settings of the iftar's countdown and how they are told to the pages and the home (the home reads them in IftarPlan). Only with a city the person
 * chose: no word means no screen and no cannon, never a guess. No Android in here (tests/IftarSettingRun.java).
 */
final class IftarSetting {
    private IftarSetting() { }

    /** what saver.sh, the home's page (phone_set) and the backup call them */
    static final String[] KEYS = {"iftar", "cannon", "suhoor", "taraweeh"};
    /** minutes before Maghrib (0: off), and before the imsak */
    static final int[] LEADS = {0, 5, 10, 15, 20, 30}, SUHOORS = {0, 15, 30, 45, 60};
    static final int LEAD = 0;   // off until the person turns it on (the owner: no new thing by itself)

    /** the kept number when it is one that is offered, else {@code def} */
    static int kept(int v, int[] all, int def) { for (int n : all) if (n == v) return n; return def; }

    /** "off" or one of the numbers, else -1 */
    static int number(String v, int[] all) {
        if ("off".equals(v)) return 0;
        for (int n : all) if (n > 0 && String.valueOf(n).equals(v)) return n;
        return -1;
    }

    /** the mosque's time «HH:mm», or "isha" (after Isha, as it was): "" ; null for anything else */
    static String taraweeh(String v) { return "isha".equals(v) ? "" : v != null && v.matches("([01][0-9]|2[0-3]):[0-5][0-9]") ? v : null; }

    static String fragment(boolean cityChosen, int lead, boolean cannon, int suhoor, String taraweeh) {
        if (!cityChosen) return "";
        String t = taraweeh(taraweeh);
        return (lead > 0 ? "&iftar=" + lead : "") + (cannon ? "&cannon=1" : "") + (suhoor > 0 ? "&suhoor=" + suhoor : "") + (t == null || t.isEmpty() ? "" : "&taraweeh=" + t);
    }

    /** a wrong word's answer, or null */
    static String wrong(String iftar, String cannon, String suhoor, String taraweeh) {
        if (iftar != null && number(iftar, LEADS) < 0) return "error: iftar is one of off 5 10 15 20 30";
        if (cannon != null && !"on".equals(cannon) && !"off".equals(cannon)) return "error: cannon is one of on off";
        if (suhoor != null && number(suhoor, SUHOORS) < 0) return "error: suhoor is one of off 15 30 45 60";
        if (taraweeh != null && taraweeh(taraweeh) == null) return "error: taraweeh is isha or a time like 20:15";
        return null;
    }
}
