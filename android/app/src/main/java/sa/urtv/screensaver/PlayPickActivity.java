package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 4.4 «وش نلعب؟», from its box in the row of games (QuizGamesActivity): how many they are, whether small ones are with them, then one game that suits them (the approved picture
 * ideas2/5-play.png). Which game is PlayRule's; what is on the page comes in after it is there (the photo, the people, what is ready to play here).
 */
public class PlayPickActivity extends Activity {
    private static final int INK = 0xFFFFFDF6, SOFT = 0xC8FFFDF6, DIM = 0xB8FFFDF6, DARK = 0xFF17150F, PANEL = 0x99121316, BOX = 0xA8181A1F;
    /** the mud towers of Najran (docs/PHOTO-CREDITS.md): their rows' own colours, and the dark over them that the words stand on */
    private static final String PHOTO = "play/najran.jpg";
    private static final int[] COLORS = {0xFF65ABFF, 0xFF6DB2FF, 0xFF79B5F8, 0xFF81A4CF, 0xFF848792, 0xFF7E705F, 0xFF6A5F41, 0xFF5F5B35, 0xFF49701F}, SHADE = {0x8C0A0C14, 0x730A0C14, 0xBF0A0C14};
    /** who stands on the page, by how many they are; with small ones, every second one is small */
    private static final String[] BIG = {"saad", "jaddah", "noura", "khalid", "jad", "haya", "sultan", "shouq"}, LITTLE = {"aboudi", "lama", "aboudi.5", "lama.4"};
    private static final int OFFER = 0, GAME = 3, NONE = 4;   // the steps: the offer (once), 1 how many, 2 the small ones, then a game, or none

    private final List<View> boxes = new ArrayList<>(), answers = new ArrayList<>();
    private final Random rnd = new Random();
    private final ExecutorService painter = Executors.newSingleThreadExecutor();
    private FrameLayout root, page, crowd; private float scale; private Typeface display, medium; private GameArt art; private boolean simple, leaving, played, more;
    private PlayRule.Evening evening; private List<String> here; private boolean phonesCan; private int step = 1, people = 4, drawn; private String game;

    /**
     * The one offer, when they open the games to choose one and have played here before; true when it opened. It counts as asked at once, so it never comes twice. Never beside another
     * question of the same page, and not to guests (QuizGamesActivity.adAsk asks it last, and only where kids mode and the lock are off).
     */
    static boolean askNow(Context c) {
        if (GamePrefs.playBox(c) || GamePrefs.playAsked(c) || GuestsMask.on(c) || GamePrefs.last(c).isEmpty()) return false;
        GamePrefs.setPlayAsked(c); c.startActivity(new Intent(c, PlayPickActivity.class).putExtra("offer", true)); return true;
    }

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
        simple = GamePrefs.simple(this);
        art = new GameArt(this, display, Prefs.lowRam(this));
        root = new FrameLayout(this); root.setBackground(new PhotoGround(this, PHOTO, COLORS, SHADE, .5f, "play", null));
        page = new FrameLayout(this); page.setLayoutDirection(Dir.layout());
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        evening = PlayRule.Evening.of(GamePrefs.play(this), System.currentTimeMillis());
        if (evening != null) { people = evening.people; step = GAME; }
        if (getIntent().getBooleanExtra("offer", false) && !GamePrefs.playBox(this)) step = OFFER;   // Android made the page anew before the answer: it is still a question
        draw();
        painter.execute(() -> {   // away from the keys: files are read
            List<String> ready = here(); boolean net = QuizActivity.lanAddress() != null;
            runOnUiThread(() -> { if (drawn < 0) return; here = ready; phonesCan = net; if (step == GAME) offer(false); });
        });
    }
    /** the games that can be opened here now, as the row of games has them; «من القارئ؟» only once its clips are on this TV */
    private List<String> here() {
        List<String> v = new ArrayList<>(); ReciterStore clips = ReciterStore.of(this);
        for (GameRegistry.Game g : GameRegistry.ALL)
            if (g.ready && GameRegistry.minutes(g.id) > 0 && (!GameRegistry.held(g.id) || GameReleaseStore.nativeOn(g.id)) && (!g.id.equals("reciter") || clips != null && clips.pack.complete())) v.add(g.id);
        return v;
    }

    @Override protected void onResume() {
        super.onResume();
        leaving = false;
        if (step == GAME && here != null && PlayRule.Evening.of(GamePrefs.play(this), System.currentTimeMillis()) == null) { evening = null; played = false; step = 1; draw(); }   // another evening
        if (played && step == GAME && more) boxes.get(1).requestFocus();   // back from the game: another one is one press away
        played = false;
    }
    @Override protected void onDestroy() { drawn = -1; painter.shutdownNow(); page.removeAllViews(); art.close(); super.onDestroy(); }
    @Override public void onBackPressed() {
        if (step == 2) { step = 1; draw(); }
        else if (step == 1 && evening != null) offer(false);   // an answer they came back to change stays as it was
        else super.onBackPressed();
    }

    // ---------------------------------------------------------------- the answers, and the game

    private void answered(int n, boolean small) {
        if (evening == null || evening.people != n || evening.small != small) { evening = new PlayRule.Evening(); evening.people = people = n; evening.small = small; evening.at = System.currentTimeMillis(); }
        offer(false);
    }
    private int way() {
        String last = GamePrefs.last(this);
        return phonesCan ? PlayRule.way(last, GamePrefs.chips(this, last)) : PlayRule.REMOTE;   // no network: no phone can join
    }
    /** `other`: «غيرها» was pressed; else the game that was here stays, but for one they have played */
    private void offer(boolean other) {
        step = GAME; game = null;
        if (here == null) { draw(); return; }   // it comes by itself in a moment
        String last = GamePrefs.last(this); int way = way(); List<String> fit = PlayRule.fitting(here, evening.people, evening.small, way);
        String now = evening.seen.isEmpty() ? "" : evening.seen.get(evening.seen.size() - 1);
        boolean stays = !other && fit.contains(now) && !now.equals(last);
        String to = stays ? null : PlayRule.next(fit, evening.seen, last, way, rnd);
        game = to != null ? to : fit.contains(now) ? now : null;
        more = fit.size() > 1; if (game == null) step = NONE;
        GamePrefs.setPlay(this, evening.save());
        draw();
        if (other && more) boxes.get(1).requestFocus();
    }
    private void open() {
        if (leaving || game == null) return;
        for (GameRegistry.Game g : GameRegistry.ALL) if (g.id.equals(game)) {
            Intent go = new Intent().setClassName(this, getClass().getPackage().getName() + "." + g.activity).putExtra(PlayRule.PEOPLE, evening.people).putExtra(PlayRule.LITTLE, evening.small)
                .putExtra(PlayRule.ONE_REMOTE, remote());
            try { startActivity(go); GamePrefs.setLast(this, g.id); leaving = played = true; } catch (RuntimeException notThere) { offer(true); }
        }
    }
    private boolean remote() { return PlayRule.onRemote(game, way(), GamePrefs.chips(this, game)); }

    // ---------------------------------------------------------------- the page

    private void draw() {
        drawn++; page.removeAllViews(); boxes.clear(); answers.clear();
        String ask = S.t("وش نلعب؟"); TextView title = text(ask, fit(display, ask, 104, 980), INK, display); title.setSingleLine(true); if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        page.addView(title, at(1000, 136, 110, 92));   // beside it are the two answers
        if (step == OFFER) {
            panel(null, S.t("نختار لكم لعبة؟"), S.t("قولوا كم أنتم، ويطلع لكم اللي يناسبكم. تلقونها آخر الألعاب"));
            row(new String[] {S.t("إيه، خلّوها معنا"), S.t("لا، نختار بأنفسنا")}, 0, i -> { GamePrefs.setPlayBox(this, i == 0); if (i != 0) { finish(); return; } step = evening != null ? GAME : 1; if (step == GAME) offer(false); else draw(); }, null);
            crowd(4, true);
        } else if (step == 1) {
            panel(null, S.t("كم أنتم؟"), S.t("عدّوا الكل، الكبار والصغار"));
            String[] n = new String[PlayRule.MANY]; for (int i = 1; i <= n.length; i++) n[i - 1] = i == n.length ? S.t("%s وأكثر", num(i)) : num(i);
            row(n, people - 1, i -> { if (i == 0) answered(1, false); else if (evening != null && evening.people > 1) answered(i + 1, evening.small); else { people = i + 1; step = 2; draw(); } }, i -> crowd(i + 1, false));
        } else if (step == 2) {
            panel(null, S.t("معكم صغار؟"), S.t("نختار لعبة يقدرون عليها"));
            row(new String[] {S.t("إيه، معنا صغار"), S.t("لا، كلنا كبار")}, evening != null && !evening.small ? 1 : 0, i -> answered(people, i == 0), i -> crowd(people, i == 0));
        } else if (evening != null && (step == NONE || game != null)) {
            answers();
            if (step == NONE) {
                panel(null, S.t("ما لقينا لعبة تناسبكم كلكم"), S.t("شوفوا كل الألعاب، واختاروا منها"));
                row(new String[] {S.t("كل الألعاب"), S.t("من جديد")}, 0, i -> { if (i == 0) finish(); else { step = 1; draw(); } }, null);
                return;
            }
            String name = ""; for (GameRegistry.Game g : GameRegistry.ALL) if (g.id.equals(game)) name = S.tv(g.name);
            panel(evening.people == 1 ? S.t("هذي تناسبك") : S.t("هذي تناسبكم"), name, remote() ? S.t("%s، وبدون جوال", time()) : S.t("%s، وبالجوالات", time()));
            crowd(Math.min(4, evening.people), evening.small);
            row(more ? new String[] {S.t("يلا"), S.t("غيرها"), S.t("كل الألعاب")} : new String[] {S.t("يلا"), S.t("كل الألعاب")}, 0, i -> { if (i == 0) open(); else if (i == 1 && more) offer(true); else finish(); }, null);
        }
    }
    private String time() {
        switch (GameRegistry.minutes(game)) { case 5: return S.t("خمس دقايق"); case 10: return S.t("عشر دقايق"); case 15: return S.t("ربع ساعة"); default: return S.t("ثلث ساعة"); }
    }
    /** what they answered, across from the title: ▲ reaches it and OK asks that again */
    private void answers() {
        LinearLayout l = new LinearLayout(this); l.setLayoutDirection(Dir.layout()); l.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, px(84), Gravity.END | Gravity.TOP); p.setMarginEnd(px(84)); p.topMargin = px(118); page.addView(l, p);
        int n = evening.people; List<String> s = new ArrayList<>();
        s.add(n == 1 ? S.t("شخص واحد") : n == 2 ? S.t("شخصين") : n == PlayRule.MANY ? S.t("%s وأكثر", num(n)) : S.t("%s أشخاص", num(n)));
        if (n > 1) s.add(evening.small ? S.t("معنا صغار") : S.t("بدون صغار"));
        for (int i = 0; i < s.size(); i++) {
            final int to = i + 1; TextView v = box(s.get(i), 42, 0, x -> { people = evening.people; step = to; draw(); }, null); v.setPadding(px(26), 0, px(26), px(6));
            answers.add(v); LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-2, -1); if (i > 0) vp.setMarginStart(px(8)); l.addView(v, vp);
        }
    }
    /** the wide glass box in the middle: a small line, the big one, the line under it, and the people at its other end */
    private void panel(String over, String big, String under) {
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(glass(PANEL, 40)); f.setClipToOutline(true); page.addView(f, at(1700, 480, 110, 290));
        float w = step == NONE ? 1560 : step == GAME || step == OFFER ? 640 : 600;
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_VERTICAL); l.setLayoutDirection(Dir.layout());
        l.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); l.setContentDescription((over == null ? "" : over + ": ") + big + ". " + under);
        if (over != null) l.addView(text(over, fit(medium, over, 36, w), SOFT, medium));
        TextView b = text(big, fit(display, big, 130, w), INK, display); b.setSingleLine(true); l.addView(b);
        // the offer says it in two or three lines
        TextView u = text(under, step == OFFER ? 38 : fit(medium, under, 40, w), DIM, medium); LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, -2); up.topMargin = px(14); l.addView(u, up);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), -1, Gravity.START); p.setMarginStart(px(70)); f.addView(l, p);
        crowd = new FrameLayout(this); crowd.setLayoutDirection(Dir.layout()); p = new FrameLayout.LayoutParams(px(simple ? 900 : 900 + 2 * ROOM), -1, Gravity.END); p.setMarginEnd(px(simple ? 60 : 60 - ROOM)); f.addView(crowd, p);
        crowd.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
    /** `n` of our people; the simple look has none: the number, or the game's sign */
    /** R-1577: the wider cut of a character (people.json, h: .92 of the picture, b: .77), so a raised fist is whole; the people are as large as before, and what is lower than the card's edge stays under it */
    private static final float WIDER = .92f / .77f, ROOM = 30;   // of the crowd's own place, on both sides, for the first's elbow and the last's shoulder
    private void crowd(int n, boolean small) {
        if (drawn < 0) return;   // the page is gone
        crowd.removeAllViews(); int now = drawn;
        if (simple) {
            if (step == OFFER) return;
            if (step != GAME) { TextView t = text(num(n) + (n == PlayRule.MANY ? "+" : ""), 300, INK, display); t.setTextDirection(View.TEXT_DIRECTION_LTR); crowd.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); return; }
            ImageView v = picture(); crowd.addView(v, new FrameLayout.LayoutParams(px(720), px(290), Gravity.CENTER)); String id = game; paint(v, () -> art.sign(id, px(720), true), now); return;
        }
        float w = Math.min(250, 900 / (1 + .85f * (n - 1)));
        for (int i = 0; i < n; i++) {
            boolean child = small && i % 2 == 1; String id = child ? LITTLE[i / 2] : BIG[i]; int who = GamePeople.look(GamePeople.index(id), GamePeople.tone(id));
            ImageView v = picture(); float h = w * GameArt.BOX_H / GameArt.BOX_W;
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w * WIDER), px(h * WIDER), Gravity.END | Gravity.BOTTOM); p.setMarginEnd(px((n - 1 - i) * w * .85f - w * (WIDER - 1) / 2 + ROOM)); p.bottomMargin = -px(w * .191f);
            crowd.addView(v, p); painter.execute(() -> { if (now != drawn) return; Bitmap b = art.person(who, GamePeople.WON, px(272)); runOnUiThread(() -> put(v, b, now)); });   // one size for all: the view makes it smaller
        }
    }
    private interface Paints { Bitmap run(); }
    private void paint(ImageView into, Paints make, int now) {
        painter.execute(() -> { if (now != drawn) return; Bitmap b = make.run(); runOnUiThread(() -> put(into, b, now)); });
    }
    private void put(ImageView into, Bitmap b, int now) { if (b != null && now == drawn && !b.isRecycled()) into.setImageBitmap(b); }
    private interface On { void at(int i); }
    /** the big boxes along the bottom, the focus on `first`; `seen` runs when one has the focus */
    private void row(String[] words, int first, On ok, On seen) {
        float gap = 22, w = (1700 - gap * (words.length - 1)) / words.length;
        for (int i = 0; i < words.length; i++) {
            final int k = i; TextView v = box(words[i], fit(medium, words[i], 44, w - 30), BOX, x -> ok.at(k), seen == null ? null : () -> seen.at(k)); v.setPadding(0, 0, 0, px(6));
            boxes.add(v); page.addView(v, at(w, 140, 110 + i * (w + gap), 862));
        }
        if (seen != null) seen.at(first);   // with a finger nothing has the focus
        View at = boxes.get(first); at.requestFocus();
        if (!at.isFocused()) at.post(() -> at.requestFocus());   // the page is not on the screen yet: a TV box made from a tablet's Android gives no focus before that
    }
    private TextView box(String s, float size, int fill, View.OnClickListener ok, Runnable seen) {
        TextView v = text(s, size, INK, medium); v.setGravity(Gravity.CENTER); v.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); v.setSingleLine(true); v.setFocusable(true); v.setOnClickListener(ok);
        v.setBackground(fill == 0 ? null : glass(fill, 28));
        v.setOnFocusChangeListener((x, on) -> { v.setTextColor(on ? DARK : INK); v.setBackground(on ? glass(INK, 28) : fill == 0 ? null : glass(fill, 28)); if (on && seen != null) seen.run(); });
        return v;
    }

    /** the arrows go along a line and between the two lines, and stop at their ends */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode(), dx = k == Dir.forwardKey() ? 1 : k == Dir.backKey() ? -1 : 0, dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN || boxes.isEmpty()) return true;
        View f = getCurrentFocus(); int at = answers.indexOf(f);
        if (at >= 0) { if (dy > 0) boxes.get(0).requestFocus(); else answers.get(Math.max(0, Math.min(answers.size() - 1, at + dx))).requestFocus(); }
        else if (dy < 0 && !answers.isEmpty()) answers.get(0).requestFocus();
        else if (dx != 0) boxes.get(Math.max(0, Math.min(boxes.size() - 1, boxes.indexOf(f) + dx))).requestFocus();
        return true;
    }

    // ---------------------------------------------------------------- small things

    private int px(float v) { return Math.round(v * scale); }
    private String num(int v) { return DigitsText.convert(String.valueOf(v), DigitsText.isLatin(new Prefs(this).digits())); }
    private FrameLayout.LayoutParams at(float w, float h, float x, float y) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.START | Gravity.TOP); p.setMarginStart(px(x)); p.topMargin = px(y); return p; }
    /** `size`, or what brings the words into one line `w` wide */
    private float fit(Typeface face, String s, float size, float w) { Paint p = new Paint(); p.setTypeface(face); p.setTextSize(size); float m = p.measureText(s); return m <= w ? size : size * w / m; }
    private TextView text(String s, float size, int color, Typeface face) {
        TextView v = new WordsText(this); v.setText(s); v.setTextColor(color); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale); v.setTypeface(face); v.setIncludeFontPadding(false);
        v.setTextDirection(Dir.text()); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); return v;
    }
    private ImageView picture() { ImageView v = new ImageView(this); v.setScaleType(ImageView.ScaleType.FIT_CENTER); return v; }
    private GradientDrawable glass(int fill, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(px(r)); return g; }
}
