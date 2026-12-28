package sa.urtv.home;

import java.time.LocalDate;

/** 4.5 «ختمة البيت»: the days a goal can be. No Android in here (tests/khatma_days_test.py runs it). A goal is the word KhatmaRule keeps: m or r, then the day. */
final class KhatmaDays {
    private KhatmaDays() { }

    /** fewer days than this left in the month: «the end of the month» is the next one's (thirty parts in two days is nobody's plan) */
    static final int LEAST = 7;

    /** the Hijri month a day is in, 1 to 12; 0: this TV does not know */
    interface Hijri { int month(LocalDate d); }

    /** the last day of this month, or of the next one when this one is nearly over */
    static String month(LocalDate today) {
        LocalDate end = today.withDayOfMonth(today.lengthOfMonth());
        if (today.until(end, java.time.temporal.ChronoUnit.DAYS) < LEAST) { LocalDate n = today.plusMonths(1); end = n.withDayOfMonth(n.lengthOfMonth()); }
        return "m" + end;
    }

    /** a goal as it was kept, said for this house: «إلى نهاية رمضان» ends with the Ramadan they fasted, whatever the calendar had said when it was chosen */
    static String house(String goal, int shift, long said) {
        if (goal == null || !goal.startsWith("r")) return goal;
        try { return "r" + LocalDate.ofEpochDay(EidRule.lastOfRamadan(LocalDate.parse(goal.substring(1)).toEpochDay(), shift, said)); } catch (java.time.DateTimeException e) { return goal; }
    }

    /** the next part nobody has read yet, from the card's word (KhatmaRule.card), its fifth place; 0 when it says none: no khatma, a finished one, an older settings app */
    static int next(String word) {
        String[] f = word == null ? new String[0] : word.split(";", -1);
        return f.length == 5 && f[4].matches("[1-9]|[12][0-9]|30") ? Integer.parseInt(f[4]) : 0;
    }

    /** the last day of this Ramadan, or of the next one; "" when this TV has no Hijri calendar */
    static String ramadan(LocalDate today, Hijri h) {
        boolean in = false;
        for (int i = 0; i < 420; i++) {
            LocalDate d = today.plusDays(i);
            int m = h.month(d);
            if (m == 0) return "";
            if (in && m != 9) return "r" + d.minusDays(1);
            in = m == 9;
        }
        return "";
    }
}
