package sa.urtv.home.setup;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import sa.urtv.home.WordsText;
import sa.urtv.home.Compact;
import sa.urtv.home.Dir;
import sa.urtv.home.GlassPaint;
import sa.urtv.home.GlassStyle;

/**
 * «إعداد تلفزيوني» while it works (the approved picture 482): a ring with the share, the step in hand big beside it with the line the work is saying, and under them the five steps as a
 * bar of words (done = the accent, now = white and bold, next = dim, a failed one in red). While the TV waits for «السماح بتصحيح USB؟», one instruction page takes the place of the ring: the
 * words on one side, on the other a picture of that dialog with its «السماح دائماً» lit and the four keys. No time left is ever guessed: only what has passed is said.
 * Everything is in the glass look's colours (dark and light), laid out from the start side (right in Arabic). The words come in already said (Model).
 */
final class SetupProgressView extends LinearLayout {
    static final int WAIT = 0, NOW = 1, DONE = 2, FAILED = 3;

    /** one phase of the run: its name and where it is */
    static final class Phase {
        final String name;
        int state;
        Phase(String name, int state) { this.name = name; this.state = state; }
    }

    /** everything the view shows, as words and numbers (made by SetupActivity) */
    static final class Model {
        List<Phase> phases;
        String stepName = "", doing = "", calm = "", share = "", counts = "", elapsed = "", restart = "";
        int percent;
        boolean prompt, promptLate;
        String artOk = "", artAlways = "", promptTitle = "", promptHint = "", promptLateText = "", artTitle = "", artCancel = "", artAllow = "";
    }

    private final GlassStyle.Look look;
    private final Typeface medium, regular;
    private final LinearLayout stepper, running, promptCard;
    private final TextView stepName, doing, calm, counts, elapsed, restart, promptTitle, promptHint, promptLate;
    private final Ring ring;
    private final DialogArt art;

    SetupProgressView(Context c, GlassStyle.Look look, Typeface big, Typeface medium, Typeface regular) {
        super(c);
        this.look = look;
        this.medium = medium;
        this.regular = regular;
        setOrientation(VERTICAL);
        setLayoutDirection(Dir.layout());

        running = across();
        ring = new Ring(c);
        running.addView(ring, new LayoutParams(dp(152), dp(152)));
        LinearLayout words = words(running, 32);
        stepName = text(Compact.HERO_SP, true, look.text);
        if (big != null) stepName.setTypeface(big);
        words.addView(stepName, margin(0, 0));
        doing = text(17, false, look.text);
        doing.setMinLines(2);   // a longer line moves nothing under it
        words.addView(doing, margin(dp(8), 0));
        calm = text(17, false, look.sub);
        words.addView(calm, margin(dp(4), 0));
        LinearLayout row = across();
        counts = text(14, false, look.sub);
        row.addView(counts, new LayoutParams(-2, -2));
        elapsed = text(14, false, look.sub);
        LayoutParams ep = new LayoutParams(0, -2, 1f);
        ep.setMarginStart(dp(24));
        row.addView(elapsed, ep);
        words.addView(row, margin(dp(8), 0));
        restart = text(17, true, look.text);
        restart.setPadding(dp(12), dp(8), dp(12), dp(8));
        restart.setBackground(GlassPaint.fill(c, GlassStyle.over(look.dialog, look.base), 14, look.accent));
        restart.setVisibility(GONE);
        words.addView(restart, margin(dp(12), 0));
        addView(running, margin(dp(12), 0));

        promptCard = across();
        LinearLayout say = words(promptCard, 0);
        promptTitle = text(Compact.TITLE_SP, true, look.text);
        say.addView(promptTitle, margin(0, 0));
        promptHint = text(17, true, look.accent);
        say.addView(promptHint, margin(dp(16), 0));
        promptLate = text(14, false, look.warn);
        promptLate.setVisibility(GONE);
        say.addView(promptLate, margin(dp(12), 0));
        art = new DialogArt(c);
        LayoutParams ap = new LayoutParams(0, dp(240), 1.1f);   // the dialog and the four keys under it
        ap.setMarginStart(dp(24));
        promptCard.addView(art, ap);
        promptCard.setVisibility(GONE);
        addView(promptCard, margin(dp(4), 0));

        stepper = across();
        stepper.setGravity(Gravity.TOP);
        addView(stepper, margin(dp(32), 0));
    }

    void show(Model m) {
        stepper.removeAllViews();
        List<Phase> ph = m.phases;
        for (int i = 0; i < ph.size(); i++) {
            Phase p = ph.get(i);
            // 4.4 (the owner: no pills): a thin line and its word under it, nothing rounded behind them
            LinearLayout w = new LinearLayout(getContext());
            w.setOrientation(VERTICAL);
            w.setLayoutDirection(Dir.layout());
            View line = new View(getContext());
            line.setBackgroundColor(p.state == DONE ? look.accent : p.state == NOW ? look.text : p.state == FAILED ? look.warn : look.line);
            w.addView(line, new LayoutParams(-1, dp(4)));
            TextView t = text(14, p.state == NOW, p.state == FAILED ? look.warn : p.state == WAIT ? look.sub : look.text);
            t.setText(p.name);
            w.addView(t, margin(dp(8), 0));
            LayoutParams wp = new LayoutParams(0, -2, 1f);
            if (i > 0) wp.setMarginStart(dp(16));
            stepper.addView(w, wp);
        }
        promptCard.setVisibility(m.prompt ? VISIBLE : GONE);
        running.setVisibility(m.prompt ? GONE : VISIBLE);
        art.pulse(m.prompt);
        ring.beat(!m.prompt);
        if (m.prompt) {
            promptTitle.setText(m.promptTitle);
            promptHint.setText(m.promptHint);
            art.set(m.artTitle, m.artCancel, m.artAllow, m.artOk, m.artAlways);
            promptLate.setVisibility(m.promptLate ? VISIBLE : GONE);
            promptLate.setText(m.promptLateText);
        } else {
            stepName.setText(m.stepName);
            doing.setText(m.doing);
            calm.setText(m.calm);
            ring.set(m.percent, m.share);
            counts.setText(m.counts);
            elapsed.setText(m.elapsed);
            restart.setVisibility(m.restart.isEmpty() ? GONE : VISIBLE);
            restart.setText(m.restart);
        }
    }

    /** only the time: the screen ticks it every second without rebuilding anything */
    void tick(String elapsedText) { elapsed.setText(elapsedText); }

    @Override protected void onDetachedFromWindow() { ring.beat(false); art.pulse(false); super.onDetachedFromWindow(); }

    // ---- pieces

    /** a row laid out from the start side */
    private LinearLayout across() {
        LinearLayout r = new LinearLayout(getContext());
        r.setOrientation(HORIZONTAL);
        r.setLayoutDirection(Dir.layout());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBaselineAligned(false);
        return r;
    }

    /** the words' column of a row, taking what is left of it */
    private LinearLayout words(LinearLayout row, int beforeDp) {
        LinearLayout w = new LinearLayout(getContext());
        w.setOrientation(VERTICAL);
        w.setLayoutDirection(Dir.layout());
        LayoutParams p = new LayoutParams(0, -2, 1f);
        p.setMarginStart(dp(beforeDp));
        row.addView(w, p);
        return w;
    }

    private TextView text(float sp, boolean bold, int color) {
        TextView t = new WordsText(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(bold ? medium : regular);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(4), 1f);
        return t;
    }

    private LayoutParams margin(int top, int bottom) { LayoutParams p = new LayoutParams(-1, -2); p.topMargin = top; p.bottomMargin = bottom; return p; }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** the share of the run done, as a ring with its number in it; its end breathes slowly while the work goes on, so a long step is seen to be alive */
    private final class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator anim;
        private float t;
        private int percent;
        private String word = "";

        Ring(Context c) { super(c); }

        void set(int percent, String word) { this.percent = Math.max(0, Math.min(100, percent)); this.word = word; setContentDescription(word); invalidate(); }

        void beat(boolean on) {
            if (!on) { if (anim != null) { anim.cancel(); anim = null; } return; }
            if (anim != null && anim.isRunning()) return;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1400);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setRepeatMode(ValueAnimator.REVERSE);
            anim.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        }

        @Override protected void onDraw(Canvas c) {
            float w = dp(11), r = Math.min(getWidth(), getHeight()) / 2f - w, cx = getWidth() / 2f, cy = getHeight() / 2f, sweep = 3.6f * percent;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(w);
            p.setColor(look.line);
            c.drawCircle(cx, cy, r, p);
            p.setColor(look.accent);
            if (percent > 0) c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -90, sweep, false, p);
            double end = Math.toRadians(sweep - 90);
            p.setStyle(Paint.Style.FILL);
            p.setAlpha(Math.round(60 + 100 * t));
            c.drawCircle(cx + (float) Math.cos(end) * r, cy + (float) Math.sin(end) * r, w * (0.6f + 0.3f * t), p);
            p.setAlpha(255);
            p.setColor(look.text);
            p.setTypeface(medium);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, Compact.HERO_SP, getResources().getDisplayMetrics()));
            c.drawText(word, cx, cy - (p.ascent() + p.descent()) / 2f, p);
        }
    }

    /**
     * The picture of what the TV is showing: its dialog («السماح بتصحيح USB؟») with the box «السماح دائماً من هذا الكمبيوتر» and its two buttons, and under
     * it the four keys of the remote in order. 4.4 (step 88): on the TV the focus starts on the box, and DOWN from it lands on «إلغاء», so the way is
     * اختيار (the box) ← تحت ← يسار ← اختيار («السماح», lit, with a ring that breathes). It is a drawing made for this screen, not the TV's own dialog.
     */
    private final class DialogArt extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String title = "", cancel = "", allow = "", ok = "", always = "";
        private ValueAnimator anim;
        private float t;

        DialogArt(Context c) { super(c); }

        void set(String title, String cancel, String allow, String ok, String always) { this.title = title; this.cancel = cancel; this.allow = allow; this.ok = ok; this.always = always; invalidate(); }

        void pulse(boolean on) {
            if (!on) { if (anim != null) { anim.cancel(); anim = null; } return; }
            if (anim != null && anim.isRunning()) return;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1400);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setRepeatMode(ValueAnimator.REVERSE);
            anim.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        }

        private void label(Canvas c, String s, float cx, float cy, float sp, int color, boolean bold) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics()));
            p.setTypeface(bold ? medium : regular);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(s, cx, cy - (p.ascent() + p.descent()) / 2f, p);
        }

        /** one key of the remote: its word in a thin outline (a keycap, not a button of this screen) and its number above */
        private void key(Canvas c, String word, int n, float cx, float cy, float w) {
            float h = dp(32);
            RectF k = new RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(look.accent);
            c.drawRoundRect(k, dp(6), dp(6), p);
            label(c, word, cx, cy, 14, look.text, true);
            label(c, String.valueOf(n), cx, k.top - dp(12), 14, look.sub, false);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), dw = Math.min(w, dp(440)), left = (w - dw) / 2f, top = dp(4), dh = h - dp(80);
            RectF box = new RectF(left, top, left + dw, top + dh);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2A2C31);
            c.drawRoundRect(box, dp(18), dp(18), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(box, dp(18), dp(18), p);
            label(c, title, box.centerX(), box.top + dh * 0.2f, 17, 0xFFF1F1F3, true);
            // the box «السماح دائماً من هذا الكمبيوتر», ticked (step 1)
            float cy = box.top + dh * 0.45f, bs = dp(22), bx = box.left + dp(32);
            RectF tick = new RectF(bx, cy - bs / 2f, bx + bs, cy + bs / 2f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(look.accent);
            c.drawRoundRect(tick, dp(4), dp(4), p);
            Path v = new Path();
            v.moveTo(tick.left + bs * .22f, tick.centerY());
            v.lineTo(tick.left + bs * .42f, tick.bottom - bs * .25f);
            v.lineTo(tick.right - bs * .2f, tick.top + bs * .25f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            p.setColor(look.light ? 0xFFFFFFFF : 0xFF14161A);
            c.drawPath(v, p);
            p.setTextAlign(Paint.Align.LEFT);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFE1E2E6);
            p.setTypeface(regular);
            p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()));
            c.drawText(always, tick.right + dp(12), cy - (p.ascent() + p.descent()) / 2f, p);
            // the two buttons as the TV places them: «السماح» on the LEFT (step 4), «إلغاء» on the right (where DOWN lands, step 2)
            float bw = (dw - dp(72)) / 2f, bh = dp(40), by = box.bottom - dp(16) - bh;
            RectF a = new RectF(box.left + dp(24), by, box.left + dp(24) + bw, by + bh);
            RectF b = new RectF(box.right - dp(24) - bw, by, box.right - dp(24), by + bh);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x14FFFFFF);
            c.drawRoundRect(b, dp(12), dp(12), p);
            label(c, cancel, b.centerX(), b.centerY(), 14, 0xFFB9BBC2, false);
            float grow = dp(4) + dp(4) * t;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            p.setColor((look.accent & 0x00FFFFFF) | Math.round(60 + 120 * (1 - t)) << 24);
            RectF ring = new RectF(a.left - grow, a.top - grow, a.right + grow, a.bottom + grow);
            c.drawRoundRect(ring, dp(16), dp(16), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(look.accent);
            c.drawRoundRect(a, dp(12), dp(12), p);
            label(c, allow, a.centerX(), a.centerY(), 17, look.light ? 0xFFFFFFFF : 0xFF14161A, true);
            // the remote's four keys in order, in the reading direction of the screen: اختيار، تحت (▼)، يسار (◀)، اختيار
            String[] keys = {ok, "▼", "◀", ok};
            float kw = dp(72), gap = dp(20), total = 4 * kw + 3 * gap, ky = box.bottom + dp(44);
            boolean rtl = Dir.rtl();
            for (int i = 0; i < 4; i++) {
                int slot = rtl ? 3 - i : i;
                float kx = (w - total) / 2f + slot * (kw + gap) + kw / 2f;
                key(c, keys[i], i + 1, kx, ky, kw);
                if (i < 3) label(c, rtl ? "←" : "→", kx + (rtl ? -1 : 1) * (kw / 2f + gap / 2f), ky, 14, look.sub, false);
            }
        }
    }
}
