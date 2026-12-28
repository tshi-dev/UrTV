package sa.urtv.home;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 4.4 «كنبة»: the one line over the clock: «الثلاثاء ٢٢ ديسمبر، ١٣ رجب ١٤٤٨», in English «Tuesday 22 December, 13 Rajab 1448»; no Hijri when it is off. Digits as they come: MainActivity writes them in the chosen ones. */
final class CouchDate {
    private CouchDate() { }

    /** where no Hijri day is written, or it is not the family's to move */
    static String line(Calendar now, String tz, int shift, boolean levant, boolean noHijri, boolean english) { return line(now, tz, shift, null, levant, noHijri, english); }

    /** {@code moved}: the day as the family's answer to «العيد بكرة؟» has it (Eid.moved), null on every other day */
    static String line(Calendar now, String tz, int shift, int[] moved, boolean levant, boolean noHijri, boolean english) {
        Locale l = english ? Locale.ENGLISH : new Locale("ar");
        SimpleDateFormat day = new SimpleDateFormat("EEEE", l), greg = new SimpleDateFormat("d MMMM", l);
        day.setTimeZone(ZoneFix.zone(tz));
        greg.setTimeZone(ZoneFix.zone(tz));
        String g = greg.format(now.getTime()), out = day.format(now.getTime()) + " " + (english ? g : MonthNames.of(g, levant));
        String h = noHijri ? "" : moved != null ? MonthNames.house(moved, english) : hijri(shift == 0 ? now.getTime() : HijriShift.date(now, shift), tz, english);
        return h.isEmpty() ? out : out + S.sep() + h;
    }

    private static String hijri(Date at, String tz, boolean english) {
        try {
            if (english) {
                android.icu.util.Calendar h = android.icu.util.Calendar.getInstance(ZoneIcu.of(tz), new android.icu.util.ULocale("en@calendar=islamic-umalqura"));
                if (!"islamic-umalqura".equals(h.getType())) return "";
                h.setTime(at);
                int m = h.get(android.icu.util.Calendar.MONTH);
                return m < 0 || m >= MonthNames.HIJRI_EN.length ? "" : h.get(android.icu.util.Calendar.DAY_OF_MONTH) + " " + MonthNames.HIJRI_EN[m] + " " + h.get(android.icu.util.Calendar.YEAR);
            }
            android.icu.text.SimpleDateFormat f = new android.icu.text.SimpleDateFormat("d MMMM y", new android.icu.util.ULocale("ar_SA@calendar=islamic-umalqura"));
            f.setTimeZone(ZoneIcu.of(tz));
            return f.format(at).replaceAll("\\s*هـ\\s*$", "");
        } catch (RuntimeException e) {
            return "";
        }
    }
}
