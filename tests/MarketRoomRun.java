package sa.urtv.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

/** For tests/market_room_test.py: what the stocks page decides without a screen (MarketRules), on a plain JVM. */
public final class MarketRoomRun {
    static int failed;

    static void check(String name, boolean ok, Object detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + detail));
        if (!ok) failed++;
    }

    static final int DAY = 24 * 60;
    /** Sunday 27 December 2026 (a trading day) at a Riyadh time */
    static long at(int day, int h, int m) {
        java.util.Calendar k = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        k.clear();
        k.set(2026, java.util.Calendar.DECEMBER, day, h - 3, m);
        return k.getTimeInMillis();
    }

    public static void main(String[] args) {
        colours();
        heat();
        day();
        page();
        numbers();
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    static void colours() {
        check("a change that two decimals write as nothing has no direction: no arrow, no colour", MarketRules.dir(0) == 0 && MarketRules.dir(0.0049) == 0 && MarketRules.dir(-0.004) == 0 && MarketRules.dir(Double.NaN) == 0
            && MarketRules.dir(0.01) == 1 && MarketRules.dir(-0.01) == -1 && MarketRules.ink(0, 0xFF000000, 7) == 7, "");
        String bad = "";
        double least = 99;
        for (String look : GlassStyle.LOOKS) for (boolean light : new boolean[] {false, true}) {
            GlassStyle.Look l = GlassStyle.of(look, light);
            for (int on = MarketRules.TILE; on <= MarketRules.FOCUS; on++) for (int d = -1; d <= 1; d += 2) {
                int g = MarketRules.ground(l, on);
                double c = GlassStyle.contrast(MarketRules.ink(d, g, 0), g);
                least = Math.min(least, c);
                if (c < 4.5) bad += look + (light ? " light " : " dark ") + d + " on " + on + " " + Integer.toHexString(g) + " " + c + "; ";
            }
            for (int d = -1; d <= 1; d += 2) {   // the wallet, the card and the moving line use the tile's shade on their own grounds
                int k = MarketRules.ink(d, MarketRules.ground(l, MarketRules.TILE), 0);
                for (int g : new int[] {l.base, GlassStyle.over(l.dialog, l.base)}) { double c = GlassStyle.contrast(k, g); if (c < 4.5) bad += look + (light ? " light " : " dark ") + d + " on the page or a card " + c + "; "; }
            }
        }
        check("the green and the red read (4.5 or more) on a tile, the lighter tile, the focused row, the page and a card, in every look", bad.isEmpty(), bad);
        System.out.println("     the least of them: " + least);
        GlassStyle.Look dark = GlassStyle.of("glass", false);
        check("on the dark page they are the approved picture's own green and red", MarketRules.ink(1, MarketRules.ground(dark, MarketRules.TILE), 0) == 0xFF4FE09A && MarketRules.ink(-1, MarketRules.ground(dark, MarketRules.TILE), 0) == 0xFFFF8A76, "");
        bad = "";
        for (double p = -12; p <= 12; p += 0.05) { double c = GlassStyle.contrast(0xFFFFFFFF, MarketRules.block(p)); if (c < 4.5) bad += p + " " + c + "; "; }
        check("the dots of a last letter stay in its box with letters at 1.3, and at 1.0 the line does not move", MarketRules.line(13 + 0.375f * 16.25f, 0.523f * 16.25f, 25) + 0.523f * 16.25f <= 25.001f && MarketRules.line(13 + 0.375f * 12.5f, 0.523f * 12.5f, 25) == 13 + 0.375f * 12.5f, "");
        check("white words read (4.5 or more) on every company's block", bad.isEmpty(), bad);
        int g = MarketRules.block(0.1) >> 8 & 255, g2 = MarketRules.block(0.8) >> 8 & 255, g3 = MarketRules.block(3) >> 8 & 255, r = MarketRules.block(-0.1) >> 16 & 255, r3 = MarketRules.block(-3) >> 16 & 255;
        check("a larger change has a stronger colour; none at all is grey", g < g2 && g2 < g3 && r < r3 && MarketRules.block(0) == MarketRules.STILL && MarketRules.block(3) == MarketRules.block(9.9), g + " " + g2 + " " + g3);
    }

    static void heat() {
        int n = 30;
        double[] money = new double[n];
        float[] name = new float[n], full = new float[n];
        for (int i = 0; i < n; i++) { money[i] = 5e8 / (i + 1); name[i] = 60 + i * 7 % 50; full[i] = name[i] + 38; }
        for (float big : new float[] {1, 1.3f, 2}) for (float width : new float[] {864, 1700}) {
            float[] a = name.clone(), b = full.clone();
            for (int i = 0; i < n; i++) { a[i] *= big; b[i] *= big; }
            MarketRules.Heat h = MarketRules.heat(money, a, b, 3, width, 4);
            String bad = "";
            float end = 0;
            int row = 0;
            for (int i = 0; i < n; i++) {
                if (h.row[i] != row) { if (Math.abs(end - width) > 0.5f) bad += "row " + row + " ends at " + end + "; "; row++; end = 0; if (h.row[i] != row) bad += "row skipped; "; }
                if (Math.abs(h.x[i] - (end == 0 ? 0 : end + 4)) > 0.5f) bad += i + " starts at " + h.x[i] + "; ";
                end = h.x[i] + h.w[i];
                float need = (h.percent ? b[i] : a[i]) * h.scale;
                if (h.w[i] < need - 0.5f) bad += i + " " + h.w[i] + " under " + need + "; ";
            }
            if (row != 2 || Math.abs(end - width) > 0.5f) bad += "ends at row " + row + ", " + end;
            check("30 companies in three full rows of " + width + ", every name in its block, letters x" + big, bad.isEmpty(), bad);
        }
        double[] two = {4e8, 1e8, 1e6};
        float[] same = {50, 50, 50};
        MarketRules.Heat h = MarketRules.heat(two, same, same, 1, 900, 4);
        check("more money traded is a wider block", h.w[0] > h.w[1] && h.w[1] > h.w[2], Arrays.toString(h.w));
        check("a company whose volume is not known still has its place", MarketRules.heat(new double[] {Double.NaN, 1}, new float[] {50, 50}, new float[] {60, 60}, 1, 300, 4).w[0] >= 60, "");
        check("nothing to show: nothing is made", MarketRules.heat(new double[0], new float[0], new float[0], 3, 900, 4).row.length == 0, "");
        check("the arrow finds the block over or under it, and nothing past the last row", MarketRules.under(h, 0, 1) == 0 && MarketRules.under(h, 0, 899) == 2 && MarketRules.under(h, 1, 10) == -1, "");
    }

    static void day() {
        check("before the open and after the close the day's line has the whole width", MarketRules.day("2222.SR", 20, at(27, 9, 0)) == 1 && MarketRules.day("2222.SR", 20, at(27, 16, 0)) == 1, "");
        float half = MarketRules.day("2222.SR", 11, at(27, 12, 30));
        check("half a trading day is half the width", Math.abs(half - 0.5f) < 0.03f, half);
        check("the line of the session before, still in the file after the open, is not squeezed into this morning", MarketRules.day("2222.SR", 21, at(27, 10, 20)) == 1, MarketRules.day("2222.SR", 21, at(27, 10, 20)));
        check("one point is not a line", MarketRules.day("2222.SR", 1, at(27, 12, 30)) == 1, "");
        long open = at(27, 12, 0), shut = at(26, 12, 0);
        check("the last point breathes only while the price is live, was asked for, and its exchange is open", MarketRules.alive(true, "2222.SR", true, open) && !MarketRules.alive(false, "2222.SR", true, open)
            && !MarketRules.alive(true, "2222.SR", false, open) && !MarketRules.alive(true, "2222.SR", true, shut), "");
    }

    static void page() {
        long m = 60_000L;
        check("the screen is held while live and in front, for 20 minutes after the last key, then let go", MarketRules.holds(true, true, 0) && MarketRules.holds(true, true, 20 * m - 1) && !MarketRules.holds(true, true, 20 * m)
            && !MarketRules.holds(false, true, 0) && !MarketRules.holds(true, false, 0), "");
        List<String> l = new ArrayList<>(Arrays.asList("A", "B", "C"));
        check("a stock is moved one place, stays at the ends, and the list it came from is not touched", MarketRules.moved(l, "A", 1).equals(Arrays.asList("B", "A", "C")) && MarketRules.moved(l, "C", -1).equals(Arrays.asList("A", "C", "B"))
            && MarketRules.moved(l, "A", -1) == null && MarketRules.moved(l, "C", 1) == null && MarketRules.moved(l, "X", 1) == null && l.equals(Arrays.asList("A", "B", "C")), "");
        check("six rows stand; a longer list moves by whole rows and no more than it must", MarketRules.first(0, 5, 9, 6) == 0 && MarketRules.first(0, 6, 9, 6) == 1 && MarketRules.first(3, 4, 9, 6) == 3 && MarketRules.first(3, 2, 9, 6) == 2
            && MarketRules.first(3, 2, 4, 6) == 0, "");
        check("the moving line is slow: 22 of 960 a second, whatever its length", MarketRules.round(2200) == 100_000 && MarketRules.round(1100) == 50_000, MarketRules.round(2200));
        long now = at(27, 12, 0);
        check("late prices are said once: by the source while it is open, by their time when nothing new came, not at all after a normal close", MarketRules.late(true, true, now - 5 * m, now) == 1 && MarketRules.late(true, true, now - 41 * m, now) == 2
            && MarketRules.late(true, false, now - 5 * m, now) == 0 && MarketRules.late(false, true, now - 5 * 60 * m, now) == 0 && MarketRules.late(false, true, now - 27 * 60 * m, now) == 2, "");
    }

    static void numbers() {
        check("prices: thousands apart from ten thousand on", MarketRules.price(9829.78, 2).equals("9829.78") && MarketRules.price(49338, 0).equals("49,338") && MarketRules.price(26.28, 2).equals("26.28"), MarketRules.price(9829.78, 2));
        Object[] a = MarketRules.volume(1_900_000), b = MarketRules.volume(2.4e9), c = MarketRules.volume(8_300), d = MarketRules.volume(400_000);
        check("a volume is a short number and its word", "1.9".equals(a[0]) && (Integer) a[1] == 1 && "2.4".equals(b[0]) && (Integer) b[1] == 2 && "8.3".equals(c[0]) && (Integer) c[1] == 0 && "0.4".equals(d[0]) && (Integer) d[1] == 1
            && MarketRules.volume(0) == null && MarketRules.volume(Double.NaN) == null, a[0] + " " + b[0] + " " + c[0] + " " + d[0]);
    }
}
