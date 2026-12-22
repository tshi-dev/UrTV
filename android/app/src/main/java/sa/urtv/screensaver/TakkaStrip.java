package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

/**
 * Takka's small banner beside the title of the new games page (docs/ADS.md): the approved drawing's 800 x 128 card, a finished picture that never moves. The page
 * has the keys, so it says when the banner has the focus (focus) and opens TakkaActivity itself. Only where AdGate's answer says `takka`.
 */
final class TakkaStrip extends AdKit.Box {
    /** the drawn card, and the room around it for its ring */
    static final int W = 800, H = 128, PAD = 12;
    private static final int RADIUS = 26, PANEL = 300;
    private final AdKit.Card card;

    /** `display`, `medium`: the page's own two fonts */
    TakkaStrip(Context c, Typeface display, Typeface medium) {
        this(c, display, medium, new AdKit.Card(c.getResources().getDisplayMetrics().widthPixels / 1920f, 0, RADIUS, 0, 0, 0, 0, PAD));
    }
    private TakkaStrip(Context c, Typeface display, Typeface medium, AdKit.Card card) {
        super(c, card);
        this.card = card;
        setContentDescription(S.t("إعلان: تكّة، العاب تفهمك"));
        AdKit.Box round = put(new AdKit.Box(c), 0, 0, W, H);   // the light end stops at the card's round corners
        round.setBackgroundColor(TakkaLogo.INK);
        round.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(RADIUS)); } });
        round.setClipToOutline(true);
        round.put(new View(c), 0, 0, PANEL, H).setBackgroundColor(TakkaBanner.PALE);
        word(R.drawable.ad_takka_name, TakkaLogo.INK, Dir.rtl() ? NAME_X : PANEL - NAME_X - NAME_W, NAME_Y, NAME_W, NAME_H);
        words("العاب تفهمك", display, 44, TakkaBanner.PAPER, Gravity.START | Gravity.CENTER_VERTICAL, 334, 34, 300, 57.2f);
        GradientDrawable line = new GradientDrawable();
        line.setCornerRadius(px(10)); line.setStroke(px(3), TakkaLogo.SAFFRON);
        words("إعلان", medium, 24, TakkaLogo.SAFFRON, Gravity.CENTER, W - 22 - TAG_W, 44, TAG_W, 40).setBackground(line);
    }
    /** the name's ink inside the light end, from .github/tools/make_ad_words.py; the label's width in the drawing */
    private static final float NAME_X = 70.8f, NAME_Y = 21.1f, NAME_W = 149.9f, NAME_H = 63.8f, TAG_W = 84.7f;

    /** the ad's own words, Arabic in English too, in pixels of the drawing: the TV's large font changes nothing */
    private TextView words(String s, Typeface t, float size, int colour, int gravity, float x, float y, float w, float h) {
        TextView v = new TextView(getContext());
        v.setText(s); v.setTypeface(t); v.setTextColor(colour); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        v.setIncludeFontPadding(false); v.setSingleLine(true); v.setGravity(gravity); v.setTextDirection(View.TEXT_DIRECTION_RTL);
        return put(v, x, y, w, h);
    }

    void focus(boolean has, int ring) { card.ring(ring).focus(has); }
}
