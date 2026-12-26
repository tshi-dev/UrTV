package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.lang.ref.WeakReference;

/**
 * R-1078: a block of «مركز التحكم» as glass. There is ONE blurred picture for the whole page: the small copy of the home's photo that the home made when
 * the photo changed (GlassSource, 240 x 135, blurred off the main thread), or the same made once of a scene, in the glass's colours (ControlTint). Each block draws its own window of it in
 * one pass, with a soft light from its top corner. No line round it. A TV with little memory has none ({@link #sheet} null): a plain soft block.
 */
final class ControlGlass extends Drawable {
    /** the page's one picture, and where it lies on the page (as the photo itself lies: filling it, from the middle) */
    static final class Sheet {
        final Bitmap picture;
        final int[] px;
        final RectF at;
        final GlassStyle.Look look;
        final WeakReference<Bitmap> of;   // what it was made from
        final int pageW, pageH;

        Sheet(int[] px, RectF at, GlassStyle.Look look, Bitmap of, int w, int h) {
            pageW = w;
            pageH = h;
            this.px = px;
            this.at = at;
            this.look = look;
            this.of = new WeakReference<>(of);
            picture = Bitmap.createBitmap(px, GlassStyle.W, GlassStyle.H, Bitmap.Config.ARGB_8888);
        }

        /** still the glass of this photo, look and screen */
        boolean fits(Bitmap b, GlassStyle.Look l, int w, int h) { return b != null && b == of.get() && l.light == look.light && l.scrim == look.scrim && l.sub == look.sub && w == pageW && h == pageH; }

        /** the glass's colour at a place of the page */
        int colour(float x, float y) { return ControlTint.at(px, GlassStyle.W, GlassStyle.H, (x - at.left) / at.width(), (y - at.top) / at.height()); }
    }

    /**
     * Off the main thread: the glass over the photo on the home, on a page w x h; {@code was} itself when nothing changed, null when there is no small copy yet.
     * {@code scene}: the photo is a scene's (كنبة, tvOS, «الآفاق»), of which the home keeps no small copy while it shows: made here, once a scene.
     */
    static Sheet sheet(Context c, GlassStyle.Look l, Bitmap photo, boolean scene, int w, int h, Sheet was) {
        Bitmap b = scene ? photo : GlassSource.backdrop(c);
        if (b == null || b.isRecycled()) return null;
        if (was != null && was.fits(b, l, w, h)) return was;
        int[] px;
        if (scene) px = GlassSource.blurred(b);
        else {
            if (b.getWidth() != GlassStyle.W || b.getHeight() != GlassStyle.H) return null;
            px = new int[GlassStyle.W * GlassStyle.H];
            b.getPixels(px, 0, GlassStyle.W, 0, 0, GlassStyle.W, GlassStyle.H);
        }
        int pw = photo == null || photo.isRecycled() ? GlassStyle.W : photo.getWidth(), ph = photo == null || photo.isRecycled() ? GlassStyle.H : photo.getHeight();
        float k = Math.max(w / (float) pw, h / (float) ph), x = (w - pw * k) / 2, y = (h - ph * k) / 2;
        return new Sheet(ControlTint.glass(px, l), new RectF(x, y, x + pw * k, y + ph * k), l, b, w, h);
    }

    /**
     * R-1110 the same picture for a home whose photo fills the screen with no veil over it («الملعب», SportGlass); off the main thread, null when there is no small copy yet.
     * R-1127 {@code scene}: the scene of «الآفاق» that shows now, and {@code frame} the part of it on the screen: its glass is made here (the home's small copy is of an older photo);
     * null while one of the wall photos shows.
     */
    static Sheet home(Context c, GlassStyle.Look l, int w, int h, Bitmap scene, int[] frame) {
        if (scene != null) {
            float[] at = ScenePlan.under(scene.getWidth(), scene.getHeight(), frame, w, h);
            return new Sheet(ControlTint.glass(GlassSource.blurred(scene), l, 0), new RectF(at[0], at[1], at[2], at[3]), l, scene, w, h);
        }
        Bitmap b = GlassSource.backdrop(c);
        if (b == null || b.isRecycled() || b.getWidth() != GlassStyle.W || b.getHeight() != GlassStyle.H) return null;
        int[] px = new int[GlassStyle.W * GlassStyle.H];
        b.getPixels(px, 0, GlassStyle.W, 0, 0, GlassStyle.W, GlassStyle.H);
        return new Sheet(ControlTint.glass(px, l, 0), new RectF(0, 0, w, h), l, b, w, h);
    }

    private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), over = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float radius;   // under 0: round
    private final int plain;
    private Sheet sheet;
    private int left, top;

    ControlGlass(float radius, int plain) {
        this.radius = radius;
        this.plain = plain;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(0);
        over.setColor(0);
    }

    /** the page's picture and where on the page this block stands */
    void window(Sheet s, int left, int top) {
        if (s == sheet && left == this.left && top == this.top) return;
        sheet = s;
        this.left = left;
        this.top = top;
        light();
    }

    /** a colour over the glass: the gold of what is on, the focus coming in; 0: the glass alone */
    void cover(int argb) { if (over.getColor() != argb) { over.setColor(argb); invalidateSelf(); } }

    void ring(int width, int argb) { ring.setStrokeWidth(width); ring.setColor(argb); invalidateSelf(); }

    @Override protected void onBoundsChange(Rect b) {
        box.set(b);
        light();
    }

    private void light() {
        glass.setShader(null);
        if (box.isEmpty()) return;
        // from the top corner down, 160 degrees as the approved picture has it
        float w = box.width(), h = box.height(), dx = 0.342f, dy = 0.94f, half = (w * dx + h * dy) / 2, x = box.centerX(), y = box.centerY();
        Shader fall = new LinearGradient(x - dx * half, y - dy * half, x + dx * half, y + dy * half, ControlTint.FALL, new float[] {0, ControlTint.MID, 1}, Shader.TileMode.CLAMP);
        if (sheet == null) glass.setColor(plain);
        else {
            BitmapShader photo = new BitmapShader(sheet.picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(sheet.at.width() / GlassStyle.W, sheet.at.height() / GlassStyle.H);
            m.postTranslate(box.left + sheet.at.left - left, box.top + sheet.at.top - top);
            photo.setLocalMatrix(m);
            glass.setColor(0xFFFFFFFF);
            glass.setShader(new ComposeShader(photo, fall, PorterDuff.Mode.SRC_OVER));
        }
        if (seen < 255) setAlpha(seen);
        invalidateSelf();
    }

    @Override public void draw(Canvas c) {
        int a = over.getColor() >>> 24;
        if (a < 255) shape(c, glass, 0);
        if (a > 0) shape(c, over, 0);
        if (ring.getStrokeWidth() > 0) shape(c, ring, ring.getStrokeWidth() / 2);
    }

    private void shape(Canvas c, Paint p, float in) {
        if (radius < 0) c.drawOval(box.left + in, box.top + in, box.right - in, box.bottom - in, p);
        else c.drawRoundRect(box.left + in, box.top + in, box.right - in, box.bottom - in, radius, radius, p);
    }

    @Override public void getOutline(Outline o) { if (radius < 0) o.setOval(getBounds()); else o.setRoundRect(getBounds(), radius); }

    /** one glass fading in over another (SportGlass); a block of the centre never asks */
    @Override public void setAlpha(int a) { seen = a; glass.setAlpha((sheet == null ? plain >>> 24 : 255) * a / 255); invalidateSelf(); }
    private int seen = 255;
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
