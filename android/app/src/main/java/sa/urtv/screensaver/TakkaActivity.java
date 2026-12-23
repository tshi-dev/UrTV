package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Takka's page (docs/ADS.md), opened from its banner: the logo comes as on the website, then moves aside for the slogan, the games' names and the QR code. The
 * TV never opens the website. The X has the focus; it and Back close the page, and the list behind still has the banner under its focus.
 */
public class TakkaActivity extends Activity {
    static final String URL = "https://takkagames.com";
    private static final Interpolator ASIDE = new PathInterpolator(.5f, 0f, .2f, 1f), THROW = new PathInterpolator(.15f, .7f, .4f, 1f);
    private AdKit.Box square; private String shown = "";
    /** the code, drawn again when «إحصائية الاستخدام» was switched meanwhile */
    private void code(String to) {
        if (to.equals(shown)) return;
        shown = to; square.removeAllViews();
        final QrCode q = QrCode.encode(to);
        square.put(AdKit.qr(this, q.size, q::dark, TakkaLogo.INK), 0, 0, 500, 500);
    }
    private boolean counted;   // one opening is one, and only when the page may be here
    private AdKit.Move move; private boolean played, front; private final Runnable begin = this::begin;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(S.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        setTitle(S.t("إعلان: تكّة، العاب تفهمك"));
        final int ink = TakkaLogo.INK, saffron = TakkaLogo.SAFFRON, paper = TakkaLogo.PAPER, mint = TakkaLogo.MINT;
        final AdKit.Box page = new AdKit.Box(this);
        page.setBackgroundColor(TakkaLogo.PALE);
        final float s = page.scale;
        final AdKit.Box big = page.put(new AdKit.Box(this), 110, 70, 700, 260);
        final TakkaLogo logo = big.put(new TakkaLogo(this, 150 * s, 196 * s, 134.6f * s), 0, 0, 700, 260);
        big.setPivotX(0); big.setPivotY(0);
        final float fromX = (Dir.rtl() ? -560 : 70) * s, fromY = 300 * s;   // the logo first stands in the middle, 1.7 times as big (mirrored in English)
        final Confetti confetti = Prefs.ramTier(this) == Prefs.RAM_NORMAL ? new Confetti(page) : null;   // as the games: none on a middling TV
        final View slogan = page.word(R.drawable.ad_takka_slogan, ink, 117.9f, 384, 883.9f, 134.6f);
        final AdKit.Box names = page.put(new AdKit.Box(this, 8), 110, 590, 860, 183);
        int[] pictures = {R.drawable.ad_takka_g1, R.drawable.ad_takka_g2, R.drawable.ad_takka_g3, R.drawable.ad_takka_g4, R.drawable.ad_takka_g5};
        float[][] at = {{0, 0, 224.1f, 34.2f, 12.7f, 153.3f, 46.5f}, {246.1f, 0, 258.9f, 36.9f, 20, 185.5f, 42.8f}, {527, 0, 275.4f, 37.1f, 22.6f, 201.4f, 42.1f},
            {0, 103.4f, 314.9f, 36.6f, 20, 241.4f, 47.2f}, {336.9f, 103.4f, 206.1f, 36.6f, 21.5f, 132.6f, 37.7f}};
        for (int i = 0; i < at.length; i++)
            names.card(new AdKit.Card(s, paper, 22, 5, ink, 7, mint), at[i][0], at[i][1], at[i][2], 79.4f).word(pictures[i], ink, at[i][3], at[i][4], at[i][5], at[i][6]);
        final View more = page.word(R.drawable.ad_takka_more, 0xFF1F6F5C, 116.2f, 861.1f, 244.1f, 51.3f);
        final AdKit.Box code = page.card(new AdKit.Card(s, ink, 44, 0, 0, 14, saffron), 1080, 150, 640, 800);
        square = code.card(new AdKit.Card(s, 0xFFFFFFFF, 28, 0, 0, 0, 0), 70, 70, 500, 500);
        code.word(R.drawable.ad_takka_scan, paper, 109.2f, 604.4f, 421.6f, 53.8f);
        code.word(R.drawable.ad_takka_site, saffron, 145.4f, 702, 349.3f, 41.8f);
        tag(page, 1622, 68);
        move = new AdKit.Move(page, 3500, AdGate.quiet(this), ms -> {
            logo.intro(ms);
            float a = 1f - AdKit.part(ms, 2400, 600, ASIDE), z = 1f + .7f * a;
            big.setTranslationX(fromX * a); big.setTranslationY(fromY * a); big.setScaleX(z); big.setScaleY(z);
            AdKit.rise(slogan, AdKit.part(ms, 2750, 450, AdKit.OUT), 24 * s);
            AdKit.rise(names, AdKit.part(ms, 2900, 450, AdKit.OUT), 24 * s);
            AdKit.rise(more, AdKit.part(ms, 2900, 450, AdKit.OUT), 24 * s);
            AdKit.rise(code, AdKit.part(ms, 3050, 450, AdKit.OUT), 24 * s);
            if (confetti != null) confetti.at((ms - 1600) / 1150);
        });
        setContentView(page);
        AdKit.close(page, new AdKit.Card(s, saffron, 24, 6, ink, 6, ink, AdKit.Card.room(6)).ring(ink), ink, 7.3f, S.t("إغلاق"), v -> finish());
        move.hold();
        counted = b != null;
    }

    /** the lock and kids mode are asked at every return, not at the first opening only: closed at once when the page may no longer be here */
    /** «إعلان» on its saffron label */
    private static AdKit.Box tag(AdKit.Box in, float x, float y) {
        AdKit.Box t = in.card(new AdKit.Card(in.scale, TakkaLogo.SAFFRON, 14, 5, TakkaLogo.INK, 0, 0), x, y, 117.3f, 51.8f);
        t.word(R.drawable.ad_takka_tag, TakkaLogo.INK, 26, 11.9f, 65.3f, 28.1f);
        t.setRotation(-3);
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        front = true;
        code(Counts.link(this, "takka", URL));
        AdGate.ask(this, a -> {
            if (!a.takka) { finish(); return; }
            if (!counted) { counted = true; Counts.add(this, "ad.takka.open", 1); }
            if (front && !played) { played = true; getWindow().getDecorView().post(begin); }
        });
    }
    private void begin() { if (front) move.play(); }
    @Override protected void onPause() { front = false; played = true; getWindow().getDecorView().removeCallbacks(begin); move.stop(); super.onPause(); }

    /** the website's burst of small squares when the bells ring: a few small views, each only moved, turned and faded */
    private static final class Confetti {
        static final int MANY = 12;
        private static final int[] COLOURS = {TakkaLogo.SAFFRON, 0xFF1F6F5C, TakkaLogo.MINT, TakkaLogo.INK};
        private final View[] bits = new View[MANY]; private final float s;
        /** all of them in the middle of the logo, unseen */
        Confetti(AdKit.Box page) {
            s = page.scale;
            for (int i = 0; i < MANY; i++) {
                android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
                d.setColor(COLOURS[i % 4]); d.setCornerRadius(5 * s);
                bits[i] = page.put(new View(page.getContext()), 1100, 470, 20, 20);
                bits[i].setBackground(d); bits[i].setAlpha(0f);
            }
        }
        void at(float t) {
            boolean on = t > 0f && t < 1f;
            float go = on ? THROW.getInterpolation(t) : 0f, seen = !on ? 0f : t < .08f ? THROW.getInterpolation(t / .08f) : t < .7f ? 1f : 1f - THROW.getInterpolation((t - .7f) / .3f);
            for (int i = 0; i < MANY; i++) {
                double a = i * 6.283 / MANY; float r = (360 + i * 97 % 260) * go * s;
                View v = bits[i];
                v.setAlpha(seen); v.setTranslationX((float) Math.cos(a) * r * 1.3f); v.setTranslationY((float) Math.sin(a) * r); v.setRotation(i * 70 * go);
            }
        }
    }
}
