package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/**
 * Takka's small banner beside the title of the games page (docs/ADS.md): the 800 x 128 card with the website's whole logo, its alarm clock too. The logo comes once
 * (written, the clock pops, the bells ring), then every EVERY ms the hands spin and the bells ring again. The page has the keys, so it says when the banner has the
 * focus (focus) and opens TakkaActivity itself, and it says when it is in front (start, stop). Only where AdGate's answer says `takka`.
 */
final class TakkaStrip extends AdKit.Box {
    /** the drawn card, and the room around it for its ring */
    static final int W = 800, H = 128, PAD = 12;
    private static final int RADIUS = 26, PANEL = 345, TEXT = 374, EVERY = 6000;
    private static final float LOGO = 98, CLOCK_X = 75.7f, CLOCK_Y = 74.4f;   // the logo's size and its clock's middle: the whole logo in the middle of the light end
    private final AdKit.Card card; private final AdKit.Move come, again;
    private boolean front, came; private final Runnable next = this::next;

    /** `display`, `medium`: the page's own two fonts */
    TakkaStrip(Context c, Typeface display, Typeface medium) {
        this(c, display, medium, new AdKit.Card(c.getResources().getDisplayMetrics().widthPixels / 1920f, 0, RADIUS, 0, 0, 0, 0, PAD));
    }
    private TakkaStrip(Context c, Typeface display, Typeface medium, AdKit.Card card) {
        super(c, card);
        this.card = card;
        setContentDescription(S.t("تكّة، ألعاب تفهمك"));
        // two ends side by side, each round at its own corners: neither lies under the other, so no dark line shows around the light one
        put(new View(c), 0, 0, PANEL, H).setBackground(end(TakkaLogo.PALE, Dir.rtl()));
        put(new View(c), PANEL, 0, W - PANEL, H).setBackground(end(TakkaLogo.INK, !Dir.rtl()));
        final TakkaLogo logo = put(new TakkaLogo(c, LOGO * scale, CLOCK_X * scale, CLOCK_Y * scale), 0, 0, PANEL, H);
        final View slogan = words("ألعاب تفهمك", display, 46, TakkaLogo.PAPER, true, 14, 62);
        final View more = words(S.t("اضغط لمزيد من التفاصيل"), medium, 25, TakkaLogo.MINT, !S.en(), 76, 38);
        come = new AdKit.Move(this, TakkaLogo.INTRO_MS, AdGate.quiet(c), ms -> {
            logo.intro(ms);
            AdKit.rise(slogan, AdKit.part(ms, 550, 450, AdKit.OUT), 18 * scale);
            AdKit.rise(more, AdKit.part(ms, 750, 450, AdKit.OUT), 18 * scale);
        });
        again = new AdKit.Move(this, TakkaLogo.AGAIN_MS, AdGate.quiet(c), logo::again);
        come.hold();
    }

    /** one end of the card, round at the right or at the left */
    private GradientDrawable end(int colour, boolean right) {
        float r = px(RADIUS), a = right ? 0 : r, b = right ? r : 0;
        GradientDrawable g = new GradientDrawable();
        g.setColor(colour); g.setCornerRadii(new float[] {a, a, b, b, b, b, a, a});
        return g;
    }

    /** a line of words, in pixels of the drawing: the TV's large font changes nothing */
    private TextView words(String s, Typeface t, float size, int colour, boolean arabic, float y, float h) {
        TextView v = new TextView(getContext());
        v.setText(s); v.setTypeface(t); v.setTextColor(colour); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        v.setIncludeFontPadding(false); v.setMaxLines(1); v.setTextDirection(arabic ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        v.setGravity((Dir.rtl() ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        return put(v, TEXT, y, W - TEXT - 20, h);
    }

    void focus(boolean has, int ring) { card.ring(ring).focus(has); }

    /** the games page is in front */
    void start() { if (front) return; front = true; post(next); }
    /** no longer in front: nothing of it is left to start, and it stands finished */
    void stop() { front = false; removeCallbacks(next); come.stop(); again.stop(); }
    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }
    /** the logo comes the first time, its clock rings the next ones; each asks first whether something plays, and nothing moves on a TV that wants no movement */
    private void next() {
        if (!front || !isAttachedToWindow()) return;
        if (!come.running() && !again.running()) { if (came) again.play(); else { came = true; come.play(); } }   // a TV with slowed animations: the one before ends first
        if (AdKit.moves(getContext())) postDelayed(next, EVERY);
    }
}
