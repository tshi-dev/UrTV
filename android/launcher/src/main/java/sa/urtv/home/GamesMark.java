package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * R-1079 (the owner, 26 Dec 2026: «the games' characters are good inside the games, but never outside»): what stands for the games outside them, one plain
 * game controller. The one place that draws it: the control centre's block, the home's tile in every look, «كل التطبيقات», «ترتيب المفضلة». Another look
 * of the tile is the three constants here (a dark one: GROUND 0xFF322F2C, INK 0xFFFBF7EF, BESIDE false); another sign is {@link #sign}.
 */
final class GamesMark extends Drawable {
    /** the tile: near white as the tiles most apps bring, the controller and the word dark on it; the word beside the controller, or under it */
    private static final int GROUND = 0xFFF5F5F5, INK = 0xFF26221E;
    private static final boolean BESIDE = true;

    private final Drawable pad;
    private final float high;

    /** the controller alone in the middle, {@code high} of the place's height */
    GamesMark(Context c, int ink, float high) {
        pad = pad(c, ink);
        this.high = high;
    }

    private static Drawable pad(Context c, int ink) {
        Drawable d = c.getDrawable(R.drawable.ic_games).mutate();
        d.setTint(ink);
        return d;
    }

    /** the sign itself, its own ink {@code h} high around the middle x, y; the ink is 19.2 x 14 of the icon's 24 */
    private static void sign(Canvas on, Drawable pad, float x, float y, float h) {
        int half = Math.round(h * 12 / 14);
        pad.setBounds(Math.round(x) - half, Math.round(y) - half, Math.round(x) + half, Math.round(y) + half);
        pad.draw(on);
    }

    private static float wide(float h) { return h * 19.2f / 14; }

    @Override public void draw(Canvas on) {
        Rect b = getBounds();
        sign(on, pad, b.exactCenterX(), b.exactCenterY(), Math.min(b.height() * high, b.width() * 0.6f / wide(1)));
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** a tile of the home's apps row: the controller and the name; {@code name} null: the controller alone in a square */
    static void tile(Context c, Canvas on, int w, int h, String name, Typeface face) {
        on.drawColor(GROUND);
        Drawable pad = pad(c, INK);
        if (name == null) { sign(on, pad, w / 2f, h / 2f, h * 0.46f); return; }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setColor(INK);
        p.setTextAlign(Paint.Align.CENTER);
        float s = h / 170f, high = 56 * s, gap = 22 * s;   // the approved picture's tile is 170 high
        p.setTextSize((BESIDE ? 46 : 33) * s);
        float word = p.measureText(name), all = wide(high) + gap + word;
        if (BESIDE && all > w * 0.86f) {   // a long word: both smaller, one size together
            float k = w * 0.86f / all;
            high *= k; gap *= k; word *= k; all *= k;
            p.setTextSize(p.getTextSize() * k);
        }
        Paint.FontMetrics m = p.getFontMetrics();
        float line = -(m.ascent + m.descent) / 2f;
        if (!BESIDE) {
            sign(on, pad, w / 2f, 71 * s, 68 * s);
            on.drawText(name, w / 2f, 132 * s + line, p);
            return;
        }
        float start = (w - all) / 2, a = start + wide(high) / 2, b = start + all - word / 2;   // the controller comes first in the line
        sign(on, pad, Dir.rtl() ? w - a : a, h / 2f, high);
        on.drawText(name, Dir.rtl() ? w - b : b, h / 2f + line, p);
    }

    /** the games as an app's icon, {@code size} square (LAYOUT.md §8's shape is the caller's) */
    static Drawable icon(Context c, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        tile(c, new Canvas(b), size, size, null, null);
        return new BitmapDrawable(c.getResources(), b);
    }
}
