package sa.urtv.home;

/**
 * Where the two ads may be shown (docs/ADS.md), with no Android in it (tests/ads_test.py runs it): never in kids mode, never where the family lock closes what
 * they stand in. A lock opened with the PIN is still a lock: the ad stays away.
 */
final class AdRule {
    private AdRule() { }

    /** Zadhm's ad in this release: false leaves out its banner, its line in the settings and its page. (Takka's switch is in the screensaver app: AdGate.TAKKA.) */
    static final boolean ZADHM = true;

    private static boolean locked(ParentalPolicy.State s, String target) { return s.pinSet && s.locked.contains(target); }

    /** the games list: it is inside «تلفزيونك», which «قفل الإعدادات» closes, in the screensaver app */
    static boolean games(ParentalPolicy.State s) { return !s.kids && !locked(s, ParentalPolicy.OWN_SETTINGS) && !locked(s, "sa.urtv.screensaver"); }

    /** `listening`: this build has «تلاوة» at all */
    static boolean zadhm(ParentalPolicy.State s, boolean listening) { return ZADHM && listening && !s.kids && !locked(s, ParentalPolicy.LISTEN); }

    /** its line at the top of the settings: not with «الوضع البسيط» on (the ads in the games list and in «تلاوة» stay) */
    static boolean line(ParentalPolicy.State s, boolean listening, boolean clean) { return zadhm(s, listening) && !clean; }
}
