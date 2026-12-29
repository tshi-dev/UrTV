package sa.urtv.screensaver;

import android.view.View;
import android.widget.TextView;

import java.util.List;

/**
 * The one-remote way of the question games (docs/GAMES-REMOTE.md): the screens and the keys of QuizTeams, shared by «الأسرع» and AskActivity's games. The question belongs to ONE side, whose card is lit;
 * the first OK marks an answer, the second on the same one confirms it; right is one point, wrong shows the right answer. Someone alone plays for their own best result.
 */
final class GameTurns {
    static final int[] SIDES = {2, 3, 4, 5, 6};
    /** what a game draws its own way */
    interface Look {
        /** the question on its card, `w` x `h` */
        default View question(GameActivity a, QuizRoom.Q q, float w, float h) { return a.card(q.text(a.en), 76, GameLook.CARD, w, h, 4); }
        /** a line under the right answer (the surah and the verse), or null */
        default String note(QuizRoom.Q q) { return null; }
        /** the right answer as it is shown after the question */
        default String answer(GameActivity a, QuizRoom.Q q) { return q.opt(q.correct, a.en); }
        /** long answers: four lines one under the other instead of two by two */
        default boolean lines() { return false; }
        /** the largest the words of an answer may be, and of the right one on its own card */
        default float size() { return 62; }
    }

    final QuizTeams g; final String[] names; final int[][] who; final boolean asTeams;
    private final GameActivity a; private final Look look; private final GameScore score; private final Runnable over;
    int sel, marked = -1; String more;
    private GameActivity.TimeBar bar; private boolean rang;

    // ---- the rows of the setup page: «نوع اللعب» and «العدد»

    static void rows(GameActivity a, GameChips c) {
        String[] n = new String[SIDES.length]; for (int i = 0; i < n.length; i++) n[i] = a.num(SIDES[i]);
        c.add("who", S.t("نوع اللعب"), new String[] {S.t("لحالي"), S.t("فرق"), S.t("أفراد")}, 1).add("sides", S.t("العدد"), n, 0);
    }
    /** at most four teams */
    static void offers(GameChips c) { int last = SIDES.length - 1; if (c.picked("who") == 1) while (SIDES[last] > 4) last--; c.offer("sides", 0, last); }
    static String namesKind(GameChips c) { int w = c == null ? 0 : c.picked("who"); return w == 1 ? "teams" : w == 2 ? "players" : null; }
    static int sides(GameChips c) { return c.picked("who") == 0 ? 1 : SIDES[c.picked("sides")]; }
    /** how many questions to pick for `count` of them, the ones of a draw too */
    static int wanted(GameChips c, int count) { return QuizTeams.wanted(count, sides(c)); }

    /** `over` runs when the last question is done; `timeMs` 0: no time */
    GameTurns(GameActivity a, GameChips c, int count, List<QuizRoom.Q> qs, long timeMs, Look look, Runnable over) {
        this.a = a; this.look = look; this.over = over; int n = sides(c); asTeams = c.picked("who") == 1;
        g = new QuizTeams(n, count, qs, timeMs, System::currentTimeMillis); score = new GameScore(g.n);
        names = n == 1 ? new String[] {S.t("أنت")} : asTeams ? a.teamNames(n) : a.playerNames(n);
        who = GamePeople.cast(n == 1 ? null : a.chosenFaces(asTeams ? "teams" : "players"), n, !asTeams ? 1 : n == 2 ? 3 : 2);
    }
    /** a round that comes over from the phones: its people and points (QuizTeams' second constructor) */
    GameTurns(GameActivity a, String[] names, int[][] who, boolean asTeams, QuizTeams g, Look look, Runnable over) {
        this.a = a; this.names = names; this.who = who; this.asTeams = asTeams; this.g = g; this.look = look; this.over = over; score = new GameScore(g.n, g.n); mixed = true;
    }
    /** the moving «طريقة اللعب» with one remote (HowToScript.TURNS): two teams, the first question marked, sealed and right, then a point each. At its end `empty()` says so. */
    static GameTurns show(GameActivity a, HowToScript s, HowToScene v, List<QuizRoom.Q> two, Look look) {
        QuizTeams g = new QuizTeams(new int[] {2, 1}, new int[] {2, 2}, 4, 2, null, 0, two, 0, () -> 0); int b = s.beat, one = two.get(0).correct, other = two.get(1).correct;
        GameTurns t = new GameTurns(a, a.teamNames(2), a.cast(2, false), true, g, look, () -> { });
        if (s.step == 0) { if (b == 1) { g.answer(one); g.next(); } v.remote(HowToScene.NONE); }
        else if (s.step == 1) { t.sel = b == 0 ? 0 : one; if (b >= 2) t.marked = one; if (b == 3) g.answer(one); v.remote(b == 0 ? HowToScene.NONE : b == 1 ? HowToScene.NEXT : HowToScene.OK); }
        else { g.answer(one); if (b == 1) { g.next(); g.answer(other); g.next(); g.finish(); } v.remote(HowToScene.NONE); }
        return t;
    }
    /** a part of it was played on the phones: it is no best result of this way of playing */
    private boolean mixed;
    /** nothing to ask */
    boolean empty() { return g.phase == QuizTeams.Phase.END; }
    int asked() { return g.seen(); }

    void tick() {   // the time is a guide: one soft tone, nothing is lost
        if (g.phase != QuizTeams.Phase.ASK || bar == null) return;
        bar.set(g.leftMs()); if (!rang && g.leftMs() == 0) { rang = true; a.play(QuizSound.LOW); }
    }
    void key(boolean back, boolean ok, int dx, int dy) {
        if (g.phase == QuizTeams.Phase.SHOWN) {
            if (back) a.openPause(); else if (ok) { g.next(); sel = 0; marked = -1; rang = false; if (empty()) over.run(); else { a.effect(GameSounds.FLIP, .5f, 0); a.redraw(); } }
            return;
        }
        if (back) { if (marked >= 0) { marked = -1; a.redraw(); } else a.openPause(); return; }
        int to = sel;
        if (look.lines()) to = Math.max(0, Math.min(3, sel + dy));
        else if (dx != 0) to = sel / 2 * 2 + Math.max(0, Math.min(1, sel % 2 + dx)); else if (dy != 0) to = Math.max(0, Math.min(1, sel / 2 + dy)) * 2 + sel % 2;
        if (to != sel) { sel = to; marked = -1; a.redraw(); return; }
        if (!ok) return;
        if (marked != sel) { marked = sel; a.redraw(); return; }   // OK marks, OK again on the same one is final: nothing opens over the question, and a slip of the thumb costs nothing
        int by = g.side(); QuizRoom.Q q = g.current();
        if (g.answer(sel)) { if (!asTeams) a.homeAnswer(names[by], q.about.isEmpty() ? "g:" + a.countId() : "c:" + q.about, g.right); if (g.right) a.play(QuizSound.CHIME); a.redraw(); }
    }

    // ---- the screens

    private String bare(int side) { String s = names[side]; return s.startsWith("فريق ") ? s.substring(5) : s; }
    private String[] labels() { String[] v = new String[g.n]; for (int i = 0; i < v.length; i++) v[i] = a.team(names[i], asTeams); return v; }
    private float[] frame(String line, char face, float h) {
        System.arraycopy(g.points, 0, score.points, 0, g.n);
        float[] m = a.middle(line, score, labels(), who, g.side(), face);
        a.root.addView(look.question(a, g.current(), m[1], h), a.at(m[1], h, m[0], 196));
        return m;
    }
    void draw() { bar = null; if (g.phase == QuizTeams.Phase.ASK) task(); else answer(); }
    private void task() {
        QuizRoom.Q q = g.current(); int s = g.side(); boolean one = g.n == 1, lines = look.lines();
        String count = g.extra() ? S.t("سؤال كسر التعادل") : S.t("السؤال %s من %s", a.num(g.number()), a.num(g.total())); float h = lines ? 172 : 272;
        float[] m = frame(one ? count : asTeams ? S.t("السؤال لفريق %s", bare(s)) : S.t("السؤال لـ %s", names[s]), GamePeople.THINK, h); float x = m[0], w = m[1], y = 196 + h + 20;
        if (g.timed()) { bar = a.new TimeBar(w, 18, a.scene.box(w, 18, 1920 - x - w, y), GameLook.soft(GameLook.WORD, 0x66), g.timeMs()); bar.set(g.leftMs()); }
        y += 28; float cw = lines ? w : w / 2, step = lines ? 120 : 180, ch = lines ? 124 : 184;
        for (int i = 0; i < 4; i++) a.root.addView(a.choice(a.letter(i), q.opt(i, a.en), i == marked ? GameActivity.MARKED : i == sel ? GameActivity.STAMP_FOCUS : GameActivity.STAMP, cw, ch, 0, look.size()), a.at(cw, ch, lines ? x : x + (i % 2) * cw, y + (lines ? i : i / 2) * step));
        String low = marked >= 0 ? S.t("اضغط مرة ثانية للتأكيد") : one ? null : count;
        if (low != null) a.root.addView(a.centered(low, a.fitLine(low, 44, w), marked >= 0 ? GameLook.LAMP : GameLook.WHITE, marked >= 0), a.at(w, 70, x, lines ? 896 : 888));
        a.hints(lines ? "▲ ▼" : "◀ ▶ ▲ ▼", S.t("الجواب"), S.t("اختيار"), marked >= 0 ? S.t("تأكيد") : S.t("اختيار الجواب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void answer() {
        QuizRoom.Q q = g.current(); int s = g.side(), next = g.nextSide(); boolean one = g.n == 1; String note = look.note(q);
        String line = !g.right ? S.t("غلط، شوفوا الجواب الصح") : g.worth > 1 ? S.t("صح! +%s", a.num(g.worth)) : one ? S.t("صح، نقطة لك") : asTeams ? S.t("صح، نقطة لفريق %s", bare(s)) : S.t("صح، نقطة لـ %s", names[s]);
        float[] m = frame(line, g.right ? GamePeople.WON : GamePeople.LOST, 272); float x = m[0], w = m[1];
        TextView f = a.card(look.answer(a, q), Math.max(110, look.size() * 1.6f), GameLook.GOLD, w, 236, 2); a.root.addView(f, a.at(w, 236, x, 500)); a.scene.pop(f);
        String under = note != null ? note : g.right ? null : one ? S.t("جوابك: %s", q.opt(g.picked, a.en)) : S.t("جوابكم: %s", q.opt(g.picked, a.en));
        if (under != null) a.root.addView(a.white(a.clip(under, 44, w), 44, false), a.at(w, 74, x, 744));
        String after = next < 0 ? S.t("خلصت الأسئلة") : one ? null : asTeams ? S.t("السؤال الجاي لفريق %s", bare(next)) : S.t("السؤال الجاي لـ %s", names[next]);
        if (after != null) a.root.addView(a.white(after, a.fitLine(after, 54, w), true), a.at(w, 90, x, 838));
        a.hints(S.t("اختيار"), next < 0 ? S.t("النتيجة النهائية") : S.t("السؤال الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    /** the round is done: alone, every question answered, it is a result to keep (`variant`: the level) */
    void result(String variant) {
        String k = "one." + g.each + "." + variant;
        more = !mixed && g.n == 1 && g.asked[0] == g.each && g.picked >= 0 ? a.bestLine(k, g.points[0], S.t("%s من %s", a.num(GamePrefs.best(a, a.id() + "." + k)), a.num(g.each))) : null;
    }
    void end(int btn) {
        a.gameGround(); int n = g.n; System.arraycopy(g.points, 0, score.points, 0, n); int[] order = score.ranked(), rank = new int[n], w = new int[n]; for (int i = 0; i < n; i++) { rank[i] = score.rank(i); w[i] = who[i][0]; }
        String sub = n == 1 && g.worth > 1 ? null : n == 1 ? S.t("%s من %s", a.num(g.points[0]), a.num(g.asked[0])) : score.nobody() ? S.t("ما فاز أحد هالمرة") : score.tie() ? S.t("تعادل في المركز الأول") : asTeams ? S.t("الفوز لفريق %s", bare(order[0])) : S.t("الفوز من نصيب %s", names[order[0]]);
        a.stage(S.t("خلصت اللعبة"), sub, more, labels(), a.pointLines(score), w, rank, order, !score.nobody(), btn);
        a.hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
}
