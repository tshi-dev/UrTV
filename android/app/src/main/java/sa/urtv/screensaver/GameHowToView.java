package sa.urtv.screensaver;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The body of the «طريقة اللعب» panel (docs/GAMES-KIT.md) on the game's own ground (GameActivity.showHowTo draws it, with the title and two of the game's people): a big card of paper with the goal and the
 * numbered steps, and beside it a card each for the phones, the points and the end, all in a ScrollView that the arrows scroll (▲ ▼ show when there is more). Drawn on the 1920 x 1080 design with the kit's
 * pieces; the body text is 36 design pixels, raised to 42 on a 720p screen (about 28 px real) and by the system font scale (to 1.3 at most). It owns no key: its host calls `scroll(dy)`, and closing is the host's.
 */
final class GameHowToView extends FrameLayout {
    static final float COL_START = 1060, COL_END = 644, GAP = 24, BODY_Y = 232, BODY_H = 728;

    private final GameActivity a; private final float k;
    private final ScrollView body; private final TextView more, less;

    GameHowToView(GameActivity c, GameHowTo.Content ct) {
        super(c);
        a = c;
        float fs = c.getResources().getConfiguration().fontScale;
        int width = c.getResources().getDisplayMetrics().widthPixels;
        this.k = (width <= 1400 ? 42f / 36f : 1f) * Math.max(1f, Math.min(1.3f, fs));   // 720p: 42 design px is 28 real; a big system font grows it more
        setLayoutDirection(Dir.layout());
        // the start card (goal, steps) and the end column (phones, points, end)
        body = new ScrollView(c); body.setVerticalScrollBarEnabled(false); body.setOverScrollMode(View.OVER_SCROLL_NEVER); body.setFocusable(false); body.setLayoutDirection(Dir.layout());
        body.setVerticalFadingEdgeEnabled(true); body.setFadingEdgeLength(px(56));   // what goes on fades out over the game's ground
        LinearLayout row = new LinearLayout(c); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(Dir.layout()); row.setPadding(px(96), 0, px(96), px(30));
        LinearLayout startCol = paper(36);
        startCol.addView(tag(t("هدف اللعبة")), wrap());
        TextView goal = label(t(ct.goal), 40 * k, true); goal.setLineSpacing(0, 1.25f); goal.setIncludeFontPadding(true); goal.setPadding(0, 0, 0, px(12)); startCol.addView(goal, topMargin(8));
        LinearLayout.LayoutParams hp = wrap(); hp.topMargin = px(22); startCol.addView(tag(t("كيف تلعب")), hp);
        for (int i = 0; i < ct.steps.size(); i++) {
            LinearLayout step = new LinearLayout(c); step.setOrientation(LinearLayout.HORIZONTAL); step.setLayoutDirection(Dir.layout());
            TextView n = a.boxed(a.num(i + 1), 38 * k, GameLook.WHITE); n.setBackground(a.round(GameLook.WORD, 18)); n.setPadding(0, 0, 0, px(4));
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(px(60 * k), px(60 * k)); np.topMargin = px(4); step.addView(n, np);
            TextView s = label(t(ct.steps.get(i)), 36 * k, false); s.setLineSpacing(0, 1.25f); s.setIncludeFontPadding(true); s.setPadding(0, 0, 0, px(12));   // the second line keeps its dots: the line box is not cut under the glyphs
            step.setClipChildren(false); step.setClipToPadding(false);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f); sp.setMarginStart(px(20)); step.addView(s, sp);
            startCol.addView(step, topMargin(14));
        }
        row.addView(startCol, new LinearLayout.LayoutParams(px(COL_START), -2));
        LinearLayout endCol = new LinearLayout(c); endCol.setOrientation(LinearLayout.VERTICAL);
        if (ct.hasPhones()) endCol.addView(box(t("بالجوالات"), t(ct.phones)), boxParams());
        if (!ct.scoring.isEmpty()) endCol.addView(box(t("النقاط"), t(ct.scoring)), boxParams());
        if (!ct.end.isEmpty()) endCol.addView(box(t("النهاية"), t(ct.end)), boxParams());
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(px(COL_END), -2); ep.setMarginStart(px(GAP));
        row.addView(endCol, ep);
        body.addView(row, new FrameLayout.LayoutParams(-1, -2));
        addView(body, a.at(-1, BODY_H, 0, BODY_Y));
        more = cue("▼"); less = cue("▲");
        addView(more, a.at(68, 52, 1134, BODY_Y + BODY_H - 60)); addView(less, a.at(68, 52, 1134, BODY_Y + 8));   // between the two columns, over no words
        cues();
    }

    // the window's own list of listeners: whoever is put into it stays there, with this whole panel, until the page ends (R-1330). Not View's own scroll listener: Android 6 (R-1260)
    private final android.view.ViewTreeObserver.OnScrollChangedListener scrolled = this::cues;
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener laid = this::cues;
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); getViewTreeObserver().addOnScrollChangedListener(scrolled); getViewTreeObserver().addOnGlobalLayoutListener(laid); }
    @Override protected void onDetachedFromWindow() { getViewTreeObserver().removeOnScrollChangedListener(scrolled); getViewTreeObserver().removeOnGlobalLayoutListener(laid); super.onDetachedFromWindow(); }

    // ---------------------------------------------------------------- what the host calls

    /** scroll by `dy` steps (+1 down); a step is 120 design pixels */
    void scroll(int dy) { body.smoothScrollBy(0, px(dy * 120)); }
    /** is there more above (-1) or below (+1)? (for the tests of the source, and the cues) */
    boolean canScroll(int dir) { return body.canScrollVertically(dir); }

    private void cues() { more.setVisibility(body.canScrollVertically(1) ? VISIBLE : GONE); less.setVisibility(body.canScrollVertically(-1) ? VISIBLE : GONE); }

    // ---------------------------------------------------------------- the pieces

    private int px(float v) { return a.px(v); }
    private String t(String ar) { String v = S.tv(ar); boolean latin = a.latin; return a.en ? v : DigitsText.convert(v, latin); }
    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-2, -2); }
    private LinearLayout.LayoutParams topMargin(float v) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = px(v); return p; }
    private LinearLayout.LayoutParams boxParams() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = px(GAP); return p; }
    private TextView label(CharSequence s, float size, boolean heavy) { return a.text(s, size, GameLook.WORD, heavy); }
    /** a card of paper, with its darker foot in the full look */
    private LinearLayout paper(float in) {
        LinearLayout b = new LinearLayout(getContext()); b.setOrientation(LinearLayout.VERTICAL); b.setLayoutDirection(Dir.layout());
        b.setBackground(a.scene.on() ? a.raised(GameLook.CARD, 36, 10) : a.round(GameLook.CARD, 36)); b.setPadding(px(in), px(28), px(in), px(30)); return b;
    }
    /** a small heading in saffron */
    private TextView tag(String s) { TextView v = label(s, 36 * Math.min(k, 1.15f), true); v.setBackground(a.round(GameLook.GOLD, 18)); v.setPadding(px(24), px(4), px(24), px(12)); return v; }
    /** a card: its heading and the words under it */
    private LinearLayout box(String head, String words) {
        LinearLayout b = paper(32); b.addView(tag(head), wrap());
        TextView w = label(words, 34 * k, false); w.setLineSpacing(0, 1.25f); w.setIncludeFontPadding(true); b.addView(w, topMargin(10));
        return b;
    }
    /** there is more this way */
    private TextView cue(String s) { TextView v = a.centered(s, 32, GameLook.WORD, true); v.setBackground(a.round(GameLook.GOLD, 26)); return v; }
}
