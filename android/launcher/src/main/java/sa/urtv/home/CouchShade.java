package sa.urtv.home;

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
    private final int[] colors;

    CouchShade(int tint) { colors = CouchPlan.shade(tint); }

    @Override protected void onBoundsChange(Rect b) { p.setShader(new LinearGradient(0, b.top, 0, b.bottom, colors, CouchPlan.SHADE_AT, Shader.TileMode.CLAMP)); }
    @Override public void draw(Canvas c) { c.drawRect(getBounds(), p); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
