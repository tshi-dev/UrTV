package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * R-1100 the stocks page as a trading room (the owner, 26 Dec 2026: «the stocks page, make it better, trading centre wise, make it wow»; the approved picture room.png):
 * what it decides without a screen: a change's direction and its colours, how the 30 companies share the strip under the big chart, how far today's line has
 * come, when the page lets the screen go. No Android in here: tests/MarketRoomRun.java runs it.
 */
final class MarketRules {
    private MarketRules() { }

    // ---------------------------------------------------------------- a change

    /** 1 up, -1 down, 0 for nothing that two decimals would show (no arrow, no colour); NaN is 0 too */
    static int dir(double pct) { return Double.isNaN(pct) || Math.abs(pct) < 0.005 ? 0 : pct > 0 ? 1 : -1; }

    /** the green and the red as words and lines, the picture's own shade first: for a dark ground (the first two of each three), and for a light one */
    private static final int[] UPS = {0xFF4FE09A, 0xFF8BF0BF, 0xFFCFFBE4, 0xFF0F6B3E, 0xFF0A4F2D, 0xFF05301B}, DOWNS = {0xFFFF8A76, 0xFFFFBBAD, 0xFFFFE3DD, 0xFFA8281C, 0xFF861D13, 0xFF56110A};

    /** {@code dir}'s colour on a ground (opaque): the picture's shade where it reads (4.5), else the next one that does; {@code still} for no change */
    static int ink(int dir, int ground, int still) {
        if (dir == 0) return still;
        int[] all = dir > 0 ? UPS : DOWNS;
        boolean light = GlassStyle.contrast(0xFF000000, ground) > GlassStyle.contrast(0xFFFFFFFF, ground);
        int best = all[light ? 5 : 2];
        for (int i = light ? 3 : 0, n = i + 3; i < n; i++) if (GlassStyle.contrast(all[i], ground) >= 4.5) return all[i];
        return best;
    }

    /** what a change stands on: a tile of the page, the lighter tile (the stock the big screen shows), the solid block of the focus */
    static final int TILE = 0, SHOWN = 1, FOCUS = 2;

    static int ground(GlassStyle.Look l, int on) {
        return GlassStyle.over(on == FOCUS ? l.focus : on == SHOWN ? GlassStyle.chosen(l) : GlassStyle.lit(l.panel, l.line), l.base);
    }

    static final int STILL = 0xFF4F5A68, UP_WEAK = 0xFF1C5440, UP_STRONG = 0xFF0C8049, DOWN_WEAK = 0xFF6E2F30, DOWN_STRONG = 0xFFCB2F2A;
    /** the change (in percent) from which a block has the full colour */
    static final double FULL = 2;

    /** a company's block: green or red, stronger for a larger change; white words read on every one of them */
    static int block(double pct) {
        int d = dir(pct);
        if (d == 0) return STILL;
        return mix(d > 0 ? UP_WEAK : DOWN_WEAK, d > 0 ? UP_STRONG : DOWN_STRONG, Math.min(1, Math.sqrt(Math.abs(pct) / FULL)));
    }

    private static int mix(int a, int b, double t) {
        int out = 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) out |= (int) Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s;
        return out;
    }

    // ---------------------------------------------------------------- the whole market under the chart

    /** the companies' blocks: {@code row[i]}, {@code x[i]} and {@code w[i]} of each, in the order they were given; the words' {@code scale}, and whether the percent has room */
    static final class Heat {
        final int[] row;
        final float[] x, w;
        final float scale;
        final boolean percent;
        Heat(int[] row, float[] x, float[] w, float scale, boolean percent) { this.row = row; this.x = x; this.w = w; this.scale = scale; this.percent = percent; }
    }

    /** an arrow pressed on the wallet's or the currencies' page: Android's own way, the button that was found, the page's own word over it, or nowhere */
    static final int ANDROID = 0, STEP = 1, WORD = 2, STAY = 3;

    /**
     * R-1104: the words over a page open theirs as soon as they have the focus, and Android looks for the nearest thing in the whole window: from the first buttons up and the outer
     * arrow found another page's word, and the person was thrown out to it. Up goes to what is above in the page, else to the page's own word; a side arrow to what stands beside
     * in the same row, else nowhere (R-1043). {@code found}: the page itself has something that way; {@code row}: in the same row; {@code hidden}: the page has more above, not seen now
     */
    static int arrow(boolean up, boolean found, boolean row, boolean hidden) {
        if (up) return !found ? WORD : hidden ? ANDROID : STEP;
        return found && row ? STEP : STAY;
    }

    /** R-1106: how many rows of the list are seen: six, and as many more as the hidden parts' room holds at the same height */
    static int rows(boolean line, boolean companies) { return line ? companies ? 6 : 8 : companies ? 7 : 9; }

    /** is a part of the page («line», «companies») shown: {@code v} is the choice as it is kept, nothing kept is all of them */
    static boolean part(String v, String id) { return v == null || v.isEmpty() || ("," + v + ",").contains("," + id + ","); }

    /** the choice with one part turned over: «line,companies», one of them, or «none» */
    static String turned(String v, String id) {
        StringBuilder b = new StringBuilder();
        for (String p : new String[] {"line", "companies"}) if (part(v, p) != p.equals(id)) b.append(b.length() > 0 ? "," : "").append(p);
        return b.length() == 0 ? "none" : b.toString();
    }

    /** a word over the page that has the focus opens its page: not the one that is open, not while the page is drawn again (the focus that is lost then falls on them), not a wallet behind the PIN (OK and down ask) */
    static boolean opens(int word, int shown, boolean rebuilding, boolean closed) { return word != shown && !rebuilding && !closed; }

    /** a word's letters over the page, in pixels: {@code px} is the shown one's size as measured; it fits its box with the dots of a last «ي» ({@link #line}) */
    static float word(float px, float box, boolean shown) { return shown ? Math.min(px, box / 1.54f) : px * 0.8f; }

    /** and how far its line stands from the top of the box ({@code ascent} and {@code descent} the font's own, down is more) */
    static int lead(float ascent, float descent, float deep, float box) { return Math.max(0, Math.round(line((box - ascent - descent) / 2, deep, box - 1) + ascent)); }

    /** where a line of words stands in a box: where it always does ({@code usual}), but never so low that the dots of a last «ي» ({@code deep} under it) pass {@code low} */
    static float line(float usual, float deep, float low) { return Math.min(usual, low - deep); }

    /**
     * The blocks in {@code rows} rows of {@code width}, in the order given (the most traded first). Each holds its words, and what is left of a row is shared
     * by the money traded, so more money is wider. {@code name} and {@code full}: the words' width without and with the percent, padding included.
     */
    static Heat heat(double[] money, float[] name, float[] full, int rows, float width, float gap) {
        int n = money.length;
        rows = Math.max(1, Math.min(rows, n));
        boolean percent = true;
        float scale = 1;
        float[] least = full;
        int[] cut = cuts(least, rows, gap);
        if (widest(least, cut, gap) > width) { percent = false; least = name; cut = cuts(least, rows, gap); }
        float most = widest(least, cut, gap);
        if (most > width) {   // very large letters: every name a little smaller, never one cut
            for (least = name.clone(); most > width && scale > 0.4f; most = widest(least, cut, gap)) {
                scale -= 0.02f;
                for (int i = 0; i < n; i++) least[i] = name[i] * scale;
                cut = cuts(least, rows, gap);
            }
        }
        double top = 1;
        for (double m : money) if (m > top) top = m;
        int[] row = new int[n];
        float[] x = new float[n], w = new float[n];
        for (int r = 0; r < rows; r++) {
            double sum = 0;
            float used = 0;
            for (int i = cut[r]; i < cut[r + 1]; i++) { sum += share(money[i], top); used += least[i]; }
            float left = width - used - gap * (cut[r + 1] - cut[r] - 1), at = 0;
            for (int i = cut[r]; i < cut[r + 1]; i++) {
                row[i] = r;
                x[i] = at;
                w[i] = least[i] + (float) (left * share(money[i], top) / sum);
                at += w[i] + gap;
            }
        }
        return new Heat(row, x, w, scale, percent);
    }

    /** money as a share of the room: its root, so the largest company does not take a whole row; never nothing */
    private static double share(double m, double top) { return 0.05 + Math.sqrt(Math.max(0, Double.isNaN(m) ? 0 : m) / top); }

    /** where each row ends: in order, the fullest row as light as it can be */
    private static int[] cuts(float[] w, int rows, float gap) {
        float lo = 0, hi = 0;
        for (float x : w) { lo = Math.max(lo, x); hi += x + gap; }
        int[] best = split(w, rows, hi, gap);
        for (int i = 0; i < 30; i++) {
            float mid = (lo + hi) / 2;
            int[] c = split(w, rows, mid, gap);
            if (c == null) lo = mid; else { hi = mid; best = c; }
        }
        return best;
    }

    private static int[] split(float[] w, int rows, float width, float gap) {
        int[] cut = new int[rows + 1];
        int r = 0;
        float used = 0;
        for (int i = 0; i < w.length; i++) {
            boolean mustGo = i > cut[r] && w.length - i == rows - r - 1;   // one at least for every row that is left
            if (i > cut[r] && (used + gap + w[i] > width || mustGo)) {
                if (++r == rows) return null;
                cut[r] = i;
                used = 0;
            }
            used += (used > 0 ? gap : 0) + w[i];
        }
        cut[rows] = w.length;
        return r == rows - 1 ? cut : null;
    }

    private static float widest(float[] w, int[] cut, float gap) {
        float most = 0;
        for (int r = 0; r + 1 < cut.length; r++) {
            float s = gap * (cut[r + 1] - cut[r] - 1);
            for (int i = cut[r]; i < cut[r + 1]; i++) s += w[i];
            most = Math.max(most, s);
        }
        return most;
    }

    /** the one in {@code row} that {@code x} stands over, or is nearest to; -1 when the row is not there */
    static int under(Heat h, int row, float x) {
        int best = -1;
        float far = Float.MAX_VALUE;
        for (int i = 0; i < h.row.length; i++) {
            if (h.row[i] != row) continue;
            float d = x < h.x[i] ? h.x[i] - x : x > h.x[i] + h.w[i] ? x - h.x[i] - h.w[i] : 0;
            if (d < far) { far = d; best = i; }
        }
        return best;
    }

    // ---------------------------------------------------------------- the day's line

    /**
     * How much of the day's width the line takes: the hours that have passed while its exchange is open (the axis says ten to three, so half a day is half the
     * width), all of it after the close, and while the points are still the session before's (more of them than this day can have).
     */
    static float day(String sym, int points, long now) {
        if (points < 2) return 1;
        String x = MarketData.exchange(sym);
        if ("SA".equals(x) && MarketData.open(now)) {
            float gone = MarketData.CLOSE_MIN - MarketData.OPEN_MIN - (MarketData.closeAt(now) - now) / 60_000f;
            return part(gone, MarketData.CLOSE_MIN - MarketData.OPEN_MIN, points, 15);
        }
        if ("US".equals(x) && MarketData.usOpen(now)) return part((now - MarketData.usSessionStart(now)) / 60_000f, MarketData.US_CLOSE_MIN - MarketData.US_OPEN_MIN, points, 5);
        return 1;
    }

    private static float part(float gone, float whole, int points, int step) {
        return (points - 1) * step > gone + 2 * step ? 1 : Math.max(0.04f, Math.min(1, gone / whole));
    }

    /** the last point breathes: only while its price is live and its exchange is open */
    static boolean alive(boolean live, String sym, boolean asked, long now) { return live && asked && MarketData.openFor(sym, now); }

    // ---------------------------------------------------------------- the page

    /** nobody pressed a key for this long: the page lets the screen go, and the screensaver may come */
    static final long LET_GO_MS = 20 * 60_000L;

    static boolean holds(boolean live, boolean front, long sinceKey) { return live && front && sinceKey < LET_GO_MS; }

    /** a stock put one place up (-1) or down (1); null when it is at that end already */
    static List<String> moved(List<String> list, String code, int by) {
        int at = list.indexOf(code), to = at + by;
        if (at < 0 || to < 0 || to >= list.size()) return null;
        List<String> out = new ArrayList<>(list);
        out.remove(at);
        out.add(to, code);
        return out;
    }

    /** the first row shown of {@code shown}, so that {@code at} is among them; it moves no more than it must */
    static int first(int first, int at, int count, int shown) {
        int last = Math.max(0, count - shown);
        if (at < first) first = at; else if (at >= first + shown) first = at - shown + 1;
        return Math.max(0, Math.min(last, first));
    }

    /** the moving line on top: pixels of a screen 540 high, each second */
    static final float GLIDE = 22;

    /** how long one round of the moving line takes */
    static long round(float widthDp) { return Math.max(1, Math.round(widthDp / GLIDE * 1000)); }

    /** a price as the approved picture writes it: thousands apart only from ten thousand on */
    static String price(double v, int dec) {
        String s = MarketData.num(v, dec);
        return Math.abs(v) < 10_000 ? s.replace(",", "") : s;
    }

    /** a day's volume in a short number and its word's index: 0 thousand, 1 million, 2 billion shares; null when it is not known */
    static Object[] volume(double v) {
        if (Double.isNaN(v) || v <= 0) return null;
        return v >= 1e9 ? new Object[] {MarketData.num(v / 1e9, 1), 2} : v >= 1e5 ? new Object[] {MarketData.num(v / 1e6, 1), 1} : new Object[] {MarketData.num(v / 1e3, v < 1e4 ? 1 : 0), 0};
    }

    /** what is said once and quietly about the prices: 0 nothing, 1 the source is late (an open exchange that gives them 15 minutes later), 2 when they were made (nothing new came for a while) */
    static int late(boolean open, boolean delayed, long made, long now) {
        if (now - made > (open ? 40 * 60_000L : 26 * 3600_000L)) return 2;
        return open && delayed ? 1 : 0;
    }
}
