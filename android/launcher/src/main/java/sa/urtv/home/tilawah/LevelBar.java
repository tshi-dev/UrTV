package sa.urtv.home.tilawah;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

/**
 * R-968: the bar of a volume in a row's line («٣٠٪» and its bar), drawn with round ends in the line's own colour, so it follows the row's focus ink. It was made of block characters,
 * which a TV's font draws with gaps and a screen reader reads out one by one. In the text it is one private character that says how much of it is full.
 */
final class LevelBar extends ReplacementSpan {
    private static final char NONE = '\uE100';   // no font has it and nothing reads it: NONE + 10 is a full bar

    private final float full;

    private LevelBar(float full) { this.full = full; }

    /** the mark of {@code percent} (0 to 100) for a line's text */
    static char mark(int percent) { return (char) (NONE + Math.max(0, Math.min(10, Math.round(percent / 10f)))); }

    /** the text with its bar drawn; any other text as it is */
    static CharSequence drawn(String s) {
        for (int i = 0; s != null && i < s.length(); i++) {
            int n = s.charAt(i) - NONE;
            if (n < 0 || n > 10) continue;
            SpannableString t = new SpannableString(s);
            t.setSpan(new LevelBar(n / 10f), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return t;
        }
        return s;
    }

    @Override public int getSize(Paint p, CharSequence s, int from, int to, Paint.FontMetricsInt m) {
        if (m != null) p.getFontMetricsInt(m);
        return Math.round(p.getTextSize() * 7);
    }

    @Override public void draw(Canvas c, CharSequence s, int from, int to, float x, int top, int y, int bottom, Paint p) {
        float w = p.getTextSize() * 7, h = p.getTextSize() * 0.42f, mid = y - p.getTextSize() * 0.30f, r = h / 2;
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(p.getColor());
        int ink = q.getAlpha();
        q.setAlpha(ink / 4);
        c.drawRoundRect(x, mid - r, x + w, mid + r, r, r, q);
        if (full <= 0) return;
        q.setAlpha(ink);
        float f = Math.max(h, w * full);
        boolean right = sa.urtv.home.Dir.rtl();   // it fills from the side the line begins at
        c.drawRoundRect(right ? x + w - f : x, mid - r, right ? x + w : x + f, mid + r, r, r, q);
    }
}
