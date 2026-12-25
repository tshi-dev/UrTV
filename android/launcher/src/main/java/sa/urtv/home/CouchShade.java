package sa.urtv.home;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** 4.4 «كنبة»: the shade over the photo (CouchPlan.shade at SHADE_AT): the scene's own dark at the top and the bottom, the middle left as the photo is; the same in light and dark */
final class CouchShade extends Drawable {
    private final Paint p = new Paint(Paint.DITHER_FLAG);
    private int[] colors = CouchPlan.shade(CouchPlan.tint(null), CouchPlan.SHADE_TOP), from, to = colors;
    private ValueAnimator fade;

    /** another scene's shade, turning as long as the scenes fade (0: at once) */
    void set(int tint, float top, long ms) {
        int[] now = CouchPlan.shade(tint, top);
        if (java.util.Arrays.equals(now, to)) return;
        still();
        from = colors;
        to = now;
        if (ms <= 0) { take(1f); return; }
        fade = ValueAnimator.ofFloat(0f, 1f);
        fade.setDuration(ms);
        fade.addUpdateListener(a -> take((float) a.getAnimatedValue()));
        fade.start();
    }

    /** the home goes behind an app: a turn on its way ends now */
    void still() { if (fade != null) fade.end(); fade = null; }

    boolean settled() { return fade == null || !fade.isRunning(); }

    private void take(float k) {
        int[] c = new int[to.length];
        for (int i = 0; i < c.length; i++) {
            int a = Math.round((from[i] >>> 24) * (1 - k) + (to[i] >>> 24) * k), rgb = 0;
            for (int s = 16; s >= 0; s -= 8) rgb |= Math.round(((from[i] >> s) & 255) * (1 - k) + ((to[i] >> s) & 255) * k) << s;
            c[i] = a << 24 | rgb;
        }
        colors = c;
        onBoundsChange(getBounds());
        invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect b) { p.setShader(new LinearGradient(0, b.top, 0, b.bottom, colors, CouchPlan.SHADE_AT, Shader.TileMode.CLAMP)); }
    @Override public void draw(Canvas c) { c.drawRect(getBounds(), p); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
