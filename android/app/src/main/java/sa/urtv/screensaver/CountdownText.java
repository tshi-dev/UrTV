package sa.urtv.screensaver;

/**
 * The countdown's row in the settings: «رحلة (٣١ ديسمبر ٢٠٢٦)». The date has its Arabic month name and the name comes first, with no
 * «·» beside a digit (the TV's system font draws it as a zero). No Android in here, so tests/countdown_text_test.py runs it.
 */
final class CountdownText {
    static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    private CountdownText() { }

    /** @param date "2026-12-31" (anything else is shown as it is, in Arabic digits) */
    static String label(String date, String name) {
        String shown = date;
        if (date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            int month = Integer.parseInt(date.substring(5, 7)), day = Integer.parseInt(date.substring(8, 10));
            if (month >= 1 && month <= 12) shown = day + " " + MONTHS[month - 1] + " " + date.substring(0, 4);
        }
        shown = digits(shown);
        return name.isEmpty() ? shown : name + " (" + shown + ")";
    }

    /** the days that come every month and the school break, beside the own date (#cdmore=): their keys in the order they are kept */
    private static final String[] MORE = {"salary", "citizen", "school"};
    /** the salary's own day of the month; «حساب المواطن» is on the 10th. The page moves both off a Friday or a Saturday */
    static final int SALARY = 27, CITIZEN = 10;

    /** «salary-25,citizen,school» as it is kept: each once, in one order, the usual salary day without its number; null: not such a list */
    static String more(String v) {
        if (v == null) return null;
        String[] got = new String[MORE.length];
        for (String k : v.split(",")) {
            if (k.isEmpty()) continue;
            int cut = k.indexOf('-'), at = java.util.Arrays.asList(MORE).indexOf(cut < 0 ? k : k.substring(0, cut));
            if (at < 0 || got[at] != null || cut >= 0 && (at != 0 || !k.substring(cut + 1).matches("[1-9]|[12][0-9]|3[01]"))) return null;
            got[at] = k.equals("salary-" + SALARY) ? "salary" : k;
        }
        StringBuilder b = new StringBuilder();
        for (String k : got) if (k != null) b.append(b.length() > 0 ? "," : "").append(k);
        return b.toString();
    }

    /** the salary's day in that list; 0: not in it */
    static int salary(String more) {
        for (String k : more.split(",")) if (k.startsWith("salary")) return k.length() > 7 ? Integer.parseInt(k.substring(7)) : SALARY;
        return 0;
    }

    static boolean has(String more, String key) { return java.util.Arrays.asList(more.split(",")).contains(key); }

    static String digits(String s) {
        return DigitsText.convert(s, false);
    }
}
