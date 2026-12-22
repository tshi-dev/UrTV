package sa.urtv.screensaver;

import android.content.Context;

/** Zadhm's thin line over everything in our settings (docs/ADS.md): the approved drawing's 1724 x 96 card. It comes once, then stands still; OK opens the home app's page. */
final class ZadhmLine extends AdKit.Box {
    /** its place in the drawing, and how much lower the settings start under it */
    static final int X = 98, Y = 48, W = 1724, H = 96, ROOM = 92;
    private static final int GOLD = 0xFFC59B47;
    private final AdKit.Move come;

    ZadhmLine(Context c, OnClickListener open) {
        this(c, open, new AdKit.Card(c.getResources().getDisplayMetrics().widthPixels / 1920f, 0xFF172228, 24, 2, 0x88C59B47, 0, 0, AdKit.Card.room(0)).ring(0xFFE3BE6B));
    }
    private ZadhmLine(Context c, OnClickListener open, AdKit.Card card) {
        super(c, card);
        AdKit.button(this, card, S.t("إعلان: زادهم، مكتبة باسم من تحب"), open);
        word(R.drawable.ad_zadhm_logo, 0, 20, 16, 64, 64);
        word(R.drawable.ad_zadhm_slogan, 0xFFF4F0E8, 108.7f, 26.9f, 312.5f, 36.5f);
        word(R.drawable.ad_zadhm_line, 0xFFB7C2C7, 444.1f, 29.6f, 596.1f, 31.2f);
        card(new AdKit.Card(scale, 0, 8, 2, GOLD, 0, 0), 1625.4f, 30, 72.6f, 36).word(R.drawable.ad_zadhm_tag, GOLD, 15, 7.5f, 42.3f, 18.5f);
        come = new AdKit.Move(this, 1000, AdGate.quiet(c), ms -> AdKit.rise(this, AdKit.part(ms, 100, 900, new android.view.animation.PathInterpolator(.2f, .7f, .2f, 1f)), 24 * scale));
        come.hold();
    }
    static LayoutParams place(ZadhmLine v) {
        LayoutParams p = new LayoutParams(v.px(W + 2 * v.pad), v.px(H + 2 * v.pad), android.view.Gravity.LEFT | android.view.Gravity.TOP);
        p.leftMargin = v.px(X - v.pad); p.topMargin = v.px(Y - v.pad);
        return p;
    }
    void come() { post(come::play); }
    void stop() { come.stop(); }
}
