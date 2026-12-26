package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;

/**
 * R-1100 the pen of the stocks page's own drawings (MarketTicker, MarketRoom, MarketBoard, MarketHeat): the look's colours, the app's letters, and a change with
 * its arrow. The arrow is drawn, not a letter, so it is there in every font; a change of nothing has none and no colour. Words are cut or made a little smaller
 * when they are set, never while drawing.
 */
final class MarketInk {
    final Context c;
    final GlassStyle.Look look;
    final Typeface medium, regular, big;
    final boolean rtl = Dir.rtl(), latin = Digits.latin();
    final float dp;
    private final DisplayMetrics m;
    private final Path tri = new Path();

    MarketInk(Context c, GlassStyle.Look look) {
        this.c = c;
        this.look = look;
        m = c.getResources().getDisplayMetrics();
        dp = m.density;
        for (int i = 0; i < 3; i++) ground[i] = MarketRules.ground(look, i);
        medium = Wide.font(c, "Thmanyah-Medium");
        regular = Wide.font(c, "Thmanyah-Regular");
        big = Wide.font(c, "ThmanyahDisplay-Bold");
    }

    int dp(float v) { return Math.round(v * dp); }
    float sp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, m); }

    /** how large the person's letters are: 1, or 1.3; asked at a headline's size, for from Android 14 the largest letters grow less than the small ones */
    float letters() { return Math.max(1, sp(24) / (24 * dp)); }

    TextPaint pen(Typeface f, float sp) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (f != null) p.setTypeface(f);
        p.setTextSize(sp(sp));
        return p;
    }

    private final int[] ground = new int[3];

    /** the colour of a change on a tile, on the lighter tile or on the block of the focus (MarketRules.TILE, SHOWN, FOCUS) */
    int change(double pct, int on) { return MarketRules.ink(MarketRules.dir(pct), ground[on], on == MarketRules.FOCUS ? look.onFocus : look.text); }

    /** a line's colour: where a change of nothing is drawn as the words are, quieter */
    int line(double pct, int on) {
        int d = MarketRules.dir(pct);
        return d == 0 ? (on == MarketRules.FOCUS ? look.onFocusSub : look.sub) : change(pct, on);
    }

    /** {@code s} in {@code room}: the pen made smaller, to three quarters at the most, then the end cut with an ellipsis */
    String fit(TextPaint p, float sp, String s, float room) {
        p.setTextSize(sp(sp));
        if (s == null || s.isEmpty() || room <= 0) return "";
        float w = p.measureText(s);
        if (w <= room) return s;
        p.setTextSize(sp(sp) * Math.max(0.75f, room / w * 0.99f));
        return p.measureText(s) <= room ? s : TextUtils.ellipsize(s, p, room, TextUtils.TruncateAt.END).toString();
    }

    /** the middle of the letters of a line whose middle is at {@code y} */
    static float base(Paint p, float y) { return y - (p.ascent() + p.descent()) / 2; }

    /** how far the dots of a last «ي» go under the line: twice as far as the font says of itself, so a box that trusts the font cuts them */
    static float deep(Paint p) {
        if (!Dir.rtl()) return p.descent();
        android.graphics.Rect r = new android.graphics.Rect();
        p.getTextBounds("عي", 0, 2, r);   // joined to the letter before it, where it goes deepest
        return Math.max(p.descent(), r.bottom);
    }

    /** words from the start side ({@code x} is their start) */
    void start(Canvas g, String s, float x, float base, Paint p) {
        p.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
        g.drawText(s, x, base, p);
    }

    void end(Canvas g, String s, float x, float base, Paint p) {
        p.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
        g.drawText(s, x, base, p);
    }

    // ---------------------------------------------------------------- «▲ ٠٫٧٣٪»

    /** a change as it is written: its number, without a sign (the arrow says it) */
    String pct(double v, int dec) { return MarketData.show(MarketData.num(Math.abs(v), dec) + (latin ? "%" : ""), latin); }

    private float tri(Paint p) { return p.getTextSize() * 0.62f; }

    float changeWidth(Paint p, String n, int dir) { return p.measureText(n) + (latin ? 0 : p.measureText("٪")) + (dir == 0 ? 0 : tri(p) + p.getTextSize() * 0.3f); }

    /** the change from its left edge: in Arabic the arrow is first, at the right, and the percent sign last, at the left; in English the other way round */
    void change(Canvas g, Paint p, String n, int dir, float left, float base) {
        p.setTextAlign(Paint.Align.LEFT);
        float x = left, t = tri(p), gap = p.getTextSize() * 0.3f, sign = latin ? 0 : p.measureText("٪");
        if (!rtl && dir != 0) { arrow(g, p, dir, x, base, t); x += t + gap; }
        if (!latin) { g.drawText("٪", x, base, p); x += sign; }
        g.drawText(n, x, base, p);
        x += p.measureText(n);
        if (rtl && dir != 0) arrow(g, p, dir, x + gap, base, t);
    }

    /** no room for the number (very large letters): the arrow alone still says which way */
    void arrowOnly(Canvas g, Paint p, int dir, float left, float base) { arrow(g, p, dir, left, base, tri(p)); }

    float arrowWidth(Paint p) { return tri(p); }

    private void arrow(Canvas g, Paint p, int dir, float x, float base, float t) {
        float h = t * 0.92f, mid = base - p.getTextSize() * 0.33f, tip = mid - dir * h / 2, foot = mid + dir * h / 2;
        tri.rewind();
        tri.moveTo(x, foot);
        tri.lineTo(x + t, foot);
        tri.lineTo(x + t / 2, tip);
        tri.close();
        g.drawPath(tri, p);
    }

    /** a change for the screen reader: «طالع ٠٫٧٣٪» */
    String said(double pct) {
        int d = MarketRules.dir(pct);
        String n = MarketData.show(MarketData.num(Math.abs(pct), 2) + "%", latin);
        return Double.isNaN(pct) ? "" : d > 0 ? S.t("طالع %s", n) : d < 0 ? S.t("نازل %s", n) : S.t("ما تغيّر");
    }
}
