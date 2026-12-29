package sa.urtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import sa.urtv.home.tilawah.NowPlaying;

/**
 * «يُتلى الآن»: the bubble beside the top row's bar while a surah or a station is on (R-1515, the owner's yes on Team-Runs/urtv-44/beta3/bubble/both.png). ONE line: the mark
 * (pause while it plays, play while it is paused) and the surah or station; while something loads or failed, that note stands in the title's place; the minutes of a sleep timer
 * stand after it and are never cut, a long title ends in «…». As tall as a pill in the row, and PillBar draws its panel with the bar's own glass, height and corners
 * (PillBar.bubble), so the two are always one size; focused it is the solid block a focused button of the bar is, in the same size. No help text on the screen: a screen
 * reader hears the whole sentence, and what the keys do as the hint. MainActivity binds it from NowPlaying and does the keys.
 */
final class NowCard extends LinearLayout {
    /** dp: the room at each end, the mark, the gap after it, the gap before the timer, and how wide the words (title, gap and timer) may be: the longest station is 169 (at letters of 1.0; with the TV's larger letters as much wider, where there is room) */
    static final int PAD = 12, MARK = 13, GAP = 8, LINE_MAX = 197;
    /** sp: the title as a pill's name, the timer a little smaller */
    static final float TITLE_SP = 14, TIMER_SP = 12;

    private final GradientDrawable solid = new GradientDrawable();
    private final Drawable play, pause;
    private final ImageView mark;
    private final TextView title, timer;
    private final float d;
    private GlassStyle.Look look = GlassStyle.DARK;
    private String keys = "";
    private boolean playing;
    private int most = Integer.MAX_VALUE;   // px: what PillBar has room for

    NowCard(Context c, Typeface strong, Typeface plain, Drawable playIcon, Drawable pauseIcon) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(true);
        setPadding(px(PAD), 0, px(PAD), 0);
        play = playIcon.mutate();
        pause = pauseIcon.mutate();
        mark = new ImageView(c);
        addView(mark, new LayoutParams(px(MARK), px(MARK)));
        title = line(c, strong, TITLE_SP);
        timer = line(c, plain, TIMER_SP);
        paint();
    }

    private TextView line(Context c, Typeface face, float sp) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(face);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL | Dir.start());
        LayoutParams p = new LayoutParams(-2, -1);   // as tall as the bubble: the dots under a last ي are not cut
        p.setMarginStart(px(GAP));
        addView(t, p);
        return t;
    }

    /** what it says now (MainActivity, on a change and once a minute for the sleep timer) */
    void bind(NowPlaying.State s) {
        playing = s.playing;
        set(title, Digits.of(s.line()));
        set(timer, Digits.of(s.timer));
        timer.setVisibility(s.timer.isEmpty() ? GONE : VISIBLE);
        keys = Digits.of(s.hint);
        setContentDescription(Digits.of(S.t("يُتلى الآن، %s، %s", s.title, s.sub)));
        paint();
    }

    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setHintText(keys);
    }

    /** the most px the whole bubble may be wide now (PillBar.onMeasure) */
    void most(int px) { most = px; }

    /** the timer whole, the title in what is left of the line */
    @Override protected void onMeasure(int w, int h) {
        int words = Math.min(px(LINE_MAX * Math.max(1f, getResources().getConfiguration().fontScale)), most - 2 * px(PAD) - px(MARK) - px(GAP));
        if (timer.getVisibility() == VISIBLE) words -= px(GAP) + (int) Math.ceil(timer.getPaint().measureText(timer.getText().toString()));
        words = Math.max(0, words);
        if (title.getMaxWidth() != words) title.setMaxWidth(words);
        super.onMeasure(w, h);
    }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gained, direction, previouslyFocusedRect);
        paint();
    }

    /** the colours of the bar's buttons now, and theirs only (Pill.look) */
    void look(GlassStyle.Look l) {
        if (l == null) return;
        look = l;
        paint();
    }

    private void paint() {
        boolean f = hasFocus();
        Pill.block(solid, look, f, d);
        title.setTextColor(f ? look.onFocus : look.text);
        timer.setTextColor(f ? look.onFocus : look.text);
        Drawable icon = playing ? pause : play;   // the mark says what OK does
        icon.setTint(f ? look.onFocus : look.text);
        mark.setImageDrawable(icon);
        if (getParent() instanceof View) ((View) getParent()).invalidate();   // its panel is drawn there
    }

    /** the focused block, in the very box the bar's glass has at rest (PillBar.bubble) */
    void block(Canvas c, RectF r, float radius) {
        solid.setCornerRadius(radius);
        solid.setBounds(Math.round(r.left), Math.round(r.top), Math.round(r.right), Math.round(r.bottom));
        solid.draw(c);
    }

    private int px(float v) { return Math.round(v * d); }
}
