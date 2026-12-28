package sa.urtv.home;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** a card of «كنبة»'s row drawn by the app itself, by the page's own numbers (html.couch li.cf): the small pictures of the home (HomeMini) and «بطاقاتك» (CardsActivity). {@code k}: how large 1 px of 1080 is */
final class CardFace {
    private CardFace() { }

    private static final java.util.regex.Pattern LETTER = java.util.regex.Pattern.compile("\\p{L}");

    /** the words in the box l..r (px of the canvas) whose middle is {@code mid}: the label and the strong line at the start side, two short lines or the card's small picture at the end */
    static void draw(Canvas g, float l, float r, float mid, CardWords w, Typeface regular, Typeface medium, int ink, int soft, float k) {
        if (w.figure != null) {
            float wide = figure(null, l, r, mid, w.figure, regular, medium, ink, soft, k), room = r - l - wide - 20 * k;
            if (ink(medium, 34, ink, k).measureText(w.main) * .82f <= room) {   // the page's own rule (couchFit): beside a strong line that is still strong, or not at all
                figure(g, l, r, mid, w.figure, regular, medium, ink, soft, k);
                line(g, w.label, l, r, mid - 25 * k, ink(regular, 22, soft, k), true, room);
                line(g, w.main, l, r, mid + 19 * k, ink(medium, 34, ink, k), true, room);
                return;
            }
        }
        Paint small = ink(regular, 24, soft, k);
        float side = 0;
        for (String s : w.side) side = Math.max(side, small.measureText(s));
        for (int i = 0; i < w.side.length; i++) line(g, w.side[i], l, r, mid + (w.side.length == 1 ? 0 : (i == 0 ? -18 : 18) * k), small, false, 1e9f);
        float room = r - l - (side > 0 ? side + 20 * k : 0);
        line(g, w.label, l, r, mid - 25 * k, ink(regular, 22, soft, k), true, room);
        line(g, w.main, l, r, mid + 19 * k, ink(medium, 34, ink, k), true, room);
    }

    /** the page's couchFig by the same numbers, at the end side of l..r; {@code g} null: only how wide it is */
    private static float figure(Canvas g, float l, float r, float mid, CardWords.Figure f, Typeface regular, Typeface medium, int ink, int soft, float k) {
        Paint small = ink(regular, 22, soft, k), strong = ink(medium, 22, ink, k);
        float wide = (f.line != null ? 160 : 190) * k, col = 0;
        if (f.hours != null) {
            for (String[] h : f.hours) col = Math.max(col, Math.max(small.measureText(h[0]), strong.measureText(h[1])));
            wide = col * f.hours.length + 16 * k * (f.hours.length - 1);
        }
        if (f.ring >= 0) wide = 100 * k + (f.caption.isEmpty() ? 0 : 20 * k + small.measureText(f.caption));
        if (g == null) return wide;
        float x = Dir.rtl() ? l : r - wide;
        boolean dark = (Color.red(ink) + Color.green(ink) + Color.blue(ink)) < 384;   // dark words on pale glass
        if (f.hours != null) {
            for (int i = 0; i < f.hours.length; i++) {
                float at = x + (col + 16 * k) * (Dir.rtl() ? f.hours.length - 1 - i : i) + col / 2;
                mark(g, f.hours[i][0], at, mid - 17 * k, small);
                mark(g, f.hours[i][1], at, mid + 17 * k, strong);
            }
            return wide;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        if (f.ring >= 0) {   // at the card's end, its words beside it (html .cfg.rg)
            float half = 50 * k, cx = Dir.rtl() ? x + half : x + wide - half;
            ring(g, cx, mid, half, f.ring, dark ? 0xFFB86A00 : 0xFFFFD08A, (ink & 0xFFFFFF) | 0x4D000000);
            if (!f.caption.isEmpty()) mark(g, f.caption, x + (Dir.rtl() ? 120 * k + small.measureText(f.caption) / 2 : small.measureText(f.caption) / 2), mid, small);
            return wide;
        }
        if (f.line != null) {
            Path path = new Path();
            for (int i = 0; i < f.line.length; i++) {
                float px = x + (2 + i * 156f / (f.line.length - 1)) * k, py = mid + (37 - f.line[i] * .34f - 37) * k;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            p.setStrokeWidth(4 * k);
            p.setColor(f.flat ? soft : f.up ? dark ? 0xFF137A3A : 0xFF6FE39A : dark ? 0xFFB3261E : 0xFFFF9A8F);
            g.drawPath(path, p);
            mark(g, f.caption, x + wide / 2, mid + 24 * k, small);
            return wide;
        }
        float s = .95f * k, cx = x + 100 * s, cy = mid + (131.25f - 43) * s, radius = 110 * s;   // 200 x 66, its middle at 43 (the page's viewBox)
        RectF oval = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
        p.setStrokeWidth(6 * s);
        p.setColor((ink & 0xFFFFFF) | 0x47000000);
        g.drawArc(oval, -144.9f, 109.8f, false, p);
        p.setColor(dark ? 0xFFB86A00 : 0xFFFFD08A);
        if (f.gone > 0) g.drawArc(oval, -144.9f, 109.8f * f.gone, false, p);
        double a = Math.toRadians(-144.9 + 109.8 * f.gone);
        p.setStyle(Paint.Style.FILL);
        p.setColor(ink);
        g.drawCircle(cx + radius * (float) Math.cos(a), cy + radius * (float) Math.sin(a), 9 * s, p);
        mark(g, f.caption, cx, mid + 26 * k, small);
        return wide;
    }

    /** 4.5 «ختمة البيت»: thirty equal pieces round (cx, cy) in a box of twice {@code half}, from the top the way a clock goes, the first {@code done} lit (the page's khPieces) */
    static void ring(Canvas g, float cx, float cy, float half, int done, int lit, int rest) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        float s = half / 105;
        p.setStrokeWidth(11 * s);
        for (int i = 0; i < KhatmaRule.PARTS; i++) {
            double a = Math.toRadians(12 * i - 90);
            float c = (float) Math.cos(a), t = (float) Math.sin(a);
            p.setColor(i < done ? lit : rest);
            g.drawLine(cx + 72 * s * c, cy + 72 * s * t, cx + 98 * s * c, cy + 98 * s * t, p);
        }
    }

    /** one line round {@code x}, its middle at {@code y} */
    private static void mark(Canvas g, String s, float x, float y, Paint p) {
        if (Dir.rtl() && !LETTER.matcher(s).find()) s = "\u200F" + s;
        p.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics m = p.getFontMetrics();
        g.drawText(s, x, y - (m.ascent + m.descent) / 2, p);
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
