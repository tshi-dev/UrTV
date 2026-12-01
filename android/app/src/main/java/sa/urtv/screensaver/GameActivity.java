package sa.urtv.screensaver;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The base of every family game played with one remote (docs/GAMES-KIT.md; the look is «ورقة», design/43 quiz-B*, taken from «الأسرع»). A game extends
 * this class, keeps its rules in a pure-Java engine and draws its screens with the blocks below on the 1920 x 1080 design (scaled to the screen, the
 * safe area is 96 px on every side): the green question block, the answer stamps with letter tabs, the tick timer, the sides' bar, the rank rows, the
 * podium, the quick setup chips. The base owns what every game must do the same way:
 * the screen stays on while the game is open; Back never quits a round, it opens the pause card (متابعة، إنهاء الجولة، الرئيسية) and stops the game's
 * clocks; HOME in the middle of a round does the same; the hand-over screen («غطّوا عيونكم») shows a secret to one person only; the language, the text
 * direction and the digits follow UrTV's settings; a low-RAM TV and «animations off» get no animation, a mid one no confetti.
 * A game implements: id(), draw(), onKey(), and, when it has them, onTick(), onPauseChanged(), onEndRound(), inPlay().
 */
public abstract class GameActivity extends Activity {
    /** the hand-over: a secret hides again by itself after this long, and the count before it shows */
    static final int HAND_HIDE_MS = 20000, HAND_COUNT_MS = 2000;
    /** the states of an answer stamp */
    static final int STAMP = 0, STAMP_FOCUS = 1, STAMP_RIGHT = 2, STAMP_WRONG = 3;
    static final String[] LETTERS_AR = {"أ", "ب", "ج", "د"}, LETTERS_EN = {"A", "B", "C", "D"};
    /** the kit's own words that are picked from a list (marked for the English table) */
    static final String[] ON_OFF = {S.n("لا"), S.n("نعم")}, SOUND_OPTS = {S.n("يعمل"), S.n("صامت")};
    private static final String[] TEAM_WORDS = {S.n("الصقور"), S.n("النجوم"), S.n("الأسود"), S.n("الواحة"), S.n("النخيل"), S.n("الفرسان"), S.n("الأمواج"), S.n("القمم"), S.n("الشهب"), S.n("الروّاد")};

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Map<String, Typeface> fonts = new HashMap<>();
    protected GameLook L; protected Prefs prefs; protected FrameLayout root; protected float scale;
    protected boolean en, rtl, latin, animate, confetti, sound; protected int tier;
    // the pause card and the hand-over, drawn over whatever the game shows
    private boolean pauseCard; private int pauseSel;
    // the how-to panel («!» on the start screen, the Menu key): drawn over the game, the clocks stopped
    private GameHowToView howtoView; private boolean howtoOpen; private int titleInset;
    private int hand; private String handName = "", handSecret = "", handNote = ""; private Runnable handDone; private long handAt; private TextView handCount;

    private final Runnable loop = new Runnable() {
        @Override public void run() { step(); h.postDelayed(this, 100); }
    };

    // ---------------------------------------------------------------- what a game gives

    /** the game's id in GameRegistry */
    protected abstract String id();
    /** the id the hub focuses next time (the hub's own id for the game; null: none is kept). The registry's games: id() */
    protected String lastId() { return id(); }
    /** draw the game's current screen (the root is empty) */
    protected abstract void draw();
    /** a key of the remote: `dx` is toward the end of the line (already turned for Arabic), `dy` down. Back during a round: call openPause(). */
    protected abstract void onKey(boolean back, boolean ok, int dx, int dy);
    /** ten times a second while the game is in front and neither the pause card nor the hand-over is up */
    protected void onTick(long now) { }
    /** the pause card opened (true) or closed: stop or resume the game's clocks */
    protected void onPauseChanged(boolean paused, long now) { }
    /** «إنهاء الجولة» on the pause card: end the round and show the result */
    protected void onEndRound() { }
    /** true while a round is being played: HOME then leaves the pause card up for the return */
    protected boolean inPlay() { return false; }

    // ---------------------------------------------------------------- the activity

    @Override protected void attachBaseContext(Context base) {
        Context e = S.wrap(base);
        if (S.en()) { super.attachBaseContext(e); return; }
        android.content.res.Configuration c = new android.content.res.Configuration(base.getResources().getConfiguration());
        c.setLocale(new java.util.Locale("ar")); c.setLayoutDirection(new java.util.Locale("ar"));
        super.attachBaseContext(base.createConfigurationContext(c));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);   // no screensaver and no sleep while a game is open
        prefs = new Prefs(this);
        L = GameLook.of(this);
        QuizActivity.applyLook(L);   // the shared views (check mark, confetti, ink letters) read the same colours
        latin = DigitsText.isLatin(prefs.digits()); en = S.en(); rtl = Dir.rtl();
        tier = Prefs.ramTier(this);
        float anim = 1f;
        try { anim = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f); } catch (RuntimeException ignored) { /* default */ }
        animate = tier != Prefs.RAM_LOW && anim > 0f;   // reduced motion (animations off) and low-RAM TVs: none
        confetti = animate && tier == Prefs.RAM_NORMAL;   // a mid TV keeps the small moves and drops the confetti
        sound = GamePrefs.sound(this);
        scale = getResources().getDisplayMetrics().widthPixels / 1920f;
        root = new FrameLayout(this);
        root.setLayoutDirection(Dir.layout());
        root.setBackgroundColor(L.paper);
        setContentView(root);
        String last = lastId();
        if (last != null) GamePrefs.setLast(this, last);
    }

    @Override protected void onResume() {
        super.onResume();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        h.removeCallbacks(loop); h.post(loop);
        redraw();
    }
    /** HOME or another app in front: a round is paused, and a secret on the screen goes back behind its pass screen */
    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacks(loop);
        if (hand > 1) { hand = 1; handCount = null; }
        if (inPlay() && !pauseCard && hand == 0) openPause();
    }

    private void step() {
        long now = System.currentTimeMillis();
        if (pauseCard || howtoOpen) return;
        if (hand == 2) {
            long left = HAND_COUNT_MS - (now - handAt);
            if (left <= 0) { hand = 3; handAt = now; redraw(); }
            else if (handCount != null) handCount.setText(num((int) ((left + 999) / 1000)));
            return;
        }
        if (hand == 3) { if (now - handAt >= HAND_HIDE_MS) { hand = 1; redraw(); } return; }   // a secret left on the screen hides by itself
        if (hand == 0) {
            if (phoneLobby && phones != null && phones.room.version() != phoneSeen) redraw();   // someone joined or left: the list is drawn again
            onTick(now);
        }
    }

    /** draw again: the pause card, the hand-over, or the game's own screen */
    protected final void redraw() {
        if (root == null) return;
        if (howtoOpen) { showHowTo(); return; }
        root.removeAllViews(); handCount = null;
        root.setBackgroundColor(L.paper);
        if (namesMode > 0) drawNames(); else if (pauseCard) drawPause(); else if (hand > 0) drawHand(); else draw();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_MENU) {   // Menu opens «طريقة اللعب» (and closes it); in a round the game is paused first, a secret on the screen keeps it closed
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (howtoOpen) closeHowTo();
                else if (howtoContent() != null && namesMode == 0 && hand == 0) { if (inPlay() && !pauseCard) openPause(); openHowTo(); }
            }
            return true;
        }
        int colour = k == KeyEvent.KEYCODE_PROG_RED ? 1 : k == KeyEvent.KEYCODE_PROG_GREEN ? 2 : k == KeyEvent.KEYCODE_PROG_YELLOW ? 3 : k == KeyEvent.KEYCODE_PROG_BLUE ? 4 : 0;
        if (colour != 0 && !howtoOpen && namesMode == 0 && !pauseCard && hand == 0) {   // the remote's colour keys: a game may use them as shortcuts (1 red, 2 green, 3 yellow, 4 blue)
            if (e.getAction() == KeyEvent.ACTION_DOWN) { if (onColourKey(colour)) { colourUsed = colour; return true; } }
            else if (colourUsed == colour) { colourUsed = 0; return true; }
        }
        boolean back = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        int dx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (rtl) dx = -dx;   // «next» is toward the end of the line: left in Arabic
        int dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (!(back || ok || dx != 0 || dy != 0)) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;   // the key is ours whole: its release never reaches another screen
        if (howtoOpen) { if (back) closeHowTo(); else if (dy != 0 && howtoView != null) howtoView.scroll(dy); return true; }   // the panel: Back closes, ▲ ▼ scroll
        if (namesMode > 0) keyNames(back, ok, dx, dy);
        else if (pauseCard) keyPause(back, ok, dy);
        else if (hand > 0) keyHand(back, ok);
        else if (!lobbyKey(ok, dx, dy)) onKey(back, ok, dx, dy);
        return true;
    }

    // ---------------------------------------------------------------- «طريقة اللعب» (docs/GAMES-KIT.md)

    /** what the panel says about this game: the registry's row by default; a game whose rules are in its data file may return the file's `howto` block (GameHowTo.fromJson). null = no «!» */
    protected GameHowTo.Content howtoContent() { return GameHowTo.of(GameRegistry.howto(id())); }
    protected final boolean howtoShown() { return howtoOpen; }
    protected final void openHowTo() { if (howtoOpen || howtoContent() == null) return; howtoOpen = true; redraw(); }
    private void closeHowTo() { howtoOpen = false; howtoView = null; redraw(); }
    private void showHowTo() {
        GameHowTo.Content c = howtoContent();
        if (c == null) { howtoOpen = false; redraw(); return; }
        root.removeAllViews(); handCount = null; root.setBackgroundColor(L.paper);
        howtoView = new GameHowToView(this, c, gameName(), L, scale, rtl, en, latin, display(), font("Thmanyah-Medium"));
        root.addView(howtoView, new FrameLayout.LayoutParams(-1, -1));
    }

    // ---------------------------------------------------------------- the pause card

    /** Back during a round: the card, and the clocks stop */
    protected final void openPause() {
        if (pauseCard) return;
        pauseCard = true; pauseSel = 0;
        onPauseChanged(true, System.currentTimeMillis());
        redraw();
    }
    protected final boolean paused() { return pauseCard; }
    private void closePause() { pauseCard = false; onPauseChanged(false, System.currentTimeMillis()); redraw(); }

    private void drawPause() {
        title(S.t("اللعبة متوقفة"), gameName());
        String[] labels = {S.t("متابعة"), S.t("إنهاء الجولة"), S.t("الرئيسية")};
        for (int i = 0; i < 3; i++) root.addView(button(labels[i], pauseSel == i), at(640, 104, 96, 260 + i * 128));
        hints("▲ ▼", S.t("الاختيار"), S.t("رجوع"), S.t("متابعة"));
    }
    private void keyPause(boolean back, boolean ok, int dy) {
        if (back) { closePause(); return; }
        if (dy != 0) { pauseSel = Math.max(0, Math.min(2, pauseSel + dy)); redraw(); return; }
        if (!ok) return;
        if (pauseSel == 0) closePause();
        else if (pauseSel == 1) { pauseCard = false; cancelHandOver(); onPauseChanged(false, System.currentTimeMillis()); onEndRound(); redraw(); }   // a hand-over that was up goes with the round
        else finish();
    }

    // ---------------------------------------------------------------- the hand-over («غطّوا عيونكم»)

    /**
     * One person must see `secret` and the others must not (games/COMMON.md). The pass screen names who takes the remote; OK, a two-second count, the
     * secret alone and large; OK hides it and runs `done`. Back on the secret hides it first; a secret left up hides by itself; never two secrets at once.
     * `note` is a short line under the secret (may be empty).
     */
    protected final void handOver(String name, String secret, String note, Runnable done) {
        handName = name; handSecret = secret; handNote = note == null ? "" : note; handDone = done; hand = 1;
        redraw();
    }
    protected final boolean handingOver() { return hand > 0; }
    /** drop a hand-over without showing its secret and without running its `done` (the round ended, the game moved on); the caller redraws */
    protected final void cancelHandOver() { hand = 0; handDone = null; handCount = null; handSecret = ""; }

    private void drawHand() {
        if (hand == 3) {
            title(handName, S.t("لك وحدك"));
            TextView w = centered(handSecret, handSecret.length() <= 12 ? 200 : handSecret.length() <= 24 ? 136 : 96, L.ink, true); w.setMaxLines(2);
            root.addView(w, at(1728, 440, 96, 300));
            if (!handNote.isEmpty()) root.addView(centered(handNote, 48, L.ink(0xCC), false), at(1728, 72, 96, 760));
            hints(S.t("اختيار"), S.t("أخفِ الكلمة"));
            return;
        }
        root.setBackgroundColor(L.deep);
        root.addView(centered(S.t("سلّموا الريموت إلى %s", handName), 128, L.onDeep, true), at(1728, 180, 96, 220));
        root.addView(centered(S.t("الباقين: غطّوا عيونكم"), 72, L.saff, true), at(1728, 110, 96, 430));
        if (hand == 2) { handCount = centered(num(HAND_COUNT_MS / 1000), 200, L.onDeep, true); root.addView(handCount, at(1728, 260, 96, 600)); }
        else root.addView(focusCard(S.t("أنا جاهز"), 44, true), at(640, 120, 640, 660));
    }
    private void keyHand(boolean back, boolean ok) {
        if (hand == 3) {
            if (back) { hand = 1; redraw(); }   // hidden first; the next Back is the pause card
            else if (ok) { hand = 0; Runnable d = handDone; handDone = null; if (d != null) d.run(); redraw(); }
        } else if (hand == 1) {
            if (back) openPause();
            else if (ok) { hand = 2; handAt = System.currentTimeMillis(); redraw(); }
        }
    }

    // ---------------------------------------------------------------- small helpers

    protected final int px(float v) { return Math.round(v * scale); }
    protected final Typeface font(String n) {
        Typeface t = fonts.get(n);
        if (t == null) { try { t = Typeface.createFromAsset(getAssets(), "fonts/" + n + ".otf"); } catch (RuntimeException e) { t = Typeface.DEFAULT; } fonts.put(n, t); }
        return t;
    }
    protected final Typeface display() { return font("ThmanyahDisplay-Bold"); }
    /** a number in the person's digits */
    protected final String num(int v) { return DigitsText.convert(String.valueOf(v), latin); }
    /** an Arabic text of the data in the person's digits (the English text is left as it is) */
    protected final String digits(String s) { return en ? s : DigitsText.convert(s, latin); }
    /** the small line of the setup page's title: «جهّز اللعبة»; a screen that a game opens for its remote way says that instead (docs/games/PLAY-MODES.md) */
    protected String setupLine() { return S.t("جهّز اللعبة"); }
    protected String gameName() { GameRegistry.Game g = GameRegistry.byId(id()); return g == null ? "" : S.tv(g.name); }
    protected final void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    /** one of the existing tones (QuizSound.TICK, CHIME, LOW, FANFARE), when the sound chip is on */
    protected final void play(int which) { QuizSound.play(sound, which); }
    protected final String letter(int i) { return en ? LETTERS_EN[i % 4] : LETTERS_AR[i % 4]; }
    /** the default names of `n` sides, in UrTV's language */
    protected final String[] teamNames(int n) { String[] v = new String[n]; for (int i = 0; i < n; i++) v[i] = S.tv(GameScore.TEAMS[i % GameScore.MAX]); return GameNames.resolve(GamePrefs.names(this, "teams"), v, latin); }
    /** the players' names: what the people wrote on this TV, else «لاعب 1», «لاعب 2» */
    protected final String[] playerNames(int n) { String[] v = new String[n]; for (int i = 0; i < n; i++) v[i] = S.t("لاعب %s", num(i + 1)); return GameNames.resolve(GamePrefs.names(this, "players"), v, latin); }
    /** a game with names to write says which kind ("teams" or "players") and how many now; the ready screen then has a «الأسماء» button beside «ابدأ» */
    protected String namesKind() { return null; }
    protected int namesCount() { return 0; }

    /** a view placed on the 1920 x 1080 design: x from the start edge (the right in Arabic), y from the top; a negative width or height fills */
    protected final FrameLayout.LayoutParams at(float w, float hgt, float x, float y) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w < 0 ? -1 : px(w), hgt < 0 ? -1 : px(hgt), Gravity.START | Gravity.TOP);
        p.setMarginStart(px(x)); p.topMargin = px(y);
        return p;
    }
    /** the same, x from the end edge */
    protected final FrameLayout.LayoutParams atEnd(float w, float hgt, float x, float y) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(hgt), Gravity.END | Gravity.TOP);
        p.setMarginEnd(px(x)); p.topMargin = px(y);
        return p;
    }
    protected final View rect(int fill) { View v = new View(this); v.setBackgroundColor(fill); return v; }
    private GradientDrawable shape(int fill, int stroke, float strokePx, boolean dashed) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        if (strokePx > 0) { if (dashed) g.setStroke(px(strokePx), stroke, px(14), px(10)); else g.setStroke(px(strokePx), stroke); }
        return g;
    }
    /** a square-cornered box: a fill and an ink line (dashed for «not offered» and «wrong») */
    protected final View box(int fill, int stroke, float strokePx, boolean dashed) { View v = new View(this); v.setBackground(shape(fill, stroke, strokePx, dashed)); return v; }
    /** the same as a container */
    protected final FrameLayout stamp(int fill, int stroke, float strokePx, boolean dashed) { FrameLayout f = new FrameLayout(this); f.setBackground(shape(fill, stroke, strokePx, dashed)); return f; }
    /** words: `display` is the heavy face (titles, answers, numbers), else the text face */
    protected final TextView text(CharSequence s, float size, int color, boolean display) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextColor(color); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        v.setTypeface(font(display ? "ThmanyahDisplay-Bold" : "Thmanyah-Medium"));
        v.setIncludeFontPadding(false); v.setTextDirection(Dir.text()); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return v;
    }
    protected final TextView centered(CharSequence s, float size, int color, boolean display) { TextView v = text(s, size, color, display); v.setGravity(Gravity.CENTER); v.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); return v; }
    /** one letter in the middle of a tile or a key by its INK (GlyphCentre), not by the font's line box: tall and tailed letters sit in the middle too, on every state (typing, coloured, the keys) */
    protected final GlyphView glyph(String s, float size, int color) { return new GlyphView(this, s, size * scale, color, font("ThmanyahDisplay-Bold")); }
    static final class GlyphView extends View {
        private String s; private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private final android.graphics.Rect ink = new android.graphics.Rect();
        GlyphView(Context c, String s, float px, int color, Typeface face) {
            super(c); this.s = s; paint.setTextSize(px); paint.setColor(color); paint.setTypeface(face); paint.setTextAlign(android.graphics.Paint.Align.LEFT);
            paint.getTextBounds(s, 0, s.length(), ink); setContentDescription(s);
        }
        /** another letter in the same tile (a spinning wheel) */
        void set(String letter) { s = letter; paint.getTextBounds(s, 0, s.length(), ink); setContentDescription(s); invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float[] at = GlyphCentre.origin(ink.left, ink.top, ink.right, ink.bottom, getWidth(), getHeight());
            cv.drawText(s, at[0], at[1], paint);
        }
    }
    /** a text cut with «…» so that it fits `maxW` design pixels at `size` in the heavy face */
    protected final String clip(String s, float size, float maxW) {
        android.graphics.Paint paint = new android.graphics.Paint(); paint.setTypeface(display()); paint.setTextSize(size * scale);
        if (paint.measureText(s) <= maxW * scale) return s;
        String cut = s;
        while (cut.length() > 1 && paint.measureText(cut + "…") > maxW * scale) cut = cut.substring(0, cut.length() - 1);
        return cut.trim() + "…";
    }
    /** the width of a text in design pixels at `size` in the heavy face */
    protected final float measure(String s, float size) { android.graphics.Paint paint = new android.graphics.Paint(); paint.setTypeface(display()); paint.setTextSize(size * scale); return paint.measureText(s) / scale; }
    /** a size by length: `big` up to `a` characters, `mid` up to `b`, else `small` */
    protected final int sizeFor(String s, int big, int mid, int small, int a, int b) { return s.length() <= a ? big : s.length() <= b ? mid : small; }

    // ---------------------------------------------------------------- the blocks

    /** the green block across the top, `hgt` design pixels high */
    protected final void band(float hgt) { root.addView(rect(L.deep), at(-1, hgt, 0, 0)); }
    /** a screen's title in a 200 px block: the big words, and a small saffron line at the end side (may be null) */
    protected final void title(String big, String small) {
        band(200);
        root.addView(text(big, 96, L.onDeep, true), at(1100, 130, 96, 40));   // 14 px higher than before: the tails and the dots under ب ج ع clear the band's edge (a taller or padded line box CLIPPED the dots: shot of 24b2b06c)
        if (small != null) { TextView s = text(small, 40, L.saff, false); s.setGravity(Gravity.END); s.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(s, atEnd(700, 56, 96 + titleInset, 84)); }
    }
    /** the bottom line: pairs of (key, what it does), so every screen says its next key in words */
    protected final void hints(String... kv) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(Dir.layout());
        for (int i = 0; i + 1 < kv.length; i += 2) {
            TextView key = centered(kv[i], 30, L.ink, false); key.setBackgroundColor(L.ink(0x24)); key.setPadding(px(16), 0, px(16), 0); key.setMinWidth(px(64));
            TextView w = text(kv[i + 1], 32, L.ink, false); w.setAlpha(.85f);
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-2, px(48)); kp.setMarginEnd(px(12));
            row.addView(key, kp);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-2, px(48)); wp.setMarginEnd(px(48)); w.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(w, wp);
        }
        root.addView(row, at(-1, 48, 96, 978));
    }
    /** a button: ink line, filled with ink when it has the focus */
    protected final TextView button(String label, boolean focused) {
        TextView v = centered(label, 44, focused ? L.onInk : L.ink, true);
        v.setSingleLine(true);
        v.setBackground(shape(focused ? L.ink : L.tile, L.ink, 6, false));
        return v;
    }
    /** a row of buttons from the start edge at `y`; the one at `sel` has the focus */
    protected final void buttons(String[] labels, int sel, float w, float y) {
        for (int i = 0; i < labels.length; i++) root.addView(button(labels[i], sel == i), at(w, 104, 96 + i * (w + 24), y));
    }

    /** the question block: the green block `hgt` high, a saffron line above (`meta`: «السؤال 3 من 10», whose turn) and the big words; returns the words' view */
    protected final TextView question(String meta, CharSequence words, float hgt) {
        band(hgt);
        if (meta != null) root.addView(text(meta, 40, L.saff, true), at(1400, 56, 96, 54));
        String s = words.toString();
        float boxH = hgt - 228;
        TextView q = text(words, fitSize(words, sizeFor(s, 104, 88, 72, 40, 70) - (s.length() > 110 ? 12 : 0), 1330, boxH, 3), L.onDeep, true);
        q.setMaxLines(3); q.setLineSpacing(0, .98f); q.setEllipsize(android.text.TextUtils.TruncateAt.END);
        root.addView(q, at(1330, boxH, 96, 128));
        return q;
    }

    /**
     * The biggest size (design pixels, down from `size`, never under 40) at which `words` stands in a box `w` x `h` design pixels in the heavy face with no line cut: a TextView
     * clips what is taller than its box, which cut the dots of a big letter and the line under a short block (the time bar's ticks sit right under it). The kit's one answer, so no game clips.
     */
    protected final float fitSize(CharSequence words, float size, float w, float h, int maxLines) {
        android.text.TextPaint paint = new android.text.TextPaint(); paint.setTypeface(display());
        for (float f = size; f > 40; f -= 4) {
            paint.setTextSize(f * scale);
            android.text.StaticLayout lay = new android.text.StaticLayout(words, paint, Math.max(1, px(w)), android.text.Layout.Alignment.ALIGN_NORMAL, .98f, 0, false);
            if (lay.getLineCount() <= maxLines && lay.getHeight() <= px(h)) return f;
        }
        return 40;
    }

    /**
     * A statement with one word hidden: `words` holds `mark` (three underscores) once. Hidden, the place is a dashed box as wide as the word (with `hint`
     * inside when given, the first letter); shown, the word stands there in saffron. Give the result to `question`.
     */
    protected final CharSequence blanked(String words, String mark, String word, String hint, boolean shown) {
        int at = words.indexOf(mark);
        if (at < 0) return words;
        if (shown) {
            android.text.SpannableString sp = new android.text.SpannableString(words.substring(0, at) + word + words.substring(at + mark.length()));
            sp.setSpan(new android.text.style.ForegroundColorSpan(L.saff), at, at + word.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return sp;
        }
        android.text.SpannableString sp = new android.text.SpannableString(words);
        sp.setSpan(new BlankSpan(Math.max(3, Math.min(10, word.length())), hint == null ? "" : hint, L.onDeep, L.saff, px(5)), at, at + mark.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }
    /** the dashed box that stands for the hidden word */
    static final class BlankSpan extends android.text.style.ReplacementSpan {
        private final int letters, line, hintColor; private final String hint; private final float stroke;
        BlankSpan(int letters, String hint, int line, int hintColor, float stroke) { this.letters = letters; this.hint = hint; this.line = line; this.hintColor = hintColor; this.stroke = stroke; }
        @Override public int getSize(android.graphics.Paint p, CharSequence t, int s, int e, android.graphics.Paint.FontMetricsInt fm) { return Math.round(p.getTextSize() * (0.5f * letters + 0.6f)); }
        @Override public void draw(android.graphics.Canvas cv, CharSequence t, int s, int e, float x, int top, int y, int bottom, android.graphics.Paint p) {
            float size = p.getTextSize(), w = size * (0.5f * letters + 0.6f), pad = size * 0.12f;
            android.graphics.Paint q = new android.graphics.Paint(p);
            q.setStyle(android.graphics.Paint.Style.STROKE); q.setStrokeWidth(stroke); q.setColor(line);
            q.setPathEffect(new android.graphics.DashPathEffect(new float[]{stroke * 3, stroke * 2}, 0));
            cv.drawRect(x + pad, y - size * 0.82f, x + w - pad, y + size * 0.22f, q);
            if (!hint.isEmpty()) {
                android.graphics.Paint h2 = new android.graphics.Paint(p); h2.setColor(hintColor); h2.setTextAlign(android.graphics.Paint.Align.CENTER);
                cv.drawText(hint, x + w / 2f, y, h2);
            }
        }
    }

    /** the timer: a saffron box with the seconds at the end side of the block and one tick per second under the words; `set` each tick of the clock */
    protected final class TickTimer {
        private final TextView numView; private final List<View> ticks = new ArrayList<>(); private final int total; private int shown = -1;
        TickTimer(int totalSeconds, float ticksY) {
            total = Math.max(1, totalSeconds);
            FrameLayout tm = stamp(L.saff, 0, 0, false);
            numView = centered("", 128, L.onSaff, true);
            tm.addView(numView, new FrameLayout.LayoutParams(-1, -1));
            root.addView(tm, atEnd(232, 200, 96, 54));
            int n = Math.min(total, 30);   // 30 ticks at most fit the line; a longer clock shares them
            float tw = (1728 - (n - 1) * 12) / (float) n;
            for (int i = 0; i < n; i++) { View v = rect(L.tickOff); root.addView(v, at(tw, 28, 96 + i * (tw + 12), ticksY)); ticks.add(v); }
        }
        /** the seconds left; the last five are coral with the tick sound */
        void set(int seconds) {
            if (seconds == shown) return;
            shown = seconds;
            numView.setText(num(seconds));
            int on = (int) Math.ceil(seconds * (double) ticks.size() / total);
            for (int i = 0; i < ticks.size(); i++) ticks.get(i).setBackgroundColor(i < on ? (seconds <= 5 ? L.pink : L.saff) : L.tickOff);
            if (seconds > 0 && seconds <= 5) play(QuizSound.TICK);
        }
    }

    /** an answer stamp: an ink-lined tile with a letter tab at the start; right = green, wrong = flat and dashed */
    protected final FrameLayout answer(String tab, String words, int state) {
        boolean right = state == STAMP_RIGHT, wrong = state == STAMP_WRONG, focus = state == STAMP_FOCUS;
        FrameLayout st = stamp(right ? L.ok : wrong ? L.paper : focus ? L.saff : L.tile, wrong ? L.ink(0x59) : L.ink, wrong ? 4 : focus ? 12 : 6, wrong);
        st.addView(rect(wrong ? L.ink(0x99) : L.ink), new FrameLayout.LayoutParams(px(96), px(96), Gravity.START | Gravity.TOP));
        QuizActivity.InkLetter lt = new QuizActivity.InkLetter(this, tab, 64 * scale, L.onInk, display()); lt.setAlpha(wrong ? .6f : 1f);   // centred on the glyph's ink
        st.addView(lt, new FrameLayout.LayoutParams(px(96), px(96), Gravity.START | Gravity.TOP));
        TextView a = text(words, sizeFor(words, 68, 56, 44, 16, 30) - (words.length() > 50 ? 6 : 0), right ? L.onDeep : wrong ? L.ink(0x73) : focus ? L.onSaff : L.ink, true);
        a.setMaxLines(3); a.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2, Gravity.START | Gravity.CENTER_VERTICAL); tp.setMarginStart(px(136)); tp.setMarginEnd(px(28));
        st.addView(a, tp);
        return st;
    }

    /** the sides' bar: one tile per side (colour square, name, points), the side whose turn it is filled with ink; 88 px high at `y`.
     *  From seven sides on a tile is too narrow for a name at a readable size: the colour square and the points only. */
    protected final void sidesBar(GameScore s, String[] names, int turn, float y) { scoreBarH(s, names, turn, y, 88); }

    /** a card whose focus is scale and shadow only (the fill and the line stay as they are): the look of the one-remote modes (docs/GAMES-REMOTE.md) */
    protected final TextView focusCard(String label, float size, boolean focused) {
        TextView v = centered(label, size, L.ink, true); v.setSingleLine(true);
        v.setBackground(shape(L.tile, L.ink, 6, false));
        if (focused) { v.setScaleX(1.06f); v.setScaleY(1.06f); v.setElevation(px(24)); }
        return v;
    }
    /** the sides' bar with each score in its own cell (a rule, the number big, «نقطة» small under it), so a name and its score never touch; the side whose turn it is stands out by scale and shadow; 112 px high at `y` */
    protected final void scoreBar(GameScore s, String[] names, int turn, float y) { scoreBarH(s, names, turn, y, 112); }
    /** the same bar `h` high (88 in the old games' layouts: the «نقطة» label is left out under 112, the cell and its rule stay) */
    private void scoreBarH(GameScore s, String[] names, int turn, float y, float h) {
        float gap = 16, w = Math.min(560, (1728 - (s.n - 1) * gap) / s.n); boolean small = s.n > 4;
        for (int i = 0; i < s.n; i++) {
            LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setBackground(shape(L.tile, L.ink, 4, false));
            t.addView(rect(L.sides[i % L.sides.length]), new LinearLayout.LayoutParams(-1, px(h >= 112 ? 16 : 12)));
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(Dir.layout());
            TextView nm = centered(s.n > 6 ? "" : clip(names[i], small ? 30 : 40, w - (small ? 130 : 180)), small ? 30 : 40, L.ink, true); nm.setSingleLine(true);
            row.addView(nm, new LinearLayout.LayoutParams(0, -1, 1f));
            row.addView(rect(L.ink), new LinearLayout.LayoutParams(px(4), -1));
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
            TextView sc = centered(num(s.points[i]), small ? 44 : 52, L.ink, true); sc.setTextDirection(View.TEXT_DIRECTION_LTR); sc.setIncludeFontPadding(false);
            cell.addView(sc, new LinearLayout.LayoutParams(-2, -2));
            if (!small && h >= 112) cell.addView(centered(S.t("نقطة"), 22, L.ink(0xA6), false), new LinearLayout.LayoutParams(-2, -2));
            row.addView(cell, new LinearLayout.LayoutParams(px(small ? 90 : 130), -1));
            t.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
            if (i == turn) { t.setScaleX(1.06f); t.setScaleY(1.06f); t.setElevation(px(24)); }
            root.addView(t, at(w, h, 96 + i * (w + gap), y));
        }
    }

    /** the rank rows from y 236: the place as a big numeral in an ink box (saffron for first), the side, what it just won («+10») and its total; shared places */
    protected final void board(GameScore s, String[] names, boolean withLast) {
        boolean small = s.n > 5, tiny = s.n > 8;   // 5 rows of 128, 8 of 80, 10 of 64: the last row always ends above y 960
        int hgt = tiny ? 64 : small ? 80 : 128; float step = tiny ? 72 : small ? 90 : 142, big = tiny ? 44 : small ? 56 : 88, nameSize = tiny ? 36 : small ? 44 : 64;
        int[] order = s.ranked();
        for (int i = 0; i < order.length; i++) {
            int side = order[i], rank = s.rank(side);
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setLayoutDirection(Dir.layout());
            row.setBackground(shape(L.tile, L.ink, 6, false));
            row.setPadding(px(6), px(6), px(6), px(6));   // the children stand inside the 6 px line
            TextView rk = centered(num(rank), big, rank == 1 ? L.onSaff : L.onInk, true); rk.setBackgroundColor(rank == 1 ? L.saff : L.ink);
            row.addView(rk, new LinearLayout.LayoutParams(px(128 - 6), px(hgt - 12)));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(px(20), px(tiny ? 36 : small ? 44 : 64)); sp.setMarginStart(px(32)); sp.setMarginEnd(px(24));
            row.addView(box(L.sides[side % L.sides.length], L.ink, 3, false), sp);
            TextView nm = text(names[side], nameSize, L.ink, true); nm.setSingleLine(true); nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
            if (withLast && s.last[side] > 0) {
                TextView d = centered("⁦+" + num(s.last[side]) + "⁩", small ? 36 : 44, L.ok, true); d.setTextDirection(View.TEXT_DIRECTION_LTR);   // «+10», the plus on the left in both languages
                row.addView(d, new LinearLayout.LayoutParams(px(170), -2));
            }
            TextView sc = text(num(s.points[side]), big, L.ink, true); sc.setTextDirection(View.TEXT_DIRECTION_LTR); sc.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); sc.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(px(280), -2); cp.setMarginEnd(px(32));
            row.addView(sc, cp);
            root.addView(row, at(1728, hgt, 96, 236 + i * step));
        }
    }

    /** the three buttons of every end screen */
    protected final String[] endLabels() { return new String[]{S.t("العب مرة أخرى"), S.t("تغيير الإعدادات"), S.t("خروج")}; }

    /** the end: «خلصت اللعبة», who won (or a tie, or nobody), the three buttons (`sel` has the focus), the podium of the first three and the fanfare's confetti */
    protected final void podium(GameScore s, String[] names, int sel) {
        int[] r = s.ranked();
        String small = s.n == 1 ? S.t("%s نقطة", num(s.points[0])) : s.nobody() ? S.t("لا فائز هذه المرة") : s.tie() ? S.t("تعادل في المركز الأول") : S.t("الفائز: %s", names[r[0]]);
        title(S.t("خلصت اللعبة"), small);
        buttons(endLabels(), sel, 520, 232);
        int[] cols = {L.ok, L.saff, 0xFFF08A6E}; float[] hs = {512, 400, 300}; int[] place = {1, 0, 2};   // 1st tallest and in the middle; on the screen 2nd, 1st, 3rd
        for (int k = 0; k < 3; k++) {
            int pi = place[k];
            if (pi >= r.length) continue;
            int side = r[pi];
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            LinearLayout nameBar = new LinearLayout(this); nameBar.setOrientation(LinearLayout.HORIZONTAL); nameBar.setGravity(Gravity.CENTER_VERTICAL); nameBar.setBackgroundColor(L.ink); nameBar.setPadding(px(32), 0, px(32), 0); nameBar.setLayoutDirection(Dir.layout());
            TextView nm = text(clip(names[side], 56, 380), 56, L.onInk, true); nm.setSingleLine(true);
            nameBar.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView sc = text(num(s.points[side]), 48, L.saff, false); sc.setTextDirection(View.TEXT_DIRECTION_LTR); nameBar.addView(sc);
            col.addView(nameBar, new LinearLayout.LayoutParams(-1, px(96)));
            FrameLayout blk = stamp(cols[pi], L.ink, 6, false);
            blk.addView(centered(num(s.rank(side)), Math.min(340, hs[pi] * .75f), L.onSaff, true), new FrameLayout.LayoutParams(-1, -1));
            col.addView(blk, new LinearLayout.LayoutParams(-1, px(hs[pi])));
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(px(576), -2, Gravity.LEFT | Gravity.BOTTOM); cp.leftMargin = px(96 + k * 576); cp.bottomMargin = px(120);   // the blocks stand on y 960, inside the safe area
            root.addView(col, cp);
        }
        if (confetti && !s.nobody()) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }

    // ---------------------------------------------------------------- the quick setup

    /** the one-remote screen opened from a phone game's setup: the choices already made go along (count, time, for kids, level), so nothing is asked twice */
    protected final android.content.Intent remoteIntent(Class<?> to, GameChips c) {
        android.content.Intent in = new android.content.Intent(this, to);
        for (String k : new String[] {"count", "time", "kids", "level"}) if (c.get(k) != null) in.putExtra(k, c.picked(k));
        return in;
    }
    /** «ريموت واحد» is picked on the first row «كيف تلعبون؟» of a phone game that has a one-remote way (docs/GAMES-REMOTE.md): the game then plays on the one remote */
    protected final boolean remoteOn(GameChips c) { return c.get("phones") != null && c.picked("phones") == 0; }
    /** the chips every game shares: «الصوت» (one switch for all the remote-only games) */
    protected final GameChips soundChip(GameChips c) { c.add("sound", S.t("الصوت"), new String[]{S.tv(SOUND_OPTS[0]), S.tv(SOUND_OPTS[1])}, 0); c.get("sound").picked = sound ? 0 : 1; return c; }
    /** the chips of last time for this game (call after every add) */
    protected final GameChips remembered(GameChips c) { c.load(GamePrefs.chips(this, id())); if (c.get("sound") != null) c.get("sound").picked = sound ? 0 : 1; c.first("phones"); phoneRows(c); c.row = c.rows.size(); return c; }
    /** the tag's words for `GameRegistry.way`: «ريموت», «ريموت أو جوالات», «جوالات» (one quiet outlined style on the list's tile and on the setup page) */
    static String wayWord(int way) { return way == 2 ? S.t("جوالات") : way == 1 ? S.t("ريموت أو جوالات") : S.t("ريموت"); }
    /** the first row of the older games, «كيف تلعبون؟»: one remote or the phones; kept per game like every chip (add it before `remembered`) */
    protected final GameChips modeChip(GameChips c) { return modeChip(c, 0); }
    /** the same with its default: «جوالات» (1) for the party games, which were phone games first and keep that default, «ريموت واحد» (0) for the older games */
    protected final GameChips modeChip(GameChips c, int def) { return c.add("phones", S.t("كيف تلعبون؟"), new String[]{S.t("ريموت واحد"), S.t("جوالات")}, def); }
    /** the rows that do not apply while the phones play (the phones decide how many players there are): their keys */
    protected String[] phoneHidden() { return new String[0]; }
    /** the game's way out of the phone room: starts the same game on the one remote (null = it has no remote way, only phones) */
    protected Runnable remoteWay() { return null; }
    private void phoneRows(GameChips c) { boolean ph = c.picked("phones") == 1; for (String k : phoneHidden()) c.hide(k, ph); c.names = namesKind() != null && !ph; }

    /** the ready screen: up to seven rows of chips (tighter from the seventh) and the big start button, which has the focus when the screen opens (OK starts with last time's choices) */
    protected final void setup(GameChips c, String startLabel) {
        c.hasHelp = howtoContent() != null;
        titleInset = (c.hasHelp ? 80 : 0) + 168;   // the small line makes room for the «!» at the end corner
        title(gameName(), setupLine());
        titleInset = 0;
        if (c.hasHelp) {   // the «!»: a small mark at the top end corner, quiet like a hint key; with the focus the same size in a saffron ring
            if (c.help) root.addView(box(0, L.saff, 6, false), atEnd(64, 64, 88, 62));
            TextView mark = centered("!", 34, L.ink, true); mark.setBackground(shape(L.tile, L.ink, 4, false));
            root.addView(mark, atEnd(48, 48, 96, 70));
        }
        {   // how this game is played, in a word at the end corner (left of the «!»): the same quiet outlined tag as on the list's tile
            GameChips.Row ph = c.get("phones");
            int way = GameRegistry.needsPhones(id()) ? 2 : ph == null ? 0 : ph.picked == 1 ? 2 : 0;
            if (ph == null) {   // a game with the row «كيف تلعبون؟» says it there, not twice (UI review)
                TextView tag = centered(wayWord(way), 30, L.ink, true); tag.setSingleLine(true);
                tag.setBackground(shape(L.tile, L.ink, 3, false));
                root.addView(tag, atEnd(way == 2 ? 168 : 144, 48, c.hasHelp ? 168 : 96, 70));
            }
        }
        phoneRows(c);
        java.util.List<Integer> vis = c.shown();
        int n = vis.size();
        float y = n > 6 ? 224 : 232, gap = 12;
        float rowH = Math.min(88, Math.max(56, (840 - y) / Math.max(1, n) - gap)), step = rowH + gap;   // every row fits above the start button (down to 56 px), so «الصوت» is never under the fold
        int fit = Math.max(1, (int) ((840 - y) / step + 0.02f));   // the rows that stand above the start button (it begins at 856): nothing hides behind it
        int cur = c.row < c.rows.size() ? Math.max(0, vis.indexOf(c.row)) : n, ws = c.scroll;
        if (cur < n) { if (cur < ws) ws = cur; if (cur >= ws + fit) ws = cur - fit + 1; }
        ws = Math.max(0, Math.min(ws, Math.max(0, n - fit))); c.scroll = ws;
        for (int r = ws; r < Math.min(n, ws + fit); r++) y = chipRow(c, vis.get(r), y, rowH, gap);
        if (ws > 0) root.addView(centered("▲", 36, L.ink(0xCC), true), at(64, 48, 1760, 188));            // more rows above
        if (ws + fit < n) root.addView(centered("▼", 36, L.ink(0xCC), true), at(64, 48, 1760, 806));       // more rows below
        root.addView(button(startLabel, c.onButton() && c.btn == 0 && !c.help), at(640, 104, 96, 856));
        if (c.names) root.addView(button(S.t("الأسماء"), c.onButton() && c.btn == 1 && !c.help), at(480, 104, 96 + 640 + 24, 856));
        if (c.help) hints(S.t("اختيار"), S.t("طريقة اللعب"), "▼", S.t("الإعدادات"), S.t("رجوع"), S.t("الألعاب"));
        else hints("▲ ▼", S.t("السطر"), "◀ ▶", S.t("الاختيار"), S.t("اختيار"), c.onButton() ? (c.btn == 1 ? S.t("الأسماء") : startLabel) : S.t("تأكيد"), S.t("رجوع"), S.t("الألعاب"));
    }
    /** one row: the label at the start, then the chips, as wide as their words; picked = saffron, the focus = ink, not offered = dashed */
    private float chipRow(GameChips c, int r, float y, float hgt, float gap) {
        GameChips.Row row = c.rows.get(r);
        float cx = 420, avail = 1728 - (cx - 96);
        root.addView(text(row.label, Math.min(44, hgt * 0.55f), L.ink, true), at(300, hgt, 96, y + 8));
        android.graphics.Paint paint = new android.graphics.Paint(); paint.setTypeface(display());
        float f = Math.max(30, Math.min(40, hgt * 0.5f)); float[] w = new float[row.opts.length]; float total;
        do {
            paint.setTextSize(f * scale); total = 14 * (row.opts.length - 1);
            for (int i = 0; i < row.opts.length; i++) { w[i] = Math.max(112, paint.measureText(row.opts[i]) / scale + 56); total += w[i]; }
            if (total > avail) f -= 2;
        } while (total > avail && f > 26);
        float x = cx;
        for (int i = 0; i < row.opts.length; i++) {
            boolean off = row.off[i], focus = !c.help && c.row == r && c.col == i, isSel = i == row.picked;
            int fill = focus ? L.ink : isSel ? L.saff : off ? L.paper : L.tile;
            int words = focus ? (isSel ? L.saff : L.onInk) : off ? L.ink(0x88) : isSel ? L.onSaff : L.ink;   // standing on the picked one: saffron words and a saffron frame
            FrameLayout chip = stamp(fill, focus && isSel ? L.saff : off ? L.ink(0x88) : L.ink, focus && isSel ? 12 : 6, off);
            TextView tv = centered(row.opts[i], f, words, true); tv.setSingleLine(true);
            chip.addView(tv, new FrameLayout.LayoutParams(-1, -1));
            root.addView(chip, at(w[i], hgt, x, y));
            x += w[i] + 14;
        }
        return y + hgt + gap;
    }
    /** the keys of the ready screen: true when OK was pressed on the start button. Back leaves the game; a picked chip is remembered and `onChips` runs. */
    protected final boolean keySetup(GameChips c, boolean back, boolean ok, int dx, int dy) {
        if (back) { finish(); return false; }
        if (dx != 0 || dy != 0) { if (c.move(dx, dy)) redraw(); return false; }
        if (!ok) return false;
        if (c.help) { openHowTo(); return false; }   // OK on the «!»
        if (c.onButton()) {
            if (c.btn == 1) { openNames(); return false; }
            return true;
        }
        if (!c.pick()) { toast(S.t("قريبًا")); return false; }
        if (c.get("sound") != null) { sound = c.picked("sound") == 0; GamePrefs.setSound(this, sound); }
        onChips(c);
        GamePrefs.saveChips(this, id(), c.save());
        redraw();
        return false;
    }
    private int colourUsed;
    /** a colour key of the remote (1 red, 2 green, 3 yellow, 4 blue) on a game's own screen: true when the game used it */
    protected boolean onColourKey(int colour) { return false; }
    /** a chip was picked: switch off what can no longer be offered (GameChips.setOff) */
    protected void onChips(GameChips c) { }

    /** the keys of a row of `n` buttons at `sel`: the new focus, or -1 - index when OK chose one (so `-1 - v` is the choice) */
    protected final int keyButtons(int sel, int n, boolean ok, int d) {
        if (ok) return -1 - sel;
        return Math.max(0, Math.min(n - 1, sel + d));
    }

    // ---------------------------------------------------------------- the names (written by the people playing)

    /** 0 closed, 1 the list of names, 2 the keyboard for one name */
    private int namesMode, nameSel, padLang; private String nameKind = "teams"; private String[] nameCur = new String[0]; private String nameText = ""; private GameNames.Pad pad;
    private int nameN;

    private void openNames() {
        nameKind = namesKind(); GamePrefs.setNamesAsked(this, nameKind); nameN = Math.max(1, Math.min(GameNames.SLOTS, namesCount()));
        String[] saved = GamePrefs.names(this, nameKind);
        nameCur = new String[nameN];
        for (int i = 0; i < nameN; i++) nameCur[i] = saved[i];
        namesMode = 1; nameSel = 0; redraw();
    }
    private void saveNames() {
        String[] all = GamePrefs.names(this, nameKind);   // the slots beyond this game's count stay as they were
        for (int i = 0; i < nameN; i++) all[i] = nameCur[i];
        GamePrefs.setNames(this, nameKind, all);
    }
    private String[] suggestions() {
        String[] v = new String[nameN];
        for (int i = 0; i < nameN; i++) v[i] = nameKind.equals("players") ? S.t("لاعب %s", num(i + 1)) : S.tv(GameScore.TEAMS[i % GameScore.MAX]);
        return v;
    }
    private void drawNames() {
        title(nameKind.equals("players") ? S.t("أسماء اللاعبين") : S.t("أسماء الفرق"), S.t("اكتبوها أنتم"));
        if (namesMode == 2) { drawKeyboard(); return; }
        String[] sug = suggestions();
        int cols = nameN > 6 ? 2 : 1, per = (nameN + cols - 1) / cols;
        float w = cols == 2 ? 840 : 960;
        for (int i = 0; i < nameN; i++) {
            boolean empty = nameCur[i].isEmpty();
            TextView f = button(clip(empty ? sug[i] : nameCur[i], 44, w - 60), nameSel == i);
            if (empty) f.setAlpha(.6f);   // the suggestion, kept only if nobody writes
            root.addView(f, at(w, 92, 96 + (i / per) * (w + 24), 232 + (i % per) * 104));
        }
        root.addView(button(S.t("أسماء جديدة"), nameSel == nameN), at(640, 104, 96, 856));
        hints("▲ ▼", S.t("الاختيار"), S.t("اختيار"), nameSel == nameN ? S.t("أسماء جديدة") : S.t("اكتب الاسم"), S.t("رجوع"), S.t("تم"));
    }
    private void drawKeyboard() {
        TextView box = centered(nameText.isEmpty() ? " " : nameText, 96, L.ink, true); box.setSingleLine(true);
        box.setBackground(shapeFor(L.tile, L.ink, 6));
        root.addView(box, at(1100, 128, 96, 232));
        root.addView(text(S.t("%s من %s", num(nameText.length()), num(GameNames.MAX)), 40, L.ink(0xCC), false), at(500, 56, 1220, 268));
        float kw = 132, kh = 100, gap = 12, y0 = 392;
        for (int r = 0; r < pad.rowCount(); r++) {
            if (pad.isAction(r)) {
                String[] lab = {S.t("مسافة"), S.t("حذف"), S.t("تم"), padLang == 0 ? "EN" : "ع"};
                for (int c = 0; c < GameNames.ACTIONS; c++) root.addView(button(lab[c], pad.row == r && pad.col == c), at(kw * 2 + gap, kh, 96 + c * (kw * 2 + gap + gap), y0 + r * (kh + gap)));
            } else for (int c = 0; c < pad.cols(r); c++) {
                TextView k = button(String.valueOf(pad.ch(r, c)), pad.row == r && pad.col == c);
                root.addView(k, at(kw, kh, 96 + c * (kw + gap), y0 + r * (kh + gap)));
            }
        }
        hints("◀ ▶ ▲ ▼", S.t("الحروف"), S.t("اختيار"), S.t("اكتب"), S.t("رجوع"), S.t("إلغاء"));
    }
    private GradientDrawable shapeFor(int fill, int stroke, float strokePx) { return shape(fill, stroke, strokePx, false); }
    private void keyNames(boolean back, boolean ok, int dx, int dy) {
        if (namesMode == 2) {
            if (back) { namesMode = 1; redraw(); return; }
            if (!ok) { pad.move(dx, dy); redraw(); return; }
            int a = pad.action();
            if (a == GameNames.DONE) { nameCur[nameSel] = GameNames.clean(nameText); saveNames(); namesMode = 1; }
            else if (a == GameNames.LANG) { padLang = 1 - padLang; pad = new GameNames.Pad(padLang == 0); }
            else nameText = pad.press(nameText);
            redraw();
            return;
        }
        if (back) { namesMode = 0; redraw(); return; }
        if (dy != 0) { nameSel = Math.max(0, Math.min(nameN, nameSel + dy)); redraw(); return; }
        int per = (nameN + (nameN > 6 ? 2 : 1) - 1) / (nameN > 6 ? 2 : 1);
        if (dx != 0 && nameN > 6 && nameSel < nameN) { int to = nameSel + (dx > 0 ? per : -per); if (to >= 0 && to < nameN) { nameSel = to; redraw(); } return; }
        if (!ok) return;
        if (nameSel == nameN) { for (int i = 0; i < nameN; i++) nameCur[i] = ""; saveNames(); redraw(); return; }
        padLang = en ? 1 : 0; pad = new GameNames.Pad(padLang == 0); nameText = nameCur[nameSel]; namesMode = 2; redraw();
    }

    // ---------------------------------------------------------------- «اللعب بالجوالات» (docs/GAMES-PHONES.md)

    /** the phone room, while a game uses one (null = the remote plays alone, the default of every game) */
    protected PhonePlay phones; protected boolean phoneLobby; private int phoneSeen = -1;
    /** opens the room and its server; false (with a word on the screen) when the TV has no local network */
    protected final boolean openPhones() {
        if (phones != null) return true;
        if (QuizActivity.lanAddress() == null) { toast(S.t("لا توجد شبكة محلية. وصّل التلفزيون بالواي فاي")); return false; }
        phones = PhonePlay.open(this);
        if (phones == null) { toast(S.t("ما انفتحت الغرفة")); return false; }
        return true;
    }
    protected final void closePhones() { phoneLobby = false; lobbyBtn = 0; if (phones != null) { phones.close(); phones = null; } }
    @Override protected void onDestroy() { closePhones(); super.onDestroy(); }

    /** the focus of the lobby's last line: 0 «ابدأ» (even while it is grey), 1 «نلعب بالريموت» (only for a game that has a remote way) */
    private int lobbyBtn;
    /** the lobby's keys, before the game's own: a step along the last line moves between «ابدأ» and «نلعب بالريموت»; OK on the second closes the room and plays on the remote. True when the key was used. */
    private boolean lobbyKey(boolean ok, int dx, int dy) {
        if (!phoneLobby || phones == null || remoteWay() == null) return false;
        if (dx == 0) dx = dy;   // review rc3 (the tester: «OK does nothing»): ▲ ▼ move between the two buttons as ◀ ▶ do, so the second one is found from any key
        if (dx != 0) { int to = Math.max(0, Math.min(1, lobbyBtn + dx)); if (to != lobbyBtn) { lobbyBtn = to; redraw(); } return true; }
        if (ok && lobbyBtn == 1) {
            Runnable go = remoteWay(); lobbyBtn = 0;
            GameChips c = lobbyChips(); if (c != null && c.get("phones") != null) { c.get("phones").picked = 0; GamePrefs.saveChips(this, id(), c.save()); }   // remembered: this game is played on the remote now
            closePhones(); go.run();
            return true;
        }
        return false;
    }
    /** the game's chips, for the lobby's way out (the older games keep them in `chips`) */
    protected GameChips lobbyChips() { return null; }

    /** the lobby, one block: the QR and the address (Latin digits, the code is inside it) at the start side, the phones that came in as name tiles at the end, a line «ناقص …» only while players are missing, «ابدأ» (the focus, grey until enough have come) and, for a game with a remote way, «نلعب بالريموت» beside it */
    protected final void drawPhoneLobby(int min, int max) {
        phoneSeen = phones.room.version();
        title(S.t("اللعب بالجوالات"), S.t("امسح الرمز بكاميرا الجوال"));   // one short line: the longer one was cut after «اكتب»
        FrameLayout qrBox = stamp(0xFFFFFFFF, L.ink, 6, false);
        FrameLayout.LayoutParams qp = new FrameLayout.LayoutParams(-1, -1); qp.setMargins(px(14), px(14), px(14), px(14));
        qrBox.addView(new QuizActivity.QrView(this, QrCode.encode(phones.url + (en ? "?l=en" : ""))), qp);
        root.addView(qrBox, at(360, 360, 96, 250));
        {   // the address is what people type: under the QR, never wider than it (360), shrunk to fit, or on two lines broken before the last «/»
            String url = phones.url.replace("http://", "");   // Latin digits always, the code is the end of it
            int slash = url.lastIndexOf('/');
            float us = 48; while (us > 30 && measure(url, us) > 360 - 32) us -= 2;
            boolean two = measure(url, us) > 360 - 32 && slash > 0;
            String shown = two ? url.substring(0, slash) + "\n" + url.substring(slash) : url;
            if (two) { us = 44; while (us > 28 && Math.max(measure(url.substring(0, slash), us), measure(url.substring(slash), us)) > 360 - 32) us -= 2; }
            FrameLayout addrBox = stamp(L.tile, L.ink, 6, false);
            TextView addr = centered("\u2066" + shown.replace("\n", "\u2069\n\u2066") + "\u2069", us, L.ink, true); addr.setTextDirection(View.TEXT_DIRECTION_LTR); addr.setSingleLine(!two); addr.setMaxLines(two ? 2 : 1);
            addrBox.addView(addr, new FrameLayout.LayoutParams(-1, -1));
            root.addView(addrBox, at(360, 130, 96, 630));
        }
        TextView how = text(S.t("ما فتح؟ اكتب هذا العنوان في متصفح الجوال"), 28, L.ink, false); how.setMaxLines(2);   // right under the address it talks about
        root.addView(how, at(360, 76, 96, 766));
        java.util.List<String> names = phones.room.names();
        for (int i = 0; i < names.size(); i++) {
            FrameLayout st = stamp(L.tile, L.ink, 6, false);
            TextView nm = text(clip(names.get(i), 44, 300), 44, L.ink, true); nm.setSingleLine(true);
            FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, -2, Gravity.START | Gravity.CENTER_VERTICAL); np.setMarginStart(px(24)); np.setMarginEnd(px(12));
            st.addView(nm, np);
            if (!phones.room.connected(i)) st.setAlpha(.45f);
            root.addView(st, atEnd(360, 84, 96 + (i % 2) * 384, 250 + (i / 2) * 100));
        }
        int missing = min - names.size();
        boolean can = missing <= 0, way = remoteWay() != null;
        if (!way) lobbyBtn = 0;
        if (!can) {   // the count only while it is short
            TextView short1 = text(missing == 1 ? S.t("ناقص لاعب") : S.t("ناقص %s", num(missing)), 44, L.ink, true);
            root.addView(short1, at(552, 72, 504, 250));   // in the middle column, clear of the name tiles at the end
        }
        TextView go = button(S.t("ابدأ"), lobbyBtn == 0);
        if (!can) go.setAlpha(.55f);
        root.addView(go, at(640, 104, 96, 856));
        if (way) root.addView(button(S.t("نلعب بالريموت"), lobbyBtn == 1), at(480, 104, 96 + 640 + 24, 856));
        hints(S.t("اختيار"), lobbyBtn == 1 ? S.t("نلعب بالريموت") : S.t("ابدأ"), S.t("رجوع"), S.t("أغلق الغرفة"));   // Back closes the room (and returns to the setup): the footer says what happens, there is no button
    }
}
