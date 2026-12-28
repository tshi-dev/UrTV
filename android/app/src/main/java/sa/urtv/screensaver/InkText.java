package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * R-1185: a TextView in a box of its own. One letter, or a number of up to three digits, is drawn by its INK (its dots too) in the middle of the box (GlyphCentre), not by the font's
 * line box, which puts ع ح م ر up to 14 px low and ط high; the padding that seats a word is left out. Any other text is drawn as every TextView draws it.
 */
final class InkText extends TextView {
    InkText(Context c) { super(c); }

    /** stands alone: one letter or sign, or a short number */
    static boolean alone(CharSequence s) {
        int n = s.length(); if (n == 0 || n > 3) return false;
        if (n == 1) return s.charAt(0) > ' ';
        for (int i = 0; i < n; i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        if (!alone(getText())) { super.onDraw(c); return; }
        Paint p = getPaint(); p.setColor(getCurrentTextColor()); Paint.Align was = p.getTextAlign(); String s = getText().toString(); float[] at = middle(p, s, getWidth(), getHeight());
        c.drawText(s, getScrollX() + at[0], getScrollY() + at[1], p); p.setTextAlign(was);   // a single line is scrolled to its middle: the box is where the scroll is
    }

    /** where to draw `s` with this paint so that its ink stands in the middle of a box of w x h: every letter alone in a box in this app asks here */
    static float[] middle(Paint p, String s, float w, float h) {
        p.setTextAlign(Paint.Align.LEFT); p.setSubpixelText(true); float[] k = ink(p, s); float z = p.getTextSize();
        return GlyphCentre.origin(k[0] * z, k[1] * z, k[2] * z, k[3] * z, w, h);
    }

    private static final Map<Typeface, Map<String, float[]>> KEPT = new WeakHashMap<>();
    /** the ink of `s` at a size of 1 px: left, top, right, bottom. Measured once for a letter and a face, on the outline itself (getTextBounds is in whole pixels, and wider than the ink where a curve's handles are), and kept. The games' drawings ask from their own thread too. */
    private static synchronized float[] ink(Paint p, String s) {
        Typeface face = p.getTypeface() == null ? Typeface.DEFAULT : p.getTypeface(); Map<String, float[]> of = KEPT.get(face); if (of == null) KEPT.put(face, of = new HashMap<>());
        float[] k = of.get(s); if (k != null) return k;
        final float big = 256; float size = p.getTextSize(); p.setTextSize(big);
        Path line = new Path(); p.getTextPath(s, 0, s.length(), 0, 0, line); k = new float[] {1e9f, 1e9f, -1e9f, -1e9f}; float[] at = line.isEmpty() || android.os.Build.VERSION.SDK_INT < 26 ? new float[0] : line.approximate(.25f);   // threes: how far along, x, y
        for (int i = 0; i + 2 < at.length; i += 3) { k[0] = Math.min(k[0], at[i + 1]); k[1] = Math.min(k[1], at[i + 2]); k[2] = Math.max(k[2], at[i + 1]); k[3] = Math.max(k[3], at[i + 2]); }
        if (k[2] < k[0]) { Rect r = new Rect(); p.getTextBounds(s, 0, s.length(), r); k = new float[] {r.left, r.top, r.right, r.bottom}; }   // no outline: a drawn sign, or Android 5 to 7 (Path.approximate came with 8, R-1200)
        p.setTextSize(size); for (int i = 0; i < 4; i++) k[i] /= big;
        of.put(s, k); return k;
    }
}
