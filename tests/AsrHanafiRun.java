package sa.urtv.home.tilawah;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** For tests/asr_hanafi_test.py (R-1031): the home's Hanafi Asr against Aladhan's (tests/asr_hanafi.tsv), and that nothing else moves with it. */
public final class AsrHanafiRun {
    static int failed;
    static void check(String n, boolean ok, String d) { System.out.println((ok ? "PASS " : "FAIL ") + n + (ok ? "" : "  -> " + d)); if (!ok) failed++; }
    static int minutes(String s) { return Integer.parseInt(s.substring(0, 2)) * 60 + Integer.parseInt(s.substring(3, 5)); }

    public static void main(String[] a) throws Exception {
        int rows = 0, worst = 0; long least = Long.MAX_VALUE; StringBuilder bad = new StringBuilder(), moved = new StringBuilder();
        for (String l : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
            if (l.startsWith("#") || l.isEmpty()) continue;
            String[] f = l.split("\t"), d = f[4].split("-");
            int y = Integer.parseInt(d[0]), m = Integer.parseInt(d[1]), n = Integer.parseInt(d[2]), id = Integer.parseInt(f[5]);
            double lat = Double.parseDouble(f[2]), lng = Double.parseDouble(f[3]);
            long[] was = PrayerMath.compute(y, m, n, lat, lng, f[0], false, id), now = PrayerMath.compute(y, m, n, lat, lng, f[0], false, PrayerMath.withAsr(id, true));
            int off = Math.abs(minutes(PrayerMath.clockOf(now[3], f[0])) - minutes(f[6].split(" ")[3]));
            worst = Math.max(worst, off); rows++; least = Math.min(least, now[3] - was[3]);
            if (off > 1) bad.append(f[1]).append(' ').append(f[4]).append(": ").append(off).append(" min; ");
            for (int i = 0; i < 6; i++) if (i != 3 && now[i] != was[i]) moved.append(f[1]).append(' ').append(f[4]).append(' ').append(i).append("; ");
            if (!(now[3] > now[2] && now[3] < now[4])) moved.append(f[1]).append(' ').append(f[4]).append(" order; ");
        }
        check("home: the Hanafi Asr of twelve countries is Aladhan's to a minute (" + rows + " days, the worst " + worst + ")", rows == 372 && bad.length() == 0, bad.toString());
        check("home: it is always later than the other one, and the five other times stay exactly as they were", moved.length() == 0 && least > 20 * 60_000L, moved + " least " + least / 60_000L);
        check("home: chosen for no one: the numbers of the methods stay what they were", PrayerMath.withAsr(4, false) == 4 && !PrayerMath.hanafi(4) && !PrayerMath.hanafi(PrayerMath.LIBYA)
                && PrayerMath.withAsr(PrayerMath.JAFARI, true) == PrayerMath.JAFARI, "");
        int h = PrayerMath.withAsr(PrayerMath.OMAN, true);
        check("home: with the Hanafi Asr a method keeps its own angles, and Aladhan is asked only for what it knows",
                PrayerMath.method(h) == PrayerMath.method(PrayerMath.OMAN) && !PrayerMath.aladhanKnows(h) && PrayerMath.aladhanKnows(PrayerMath.withAsr(1, true)) && PrayerMath.base(h) == PrayerMath.OMAN, "");
        check("home: a day kept with one Asr is never read as the other's", !PrayerMath.key(0, 24.7, 46.7, "Asia/Riyadh", 4).equals(PrayerMath.key(0, 24.7, 46.7, "Asia/Riyadh", 1004)), "");
        check("home: the screensaver's «asr=2» is read, and without it nothing is",
                PlaceFragment.parse("lat=31.5&lon=74.3&tz=Asia%2FKarachi&pm=1&asr=2").hanafi && !PlaceFragment.parse("lat=31.5&lon=74.3&tz=Asia%2FKarachi&pm=1").hanafi, "");
        System.exit(failed == 0 ? 0 : 1);
    }
}
