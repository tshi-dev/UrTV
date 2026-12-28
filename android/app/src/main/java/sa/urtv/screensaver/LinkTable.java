package sa.urtv.screensaver;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

import sa.urtv.screensaver.games.link.LinkGame;

/**
 * What lies on the table of «اربط الكلمات» (docs/GAMES-LOOK.md): the wood, the agents' cards, the little key card in its stand. Our own drawing: the agents are the people of our games with
 * dark glasses, in one colour of their team. Every kind has a mark of its own too (`mark`), so nobody needs the colour. The simple look has the same cards without people. The bitmaps are kept
 * while the screen is open.
 */
final class LinkTable {
    /** who is on the cards of a passer-by, team 1, team 2; the forbidden card has one figure, all dark */
    private static final String[][] WHO = {{"jad", "lulwa", "mandoob", "jaddah", "sayyad", "fannan", "joud"}, {"majed", "noura", "sultan", "lama", "khalid", "haya", "turki", "raida", "doctor"}, {"saad", "reem", "fahd", "shouq", "captain", "muallima", "muhandis", "hakam", "aboudi"}, {"majed"}};
    private final GameScene scene; private final float scale; private final Map<String, Bitmap> kept = new HashMap<>();
    LinkTable(GameScene scene, float scale) { this.scene = scene; this.scale = scale; }
    private int px(float v) { return Math.round(v * scale); }

    static int[] ink(int kind) { return GameLook.LINK_KIND[kind]; }

    /** the card that is laid over a word: `n` chooses the person, `strip` the height kept free at the foot for the word; null when there is no memory for it (the plain colour then) */
    Bitmap card(int kind, int n, float w, float h, float strip) {
        boolean people = scene.on(); String[] all = WHO[kind]; String who = all[Math.abs(n) % all.length], key = (people ? who : "") + kind + "," + px(w) + "," + px(strip);
        Bitmap b = kept.get(key); if (b != null) return b;
        try { b = Bitmap.createBitmap(px(w), px(h), Bitmap.Config.ARGB_8888); } catch (OutOfMemoryError e) { return null; }
        Canvas c = new Canvas(b); c.scale(scale, scale); int[] k = ink(kind); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Path edge = new Path(); edge.addRoundRect(new RectF(0, 0, w, h), 18, 18, Path.Direction.CW); c.clipPath(edge);
        p.setShader(new RadialGradient(w / 2, h * .42f, w * .62f, k[0], k[1], Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
        // quiet rays from behind the person: a card of a pack, not a flat box
        p.setColor(GameLook.soft(k[2], 0x16)); for (int i = 0; i < 12; i++) { double a = Math.PI * i / 6, z = Math.PI / 14; Path r = new Path(); r.moveTo(w / 2, h * .5f); r.lineTo((float) (w / 2 + Math.cos(a - z) * w), (float) (h * .5 + Math.sin(a - z) * w)); r.lineTo((float) (w / 2 + Math.cos(a + z) * w), (float) (h * .5 + Math.sin(a + z) * w)); r.close(); c.drawPath(r, p); }
        if (people) person(c, kind, who, w / 2, h - strip, Math.min(w * .62f, (h - strip) * 1.18f), k, p);
        float m = people ? h * .24f : Math.min((h - strip) * .62f, w * .4f);
        if (people) mark(c, kind, m * .5f + 12, m * .5f + 10, m, p); else mark(c, kind, w / 2, (h - strip) / 2 + 2, m, p);
        if (strip > 0) { p.setColor(GameLook.soft(k[1], 0xF0)); c.drawRect(0, h - strip, w, h, p); }
        kept.put(key, b); return b;
    }
    /** a bust whose shoulders reach `foot`, `size` wide, in the one colour of its card, with dark glasses (a passer-by has none, and holds a cup of coffee) */
    private void person(Canvas c, int kind, String who, float mid, float foot, float size, int[] k, Paint p) {
        Bitmap b = scene.art().person(GamePeople.index(who), kind == LinkGame.NONE ? GamePeople.CALM : GamePeople.THINK, px(size)); if (b == null) return;
        float s = size / 200, x = mid - GameArt.BOX_W * s / 2, y = foot - 172 * s;
        c.save(); c.clipRect(0, 0, mid * 2, foot);
        p.setColorFilter(toned(k, kind == LinkGame.END ? 1f : kind == LinkGame.NONE ? .55f : .78f)); c.drawBitmap(b, null, new RectF(x, y, x + GameArt.BOX_W * s, y + GameArt.BOX_H * s), p); p.setColorFilter(null);
        c.translate(x - GameArt.BOX_X * s, y); c.scale(s, s);
        if (kind == LinkGame.NONE) cup(c, 150, 150, p); else glasses(c, kind, k, p);
        c.restore();
    }
    /** the colours of a picture drawn together to the ramp from the card's deep colour to its light one; `f` 0 leaves it as it is */
    private static ColorFilter toned(int[] k, float f) {
        float[] m = new float[20]; float[] lum = {.30f, .59f, .11f};
        for (int r = 0; r < 3; r++) { int sh = 16 - 8 * r; float lo = (k[1] >> sh & 255) * .55f, hi = k[2] >> sh & 255; for (int g = 0; g < 3; g++) m[r * 5 + g] = f * lum[g] * (hi - lo) / 255 + (g == r ? 1 - f : 0); m[r * 5 + 4] = f * lo; }
        m[18] = 1; return new ColorMatrixColorFilter(new ColorMatrix(m));
    }
    /** over the eyes of any of our people: their eyes stand at 84 and 116 of 200, 100 down */
    private static void glasses(Canvas c, int kind, int[] k, Paint p) {
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B0A0D);
        Path g = new Path(); g.moveTo(64, 90); g.lineTo(136, 90); g.lineTo(136, 97); g.cubicTo(134, 116, 124, 120, 116, 119); g.cubicTo(108, 118, 104, 110, 102, 101); g.lineTo(98, 101); g.cubicTo(96, 110, 92, 118, 84, 119); g.cubicTo(76, 120, 66, 116, 64, 97); g.close(); c.drawPath(g, p);
        p.setColor(GameLook.soft(0xFFFFFFFF, kind == LinkGame.END ? 0xE0 : 0x8C)); p.setStrokeWidth(3.4f); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(74, 107, 82, 97, p); c.drawLine(110, 107, 118, 97, p);
    }
    private static void cup(Canvas c, float x, float y, Paint p) {
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFBF8F1); Path b = new Path(); b.moveTo(x - 17, y - 14); b.lineTo(x + 17, y - 14); b.cubicTo(x + 16, y + 8, x + 9, y + 18, x, y + 18); b.cubicTo(x - 9, y + 18, x - 16, y + 8, x - 17, y - 14); b.close(); c.drawPath(b, p);
        p.setColor(0xFF7A431A); c.drawOval(new RectF(x - 15, y - 18, x + 15, y - 10), p);
    }
    /** the mark of a kind, `s` wide round (x, y): a ring for team 1, a diamond for team 2, a cup for a passer-by, a cross for the forbidden word */
    static void mark(Canvas c, int kind, float x, float y, float s, Paint p) {
        p.setColor(kind == LinkGame.NONE ? 0xFF5E4722 : 0xFFFFFFFF); p.setStyle(Paint.Style.FILL); float r = s * .4f;
        if (kind == LinkGame.TEAM1) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * .2f); c.drawCircle(x, y, r * .82f, p); }
        else if (kind == LinkGame.TEAM2) { Path d = new Path(); d.moveTo(x, y - r * 1.15f); d.lineTo(x + r * 1.1f, y); d.lineTo(x, y + r * 1.15f); d.lineTo(x - r * 1.1f, y); d.close(); c.drawPath(d, p); }
        else if (kind == LinkGame.END) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * .2f); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(x - r * .8f, y - r * .8f, x + r * .8f, y + r * .8f, p); c.drawLine(x + r * .8f, y - r * .8f, x - r * .8f, y + r * .8f, p); }
        else { Path b = new Path(); b.moveTo(x - r, y - r * .5f); b.lineTo(x + r, y - r * .5f); b.cubicTo(x + r * .9f, y + r * .6f, x + r * .5f, y + r, x, y + r); b.cubicTo(x - r * .5f, y + r, x - r * .9f, y + r * .6f, x - r, y - r * .5f); b.close(); c.drawPath(b, p); }
        p.setStyle(Paint.Style.FILL);
    }
    void close() { kept.clear(); }

    /** a drawing of our own as a background */
    abstract static class Draw extends Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    /** the table from above: long planks, a light over the middle; one flat colour in the simple look */
    Drawable wood() {
        final boolean full = scene.on();
        return new Draw() {
            @Override public void draw(Canvas c) {
                int w = getBounds().width(), h = getBounds().height(); int[] k = GameLook.LINK_WOOD; if (!full) { c.drawColor(k[1]); return; }
                float step = h / 7f; for (int i = 0; i < 7; i++) { p.setColor(k[i * 2 % 3]); c.drawRect(0, i * step, w, (i + 1) * step, p); }
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, h / 540f)); p.setColor(GameLook.soft(k[3], 0x55));
                for (int i = 0; i < 7; i++) for (int g = 1; g < 4; g++) { float y = i * step + g * step / 4, d = step * .09f * (g % 2 == 0 ? 1 : -1); Path a = new Path(); a.moveTo(0, y); a.cubicTo(w * (.2f + .05f * (i % 3)), y + d, w * .45f, y - d, w * (.6f + .06f * (i % 4)), y + d * .6f); a.cubicTo(w * .8f, y + d * 2, w * .9f, y, w, y + d * .5f); c.drawPath(a, p); }
                p.setStyle(Paint.Style.FILL); p.setColor(k[3]); for (int i = 1; i < 7; i++) c.drawRect(0, i * step - h / 360f, w, i * step, p);
                for (int i = 0; i < 7; i++) { float x = w * ((i * 37 + 18) % 100) / 100f; c.drawRect(x, i * step, x + h / 360f, (i + 1) * step, p); }
                p.setShader(new RadialGradient(w / 2f, h * .5f, w * .62f, new int[] {0x22FFE2B0, 0, 0x8C140A04}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
            }
        };
    }
    /** a word card on the wood: its shadow, its edge, its face */
    Drawable paper(final int face, final int edge, final boolean lifted) {
        return new Draw() {
            @Override public void draw(Canvas c) {
                float s = scale, w = getBounds().width(), h = getBounds().height(), r = 18 * s, in = 5 * s, low = (lifted ? 14 : 7) * s; RectF b = new RectF();
                p.setColor(0x55000000); b.set(in - (lifted ? 3 * s : 0), in + low * .6f, w - in + (lifted ? 3 * s : 0), h - in + low * .7f); c.drawRoundRect(b, r, r, p);
                p.setColor(edge); b.set(in, in, w - in, h - in); c.drawRoundRect(b, r, r, p);
                p.setColor(face); b.set(in, in, w - in, h - in - 5 * s); c.drawRoundRect(b, r, r, p);
            }
        };
    }
    /**
     * The captain's key: 25 small squares with their marks in a wooden stand, lights at its edges in the colour of the team that starts. `kinds` null: its back, as everybody else sees it.
     */
    Drawable key(final int[] kinds, final int starter, final boolean flip) {
        return new Draw() {
            @Override public void draw(Canvas c) {
                float w = getBounds().width(), h = getBounds().height(), side = Math.min(w * .92f, h * .9f), x = (w - side) / 2, y = 0, u = side / 100; RectF b = new RectF(); int light = GameLook.LINK_KIND[starter][0];
                p.setColor(0x66000000); b.set(x - 2 * u, y + 5 * u, x + side + 2 * u, y + side + 4 * u); c.drawRoundRect(b, 8 * u, 8 * u, p);
                p.setColor(0xFF2A2622); b.set(x, y, x + side, y + side); c.drawRoundRect(b, 8 * u, 8 * u, p);
                p.setColor(GameLook.mix(light, 0xFFFFFFFF, .35f)); float t = 3.4f * u; for (int i = 0; i < 4; i++) { c.save(); c.rotate(90 * i, x + side / 2, y + side / 2); b.set(x + side * .36f, y + 1.8f * u, x + side * .64f, y + 1.8f * u + t); c.drawRoundRect(b, t / 2, t / 2, p); c.restore(); }
                if (kinds == null) { p.setColor(0xFF3A342E); b.set(x + 9 * u, y + 9 * u, x + side - 9 * u, y + side - 9 * u); c.drawRoundRect(b, 5 * u, 5 * u, p); p.setColor(GameLook.GOLD); lock(c, x + side / 2, y + side / 2, side * .2f); }
                else for (int i = 0; i < 25; i++) {
                    int col = i % 5; if (flip) col = 4 - col; float z = 16.4f * u, cx = x + 9 * u + col * z, cy = y + 9 * u + i / 5 * z; int k = kinds[i];
                    p.setColor(k == LinkGame.END ? 0xFF000000 : GameLook.LINK_KIND[k][0]); b.set(cx + .8f * u, cy + .8f * u, cx + z - .8f * u, cy + z - .8f * u); c.drawRoundRect(b, 2.4f * u, 2.4f * u, p); if (k != LinkGame.NONE) mark(c, k, cx + z / 2, cy + z / 2, z * .62f, p);
                }
                p.setShader(new LinearGradient(0, y + side * .94f, 0, h, 0xFF9A6B3E, 0xFF5E3C1E, Shader.TileMode.CLAMP)); Path f = new Path(); f.moveTo(x + 6 * u, y + side * .95f); f.lineTo(x + side - 6 * u, y + side * .95f); f.lineTo(x + side + 3 * u, h); f.lineTo(x - 3 * u, h); f.close(); c.drawPath(f, p); p.setShader(null);
            }
            private void lock(Canvas c, float x, float y, float s) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * .2f); c.drawArc(new RectF(x - s * .45f, y - s * .95f, x + s * .45f, y + s * .25f), 180, 180, false, p); p.setStyle(Paint.Style.FILL); c.drawRoundRect(new RectF(x - s * .7f, y - s * .35f, x + s * .7f, y + s * .75f), s * .16f, s * .16f, p); }
        };
    }
}
