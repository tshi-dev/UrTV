package sa.urtv.home;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import java.util.Arrays;

/**
 * R-979: more of the veil behind the words at the top of the home, where this photo is too light (or, in the light look, too dark) for them (WordsPlan). It lies over the veil, nothing
 * is drawn where none is needed, and it turns as slowly as the photo does. Measured on a thread, on a small copy of the photo.
 */
final class WordsShade extends Drawable {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private Bitmap now, was;
    private int tint, tintWas;
    private float mix = 1f;
    private ValueAnimator fade;
    // what was asked last: the same question is not asked again
    private java.lang.ref.WeakReference<Bitmap> photo = new java.lang.ref.WeakReference<>(null);   // only to know it again: a photo let go (onTrimMemory) is not held here (R-1016)
    private WordsPlan.Line[] lines;
    private int[] veil;
    private float dim;
    private int gen;

    /** the photo on the screen, the lines over it, the veil's colours from the top down and the dimming under it; {@code ms}: the turn */
    void ask(android.os.Handler ui, final Bitmap photo, final WordsPlan.Line[] lines, final int[] veil, final float dim, final long ms) {
        if (photo == null || lines.length == 0) { none(); return; }
        if (photo == this.photo.get() && dim == this.dim && Arrays.equals(lines, this.lines) && Arrays.equals(veil, this.veil)) return;
        this.photo = new java.lang.ref.WeakReference<>(photo); this.lines = lines; this.veil = veil; this.dim = dim;
        final int mine = ++gen;
        try {
            Thread t = new Thread(() -> {
                Bitmap m = null;
                try { m = made(WordsPlan.shade(small(photo), lines, veil, dim)); } catch (RuntimeException | OutOfMemoryError e) { /* the veil alone, as it was */ }
                final Bitmap got = m;
                ui.post(() -> { if (mine == gen) turn(got, veil[0] & 0xFFFFFF, ms); });
            }, "words-shade");
            t.setPriority(Thread.MIN_PRIORITY + 1);
            t.start();
        } catch (OutOfMemoryError e) { /* no thread to be had: the veil alone */ }
    }

    /** no photo of ours under the words, or another look has them */
    void none() { gen++; photo.clear(); lines = null; veil = null; turn(null, tint, 0); }

    /** the middle of the photo as the screen shows it (centre crop), small */
    private static int[] small(Bitmap p) {
        int w = p.getWidth(), h = p.getHeight(), cw = Math.min(w, Math.round(h * 16f / 9f)), ch = Math.min(h, Math.round(w * 9f / 16f));
        Bitmap cut = Bitmap.createBitmap(WordsPlan.W, WordsPlan.H, Bitmap.Config.ARGB_8888);
        new Canvas(cut).drawBitmap(p, new android.graphics.Rect((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2), new android.graphics.Rect(0, 0, WordsPlan.W, WordsPlan.H), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[WordsPlan.W * WordsPlan.H];
        cut.getPixels(px, 0, WordsPlan.W, 0, 0, WordsPlan.W, WordsPlan.H);
        cut.recycle();
        return px;
    }

    private static Bitmap made(byte[] a) {
        if (a == null) return null;
        int[] argb = new int[a.length];
        for (int i = 0; i < a.length; i++) argb[i] = (a[i] & 255) << 24;
        Bitmap full = Bitmap.createBitmap(argb, WordsPlan.SW, WordsPlan.SH, Bitmap.Config.ARGB_8888), m = full.extractAlpha();
        full.recycle();
        return m;
    }

    private void turn(Bitmap to, int tint, long ms) {
        if (to == null && now == null && was == null) return;
        still();
        was = now; tintWas = this.tint;
        now = to; this.tint = tint;
        if (ms <= 0) { was = null; invalidateSelf(); return; }
        mix = 0f;
        fade = ValueAnimator.ofFloat(0f, 1f);
        fade.setDuration(ms);
        fade.addUpdateListener(a -> { mix = (float) a.getAnimatedValue(); if (mix >= 1f) was = null; invalidateSelf(); });
        fade.start();
    }

    /** a turn on its way ends now (the home goes behind an app) */
    void still() { if (fade != null) fade.end(); fade = null; was = null; mix = 1f; }

    @Override public void draw(Canvas c) {
        if (was != null && mix < 1f) draw(c, was, tintWas, 1f - mix);
        if (now != null) draw(c, now, tint, mix);
    }

    private void draw(Canvas c, Bitmap b, int tint, float a) { paint.setColor(0xFF000000 | tint); paint.setAlpha(Math.round(255 * a)); c.drawBitmap(b, null, getBounds(), paint); }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
