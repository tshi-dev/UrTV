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
    /** a question over four answers, the way the other games ask it on a phone; `picked` and `finger` as in `four` */
    static Pic pick(int[] ground, String q, String[] o, int picked, int finger) {
        Pic p = new Pic(ground).r(14, 20, 284, 170, 24, CARD).w(26, 20, 260, 160, 44, WORD, q);
        for (int i = 0; i < 4; i++) { float x = 14 + (i % 2) * 148, y = 210 + (i / 2) * 164; boolean on = i == picked, off = picked >= 0 && !on; p.r(x, y, 136, 150, 22, on ? GOLD : off ? DIM : CARD).w(x + 6, y, 124, 142, 34, off ? PALE : WORD, o[i]).f(i == finger, x + 68, y + 112); }
        return p;
    }
    /** a question, the number that is typed under it and the keys; `finger` is on a key 0 to 9, or on «أرسل» (10); -1 none */
    static Pic keys(boolean en, int[] ground, String q, String typed, String send, int finger) {
        Pic p = new Pic(ground).r(14, 16, 284, 112, 22, CARD).w(24, 16, 264, 104, 42, WORD, q).r(14, 140, 284, 70, 18, 0x73171410).t(24, 140, 264, 64, 46, WHITE, typed);
        for (int k = 0; k < 10; k++) { int c = k == 0 ? 1 : (k - 1) % 3, r = k == 0 ? 3 : (k - 1) / 3; float x = 14 + (en ? c : 2 - c) * 97, y = 222 + r * 62; p.r(x, y, 90, 54, 14, CARD).t(x, y, 90, 50, 30, WORD, "" + k).f(k == finger, x + 45, y + 34); }   // 1 is on the left in both languages
        p.r(14, 472, 284, 66, 20, GOLD).t(24, 472, 264, 60, 34, WORD, send);
        return p.f(finger == 10, 156, 512);
    }
    /** a big word and a line under it */
    static Pic says(int[] ground, String big, String small) { return new Pic(ground).w(14, 130, 284, 190, 100, WHITE, big).w(14, 326, 284, 120, 44, WHITE, small); }

    // ---------------------------------------------------------------- what the small TV over it shows

    /** a question with its answers; `right` is the one that is lit, -1 none yet */
    static Pic asks(String q, String[] o, int right) {
        Pic p = new Pic(SCREEN).r(22, 22, 436, 92, 16, CARD).w(34, 22, 412, 86, 36, WORD, q); int n = o.length;
        for (int i = 0; i < n; i++) { float x = 22 + (i % 2) * 222, y = 132 + (i / 2) * 60; boolean on = i == right, off = right >= 0 && !on; p.r(x, y, 214, 50, 12, on ? GOLD : off ? 0x3016140F : DIM).t(x + 8, y, 198, 46, 27, on ? WORD : off ? 0x80FFFFFF : WHITE, o[i]); }
        return p;
    }
    /** the person the screen names, on the TV's own saffron block (GameActivity.speaks): their colour, a few words, the name; `label` null: one line that has the name in it */
    private static Pic named(Pic p, float y, float h, String label, String name) {
        p.r(22, y, 436, h, 14, GOLD).r(28, y + 6, h - 12, h - 12, 9, SIDES[0]); float x = 28 + h, w = 424 - h;
        return label == null ? p.t(x, y, w, h - 4, h * .56f, WORD, name) : p.t(x, y + 3, w, h * .34f, h * .27f, WORD, label).t(x, y + h * .36f, w, h * .58f, h * .5f, WORD, name);
    }
    /** who was right first, by name and with the time, as the TV says it (GameActivity.fastest) */
    static String fastest(Words w, String sec) { return w.in("الأسرع: %s، %s ثانية").replaceFirst("%s", w.in("سارة")).replaceFirst("%s", sec); }
    /** the answer with who was first over the question: the four answers with the right one lit, or (`o` null) the right one alone */
    static Pic told(String first, String q, String[] o, int right, String answer) {
        Pic p = named(new Pic(SCREEN), 14, 48, null, first).r(22, 72, 436, 64, 14, CARD).w(34, 72, 412, 58, 30, WORD, q); if (o == null) return p.r(90, 158, 300, 88, 18, GOLD).t(100, 158, 280, 80, 50, WORD, answer);
        for (int i = 0; i < o.length; i++) { float x = 22 + (i % 2) * 222, y = 146 + (i / 2) * 58; boolean on = i == right; p.r(x, y, 214, 50, 12, on ? GOLD : 0x3016140F).t(x + 8, y, 198, 46, 27, on ? WORD : 0x80FFFFFF, o[i]); }
        return p;
    }
    /** a question everyone writes the answer to: a line under it, or the right answer lit */
    static Pic asks(String q, String line, String answer) { Pic p = new Pic(SCREEN).r(22, 22, 436, 116, 16, CARD).w(34, 22, 412, 108, 42, WORD, q); return answer == null ? p.w(34, 156, 412, 90, 32, WHITE, line) : p.r(90, 158, 300, 88, 18, GOLD).t(100, 158, 280, 80, 50, WORD, answer); }
    /** whose turn it is to answer, as large as the question over it: the one place for it in every game with a button or with turns */
    static Pic turn(String q, String name) { return new Pic(SCREEN).r(22, 22, 436, 96, 16, CARD).w(34, 22, 412, 90, 34, WORD, q).r(22, 136, 436, 112, 18, GOLD).t(34, 136, 412, 104, 56, WORD, name); }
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
    static final String[] IDS = {"quiz", "letter-hive", "emoji", "logic", "maths", "closest", "quran-verse", "who-said", "reciter", "author", "draw", "forehead", "charades", "liar", "night", "missing-word", "khanat", "word5", "odd-one", "domino", "link", "penalty"};
    static boolean has(String id) { return id.startsWith(HowToScript.ENGINE) || id.equals(HowToScript.DESCRIBE) || Arrays.asList(IDS).contains(id); }

    /** three steps of beats, or null for a game that has none */
    static Beat[][] of(String id, boolean en, Words w) {
        if (id == null) return null; if (id.startsWith(HowToScript.ENGINE)) return engine(id.split(":")[1], id.endsWith(":bank"), en, w);
        switch (id) {
            case "quiz": return quiz(w);
            case "letter-hive": return hive(en, w);
            case "emoji": case "logic": case "maths": case "closest": case "quran-verse": case "who-said": case "reciter": return ask(id, w);
            case "author": return author(w);
            case "draw": return draw(en, w);
            case "forehead": return forehead(w);
            case "charades": return charades(w, "مثّلها بدون كلام");
            case HowToScript.DESCRIBE: return charades(w, HowToScript.DESCRIBED);
            case "liar": return liar(w);
            case "night": return night(w);
            case "missing-word": return missing(w);
            case "khanat": return khanat(en, w);
            case "word5": return word5(en, w);
            case "odd-one": return odd(w);
            case "domino": return domino(en, w);
            case "link": return link(en, w);
            case "penalty": return penalty(en, w);
            default: return null;
        }
    }

    /** the question for show of a game where everyone is asked at once (AskActivity draws the same one), or, `other`, the one that comes after it with one remote; `text`: `{the question, four answers…}`. */
    static final class Ask { final String[] text; final int right, points; final String unit; Ask(int right, int points, String unit, String... text) { this.right = right; this.points = points; this.unit = unit; this.text = text; } String[] opts() { return Arrays.copyOfRange(text, 1, 5); } }
    static Ask question(String id, boolean other, Words w) {
        switch (id) {
            case "emoji": return other ? new Ask(0, 3, null, w(w, "☔🌂", "مظلة", "مسبح", "نهر", "خيمة")) : new Ask(1, 3, null, w(w, "🐝🌸", "تمر", "عسل", "حليب", "شاي"));
            case "logic": return other ? new Ask(0, 3, null, w(w, "كمّل: 1، 3، 5", "7", "6", "8", "9")) : new Ask(1, 3, null, w(w, "كمّل: 2، 4، 6", "7", "8", "9", "10"));
            case "maths": return other ? new Ask(0, 3, null, "9 + 6", "15", "14", "16", "13") : new Ask(1, 3, null, "7 × 8", "54", "56", "48", "63");
            case "closest": return other ? new Ask(0, 3, null, w(w, "كم يوم في السنة الميلادية؟", "365", "355", "350", "300")) : new Ask(1, 3, null, w(w, "كم متر طول برج المملكة؟", "150", "302", "500", "700"));
            case "who-said": return other ? new Ask(0, 3, null, w(w, "وجدتها!", "أرخميدس", "نيوتن", "أينشتاين", "غاليليو")) : new Ask(1, 3, null, w(w, "أنا أفكر، إذن أنا موجود", "أفلاطون", "ديكارت", "أرسطو", "نيوتن"));
            case "reciter": return other ? new Ask(0, 3, null, w(w, "من القارئ؟", "سعد الغامدي", "ماهر المعيقلي", "مشاري العفاسي", "عبدالباسط عبدالصمد")) : new Ask(1, 3, null, w(w, "من القارئ؟", "ماهر المعيقلي", "مشاري العفاسي", "عبدالباسط عبدالصمد", "سعد الغامدي"));
            default: return new Ask(1, 3, null, w(w, "بداية الآية", "الأولى", "الثانية", "الثالثة", "الرابعة"));   // no word of a verse is written here: on the TV stands a verse of the game's own bank
        }
    }
    /** something is heard: a question over a line of sound */
    static Pic wave(String q) { Pic p = new Pic(SCREEN).t(22, 20, 436, 70, 44, WHITE, q); int[] tall = {34, 60, 92, 56, 120, 96, 70, 130, 100, 60, 110, 76, 48, 90, 50}; for (int i = 0; i < tall.length; i++) p.r(67 + i * 23.6f, 170 - tall[i] / 2f, 14, tall[i], 7, i < 9 ? GOLD : 0x59F2A93B); return p; }
    /** something to write under a question and «أرسل»; what is written is not a number */
    static Pic write(int[] ground, String q, String typed, String hint, String send, boolean finger) {
        return new Pic(ground).r(14, 40, 284, 170, 24, CARD).w(26, 40, 260, 160, 44, WORD, q).r(14, 240, 284, 90, 22, CARD).t(24, 240, 264, 84, 40, typed.isEmpty() ? 0x8016140F : WORD, typed.isEmpty() ? hint : typed).r(14, 360, 284, 90, 24, GOLD).t(24, 360, 264, 82, 42, WORD, send).f(finger, 156, 418);
    }
    /** a question over a list of names; `picked` and `finger` as in `four` */
    static Pic list(int[] ground, String q, String[] o, int picked, int finger) {
        Pic p = new Pic(ground).w(14, 24, 284, 170, 46, WHITE, q);
        for (int i = 0; i < o.length; i++) { float y = 214 + i * 104; boolean on = i == picked, off = picked >= 0 && !on; p.r(14, y, 284, 90, 24, on ? GOLD : off ? DIM : CARD).t(24, y, 264, 82, 42, off ? PALE : WORD, o[i]).f(i == finger, 200, y + 60); }
        return p;
    }
    /** two drawings, a finger's strokes on a square of 1000: what a phone sends and the TV shows («ارسم وخمّن») */
    static final String[] SUN = {"500,300 590,325 660,390 690,480 670,575 600,650 500,680 400,650 330,575 310,480 340,390 410,325 500,300", "500,210 500,90", "690,290 780,205", "780,490 900,490", "690,690 780,780", "500,770 500,890", "310,690 220,780", "220,490 100,490", "310,290 220,205"},
        HOUSE = {"250,480 250,850 750,850 750,480", "170,520 500,180 830,520", "430,850 430,630 570,630 570,850", "330,560 400,560 400,630 330,630 330,560"};
    /** the first `n` strokes as the TV's board takes them */
    static List<int[]> ink(String[] s, int n) { List<int[]> v = new ArrayList<>(); for (int i = 0; i < Math.min(n, s.length); i++) { String[] xy = s[i].split("[ ,]"); int[] a = new int[xy.length]; for (int k = 0; k < a.length; k++) a[k] = Integer.parseInt(xy[k]); v.add(a); } return v; }
    private static Pic strokes(Pic p, String[] s, int n, float x, float y, float size, float width) {
        for (int[] a : ink(s, n)) { StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length; i += 2) b.append(i > 0 ? " " : "").append(Math.round(x + a[i] * size / 1000)).append(',').append(Math.round(y + a[i + 1] * size / 1000)); p.l(width, WORD, b.toString()); }
        return p;
    }
    static final int[] RUST = {0xFF7A3A1E, 0xFFB5622F};
    private static Beat[][] draw(boolean en, Words w) {
        String send = w.in("أرسل"), sun = w.in("شمس"), house = w.in("بيت"), hint = w.in("تخمينك"), guess = w.in("خمّن الرسمة"); int[] g = RUST; Beat[] see = new Beat[5]; int[] n = {0, 1, 4, 7, 9}, ms = {1200, 700, 700, 700, 1300};
        for (int i = 0; i < 5; i++) see[i] = b(ms[i], board(en, SUN, n[i], w.in("سارة"), null), strokes(new Pic(g).t(14, 24, 284, 90, 60, WHITE, sun).r(14, 134, 284, 284, 26, CARD), SUN, n[i], 24, 144, 264, 8));
        Pic drawn = board(en, HOUSE, 4, w.in("فهد"), null);
        return new Beat[][] {see, {b(900, board(en, HOUSE, 2, w.in("فهد"), null), write(g, guess, "", hint, send, false)), b(1100, drawn, write(g, guess, house, hint, send, false)), b(700, drawn, write(g, guess, house, hint, send, true)), b(1500, drawn, says(GREEN, w.in("صح"), house))},
            {b(2500, board(en, HOUSE, 4, w.in("فهد"), house), says(GREEN, house, "+3")), b(2500, rank(w.in("سارة"), "3", w.in("نورة"), "2", w.in("فهد"), "2"), says(NIGHT, w.in("الأول"), "3"))}};
    }
    /** the paper with a drawing at the end side, who draws beside it, and the word when it is out */
    private static Pic board(boolean en, String[] s, int n, String who, String word) {
        Pic p = new Pic(SCREEN).r(226, 14, 242, 242, 18, CARD).t(12, 50, 204, 60, 36, WHITE, who); if (word != null) p.r(22, 128, 184, 84, 16, GOLD).t(28, 128, 172, 76, 40, WORD, word); return strokes(p, s, n, en ? 232 : 18, 20, 230, 6);
    }
    /** what three people wrote to one question («من كاتبها؟») */
    static String[] wrote(Words w) { return w(w, "قهوتي", "دلة وتمر", "بطانية"); }
    private static Beat[][] author(Words w) {
        String q = w.in("وش تاخذ معك للقمر؟"), send = w.in("أرسل"), hint = w.in("إجابتك"), me = wrote(w)[0], his = wrote(w)[1], ask = w.in("من كتب: %s؟").replace("%s", his); String[] who = w(w, "فهد", "نورة"); int[] g = BLUE; Pic asked = asks(q, w.in("اكتبوا إجاباتكم من جوالاتكم"), null), shown = asks(his, w.in("خمّنوا من كتبها في جوالاتكم"), null);
        return new Beat[][] {{b(1700, asked, write(g, q, "", hint, send, false)), b(1200, asked, write(g, q, me, hint, send, false)), b(700, asked, write(g, q, me, hint, send, true)), b(1000, asked, says(g, w.in("وصل جوابك"), me))},
            {b(1400, shown, list(g, ask, who, -1, -1)), b(700, shown, list(g, ask, who, -1, 0)), b(1900, shown, list(g, ask, who, 0, -1))},
            {b(2800, turn(his, w.in("فهد")), says(GREEN, w.in("صح"), "+1")), b(2500, rank(w.in("سارة"), "1", w.in("فهد"), "1", w.in("نورة"), "0"), says(NIGHT, "1", w.in("نقطة وحدة")))}};
    }

    /** what only one person may read: a dark box, and under the finger the word and a line */
    static Pic secret(int[] ground, String hint, String word, String note, boolean open, boolean finger) {
        Pic p = new Pic(ground).r(14, 70, 284, 400, 36, open ? CARD : WORD); if (open) p.w(26, 120, 260, 160, 64, WORD, word).w(26, 290, 260, 130, 36, WORD, note); else p.w(30, 150, 252, 190, 44, WHITE, hint); return p.f(finger, 156, 430);
    }
    /** a word on its card with a line over it, and one button or two */
    static Pic act(int[] ground, String over, String word, String yes, String no, boolean finger) {
        Pic p = new Pic(ground).w(14, 20, 284, 90, 32, WHITE, over).r(14, 120, 284, 190, 30, CARD).w(24, 120, 264, 180, 74, WORD, word).r(14, 340, 284, no == null ? 150 : 90, 26, GOLD).t(24, 340, 264, no == null ? 140 : 82, 46, WORD, yes); if (no != null) p.r(14, 444, 284, 80, 26, 0x59171410).t(24, 444, 264, 72, 34, WHITE, no); return p.f(finger, 156, no == null ? 450 : 400);
    }
    /** what the TV says to the room: a card, and under it whose turn it is or how it went */
    static Pic tell(String card, String low) { Pic p = new Pic(SCREEN).r(22, 30, 436, 110, 18, CARD).w(34, 30, 412, 102, 40, WORD, card); return low == null ? p : p.r(22, 158, 436, 84, 18, GOLD).t(34, 158, 412, 76, 44, WORD, low); }
    private static Beat[][] forehead(Words w) {
        String put = w.in("حط الجوال على جبينك واضغط جاهز"), only = w.in("الكلمة على الجوال فقط"), got = w.in("جبتوا %s"), coffee = w.in("قهوة"), camel = w.in("جمل"), team = w.in("الصقور"); Pic wait = tell(put, team), none = tell(only, got.replace("%s", "0")), one = tell(only, got.replace("%s", "1"));
        return new Beat[][] {{b(1500, wait, button(BLUE, put, w.in("جاهز"), false)), b(700, wait, button(BLUE, put, w.in("جاهز"), true)), b(1900, none, new Pic(BLUE).r(14, 60, 284, 432, 36, CARD).w(24, 60, 264, 420, 96, WORD, coffee))},
            {b(1300, none, new Pic(BLUE).r(14, 60, 284, 432, 36, CARD).w(24, 60, 264, 420, 96, WORD, coffee)), b(1500, one, says(GREEN, w.in("صح"), coffee)), b(1500, one, new Pic(BLUE).r(14, 60, 284, 432, 36, CARD).w(24, 60, 264, 420, 96, WORD, camel))},
            {b(2400, tell(w.in("خلص الوقت"), got.replace("%s", "3")), says(NIGHT, "3", w.in("خلص الوقت"))), b(2500, rank(team, "3", w.in("النجوم"), "2"), says(NIGHT, w.in("فزتوا!"), null))}};
    }
    /** `todo`: what the actor does, by the way that is chosen */
    private static Beat[][] charades(Words w, String todo) {
        String mine = w.in("الكلمة لك وحدك"), mime = w.in(todo), got = w.in("جبتوا %s"), fish = w.in("سمكة"), lion = w.in("أسد"), seen = w.in("شفتها"), right = w.in("صح"), skip = w.in("تخطّي"), team = w.in("الصقور"); Pic cover = tell(w.in("الممثل يشوف الكلمة في جواله"), w.in("سارة")), none = tell(mime, got.replace("%s", "0")), one = tell(mime, got.replace("%s", "1"));
        return new Beat[][] {{b(2600, cover, act(BLUE, mine, fish, seen, null, false)), b(700, cover, act(BLUE, mine, fish, seen, null, true))},
            {b(2300, none, act(BLUE, mime, fish, right, skip, false)), b(700, none, act(BLUE, mime, fish, right, skip, true)), b(1900, one, act(BLUE, mime, lion, right, skip, false))},
            {b(2400, tell(w.in("خلص الوقت"), got.replace("%s", "3")), says(NIGHT, "3", w.in("خلص الوقت"))), b(2500, rank(team, "3", w.in("النجوم"), "2"), says(NIGHT, w.in("فزتوا!"), null))}};
    }
    private static Beat[][] liar(Words w) {
        String topic = w.in("أغرب شي أكلته"), who = w.in("مين يكذب؟"), fahad = w.in("فهد"); int[] g = BLUE; Pic asked = tell(topic, null), vote = tell(who, null); String[] o = {fahad, w.in("نورة")};
        return new Beat[][] {{b(1500, asked, secret(g, w.in("اضغط مطوّلًا وشوف سرك"), null, null, false, true)), b(2600, asked, secret(g, null, w.in("احكِ قصة حقيقية"), topic, true, true))},
            {b(1500, asked, says(g, w.in("احكِ قصتك"), w.in("وجاوب على الأسئلة"))), b(1300, vote, list(g, who, o, -1, -1)), b(700, vote, list(g, who, o, -1, 0)), b(1600, vote, list(g, who, o, 0, -1))},
            {b(2600, tell(w.in("الكذّاب"), fahad), says(GREEN, w.in("صح"), "+1")), b(2500, rank(w.in("سارة"), "1", w.in("ماجد"), "1", fahad, "0"), says(NIGHT, "1", w.in("نقطة وحدة")))}};
    }
    static final int[] DARK = {0xFF14112E, 0xFF2A2550};
    private static Beat[][] night(Words w) {
        String who = w.in("مين الذيب؟"), one = w.in("اختر واحد الليلة"); String[] o = w(w, "فهد", "نورة", "ماجد", "ريم"); int[] g = DARK; Pic dark = new Pic(DARK).w(30, 60, 420, 140, 56, WHITE, w.in("القرية نايمة")).c(410, 50, 22, LAMP), day = tell(w.in("طلع الصباح"), who), roles = new Pic(DARK).w(30, 60, 420, 140, 44, WHITE, w.in("شوفوا أدواركم في جوالاتكم"));
        return new Beat[][] {{b(1400, roles, secret(g, w.in("اضغط مطوّلًا وشوف دورك"), null, null, false, true)), b(2500, roles, secret(g, null, w.in("أنت الحارس"), w.in("كل ليلة تحمي واحد من الذيب"), true, true))},
            {b(1100, dark, pick(g, one, o, -1, -1)), b(600, dark, pick(g, one, o, -1, 1)), b(1200, dark, pick(g, one, o, 1, -1)), b(1000, day, pick(g, who, o, -1, -1)), b(600, day, pick(g, who, o, -1, 0)), b(1200, day, pick(g, who, o, 0, -1))},
            {b(2300, tell(w.in("برا القرية: %s").replace("%s", o[0]), w.in("ذيب")), says(g, o[0], w.in("طلع هو الذيب"))), b(2400, tell(w.in("كسبت القرية"), null), says(GREEN, w.in("فزتوا!"), w.in("كسبت القرية")))}};
    }
    private static Beat[][] missing(Words w) {
        String q = w.in("في التأني ___").replace("___", "…"), word = w.in("السلامة"), whole = w.in("في التأني ___").replace("___", word), send = w.in("أرسل"), hint = w.in("الكلمة"), team = w.in("سارة"); int[] g = BLUE; Pic asked = tell(q, w.in("دور %s").replace("%s", team)), next = tell(w.in("الصديق وقت ___").replace("___", "…"), w.in("دور %s").replace("%s", w.in("فهد")));
        return new Beat[][] {{b(3200, asked, write(g, q, "", hint, send, false))}, {b(900, asked, write(g, q, "", hint, send, false)), b(1300, asked, write(g, q, word, hint, send, false)), b(700, asked, write(g, q, word, hint, send, true)), b(1500, asked, says(g, w.in("وصل جوابك"), word))},
            {b(2600, next, says(GREEN, w.in("صح"), "+1")), b(2600, rank(team, "3", w.in("فهد"), "2"), says(NIGHT, w.in("الأول"), "3"))}};
    }

    /** the letter of the round, and what the first of three people writes in the five boxes */
    static String khanatLetter(boolean en) { return l(en, "م", "M"); }
    static String[][] khanatWords(boolean en) { return en ? new String[][] {{"Monkey", "Mint", "Map", "Malta", "Mona"}, {"Mouse", "Mango", "Mug", "Morocco", "Majed"}, {"Mouse", "Melon", "Mirror", "Mexico", "Maha"}} : new String[][] {{l(en, "مها", ""), l(en, "موز", ""), l(en, "مفتاح", ""), l(en, "مصر", ""), l(en, "منى", "")}, {l(en, "ماعز", ""), l(en, "مانجو", ""), l(en, "مقص", ""), l(en, "مالطا", ""), l(en, "ماجد", "")}, {l(en, "ماعز", ""), l(en, "مشمش", ""), l(en, "مسمار", ""), l(en, "ماليزيا", ""), l(en, "محمد", "")}}; }
    static final String[] BOXES = {"حيوان", "نبات", "جماد", "بلاد", "اسم"};
    /** several boxes with their names, the first `n` written, and «أرسل» */
    static Pic form(int[] ground, String q, String[] names, String[] typed, int n, String send, boolean finger) {
        Pic p = new Pic(ground).w(14, 10, 284, 88, 34, WHITE, q);
        for (int i = 0; i < names.length; i++) { float y = 104 + i * 72; p.r(14, y, 284, 64, 16, CARD).s(26, y, 104, 58, 26, 0xA016140F, names[i]).s(136, y, 154, 58, 34, WORD, i < n ? typed[i] : ""); }
        return p.r(14, 472, 284, 68, 20, GOLD).t(24, 472, 264, 62, 36, WORD, send).f(finger, 156, 514);
    }
    private static Beat[][] khanat(boolean en, Words w) {
        String letter = khanatLetter(en), q = w.in("كلمة لكل خانة تبدأ بحرف %s").replace("%s", letter), send = w.in("أرسل"), watch = w.in("شوفوا التلفزيون"); String[] box = w(w, BOXES), me = khanatWords(en)[0], a = khanatWords(en)[1], c = khanatWords(en)[2]; int[] g = BLUE; Pic board = letters(letter, box, w.in("اكتبوا في جوالاتكم"), null), wait = says(g, watch, null);
        Pic open = new Pic(SCREEN).r(22, 20, 436, 60, 14, CARD).t(34, 20, 412, 54, 32, WORD, box[0]); String[] who = w(w, "سارة", "فهد", "نورة"), said = {me[0], a[0], c[0]}, plus = {"+10", "+5", "+5"};
        for (int i = 0; i < 3; i++) { float x = 22 + i * 149; open.r(x, 96, 138, 150, 18, i == 0 ? 0xFF7BD88F : GOLD).t(x + 6, 102, 126, 44, 26, WORD, who[i]).t(x + 6, 146, 126, 48, 32, WORD, said[i]).t(x + 6, 194, 126, 44, 28, WORD, plus[i]); }
        return new Beat[][] {{b(1600, new Pic(SCREEN).r(150, 45, 180, 180, 26, GOLD).t(150, 45, 180, 170, 120, WORD, letter), wait), b(1900, board, form(g, q, box, me, 0, send, false))},
            {b(800, board, form(g, q, box, me, 1, send, false)), b(700, board, form(g, q, box, me, 2, send, false)), b(700, board, form(g, q, box, me, 3, send, false)), b(700, board, form(g, q, box, me, 5, send, false)), b(700, board, form(g, q, box, me, 5, send, true)), b(1300, letters(letter, box, w.in("أول جواب، وباقي ثواني"), w.in("سارة")), says(g, w.in("وصل جوابك"), null))},
            {b(3000, open, wait), b(2500, rank(who[0], "50", who[1], "45", who[2], "45"), wait)}};
    }
    /** the letter with the names of its boxes beside it */
    /** the letter and its five boxes; under them the line of the TV, or whose answers were first (`first`: their name) */
    private static Pic letters(String letter, String[] box, String line, String first) {
        Pic p = new Pic(SCREEN).r(22, 16, 170, 156, 24, GOLD).t(22, 16, 170, 146, 104, WORD, letter); for (int i = 0; i < 5; i++) { float x = 210 + (i % 2) * 126, y = 16 + i / 2 * 54; p.r(x, y, i == 4 ? 248 : 122, 48, 14, CARD).t(x + 4, y, i == 4 ? 240 : 114, 43, 26, WORD, box[i]); }
        return first == null ? p.t(22, 192, 436, 56, 34, LAMP, line) : named(p, 184, 74, line, first);
    }

    /** the hidden word of «خمّن الكلمة», and the one that is tried first; the letters and the keys are Arabic in both languages, so they run right to left in both */
    static final String TRY = l(false, "رسالة", ""), HIDDEN = l(false, "سيارة", "");
    static final int[] TRIED = {2, 2, 3, 1, 3}, FOUND = {3, 3, 3, 3, 3};
    private static final String KEYS = l(false, "ابتثجحخدذرزسشصضطظعغفقكلمنهويةىء", "");
    private static int tile(int c) { return c == 3 ? 0xFF7BD88F : c == 2 ? GOLD : c == 1 ? 0xFF3A4660 : CARD; }
    private static Pic row(Pic p, boolean en, String word, int[] c, float x, float y, float d) {
        for (int i = 0; i < 5; i++) { boolean on = i < word.length(); p.r(x + (en ? 4 - i : i) * d, y, d - 5, d - 5, 8, c != null ? tile(c[i]) : on ? CARD : 0x59FFFFFF); if (on) p.t(x + (en ? 4 - i : i) * d, y, d - 5, d - 9, d * .6f, c != null && c[i] == 1 ? WHITE : WORD, word.substring(i, i + 1)); } return p;
    }
    /** the line that is written and the keys under it; the finger is on `finger`: a letter's place in the word, 5 «إدخال», -1 none */
    static Pic spell(boolean en, Words w, String typed, int[] seen, int finger) {
        Pic p = row(new Pic(SCREEN), en, typed, null, 16, 24, 57); float fx = -1, fy = 0; char now = finger >= 0 && finger < typed.length() ? typed.charAt(finger) : 0;
        for (int k = 0; k < 31; k++) {
            int c = k % 7, r = k / 7; float x = 12 + (en ? 6 - c : c) * 41.5f, y = 116 + r * 72; char ch = KEYS.charAt(k); int col = 0; if (seen != null) for (int i = 0; i < 5; i++) if (TRY.charAt(i) == ch || TRY.charAt(i) == '\u0629' && ch == '\u0647') col = Math.max(col, seen[i]);
            p.r(x, y, 38, 64, 9, tile(col)).t(x, y, 38, 58, 27, col == 1 ? WHITE : WORD, "" + ch); if (ch == now) { fx = x + 19; fy = y + 44; }
        }
        float ex = en ? 95 : 136.5f, dx = en ? 12 : 219.5f; p.r(ex, 404, 79.5f, 64, 9, GOLD).t(ex, 404, 79.5f, 58, 24, WORD, w.in("إدخال")).r(dx, 404, 79.5f, 64, 9, WORD).t(dx, 404, 79.5f, 58, 24, WHITE, w.in("حذف"));
        if (finger == 5) { fx = ex + 40; fy = 448; } return p.f(fx >= 0, fx, fy);
    }
    /** the rows on the TV: the first one with its colours or as it is typed, then the second one */
    static Pic rows(boolean en, String a, int[] ca, String b, int[] cb) { Pic p = new Pic(SCREEN); String[] t = {a, b, "", "", ""}; int[][] c = {ca, cb, null, null, null}; for (int i = 0; i < 5; i++) row(p, en, t[i], c[i], 118, 14 + i * 49, 49); return p; }
    private static Beat[][] word5(boolean en, Words w) {
        Beat[] type = new Beat[8]; type[0] = b(600, rows(en, "", null, "", null), spell(en, w, "", null, -1)); for (int i = 1; i <= 5; i++) { String t = TRY.substring(0, i); type[i] = b(500, rows(en, t, null, "", null), spell(en, w, t, null, i - 1)); }
        type[6] = b(700, rows(en, TRY, null, "", null), spell(en, w, TRY, null, 5)); type[7] = b(1000, rows(en, TRY, TRIED, "", null), spell(en, w, "", TRIED, -1));
        return new Beat[][] {{b(3000, rows(en, "", null, "", null), spell(en, w, "", null, -1))}, type, {b(2400, rows(en, TRY, TRIED, "", null), spell(en, w, "", TRIED, -1)), b(900, rows(en, TRY, TRIED, HIDDEN, null), spell(en, w, HIDDEN, TRIED, 5)), b(2400, rows(en, TRY, TRIED, HIDDEN, FOUND), says(GREEN, w.in("كفو!"), l(false, "سيارة", "")))}};
    }

    static final int[] BRICK = {0xFF6B2B22, 0xFF9A4632};
    private static Beat[][] odd(Words w) {
        String topic = w.in("الموضوع: %s").replace("%s", w.in("المشروبات")), ask = w.in("غالي ولا رخيص؟"), who = w.in("مين اللي مو معنا؟"), look = w.in("شوفوا كلماتكم في جوالاتكم"), none = w.in("نورة"); String[] o = {w.in("فهد"), none, w.in("ماجد")}; int[] g = BRICK; Pic seen = tell(look, topic), talk = turn(ask, w.in("فهد")), vote = tell(who, null);
        return new Beat[][] {{b(1300, seen, secret(g, w.in("اضغط مطوّلًا وشوف كلمتك"), null, null, false, true)), b(2400, seen, secret(g, null, w.in("قهوة"), topic, true, true))},
            {b(2300, talk, says(g, ask, w.in("اسأل %s").replace("%s", o[0]))), b(1000, vote, list(g, who, o, -1, -1)), b(700, vote, list(g, who, o, -1, 1)), b(1300, vote, list(g, who, o, 1, -1))},
            {b(2600, tell(w.in("كشفتوا السر"), w.in("اللي مو معنا: %s").replace("%s", none)), says(GREEN, w.in("كشفتوا السر"), null)), b(2500, rank(w.in("سارة"), "1", o[0], "1", o[2], "1"), says(NIGHT, "1", w.in("نقطة وحدة")))}};
    }

    // ---- the dominoes: one round for show from its first stone to its last (DominoActivity.howtoPose plays the same one)

    static final int[][][] STONES = {{{6, 6}, {1, 4}, {3, 6}, {2, 5}, {0, 2}, {5, 5}, {0, 4}}, {{4, 6}, {1, 1}, {3, 5}, {2, 2}, {1, 5}, {0, 0}, {2, 6}}};
    static final int[][] YARD = {{0, 1}, {0, 3}, {0, 5}, {0, 6}, {1, 2}, {1, 3}, {1, 6}, {2, 3}, {2, 4}, {3, 3}, {3, 4}, {4, 4}, {4, 5}, {5, 6}};
    /** the moves: `{a, b, end}`, 0 the left end and 1 the right one */
    static final int[][] MOVES = {{6, 6, 1}, {4, 6, 1}, {1, 4, 1}, {1, 1, 1}, {3, 6, 0}, {3, 5, 0}, {2, 5, 0}, {2, 2, 0}, {0, 2, 0}, {1, 5, 1}, {5, 5, 1}, {0, 0, 0}, {0, 4, 0}};
    static final int[] WOOD = {0xFF5A371E, 0xFF5A371E}; private static final int DULL = 0xFFB9AC97;
    private static final float[][][] PIPS = {{}, {{0, 0}}, {{-1, -1}, {1, 1}}, {{-1, -1}, {0, 0}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}, {{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}}};
    /** one stone, `u` a half of it; `a` is the upper half, or the left one of a stone that lies; the same to the eye in both languages, so its place counts from the left and is turned over for Arabic */
    private static Pic stone(Pic p, boolean en, float wide, float x, float y, float u, int a, int b, boolean upright, int face) {
        float w = upright ? u : 2 * u, h = upright ? 2 * u : u, g = u * .05f; p.r((en ? x : wide - x - w) + g, y + g, w - 2 * g, h - 2 * g, u * .18f, face);
        float lx = upright ? x + u * .18f : x + u - 1, ly = upright ? y + u - 1 : y + u * .18f, lw = upright ? u * .64f : 2, lh = upright ? 2 : u * .64f; p.r(en ? lx : wide - lx - lw, ly, lw, lh, 1, 0xFF8E8268);
        for (int k = 0; k < 2; k++) for (float[] d : PIPS[k == 0 ? a : b]) { float cx = x + u / 2 + (k == 1 && !upright ? u : 0) + (upright ? d[0] : -d[1]) * u * .26f, cy = y + u / 2 + (k == 1 && upright ? u : 0) + (upright ? d[1] : d[0]) * u * .26f; p.c(en ? cx : wide - cx, cy, Math.max(1.4f, u * .095f), WORD); }
        return p;
    }
    /** the table after `n` moves, whose turn it is lit; the first stone keeps its place */
    private static Pic stones(boolean en, Words w, int n, int on) {
        Pic p = new Pic(WOOD); float u = 21; String[] who = w(w, "سارة", "فهد"); int[] count = {7, 7}; for (int i = 0; i < n; i++) count[i % 2]--;
        for (int i = 0; i < 2; i++) { boolean lit = i == on; float x = 22 + i * 222; p.r(x, 18, 214, 60, 14, lit ? GOLD : 0xFF8C3227).s(x + 16, 18, 130, 54, 30, lit ? WORD : WHITE, who[i]).t(x + 150, 18, 54, 54, 32, lit ? WORD : WHITE, "" + count[i]); }
        float left = 272, right = 272 + u, y = 160; int l = 6, r = 6;
        for (int i = 0; i < n; i++) {
            int a = MOVES[i][0], b = MOVES[i][1]; boolean two = a == b; float d = two ? u : 2 * u, top = two ? y - u / 2 : y; if (i == 0) { stone(p, en, TW, left, top, u, a, b, true, CARD); continue; }
            if (MOVES[i][2] == 0) { int far = a == l ? b : a; left -= d; stone(p, en, TW, left, top, u, far, l, two, CARD); l = far; } else { int far = a == r ? b : a; stone(p, en, TW, right, top, u, r, far, two, CARD); right += d; r = far; }
        }
        return p;
    }
    /** the hand of the first player on the phone: the stones left after `n` moves, the one that fits now bright */
    private static Pic hand(boolean en, String title, String note, int n, boolean mine, boolean finger) {
        Pic p = new Pic(GREEN).w(14, 24, 284, 100, 46, WHITE, title).w(14, 400, 284, 110, 34, LAMP, note); List<int[]> h = new ArrayList<>(); for (int[] t : STONES[0]) { boolean gone = false; for (int i = 0; i < n; i++) gone |= MOVES[i][0] == t[0] && MOVES[i][1] == t[1]; if (!gone) h.add(t); }
        float u = 78, step = 94, x = 156 - (h.size() * step - 16) / 2; int[] next = n < MOVES.length ? MOVES[n] : null;
        for (int i = 0; i < h.size(); i++) { int[] t = h.get(i); boolean fits = mine && next != null && next[0] == t[0] && next[1] == t[1]; float at = x + i * step; stone(p, en, PW, at, 180, u, t[0], t[1], true, fits ? CARD : DULL); if (fits) p.f(finger, en ? at + u / 2 : PW - at - u / 2, 300); }
        return p;
    }
    private static Beat[][] domino(boolean en, Words w) {
        String sara = w.in("سارة"), mine = w.in("دورك يا %s").replace("%s", sara), his = w.in("دور %s").replace("%s", w.in("فهد")), press = w.in("اضغط حجر مضوّي"), yours = w.in("أحجارك قدامك");
        return new Beat[][] {{b(3200, stones(en, w, 8, 0), hand(en, mine, press, 8, true, false))}, {b(1300, stones(en, w, 8, 0), hand(en, mine, press, 8, true, false)), b(800, stones(en, w, 8, 0), hand(en, mine, press, 8, true, true)), b(2400, stones(en, w, 9, 1), hand(en, his, yours, 9, false, false))},
            {b(1200, stones(en, w, 12, 0), hand(en, mine, press, 12, true, true)), b(1500, stones(en, w, 13, -1), says(GREEN, w.in("كسبت الجولة"), null)), b(2600, rank(sara, "8", w.in("فهد"), "0"), says(GREEN, w.in("كسبت الجولة"), w.in("نقاطك: %s").replace("%s", "8")))}};
    }

    /** where part `i` of the goal stands, counted from the left in both languages: an Arabic picture is turned round as a whole, the goal never is */
    private static int spot(boolean en, int i) { return en ? i : 2 - i; }
    /** one goal on the small TV: the ball and the keeper in their parts, -1 neither yet */
    private static Pic net(Words w, boolean en, int ball, int keeper, String line) {
        Pic p = new Pic(DARK).t(20, 8, 440, 62, 42, WHITE, line).r(66, 74, 348, 124, 6, WHITE).r(72, 80, 336, 118, 2, DARK[1]);
        for (int i = 0; i < 3; i++) { boolean on = i == ball; p.r(72 + spot(en, i) * 114, 204, 108, 44, 12, on ? CARD : SOFT).t(72 + spot(en, i) * 114, 204, 108, 40, 28, on ? WORD : WHITE, num(en, i + 1)); }
        int kept = spot(en, keeper), shot = spot(en, ball);
        for (int i = -1; i < 2 && keeper >= 0; i++) if (i != 0) p.r(116 + kept * 114 + i * 26, 118, 20, 44, 9, GOLD); if (keeper >= 0) p.c(126 + kept * 114, 130, 20, GOLD).r(108 + kept * 114, 150, 36, 48, 8, HIVE_BLUE);
        if (ball >= 0) p.c(126 + shot * 114, ball == keeper ? 166 : 130, 15, CARD); return p;
    }
    /** the phone's three places */
    private static Pic parts(Words w, boolean en, String q, int picked, int finger) {
        Pic p = new Pic(DARK).w(14, 20, 284, 120, 44, WHITE, q); for (int i = 0; i < 3; i++) { float x = 14 + spot(en, i) * 97; boolean on = i == picked; p.r(x, 160, 90, 250, 20, on ? CARD : SOFT).t(x, 230, 90, 100, 60, on ? WORD : WHITE, num(en, i + 1)).f(i == finger, x + 45, 330); }
        return p.r(14, 436, 284, 96, 26, GOLD).t(24, 436, 264, 90, 44, WORD, w.in("جاهز")).f(finger == 3, 156, 490);
    }
    private static String num(boolean en, int n) { return en ? "" + n : "" + (char) ('\u0660' + n); }
    private static Beat[][] penalty(boolean en, Words w) {
        String q = w.in("وين تروح الكرة؟"), all = w.in("اختاروا من جوالاتكم"); Pic open = net(w, en, -1, -1, all);
        return new Beat[][] {{b(3000, open, parts(w, en, q, -1, -1))}, {b(900, open, parts(w, en, q, -1, 2)), b(900, open, parts(w, en, q, 2, 3)), b(1500, open, says(DARK, w.in("جاهز"), w.in("شوفوا التلفزيون")))},
            {b(2300, net(w, en, 2, 2, w.in("صدّة!")), says(DARK, w.in("صدّة!"), null)), b(2300, net(w, en, 2, 0, w.in("هدف!")), says(GREEN, w.in("هدف!"), null))}};
    }

    // ---- the hidden word: one board for show (LinkActivity.howtoPose lays the same one)

    static final String[] BOARD = {"جمل", "كرسي", "تفاح", "أسد", "شاي", "قهوة", "بيت", "سمكة", "خيمة", "عسل", "قطة", "رمل", "مفتاح", "موج", "كتاب", "موز", "كرة", "شمس", "باب", "حليب", "قمر", "عنب", "مظلة", "نملة", "تمر"};
    /** whose each word is: 1 and 2 the teams, 3 the forbidden one, 0 nobody's; the clue `SEA` links `LINKED` */
    static final int[] KINDS = {1, 2, 0, 1, 2, 2, 1, 1, 0, 0, 1, 3, 2, 1, 2, 0, 2, 1, 2, 0, 1, 0, 2, 1, 0}, LINKED = {7, 13};
    static final String SEA = "بحر"; private static final int[] INK = {0xFFC9AE7C, 0xFF2B6CB0, 0xFFC0432F, 0xFF17151A}, TABLE = {0xFF543521, 0xFF543521}; private static final int PAPER = 0xFFE6DAC0;
    /** the 25 cards; `key`: all of them in their colours, else those of `LINKED` that are open; `all`: every word of the first team is open */
    private static Pic cards(Pic p, String[] words, boolean key, int open, boolean all, float x, float y, float w, float h, float size, int finger) {
        for (int i = 0; i < 25; i++) {
            int k = KINDS[i]; boolean on = key || all && k == 1; for (int j = 0; j < open; j++) on |= LINKED[j] == i; float cx = x + i % 5 * w, cy = y + i / 5 * h; p.r(cx + 1.5f, cy + 1.5f, w - 3, h - 3, 7, on ? INK[k] : PAPER);
            if (words != null) p.t(cx + 2, cy + 1, w - 4, h - 6, size, on && k > 0 ? WHITE : WORD, words[i]); if (i == finger) p.f(true, cx + w / 2, cy + h * .7f);
        }
        return p;
    }
    /** the table on the TV, with the captain's word and number over it once they are said */
    private static Pic board(String[] words, String over, String clue, int open, boolean all) { Pic p = new Pic(TABLE); if (clue == null) p.t(20, 6, 440, 44, 28, LAMP, over); else p.r(130, 8, 170, 42, 10, CARD).t(134, 8, 162, 38, 28, WORD, clue).r(306, 8, 44, 42, 10, INK[1]).t(306, 8, 44, 38, 28, WHITE, "" + LINKED.length); return cards(p, words, false, open, all, 20, 56, 88, 41, 21, -1); }
    private static Beat[][] link(boolean en, Words w) {
        String[] words = w(w, BOARD); String team = w.in("الصقور"), sea = w.in(SEA), begin = w.in("دور %s").replace("%s", team), blue = w.in("كلمات فريقك بالأزرق"), ask = w.in("كلمة وحدة، وكم كلمة؟"), send = w.in("أرسل"), won = w.in("الفوز من نصيب %s").replace("%s", team); Pic start = board(words, begin, null, 0, false), said = board(words, null, sea, 0, false), one = board(words, null, sea, 1, false), two = board(words, null, sea, 2, false);
        Pic key = cards(new Pic(TABLE).w(14, 14, 284, 100, 40, WHITE, blue), null, true, 0, false, 14, 130, 56.8f, 72, 20, -1), open = clue(ask, "", false, send, false);
        return new Beat[][] {{b(3300, start, key)}, {b(900, start, open), b(900, start, clue(ask, sea, false, send, false)), b(900, start, clue(ask, sea, true, send, false)), b(700, start, clue(ask, sea, true, send, true)), b(1500, said, says(TABLE, sea, "" + LINKED.length))},
            {b(900, said, team(words, sea, 0, LINKED[0])), b(900, one, team(words, sea, 1, -1)), b(800, one, team(words, sea, 1, LINKED[1])), b(1100, two, team(words, sea, 2, -1)), b(2300, board(words, won, null, 2, true), says(GREEN, w.in("فزتوا!"), null))}};
    }
    /** the captain's part: the word, how many it links, «أرسل» */
    private static Pic clue(String ask, String word, boolean number, String send, boolean finger) {
        Pic p = new Pic(TABLE).w(14, 24, 284, 110, 40, WHITE, ask).r(14, 150, 284, 96, 22, CARD).t(24, 150, 264, 88, 52, WORD, word); for (int i = 0; i < 4; i++) { boolean on = number && i + 1 == LINKED.length; p.r(14 + i * 72, 270, 66, 80, 18, on ? INK[1] : 0x59171410).t(14 + i * 72, 270, 66, 74, 40, WHITE, "" + (i + 1)); }
        return p.r(14, 376, 284, 96, 24, GOLD).t(24, 376, 264, 88, 44, WORD, send).f(finger, 156, 436);
    }
    /** the phone of the others of the team: the clue and the words to touch */
    private static Pic team(String[] words, String sea, int open, int finger) { return cards(new Pic(TABLE).r(14, 24, 200, 84, 18, CARD).t(20, 24, 188, 76, 44, WORD, sea).r(222, 24, 76, 84, 18, INK[1]).t(222, 24, 76, 76, 48, WHITE, "" + LINKED.length), words, false, open, false, 6, 130, 60, 78, 21, finger); }

    // ---- the engine's games: one round for show of each kind of question (EngineGameActivity.howtoPose draws the same one)

    /** `{the question, its parts…}` of a kind: the answers to choose from (the right one is `RIGHT`), the things in their order, or the pairs one after the other */
    static String[] sample(String kind, Words w) {
        switch (kind) {
            case "tf": return w(w, "الشمس تطلع من الشرق", "صح", "غلط");
            case "odd": return w(w, "أي واحد ما يشبه الباقين؟", "تفاح", "كرسي", "موز", "عنب");
            case "order": return w(w, "رتّبها من الأصغر للأكبر", "نملة", "قطة", "جمل");
            case "pairs": return w(w, "وين يعيش كل واحد؟", "سمكة", "البحر", "جمل", "الصحراء", "أسد", "الغابة");
            case "word": return w(w, "وش عاصمة السعودية؟", "الرياض");
            case "blank": return w(w, "في التأني ___", "السلامة");
            case "closest": return w(w, "كم متر طول برج المملكة؟", "302");
            case "draw": return w(w, "شمس", "شمس");
            case "buzz": return w(w, "شجرة يطلع منها التمر", "النخلة");
            case "vote": return w(w, "مين أكثر واحد يضحك؟");
            default: return w(w, "وش عاصمة السعودية؟", "جدة", "الرياض", "الدمام", "أبها");
        }
    }
    /** the place of the right answer in `sample`, for the kinds that are chosen from */
    static int right(String kind) { return kind.equals("tf") ? 0 : 1; }
    /** how three things are shown when their order is asked: what stands first is the second one, then the third, then the first (GameEngine.shown) */
    static final int[] SHUFFLED = {1, 2, 0};
    /** things to press one after the other: the first `n` of `order` have their number */
    static Pic order(int[] ground, String q, String[] o, int[] order, int n, String send, int finger) {
        Pic p = new Pic(ground).r(14, 20, 284, 120, 24, CARD).w(26, 20, 260, 112, 36, WORD, q);
        for (int i = 0; i < o.length; i++) { float y = 156 + i * 96; int at = -1; for (int k = 0; k < n; k++) if (order[k] == i) at = k; p.r(14, y, 284, 86, 22, at >= 0 ? GOLD : CARD).t(76, y, 210, 78, 40, WORD, o[i]); if (at >= 0) p.c(48, y + 43, 22, WORD).t(26, y + 18, 44, 46, 30, WHITE, "" + (at + 1)); if (i == finger) p.f(true, 210, y + 60); }
        return p.r(14, 456, 284, 80, 22, GOLD).t(24, 456, 264, 72, 40, WORD, send).f(finger == o.length, 156, 508);
    }
    private static Beat[][] engine(String kind, boolean bank, boolean en, Words w) {
        if (kind.equals("draw")) return draw(en, w);
        String[] a = sample(kind, w); String q = a[0], yes = w.in("صح"), send = w.in("أرسل"), sent = w.in("وصل جوابك"), sara = w.in("سارة"); int[] g = BLUE; Pic asked, out, ok = says(GREEN, yes, null); Beat[] see, act;
        Beat end = b(2600, bank ? rank(w.in("الفريق كله"), "3") : kind.equals("vote") ? rank(sara, "1", w.in("نورة"), "1", w.in("فهد"), "0") : kind.equals("buzz") ? rank(sara, "3", w.in("فهد"), "0", w.in("نورة"), "0") : rank(sara, "3", w.in("فهد"), "2", w.in("نورة"), kind.equals("closest") ? "1" : "0"), bank ? ok : says(NIGHT, w.in("الأول"), null));
        switch (kind) {
            case "choose": case "odd": {
                String[] o = Arrays.copyOfRange(a, 1, 5); asked = asks(q, o, -1); out = asks(q, o, 1); see = new Beat[] {b(3400, asked, pick(g, q, o, -1, -1))};
                act = new Beat[] {b(900, asked, pick(g, q, o, -1, -1)), b(700, asked, pick(g, q, o, -1, 1)), b(1700, asked, pick(g, q, o, 1, -1)), b(1200, asked, pick(g, q, o, 1, -1))}; break;
            }
            case "tf": case "vote": {
                boolean vote = kind.equals("vote"); String[] o = vote ? w(w, "فهد", "نورة") : new String[] {a[1], a[2]}; asked = vote ? tell(q, null) : asks(q, o, -1); out = vote ? turn(q, o[0]) : asks(q, o, 0); if (vote) ok = says(GREEN, "+1", null); see = new Beat[] {b(3200, asked, list(g, q, o, -1, -1))};
                act = new Beat[] {b(900, asked, list(g, q, o, -1, -1)), b(700, asked, list(g, q, o, -1, 0)), b(2400, asked, list(g, q, o, 0, -1))}; break;
            }
            case "order": case "pairs": {
                boolean two = kind.equals("pairs"); String[] o = new String[3], shown = new String[3], all = new String[two ? 6 : 3];
                for (int i = 0; i < 3; i++) { o[i] = two ? a[2 + 2 * i] : a[1 + i]; } for (int i = 0; i < 3; i++) shown[i] = o[SHUFFLED[i]];
                String[] open = new String[all.length]; for (int i = 0; i < 3; i++) if (two) { all[2 * i] = a[1 + 2 * i]; all[2 * i + 1] = shown[i]; open[2 * i] = a[1 + 2 * i]; open[2 * i + 1] = o[i]; } else { all[i] = shown[i]; open[i] = (i + 1) + ". " + o[i]; }
                asked = things(q, all, false); out = things(q, open, true); int[] press = {2, 0, 1}; see = new Beat[] {b(3200, asked, order(g, q, shown, press, 0, send, -1))};
                act = new Beat[] {b(700, asked, order(g, q, shown, press, 0, send, -1)), b(800, asked, order(g, q, shown, press, 1, send, 2)), b(800, asked, order(g, q, shown, press, 2, send, 0)), b(800, asked, order(g, q, shown, press, 3, send, 1)), b(700, asked, order(g, q, shown, press, 3, send, 3)), b(1300, asked, says(g, sent, null))}; break;
            }
            case "buzz": {
                String me = w.in("أنا!"); asked = tell(q, w.in("أسرعكم يجاوب")); Pic mine = turn(q, w.in("سارة تجاوب")); out = asks(q, null, a[1]); see = new Beat[] {b(3200, asked, button(g, w.in("تعرف الجواب؟"), me, false))};
                act = new Beat[] {b(900, asked, button(g, w.in("تعرف الجواب؟"), me, false)), b(700, asked, button(g, w.in("تعرف الجواب؟"), me, true)), b(2700, mine, says(g, w.in("أنت الأول"), w.in("جاوب بصوت عالي")))}; break;
            }
            case "closest": {
                String n = written("closest")[0]; asked = asks(q, w.in("اكتبوا أقرب رقم في جوالاتكم"), null); out = asks(q, null, a[1]); ok = says(GREEN, w.in("الأقرب"), null); see = new Beat[] {b(3000, asked, keys(en, g, q, "", send, -1))}; act = new Beat[6];
                for (int i = 0; i < 3; i++) act[i] = b(700, asked, keys(en, g, q, n.substring(0, i + 1), send, n.charAt(i) - '0')); act[3] = b(600, asked, keys(en, g, q, n, send, -1)); act[4] = b(700, asked, keys(en, g, q, n, send, 10)); act[5] = b(1500, asked, says(g, sent, n)); break;
            }
            default: {   // word, blank
                String open = q.replace("___", "…"), hint = w.in("إجابتك"); asked = asks(open, w.in("اكتبوا الجواب في جوالاتكم"), null); out = asks(q.replace("___", a[1]), null, a[1]); see = new Beat[] {b(3200, asked, write(g, open, "", hint, send, false))};
                act = new Beat[] {b(900, asked, write(g, open, "", hint, send, false)), b(1300, asked, write(g, open, a[1], hint, send, false)), b(700, asked, write(g, open, a[1], hint, send, true)), b(1500, asked, says(g, sent, a[1]))};
            }
        }
        return new Beat[][] {see, act, {b(2800, out, ok), end}};
    }
    /** a question over three things, or over three pairs in two columns; `lit` once they are right */
    private static Pic things(String q, String[] o, boolean lit) {
        Pic p = new Pic(SCREEN).r(22, 16, 436, 70, 16, CARD).w(34, 16, 412, 64, 32, WORD, q); boolean two = o.length == 6; for (int i = 0; i < o.length; i++) { float x = two ? 22 + i % 2 * 222 : 22, y = 98 + (two ? i / 2 : i) * 54; p.r(x, y, two ? 214 : 436, 46, 12, lit ? GOLD : DIM).t(x + 8, y, two ? 198 : 420, 42, 27, lit ? WORD : WHITE, o[i]); } return p;
    }

    /** the numbers three people write */
    static String[] written(String id) { return id.equals("closest") ? new String[] {"300", "280", "350"} : new String[] {"56", "56", "54"}; }
    private static Beat[][] ask(String id, Words w) {
        Ask a = question(id, false, w); String q = a.text[0], right = w.in("صح"), plus = "+3"; String[] o = a.opts(); boolean typed = id.equals("maths") || id.equals("closest"); boolean heard = id.equals("reciter"); int[] g = id.equals("quran-verse") || heard ? GREEN : BLUE;
        Beat end = b(3000, rank(w.in("سارة"), "3", w.in("فهد"), "2", w.in("نورة"), id.equals("closest") ? "1" : "0"), says(NIGHT, w.in("الأول"), "3"));
        if (!typed) { Pic asked = heard ? wave(q) : asks(q, o, -1); return new Beat[][] {{b(3400, asked, pick(g, q, o, -1, -1))}, {b(900, asked, pick(g, q, o, -1, -1)), b(700, asked, pick(g, q, o, -1, 1)), b(1700, asked, pick(g, q, o, 1, -1)), b(1200, asked, pick(g, q, o, 1, -1))}, {b(2800, told(fastest(w, "2.4"), q, o, a.right, null), says(GREEN, right, plus)), end}}; }
        String me = written(id)[0], send = w.in("أرسل"); boolean en = !w.in("أرسل").equals("أرسل"); Pic asked = asks(q, w.in(id.equals("closest") ? "اكتبوا أقرب رقم في جوالاتكم" : "اكتبوا الجواب في جوالاتكم"), null), empty = keys(en, g, q, "", send, -1); Beat[] type = new Beat[me.length() + 3];
        for (int i = 0; i < me.length(); i++) type[i] = b(700, asked, keys(en, g, q, me.substring(0, i + 1), send, me.charAt(i) - '0'));
        type[me.length()] = b(600, asked, keys(en, g, q, me, send, -1)); type[me.length() + 1] = b(700, asked, keys(en, g, q, me, send, 10)); type[me.length() + 2] = b(1700, asked, says(g, w.in("وصل جوابك"), me));
        return new Beat[][] {{b(3000, asked, empty)}, type, {b(2800, id.equals("closest") ? asks(q, null, a.opts()[a.right]) : told(fastest(w, "2.4"), q, null, -1, a.opts()[a.right]), id.equals("closest") ? says(GREEN, w.in("الأقرب"), plus) : says(GREEN, right, plus)), end}};
    }

    private static Beat[][] quiz(Words w) {
        String q = w.in("وش عاصمة السعودية؟"); String[] o = w(w, "جدة", "الرياض", "الدمام", "أبها"); Pic asked = asks(q, o, -1);
        return new Beat[][] {{b(3600, asked, four(o, -1, -1))},
            {b(1000, asked, four(o, -1, -1)), b(700, asked, four(o, -1, 1)), b(1700, asked, four(o, 1, -1)), b(1200, asked, four(o, 1, -1))},
            {b(2800, told(fastest(w, "5.0"), q, o, 1, null), says(GREEN, w.in("صح"), "+875")), b(3300, rank(w.in("سارة"), "875", w.in("فهد"), "825", w.in("نورة"), "0"), says(NIGHT, w.in("الأول"), "875"))}};
    }
    private static Beat[][] hive(boolean en, Words w) {
        String all = l(en, "سبعمدكفحرخطلنقهوجشزيغصتضذ", "SBAMDKFHRCTLPQGWJIZYEONUV"), letter = w.in("حرف %s").replace("%s", l(en, "ن", "P")), me = w.in("أنا!"), team = w.in("فريقك"); Pic board = hive(all, 3, false);
        Pic asked = new Pic(GAP).r(22, 60, 436, 150, 18, CARD).w(34, 60, 412, 142, 40, WORD, w.in("شجرة يطلع منها التمر"));
        return new Beat[][] {{b(1900, hive(all, 1, false), says(HIVE, team, null)), b(2300, board, says(HIVE, team, null))},
            {b(1500, asked, button(HIVE, letter, me, false)), b(700, asked, button(HIVE, letter, me, true)), b(3300, turn(w.in("شجرة يطلع منها التمر"), w.in("سارة تجاوب")), says(HIVE, w.in("أنت الأول"), w.in("جاوب بصوت عالي")))},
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
