package sa.urtv.home;

import java.time.LocalDate;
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

    private static String value(String fragment, String key) {
        if (fragment != null) for (String p : fragment.split("&")) if (p.startsWith(key + "=")) return p.substring(key.length() + 1);
        return "";
    }
}
