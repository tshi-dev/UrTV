package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 R-757 the opening of the screensaver (SaverOpening): where the page's clock stands, as the page itself said it at the last start (clockPlace in src/template.html), and
 * where each letter goes for the time that is now. The gaps between the letters are the page's own: what lies between two of its letters, less the first one's
 * width as this TV measures it. No Android in it (tests/OpenClockRun.java).
 */
final class OpenClock {
    /** the width of a text in the clock's letters at a size of one, as this TV draws it */
    interface Wide { float of(String text); }

    /** one letter on the screen, in its pixels */
    static final class Letter {
        final String text; final float x, base, size; final int color;
        Letter(String text, float x, float base, float size, int color) { this.text = text; this.x = x; this.base = base; this.size = size; this.color = color; }
        /** on the way to its place in another clock */
        Letter to(Letter o, float t) { return new Letter(o.text, x + (o.x - x) * t, base + (o.base - base) * t, size + (o.size - size) * t, t < 0.5f ? color : o.color); }
    }

    /** the usual page (a large clock of digits on a 16:9 screen), as it says it there: for a TV that has not shown it yet */
    static final String USUAL = "c,0.72042,0,ThmanyahDisplay-Bold;0.08462,0.41564,ffdcb86f;0.30222,0.58698,fffffdf6;0.13902,0.51482,e6dcb86f;\u0635,0.52985;\u0661,0.598;\u0660,0.65236;:,0.71331;\u0663,0.74725;\u0660,0.85786";
    /** the same in English: the clock on the left, its word after it */
    static final String USUAL_EN = "c,0.27958,0,ThmanyahDisplay-Bold;0.08462,0.41564,ffdcb86f;0.30222,0.58698,fffffdf6;0.13902,0.51482,e6dcb86f;9,0.06751;:,0.17647;4,0.21042;1,0.32946;AM,0.40656";

    final boolean dial;
    final float cx, cy, radius;     // the dial
    final String font;
    private final boolean right;
    private final float at, tail;
    private final float[] size = new float[3], base = new float[3];   // the word («ص»), the digits, the colon
    private final int[] color = new int[3];
    private final List<String> text = new ArrayList<>();
    private final List<Float> x = new ArrayList<>();

    private OpenClock(String said) {
        String[] p = said.split(";"), head = p[0].split(",");
        dial = "h".equals(head[0]);
        cx = dial ? num(head[1], 0, 1) : 0; cy = dial ? num(head[2], 0, 1) : 0; radius = dial ? num(head[3], 0.02f, 0.6f) : 0;
        right = "r".equals(head[0]);
        if (!dial && !right && !"c".equals(head[0])) throw new IllegalArgumentException(head[0]);
        at = dial ? 0 : num(head[1], 0, 1); tail = dial ? 0 : num(head[2], 0, 0.5f);
        font = dial ? "Thmanyah-Medium" : head[3];
        if (!font.matches("Thmanyah(Display)?-(Light|Regular|Medium|Bold)")) throw new IllegalArgumentException(font);
        if (dial) return;
        for (int i = 0; i < 3; i++) {
            String[] v = p[1 + i].split(",");
            size[i] = num(v[0], 0.01f, 0.9f); base[i] = num(v[1], 0, 1); color[i] = (int) Long.parseLong(v[2], 16);
        }
        for (int i = 4; i < p.length; i++) {
            int c = p[i].lastIndexOf(',');
            text.add(p[i].substring(0, c)); x.add(num(p[i].substring(c + 1), -0.2f, 1.2f));
        }
        if (!text.contains(":") || text.size() < 4 || text.size() > 6) throw new IllegalArgumentException("letters");
    }

    private static float num(String s, float least, float most) {
        float v = Float.parseFloat(s);
        if (!(v >= least && v <= most)) throw new IllegalArgumentException(s);
        return v;
    }

    /** what the page said, or null: nothing, or not to be read */
    static OpenClock parse(String said) {
        if (said == null || said.isEmpty() || said.length() > 600) return null;
        try { return new OpenClock(said); } catch (RuntimeException e) { return null; }
    }

    /** the page's own margin (.wrap in src/template.html), of its width */
    private static final float EDGE = 0.0375f;
    private static final int WORD = 0, DIGIT = 1, COLON = 2;
    private static int kind(String t) { return ":".equals(t) ? COLON : Character.isDigit(t.charAt(0)) ? DIGIT : WORD; }

    /** the letters of this time on a screen of w x h. {@code word} is «ص» or «م», empty with a 24-hour clock */
    List<Letter> letters(String hour, String minute, String word, int w, int h, Wide wide) {
        List<String> now = new ArrayList<>();
        boolean after = kind(text.get(text.size() - 1)) == WORD;   // English: «9:41 AM»
        if (!word.isEmpty() && !after) now.add(word);
        for (int i = 0; i < hour.length(); i++) now.add(hour.substring(i, i + 1));
        now.add(":");
        for (int i = 0; i < minute.length(); i++) now.add(minute.substring(i, i + 1));
        if (!word.isEmpty() && after) now.add(word);
        float[] left = new float[now.size()];
        float run = 0;
        for (int i = 0; i < left.length; i++) {
            left[i] = run;
            run += width(now.get(i), h, wide) + (i + 1 < left.length ? gap(kind(now.get(i)), kind(now.get(i + 1)), w, h, wide) : tail * w);
        }
        float from = right ? at * w - run : at * w - run / 2, edge = EDGE * w;
        if (!right) from = Math.max(edge, Math.min(from, w - edge - run));   // R-1523: a wide time («10:00 AM») stood cut at the screen's side until the page came; the page keeps it inside its own margin
        List<Letter> out = new ArrayList<>();
        for (int i = 0; i < left.length; i++) {
            int k = kind(now.get(i));
            out.add(new Letter(now.get(i), from + left[i], base[k] * h, size[k] * h, color[k]));
        }
        return out;
    }

    private float width(String t, int h, Wide wide) { return wide.of(t) * size[kind(t)] * h; }

    /** what the page left between two letters of these kinds; none beside each other there: nothing */
    private float gap(int a, int b, int w, int h, Wide wide) {
        for (int i = 0; i + 1 < text.size(); i++)
            if (kind(text.get(i)) == a && kind(text.get(i + 1)) == b) return (x.get(i + 1) - x.get(i)) * w - width(text.get(i), h, wide);
        return 0;
    }

    // ---- which clock a page's address asks for

    private static final String[] LOOK = {"lang", "clocksize", "clockface", "design", "clean", "seconds", "clock"};

    static String value(String url, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[#&]" + name + "=([^&]*)").matcher(url);
        return m.find() ? m.group(1) : "";
    }

    /** the parts of the address the clock's look and place come from, and the screen: the same means the clock last seen is the one that comes */
    static String look(String url, int w, int h) {
        StringBuilder b = new StringBuilder(w + "x" + h);
        for (String n : LOOK) b.append('|').append(value(url, n));
        return b.toString();
    }

    /** no clock seen yet for this address: the usual one, or null when this is another (its place is learnt at the first start) */
    static OpenClock usual(String url, int w, int h) {
        String size = value(url, "clocksize"), design = value(url, "design");
        boolean wide = h > 0 && Math.abs(w / (float) h - 16f / 9) < 0.03f;
        return wide && (size.isEmpty() || "large".equals(size)) && (design.isEmpty() || "info".equals(design)) && !"hands".equals(value(url, "clockface")) ? parse("en".equals(value(url, "lang")) ? USUAL_EN : USUAL) : null;
    }

    /** how dark the page is at this minute of the day (applyNight in the page): the opening is never a light in a dark room */
    static float dim(String url, int minutes) {
        if ("0".equals(value(url, "nightdim")) && value(url, "nightpics").isEmpty()) return 0;
        float h = minutes / 60f, most = 0.46f;
        return h >= 23 || h < 5 ? most : h >= 21 ? most * (h - 21) / 2 : h < 7 ? most * (7 - h) / 2 : 0;
    }

    /** R-1758: … over the photo the home shows: with «صور ليلية» it is a dark one already and the page never dims it; {@link #dim} is for the soft copy of an older photo */
    static float dimPass(String url, int minutes) { return value(url, "nightpics").isEmpty() ? dim(url, minutes) : 0; }
}
