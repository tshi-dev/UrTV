package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;

/**
 * 4.5: the photo behind a page of ours, clearly there (the owner, 24 Dec 2026: a photo behind every page, and its words easy to read). It is the one the home shows, kept small by GlassSource;
 * the page never waits for it: the look's own colour, or the blurred copy this process already has, is drawn first, and the photo is read on a thread and comes in over that. The veil over it is
 * PageVeil's: strong where words stand on the photo itself (the title, down to {@link #words}), light where the page has its boxes. No photo of the home yet, or a photo of the family's own
 * while guests are in the house: Riyadh after sunset, which comes with the app. One small picture (two bytes a pixel), let go with the page.
 */
final class PageGround extends Drawable {
    private static final String OURS = "scenes/saudi/riyadh.jpg";
    private static final long FADE_MS = 200;

    /** a photo as it is drawn, with what its veil is worked out from */
    private static final class Shot {
        final Bitmap photo;
        final int[][] strips;
        final long stamp;   // the home's photo as it was kept then; 0: ours
        final boolean own;  // the family's
        Shot(Bitmap photo, long stamp, boolean own) {
            this.photo = photo; this.stamp = stamp; this.own = own;
            Bitmap s = Bitmap.createScaledBitmap(photo, GlassStyle.W, GlassStyle.H, true);
            int[] px = new int[GlassStyle.W * GlassStyle.H];
            s.getPixels(px, 0, GlassStyle.W, 0, 0, GlassStyle.W, GlassStyle.H);
            strips = PageVeil.strips(px, GlassStyle.W, GlassStyle.H);
            if (s != photo) s.recycle();
        }
    }

    private static volatile WeakReference<Shot> last = new WeakReference<>(null);   // the page before may still have it

    private final GlassStyle.Look look;
    private final Paint base = new Paint(), veil = new Paint(Paint.DITHER_FLAG), copy = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF to = new RectF();
    private Bitmap under;
    private Shot shot;
    private int[][] strips;
    private float until = 0.2f;
    private long since;

    PageGround(final Activity a, GlassStyle.Look look) {
        this.look = look;
        base.setColor(look.base);
        under = GlassSource.backdropKnown();
        int[] b = GlassSource.bounds(a);
        strips = PageVeil.one(b[0], b[1]);
        Shot s = last.get();
        if (s != null && !(s.own && Guests.known())) { shot = s; strips = s.strips; }
        final Context app = a.getApplicationContext();
        final Shot had = shot;
        new Thread(() -> {
            final Shot now = read(app, had);
            if (now != null && now != had) a.runOnUiThread(() -> { if (!a.isDestroyed()) show(now); });
        }, "page-ground").start();
    }

    /** the words of the page stand on the photo itself down to here (a share of the height); 1: all of them */
    void words(float until) {
        if (this.until == until) return;
        this.until = until;
        shade(getBounds());
        invalidateSelf();
    }

    private void show(Shot s) {
        shot = s;
        strips = s.strips;
        since = SystemClock.uptimeMillis();
        shade(getBounds());
        invalidateSelf();
    }

    // ---------------------------------------------------------------- the photo, never on the UI thread

    private static Shot read(Context c, Shot had) {
        try {
            File f = GlassSource.photo(c);
            boolean own = GlassSource.own(c);
            long stamp = own && Guests.on(c) ? 0 : f.lastModified();   // 0: there is none
            if (had != null && had.stamp == stamp) return had;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            o.inScaled = false;
            Bitmap b = stamp == 0 ? null : BitmapFactory.decodeFile(f.getPath(), o);
            if (b == null) {
                stamp = 0;
                own = false;
                o.inSampleSize = 2;   // 1920 x 1080
                try (InputStream in = c.getAssets().open(OURS)) { b = BitmapFactory.decodeStream(in, null, o); }
            }
            if (b == null) return null;
            Shot s = new Shot(b, stamp, own);
            last = new WeakReference<>(s);
            return s;
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }   // the colour, or the blurred copy, stays
    }

    // ---------------------------------------------------------------- the drawing

    private void shade(Rect b) {
        if (b.height() <= 0) return;
        int top = GlassStyle.scrimColor(look, PageVeil.bare(strips, until, look)), rest = GlassStyle.scrimColor(look, until >= 1f ? PageVeil.bare(strips, 1f, look) : PageVeil.boxed(strips, look));
        float from = Math.min(1f, until);
        veil.setShader(new LinearGradient(0, b.top, 0, b.bottom, new int[] {top, top, rest, rest}, new float[] {0f, from, Math.min(1f, from + PageVeil.EASE), 1f}, Shader.TileMode.CLAMP));
    }

    @Override protected void onBoundsChange(Rect b) { shade(b); }

    @Override public void draw(Canvas g) {
        Rect b = getBounds();
        float in = shot == null ? 0f : Math.min(1f, (SystemClock.uptimeMillis() - since) / (float) FADE_MS);
        if (in < 1f) {
            if (under == null) g.drawRect(b, base);
            else { copy.setAlpha(255); g.drawBitmap(under, null, b, copy); }
        }
        if (shot != null) {
            Bitmap p = shot.photo;
            float k = Math.max(b.width() / (float) p.getWidth(), b.height() / (float) p.getHeight()), w = p.getWidth() * k, h = p.getHeight() * k;
            to.set(b.left + (b.width() - w) / 2, b.top + (b.height() - h) / 2, b.left + (b.width() + w) / 2, b.top + (b.height() + h) / 2);
            copy.setAlpha(Math.round(255 * in));
            g.save();
            g.clipRect(b);
            g.drawBitmap(p, null, to, copy);
            g.restore();
            if (in < 1f) invalidateSelf();
        }
        g.drawRect(b, veil);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
