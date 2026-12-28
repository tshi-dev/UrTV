package sa.urtv.home;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/** tests/khatma_days_test.py: each argument is a day; prints it, the end of the month and the end of Ramadan (Java's own Umm al-Qura; "none": a TV that has no Hijri calendar) */
public class KhatmaDaysRun {
    public static void main(String[] a) {
        for (String s : a) {
            LocalDate d = LocalDate.parse(s);
            System.out.println(s + "\t" + KhatmaDays.month(d) + "\t" + KhatmaDays.ramadan(d, x -> HijrahDate.from(x).get(ChronoField.MONTH_OF_YEAR)) + "\t" + KhatmaDays.ramadan(d, x -> 0));
        }
    }
}
