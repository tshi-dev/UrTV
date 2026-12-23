package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** Zadhm's banner in the empty corner of «تلاوة» (docs/ADS.md): the approved drawing's 860 x 164 card. It comes once, then stands still; OK opens its page. */
public final class ZadhmBanner extends AdKit.Box {
    private static final int GOLD = 0xFFC59B47;
    private final AdKit.Move come; private final Runnable begin = this::begin;

    /** the banner in its corner, or null where no ad may stand; it takes no focus until ready() */
    public static ZadhmBanner in(FrameLayout screen) {
        if (!Ads.zadhm(screen.getContext())) return null;
        ZadhmBanner b = new ZadhmBanner(screen.getContext(), new AdKit.Card(screen.getResources().getDisplayMetrics().widthPixels / 1920f, 0xFF172228, 28, 2, 0xFF26353E, 0, 0, AdKit.Card.room(0)).ring(0xFFE3BE6B));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(b.px(860 + 2 * b.pad), b.px(164 + 2 * b.pad), Gravity.END | Gravity.TOP);
        p.setMarginEnd(b.px(144 - b.pad)); p.topMargin = b.px(92 - b.pad);
        screen.addView(b, p);
        return b;
    }

    private ZadhmBanner(Context c, AdKit.Card card) {
        super(c, card);
        AdKit.button(this, card, S.t("إعلان: زادهم، مكتبة باسم من تحب"), v -> c.startActivity(new Intent(c, ZadhmActivity.class)));
        setFocusable(false);   // the screen's own first focus is a reciter (ready)
        word(R.drawable.ad_zadhm_logo, 0, 28, 28, 108, 108);
        final View slogan = word(R.drawable.ad_zadhm_slogan, 0xFFF4F0E8, 165.5f, 31.9f, 399.3f, 46.6f);
        final View what = word(R.drawable.ad_zadhm_what, 0xFFB7C2C7, 164.6f, 95.6f, 485.4f, 30.5f);
        final AdKit.Box tag = card(new AdKit.Card(scale, 0, 8, 2, GOLD, 0, 0), 759.4f, 22, 72.6f, 36);
        tag.word(R.drawable.ad_zadhm_tag, GOLD, 15, 7.5f, 42.3f, 18.5f);
        AdKit.Box round = put(new AdKit.Box(c), 0, 0, 860, 164);   // the gold line ends at the card's round corners
        round.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(28)); } });
        round.setClipToOutline(true);
        final View line = round.put(new View(c), 2, 159, 856, 3);
        line.setBackgroundColor(GOLD);
        line.setPivotX(Dir.rtl() ? px(856) : 0);
        final PathInterpolator up = new PathInterpolator(.2f, .7f, .2f, 1f), draw = new PathInterpolator(.3f, 0f, .1f, 1f);
        come = new AdKit.Move(this, 1900, Ads.QUIET, ms -> {
            AdKit.rise(this, AdKit.part(ms, 100, 900, up), 24 * scale);
            AdKit.rise(slogan, AdKit.part(ms, 300, 900, up), 24 * scale);
            AdKit.rise(what, AdKit.part(ms, 500, 900, up), 24 * scale);
            AdKit.rise(tag, AdKit.part(ms, 500, 900, up), 24 * scale);
            line.setScaleX(AdKit.part(ms, 500, 1400, draw));
        });
        come.hold();
    }

    /** the pixels the screen's own first line has beside the banner, a gap of 28 between them */
    public float roomBeside() { return (1920 - 2 * 144 - 860 - 28) * scale; }
    /** the screen has its own focus: from now on an arrow reaches the banner; the first time it also comes into its place */
    public void ready() { if (!isFocusable()) { setFocusable(true); front = true; post(begin); Ads.count(getContext(), Ads.SHOWN); } }
    private boolean front;
    private void begin() { if (front) come.play(); }
    /** the screen is no longer in front: nothing of the ad is left to start */
    public void stop() { front = false; removeCallbacks(begin); come.stop(); }
}
