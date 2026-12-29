package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * R-1186: one letter (or a short number) alone in a box stands by its INK in the middle, its dots too, both ways: not by the font's line box, which puts ع ح م low and ط high.
 * The screensaver app has the same (its own InkText: the two apps share no source, tests/letters_test.py holds the measuring to the same words).
 */
public final class InkText extends WordsText {
    public InkText(Context c) { super(c); }
    @Override protected void onDraw(Canvas c) { if (alone(getText())) sign(c, this); else super.onDraw(c); }

    /** a key with one digit or a word */
    static final class Key extends Button {
        Key(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) { if (alone(getText())) sign(c, this); else super.onDraw(c); }
    }

    /** stands alone: one letter or sign, or a short number */
    static boolean alone(CharSequence s) {
        int n = s.length(); if (n == 0 || n > 3) return false;
        if (n == 1) return s.charAt(0) > ' ';
        for (int i = 0; i < n; i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    private static void sign(Canvas c, TextView v) { Paint p = v.getPaint(); p.setColor(v.getCurrentTextColor()); draw(c, v.getText().toString(), v.getScrollX() + v.getWidth() / 2f, v.getScrollY() + v.getHeight() / 2f, p); }

    /** `s` with the middle of its ink on (x, y) */
    public static void draw(Canvas c, String s, float x, float y, Paint p) {
        Paint.Align was = p.getTextAlign(); p.setTextAlign(Paint.Align.LEFT); p.setSubpixelText(true); float[] k = ink(p, s); float z = p.getTextSize();
        c.drawText(s, x - (k[0] + k[2]) * z / 2f, y - (k[1] + k[3]) * z / 2f, p); p.setTextAlign(was);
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
