package sa.urtv.home;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** a card of «كنبة»'s row drawn by the app itself, by the page's own numbers (html.couch li.cf): the small pictures of the home (HomeMini) and «بطاقاتك» (CardsActivity). {@code k}: how large 1 px of 1080 is */
final class CardFace {
    private CardFace() { }

    private static final java.util.regex.Pattern LETTER = java.util.regex.Pattern.compile("\\p{L}");

    /** the words in the box l..r (px of the canvas) whose middle is {@code mid}: the label and the strong line at the start side, two short lines at the end */
    static void draw(Canvas g, float l, float r, float mid, CardWords w, Typeface regular, Typeface medium, int ink, int soft, float k) {
        Paint small = ink(regular, 24, soft, k);
        float side = 0;
        for (String s : w.side) side = Math.max(side, small.measureText(s));
        for (int i = 0; i < w.side.length; i++) line(g, w.side[i], l, r, mid + (w.side.length == 1 ? 0 : (i == 0 ? -18 : 18) * k), small, false, 1e9f);
        float room = r - l - (side > 0 ? side + 20 * k : 0);
        line(g, w.label, l, r, mid - 25 * k, ink(regular, 22, soft, k), true, room);
        line(g, w.main, l, r, mid + 19 * k, ink(medium, 34, ink, k), true, room);
    }

    static Paint ink(Typeface t, float size, int color, float k) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(t);
        p.setTextSize(size * k);
        p.setColor(color);
        return p;
    }

    /** one line, its middle at {@code y}, from the start side ({@code start}) or against the end one, smaller until {@code room} holds it; answers how wide it is */
    static float line(Canvas g, String s, float l, float r, float y, Paint p, boolean start, float room) {
        if (Dir.rtl() && !LETTER.matcher(s).find()) s = "\u200F" + s;   // «٠٫٥٪ ▲» has no letter to say which way it runs: the screen's
        float w = p.measureText(s);
        if (w > room && room > 0) { p.setTextSize(p.getTextSize() * Math.max(.6f, room / w)); w = p.measureText(s); }
        if (w > room && room > 0) { s = android.text.TextUtils.ellipsize(s, new android.text.TextPaint(p), room, android.text.TextUtils.TruncateAt.END).toString(); w = p.measureText(s); }
        boolean right = start == Dir.rtl();
        p.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
        Paint.FontMetrics m = p.getFontMetrics();
        g.drawText(s, right ? r : l, y - (m.ascent + m.descent) / 2, p);
        return w;
    }
}
