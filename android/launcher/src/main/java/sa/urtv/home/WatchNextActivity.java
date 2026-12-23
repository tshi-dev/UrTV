package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «كمّل المشاهدة»: the one question the row needs, Android's own «Allow» for the TV's Watch Next list (READ_TV_LISTINGS; the idea from
 * talkies, MIT: THIRD_PARTY_NOTICES.md). Opened by the screensaver's settings row when it is turned on; closes by itself when that is
 * allowed already, or once it is. Behind «قفل الإعدادات» like «ترتيب المفضلة». `am start -n sa.urtv.home/.WatchNextActivity`.
 */
public class WatchNextActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    private int GOLD, TEXT, DIM;   // from the glass look (glass(), before anything is drawn)
    private GlassStyle.Look look;
    private static final int ASK = 7;

    private View screen, allow;
    private boolean verified;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        Box page = Wide.box(this);   // the short question of picture 485: its icon, its words, its button beside them
        glass(page.page);   // the glass look: the home's photo, small and blurred once, under its veil
        page.lead(Wide.icon(this, look, R.drawable.ic_play, 64));
        page.title.setText(S.t("كمّل المشاهدة"));
        page.content.addView(Wide.text(this, S.t("تحت المفضلة: ما وقفته في نصه والحلقة الجاية، من تطبيقاتك. تحتاج الواجهة إذن قراءة هذه القائمة من التلفزيون مرة واحدة، ولا يُرسل شيء خارج التلفزيون."), 17, "Regular", DIM));
        allow = Wide.button(this, look, S.t("السماح"), v -> requestPermissions(new String[]{TvRows.PERMISSION, TvRows.EPG}, ASK));
        page.side().addView(allow, Wide.under(this, 0));
        setContentView(page.page);
        screen = page.page;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (TvRows.allowed(this)) { finish(); return; }   // allowed already: nothing to ask
        if (verified) { allow.requestFocus(); return; }
        String[] targets = ParentalPolicy.targets(ParentalPolicy.ARRANGE_SCREEN, null);
        if (!Parental.needsPin(this, targets)) { verified = true; allow.requestFocus(); return; }
        screen.setVisibility(View.INVISIBLE);
        Parental.guard(this, Parental.adhanFirst(this), "كمّل المشاهدة", targets, () -> {
            verified = true;
            screen.setVisibility(View.VISIBLE);
            allow.requestFocus();
        }, () -> finish());
    }

    @Override
    protected void onPause() {
        super.onPause();
        PinPrompt.dismiss(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        verified = false;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == ASK && TvRows.allowed(this)) finish();   // the home shows the row when it is back in front
    }

    /** The glass look on this page (GlassSource: the home's photo under its veil, or the look's solid colour), and this screen's colours from it. */
    private void glass(View page) {
        look = GlassSource.page(this, page);
        GOLD = look.accent; TEXT = look.text; DIM = look.sub;
    }
}
