package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The moving «طريقة اللعب» with phones (docs/GAMES-KIT.md; no Android, tests/HowToTest.java): for each game what is on a phone, and on the small TV above it, beat after beat. One source, drawn twice:
 * HowToScene draws the phone beside the game's own screen on the TV, assets/quiz/howto.js draws both on a real phone. A picture is a list of plain shapes on a box that never changes its size
 * (`PW` x `PH` a phone, `TW` x `TH` a TV), so nothing moves between two beats but what the step is about. `x` is from the start of the line; whoever draws turns it round for Arabic.
 * The words are marked in Words.java like every other; `Words.in` gives them in the language asked, and a letter of the alphabet is written here in both (`l`).
 */
final class HowToShow {
    private HowToShow() {}
    static final int PW = 312, PH = 552, TW = 480, TH = 270;
    interface Words { String in(String ar); }

    /** a ground from top to low, and what stands on it: `{'r', x, y, w, h, radius, colour}` a block, `{'t', x, y, w, h, size, colour, text}` a line in the middle of its box, `{'s', …}` the same from the line's
     *  start, `{'w', …}` words that may take two lines, `{'c', x, y, radius, colour}` a circle, `{'h', x, y, radius, colour}` a cell of the hive, `{'l', width, colour, "x,y x,y"}` a line that is drawn (never turned round), `{'f', x, y}` the finger */
    static final class Pic {
        final int top, low; final List<Object[]> on = new ArrayList<>();
        Pic(int[] ground) { top = ground[0]; low = ground[1]; }
        Pic r(float x, float y, float w, float h, float radius, int colour) { on.add(new Object[] {'r', x, y, w, h, radius, colour}); return this; }
        Pic t(float x, float y, float w, float h, float size, int colour, String s) { if (s != null && !s.isEmpty()) on.add(new Object[] {'t', x, y, w, h, size, colour, s}); return this; }
        Pic w(float x, float y, float w, float h, float size, int colour, String s) { if (s != null && !s.isEmpty()) on.add(new Object[] {'w', x, y, w, h, size, colour, s}); return this; }
        Pic s(float x, float y, float w, float h, float size, int colour, String s) { on.add(new Object[] {'s', x, y, w, h, size, colour, s}); return this; }
        Pic c(float x, float y, float radius, int colour) { on.add(new Object[] {'c', x, y, radius, colour}); return this; }
        Pic h(float x, float y, float radius, int colour) { on.add(new Object[] {'h', x, y, radius, colour}); return this; }
        Pic l(float width, int colour, String points) { on.add(new Object[] {'l', width, colour, points}); return this; }
        Pic f(boolean down, float x, float y) { if (down) on.add(new Object[] {'f', x, y}); return this; }
    }
    static final class Beat { final int ms; final Pic tv, phone; Beat(int ms, Pic tv, Pic phone) { this.ms = ms; this.tv = tv; this.phone = phone; } }

    // the colours of the games (GameLook) and the phone page's own grounds (assets/quiz)
    static final int CARD = 0xFFFBF8F1, WORD = 0xFF16140F, GOLD = 0xFFF2A93B, STONE = 0xFFE4DAC6, WHITE = 0xFFFFFFFF, LAMP = 0xFFFFD15C, DIM = 0x6116140F, PALE = 0xD0FFFFFF, SOFT = 0x2EFFFFFF, HIVE_BLUE = 0xFF2E78BD, HIVE_RED = 0xFFB94632;
    static final int[] SIDES = {0xFF5AA9F0, 0xFFF2705A, 0xFF7BD88F, 0xFFC28BFF};
    static final int[] BLUE = {0xFF17396A, 0xFF2A5C96}, GREEN = {0xFF0F5B47, 0xFF1B8265}, NIGHT = {0xFF101A3A, 0xFF8F5236}, HIVE = {0xFF235887, 0xFF2E78BD}, GAP = {0xFF16202E, 0xFF16202E}, SCREEN = {0xFF17396A, 0xFF17396A};

    // ---------------------------------------------------------------- what a phone shows

    /** four answers: `picked` is saffron and the others go dim, `finger` is under a finger just now; -1 none */
    static Pic four(String[] o, int picked, int finger) {
        Pic p = new Pic(BLUE);
        for (int i = 0; i < 4; i++) {
            float x = 14 + (i % 2) * 148, y = 24 + (i / 2) * 256; boolean on = i == picked, off = picked >= 0 && !on;
            p.r(x, y, 136, 242, 26, on ? GOLD : off ? DIM : CARD).t(x + 6, y + 80, 124, 74, 38, off ? PALE : WORD, o[i]).f(i == finger, x + 68, y + 180);
        }
        return p;
    }
    /** one big button with a word over it */
    static Pic button(int[] ground, String over, String word, boolean finger) { return new Pic(ground).r(18, 36, 276, 144, 30, CARD).w(30, 36, 252, 136, 50, WORD, over).r(18, 220, 276, 290, 34, GOLD).t(30, 220, 252, 278, 76, WORD, word).f(finger, 156, 440); }
    /** a big word and a line under it */
    static Pic says(int[] ground, String big, String small) { return new Pic(ground).w(14, 130, 284, 190, 100, WHITE, big).w(14, 326, 284, 120, 44, WHITE, small); }

    // ---------------------------------------------------------------- what the small TV over it shows

    /** a question with its answers; `right` is the one that is lit, -1 none yet */
    static Pic asks(String q, String[] o, int right) {
        Pic p = new Pic(SCREEN).r(22, 22, 436, 92, 16, CARD).w(34, 22, 412, 86, 36, WORD, q); int n = o.length;
        for (int i = 0; i < n; i++) { float x = 22 + (i % 2) * 222, y = 132 + (i / 2) * 60; boolean on = i == right, off = right >= 0 && !on; p.r(x, y, 214, 50, 12, on ? GOLD : off ? 0x3016140F : DIM).t(x + 8, y, 198, 46, 27, on ? WORD : off ? 0x80FFFFFF : WHITE, o[i]); }
        return p;
    }
    /** the order of the people with their points, the first one lit */
    static Pic rank(String... namesAndPoints) {
        Pic p = new Pic(SCREEN); int n = namesAndPoints.length / 2;
        for (int i = 0; i < n; i++) { float y = 26 + i * 76; int ink = i == 0 ? WORD : WHITE; p.r(22, y, 436, 66, 16, i == 0 ? GOLD : DIM).s(96, y, 210, 60, 32, ink, namesAndPoints[2 * i]).c(60, y + 33, 14, SIDES[i]).t(316, y, 130, 60, 32, ink, namesAndPoints[2 * i + 1]); }
        return p;
    }
    /** the hive: `lit` cells of the blue team's row, from one of its sides to the other; `won`: the chain shines and the rest goes dark */
    static Pic hive(String letters, int lit, boolean won) {
        Pic p = new Pic(GAP); int[] row = {0, 1, 3, 2, 4}; int k = 0;
        for (int r = -1; r < 6; r++) for (int c = -3; c < 9; c++) {
            boolean side = r >= 0 && r < 5, cell = side && c >= 0 && c < 5, blue = false; for (int i = 0; i < lit; i++) blue |= r == 2 && c == row[i];
            boolean red = cell && (r < 2 && c == 3 || r == 3 && c == 1); float x = 134 + c * 50 + (r & 1) * 25, y = 49 + r * 43; if (x < -20 || x > 500) { if (cell) k++; continue; }
            p.h(x, y, 26, !cell ? side ? 0xFF1C4468 : 0xFF5C2A24 : blue ? won ? 0xFF5DB2F5 : HIVE_BLUE : red ? won ? 0xFF5A2F2A : HIVE_RED : won ? 0xFF33404F : 0xFFFFFDF8);
            if (cell) p.t(x - 22, y - 24, 44, 42, 25, blue ? won ? WORD : WHITE : red ? won ? 0xFF7C8896 : WHITE : won ? 0xFF7C8896 : WORD, letters.substring(k, ++k));
        }
        return p;
    }

    // ---------------------------------------------------------------- the games

    private static Beat b(int ms, Pic tv, Pic phone) { return new Beat(ms, tv, phone); }
    private static String l(boolean en, String ar, String latin) { return en ? latin : ar; }
    private static String[] w(Words w, String... v) { String[] o = new String[v.length]; for (int i = 0; i < v.length; i++) o[i] = w.in(v[i]); return o; }

    /** the games that have it (the engine's games: `engine`) */
    static final String[] IDS = {"quiz", "letter-hive"};
    static boolean has(String id) { return Arrays.asList(IDS).contains(id); }

    /** three steps of beats, or null for a game that has none */
    static Beat[][] of(String id, boolean en, Words w) {
        if (id == null) return null;
        switch (id) {
            case "quiz": return quiz(w);
            case "letter-hive": return hive(en, w);
            default: return null;
        }
    }

    private static Beat[][] quiz(Words w) {
        String q = w.in("وش عاصمة السعودية؟"); String[] o = w(w, "جدة", "الرياض", "الدمام", "أبها"); Pic asked = asks(q, o, -1);
        return new Beat[][] {{b(3600, asked, four(o, -1, -1))},
            {b(1000, asked, four(o, -1, -1)), b(700, asked, four(o, -1, 1)), b(1700, asked, four(o, 1, -1)), b(1200, asked, four(o, 1, -1))},
            {b(2800, asks(q, o, 1), says(GREEN, w.in("صح"), "+875")), b(3300, rank(w.in("سارة"), "875", w.in("فهد"), "825", w.in("نورة"), "0"), says(NIGHT, w.in("الأول"), "875"))}};
    }
    private static Beat[][] hive(boolean en, Words w) {
        String all = l(en, "سبعمدكفحرخطلنقهوجشزيغصتضذ", "SBAMDKFHRCTLPQGWJIZYEONUV"), letter = w.in("حرف %s").replace("%s", l(en, "ن", "P")), me = w.in("أنا!"), team = w.in("فريقك"); Pic board = hive(all, 3, false);
        Pic asked = new Pic(GAP).r(22, 60, 436, 150, 18, CARD).w(34, 60, 412, 142, 40, WORD, w.in("شجرة يطلع منها التمر"));
        return new Beat[][] {{b(1900, hive(all, 1, false), says(HIVE, team, null)), b(2300, board, says(HIVE, team, null))},
            {b(1500, asked, button(HIVE, letter, me, false)), b(700, asked, button(HIVE, letter, me, true)), b(3300, asked, says(HIVE, w.in("أنت الأول"), w.in("جاوب بصوت عالي")))},
            {b(1800, hive(all, 4, false), says(HIVE, team, null)), b(3000, hive(all, 5, true), says(HIVE, w.in("فزتوا!"), null))}};
    }

    // ---------------------------------------------------------------- for the phone page

    /** `[[[ms, tv, phone]…]…]`, a picture as `[top, low, [shape…]]`; a picture that stands on is written once and named by its place in the list that comes first */
    static String json(Beat[][] steps) {
        List<String> pics = new ArrayList<>(); StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < steps.length; i++) { b.append(i > 0 ? ",[" : "["); for (int k = 0; k < steps[i].length; k++) { Beat t = steps[i][k]; b.append(k > 0 ? ",[" : "[").append(t.ms).append(',').append(place(pics, t.tv)).append(',').append(place(pics, t.phone)).append(']'); } b.append(']'); }
        StringBuilder all = new StringBuilder("{\"p\":["); for (int i = 0; i < pics.size(); i++) all.append(i > 0 ? "," : "").append(pics.get(i)); return all.append("],\"b\":").append(b).append("]}").toString();
    }
    private static int place(List<String> pics, Pic p) {
        StringBuilder b = new StringBuilder("[").append(QuizRoom.esc(css(p.top))).append(',').append(QuizRoom.esc(css(p.low))).append(",[");
        for (int i = 0; i < p.on.size(); i++) {
            Object[] s = p.on.get(i); char k = (Character) s[0]; b.append(i > 0 ? ",[\"" : "[\"").append(k).append('"'); int colour = k == 'r' || k == 't' || k == 's' || k == 'w' ? 6 : k == 'l' ? 2 : k == 'f' ? -1 : 4;
            for (int j = 1; j < s.length; j++) { b.append(','); if (j == colour) b.append(QuizRoom.esc(css((Integer) s[j]))); else if (s[j] instanceof String) b.append(QuizRoom.esc((String) s[j])); else b.append(Math.round((Float) s[j])); }
            b.append(']');
        }
        String s = b.append("]]").toString(); int at = pics.indexOf(s); if (at < 0) { at = pics.size(); pics.add(s); } return at;
    }
    static String css(int c) { int a = c >>> 24; return a == 255 ? "#" + Integer.toHexString(c).substring(2) : "rgba(" + (c >> 16 & 255) + "," + (c >> 8 & 255) + "," + (c & 255) + "," + Math.round(a / 2.55f) / 100f + ")"; }
}
