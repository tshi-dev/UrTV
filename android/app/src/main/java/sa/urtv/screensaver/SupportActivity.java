package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

/**
 * «ادعم UrTV» (docs/SUPPORT.md): what a supporter gets and the code to pay on the phone; then the thanks and the supporter's own code. It opens from its one quiet row in the settings
 * and never by itself. While it is on the screen it asks the site whether the payment came; closed, nothing is asked. No price is written here: the phone's page says it.
 */
public class SupportActivity extends Activity {
    private static final int WHITE = 0xFFF7F4EE, INK = 0xFF16140F, SOFT = 0xCCFFFFFF, GOLD = 0xFFE9C46A, GLASS = 0x33FFFFFF;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AdKit.Box page; private Typeface display, medium; private boolean front, asking; private long since; private String number; private TextView note;

    /** the supporter's own drawer: the code, the TV's name for this alone, the payment that is waited for */
    private static SharedPreferences kept(Context c) { return c.getApplicationContext().getSharedPreferences("support", Context.MODE_PRIVATE); }
    static String code(Context c) { return kept(c).getString("code", ""); }
    static boolean supporter(Context c) { return Support.on() && !code(c).isEmpty(); }
    /** a supporter who turned our store's line off */
    static boolean quiet(Context c) { return supporter(c) && kept(c).getBoolean("quiet", true); }
    private static String mine(Context c, String key) {
        String v = kept(c).getString(key, "");
        if (v.isEmpty()) { v = Support.random(); kept(c).edit().putString(key, v).apply(); }
        return v;
    }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(S.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Support.on()) { finish(); return; }
        getWindow().setWindowAnimations(0);
        setTitle(S.t("ادعم UrTV"));
        try { display = Typeface.createFromAsset(getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); medium = Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Medium.otf"); }
        catch (RuntimeException e) { display = Typeface.DEFAULT_BOLD; medium = Typeface.DEFAULT; }
        if (code(this).isEmpty()) offer(); else thanks();
    }

    private void fresh() {
        page = new AdKit.Box(this);
        page.setBackground(PhotoGround.dusk(this, "support", null));
        page.put(plain(0x73060C14, 0), 0, 0, 1920, 1080);
        setContentView(page);
    }
    private View plain(int colour, float round) { View v = new View(this); v.setBackground(ground(colour, round)); return v; }
    private GradientDrawable ground(int colour, float round) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(round * page.scale); return g; }
    private TextView words(String s, float size, int colour, Typeface face, int gravity) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * page.scale); v.setTextColor(colour); v.setTypeface(face); v.setGravity(gravity | Gravity.CENTER_VERTICAL); v.setIncludeFontPadding(false);
        return v;
    }
    /** glass, and the whole block soft white with dark words under the focus */
    private TextView button(String s, Runnable go) {
        TextView v = words(s, 36, WHITE, medium, Gravity.CENTER);
        v.setFocusable(true); v.setClickable(true); v.setBackground(ground(GLASS, 28));
        v.setOnFocusChangeListener((w, on) -> { v.setBackground(ground(on ? WHITE : GLASS, 28)); v.setTextColor(on ? INK : WHITE); });
        v.setOnClickListener(w -> go.run());
        return v;
    }

    private void offer() {
        fresh(); number = mine(this, "number"); since = System.currentTimeMillis();
        page.put(words(S.t("ادعم UrTV"), 84, 0xFFFFFFFF, display, Gravity.START), 120, 90, 930, 120);
        page.put(words(S.t("التطبيق مجاني ويبقى مجاني. دعمك يساعدنا نطوره."), 36, SOFT, medium, Gravity.START), 120, 212, 1000, 60);
        String[][] all = {{S.t("علامة داعم ذهبية"), S.t("تطلع في الإعدادات")}, {S.t("شكل خاص بالداعمين"), S.t("شاشة رئيسية وساعة بتصميم ثاني")},
            {S.t("صور من السعودية"), S.t("العلا وعسير والبحر الأحمر والربع الخالي")}, {S.t("بدون إعلان متجرنا"), S.t("ترجّعه متى ما بغيت من صفحة الداعم")}};
        for (int i = 0; i < all.length; i++) {
            int y = 310 + i * 142;
            page.put(plain(GLASS, 28), 120, y, 930, 126);
            page.put(words(all[i][0], 36, 0xFFFFFFFF, medium, Gravity.START), 156, y + 12, 860, 56);
            page.put(words(all[i][1], 28, SOFT, medium, Gravity.START), 156, y + 66, 860, 44);
        }
        TextView have = button(S.t("عندي كود داعم"), this::type);
        page.put(have, 120, 910, 420, 84);
        page.put(plain(0xFFFFFFFF, 44), 1210, 150, 560, 720);
        final QrCode q = QrCode.encode(Support.link(number));
        page.put(AdKit.qr(this, q.size, q::dark, INK), 1250, 180, 480, 480);
        page.put(words(S.t("صوّر الكود بجوالك"), 46, INK, display, Gravity.CENTER), 1230, 668, 520, 70);
        note = page.put(words(S.t("الدفع من جوالك، وهنا يطلع لك الشكر"), 29, 0xBF16140F, medium, Gravity.CENTER), 1230, 738, 520, 48);
        page.put(words(S.t("تطبيق من زادهم"), 29, 0xBF16140F, medium, Gravity.CENTER), 1230, 788, 520, 48);
        have.requestFocus();
        if (front) again();
    }

    private void type() {
        final EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); in.setImeOptions(EditorInfo.IME_ACTION_DONE); in.setSingleLine(true);
        in.setHint("XXXX-XXXX"); in.setTextSize(TypedValue.COMPLEX_UNIT_PX, 40 * page.scale); in.setTextColor(INK); in.setHintTextColor(0x8016140F); in.setTypeface(medium); in.setGravity(Gravity.CENTER); in.setBackground(ground(WHITE, 28));
        in.setTextDirection(View.TEXT_DIRECTION_LTR);
        in.setOnEditorActionListener((v, a, e) -> { String c = Support.clean(in.getText().toString()); if (c.isEmpty()) say(S.t("الكود ثمانية حروف وأرقام")); else ask(c); return true; });
        page.put(in, 570, 910, 480, 84); in.requestFocus();
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(in, 0);
    }
    private void say(String s) { if (note != null) note.setText(s); }

    private void thanks() {
        h.removeCallbacks(tick); fresh(); note = null;
        TextView star = words("★", 84, INK, display, Gravity.CENTER); star.setBackground(ground(GOLD, 75)); page.put(star, 885, 90, 150, 150);
        page.put(words(S.t("شكرًا لدعمك"), 84, 0xFFFFFFFF, display, Gravity.CENTER), 360, 262, 1200, 120);
        page.put(words(S.t("مزاياك جاهزة على هذا التلفزيون"), 36, SOFT, medium, Gravity.CENTER), 360, 384, 1200, 60);
        page.put(plain(GLASS, 28), 510, 480, 900, 250);
        page.put(words(S.t("كود الداعم، احفظه لو غيّرت التلفزيون"), 28, SOFT, medium, Gravity.CENTER), 540, 504, 840, 48);
        TextView c = words(code(this), 76, GOLD, display, Gravity.CENTER); c.setTextDirection(View.TEXT_DIRECTION_LTR); page.put(c, 540, 556, 840, 104);
        page.put(words(S.t("يشتغل على ٣ تلفزيونات"), 28, SOFT, medium, Gravity.CENTER), 540, 664, 840, 48);
        TextView done = button(S.t("تم"), this::finish), ad = button(line(), () -> { });
        ad.setOnClickListener(v -> { kept(this).edit().putBoolean("quiet", !quiet(this)).apply(); ad.setText(line()); });
        page.put(done, 510, 780, 280, 84); page.put(ad, 820, 780, 590, 84);
        done.requestFocus();
    }
    private String line() { return quiet(this) ? S.t("إعلان متجرنا: مخفي") : S.t("إعلان متجرنا: ظاهر"); }

    // ---- has the payment come? asked only while this page is seen

    private final Runnable tick = this::again;
    private void again() { h.removeCallbacks(tick); if (!front || !code(this).isEmpty() || System.currentTimeMillis() - since > Support.ASK_FOR_MS) return; if (!asking) ask(null); h.postDelayed(tick, Support.ASK_MS); }
    private void ask(final String typed) {
        if (typed == null) asking = true;
        final String tv = mine(this, "tv"), url = Support.ask(typed == null ? number : null, typed, tv);
        Thread t = new Thread(() -> {
            String a = null;
            try { Net.Reply r = Net.get(url, null, 5000, 8000, 4096); if (r.status == 200) a = r.text(); } catch (java.io.IOException | RuntimeException e) { /* asked again */ }
            final String got = a, code = Support.paid(a, tv, Support.KEY);
            runOnUiThread(() -> {
                if (typed == null) asking = false;
                if (isFinishing() || isDestroyed()) return;
                if (code != null) { kept(this).edit().putString("code", code).remove("number").apply(); thanks(); }
                else if (typed != null) { String w = Support.why(got); say("full".equals(w) ? S.t("الكود مستخدم على ٣ تلفزيونات") : "code".equals(w) ? S.t("الكود غير صحيح") : S.t("ما قدرنا نتأكد، جرّب بعد شوي")); }
            });
        }, "support");
        t.setDaemon(true); t.start();
    }
    @Override protected void onResume() { super.onResume(); front = true; since = System.currentTimeMillis(); if (number != null) again(); }
    @Override protected void onPause() { front = false; h.removeCallbacks(tick); super.onPause(); }
}
