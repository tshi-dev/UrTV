package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sa.urtv.screensaver.games.charades.CharadesWords;
import sa.urtv.screensaver.games.draw.DrawGame;

/**
 * «ارسم وخمّن» (docs/GAMES-NEW.md): one phone draws a word, the TV shows the strokes as they come (the phone server's /api/draw, the only route that takes more than a
 * kilobyte), the other phones type guesses. 3 to 10 people, phones only: the phone is the pen. The rules are DrawGame (no Android); the words are the charades bank, nothing repeats on this TV.
 */
public class DrawActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, DRAW, REVEAL, BOARD, END }
    static final long REVEAL_MS = 9_000, BOARD_MS = 6_000;
    private Screen screen = Screen.SETUP;
    private List<CharadesWords.Word> words; private CharadesWords.Deck deck; private DrawGame game; private long roundMs; private int shownRev = -1; private Board board; private List<int[]> ink = new ArrayList<>();

    @Override protected String id() { return "draw"; }
    @Override protected boolean inPlay() { return screen == Screen.DRAW || screen == Screen.REVEAL || screen == Screen.BOARD; }

    /** the drawing: the strokes of the drawer's card, scaled from the phone's 0 to 1000 to the board (a square, as on the phone) */
    private final class Board extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private List<int[]> strokes = new ArrayList<>();
        Board(Context c) { super(c); pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); }
        void set(List<int[]> s) { strokes = s; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            pen.setColor(GameLook.WORD); pen.setStrokeWidth(Math.max(4f, getWidth() / 90f));
            float sx = getWidth() / 1000f, sy = getHeight() / 1000f;
            for (int[] st : strokes) {
                if (st.length < 2) continue;
                Path p = new Path(); p.moveTo(st[0] * sx, st[1] * sy);
                if (st.length == 2) p.lineTo(st[0] * sx + 0.1f, st[1] * sy);
                for (int i = 2; i + 1 < st.length; i += 2) p.lineTo(st[i] * sx, st[i + 1] * sy);
                c.drawPath(p, pen);
            }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        words = GameData.load(this, "charades", CharadesActivity.PUBLISHED, CharadesActivity.STARTER);
        chips = new GameChips().add("turns", S.t("أدوار كل لاعب"), nums(DrawGame.TURNS), 0).add("time", S.t("الوقت"), seconds(DrawGame.SECONDS), 1).add("kids", S.t("للأطفال"), onOff(), 0);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (deck != null) { List<String> r = deck.recent(); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }

    private void start() {
        closePhones(); game = null;
        if (words == null) { toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(DrawGame.MIN_PLAYERS, DrawGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in == null) return;
        names = in; who = cast(in.length, true);
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id())); Collections.reverse(recent);
        deck = new CharadesWords.Deck(words, true, chips.picked("kids") == 1, recent, rnd);
        game = new DrawGame(in.length, DrawGame.TURNS[chips.picked("turns")]); score = new GameScore(in.length);
        roundMs = DrawGame.SECONDS[chips.picked("time")] * 1000L;
        toDraw();
    }
    private void guessCard(int p, String note) { phones.room.card(p, GamePhoneRoom.TEXT, names[game.drawer()], S.t("خمّن الرسمة"), note, new String[] {S.t("تخمينك")}, null, -1); }

    private void toDraw() {
        while (game.phase == DrawGame.Phase.DRAW && away(game.drawer())) { game.endRound(); game.next(); }   // whoever left has no turn
        CharadesWords.Word w = game.phase == DrawGame.Phase.END ? null : deck.draw();
        if (w == null) { toEnd(); return; }
        game.setWord(w.text[0], w.text[1]); shownRev = -1; ink = new ArrayList<>(); int d = game.drawer();
        for (int i = 0; i < game.players; i++) {
            if (i == d) phones.room.card(i, GamePhoneRoom.DRAW, S.t("ارسم"), w.text(en), S.t("لا تكتب حروفًا ولا أرقامًا"), null, null, -1);
            else guessCard(i, "");
        }
        go(Screen.DRAW);
    }
    private String word() { return en && !game.alt.isEmpty() ? game.alt : game.word; }
    private void toReveal() {
        ink = phones.room.strokes(game.drawer()); game.endRound(); keep();
        for (int i = 0; i < game.players; i++) { score.points[i] = game.score[i]; score.last[i] = game.gained[i]; }
        play(game.correct > 0 ? QuizSound.CHIME : QuizSound.LOW);
        for (int i = 0; i < game.players; i++) phoneSay(i, S.t("الكلمة: %s", word()), pointsWord(game.gained[i]), "", null, null, game.drawer(), game.correct > 0 ? GamePeople.WON : GamePeople.LOST);
        go(Screen.REVEAL);
    }
    private void onward() { if (screen == Screen.REVEAL) { go(Screen.BOARD); return; } game.next(); toDraw(); }
    private void toEnd() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.t("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); toEnd(); } }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return; long age = age();
        if (screen == Screen.DRAW) {
            int d = game.drawer(); boolean all = true, more = false;
            for (int p = 0; p < game.players; p++) {
                if (p == d || game.isRight(p)) continue;
                String[] t = phones.room.typed(p);
                if (t != null && game.guess(p, t[0])) { phones.room.hold(p, S.t("صح! %s", word())); play(QuizSound.CHIME); more = true; continue; }
                if (t != null) guessCard(p, S.t("ليست هذه، جرّب غيرها"));
                all &= away(p);
            }
            int rev = phones.room.drawRev(d);
            if (rev != shownRev) { shownRev = rev; ink = phones.room.strokes(d); if (board != null) board.set(ink); }
            if (all || away(d) || roundMs > 0 && age >= roundMs) { toReveal(); return; }   // the drawer's phone left, or nobody is left to guess: the round is over
            if (more) redraw(); else if (bar != null) bar.set(Math.max(0, roundMs - age));
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case END: keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return;
            default: if (back) openPause(); else if (ok) { if (screen == Screen.DRAW) toReveal(); else onward(); }
        }
    }

    // ---- the screens
    static final float PAPER = 868, LEFT = 96, ROOM = 820;
    /** the paper with the drawing at the end side; what is said and who plays at the start side */
    private void paper() {
        gameGround(); FrameLayout f = new FrameLayout(this); f.setBackground(scene.on() ? raised(GameLook.CARD, 36, 12) : round(GameLook.CARD, 36));
        board = new Board(this); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(PAPER - 40), px(PAPER - 40)); p.setMargins(px(20), px(14), px(20), 0); f.addView(board, p); board.set(ink); root.addView(f, atEnd(PAPER, PAPER, 96, 84));
    }
    /** the ones who guess, in one row or two; saffron when they have the word */
    private void guessers(String[] over) {
        List<Integer> v = new ArrayList<>(); for (int p = 0; p < game.players; p++) if (p != game.drawer()) v.add(p);
        int n = v.size(), first = n > 5 ? (n + 1) / 2 : n; int[] a = new int[first], b = new int[n - first]; for (int i = 0; i < n; i++) if (i < first) a[i] = v.get(i); else b[i - first] = v.get(i);
        boolean two = b.length > 0, full = scene.on(); float room = two ? ROOM : Math.min(ROOM, n * 260), y = two ? full ? 676 : 700 : full ? 800 : 760;
        people(a, LEFT + (ROOM - room) / 2, room, y, two ? 118 : 176, GamePeople.THINK, game::isRight, this::away, two ? null : over); if (two) people(b, LEFT, ROOM, full ? 842 : 820, 118, GamePeople.THINK, game::isRight, this::away, null);   // two rows have no room for a line over the heads: the points are on the next screen
    }
    private void line(String s, float size, int colour, float y, float h) { root.addView(centered(s, fitLine(s, size, ROOM), colour, true), at(ROOM, h, LEFT, y)); }
    @Override protected void draw() {
        bar = null; board = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("افتح الغرفة")); return;
            case LOBBY: drawPhoneLobby(DrawGame.MIN_PLAYERS, DrawGame.MAX_PLAYERS); return;
            case DRAW: {
                paper(); int d = game.drawer(); boolean full = scene.on();
                line(S.t("الرسم عند %s", names[d]), 62, GameLook.LAMP, 78, 92); line(S.t("خمّنوا من جوالاتكم"), 42, GameLook.WHITE, 158, 64);
                people(new int[] {d}, LEFT, ROOM, full ? 470 : 330, 250, GamePeople.CALM, null, null, null); guessers(null);
                time(1004, ROOM, 922, roundMs);
                hints(S.t("اختيار"), S.t("اكشف الكلمة"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case REVEAL: {
                paper(); String w = word(); int n = game.correct; line(S.t("الكلمة"), 50, GameLook.LAMP, 92, 80);
                root.addView(card(w, 110, GameLook.GOLD, ROOM, 230, 2), at(ROOM, 230, LEFT, 176));
                line(n == 0 ? S.t("ما أحد خمّن") : S.t("%s للرسم: %s", names[game.drawer()], pointsWord(game.gained[game.drawer()])), 48, GameLook.WHITE, 424, 76);
                String[] over = new String[game.players]; for (int p = 0; p < over.length; p++) if (game.gained[p] > 0) over[p] = "+" + num(game.gained[p]); guessers(over);
                hints(S.t("اختيار"), S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case BOARD: points(S.t("الترتيب"), S.t("الدور %s من %s", num(game.round + 1), num(game.rounds()))); hints(S.t("اختيار"), game.round + 1 >= game.rounds() ? S.t("النتيجة النهائية") : S.t("الدور الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, null, sel);
        }
    }
}
