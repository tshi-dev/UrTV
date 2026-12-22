package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;

/**
 * Zadhm's thin line over everything in our settings (docs/ADS.md): the approved drawing's 1724 x 96 card, and in the «tvOS» settings a row of that screen (its
 * width, glass and size, white with dark words in focus). It comes once, then stands still; OK opens the home app's page.
 */
final class ZadhmLine extends AdKit.Box {
    /** its place in the drawing, and how much lower the settings start under it; TV_: the same in «tvOS», on the edges of its list and preview */
    static final int X = 98, Y = 48, W = 1724, H = 96, ROOM = 92, TV_X = (1920 - TvosHub.WIDTH) / 2, TV_H = TvosHub.ROW;
    private static final int GOLD = 0xFFC59B47;
    private final TvosHub tv; private ImageView[] words = {};
    private final AdKit.Move come; private final Runnable begin = this::begin;
    private boolean front;

    /** `tv`: the «tvOS» settings' own drawing, null in the other styles */
    ZadhmLine(Context c, TvosHub tv, OnClickListener open) {
        this(c, tv, open, new AdKit.Card(c.getResources().getDisplayMetrics().widthPixels / 1920f, 0xFF172228, 24, 2, 0x88C59B47, 0, 0, tv != null ? 0 : AdKit.Card.room(0)).ring(0xFFE3BE6B));
    }
    private ZadhmLine(Context c, TvosHub tv, OnClickListener open, AdKit.Card card) {
        super(c, card);
        this.tv = tv;
        AdKit.button(this, tv == null ? card : null, S.t("إعلان: زادهم، مكتبة باسم من تحب"), open);
        if (tv == null) {
            word(R.drawable.ad_zadhm_logo, 0, 20, 16, 64, 64);
            word(R.drawable.ad_zadhm_slogan, 0xFFF4F0E8, 108.7f, 26.9f, 312.5f, 36.5f);
            word(R.drawable.ad_zadhm_line, 0xFFB7C2C7, 444.1f, 29.6f, 596.1f, 31.2f);
            card(new AdKit.Card(scale, 0, 8, 2, GOLD, 0, 0), 1625.4f, 30, 72.6f, 36).word(R.drawable.ad_zadhm_tag, GOLD, 15, 7.5f, 42.3f, 18.5f);
        } else {
            word(R.drawable.ad_zadhm_logo, 0, 28, 13, 48, 48);
            AdKit.Box tag = new AdKit.Box(c);   // «إعلان» in a thin frame
            tag.setDuplicateParentStateEnabled(true);
            put(tag, TvosHub.WIDTH - 28 - 72.6f, 19, 72.6f, 36);
            words = new ImageView[] {row(this, R.drawable.ad_zadhm_slogan, 96, 22, 236, 27.6f), row(this, R.drawable.ad_zadhm_line, 356, 23.5f, 526, 27.5f), row(tag, R.drawable.ad_zadhm_tag, 15, 7.5f, 42.3f, 18.5f)};
            setOnFocusChangeListener(tv::focus);
            colours();
        }
        come = new AdKit.Move(this, 1000, AdGate.quiet(c), ms -> AdKit.rise(this, AdKit.part(ms, 100, 900, new android.view.animation.PathInterpolator(.2f, .7f, .2f, 1f)), 24 * scale));
        come.hold();
    }

    /** words that turn dark with the focused row: a view that follows its parent's state says so before it is put in */
    private static ImageView row(AdKit.Box in, int picture, float x, float y, float w, float h) {
        ImageView v = new ImageView(in.getContext());
        v.setImageResource(picture); v.setScaleType(ImageView.ScaleType.FIT_XY); v.setDuplicateParentStateEnabled(true);
        return in.put(v, x, y, w, h);
    }

    /** «tvOS»: the screen's colours as they are now (day, night) */
    void colours() {
        if (tv == null) return;
        setBackground(tv.wide());
        for (int i = 0; i < words.length; i++) words[i].setImageTintList(tv.ink(i > 0));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(8)); g.setStroke(Math.max(1, px(2)), tv.ink(true));
        ((View) words[2].getParent()).setBackground(g);
    }

    static LayoutParams place(ZadhmLine v) {
        float x = v.tv == null ? X : TV_X, w = v.tv == null ? W : TvosHub.WIDTH, h = v.tv == null ? H : TV_H;
        LayoutParams p = new LayoutParams(v.px(w + 2 * v.pad), v.px(h + 2 * v.pad), android.view.Gravity.LEFT | android.view.Gravity.TOP);
        p.leftMargin = v.px(x - v.pad); p.topMargin = v.px(Y - v.pad);
        return p;
    }
    /** the settings are in front: it comes, once a fresh answer says nothing plays */
    void come() { front = true; post(begin); }
    private void begin() { if (front) come.play(); }
    /** no longer in front: nothing of it is left to start */
    void stop() { front = false; removeCallbacks(begin); come.stop(); }
}
