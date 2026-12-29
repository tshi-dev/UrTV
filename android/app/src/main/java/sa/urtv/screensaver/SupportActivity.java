package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.Xfermode;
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
 * «ادعم UrTV» (docs/SUPPORT.md): one kind question and the code to pay on the phone; then the flame of the photo lights the place, «نوّرتنا», and the person's own code. Nothing is promised and
 * no extra is named: support is freely given (the owner, 27 Dec). It opens from its one quiet row in the settings,
 * and after every fifth finished game (askNow) until the person supports. While it is on the screen it asks the site whether the payment came; closed, nothing is asked. No price is written here: the phone's page says it.
 */
public class SupportActivity extends Activity {
    private static final int WHITE = 0xFFF7F4EE, INK = 0xFF16140F, SOFT = 0xCCFFFFFF, GOLD = 0xFFF7D894, GLASS = 0x33FFFFFF;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AdKit.Box page; private Typeface display, medium; private boolean front, asking, checking; private long since; private String number; private TextView note; private EditText typed;

    /** the supporter's own drawer: the code, the TV's name for this alone, the payment that is waited for */
    private static SharedPreferences kept(Context c) { return c.getApplicationContext().getSharedPreferences("support", Context.MODE_PRIVATE); }
    static String code(Context c) { return kept(c).getString("code", ""); }
    static boolean supporter(Context c) { return Support.on() && !code(c).isEmpty(); }
    /** our store's own line is not shown to somebody who supported; nobody is told so, it is no reason to pay */
    static boolean quiet(Context c) { return supporter(c); }
    /** a game was played to its end (GameActivity.play): counted on this TV alone, and only until the person supports */
    static void gameEnded(Context c) {
        if (!Support.on() || supporter(c)) return;
        long now = System.currentTimeMillis();
        kept(c).edit().putInt("games", Support.games(kept(c).getInt("games", 0), kept(c).getLong("gameAt", 0), now)).putLong("gameAt", now).apply();
    }
    /** true once after every five games: the games' page then opens the question. It counts as asked at once, so it never comes twice */
    static boolean askNow(Context c) {
        if (!Support.on() || supporter(c) || !Support.due(kept(c).getInt("games", 0))) return false;
        kept(c).edit().putInt("games", 0).apply();
        c.startActivity(new android.content.Intent(c, SupportActivity.class).putExtra("game", true));
        return true;
    }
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
        page.setBackground(PhotoGround.flame(this, "support", null));
        setContentView(page);
    }
    private View plain(int colour, float round) { View v = new View(this); v.setBackground(ground(colour, round)); return v; }
    private GradientDrawable ground(int colour, float round) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(round * page.scale); return g; }
    private TextView words(String s, float size, int colour, Typeface face, int gravity) {
        TextView v = new WordsText(this);
        v.setText(s); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * page.scale); v.setTextColor(colour); v.setTypeface(face); v.setGravity(gravity | Gravity.CENTER_VERTICAL); v.setIncludeFontPadding(false);
        return v;
    }
    /** one line, smaller until it fits: on two lines the English heading lost its last word */
    private TextView heading(String s, float size, int w) {
        TextView v = words(s, size, 0xFFFFFFFF, display, Gravity.START);
        v.setSingleLine(true);
        while (size > 60 && v.getPaint().measureText(s) > (w - 10) * page.scale) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, --size * page.scale);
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
        fresh(); typed = null; number = mine(this, "number"); since = System.currentTimeMillis();
        shade(0xB8070912);
        page.put(heading(S.t("عجبك UrTV؟"), 128, 990), 130, 318, 990, 176);
        page.put(words(S.t("هو مجاني لك كامل، وبيبقى كذا."), 42, 0xE0FFFFFF, medium, Gravity.START), 130, 500, 990, 68);
        page.put(words(S.t("ولو ودك تدعمه، حيّاك الله."), 42, 0xE0FFFFFF, medium, Gravity.START), 130, 568, 990, 68);
        TextView have = button(S.t("عندي كود"), this::type);
        final boolean game = getIntent().getBooleanExtra("game", false);
        TextView on = game ? button(S.t("كمّل اللعب"), this::finish) : null;   // after a game: OK or Back, and the person plays on
        if (game) page.put(on, 130, 690, 300, 84);
        page.put(have, game ? 450 : 130, 690, 300, 84);
        page.put(plain(0xFFFFFFFF, 44), 1310, 270, 460, 504);
        final QrCode q = QrCode.encode(Support.link(number));
        page.put(AdKit.qr(this, q.size, q::dark, INK), 1340, 300, 400, 400);
        note = page.put(words(S.t("صوّره بجوالك"), 29, INK, medium, Gravity.CENTER), 1330, 706, 420, 52);
        (game ? on : have).requestFocus();
        if (front) again();
    }

    private void type() {
        if (typed != null) { typed.requestFocus(); keyboard(true); return; }
        final EditText in = typed = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); in.setImeOptions(EditorInfo.IME_ACTION_DONE); in.setSingleLine(true);
        in.setHint("XXXX-XXXX"); in.setTextSize(TypedValue.COMPLEX_UNIT_PX, 40 * page.scale); in.setTextColor(INK); in.setHintTextColor(0x8016140F); in.setTypeface(medium); in.setGravity(Gravity.CENTER); in.setBackground(ground(WHITE, 28)); in.setPadding(0, 0, 0, 0); in.setIncludeFontPadding(false);   // the theme's own padding cut the letters in half
        in.setTextDirection(View.TEXT_DIRECTION_LTR);
        in.setOnEditorActionListener((v, a, e) -> { if (e != null && e.getAction() != android.view.KeyEvent.ACTION_DOWN) return true; keyboard(false); String c = Support.clean(in.getText().toString()); if (c.isEmpty()) say(S.t("الكود ثمانية حروف وأرقام")); else ask(c); return true; });
        page.put(in, 130, 790, 480, 84); in.requestFocus();
        keyboard(true);
    }
    private void keyboard(boolean on) {
        android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (on) m.showSoftInput(typed, 0); else m.hideSoftInputFromWindow(typed.getWindowToken(), 0);
    }
    private void say(String s) { if (note != null) note.setText(s); }

    private void thanks() {
        h.removeCallbacks(tick); if (typed != null) { keyboard(false); typed = null; } fresh(); note = null;
        final View light = page.put(new Light(this), 0, 0, 1920, 1080);
        shade(0x4D070912);
        page.put(heading(S.t("نوّرتنا"), 170, 990), 130, 290, 990, 232);
        page.put(words(S.t("شكرًا من القلب."), 42, 0xE0FFFFFF, medium, Gravity.START), 130, 522, 800, 68);
        TextView done = button(S.t("تم"), this::finish);
        page.put(done, 130, 640, 260, 84);
        page.put(plain(0x8C0A0806, 32), 1338, 800, 432, 160);
        page.put(words(S.t("كودك، خله عندك"), 28, 0xD0FFFFFF, medium, Gravity.CENTER), 1348, 816, 412, 48);
        TextView c = words(code(this), 54, GOLD, display, Gravity.CENTER); c.setTextDirection(View.TEXT_DIRECTION_LTR); page.put(c, 1348, 864, 412, 80);
        done.requestFocus();
        if (Motion.move(this) > 0) { light.setAlpha(0f); light.animate().alpha(1f).setStartDelay(300).setDuration(1800).setInterpolator(Motion.ease()).start(); }
    }
    /** dark behind the words, gone toward the photo's flame */
    private void shade(int colour) {
        View v = new View(this);
        v.setBackground(new GradientDrawable(Dir.rtl() ? GradientDrawable.Orientation.RIGHT_LEFT : GradientDrawable.Orientation.LEFT_RIGHT, new int[] {colour, colour & 0xFFFFFF, 0}));
        page.put(v, 0, 0, 1920, 1080);
    }
    /** the light around the flame, where it stands in the photo (it is never turned: the photo is the same in both languages) */
    private static final class Light extends View {
        private static final float AT_X = 997f / 1920f, AT_Y = 803f / 1080f;
        private final Paint near = new Paint(Paint.DITHER_FLAG), far = new Paint(Paint.DITHER_FLAG);
        Light(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w <= 0 || h <= 0) return;
            float x = w * AT_X, y = h * AT_Y;
            near.setShader(new RadialGradient(x, y, w * .16f, new int[] {0xF2FFE8B4, 0x9EFFCE82, 0x4DFFB45A, 0x1AFFA046, 0x00FFA046}, new float[] {0, .12f, .32f, .62f, 1}, Shader.TileMode.CLAMP));
            far.setShader(new RadialGradient(x, y, w * .47f, new int[] {0x5CFFA03C, 0x2EEB822D, 0x0FDC6E23, 0x00DC6E23}, new float[] {0, .35f, .7f, 1}, Shader.TileMode.CLAMP));
            Xfermode screen = new PorterDuffXfermode(PorterDuff.Mode.SCREEN); near.setXfermode(screen); far.setXfermode(screen);
        }
        @Override protected void onDraw(Canvas c) { c.drawPaint(far); c.drawPaint(near); }
    }

    // ---- has the payment come? asked only while this page is seen

    private final Runnable tick = this::again;
    private void again() { h.removeCallbacks(tick); if (!front || !code(this).isEmpty() || System.currentTimeMillis() - since > Support.ASK_FOR_MS) return; if (!asking) ask(null); h.postDelayed(tick, Support.ASK_MS); }
    /** one question at a time: a second would take a second of the code's places */
    private void ask(final String typed) {
        if (typed != null) { if (checking) return; checking = true; } else { if (checking) return; asking = true; }
        final String tv = mine(this, "tv"); final java.util.Map<String, String> says = Support.ask(typed == null ? number : null, typed, tv);
        Thread t = new Thread(() -> {
            String a = null;
            try { Net.Reply r = Net.get(Support.claim(), says, 5000, 8000, 4096); if (r.status == 200) a = r.text(); } catch (java.io.IOException | RuntimeException e) { /* asked again */ }
            final String got = a, code = Support.paid(a, tv, Support.KEY);
            runOnUiThread(() -> {
                if (typed == null) asking = false; else checking = false;
                if (isFinishing() || isDestroyed() || !code(this).isEmpty()) return;
                if (code != null) { kept(this).edit().putString("code", code).remove("number").apply(); thanks(); }
                else if (typed != null) { String w = Support.why(got); say("full".equals(w) ? S.t("الكود مستخدم على ٣ تلفزيونات") : "code".equals(w) ? S.t("الكود غير صحيح") : S.t("ما قدرنا نتأكد، جرّب بعد شوي")); }
            });
        }, "support");
        t.setDaemon(true); t.start();
    }
    @Override protected void onResume() { super.onResume(); front = true; since = System.currentTimeMillis();
        AdGate.ask(this, a -> { if (!a.takka) finish(); else if (number != null) again(); });   // kids mode or the family lock: this page is not for now
    }
    @Override protected void onPause() { front = false; h.removeCallbacks(tick); super.onPause(); }
}
