package sa.urtv.home.phone;

import java.time.LocalDate;

/**
 * 4.4 «اعرضها على التلفزيون»: the rules of a phone's photos on the TV: who may show, which photo is on, when it ends by itself, what a photo may be. One phone at a time, at most
 * {@link #MAX} photos, and nothing of them is kept (PhotoShow holds them while they are shown). No Android in it; every time comes in as an argument.
 */
public final class ShowRule {
    private ShowRule() { }

    /** the most photos of one show, the longest side of one (the phone makes them 1920), the longest name in letters */
    public static final int MAX = 50, SIDE = 2048, NAME = 20;
    /** no key and no press on the phone for this long: it ends by itself; how long the name and the number stay; a next photo not here after this long is not waited for */
    public static final long IDLE_MS = 10 * 60_000L, SAY_MS = 5_000, COMING_MS = 20_000;
    /** «تمشي وحدها»: how long each photo stays when they go on by themselves */
    public static final long TURN_MS = 8_000;
    /** this much of the TV's storage stays free, whatever is shown */
    public static final long ROOM = 100L * 1024 * 1024;
    /** a photo that loses no more than this much of itself fills the screen (3:2 and 16:9); the others are shown whole, their soft dark copy behind them */
    static final double CROP = 0.16;

    /** what is on the TV now */
    static final class State {
        final String owner, name;
        final boolean guest;
        final int total;
        int got, at;
        long used, came, turned;   // turned: when the photo on the screen came
        boolean auto, quiet;       // auto: they go on by themselves; quiet: the last change was one of those
        State(String owner, boolean guest, String name, int total, long now) { this.owner = owner; this.guest = guest; this.name = name; this.total = total; used = came = turned = now; }
    }

    /**
     * Why a phone may not show now, as the word its page explains; null when it may. The TV that started with little (LightStart), the children's time that is over and
     * kids mode close it for everybody; with guests there, only a phone let in from their screen may, and only while the family allows it; a guest's phone may at no other time.
     */
    public static String closed(boolean light, boolean over, boolean kids, boolean guests, boolean allowed, boolean guestPhone) {
        if (light) return "show_later";
        if (over) return "show_over";
        if (kids) return "show_kids";
        if (guests && !guestPhone) return allowed ? "show_scan" : "show_guests";
        if (guestPhone && !(guests && allowed)) return "show_left";
        return null;
    }

    /** The photo number {@code n} of {@code total} came from this phone: "new" (a new show), "add", "have" (it came twice: its answer was lost), or why not. */
    static String piece(State s, String owner, int n, int total) {
        if (n < 0 || total < 1 || total > MAX || n >= total) return "show_refused";
        if (s != null && !s.owner.equals(owner)) return n == 0 ? "show_busy" : "show_gone";
        if (n == 0) return "new";
        if (s == null || s.total != total || n > s.got) return "show_gone";   // it was ended on the TV: the rest of the photos never start it again
        return n < s.got ? "have" : "add";
    }

    /** are more photos on their way? */
    static boolean coming(State s, long now) { return s.got < s.total && now - s.came < COMING_MS; }

    /** «٣ من ١٢»: all that were chosen; those that are here when the rest never came */
    static int count(State s, long now) { return coming(s, now) ? s.total : s.got; }

    /** The photo after a press: next, prev, or go with its number; play and pause leave it. Round and round, but never to one that is still on its way. */
    static int after(State s, String op, int n, long now) {
        if (op.equals("play") || op.equals("pause")) return s.at;
        if (op.equals("go")) return n >= 0 && n < s.got ? n : s.at;
        int to = s.at + (op.equals("prev") ? -1 : 1);
        if (to >= 0 && to < s.got) return to;
        return coming(s, now) ? s.at : to < 0 ? s.got - 1 : 0;
    }

    /** is it time for the next one, when they go on by themselves? It is no press: the ten minutes go on (IDLE_MS) */
    static boolean turns(State s, long now) { return s.auto && s.got > 1 && now - s.turned >= TURN_MS; }

    static boolean idle(State s, long now) { return now - s.used >= IDLE_MS; }

    /** does a photo of w x h fill a screen of sw x sh, or is it shown whole */
    public static boolean fills(int w, int h, int sw, int sh) {
        double a = (double) w * sh, b = (double) h * sw;
        return a > 0 && b > 0 && 1 - Math.min(a, b) / Math.max(a, b) <= CROP;
    }

    /** a person's name as the TV writes it: one line, no signs that turn or hide letters, at most {@link #NAME} letters; "" for none */
    static String name(String raw) {
        if (raw == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); ) {
            int c = raw.codePointAt(i), t = Character.getType(c);
            i += Character.charCount(c);
            boolean space = Character.isWhitespace(c) || Character.isSpaceChar(c);
            if (space ? b.length() == 0 || b.charAt(b.length() - 1) == ' ' : t == Character.CONTROL || t == Character.FORMAT || t == Character.SURROGATE || t == Character.UNASSIGNED || t == Character.PRIVATE_USE) continue;
            if (b.codePointCount(0, b.length()) >= NAME) break;
            if (space) b.append(' '); else b.appendCodePoint(c);
        }
        return b.toString().trim();
    }

    /** the day a photo was taken, "2026-12-24", as the phone read it; "" when it is no day, or one that has not come (a camera whose clock is wrong) */
    public static String day(String raw, long today) {
        if (raw == null || !raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return "";
        try {
            LocalDate d = LocalDate.parse(raw);
            return d.getYear() >= 1990 && d.toEpochDay() <= today + 1 ? raw : "";
        } catch (java.time.DateTimeException e) {
            return "";
        }
    }

    /** {width, height} of a JPEG read from its own bytes, null when it is none or its size is not one a phone's page makes: what it is called is never asked */
    static int[] size(byte[] b) {
        if (b == null || b.length < 100 || at(b, 0) != 0xFF || at(b, 1) != 0xD8) return null;
        for (int i = 2; i + 9 < b.length; ) {
            if (at(b, i) != 0xFF) return null;
            int m = at(b, i + 1);
            if (m == 0xFF) { i++; continue; }
            if (m == 0x00 || m == 0x01 || m >= 0xD0 && m <= 0xDA) return null;   // the picture itself begins, and its size was never said
            int len = at(b, i + 2) << 8 | at(b, i + 3);
            if (len < 2) return null;
            if (m >= 0xC0 && m <= 0xCF && m != 0xC4 && m != 0xC8 && m != 0xCC) {
                int h = at(b, i + 5) << 8 | at(b, i + 6), w = at(b, i + 7) << 8 | at(b, i + 8);
                return w >= 16 && h >= 16 && w <= SIDE && h <= SIDE ? new int[] {w, h} : null;
            }
            i += 2 + len;
        }
        return null;
    }

    private static int at(byte[] b, int i) { return b[i] & 0xFF; }
}
