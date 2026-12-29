package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * «أرقام البيت» (docs/GAMES-NUMBERS.md; the look the owner approved on 28 Dec 2026): «أنا», one person on the dune with the share of right answers, and «البيت», the three who won most evenings on their
 * blocks. The two names on top change the page as the focus reaches them. Here a person is renamed, gets another character, is joined with a double, starts from zero or goes; none of that with
 * kids mode or the family lock on. It is also the page of the one offer. Everything it shows is on this TV and stays there.
 */
public class NumbersActivity extends Activity {
    private static final int WHITE = 0xFFF7F4EE, INK = GameLook.WORD, SOFT = 0xE6FFFFFF, GOLD = 0xFFF7D894, GLASS = 0x33FFFFFF, CHOSEN = 0x66FFFFFF, CARD = 0xA80D0B10;
    private static final int ME = 0, HOME = 1;
    private AdKit.Box page, body; private Typeface display, medium; private GameArt art; private boolean latin, full, locked = true, offer; private int tab = -1; private TextView[] tabs;
    /** the sun behind the rocks of NEOM (docs/PHOTO-CREDITS.md) */
    private static final String SUN = "numbers/RlktmDy3Ec.jpg";
    private static final int[] SUN_COLORS = {0xFF99663C, 0xFFA57042, 0xFF8A5F3D, 0xFF765137, 0xFF603E2A, 0xFF482E21, 0xFF452B1B, 0xFF402B1A, 0xFF1B1916}, SUN_SHADE = {0x6B070912, 0x4D070912, 0x33070912};
    private PhotoGround evening() { return new PhotoGround(this, SUN, SUN_COLORS, SUN_SHADE, 0.5f, "numbers", null); }
    private String who = ""; private Runnable back; private EditText typed;
    private final ExecutorService painter = Executors.newSingleThreadExecutor(); private volatile int drawn;

    static void open(Context c) { c.startActivity(new Intent(c, NumbersActivity.class)); }
    /** the one question, after a game on the games' page; true when it opened. It counts as asked at once, so it never comes twice. */
    static boolean askNow(Context c) {
        if (HomeStore.chosen(c) || GuestsMask.on(c) || HomeStore.asked(c) || !HomeStore.played(c)) return false;
        HomeStore.setAsked(c); c.startActivity(new Intent(c, NumbersActivity.class).putExtra("offer", true)); return true;
    }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(S.wrap(base)); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (GuestsMask.on(this)) { finish(); return; }   // the family's names (GuestsRule)
        getWindow().setWindowAnimations(0); setTitle(S.t("أرقام البيت"));
        try { display = Typeface.createFromAsset(getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); medium = Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Medium.otf"); }
        catch (RuntimeException e) { display = Typeface.DEFAULT_BOLD; medium = Typeface.DEFAULT; }
        latin = DigitsText.isLatin(new Prefs(this).digits()); full = !GamePrefs.simple(this); art = new GameArt(this, display, Prefs.lowRam(this));
        HomePeople.Person p = HomeStore.read(this, h -> h.slot(0) != null ? h.slot(0) : h.isEmpty() ? null : h.all().get(0)); if (p != null) who = p.id;
        offer = getIntent().getBooleanExtra("offer", false); if (offer) offer(); else pages(ME);
    }
    @Override protected void onResume() {
        super.onResume();
        if (GuestsMask.on(this)) { finish(); return; }   // the family's names (GuestsRule)
        InternalReceivers.register(this, maskChanged, new android.content.IntentFilter(Prefs.CHANGED));
        AdGate.ask(this, a -> { if (offer && !a.free) { finish(); return; } if (locked == !a.free) return; locked = !a.free; if (tabs != null) show(tab); else if (locked && !offer) pages(ME); });
    }
    private final android.content.BroadcastReceiver maskChanged = new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (GuestsMask.on(c)) finish(); } };
    @Override protected void onPause() { super.onPause(); try { unregisterReceiver(maskChanged); } catch (IllegalArgumentException never) { /* it closed before it was registered */ } }
    @Override protected void onDestroy() { drawn = -1; painter.shutdownNow(); super.onDestroy(); if (art != null) art.close(); }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k == KeyEvent.KEYCODE_BACK && back != null) { Runnable r = back; back = null; r.run(); return true; }
        return super.onKeyDown(k, e);
    }

    // ---- what every page here is made of

    private String num(int n) { return DigitsText.convert(String.valueOf(n), latin); }
    private String percent(int n) { return latin ? n + "%" : num(n) + "٪"; }
    private void fresh(PhotoGround ground) { drawn++; tabs = null; typed = null; back = null; page = new AdKit.Box(this); page.setBackground(ground); setContentView(page); body = page; }
    private GradientDrawable ground(int colour, float round) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(round * page.scale); return g; }
    private TextView words(String s, float size, int colour, Typeface face, int gravity) {
        TextView v = new WordsText(this);
        v.setText(s); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * page.scale); v.setTextColor(colour); v.setTypeface(face); v.setGravity(gravity | Gravity.CENTER_VERTICAL); v.setIncludeFontPadding(false); v.setTextDirection(Dir.text());
        return v;
    }
    /** one line in `w`, smaller until it fits */
    private TextView line(String s, float size, float least, int colour, Typeface face, int gravity, float w) {
        TextView v = words(s, size, colour, face, gravity); v.setSingleLine(true); v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        while (size > least && v.getPaint().measureText(s) > (w - 8) * page.scale) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, --size * page.scale);
        return v;
    }
    /** glass, and the whole block soft white with dark words under the focus */
    private TextView button(String s, float w, Runnable go) {
        TextView v = line(s, 36, 24, WHITE, medium, Gravity.CENTER, w - 40);
        v.setFocusable(true); v.setClickable(true); v.setBackground(ground(GLASS, 28));
        v.setOnFocusChangeListener((x, on) -> { v.setBackground(ground(on ? WHITE : GLASS, 28)); v.setTextColor(on ? INK : WHITE); });
        v.setOnClickListener(x -> go.run());
        return plain(v);
    }
    /** a view has no size yet when its page is made, and then takes no focus: asked again after the first layout */
    private static void focus(View v) { if (!v.requestFocus()) v.post(v::requestFocus); }
    /** the focus is our own block: Android's light over it goes */
    private static <V extends View> V plain(V v) { if (android.os.Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false); return v; }
    /** a button as wide as its word */
    private float wide(String s) { android.text.TextPaint p = new android.text.TextPaint(); p.setTypeface(medium); p.setTextSize(36); return Math.max(150, p.measureText(s) + 92); }
    /** a number with its word: «لعبة وحدة»، «لعبتين»، «٥ ألعاب»، «٤٨ لعبة» */
    private String count(int n, String one, String two, String few, String many) { int k = n % 100; return n == 1 ? one : n == 2 ? two : String.format(java.util.Locale.ROOT, k >= 3 && k <= 10 ? few : many, num(n)); }
    private void face(AdKit.Box in, String look, char mood, float w, float x, float y) {
        if (!full) return;
        ImageView v = new ImageView(this); v.setScaleType(ImageView.ScaleType.FIT_CENTER); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); in.put(v, x, y, w, w);
        final int l = GamePeople.look(GamePeople.index(look), GamePeople.tone(look)), mine = drawn, px = Math.round(w * page.scale);
        try { painter.execute(() -> { if (mine != drawn) return; art.read(); Bitmap b = art.person(l, mood, px); runOnUiThread(() -> { if (mine == drawn && b != null && !b.isRecycled()) v.setImageBitmap(b); }); }); }
        catch (RejectedExecutionException closed) { /* the page is gone */ }
    }
    private void card(int i, String big, String small) {
        float w = 546, x = 110 + i * 577; View g = new View(this); g.setBackground(ground(CARD, 36)); body.put(g, x, 840, w, 176);
        body.put(line(big, 62, 36, 0xFFFFFFFF, display, Gravity.START, w - 72), x + 36, 838, w - 72, 128);
        body.put(line(small, 29, 22, 0xD9FFFFFF, medium, Gravity.START, w - 72), x + 36, 946, w - 72, 46);
    }

    // ---- the offer, once

    private void offer() {
        fresh(evening());
        body.put(line(S.t("نحسب أرقام البيت؟"), 118, 60, 0xFFFFFFFF, display, Gravity.START, 1500), 130, 255, 1500, 240);
        body.put(line(S.t("كل واحد باسمه: كم جاوب صح، وكم مرة فاز."), 44, 28, SOFT, medium, Gravity.START, 1500), 130, 480, 1500, 70);
        body.put(line(S.t("تبقى في هالتلفزيون، ما تطلع منه."), 44, 28, SOFT, medium, Gravity.START, 1500), 130, 550, 1500, 70);
        String yes = S.t("إيه، احسبها"), no = S.t("لا، شكرًا"); float w = wide(yes);
        TextView y = button(yes, w, () -> { offer = false; HomeStore.setOn(this, true); HomePeople.Person p = HomeStore.read(this, h -> h.slot(0)); if (p != null) who = p.id; pages(HOME); });
        body.put(y, 130, 680, w, 84); body.put(button(no, wide(no), this::finish), 130 + w + 20, 680, wide(no), 84);
        body.put(line(S.t("تلقاها بعدين في الإعدادات، العائلة والجوال."), 30, 24, 0xCCFFFFFF, medium, Gravity.START, 1500), 130, 800, 1500, 52);
        focus(y);
    }

    // ---- the two pages

    private void pages(int first) {
        fresh(first == HOME ? evening() : PhotoGround.flame(this, "numbers", null)); tab = first;
        body = page.put(new AdKit.Box(this), 0, 0, 1920, 1080); String[] say = {S.t("أنا"), S.t("البيت")}; tabs = new TextView[2]; float x = 110;
        for (int i = 0; i < 2; i++) {
            final int k = i; float w = Math.max(102, wide(say[i]) - 20); TextView v = tabs[i] = words(say[i], 32, WHITE, medium, Gravity.CENTER); v.setFocusable(true); v.setClickable(true);
            v.setOnFocusChangeListener((z, on) -> { if (on) turn(k); else paint(); });
            v.setOnClickListener(z -> { v.requestFocus(); turn(k); });   // a finger or a mouse gives no focus
            page.put(plain(v), x, 64, w, 76); x += w + 14;
        }
        show(first); focus(tabs[first]);
    }
    private void turn(int k) { if (tab == k) { paint(); return; } tab = k; page.setBackground(k == HOME ? evening() : PhotoGround.flame(this, "numbers", null)); show(k); }
    private void paint() { if (tabs != null) for (int i = 0; i < 2 && tabs[i] != null; i++) { boolean on = tabs[i].isFocused(); tabs[i].setBackground(ground(on ? WHITE : i == tab ? CHOSEN : 0x26FFFFFF, 26)); tabs[i].setTextColor(on ? INK : WHITE); } }
    private void show(int k) { drawn++; body.removeAllViews(); if (k == HOME) home(); else me(); paint(); }

    private void me() {
        final HomePeople.Person p = HomeStore.read(this, h -> h.byId(who) != null ? h.byId(who) : h.isEmpty() ? null : h.all().get(0));
        if (p == null) {
            body.put(new Dune(this, false, 0, page.scale), 0, 0, 1920, 1080);
            body.put(line(S.t("مين في البيت؟"), 118, 60, 0xFFFFFFFF, display, Gravity.START, 1300), 110, 170, 1300, 240);
            TextView why = line(S.t("كل واحد يختار اسمه قبل اللعبة، وأرقامه تطلع هنا."), 44, 28, SOFT, medium, Gravity.START, 1500);
            int in = Math.round(24 * page.scale); why.setPadding(in, 0, in, 0); body.put(why, 110 - 24, 380, 1500 + 48, 70);   // R-1520: room for the first letter's arm, the words in the same place
            if (!locked) { String s = S.t("شخص جديد"); body.put(button(s, wide(s), () -> name(null)), 110, 490, wide(s), 84); }
            return;
        }
        who = p.id; int left = p.left(), at = left > 0 ? 0 : p.percent(); float x0 = Dune.x(at), y0 = Dune.y(x0), sink = 14 + Math.abs(Dune.y(x0 - 66) - y0);
        body.put(new Dune(this, true, at, page.scale), 0, 0, 1920, 1080);
        face(body, p.look, left == 0 && at >= 70 ? GamePeople.WON : GamePeople.CALM, 170, 1920 - x0 - 85, y0 + sink - 162); View d = body.put(new Dune(this, false, at, page.scale), 0, 0, 1920, 1080);   // the hill in front: the person stands behind its edge
        if (left > 0) {
            body.put(line(S.t("باقي %s", num(left)), 170, 90, 0xFFFFFFFF, display, Gravity.START, 1000), 110, 87, 1000, 340);
            body.put(line(left == 1 ? S.t("جواب واحد وتطلع النسبة") : HomePeople.many(left) ? S.t("جواب وتطلع النسبة") : S.t("أجوبة وتطلع النسبة"), 44, 28, SOFT, medium, Gravity.START, 900), 110, 412, 900, 70);
        } else {
            body.put(line(percent(at), 210, 120, 0xFFFFFFFF, display, Gravity.START, 900), 110, 164, 900, 240);
            body.put(line(S.t("من إجاباتك صح"), 44, 28, SOFT, medium, Gravity.START, 900), 110, 412, 900, 70);
        }
        body.put(line(p.name, 74, 44, GOLD, display, Gravity.END, 900), 910, 126, 900, 160);
        float x = 110; if (HomeStore.read(this, h -> h.all().size()) > 1) { String s = S.t("شخص ثاني"); body.put(button(s, wide(s), () -> people(S.t("مين؟"), null, q -> { who = q.id; pages(ME); })), x, 520, wide(s), 84); x += wide(s) + 18; }
        if (!locked) { String s = S.t("تعديل"); body.put(button(s, wide(s), this::edit), x, 520, wide(s), 84); }
        int won = p.won(), played = p.played();
        card(0, played == 0 ? S.t("ولا لعبة") : count(played, S.t("لعبة وحدة"), S.t("لعبتين"), S.t("%s ألعاب"), S.t("%s لعبة")), played == 0 ? S.t("للحين") : won == 0 ? S.t("لعبتها لين النهاية") : count(won, S.t("فزت في وحدة منها"), S.t("فزت في ثنتين منها"), S.t("فزت في %s منها"), S.t("فزت في %s منها")));
        card(1, p.longest == 0 ? S.t("ما بدت بعد") : S.t("%s ورا بعض", num(p.longest)), S.t("أطول سلسلة إجابات صح"));
        String best = p.strongest(); card(2, best == null ? S.t("ما بان بعد") : subject(best), S.t("أقوى شي عندك"));
        d.setContentDescription(p.name);
    }

    private void home() {
        HomeStore.read(this, h -> { home(h); return null; });
    }
    private void home(HomePeople h) {
        List<HomePeople.Person> top = new ArrayList<>(); for (HomePeople.Person p : h.ranked()) if (h.evenings(p) > 0 && top.size() < 3) top.add(p);
        HomePeople.Person c = h.champion(); int all = h.evenings();
        String head, sub;
        if (c != null) {
            int g = GamePeople.gender(c.look), n = h.evenings(c); head = g == 2 ? S.t("%s بطلة البيت", c.name) : g == 1 ? S.t("%s بطل البيت", c.name) : S.t("الصدارة عند %s", c.name);
            String of = count(all, S.t("سهرة لعب وحدة"), S.t("سهرتين لعب"), S.t("%s سهرات لعب"), S.t("%s سهرة لعب"));
            sub = n == 1 ? S.t("أول فوز من %s", of) : n == 2 ? S.t("فوزين من %s", of) : g == 2 ? S.t("فازت %s من %s", times(n), of) : g == 1 ? S.t("فاز %s من %s", times(n), of) : S.t("الفوز %s من %s", times(n), of);
            if (n == 1 && all > 1) sub = S.t("فوز واحد من %s", of);
        } else if (!top.isEmpty()) { head = S.t("تعادل في الصدارة"); sub = S.t("السهرة الجاية تحسمها"); }
        else { head = S.t("مين بطل البيت؟"); sub = S.t("العبوا مع بعض، والفايز يطلع هنا"); }
        body.put(line(head, 118, 60, 0xFFFFFFFF, display, Gravity.START, top.isEmpty() ? 1600 : 770), 110, 175, top.isEmpty() ? 1600 : 770, 240);
        body.put(line(sub, 44, 28, SOFT, medium, Gravity.START, top.isEmpty() ? 1600 : 770), 110, 376, top.isEmpty() ? 1600 : 770, 70);
        float[] x = {1210, 1500, 920}, tall = {440, 250, 190};
        for (int i = 0; i < top.size(); i++) {
            HomePeople.Person p = top.get(i); int wins = h.evenings(p), rank = 0; while (h.evenings(top.get(rank)) > wins) rank++; float t = tall[rank], y = 822 - t;
            if (rank == 0) { View glow = new View(this); GradientDrawable g = new GradientDrawable(); g.setGradientType(GradientDrawable.RADIAL_GRADIENT); g.setGradientRadius(290 * page.scale); g.setColors(new int[] {0x8CFFCE82, 0x29FFB45A, 0x00FFB45A}); glow.setBackground(g); body.put(glow, x[i] - 165, y - 300, 600, 600); }
            View block = new View(this); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, rank == 0 ? new int[] {0xFFF2C073, 0xFFA8693A} : new int[] {0xFFB98254, 0xFF5D3A28}); float r = 44 * page.scale; g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0}); block.setBackground(g);
            body.put(block, x[i], y, 270, t); face(body, p.look, GamePeople.WON, 160, x[i] + 55, y - 88);
            body.put(line(p.name, 38, 26, 0xFFFFFFFF, medium, Gravity.CENTER, 290), x[i] - 10, y - (full ? 146 : 66), 290, 56);
            body.put(line(num(wins), 64, 40, rank == 0 ? 0xFF2A1A10 : 0xFFFFFFFF, display, Gravity.CENTER, 250), x[i] + 10, y + 84, 250, 84);
        }
        card(0, all == 0 ? S.t("ولا سهرة بعد") : count(all, S.t("سهرة وحدة"), S.t("سهرتين"), S.t("%s سهرات"), S.t("%s سهرة")), S.t("لعبتوا مع بعض"));
        int left = Math.max(0, HomePeople.ENOUGH - h.asked()); card(1, left > 0 ? S.t("باقي %s", num(left)) : S.t("%s صح", percent(h.percent())), left > 0 ? HomePeople.many(left) ? S.t("جواب وتطلع نسبة البيت") : S.t("أجوبة وتطلع نسبة البيت") : S.t("إجابات البيت كله"));
        String g = h.gathers(); card(2, g == null ? S.t("ما بانت بعد") : game(g), S.t("أكثر لعبة تجمعكم"));
    }

    private String times(int n) { return count(n, "", "", S.t("%s مرات"), S.t("%s مرة")); }
    private static final String[][] SUBJECTS = {{"geography", S.n("الجغرافيا")}, {"science", S.n("العلوم")}, {"islamic", S.n("الإسلاميات")}, {"maths-logic", S.n("الرياضيات والمنطق")}, {"animals", S.n("الحيوانات")}, {"saudi-gulf", S.n("السعودية والخليج")}, {"history", S.n("معلومات تاريخية")}, {"food", S.n("الأكل")}, {"sports", S.n("الرياضة")}, {"language", S.n("اللغة العربية")}};
    private String subject(String key) {
        String k = key.substring(2); if (key.startsWith("g:")) return game(k);
        for (String[] s : SUBJECTS) if (s[0].equals(k)) return S.tv(s[1]);
        return game("quiz");   // a subject a newer bank brought: the game it was asked in
    }
    private String game(String id) {
        for (GameRegistry.Game g : GameRegistry.ALL) if (g.id.equals(id)) return S.tv(g.name);
        GameDef.Def d = GameReleaseStore.def(id.startsWith("e:") ? id.substring(2) : id); return d == null ? S.t("لعبة ثانية") : d.name.get(S.en());
    }

    /** the dune of the approved picture: the person stands on its slope, the more right answers the higher; `light`: the glow behind them, else the hill. Drawn for a page that is read from the right; the other way round in English. */
    private static final class Dune extends View {
        private final boolean light; private final int at; private final float scale; private final Paint hill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG), glow = new Paint(Paint.DITHER_FLAG); private final Path path = new Path();
        Dune(Context c, boolean light, int at, float scale) {
            super(c); this.light = light; this.at = at; this.scale = scale;
            path.moveTo(0, 1080); for (int x = 0; x <= 1932; x += 12) path.lineTo(x, y(x)); path.lineTo(1932, 1080); path.close();
            hill.setShader(new LinearGradient(0, 450, 0, 1080, 0xFF875839, 0xFF2A1A16, Shader.TileMode.CLAMP));
            glow.setShader(new RadialGradient(x(at), y(x(at)) - 74, 330, new int[] {0xFFFFE8B4, 0xA6FFCE82, 0x33FFB45A, 0x00FFA046}, new float[] {0, .14f, .45f, 1}, Shader.TileMode.CLAMP));
        }
        static float x(int percent) { return 225 + 775 * Math.max(0, percent) / 100f; }
        static float y(float x) { return (float) (850 - 400 * Math.exp(-(x - 1000) * (x - 1000) / (2 * 330 * 330)) - 30 * Math.exp(-(x - 480) * (x - 480) / (2 * 120 * 120))); }
        @Override protected void onDraw(Canvas c) { c.scale(scale, scale); if (!Dir.rtl()) c.scale(-1, 1, 960, 0); if (light) c.drawCircle(x(at), y(x(at)) - 74, 330, glow); else c.drawPath(path, hill); }
    }

    // ---- one person is changed

    private HomePeople.Person person() { return HomeStore.read(this, h -> h.byId(who)); }
    private void heading(String head, String sub) {
        fresh(PhotoGround.flame(this, "numbers", null)); View v = new View(this); v.setBackgroundColor(0x66070912); body.put(v, 0, 0, 1920, 1080);
        body.put(line(head, 92, 50, 0xFFFFFFFF, display, Gravity.START, 1700), 110, 54, 1700, 190); if (sub != null) body.put(line(sub, 40, 26, SOFT, medium, Gravity.START, 1700), 110, 216, 1700, 62);
    }
    private void edit() {
        final HomePeople.Person p = person(); if (p == null || locked) { pages(ME); return; }
        heading(p.name, null); back = () -> pages(ME); face(body, p.look, GamePeople.CALM, 420, 1390, 330);
        List<String> say = new ArrayList<>(); List<Runnable> go = new ArrayList<>();
        say.add(S.t("غيّر الاسم")); go.add(() -> name(p));
        if (full) { say.add(S.t("غيّر الشخصية")); go.add(() -> faces(p)); }
        if (HomeStore.read(this, h -> h.all().size()) > 1) { say.add(S.t("الاسم مكرر؟ ضمّه لاسم ثاني")); go.add(() -> { people(S.t("%s نفس مين؟", p.name), p, q -> sure(S.t("نضم %s إلى %s؟", p.name, q.name), S.t("أرقامهم تصير لشخص واحد، وما ترجع."), S.t("ضمّهم"), () -> { HomeStore.change(this, h -> h.merge(p.id, q.id)); who = q.id; })); back = this::edit; }); }
        say.add(S.t("ابدأ من الصفر")); go.add(() -> sure(S.t("نبدأ أرقام %s من الصفر؟", p.name), S.t("الاسم يبقى، والأرقام اللي راحت ما ترجع."), S.t("من الصفر"), () -> HomeStore.change(this, h -> { h.reset(p.id); return null; })));
        say.add(S.t("حذف")); go.add(() -> sure(S.t("نحذف %s؟", p.name), S.t("يروح الاسم وأرقامه، وما ترجع."), S.t("احذف"), () -> { HomeStore.change(this, h -> { h.remove(p.id); return null; }); who = ""; }));
        TextView first = null; for (int i = 0; i < say.size(); i++) { TextView v = body.put(button(say.get(i), 760, go.get(i)), 110, 300 + i * 112, 760, 92); if (first == null) first = v; } focus(first);
    }
    private void sure(String ask, String about, String yes, Runnable go) {
        heading(ask, about); back = this::edit; float w = wide(yes); String no = S.t("لا، خله");
        TextView n = body.put(button(no, wide(no), this::edit), 110, 340, wide(no), 88); body.put(button(yes, w, () -> { if (!locked) { go.run(); HomeStore.seats(this); } pages(ME); }), 110 + wide(no) + 20, 340, w, 88); focus(n);
    }
    private interface Picked { void of(HomePeople.Person p); }
    private void people(String ask, HomePeople.Person without, Picked go) {
        heading(ask, null); back = () -> pages(ME); int i = 0; TextView first = null;
        for (HomePeople.Person p : HomeStore.read(this, HomePeople::all)) {
            if (p == without) continue;
            TextView v = body.put(button(p.name, 410, () -> go.of(p)), 110 + i % 4 * 430, 270 + i / 4 * 112, 410, 92); if (first == null || p.id.equals(who)) first = v; i++;
        }
        if (first != null) focus(first);
    }
    /** a new name, or a new person (p null) */
    private void name(HomePeople.Person p) {
        heading(p == null ? S.t("شخص جديد") : S.t("غيّر الاسم"), S.t("خلّوا نفس الاسم كل مرة، عشان أرقامكم تبقى لكم")); back = p == null ? () -> pages(ME) : this::edit;
        final EditText in = typed = new EditText(this); in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); in.setImeOptions(EditorInfo.IME_ACTION_DONE); in.setSingleLine(true); if (p != null) { in.setText(p.name); in.setSelection(p.name.length()); }
        in.setHint(S.t("الاسم")); in.setTextSize(TypedValue.COMPLEX_UNIT_PX, 44 * page.scale); in.setTextColor(INK); in.setHintTextColor(0x8016140F); in.setTypeface(medium); in.setGravity(Gravity.CENTER); in.setBackground(ground(WHITE, 28)); in.setPadding(0, 0, 0, 0);
        in.setOnEditorActionListener((v, a, e) -> { if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) named(p); return true; }); in.setOnClickListener(v -> keyboard(true));
        body.put(in, 110, 330, 640, 96); String s = S.t("تم"); body.put(button(s, 220, () -> named(p)), 770, 330, 220, 96); focus(in); in.post(() -> keyboard(true));
    }
    private void named(HomePeople.Person p) {
        String n = GameNames.clean(typed.getText().toString()); if (n.isEmpty() || locked) return;
        if (p == null) { HomePeople.Person q = HomeStore.add(this, n, ""); if (q != null) who = q.id; }
        else if (!HomeStore.change(this, h -> h.rename(p.id, n))) { Say.make(this, S.t("الاسم موجود عند شخص ثاني"), android.widget.Toast.LENGTH_SHORT).show(); return; }
        keyboard(false); HomeStore.seats(this); pages(ME);
    }
    private void keyboard(boolean on) { InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (typed == null) return; if (on) m.showSoftInput(typed, 0); else m.hideSoftInputFromWindow(typed.getWindowToken(), 0); }
    private void faces(HomePeople.Person p) {
        heading(S.t("اختر شخصيتك"), p.name); back = this::edit; int n = GamePeople.IDS.length, now = GamePeople.index(p.look); View first = null;
        android.widget.ScrollView list = new android.widget.ScrollView(this); list.setVerticalScrollBarEnabled(false); list.setVerticalFadingEdgeEnabled(true); list.setFadingEdgeLength(page.px(56)); list.setFocusable(false); AdKit.Box all = new AdKit.Box(this);   // eight a row, a career's two side by side; the rows slide with the focus, and the sixth looks in from the screen's edge
        body.put(list, 100, 300, 1720, 780); list.addView(all, new android.widget.FrameLayout.LayoutParams(-1, all.px((n + 7) / 8 * 146 + 56)));
        for (int i = 0; i < n; i++) {
            final int k = i; AdKit.Box b = plain(new AdKit.Box(this)); float x = 10 + i % 8 * 214, y = 6 + i / 8 * 146; b.setFocusable(true); b.setClickable(true); b.setBackground(ground(i == now ? CHOSEN : GLASS, 28));
            b.setOnFocusChangeListener((v, on) -> v.setBackground(ground(on ? WHITE : k == now ? CHOSEN : GLASS, 28)));
            b.setOnClickListener(v -> { HomeStore.change(this, h -> { h.look(p.id, GamePeople.id(GamePeople.look(k, k == now ? GamePeople.tone(p.look) : 0))); return null; }); HomeStore.seats(this); pages(ME); });
            all.put(b, x, y, 198, 134); face(all, GamePeople.IDS[i], GamePeople.CALM, 122, x + 38, y + 12); if (i == now || first == null) first = b;
        }
        focus(first);
    }
}
