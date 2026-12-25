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
import android.view.View;

/**
 * 4.3.3 «الآفاق»: the big glass clock of a scene (docs/mockups). The digits are filled with the scene's glass copy (blurred and brightened, the
 * same trick as couch-tv's CSS background-clip: text, here a BitmapShader), frosted (less colour, a white veil, a little see-through: frost()), with a
 * thin bright rim and a soft dark shadow so they read on any scene; a pale scene has a dark fill instead. The view covers the whole screen, so the glass lines up with the photo under it. It draws only
 * when the time changes (once a minute); nothing animates.
 */
final class SceneClock extends View {
    // 4.4 the owner (stair-stepped edges on the TV): every layer drawn at the digits' real size, smooth: anti-aliased outlines, the glass copy sampled
    // with filtering (never its 160 x 90 pixels as blocks), the text laid out at its true size (no hinting to whole pixels), and no bitmap scaled
    static final int SMOOTH = Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG;
    private final Paint fill = new Paint(SMOOTH), edge = new Paint(SMOOTH), sheen = new Paint(SMOOTH), shadow = new Paint(SMOOTH);
    private final Rect bounds = new Rect();
    private String text = "";
    private int[] box;            // the digits' box: left, top, right, bottom (ScenePlan.clockBox)
    private Bitmap glass;
    private boolean dark;
    private final float density;

    SceneClock(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(0.8f * density);   // 1.6 px at 1080p: thin and bright
        shadow.setColor(0x00000000);
        setWillNotDraw(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // the header's clock still says the time to a screen reader
    }

    void setTypeface(Typeface t) { fill.setTypeface(t); edge.setTypeface(t); sheen.setTypeface(t); shadow.setTypeface(t); invalidate(); }

    void setTime(CharSequence t) {
        String s = t == null ? "" : t.toString();
        if (s.equals(text)) return;
        text = s;
        invalidate();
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
        shaderFor(getWidth(), getHeight());
        invalidate();
    }

    /** docs/design/LAYOUT.md: the home is light (its pale veil over the picture): the digits are the dark glass, never the white frost that vanished into it */
    private boolean light, darkScene;

    void setLight(boolean l) {
        if (l == light) return;
        light = l;   // kept for the rim only: the digits follow the picture (LAYOUT.md §7)
        dark = darkScene;
        shaderFor(getWidth(), getHeight());
        invalidate();
    }

    void setScene(Bitmap glassCopy, int[] digits, boolean darkClock) {
        glass = glassCopy;
        box = digits;
        darkScene = darkClock;
        dark = darkClock;   // LAYOUT.md §7: by the picture behind (a pale sky: the ink; a night sky: the frost), never by the light of the home, whose veil is thin over the digits
        shaderFor(getWidth(), getHeight());
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shaderFor(w, h); }

    /** 4.4 «صور ليلية»: the digits in one soft colour (0: the glass) */
    private int soft;
    void setSoft(int color) { if (color != soft) { soft = color; shaderFor(getWidth(), getHeight()); invalidate(); } }

    private void shaderFor(int w, int h) {
        if (soft != 0) {
            fill.setShader(null);
            fill.setColorFilter(null);
            fill.setColor(soft);
            edge.setColor(0);
            shadow.setColor(0x33000000);
            shadow.setShadowLayer(12 * density, 0, 3 * density, 0x59000000);
            return;
        }
        if (glass == null || w == 0 || h == 0) { fill.setShader(null); return; }
        BitmapShader sh = new BitmapShader(glass, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(w / (float) glass.getWidth(), h / (float) glass.getHeight());   // the glass copy is half size: stretched over the screen
        float[] f = ScenePlan.frame(crop, w, h, zoom);   // the picture's crop and zoom, as the photo under it has them
        m.postScale(f[0], f[0]);
        m.postTranslate(f[1], f[2]);
        sh.setLocalMatrix(m);
        fill.setShader(sh);
        fill.setColorFilter(new ColorMatrixColorFilter(dark ? ink() : frost(false)));   // a pale scene: solid deep ink; else the near-white frost
        fill.setAlpha(0xFF);   // LAYOUT.md §7: opaque, so the sky behind never thins the digits   // a little see-through: the scene shows faintly through the frost (never on the light veil)
        edge.setColor(dark ? 0x9914161A : 0xE6FFFFFF);   // a thin bright rim, on a dark clock too (the fog scene's); the light's own ink round the digits on its veil
        shadow.setColor(0x33000000);
        shadow.setShadowLayer(12 * density, 0, 3 * density, 0x59000000);   // soft: the digits read on a bright sky and a dark one
    }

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
        if (box == null || text.isEmpty() || getWidth() == 0 || getHeight() == 0) return null;
        try {
            Bitmap m = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ALPHA_8);
            Paint p = new Paint(fill);
            p.setShader(null);
            p.setColorFilter(null);
            p.setAlpha(255);
            int boxH = box[3] - box[1], boxW = box[2] - box[0];
            p.setTextSize(100);
            Rect r = new Rect();
            p.getTextBounds(text, 0, text.length(), r);
            if (r.height() <= 0 || r.width() <= 0) return null;
            float size = 100f * boxH / r.height();
            if (r.width() * size / 100f > boxW) size = 100f * boxW / r.width();
            p.setTextSize(size);
            p.getTextBounds(text, 0, text.length(), r);
            new Canvas(m).drawText(text, box[0] + (boxW - r.width()) / 2f - r.left, box[3] - r.bottom, p);
            return m;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    int[] box() { return box; }

    @Override protected void onDraw(Canvas c) {
        if (box == null || text.isEmpty() || glass == null) return;
        int boxH = box[3] - box[1], boxW = box[2] - box[0];
        fill.setTextSize(100);
        fill.getTextBounds(text, 0, text.length(), bounds);
        if (bounds.height() <= 0 || bounds.width() <= 0) return;
        float size = 100f * boxH / bounds.height();
        if (bounds.width() * size / 100f > boxW) size = 100f * boxW / bounds.width();   // a long time («١٢:٣٠ م») narrows, never spills
        for (Paint p : new Paint[] {fill, edge, sheen, shadow}) p.setTextSize(size);
        fill.getTextBounds(text, 0, text.length(), bounds);
        float x = box[0] + (boxW - bounds.width()) / 2f - bounds.left;
        float y = box[3] - bounds.bottom;   // the digits stand on the box's bottom line, where the scenery crosses them
        sheen.setShader(new LinearGradient(x, box[1], x + bounds.width() * 0.6f, box[3],
                new int[] {0x8CFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x38FFFFFF}, new float[] {0f, 0.38f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(text, x, y, shadow);   // the soft dark shadow under the glass
        c.drawText(text, x, y, fill);
        if (!dark) c.drawText(text, x, y, sheen);   // the light's digits are solid ink: no white sheen across them (LAYOUT.md §7)
        c.drawText(text, x, y, edge);
    }
}
