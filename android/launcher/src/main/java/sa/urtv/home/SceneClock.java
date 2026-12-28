package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/**
 * 4.3.3 «الآفاق»: the big glass clock of a scene (docs/mockups). The digits are filled with the scene's glass copy (blurred and brightened, the
 * same trick as couch-tv's CSS background-clip: text, here a BitmapShader), frosted (less colour, a white veil, a little see-through: frost()), with a
 * thin bright rim and a soft dark shadow so they read on any scene; a pale scene has a dark fill instead. The view covers the whole screen, so the glass lines up with the photo under it. It draws only
 * when the time changes (once a minute); nothing animates.
 * R-1124: the digits are ONE finished picture of their own box, made by the CPU off the UI thread (Digits.make) when the minute, the photo or the look changes, and the
 * view only copies it, pixel for pixel. Letters this large (over 256 px) are paths to the GPU, and Android 8 and 9 cut a path in triangles: thin lines
 * crossed the digits. The picture before stays until the next is ready, so nothing flickers at the change of the minute.
 */
final class SceneClock extends View {
    // 4.4 the owner (stair-stepped edges on the TV): every layer drawn at the digits' real size, smooth: anti-aliased outlines, the glass copy sampled
    // with filtering (never its 160 x 90 pixels as blocks), the text laid out at its true size (no hinting to whole pixels), and no bitmap scaled
    static final int SMOOTH = Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG;
    private Typeface face;
    private String text = "";
    private int[] box;            // the digits' box: left, top, right, bottom (ScenePlan.clockBox)
    private Bitmap glass;
    private boolean dark;
    private final float density;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Digits shown;         // what is on the screen, finished
    private boolean asked;
    private int gen;

    SceneClock(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the header's clock still says the time to a screen reader
    }

    void setTypeface(Typeface t) { face = t; again(); }

    void setTime(CharSequence t) {
        String s = t == null ? "" : t.toString();
        if (s.equals(text)) return;
        text = s;
        again();
    }

    /** {@code r} once, when the digits asked for stand finished; at once when there is nothing to draw, and after a second whatever happens (R-1139) */
    void whenReady(Runnable r) {
        ready = r;
        if (glass == null || box == null || text.isEmpty() || !asked && shown != null) { tell(); return; }
        ui.postDelayed(() -> { if (ready == r) tell(); }, 1000);
    }

    private Runnable ready;
    private void tell() { Runnable r = ready; ready = null; if (r != null) r.run(); }

    /** the digits are made again, once for all that changes in this turn of the UI thread; what is shown stays until they are ready */
    private void again() {
        if (glass == null || box == null || text.isEmpty()) { gen++; shown = null; invalidate(); return; }
        if (asked) return;
        asked = true;
        ui.post(() -> {
            asked = false;
            final int g = ++gen;
            if (glass == null || box == null || text.isEmpty() || getWidth() == 0 || getHeight() == 0) return;
            final Digits d = new Digits(text, face, glass, box, dark, soft, crop, zoom, getWidth(), getHeight(), density);
            new Thread(() -> {
                d.make();
                ui.post(() -> { if (g == gen) { shown = d; invalidate(); tell(); } });
            }, "glass-clock").start();
        });
    }

    /** 4.4 the picture behind is zoomed by k about the screen's top centre (ScenePlan.zoom): the glass in the digits follows it */
    private float zoom = 1f;

    void setZoom(float k) { setFrame(crop, k); }

    /** 4.4 the picture's framing (ScenePlan.frame: its crop, then the zoom k): the glass in the digits follows it; the digits never move */
    private int[] crop = ScenePlan.WHOLE;

    void setFrame(int[] c, float k) {
        int[] cc = c == null ? ScenePlan.WHOLE : c;
        if (k == zoom && java.util.Arrays.equals(cc, crop)) return;
        zoom = k;
        crop = cc;
        again();
    }

    /** docs/design/LAYOUT.md: the home is light (its pale veil over the picture): the digits are the dark glass, never the white frost that vanished into it */
    private boolean light, darkScene;

    void setLight(boolean l) {
        if (l == light) return;
        light = l;   // kept for the rim only: the digits follow the picture (LAYOUT.md §7)
        dark = darkScene;
        again();
    }

    void setScene(Bitmap glassCopy, int[] digits, boolean darkClock) {
        glass = glassCopy;
        box = digits;
        darkScene = darkClock;
        dark = darkClock;   // LAYOUT.md §7: by the picture behind (a pale sky: the ink; a night sky: the frost), never by the light of the home, whose veil is thin over the digits
        again();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { again(); }

    /** 4.4 «صور ليلية»: the digits in one soft colour (0: the glass) */
    private int soft;
    void setSoft(int color) { if (color != soft) { soft = color; again(); } }

    /**
     * 4.4 the frost (the owner: lighter, crisp, never a pink or washed cast): the glass copy's colour taken 40 % toward grey, then a white veil
     * (out = in x 0.44 + 52 %, LAYOUT.md §7: 3:1 at least); a pale scene's dark clock: the copy darkened instead.
     */
    static ColorMatrix frost(boolean dark) {
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0.6f);
        ColorMatrix lift = new ColorMatrix();
        if (dark) lift.setScale(0.42f, 0.42f, 0.42f, 1f);
        else lift.set(new float[] {0.25f, 0, 0, 0, 190, 0, 0.25f, 0, 0, 190, 0, 0, 0.25f, 0, 190, 0, 0, 0, 1, 0});   // LAYOUT.md §7: out = in x 0.25 + 75 %, a near-white frost ≥ 3:1 over any night sky (0.72 + 30 % measured 2.55:1, 0.44 + 52 % 2.16:1)
        cm.postConcat(lift);
        return cm;
    }

    /** LAYOUT.md §6: the light home lays its pale veil over the scene and these digits: they are the glass darkened to a deep ink (a quarter of its light,
     *  greyed), so after the veil they still stand from the sky as dark glass, never the white frost that was the veil's own colour */
    static ColorMatrix ink() {   // LAYOUT.md §7: a solid deep ink (the light's own #14161A), the picture only a breath in it: ≥ 3:1 on the light veil
        ColorMatrix cm = new ColorMatrix();
        cm.set(new float[] {0.06f, 0, 0, 0, 16, 0, 0.06f, 0, 0, 18, 0, 0, 0.06f, 0, 22, 0, 0, 0, 1, 0});
        return cm;
    }

    /**
     * LAYOUT.md §6's check (a debug build, LayoutProbe.clockContrast): the digits as drawn now, as a mask in this view's coordinates (1 where a digit
     * is), the box they stand in; null while nothing is drawn
     */
    Bitmap digitMask() {
        Digits d = shown;
        if (d == null || getWidth() == 0 || getHeight() == 0) return null;
        try {
            Bitmap m = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ALPHA_8);
            return d.mask(new Canvas(m)) ? m : null;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    int[] box() { return box; }

    @Override protected void onDraw(Canvas c) {
        if (shown == null) return;
        if (shown.bm != null) c.drawBitmap(shown.bm, shown.left, shown.top, null);   // whole pixels, no filter, no scale
        else shown.paint(c);   // no memory for it: as before
    }

    /** the digits of one minute over one picture: everything they are made of, taken on the UI thread; made and drawn from it anywhere */
    private static final class Digits {
        private final Paint fill = new Paint(SMOOTH), edge = new Paint(SMOOTH), sheen = new Paint(SMOOTH), shadow = new Paint(SMOOTH);
        private final Rect bounds = new Rect();
        private final String text;
        private final int[] box;
        private final boolean dark;
        private final int w, h, pad;
        private float x, y;
        Bitmap bm;
        int left, top;

        Digits(String text, Typeface face, Bitmap glass, int[] box, boolean dark, int soft, int[] crop, float zoom, int w, int h, float density) {
            this.text = text; this.box = box; this.dark = dark; this.w = w; this.h = h;
            pad = (int) Math.ceil(30 * density);   // the soft shadow's reach
            for (Paint p : new Paint[] {fill, edge, sheen, shadow}) p.setTypeface(face);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(0.8f * density);   // 1.6 px at 1080p: thin and bright
            shadow.setColor(0x33000000);
            shadow.setShadowLayer(12 * density, 0, 3 * density, 0x59000000);   // soft: the digits read on a bright sky and a dark one
            if (soft != 0) {
                fill.setColor(soft);
                edge.setColor(0);
                return;
            }
            BitmapShader sh = new BitmapShader(glass, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(w / (float) glass.getWidth(), h / (float) glass.getHeight());   // the glass copy is half size: stretched over the screen
            float[] f = ScenePlan.frame(crop, w, h, zoom);   // the picture's crop and zoom, as the photo under it has them
            m.postScale(f[0], f[0]);
            m.postTranslate(f[1], f[2]);
            sh.setLocalMatrix(m);
            fill.setShader(sh);
            fill.setColorFilter(new ColorMatrixColorFilter(dark ? ink() : frost(false)));   // a pale scene: solid deep ink; else the near-white frost
            fill.setAlpha(0xFF);   // LAYOUT.md §7: opaque, so the sky behind never thins the digits
            edge.setColor(dark ? 0x9914161A : 0xE6FFFFFF);   // a thin bright rim, on a dark clock too (the fog scene's); the light's own ink round the digits on its veil
        }

        /** off the UI thread: the digits' own box as a picture, no larger than it needs; {@code bm} stays null when there is no memory for it */
        void make() {
            try {
                if (!place()) return;
                left = Math.max(0, (int) Math.floor(x + bounds.left) - pad);
                top = Math.max(0, (int) Math.floor(y + bounds.top) - pad);
                int right = Math.min(w, (int) Math.ceil(x + bounds.right) + pad), foot = Math.min(h, (int) Math.ceil(y + bounds.bottom) + pad);
                Bitmap b = Bitmap.createBitmap(right - left, foot - top, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                c.translate(-left, -top);
                paint(c);
                b.prepareToDraw();   // on its way to the GPU before the frame that shows it
                bm = b;
            } catch (RuntimeException | OutOfMemoryError e) {
                bm = null;
            }
        }

        /** the digits' size and place in their box; false when there is nothing to draw */
        private boolean place() {
            int boxH = box[3] - box[1], boxW = box[2] - box[0];
            fill.setTextSize(100);
            fill.getTextBounds(text, 0, text.length(), bounds);
            if (bounds.height() <= 0 || bounds.width() <= 0) return false;
            float size = 100f * boxH / bounds.height();
            if (bounds.width() * size / 100f > boxW) size = 100f * boxW / bounds.width();   // a long time («١٢:٣٠ م») narrows, never spills
            for (Paint p : new Paint[] {fill, edge, sheen, shadow}) p.setTextSize(size);
            fill.getTextBounds(text, 0, text.length(), bounds);
            x = box[0] + (boxW - bounds.width()) / 2f - bounds.left;
            y = box[3] - bounds.bottom;   // the digits stand on the box's bottom line, where the scenery crosses them
            return true;
        }

        void paint(Canvas c) {
            if (!place()) return;
            sheen.setShader(new LinearGradient(x, box[1], x + bounds.width() * 0.6f, box[3],
                    new int[] {0x8CFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x38FFFFFF}, new float[] {0f, 0.38f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawText(text, x, y, shadow);   // the soft dark shadow under the glass
            c.drawText(text, x, y, fill);
            if (!dark) c.drawText(text, x, y, sheen);   // the light's digits are solid ink: no white sheen across them (LAYOUT.md §7)
            c.drawText(text, x, y, edge);
        }

        /** the digits' shape alone, on a canvas of the whole view */
        boolean mask(Canvas c) {
            if (!place()) return false;
            Paint p = new Paint(SMOOTH);
            p.setTypeface(fill.getTypeface());
            p.setTextSize(fill.getTextSize());
            c.drawText(text, x, y, p);
            return true;
        }
    }
}
