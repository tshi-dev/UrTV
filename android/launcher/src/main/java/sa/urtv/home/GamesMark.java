package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * R-1079 (the owner, 26 Dec 2026: «the games' characters are good inside the games, but never outside»): what stands for the games outside them, our own
 * drawing of a joystick with a red ball. The one place that draws it: the control centre's block, the home's tile in every look, «كل التطبيقات»,
 * «ترتيب المفضلة» (the round button of the control centre has its outline in one colour, ic_games.xml, as its neighbours are).
 */
final class GamesMark extends Drawable {
    /** the wide tile: true: the joystick is the first alef of «الألعاب», written large in our display letters; false: it stands beside the plain word (English always) */
    private static final boolean ALEF = true;

    /** the tile: near white as the tiles most apps bring, the stick, the base and the word dark on it */
    private static final int GROUND = 0xFFF5F5F5, INK = 0xFF26221E;
    /** the ball, from its light to its shade */
    private static final int[] BALL = {0xFFFF8A70, 0xFFE8412F, 0xFFB81F1C};
    private static final float[] BALL_AT = {0, 0.45f, 1};
    /** the drawing's own size: 100 x 142 from the top of the ball to the foot */
    private static final float WIDE = 100 / 142f;

    private final int ink;
    private final float high;

    /** the joystick alone in the middle, {@code high} of the place's height; {@code ink}: its stick and base */
    GamesMark(int ink, float high) {
        this.ink = ink;
        this.high = high;
    }

    /** the joystick {@code h} high, its middle at x and its foot at y */
    private static void sign(Canvas on, int ink, float x, float y, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        on.save();
        on.translate(x, y);
        on.scale(h / 142, h / 142);
        p.setColor(ink);
        on.drawRect(-7, -90, 7, -36, p);   // the stick, into the ball and the base
        Path base = new Path();
        base.moveTo(-26, -40);
        base.lineTo(26, -40);
        base.cubicTo(33.5f, -40, 40.5f, -35, 43, -28);
        base.lineTo(50, -10);
        base.cubicTo(51.7f, -5, 48, 0, 43, 0);
        base.lineTo(-43, 0);
        base.cubicTo(-48, 0, -51.7f, -5, -50, -10);
        base.lineTo(-43, -28);
        base.cubicTo(-40.5f, -35, -33.5f, -40, -26, -40);
        base.close();
        on.drawPath(base, p);
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(-9, -123, 51, BALL, BALL_AT, Shader.TileMode.CLAMP));
        on.drawCircle(0, -110, 32, p);
        on.restore();
    }

    @Override public void draw(Canvas on) {
        Rect b = getBounds();
        float h = Math.min(b.height() * high, b.width() * 0.6f / WIDE);
        sign(on, ink, b.exactCenterX(), b.exactCenterY() + h / 2, h);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** a tile of the home's apps row with the name on it, in the plain letters {@code face} or in the {@code display} ones; {@code name} null: the joystick alone in a square */
    static void tile(Canvas on, int w, int h, String name, Typeface face, Typeface display) {
        on.drawColor(GROUND);
        if (name == null) { sign(on, INK, w / 2f, h * 0.81f, h * 0.62f); return; }
        boolean alef = ALEF && name.startsWith("\u0627\u0644");   // the alef and the lam of «الألعاب»
        String word = alef ? name.substring(1) : name;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(alef ? display : face);
        p.setColor(INK);
        float s = h / 170f, size = (alef ? 78 : 46) * s;   // the approved picture's tile is 170 high
        Rect ink = new Rect();
        float high, gap, all;
        while (true) {
            p.setTextSize(size);
            p.getTextBounds(word, 0, word.length(), ink);
            high = size * (alef ? 0.93f : 2.14f);
            gap = size * (alef ? 0.06f : 0.45f);
            all = high * WIDE + gap + ink.width();
            if (all <= w * 0.84f || size < 8) break;   // a longer word: both smaller together
            size *= 0.96f;
        }
        // the word's foot is the joystick's as the alef; beside the word its middle is the word's
        float line = alef ? (h - Math.min(-high, ink.top) - Math.max(0, ink.bottom)) / 2 : h / 2f - (p.ascent() + p.descent()) / 2, foot = alef ? line : (h + high) / 2;
        float start = (w - all) / 2, stick = start + high * WIDE / 2, letters = start + high * WIDE + gap;   // from where the line begins
        boolean rtl = alef || Dir.rtl();
        sign(on, INK, rtl ? w - stick : stick, foot, high);
        on.drawText(word, (rtl ? w - letters - ink.width() : letters) - ink.left, line, p);
    }

    /** the games as an app's icon, {@code size} square (LAYOUT.md §8's shape is the caller's) */
    static Drawable icon(Context c, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        tile(new Canvas(b), size, size, null, null, null);
        return new BitmapDrawable(c.getResources(), b);
    }
}
