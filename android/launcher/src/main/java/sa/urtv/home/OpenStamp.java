package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** R-1450: a large letter as two small masks, the screensaver's own way of drawing it (SaverOpening.Stamp, R-1124: the same lines, tests/home_to_saver_test.py), so the last picture of the home is its first */
final class OpenStamp {
    static final float FROM = 200, DROP = 0.012f;
    static final int SHADE = 0x73000000, SMALL = 4;
    private final Bitmap shape, shadow;
    private final float size;
    private final int left, top, reach;   // the shape's corner from the letter's own foot; the room round it in the shadow's mask

    private OpenStamp(Bitmap shape, Bitmap shadow, float size, int left, int top, int reach) { this.shape = shape; this.shadow = shadow; this.size = size; this.left = left; this.top = top; this.reach = reach; }

    static float reach(float size) { return Math.min(60, size * 0.16f); }

    /** null: nothing to draw, or no memory for it */
    static OpenStamp of(OpenClock.Letter l, Typeface face) {
        try {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (face != null) p.setTypeface(face);
            p.setFontFeatureSettings("tnum");
            p.setTextSize(l.size);
            android.graphics.Path path = new android.graphics.Path();
            p.getTextPath(l.text, 0, l.text.length(), 0, 0, path);
            RectF b = new RectF();
            path.computeBounds(b, true);
            if (b.isEmpty()) return null;
            int left = (int) Math.floor(b.left) - 1, top = (int) Math.floor(b.top) - 1, w = (int) Math.ceil(b.right) + 2 - left, h = (int) Math.ceil(b.bottom) + 2 - top;
            int reach = (int) Math.ceil(reach(l.size) * 2 / SMALL) * SMALL;
            Bitmap shape = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
            Canvas c = new Canvas(shape);
            c.translate(-left, -top);
            c.drawPath(path, p);
            Bitmap shadow = Bitmap.createBitmap((w + 2 * reach) / SMALL + 1, (h + 2 * reach) / SMALL + 1, Bitmap.Config.ALPHA_8);
            c = new Canvas(shadow);
            c.scale(1f / SMALL, 1f / SMALL);
            float off = 2 * (w + 2 * reach);   // the letter itself stands outside the mask, only its shadow falls in it
            c.translate(reach - left - off, reach - top);
            p.setShadowLayer(reach(l.size), off, 0, 0xFF000000);
            c.drawPath(path, p);
            return new OpenStamp(shape, shadow, l.size, left, top, reach);
        } catch (RuntimeException | OutOfMemoryError e) { return null; }
    }

    /** at the letter's place and size: at its own size pixel for pixel, on the way to another a little larger or smaller */
    void draw(Canvas g, OpenClock.Letter l, Paint ink) {
        float k = l.size / size;
        g.save();
        if (k == 1) g.translate(Math.round(l.x), Math.round(l.base)); else { g.translate(l.x, l.base); g.scale(k, k); }
        ink.clearShadowLayer();
        ink.setFilterBitmap(true);
        ink.setColor((SHADE >>> 24) * (l.color >>> 24) / 255 << 24);   // it comes in with its letter
        float x = left - reach, y = top - reach + size * DROP;
        g.drawBitmap(shadow, null, new RectF(x, y, x + shadow.getWidth() * SMALL, y + shadow.getHeight() * SMALL), ink);
        ink.setColor(l.color);
        g.drawBitmap(shape, left, top, ink);
        g.restore();
    }
}
