package sa.urtv.screensaver;

import android.content.Context;

/** Takka's banner in the games list (docs/ADS.md): the approved drawing's 1720 x 200 card. The list has the keys, so it says when the banner has the focus. */
final class TakkaBanner extends AdKit.Box {
    static final int INK = TakkaLogo.INK, SAFFRON = TakkaLogo.SAFFRON, MINT = 0xFF9FE1CB, PAPER = 0xFFF7FBF8, PALE = 0xFFE6F2EC;
    static final long EVERY_MS = 9000, ASK_MS = 500;   // the home app is asked what plays a moment before each turn
    /** the drawing's card, its place from the left (its shadow falls to the right in both languages), and the room its label and its ring need */
    static final int LEFT = 96, TOP = 232, W = 1720, H = 200, PAD = 32;
    private final AdKit.Card card; private final AdKit.Move intro, again;
    private boolean front, played;
    private final Runnable look, turn = () -> { next(); again(); };

    TakkaBanner(Context c, AdKit.Quiet quiet) { this(c, quiet, new AdKit.Card(c.getResources().getDisplayMetrics().widthPixels / 1920f, INK, 30, 0, 0, 8, SAFFRON, PAD)); }
    private TakkaBanner(Context c, AdKit.Quiet quiet, AdKit.Card card) {
        super(c, card);
        this.card = card;
        look = quiet::now;
        setContentDescription(S.t("إعلان: تكّة، العاب تفهمك"));
        AdKit.Box panel = card(new AdKit.Card(scale, PALE, 24, 0, 0, 0, 0), 6, 6, 620, 188);
        final TakkaLogo logo = panel.put(new TakkaLogo(c, 104 * scale, 202.8f * scale, 96.1f * scale), 0, 0, 620, 188);
        final android.view.View slogan = word(R.drawable.ad_takka_slogan, PAPER, 680.2f, 37.6f, 467.2f, 71.1f);
        final android.view.View games = word(R.drawable.ad_takka_games, MINT, 677.3f, 119.5f, 518.8f, 46.6f);
        final AdKit.Box play = card(new AdKit.Card(scale, SAFFRON, 22, 0, 0, 6, MINT), 1346.6f, 56, 323.4f, 88);
        play.word(R.drawable.ad_takka_play, INK, 42.1f, 26.6f, 239.4f, 36.6f);
        final AdKit.Box tag = tag(this, 646, -20);
        intro = new AdKit.Move(this, 2350, quiet, ms -> {
            logo.intro(ms);
            AdKit.rise(slogan, AdKit.part(ms, 1200, 350, AdKit.OUT), 24 * scale);
            AdKit.rise(games, AdKit.part(ms, 1400, 350, AdKit.OUT), 24 * scale);
            AdKit.rise(play, AdKit.part(ms, 1600, 350, AdKit.OUT), 24 * scale);
            float p = Math.max(0f, Math.min(1f, (ms - 2000) / 350)), a = AdKit.OUT.getInterpolation(Math.min(1f, p / .7f)), b = p <= .7f ? 0f : AdKit.OUT.getInterpolation((p - .7f) / .3f);
            float s = 1.7f - .76f * a + .06f * b;
            tag.setAlpha(a); tag.setScaleX(s); tag.setScaleY(s); tag.setRotation(-14 + 11 * a);
        });
        again = new AdKit.Move(this, TakkaLogo.AGAIN_MS, quiet, logo::again);
        intro.hold();
    }

    /** «إعلان» on its saffron label */
    static AdKit.Box tag(AdKit.Box in, float x, float y) {
        AdKit.Box t = in.card(new AdKit.Card(in.scale, SAFFRON, 14, 5, INK, 0, 0), x, y, 117.3f, 51.8f);
        t.word(R.drawable.ad_takka_tag, INK, 26, 11.9f, 65.3f, 28.1f);
        t.setRotation(-3);
        return t;
    }

    void focus(boolean has, int ring) { card.ring(ring).focus(has); }

    /** the page is in front and the banner is on it: it comes once, then the clock rings again every nine seconds; else nothing runs */
    void front(boolean on) {
        if (front == on) return;
        front = on;
        removeCallbacks(look); removeCallbacks(turn);
        if (!on) { intro.stop(); again.stop(); return; }
        if (!played) { played = true; post(() -> { if (front) intro.play(); else intro.stop(); }); }
        next();
    }
    private void next() { if (front && AdKit.moves(getContext())) { postDelayed(look, EVERY_MS - ASK_MS); postDelayed(turn, EVERY_MS); } }
    private void again() { if (front && isShown()) again.play(); }
    boolean moving() { return intro.running() || again.running(); }

    @Override protected void onDetachedFromWindow() { front(false); super.onDetachedFromWindow(); }
}
