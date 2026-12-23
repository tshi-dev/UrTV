package sa.urtv.home;

/**
 * 4.4 «شكل الساعة: عقارب» (a7medghazy's idea) on «كنبة»: what its dial says and where everything on it is, with no Android in it (tests/hands_test.py runs it).
 * The screensaver's page draws the same dial (template.html, handsInit): one set of numbers, a dial of 200 wide. Both hands end before the numerals, so each
 * of the twelve is read at every minute; the gold bead on the rim is the next prayer, where the hour hand will stand at its adhan.
 */
final class HandsPlan {
    private HandsPlan() { }

    /** the dial (200 wide): its rim, the ticks from and to, the numerals' middle and size, each hand's length and width, the pin, the bead */
    static final float RIM = 98.5f, TICK = 90, TICK_HOUR = 86, TICK_END = 94, NUM = 70, NUM_SIZE = 25, NUM_DROP = 8.6f;
    /** …and 1 to 12, which are wider: a little smaller and further out, so the 10 too is clear of the minute hand */
    static final float LATIN = 71, LATIN_SIZE = 22, LATIN_DROP = 7.6f;
    static final float HOUR = 38, HOUR_W = 9.6f, MINUTE = 55, MINUTE_W = 5.2f, EDGE = 1.2f, PIN = 6.5f, BEAD = 4.4f, HALO = 6.4f;

    /** its place over «كنبة» (px of 1080): the top and the size; the date is over it, the cards well under it */
    static final int TOP = 102, SIZE = 356;

    private static final char MARK = '@';

    /**
     * The clock's words for CouchStage, which makes a new picture whenever they change: «@10:09 714 a». The face of the digits is «١٠:٠٩».
     * {@code next}: the next prayer's minute of the day, -1 for none.
     */
    static String words(int h, int mi, int next, boolean latin) { return "" + MARK + Math.floorMod(h, 24) + ":" + mi + " " + bead(h * 60 + mi, next) + (latin ? " l" : " a"); }

    static boolean is(String words) { return words != null && !words.isEmpty() && words.charAt(0) == MARK; }

    /** {hour, minute, the bead's minute of twelve hours or -1, 1 Latin numerals or 0} */
    static int[] read(String words) {
        String[] p = words.substring(1).split("[: ]");
        return new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), "l".equals(p[3]) ? 1 : 0};
    }

    /** the bead's place in twelve hours; -1 when the prayer is a whole turn away or more (the hour hand passes there before it) */
    static int bead(int now, int next) { return next < 0 || Math.floorMod(next - now, 1440) >= 720 || next == now ? -1 : next % 720; }

    /** degrees from the top, clockwise */
    static float hourAt(int h, int mi) { return Math.floorMod(h, 12) * 30 + mi / 2f; }
    static float minuteAt(int mi) { return mi * 6; }
    static float beadAt(int bead) { return bead / 2f; }

    /** the numeral on the dial */
    static String numeral(int n, boolean latin) { return DigitsText.convert(String.valueOf(n), latin); }

    /** the next of the five adhans after {@code now} (millis); tomorrow's Fajr is today's a day on; the hidden ones ({@code hide}, a bit for each) are passed over; -1: none */
    static long next(long now, long[] adhan, int hide) {
        long best = -1;
        for (int i = 0; i < adhan.length; i++) {
            if ((hide >> i & 1) != 0) continue;
            long t = now + 1 + Math.floorMod(adhan[i] - now - 1, 86_400_000L);   // the times of another day say the same hour
            if (best < 0 || t < best) best = t;
        }
        return best;
    }
}
