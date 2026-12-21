package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * 4.4 «كنبة» (docs/design/LAYOUT.md §10): the big clock as ONE finished picture. The digits (their fill the scene's own blurred copy, a fine light edge, a soft
 * shadow) are drawn by the CPU into a bitmap of their own box, off the UI thread, and the scenery is cut out of that same bitmap; the view only copies it to
 * the screen, pixel for pixel. The digits and the mountain in front of them are one thing and cannot come apart, and no TV's GPU draws a letter of it.
 */
final class CouchClock {
    private CouchClock() { }

    /** the finished clock and where it goes (screen px, whole numbers: nothing is scaled) */
    static final class Art {
        final Bitmap bm;
        final int left, top;
        final int[] digits;   // the digits' own box on the screen
        Art(Bitmap bm, int left, int top, int[] digits) { this.bm = bm; this.left = left; this.top = top; this.digits = digits; }
    }

    /** the scenery to cut out: its alpha alone and its place (px of 1920 x 1080) */
    static final class Cut {
        final Bitmap alpha;
        final int[] at;   // x, y, w, h
        Cut(Bitmap alpha, int[] at) { this.alpha = alpha; this.at = at; }
    }

    /**
     * Off the UI thread. {@code glass}: the scene's blurred copy (any size, the whole screen; null: plain white); {@code pale}: a pale scene, dark digits;
     * {@code top}: the digits' top (px of 1080); {@code cut}: null when no scenery reaches them. Null when there is no memory for it.
     */
    static Art draw(String time, Typeface face, Bitmap glass, boolean pale, int tint, int top, Cut cut, int w, int h) {
        try {
            float k = h / 1080f;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            p.setTypeface(face);
            p.setTextScaleX(1f / CouchPlan.TALL);
            p.setLetterSpacing(CouchPlan.SPACING * CouchPlan.TALL);
            Rect r = new Rect();
            // the face's own ٨ (8) is DIGIT high whatever the font: the same size at every minute, so the digits never grow or shrink from one to the next
            p.setTextSize(200);
            String eight = time.matches(".*[0-9].*") ? "8" : "٨";
            p.getTextBounds(eight, 0, 1, r);
            if (r.height() <= 0) return null;
            p.setTextSize(200f * CouchPlan.DIGIT * k / r.height());
            p.getTextBounds(eight, 0, 1, r);
            float foot = top * k - r.top;   // the line the digits stand on
            p.getTextBounds(time, 0, time.length(), r);
            if (r.width() <= 0) return null;
            float x = Math.round(w / 2f - r.width() / 2f - r.left);
            foot = Math.round(foot);
            int pad = CouchPlan.px(44, h);
            int left = Math.max(0, (int) x + r.left - pad), right = Math.min(w, (int) x + r.right + pad), up = Math.max(0, (int) foot + r.top - pad), down = Math.min(h, (int) foot + r.bottom + pad);
            Bitmap bm = Bitmap.createBitmap(right - left, down - up, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            c.translate(-left, -up);
            p.setColor(0xFFFFFFFF);
            p.setShader(fill(glass, pale, foot + r.top, foot, w, h));
            p.setShadowLayer(14 * k, 0, 8 * k, CouchPlan.alpha(pale ? 0.16f : 0.4f, pale ? 0xFFFFFF : tint));
            c.drawText(time, x, foot, p);
            p.clearShadowLayer();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, k));
            p.setColor(pale ? 0x40FFFFFF : 0x59FFFFFF);
            c.drawText(time, x, foot, p);
            if (cut != null) {
                Paint out = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                c.drawBitmap(cut.alpha, null, new RectF(cut.at[0] * k, cut.at[1] * k, (cut.at[0] + cut.at[2]) * k, (cut.at[1] + cut.at[3]) * k), out);
            }
            return new Art(bm, left, up, new int[] {(int) x + r.left, (int) foot + r.top, (int) x + r.right, (int) foot + r.bottom});
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** the sky's own colours, lit from the foot up (the approved picture): the blurred copy brightened, then near white where the digits meet the horizon */
    private static Shader fill(Bitmap glass, boolean pale, float top, float foot, int w, int h) {
        int[] light = pale ? new int[] {0xFF1B2126, 0xFF2A3238} : new int[] {0x4DFFFFFF, 0xA6FFFFFF, 0xE6FFFFFF};
        Shader up = pale ? new LinearGradient(0, top, 0, foot, light, null, Shader.TileMode.CLAMP) : new LinearGradient(0, top, 0, foot, light, new float[] {0.08f, 0.48f, 0.86f}, Shader.TileMode.CLAMP);
        if (pale) return up;
        if (glass == null) return new LinearGradient(0, top, 0, foot, 0xFFD9DCE8, 0xFFFFFFFF, Shader.TileMode.CLAMP);
        Bitmap small = bright(glass);
        BitmapShader sky = new BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(w / (float) small.getWidth(), h / (float) small.getHeight());
        sky.setLocalMatrix(m);
        return new ComposeShader(sky, up, PorterDuff.Mode.SRC_OVER);
    }

    /** the blurred copy a step brighter and a little richer; the digits keep the sky's hue and stand from it */
    private static Bitmap bright(Bitmap glass) {
        int w = Math.min(240, glass.getWidth()), h = Math.max(1, w * glass.getHeight() / glass.getWidth());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(1.25f);
        ColorMatrix lift = new ColorMatrix(new float[] {0.62f, 0, 0, 0, 78, 0, 0.62f, 0, 0, 78, 0, 0, 0.62f, 0, 78, 0, 0, 0, 1, 0});
        m.postConcat(lift);
        p.setColorFilter(new ColorMatrixColorFilter(m));
        new Canvas(b).drawBitmap(glass, null, new Rect(0, 0, w, h), p);
        return b;
    }

    /** the view: the finished bitmap copied at its place; the one before stays until the next is given */
    static final class Face extends View {
        private Art art;
        private final Paint copy = new Paint();   // no filter, no scale: the pixels as they were made

        Face(Context c) {
            super(c);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the header's clock says the time to a screen reader
        }

        void art(Art a) { if (a != null && a != art) { art = a; invalidate(); } }
        void clear() { art = null; }
        Art art() { return art; }

        @Override protected void onDraw(Canvas c) { if (art != null) c.drawBitmap(art.bm, art.left, art.top, copy); }
    }
}
