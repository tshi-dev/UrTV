package sa.urtv.home;

/**
 * 4.5 «رمضان في البيت»: when the iftar's screen is up, what it counts and says, and when the cannon sounds. The times are the ones the prayer card and the adhan
 * use, the day is the Hijri one of the whole house (EidRule.house: Umm al-Qura, «فرق التاريخ الهجري» and the family's answer to «العيد بكرة؟»); nothing is worked out a second way here. The screensaver's
 * page has the same rule (template.html iftarPhase), both run on tests/iftar_cases.tsv. The settings come in the settings' fragment and only with a city the person
 * chose: no word there, no screen and no cannon. No Android in here (tests/IftarPlanRun.java runs it).
 */
public final class IftarPlan {
    private IftarPlan() { }

    /** nothing; before Maghrib; its last minute; after it, one calm line; before Fajr */
    static final int OFF = 0, IFTAR = 1, LAST = 2, AFTER = 3, SUHOOR = 4;

    static final int RAMADAN = 9;
    private static final int MAGHRIB = 4;   // PrayerTimes' number
    /** the minutes offered in the settings (0: off) */
    static final int[] LEADS = {0, 5, 10, 15, 20, 30}, SUHOORS = {0, 15, 30, 45, 60};
    private static final long MINUTE = 60_000L;
    /** «تقبّل الله» stays until the Maghrib iqama (AdhanBarText.IQAMA), then the TV is as it was */
    static final long AFTER_MS = 10 * MINUTE;
    /** the cannon's own time before the adhan starts (res/raw/iftar_cannon.ogg is 2.5 s, its end is silence); by the clock, never by the sound's player */
    public static final long CANNON_MS = 2300;
    /** an alarm this far from its minute has no cannon (the adhan is judged by AdhanLate) */
    static final long CANNON_LATE_MS = MINUTE;
    /** a clock before this day was never set (a TV without a battery starts in 1970 or in its factory's year) */
    static final long CLOCK_FLOOR = 1_796_083_200_000L;   // 1 Dec 2026

    // ---------------------------------------------------------------- the settings' words

    static int lead(String fragment) { return offered(value(fragment, "iftar"), LEADS); }

    static int suhoor(String fragment) { return offered(value(fragment, "suhoor"), SUHOORS); }

    public static boolean cannonOn(String fragment) { return "1".equals(value(fragment, "cannon")); }

    /** the settings app found the TV's clock far from the network's (its ClockCheck, the word the screensaver's page goes by too): a day and a countdown read off it would be wrong */
    static boolean clockOff(String fragment) { return "1".equals(value(fragment, "clockoff")); }

    /** the mosque's time as the person typed it, "HH:mm"; "" for «بعد العشاء» */
    static String taraweeh(String fragment) { String v = value(fragment, "taraweeh"); return clock(v) ? v : ""; }

    static boolean clock(String v) { return v != null && v.matches("([01][0-9]|2[0-3]):[0-5][0-9]"); }

    private static int offered(String v, int[] all) {
        for (int n : all) if (String.valueOf(n).equals(v)) return n;
        return 0;
    }

    private static String value(String fragment, String key) {
        if (fragment != null) for (String p : fragment.split("&")) if (p.startsWith(key + "=")) return p.substring(key.length() + 1);
        return "";
    }

    // ---------------------------------------------------------------- the time

    /**
     * What is up at {@code now}. fajr, maghrib: today's, in millis; month: today's Hijri month; lead, suhoor: minutes, 0 off. The night before day 1 is still Shaaban
     * (the app's Hijri day turns at midnight), so it has no iftar; the last evening is still Ramadan, 29 or 30.
     */
    static int phase(long now, long fajr, long maghrib, int month, int lead, int suhoor) {
        if (month != RAMADAN || now < CLOCK_FLOOR || fajr <= 0 || maghrib <= fajr) return OFF;
        if (suhoor > 0 && now >= fajr - suhoor * MINUTE && now < fajr) return SUHOOR;
        if (lead <= 0 || now < maghrib - lead * MINUTE || now >= maghrib + AFTER_MS) return OFF;
        return now >= maghrib ? AFTER : left(now, maghrib) < 60 ? LAST : IFTAR;
    }

    /** the seconds left, a started one whole: 0 comes at the adhan's own second, never before it */
    static int left(long now, long to) { return (int) Math.max(0, (to - now + 999) / 1000); }

    /** «04:12», in the last minute the seconds alone */
    static String digits(int left, boolean last) { return last ? String.valueOf(left) : two(left / 60) + ":" + two(left % 60); }

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    /** the millis to the next change of the digits */
    static long nextSecond(long now, long to) { long ms = Math.floorMod(to - now, 1000L); return ms == 0 ? 1000 : ms; }

    /** one evening (or one night's end) by the city's date: what Back closed, and what the cannon sounded for */
    public static String key(String date, boolean suhoor) { return date + (suhoor ? "s" : ""); }

    static boolean validKey(String k) { return k != null && k.matches("20[0-9]{2}-[01][0-9]-[0-3][0-9]s?"); }

    /** what the day that was read is kept under: this minute. The prayer times of a day may still change in it (the source's own come later than ours, a person moves a prayer), and the adhan moves with them: so does the countdown */
    static String kept(long now, String zone, long said, String fragment) { return now / MINUTE + "|" + zone + "|" + said + "|" + fragment; }

    // ---------------------------------------------------------------- the boxes

    /** no taraweeh and no imsak are said on the last evening of the month, the calendar's or the one the family said: «العشاء» and «الفجر» are true whatever the moon says */
    static boolean lastEvening(int tomorrowsMonth) { return tomorrowsMonth != RAMADAN; }

    /** the day's part of the Quran: day 12 is part 12, day 30 is part 30 */
    static int juz(int hijriDay) { return Math.max(1, Math.min(30, hijriDay)); }

    /** the surah each of the 30 parts begins in (the Madinah mushaf's division), for the listening page, which goes by surahs */
    private static final int[] JUZ_SURAH = {1, 2, 2, 3, 4, 4, 5, 6, 7, 8, 9, 11, 12, 15, 17, 18, 21, 23, 25, 27, 29, 33, 36, 39, 41, 46, 51, 58, 67, 78};

    static int surahOf(int juz) { return JUZ_SURAH[juz(juz) - 1]; }

    // ---------------------------------------------------------------- the cannon

    /**
     * It sounds just before an adhan that does sound (plays: the adhan's own answer after the night's quiet, «بدون صوت», the adhan's switch and «شاشة التوقف فقط»), so where the
     * person chose silence it is silent. Once an evening: {@code last} is the evening it sounded for, kept before it sounds, so a restart, a clock put back or a second
     * alarm has none.
     */
    public static boolean cannon(boolean on, boolean plays, int prayer, int month, long due, long now, String evening, String last) {
        return on && plays && prayer == MAGHRIB && month == RAMADAN && now >= CLOCK_FLOOR && due > 0 && Math.abs(now - due) <= CANNON_LATE_MS
                && validKey(evening) && !evening.equals(last);
    }
}
