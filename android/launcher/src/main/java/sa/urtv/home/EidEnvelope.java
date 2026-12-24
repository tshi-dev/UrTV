package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;

/**
 * The envelopes of «العيدية» (24 Dec 2026, the approved pictures ideas-six/eidiya; their make.py has the same measures): eight of our own patterns, drawn by hand from plain shapes on a body of
 * 200 x 320. Each is drawn once into a bitmap of the size it is shown at, never on the UI thread; whoever asks lets it go. No picture file, no blur, nothing that moves (EidOpening moves them).
 */
final class EidEnvelope {
    private EidEnvelope() { }

    /** the body, and the room around it for the ring, the shadow, the open flap and the card: in the envelope's own measure */
    static final float W = 200, H = 320, SIDE = 22, UP = 92, DOWN = 26;

    private static final int CREAM = 0xFFFFFDF6, INK = 0xFF17150F, GOLD = 0xFFD9A441;

    /** each envelope's own colour: its flap is a shade of it (نجدي، روشان، سدو، نخلة، خوص، عسيري، ورد طائفي، شماغ) */
    static final int[] BASE = {0xFFA9683C, 0xFF1F6F78, 0xFF8E2A22, 0xFF23406E, 0xFFB98A3B, 0xFF1E5C97, 0xFFC4486A, 0xFFB3202A};

    static String name(int i) {
        switch (i) {
            case 0: return S.t("نجدي");
            case 1: return S.t("روشان");
            case 2: return S.t("سدو");
            case 3: return S.t("نخلة");
            case 4: return S.t("خوص");
            case 5: return S.t("عسيري");
            case 6: return S.t("ورد طائفي");
            default: return S.t("شماغ");
        }
    }

    /** what is written on a card: a number with its small word under it, or a few words ({@code small} null) */
    static final class Words {
        final String large, small;
        Words(String large, String small) { this.large = large; this.small = small; }
    }

    // ---------------------------------------------------------------- one envelope of the row

    /** @param k  px of the screen for one of its own; {@code card} null: closed, with its seal */
    static Bitmap draw(int i, float k, Words card, Typeface display, Typeface medium) {
        Bitmap b = Bitmap.createBitmap(Math.round((W + 2 * SIDE) * k), Math.round((UP + H + DOWN) * k), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, k);
        v.c.translate(SIDE, UP);
        v.shadow(3, 10, 197, 328, 16, .20f);
        if (card == null) {
            int all = v.layer();
            v.pattern(i);
            v.path().moveTo(0, 0); v.t.lineTo(W, 0); v.t.lineTo(W, 18); v.t.lineTo(110, 98); v.t.quadTo(100, 107, 90, 98); v.t.lineTo(0, 18); v.t.close();
            v.fill(shade(BASE[i], .88f));
            v.path().moveTo(0, 18); v.t.lineTo(90, 98); v.t.quadTo(100, 107, 110, 98); v.t.lineTo(W, 18);
            v.line(0x40000000, 3);
            v.path().addRoundRect(0, 0, W, H, 14, 14, Path.Direction.CW);
            v.only(all);
            v.seal(100, 98, 23);
            return b;
        }
        int dark = shade(BASE[i], .72f);
        v.path().moveTo(8, 6); v.t.lineTo(92, -84); v.t.quadTo(100, -92, 108, -84); v.t.lineTo(192, 6); v.t.close();
        v.fill(dark);
        v.round(0, 0, W, 40, 14, dark);
        v.round(14, -68, 186, 120, 10, CREAM);
        v.path().addRoundRect(21, -61, 179, 107, 6, 6, Path.Direction.CW);
        v.line(GOLD, 1.6f);
        if (card.small != null) {
            v.text(card.large, display, 62, INK, 100, -78, 140, 104, 1);
            v.text(card.small, medium, 25, 0xFF6B5A33, 100, -2, 120, 44, 1);
        } else v.text(card.large, display, 38, INK, 100, -64, 134, 108, 2);
        int all = v.layer();
        v.pattern(i);
        v.path().moveTo(0, 22); v.t.lineTo(88, 92); v.t.quadTo(100, 101, 112, 92); v.t.lineTo(W, 22); v.t.lineTo(W, 306); v.t.quadTo(W, H, 186, H); v.t.lineTo(14, H); v.t.quadTo(0, H, 0, 306); v.t.close();
        v.only(all);
        v.path().moveTo(0, 22); v.t.lineTo(88, 92); v.t.quadTo(100, 101, 112, 92); v.t.lineTo(W, 22);
        v.line(0x47000000, 2.5f);
        return b;
    }

    /** an empty place while the cards are written: a dashed outline and a plus */
    static Bitmap empty(float k, int fill, int mark) {
        Bitmap b = Bitmap.createBitmap(Math.round((W + 2 * SIDE) * k), Math.round((UP + H + DOWN) * k), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, k);
        v.c.translate(SIDE, UP);
        v.round(1.5f, 1.5f, W - 1.5f, H - 1.5f, 14, fill);
        v.path().addRoundRect(1.5f, 1.5f, W - 1.5f, H - 1.5f, 14, 14, Path.Direction.CW);
        v.p.setPathEffect(new DashPathEffect(new float[] {13, 11}, 0));
        v.line(mark & 0xFFFFFF | 0x73000000, 3.2f);
        v.p.setPathEffect(null);
        v.path().moveTo(78, 160); v.t.lineTo(122, 160); v.t.moveTo(100, 138); v.t.lineTo(100, 182);
        v.line(mark & 0xFFFFFF | 0xBF000000, 5.5f);
        return b;
    }

    // ---------------------------------------------------------------- the large one that opens (EidOpening), its parts in px of 1920 x 1080

    /** the large body's width, how much of its own measure one px is, and the line its flap hangs on */
    static final int BIG = 780, HINGE = 700, CARD_W = 720, CARD_H = 760, CARD_TOP = 150, TIP = 78, SEAL = 72, SHUT = 262;
    private static final float K = BIG / W;

    /** the envelope's inside: behind the card, and behind the front where it is cut */
    static int inside(int i) { return shade(BASE[i], .62f); }

    /** the open flap behind the card, from {@link #TIP} to the hinge */
    static Bitmap back(int i, float s) {
        Bitmap b = Bitmap.createBitmap(Math.round(BIG * s), Math.round((HINGE - TIP) * s), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, s);
        v.path().moveTo(0, HINGE - TIP); v.t.lineTo(350, 96 - TIP); v.t.quadTo(390, 62 - TIP, 430, 96 - TIP); v.t.lineTo(BIG, HINGE - TIP); v.t.close();
        v.fill(inside(i));
        return b;
    }

    /** the flap while it is shut, its seal at its point: from the hinge down */
    static Bitmap shut(int i, float s) {
        Bitmap b = Bitmap.createBitmap(Math.round(BIG * s), Math.round((SHUT + SEAL) * s), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, s);
        v.path().moveTo(0, 0); v.t.lineTo(351, SHUT - 18); v.t.quadTo(390, SHUT + 9, 429, SHUT - 18); v.t.lineTo(BIG, 0); v.t.close();
        v.fill(shade(BASE[i], .88f));
        v.path().moveTo(0, 0); v.t.lineTo(351, SHUT - 18); v.t.quadTo(390, SHUT + 9, 429, SHUT - 18); v.t.lineTo(BIG, 0);
        v.line(0x40000000, 6);
        v.seal(390, SHUT - 6, SEAL);
        return b;
    }

    /** the front, its pattern large, cut where the card goes in: from the hinge to the screen's foot */
    static Bitmap front(int i, float s) {
        Bitmap b = Bitmap.createBitmap(Math.round(BIG * s), Math.round((1082 - HINGE) * s), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, s * K);
        int all = v.layer();
        v.c.save();
        v.c.translate(0, -92);
        v.pattern(i);
        v.c.restore();
        v.path().moveTo(0, 0); v.t.lineTo(88, 34); v.t.quadTo(100, 39, 112, 34); v.t.lineTo(W, 0); v.t.lineTo(W, H); v.t.lineTo(0, H); v.t.close();
        v.only(all);
        v.path().moveTo(0, 0); v.t.lineTo(88, 34); v.t.quadTo(100, 39, 112, 34); v.t.lineTo(W, 0);
        v.line(0x40000000, 1.6f);
        return b;
    }

    /** the card: «عيدك مبارك», and the amount or the words as large as they can be */
    static Bitmap card(float s, String hello, Words w, Typeface display, Typeface medium) {
        Bitmap b = Bitmap.createBitmap(Math.round(CARD_W * s), Math.round(CARD_H * s), Bitmap.Config.ARGB_8888);
        Pen v = new Pen(b, s);
        v.round(0, 0, CARD_W, CARD_H, 30, CREAM);
        v.path().addRoundRect(22, 22, CARD_W - 22, CARD_H + 40, 18, 18, Path.Direction.CW);
        v.line(GOLD, 4);
        for (int i = 0; i < 13; i++) v.diamond(60 + i * 50, 56, 8, GOLD);
        v.text(hello, medium, 54, 0xFF8A5A12, CARD_W / 2f, 96, 620, 100, 1);
        if (w.small != null) {
            v.text(w.large, display, 230, INK, CARD_W / 2f, 120, 600, 380, 1);
            v.text(w.small, display, 92, INK, CARD_W / 2f, 390, 560, 170, 1);
        } else v.text(w.large, display, 170, INK, CARD_W / 2f, 196, 628, 344, 2);
        return b;
    }

    static int shade(int c, float f) { return 0xFF000000 | (int) ((c >> 16 & 255) * f) << 16 | (int) ((c >> 8 & 255) * f) << 8 | (int) ((c & 255) * f); }

    /** the largest size, at most {@code size}, at which the words stand whole in {@code w} x {@code h} on no more than {@code lines} lines, no word cut in two */
    static StaticLayout fit(String s, TextPaint t, float size, int w, float h, int lines) {
        for (; ; size *= .96f) {
            t.setTextSize(size);
            StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), t, w).setAlignment(Layout.Alignment.ALIGN_CENTER).setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).setIncludePad(false).setLineSpacing(0, .92f).build();
            float word = 0;
            for (String one : s.split(" ")) word = Math.max(word, t.measureText(one));
            if (size < 2 || word <= w && l.getLineCount() <= lines && l.getHeight() <= h) return l;
        }
    }

    /** a canvas and what it is drawn with, in the drawing's own measure */
    private static final class Pen {
        final Canvas c;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path t = new Path();
        private final float k;

        Pen(Bitmap b, float k) { c = new Canvas(b); this.k = k; c.scale(k, k); }

        Path path() { t.reset(); return t; }
        void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawPath(t, p); }
        void line(int color, float w) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color); c.drawPath(t, p); }
        void rect(float x, float y, float w, float h, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawRect(x, y, x + w, y + h, p); }
        void round(float l, float t, float r, float b, float turn, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawRoundRect(l, t, r, b, turn, turn, p); }
        void circle(float x, float y, float r, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawCircle(x, y, r, p); }
        void three(float x, float y, float w, float up, int color) { path().moveTo(x, y); t.lineTo(x + w, y); t.lineTo(x + w / 2, y - up); t.close(); fill(color); }
        void diamond(float x, float y, float r, int color) { path().moveTo(x, y - r); t.lineTo(x + r, y); t.lineTo(x, y + r); t.lineTo(x - r, y); t.close(); fill(color); }

        void seal(float x, float y, float r) {
            circle(x, y, r, GOLD);
            path().addCircle(x, y, r * .8f, Path.Direction.CW);
            line(0xFFFFF3CF, r * .078f);
            diamond(x, y, r * .39f, CREAM);
        }

        /** a soft shadow without a blur: the same shape a few times, each a little smaller */
        void shadow(float l, float t, float r, float b, float turn, float alpha) {
            int one = Math.round(255 * alpha / 7) << 24;
            for (int i = 0; i < 8; i++) { float out = 13 - i * 3.2f; round(l - out, t - out, r + out, b + out, Math.max(4, turn + out), one); }
        }

        int layer() { return c.saveLayer(null, null); }

        /** of what was drawn since {@link #layer}, only what is inside the path stays, its edge smooth */
        void only(int layer) {
            t.setFillType(Path.FillType.INVERSE_WINDING);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            fill(0xFF000000);
            p.setXfermode(null);
            t.setFillType(Path.FillType.WINDING);
            c.restoreToCount(layer);
        }

        /** in the middle of the room from {@code top}, {@code h} high; measured in the screen's own px, for letters are not scaled drawings */
        void text(String s, Typeface face, float size, int color, float x, float top, float w, float h, int lines) {
            TextPaint q = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            q.setTypeface(face);
            q.setColor(color);
            int room = Math.round(w * k);
            StaticLayout l = fit(s, q, size * k, room, h * k, lines);
            c.save();
            c.translate(x, top);
            c.scale(1 / k, 1 / k);
            c.translate(-room / 2f, (h * k - l.getHeight()) / 2);
            l.draw(c);
            c.restore();
        }

        // -------------------------------------------------------- the eight, each on 200 x 320

        void pattern(int i) {
            switch (i) {
                case 0: najdi(); break;
                case 1: roshan(); break;
                case 2: sadu(); break;
                case 3: palm(); break;
                case 4: khous(); break;
                case 5: asiri(); break;
                case 6: rose(); break;
                default: shemagh();
            }
        }

        /** a mud house of Najd: rows of triangles, gypsum lines, a carved door */
        private void najdi() {
            int cream = 0xFFF6EAD2, dark = 0xFF6E3F22;
            rect(0, 0, 200, 320, 0xFFA9683C);
            for (int y = 136; y <= 172; y += 36) for (int i = 0; i < 8; i++) three(i * 25 + 4, y, 17, 15, dark);
            rect(0, 180, 200, 4, cream);
            rect(0, 188, 200, 2, cream);
            rect(62, 214, 76, 106, dark);
            rect(68, 220, 64, 100, 0xFFC98A4B);
            for (int y = 232; y <= 310; y += 26) rect(68, y, 64, 3, dark);
            for (int x = 80; x <= 120; x += 20) for (int y = 245; y <= 297; y += 26) circle(x, y, 4.5f, cream);
            for (int x = 18; x <= 152; x += 134) for (int j = 0; j < 2; j++) for (int y = 226; y <= 266; y += 20) three(x + j * 15, y, 13, 12, cream);
            rect(0, 300, 56, 4, cream);
            rect(144, 300, 56, 4, cream);
        }

        /** the wooden windows of old Jeddah */
        private void roshan() {
            int light = 0xFFBFE0DC;
            rect(0, 0, 200, 320, 0xFF1F6F78);
            for (int i = 0; i < 3; i++) {
                float x = 14 + i * 60;
                Path arch = new Path();
                arch.moveTo(x, 300); arch.lineTo(x, 160); arch.arcTo(x, 134, x + 52, 186, 180, 180, false); arch.lineTo(x + 52, 300); arch.close();
                path().addPath(arch);
                fill(0xFF174F56);
                c.save();
                c.clipPath(arch);
                path();
                for (int a = -1; a < 8; a++) { t.moveTo(x - 40 + a * 13, 300); t.lineTo(x + 40 + a * 13, 110); t.moveTo(x + 40 + a * 13, 300); t.lineTo(x - 40 + a * 13, 110); }
                line(light & 0xFFFFFF | 0xD9000000, 2.4f);
                c.restore();
                path().addPath(arch);
                line(light, 4);
            }
            rect(0, 304, 200, 5, light);
        }

        /** the Bedouin weave */
        private void sadu() {
            int red = 0xFF8E2A22, dark = 0xFF1B120D, light = 0xFFF6EBDD, bright = 0xFFD9822B;
            rect(0, 0, 200, 320, red);
            for (int y = 112; y <= 262; y += 150) { rect(0, y, 200, 5, light); rect(0, y + 8, 200, 30, dark); rect(0, y + 41, 200, 5, light); }
            for (int i = 0; i < 11; i++) { three(i * 20 - 10, 150, 20, 26, i % 2 == 1 ? light : bright); three(i * 20 - 10, 300, 20, 26, i % 2 == 1 ? bright : light); }
            for (int i = 0; i < 6; i++) {
                diamond(i * 40, 210, 26, dark); diamond(i * 40, 210, 16, light); diamond(i * 40, 210, 7, red);
                diamond(i * 40 + 20, 182, 7, light); diamond(i * 40 + 20, 238, 7, light);
            }
        }

        /** the palm and its dates, at night */
        private void palm() {
            int night = 0xFF23406E, moon = 0xFFF3E7C8;
            rect(0, 0, 200, 320, night);
            circle(160, 146, 15, moon);
            circle(154, 142, 13, night);
            tree(70, 210, 1);
            tree(152, 244, .72f);
            for (int[] at : new int[][] {{20, 134}, {112, 128}, {186, 186}, {118, 184}, {14, 176}}) diamond(at[0], at[1], 4, moon);
        }

        private void tree(float x, float y, float k) {
            path().moveTo(x - 5 * k, y); t.rLineTo(10 * k, 0); t.rLineTo(4 * k, 112 * k); t.rLineTo(-18 * k, 0); t.close();
            fill(0xFFA9733B);
            for (int j = 0; j < 6; j++) { path().moveTo(x - 6 * k - j * .4f * k, y + (18 + j * 16) * k); t.rLineTo((12 + j * .8f) * k, 0); t.rLineTo(-2, 5 * k); t.rLineTo((-8 - j * .8f) * k, 0); t.close(); fill(0xFF7F5427); }
            for (int[] l : new int[][] {{-62, 34, 40}, {-66, 2, 46}, {-46, -34, 40}, {-14, -56, 24}, {20, -54, 24}, {48, -32, 40}, {66, 4, 46}, {60, 36, 40}}) {
                float dx = l[0] * k, dy = l[1] * k, h = l[2] * k;
                path().moveTo(x, y); t.quadTo(x + dx * .45f, y + dy * .5f - h, x + dx, y + dy); t.quadTo(x + dx * .5f, y + dy * .5f - h * .42f, x, y); t.close();
                fill(0xFF6FB27F);
            }
            for (int[] d : new int[][] {{-9, 8}, {-3, 13}, {4, 9}, {10, 14}, {-12, 17}, {1, 21}}) circle(x + d[0] * k, y + d[1] * k, 4.6f * k, 0xFFE0A33A);
        }

        /** palm leaves plaited, over and under, a coloured one through them */
        private void khous() {
            int vein = 0xFF8C6426;
            rect(0, 0, 200, 320, 0xFFD8B06A);
            for (int j = 0; j < 13; j++) for (int i = 0; i < 8; i++) {
                float x = i * 25, y = j * 25 - 5;
                boolean up = (i + j) % 2 == 1, dyed = (i + j) % 6 == 0 && j > 3;
                rect(x, y, 25, 25, dyed ? j % 2 == 1 ? 0xFF5B3A6B : 0xFF1F5F6B : up ? 0xFFC1914A : 0xFFD8B06A);
                for (int a = 0; a < 3; a++) if (up) rect(x + 3 + a * 7, y + 1, 1.6f, 23, vein & 0xFFFFFF | 0x8C000000); else rect(x + 1, y + 3 + a * 7, 23, 1.6f, vein & 0xFFFFFF | 0x66000000);
            }
        }

        /** the painted walls of Asir */
        private void asiri() {
            int white = 0xFFFBF7EC, blue = 0xFF1E5C97, green = 0xFF2E7D4F, yellow = 0xFFE8B42E, red = 0xFFC8402F, dark = 0xFF17150F;
            int[] peaks = {blue, green, blue, red}, small = {blue, green, yellow, red}, large = {red, blue, green, blue};   // red and green are never beside each other
            rect(0, 0, 200, 320, white);
            rect(0, 108, 200, 8, dark); rect(0, 116, 200, 12, yellow); rect(0, 133, 200, 8, red);
            for (int i = 0; i < 6; i++) { three(i * 40 - 20, 185, 40, 40, peaks[i % 4]); three(i * 40 - 9, 185, 18, 18, i % 4 == 1 ? white : yellow); }
            rect(0, 185, 200, 6, dark);
            for (int i = 0; i < 10; i++) rect(i * 20, 195, 10, 16, small[i % 4]);
            rect(0, 215, 200, 6, dark);
            for (int i = 0; i < 6; i++) { diamond(i * 40, 246, 20, large[i % 4]); diamond(i * 40, 246, 9, yellow); }
            rect(0, 271, 200, 6, dark); rect(0, 277, 200, 11, green); rect(0, 293, 200, 12, blue); rect(0, 305, 200, 15, yellow);
        }

        /** the roses of Taif */
        private void rose() {
            rect(0, 0, 200, 320, 0xFFF0B9BF);
            for (float[] f : new float[][] {{48, 160, 1.15f}, {150, 142, .9f}, {108, 218, 1.25f}, {22, 250, .85f}, {178, 236, .95f}, {60, 298, 1}, {150, 296, 1.05f}}) {
                float x = f[0], y = f[1], k = f[2];
                for (int s = -1; s <= 1; s += 2) { path().moveTo(x + s * 14 * k, y + 20 * k); t.rQuadTo(s * 18 * k, -2 * k, s * 22 * k, 14 * k); t.rQuadTo(-s * 18 * k, 4 * k, -s * 22 * k, -14 * k); t.close(); fill(0xFF3F7A52); }
                for (int ring = 0; ring < 2; ring++) for (int a = 0; a < 5; a++) {
                    float rx = (ring == 0 ? 9 : 6) * k, ry = (ring == 0 ? 12 : 8) * k, up = (ring == 0 ? 13 : 7) * k;
                    c.save();
                    c.rotate(a * 72 + ring * 36, x, y);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(ring == 0 ? 0xFFC4486A : 0xFFE07A95);
                    c.drawOval(x - rx, y - up - ry, x + rx, y - up + ry, p);
                    c.restore();
                }
                circle(x, y, 4 * k, 0xFFF6D9A0);
            }
        }

        /** the red and white headcloth, its fringe below */
        private void shemagh() {
            int red = 0xFFB3202A, white = 0xFFFBF7EC;
            rect(0, 0, 200, 320, white);
            for (int j = 0; j < 17; j++) for (int i = -1; i < 11; i++) {
                float x = i * 20 + (j % 2 == 1 ? 10 : 0), y = 100 + j * 13;
                path().moveTo(x, y); t.rLineTo(9, 0); t.rLineTo(-4.5f, 9); t.rLineTo(-9, 0); t.close();
                fill(red);
                rect(x + 10, y + 3, 5, 3, red);
            }
            rect(0, 286, 200, 34, white);
            rect(0, 290, 200, 4, red);
            for (int i = 0; i < 20; i++) rect(i * 10 + 2, 298, 5, 22, red);
        }
    }
}
