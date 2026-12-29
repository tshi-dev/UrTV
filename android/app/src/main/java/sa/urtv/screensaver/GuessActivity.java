package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import sa.urtv.screensaver.games.closest.ClosestGame;
import sa.urtv.screensaver.games.guess.GuessGame;

/**
 * «كم تقدر؟» (docs/GAMES-NEW.md): a topic («فواكه») is shown; each phone bids how many things of it the player can name; the highest bid types them on their phone, and each
 * name is checked against the topic's list. The phones are the game (2 to 10). The rules and the topics are GuessGame (no Android); the topics are the bundled bank
 * assets/games/guess.gb, nothing repeats on this TV. Points only.
 */
public class GuessActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, BID, ANSWER, REVEAL, BOARD, END }
    static final long REVEAL_MS = 12_000, BOARD_MS = 6_000;
    private Screen screen = Screen.SETUP;
    private List<GuessGame.Topic> bank; private GuessGame game; private String[] typed = new String[0]; private long bidMs, answerMs; private int seen;

    @Override protected String id() { return "guess"; }
    /** its «طريقة اللعب»: here and not in the registry while the game is held back (docs/GAMES-NEW.md) */
    private static final String[] HOW = {"guess", S.n("من يقدر يسمّي أكثر أشياء من الموضوع؟"), "", S.n("نقاط بعدد الأسماء لمن كمّلها. وإذا نقصت، نقطة لكل واحد من الباقين."), S.n("بعد آخر جولة (6 أو 8 أو 10) يفوز الأعلى نقاط."), S.n("من 2 إلى 10 لاعبين، كل واحد بجواله."), S.n("يطلع موضوع، وكل واحد يكتب في جواله كم شي يقدر يسمّي منه."), S.n("صاحب أعلى رقم يكتب الأسماء في جواله. وإذا تساوى اثنين، يختار التلفزيون واحد."), S.n("كل اسم ينحسب مرة وحدة، ولازم يكون من قائمة الموضوع.")};
    @Override protected GameHowTo.Content howtoContent() { return GameHowTo.of(HOW); }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = GuessGame.parse(GameBundles.load(this, "guess"));
        chips = new GameChips().add("count", S.t("الجولات"), nums(GuessGame.ROUNDS), 0).add("time", S.t("وقت الكتابة"), seconds(GuessGame.ANSWER_SECONDS), 1).add("kids", S.t("للأطفال"), onOff(), 0);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (game != null) { List<String> r = new ArrayList<>(game.asked()); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }

    private void start() {
        keep(); game = null;
        if (bank == null) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        String[] same = samePeople(); if (same != null) { begin(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(GuessGame.MIN_PLAYERS, GuessGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) begin(in);
    }
    private void begin(String[] in) {
        names = in; who = cast(in.length, true); score = new GameScore(in.length);
        game = new GuessGame(in.length, GuessGame.pick(bank, GuessGame.ROUNDS[chips.picked("count")], chips.picked("kids") == 1, new HashSet<>(GamePrefs.recent(this, id())), rnd), rnd);
        answerMs = GuessGame.ANSWER_SECONDS[chips.picked("time")] * 1000L; bidMs = answerMs == 0 ? 0 : GuessGame.BID_SECONDS[1] * 1000L;
        toBid();
    }

    private void toBid() {
        if (game.phase == GuessGame.Phase.END) { toEnd(); return; }
        seen = 0; GuessGame.Topic t = game.topic();
        for (int i = 0; i < game.players; i++) phones.room.card(i, GamePhoneRoom.TEXT, "", t.text(en), S.p("كم تقدر تسمّي؟ من ١ إلى %s", num(game.cap())), new String[] {S.p("العدد")}, null, 1);   // self = 1: a number pad
        turned(); go(Screen.BID);
    }
    private void toAnswer() {
        read(); game.endBids(); typed = new String[0];
        if (game.phase == GuessGame.Phase.REVEAL) { toReveal(); return; }
        String[] f = new String[game.topBid]; for (int i = 0; i < f.length; i++) f[i] = phoneNum(i + 1);
        for (int i = 0; i < game.players; i++) {
            if (i == game.winner) phones.room.card(i, GamePhoneRoom.TEXT, "", S.p("اكتب %s من: %s", num(game.topBid), game.topic().text(en)), "", f, null, -1);
            else phones.room.others(game.winner, S.p("الكتابة الآن عند"), "");
        }
        phones.room.lit(game.winner);
        go(Screen.ANSWER);
    }
    private void toReveal() {
        for (int i = 0; i < game.players; i++) { score.points[i] = game.score[i]; score.last[i] = game.gained[i]; }
        if (game.succeeded()) play(QuizSound.CHIME); phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.REVEAL);
    }
    private void answered(List<String> t) { game.answer(t); toReveal(); }
    private void onward() { if (screen == Screen.REVEAL) { go(Screen.BOARD); return; } game.next(); toBid(); }
    private void toEnd() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); toEnd(); } }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() {
        if (onPhones()) for (int p = 0; p < game.players; p++) { String[] t = phones.room.typed(p); if (t != null) { Long n = ClosestGame.number(t[0]); if (n != null && n <= GuessGame.BID_CAP) game.bid(p, (int) (long) n);
            if (game.bidOf(p) < 0) phones.room.again(p, S.p("اكتب رقم من %s إلى %s", num(1), num(game.cap()))); } }   // zero or more than the topic takes: the phone writes again, or «بدون وقت» waits for it for ever
    }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return; long age = age();
        if (screen == Screen.BID) {
            boolean all = true;
            read(); for (int p = 0; p < game.players; p++) all &= game.bidOf(p) >= 0 || away(p);
            if (all || bidMs > 0 && age >= bidMs) { toAnswer(); return; }
            if (seen != game.bidsIn()) { came(); seen = game.bidsIn(); redraw(); } else if (bar != null) bar.set(Math.max(0, bidMs - age));
        } else if (screen == Screen.ANSWER) {
            String[] t = phones.room.typed(game.winner);
            if (t != null) { typed = t; answered(Arrays.asList(t)); return; }
            if (away(game.winner) || answerMs > 0 && age >= answerMs) { answered(new ArrayList<>()); return; }
            if (bar != null) bar.set(Math.max(0, answerMs - age));
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case END: keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return;
            default:
        }
        if (back) { openPause(); return; } if (!ok) return;
        if (screen == Screen.BID) toAnswer(); else if (screen == Screen.ANSWER) { String[] t = onPhones() ? phones.room.typed(game.winner) : null; if (t != null) typed = t; answered(t == null ? new ArrayList<>() : Arrays.asList(t)); } else onward();   // a list that has just come in counts
    }

    // ---- the screens
    private String round() { return S.t("الجولة %s من %s", num(game.index + 1), num(game.total)); }
    /** what is said on top and the topic on its card */
    private void topic(String line, String small, float h) { gameGround(); head(line, small); String t = game.topic().text(en); root.addView(card(t, h > 250 ? 140 : 100, GameLook.CARD, 1728, h, 2), at(1728, h, 96, 196)); }
    private void said(String s, float y) { root.addView(centered(s, fitLine(s, 68, 1728), GameLook.WHITE, true), at(1728, 104, 96, y)); }
    @Override protected void draw() {
        bar = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("افتح الغرفة")); return;
            case LOBBY: drawPhoneLobby(GuessGame.MIN_PLAYERS, GuessGame.MAX_PLAYERS); return;
            case BID:
                topic(S.t("كم واحد تقدرون تسمّون؟"), round(), 306); time(96, 1728, 522, bidMs); said(S.t("اكتبوا رقمكم في الجوال، وأعلى رقم يسمّي"), 572); bigRow(p -> game.bidOf(p) >= 0);
                hints(S.t("اختيار"), S.t("كفاية أرقام"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case ANSWER: {
                topic(S.t("أعلى رقم: %s", num(game.topBid)), round(), 306); time(96, 1728, 522, answerMs);
                speaks(S.t("الكتابة الآن عند"), names[game.winner], phones.room.look(game.winner), GamePeople.THINK, phoneColour(game.winner), 360, 616, 1200, 240);
                hints(S.t("اختيار"), S.t("كفاية، نشوف النتيجة"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case REVEAL: reveal(); return;
            case BOARD: points(S.t("الترتيب"), round()); hints(S.t("اختيار"), game.index + 1 >= game.total ? S.t("النتيجة النهائية") : S.t("الجولة الجاية"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, null, sel);
        }
    }
    /** every name that was typed on its own tile: saffron when it is on the list */
    private void reveal() {
        boolean none = game.winner < 0; topic(none ? S.t("ما أحد كتب رقم") : S.t("جواب %s: %s من %s", names[game.winner], num(game.counted), num(game.topBid)), round(), 230);
        List<Integer> v = new ArrayList<>(); for (int i = 0; i < typed.length && i < game.topBid; i++) if (!typed[i].isEmpty()) v.add(i);
        int cols = v.size() > 5 ? (v.size() + 1) / 2 : Math.max(1, v.size()); float w = 1740f / Math.max(3, cols), x = 960 - w * cols / 2;   // six and more stand in two even rows
        for (int k = 0; k < v.size(); k++) {
            int i = v.get(k); boolean ok = game.valid(i); FrameLayout f = cell(ok ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80), false, 22);
            TextView t = nameIn(typed[i], 60, w - 40, ok ? GameLook.WORD : GameLook.WHITE); f.addView(t, new FrameLayout.LayoutParams(-1, -1));
            root.addView(f, at(w, 132, x + (k % cols) * w, 452 + k / cols * 132));
        }
        if (!none) said(game.succeeded() ? S.t("%s: +%s", names[game.winner], num(game.topBid)) : S.t("العدد ناقص: نقطة لكل واحد من الباقين"), 724);
        StringBuilder e = new StringBuilder(); for (String s : game.examples(8)) e.append(e.length() > 0 ? en ? ", " : "، " : "").append(s);
        if (e.length() > 0) { String s = S.t("من الجواب: %s", e.toString()); TextView t = centered(s, fitSize(s, 52, 1728, 130, 2), GameLook.LAMP, false); t.setMaxLines(2); root.addView(t, at(1728, 140, 96, 828)); }
        hints(S.t("اختيار"), S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
}
