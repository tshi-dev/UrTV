package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** Zadhm's banner in the empty corner of «تلاوة» (docs/ADS.md): the approved drawing's 860 x 164 card. It comes once, then stands still; OK opens its page. */
public final class ZadhmBanner extends AdKit.Box {
    private final AdKit.Move come; private final Runnable begin = this::begin;

    /** the banner in its corner, or null where no ad may stand; it takes no focus until ready() */
    public static ZadhmBanner in(FrameLayout screen) {
        if (!Ads.zadhm(screen.getContext())) return null;
        ZadhmBanner b = new ZadhmBanner(screen.getContext(), new AdKit.Card(screen.getResources().getDisplayMetrics().widthPixels / 1920f, 0xFF172228, 28, 0, 0, 0, 0, AdKit.Card.room(0)).ring(0xFFE3BE6B));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(b.px(860 + 2 * b.pad), b.px(164 + 2 * b.pad), Gravity.END | Gravity.TOP);
        p.setMarginEnd(b.px(144 - b.pad)); p.topMargin = b.px(92 - b.pad);
        screen.addView(b, p);
        return b;
    }

    private ZadhmBanner(Context c, AdKit.Card card) {
        super(c, card);
        AdKit.button(this, card, S.t("زادهم، مكتبة باسم من تحب"), v -> c.startActivity(new Intent(c, ZadhmActivity.class)));
        setFocusable(false);   // the screen's own first focus is a reciter (ready)
        word(R.drawable.ad_zadhm_logo, 0, 28, 28, 108, 108);
        final View slogan = word(R.drawable.ad_zadhm_slogan, 0xFFF4F0E8, 165.5f, 31.9f, 399.3f, 46.6f);
        final View what = word(R.drawable.ad_zadhm_what, 0xFFB7C2C7, 164.6f, 95.6f, 485.4f, 30.5f);
        final PathInterpolator up = new PathInterpolator(.2f, .7f, .2f, 1f);
        come = new AdKit.Move(this, 1400, Ads.QUIET, ms -> {
            AdKit.rise(this, AdKit.part(ms, 100, 900, up), 24 * scale);
            AdKit.rise(slogan, AdKit.part(ms, 300, 900, up), 24 * scale);
            AdKit.rise(what, AdKit.part(ms, 500, 900, up), 24 * scale);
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
