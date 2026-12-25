package sa.urtv.screensaver;

import java.util.Map;
import java.util.TreeMap;

/**
 * The sums this TV sends once a day (docs/COUNTS.md), with no Android in it (tests/counts_test.py runs it): how many times each game was played, how many phones
 * played it, how often the two ads were shown and opened. Whole numbers under fixed names, nothing else fits in here.
 */
final class CountRule {
    private CountRule() { }

    static final long TRY_AGAIN_MS = 6L * 3600 * 1000;
    static final int MOST = 1000;   // of one name in one bag; the service takes less
    private static final int NAMES = 60;

    /** a name the bag takes: small letters, digits, dots, dashes */
    static boolean name(String k) { return k != null && k.matches("[a-z][a-z0-9.-]{0,39}"); }

    /** "name n" a line; whatever is not that is left out */
    static Map<String, Integer> read(String text) {
        Map<String, Integer> bag = new TreeMap<>();
        for (String l : (text == null ? "" : text).split("\n")) {
            int i = l.indexOf(' ');
            if (i > 0) try { put(bag, l.substring(0, i), Integer.parseInt(l.substring(i + 1))); } catch (NumberFormatException ignored) { }
        }
        return bag;
    }
    static String write(Map<String, Integer> bag) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : bag.entrySet()) b.append(e.getKey()).append(' ').append(e.getValue()).append('\n');
        return b.toString();
    }
    static void put(Map<String, Integer> bag, String k, int n) {
        if (n <= 0 || !name(k) || !bag.containsKey(k) && bag.size() >= NAMES) return;
        Integer had = bag.get(k);
        bag.put(k, (int) Math.min(MOST, (had == null ? 0L : had) + n));
    }
    /** what came in while `sent` was on its way stays for the next day */
    static void take(Map<String, Integer> bag, Map<String, Integer> sent) {
        for (Map.Entry<String, Integer> e : sent.entrySet()) {
            Integer had = bag.get(e.getKey());
            if (had == null) continue;
            if (had > e.getValue()) bag.put(e.getKey(), had - e.getValue()); else bag.remove(e.getKey());
        }
    }
    static String body(Map<String, Integer> bag) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"c\":{");
        for (Map.Entry<String, Integer> e : bag.entrySet()) b.append(b.charAt(b.length() - 1) == '{' ? "" : ",").append('"').append(e.getKey()).append("\":").append(e.getValue());
        return b.append("}}").toString();
    }
    /** a sum that only grows in the home app: what is new in it (a home app installed again starts from nothing) */
    static int grown(int now, int before) { return Math.max(0, now >= before ? now - before : now); }

    static long day(long now, int zoneMs) { return Math.floorDiv(now + zoneMs, 86_400_000L); }
    /** a TV that has just started may still think it is 1970: that is no day */
    static boolean real(long day) { return day > 20_000; }
    /** once in a day of the calendar, and after a failure not before six hours */
    static boolean due(long today, long lastDay, long now, long lastTry) { return real(today) && today != lastDay && (now < lastTry || now - lastTry >= TRY_AGAIN_MS); }
}
