package sa.urtv.screensaver;

import android.os.Bundle;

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
    private List<CharadesWords.Word> words; private CharadesWords.Deck deck; private DrawGame game; private long roundMs; private int shownRev = -1; private List<int[]> ink = new ArrayList<>();

    @Override protected String id() { return "draw"; }
    @Override protected boolean inPlay() { return screen == Screen.DRAW || screen == Screen.REVEAL || screen == Screen.BOARD; }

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
        keep(); game = null;
        if (words == null) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        String[] same = samePeople(); if (same != null) { begin(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(DrawGame.MIN_PLAYERS, DrawGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) begin(in);
    }
    private void begin(String[] in) {
        names = in; who = cast(in.length, true);
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id())); Collections.reverse(recent);
        deck = new CharadesWords.Deck(words, true, chips.picked("kids") == 1, recent, rnd);
        game = new DrawGame(in.length, DrawGame.TURNS[chips.picked("turns")]); score = new GameScore(in.length);
        roundMs = DrawGame.SECONDS[chips.picked("time")] * 1000L;
        toDraw();
    }
    private void guessCard(int p, String note) { phones.room.card(p, GamePhoneRoom.TEXT, names[game.drawer()], S.p("خمّن الرسمة"), note, new String[] {S.p("تخمينك")}, null, -1); }

    private void toDraw() {
        while (game.phase == DrawGame.Phase.DRAW && away(game.drawer())) { game.endRound(); game.next(); }   // whoever left has no turn
        CharadesWords.Word w = game.phase == DrawGame.Phase.END ? null : deck.draw();
        if (w == null) { toEnd(); return; }
        game.setWord(w.text[0], w.text[1]); shownRev = -1; ink = new ArrayList<>(); int d = game.drawer();
        for (int i = 0; i < game.players; i++) {
            if (i == d) phones.room.card(i, GamePhoneRoom.DRAW, S.p("ارسم"), w.text(en), S.p("لا تكتب حروفًا ولا أرقامًا"), null, null, -1);
            else guessCard(i, "");
        }
        phones.room.lit(d);
        turned(); go(Screen.DRAW);
    }
    private String word() { return en && !game.alt.isEmpty() ? game.alt : game.word; }
    private void toReveal() {
        read(); ink = phones.room.strokes(game.drawer()); game.endRound(); keep();
        for (int i = 0; i < game.players; i++) { score.points[i] = game.score[i]; score.last[i] = game.gained[i]; }
        if (game.correct > 0) play(QuizSound.CHIME);
        for (int i = 0; i < game.players; i++) { int got = game.gained[i]; phoneSay(i, S.p("الكلمة: %s", word()), S.both(() -> pointsWord(got)), "", null, null, game.drawer(), game.correct > 0 ? GamePeople.WON : GamePeople.LOST); }
        go(Screen.REVEAL);
    }
    private void onward() { if (screen == Screen.REVEAL) { go(Screen.BOARD); return; } game.next(); toDraw(); }
    private void toEnd() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); toEnd(); } }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private boolean read() {
        boolean more = false; if (!onPhones()) return false;
        for (int p = 0; p < game.players; p++) {
            if (p == game.drawer() || game.isRight(p)) continue;
            String[] t = phones.room.typed(p); if (t == null) continue;
            if (game.guess(p, t[0])) { phones.room.hold(p, S.p("صح! %s", word())); play(QuizSound.CHIME); more = true; } else guessCard(p, S.p("مو هذي، جرّب غيرها"));
        }
        return more;
    }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return; long age = age();
        if (screen == Screen.DRAW) {
            int d = game.drawer(); boolean all = true, more = read();
            for (int p = 0; p < game.players; p++) if (p != d && !game.isRight(p)) all &= away(p);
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
    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        DrawGame g = game; Screen on = screen; long ms = roundMs; List<int[]> was = ink; int rev = shownRev; Board b = board; Runnable back = aside(s.step < 2 ? s.before(false) + 5000 : 0);
        try {
            game = new DrawGame(3, 1); roundMs = 60_000; screen = s.step < 2 ? Screen.DRAW : s.beat == 0 ? Screen.REVEAL : Screen.BOARD;
            if (s.step == 0) ink = HowToShow.ink(HowToShow.SUN, new int[] {0, 1, 4, 7, 9}[s.beat]);
            else {   // the second round: another one draws
                game.endRound(); game.next(); String w = S.tv("بيت"); game.setWord(w, w); ink = HowToShow.ink(HowToShow.HOUSE, s.step == 1 && s.beat == 0 ? 2 : 4); if (s.step == 2 || s.beat == 3) game.guess(0, w);
                if (s.step == 2) { game.guess(2, w); game.endRound(); for (int i = 0; i < 3; i++) score.add(i, game.gained[i]); }
            }
            draw();
        } finally { game = g; screen = on; roundMs = ms; ink = was; shownRev = rev; board = b; back.run(); }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step < 2) showBar(60_000, ms); }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; board = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("افتح الغرفة")); return;
            case LOBBY: drawPhoneLobby(DrawGame.MIN_PLAYERS, DrawGame.MAX_PLAYERS); return;
            case DRAW: {
                paper(ink); int d = game.drawer(); drawer(d); guessers(d, game::isRight, null);
                time(1004, ROOM, 922, roundMs);
                hints(S.t("اختيار"), S.t("اكشف الكلمة"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case REVEAL: {
                paper(ink); String w = word(); int n = game.correct; line(S.t("الكلمة"), 50, GameLook.LAMP, 92, 80);
                root.addView(card(w, 110, GameLook.GOLD, ROOM, 230, 2), at(ROOM, 230, LEFT, 176));
                line(n == 0 ? S.t("ما أحد خمّن") : S.t("%s للرسم: %s", names[game.drawer()], pointsWord(game.gained[game.drawer()])), 48, GameLook.WHITE, 424, 76);
                String[] over = new String[game.players]; for (int p = 0; p < over.length; p++) if (game.gained[p] > 0) over[p] = "+" + num(game.gained[p]); guessers(game.drawer(), game::isRight, over);
                hints(S.t("اختيار"), S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case BOARD: points(S.t("الترتيب"), S.t("الدور %s من %s", num(game.round + 1), num(game.rounds()))); hints(S.t("اختيار"), game.round + 1 >= game.rounds() ? S.t("النتيجة النهائية") : S.t("الدور الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, null, sel);
        }
    }
}
