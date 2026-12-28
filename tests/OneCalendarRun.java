package sa.urtv.home;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Scanner;

/**
 * tests/one_calendar_test.py: a line in is «day, correction, their answer, a kept goal» (epoch days; the goal as yyyy-MM-dd). Out: the house's date, what is up five minutes before Maghrib
 * and five after midnight's suhoor, whether the evening says التراويح, the part of the day, the cannon, the day the khatma's goal ends, and whether the date line is not the calendar's own.
 */
public class OneCalendarRun {
    public static void main(String[] a) {
        Scanner in = new Scanner(System.in, "UTF-8");
        StringBuilder out = new StringBuilder();
        while (in.hasNextLine()) {
            String[] f = in.nextLine().split("\t");
            long day = Long.parseLong(f[0]), said = Long.parseLong(f[2]);
            int shift = Integer.parseInt(f[1]);
            int[] h = EidRule.house(day, shift, said), next = EidRule.house(day + 1, shift, said);   // as RamadanDay.of reads them (Eid.house)
            long midnight = day * 86_400_000L, fajr = midnight + 5 * 3600_000L, maghrib = midnight + 18 * 3600_000L;
            int evening = IftarPlan.phase(maghrib - 300_000, fajr, maghrib, h[1], 15, 30), night = IftarPlan.phase(fajr - 300_000, fajr, maghrib, h[1], 15, 30);
            boolean cannon = IftarPlan.cannon(true, true, 4, h[1], maghrib, maghrib, LocalDate.ofEpochDay(day).toString(), "");
            out.append(h[0]).append('-').append(h[1]).append('-').append(h[2]).append(' ').append(evening == IftarPlan.IFTAR ? "iftar" : "none").append(' ')
                    .append(night == IftarPlan.SUHOOR ? "suhoor" : "none").append(' ').append(evening != IftarPlan.IFTAR ? "-" : IftarPlan.lastEvening(next[1]) ? "isha" : "taraweeh").append(' ')
                    .append(evening != IftarPlan.IFTAR ? "-" : String.valueOf(IftarPlan.juz(h[2]))).append(' ').append(cannon ? "cannon" : "quiet").append(' ')
                    .append(KhatmaDays.house("r" + f[3], shift, said)).append(' ')
                    .append(EidRule.moved(day, shift, said) == null ? "own" : "moved").append(Arrays.equals(h, EidRule.hijri(day + shift)) ? "" : "!").append('\n');
        }
        System.out.print(out);
    }
}
