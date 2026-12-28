package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.screensaver.games.AskRound;
import sa.urtv.screensaver.games.closest.ClosestGame;

/**
 * «أقرب رقم» (docs/GAMES-NEW.md): a question whose answer is a whole number. With phones (1 to 10) everyone types a guess and the closest ones win; with one remote the question belongs to one team,
 * or to someone alone, who picks the nearest of four numbers. The rules and the items are ClosestGame (no Android); the items are the bundled bank assets/games/closest.gb, nothing repeats on this TV.
 */
public class ClosestActivity extends AskActivity {
    @Override protected boolean rightOrWrong() { return false; }
    private List<ClosestGame.Item> bank; private final List<ClosestGame.Item> items = new ArrayList<>();   // items: those of this round in the order they are asked
    @Override protected String id() { return "closest"; }
    @Override protected void onCreate(android.os.Bundle b) { bank = ClosestGame.parse(GameBundles.load(this, "closest")); super.onCreate(b); }
    @Override protected boolean ready() { return bank != null; }
    @Override protected int most() { return ClosestGame.MAX_PLAYERS; }
    @Override protected int[] counts() { return ClosestGame.QUESTIONS; }
    @Override protected int[] times() { return ClosestGame.SECONDS; }
    @Override protected String[] kinds() { return new String[] {S.t("مزيج"), S.t("معلومات عامة"), S.t("مساحات الدول")}; }
    @Override protected int many(int kind, int level) { return bank == null ? 0 : ClosestGame.of(bank, kind, QuizPick.LEVEL_VALUE[level]).size(); }
    /** «للأطفال» only while it takes something away */
    @Override protected void rows(GameChips c) { boolean all = true; if (bank != null) for (ClosestGame.Item it : bank) all &= it.kids; if (!all) c.add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0); }
    @Override protected String variant() { return chips.picked("kids") + sort(); }

    @Override protected void deal(int n) {
        int all = ids.size() + n; if (ids.isEmpty()) items.clear();
        for (ClosestGame.Item it : ClosestGame.pick(ClosestGame.of(bank, kind, levelValue()), all, chips.picked("kids") == 1, recent(), rnd)) if (items.size() < all && !ids.contains(it.id)) { items.add(it); ids.add(it.id); }
    }
    @Override protected List<QuizRoom.Q> questions(int from) {
        List<QuizRoom.Q> v = new ArrayList<>();
        for (ClosestGame.Item it : items.subList(from, items.size())) { long[] o = ClosestGame.options(it.value, rnd); String[] w = new String[4]; for (int i = 0; i < 4; i++) w[i] = groups(o[i]); v.add(new QuizRoom.Q(digits(it.text(en)), w, ClosestGame.nearest(o, it.value))); }
        return v;
    }
    @Override protected AskRound open(int players, int from, int to) { return new ClosestGame(players, new ArrayList<>(items.subList(from, to))); }
    private ClosestGame.Item item() { return ((ClosestGame) game).item(); }
    @Override protected QuizRoom.Q now() { return new QuizRoom.Q(digits(item().text(en)), new String[0], 0); }
    private String whole(ClosestGame.Item it) { String u = it.unit(en); return groups(it.value) + (u.isEmpty() ? "" : " " + u); }
    @Override protected String answer() { return whole(item()); }
    @Override public float size() { return 96; }
    /** the exact number, not the nearest of the four */
    @Override public String answer(GameActivity a, QuizRoom.Q q) { for (ClosestGame.Item it : items) if (digits(it.text(en)).equals(q.text(en))) return whole(it); return q.opt(q.correct, en); }
    @Override protected String howToAnswer() { return S.t("اكتبوا أقرب رقم في جوالاتكم"); }
    @Override protected void send(int seat) {   // self = 1: the phone shows a number pad
        String unit = item().unit(en); phones.room.card(seat, GamePhoneRoom.TEXT, "", phoneText(), said(seat, unit.isEmpty() ? "" : S.p("الوحدة: %s", unit)), new String[] {unit.isEmpty() ? S.p("رقم") : unit}, null, 1);
    }
    @Override protected String wrote(int p) { Long g = ((ClosestGame) game).guessOf(p); return g == null ? null : groups(g); }
    @Override protected String told(int f, boolean alone) { return f < 0 ? alone ? S.t("بعيد هالمرة") : S.t("ما أحد أجاب") : alone ? S.t("قريب، نقطة لك") : S.t("الأقرب: %s", names[f]); }
    /** 9372610 -> 9,372,610 or ٩٬٣٧٢٬٦١٠ */
    private String groups(long v) {
        String s = String.valueOf(v), out = "";
        for (int i = 0; i < s.length(); i++) { if (i > 0 && (s.length() - i) % 3 == 0) out += latin ? "," : "٬"; out += s.charAt(i); }   // a space between Arabic digits would turn the groups round
        return DigitsText.convert(out, latin);
    }
}
