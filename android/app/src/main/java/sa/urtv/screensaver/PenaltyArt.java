package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * What «ركلات الترجيح» draws itself, in the 1920 x 1080 of the approved picture (docs/GAMES-LOOK.md): the stadium by night, the goal with its net, the ball, the gloves and the keeper. No
 * picture files. The stadium, the ball and the keeper are bitmaps that are made once; what moves is a view that is pushed, never drawn again (docs/PERF.md).
 */
final class PenaltyArt {
    /** the goal: its left post, its bar, its width and height; the ground begins at HORIZON; the numbers stand from PLATES on, before the net's foot */
    static final float GX = 440, GY = 258, GW = 1040, GH = 500, HORIZON = 690, PLATES = 742, PART = GW / 3;
    /** the middle of part 0, 1 or 2: part 0 is on the left in both languages */
    static float mid(int part) { return GX + PART * (part + .5f); }

    interface Step { void on(Canvas c, Paint p); }
    /** how often anything of this file was drawn: a test counts that nothing here is drawn while the ball flies */
    static int drawn;
    /** a picture that stands still, `u` pixels for one unit of the drawing */
    static final class Still extends View {
        private final Step step; private final float u; private final Paint p = pen();
        Still(Context c, float u, Step s) { super(c); this.u = u; step = s; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas c) { drawn++; c.save(); c.scale(u, u); step.on(c, p); c.restore(); }
    }
    private static Paint pen() { return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); }
    private static void fill(Paint p, int colour) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(colour); }
    private static void line(Paint p, int colour, float w) { p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setColor(colour); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
    private static Shader down(float y0, float y1, int[] c, float[] at) { return new LinearGradient(0, y0, 0, y1, c, at, Shader.TileMode.CLAMP); }

    // ---------------------------------------------------------------- the place

    /** the whole place; `full` false (the simple look): the sky, the ground and the lines, without the people and the lamps */
    static Bitmap place(int w, int h, boolean full, float lampX) {
        Bitmap b = GameArt.blank(w, h, false); if (b == null) return null;
        Canvas c = new Canvas(b); c.scale(w / 1920f, h / 1080f); Paint p = pen();
        p.setShader(down(0, HORIZON, GameLook.KICK_SKY, new float[] {0, .62f, 1})); c.drawRect(0, 0, 1920, HORIZON, p);
        p.setShader(down(HORIZON, 1080, GameLook.KICK_GROUND, null)); c.drawRect(0, HORIZON, 1920, 1080, p);
        if (full) { Random r = new Random(7); stand(c, p, r, HORIZON * .47f, HORIZON * .68f, 87); stand(c, p, r, HORIZON * .72f, HORIZON * .95f, 117); }
        fill(p, GameLook.soft(GameLook.KICK_EDGE, 153)); c.drawRect(0, HORIZON - 10, 1920, HORIZON, p);
        fill(p, GameLook.soft(GameLook.WHITE, 7)); float s = (1080 - HORIZON) / 8; for (int i = 0; i < 4; i++) c.drawRect(0, HORIZON + s * (2 * i + 1), 1920, HORIZON + s * (2 * i + 2), p);
        line(p, GameLook.soft(GameLook.WHITE, 71), 7); c.drawLine(GX - 110, GY + GH, GX - 330, 1090, p); c.drawLine(GX + GW + 110, GY + GH, GX + GW + 330, 1090, p);
        if (full) { lamp(c, p, lampX, -8); lamp(c, p, 1920 - lampX, 8); }
        return b;
    }
    /** a row of seats, bowed; the people in it are only soft points of light */
    private static void stand(Canvas c, Paint p, Random r, float y0, float y1, int dark) {
        float bow = 46; Path f = new Path(); f.moveTo(0, y0 - bow); f.quadTo(960, y0 + bow, 1920, y0 - bow); f.lineTo(1920, y1 - bow * .6f); f.quadTo(960, y1 + bow * .6f, 0, y1 - bow * .6f); f.close();
        fill(p, GameLook.soft(GameLook.KICK_EDGE, dark)); c.drawPath(f, p); int rows = (int) ((y1 - y0) / 17);
        for (int i = 0; i < rows; i++) for (float x = i % 2 * 9.5f; x < 1920; x += 19) {
            if (r.nextFloat() < .32f) continue;
            float u = (x / 960 - 1), t = (i + .6f) / rows, b = bow * (1 - t) + bow * .6f * t; fill(p, GameLook.soft(GameLook.KICK_CROWD, 26 + r.nextInt(66)));
            c.drawCircle(x + r.nextFloat() * 5, y0 + (y1 - y0) * t + b * (.5f - 1.5f * u * u), 3 + r.nextFloat() * 1.8f, p);
        }
    }
    private static void lamp(Canvas c, Paint p, float x, float turn) {
        int l = GameLook.KICK_LAMP; fill(p, l); p.setShader(new RadialGradient(x, 130, 264, new int[] {GameLook.soft(l, 191), GameLook.soft(l, 61), GameLook.soft(l, 0)}, new float[] {0, .25f, 1}, Shader.TileMode.CLAMP)); c.drawCircle(x, 130, 264, p);
        c.save(); c.translate(x, 130); c.rotate(turn); c.scale(.8f, .8f); fill(p, GameLook.KICK_EDGE); c.drawRoundRect(new RectF(-104, -50, 104, 50), 18, 18, p);
        fill(p, GameLook.WHITE); for (int i = 0; i < 18; i++) c.drawCircle(-82 + i % 6 * 32.8f, -30 + i / 6 * 30, 11.5f, p); c.restore();
    }
    /** the light goes to the goal */
    static final Step DARK = (c, p) -> {
        RadialGradient g = new RadialGradient(960, 670, 1190, new int[] {GameLook.soft(GameLook.KICK_EDGE, 0), GameLook.soft(GameLook.KICK_EDGE, 0), GameLook.soft(GameLook.KICK_EDGE, 214)}, new float[] {0, .3f, 1}, Shader.TileMode.CLAMP);
        Matrix m = new Matrix(); m.setScale(1, .5625f, 960, 670); g.setLocalMatrix(m); fill(p, GameLook.KICK_EDGE); p.setShader(g); c.drawRect(0, 40, 1920, 1080, p);   // the band above stays as it is
    };

    // ---------------------------------------------------------------- the goal

    /** the goal on a box that begins at (GX - 250, GY - 10): `lit` a part in soft light or -1, `hit` the place where the net gives, or null */
    static Step goal(int lit, float[] hit) {
        return (c, p) -> {
            c.translate(250 - GX, 10 - GY); float x = GX, y = GY, w = GW, h = GH, ix = w * .075f, iy = h * .12f, ih = h * .8f, x0 = x + ix, x1 = x + w - ix, y0 = y + iy, y1 = y0 + ih;
            line(p, GameLook.soft(GameLook.WHITE, 128), 7); c.drawLine(x - 246, y + h + 2, x + w + 246, y + h + 2, p);
            fill(p, GameLook.soft(GameLook.KICK_EDGE, 107)); c.drawRect(x, y, x + w, y + h, p);
            Path n = new Path(); int nx = 23, ny = 10;
            for (int i = 0; i <= nx; i++) { float X = x0 + (x1 - x0) * i / nx; net(n, hit, X, y0, X, y1); net(n, hit, x + w * i / nx, y, X, y0); }
            for (int i = 0; i <= ny; i++) { float u = i / (float) ny, Y = y0 + ih * u; net(n, hit, x0, Y, x1, Y); net(n, hit, x, y + h * u, x0, Y); net(n, hit, x + w, y + h * u, x1, Y); }
            for (int i = 1; i < 3; i++) { float u = i / 3f, f = y + h - (h - iy - ih) * u; net(n, hit, x + ix * u, y + iy * u, x + w - ix * u, y + iy * u); net(n, hit, x + ix * u, y + iy * u, x + ix * u, f); net(n, hit, x + w - ix * u, y + iy * u, x + w - ix * u, f); }
            line(p, GameLook.soft(GameLook.WHITE, 87), 1.9f); c.drawPath(n, p);
            if (lit >= 0) { fill(p, GameLook.WHITE); p.setShader(down(y, y + h, new int[] {GameLook.soft(GameLook.WHITE, 87), GameLook.soft(GameLook.WHITE, 31)}, null)); c.drawRect(x + PART * lit, y, x + PART * (lit + 1), y + h, p); }
            line(p, GameLook.soft(GameLook.WHITE, 158), 4.5f); for (int i = 1; i < 3; i++) c.drawLine(x + PART * i, y + 7, x + PART * i, y + h, p);
            Path f = new Path(); f.moveTo(x, y + h); f.lineTo(x, y); f.lineTo(x + w, y); f.lineTo(x + w, y + h);
            line(p, GameLook.soft(GameLook.KICK_EDGE, 140), 20); p.setStrokeCap(Paint.Cap.BUTT); c.drawPath(f, p); line(p, GameLook.WHITE, 14); p.setStrokeCap(Paint.Cap.BUTT); c.drawPath(f, p);
        };
    }
    private static void net(Path n, float[] hit, float ax, float ay, float bx, float by) {
        if (hit == null) { n.moveTo(ax, ay); n.lineTo(bx, by); return; }
        for (int i = 0; i <= 18; i++) {
            float x = ax + (bx - ax) * i / 18, y = ay + (by - ay) * i / 18, dx = x - hit[0], dy = y - hit[1], r = GW * .17f, f = (float) Math.exp(-(dx * dx + dy * dy) / (r * r)); x -= dx * f * .42f; y -= dy * f * .42f - f * 8;
            if (i == 0) n.moveTo(x, y); else n.lineTo(x, y);
        }
    }
    /** the way the ball came, on the whole screen */
    static Step trail(float x0, float y0, float x1, float y1, float r) {
        return (c, p) -> {
            double a = Math.atan2(y1 - y0, x1 - x0); float nx = (float) -Math.sin(a), ny = (float) Math.cos(a), k = r * .86f; Path t = new Path(); t.moveTo(x0 + nx * 6, y0 + ny * 6); t.lineTo(x1 + nx * k, y1 + ny * k); t.lineTo(x1 - nx * k, y1 - ny * k); t.lineTo(x0 - nx * 6, y0 - ny * 6); t.close();
            fill(p, GameLook.WHITE); p.setShader(new LinearGradient(x0, y0, x1, y1, GameLook.soft(GameLook.WHITE, 0), GameLook.soft(GameLook.WHITE, 153), Shader.TileMode.CLAMP)); c.drawPath(t, p);
        };
    }
    static final Step SHADOW = (c, p) -> { fill(p, GameLook.soft(GameLook.WORD, 97)); c.drawOval(new RectF(0, 0, 100, 24), p); };

    // ---------------------------------------------------------------- the ball and the gloves

    private static Path star(float x, float y, float k, float narrow, float turn) {
        Path s = new Path(); for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; float r = i % 2 == 1 ? .7f * k : k; if (i == 0) s.moveTo((float) Math.cos(a) * r * narrow, (float) Math.sin(a) * r); else s.lineTo((float) Math.cos(a) * r * narrow, (float) Math.sin(a) * r); }
        s.close(); Matrix m = new Matrix(); m.setRotate(turn); m.postTranslate(x, y); s.transform(m); return s;
    }
    /** our ball: eight-pointed stars on white, a saffron heart */
    static void ball(Canvas c, Paint p, float cx, float cy, float r, float turn) {
        int[] k = GameLook.KICK_BALL; c.save(); c.translate(cx, cy); c.scale(r, r);
        fill(p, k[0]); p.setShader(new RadialGradient(-.28f, -.4f, 1.6f, new int[] {k[0], k[1], k[2]}, new float[] {0, .55f, 1}, Shader.TileMode.CLAMP)); c.drawCircle(0, 0, 1, p);
        c.save(); Path round = new Path(); round.addCircle(0, 0, .97f, Path.Direction.CW); c.clipPath(round); c.rotate(turn);
        fill(p, k[3]); c.drawPath(star(0, 0, .37f, 1, -90), p);
        for (int i = 0; i < 5; i++) { double a = Math.toRadians(i * 72 - 90); float x = (float) Math.cos(a), y = (float) Math.sin(a); fill(p, k[3]); c.drawPath(star(x * .86f, y * .86f, .33f, .52f, i * 72 - 90), p); line(p, k[4], .035f); c.drawLine(x * .36f, y * .36f, x * .7f, y * .7f, p); }
        fill(p, GameLook.GOLD); c.drawCircle(0, 0, .15f, p); c.restore(); line(p, GameLook.WORD, .045f); c.drawCircle(0, 0, .975f, p); c.restore();
    }
    static Bitmap ball(int size) { Bitmap b = GameArt.blank(size, size, true); if (b != null) ball(new Canvas(b), pen(), size / 2f, size / 2f, size / 2f, -8); return b; }

    private static final float[][] FINGERS = {{-19, 24, 14, -13}, {-6.5f, 34, 14.5f, -4}, {7, 34, 14.5f, 4}, {19.5f, 26, 13.5f, 13}};
    private static void hand(Canvas c, Paint p, Path thumb, Path palm) {
        for (float[] f : FINGERS) { c.save(); c.rotate(f[3], f[0], 6); c.drawRoundRect(new RectF(f[0] - f[2] / 2, -f[1], f[0] + f[2] / 2, 16), f[2] / 2, f[2] / 2, p); c.restore(); }
        c.drawPath(thumb, p); c.drawPath(palm, p);
    }
    /** a keeper's glove, the palm to us and the fingers up, `s` high */
    static void glove(Canvas c, Paint p, float x, float y, float s, float turn, boolean mirror) {
        Path thumb = GameArt.path("M-22 26C-40 20 -46 6 -42 0C-37 -6 -30 2 -20 8Z"), palm = GameArt.path("M-27 4C-28 -4 28 -4 27 4C29 26 25 38 19 44L-19 44C-25 38 -29 26 -27 4Z"), heart = GameArt.path("M-18 9C-18 5 18 5 18 9C19 24 16 32 12 36L-12 36C-16 32 -19 24 -18 9Z"); RectF cuff = new RectF(-21, 40, 21, 57);
        c.save(); c.translate(x, y); c.rotate(turn); c.scale(mirror ? -s / 92 : s / 92, s / 92); c.translate(0, -11);
        line(p, GameLook.WORD, 6); p.setStyle(Paint.Style.FILL_AND_STROKE); c.drawRoundRect(cuff, 6, 6, p); hand(c, p, thumb, palm);
        fill(p, GameLook.CARD); hand(c, p, thumb, palm); fill(p, GameLook.GOLD); c.drawPath(heart, p); c.drawRoundRect(cuff, 6, 6, p); c.restore();
    }
    /** the ball or the glove as a sign, in a box of 100 x 100 */
    static Step sign(boolean keeper) { return keeper ? (c, p) -> glove(c, p, 52, 50, 88, 0, false) : (c, p) -> ball(c, p, 50, 50, 46, 0); }
    static void check(Canvas c, Paint p, int colour) { line(p, colour, 14); c.drawPath(GameArt.path("M22 53L42 73L79 31"), p); }
    static final Step CHECK = (c, p) -> check(c, p, GameLook.WORD), DOTS = (c, p) -> { fill(p, GameLook.WHITE); for (int i = 0; i < 3; i++) c.drawCircle(20 + i * 30, 50, 9.5f, p); };
    /** five kicks side by side, each 100 wide with 18 between them: a goal is a paper disc with a check, a saved one a dark disc with a cross, one to come is only faint. `rtl`: the first is on the right. */
    static Step marks(int[] m, boolean rtl) {
        return (c, p) -> {
            for (int i = 0; i < m.length; i++) {
                int v = m[rtl ? m.length - 1 - i : i]; c.save(); c.translate(i * 118, 0); fill(p, v == 1 ? GameLook.CARD : v == 0 ? GameLook.soft(GameLook.WORD, 158) : GameLook.soft(GameLook.WHITE, 51)); c.drawCircle(50, 50, 50, p);
                c.translate(10, 10); c.scale(.8f, .8f); if (v == 1) check(c, p, GameLook.WORD); else if (v == 0) { line(p, GameLook.WHITE, 13); c.drawLine(30, 30, 70, 70, p); c.drawLine(70, 30, 30, 70, p); } c.restore();
            }
        };
    }

    // ---------------------------------------------------------------- the keeper

    /** the keeper's bitmap is BOX times as wide as the figure; it stands FOOT of the figure's height over what hides its feet */
    static final float BOX = 1.12f, FOOT = .865f;
    /** where the ball lies in the gloves, of the figure's size from its middle and its top */
    static final float HELD_X = -.03f, HELD_Y = .735f;
    /** the hand with which the two referees hold up their card in every picture: a glove over it, and no third arm */
    private static final float HOLDS_X = -.31f, HOLDS_Y = .76f;
    /**
     * The character with arms and gloves, `s` pixels high: open, or with the ball in the gloves. Any character: the sleeves take the colour of what it wears, and where its picture has a hand
     * up already the glove goes over that hand. `art` null (the simple look): the gloves alone.
     */
    static Bitmap keeper(GameArt art, int who, char look, boolean caught, int s) {
        Bitmap b = GameArt.blank(Math.round(s * BOX), s, true); if (b == null) return null;
        Canvas c = new Canvas(b); c.translate(s * BOX / 2, 0); c.scale(s, s); Paint p = pen(); int w = Math.round(.92f * s * 200 / GameArt.BOX_W);
        Bitmap man = art == null ? null : art.person(who, look, w); Bitmap calm = man == null || look == GamePeople.CALM ? man : art.person(who, GamePeople.CALM, w); int sleeve = calm == null ? GameLook.KICK_SLEEVE : cloth(calm);   // one colour in every pose
        boolean up = art != null && art.hand(who, look), holds = man != null && GamePeople.IDS[GamePeople.who(who)].startsWith("hakam");
        RectF at = new RectF(-.46f, .025f, .46f, .9868f); float l = .365f, y = .3f;
        if (!caught) {
            if (!holds) arm(c, p, -1, sleeve, man != null); arm(c, p, 1, sleeve, man != null); if (man != null) c.drawBitmap(man, null, at, whole(p));
            if (holds) glove(c, p, HOLDS_X, HOLDS_Y, .25f, 0, true); else glove(c, p, -l, y, .235f, -6, true); glove(c, p, l, y, .235f, 6, false); return b;
        }
        if (!up && !holds) arm(c, p, 1, sleeve, man != null);
        if (man != null) c.drawBitmap(man, null, at, whole(p));
        if (holds) { sleeve(c, p, "M.29 1.02L.185 .84", .105f, sleeve); ball(c, p, HELD_X, HELD_Y, .145f, 12); glove(c, p, .1f, .755f, .2f, -40, false); glove(c, p, HOLDS_X, HOLDS_Y, .25f, 0, true); return b; }
        if (man != null) sleeve(c, p, "M-.31 1.02L-.225 .84", .105f, sleeve);
        ball(c, p, HELD_X, HELD_Y, .145f, 12); glove(c, p, -.16f, .755f, .2f, 40, true); if (up) glove(c, p, .325f, .415f, .275f, 4, false); else glove(c, p, l, y, .235f, 6, false);
        return b;
    }
    private static Paint whole(Paint p) { fill(p, GameLook.WORD); return p; }
    private static void arm(Canvas c, Paint p, int side, int colour, boolean man) { if (man) sleeve(c, p, side < 0 ? "M-.2 .74Q-.35 .69 -.36 .42" : "M.2 .74Q.35 .69 .36 .42", .115f, colour); }
    private static void sleeve(Canvas c, Paint p, String d, float w, int colour) { Path a = GameArt.path(d); line(p, GameLook.WORD, w + .013f); c.drawPath(a, p); line(p, colour, w); c.drawPath(a, p); }
    /** the colour a character wears: the middle one of what is seen at its shoulders */
    private static int cloth(Bitmap man) {
        int w = man.getWidth(), y = Math.round(man.getHeight() * .84f), n = 0; int[] v = new int[60];
        for (int i = 0; i < 60; i++) { float f = i < 30 ? .16f + i * .004f : .72f + (i - 30) * .004f; int c = man.getPixel(Math.min(w - 1, Math.round(w * f)), y); if (c >>> 24 > 240) v[n++] = c; }
        if (n < 8) return GameLook.KICK_SLEEVE;
        Integer[] s = new Integer[n]; for (int i = 0; i < n; i++) s[i] = v[i]; java.util.Arrays.sort(s, (a, b) -> light(a) - light(b)); return s[n * 3 / 4];   // its light side: the middle one is already in the shade
    }
    private static int light(int c) { return (c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255); }
}
