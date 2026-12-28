package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 4.5 «صباح المدرسة»: the minutes before the house leaves on a school day. When the page is up and what it counts, which days have no school, the word of the day and the one useful word
 * about the weather. Everything is asked with the day and the minute given in, so tests/SchoolRuleRun.java runs it: no clock, no file and no Android in here. The home's page (SchoolHome)
 * and the screensaver's (src/school.js, through SchoolNow) both ask {@link #now}; there is no second copy of it. A day is an epoch day, a minute is the city's minute of the day.
 */
final class SchoolRule {
    private SchoolRule() { }

    /** the page comes this long before the time the house leaves, and «يلا نطلع» stays this long after it */
    static final int BEFORE = 45, AFTER = 5;
    /** the times that can be chosen, in steps */
    static final int EARLIEST = 5 * 60, LATEST = 13 * 60, STEP = 5, USUAL = 6 * 60 + 30;
    /** no second time; the same time in Ramadan */
    static final int NONE = -1;
    /** Sunday to Thursday, a bit each from Sunday */
    static final int WEEK = 0b0011111;
    /** what is written for one day at the most */
    static final int LONG = 36;

    /** what the family chose */
    static final class Plan {
        boolean on;
        /** the time the house leaves, the second one of a house that has two (NONE), and the first one in Ramadan (NONE: the same) */
        int first = USUAL, second = NONE, ramadan = NONE;
        /** the days that have school */
        int days = WEEK;
        /** what is written for each day, from Sunday */
        String[] words = {"", "", "", "", "", "", ""};
        /** days without school by one press, as epoch days */
        long[] free = {};
        /** the day the page was put away on, and up to which time of leaving */
        long shutDay;
        int shutTo = NONE;
    }

    /** 0 Sunday to 6 Saturday */
    static int weekday(long day) { return (int) Math.floorMod(day + 4, 7L); }

    static int time(int minute) { return minute < EARLIEST || minute > LATEST ? USUAL : minute; }

    /** the times of that day, the earlier one first; the second keeps its distance from the first in Ramadan too */
    static int[] times(Plan p, boolean ramadan) {
        int a = ramadan && p.ramadan != NONE ? p.ramadan : p.first;
        if (p.second == NONE || p.second == p.first) return new int[] {a};
        int b = Math.max(EARLIEST, Math.min(23 * 60 + 54, a + p.second - p.first));   // the same calendar day, its «يلا نطلع» too, and never in the night
        return new int[] {Math.min(a, b), Math.max(a, b)};
    }

    // ---------------------------------------------------------------- which days

    static final int SCHOOL = 0, NOT_THIS_DAY = 1, PRESSED = 2, BREAK = 3, EID = 4, NATIONAL = 5, FOUNDING = 6;

    /**
     * Why there is no school on this day, or SCHOOL. {@code hijri} is the house's own date (EidRule.house), so an Eid moves with what the family said; {@code breaks} are the ministry's
     * ({from, to}, both without school), or null when they never came: then the Eids and the two national days are what is known.
     */
    static int day(Plan p, long day, int[] hijri, long[][] breaks) {
        if ((p.days >> weekday(day) & 1) == 0) return NOT_THIS_DAY;
        for (long f : p.free) if (f == day) return PRESSED;
        if (breaks != null) for (long[] b : breaks) if (day >= b[0] && day <= b[1]) return BREAK;
        if (hijri[1] == EidRule.FITR && hijri[2] <= 3 || hijri[1] == EidRule.ADHA && hijri[2] >= 9 && hijri[2] <= 13) return EID;
        int[] d = civil(day);
        return d[1] == 9 && d[2] == 23 ? NATIONAL : d[1] == 2 && d[2] == 22 ? FOUNDING : SCHOOL;
    }

    /** the last day of school before a break of the ministry's: the next day of their week that is not free by itself is the break's */
    static boolean last(Plan p, long day, long[][] breaks) {
        if (breaks == null) return false;
        for (long d = day + 1; d <= day + 7; d++) {
            if ((p.days >> weekday(d) & 1) == 0) continue;
            for (long[] b : breaks) if (d >= b[0] && d <= b[1]) return day < b[0];
            return false;
        }
        return false;
    }

    /** the breaks of the kept file (urtv-data calendar/sa-school.json, MiniJson's); one that is not a date, ends before it begins or is longer than a summer is left out */
    static long[][] breaks(Object file) {
        Object all = file instanceof Map ? ((Map<?, ?>) file).get("breaks") : null;
        List<long[]> out = new ArrayList<>();
        if (all instanceof List) for (Object o : (List<?>) all) {
            if (!(o instanceof Map) || out.size() >= 60) continue;
            long from = date(((Map<?, ?>) o).get("from")), to = date(((Map<?, ?>) o).get("to"));
            if (from > 0 && to >= from && to - from <= 120) out.add(new long[] {from, to});
        }
        return out.toArray(new long[0][]);
    }

    /** "2027-02-26" as an epoch day; 0: it is no such day */
    static long date(Object v) {
        if (!(v instanceof String) || !((String) v).matches("20[0-9]{2}-[01][0-9]-[0-3][0-9]")) return 0;
        try { return java.time.LocalDate.parse((String) v).toEpochDay(); } catch (java.time.DateTimeException e) { return 0; }
    }

    static int[] civil(long day) { java.time.LocalDate d = java.time.LocalDate.ofEpochDay(day); return new int[] {d.getYear(), d.getMonthValue(), d.getDayOfMonth()}; }

    // ---------------------------------------------------------------- what is up now

    static final class Now {
        /** the minutes until they leave, a started one whole; 0: «يلا نطلع» */
        final int left;
        /** the time they leave, which closes with this page */
        final int leave;
        Now(int left, int leave) { this.left = left; this.leave = leave; }
    }

    /** what the page says at this minute of a day that has school (the day was asked with {@link #day}); null: no page */
    static Now now(Plan p, long day, int minute, boolean ramadan) {
        if (!p.on) return null;
        for (int t : times(p, ramadan)) {
            if (minute >= t + AFTER || p.shutDay == day && t <= p.shutTo) continue;
            return minute < t - BEFORE ? null : new Now(Math.max(0, t - minute), t);
        }
        return null;
    }

    /** the minutes until something may show today, for who asks from another app: 0 now, {@code most} at the most, so that a change made meanwhile is seen */
    static int wait(Plan p, long day, int minute, boolean ramadan, int most) {
        if (p.on) for (int t : times(p, ramadan)) if (minute < t + AFTER && !(p.shutDay == day && t <= p.shutTo)) return Math.max(0, Math.min(most, t - BEFORE - minute));
        return most;
    }

    /** the whole of that day, as Back closes it */
    static final int ALL_DAY = 24 * 60;

    // ---------------------------------------------------------------- the word of the day

    /** what a hand wrote, as it is kept: one line, no more than it has room for */
    static String clean(String s) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}|<>]", " ").replaceAll("\\s+", " ").trim();
        if (t.codePointCount(0, t.length()) > LONG) t = t.substring(0, t.offsetByCodePoints(0, LONG)).trim();
        return t;
    }

    /** «رياضة، سارة» as {what, whose}: what is before the first comma, and what is after it; «اليوم» typed before it is ours to say */
    static String[] word(String kept) {
        String s = clean(kept);
        int at = -1;
        for (int i = 0; i < s.length() && at < 0; i++) if (s.charAt(i) == ',' || s.charAt(i) == '،') at = i;
        String what = (at < 0 ? s : s.substring(0, at)).trim(), who = at < 0 ? "" : s.substring(at + 1).trim();
        if (what.startsWith("اليوم ")) what = what.substring(6).trim();
        return what.isEmpty() ? new String[] {who, ""} : new String[] {what, who};
    }

    // ---------------------------------------------------------------- the weather's one word

    static final int PLAIN = 0, UMBRELLA = 1, JACKET = 2, WATER = 3;

    /** what to take: an umbrella when it rains now (Open-Meteo's codes of drizzle, rain, showers and thunder), a jacket at 16 degrees or less, water at 32 or more; else only how it is */
    static int take(double temp, int code) {
        if (code >= 51 && code <= 67 || code >= 80 && code <= 82 || code >= 95) return UMBRELLA;
        return temp <= 16 ? JACKET : temp >= 32 ? WATER : PLAIN;
    }

    // ---------------------------------------------------------------- Ramadan

    /** «في رمضان تطلعون في وقت ثاني؟» is asked once a year, from the day before the month, while no other time is kept; {@code asked} is the year it was asked in */
    static boolean asks(Plan p, int[] tomorrow, int asked) { return p.on && tomorrow[1] == IftarPlan.RAMADAN && p.ramadan == NONE && asked != tomorrow[0]; }

    /** the days by one press that are still to come, as they are kept; {@code day} is put in or taken out */
    static long[] free(long[] was, long today, long day, boolean yes) {
        List<Long> l = new ArrayList<>();
        for (long f : was) if (f >= today && f != day && l.size() < 8) l.add(f);
        if (yes) l.add(day);
        long[] out = new long[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }
}
