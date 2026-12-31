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
import sa.urtv.screensaver.games.quran.QuranItems;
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
    protected GameLook L; protected Prefs prefs; protected FrameLayout root; protected float scale; protected GameScene scene;
    protected boolean en, rtl, latin, animate, confetti, sound; protected int tier;
    // the pause card and the hand-over, drawn over whatever the game shows
    private boolean pauseCard; private int pauseSel;
    // the how-to panel («!» on the start screen, the Menu key): drawn over the game, the clocks stopped
    private GameHowToView howtoView; private boolean howtoOpen; private int titleInset;
    private HowToScript script; private HowToScene moving; private boolean rules, posing; private GameChips ready;   // the moving part: its clock, its body, «كل القواعد» under it; a pose is being drawn; the setup page this panel stands over
    private int hand; private String handName = "", handSecret = "", handNote = ""; private Runnable handDone; private TextView handCount;
    private long handAt;   // by the time since the TV was started (R-791): a TV clock that is set back in these seconds never holds the count

    private final Runnable loop = new Runnable() {
        @Override public void run() { if (howtoOpen && moving != null) moving.tick(); step(); if (roomShown && out != null && outside() != outSeen) redraw(); h.postDelayed(this, 100); }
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
    /** the short sound effects this game uses (GameSounds); none by default, and never in the Quran games (docs/SOUNDS.md) */
    protected String[] effects() { return new String[0]; }
    /** a game is on, from its first screen to its result: also between two turns, where nothing has to be paused. It is counted once (Counts), under the name of the game in the list */
    protected boolean gameOn() { return inPlay(); }
    protected String countId() { return lastId(); }
    protected int countPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY ? phones.room.count() : 0; }

    // ---------------------------------------------------------------- the activity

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
        scene = new GameScene(this, root, scale, display(), !GamePrefs.simple(this), animate && !prefs.liteNow(this), tier == Prefs.RAM_LOW, rtl);   // the places and the characters: one layer, which the simple look leaves out
        sounds = new GameSounds(this, effects());   // also without an effect: the tones ask it too
        String last = lastId();
        if (last != null) GamePrefs.setLast(this, last);
    }

    @Override protected void onResume() {
        super.onResume();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        h.removeCallbacks(loop); h.post(loop); scene.wake(); if (sounds != null) sounds.wake(); if (phones != null) phones.room.shown(true);
        h.removeCallbacks(outAway); if (roomServer() != null) askOutside();   // kids mode or the lock may be on since
        InternalReceivers.register(this, maskChanged, new android.content.IntentFilter(Prefs.CHANGED));
        guestsHere(); redraw();
        if (getIntent() != null && getIntent().getBooleanExtra("room", false)) { getIntent().removeExtra("room"); phonesPicked(1); boolean same = getIntent().getBooleanExtra("again", false); if (phonesWay() != null) { if (same) restart(phonesWay()); else phonesWay().run(); } }   // another screen of the same game sent the people here to play with the phones
    }
    /** HOME or another app in front: a round is paused, and a secret on the screen goes back behind its pass screen */
    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacks(loop); if (scene != null) scene.rest(); if (sounds != null) sounds.rest(); if (phones != null) phones.room.shown(false);
        if (hand > 1) { hand = 1; handCount = null; }
        if (inPlay() && !pauseCard && hand == 0) openPause();
        try { unregisterReceiver(maskChanged); } catch (IllegalArgumentException never) { /* was not registered */ }
    }

    private void step() {
        long now = System.currentTimeMillis();
        if (joining) { if (joinChanged()) redraw(); return; }
        anyPhone(now);
        if (pauseCard || howtoOpen) return;
        long up = android.os.SystemClock.elapsedRealtime();
        if (hand == 2) {
            long left = HAND_COUNT_MS - (up - handAt);
            if (left <= 0 && handSecret == null) { hand = 0; Runnable d = handDone; handDone = null; if (d != null) d.run(); redraw(); }   // the game's own secret page
            else if (left <= 0) { hand = 3; handAt = up; redraw(); }
            else if (handCount != null) handCount.setText(num((int) ((left + 999) / 1000)));
            return;
        }
        if (hand == 3) { if (up - handAt >= HAND_HIDE_MS) { hand = 1; redraw(); } return; }   // a secret left on the screen hides by itself
        if (hand == 0) {
            if (phoneLobby && phones != null && phones.room.version() != phoneSeen) redraw();   // someone joined or left: the list is drawn again
            onTick(now);
        }
    }

    /** draw again: the pause card, the hand-over, or the game's own screen */
    private boolean taught;
    private boolean counted;   // this round is in the day's sums (Counts)
    /** the round starts again only because the people changed between the phones and the remote: it is the same one for the day's sums. The setup page drawn for anything else ends it. */
    private boolean again, switching;
    /** for a game whose other way is a screen of its own: the extra `again` it opens that screen with */
    protected final boolean switching() { return switching; }
    protected final void restart(Runnable way) { switching = again = true; way.run(); switching = false; }
    protected final void redraw() {
        if (root == null) return;
        boolean on = gameOn();
        boolean over = counted && !on && !again;
        if (on != counted) { counted = on; if (on && !again) Counts.played(this, countId(), countPhones()); if (on && !again) { homeDone = homeCut = false; homeLine = null; homeBy.clear(); } }
        if (on) again = false; if (on && !taught) { taught = true; GamePrefs.setLearnt(this, id()); }   // a round is on: how to play is not offered again
        scene.stop(); look(); onColour = false; hintsAt = 96;
        if (howtoOpen) { showHowTo(); return; }
        ready = null;
        root.removeAllViews(); handCount = null; roomShown = false;
        root.setBackgroundColor(L.paper);
        if (namesMode > 0) drawNames(); else if (joining) { int[] n = goesOnWith(true); drawJoin(n[0], n[1]); } else if (pauseCard) drawPause(); else if (hand > 0) drawHand(); else { draw(); if (over && !gameOn()) homeOver(new String[0], null); }
        GameLetters.grow(root, S.sit());   // «مكان جلوسك»: only for who sits far
    }

    /** «الشكل البسيط» as it is saved now, for this screen and for the phones that are in: read at every drawing, so a change reaches both; the seats keep their characters */
    private void look() { boolean simple = GamePrefs.simple(this); scene.on(!simple); if (phones != null) phones.room.simple(simple); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_MENU) {   // Menu opens «طريقة اللعب» (and closes it); in a round the game is paused first, a secret on the screen keeps it closed
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                if (howtoOpen) closeHowTo();
                else if (howtoContent() != null && namesMode == 0 && hand == 0) { if (inPlay() && !pauseCard) openPause(); openHowTo(); }
            }
            return true;
        }
        int colour = k == KeyEvent.KEYCODE_PROG_RED ? 1 : k == KeyEvent.KEYCODE_PROG_GREEN ? 2 : k == KeyEvent.KEYCODE_PROG_YELLOW ? 3 : k == KeyEvent.KEYCODE_PROG_BLUE ? 4 : 0;
        if (colour != 0 && !howtoOpen && namesMode == 0 && !pauseCard && hand == 0) {   // the remote's colour keys: a game may use them as shortcuts (1 red, 2 green, 3 yellow, 4 blue)
            if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() > 0 && colourUsed == colour) return true; if (onColourKey(colour)) { colourUsed = colour; return true; } }
            else if (colourUsed == colour) { colourUsed = 0; return true; }
        }
        boolean back = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        int dx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (rtl) dx = -dx;   // «next» is toward the end of the line: left in Arabic
        int dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (!(back || ok || dx != 0 || dy != 0)) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;   // the key is ours whole: its release never reaches another screen
        if ((ok || back) && e.getRepeatCount() > 0) return true;   // held down: one press, one step (it ran through the next player's secret, the answers, the pause card); the arrows go on
        if (howtoOpen && moving == null && howtoView == null && dy > 0) { rules = true; redraw(); return true; }   // from a game's own pictures (drawHowTo) to the words
        if (howtoOpen) { howToKey(HowToKeys.key(moving != null, rules, howtoView == null || !howtoView.canScroll(-1), back, ok, dx, dy, howToOk())); return true; }   // the panel: ◀ ▶ its steps, OK plays, ▼ all the rules, Back closes
        if (namesMode > 0) keyNames(back, ok, dx, dy);
        else if (joining) keyJoining(back, ok, dx != 0 ? dx : dy);
        else if (pauseCard) keyPause(back, ok, dy);
        else if (hand > 0) keyHand(back, ok);
        else if (!lobbyKey(ok, dx, dy)) onKey(back, ok, dx, dy);
        return true;
    }

    // ---------------------------------------------------------------- «طريقة اللعب» (docs/GAMES-KIT.md)

    /** what the panel says about this game: the registry's row by default; a game whose rules are in its data file may return the file's `howto` block (GameHowTo.fromJson). null = no «!» */
    protected GameHowTo.Content howtoContent() { return GameHowTo.of(GameRegistry.howto(id())); }
    protected final boolean howtoShown() { return howtoOpen; }
    protected final void openHowTo() { if (howtoOpen || howtoContent() == null) return; howtoOpen = true; rules = false; script = howtoScript(); if (script != null) GamePrefs.setLearnt(this, id()); redraw(); }
    private void closeHowTo() { howtoOpen = rules = false; howtoView = null; moving = null; script = null; redraw(); }
    /** a game that shows itself in pictures that stand still draws them here; ▼ then opens the words, as under the moving part */
    protected boolean drawHowTo() { return false; }

    // the moving part (HowToScene): the game gives the beats and, for each, puts a round that is only for show in its own fields and draws its own screen
    /** what the moving part is found under (HowToShow.of): the game's id, or for a game of the engine what it is made of */
    protected String howtoKey() { return id(); }
    /** the beats for the way of playing that is chosen now; null: this game has words only */
    protected HowToScript howtoScript() {
        HowToShow.Beat[][] show = withPhones() ? HowToShow.of(howtoKey(), en, S::tv) : null; if (show != null) return HowToScript.phones(howtoKey(), show, scene.moves && scene.on());
        int[][] beats = withPhones() ? null : howtoRemote(); return beats == null ? null : new HowToScript(howtoKey(), HowToScript.REMOTE, beats, scene.moves && scene.on());
    }
    /** the beats with one remote, in milliseconds; null: this game has none */
    protected int[][] howtoRemote() { return null; }
    /** the way of playing that is explained: on the setup page what is chosen there now, whatever the last round was; in a round, how it is played */
    private boolean withPhones() { return ready == null ? onPhonesNow() : ready.get("phones") != null ? ready.picked("phones") == 1 : GameRegistry.needsPhones(id()); }
    /** one beat: the game sets its screen for show, calls draw(), and puts its own state back (try, finally) */
    protected void howtoPose(HowToScript s, HowToScene v) { }
    /** `ms` into the beat that stands: a clock of the game that runs */
    protected void howtoTick(HowToScript s, long ms) { }
    /** the Arabic and the English of an S.p text */
    static String[] halves(String both) { return new String[] {QuizRoom.half(both, false), QuizRoom.half(both, true)}; }
    /** a screen is drawn for show: nothing of it is counted, kept or heard */
    protected final boolean posing() { return posing; }
    /** … and it is the way with phones: there is no room then, so a screen that asks who is on the phones asks this first */
    protected final boolean showing() { return posing && script != null && script.way.equals(HowToScript.PHONES); }
    /** the four people of a show, `n` of them */
    protected final String[] showNames(int n) { return java.util.Arrays.copyOf(new String[] {S.t("سارة"), S.t("فهد"), S.t("نورة"), S.t("ماجد"), S.t("ريم")}, n); }
    final void howtoDraw(HowToScript s, HowToScene v, FrameLayout into) {
        FrameLayout r = root; boolean p = pauseCard, d = homeDone, c = confetti, g = onColour; PhonePlay ph = phones; int inset = titleInset;
        root = into; scene.into(into, true); posing = homeDone = true; pauseCard = confetti = false; phones = null;
        try { howtoPose(s, v); } finally { root = r; scene.into(r, false); posing = false; homeDone = d; pauseCard = p; confetti = c; onColour = g; phones = ph; titleInset = inset; }
    }
    /** what OK under the moving part does here */
    private HowToKeys.Act howToOk() { return HowToKeys.ok(ready != null, joining, pauseCard, none); }
    private void howToKey(HowToKeys.Act act) {
        switch (act) {
            case CLOSE: closeHowTo(); return;
            case START: { GameChips c = ready; closeHowTo(); if (c != null) { c.help = false; c.next(); onKey(false, true, 0, 0); } return; }
            case GO_ON: closeHowTo(); closePause(); return;
            case STEP_ON: moving.go(1); return; case STEP_BACK: moving.go(-1); return;
            case RULES: rules = true; redraw(); return; case STEPS: rules = false; if (script != null) script.wake(); redraw(); return;
            case DOWN: case UP: if (howtoView != null) howtoView.scroll(act == HowToKeys.Act.DOWN ? 1 : -1); return;
            default: }
    }
    private void showHowTo() {
        GameHowTo.Content c = howtoContent();
        if (c == null) { howtoOpen = false; redraw(); return; }
        root.removeAllViews(); handCount = null; page(S.t("طريقة اللعب"), null); howtoView = null; moving = null;
        if (script != null && !rules) {
            TextView g = text(gameName(), fitLine(gameName(), 46, 460), GameLook.LAMP, true); g.setGravity(Gravity.END); g.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); g.setSingleLine(true); root.addView(g, atEnd(470, 70, 96, 112));
            moving = new HowToScene(this, script); root.addView(moving, new FrameLayout.LayoutParams(-1, -1));
            hints("◀ ▶", S.t("الخطوات"), S.t("اختيار"), howToOk() == HowToKeys.Act.START ? S.t("العب") : howToOk() == HowToKeys.Act.GO_ON ? S.t("متابعة") : S.t("إغلاق"), "▼", S.t("كل القواعد"), S.t("رجوع"), S.t("إغلاق")); return;
        }
        if (!rules && drawHowTo()) { hints("▼", S.t("كل القواعد"), S.t("رجوع"), S.t("إغلاق")); return; }
        boolean men = peek(160, GameHowToView.BODY_Y); TextView g = text(gameName(), fitLine(gameName(), 46, 460), GameLook.LAMP, true); g.setGravity(Gravity.END); g.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); g.setSingleLine(true);
        root.addView(g, atEnd(470, 70, men ? 460 : 96, 112));
        howtoView = new GameHowToView(this, c); root.addView(howtoView, new FrameLayout.LayoutParams(-1, -1));
        hints("▲ ▼", S.t("تصفّح"), S.t("رجوع"), rules ? S.t("الخطوات") : S.t("إغلاق"));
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
    /** the phones play this round (a game with a room of its own, «الأسرع», says so itself, and closes it in `leaveRoom`) */
    protected boolean onPhonesNow() { return phones != null; }
    protected void leaveRoom() { closePhones(); }
    private void closePause() { pauseCard = gone = none = false; goneAt = 0; onPauseChanged(false, System.currentTimeMillis()); redraw(); }

    /** the card's lines: go on, the switch between the phones and the remote (a game that has both), end the round, home */
    private static final int GO_ON = 0, SWITCH = 1, END_ROUND = 2, HOME = 3;
    /** every phone LEFT the round (not only silent): there is nobody to go on with, so the card has no «متابعة» and Back stays on it, until a phone comes back; without a remote way there is no switch either */
    private boolean none;
    private int[] pauseRows() { return none && otherWay() == null ? new int[] {END_ROUND, HOME} : none ? new int[] {SWITCH, END_ROUND, HOME} : otherWay() == null ? new int[] {GO_ON, END_ROUND, HOME} : new int[] {GO_ON, SWITCH, END_ROUND, HOME}; }
    private void drawPause() {
        titleInset = pauseHelp() ? 80 : 0; page(gone || none ? S.t("ما بقي جوال في اللعبة") : S.t("اللعبة متوقفة"), gameName()); titleInset = 0; company(GamePeople.THINK); if (pauseHelp()) helpMark(pauseSel < 0);
        String[] labels = {S.t("متابعة"), S.t("إنهاء الجولة"), S.t("الرئيسية")}; int[] rows = pauseRows();
        for (int i = 0; i < rows.length; i++) {
            float y = 300 + i * 136; int k = rows[i]; String word = k == SWITCH ? onPhonesNow() ? S.t("كمّلوا بالريموت") : S.t("كمّلوا بالجوالات") : labels[k == GO_ON ? 0 : k - 1];
            root.addView(pill(word, fitLine(word, 50, 560), pauseSel == i, k == GO_ON), at(640, 124, 96 - 13, y));
            if (k == SWITCH) { String t = switchNote(!onPhonesNow()); TextView v = text(t, fitSize(t, 42, 440, 116, 2), GameLook.LAMP, false); v.setMaxLines(2); v.setGravity(Gravity.CENTER_VERTICAL); root.addView(v, at(470, 124, 752, y)); }
        }
        if (none) hints("▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد")); else if (pauseSel < 0) hints(S.t("اختيار"), S.t("طريقة اللعب"), S.t("رجوع"), S.t("متابعة")); else hints("▲ ▼", S.t("الاختيار"), S.t("رجوع"), S.t("متابعة"));
    }
    /** the small «!» at the top end corner, in a white ring with the focus: on the setup page and on the pause card */
    private void helpMark(boolean focus) {
        if (focus) { View ring = new View(this); ring.setBackground(ringed(0, 18)); root.addView(ring, atEnd(80, 80, 80, 100)); }
        TextView mark = boxed("!", 34, GameLook.WORD); mark.setBackground(round(GameLook.STONE, 14)); root.addView(mark, atEnd(48, 48, 96, 116));
    }
    /** the pause card has the «!» too, up from its first line (pauseSel -1) */
    private boolean pauseHelp() { return !none && howtoContent() != null; }
    /** the ground of the kit's own pages (the setup, the pause, the names): the game's colours from the games list, its stars and the sadu band; one flat colour in the simple look. With the title and a small line at the end side (may be null). */
    protected final void page(String big, String small) {
        gameGround();
        atEdge(text(big, fitSize(big, 92, 1080, 130, 1), GameLook.WHITE, true), 1100, 170, 96, 84);   // R-1243: room for the dots under a ي
        if (small != null) { TextView s = text(small, fitLine(small, 42, 520), GameLook.LAMP, true); s.setGravity(Gravity.END); s.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); s.setSingleLine(true); root.addView(s, atEnd(540, 64, 96 + titleInset, 112)); }
    }
    /** whose colours and people the screens have */
    protected String lookId() { return id(); }
    /** the game's own ground: its two colours from the games list, the stars and the sadu band (58 px), in the simple look too: it loses the people and not the place */
    protected final void gameGround() {
        if (ownGround()) return;
        GameArt.Game a = scene.art().game(lookId()); int top = a == null ? GameLook.FELT_DARK : a.top, low = a == null ? GameLook.FELT : a.low;
        onGround(top);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, low}));
        View stars = scene.ground("stars", 150); if (stars != null) { stars.setAlpha(.12f); root.addView(stars, new FrameLayout.LayoutParams(-1, -1)); }
        View sadu = scene.ground("sadu", 58); if (sadu != null) root.addView(sadu, at(-1, 58, 0, 0));
    }
    /** a game with a ground of its own for the kit's pages puts it on the root and says so («خلية الحروف»: its hive, dark) */
    protected boolean ownGround() { return false; }
    /** two of the game's own people beside the page's rows */
    private void company(char face) {
        GameArt.Game a = scene.on() ? scene.art().game(lookId()) : null; if (a == null || a.people.isEmpty()) return;
        int n = a.people.size(); scene.man(GamePeople.index((String) a.people.get(1 % n)[0]), face, 90, 470, 250, GameScene.BOB); scene.man(GamePeople.index((String) a.people.get(0)[0]), face, 230, 520, 330, GameScene.BOB);
    }
    /** two of the game's own people over a page of rows, sitting behind what begins at `edge`, at the end side; false when nobody sits there (the simple look, a game about the Quran) */
    protected final boolean peek(float w, float edge) {
        GameArt.Game a = scene.on() ? scene.art().game(lookId()) : null; if (a == null || a.people.isEmpty()) return false;
        int n = a.people.size(); for (int i = 1; i >= 0; i--) scene.manBehind(GamePeople.index((String) a.people.get(i % n)[0]), GamePeople.CALM, 110 + (1 - i) * w, edge - w * 1.06f, w, edge, GameScene.BOB);
        return true;
    }
    private void keyPause(boolean back, boolean ok, int dy) {
        if (back) { if (!none) closePause(); return; }
        int[] rows = pauseRows();
        if (dy != 0) { pauseSel = Math.max(pauseHelp() ? -1 : 0, Math.min(rows.length - 1, pauseSel + dy)); redraw(); return; }
        if (!ok) return;
        if (pauseSel < 0) { openHowTo(); return; }
        int k = rows[Math.min(pauseSel, rows.length - 1)];
        if (k == GO_ON) closePause();
        else if (k == SWITCH) switchWay();
        else if (k == END_ROUND) { gone = none = pauseCard = false; goneAt = 0; cancelHandOver(); onPauseChanged(false, System.currentTimeMillis()); homeCut = true; onEndRound(); redraw(); }   // a hand-over that was up goes with the round
        else finish();
    }

    // ---------------------------------------------------------------- the switch between the phones and the remote (docs/games/PLAY-MODES.md)

    /**
     * What a game says to go on with the same round after the switch: the least and the most phones that fit it ({1, 12}; toPhones false: any two numbers), or null (the default) when
     * the round has to start again, which the pause card says in one line. A game that answers here gets `onSwitched` and asks only the question in hand again.
     */
    protected int[] goesOnWith(boolean toPhones) { return null; }
    /** what the pause card says beside the switch: what stays. A game whose next turn has to be dealt again says so too. */
    protected String switchNote(boolean toPhones) { return goesOnWith(toPhones) != null ? S.t("بنفس النقاط") : S.t("الجولة تبدأ من جديد"); }
    /** the round goes on the other way: `seats` are the names on the phones, seat by seat, or null when the remote plays now (the room is closed). Its points, sides and questions are the game's own to keep. */
    protected void onSwitched(String[] seats) { }
    /** whose place the free seat `i` is while phones come into a round that is being played (a team's name); null: «مكانك» */
    protected String placeFor(int i) { return null; }
    /** how the same game starts again on the phones; by default as `remoteWay`, whose start reads the row «كيف تلعبون؟». Null: this screen has no phones. */
    protected Runnable phonesWay() { GameChips c = lobbyChips(); return c != null && c.get("phones") != null ? remoteWay() : null; }
    private Runnable otherWay() { return onPhonesNow() ? remoteWay() : phonesWay(); }
    private void phonesPicked(int v) { GameChips c = lobbyChips(); if (c != null && c.get("phones") != null) { c.get("phones").picked = v; GamePrefs.saveChips(this, id(), c.save()); } }   // remembered, as if it was chosen on the setup page

    /** the room is open over the paused round: who comes in goes on with it */
    private boolean joining;
    /** the room is for a round that is being played: its button says «كمّلوا» */
    protected boolean goingOn() { return joining; }
    /** the room over the paused round: opened, drawn, changed since it was drawn, and its people taken into the round (null: not yet). «الأسرع» has a room of its own and answers these itself. */
    protected boolean openJoin() { return openPhones(); }
    protected void drawJoin(int min, int max) { drawPhoneLobby(min, max); }
    protected boolean joinChanged() { return phones != null && phones.room.version() != phoneSeen; }
    /** the place that waits for the next phone when `here` came in already */
    protected int nextPlace(int here, String[] places) { return phones == null ? here : phones.room.next(places); }
    protected String[] joinSeats(int min, int max) { phones.room.sit(places(min)); return takeSeats(min, max, null); }
    /** the names of the places that wait for a phone: a phone with the same name gets that place, so the points stay with the person who won them */
    protected final String[] places(int n) { String[] v = new String[n]; for (int i = 0; i < n; i++) v[i] = placeFor(i); return v; }
    private void switchWay() {
        Runnable way = otherWay(); boolean toPhones = !onPhonesNow();
        if (toPhones && QuizActivity.lanAddress() == null) { toast(S.t("ما فيه شبكة. وصّل التلفزيون بالواي فاي")); return; }   // the round is still there
        if (goesOnWith(toPhones) == null) { gone = none = pauseCard = false; goneAt = 0; cancelHandOver(); onPauseChanged(false, System.currentTimeMillis()); phonesPicked(toPhones ? 1 : 0); if (!toPhones) leaveRoom(); restart(way); return; }
        if (!toPhones) onRemote(); else if (openJoin()) { joining = phoneLobby = true; lobbyBtn = 0; redraw(); }
    }
    private void onRemote() { homeBy.clear(); homeBy.putAll(homeRoom()); phonesPicked(0); leaveRoom(); closePhones(); goOn(null); }
    private void goOn(String[] seats) { joining = pauseCard = gone = none = false; goneAt = 0; cancelHandOver(); onPauseChanged(false, System.currentTimeMillis()); onSwitched(seats); redraw(); }
    private void keyJoining(boolean back, boolean ok, int d) {
        if (back) { leaveRoom(); closePhones(); redraw(); return; }   // to the pause card, the round as it was
        if (d != 0) { lobbyBtn = Math.max(0, Math.min(1, lobbyBtn + d)); redraw(); return; }
        if (!ok) return;
        if (lobbyBtn == 1) { leaveRoom(); closePhones(); closePause(); return; }   // the remote plays this round already: it goes on where it was paused, nothing is switched
        int[] n = goesOnWith(true); String[] in = joinSeats(n[0], n[1]);
        if (in != null) { phonesPicked(1); goOn(in); }
    }

    /** every phone out of a round is no dead end: at once when they all left, after a minute when they are only silent (asleep), the pause card comes up by itself on «كمّلوا بالريموت» (a game with phones only: on its first line); a phone that comes back closes it */
    static final long GONE_MS = 60000;
    private boolean gone; private long goneAt;
    /** {the phones that have not left, the ones that answer now} while the phones play a round; null when they do not */
    protected int[] phonesHere() {
        if (phones == null || phoneLobby || phones.room.phase() != GamePhoneRoom.Phase.PLAY) return null;
        int here = 0; for (int i = 0; i < phones.room.count(); i++) if (phones.room.connected(i)) here++;
        return new int[] {phones.room.active(), here};
    }
    private void anyPhone(long now) {
        int[] in = !(inPlay() || gone) ? null : phonesHere(); if (in == null) { goneAt = 0; none = false; return; }
        if (none != (in[0] == 0)) { none = !none; if (pauseCard) { pauseSel = Math.max(0, pauseSel + (none ? -1 : 1)); redraw(); } }   // the first line goes or comes back: the focus stays on its own
        if (in[1] > 0) { goneAt = 0; if (gone && pauseCard && !howtoOpen) closePause(); gone = false; return; }
        if (goneAt == 0) goneAt = now;
        if (!pauseCard && !howtoOpen && (in[0] == 0 || now - goneAt >= GONE_MS)) { gone = true; openPause(); pauseSel = none || otherWay() == null ? 0 : 1; redraw(); }   // on «كمّلوا بالريموت», when there is one
    }

    // ---------------------------------------------------------------- the hand-over («غطّوا عيونكم»)

    /**
     * One person must see `secret` and the others must not (games/COMMON.md). The pass screen names who takes the remote; OK, a two-second count, the
     * secret alone and large; OK hides it and runs `done`. Back on the secret hides it first; a secret left up hides by itself; never two secrets at once.
     * `note` is a short line under the secret (may be empty). A null `secret`: after the count `done` runs, and the game draws its own secret page (the colour key of «الكلمة المخفية»).
     */
    protected final void handOver(String name, String secret, String note, Runnable done) {
        handName = name; handSecret = secret; handNote = note == null ? "" : note; handDone = done; hand = 1;
        redraw();
    }
    protected final boolean handingOver() { return hand > 0; }
    /** drop a hand-over without showing its secret and without running its `done` (the round ended, the game moved on); the caller redraws */
    protected final void cancelHandOver() { hand = 0; handDone = null; handCount = null; handSecret = ""; }

    /** «طريقة اللعب»: the page of the remote's round, before the secret (`secret` null) or with it, over a round for show; nothing is kept */
    protected final void showHand(String name, String secret, String note) {
        int h = hand; String n = handName, x = handSecret, o = handNote; TextView c = handCount;
        try { hand = secret == null ? 1 : 3; handName = name; handSecret = secret; handNote = note; drawHand(); } finally { hand = h; handName = n; handSecret = x; handNote = o; handCount = c; }
    }
    private void drawHand() {
        boolean full = scene.on(); page(hand == 3 ? handName : gameName(), hand == 3 ? S.t("لك وحدك") : null);
        if (hand == 3) {
            FrameLayout card = new FrameLayout(this); card.setBackground(full ? raised(GameLook.CARD, 36, 12) : round(GameLook.CARD, 36));
            TextView w = centered(handSecret, fitSize(handSecret, 200, 1600, 400, 2), GameLook.WORD, true); w.setMaxLines(2); card.addView(w, new FrameLayout.LayoutParams(-1, -1));
            root.addView(card, at(1728, 460, 96, 270));
            if (!handNote.isEmpty()) root.addView(white(handNote, fitLine(handNote, 48, 1700), false), at(1728, 80, 96, 770));
            hints(S.t("اختيار"), S.t("أخفِ الكلمة"));
            return;
        }
        company(GamePeople.THINK); String to = S.t("عطوا %s الريموت", handName);
        root.addView(white(to, fitSize(to, 128, 1700, 230, 1), true), at(1728, 240, 96, 200));
        root.addView(centered(S.t("الباقين: غطّوا عيونكم"), fitLine(S.t("الباقين: غطّوا عيونكم"), 72, 1200), GameLook.LAMP, true), at(1240, 100, 340, 432));   // above the company's heads and clear of them (the English line touched one)
        if (hand == 2) { handCount = centered(num(HAND_COUNT_MS / 1000), 200, GameLook.WHITE, true); root.addView(handCount, at(1728, 270, 96, 640)); }
        else root.addView(pill(S.t("أنا جاهز"), 56, true, true), at(640, 146, 640, 680));
    }
    private void keyHand(boolean back, boolean ok) {
        if (hand == 3) {
            if (back) { hand = 1; redraw(); }   // hidden first; the next Back is the pause card
            else if (ok) { hand = 0; Runnable d = handDone; handDone = null; if (d != null) d.run(); redraw(); }
        } else if (hand == 1) {
            if (back) openPause();
            else if (ok) { hand = 2; handAt = android.os.SystemClock.elapsedRealtime(); redraw(); }
        }
    }

    // ---------------------------------------------------------------- small helpers

    protected final int px(float v) { return Math.round(v * scale); }
    protected final Typeface font(String n) {
        Typeface t = fonts.get(n);
        if (t == null) { try { t = Typeface.createFromAsset(getAssets(), "fonts/" + n + (n.startsWith("Uthmanic") ? ".ttf" : ".otf")); } catch (RuntimeException e) { t = Typeface.DEFAULT; } fonts.put(n, t); }
        return t;
    }
    protected final Typeface display() { return font("ThmanyahDisplay-Bold"); }
    /** a number in the person's digits */
    protected final String num(int v) { return DigitsText.convert(String.valueOf(v), latin || S.forEnglish()); }
    /** an Arabic text of the data in the person's digits (the English text is left as it is) */
    protected final String digits(String s) { return en ? s : DigitsText.convert(s, latin); }
    /** the small line of the setup page's title: «جهّز اللعبة»; a game may say something else there («من القارئ؟»: where its verses come from) */
    protected String setupLine() { return S.t("جهّز اللعبة"); }
    protected String gameName() { GameRegistry.Game g = GameRegistry.byId(id()); return g == null ? "" : S.tv(g.name); }
    protected final void toast(String s) { Say.make(this, s, Toast.LENGTH_SHORT).show(); }
    /** one of the existing tones (QuizSound.TICK, CHIME, LOW, FANFARE), when the sound chip is on and neither the Quran, the radio nor an adhan plays (GameSounds) */
    protected final void play(int which) { if (which == QuizSound.FANFARE) SupportActivity.gameEnded(this); if (sounds != null) sounds.tone(sound, which); }
    private GameSounds sounds;
    /** one of the game's `effects()`, when the sound chip is on and nothing else on the TV may be disturbed; `after` milliseconds from now */
    protected final void effect(String name, float volume, long after) { if (sounds == null) return; if (after > 0) sounds.after(after, sound, name, volume); else sounds.play(sound, name, volume); }
    protected final void effect(String name) { effect(name, 1f, 0); }
    protected final String letter(int i) { return en ? LETTERS_EN[i % 4] : LETTERS_AR[i % 4]; }
    /** the default names of `n` sides, in UrTV's language */
    protected final String[] teamNames(int n) { String[] v = new String[n]; for (int i = 0; i < n; i++) v[i] = S.tv(GameScore.TEAMS[i % GameScore.MAX]); return GameNames.resolve(GamePrefs.names(this, "teams"), v, latin); }
    /** the players' names: what the people wrote on this TV, else «لاعب 1», «لاعب 2» */
    protected final String[] playerNames(int n) { String[] v = new String[n]; for (int i = 0; i < n; i++) v[i] = S.t("لاعب %s", num(i + 1)); return GameNames.resolve(GamePrefs.names(this, "players"), v, latin); }
    /** a game with names to write says which kind ("teams" or "players") and how many now; the ready screen then has a «الأسماء» button beside «ابدأ» */
    protected String namesKind() { return null; }
    protected int namesCount() { return 0; }
    /** may a side choose its character beside its name (GameFaces)? Not in a game about the Quran. */
    protected boolean facesOn() { return true; }
    /** how many characters a side of `n` has on the remote: one for a player and for five teams or more, three for each of two teams, two for three or four */
    protected int inSide(int n) { return "players".equals(namesKind()) || n > 4 ? 1 : n <= 2 ? 3 : 2; }
    /** the choice of `n` sides, slot by slot, for GamePeople.cast: `kind` as for the names; null when this game offers none */
    protected final String[] chosenFaces(String kind) { return kind == null || !facesOn() ? null : GamePrefs.faces(this, kind); }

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
    /** words at the edge of their place: the same place, and 24 px more on both sides for the arm of a first «ك» and the tail of a last «ر» (R-1520) */
    protected final void atEdge(TextView v, float w, float h, float x, float y) { v.setPadding(px(24), 0, px(24), 0); root.addView(v, at(w + 48, h, x - 24, y)); }
    /** words: `display` is the heavy face (titles, answers, numbers), else the text face */
    protected final TextView text(CharSequence s, float size, int color, boolean display) { return worded(new WordsText(this), s, size, color, display); }
    private TextView worded(TextView v, CharSequence s, float size, int color, boolean display) {
        v.setText(s); v.setTextColor(color); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        v.setTypeface(font(display ? "ThmanyahDisplay-Bold" : "Thmanyah-Medium"));
        v.setIncludeFontPadding(false); v.setTextDirection(Dir.text()); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return v;
    }
    protected final TextView centered(CharSequence s, float size, int color, boolean display) { return middle(text(s, size, color, display)); }
    /** R-1185: `centered` for a box of its own: one letter or a short number in it stands by its ink (InkText) */
    protected final TextView boxed(CharSequence s, float size, int color) { return middle(worded(new InkText(this), s, size, color, true)); }
    private TextView middle(TextView v) { v.setGravity(Gravity.CENTER); v.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); return v; }
    /** one letter in the middle of a tile or a key by its INK (InkText.middle), not by the font's line box: tall and tailed letters sit in the middle too, on every state (typing, coloured, the keys) */
    protected final GlyphView glyph(String s, float size, int color) { return new GlyphView(this, s, size * scale, color, font("ThmanyahDisplay-Bold")); }
    static final class GlyphView extends View {
        private String s; private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        GlyphView(Context c, String s, float px, int color, Typeface face) {
            super(c); this.s = s; paint.setTextSize(px); paint.setColor(color); paint.setTypeface(face);
            setContentDescription(s);
        }
        /** another letter in the same tile (a spinning wheel) */
        void set(String letter) { s = letter; setContentDescription(s); invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float[] at = InkText.middle(paint, s, getWidth(), getHeight());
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
    /** the biggest size from `size` down (never under 24) at which `s` stands on one line of `w` design pixels */
    protected final float fitLine(String s, float size, float w) { float f = size; while (f > 24 && measure(s, f) > w) f -= 2; return f; }
    /** one line, made smaller until it stands in `w` design pixels in its OWN face: `fitLine` measures the heavy one, and the light one can be wider */
    protected final TextView oneLine(TextView v, float w) { v.setSingleLine(true); float f = v.getTextSize(), least = 24 * scale; while (f > least && v.getPaint().measureText(v.getText().toString()) > w * scale) v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, f -= 2 * scale); return v; }
    /** a size by length: `big` up to `a` characters, `mid` up to `b`, else `small` */
    protected final int sizeFor(String s, int big, int mid, int small, int a, int b) { return s.length() <= a ? big : s.length() <= b ? mid : small; }

    // ---------------------------------------------------------------- the blocks

    /** the green block across the top, `hgt` design pixels high */
    protected final void band(float hgt) { root.addView(rect(L.deep), at(-1, hgt, 0, 0)); }
    /** a screen's title in a 200 px block: the big words, and a small saffron line at the end side (may be null) */
    protected final void title(String big, String small) {
        band(200);
        atEdge(text(big, 96, L.onDeep, true), 1100, 130, 96, 40);   // 14 px higher than before: the tails and the dots under ب ج ع clear the band's edge (a taller or padded line box CLIPPED the dots: shot of 24b2b06c)
        if (small != null) { TextView s = text(small, 40, L.saff, false); s.setGravity(Gravity.END); s.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(oneLine(s, 690), atEnd(700, 56, 96 + titleInset, 84)); }
    }
    /** the bottom line: pairs of (key, what it does), so every screen says its next key in words */
    protected final void hints(String... kv) {
        if (posing) return;   // the panel has its own line of keys
        int words = onColour ? GameLook.WHITE : L.ink, ground = onColour ? GameLook.soft(GameLook.WHITE, 0x2E) : L.ink(0x24);
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(Dir.layout());
        for (int i = 0; i + 1 < kv.length; i += 2) {
            TextView key = middle(worded(new InkText(this), kv[i], 30, words, false)); key.setBackground(round(ground, 12)); key.setPadding(px(16), 0, px(16), 0); key.setMinWidth(px(64));
            TextView w = text(kv[i + 1], 32, words, false); w.setAlpha(.85f);
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-2, px(48)); kp.setMarginEnd(px(12));
            row.addView(key, kp);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-2, px(48)); wp.setMarginEnd(px(48)); w.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(w, wp);
        }
        root.addView(row, at(-1, 48, hintsAt, 978));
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
    protected final float fitSize(CharSequence words, float size, float w, float h, int maxLines) { return fitSize(words, size, w, h, maxLines, 40); }
    /** the same down to `least`, and never so large that a word is cut in two */
    protected final float wordSize(String s, float size, float w, float h, int lines, float least) { float f = size; for (String one : s.split("\\s")) while (f > least && measure(one, f) > w) f -= 1; return fitSize(s, f, w, h, lines, least); }
    private float fitSize(CharSequence words, float size, float w, float h, int maxLines, float least) {
        android.text.TextPaint paint = new android.text.TextPaint(); paint.setTypeface(display());
        for (float f = size; f > least; f -= 4) {
            paint.setTextSize(f * scale);
            android.text.StaticLayout lay = new android.text.StaticLayout(words, paint, Math.max(1, px(w)), android.text.Layout.Alignment.ALIGN_NORMAL, .98f, 0, false);
            if (lay.getLineCount() <= maxLines && lay.getHeight() <= px(h)) return f;
        }
        return least;
    }

    /**
     * A statement with one word hidden: `words` holds `mark` (three underscores) once. Hidden, the place is a dashed box as wide as the word (with `hint`
     * inside when given, the first letter); shown, the word stands there on saffron. Give the result to `card`.
     */
    protected final CharSequence blanked(String words, String mark, String word, String hint, boolean shown) {   // on a card of paper: the box is dark, the shown word stands on saffron
        int at = words.indexOf(mark);
        if (at < 0) return words;
        if (shown) {
            android.text.SpannableString sp = new android.text.SpannableString(words.substring(0, at) + word + words.substring(at + mark.length()));
            sp.setSpan(new android.text.style.BackgroundColorSpan(GameLook.GOLD), at, at + word.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return sp;
        }
        android.text.SpannableString sp = new android.text.SpannableString(words);
        sp.setSpan(new BlankSpan(Math.max(3, Math.min(10, word.length())), hint == null ? "" : hint, GameLook.WORD, GameLook.WORD, px(5)), at, at + mark.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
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
            numView = boxed("", 128, L.onSaff);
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
            TextView rk = boxed(num(rank), big, rank == 1 ? L.onSaff : L.onInk); rk.setBackgroundColor(rank == 1 ? L.saff : L.ink);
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
    protected final String[] endLabels() { return new String[]{S.t("العب من جديد"), S.t("تغيير الإعدادات"), S.t("خروج")}; }

    /** the end: «خلصت اللعبة», who won (or a tie, or nobody), the three buttons (`sel` has the focus), the podium of the first three and the fanfare's confetti */
    protected final void podium(GameScore s, String[] names, int sel) {
        int[] r = s.ranked();
        String small = s.n == 1 ? S.t("%s نقطة", num(s.points[0])) : s.nobody() ? S.t("ما فاز أحد هالمرة") : s.tie() ? S.t("تعادل في المركز الأول") : S.t("الفوز من نصيب %s", names[r[0]]);
        if (confetti && !s.nobody()) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));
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
            blk.addView(boxed(num(s.rank(side)), Math.min(340, hs[pi] * .75f), L.onSaff), new FrameLayout.LayoutParams(-1, -1));
            col.addView(blk, new LinearLayout.LayoutParams(-1, px(hs[pi])));
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(px(576), -2, Gravity.LEFT | Gravity.BOTTOM); cp.leftMargin = px(96 + k * 576); cp.bottomMargin = px(120);   // the blocks stand on y 960, inside the safe area
            root.addView(col, cp);
        }
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }

    // ---------------------------------------------------------------- the quick setup

    /** «ريموت واحد» is picked on the first row «كيف تلعبون؟» of a phone game that has a one-remote way (docs/GAMES-REMOTE.md): the game then plays on the one remote */
    protected final boolean remoteOn(GameChips c) { return c.get("phones") != null && c.picked("phones") == 0; }
    /** the chips every game shares: «الصوت» (one switch for all the remote-only games) */
    protected final GameChips soundChip(GameChips c) { c.add("sound", S.t("الصوت"), new String[]{S.tv(SOUND_OPTS[0]), S.tv(SOUND_OPTS[1])}, 0); c.get("sound").picked = sound ? 0 : 1; return c; }
    /** the chips of last time for this game (call after every add) */
    protected final GameChips remembered(GameChips c) { c.load(GamePrefs.chips(this, id())); if (c.get("sound") != null) c.get("sound").picked = sound ? 0 : 1; asked(c); c.first("phones"); phoneRows(c); c.opens = true; return c; }
    /**
     * Opened from «وش نلعب؟» (PlayPickActivity): its rows begin with what they answered. With one remote is kept as if it was picked here («كيف تلعبون؟» is the switch the next offer
     * reads); how many they are and whether small ones are with them only while this screen is open. Every row is still there to change.
     */
    private void asked(GameChips c) {
        android.content.Intent i = getIntent(); int people = i.getIntExtra(PlayRule.PEOPLE, 0);
        if (people < 1) return;
        if (i.getBooleanExtra(PlayRule.ONE_REMOTE, false) && c.get("phones") != null && c.picked("phones") != 0) { c.get("phones").picked = 0; GamePrefs.saveChips(this, id(), c.save()); }
        PlayRule.suit(c, people, num(people), i.getBooleanExtra(PlayRule.LITTLE, false));
    }
    /** how many they said they are in «وش نلعب؟»; 0: this game was opened from the list */
    protected final int told() { return getIntent() == null ? 0 : getIntent().getIntExtra(PlayRule.PEOPLE, 0); }
    /** the phones in the room are two people (PlayRule.pair) */
    protected final boolean pairIn() { return phones != null && PlayRule.pair(phones.room.count(), told()); }
    /** the tag's words for `GameRegistry.way`: «ريموت», «ريموت أو جوالات», «جوالات» (one quiet outlined style on the list's tile and on the setup page) */
    static String wayWord(int way) { return way == 2 ? S.t("جوالات") : way == 1 ? S.t("ريموت أو جوالات") : S.t("ريموت"); }
    /** the first row of the older games, «كيف تلعبون؟»: one remote or the phones; kept per game like every chip (add it before `remembered`) */
    protected final GameChips modeChip(GameChips c) { return modeChip(c, 0); }
    /** the same with its default: «جوالات» (1) for the party games, which were phone games first and keep that default, «ريموت واحد» (0) for the older games */
    protected final GameChips modeChip(GameChips c, int def) { return c.add("phones", S.t("كيف تلعبون؟"), new String[]{S.t("ريموت واحد"), S.t("جوالات")}, def); }
    /** the rows that do not apply while the phones play (the phones decide how many players there are): their keys */
    protected String[] phoneHidden() { return new String[0]; }
    /** what such a row's place says while the phones play, in a few words: the page never changes its measure (R-1052) */
    protected String phoneWhy(String key) { return S.t("على عدد الجوالات"); }
    /** the game's way out of the phone room: starts the same game on the one remote (null = it has no remote way, only phones) */
    protected Runnable remoteWay() { return null; }
    private void phoneRows(GameChips c) { boolean ph = c.picked("phones") == 1; for (String k : phoneHidden()) c.hide(k, ph, phoneWhy(k)); if (!ph) onRows(c); c.names = namesKind() != null && !ph; if (peopleKind() != null && !ph) c.names = true; if (!c.see && c.btn == 2) c.btn = 0; if (c.btn < 2) if (!c.names) c.btn = 0; }   // a button that went keeps no focus
    /** the remote plays: rows that depend on another row (how many teams, when someone plays alone) are hidden here, with what their place says then */
    protected void onRows(GameChips c) { }

    /** the ready screen: up to nine rows of chips and the big start button; the focus opens on the first row, and OK on a choice that stands goes on to the button (OK twice starts with last time's choices); the game's own colours and two of its people beside the rows */
    protected final void setup(GameChips c, String startLabel) {
        if (!switching) again = false;
        homeDone = true;   // back on this page nothing of a round is left to count
        ready = c; c.hasHelp = howtoContent() != null; c.see = !GamePrefs.learnt(this, id()) && howtoScript() != null; boolean full = scene.on();
        titleInset = c.hasHelp ? 80 : 0;   // the small line makes room for the «!» at the end corner
        boolean asks = c.get("phones") != null; int way = GameRegistry.needsPhones(id()) ? 2 : 0;
        String line = setupLine();
        page(gameName(), asks || !line.equals(S.t("جهّز اللعبة")) ? line : wayWord(way));   // how it is played, in a word, for a game that does not ask «كيف تلعبون؟» in its first row and has no line of its own
        titleInset = 0;
        if (c.hasHelp) {   // the «!»: a small mark at the top end corner, quiet like a hint key; with the focus the same size in a white ring
            helpMark(c.help);
        }
        company(GamePeople.CALM);
        phoneRows(c);
        if (c.opens) { c.opens = false; c.top(); }   // only now: the game has hidden and switched off what does not apply
        java.util.List<Integer> vis = c.places();   // the places and not the rows in use: between «ريموت واحد» and «جوالات» nothing that stays moves or changes its size (R-1052)
        int n = vis.size();
        float y = 232, gap = Math.max(0, Math.min(8, (840 - y) / Math.max(1, n) - CHIP_ROW));
        float rowH = Math.min(96, Math.max(CHIP_ROW, (840 - y) / Math.max(1, n) - gap)), step = rowH + gap;   // R-1460: the words never shrink to fit more rows; eight stand on the page, a ninth is one press down
        int fit = Math.max(1, (int) ((840 - y) / step + 0.02f));   // the rows that stand above the start button (it begins at 848): nothing hides behind it
        int cur = c.row < c.rows.size() ? Math.max(0, vis.indexOf(c.row)) : n, ws = c.scroll;
        if (cur < n) { if (cur < ws) ws = cur; if (cur >= ws + fit) ws = cur - fit + 1; }
        ws = Math.max(0, Math.min(ws, Math.max(0, n - fit))); c.scroll = ws;
        labelW = 290; android.graphics.Paint lp = new android.graphics.Paint(); lp.setTypeface(display()); lp.setTextSize(40 * scale);
        for (GameChips.Row one : c.rows) labelW = Math.min(390, Math.max(labelW, lp.measureText(one.label) / scale));   // the longest name of all this game's rows, so the choices never move while the page is open
        float avail = (full ? 950 : 1420) - (labelW - 278);
        for (int r = ws; r < Math.min(n, ws + fit); r++) y = chipRow(c, vis.get(r), y, rowH, gap, avail);
        if (ws > 0) root.addView(centered("▲", 34, GameLook.LAMP, true), at(64, 40, 24, 244));            // more rows above
        if (ws + fit < n) root.addView(centered("▼", 34, GameLook.LAMP, true), at(64, 40, 24, 796));       // more rows below
        root.addView(pill(startLabel, fitLine(startLabel, 52, 540), c.onButton() && c.btn == 0 && !c.help, true), at(666, 122, 96 - 13, 846));
        String who = peopleWord();
        if (c.names) root.addView(pill(clip(who, fitLine(who, 46, 380), 400), homePlays() ? fitLine(who, 46, 380) : fitLine(S.t("الأسماء"), 46, 380), c.onButton() && c.btn == 1 && !c.help, false), at(480, 122, 776, 846));   // «ابدأ» ends at 749: a gap that stays clear with the ring on either
        else if (asks && c.picked("phones") == 1) {   // the button's place says who writes the names then
            String own = S.t("كل واحد يكتب اسمه في جواله");
            TextView t = text(own, fitSize(own, 38, 460, 110, 2), GameLook.soft(GameLook.WHITE, 0xB3), false); t.setGravity(Gravity.CENTER_VERTICAL); atEdge(t, 480, 122, 790, 846);
        }
        if (c.see) { String see = S.t("شوفوا كيف تنلعب"); boolean third = c.names || asks && c.picked("phones") == 1; root.addView(pill(see, fitLine(see, 46, 480), c.onButton() && c.btn == 2 && !c.help, false), at(554, 122, third ? 1270 : 776, 846)); }   // once a game: until it was seen or a round was started
        if (c.help) hints(S.t("اختيار"), S.t("طريقة اللعب"), "▼", S.t("الإعدادات"), S.t("رجوع"), S.t("الألعاب"));
        else hints("▲ ▼", S.t("السطر"), "◀ ▶", S.t("الاختيار"), S.t("اختيار"), c.onButton() ? (c.btn == 2 ? S.t("طريقة اللعب") : c.btn == 1 ? homePlays() ? S.t("مين يلعب؟") : S.t("الأسماء") : startLabel) : c.settled() ? S.t("كمّل") : S.t("تأكيد"), S.t("رجوع"), S.t("الألعاب"));
    }
    /** the white ring with its dark gap around what has the focus */
    protected final android.graphics.drawable.Drawable ringed(int fill, float radius) { return ringed(fill, radius, 0, 6, 11); }
    private android.graphics.drawable.Drawable ringed(int fill, float radius, float a, float b, float in) {
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {round(GameLook.WHITE, radius + 9), round(GameLook.WORD, radius + 4), round(fill, radius)});
        d.setLayerInset(0, px(a), px(a), px(a), px(a)); d.setLayerInset(1, px(b), px(b), px(b), px(b)); d.setLayerInset(2, px(in), px(in), px(in), px(in)); return d;
    }
    /** the setup page of every game: the words of a choice, and the least height of a row (Abdullah's yes on the picture, 29 Dec 2026) */
    static final float CHIP_WORD = 42, CHIP_ROW = 76;
    private float labelW = 290;
    /** one row: the label at the start, then the chips, as wide as their words; picked = saffron, the focus = a white ring, not offered = dashed. A row longer than `avail` slides with the focus, with an arrow where more waits. */
    private float chipRow(GameChips c, int r, float y, float hgt, float gap, float avail) {
        GameChips.Row row = c.rows.get(r);
        float cx = labelW + 122;
        TextView label = text(row.label, fitLine(row.label, 44, labelW), row.hidden ? GameLook.soft(GameLook.WHITE, 0xB3) : GameLook.WHITE, true); label.setSingleLine(true); label.setGravity(Gravity.CENTER_VERTICAL); atEdge(label, labelW + 10, hgt, 96, y);
        if (row.hidden) {   // its place stays, with what is true now; the focus passes over it
            TextView why = text(row.why, fitLine(row.why, 40, avail - 20), GameLook.soft(GameLook.WHITE, 0xB3), false); why.setSingleLine(true); why.setGravity(Gravity.CENTER_VERTICAL); atEdge(why, avail, hgt, cx, y);
            return y + hgt + gap;
        }
        android.graphics.Paint paint = new android.graphics.Paint(); paint.setTypeface(display());
        float f = CHIP_WORD; float[] w = new float[row.opts.length]; float total;
        paint.setTextSize(f * scale);   // one size on every row of every game: a row that is too long slides
        for (int i = 0; i < row.opts.length; i++) w[i] = Math.max(118, paint.measureText(row.opts[i]) / scale + 68);
        total = 0; for (int i = 0; i < row.end; i++) total += w[i];   // only the chips this way of playing has
        boolean here = !c.help && c.row == r; int from = 0, to = row.end - 1, see = here ? Math.min(c.col, to) : row.picked;
        if (total > avail) {   // the chips around the one that is looked at
            from = to = see; float sum = w[see], room = avail - 100;
            while (true) { boolean grew = false; if (to + 1 < row.end && sum + w[to + 1] <= room) { sum += w[++to]; grew = true; } if (from > 0 && sum + w[from - 1] <= room) { sum += w[--from]; grew = true; } if (!grew) break; }
        }
        float x = cx - 13;
        if (from > 0) { root.addView(centered(rtl ? "▶" : "◀", 30, GameLook.LAMP, true), at(44, hgt, x, y)); x += 44; }
        for (int i = from; i <= to; i++) {
            boolean off = row.off[i], focus = here && c.col == i, isSel = i == row.picked;
            TextView tv = boxed(row.opts[i], f, isSel || focus && !off ? GameLook.WORD : off ? GameLook.soft(GameLook.WHITE, 0x99) : GameLook.WHITE); tv.setSingleLine(true);
            int fill = isSel ? GameLook.GOLD : focus && !off ? GameLook.STONE : GameLook.soft(GameLook.WORD, 0x66);
            if (focus) tv.setBackground(ringed(off ? GameLook.FELT_DARK : fill, 20, 1, 4, 8));
            else { GradientDrawable g = round(off ? 0 : fill, 20); if (off) g.setStroke(px(3), GameLook.soft(GameLook.WHITE, 0x77), px(12), px(9)); tv.setBackground(new android.graphics.drawable.InsetDrawable(g, px(7), px(5), px(7), px(5))); }
            tv.setPadding(0, 0, 0, px(hgt * .05f)); tv.setContentDescription(row.label + ": " + row.opts[i]);
            root.addView(tv, at(w[i], hgt, x, y));
            x += w[i];
        }
        if (to + 1 < row.end) root.addView(centered(rtl ? "◀" : "▶", 30, GameLook.LAMP, true), at(44, hgt, x, y));
        return y + hgt + gap;
    }
    /** the keys of the ready screen: true when OK was pressed on the start button. Back leaves the game; a picked chip is remembered and `onChips` runs. */
    protected final boolean keySetup(GameChips c, boolean back, boolean ok, int dx, int dy) {
        if (back) { finish(); return false; }
        if (dx != 0 || dy != 0) { if (c.move(dx, dy)) redraw(); return false; }
        if (!ok) return false;
        if (c.help) { openHowTo(); return false; }   // OK on the «!»
        if (c.onButton() && c.btn == 2) { openHowTo(); return false; }   // «شوفوا كيف تنلعب»
        if (c.onButton()) {
            if (c.btn == 1) { openNames(); return false; }
            return true;
        }
        if (c.settled()) { c.next(); redraw(); return false; }   // it stands already: on to «ابدأ»
        if (!c.pick()) { toast(offWhy(c.rows.get(c.row).key)); return false; }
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
    /** what OK says on a chip of the row `key` that is switched off now */
    protected String offWhy(String key) { return key.equals("kind") || key.equals("cat") || key.equals("deck") || key.equals("level") ? S.t("أسئلتها ما تكفي لهالعدد، قللوا الأسئلة أو اختاروا مزيج") : S.t("قريبًا"); }

    /** the keys of a row of `n` buttons at `sel`: the new focus, or -1 - index when OK chose one (so `-1 - v` is the choice) */
    protected final int keyButtons(int sel, int n, boolean ok, int d) {
        if (ok) return -1 - sel;
        return Math.max(0, Math.min(n - 1, sel + d));
    }

    // ---------------------------------------------------------------- the names (written by the people playing)

    /** 0 closed, 1 the list of names, 2 the keyboard for one name */
    private int namesMode, nameSel, padLang; private String nameKind = "teams"; private String[] nameCur = new String[0]; private String nameText = ""; private GameNames.Pad pad;
    private int nameN;
    /** whether «وضع الضيوف» was on when the names opened: a list never outlives that switch */
    private boolean namesMask;
    /** the characters beside the names: this kind's choices, whether the focus is on the character and not on the name, and the page that chooses (namesMode 3) */
    private String[] nameFaces = new String[0]; private boolean onFace; private GameFaces picker;

    private void openNames() {
        String kind = peopleKind(); if (kind == null) { redraw(); return; }   // «وضع الضيوف» came on a moment ago: the button is going
        nameKind = kind; namesMask = GuestsMask.on(this); GamePrefs.setNamesAsked(this, nameKind); nameN = Math.max(1, Math.min(GameNames.SLOTS, namesKind() == null ? 1 : namesCount()));
        if (homePlays()) { homeSeats = new HomeSeats(this, nameN); namesMode = 1; redraw(); return; }
        String[] saved = GamePrefs.names(this, nameKind);
        nameCur = new String[nameN];
        for (int i = 0; i < nameN; i++) nameCur[i] = saved[i];
        nameFaces = GamePrefs.faces(this, nameKind); onFace = false;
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
    private void openFaces() {
        int[][] men = GamePeople.cast(nameFaces, nameN, inSide(nameN)); String[] with = new String[GamePeople.IDS.length], sug = suggestions();
        for (int i = 0; i < nameN; i++) { int p = GamePeople.index(nameFaces[i]); if (i != nameSel && p >= 0) with[p] = nameCur[i].isEmpty() ? sug[i] : nameCur[i]; }   // only what somebody chose is taken: the list's own characters give way
        final int slot = nameSel; picker = new GameFaces(this, nameCur[slot].isEmpty() ? sug[slot] : nameCur[slot], men[slot][0], with, look -> { nameFaces[slot] = GamePeople.id(look); GamePrefs.setFaces(this, nameKind, nameFaces); });
        namesMode = 3; redraw();
    }
    // ---- the people of the home and their numbers (docs/GAMES-NUMBERS.md): off until somebody says yes, and then nothing here changes a game

    private HomeSeats homeSeats; private boolean homeDone = true, homeCut; private String homeLine;
    /** who of the home was on the phones when the round went on with the remote: name to id */
    private final Map<String, String> homeBy = new HashMap<>();
    /** somebody plays alone on the remote: the start screen asks who, while the home's numbers are on */
    protected boolean homeAlone() { return false; }
    private String peopleKind() { String k = namesKind(); return k == null && homeAlone() && HomeStore.on(this) ? "players" : k; }
    private boolean homePlays() { return "players".equals(peopleKind()) && HomeStore.on(this); }
    /** the names' button: who plays, when the people of the home were chosen */
    private String peopleWord() {
        if (!homePlays()) return S.t("الأسماء");
        int n = namesKind() == null ? 1 : namesCount(); StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) { final int k = i; String s = HomeStore.read(this, h -> h.slot(k) == null ? null : h.slot(k).name); if (s != null) b.append(b.length() == 0 ? "" : en ? ", " : "، ").append(s); }
        return b.length() == 0 ? S.t("مين يلعب؟") : b.toString();
    }
    /** «وضع الضيوف» came on while the people of the home stood on the screen: they go, and so does the line about one of them (R-1227) */
    private boolean guestsHere() {
        if (!HomeStore.on(this)) homeLine = null;
        if (namesMode == 0 || namesMask == GuestsMask.on(this) && (homeSeats == null || HomeStore.on(this))) return false;
        closeFaces(); closeSeats(); namesMode = 0; return true;
    }
    /** the switch was pressed on a phone, with the list on the screen */
    private final android.content.BroadcastReceiver maskChanged = new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, android.content.Intent i) { boolean went = guestsHere(); if (went || GuestsMask.on(c)) redraw(); } };   // also a closed list: the names' button and the last line name people
    private void closeSeats() { if (homeSeats != null) { homeSeats.close(); homeSeats = null; } }
    /** the name is written: a known one is that person again; a new one chooses a character too */
    private void newPerson() {
        final HomePeople.Person known = HomeStore.read(this, h -> h.byName(nameText)), p = known != null ? known : HomeStore.add(this, nameText, ""); namesMode = 1; if (p == null) return;
        homeSeats.came(p); if (known != null || HomeStore.closed(this) || !facesOn() || !scene.on()) return;
        String[] with = new String[GamePeople.IDS.length]; for (HomePeople.Person o : HomeStore.read(this, HomePeople::all)) if (o != p) with[GamePeople.index(o.look)] = o.name;
        picker = new GameFaces(this, p.name, GamePeople.look(GamePeople.index(p.look), GamePeople.tone(p.look)), with, look -> { HomeStore.change(this, h -> { h.look(p.id, GamePeople.id(look)); return null; }); HomeStore.seats(this); });
        namesMode = 3;
    }
    /** who of the home is on each phone of the round, by name; empty while no phones play */
    protected Map<String, String> homeRoom() { return phones == null || phones.room.phase() != GamePhoneRoom.Phase.PLAY ? new HashMap<>() : phones.room.homeNames(); }
    /** the person behind a name of this round, "" for a guest and for a team */
    private String homeId(String name) {
        Map<String, String> m = homeRoom(); if (m.isEmpty()) m = homeBy;
        if (!m.isEmpty()) { String id = m.get(name); return id == null ? "" : id; }
        if (!homePlays()) return "";
        if (namesKind() == null) return seatId(0);
        String[] v = playerNames(Math.min(GameNames.SLOTS, namesCount())); for (int i = 0; i < v.length; i++) if (v[i].equals(name)) return seatId(i);
        return "";
    }
    private String seatId(int i) { return HomeStore.read(this, h -> h.slot(i) == null ? "" : h.slot(i).id); }
    /** a question with a right answer was answered by the player called `name`: counted for a person of the home, nothing for a guest or a team */
    protected final void homeAnswer(String name, String subject, boolean right) { if (HomeStore.on(this)) homeAnswerOf(homeId(name), subject, right); }
    protected final void homeAnswerOf(String id, String subject, boolean right) { if (HomeStore.on(this) && !id.isEmpty()) HomeStore.change(this, h -> { h.answer(id, subject, right); return null; }); }
    /** the end of a round, once, however often its screen is drawn: `names` its sides, `rank` their places (null: nobody won). Everybody of the home who was in the room played. */
    private void homeOver(String[] names, int[] rank) {
        if (homeDone) return; homeDone = true; if (!HomeStore.on(this)) { if (!homeCut) HomeStore.ended(this); return; }
        List<String> ids = new ArrayList<>(); List<Boolean> won = new ArrayList<>();
        for (int i = 0; i < names.length; i++) { ids.add(homeId(names[i])); won.add(rank != null && !homeCut && rank[i] == 1); }
        for (String id : (homeRoom().isEmpty() ? homeBy : homeRoom()).values()) if (!id.isEmpty() && !ids.contains(id)) { ids.add(id); won.add(false); }
        if (names.length == 0 && ids.isEmpty() && homePlays()) for (int i = 0; i < (namesKind() == null ? 1 : namesCount()); i++) { ids.add(seatId(i)); won.add(false); }
        boolean[] w = new boolean[won.size()]; for (int i = 0; i < w.length; i++) w[i] = won.get(i);
        HomePeople.Line l = HomeStore.change(this, h -> h.over(countId(), ids.toArray(new String[0]), w, HomeStore.evening()));
        homeLine = l == null ? null : l.kind == HomePeople.Line.RUN ? S.t("%s: %s صح ورا بعض، أطول مرة", l.who.name, num(l.n)) : l.kind == HomePeople.Line.WINS ? S.t("%s: الفوز رقم %s", l.who.name, num(l.n)) : HomePeople.many(l.n) ? S.t("%s: باقي %s جواب وتطلع النسبة", l.who.name, num(l.n)) : S.t("%s: باقي %s أجوبة وتطلع النسبة", l.who.name, num(l.n));
    }
    /** the end of a game that draws its own last screen (PenaltyActivity): counted for the people of the home as on the kit's end, and their line at the top; true when there is one */
    protected final boolean ended(GameScore s, String[] names) {
        int[] r = new int[s.n]; for (int i = 0; i < r.length; i++) r[i] = s.rank(i); homeOver(names, s.nobody() ? null : r); if (homeLine != null) endLine(homeLine, 500); return homeLine != null;
    }
    /** the one line the end of a game may say, at the end side */
    private void endLine(String s, float w) { TextView t = centered(s, fitLine(s, 42, w - 50), GameLook.WORD, true); t.setSingleLine(true); t.setBackground(round(GameLook.LAMP, 24)); t.setPadding(px(20), 0, px(20), px(8)); root.addView(t, atEnd(w, 88, 96, 96)); }

    private void closeFaces() { if (picker != null) { picker.close(); picker = null; } }
    private void drawNames() {
        if (namesMode == 3) { picker.draw(); return; }
        if (homeSeats != null) { if (namesMode == 1) homeSeats.draw(); else { page(S.t("شخص جديد"), null); drawKeyboard(); } return; }
        page(nameKind.equals("players") ? S.t("أسماء اللاعبين") : S.t("أسماء الفرق"), S.t("اكتبوها أنتم"));
        if (namesMode == 2) { drawKeyboard(); return; }
        boolean faces = facesOn() && scene.on(); int[][] men = GamePeople.cast(nameFaces, nameN, inSide(nameN));   // with the characters the name's button makes room in two columns; in one there is room beside it
        String[] sug = suggestions();
        int cols = nameN > 6 ? 2 : 1, per = (nameN + cols - 1) / cols; if (cols == 1) company(GamePeople.CALM);
        float w = cols == 2 ? 840 : 960, own = faces && cols == 2 ? w - 138 : w;
        for (int i = 0; i < nameN; i++) {
            boolean empty = nameCur[i].isEmpty();
            TextView f = pill(clip(empty ? sug[i] : nameCur[i], 44, own - 90), 44, nameSel == i && !(faces && onFace), false);
            if (empty && (nameSel != i || faces && onFace)) f.setAlpha(.6f);   // the suggestion, kept only if nobody writes
            float x = 83 + (i / per) * (w + 10), y = 226 + (i % per) * 102; root.addView(f, at(own, 112, x, y)); if (!faces) continue;
            int look = men[i][0]; FrameLayout c = new FrameLayout(this); c.setBackground(rimmed(round(scene.art().back(look), 24), nameSel == i && onFace)); face(c, look, GamePeople.CALM, 0, 10, 84); root.addView(c, at(136, 112, x + own + 2, y));
        }
        root.addView(pill(S.t("أسماء جديدة"), fitLine(S.t("أسماء جديدة"), 46, 540), nameSel == nameN, true), at(640, 116, 83, 850));
        hints(faces ? "◀ ▶ ▲ ▼" : "▲ ▼", S.t("الاختيار"), S.t("اختيار"), nameSel == nameN ? S.t("أسماء جديدة") : faces && onFace ? S.t("غيّر الشخصية") : S.t("اكتب الاسم"), S.t("رجوع"), S.t("تم"));
    }
    private void drawKeyboard() {
        TextView box = centered(nameText.isEmpty() ? " " : nameText, 84, GameLook.WORD, true); box.setSingleLine(true);
        box.setBackground(round(GameLook.CARD, 28));
        root.addView(box, at(1100, 128, 96, 232));
        root.addView(text(S.t("%s من %s", num(nameText.length()), num(GameNames.MAX)), 40, GameLook.LAMP, false), at(500, 56, 1220, 268));
        float kw = 132, kh = 100, gap = 12, y0 = 392;
        for (int r = 0; r < pad.rowCount(); r++) {
            if (pad.isAction(r)) {
                String[] lab = {S.t("مسافة"), S.t("حذف"), S.t("تم"), padLang == 0 ? "EN" : "ع"};
                for (int c = 0; c < GameNames.ACTIONS; c++) root.addView(padKey(lab[c], pad.row == r && pad.col == c), at(kw * 2 + gap, kh, 96 + c * (kw * 2 + gap + gap), y0 + r * (kh + gap)));
            } else for (int c = 0; c < pad.cols(r); c++) {
                TextView k = padKey(String.valueOf(pad.ch(r, c)), pad.row == r && pad.col == c);
                root.addView(k, at(kw, kh, 96 + c * (kw + gap), y0 + r * (kh + gap)));
            }
        }
        hints("◀ ▶ ▲ ▼", S.t("الحروف"), S.t("اختيار"), S.t("اكتب"), S.t("رجوع"), S.t("إلغاء"));
    }
    private TextView padKey(String s, boolean focus) { TextView v = boxed(s, 48, GameLook.WORD); v.setSingleLine(true); v.setPadding(0, 0, 0, px(6)); v.setBackground(focus ? ringed(GameLook.GOLD, 16) : new android.graphics.drawable.InsetDrawable(round(GameLook.STONE, 16), px(6))); return v; }
    private void keyNames(boolean back, boolean ok, int dx, int dy) {
        if (guestsHere()) { redraw(); return; }
        if (homeSeats != null && namesMode == 1) {
            int k = homeSeats.key(back, ok, dx, dy); if (k == HomeSeats.STAY) return;
            if (k == HomeSeats.CLOSE) { closeSeats(); namesMode = 0; } else if (HomeStore.closed(this)) { toast(S.t("مقفول من الرقابة الأبوية")); return; } else { padLang = en ? 1 : 0; pad = new GameNames.Pad(padLang == 0); nameText = ""; namesMode = 2; }
            redraw(); return;
        }
        if (namesMode == 2) {
            if (back) { namesMode = 1; redraw(); return; }
            if (!ok) { pad.move(dx, dy); redraw(); return; }
            int a = pad.action();
            if (a == GameNames.DONE && homeSeats != null) newPerson();
            else if (a == GameNames.DONE) { nameCur[nameSel] = GameNames.clean(nameText); saveNames(); namesMode = 1; }
            else if (a == GameNames.LANG) { padLang = 1 - padLang; pad = new GameNames.Pad(padLang == 0); }
            else nameText = pad.press(nameText);
            redraw();
            return;
        }
        if (namesMode == 3) { if (picker.key(back, ok, dx, dy)) { closeFaces(); namesMode = 1; redraw(); } return; }
        if (back) { namesMode = 0; redraw(); return; }
        if (dy != 0) { nameSel = Math.max(0, Math.min(nameN, nameSel + dy)); redraw(); return; }
        int per = (nameN + (nameN > 6 ? 2 : 1) - 1) / (nameN > 6 ? 2 : 1); boolean faces = facesOn() && scene.on();
        if (faces && dx != 0 && nameSel < nameN && (dx > 0) != onFace) { onFace = !onFace; redraw(); return; }   // from the name to its character and back; one step more goes to the other column
        if (dx != 0 && nameN > 6 && nameSel < nameN) { int to = nameSel + (dx > 0 ? per : -per); if (to >= 0 && to < nameN) { nameSel = to; if (faces) onFace = dx < 0; redraw(); } return; }
        if (!ok) return;
        if (nameSel == nameN) { for (int i = 0; i < nameN; i++) nameCur[i] = nameFaces[i] = ""; saveNames(); GamePrefs.setFaces(this, nameKind, nameFaces); redraw(); return; }
        if (faces && onFace) { openFaces(); return; }
        padLang = en ? 1 : 0; pad = new GameNames.Pad(padLang == 0); nameText = nameCur[nameSel]; namesMode = 2; redraw();
    }

    // ---------------------------------------------------------------- «اللعب بالجوالات» (docs/GAMES-PHONES.md)

    /** the phone room, while a game uses one (null = the remote plays alone, the default of every game) */
    protected PhonePlay phones; protected boolean phoneLobby; private int phoneSeen = -1;
    /** the TV hangs on a cable: asked once, when the room opens (it goes over all the TV's networks), not at every drawing */
    protected boolean cable;
    /** opens the room and its server; false (with a word on the screen) when the TV has no local network */
    protected final boolean openPhones() {
        if (phones != null) return true;
        if (QuizActivity.lanAddress() == null) { toast(S.t("ما فيه شبكة. وصّل التلفزيون بالواي فاي")); return false; }
        S.ready(); phones = PhonePlay.open(this, S.both(() -> gameName())); cable = QuizActivity.onCable();
        if (phones == null) { toast(S.t("ما انفتحت الغرفة")); return false; }
        askOutside();
        GameArt.Game a = scene.art().game(lookId()); if (a != null) phones.room.ground(a.top, a.low);
        return true;
    }
    /** «العب من جديد»: the phones of the round that is over are all still here, so it can start again with them; else the room is opened anew (closePhones, then the lobby) */
    protected final boolean allHere() {
        if (phones == null || phones.room.phase() != GamePhoneRoom.Phase.PLAY) return false;
        for (int i = 0; i < phones.room.count(); i++) if (!phones.room.connected(i)) return false;
        return true;
    }
    /** the names of the last round's people, seat by seat, when they are all still here: «العب من جديد» starts with them at once. Null: the room is opened anew. */
    protected final String[] samePeople() { return allHere() ? phones.room.names().toArray(new String[0]) : null; }
    protected final void closePhones() { phoneLobby = joining = false; lobbyBtn = 0; seated.clear(); if (phones != null) { phones.close(); phones = null; } closeOutside(); }
    @Override protected void onDestroy() { closePhones(); closeFaces(); closeSeats(); if (sounds != null) sounds.close(); if (root != null) root.removeAllViews(); if (scene != null) scene.close(); super.onDestroy(); }

    /**
     * «ابدأ» in the lobby, for every game: the ones who are in the room at this moment are the players (their names, seat by seat), checked and frozen in one step (GamePhoneRoom.start).
     * Null when someone has just left and they are too few (the lobby stays, and says how many are missing) or too many (`many` says so).
     */
    protected final String[] takeSeats(int min, int max, String many) {
        String[] in = phones.room.start(min, max);
        if (in != null) phoneLobby = false; else if (many != null && phones.room.active() > max) toast(many);
        return in;
    }

    // ---- «جوالات من برا البيت بعد» (docs/LINK.md): off for every room, and offered only where neither kids mode nor the family lock is on
    /** another app has been in front for five minutes: the line to urtv.tv is not kept for a game nobody plays */
    private final Runnable outAway = this::closeOutside;
    @Override protected void onStop() { super.onStop(); if (out != null) h.postDelayed(outAway, 300_000); }
    private OutsideRoom out; private boolean outOk, roomShown; private int outSeen;
    /** the room's own server («الأسرع» keeps its own) */
    protected QuizServer roomServer() { return phones == null ? null : phones.server; }
    protected boolean quizPage() { return false; }
    /** a room was opened, or the screen came back: the home app is asked; its no closes the way that was open */
    protected final void askOutside() {
        AdGate.ask(this, a -> { if (outOk == a.free) return; outOk = a.free; if (!outOk) closeOutside(); if (roomShown) redraw(); });
    }
    protected final void closeOutside() { if (out != null) { out.close(); out = null; } outSeen = OutsideRoom.OFF; if (phones != null) phones.room.far(false); }
    private void switchOutside() {
        if (out != null) closeOutside();
        else if (outOk && roomServer() != null) {
            S.ready(); out = new OutsideRoom(OutsideRoom.RELAY, roomServer(), OutsideRoom.hello(roomServer().code(), quizPage(), !scene.on(), en, S.both(() -> gameName())), System.currentTimeMillis());
            if (phones != null) phones.room.far(true);
        }
        redraw();
    }
    private int outside() { return out == null ? OutsideRoom.OFF : out.state(System.currentTimeMillis()); }
    /** the choice stands in the room before a round, not over a paused one */
    /** something of the game's own stands under the tent (the two teams): the choice goes under the code instead */
    protected boolean lobbyLow() { return false; }
    private boolean outChoice() { return outOk && !joining && roomServer() != null; }
    /** the button one step along: «ابدأ», then «نلعب بالريموت», then the phones from outside, whichever of them are there */
    protected final int lobbyStep(int d) {
        int to = lobbyBtn;
        do to += d; while (to == 1 && remoteWay() == null || to == 2 && !outChoice());
        return d == 0 || to < 0 || to > 2 ? lobbyBtn : to;
    }
    /** OK on the third one: true when it was that */
    protected final boolean outsideKey() { if (lobbyBtn != 2) return false; if (outChoice()) switchOutside(); return true; }

    /** the focus of the lobby's last line: 0 «ابدأ» (even while it is grey), 1 «نلعب بالريموت» (only for a game that has a remote way), 2 the phones from outside */
    protected int lobbyBtn;
    /** the lobby's keys, before the game's own: a step along the last line moves between «ابدأ» and «نلعب بالريموت»; OK on the second closes the room and plays on the remote. True when the key was used. */
    private boolean lobbyKey(boolean ok, int dx, int dy) {
        if (!phoneLobby || phones == null || remoteWay() == null && !outChoice()) return false;
        if (dx == 0) dx = dy;   // review rc3 (the tester: «OK does nothing»): ▲ ▼ move between the two buttons as ◀ ▶ do, so the second one is found from any key
        if (dx != 0) { int to = lobbyStep(dx); if (to != lobbyBtn) { lobbyBtn = to; redraw(); } return true; }
        if (ok && outsideKey()) return true;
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

    private final java.util.Set<String> seated = new java.util.HashSet<>();
    private static final String[] CUSHIONS = {"c0", "c1", "c2", "c3"};

    /**
     * The lobby (docs/GAMES-LOOK.md): the tent at night. Who comes in sits down at once on a cushion with their character and name; the next free seat says «مكانك». Beside the tent
     * the code to scan with its address, «ابدأ» (the focus; while people are missing it says how many) and, for a game with a remote way, «نلعب بالريموت» under it. Back closes the room.
     */
    protected final void drawPhoneLobby(int min, int max) {
        phoneSeen = phones.room.version(); phones.room.limit(max);
        java.util.List<Sitter> in = new ArrayList<>(); for (int s : phones.room.sitting()) in.add(new Sitter(s, phones.room.name(s), phones.room.look(s), phoneColour(s), phones.room.connected(s)));
        drawRoom(in, min, max, phones.url, -1, null);
    }
    /** someone in the room: a number that stays theirs, the name, the character, the colour, and whether the phone answers now */
    protected static final class Sitter { final int key, look, colour; final String name; final boolean here; Sitter(int key, String name, int look, int colour, boolean here) { this.key = key; this.name = name; this.look = look; this.colour = colour; this.here = here; } }
    /** the room itself, also for «الأسرع», which keeps its own: `seat` 0 or more is the player the host stands on, `ask` the word on their name then (null: the name) */
    protected final void drawRoom(java.util.List<Sitter> in, int min, int max, String url, int seat, String ask) {
        root.setBackgroundColor(GameLook.FELT);
        int here = in.size(), shown = Math.min(Math.max(max, here), Math.max(4, here + (here < max ? 1 : 0)));   // a free seat always waits beside the ones who came
        if (here == 0) seated.clear();
        if (scene.on()) tent(in, here, shown, seat, ask); else tags(in, here, shown, seat, ask);
        roomShown = true; outSeen = outside(); if (lobbyBtn == 2 && !outChoice()) lobbyBtn = 0;
        lobbyCode(scene.on(), url); lobbyWifi(scene.on()); if (outChoice()) lobbyOutside(scene.on(), seat < 0 && lobbyBtn == 2);
        int missing = min - here; boolean can = missing <= 0, way = remoteWay() != null;
        if (lobbyBtn != 2) if (!way) lobbyBtn = 0;
        String word = can ? S.t("ابدأ") : missing == 1 ? S.t("ناقص لاعب") : S.t("ناقص %s", num(missing));
        if (can && goingOn()) word = S.t("كمّلوا");
        int up = outChoice() && lobbyLow() ? 54 : 0;
        if (scene.on()) {
            root.addView(pill(word, fitLine(word, can ? 60 : 46, 350), seat < 0 && lobbyBtn == 0, can), scene.box(426, way ? 118 : 130, 1347, (way ? 790 : 830) - up));
            if (way) root.addView(pill(S.t("نلعب بالريموت"), fitLine(S.t("نلعب بالريموت"), 40, 350), seat < 0 && lobbyBtn == 1, false), scene.box(426, 96, 1347, 928 - up - up / 3));
        } else {
            root.addView(pill(word, fitLine(word, 72, way ? 480 : 880), seat < 0 && lobbyBtn == 0, can), scene.box(way ? 566 : 986, tagButton(), way ? 520 : 100, 800));
            if (way) root.addView(pill(S.t("نلعب بالريموت"), fitLine(S.t("نلعب بالريموت"), 44, 340), seat < 0 && lobbyBtn == 1, false), scene.box(410, tagButton(), 100, 800));
        }
    }
    /** the simple look: how high the lobby's buttons are; a game with a line under them makes room for it */
    protected int tagButton() { return 176; }
    /** the full look: the tent, one row of four big seats, two rows from the fifth player on */
    private void tent(java.util.List<Sitter> in, int here, int shown, int seat, String ask) {
        scene.place("tent");
        int rows = shown > 4 ? 2 : 1, cols = rows == 1 ? 4 : (shown + 1) / 2;
        float step = rows == 1 ? 280 : 1130f / cols, cush = rows == 1 ? 250 : Math.min(230, step - 14), man = rows == 1 ? 212 : Math.min(158, step - 24), size = rows == 1 ? 42 : 32;
        for (int i = 0; i < shown; i++) {
            int c = i % cols, r = i / cols;
            float mid = rows == 1 ? 1060 - c * step : 1205 - step / 2 - c * step, y = rows == 1 ? 650 : 494 + r * 214, plateY = rows == 1 ? 862 : y + 144, pw = rows == 1 ? 210 : Math.min(236, step - 24), ph = rows == 1 ? 80 : 60;   // taller than the line: the dots of a last «ي»
            scene.piece(CUSHIONS[i % 4], 250, 230, mid - cush / 2, y + (rows == 1 ? 40 : 22), cush);
            if (i < here) {
                Sitter t = in.get(i); boolean fresh = seated.add(t.name + t.key);
                View m = scene.man(t.look, 'n', mid - man / 2, y, man, GameScene.BOB);
                TextView p = i == seat ? pill(ask != null ? ask : clip(t.name, size, pw - 36), ask != null ? size * .9f : size, true, ask != null) : plate(t.name, size, false, pw);
                root.addView(p, i == seat ? scene.box(pw + 26, ph + 26, mid - pw / 2 - 13, plateY - 13) : scene.box(pw, ph, mid - pw / 2, plateY));
                if (fresh) { scene.pop(m); scene.pop(p); }
                if (!t.here) { if (m != null) m.setAlpha(.45f); p.setAlpha(.6f); }
            } else {
                scene.piece("ghost", 200, 226, mid - man / 2, y, man);
                if (i == here) root.addView(centered(freeSeat(i, "مكانك"), fitLine(freeSeat(i, "مكانك"), size, man * .62f), GameLook.WHITE, true), scene.box(step - 20, rows == 1 ? 68 : 52, mid - step / 2 + 10, plateY - (rows == 1 ? 48 : 34)));   // on the empty seat's chest, clear of its dashes
            }
        }
    }
    private String freeSeat(int i, String word) { String p = joining ? placeFor(nextPlace(i, places(goesOnWith(true)[0]))) : null; return p != null ? p : word.equals("مكانك") ? S.t("مكانك") : S.t("باقي مكان"); }
    /** the simple look: a name on its own colour, two in a row, three from the fifth on */
    private void tags(java.util.List<Sitter> in, int here, int shown, int seat, String ask) {
        root.addView(text(gameName(), fitSize(gameName(), 104, 960, 140, 1), GameLook.WHITE, true), scene.box(970, 150, 110, 70));
        int cols = shown > 4 ? 3 : 2, rows = (shown + cols - 1) / cols; float gap = rows > 2 ? 18 : 30, w = (970 - (cols - 1) * 20f) / cols, h = Math.min(150, (360 - (rows - 1) * gap) / rows), size = h * .42f;
        for (int i = 0; i < shown; i++) {
            float x = 1080 - w - (i % cols) * (w + 20), y = 420 + (i / cols) * (h + gap);
            if (i < here) {
                Sitter q = in.get(i); TextView t = tag(i == seat && ask != null ? ask : clip(q.name, size, w - 40), size, q.colour, GameLook.WORD, h);
                if (i == seat) t.setBackground(ringed(q.colour, h * .2f));
                if (!q.here) t.setAlpha(.5f);
                if (seated.add(q.name + q.key)) scene.pop(t);
                root.addView(t, scene.box(w, h, x, y));
            } else {
                TextView t = centered(i == here ? freeSeat(i, "باقي مكان") : "", Math.min(40, size), GameLook.WHITE, false);
                GradientDrawable g = round(0, h * .24f); g.setStroke(px(4), GameLook.soft(GameLook.WHITE, 0x66), px(14), px(10)); t.setBackground(g);
                root.addView(t, scene.box(w, h, x, y));
            }
        }
    }
    /** a player's own colour (the one picked on the phone): the simple look shows it where the full one shows the character */
    protected final int phoneColour(int seat) { return GameLook.SIDES[(phones != null ? phones.room.color(seat) : seat) % GameLook.SIDES.length]; }
    /** the colour of side `p` in the lists of points: the phone's own, else by its place */
    protected int playerColour(int p) { return GameLook.SIDES[(phones != null && p < phones.room.count() ? phones.room.color(p) : p) % GameLook.SIDES.length]; }
    /** a flat name of the simple look */
    protected final TextView tag(String s, float size, int fill, int words, float h) { TextView v = centered(s, size, words, true); v.setSingleLine(true); v.setPadding(px(12), 0, px(12), 0); v.setBackground(round(fill, h * .24f)); return v; }
    /** the code and the address: a card beside the tent, a bigger one in the simple look */
    private void lobbyCode(boolean full, String link) {
        float side = full ? 400 : 480, w = full ? 500 : 640;
        FrameLayout qr = new FrameLayout(this); qr.setBackground(round(GameLook.CARD, full ? 36 : 44)); qr.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        FrameLayout.LayoutParams qp = new FrameLayout.LayoutParams(px(side), px(side), Gravity.CENTER_HORIZONTAL | Gravity.TOP); qp.topMargin = px(full ? 38 : 60);
        qr.addView(new QuizActivity.QrView(this, QrCode.encode(outSeen == OutsideRoom.OPEN ? out.url() : link + (en ? "?tv=en" : ""))), qp);   // for a phone in neither language: an Arabic one reads Arabic also beside an English TV
        inCard(qr, centered(S.t("صوّروا الكود"), fitLine(S.t("صوّروا الكود"), full ? 52 : 72, w - 50), GameLook.WORD, true), full ? 446 : 566, full ? 80 : 112);
        String type = outSeen == OutsideRoom.OPEN ? S.t("ومن واي فاي البيت، اكتب") : S.t("أو اكتب العنوان في المتصفح");   // the way from outside is the code alone: nobody types its key
        inCard(qr, centered(type, fitLine(type, full ? 32 : 38, w - 120), GameLook.soft(GameLook.WORD, 0xCC), false), full ? 528 : 684, 56);
        String url = link.replace("http://", "");   // for a phone whose camera reads no code: Latin digits always, the room's number is its end
        float us = full ? 40 : 48; while (us > 26 && measure(url, us) > w - 60) us -= 2;
        TextView addr = centered("\u2066" + url + "\u2069", us, GameLook.WORD, true); addr.setTextDirection(View.TEXT_DIRECTION_LTR); addr.setSingleLine(true);
        inCard(qr, addr, full ? 580 : 752, 66);
        root.addView(qr, scene.box(w, full ? 670 : 860, full ? 1310 : 1170, full ? outChoice() && lobbyLow() ? 56 : 90 : 110));
    }
    /** the one rule of the phones, on a band of its own where the eye passes before the code: every phone on the TV's Wi-Fi, and what to do when the page does not open */
    private void lobbyWifi(boolean full) {
        float w = full ? 850 : 970, h = full ? 176 : 160;
        FrameLayout f = new FrameLayout(this); f.setBackground(round(GameLook.GOLD, 32));
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(px(96), px(96), Gravity.CENTER_VERTICAL | (en ? Gravity.LEFT : Gravity.RIGHT)); ip.leftMargin = ip.rightMargin = px(28);
        f.addView(new WifiMark(this), ip);
        String a = cable ? S.t("كل الجوالات على واي فاي البيت") : S.t("كل الجوالات على نفس واي فاي التلفزيون"), b = S.t("ما فتحت الصفحة؟ طفّ بيانات الجوال والـVPN");
        boolean told = lobbyBtn == 2 && outChoice();   // the choice is explained where it is large, before the press
        if (told || outSeen != OutsideRoom.OFF) { a = S.t("جوالات من برا البيت بعد"); b = S.t("الغرفة تمر من urtv.tv مقفولة، ما يقراها أحد"); }
        if (outSeen == OutsideRoom.OPEN) a = S.t("كل الجوالات، من أي مكان");
        if (outSeen == OutsideRoom.OPENING) a = S.t("لحظة، نفتح الطريق لهم");
        if (outSeen == OutsideRoom.AWAY) { a = S.t("ما وصلنا لـ urtv.tv الحين"); b = S.t("الكود لجوالات البيت، ونحاول مرة ثانية"); }
        float in = w - 152 - 28;
        band(f, text(a, fitLine(a, 52, in - 8), GameLook.WORD, true), in, 82, h / 2 - 78); band(f, text(b, fitLine(b, 34, in * .84f), GameLook.WORD, false), in, 58, h / 2 + 10);
        f.setContentDescription(a + ". " + b);
        root.addView(f, full ? scene.box(w, h, 430, 90) : scene.box(w, h, 110, 236));
    }
    /** the third choice of the room, under the tent (the simple look: under the two buttons): its name, and whether it is on */
    private void lobbyOutside(boolean full, boolean focused) {
        String s = S.t("جوالات من برا البيت بعد"), on = out == null ? S.t("متوقف") : S.t("مفعّل"); boolean low = lobbyLow(); float w = low ? full ? 526 : 666 : full ? 880 : 996, h = full ? 100 : 104, in = w - 26, state = low ? 108 : 160;
        FrameLayout f = new FrameLayout(this); f.setBackground(new android.graphics.drawable.InsetDrawable(round(focused ? GameLook.WHITE : 0x8C17140F, 24), px(13)));
        TextView t = text(s, fitLine(s, 42, in - state - (low ? 66 : 90)), focused ? GameLook.WORD : GameLook.WHITE, true), v = centered(on, 34, focused || out != null ? GameLook.WORD : GameLook.WHITE, true);
        t.setSingleLine(true); t.setGravity(Gravity.CENTER_VERTICAL | (en ? Gravity.LEFT : Gravity.RIGHT));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(in - state - (low ? 56 : 60)), px(h - 26), Gravity.CENTER_VERTICAL | (en ? Gravity.LEFT : Gravity.RIGHT)); p.leftMargin = p.rightMargin = px(13 + 30); f.addView(t, p);
        v.setBackground(round(out != null ? GameLook.GOLD : focused ? GameLook.soft(GameLook.WORD, 0x1F) : 0x26FFFFFF, 16));
        FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(px(state), px(h - 46), Gravity.CENTER_VERTICAL | (en ? Gravity.RIGHT : Gravity.LEFT)); q.leftMargin = q.rightMargin = px(13 + 10); f.addView(v, q);
        f.setContentDescription(s + ". " + on);
        root.addView(f, low ? scene.box(w, h, full ? 1297 : 1157, full ? 944 : 966) : scene.box(w, h, full ? 70 : 97, 966));
    }
    private void band(FrameLayout f, TextView v, float w, float hgt, float y) {
        v.setSingleLine(true); v.setGravity(Gravity.CENTER_VERTICAL | (en ? Gravity.LEFT : Gravity.RIGHT));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(hgt), Gravity.TOP | (en ? Gravity.LEFT : Gravity.RIGHT)); p.leftMargin = p.rightMargin = px(152); p.topMargin = px(y); f.addView(v, p);
    }
    /** the Wi-Fi sign: three arcs and a dot */
    private static final class WifiMark extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        WifiMark(android.content.Context c) { super(c); p.setColor(GameLook.WORD); p.setStrokeCap(android.graphics.Paint.Cap.ROUND); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float u = getWidth() / 24f, x = 12 * u, y = 19 * u;
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(2.5f * u);
            for (int i = 1; i <= 3; i++) { float r = (1.2f + i * 4.4f) * u; c.drawArc(x - r, y - r, x + r, y + r, 225, 90, false, p); }
            p.setStyle(android.graphics.Paint.Style.FILL); c.drawCircle(x, y, 1.9f * u, p);
        }
    }
    private void inCard(FrameLayout card, View v, float y, float hgt) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, px(hgt), Gravity.TOP); p.topMargin = px(y); card.addView(v, p); }

    // ---------------------------------------------------------------- the pieces of the games' new look (docs/GAMES-LOOK.md)

    protected final GradientDrawable round(int fill, float radius) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(px(radius)); return g; }
    /** a rounded box with its darker foot, `foot` design pixels high */
    protected final android.graphics.drawable.Drawable raised(int fill, float radius, float foot) {
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {round(shade(fill), radius), round(fill, radius)});
        d.setLayerInset(1, 0, 0, 0, px(foot)); return d;
    }
    private static int shade(int c) { return 0xFF000000 | ((c >> 16 & 255) * 68 / 100) << 16 | ((c >> 8 & 255) * 68 / 100) << 8 | (c & 255) * 68 / 100; }
    /** a name on one line of `w`: smaller first (down to two thirds), cut with «…» only after that */
    protected final TextView nameIn(String name, float size, float w, int colour) { float f = size; while (f > size * .66f && measure(name, f) > w) f -= 2; TextView v = centered(clip(name, f, w), f, colour, true); v.setSingleLine(true); return v; }
    /** a player's name under their character; saffron when it is their turn */
    protected final TextView plate(String name, float size, boolean turn) {
        return plate(name, size, turn, 10000);
    }
    protected final TextView plate(String name, float size, boolean turn, float w) {
        TextView v = nameIn(name, size, w - 28, GameLook.WORD); v.setBackground(raised(turn ? GameLook.GOLD : GameLook.CARD, 20, 6)); v.setPadding(px(8), -px(size * .18f), px(8), px(6)); return v;   // raised from above: a padding below cuts the dots of a last «ي»
    }
    /**
     * Whose turn it is, the same in every game (the owner, 28 Dec 2026): one solid saffron block with a few words, the name as large as it goes, and the person's picture on their own colour (in the
     * simple look the colour alone). `x` from the left, `h` 150 to 240.
     */
    protected final FrameLayout speaks(String label, String name, int look, char mood, int colour, float x, float y, float w, float h) {
        FrameLayout f = new FrameLayout(this), face = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(raised(GameLook.GOLD, 34, 10)); f.setContentDescription((label + " " + name).trim());
        float s = h - 34, in = s + 30, words = w - in - 24; face.setBackground(round(colour, 24)); face.setClipToOutline(true); scene.manIn(face, look, calm ? GamePeople.CALM : mood, s / 2, s, s * .9f);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(s), px(s), Gravity.START | Gravity.TOP); p.setMarginStart(px(12)); p.topMargin = px(12); f.addView(face, p);
        if (label.isEmpty()) {   // one line that has the name in it
            TextView t = centered(name, fitLine(name, h * .56f, words), GameLook.WORD, true); t.setSingleLine(true); p = new FrameLayout.LayoutParams(px(words), px(h - 14), Gravity.START | Gravity.TOP); p.setMarginStart(px(in)); f.addView(t, p);
            root.addView(f, scene.box(w, h, x, y)); return f;
        }
        TextView a = centered(label, fitLine(label, h * .2f, words), GameLook.WORD, false), b = nameIn(name, h * .56f, words, GameLook.WORD); a.setSingleLine(true);
        p = new FrameLayout.LayoutParams(px(words), px(h * .3f), Gravity.START | Gravity.TOP); p.setMarginStart(px(in)); p.topMargin = px(h * .03f); f.addView(a, p);
        p = new FrameLayout.LayoutParams(px(words), px(h * .74f), Gravity.START | Gravity.TOP); p.setMarginStart(px(in)); p.topMargin = px(h * .2f); f.addView(b, p);
        root.addView(f, scene.box(w, h, x, y)); return f;
    }
    /** who was right first, by name and with the time, on the same block */
    protected final void fastest(String name, long ms, int look, int colour, float x, float y, float w, float h) {
        String sec = DigitsText.convert(String.format(java.util.Locale.US, "%.1f", Math.max(0, ms) / 1000.0), latin); if (!latin) sec = sec.replace('.', '٫');
        speaks("", S.t("الأسرع: %s، %s ثانية", name, sec), look, GamePeople.WON, colour, x, y, w, h);
    }
    /** a button of the new look: saffron when it leads on, else paper; a white ring with a dark gap says it has the focus */
    protected final TextView pill(String label, float size, boolean focused, boolean lead) {
        TextView v = centered(label, size, GameLook.WORD, true); v.setSingleLine(true); v.setPadding(px(16), 0, px(16), 0);
        v.setBackground(rimmed(round(lead ? GameLook.GOLD : GameLook.STONE, 24), focused)); if (!focused) v.setPadding(px(16), 0, px(16), 0);
        return v;
    }
    /** `in` with room round it, where the white ring and its dark gap stand when it has the focus */
    protected final android.graphics.drawable.Drawable rimmed(GradientDrawable in, boolean focused) {
        if (!focused) return new android.graphics.drawable.InsetDrawable(in, px(13));
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {round(GameLook.WHITE, 36), round(GameLook.WORD, 30), in}); d.setLayerInset(1, px(7), px(7), px(7), px(7)); d.setLayerInset(2, px(13), px(13), px(13), px(13)); return d;
    }

    /** the screen stands on one of the new look's grounds (a room, the felt): the line of keys is white on it. Off again at every drawing. */
    private boolean onColour; protected float hintsAt = 96;   // the line of keys starts here: a screen whose corner is taken moves it
    protected final void onGround(int ground) { onColour = true; root.setBackgroundColor(ground); }
    /** the ground under the hints alone, for a screen that draws its own */
    protected final TextView white(String s, float size, boolean display) { return centered(s, size, GameLook.WHITE, display); }
    /** a player's place: the name and a smaller line under it (tiles left, points), on a raised plate in the full look and on a flat tag in the simple one; saffron = their turn */
    protected final FrameLayout seatCard(String name, String sub, boolean turn, float w, float hgt) {
        boolean full = scene.on(); int words = turn || full ? GameLook.WORD : GameLook.WHITE; boolean low = hgt < 100; float a = low ? hgt * .42f : Math.min(hgt * (full ? .4f : .46f), 84), b = low ? 25 : Math.max(26, Math.min(hgt * .24f, 40));
        FrameLayout f = new FrameLayout(this); f.setBackground(full ? raised(turn ? GameLook.GOLD : GameLook.CARD, 20, 6) : round(turn ? GameLook.GOLD : GameLook.FELT_DARK, hgt * .24f));
        TextView n = nameIn(name, a, w - 28, words);
        float more = hgt * .16f; FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, px((low ? hgt - 38 : hgt * .6f) + 2 * more), Gravity.TOP); np.topMargin = px(hgt * .02f - more); f.addView(n, np);   // `more` over and under the line: the dots of a last «ي»
        TextView s = centered(sub, b, words, false); s.setSingleLine(true);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, px(low ? 34 : hgt * .34f), Gravity.BOTTOM); sp.bottomMargin = px(full ? 8 : 4); f.addView(s, sp);
        f.setContentDescription(name + ": " + sub);
        return f;
    }

    // ---------------------------------------------------------------- a whole game on the phones (docs/GAMES-PHONES.md)

    /** the phone that moves the game on between rounds: the first player whose phone answers, else the first one */
    protected final int host() { for (int i = 0; i < phones.room.count(); i++) if (phones.room.connected(i)) return i; return 0; }
    /** a phone shows words, the picture of `who` (a seat, -1 none) with a face, and the buttons `opts` whose answers are `acts` */
    protected final void phoneSay(int seat, String title, String words, String note, String[] opts, int[] acts, int who, char face) {
        phones.room.card(seat, GamePhoneRoom.SAY, title, words, note, opts, acts, -1, who < 0 ? "" : "{" + phonePerson(who, face) + "}");
    }
    /** a number that stands by itself on a phone, in the digits of each language */
    protected final String phoneNum(int n) { return S.both(() -> num(n)); }
    /** a name as a phone says it: what people wrote stays as it is, a name the TV gave («الصقور», «لاعب ٢», «كلكم سوا») follows the phone's language */
    protected final String phoneName(String name) {
        for (String t : GameScore.TEAMS) if (name.equals(S.tv(t))) return S.both(() -> S.tv(t));
        for (int i = 1; i <= GameNames.SLOTS; i++) { int k = i; if (name.equals(S.t("لاعب %s", num(k)))) return S.both(() -> S.t("لاعب %s", num(k))); }
        return name.equals(S.t("كلكم سوا")) ? S.p("كلكم سوا") : name.equals(S.t("نتيجتك")) ? S.p("نتيجتك") : name;
    }
    /** "w", "f", "k" and "gr" of a card: whose picture, with which face, their colour for the simple look, and the page's ground */
    protected final String phonePerson(int seat, char face) { return "\"w\":\"" + GamePeople.id(phones.room.look(seat)) + "\",\"f\":\"" + face + "\",\"k\":" + phones.room.color(seat) + ",\"gr\":\"" + phoneGround() + "\""; }
    /** the colour of the phones' page in this game: night, felt or brick */
    protected String phoneGround() { return "night"; }

    /**
     * The points between rounds and at the end: the winner stands large beside the list, every player's row has their character (the simple look: their colour), what they just won and
     * their total. `who`: the character of each player; `btn` 0 or more: the three buttons of the end, that one with the focus.
     */
    protected boolean calm;   // a game about the Quran: the characters stay calm, nobody jumps, nothing falls from above
    protected final void scores(String head, String sub, GameScore s, String[] names, int[] who, boolean withLast, int btn) {
        if (btn >= 0) { int[] r = new int[s.n]; for (int i = 0; i < r.length; i++) r[i] = s.rank(i); homeOver(names, s.nobody() ? null : r); }
        boolean full = scene.on(), end = btn >= 0; int[] order = s.ranked(); int n = order.length, best = s.nobody() ? -1 : order[0];
        if (end && confetti && !calm && !s.nobody()) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));   // behind everything (R-1433)
        root.addView(text(head, fitSize(head, 92, full ? 1150 : 1728, 130, 1), GameLook.WHITE, true), at(full ? 1180 : 1728, 134, 96, full ? 92 : 60));
        if (sub != null) root.addView(text(sub, fitLine(sub, 46, full ? 1120 : 1700), GameLook.LAMP, true), at(full ? 1180 : 1728, 72, 96, full ? 222 : 190));
        if (end && homeLine != null && full) endLine(homeLine, 500);
        float top = full ? 312 : 284, room = (end ? 800 : 940) - top, step = Math.min(128, room / n), h = step - 12, w = full ? 1130 : 1728, size = Math.min(56, h * .56f);
        for (int i = 0; i < n; i++) {
            int p = order[i], rank = s.rank(p); boolean first = rank == 1 && best >= 0; float y = top + i * step; int words = first ? GameLook.WORD : GameLook.WHITE;
            FrameLayout row = new FrameLayout(this); row.setLayoutDirection(Dir.layout()); row.setBackground(round(first ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x66), Math.min(26, h * .3f)));
            TextView rk = centered(num(rank), size, words, true); row.addView(rk, new FrameLayout.LayoutParams(px(84), -1, Gravity.START));
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(px(h * 1.2f), px(full ? h : h * .5f), Gravity.START | Gravity.CENTER_VERTICAL); fp.setMarginStart(px(84));
            if (full) { android.widget.ImageView v = new android.widget.ImageView(this); scene.fill(v, who[p], first && !calm ? GamePeople.WON : GamePeople.CALM, px(h * 1.1f)); v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER); row.addView(v, fp); }
            else { View c = new View(this); c.setBackground(round(playerColour(p), 12)); fp.width = px(h * .5f); fp.setMarginStart(px(96)); row.addView(c, fp); }
            TextView nm = text(clip(names[p], size, w - 560), size, words, true); nm.setSingleLine(true); nm.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(px(w - 540), -1, Gravity.START); np.setMarginStart(px(100 + h * 1.2f)); row.addView(nm, np);
            if (withLast && s.last[p] > 0) { TextView d = centered("+" + num(s.last[p]), size * .8f, first ? GameLook.WORD : GameLook.LAMP, false); d.setTextDirection(View.TEXT_DIRECTION_LTR); FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(px(150), -1, Gravity.END); dp.setMarginEnd(px(190)); row.addView(d, dp); }
            TextView sc = centered(num(s.points[p]), size * 1.1f, words, true); sc.setTextDirection(View.TEXT_DIRECTION_LTR); FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(px(170), -1, Gravity.END); cp.setMarginEnd(px(20)); row.addView(sc, cp);
            row.setContentDescription(num(rank) + ", " + names[p] + ": " + num(s.points[p]));
            root.addView(row, at(w, h, 96, y));
        }
        if (full) {   // the winner, large; with nobody ahead everyone's place stays the list
            int show = best >= 0 ? best : order[0]; float mw = 400;   // no wider than the name's plate, and it ends behind the plate's edge: no soft end over it (R-1434)
            scene.manBehind(who[show], calm ? GamePeople.CALM : best >= 0 ? GamePeople.WON : GamePeople.THINK, 370 - mw / 2, 420, mw, 804, calm ? GameScene.STILL : best >= 0 ? GameScene.ACT : GameScene.BOB);
            root.addView(plate(names[show], 60, best >= 0, 460), scene.box(460, 100, 140, 800));
        }
        if (end) { String[] l = endLabels(); float bw = full ? 366 : 560; for (int i = 0; i < l.length; i++) root.addView(pill(l[i], fitLine(l[i], 42, bw - 60), btn == i, i == 0), at(bw, 108, 96 + i * (bw + 16), 838)); }
    }

    // ---- the question games' pieces: the question's card, the answers, the teams at the sides, the end on its blocks

    /** points in words: «نقطة», «نقطتين», «٣ نقاط», «١١ نقطة» */
    protected final String pointsWord(int n) { return n == 0 ? S.t("بدون نقاط") : n == 1 ? S.t("نقطة وحدة") : n == 2 ? S.t("نقطتين") : n <= 10 ? S.t("%s نقاط", num(n)) : S.t("%s نقطة", num(n)); }
    /** «فريق النخيل»; a name that already says it, and a person's name, stay as they are */
    protected final String team(String name, boolean teams) { return !teams || name.startsWith("فريق ") ? name : S.t("فريق %s", name); }
    /** words on a card of paper (or another fill), as big as the card allows on `lines` lines */
    protected final TextView card(CharSequence words, float size, int fill, float w, float hgt, int lines) {
        if (QuranItems.isVerse(words)) { TextView q = mushaf(words, size, GameLook.WORD, lines, true); q.setPadding(px(48), px(16), px(48), px(scene.on() ? 24 : 16)); q.setBackground(scene.on() ? raised(fill, 36, 10) : round(fill, 36)); return q; }
        TextView v = centered(words, fitSize(words, size, w - 90, hgt - 50, lines), GameLook.WORD, true); v.setMaxLines(lines); v.setPadding(px(40), 0, px(40), px(12)); v.setLineSpacing(0, .98f);
        v.setBackground(scene.on() ? raised(fill, 36, 10) : round(fill, 36)); return v;
    }
    /** R-1731: words of the Quran, in the mushaf's own letters, whole; `size` is what our letters would have (the mushaf's are smaller in the same size) */
    private TextView mushaf(CharSequence words, float size, int color, int lines, boolean middle) { return new MushafText(this, words, font("UthmanicHafs-v30"), size * 1.45f * scale, color, lines, middle); }
    /** one square of a board or a keyboard: rounded, with the focus's white ring; its neighbours stand right beside it (the room between them is inside) */
    protected final FrameLayout cell(int fill, boolean focus, float radius) { FrameLayout f = new FrameLayout(this); f.setBackground(focus ? ringed(fill, radius) : new android.graphics.drawable.InsetDrawable(round(fill, radius), px(6))); return f; }
    /** the states of `choice` besides the four of a stamp: marked, waiting for the second OK */
    static final int MARKED = 4;
    /** saffron as the right one, but with its own number or letter: two tiles that belong together */
    static final int PAIRED = 5;
    /** an answer: a dark tile with its letter; the focus has the white ring, a marked one is saffron too; the right one saffron with a check, the wrong one pale with a cross */
    protected final FrameLayout choice(String tab, String words, int state, float w, float hgt) { return choice(tab, words, state, w, hgt, 0); }
    /** `keep`: room at the end side for who chose it */
    protected final FrameLayout choice(String tab, String words, int state, float w, float hgt, float keep) { return choice(tab, words, state, w, hgt, keep, 62); }
    /** `most`: the largest the words may be; a tile up to 130 high is one line */
    protected final FrameLayout choice(String tab, String words, int state, float w, float hgt, float keep, float most) {
        boolean gold = state == STAMP_RIGHT || state == MARKED || state == PAIRED, ring = state == STAMP_FOCUS || state == MARKED, off = state == STAMP_WRONG, paper = gold || state == STAMP_FOCUS;
        int fill = gold ? GameLook.GOLD : state == STAMP_FOCUS ? GameLook.STONE : GameLook.soft(GameLook.WORD, off ? 0x33 : 0x80), ink = paper ? GameLook.WORD : GameLook.WHITE; boolean slim = w < 560; float tabW = Math.min(slim ? 76 : 96, hgt - 60), in = slim ? 26 : 32;
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(ring ? ringed(fill, 26) : new android.graphics.drawable.InsetDrawable(round(fill, 26), px(11)));
        FrameLayout t = new FrameLayout(this); t.setBackground(round(paper ? GameLook.WORD : GameLook.soft(GameLook.WHITE, 0x26), 20)); boolean sign = state == STAMP_RIGHT || state == MARKED;
        t.addView(sign ? new Mark(this, true) : new QuizActivity.InkLetter(this, tab, tabW * .56f * scale, GameLook.WHITE, display()), new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(px(tabW), px(tabW), Gravity.START | Gravity.CENTER_VERTICAL); tp.setMarginStart(px(in)); f.addView(t, tp);
        boolean verse = QuranItems.isVerse(words);
        TextView a = verse ? mushaf(words, most, ink, hgt < 180 ? 1 : 2, false) : text(words, fitSize(words, most, w - tabW - 2 * in - 36 - keep, hgt <= 130 ? hgt - 28 : hgt - 44, hgt <= 130 ? 1 : hgt < 180 ? 2 : 3, 32), ink, true); if (!verse) { a.setMaxLines(3); a.setLineSpacing(0, .98f); a.setEllipsize(android.text.TextUtils.TruncateAt.END); a.setGravity(Gravity.CENTER_VERTICAL); }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1); p.setMarginStart(px(tabW + in + 20)); p.setMarginEnd(px(in + keep)); if (verse) { int in2 = px(ring ? 28 : 17), end = px(ring ? 11 : 0); a.setPaddingRelative(0, in2, end, in2); } else p.bottomMargin = px(6); f.addView(a, p);
        if (off) f.setAlpha(.6f); f.setContentDescription(tab + ". " + words); return f;
    }
    /** a check or a cross */
    static final class Mark extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private final boolean ok;
        Mark(Context c, boolean ok) { super(c); this.ok = ok; p.setColor(GameLook.WHITE); p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeCap(android.graphics.Paint.Cap.ROUND); p.setStrokeJoin(android.graphics.Paint.Join.ROUND); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float u = Math.min(getWidth(), getHeight()) / 24f, x = getWidth() / 2f - 12 * u, y = getHeight() / 2f - 12 * u; p.setStrokeWidth(3.4f * u); android.graphics.Path d = new android.graphics.Path();
            if (ok) { d.moveTo(x + 5 * u, y + 12.5f * u); d.lineTo(x + 10 * u, y + 17.5f * u); d.lineTo(x + 19 * u, y + 7 * u); } else { d.moveTo(x + 6 * u, y + 6 * u); d.lineTo(x + 18 * u, y + 18 * u); d.moveTo(x + 18 * u, y + 6 * u); d.lineTo(x + 6 * u, y + 18 * u); }
            c.drawPath(d, p);
        }
    }
    /** how wide a column of `sides` is, and where the middle of the screen begins between them */
    protected static final float SIDE_W = 300, MID_X = 432, MID_W = 1056;
    /**
     * The teams at the two sides of the screen, the first at the start side (docs/GAMES-LOOK.md): the one whose turn it is is lit, the others are dim. Two teams have three characters each,
     * three or four have two, more have one. `sub`: the line under each name; `face`: the face of the team whose turn it is; turn -1: all of them lit alike.
     */
    protected final void sides(String[] names, String[] sub, int[][] who, int turn, char face) {
        boolean full = scene.on(); int n = names.length, rows = n <= 2 ? 1 : (n + 1) / 2; float top = full ? 92 : 60, gap = 18, h = (950 - top - (rows - 1) * gap) / rows;
        for (int i = 0; i < n; i++) {
            int col = i % 2, row = i / 2; boolean lit = i == turn; float x = col == 0 ? 1920 - 96 - SIDE_W : 96, y = top + row * (h + gap); int ink = lit ? GameLook.WORD : GameLook.WHITE;
            FrameLayout f = new FrameLayout(this); f.setBackground(lit ? round(GameLook.GOLD, 40) : new android.graphics.drawable.InsetDrawable(round(GameLook.soft(GameLook.WORD, turn < 0 ? 0x80 : 0x5C), 32), px(11))); f.setContentDescription(names[i] + ": " + sub[i]);
            float words = Math.min(150, h * .42f); FrameLayout.LayoutParams wp;
            if (rows > 3) {   // seven to ten sides: low cards, the character beside the words
                float in = full ? 112 : 80, ww = SIDE_W - in - 24, mid = h / 2; TextView a = nameIn(names[i], 40, ww, ink), b = centered(sub[i], fitLine(sub[i], 34, ww), ink, false); b.setSingleLine(true); if (!lit && turn >= 0) { a.setAlpha(.5f); b.setAlpha(.5f); }
                wp = new FrameLayout.LayoutParams(px(ww), px(58), Gravity.START | Gravity.TOP); wp.setMarginStart(px(in)); wp.topMargin = px(mid - 56); f.setLayoutDirection(Dir.layout()); f.addView(a, wp); wp = new FrameLayout.LayoutParams(px(ww), px(50), Gravity.START | Gravity.TOP); wp.setMarginStart(px(in)); wp.topMargin = px(mid + 2); f.addView(b, wp);
                face(f, who[i][0], lit ? face : GamePeople.CALM, playerColour(i), full ? 14 : 22, 92); root.addView(f, scene.box(SIDE_W, h, x, y)); continue;
            }
            TextView nm = nameIn(names[i], Math.min(lit ? 66 : 50, words * (lit ? .48f : .36f)), SIDE_W - 30, ink), sb = centered(sub[i], Math.min(40, words * .3f), ink, false); sb.setSingleLine(true);
            wp = new FrameLayout.LayoutParams(-1, px(words * .56f), Gravity.BOTTOM); wp.bottomMargin = px(words * .44f + 8); f.addView(nm, wp); wp = new FrameLayout.LayoutParams(-1, px(words * .42f), Gravity.BOTTOM); wp.bottomMargin = px(16); f.addView(sb, wp);
            if (!lit && turn >= 0) { nm.setAlpha(.5f); sb.setAlpha(.5f); }
            root.addView(f, scene.box(SIDE_W, h, x, y));
            if (!full) { View c = new View(this); c.setBackground(round(playerColour(i), 16)); root.addView(c, scene.box(rows > 2 ? 60 : 120, rows > 2 ? 60 : 120, x + SIDE_W / 2 - (rows > 2 ? 30 : 60), y + (h - words) / 2 - (rows > 2 ? 24 : 50))); continue; }
            int m = Math.min(who[i].length, n <= 2 ? 3 : n <= 4 ? 2 : 1); float room = h - words - 34, w = m == 3 ? Math.min(190, room / 3 / 1.12f) : m == 2 ? Math.min(150, room / 1.12f) : Math.min(rows <= 2 ? 250 : 180, room / 1.12f);
            for (int k = 0; k < m; k++) {
                float mx = m == 2 ? x + 20 + (1 - k) * (SIDE_W - 40 - w) * .86f + (SIDE_W - 40 - w) * .07f : x + (SIDE_W - w) / 2, my = m == 3 ? y + 24 + k * room / 3 : y + 24 + Math.max(0, (room - w * 1.1f) / 2);
                View v = scene.man(who[i][k], lit ? face : GamePeople.CALM, mx, my, w, lit ? GameScene.BOB : GameScene.STILL); if (v != null && !lit && turn >= 0) v.setAlpha(.35f);
            }
        }
    }
    /**
     * The end: the title, who won, the first three standing on their blocks and the three buttons (`sel` has the focus). `rank` and `points` by side; `order` from first to last; `more`: a line at the
     * end side (your best result), may be null. With one side it stands alone in the middle.
     */
    protected final void stage(String head, String sub, String more, String[] names, String[] points, int[] who, int[] rank, int[] order, boolean won, int sel) {
        homeOver(names, won || calm ? rank : null); boolean full = scene.on(); int n = Math.min(3, order.length);
        if (confetti && won) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));   // behind everything: no piece lies on a face, a name or the points (R-1433)
        root.addView(text(head, fitSize(head, 80, 700, 116, 1), GameLook.WHITE, true), at(720, 120, 96, 78)); if (sub != null) root.addView(text(sub, fitLine(sub, 46, 560), GameLook.LAMP, true), at(580, 74, 96, 196));
        if (more != null) endLine(more, 490); else if (homeLine != null) endLine(homeLine, 760);
        float[] hs = full ? new float[] {236, 190, 156} : new float[] {470, 390, 340}, ws = {300, 250, 235}, xs = {720, 1215, 225}; int[] fill = {GameLook.GOLD, GameLook.STONE, GameLook.FOOT};   // first in the middle and tallest, second at its right hand on the screen, third at the other side
        for (int k = n - 1; k >= 0; k--) {
            int p = order[k], r = Math.min(3, rank[p]) - 1; float w = 480, x = xs[k], base = 822, h = hs[k];
            FrameLayout b = new FrameLayout(this); b.setBackground(full ? raised(fill[r], 28, 12) : round(fill[r], 28)); b.setContentDescription(num(rank[p]) + ", " + names[p] + ": " + points[p]);
            TextView nm = nameIn(names[p], 54, w - (full ? 170 : 60), GameLook.WORD), sc = centered(points[p], fitLine(points[p], 40, w - 60), GameLook.WORD, false); sc.setSingleLine(true);
            float ty = full ? (h - 142) / 2 : 40; FrameLayout.LayoutParams a = new FrameLayout.LayoutParams(-1, px(80), Gravity.TOP); a.topMargin = px(ty); b.addView(nm, a); a = new FrameLayout.LayoutParams(-1, px(54), Gravity.TOP); a.topMargin = px(ty + 72); b.addView(sc, a);
            float d = full ? 62 : 110; TextView rk = boxed(num(rank[p]), d * .62f, GameLook.WHITE); rk.setBackground(round(GameLook.WORD, d * .3f)); a = new FrameLayout.LayoutParams(px(d), px(d), full ? Gravity.TOP | Gravity.START : Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); a.topMargin = px(14); a.bottomMargin = px(30); a.setMarginStart(px(full ? 14 : 0)); b.setLayoutDirection(Dir.layout()); if (order.length > 1) b.addView(rk, a);
            root.addView(b, scene.box(w, h, x, base - h));
            float mw = ws[k]; scene.manBehind(who[p], won && rank[p] == 1 ? GamePeople.WON : GamePeople.CALM, x + (w - mw) / 2, base - h - mw * .94f, mw, base - h, won && rank[p] == 1 ? GameScene.ACT : GameScene.BOB);
        }
        String[] l = endLabels(); float bw = 500; for (int i = 0; i < l.length; i++) root.addView(pill(l[i], fitLine(l[i], 46, bw - 70), sel == i, i == 0), at(bw, 116, 96 + i * (bw + 114), 848));
    }
    /** a player's face inside a row, `x` from its start edge; their colour in the simple look */
    protected final void face(FrameLayout row, int look, char mood, int colour, float x, float h) {
        boolean full = scene.on(); float w = full ? h * 1.06f : 50; View v;
        if (full) { android.widget.ImageView i = new android.widget.ImageView(this); scene.fill(i, look, mood, px(h)); i.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER); v = i; } else { v = new View(this); v.setBackground(round(colour, 12)); }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(full ? h : 50), Gravity.START | Gravity.CENTER_VERTICAL); p.setMarginStart(px(x)); row.addView(v, p);
    }
    /** the characters of `n` sides: with phones (`seats`) each side's own; else the one it chose beside its name and the list's (GamePeople.cast, inSide) */
    protected final int[][] cast(int n, boolean seats) {
        if (!seats) return GamePeople.cast(chosenFaces(namesKind() != null ? namesKind() : n > 1 ? "teams" : null), n, inSide(n));   // a game that asks no names has the teams' own (teamNames); one side alone has none
        int[][] v = new int[n][1]; for (int i = 0; i < n; i++) v[i][0] = phones.room.look(i); return v;
    }
    protected final String[] pointLines(GameScore s) { String[] v = new String[s.n]; for (int i = 0; i < v.length; i++) v[i] = pointsWord(s.points[i]); return v; }
    /** the phone of the person whose turn it is inside their team (who acts, who guesses), -1: the team as a whole */
    protected int speaker() { return -1; }
    /** the frame of a round's screens: the sides (one side alone: its character at the end side with the points) and the line over the middle; returns {x, width} of the middle, from the start edge */
    protected final float[] middle(String line, GameScore s, String[] names, int[][] who, int turn, char face) {
        gameGround(); boolean one = s.n == 1; float x = one ? 96 : MID_X, w = one ? 1296 : MID_W;
        if (!one) sides(names, pointLines(s), who, turn, face);
        else if (scene.on() && who[0].length > 2) {   // people who play together: three of them
            for (int k = 0; k < 3; k++) scene.man(who[0][k], face, k == 0 ? 200 : k == 1 ? 60 : 300, k == 0 ? 230 : 440, k == 0 ? 220 : 200, k == 0 ? GameScene.BOB : GameScene.STILL);
            root.addView(plate(pointsWord(s.points[0]), 54, true, 380), scene.box(380, 96, 120, 726));
        } else if (scene.on()) { scene.manBehind(who[0][0], face, 125, 390, 370, 730, face == GamePeople.WON ? GameScene.ACT : GameScene.BOB); root.addView(plate(pointsWord(s.points[0]), 54, true, 430), scene.box(430, 96, 95, 726)); }
        else root.addView(tag(pointsWord(s.points[0]), 60, GameLook.GOLD, GameLook.WORD, 180), scene.box(380, 180, 110, 400));
        int seat = speaker(); String turnOf = seat < 0 ? line : line + ": " + phones.room.name(seat);
        if (seat >= 0 || !one && turn >= 0) speaks("", turnOf, seat >= 0 ? phones.room.look(seat) : who[turn][0], face, seat >= 0 ? phoneColour(seat) : playerColour(turn), 1920 - x - w, 58, w, 126);
        else root.addView(centered(line, fitLine(line, 66, w), GameLook.LAMP, true), at(w, 110, x, 78));
        return new float[] {x, w};
    }
    /** the answers of a question in one row (which team, right or wrong): saffron and the ring are both on `sel`, so only one looks chosen */
    protected final void pills(String[] labels, int sel, float x, float w, float y) {
        int n = labels.length; float gap = 20, bw = (w - (n - 1) * gap) / n; for (int i = 0; i < n; i++) root.addView(pill(labels[i], fitLine(labels[i], 48, bw - 70), sel == i, sel == i), at(bw, 120, x + i * (bw + gap), y));
    }
    /** the end of a game of points: `stage` from its score */
    protected final void finale(GameScore s, String[] names, int[][] who, String more, int sel) {
        gameGround(); int[] order = s.ranked(), rank = new int[s.n], w = new int[s.n]; for (int i = 0; i < s.n; i++) { rank[i] = s.rank(i); w[i] = who[i][0]; }
        String sub = s.n == 1 ? null : s.nobody() ? S.t("ما فاز أحد هالمرة") : s.tie() ? S.t("تعادل في المركز الأول") : TeamTurnView.to(S.n("الفوز من نصيب %s"), names[order[0]]);
        stage(S.t("خلصت اللعبة"), sub, more, names, pointLines(s), w, rank, order, !s.nobody(), sel);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
    /** the best result of someone who played alone, kept on this TV: saves `v` when it beats the old one and says so; null for a first try with nothing */
    protected final String bestLine(String variant, int v, String words) { return bestLine(variant, v, words, false); }
    /** `us`: said to two people who played together */
    protected final String bestLine(String variant, int v, String words, boolean us) {
        String k = id() + "." + variant; int old = GamePrefs.best(this, k); if (v > old) { GamePrefs.setBest(this, k, v); return us ? S.t("أفضل نتيجة لكم!") : S.t("أفضل نتيجة لك!"); }
        String o = words != null ? words : num(old); return old <= 0 ? null : us ? S.t("أفضل نتيجة لكم: %s", o) : S.t("أفضل نتيجة لك: %s", o);
    }

    /** a bar that empties with the time, red in its last five seconds with the tick sound */
    protected final class TimeBar {
        private final View fill; private final long total; private int shown = -1; private boolean red;
        TimeBar(float w, float h, FrameLayout.LayoutParams where, int ground, long totalMs) {
            total = totalMs; FrameLayout f = new FrameLayout(GameActivity.this); f.setBackground(round(ground, h / 2)); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            fill = new View(GameActivity.this); fill.setBackground(round(GameLook.GOLD, h / 2)); f.addView(fill, new FrameLayout.LayoutParams(px(w), px(h), Gravity.TOP | (rtl ? Gravity.RIGHT : Gravity.LEFT))); root.addView(f, where);
        }
        void set(long leftMs) {
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fill.getLayoutParams(); int full = ((View) fill.getParent()).getLayoutParams().width, w = Math.round(full * Math.min(1f, leftMs / (float) total));
            if (w != p.width) { p.width = w; fill.setLayoutParams(p); }
            int s = (int) ((leftMs + 999) / 1000); if (s == shown) return; shown = s;
            if (red != (s <= 5)) { red = s <= 5; fill.setBackground(round(red ? L.pink : GameLook.GOLD, p.height / scale / 2)); }
            if (s > 0 && s <= 5) play(QuizSound.TICK);
        }
    }
    /**
     * One moment told large: a small line, the big words and a line under them, with one character standing beside them (`who` -1: nobody, the words take the whole width). The simple look has
     * the words alone. Returns the height where the words end.
     */
    protected final void moment(String small, String big, String sub, int who, char look, String name) {
        boolean man = scene.on() && who >= 0; float w = man ? 1080 : 1728;
        float most = 150; if (name != null) { String whole = name.replace(' ', '\u00A0'); big = big.replace(name, whole); most = fitLine(whole, 150, w); if (sub != null) sub = sub.replace(name, whole); }   // a name stays on one line: «لاعب ٤», never its number alone
        if (man) { scene.man(who, look, 150, 210, 560, look == GamePeople.WON ? GameScene.ACT : GameScene.BOB); if (name != null) root.addView(plate(name, 64, true, 540), scene.box(540, 110, 160, 806)); }
        if (small != null) root.addView(text(small, fitLine(small, 60, w), GameLook.LAMP, true), at(w, 92, 96, 190));
        TextView b = text(big, fitSize(big, most, w, 380, 2), GameLook.WHITE, true); b.setMaxLines(2); b.setGravity(Gravity.CENTER_VERTICAL); root.addView(b, at(w, 460, 96, 250));   // 40 px over and under the lines: the dots of a last «ي» hang below them
        if (sub != null) { TextView s = text(sub, fitSize(sub, 56, w, 150, 2), GameLook.WHITE, false); s.setMaxLines(2); root.addView(s, at(w, 150, 96, 690)); }
    }
}
