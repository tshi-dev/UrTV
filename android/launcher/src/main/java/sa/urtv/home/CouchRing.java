package sa.urtv.home;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

/**
 * 4.4 «كنبة» (docs/design/LAYOUT.md §10): the white ring round the focused icon, outside it (the icon's own clip would cut it), over its box and moving
 * with it. One per icon, made at its first focus.
 */
final class CouchRing extends Drawable {
    private final View icon;
    private final float width, radius;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float shown;

    private CouchRing(View icon, int screenH) {
        this.icon = icon;
        width = Math.max(1f, CouchPlan.RING * screenH / 1080f);
        radius = CouchPlan.ICON_RADIUS * screenH / 1080f + width / 2f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(0xFFFFFFFF);
    }

    /** the ring of {@code icon}, in the overlay of the box that holds it */
    static CouchRing of(View icon, int screenH) {
        ViewGroup box = (ViewGroup) icon.getParent();
        if (box.getTag() instanceof CouchRing) return (CouchRing) box.getTag();
        CouchRing r = new CouchRing(icon, screenH);
        box.setTag(r);
        r.setBounds(0, 0, Math.max(1, box.getWidth()), Math.max(1, box.getHeight()));
        box.getOverlay().add(r);
        return r;
    }

    /** 4.4 «صور ليلية»: every ring in the soft white (UI thread) */
    private static int ink = 0xFFFFFFFF;
    static void ink(int color) { ink = color; }

    /** 0 hidden, 1 whole; asked again at every step of the icon's move, so the ring follows it */
    void show(float share) { shown = share; invalidateSelf(); }

    @Override public void draw(Canvas c) {
        if (shown <= 0f) return;
        c.save();
        c.translate(icon.getLeft(), icon.getTop());
        c.concat(icon.getMatrix());
        paint.setColor(ink);
        paint.setAlpha(Math.round(235 * Math.min(1f, shown)));
        float o = width / 2f;
        c.drawRoundRect(-o, -o, icon.getWidth() + o, icon.getHeight() + o, radius, radius, paint);
        c.restore();
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
