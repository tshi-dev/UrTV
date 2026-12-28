package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * R-1063 (the owner, on SmartTube's tile: «better design, no beta, like the original logo»): the one app whose picture on the home is our own drawing, SmartTube and
 * its beta alike: a red screen on a small foot with a white triangle, and beside it on a wide tile the word, on the near white of YouTube's banner. Two
 * vectors (own_mark, own_word), drawn once at the size asked; never YouTube's own shape or letters. The person's own icon (IconStore) comes before it.
 */
final class OwnArt {
    private OwnArt() { }

    static final String NAME = "SmartTube";
    private static final String BETA = "org.smarttube.beta";
    /** the ground of YouTube's banner */
    static final int GROUND = 0xFFF5F5F5;
    /** on the wide tile, parts of its width: the mark, the air after it, and all of it with the word (YouTube's own takes about three quarters) */
    static final float MARK = 0.21f, GAP = 0.028f, WHOLE = 0.78f;
    /** on a square: the mark's width, as YouTube's is on its own; the corner where a list draws the square as it is */
    static final float SQUARE = 0.73f, CORNER = 0.18f;

    static boolean is(String pkg) { return SuggestedApps.SMARTTUBE.equals(pkg) || BETA.equals(pkg); }

    /** the 16:9 tile, to its edges (the tile cuts its own corners) */
    static Drawable wide(Context c, int w) {
        int h = w * 9 / 16;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.eraseColor(GROUND);
        Canvas cv = new Canvas(b);
        float x = w * (1 - WHOLE) / 2;
        put(cv, c.getDrawable(R.drawable.own_mark), x, h / 2f, w * MARK);
        put(cv, c.getDrawable(R.drawable.own_word), x + w * (MARK + GAP), h / 2f, w * (WHOLE - MARK - GAP));
        return new BitmapDrawable(c.getResources(), b);
    }

    /** the square, {@code size} px; {@code corner} a part of it, 0: to its edges */
    static Drawable square(Context c, int size, float corner) {
        size = Math.max(8, size);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(GROUND);
        cv.drawRoundRect(0, 0, size, size, size * corner, size * corner, p);
        put(cv, c.getDrawable(R.drawable.own_mark), size * (1 - SQUARE) / 2, size / 2f, size * SQUARE);
        return new BitmapDrawable(c.getResources(), b);
    }

    /** the mark alone, {@code w} px wide, on nothing: for the icon editor, where the ground is the person's */
    static Drawable mark(Context c, int w) {
        Drawable d = c.getDrawable(R.drawable.own_mark);
        int h = Math.round((float) w * d.getIntrinsicHeight() / d.getIntrinsicWidth());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        put(new Canvas(b), d, 0, h / 2f, w);
        return new BitmapDrawable(c.getResources(), b);
    }

    /** the vector from x, its middle at y, w wide, in its own shape */
    private static void put(Canvas cv, Drawable d, float x, float y, float w) {
        int dw = Math.round(w), dh = Math.round(w * d.getIntrinsicHeight() / d.getIntrinsicWidth()), l = Math.round(x), t = Math.round(y - dh / 2f);
        d.setBounds(l, t, l + dw, t + dh);
        d.draw(cv);
    }
}
