package sa.urtv.screensaver;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/** For tests/cities_more_test.py (R-1463): the English name of a searched city, asked on the thread that draws; one "PASS|FAIL name" line per check. */
public final class CityEnglishRun {
    private static void ok(String name, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + name); }
    private static class Mem implements CityEnglish.Keep { volatile String line; public String get() { return line; } public void put(String l) { line = l; } }
    private static void until(java.util.function.BooleanSupplier b) throws InterruptedException { for (int i = 0; i < 300 && !b.getAsBoolean(); i++) Thread.sleep(10); }

    public static void main(String[] x) throws Exception {
        final String list = "# x\n@Asia/Riyadh\n1\tSA\t0\t26.1\t43.9\t5\tقرية\tVillage\t\n";
        final Thread draws = Thread.currentThread();
        final AtomicInteger here = new AtomicInteger(), all = new AtomicInteger();
        final boolean[] broken = {false};
        CitiesMore.opener = () -> { all.incrementAndGet(); if (Thread.currentThread() == draws) here.incrementAndGet(); if (broken[0]) throw new IOException("x"); return new ByteArrayInputStream(list.getBytes("UTF-8")); };
        String[] village = {"قرية", "26.1", "43.9"}, none = {"بيتنا", "1.0", "2.0"}, other = {"قرية", "26.2", "43.9"};
        Mem k = new Mem();
        String first = CityEnglish.of(k, village);
        until(() -> k.line != null);
        ok("the first look answers at once with nothing, and the list is read on a thread of its own", first == null && here.get() == 0 && all.get() == 1);
        ok("... the next look has the name, for this place only", "Village".equals(CityEnglish.of(k, village)) && CityEnglish.of(new Mem() {{ line = k.line; }}, other) == null);
        Thread.sleep(200);
        int before = all.get();
        for (int i = 0; i < 50; i++) CityEnglish.of(k, village);
        ok("... and the list is not opened again", all.get() == before);
        Mem n = new Mem(); CityEnglish.find(n, none); int a = all.get(); CityEnglish.find(n, none);
        ok("a place the list does not have is kept as such: read once", n.line != null && CityEnglish.of(n, none) == null && all.get() == a);
        broken[0] = true; Mem b = new Mem(); CityEnglish.find(b, village);
        ok("a list that cannot be read keeps nothing", b.line == null);
        Mem c = new Mem(); a = all.get(); CityEnglish.chosen(c, village, "Village"); CityEnglish.find(c, village);
        ok("the choice brings its name with it: the list is not read at all", "Village".equals(CityEnglish.of(c, village)) && all.get() == a);
        Mem e = new Mem(); CityEnglish.chosen(e, village, ""); CityEnglish.chosen(e, village, null);
        ok("... one without an English name keeps nothing", e.line == null);
    }
}
