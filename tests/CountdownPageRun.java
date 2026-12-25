package sa.urtv.home;

import java.time.LocalDate;

/** «العدّ التنازلي» set on the TV: CountdownPlan, as tests/countdown_page_test.py reads it */
public final class CountdownPageRun {
    public static void main(String[] a) {
        for (String t : new String[] {"2026-12-23", "2027-12-31", "2028-02-29", "2027-03-01"}) {
            LocalDate today = LocalDate.parse(t);
            for (int m = 1; m <= 12; m++) for (int d = 1; d <= 31; d++) {
                LocalDate at = CountdownPlan.next(today, d, m);
                System.out.println("next\t" + t + "\t" + d + "\t" + m + "\t" + at + "\t" + CountdownPlan.days(today, at));
            }
        }
        for (int n = 0; n <= 230; n++) System.out.println("way\t" + n + "\t" + CountdownPlan.way(n));
        for (String f : new String[] {"city=x&cd=2027-02-09&cdname=%D8%B1%D8%AD%D9%84%D8%AA%D9%8A%20%2B%20a%26b&panel=x", "cd=school&cdname=", "cd=&cdname=", "cd=2027-02-30&cdname=x", "city=x", null})
            System.out.println("kept\t" + CountdownPlan.date(f) + "\t" + CountdownPlan.name(f));
    }
}
