package sa.urtv.home;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

import java.util.Arrays;

/**
 * R-1100 the big screen of the stocks page: the name, what the market does now, the giant price and its change, the line over its soft ground, yesterday's close as
 * the dotted line, and the four periods. Everything it shows is handed to it ({@link Page}); it reads nothing. A new stock's words are there in the frame of
 * the press; its line comes over the one before by alpha alone. The last point breathes only while the price is live.
 */
final class MarketBoard extends ViewGroup {
    /** one stock over one period, ready to be drawn */
    static final class Page {
        String code = "", name = "", note = "", price = "", from = "", to = "", said = "";
        double pct = Double.NaN, base = Double.NaN;
        double[] line = new double[0];
        float width = 1;            // how much of the axis the line takes (MarketRules.day)
        int period;
        boolean periods, alive;     // the longer periods are known; the last point breathes
    }

    interface Host {
        void period(int k);
        void open();
    }

    static final long OVER_MS = 200, BREATH_MS = 1600;

    private final MarketInk ink;
    private final boolean weak;
    private final TextPaint name, note, price, change, axis;
    private final Line[] lines = new Line[2];
    private final View halo;
    final TextView[] words = new TextView[4];
    private int top;   // which of the two lines is the new one
    private Page now = new Page();
    private String nameShown = "", noteShown = "", number = "";
    private ObjectAnimator breath;
    private boolean front;

    MarketBoard(Context c, MarketInk ink, boolean weak, Host host) {
        super(c);
        this.ink = ink;
        this.weak = weak;
        setWillNotDraw(false);
        setBackground(GlassPaint.panel(c, ink.look, 19));
        setLayoutDirection(LAYOUT_DIRECTION_LTR);   // every place in it is worked out for the language here
        name = ink.pen(ink.big, 32);
        note = ink.pen(ink.regular, 14);
        price = ink.pen(ink.big, 52);
        change = ink.pen(ink.medium, 19);
        axis = ink.pen(ink.regular, 13);
        name.setColor(ink.look.text);
        price.setColor(ink.look.text);
        note.setColor(ink.look.sub);
        axis.setColor(ink.look.sub);
        for (int i = 0; i < 2; i++) { lines[i] = new Line(c); addView(lines[i]); }
        lines[0].setAlpha(0);
        top = 1;
        halo = new View(c) { @Override public boolean hasOverlappingRendering() { return false; } };
        halo.setAlpha(REST);
        halo.setVisibility(INVISIBLE);
        addView(halo);
        String[] names = {S.t("اليوم"), S.t("أسبوع"), S.t("شهر"), S.t("سنة")};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = words[i] = new TextView(c);
            t.setText(names[i]);
            t.setId(View.generateViewId());
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setTypeface(ink.medium);
            t.setFocusable(true);
            t.setClickable(true);
            t.setOnFocusChangeListener((v, has) -> { if (has && now.period != k) host.period(k); paint(); });
            t.setOnClickListener(v -> { if (now.period != k) host.period(k); else host.open(); });
            addView(t);
        }
        paint();
    }

    private static final float REST = 0.3f;

    Page page() { return now; }

    /** {@code soft}: another stock or period, so the line changes over; else (a new price) the same line drawn again */
    void show(Page p, boolean soft) {
        boolean sameLine = p.width == now.width && Double.compare(p.base, now.base) == 0 && Arrays.equals(p.line, now.line) && MarketRules.dir(p.pct) == MarketRules.dir(now.pct);
        boolean words = p.period != now.period || p.periods != now.periods;
        now = p;
        head();
        if (!sameLine) {
            Line old = lines[top];
            if (soft) top = 1 - top;
            Line line = lines[top];
            line.animate().cancel();
            old.animate().cancel();
            line.set(p.line, p.base, ink.line(p.pct, MarketRules.TILE), p.width);
            if (soft && !weak && isShown()) {
                line.setAlpha(0.35f);
                line.animate().alpha(1).setDuration(OVER_MS).setInterpolator(Motion.ease()).start();
                old.setAlpha(0.65f);
                old.animate().alpha(0).setDuration(OVER_MS).setInterpolator(Motion.ease()).start();
            } else {
                line.setAlpha(1);
                if (old != line) old.setAlpha(0);
            }
        }
        place();
        breathe();
        if (words) paint();
        setContentDescription(p.said);
        invalidate();
    }

    /** the page is in front, or not: the point breathes only there */
    void front(boolean on) { front = on; breathe(); }

    private void breathe() {
        boolean on = front && now.alive && !weak && ValueAnimator.areAnimatorsEnabled();
        if (on == (breath != null)) return;
        if (!on) { breath.cancel(); breath = null; halo.setAlpha(REST); return; }
        breath = ObjectAnimator.ofFloat(halo, View.ALPHA, 0.12f, 0.5f);
        breath.setDuration(BREATH_MS);
        breath.setRepeatMode(ValueAnimator.REVERSE);
        breath.setRepeatCount(ValueAnimator.INFINITE);
        breath.setInterpolator(new AccelerateDecelerateInterpolator());
        breath.start();
    }

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); front(false); }

    /** the chosen period is larger and brighter; the one the remote stands on is the solid block */
    private void paint() {
        for (int i = 0; i < words.length; i++) {
            TextView t = words[i];
            boolean on = i == now.period, has = t.hasFocus();
            t.setVisibility(now.periods ? VISIBLE : INVISIBLE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, on ? 17 : 15);
            t.setTextColor(has ? ink.look.onFocus : on ? ink.look.text : ink.look.sub);
            t.setBackground(has ? GlassPaint.focused(getContext(), ink.look, 12) : null);
            t.setSelected(on);
        }
    }

    private void head() {
        float w = getWidth() - 2 * ink.dp(20);
        if (w <= 0) return;
        price.setTextSize(ink.sp(52));
        float half = w * 0.58f, pw = price.measureText(now.price);
        if (pw > half) { price.setTextSize(price.getTextSize() * half / pw); pw = half; }   // the general index, very large letters
        number = Double.isNaN(now.pct) ? "" : ink.pct(now.pct, 2);
        float cw = number.isEmpty() ? 0 : ink.changeWidth(change, number, MarketRules.dir(now.pct)), room = w - Math.max(pw, cw) - ink.dp(20);
        nameShown = ink.fit(name, 32, now.name, room);
        noteShown = ink.fit(note, 14, now.note, room);
    }

    /** where the drawing has its line: from {@link #chartTop} down to {@link #chartEnd} */
    private int chartTop() { return Math.round(ink.dp * (81 + 78 * (ink.letters() - 1))); }
    private int foot() { return Math.max(ink.dp(31), wordH() + ink.dp(4)); }
    private int chartEnd() { return getHeight() - foot(); }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        int exact = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        for (Line l : lines) l.measure(exact, MeasureSpec.makeMeasureSpec(Math.max(0, h - foot() - chartTop()), MeasureSpec.EXACTLY));
        int d = MeasureSpec.makeMeasureSpec(ink.dp(24), MeasureSpec.EXACTLY);
        halo.measure(d, d);
        for (TextView t : words) t.measure(MeasureSpec.makeMeasureSpec(word(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(wordH(), MeasureSpec.EXACTLY));
    }

    private int widest;

    /** every period's block is as wide as the longest of them at its largest: nothing beside it moves when one is chosen */
    private int word() {
        if (widest == 0) {
            TextPaint p = ink.pen(ink.medium, 17);
            for (TextView t : words) widest = Math.max(widest, (int) Math.ceil(p.measureText(t.getText().toString())));
            widest += ink.dp(16);
        }
        return widest;
    }

    private int wordH() { return Math.max(ink.dp(26), Math.round(ink.sp(17) * 1.5f)); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = getWidth(), h = getHeight(), ww = word(), wh = wordH(), all = 4 * ww;
        for (Line x : lines) x.layout(0, chartTop(), w, chartEnd());
        int left = (w - all) / 2;
        for (int i = 0; i < 4; i++) {
            int x = left + ww * (ink.rtl ? 3 - i : i), y = h - foot() + (foot() - wh) / 2 - ink.dp(1);
            words[i].layout(x, y, x + ww, y + wh);
        }
        halo.layout(0, 0, halo.getMeasuredWidth(), halo.getMeasuredHeight());
        head();
        place();
    }

    private void place() {
        Line l = lines[top];
        boolean seen = l.shape();
        halo.setVisibility(seen ? VISIBLE : INVISIBLE);
        if (!seen) return;
        halo.setTranslationX(l.lastX - halo.getMeasuredWidth() / 2f);
        halo.setTranslationY(chartTop() + l.lastY - halo.getMeasuredHeight() / 2f);
        halo.setBackground(GlassPaint.fill(getContext(), ink.line(now.pct, MarketRules.TILE), 12, 0));
    }

    @Override protected void onDraw(Canvas g) {
        float w = getWidth(), pad = ink.dp(20), start = ink.rtl ? w - pad : pad, end = ink.rtl ? pad : w - pad, k = ink.letters();
        ink.start(g, nameShown, start, MarketInk.base(name, ink.dp * (10 + 23 * k)), name);
        ink.start(g, noteShown, start, MarketInk.base(note, ink.dp * (18 + 47 * k)), note);
        ink.end(g, now.price, end, MarketInk.base(price, ink.dp * (14 + 28 * k)), price);
        if (!number.isEmpty()) {
            int d = MarketRules.dir(now.pct);
            change.setColor(ink.change(now.pct, MarketRules.TILE));
            float cw = ink.changeWidth(change, number, d);
            ink.change(g, change, number, d, ink.rtl ? end : end - cw, MarketInk.base(change, ink.dp * (13 + 66 * k)));
        }
        float y = MarketInk.base(axis, getHeight() - foot() / 2f - ink.dp(1));   // time runs from the left in both languages
        axis.setTextAlign(Paint.Align.LEFT);
        g.drawText(now.from, pad, y, axis);
        axis.setTextAlign(Paint.Align.RIGHT);
        g.drawText(now.to, w - pad, y, axis);
    }

    /** a line over its ground, the dotted line of the close before and its last point; its paths and its shade are made when it is set, never while it is drawn */
    private final class Line extends View {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG), ground = new Paint(Paint.ANTI_ALIAS_FLAG), dots = new Paint(Paint.ANTI_ALIAS_FLAG), point = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(), area = new Path(), close = new Path();
        private double[] v = new double[0];
        private double base = Double.NaN;
        private int color;
        private float width = 1, lastX, lastY;
        private boolean ready;

        Line(Context c) {
            super(c);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(ink.dp * 3);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            dots.setStyle(Paint.Style.STROKE);
            dots.setStrokeWidth(ink.dp * 1.5f);
            dots.setStrokeCap(Paint.Cap.ROUND);
            dots.setPathEffect(new DashPathEffect(new float[] {ink.dp * 2, ink.dp * 7}, 0));
            dots.setColor((ink.look.text & 0x00FFFFFF) | 0x80000000);
        }

        /** its own fade is the drawing's, not a second buffer of the screen */
        @Override public boolean hasOverlappingRendering() { return false; }

        void set(double[] v, double base, int color, float width) {
            this.v = v;
            this.base = base;
            this.color = color;
            this.width = width;
            ready = false;
            shape();
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { ready = false; shape(); }

        /** true when there is a line to see */
        boolean shape() {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return false;
            if (ready) return v.length > 1;
            ready = true;
            path.rewind();
            area.rewind();
            close.rewind();
            if (v.length < 2) return false;
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (double x : v) { lo = Math.min(lo, x); hi = Math.max(hi, x); }
            if (!Double.isNaN(base)) { lo = Math.min(lo, base); hi = Math.max(hi, base); }
            if (hi - lo < 1e-9) { hi += 1; lo -= 1; }
            float pad = ink.dp * 13, room = (w - ink.dp * 16) * width;   // the last point stands clear of the edge
            for (int i = 0; i < v.length; i++) {
                lastX = room * i / (v.length - 1);
                lastY = (float) (h - pad - (v[i] - lo) / (hi - lo) * (h - 2 * pad));
                if (i == 0) path.moveTo(lastX, lastY); else path.lineTo(lastX, lastY);
            }
            area.addPath(path);
            area.lineTo(lastX, h);
            area.lineTo(0, h);
            area.close();
            if (!Double.isNaN(base)) {
                float y = (float) (h - pad - (base - lo) / (hi - lo) * (h - 2 * pad));
                close.moveTo(0, y);
                close.lineTo(w, y);
            }
            stroke.setColor(color);
            point.setColor(color);
            ground.setShader(new LinearGradient(0, 0, 0, h, (color & 0x00FFFFFF) | 0x6B000000, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
            return true;
        }

        @Override protected void onDraw(Canvas g) {
            if (!shape()) return;
            g.drawPath(area, ground);
            g.drawPath(close, dots);
            g.drawPath(path, stroke);
            g.drawCircle(lastX, lastY, ink.dp * 5.5f, point);
        }
    }
}
