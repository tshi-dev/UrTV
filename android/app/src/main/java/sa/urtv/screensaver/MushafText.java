package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;

/**
 * R-1731: words of the Quran in the games, in the mushaf's own letters (UthmanicHafs, the font this text was made for). Our Thmanyah draws «الله» with a shadda of its own, so the text's shadda
 * stood on it twice, and it has not all of the mushaf's marks. The words are drawn exactly as they are stored: broken at spaces only, never shortened or cut. The size and the place follow the
 * INK of the lines (the marks above and under the letters too), as large as the box inside the padding allows on up to `most` lines.
 */
final class MushafText extends WordsText {
    private static final float ONE = 200, GAP = .10f;   // measured once at this size; the room between two lines, a part of the size
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final String[] words; private final int most; private final float large; private final boolean middle;
    private String[] lines = {}; private Rect[] ink = {}; private float size, step; private int w = -1, h = -1;

    MushafText(Context c, CharSequence s, Typeface face, float large, int color, int most, boolean middle) {
        super(c);
        setText(s); setTextColor(color); setTypeface(face); setIncludeFontPadding(false);
        paint.setTypeface(face); words = s.toString().split(" "); this.large = large; this.most = most; this.middle = middle;
    }

    @Override protected void onDraw(Canvas c) {
        int inW = getWidth() - getPaddingLeft() - getPaddingRight(), inH = getHeight() - getPaddingTop() - getPaddingBottom();
        if (inW <= 0 || inH <= 0) return;
        if (inW != w || inH != h) { w = inW; h = inH; fit(); }
        paint.setTextSize(size); paint.setColor(getCurrentTextColor());
        float k = size / ONE, tall = (lines.length - 1) * step + (ink[lines.length - 1].bottom - ink[0].top) * k, y = getPaddingTop() + (h - tall) / 2 - ink[0].top * k;
        for (int i = 0; i < lines.length; i++, y += step) {
            float wide = ink[i].width() * k, x = getPaddingLeft() + (middle ? (w - wide) / 2 : getLayoutDirection() == LAYOUT_DIRECTION_RTL ? w - wide : 0) - ink[i].left * k;   // beside its letter, in an English game too
            c.drawText(lines[i], x, y, paint);
        }
    }

    /** the number of lines on which the words are largest; the fewer of two that are as good */
    private void fit() {
        paint.setTextSize(ONE); size = 0;
        for (int n = 1; n <= Math.min(most, words.length); n++) {
            String[] l = broken(n); Rect[] r = new Rect[l.length]; float wide = 1, st = 0;
            for (int i = 0; i < l.length; i++) { r[i] = new Rect(); paint.getTextBounds(l[i], 0, l[i].length(), r[i]); wide = Math.max(wide, r[i].width()); if (i > 0) st = Math.max(st, r[i - 1].bottom - r[i].top + GAP * ONE); }
            float tall = (l.length - 1) * st + r[l.length - 1].bottom - r[0].top, k = Math.min(large / ONE, Math.min(w / wide, h / Math.max(1, tall)));
            if (k * ONE > size * 1.04f) { size = k * ONE; step = st * k; lines = l; ink = r; }
        }
    }

    /** the words on at most `n` lines, the longest of them as short as it can be */
    private String[] broken(int n) {
        float[] one = new float[words.length]; float gap = paint.measureText(" "), low = 0, high = 0;
        for (int i = 0; i < words.length; i++) { one[i] = paint.measureText(words[i]); low = Math.max(low, one[i]); high += one[i] + gap; }
        if (n == 1) low = high;
        while (high - low > 2) { float mid = (low + high) / 2; if (at(one, gap, mid).size() <= n) high = mid; else low = mid; }
        return at(one, gap, high).toArray(new String[0]);
    }
    private java.util.List<String> at(float[] one, float gap, float wide) {
        java.util.List<String> v = new java.util.ArrayList<>(); StringBuilder b = new StringBuilder(); float x = 0;
        for (int i = 0; i < words.length; i++) { if (b.length() > 0 && x + gap + one[i] > wide) { v.add(b.toString()); b.setLength(0); x = 0; } if (b.length() > 0) { b.append(' '); x += gap; } b.append(words[i]); x += one[i]; }
        v.add(b.toString()); return v;
    }
}
