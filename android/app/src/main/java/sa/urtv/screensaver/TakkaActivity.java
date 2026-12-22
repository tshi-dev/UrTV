package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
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
    private AdKit.Move move; private boolean played, front;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(S.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        setTitle(S.t("إعلان: تكّة، العاب تفهمك"));
        final int ink = TakkaLogo.INK, saffron = TakkaLogo.SAFFRON, paper = TakkaBanner.PAPER, mint = TakkaBanner.MINT;
        final AdKit.Box page = new AdKit.Box(this);
        page.setBackgroundColor(TakkaBanner.PALE);
        final float s = page.scale;
        final AdKit.Box big = page.put(new AdKit.Box(this), 110, 70, 700, 260);
        final TakkaLogo logo = big.put(new TakkaLogo(this, 150 * s, 196 * s, 134.6f * s), 0, 0, 700, 260);
        big.setPivotX(0); big.setPivotY(0);
        final float fromX = (Dir.rtl() ? -560 : 70) * s, fromY = 300 * s;   // the logo first stands in the middle, 1.7 times as big (mirrored in English)
        final Confetti confetti = Prefs.ramTier(this) == Prefs.RAM_NORMAL ? page.put(new Confetti(this, s), 0, 0, 1920, 1080) : null;   // as the games: none on a middling TV
        final View slogan = page.word(R.drawable.ad_takka_slogan, ink, 117.9f, 384, 883.9f, 134.6f);
        final AdKit.Box names = page.put(new AdKit.Box(this, 8), 110, 590, 860, 183);
        int[] pictures = {R.drawable.ad_takka_g1, R.drawable.ad_takka_g2, R.drawable.ad_takka_g3, R.drawable.ad_takka_g4, R.drawable.ad_takka_g5};
        float[][] at = {{0, 0, 224.1f, 34.2f, 12.7f, 153.3f, 46.5f}, {246.1f, 0, 258.9f, 36.9f, 20, 185.5f, 42.8f}, {527, 0, 275.4f, 37.1f, 22.6f, 201.4f, 42.1f},
            {0, 103.4f, 314.9f, 36.6f, 20, 241.4f, 47.2f}, {336.9f, 103.4f, 206.1f, 36.6f, 21.5f, 132.6f, 37.7f}};
        for (int i = 0; i < at.length; i++)
            names.card(new AdKit.Card(s, paper, 22, 5, ink, 7, mint), at[i][0], at[i][1], at[i][2], 79.4f).word(pictures[i], ink, at[i][3], at[i][4], at[i][5], at[i][6]);
        final View more = page.word(R.drawable.ad_takka_more, 0xFF1F6F5C, 116.2f, 861.1f, 244.1f, 51.3f);
        final AdKit.Box code = page.card(new AdKit.Card(s, ink, 44, 0, 0, 14, saffron), 1080, 150, 640, 800);
        final QrCode q = QrCode.encode(URL);
        code.card(new AdKit.Card(s, 0xFFFFFFFF, 28, 0, 0, 0, 0), 70, 70, 500, 500).put(AdKit.qr(this, q.size, q::dark, ink), 0, 0, 500, 500);
        code.word(R.drawable.ad_takka_scan, paper, 109.2f, 604.4f, 421.6f, 53.8f);
        code.word(R.drawable.ad_takka_site, saffron, 145.4f, 702, 349.3f, 41.8f);
        TakkaBanner.tag(page, 1622, 68);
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
    }

    @Override protected void onResume() { super.onResume(); front = true; if (!played) AdGate.ask(this, a -> { if (!a.takka) { finish(); return; } if (front && !played) { played = true; getWindow().getDecorView().post(() -> { if (front) move.play(); }); } }); }
    @Override protected void onPause() { front = false; played = true; move.stop(); super.onPause(); }

    /** the website's burst of small squares when the bells ring: one view, there only while they fly */
    private static final class Confetti extends View {
        private static final int[] COLOURS = {TakkaLogo.SAFFRON, 0xFF1F6F5C, TakkaBanner.MINT, TakkaLogo.INK};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float s; private float t;
        Confetti(Context c, float s) { super(c); this.s = s; setVisibility(GONE); }
        void at(float part) {
            boolean on = part > 0f && part < 1f;
            if (on != (getVisibility() == VISIBLE)) setVisibility(on ? VISIBLE : GONE);
            if (on) { t = part; invalidate(); }
        }
        @Override protected void onDraw(Canvas g) {
            float go = THROW.getInterpolation(t), seen = t < .08f ? THROW.getInterpolation(t / .08f) : t < .7f ? 1f : 1f - THROW.getInterpolation((t - .7f) / .3f);
            g.scale(s, s); g.translate(Dir.rtl() ? 810 : 1110, 480);
            for (int i = 0; i < 34; i++) {
                double a = i / 34.0 * 6.283; float r = (360 + i * 97 % 260) * go;
                p.setColor(COLOURS[i % 4]); p.setAlpha(Math.round(255 * seen));
                g.save(); g.translate((float) Math.cos(a) * r * 1.3f, (float) Math.sin(a) * r); g.rotate(i * 70 * go);
                g.drawRoundRect(-10, -10, 10, 10, 5, 5, p); g.restore();
            }
        }
    }
}
