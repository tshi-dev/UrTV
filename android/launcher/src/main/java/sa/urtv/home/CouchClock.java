package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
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
        final int dim;   // the scene's dark over a bright sky, under the digits (0: none; CouchPlan.sky): it comes and goes with them
        /** «tvOS»: a picture with no digits on it */
        static final Art NONE = new Art(null, 0, 0, new int[4], 0);
        Art(Bitmap bm, int left, int top, int[] digits, int dim) { this.bm = bm; this.left = left; this.top = top; this.digits = digits; this.dim = dim; }
    }

    /** the scenery to cut out: its alpha alone and its place (px of 1920 x 1080) */
    static final class Cut {
        final Bitmap alpha;
        final int[] at;   // x, y, w, h
        Cut(Bitmap alpha, int[] at) { this.alpha = alpha; this.at = at; }
    }

    /**
     * Off the UI thread. {@code glass}: the scene's blurred copy (any size, the whole screen; null: plain white); {@code pale}: a pale scene, dark digits;
     * {@code lift}: how much a bright sky asks for (CouchPlan.sky); {@code top}: the digits' top (px of 1080); {@code cut}: null when no scenery reaches them; {@code natural}: digits(). Null when there is no memory for it.
     */
    static Art draw(String time, Typeface face, Bitmap glass, boolean pale, int tint, float lift, int top, Cut cut, int w, int h, boolean night, int aside, boolean natural) {
        if (HandsPlan.is(time)) return hands(time, face, pale || lift <= 0f ? 0 : CouchPlan.alpha(CouchPlan.dim(lift), tint), w, h, night, aside);
        try {
            float k = h / 1080f, high = natural ? CouchPlan.NATURAL : CouchPlan.DIGIT;
            Path digits = digits(time, face, k, natural);
            RectF b = new RectF();
            digits.computeBounds(b, true);
            if (b.isEmpty()) return null;
            digits.offset(Math.round(w / 2f + aside * k - b.centerX()), Math.round(top * k));   // the digits' top at top, the middle on the screen's own, or aside px of 1920 from it (CouchPlan.aside)
            digits.computeBounds(b, true);
            Rect r = new Rect();
            b.roundOut(r);
            int pad = CouchPlan.px(52, h);
            int left = Math.max(0, r.left - pad), right = Math.min(w, r.right + pad), up = Math.max(0, r.top - pad), down = Math.min(h, r.bottom + pad);
            Bitmap bm = Bitmap.createBitmap(right - left, down - up, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            c.translate(-left, -up);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            // the shadow first, alone: a shape with a shader casts its own light colours, a glow instead of a shadow
            p.setColor(CouchPlan.alpha(pale ? 0.16f : CouchPlan.shadow(lift), pale ? 0xFFFFFF : tint));
            p.setMaskFilter(new BlurMaskFilter(23 * k, BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(0, 8 * k);
            c.drawPath(digits, p);
            c.restore();
            p.setMaskFilter(null);
            p.setColor(0xFFFFFFFF);
            if (night) p.setColor(NightPics.INK); else p.setShader(fill(glass, pale, lift, r.top, top * k + high * k, w, h));
            c.drawPath(digits, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, k));
            p.setColor(pale ? 0x40FFFFFF : 0x59FFFFFF);
            if (!night) c.drawPath(digits, p);
            if (cut != null) {
                Paint out = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                c.drawBitmap(cut.alpha, null, new RectF(cut.at[0] * k, cut.at[1] * k, (cut.at[0] + cut.at[2]) * k, (cut.at[1] + cut.at[3]) * k), out);
            }
            return new Art(bm, left, up, new int[] {r.left, r.top, r.right, r.bottom}, pale || lift <= 0f ? 0 : CouchPlan.alpha(CouchPlan.dim(lift), tint));
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /**
     * «شكل الساعة: عقارب»: the same finished picture with a dial in it (HandsPlan: the words and every measure). It stands in front of the scenery, on a dark disc
     * of its own, so it reads over any photo; {@code dim}: the scene's dark, which the words at the top were measured with, as with the digits.
     */
    private static Art hands(String words, Typeface face, int dim, int w, int h, boolean night, int aside) {
        try {
            int[] t = HandsPlan.read(words);
            int size = CouchPlan.px(HandsPlan.SIZE, h), left = Math.round(w / 2f + aside * h / 1080f - size / 2f), top = CouchPlan.px(HandsPlan.TOP, h);
            int ink = night ? NightPics.INK : 0xFFFFFDF6, gold = night ? NightPics.INK : 0xFFEBC77F;
            Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            c.scale(size / 200f, size / 200f);
            c.translate(100, 100);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            p.setColor(0xA80C1012);
            c.drawCircle(0, 0, HandsPlan.RIM, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1);
            p.setColor(0x57FFFFFF);
            c.drawCircle(0, 0, HandsPlan.RIM, p);
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 60; i++) {
                boolean hour = i % 5 == 0;
                p.setColor(hour ? ink : ink & 0xFFFFFF | 0x80000000);
                p.setStrokeWidth(hour ? 2.8f : 1.1f);
                c.drawLine(0, -(hour ? HandsPlan.TICK_HOUR : HandsPlan.TICK), 0, -HandsPlan.TICK_END, p);
                c.rotate(6);
            }
            if (t[2] >= 0) {
                c.save();
                c.rotate(HandsPlan.beadAt(t[2]));
                p.setStyle(Paint.Style.FILL);
                p.setColor(gold & 0xFFFFFF | 0x47000000);
                c.drawCircle(0, -HandsPlan.TICK_END, HandsPlan.HALO, p);
                p.setColor(gold);
                c.drawCircle(0, -HandsPlan.TICK_END, HandsPlan.BEAD, p);
                c.restore();
            }
            Paint n = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            n.setTypeface(face);
            boolean latin = t[3] == 1;
            float ring = latin ? HandsPlan.LATIN : HandsPlan.NUM, drop = latin ? HandsPlan.LATIN_DROP : HandsPlan.NUM_DROP;
            n.setTextSize(latin ? HandsPlan.LATIN_SIZE : HandsPlan.NUM_SIZE);
            n.setTextAlign(Paint.Align.CENTER);
            n.setStyle(Paint.Style.FILL_AND_STROKE);   // the digits' own light face, a little heavier: read from the couch
            n.setStrokeWidth(0.9f);
            n.setColor(ink);
            Path shape = new Path();
            for (int i = 1; i <= 12; i++) {
                double a = Math.toRadians(i * 30);
                String v = HandsPlan.numeral(i, latin);
                n.getTextPath(v, 0, v.length(), (float) (ring * Math.sin(a)), (float) (-ring * Math.cos(a)) + drop, shape);
                c.drawPath(shape, n);
            }
            hand(c, p, HandsPlan.minuteAt(t[1]), HandsPlan.MINUTE, HandsPlan.MINUTE_W, ink);
            hand(c, p, HandsPlan.hourAt(t[0], t[1]), HandsPlan.HOUR, HandsPlan.HOUR_W, ink);
            p.setStyle(Paint.Style.FILL);
            p.setColor(gold);
            c.drawCircle(0, 0, HandsPlan.PIN, p);
            return new Art(bm, left, top, new int[] {left, top, left + size, top + size}, dim);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** a thick hand with a dark edge: the two are told apart where one lies over the other */
    private static void hand(Canvas c, Paint p, float deg, float length, float wide, int ink) {
        c.save();
        c.rotate(deg);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(wide + 2 * HandsPlan.EDGE);
        p.setColor(0x9E0C1012);
        c.drawLine(0, 0, 0, -length, p);
        p.setStrokeWidth(wide);
        p.setColor(ink);
        c.drawLine(0, 0, 0, -length, p);
        c.restore();
    }

    /**
     * The digits' own outlines, one beside the other, the top of ٨ (or 8) at y 0 and DIGIT high whatever the font: the same size at every minute, so the digits
     * never grow or shrink from one to the next; {@code natural} (R-1561): CouchPlan.NATURAL high and as wide as the letters are, one scale both ways. Outlines, not text: Android measures large text a few px off and spaces Arabic digits as it likes.
     */
    static Path digits(String time, Typeface face, float k, boolean natural) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face);
        p.setTextSize(200);
        Path one = new Path(), all = new Path();
        RectF b = new RectF();
        p.getTextPath(time.matches(".*[0-9].*") ? "8" : "٨", 0, 1, 0, 0, one);
        one.computeBounds(b, true);
        if (b.isEmpty()) return all;
        float tall = (natural ? CouchPlan.NATURAL : CouchPlan.DIGIT) * k / b.height(), wide = natural ? tall : tall / CouchPlan.TALL, x = 0, foot = -b.top;
        for (int i = 0; i < time.length(); i++) {
            one.reset();
            p.getTextPath(time, i, i + 1, x, foot, one);
            all.addPath(one);
            x += p.measureText(time, i, i + 1) + 200 * CouchPlan.SPACING;
        }
        Matrix m = new Matrix();
        m.setScale(wide, tall);
        all.transform(m);
        return all;
    }

    /** the sky's own colours, lit from the foot up (the approved picture): the blurred copy brightened, then near white where the digits meet the horizon */
    private static Shader fill(Bitmap glass, boolean pale, float lift, float top, float foot, int w, int h) {
        int[] light = pale ? new int[] {0xFF1B2126, 0xFF2A3238} : new int[] {CouchPlan.alpha(CouchPlan.veil(0, lift), 0xFFFFFF), CouchPlan.alpha(CouchPlan.veil(1, lift), 0xFFF8F8), CouchPlan.alpha(CouchPlan.veil(2, lift), 0xFFF6F1)};
        Shader up = pale ? new LinearGradient(0, top, 0, foot, light, null, Shader.TileMode.CLAMP) : new LinearGradient(0, top, 0, foot, light, CouchPlan.DIGIT_AT, Shader.TileMode.CLAMP);
        if (pale) return up;
        if (glass == null) return new LinearGradient(0, top, 0, foot, LightStart.on() ? 0xFFEBD9E6 : 0xFFD9DCE8, LightStart.on() ? 0xFFFFFAF2 : 0xFFFFFFFF, Shader.TileMode.CLAMP);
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

    /** the finished clock on a canvas of {@code w} x {@code h}, the dark over its bright sky under it (HomeMini; the home's own is Face) */
    static void paint(Canvas c, Art art, int w, int h) {
        if (art == null || art.bm == null) return;
        if (art.dim != 0) {
            float k = h / 1080f;
            Paint sky = new Paint(Paint.DITHER_FLAG);
            sky.setShader(new LinearGradient(0, CouchPlan.DIM_FOOT * k, 0, CouchPlan.DIM_END * k, art.dim, art.dim & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, CouchPlan.DIM_END * k, sky);
        }
        c.drawBitmap(art.bm, art.left, art.top, null);
    }

    /** the view: the finished bitmap copied at its place; the one before stays until the next is given */
    static final class Face extends View {
        private Art art;
        private final Paint copy = new Paint(), sky = new Paint(Paint.DITHER_FLAG);   // copy: no filter, no scale, the pixels as they were made
        private int skyOf;

        Face(Context c) {
            super(c);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the header's clock says the time to a screen reader
        }

        /** it fades with no picture of the whole screen made for it: the dark over the sky and the digits each with their own share (a slow TV) */
        @Override public boolean hasOverlappingRendering() { return false; }

        void art(Art a) { if (a != null && a != art) { art = a; invalidate(); } }
        void clear() { art = null; }
        Art art() { return art; }

        @Override protected void onDraw(Canvas c) {
            if (art == null || art.bm == null) return;
            if (art.dim != 0) {
                float k = getHeight() / 1080f;
                if (art.dim != skyOf || sky.getShader() == null) {
                    skyOf = art.dim;
                    sky.setShader(new LinearGradient(0, CouchPlan.DIM_FOOT * k, 0, CouchPlan.DIM_END * k, art.dim, art.dim & 0xFFFFFF, Shader.TileMode.CLAMP));
                }
                c.drawRect(0, 0, getWidth(), CouchPlan.DIM_END * k, sky);
            }
            c.drawBitmap(art.bm, art.left, art.top, copy);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { sky.setShader(null); }
    }
}
