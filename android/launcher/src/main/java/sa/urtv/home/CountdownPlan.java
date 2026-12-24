package sa.urtv.home;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * «العدّ التنازلي» set on the TV (CountdownActivity): a day and a month are the next time that date comes, today included; the year is never asked. The settings app keeps it as
 * YYYY-MM-DD with a name («cd» and «cdName», the computer's own command writes the same two). No Android in here (tests/countdown_page_test.py runs it).
 */
final class CountdownPlan {
    private CountdownPlan() { }

    private static final int[] LEN = {31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};

    /** the days that month can have (29 for February: its day comes with the next leap year) */
    static int len(int month) { return LEN[month - 1]; }

    /** the next {@code day}/{@code month} from {@code today} on */
    static LocalDate next(LocalDate today, int day, int month) {
        int d = Math.max(1, Math.min(len(month), day));
        for (int y = today.getYear(); ; y++) {
            if (d == 29 && month == 2 && !java.time.Year.isLeap(y)) continue;
            LocalDate at = LocalDate.of(y, month, d);
            if (!at.isBefore(today)) return at;
        }
    }

    static int days(LocalDate today, LocalDate at) { return (int) ChronoUnit.DAYS.between(today, at); }

    /** the way a number of days is said: 0 today, 1 tomorrow, 2 two days, 3 «أيام» (3 to 10 of a hundred), 4 «يوماً» (the page's qty is the same rule) */
    static int way(int n) { return n <= 2 ? n : n % 100 >= 3 && n % 100 <= 10 ? 3 : 4; }

    /** the person's date in the settings' fragment; null: none, a school break, or not a date */
    static LocalDate date(String fragment) {
        String v = value(fragment, "cd");
        try { return v.matches("\\d{4}-\\d{2}-\\d{2}") ? LocalDate.parse(v) : null; } catch (java.time.DateTimeException e) { return null; }
    }

    static String name(String fragment) {
        try { return java.net.URLDecoder.decode(value(fragment, "cdname").replace("+", "%2B"), "UTF-8").trim(); } catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) { return ""; }
    }

    // ---------------------------------------------------------------- 4.5: the days that come every month (the page's payDay and payNext, the same rule)

    /** the salary's day, and «حساب المواطن»'s */
    static final int SALARY = 27, CITIZEN = 10;

    /** that day of the month as it is paid: a Friday goes to the Thursday before it, a Saturday to the Sunday after it; a month without that day has its last one */
    static LocalDate payDay(YearMonth m, int dom) {
        LocalDate at = m.atDay(Math.max(1, Math.min(m.lengthOfMonth(), dom)));
        return at.getDayOfWeek() == DayOfWeek.FRIDAY ? at.minusDays(1) : at.getDayOfWeek() == DayOfWeek.SATURDAY ? at.plusDays(1) : at;
    }

    /** {the one before, the next one}; today counts as the next */
    static LocalDate[] pay(LocalDate today, int dom) {
        LocalDate was = payDay(YearMonth.from(today).minusMonths(2), dom);
        for (int i = -1; ; i++) {
            LocalDate at = payDay(YearMonth.from(today).plusMonths(i), dom);
            if (!at.isBefore(today)) return new LocalDate[] {was, at};
            was = at;
        }
    }

    /** the thin line: how much of the wait is behind us, 0 to 100; a day with none before it over its last 30 days, further than that no line (-1) */
    static int done(LocalDate was, LocalDate today, LocalDate on) {
        int left = days(today, on);
        if (was != null) return Math.round(100f * days(was, today) / days(was, on));
        return left <= 30 ? Math.round(100f - left * 100f / 30) : -1;
    }

    /** the salary's day in #cdmore=; 0: not asked */
    static int salary(String fragment) {
        for (String k : value(fragment, "cdmore").split(",")) {
            if (k.equals("salary")) return SALARY;
            if (k.matches("salary-([1-9]|[12][0-9]|3[01])")) return Integer.parseInt(k.substring(7));
        }
        return 0;
    }

    static boolean citizen(String fragment) { return has(fragment, "citizen"); }

    /** the next school break, asked beside the own date or (as it was before) in its place */
    static boolean school(String fragment) { return "school".equals(value(fragment, "cd")) || has(fragment, "school"); }

    private static boolean has(String fragment, String key) { return java.util.Arrays.asList(value(fragment, "cdmore").split(",")).contains(key); }

    /** what the settings app keeps (its CountdownText.more reads it) */
    static String more(int salary, boolean citizen, boolean school) {
        String s = (salary > 0 ? ",salary" + (salary == SALARY ? "" : "-" + salary) : "") + (citizen ? ",citizen" : "") + (school ? ",school" : "");
        return s.isEmpty() ? "none" : s.substring(1);
    }

    private static String value(String fragment, String key) {
        if (fragment != null) for (String p : fragment.split("&")) if (p.startsWith(key + "=")) return p.substring(key.length() + 1);
        return "";
    }
}
