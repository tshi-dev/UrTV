package sa.urtv.home;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * 4.4 «tvOS» (docs/design/LAYOUT.md §11): the shade over the photo. The approved pictures' two gradients, always the same; and where a photo is too bright for the
 * words, more of the same dark, one wide even fade from the start side, the top or the foot (TvosPlan.patches: a small alpha picture, measured off the UI thread). They turn as the cards and scenes do.
 */
final class TvosShade extends Drawable {
    private final boolean rtl;
    private final Paint side = new Paint(Paint.DITHER_FLAG), down = new Paint(Paint.DITHER_FLAG), patch = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private Bitmap now, was;
    private float mix = 1f;
    private ValueAnimator fade;

    TvosShade(boolean rtl) { this.rtl = rtl; patch.setColor(0xFF000000 | TvosPlan.TINT); }

    /** the patches of now (null: none), over {@code ms} (0: at once) */
    void patches(Bitmap b, long ms) {
        if (b == null && now == null) return;
        still();
        if (ms <= 0) { now = b; invalidateSelf(); return; }
        was = now;
        now = b;
        mix = 0f;
        fade = ValueAnimator.ofFloat(0f, 1f);
        fade.setDuration(ms);
        fade.addUpdateListener(a -> { mix = (float) a.getAnimatedValue(); if (mix >= 1f) was = null; invalidateSelf(); });
        fade.start();
    }

    /** the home goes behind an app: a turn on its way ends now */
    void still() { if (fade != null) fade.end(); fade = null; was = null; mix = 1f; }

    boolean settled() { return fade == null || !fade.isRunning(); }

    @Override protected void onBoundsChange(Rect b) {
        int dark = CouchPlan.alpha(TvosPlan.SIDE_A, TvosPlan.TINT), clear = TvosPlan.TINT;
        float to = b.width() * TvosPlan.SIDE_TO;
        side.setShader(rtl ? new LinearGradient(b.right, 0, b.right - to, 0, dark, clear, Shader.TileMode.CLAMP) : new LinearGradient(b.left, 0, b.left + to, 0, dark, clear, Shader.TileMode.CLAMP));
        down.setShader(new LinearGradient(0, b.top, 0, b.bottom, new int[] {CouchPlan.alpha(TvosPlan.TOP_A, TvosPlan.TINT), clear, clear, CouchPlan.alpha(TvosPlan.FOOT_A, TvosPlan.TINT)},
                new float[] {0f, TvosPlan.TOP_TO, TvosPlan.FOOT_FROM, 1f}, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        c.drawRect(b, side);
        c.drawRect(b, down);
        if (was != null && mix < 1f) draw(c, was, 1f - mix);
        if (now != null) draw(c, now, mix);
    }

    private void draw(Canvas c, Bitmap b, float a) { patch.setAlpha(Math.round(255 * a)); c.drawBitmap(b, null, getBounds(), patch); }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
