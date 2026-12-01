package sa.urtv.home.tilawah;

import java.util.Calendar;

/**
 * The Hijri month by the tabular (arithmetic) Islamic calendar, in the city's day. PrayerTimes uses it when the Umm al-Qura calendar is not there
 * (the page does the same, tabularHijriMonth): it can be a day off Umm al-Qura at a month's turn, never a month, so Ramadan is still Ramadan.
 * No Android in here: tests/HijriTabularRun.java runs it on a plain JVM.
 */
final class HijriTabular {
    private HijriTabular() { }

    /** 1..12, 0 only when the zone cannot be read. The caller gives the zone through ZoneFix (Morocco's and the other fixed cases), never the native one. */
    static int month(long millis, java.util.TimeZone zone) {
        int y, mo, d;
        try {
            Calendar c = Calendar.getInstance(zone);
            c.setTimeInMillis(millis);
            y = c.get(Calendar.YEAR); mo = c.get(Calendar.MONTH) + 1; d = c.get(Calendar.DAY_OF_MONTH);
        } catch (RuntimeException e) { return 0; }
        int a = (14 - mo) / 12;
        y = y + 4800 - a; mo = mo + 12 * a - 3;
        long jd = d + (153 * mo + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045;
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        return (int) ((24 * l) / 709);
    }
}
