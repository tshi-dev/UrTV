package sa.urtv.screensaver;

import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.screensaver.games.AskRound;
import sa.urtv.screensaver.games.maths.MathGame;

/**
 * «سباق الحساب» (docs/GAMES-NEW.md): quick mental arithmetic. With phones (1 to 8) everyone types the answer on a number pad and the first right answers score most; with one remote the sum
 * belongs to one team, or to someone alone, with four answers to choose from. The questions are made by code (MathGame, no Android): always right, endless, the same in both languages.
 */
public class MathActivity extends AskActivity {
    @Override protected String id() { return "maths"; }
    @Override protected int most() { return MathGame.MAX_PLAYERS; }
    @Override protected int[] counts() { return MathGame.QUESTIONS; }
    @Override protected int[] times() { return MathGame.SECONDS; }
    @Override protected String[] kinds() { return new String[] {S.t("مزيج"), S.t("جمع وطرح"), S.t("ضرب وقسمة")}; }
    @Override protected int usual() { return 1; }
    @Override protected String variant() { return level + (kind == 0 ? "" : "." + kind); }
    private String shown(long v) { return DigitsText.convert(String.valueOf(v), latin); }
    /** as each script writes a sum: from the left with 0-9, from the right with ٠-٩ (the brackets, the signs and the order go together) */
    private String sum(MathGame.Question q) { return (latin ? '\u2066' : '\u2067') + DigitsText.convert(q.expr, latin) + '\u2069'; }

    /** the sums of this round in the order they are asked */
    private final List<MathGame.Question> deck = new ArrayList<>();
    @Override protected void deal(int n) {
        int all = ids.size() + n; if (ids.isEmpty()) deck.clear();
        for (MathGame.Question q : MathGame.generate(levelValue(), kind, all, rnd)) { boolean had = deck.size() >= all; for (MathGame.Question d : deck) had |= d.expr.equals(q.expr); if (!had) { deck.add(q); ids.add(null); } }
    }
    @Override protected List<QuizRoom.Q> questions(int from) {
        List<QuizRoom.Q> out = new ArrayList<>(); for (MathGame.Question q : deck.subList(from, deck.size())) { List<Long> o = MathGame.options(q.answer, rnd); String[] w = new String[4]; for (int i = 0; i < 4; i++) w[i] = shown(o.get(i)); out.add(new QuizRoom.Q(sum(q), w, o.indexOf(q.answer))); }
        return out;
    }
    @Override protected AskRound open(int players, int from, int to) { return new MathGame(players, new ArrayList<>(deck.subList(from, to))); }
    private MathGame.Question q() { return ((MathGame) game).question(); }
    @Override protected QuizRoom.Q now() { return new QuizRoom.Q(sum(q()), new String[0], 0); }
    @Override protected String answer() { return shown(q().answer); }
    @Override protected void send(int seat) { MathGame.Question q = q(); phones.room.card(seat, GamePhoneRoom.TEXT, "", sum(q), said(seat, q.ar + "  " + q.en), new String[] {S.p("الجواب")}, null, 1); }   // self = 1: the phone shows a number pad
    @Override protected String wrote(int p) { MathGame g = (MathGame) game; return g.gave(p) ? shown(g.givenBy(p)) : null; }
    @Override protected QuizRoom.Q showQ(boolean bare) { return script(super.showQ(bare)); }
    @Override protected QuizRoom.Q showNext() { return script(super.showNext()); }
    private QuizRoom.Q script(QuizRoom.Q q) { return new QuizRoom.Q((latin ? '\u2066' : '\u2067') + q.text + '\u2069', q.opts, q.correct); }   // as `sum`
    /** as big as the card */
    @Override public View question(GameActivity a, QuizRoom.Q q, float w, float h) { TextView v = card(q.text(en), 230, GameLook.CARD, w, h, 1); v.setTextDirection(latin ? View.TEXT_DIRECTION_LTR : View.TEXT_DIRECTION_RTL); return v; }
    @Override public float size() { return 108; }
}
