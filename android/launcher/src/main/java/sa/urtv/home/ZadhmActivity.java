package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

import sa.urtv.home.phone.QrCode;

/**
 * Zadhm's page (docs/ADS.md), opened from its banner in «تلاوة» and from its line in the settings (the screensaver app, by READ_NOW_PLAYING): the logo, the
 * slogan, the phone's picture and the QR code, come calmly into their places once. The TV never opens the website. The X has the focus; it and Back close it.
 */
public class ZadhmActivity extends Activity {
    static final String URL = "https://zadhm.com";
    private AdKit.Box square; private String shown = "";
    /** the website's own code at once, ours when the screensaver app answers that the sums are on (docs/COUNTS.md) */
    private void code(String to) {
        if (to.equals(shown)) return;
        shown = to; square.removeAllViews();
        final QrCode q = QrCode.encode(to);
        square.put(AdKit.qr(this, q.size, q::dark, 0xFF14261C), 0, 0, 396, 396);
    }
    private boolean counted;   // one opening is one, and only when the page may be here
    private int asked;   // the newest question only: a slow answer from before the switch changes nothing
    private AdKit.Move move; private boolean played, front; private final Runnable begin = this::begin;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        setTitle(S.t("إعلان: زادهم، مكتبة باسم من تحب"));
        final int green = 0xFF1F4D33, ink = 0xFF14261C, line = 0xFFDCE6DF;
        final AdKit.Box page = new AdKit.Box(this);
        page.setBackgroundColor(0xFFFFFFFF);
        final float s = page.scale;
        final ImageView phone = new ImageView(this);
        phone.setImageResource(R.drawable.ad_zadhm_phone); phone.setScaleType(ImageView.ScaleType.FIT_XY);
        page.put(phone, 663, 60, 597, 1020);   // the picture has its soft shadow in it: 100 at the sides, 60 over and 120 under the phone
        final View logo = page.word(R.drawable.ad_zadhm_logo, 0, 110, 110, 112, 112), name = page.word(R.drawable.ad_zadhm_name, green, 251.2f, 131.7f, 140.2f, 57.5f);
        final View slogan = page.word(R.drawable.ad_zadhm_big, ink, 117.5f, 326.3f, 500.4f, 217);
        final View gold = page.put(new View(this), 112, 596, 220, 3);
        gold.setBackgroundColor(0xFFC59B47);
        gold.setPivotX(Dir.rtl() ? page.px(220) : 0);
        final View about = page.word(R.drawable.ad_zadhm_about, 0xFF53665B, 112.7f, 644.7f, 530.4f, 148.9f), facts = page.word(R.drawable.ad_zadhm_facts, 0, 112, 871.6f, 349.4f, 81.6f);
        final AdKit.Box code = page.card(new AdKit.Card(s, 0xFFF7FAF8, 28, 2, line, 0, 0), 1290, 200, 500, 700);
        square = code.card(new AdKit.Card(s, 0xFFFFFFFF, 18, 2, line, 0, 0), 52, 52, 396, 396);
        code.word(R.drawable.ad_zadhm_scan, ink, 83.2f, 481.9f, 332.6f, 44);
        code.card(new AdKit.Card(s, green, 10, 0, 0, 0, 0), 52, 574, 396, 82).word(R.drawable.ad_zadhm_site, 0xFFFFFFFF, 101.8f, 21.5f, 192.4f, 25);
        page.card(new AdKit.Card(s, 0, 8, 2, green, 0, 0), 1675, 76, 72.6f, 36).word(R.drawable.ad_zadhm_tag, green, 15, 7.5f, 42.3f, 18.5f);
        final PathInterpolator up = new PathInterpolator(.2f, .7f, .2f, 1f), draw = new PathInterpolator(.3f, 0f, .1f, 1f), slide = new PathInterpolator(.2f, .8f, .2f, 1f);
        move = new AdKit.Move(page, 1900, Ads.QUIET, ms -> {
            AdKit.rise(logo, AdKit.part(ms, 100, 900, up), 24 * s); AdKit.rise(name, AdKit.part(ms, 100, 900, up), 24 * s);
            AdKit.rise(slogan, AdKit.part(ms, 300, 900, up), 24 * s); AdKit.rise(about, AdKit.part(ms, 500, 900, up), 24 * s);
            AdKit.rise(facts, AdKit.part(ms, 700, 900, up), 24 * s); AdKit.rise(code, AdKit.part(ms, 700, 900, up), 24 * s);
            AdKit.rise(phone, AdKit.part(ms, 400, 1300, slide), 260 * s);
            gold.setScaleX(AdKit.part(ms, 500, 1400, draw));
        });
        setContentView(page);
        AdKit.close(page, new AdKit.Card(s, 0xFFE8F1EB, 14, 4, green, 0, 0, AdKit.Card.room(0)).ring(green), green, 4.8f, S.t("إغلاق"), v -> finish());
        move.hold();
        counted = b != null;
    }

    /** the family's settings are read (on a thread) at every return: closed at once when the page may not be here; it comes the first time only */
    @Override protected void onResume() {
        super.onResume();
        front = true;
        code(URL);
        final Context app = getApplicationContext(); final int mine = ++asked;
        Thread t = new Thread(() -> {
            final boolean may = Ads.zadhm(app);
            final String to = may ? Ads.link(app, URL) : URL;
            runOnUiThread(() -> {
                if (mine != asked || isFinishing() || isDestroyed()) return;
                if (!may) { finish(); return; }
                code(to);
                if (!counted) { counted = true; Ads.count(app, Ads.OPEN); }
                if (front && !played) { played = true; getWindow().getDecorView().post(begin); }
            });
        }, "ad-page");
        t.setDaemon(true); t.start();
    }
    private void begin() { if (front) move.play(); }
    @Override protected void onPause() { front = false; played = true; getWindow().getDecorView().removeCallbacks(begin); move.stop(); super.onPause(); }
}
