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
        for (int dom : new int[] {1, 5, 10, 25, 27, 28, 29, 30, 31}) for (LocalDate t = LocalDate.of(2026, 1, 1); t.getYear() < 2029; t = t.plusDays(1)) {
            LocalDate[] q = CountdownPlan.pay(t, dom);
            System.out.println("pay\t" + dom + "\t" + t + "\t" + q[0] + "\t" + q[1] + "\t" + CountdownPlan.done(q[0], t, q[1]));
        }
        for (int n : new int[] {0, 1, 15, 30, 31, 200}) System.out.println("line\t" + n + "\t" + CountdownPlan.done(null, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 24).plusDays(n)));
        for (String f : new String[] {"cd=&cdname=&cdmore=salary,citizen,school&panel=x", "cdmore=salary-25", "cd=school&cdmore=", "cd=school", "cdmore=salary-0,x", "cdmore=citizen", null})
            System.out.println("more\t" + CountdownPlan.salary(f) + "\t" + CountdownPlan.citizen(f) + "\t" + CountdownPlan.school(f) + "\t" + CountdownPlan.more(CountdownPlan.salary(f), CountdownPlan.citizen(f), CountdownPlan.school(f)));
        for (int n = 0; n <= 230; n++) System.out.println("way\t" + n + "\t" + CountdownPlan.way(n));
        for (String f : new String[] {"city=x&cd=2027-02-09&cdname=%D8%B1%D8%AD%D9%84%D8%AA%D9%8A%20%2B%20a%26b&panel=x", "cd=school&cdname=", "cd=&cdname=", "cd=2027-02-30&cdname=x", "city=x", null})
            System.out.println("kept\t" + CountdownPlan.date(f) + "\t" + CountdownPlan.name(f));
    }
}
