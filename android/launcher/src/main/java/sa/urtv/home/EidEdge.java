package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * What stands between the photos and the greeting (EidScreen): for the Fitr the parapet of a Najdi mud house, step by step to its points; for the Adha a woven Sadu band. Drawn by hand
 * from plain shapes, once: no picture, no blur, nothing that moves. The page draws the same one (src/eid.js, eidEdge).
 */
final class EidEdge extends View {
    /** px of 1920: one point of the parapet, one triangle of the weave; how high each stands over the ground's line */
    static final int POINT = 96, PARAPET = 68, BAND = 66;

    private final boolean sadu;
    private final int[] c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path t = new Path();

    /** @param colors  the parapet: {the ground}, and {its gold dots} when they only stand there; the weave: {its cloth, its dark thread, its light thread, its bright one} */
    EidEdge(Context x, boolean sadu, int... colors) {
        super(x);
        this.sadu = sadu;
        c = colors;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas v) {
        float k = getWidth() / 1920f, h = getHeight();
        if (!sadu) {
            p.setColor(c[0]);
            p.setAntiAlias(false);   // straight steps on whole pixels
            v.drawRect(0, h - Math.round(20 * k), getWidth(), h, p);
            for (int i = 0; i <= 1920 / POINT; i++)
                for (int s = 1; s <= 3; s++) v.drawRect(Math.round((i * POINT - 12 * (4 - s)) * k), h - Math.round((20 + 16 * s) * k), Math.round((i * POINT + 12 * (4 - s)) * k), h, p);
            if (c.length < 2) return;
            p.setAntiAlias(true);
            p.setColor(c[1]);
            for (int i = 0; i <= 1920 / POINT; i++) diamond(v, i * POINT * k, h - 23 * k, 9 * k);
            return;
        }
        p.setColor(c[0]);
        v.drawRect(0, 0, getWidth(), h, p);
        for (int[] line : new int[][] {{0, 5, 1}, {8, 3, 2}, {56, 3, 2}, {61, 5, 1}}) { p.setColor(c[line[2]]); v.drawRect(0, Math.round(line[0] * k), getWidth(), Math.round((line[0] + line[1]) * k), p); }
        for (int i = 0; i < 40; i++) {
            float x = i * 48 * k;
            p.setColor(c[i % 2 == 0 ? 3 : 1]);
            t.reset(); t.moveTo(x, 53 * k); t.lineTo(x + 24 * k, 15 * k); t.lineTo(x + 48 * k, 53 * k); t.close();
            v.drawPath(t, p);
            p.setColor(c[2]);
            diamond(v, x + 24 * k, 42 * k, 6 * k);
            diamond(v, x + 48 * k, 22 * k, 5 * k);
        }
    }

    private void diamond(Canvas v, float x, float y, float r) {
        t.reset(); t.moveTo(x, y - r); t.lineTo(x + r, y); t.lineTo(x, y + r); t.lineTo(x - r, y); t.close();
        v.drawPath(t, p);
    }

    /** one of the parapet's gold dots, the letters' own: a view of its own, for they fall into their places once */
    static final class Dot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path t = new Path();
        Dot(Context x, int color) { super(x); p.setColor(color); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas v) {
            float r = getWidth() / 2f;
            t.reset(); t.moveTo(r, 0); t.lineTo(2 * r, r); t.lineTo(r, 2 * r); t.lineTo(0, r); t.close();
            v.drawPath(t, p);
        }
    }
}
