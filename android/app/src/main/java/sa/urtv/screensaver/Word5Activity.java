package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import sa.urtv.screensaver.games.word5.Word5Game;
import sa.urtv.screensaver.games.word5.Word5Keys;
import sa.urtv.screensaver.games.word5.Word5Text;
import sa.urtv.screensaver.games.word5.Word5Words;

/**
 * «خمّن الكلمة» (games/word5/SPEC.md, docs/GAMES-KIT.md, docs/GAMES-LOOK.md): everyone together against the word, on one board. The rows of tiles stand at the start side and the keyboard
 * (28 letters, «إدخال», «حذف») at the end side. With the remote: arrows move over the keys and wrap around, OK types. With phones every phone has the letters and writes in the SAME line, the
 * TV shows each letter as it comes; one phone can write while the rest look at the TV, and the remote's keyboard stays. No turns and no winner among them. The tiles and the keys are Arabic
 * in both languages, so they run right to left even in the English interface; a tile shows the letter exactly as its key does, and the end shows the word in its own spelling. The rules are
 * Word5Game (tests/Word5Test.java).
 */
public class Word5Activity extends GameActivity {
    private enum Screen { SETUP, LOBBY, PLAY, END }
    private static final int GRID_W = 718, KEY = 136, KEYS_Y = 268;

    private Screen screen = Screen.SETUP;
    private GameChips chips;
    private Word5Words words;
    private Word5Game game;
    private Word5Words.Answer answer;
    private final Word5Keys keys = new Word5Keys();
    private String message = "";   // with phones in both languages: they show it too
    private boolean shake;
    private int sel; private String more;
    private View[] faces = new View[0];

    @Override protected String id() { return "word5"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP}; }
    @Override protected boolean inPlay() { return screen == Screen.PLAY; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Map<?, ?> a = GameData.load(this, "word5-answers", GamesBoardData::answers, GamesBoardData::answers);
        Map<?, ?> g = GameData.load(this, "word5-guesses", GamesBoardData::guesses, GamesBoardData::guesses);
        words = GamesBoardData.word5(a, g);
        GameData.refresh(this, "word5-answers", GamesBoardData::answers, GamesBoardData.ANSWERS_BYTES);
        GameData.refresh(this, "word5-guesses", GamesBoardData::guesses, GamesBoardData.GUESSES_BYTES);
        chips = new GameChips();
        chips.add("tries", S.t("المحاولات"), new String[] {num(Word5Game.TRIES[0]), num(Word5Game.TRIES[1]), num(Word5Game.TRIES[2])}, 0);
        chips.add("kids", S.t("الفئة"), new String[] {S.t("للجميع"), S.t("أطفال")}, 0);
        modeChip(chips);
        remembered(soundChip(chips));
    }

    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    /** every number a phone may tap: the 31 letters, «إدخال» and «حذف» (Word5Keys) */
    private static final int[] TAPS = new int[Word5Keys.KEYS];
    static { for (int i = 0; i < TAPS.length; i++) TAPS[i] = i; }
    /** what every phone draws: the line so far, the keys' colours, the rows already played and the word about the last guess. It is on the TV too, so it is the same for everyone. */
    private String board() {
        StringBuilder k = new StringBuilder(), rows = new StringBuilder();
        for (int i = 0; i < Word5Keys.ENTER; i++) k.append(game.key(letterOf(i)));
        for (int i = 0; i < game.row(); i++) { rows.append(i > 0 ? "," : "").append('[').append(GamePhoneRoom.esc(game.guessShown(i))).append(",\""); for (int c : game.colours(i)) rows.append(c); rows.append("\"]"); }
        return "{\"l\":" + GamePhoneRoom.esc(game.typingShown()) + ",\"k\":\"" + k + "\",\"r\":[" + rows + "],\"m\":" + GamePhoneRoom.esc(message) + "}";
    }
    /** a word that is on the TV and, with phones, on them too */
    private String both(S.Say w) { return onPhones() ? S.both(w) : w.say(); }
    private String tryLine() { return S.t("المحاولة %s من %s", num(Math.min(game.row() + 1, game.tries)), num(game.tries)); }
    /** a new row: a new card, so a tap that was meant for the row before counts for nothing */
    private void sendCards() {
        if (!onPhones() || game == null || game.over()) return;
        String x = board(); for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.KEYS, "", S.both(() -> tryLine()), "", null, TAPS, -1, x);
    }
    /** a letter came or went: the same card, its line written again */
    private void sendLine() {
        if (!onPhones() || game == null || game.over()) return;
        String x = board(); for (int i = 0; i < phones.room.count(); i++) phones.room.more(i, x);
    }
    @Override protected void onTick(long now) {
        if (screen != Screen.PLAY || !onPhones() || game == null) return;
        for (int i = 0; i < phones.room.count(); i++) for (int k : phones.room.take(i)) {
            if (i < faces.length && faces[i] != null) scene.pop(faces[i]);   // who is writing
            int row = game.row(); press(k, false); if (screen != Screen.PLAY || game.row() != row) return;   // the row is entered: the other taps were for it
        }
    }
    // the switch keeps the board: the same word, the same rows
    @Override protected int[] goesOnWith(boolean toPhones) { return new int[] {1, GamePhoneRoom.MAX_PLAYERS}; }
    @Override protected void onSwitched(String[] seats) { sendCards(); }
    private void startWithPhones() {
        if (takeSeats(1, GamePhoneRoom.MAX_PLAYERS, null) == null) return;
        begin();
    }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (words == null) { toast(S.t("قريبًا")); return; }
        if (chips.picked("phones") == 1) {
            if (!allHere()) { closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return; }   // all here: «العب من جديد» with the same people
        } else closePhones();   // the switch is off: the remote plays alone, as it always did
        begin();
    }
    private void begin() {
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id()));
        answer = words.free(chips.picked("kids") == 1, recent, new Random());
        GamePrefs.remember(this, id(), Collections.singletonList(answer.word));
        game = new Word5Game(words, answer.word, Word5Game.TRIES[chips.picked("tries")]);
        keys.set(0); message = ""; shake = false;
        maybe = ""; more = null; screen = Screen.PLAY; effect(GameSounds.FLIP, .5f, 0);
        sendCards();
        redraw();
    }

    @Override protected void onEndRound() { ended(); }   // «إنهاء الجولة» shows the word before leaving (the result screen says «الكلمة كانت»)

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) {
            if (back) { finish(); return; }
            int v = keyButtons(sel, 3, ok, dx);
            if (v >= 0) { sel = v; redraw(); }
            else if (v == -1) start(); else if (v == -2) { closePhones(); screen = Screen.SETUP; redraw(); } else finish();
            return;
        }
        shake = false;
        // only what a key changes is drawn again (a key press used to rebuild the whole board: 46 % janky frames while typing)
        if (back) { openPause(); return; }   // Back pauses at once: a letter is deleted with «حذف» (or the red key), never by Back
        if (!ok) {
            // the keys are Arabic: «next» is to the left in both languages, and dx is already turned toward the end of the interface's line
            int was = keys.key();
            keys.move(dy < 0 ? Word5Keys.UP : dy > 0 ? Word5Keys.DOWN : (dx > 0) == rtl ? Word5Keys.NEXT : Word5Keys.PREV);
            drawKey(was); drawKey(keys.key());
            return;
        }
        press(keys.key(), true);
    }
    /** one key, from the remote (`remote`: the focus follows) or from a phone: a letter, «حذف» or «إدخال», always in the one line */
    private void press(int k, boolean remote) {
        if (k == Word5Keys.DELETE) { if (game.delete()) { message = ""; typedChanged(); } return; }
        if (k == Word5Keys.ENTER) { if (remote || !justWarned()) enterGuess(); return; }
        if (!game.type(letterOf(k), shownOf(k).charAt(0))) { play(QuizSound.LOW); return; }
        message = "";
        if (remote && game.typing().length() == Word5Text.LENGTH) { int was = keys.key(); keys.set(Word5Keys.ENTER); drawKey(was); drawKey(Word5Keys.ENTER); }   // a full row: the next OK enters it
        typedChanged();
    }
    private void enterGuess() {
        if (game.typing().length() == Word5Text.LENGTH && !words.accepts(game.typing()) && !game.typing().equals(maybe)) {   // not in the list (a typo like «ابتثج»): said once, nothing is lost; the same word entered again is taken
            maybe = game.typing(); maybeAt = System.currentTimeMillis(); message = both(() -> S.t("مو في قائمة الكلمات، إدخال مرة ثانية إذا أنت متأكد")); shake = true; play(QuizSound.LOW); sendLine(); redraw(); return;
        }
        maybe = "";
        Word5Game.Entered e = game.enter();
        if (e == Word5Game.Entered.SHORT) { message = both(() -> S.t("الكلمة خمسة حروف")); play(QuizSound.LOW); refreshLine(); sendLine(); return; }
        if (e == Word5Game.Entered.UNKNOWN) { message = both(() -> S.t("ما نعرف هذي الكلمة")); shake = true; keys.set(Word5Keys.DELETE); play(QuizSound.LOW); sendLine(); }
        else if (e == Word5Game.Entered.NEXT) { message = ""; keys.set(0); effect(GameSounds.FLIP, .5f, 0); sendCards(); }
        else { play(e == Word5Game.Entered.WON ? QuizSound.FANFARE : QuizSound.LOW); ended(); }
        redraw();
    }
    /** the word is found, the rows are used up or the round was ended: the same end. Someone alone (the remote, or one phone) has their best result kept: the fewest tries. */
    private void ended() {
        screen = Screen.END; sel = 0; more = null;
        if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون"));
        if (onPhones() && phones.room.active() > 1) return;
        String kind = "tries." + game.tries + (chips.picked("kids") == 1 ? ".kids" : ""); int old = GamePrefs.best(this, id() + "." + kind);
        more = bestLine(kind, game.won() ? 100 - game.row() : 0, S.t("%s من %s", num(100 - old), num(game.tries)));
    }

    /** the colour keys: green is «إدخال», red is «حذف» (green moves the focus to «إدخال») */
    @Override protected boolean onColourKey(int colour) {
        if (screen != Screen.PLAY || game == null || game.over()) return false;
        if (colour == 2) { int was = keys.key(); keys.set(Word5Keys.ENTER); drawKey(was); drawKey(Word5Keys.ENTER); enterGuess(); return true; }
        if (colour == 1) { if (game.delete()) { message = ""; typedChanged(); } return true; }
        return false;
    }
    /** the second tap of a quick double «إدخال» from the phones comes before anyone has read the warning: it takes nothing */
    private boolean justWarned() { return game.typing().equals(maybe) && System.currentTimeMillis() - maybeAt < WARN_MS; }
    static final long WARN_MS = 1500; private long maybeAt;
    private String maybe = "";   // a guess that is not in the list: «إدخال» again takes it (the list is short, a real word may be missing)

    /** the keyboard key a letter key types: ة is ه, ى is ي and ء is ا (Word5Text folds them the same way) */
    private int letterOf(int k) {
        return k == Word5Keys.TAA ? Word5Text.ALPHABET.indexOf('ه') : k == Word5Keys.YAA ? Word5Text.ALPHABET.indexOf('ي') : k == Word5Keys.HAMZA ? Word5Text.ALPHABET.indexOf('ا') : k;
    }
    private static final String EXTRA = "ةىء";
    /** the character a key shows and types on the tile: the letter, or one of ة ى ء as typed */
    private static String shownOf(int k) { return k < Word5Keys.LETTERS ? String.valueOf(Word5Text.ALPHABET.charAt(k)) : String.valueOf(EXTRA.charAt(k - Word5Keys.TAA)); }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    @Override protected int[][] howtoRemote() { return new int[][] {{3000}, {600, 500, 500, 500, 500, 500, 700, 1000}, {2400, 900, 2400}}; }
    private void showWord(String word, int n) { for (int i = 0; i < n; i++) { char c = word.charAt(i); int k = Word5Text.ALPHABET.indexOf(c); game.type(letterOf(k < 0 ? Word5Keys.TAA : k), c); } }
    private static int keyOf(char c) { int k = Word5Text.ALPHABET.indexOf(c); return k < 0 ? Word5Keys.TAA : k; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        Word5Game g = game; Word5Words.Answer a = answer; Screen on = screen; int k = keys.key(), se = sel, b = s.beat; String m = message, mo = more; boolean sh = shake, ph = s.way.equals(HowToScript.PHONES);
        View[] f = faces, kv = keyView; java.util.List<View>[] rv = rowViews; TextView lv = lineView; View hr = hintsRow; float[] z = {tile, gridW, keyX, keyW};
        try {
            answer = new Word5Words.Answer(HowToShow.HIDDEN.replace('ة', 'ه'), HowToShow.HIDDEN, "car", 1, true); game = new Word5Game(words, answer.word, Word5Game.TRIES[0]); screen = Screen.PLAY; message = ""; more = null; shake = false; sel = 0; keys.set(0);
            int typed = s.step == 1 ? Math.min(5, b) : 0; if (s.step == 1 && typed > 0) keys.set(b >= 6 ? Word5Keys.ENTER : keyOf(HowToShow.TRY.charAt(typed - 1)));
            if (s.step == 1) { showWord(HowToShow.TRY, typed); if (b == 7) { game.enter(); keys.set(0); } }
            if (s.step == 2) { showWord(HowToShow.TRY, 5); game.enter(); if (b > 0) { showWord(HowToShow.HIDDEN, 5); keys.set(Word5Keys.ENTER); } if (b == 2) { game.enter(); screen = Screen.END; } }
            if (!ph) v.remote(s.step == 1 && b > 0 && b < 7 || s.step == 2 && b == 1 ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; answer = a; screen = on; keys.set(k); sel = se; message = m; more = mo; shake = sh; faces = f; keyView = kv; rowViews = rv; lineView = lv; hintsRow = hr; tile = z[0]; gridW = z[1]; keyX = z[2]; keyW = z[3]; }
    }

    // ---------------------------------------------------------------- the screens

    /** x of column `i` of an Arabic row (column 0 at the right in both languages), from the start edge of a block `width` wide */
    private float col(int i, float size, float width, int n) {
        float fromRight = i * size;
        return rtl ? fromRight : width - size - fromRight;
    }

    /** in its place, in the word but elsewhere, not in the word */
    private static int fill(int c) { return c == Word5Game.GREEN ? GameLook.LEAF : c == Word5Game.YELLOW ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x9E); }
    private static int ink(int c) { return c == Word5Game.GREEN || c == Word5Game.YELLOW ? GameLook.WORD : GameLook.soft(GameLook.WHITE, 0xCC); }

    @Override protected void draw() {
        if (screen == Screen.SETUP) { setup(chips, S.t("ابدأ")); return; }
        if (screen == Screen.LOBBY) { drawPhoneLobby(1, 12); return; }
        gameGround(); boolean end = screen == Screen.END;
        // the rows of tiles, at the start side, the whole height
        int rows = game.tries;
        tile = Math.min(864f / rows, GRID_W / 5f); gridW = 5 * tile;
        rowViews = new java.util.ArrayList[rows];
        for (int r = 0; r < rows; r++) drawRow(r);
        // the end side: a line of words, then the keyboard (or, at the end, the word and the buttons)
        float x = 96 + GRID_W + 64, w = 1728 - GRID_W - 64;
        keyX = x; keyW = w;
        if (end) { drawEnd(x, w); return; }
        int n = onPhones() ? phones.room.count() : 0; float head = n > 0 ? 400 : w;
        root.addView(text(gameName(), fitLine(gameName(), 60, head), GameLook.LAMP, true), at(head, 88, x, 84));
        faces = new View[n]; float each = n == 0 ? 0 : Math.min(96, 530f / n);
        for (int i = 0; i < n; i++) if (scene.on()) faces[i] = scene.man(phones.room.look(i), GamePeople.THINK, 96 + (n - 1 - i) * each, 76, Math.min(92, each), GameScene.STILL);   // everyone who writes in this line
        lineView = text("", 48, GameLook.WHITE, true); lineView.setGravity(android.view.Gravity.CENTER_VERTICAL); lineView.setMaxLines(1);
        root.addView(lineView, at(w, 80, x, 180));
        refreshLine();
        keyView = new View[Word5Keys.KEYS];
        for (int k = 0; k < Word5Keys.KEYS; k++) drawKey(k);
        drawHints();
    }

    private float tile, gridW, keyX, keyW;
    private java.util.List<View>[] rowViews;
    private View[] keyView = new View[Word5Keys.KEYS];
    private TextView lineView; private View hintsRow;

    /** row r of the tiles (the typed one with its cursor), replacing what was there */
    private void drawRow(int r) {
        boolean end = screen == Screen.END;
        if (rowViews[r] != null) for (View v : rowViews[r]) root.removeView(v);
        rowViews[r] = new java.util.ArrayList<>();
        String shown = r < game.row() ? game.guessShown(r) : r == game.row() && !end ? game.typingShown() : "";   // what the player typed (ة stays ة); the colours are the rules'
        int[] cs = r < game.row() ? game.colours(r) : null;
        boolean current = r == game.row() && !end;
        for (int i = 0; i < 5; i++) {
            boolean filled = i < shown.length(); int fill = cs != null ? fill(cs[i]) : filled ? GameLook.CARD : current && i == shown.length() ? GameLook.STONE : GameLook.soft(GameLook.WHITE, current ? 0x66 : 0x30);   // an empty tile is light: the page is not a dark wall, and a letter that is not in the word stays the only dark one
            final FrameLayout t = cell(fill, current && i == shown.length(), 26);
            if (filled) t.addView(glyph(String.valueOf(shown.charAt(i)), tile * .66f, cs == null ? GameLook.WORD : ink(cs[i])), new FrameLayout.LayoutParams(-1, -1));
            root.addView(t, at(tile, tile, 96 + col(i, tile, gridW, 5), 96 + r * tile));
            rowViews[r].add(t);
            if (current && shake && animate) t.animate().translationX(px(16)).setDuration(60).withEndAction(() -> t.animate().translationX(-px(16)).setDuration(90).withEndAction(() -> t.animate().translationX(0).setDuration(60)));
        }
    }

    /** key k (a letter, one of ة ى ء, «إدخال» or «حذف») with or without the focus, replacing what was there */
    private void drawKey(int k) {
        if (screen != Screen.PLAY || keyView == null || k < 0 || k >= keyView.length) return;
        if (keyView[k] != null) root.removeView(keyView[k]);
        float kw = keyW / 7, y = KEYS_Y + (k < Word5Keys.LETTERS ? k / Word5Keys.COLS : 4) * KEY;
        boolean focus = keys.key() == k, wide = k == Word5Keys.ENTER || k == Word5Keys.DELETE;
        float width = wide ? 2 * kw : kw, at;
        if (wide) { int first = k == Word5Keys.ENTER ? 3 : 5; at = Math.min(col(first, kw, keyW, 7), col(first + 1, kw, keyW, 7)); }   // columns 3 and 4, and 5 and 6
        else at = col(k < Word5Keys.LETTERS ? k % Word5Keys.COLS : k - Word5Keys.TAA, kw, keyW, 7);
        int c = wide ? 0 : game.key(letterOf(k));   // ة ى ء are spellings of ه ي ا (one letter for the rules): they take their letter's colour, so a ه that came out green is green on ة too
        FrameLayout v = cell(k == Word5Keys.ENTER ? GameLook.GOLD : k == Word5Keys.DELETE ? GameLook.WORD : c == 0 ? GameLook.CARD : fill(c), focus, 24);
        if (wide) { String word = k == Word5Keys.ENTER ? S.t("إدخال") : S.t("حذف"); v.addView(centered(word, fitLine(word, 48, width - 70), k == Word5Keys.ENTER ? GameLook.WORD : GameLook.WHITE, true), new FrameLayout.LayoutParams(-1, -1)); }
        else v.addView(glyph(shownOf(k), 66, c == 0 ? GameLook.WORD : ink(c)), new FrameLayout.LayoutParams(-1, -1));
        keyView[k] = v;
        root.addView(v, at(width, KEY, keyX + at, y));
    }

    private void refreshLine() {
        if (lineView == null) return;
        boolean say = !message.isEmpty(); String t = say ? S.here(message) : tryLine();
        lineView.setText(t); lineView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, fitLine(t, 48, keyW - 60) * scale);
        lineView.setTextColor(say ? GameLook.WORD : GameLook.WHITE); lineView.setBackground(say ? round(GameLook.LAMP, 22) : null); lineView.setPadding(px(say ? 26 : 0), 0, px(say ? 26 : 0), px(8));
    }

    private void drawHints() {
        if (hintsRow != null) root.removeView(hintsRow);
        hints("◀ ▶ ▲ ▼", S.t("الحرف"), S.t("اختيار"), S.t("اكتب"), S.t("أخضر"), S.t("إدخال"), S.t("رجوع"), S.t("توقف"));
        hintsRow = root.getChildAt(root.getChildCount() - 1);
    }

    /** a letter typed or deleted: the typed row, the line and the last hint, nothing else */
    private void typedChanged() {
        drawRow(game.row());
        refreshLine();
        drawHints(); sendLine();
    }

    private void drawEnd(float x, float w) {
        boolean won = game.won(); String head = won ? S.t("كفو!") : S.t("الكلمة كانت");
        root.addView(text(head, fitLine(head, 84, more == null ? w : 480), GameLook.WHITE, true), at(more == null ? w : 480, 124, x, 84));
        if (more != null) { TextView t = centered(more, fitLine(more, 42, 400), GameLook.WORD, true); t.setBackground(round(GameLook.LAMP, 24)); t.setPadding(px(16), 0, px(16), px(8)); root.addView(t, atEnd(440, 88, 96, 100)); }
        TextView word = card(answer.display, 168, won ? GameLook.GOLD : GameLook.CARD, w, 272, 1); root.addView(word, at(w, 272, x, 226)); if (won) scene.pop(word);
        if (en && !answer.en.isEmpty()) root.addView(centered(answer.en, fitLine(answer.en, 52, w), GameLook.LAMP, true), at(w, 76, x, 508));
        int n = onPhones() ? Math.min(5, phones.room.count()) : 3; float each = Math.min(290, w / n), size = Math.min(270, each);
        for (int i = 0; i < n; i++) scene.man(onPhones() ? phones.room.look(i) : GamePeople.seat(i), won ? GamePeople.WON : GamePeople.LOST, 96 + w / 2 + (n / 2f - i - 1) * each + (each - size) / 2, 856 - size * 1.04f, size, won ? GameScene.ACT : GameScene.BOB);
        String[] l = endLabels(); float[] bw = {(w - 48) * .33f, (w - 48) * .41f, (w - 48) * .26f}; float bx = x; for (int i = 0; i < 3; i++) { root.addView(pill(l[i], fitLine(l[i], 44, bw[i] - 56), sel == i, i == 0), at(bw[i], 112, bx, 848)); bx += bw[i] + 24; }
        if (won && confetti) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
}
