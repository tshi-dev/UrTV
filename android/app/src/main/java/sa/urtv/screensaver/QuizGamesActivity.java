package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * «الألعاب»: the hub's games window opens this page (docs/GAMES-LOOK.md). On top the title and the small switches, then the big scene of the game in focus, then the row of games from
 * GameRegistry, one line that glides with the focus (GameShelf: the choice is made at the press, the pictures follow): ◀ ▶ through the games, OK opens the one in focus (its ready screen has «ابدأ» focused, so a round starts in two presses), ▲ the
 * switches. A game that is not ready says «قريبًا». The focus starts on the game played last. Every place, character and ornament comes from the one layer GameScene: «الشكل البسيط»
 * leaves it out and shows each game's flat sign on its colour. Back returns to the hub.
 */
public class QuizGamesActivity extends Activity {
    /** the registry's words, marked for the English table (GameRegistry has no S in it; tests/games_kit_test.py keeps the two the same) */
    static final String[] WORDS = {
        S.n("الأسرع"), S.n("الكل يجاوب من جواله، والأسرع يكسب"),
        S.n("خمس خانات"), S.n("حرف واحد، وخانة لكل من حيوان ونبات وجماد وبلاد واسم"),
        S.n("الكلمة المفقودة"), S.n("جملة ناقصها كلمة، مين يعرفها؟"),
        S.n("واحد مو معنا"), S.n("الكل يعرف الكلمة إلا واحد، مين؟"),
        S.n("بدون كلام"), S.n("مثّل الكلمة وفريقك يخمّنها"),
        S.n("خلية الحروف"), S.n("فريقين، ومين يوصّل الخلية أول؟"),
        S.n("خمّن الكلمة"), S.n("كلمة من خمسة حروف في ست محاولات"),
        S.n("دومينو"), S.n("أحجارك في جوالك، والطاولة على التلفزيون"),
        S.n("على جبيني"), S.n("الجوال على جبينك، والفريق يوصف لك الكلمة"),
        S.n("من كاتبها؟"), S.n("الكل يكتب إجابة، وتخمّنون من كتبها"),
        S.n("أقرب رقم"), S.n("خمّنوا الرقم، والأقرب يكسب"),
        S.n("واحد يكذب"), S.n("ثلاثة يحكون وواحد منهم يكذب، مين هو؟"),
        S.n("اقرأ الإيموجي"), S.n("إيموجي يدل على كلمة، والأسرع يعرفها"),
        S.n("الكلمة المخفية"), S.n("تلميح بكلمة واحدة يربط كلمات فريقك على اللوحة"),
        S.n("الذيب بيننا"), S.n("واحد منكم ذيب، من يكشفه؟"),
        S.n("ارسم وخمّن"), S.n("ارسم بإصبعك والباقي يخمّن"),
        S.n("كمّل الآية"), S.n("اختاروا تكملة الآية من أربعة"),
        S.n("من القارئ؟"), S.n("اسمعوا آية كاملة واعرفوا القارئ"),
        S.n("من قالها؟"), S.n("كلمة مشهورة أو بيت شعر، مين قائلها؟"),
        S.n("سباق الحساب"), S.n("مين يحسب أسرع؟"),
        S.n("ألغاز المنطق"), S.n("فكّروا قبل لا يسبقكم غيركم"),
        S.n("ركلات الترجيح"), S.n("واحد يشوت وواحد يحرس، ولا أحد يعرف اختيار الثاني"),
        S.n("حزم المحتوى"), S.n("حجم اللي حمّلتوه للألعاب، تخلّونه أو تحذفونه"),
    };
    /** 4.4 «وش نلعب؟», no game of the registry: a box of the row that asks two things and offers one of them (PlayPickActivity); the settings' row «وش نلعب؟» takes it away */
    static final String PLAY = "play";
    static final String[] PLAY_WORDS = {S.n("وش نلعب؟"), S.n("قولوا كم أنتم، ونختار لكم لعبة")};
    /** the words of the little buttons (spoken by TalkBack, never drawn): «وضع ليلي» is off or on (no automatic state), the three night palettes */
    static final String[] NIGHT_WORDS = {S.n("وضع ليلي"), S.n("ألوان الليل"), S.n("فحم دافئ"), S.n("ليل أزرق"), S.n("بيج خافت")};
    static final String[] NIGHT_STATES = {S.n("إيقاف"), S.n("تشغيل")}, PALETTE_NAMES = {NIGHT_WORDS[2], NIGHT_WORDS[3], NIGHT_WORDS[4]};
    /** what has the focus: the row of games, or one of the buttons beside the title (SIMPLE «الشكل البسيط», MOON the night, PALETTE its colours) or the banner's place */
    static final int TILES = 0, MOON = 1, PALETTE = 2, BANNER = 3, SIMPLE = 4;
    /** the banner's place beside the title, from the end edge (docs/GAMES-LOOK.md): kept only while there is a banner */
    static final int SLOT_W = 800, SLOT_H = 128, SLOT_X = 96, SLOT_Y = 46;
    private FrameLayout root, page; private float scale; private int sel, head = TILES; private Typeface display, medium; private GameLook L; private GameScene scene; private boolean dark, front;
    private boolean opened = true;   // this page was just opened, and is not a return from a game
    private boolean keyed;   // a key was pressed on this page: from then on nothing takes the place from under the finger
    private View banner; private Runnable bannerOpen; private TakkaStrip ad;
    private final java.util.concurrent.ExecutorService painter = java.util.concurrent.Executors.newSingleThreadExecutor(); private int drawn; private boolean read;

    @Override protected void attachBaseContext(Context base) {
        Context e = S.wrap(base);
        if (S.en()) { super.attachBaseContext(e); return; }
        android.content.res.Configuration c = new android.content.res.Configuration(e.getResources().getConfiguration());
        c.setLocale(new java.util.Locale("ar")); c.setLayoutDirection(new java.util.Locale("ar"));
        super.attachBaseContext(e.createConfigurationContext(c));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        scale = getResources().getDisplayMetrics().widthPixels / 1920f;
        try { display = Typeface.createFromAsset(getAssets(), "fonts/ThmanyahDisplay-Bold.otf"); medium = Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Medium.otf"); }
        catch (RuntimeException e) { display = Typeface.DEFAULT_BOLD; medium = Typeface.DEFAULT; }
        root = new FrameLayout(this);
        rtl = Dir.rtl(); root.setLayoutDirection(Dir.layout());
        page = new FrameLayout(this); page.setLayoutDirection(Dir.layout());
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));   // drawn again on a key; a banner beside it is not
        setContentView(root);
        float anim = 1f;
        try { anim = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f); } catch (RuntimeException ignored) { /* default */ }
        boolean low = Prefs.lowRam(this);
        scene = new GameScene(this, page, scale, display, !GamePrefs.simple(this), anim > 0 && !low && !new Prefs(this).liteNow(this), low, Dir.rtl());
        light();
        GamePackStore.sweep(this);   // a «تلقائي» pack nobody opened for 14 days goes
        ReciterStore.sweep(this);   // and the clips of «من القارئ؟», by the same rule
        sel = GameRegistry.firstFocus(shown(), GamePrefs.last(this));
        if (scene.art().ready()) draw(); else painter.execute(() -> { scene.art().read(); runOnUiThread(() -> { read = true; draw(); }); });   // the drawings' files, the first time: a weak TV reads them for a moment, away from the keys
        // the engine's games (GameReleaseStore): a background answer may add tiles; until then (and with no file) the page is as it always was
        shownSig = GameReleaseStore.signature();
        GameReleaseStore.warm(this, () -> runOnUiThread(this::releaseChanged));
    }
    private boolean rtl;   // the side this page was built for: with the language changed behind it, it is built again
    /** the page's light: the drawing's sand, or the person's own night look when they switched it on */
    private void light() { dark = GamePrefs.chose(this) && GamePrefs.nightNow(this); L = dark ? GameLook.of(this) : GameLook.PAPER; root.setBackgroundColor(dark ? L.paper : GameLook.SAND); }
    @Override protected void onResume() { super.onResume(); if (rtl != Dir.rtl()) { recreate(); return; } Counts.sendIfDue(this); boolean back = !front; front = true; scene.wake(); releaseChanged(); if (back && drawn > 0) { scene.on(!GamePrefs.simple(this)); draw(); } adAsk(); }
    /** another screen is in front: nothing moves behind it */
    @Override protected void onPause() { front = false; if (ad != null) ad.stop(); scene.rest(); super.onPause(); }
    @Override protected void onDestroy() { drawn = -1; painter.shutdownNow(); page.removeAllViews(); scene.close(); super.onDestroy(); }

    /** Takka's small banner (docs/ADS.md) in the banner's place, moving only while this page is in front: the home app is asked at every return, and with kids mode or the lock on it goes */
    private void adAsk() {
        AdGate.ask(this, a -> {
            if (a.free && front && drawn > 0 && NumbersActivity.askNow(this)) { opened = false; return; }   // the numbers of the home, offered once (docs/GAMES-NUMBERS.md)
            if ((a.takka || a.zadhm) && front && drawn > 0 && SupportActivity.askNow(this)) { opened = false; return; }   // back from the fifth game: one kind question. Not with kids mode, the lock or the ads off
            if (a.free && front && drawn > 0 && !keyed && opened && PlayPickActivity.askNow(this)) { opened = false; return; }   // they come to choose a game: the box that chooses is offered once
            opened = false;
            if (!a.takka) { if (ad != null) { ad.stop(); ad = null; banner(null, null); } return; }
            if (!front) return;
            if (ad != null) { ad.start(); return; }
            ad = new TakkaStrip(this, display, medium);
            Counts.add(this, "ad.takka.shown", 1);
            banner(ad, () -> startActivity(new Intent(this, TakkaActivity.class)));   // it comes a moment after the page and never takes the focus (R-1367): ▲ and along the title's line lead to it
            ad.start();
        });
    }

    /**
     * The one place for a banner on this page, beside the title: `view` is laid in SLOT_W x SLOT_H design pixels and `open` runs on OK. Null takes it away, and then it holds no
     * room and no focus. Its ring has PAD of room on each side; the banner's own code decides when it may show.
     */
    final void banner(View view, Runnable open) {
        if (banner != null) root.removeView(banner);
        banner = view; bannerOpen = view == null ? null : open;
        if (view != null) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(SLOT_W + 2 * TakkaStrip.PAD), px(SLOT_H + 2 * TakkaStrip.PAD), Gravity.END | Gravity.TOP); p.setMarginEnd(px(SLOT_X - TakkaStrip.PAD)); p.topMargin = px(SLOT_Y - TakkaStrip.PAD); root.addView(view, p); }
        if (banner == null && head == BANNER) head = TILES;
        draw();
    }

    private String shownSig = "";
    /** nothing is drawn behind another screen: an answer that comes then is taken at the return (onResume) */
    private void releaseChanged() {
        if (!front || isFinishing() || root == null || GameReleaseStore.signature().equals(shownSig)) return;
        shownSig = GameReleaseStore.signature();
        draw();
    }

    private int px(float v) { return Math.round(v * scale); }
    private FrameLayout.LayoutParams at(float w, float h, float x, float y) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w < 0 ? -1 : px(w), px(h), Gravity.START | Gravity.TOP);
        p.setMarginStart(px(x)); p.topMargin = px(y);
        return p;
    }
    /** the biggest size from `size` down (never under 22, design pixels) at which `s` stands in `maxLines` lines of a `w` x `h` box with no line cut */
    private float fit(Typeface face, String s, float size, float w, float h, int maxLines, float spacing) {
        android.text.TextPaint paint = new android.text.TextPaint(); paint.setTypeface(face);
        for (float f = size; f > 22; f -= 2) {
            paint.setTextSize(f * scale);
            android.text.StaticLayout lay = new android.text.StaticLayout(s, paint, Math.max(1, px(w)), android.text.Layout.Alignment.ALIGN_NORMAL, spacing, 0, false);
            if (lay.getLineCount() <= maxLines && lay.getHeight() <= px(h)) return f;
        }
        return 22;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new WordsText(this);
        v.setText(s); v.setTextColor(color); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale); v.setTypeface(bold ? display : medium);
        v.setIncludeFontPadding(false); v.setTextDirection(Dir.text()); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return v;
    }

    /** the games as they were drawn: the keys and a late answer go by what is on the screen (the store may have changed since) */
    private java.util.List<GameRegistry.Game> row = new java.util.ArrayList<>();
    /** the games of the page now */
    private java.util.List<GameRegistry.Game> shown() {
        java.util.List<GameRegistry.Game> v = new java.util.ArrayList<>();
        for (GameRegistry.Game g : GameRegistry.ALL) if ((!GameRegistry.held(g.id) || GameReleaseStore.nativeOn(g.id))) v.add(g);
        int at = v.size() - 1;   // the games of the engine (GameReleaseStore: only the ones that are on) stand before the last tile, «حزم المحتوى»
        for (GameRegistry.Game g : v) if (g.id.equals("packs")) at = v.indexOf(g);
        for (GameDef.Def d : GameReleaseStore.games()) v.add(Math.max(0, at++), new GameRegistry.Game("e:" + d.id, d.name.get(S.en()), d.line.get(S.en()), "EngineGameActivity", true, true));
        if (GamePrefs.playBox(this)) v.add(Math.max(0, at), new GameRegistry.Game(PLAY, PLAY_WORDS[0], PLAY_WORDS[1], "PlayPickActivity", false, true));   // after every game
        if (HomeStore.on(this)) v.add(0, NUMBERS);   // the numbers of the home, only where somebody said yes (docs/GAMES-NUMBERS.md)
        return v;
    }
    private static final GameRegistry.Game NUMBERS = new GameRegistry.Game("numbers", S.n("أرقام البيت"), S.n("كم جاوب كل واحد صح، ومين بطل البيت"), "NumbersActivity", true, true);
    private boolean ar() { return Dir.rtl(); }
    private GradientDrawable round(int fill, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(px(r)); return g; }
    /** a box whose drawing is cut at its rounded corners */
    private FrameLayout cut(android.graphics.drawable.Drawable ground) { FrameLayout f = new FrameLayout(this); f.setBackground(ground); f.setClipToOutline(true); f.setLayoutDirection(Dir.layout()); return f; }
    private android.widget.ImageView picture() { android.widget.ImageView v = new android.widget.ImageView(this); v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return v; }
    private interface Paints { android.graphics.Bitmap run(); }
    /** a part of the page that goes while the page stays: its pictures that are not drawn yet are not drawn any more */
    private static class Part { volatile boolean gone; }
    /** a drawing made away from the keys: the words and the colours are there at once, the picture a moment later; one made for a page or a part that is gone is dropped. `into` null: only made, for later */
    private void paint(Part of, android.widget.ImageView into, Paints make) {
        int at = drawn;
        try { painter.execute(() -> { if (at != drawn || of.gone) return; android.graphics.Bitmap b = make.run(); if (into != null) runOnUiThread(() -> { if (b != null && at == drawn && !b.isRecycled()) into.setImageBitmap(b); }); }); }
        catch (java.util.concurrent.RejectedExecutionException closed) { /* the page is closing */ }
    }
    private void draw() {
        if (drawn < 0 || !read && !(read = scene.art().ready())) return;
        drawn++; move++; scene.stop(); page.removeAllViews(); near.gone = true; act = was = null; cards.clear();
        String keep = sel >= 0 && sel < row.size() ? row.get(sel).id : null;   // tiles may have come or gone behind a game or in a new release file: the focus stays on its own
        java.util.List<GameRegistry.Game> gs = row = shown();
        if (keep != null) for (int i = 0; i < gs.size(); i++) if (gs.get(i).id.equals(keep)) { sel = i; break; }
        sel = Math.max(0, Math.min(gs.size() - 1, sel));
        View stars = scene.weave("sand", 170), band = scene.weave("sadu", 54);   // the full look's ground; the simple one has none
        if (stars != null) page.addView(stars, new FrameLayout.LayoutParams(-1, -1));
        if (band != null) page.addView(band, new FrameLayout.LayoutParams(-1, px(54), Gravity.BOTTOM));
        TextView name = text(S.t("الألعاب"), 96, L.ink, true);
        page.addView(name, at(440, 140, 96, 36));
        headerButtons();
        if (ad != null) ad.focus(head == BANNER, L.ink);
        shelf.put(gs.size(), sel, first(sel, gs.size()));
        hero(gs.get(sel));
        cards();
        place(GameShelf.MS); sharp(sel); ahead();
    }

    /** the colour of a game: the drawing's, or an engine game's own accent */
    private int colour(GameRegistry.Game g) {
        if (g.id.equals("numbers")) return 0xFF6B4630;
        if (g.id.startsWith("e:")) { GameDef.Def d = GameReleaseStore.def(g.id.substring(2)); return shade(d == null ? GameLook.FELT : GameLook.accent(GameLook.PAPER, d.accent), d != null && !d.accent.equals("deep") && !d.accent.equals("ink") ? 62 : 100); }
        GameArt.Game a = scene.art().game(g.id); return a == null ? GameLook.FELT : a.colour;
    }
    private static int shade(int c, int per) { return 0xFF000000 | ((c >> 16 & 255) * per / 100) << 16 | ((c >> 8 & 255) * per / 100) << 8 | (c & 255) * per / 100; }

    // ---------------------------------------------------------------- the big scene and the row, and the way from one game to the next

    /** a game in the big scene: its people at their table, and its words */
    private static final class Act extends Part { FrameLayout people, words; }
    /** a card of the row, with the ring of the focus round it */
    private static final class Card extends Part { FrameLayout box; View ring; android.widget.ImageView art; }
    private final GameShelf shelf = new GameShelf(t -> Motion.ease().getInterpolation(t));
    private final android.util.SparseArray<Card> cards = new android.util.SparseArray<>();
    private FrameLayout stage, line; private View under, over; private int[] underOf, overOf; private Act act, was; private Part near = new Part(); private int move; private android.animation.ValueAnimator glide;

    /** ◀ ▶: the game is chosen now, whatever is still on its way; the row, the card and the scene go there from where they are (GameShelf). With nothing that moves they are there at once. */
    private void choose(int to) {
        int dir = to > sel ? 1 : -1; sel = to; near.gone = true;
        int[] mixed = {mix(underOf[0], overOf[0], shelf.shade()), mix(underOf[1], overOf[1], shelf.shade())};   // the scene's ground as it is seen at this moment
        boolean cross = shelf.aim(sel, first(sel, row.size()), dir); int mine = ++move;
        if (glide != null) glide.cancel();
        under.setBackground(ground(underOf = mixed)); over.setBackground(ground(overOf = grounds(row.get(sel))));
        if (cross) { leave(was); was = act; } else leave(act);
        act = act(row.get(sel)); cards();
        glide = android.animation.ValueAnimator.ofFloat(0, 1); glide.setDuration(GameShelf.MS); glide.setInterpolator(new android.view.animation.LinearInterpolator());   // the curve is the shelf's
        glide.addUpdateListener(a -> { if (mine == move) place(a.getAnimatedFraction() * GameShelf.MS); });
        place(0);
        if (scene.moves) scene.once(glide, () -> { if (mine == move) arrived(); }); else arrived();
    }
    /** the move is over (or the screen stopped it): everything in its place, and what is not seen any more goes */
    private void arrived() { glide = null; place(GameShelf.MS); leave(was); was = null; cards(); sharp(sel); ahead(); }
    private void leave(Act a) { if (a == null) return; a.gone = true; scene.still(a.people); stage.removeView(a.people); stage.removeView(a.words); }
    /** everything where it is `ms` after the last press: only moved, scaled and faded */
    private void place(float ms) {
        shelf.at(ms); float way = (ar() ? -1 : 1) * scale;
        for (int k = 0; k < cards.size(); k++) {
            int i = cards.keyAt(k); Card c = cards.valueAt(k); float x = shelf.middle(i), s = head == TILES ? shelf.scale(i) : 1;   // with the focus up in the title's line no card looks chosen
            c.box.setTranslationX(Math.round((ar() ? 1920 - x : x) * scale - c.box.getLayoutParams().width / 2f)); c.box.setScaleX(s); c.box.setScaleY(s); c.ring.setAlpha(head == TILES ? shelf.ring(i) : 0);
        }
        over.setAlpha(shelf.shade()); fade(act, shelf.in(), shelf.inSlide() * way); if (was != null) fade(was, shelf.out(), shelf.outSlide() * way);
    }
    private static void fade(Act a, float alpha, float x) { a.people.setAlpha(alpha); a.words.setAlpha(alpha); a.people.setTranslationX(x); a.words.setTranslationX(x); }
    /** the pictures of the games on both sides, made while nobody presses: the next scene comes in with its people */
    private void ahead() {
        near.gone = true; if (!scene.moves || !scene.on()) return;
        Part p = near = new Part(); for (int i = sel + 1; i >= sel - 1; i -= 2) if (i >= 0 && i < row.size()) figures(p, null, row.get(i));
    }

    private static int mix(int a, int b, float t) { int c = 0; for (int s = 0; s < 32; s += 8) c |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t) << s; return c; }
    /** the scene's two colours for a game, and its ground */
    private int[] grounds(GameRegistry.Game g) {
        int c = colour(g); GameArt.Game a = scene.art().game(g.id); boolean engine = g.id.startsWith("e:"); if (!scene.on()) return new int[] {c, c};
        return new int[] {engine || a == null ? shade(c, 45) : a.top, engine || a == null ? c : a.low};
    }
    private GradientDrawable ground(int[] of) { GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, of); g.setCornerRadius(px(scene.on() ? 44 : 40)); return g; }   // round by itself: a TV that does not cut the box shows it so too

    /** the big scene: one box that stays, with the ground of the game in focus, the wall that every game has, and the game itself (`act`) */
    private void hero(GameRegistry.Game g) {
        boolean full = scene.on(); FrameLayout f = stage = cut(round(0, full ? 44 : 40)); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(px(1728), px(full ? 440 : 420), Gravity.LEFT | Gravity.TOP); hp.leftMargin = px(96); hp.topMargin = px(full ? 204 : 214);   // from the left on purpose: a view resolves "start" by its own direction
        page.addView(f, hp); underOf = overOf = grounds(g);
        for (int i = 0; i < 2; i++) { View v = new View(this); v.setBackground(ground(overOf)); f.addView(v, new FrameLayout.LayoutParams(-1, -1)); if (i == 0) under = v; else over = v; }
        if (full) { android.widget.ImageView wall = picture(); f.addView(wall, new FrameLayout.LayoutParams(-1, -1)); paint(new Part(), wall, () -> scene.art().heroWall(px(1728), px(440), !ar())); }
        act = act(g);
    }
    /** the game's people and its table, into `f`; null: their pictures are only made */
    private void figures(Part of, FrameLayout f, GameRegistry.Game g) {
        GameArt.Game a = scene.art().game(g.id);
        if (g.id.equals("numbers")) {   // the people of this home stand here themselves, the first three
            java.util.List<HomePeople.Person> home = HomeStore.read(this, h -> h.ranked().size() > 2 ? h.ranked() : h.all()); int n = Math.min(3, home.size()); float w = 300;
            for (int i = 0; i < n; i++) {
                final int look = GamePeople.look(GamePeople.index(home.get(i).look), GamePeople.tone(home.get(i).look)); android.widget.ImageView v = f == null ? null : picture(); float k = w / 200, x = 450 + (i - (n - 1) / 2f) * 230 - w / 2;
                if (f != null) f.addView(v, inner(GameArt.BOX_W * k, GameArt.BOX_H * k, x + GameArt.BOX_X * k, 130, 0, 900));
                paint(of, v, () -> scene.art().person(look, GamePeople.CALM, px(w))); if (f != null) scene.sway(v, GameScene.BOB, i);
            }
            return;
        }
        if (a != null) for (Object[] p : a.people) {
            final int who = GamePeople.index((String) p[0]); final float w = ((Number) p[3]).floatValue(), x = ((Number) p[1]).floatValue(); final char look = ((String) p[4]).charAt(0);
            android.widget.ImageView v = f == null ? null : picture(); float k = w / 200;
            if (f != null) f.addView(v, inner(GameArt.BOX_W * k, GameArt.BOX_H * k, x + GameArt.BOX_X * k, ((Number) p[2]).floatValue(), 0, 900));
            paint(of, v, () -> scene.art().person(who, look, px(w))); if (f != null) scene.sway(v, look == 'h' ? GameScene.ACT : GameScene.BOB, who);
        }
        android.widget.ImageView table = f == null ? null : picture(); if (f != null) f.addView(table, inner(900, 440, 0, 0, 0, 900)); paint(of, table, () -> scene.art().hero(g.id, px(900), px(440)));
    }
    /** the game in the scene: its people at their table (the simple look: its sign on its colour), its name, its line, «ابدأ», how many play and with what */
    private Act act(GameRegistry.Game g) {
        boolean full = scene.on(), engine = g.id.startsWith("e:"); Act a = new Act(); FrameLayout f = a.people = new FrameLayout(this); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); stage.addView(f, new FrameLayout.LayoutParams(-1, -1));
        if (full) figures(a, f, g);
        else { android.widget.ImageView sign = picture(); f.addView(sign, inner(720, 290, 110, 66, 0, 940)); paint(a, sign, () -> scene.art().sign(g.id, px(720), true)); }
        if (engine || !full && g.id.equals("numbers")) { GameDef.Def d = engine ? GameReleaseStore.def(g.id.substring(2)) : null; EngineIcons mark = new EngineIcons(this, d == null ? "star" : d.icon, GameLook.WHITE); f.addView(mark, full ? inner(150, 150, 330, 262, 0, 900) : inner(290, 290, 325, 66, 0, 940)); }

        FrameLayout words = a.words = new FrameLayout(this) { @Override public boolean hasOverlappingRendering() { return false; } };   // nothing in it lies over another: its fade needs no layer of its own
        words.setLayoutDirection(Dir.layout());
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(px(full ? 860 : 900), -1, (ar() ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
        if (ar()) wp.rightMargin = px(64); else wp.leftMargin = px(64);
        stage.addView(words, wp);
        String title = S.tv(g.name), about = S.tv(g.line); float w = full ? 850 : 880;
        TextView n = text(title, fit(display, title, 124, w - 10, 170, 1, 1f), GameLook.WHITE, true); n.setSingleLine(true); n.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(n, at(w, 172, 0, full ? 62 : 46));
        TextView line = text(about, fit(medium, about, 38, full ? 750 : w, 56, 1, 1f), full ? 0xFFF3DFC6 : GameLook.soft(GameLook.WHITE, 0xE6), false); line.setMaxLines(2); line.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(line, at(w, 64, 2, 232));
        boolean packs = g.id.equals("packs") || g.id.equals("numbers"), play = g.id.equals(PLAY);
        TextView go = text(g.ready ? (packs ? S.t("افتح") : play ? S.t("يلا") : S.t("ابدأ")) : S.t("قريبًا"), 44, GameLook.WORD, true); go.setGravity(Gravity.CENTER); go.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); go.setSingleLine(true); go.setBackground(round(g.ready ? GameLook.GOLD : GameLook.STONE, 22));
        if (head != TILES) go.setAlpha(.5f);   // OK is not here now
        words.addView(go, at(220, 84, 0, 314));
        if (!packs && !play) {   // how it is played, in a few words: how many people, and «ريموت», «جوالات» or «ريموت أو جوالات»
            int way = GameRegistry.way(g.id); int[] many = GameRegistry.players(g.id);
            String how = (many == null ? "" : playersWord(many[0], many[1]) + S.sep()) + GameActivity.wayWord(way);
            TextView mark = text(how, fit(medium, how, 34, w - 256, 60, 1, 1f), GameLook.WHITE, false); mark.setSingleLine(true); mark.setGravity(Gravity.CENTER_VERTICAL); mark.setContentDescription(how);
            words.addView(mark, at(w - 252, way > 0 ? 50 : 84, 252, way > 0 ? 308 : 314));
            if (way > 0) {   // said before the game opens: the phones need the TV's Wi-Fi
                String net = S.t("الجوالات على نفس الواي فاي"); TextView wifi = text(net, fit(medium, net, 30, w - 270, 50, 1, 1f), GameLook.soft(GameLook.WHITE, 0xD9), false); wifi.setSingleLine(true); wifi.setGravity(Gravity.CENTER_VERTICAL);
                words.addView(wifi, at(w - 252, 48, 252, 356));
            }
        }
        return a;
    }
    private String playersWord(int a, int b) { boolean latin = DigitsText.isLatin(new Prefs(this).digits()); String x = DigitsText.convert(String.valueOf(a), latin), y = DigitsText.convert(String.valueOf(b), latin); return b > 10 ? S.t("%s إلى %s لاعبًا", x, y) : S.t("%s إلى %s لاعبين", x, y); }
    /** a place in the big scene's `room` units wide side, from the left edge in Arabic, from the right in English */
    private FrameLayout.LayoutParams inner(float w, float h, float x, float y, float from, float room) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.LEFT | Gravity.TOP); p.leftMargin = px(ar() ? from + x : 1728 - room + x); p.topMargin = px(y); return p;
    }

    /** the first game of the row: the one in focus is never at the edge while there are more */
    static int first(int sel, int n) { return Math.max(0, Math.min(sel - 2, n - 5)); }
    /** the row of games: five on the page and the edges of the next ones; the one in focus is bigger, with a dark ring. The cards that can be seen now or at the end of the move are there, the others go. */
    private void cards() {
        if (cards.size() == 0) { line = new FrameLayout(this); line.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); page.addView(line, new FrameLayout.LayoutParams(-1, -1)); }
        int low = Math.max(0, shelf.low()), high = Math.min(row.size() - 1, shelf.high());
        for (int k = cards.size() - 1; k >= 0; k--) { int i = cards.keyAt(k); if (i >= low && i <= high) continue; cards.valueAt(k).gone = true; line.removeView(cards.valueAt(k).box); cards.removeAt(k); }
        for (int i = low; i <= high; i++) if (cards.get(i) == null) cards.put(i, card(row.get(i)));
    }
    /** a card at its size in the row; the one in focus is the same card, a tenth bigger */
    private Card card(GameRegistry.Game g) {
        boolean full = scene.on(), live = g.ready; float w = 320, h = 286, pad = 20; Card c = new Card();
        FrameLayout box = c.box = new FrameLayout(this); FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(px(w + 2 * pad), px(h + 2 * pad), Gravity.LEFT | Gravity.TOP); bp.topMargin = px(694 - pad); line.addView(box, bp);
        c.ring = new View(this); GradientDrawable r = round(0, 42); r.setStroke(px(7.3f), L.ink); c.ring.setBackground(r); box.addView(c.ring, new FrameLayout.LayoutParams(px(w + 24), px(h + 24), Gravity.CENTER));
        FrameLayout tile = cut(round(colour(g), 34)); tile.setAlpha(live ? 1f : .6f); tile.setContentDescription(S.tv(g.name)); box.addView(tile, new FrameLayout.LayoutParams(px(w), px(h), Gravity.CENTER));
        if (g.id.startsWith("e:") || g.id.equals("numbers")) { GameDef.Def d = g.id.startsWith("e:") ? GameReleaseStore.def(g.id.substring(2)) : null; EngineIcons mark = new EngineIcons(this, d == null ? "star" : d.icon, GameLook.WHITE); FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(px(150), px(150), Gravity.CENTER_HORIZONTAL | Gravity.TOP); mp.topMargin = px(46); tile.addView(mark, mp); }
        else if (full) { c.art = picture(); tile.addView(c.art, new FrameLayout.LayoutParams(-1, -1)); paint(c, c.art, () -> scene.art().card(g.id, px(w), px(h))); }
        else { android.widget.ImageView art = picture(); FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(px(240), px(170), Gravity.CENTER_HORIZONTAL | Gravity.TOP); ap.topMargin = px(34); tile.addView(art, ap); paint(c, art, () -> scene.art().sign(g.id, px(240), false)); }
        String title = S.tv(g.name);
        TextView name = text(title, fit(display, title, 44, w - 64, 72, 1, 1f), GameLook.WHITE, true); name.setSingleLine(true); name.setGravity(Gravity.CENTER); name.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); name.setPadding(px(10), full ? px(22) : 0, px(10), px(8));
        if (full) { GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0, 0x99000000}); float q = px(34); shade.setCornerRadii(new float[] {0, 0, 0, 0, q, q, q, q}); name.setBackground(shade); }
        tile.addView(name, new FrameLayout.LayoutParams(-1, px(full ? 112 : 84), Gravity.BOTTOM));
        if (!live) { TextView mark = text(S.t("قريبًا"), 28, GameLook.WORD, true); mark.setBackground(round(GameLook.CARD, 14)); mark.setPadding(px(16), px(2), px(16), px(6)); FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.TOP); kp.setMarginStart(px(16)); kp.topMargin = px(full ? 44 : 14); tile.addView(mark, kp); }
        return c;
    }
    /** the card in focus stands still: its drawing at its bigger size takes the place of the one it grew with */
    private void sharp(int i) { Card c = cards.get(i); if (c != null && c.art != null) { String id = row.get(i).id; paint(c, c.art, () -> scene.art().card(id, px(352), px(314))); } }

    /** beside the title: «الشكل البسيط» as a switch, then the moon (night mode: filled = on) and, while the night is on, the palette (1 to 3 dots filled). The state is the picture; TalkBack reads it. */
    private void headerButtons() {
        boolean simple = !scene.on(), f = head == SIMPLE;
        FrameLayout sw = new FrameLayout(this); sw.setLayoutDirection(Dir.layout()); GradientDrawable sb = round(L.ink(0x14), 52); if (f) sb.setStroke(px(7), L.ink); sw.setBackground(sb);
        String word = S.t("الشكل البسيط"); sw.setContentDescription(word + ": " + (simple ? S.t("تشغيل") : S.t("إيقاف")));
        TextView t = text(word, fit(display, word, 38, 238, 70, 1, 1f), L.ink, true); t.setSingleLine(true); t.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(px(242), -1, Gravity.START); tp.setMarginStart(px(32)); sw.addView(t, tp);
        View track = new View(this), knob = new View(this); track.setBackground(round(simple ? GameLook.SWITCH_ON : L.ink(0x66), 32)); knob.setBackground(round(GameLook.WHITE, 26));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(px(112), px(62), Gravity.END | Gravity.CENTER_VERTICAL), np = new FrameLayout.LayoutParams(px(50), px(50), Gravity.END | Gravity.CENTER_VERTICAL);
        rp.setMarginEnd(px(20)); np.setMarginEnd(px(simple ? 26 : 76)); sw.addView(track, rp); sw.addView(knob, np);
        page.addView(sw, at(408, 96, 432, 62));
        String[] label = {S.t("وضع ليلي") + ": " + S.tv(NIGHT_STATES[dark ? 1 : 0]), S.t("ألوان الليل") + ": " + S.tv(PALETTE_NAMES[GamePrefs.palette(this)])};
        float x = 432 + 408 + 8;   // the last one ends at 1004: clear of the banner's ring (tests/games_kit_test.py)
        for (int h : heads()) {
            if (h != MOON && h != PALETTE) continue;
            boolean focus = head == h;
            GameIcons b = new GameIcons(this, h == MOON ? GameIcons.MOON : GameIcons.PALETTE).set(h == MOON ? dark : true, GamePrefs.palette(this) + 1, focus ? (dark ? L.paper : GameLook.SAND) : L.ink, L.saff);
            b.setPadding(px(14), px(12), px(14), px(12)); b.setContentDescription(label[h == MOON ? 0 : 1]); b.setBackground(round(focus ? L.ink : L.ink(0x14), 24));
            page.addView(b, at(76, 76, x, 72)); x += 80;
        }
    }
    /** the buttons that are shown, from the title toward the end edge */
    private int[] heads() {
        if (banner == null) return dark ? new int[] {SIMPLE, MOON, PALETTE} : new int[] {SIMPLE, MOON};
        return dark ? new int[] {SIMPLE, MOON, PALETTE, BANNER} : new int[] {SIMPLE, MOON, BANNER};
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e);
        keyed = true;
        int k = e.getKeyCode(), n = row.size();
        int dx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (Dir.rtl()) dx = -dx;
        int dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        if (dx == 0 && dy == 0 && !ok) return super.dispatchKeyEvent(e);
        if (row.isEmpty()) return true;   // not drawn yet
        if (head != TILES) {   // the line of the title: ◀ ▶ along it, ▼ back to the games
            int[] hs = heads(); int at = 0;
            for (int i = 0; i < hs.length; i++) if (hs[i] == head) at = i;
            if (dy > 0) { head = TILES; draw(); }
            else if (dx != 0) { int to = Math.max(0, Math.min(hs.length - 1, at + dx)); if (hs[to] != head) { head = hs[to]; draw(); } }
            else if (ok && e.getRepeatCount() == 0) press();
            return true;
        }
        if (dy < 0) { head = SIMPLE; draw(); return true; }
        if (dx != 0) { int to = Math.max(0, Math.min(n - 1, sel + dx)); if (to != sel) choose(to); return true; }
        if (dy > 0 || e.getRepeatCount() > 0) return true;   // the games are the last line; OK held down opens the game once
        GameRegistry.Game g = row.get(sel);
        boolean opened = false;
        if (g.ready) {
            try { Intent go = new Intent().setClassName(this, getClass().getPackage().getName() + "." + g.activity); if (g.id.startsWith("e:")) go.putExtra("game", g.id.substring(2)); startActivity(go);
                 if (!g.id.equals("numbers") && !g.id.equals(PLAY)) GamePrefs.setLast(this, g.id); opened = true; }
            catch (RuntimeException notThere) { /* a game marked ready whose screen is not in this build: «قريبًا» */ }
        }
        if (!opened) Say.make(this, S.t("قريبًا"), Toast.LENGTH_SHORT).show();
        return true;
    }
    private void press() {
        if (head == BANNER) { if (bannerOpen != null) bannerOpen.run(); return; }
        if (head == SIMPLE) { GamePrefs.setSimple(this, scene.on()); scene.on(!scene.on()); }   // kept for this TV: the page, the games and the phones follow it
        else if (head == MOON) { GamePrefs.setNight(this, dark ? GamePrefs.NIGHT_OFF : GamePrefs.NIGHT_ON); light(); }
        else { GamePrefs.setPalette(this, (GamePrefs.palette(this) + 1) % GamePrefs.PALETTES); light(); }
        draw();
    }
}
