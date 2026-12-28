package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * The moon of «وقت المشاهدة» (the approved picture, 24 Dec 2026): a cream disc, three soft spots and one pale ring, drawn with plain circles (no blur, no picture), so it is the
 * same on every TV and in the small bar over another app. The same file is in the add-on (android/extras/build.gradle).
 */
final class MoonArt {
    private MoonArt() { }

    private static final int DISC = 0xFFFBF1D4, SPOT = 0xFFE9D9A9, HALO = 0x33FBF1D4;
    /** the ring reaches this many times the disc */
    static final float RING = 1.4f;

    static void draw(Canvas g, Paint p, float x, float y, float r, boolean ring) {
        float u = r / 66f;
        p.setStyle(Paint.Style.FILL);
        if (ring) { p.setColor(HALO); g.drawCircle(x, y, r * RING, p); }
        p.setColor(DISC);
        g.drawCircle(x, y, r, p);
        p.setColor(SPOT);
        g.drawCircle(x - 20 * u, y - 14 * u, 12 * u, p);
        g.drawCircle(x + 22 * u, y + 18 * u, 17 * u, p);
        g.drawCircle(x + 16 * u, y - 30 * u, 8 * u, p);
    }

    /** the moon on its arc in a small sky of w by h: {@code left} of its way is still ahead (1: it has just risen, 0: it is on the ground) */
    static void arc(Canvas g, Paint p, float w, float h, float left, boolean rtl) {
        float at = 1f - Math.max(0f, Math.min(1f, left)), u = h / 250f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(4 * u);
        p.setColor(0xFFEBC77F);
        float bx = x(0, w, rtl), by = y(0, h);
        for (int i = 1; i <= 40 && at > 0; i++) { float t = at * i / 40f, x = x(t, w, rtl), y = y(t, h); g.drawLine(bx, by, x, y, p); bx = x; by = y; }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x99EBC77F);
        for (float t = at; t <= 1f; t += 0.03f) g.drawCircle(x(t, w, rtl), y(t, h), 2 * u, p);
        draw(g, p, x(at, w, rtl), y(at, h), 26 * u, true);
    }

    private static float x(float t, float w, boolean rtl) { float k = 0.9f - 0.8f * t; return w * (rtl ? k : 1f - k); }
    private static float y(float t, float h) { return h * (0.6f - 1.7f * t * (1 - t)); }

    /** a small moon beside words */
    static final class Dot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Dot(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas g) { float r = Math.min(getWidth(), getHeight()) / 2f; MoonArt.draw(g, p, getWidth() / 2f, getHeight() / 2f, r, false); }
    }
}
