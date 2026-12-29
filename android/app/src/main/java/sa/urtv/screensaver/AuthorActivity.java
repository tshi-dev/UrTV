package sa.urtv.screensaver;

import android.os.Bundle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import sa.urtv.screensaver.games.author.AuthorGame;

/**
 * «من كاتبها؟» (docs/GAMES-NEW.md): a prompt, everyone writes a short answer on their own phone, then the answers come up one by one without names and everyone says who wrote each. 3 to 10
 * phones; there is no one-remote way, because everyone writes in secret at the same time. The rules are AuthorGame (no Android); the prompts are the bundled bank assets/games/author.gb.
 */
public class AuthorActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, WRITE, VOTE, REVEAL, BOARD, END }
    static final long VOTE_MS = 45_000, REVEAL_MS = 9_000, BOARD_MS = 6_000;
    private Screen screen = Screen.SETUP;
    private List<AuthorGame.Prompt> bank; private AuthorGame game; private long writeMs; private int seen;

    @Override protected String id() { return "author"; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = AuthorGame.parse(GameBundles.load(this, "author"));
        chips = new GameChips().add("count", S.t("الأسئلة"), nums(AuthorGame.QUESTIONS), 0).add("time", S.t("وقت الكتابة"), seconds(AuthorGame.WRITE_SECONDS), 1).add("kids", S.t("للأطفال"), onOff(), 0);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (game != null) { List<String> r = new ArrayList<>(game.asked()); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }

    private void start() {
        if (bank == null) { toast(S.t("قريبًا")); return; }
        keep(); game = null; String[] same = samePeople(); if (same != null) { begin(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(AuthorGame.MIN_PLAYERS, AuthorGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) begin(in);
    }
    private void begin(String[] in) {
        names = in; who = cast(in.length, true); score = new GameScore(in.length); writeMs = AuthorGame.WRITE_SECONDS[chips.picked("time")] * 1000L;
        game = new AuthorGame(in.length, AuthorGame.pick(bank, AuthorGame.QUESTIONS[chips.picked("count")], chips.picked("kids") == 1, new HashSet<>(GamePrefs.recent(this, id())), rnd), rnd);
        next();
    }
    /** the screen of the phase the rules are in: the writing, an answer to guess, or the end */
    private void next() {
        seen = 0;
        if (game.phase == AuthorGame.Phase.END) { over(); return; }
        if (game.phase == AuthorGame.Phase.WRITE) {
            java.util.Arrays.fill(score.last, 0);
            for (int i = 0; i < game.players; i++) phones.room.card(i, GamePhoneRoom.TEXT, "", game.prompt().text(en), S.p("اكتب إجابة قصيرة، ولا أحد يعرف أنها لك"), new String[] {S.p("إجابتك")}, null, -1);
            turned(); go(Screen.WRITE); return;
        }
        for (int i = 0; i < game.players; i++) {   // the writer gets the very same card: a phone that shows anything else would give them away
            int[] acts = new int[game.players - 1]; int k = 0; for (int j = 0; j < game.players; j++) if (j != i) acts[k++] = j;
            phones.room.card(i, GamePhoneRoom.PICK, "", S.p("من كتب: %s؟", game.answer()), S.p("الإجابة لك؟ اختر أي اسم، وما ينحسب"), names, acts, -1);
        }
        turned(); go(Screen.VOTE);
    }
    private void reveal() {
        read(); game.reveal(); int w = game.writer(); boolean any = false;
        for (int i = 0; i < game.players; i++) { score.points[i] = game.score[i]; score.last[i] += game.gained[i]; any |= i != w && game.gained[i] > 0; }
        if (any) play(QuizSound.CHIME);
        for (int i = 0; i < game.players; i++) { int got = game.gained[i]; phoneSay(i, S.p("كتبها: %s", names[w]), S.both(() -> pointsWord(got)), "", null, null, w, GamePeople.WINK); }
        go(Screen.REVEAL);
    }
    private void onward() { if (screen == Screen.REVEAL && game.shown + 1 >= game.answersCount()) { go(Screen.BOARD); return; } game.next(); next(); }
    private void over() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); over(); } }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() {
        if (!onPhones()) return;
        for (int p = 0; p < game.players; p++) if (screen == Screen.WRITE) { String[] t = phones.room.typed(p); if (t != null) game.submit(p, t[0]); } else if (screen == Screen.VOTE) { int a = phones.room.reply(p); if (a >= 0) game.vote(p, a); }
    }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return; long age = age(); boolean all = true;
        if (screen == Screen.WRITE) {
            read(); for (int p = 0; p < game.players; p++) all &= game.gave(p) || away(p);
            if (all || writeMs > 0 && age >= writeMs) { game.endWrite(); next(); return; }
            if (bar != null) bar.set(Math.max(0, writeMs - age)); if (seen != game.submitted()) { came(); seen = game.submitted(); redraw(); }
        } else if (screen == Screen.VOTE) {
            read(); for (int p = 0; p < game.players; p++) all &= game.voteOf(p) >= 0 || away(p);
            if (all || age >= VOTE_MS) reveal(); else if (seen != game.votes()) { came(); seen = game.votes(); redraw(); }
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) { keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return; }
        if (back) { openPause(); return; }
        if (!ok) return;
        if (screen == Screen.WRITE) { read(); game.endWrite(); next(); } else if (screen == Screen.VOTE) reveal(); else onward();
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        AuthorGame g = game; Screen on = screen; long ms = writeMs; Runnable back = aside(s.step < 2 ? s.before(false) + 4000 : 0);
        try {
            String[] wrote = HowToShow.wrote(S::tv); AuthorGame.Prompt q = new AuthorGame.Prompt("show", S.tv("وش تاخذ معك للقمر؟"), "", true); writeMs = 60_000;
            for (int seed = 0; ; seed++) {   // the answers are shuffled: the one that is shown is the second person's
                game = new AuthorGame(3, new ArrayList<>(java.util.Arrays.asList(q, q, q, q, q, q)), new java.util.Random(seed)); int b = s.step == 0 ? s.beat : 9;
                if (b >= 2) game.submit(1, wrote[1]); if (b >= 3) game.submit(0, wrote[0]); if (b == 9) { game.submit(2, wrote[2]); game.endWrite(); } if (b < 9 || game.shownWriter() == 1 || seed > 50) break;
            }
            screen = s.step == 0 ? Screen.WRITE : s.step == 1 ? Screen.VOTE : s.beat == 0 ? Screen.REVEAL : Screen.BOARD;
            if (s.step == 2 || s.step == 1 && s.beat == 2) game.vote(0, 1); if (s.step == 2) { game.vote(2, 0); game.reveal(); for (int i = 0; i < 3; i++) score.add(i, game.gained[i]); }
            draw();
        } finally { game = g; screen = on; writeMs = ms; back.run(); }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step == 0) showBar(60_000, ms); }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; String at = game == null ? "" : S.t("السؤال %s من %s", num(Math.min(game.index, game.total - 1) + 1), num(game.total));
        switch (screen) {
            case SETUP: setup(chips, S.t("افتح الغرفة")); return;
            case LOBBY: drawPhoneLobby(AuthorGame.MIN_PLAYERS, AuthorGame.MAX_PLAYERS); return;
            case WRITE:
                gameGround(); head(S.t("اكتبوا إجاباتكم من جوالاتكم"), at);
                root.addView(card(game.prompt().text(en), 128, GameLook.CARD, 1728, 416, 3), at(1728, 416, 96, 206)); time(96, 1728, 642, writeMs); bigRow(p -> game.gave(p));
                hints(S.t("اختيار"), S.t("كفاية، نشوف الإجابات"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case VOTE: {
                gameGround(); head(S.t("خمّنوا من كتبها في جوالاتكم"), S.t("إجابة %s من %s", num(game.shown + 1), num(game.answersCount()))); String q = game.prompt().text(en);
                root.addView(white(q, fitSize(q, 60, 1700, 96, 1), true), at(1728, 96, 96, 192));
                root.addView(card(game.answer(), 180, GameLook.CARD, 1728, 376, 2), at(1728, 376, 96, 304)); bigRow(p -> game.voteOf(p) >= 0);
                hints(S.t("اختيار"), S.t("اكشف الكاتب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case REVEAL: {
                gameGround(); int w = game.writer(); List<Integer> got = new ArrayList<>(); for (int p = 0; p < game.players; p++) if (p != w && game.voteOf(p) == w) got.add(p);
                float cw = scene.on() ? 1080 : 1728; root.addView(card(game.answer(), 110, GameLook.CARD, cw, 230, 2), at(cw, 230, 96, 120));   // what was written, then who wrote it
                moment(null, names[w], got.isEmpty() ? S.t("ما أحد عرف. النقاط للكاتب: %s", num(game.gained[w])) : S.t("عرفها: %s", join(got)), who[w][0], got.isEmpty() ? GamePeople.WON : GamePeople.WINK, names[w]);
                hints(S.t("اختيار"), game.shown + 1 < game.answersCount() ? S.t("الإجابة الجاية") : S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case BOARD: points(S.t("الترتيب"), at); hints(S.t("اختيار"), game.index + 1 >= game.total ? S.t("النتيجة النهائية") : S.t("السؤال الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, null, sel);
        }
    }
}
