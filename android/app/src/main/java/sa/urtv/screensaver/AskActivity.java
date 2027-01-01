package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import sa.urtv.screensaver.games.AskRound;

/**
 * The question games (docs/GAMES-LOOK.md): «سباق الحساب», «ألغاز المنطق», «اقرأ الإيموجي», «كمّل الآية», «أقرب رقم». With phones everyone answers the same question at once on their own phone, one phone is enough;
 * with one remote the question belongs to one team in turns, or to someone alone (GameTurns). A game gives its questions, its rules (AskRound) and what is special about its look; the screens, the keys
 * and the clock are here.
 */
abstract class AskActivity extends GameActivity implements GameTurns.Look {
    enum Screen { SETUP, LOBBY, ASK, REVEAL, BOARD, END, TURNS, RESULT }
    /** the answer stays as long as it takes to read it, the points a little less; OK goes on before that */
    static final long REVEAL_MS = 7_000, BOARD_MS = 5_000;
    protected Screen screen = Screen.SETUP; protected GameChips chips; protected AskRound game; protected String[] names = new String[0]; protected final Random rnd = new Random();
    /** the ids of the questions in the order they are asked (null: made by code, nothing to remember), for «nothing repeats on this TV» */
    protected final List<String> ids = new ArrayList<>();
    private GameTurns turns; private GameScore score; private int[][] who = new int[0][]; private String more; private int sel; private long phaseAt, askMs, pausedAt; private final AnswerClock answers = new AnswerClock(); private long[] took = new long[0];   // how long each phone needed for this question
    private TimeBar bar; private TextView secs; private int shownSecs;
    private final List<View[]> strip = new ArrayList<>();
    /**
     * A round goes on when it moves between the phones and the remote. The sides are the same ones, with their names, characters and points: people, or teams (`team`; then the phones play for them in turns
     * and `raw` are the teams' bare names). `before`: the questions that were over at the last move; `planned`: those of the whole round; `had`: how many each side had to itself on the remote.
     * `drawn`: the sides that still play for a draw, in its extra round number `extras`.
     */
    private boolean team; private String[] raw = new String[0]; private int before, planned, extras; private int[] had = new int[0]; private boolean[] drawn;

    // ---------------------------------------------------------------- what a game gives

    protected abstract int most();
    /** how many questions, and how many seconds each (0: no time) */
    protected abstract int[] counts();
    protected abstract int[] times();
    /** rows of its own (for kids) */
    protected void rows(GameChips c) { }
    /** the choice every question game has in one form, «الفئة» and «المستوى»: the names of the kinds, the first is everything; */
    protected abstract String[] kinds();
    /** which levels there are (false: every question is of one level, and the row says so); the chip a new TV starts with */
    protected boolean levels() { return true; }
    protected int usual() { return ANY; }
    /** and how many questions there are of a kind (0: every one) and a level (0 to 2, ANY: every one). A chip with fewer than a round needs is switched off. Made by code: no end of them. */
    protected int many(int kind, int level) { return Integer.MAX_VALUE; }
    /** «متنوع», the last chip of QuizPick.LEVELS */
    static final int ANY = 3;
    /** what this round is played with: they stay as they are however the round goes on */
    protected int kind, level = ANY;
    /** the level as the banks count it: 1 to 3, 0 for any */
    protected final int levelValue() { return QuizPick.LEVEL_VALUE[level]; }
    /** the same for the best result: the questions of a kind and a level are not measured against others; everything keeps the key it always had */
    protected final String sort() { return kind == 0 && level == ANY ? "" : "." + kind + "." + level; }
    private void offers(GameChips c) {
        GameTurns.offers(c); int n = counts()[c.picked("count")], need = remoteOn(c) ? QuizTeams.each(n, GameTurns.sides(c)) * GameTurns.sides(c) : n; GameChips.Row k = c.get("kind"), l = c.get("level");
        for (int i = 1; i < k.opts.length; i++) c.setOff("kind", i, many(i, ANY) < need);
        if (!levels()) return;
        int at = c.picked("kind"); if (l.picked != ANY && many(at, l.picked) < need) l.picked = ANY;   // to «متنوع», never to another level
        for (int i = 0; i < ANY; i++) c.setOff("level", i, many(at, i) < need);
    }
    /** false: the questions are not on this TV */
    protected boolean ready() { return true; }
    /** `n` more questions for this round, one `ids` each; one that is in it already never comes again. An empty `ids` begins a new round. */
    protected abstract void deal(int n);
    /** the questions of the round from number `from` on, for the remote (four answers each); and for the phones, up to `to` */
    protected abstract List<QuizRoom.Q> questions(int from);
    protected abstract AskRound open(int players, int from, int to);
    /** the question on the screen now; its `opts` are empty when the phones write the answer */
    protected abstract QuizRoom.Q now();
    /** the right answer in words */
    protected String answer() { QuizRoom.Q q = now(); return q.opt(q.correct, en); }
    /** the option player `p` chose, -1: none */
    protected int choiceOf(int p) { return -1; }
    /** the question goes to a phone: the four answers to pick from */
    protected void send(int seat) { QuizRoom.Q q = now(); int[] acts = {0, 1, 2, 3}; phones.room.card(seat, GamePhoneRoom.PICK, "", phoneText(), said(seat, S.p("اختر الجواب")), q.optsBy[en ? 1 : 0], acts, -1); }
    /** the small line of a phone's card; a phone that plays for a team reads there which one */
    protected final String said(int seat, String note) { if (!team) return note; String t = S.p("فريق %s", phoneName(raw[side(seat)])); return note.isEmpty() ? t : t + ": " + note; }
    protected String phoneText() { return now().text(en); }
    protected String howToAnswer() { return S.t("اكتبوا الجواب في جوالاتكم"); }
    /** what makes one best result another one's equal: the level */
    protected String variant() { return "0"; }
    protected final Set<String> recent() { return new HashSet<>(GamePrefs.recent(this, id())); }
    /** the answer of a question the phones wrote, under the question */
    protected void written() { right(answer()); }
    private void right(String t) { TextView f = card(t, 130, GameLook.GOLD, 1300, 176, 1); root.addView(f, at(1300, 176, 310, 438)); scene.pop(f); }
    /** what player `p` wrote, over their head once the answer is shown; null: nothing */
    protected String wrote(int p) { return null; }
    /** the line over the answer: `f` was first (-1: nobody) */
    protected String told(int f, boolean alone) { return f < 0 ? alone ? S.t("غلط، شوفوا الجواب الصح") : S.t("ما أحد عرفها") : S.t("صح، نقطة لك"); }
    private boolean typed() { return asked().optsBy[0].length == 0; }

    // ---------------------------------------------------------------- the frame

    @Override protected boolean inPlay() { return screen == Screen.ASK || screen == Screen.REVEAL || screen == Screen.BOARD || screen == Screen.TURNS; }
    @Override protected String namesKind() { return GameTurns.namesKind(chips); }
    @Override protected int namesCount() { return GameTurns.sides(chips); }
    @Override protected boolean homeAlone() { return chips != null && chips.picked("who") == 0; }
    /** an answer here is right or wrong; false: it is only near or far, and no number of the home counts it */
    protected boolean rightOrWrong() { return true; }
    @Override protected String[] phoneHidden() { return new String[] {"who", "sides"}; }
    @Override protected void onRows(GameChips c) { c.hide("sides", c.picked("who") == 0, S.t("لاعب واحد")); }
    @Override protected String phoneWhy(String key) { return key.equals("who") ? S.t("كل واحد بجواله") : super.phoneWhy(key); }
    @Override protected void onChips(GameChips c) { offers(c); }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; start(); }; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String[] n = new String[counts().length], t = new String[times().length];
        for (int i = 0; i < n.length; i++) n[i] = num(counts()[i]);
        for (int i = 0; i < t.length; i++) t[i] = times()[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(times()[i]));
        chips = new GameChips(); GameTurns.rows(this, chips); String[] l = new String[QuizPick.LEVELS.length]; for (int i = 0; i < l.length; i++) l[i] = S.tv(QuizPick.LEVELS[i]);
        chips.add("kind", S.t("الفئة"), kinds(), 0).add("level", S.t("المستوى"), l, usual()); if (!levels()) chips.hide("level", true, S.t("مستوى واحد"));
        rows(chips);
        chips.add("count", S.t("الأسئلة"), n, 0).add("time", S.t("الوقت"), t, 1);
        modeChip(chips, 1); if (!quiet()) soundChip(chips); else sound = false;
        remembered(chips); offers(chips);
    }
    /** a game over which no sound is played */
    protected boolean quiet() { return false; }
    @Override protected String[] effects() { return quiet() ? new String[0] : new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected void onPause() { super.onPause(); keep(); }
    /** what was asked waits in the next games on this TV, the last one first */
    private void keep() {
        int n = turns != null ? before + turns.asked() : game != null ? before + Math.min(game.total(), game.index() + 1) : 0; List<String> r = new ArrayList<>();
        for (int i = 0; i < Math.min(n, ids.size()); i++) if (ids.get(i) != null) r.add(ids.get(i));
        if (!r.isEmpty()) { Collections.reverse(r); GamePrefs.remember(this, id(), r); }
    }
    private void go(Screen s) { screen = s; sel = 0; phaseAt = System.currentTimeMillis(); answers.start(phaseAt); redraw(); }

    private void start() {
        if (!ready()) { toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        if (remoteOn(chips)) offers(chips);   // from the phones' room to the remote: more questions are needed, and a level with too few gives way as on the setup page
        kind = chips.picked("kind"); level = !levels() ? ANY : chips.picked("level");
        keep(); game = null; turns = null; more = null; ids.clear(); team = false; before = extras = 0; drawn = null; askMs = times()[chips.picked("time")] * 1000L;
        if (remoteOn(chips)) {
            closePhones(); int n = counts()[chips.picked("count")];
            deal(GameTurns.wanted(chips, n)); turns = new GameTurns(this, chips, n, questions(0), askMs, this, this::result); planned = turns.g.total();
            if (turns.empty()) { turns = null; toast(S.t("قريبًا")); go(Screen.SETUP); } else { effect(GameSounds.FLIP, .5f, 0); go(Screen.TURNS); }
            return;
        }
        String[] same = samePeople(); if (same != null) { begin(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void result() { keep(); turns.result(variant()); play(QuizSound.FANFARE); go(Screen.RESULT); }

    // ---------------------------------------------------------------- the phones

    private void startWithPhones() {
        String[] in = takeSeats(1, most(), S.t("اللعبة تاخذ لين %s لاعبين", num(most()))); if (in != null) begin(in);
    }
    private void begin(String[] in) {
        ids.clear(); before = extras = 0; drawn = null; team = false; deal(counts()[chips.picked("count")]); planned = ids.size();
        names = raw = in; had = new int[in.length]; game = open(in.length, 0, planned); score = new GameScore(in.length); who = cast(in.length, true); ask();
    }
    /** the side of a phone: a team, or the person */
    private int side(int p) { return team ? p % names.length : p; }
    private boolean plays(int p) { return drawn == null || drawn[side(p)]; }
    private boolean won(int p) { return score.last[side(p)] > 0; }

    // ---------------------------------------------------------------- phones or remote, the same round (GameActivity's switch)

    @Override protected int[] goesOnWith(boolean toPhones) {
        if (!inPlay() || (turns == null && game == null)) return null;
        int n = turns != null ? turns.g.n : names.length; return new int[] {toPhones ? n : 1, toPhones && !(turns != null ? turns.asTeams : team) ? n : most()};
    }
    @Override protected String placeFor(int i) { return turns == null || turns.g.n < 2 ? null : turns.asTeams ? team(turns.names[i % turns.g.n], true) : i < turns.g.n ? turns.names[i] : null; }
    /** the question in hand is asked again, no other; one whose answer was shown is over */
    @Override protected void onSwitched(String[] seats) { if (seats != null) toPhones(seats); else toRemote(); }
    private void toPhones(String[] seats) {
        QuizTeams g = turns.g; int n = g.n, over = g.over(), left = g.forPhones(planned); drawn = g.drawn(); extras = g.extras();
        if (left > 0) deal(Math.max(0, over + left - ids.size())); left = Math.min(left, ids.size() - over);
        if (left <= 0) { phones.room.waitAll(S.p("شوفوا التلفزيون")); result(); return; }   // the last answer was on the screen: the phones that came in get the result
        score = new GameScore(n); System.arraycopy(g.points, 0, score.points, 0, n); had = g.asked.clone(); if (g.phase == QuizTeams.Phase.ASK) had[g.side()]--;
        team = turns.asTeams; raw = team ? turns.names : seats; who = team ? turns.who : cast(n, true); names = raw.clone(); if (team) for (int i = 0; i < n; i++) names[i] = team(raw[i], true);
        turns = null; before = over; if (drawn == null) planned = Math.max(planned, over + left); game = open(seats.length, over, over + left); ask();
    }
    private void toRemote() {
        boolean done = screen != Screen.ASK; int n = names.length, over = before + game.index() + (done ? 1 : 0); if (done && drawn != null) level();
        int left = drawn != null ? 0 : planned - over; if (drawn == null && left <= 0) { ended(true); return; }
        deal(Math.max(0, QuizTeams.ready(left, n) + over - ids.size())); if (n == 1) had[0] = over;
        GameTurns t = new GameTurns(this, raw, who, team, new QuizTeams(score.points, had, over, left, drawn, extras, questions(over), askMs, System::currentTimeMillis), this, this::result);
        if (t.empty()) { ended(true); return; }
        turns = t; game = null; before = over; effect(GameSounds.FLIP, .5f, 0); go(Screen.TURNS);
    }
    /** after a question of a draw: who is still level plays on, `drawn` null when it is settled or enough were asked */
    private void level() { drawn = ++extras > QuizTeams.EXTRA ? null : QuizTeams.level(score.points); }

    private boolean alone() { return names.length == 1; }
    private void ask() {
        if (game.over()) { ended(true); return; }
        for (int i = 0; i < game.players(); i++) if (plays(i)) send(i); else phones.room.hold(i, S.p("شوفوا التلفزيون"));
        took = new long[game.players()]; effect(GameSounds.FLIP, .5f, 0); go(Screen.ASK);
    }
    private void reveal() {
        read(); game.reveal(); boolean any = false; int[] of = new int[game.players()]; for (int p = 0; p < of.length; p++) of[p] = side(p);
        for (int s = 0; s < names.length; s++) { int g = team ? game.right(of, s) ? 1 : 0 : game.gained(s); if (drawn != null) g = drawn[s] ? Math.min(1, g) : 0; score.last[s] = g; score.points[s] += g; any |= g > 0; }   // a question of a draw is one point, for those who play it
        if (any) play(QuizSound.CHIME);
        if (rightOrWrong()) for (int p = 0; p < game.players(); p++) if (game.gave(p) && plays(p)) homeAnswer(phones.room.name(p), "g:" + id(), game.gained(p) > 0);
        for (int p = 0; p < game.players(); p++) { boolean won = won(p); phoneSay(p, "", won ? S.p("صح! +%s", num(score.last[side(p)])) : S.p("شوف الجواب"), answer(), null, null, p, won ? GamePeople.WON : GamePeople.CALM); }
        go(Screen.REVEAL);
    }
    private void onward() { if (screen == Screen.REVEAL && !alone()) { go(Screen.BOARD); return; } if (drawn != null) { level(); if (drawn == null) { ended(true); return; } } game.next(); ask(); }
    private void ended(boolean whole) {
        keep(); int all = game.total(); String k = "phone." + all + "." + variant();
        if (alone() && whole && before == 0) more = bestLine(k, score.points[0], S.t("%s من %s", num(GamePrefs.best(this, id() + "." + k)), num(all)));   // a round that was cut short is not a result
        play(QuizSound.FANFARE); if (phones != null) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END);
    }

    @Override protected void onPauseChanged(boolean paused, long now) {
        if (turns != null) { if (paused) turns.g.pause(); else turns.g.resume(); }
        if (paused) answers.pause(now); else answers.resume(now);
        if (paused) pausedAt = now; else if (pausedAt != 0) { phaseAt += now - pausedAt; pausedAt = 0; }
    }
    @Override protected void onEndRound() { if (turns != null) { turns.g.finish(); result(); } else if (game != null) { game.finish(); ended(false); } }

    @Override protected void onTick(long now) {
        if (screen == Screen.TURNS) { turns.tick(); return; }
        long age = now - phaseAt;
        if (screen == Screen.ASK) {
            boolean all = read();
            if (all || askMs > 0 && age >= askMs) { reveal(); return; }
            live(Math.max(0, askMs - age));
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }
    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private boolean read() {
        boolean all = true, typed = typed(), came = false;
        for (int k = 0; k < game.players(); k++) {   // the places take turns: on the same millisecond it is not always the same one that is first (FirstPress)
            int p = (k + game.index()) % game.players(); boolean had = game.gave(p);
            if (typed) { String[] t = phones.room.typed(p); if (t != null && !had && !game.give(p, -1, t[0], phones.room.repliedAt(p))) phones.room.again(p, S.p("اكتب رقم فقط")); } else { int a = phones.room.reply(p); if (a >= 0) game.give(p, a, null, phones.room.repliedAt(p)); }
            if (!had && game.gave(p)) { came = true; took[p] = answers.elapsed(phones.room.repliedAt(p)); } all &= game.gave(p) || phones.room.left(p) || !plays(p);
        }
        if (came) effect(GameSounds.TAP, .4f, 0);
        return all;
    }
    private void live(long left) {
        if (bar != null) { bar.set(left); int s = (int) ((left + 999) / 1000); if (s != shownSecs) { shownSecs = s; secs.setText(num(s)); } }
        for (int i = 0; i < strip.size(); i++) { float a = game.gave(i) ? 1f : .38f; for (View v : strip.get(i)) if (v != null && v.getAlpha() != a) { v.setAlpha(a); if (a == 1f) scene.pop(v); } }
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case TURNS: turns.key(back, ok, dx, dy); return;
            case ASK: if (back) openPause(); else if (ok) reveal(); return;
            case REVEAL: case BOARD: if (back) openPause(); else if (ok) onward(); return;
            default: {
                if (back) { finish(); return; }
                int v = keyButtons(sel, 3, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -1) start(); else if (v == -2) { closePhones(); game = null; turns = null; go(Screen.SETUP); } else finish();
            }
        }
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    /** three people and one question (HowToShow.question): who has answered, what, and what it was worth */
    private final class Shown implements AskRound {
        final HowToShow.Ask a = HowToShow.question(id(), false, S::tv); final boolean typed = AskActivity.this instanceof MathActivity || AskActivity.this instanceof ClosestActivity; final int[] pick = {1, 1, 0}, won = {3, 2, typed && !rightOrWrong() ? 1 : 0}; int in;
        QuizRoom.Q q() { return showQ(typed); }
        String answer() { return DigitsText.convert(a.opts()[a.right], latin); }
        String wrote(int p) { return typed ? DigitsText.convert(HowToShow.written(id())[p], latin) : null; }
        @Override public int players() { return 3; } @Override public int total() { return counts()[0]; } @Override public int index() { return 0; } @Override public boolean over() { return false; }
        @Override public boolean give(int p, int act, String text, long atMs) { return false; } @Override public boolean gave(int p) { return p < in; }
        @Override public void reveal() { } @Override public void next() { } @Override public void finish() { } @Override public int score(int p) { return won[p]; } @Override public int gained(int p) { return won[p]; }
    }
    private Shown show; private long showFrom;
    /** the question for show as this game's cards write one; `bare`: without its four answers. A game with a text of its own bank gives that */
    protected QuizRoom.Q showQ(boolean bare) { return plain(HowToShow.question(id(), false, S::tv), bare); }
    protected QuizRoom.Q showNext() { return plain(HowToShow.question(id(), true, S::tv), false); }
    private QuizRoom.Q plain(HowToShow.Ask a, boolean bare) { String[] o = bare ? new String[0] : a.opts(); for (int i = 0; i < o.length; i++) o[i] = DigitsText.convert(o[i], latin); return new QuizRoom.Q(DigitsText.convert(a.text[0], latin), o, a.right); }
    private QuizRoom.Q asked() { return show != null ? show.q() : now(); }
    @Override protected int[][] howtoRemote() { return HowToScript.TURNS; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        AskRound r = game; GameTurns t = turns; Screen on = screen; int k = sel, b = before, pl = planned; String m = more; String[] n = names; int[][] w = who; GameScore sc = score; boolean te = team; boolean[] d = drawn; long[] tk = took; long at = phaseAt, ms = askMs, pa = pausedAt;
        try {
            sel = before = 0; more = null; drawn = null; team = false; pausedAt = 0; took = new long[] {2400, 4100, 6300};
            if (s.way.equals(HowToScript.PHONES)) {
                game = show = new Shown(); names = new String[] {S.t("سارة"), S.t("فهد"), S.t("نورة")}; who = cast(3, false); score = new GameScore(3); planned = counts()[0]; askMs = 30_000; turns = null; phaseAt = System.currentTimeMillis() - s.before(true); showFrom = s.before(true);
                show.in = s.step == 0 ? 0 : s.step == 2 || s.beat == s.beats[1].length - 1 ? 3 : s.beat == s.beats[1].length - 2 && !show.typed ? 1 : 0; screen = s.step < 2 ? Screen.ASK : s.beat == 0 ? Screen.REVEAL : Screen.BOARD;
                if (s.step == 2) for (int i = 0; i < 3; i++) score.add(i, show.won[i]);
            } else { List<QuizRoom.Q> two = new ArrayList<>(); two.add(showQ(false)); two.add(showNext()); turns = GameTurns.show(this, s, v, two, this); screen = turns.empty() ? Screen.RESULT : Screen.TURNS; }
            draw();
        } finally { game = r; turns = t; screen = on; sel = k; before = b; planned = pl; more = m; names = n; who = w; score = sc; team = te; drawn = d; took = tk; phaseAt = at; askMs = ms; pausedAt = pa; showing = show; show = null; }
    }
    private Shown showing;
    @Override protected void howtoTick(HowToScript s, long ms) {
        if (s.step == 2 || showing == null || !s.way.equals(HowToScript.PHONES)) return;
        AskRound r = game; game = showing; try { live(Math.max(0, 30_000 - showFrom - ms)); } finally { game = r; }
    }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; secs = null; shownSecs = -1; strip.clear();
        switch (screen) {
            case SETUP: setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return;
            case LOBBY: drawPhoneLobby(1, most()); return;
            case TURNS: turns.draw(); return;
            case RESULT: turns.end(sel); return;
            case ASK: case REVEAL: gameGround(); drawAsk(screen == Screen.REVEAL); return;
            case BOARD:
                gameGround(); scores(S.t("الترتيب"), S.t("بعد السؤال %s من %s", num(before + game.index() + 1), num(Math.max(planned, before + game.index() + 1))), score, names, looks(), true, -1);
                hints(S.t("اختيار"), drawn == null && game.index() + 1 >= game.total() ? S.t("النتيجة النهائية") : S.t("السؤال الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, more, sel);
        }
    }
    private int[] looks() { int[] v = new int[names.length]; for (int i = 0; i < v.length; i++) v[i] = who[i][0]; return v; }
    /** who holds phone `p`: in a team it is the phone's own name and character */
    private String name(int p) { return team ? phones.room.name(p) : names[p]; }
    private int face(int p) { return team ? phones.room.look(p) : who[p][0]; }
    private int first() { int f = -1; for (int p = 0; p < game.players(); p++) if (won(p) && game.gained(p) > 0 && (f < 0 || game.gained(p) > game.gained(f))) f = p; return f; }

    /** the names of the ones who are as near as `f`, when there is more than one: a tie is not the first one's */
    private String level(int f) {
        if (rightOrWrong() || alone()) return null;
        List<String> v = new ArrayList<>(); for (int p = 0; p < game.players(); p++) if (won(p) && game.gained(p) == game.gained(f) && !v.contains(names[side(p)])) v.add(names[side(p)]);
        return v.size() < 2 ? null : v.size() == 2 ? v.get(0) + S.and() + v.get(1) : android.text.TextUtils.join(S.sep(), v);
    }

    private void drawAsk(boolean reveal) {
        QuizRoom.Q q = asked(); boolean typed = typed(), timed = askMs > 0; int f = reveal ? first() : -1; float h = lines() ? 172 : !typed ? 262 : reveal ? 224 : 344, y = 196 + h; String note = reveal ? note(q) : null;   // where the phones write the answer the page has room: the question takes it
        String head = !reveal ? drawn != null ? S.t("سؤال كسر التعادل") : S.t("السؤال %s من %s", num(before + game.index() + 1), num(planned)) : told(f < 0 ? f : side(f), alone());
        String level = reveal && f >= 0 ? level(f) : null; if (level != null) head = S.t("الأقرب: %s", level);
        if (f >= 0 && level == null && rightOrWrong() && !alone()) fastest(name(f), took[f], face(f), playerColour(f), 96, 58, 1728, 126);
        else if (f >= 0 && level == null && !alone()) speaks("", head, face(f), GamePeople.WON, playerColour(f), 96, 58, 1728, 126);   // the nearest number, not the quickest
        else root.addView(text(head, fitLine(head, 58, level != null ? 1728 : 1400), GameLook.LAMP, true), at(level != null ? 1728 : 1400, 92, 96, 92));
        root.addView(question(this, q, 1728, h), at(1728, h, 96, 196));
        if (!reveal && timed) {
            secs = boxed("", 72, GameLook.WORD); secs.setBackground(round(GameLook.GOLD, 28)); root.addView(secs, atEnd(170, 96, 96, 82));
            bar = new TimeBar(1728, 20, scene.box(1728, 20, 96, y + 18), GameLook.soft(GameLook.WORD, 0x66), askMs);
        }
        if (note != null) root.addView(white(note, fitLine(note, 44, 1728), false), at(1728, 56, 96, y + 2));
        if (typed) { if (reveal) { if (show != null) right(show.answer()); else written(); } else { String s = howToAnswer(); root.addView(white(s, fitLine(s, 84, 1700), true), at(1728, 130, 96, 584)); } }
        else options(q, reveal);
        if (!reveal || typed) strip(reveal);
        if (!reveal) live(timed ? Math.max(0, askMs - ((pausedAt != 0 ? pausedAt : System.currentTimeMillis()) - phaseAt)) : 0);
        hints(S.t("اختيار"), !reveal ? S.t("اكشف الجواب") : alone() ? S.t("السؤال الجاي") : S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void options(QuizRoom.Q q, boolean reveal) {
        boolean lines = lines(); float tw = lines ? 1728 : 864, th = lines ? reveal ? 130 : 108 : reveal ? 172 : 152;
        for (int i = 0; i < 4; i++) {
            boolean right = reveal && i == q.correct; List<Integer> chose = new ArrayList<>(); if (reveal) for (int p = 0; p < game.players(); p++) if ((show != null ? show.pick[p] : choiceOf(p)) == i) chose.add(p);
            float w = lines && !reveal ? 76 : 84, x = lines ? 96 : 96 + (i % 2) * tw, y = lines ? (reveal ? 434 : 412) + i * (th - 3) : 506 + (i / 2) * th, step = chose.size() > 5 ? 340f / chose.size() : 74, room = chose.isEmpty() ? 0 : step * chose.size() + 20;
            root.addView(choice(letter(i), q.opt(i, en), right ? STAMP_RIGHT : reveal ? STAMP_WRONG : STAMP, tw, th, room, size()), at(tw, th, x, y));
            for (int k = 0; k < chose.size(); k++) {   // who chose it, at the end side of the answer
                int p = chose.get(k); float px0 = 1920 - x - tw + 32 + (chose.size() - 1 - k) * step;
                if (scene.on()) scene.man(face(p), right ? GamePeople.WON : GamePeople.LOST, px0, y + (th - w) / 2, w, GameScene.STILL); else { View v = new View(this); v.setBackground(round(playerColour(p), 12)); root.addView(v, scene.box(Math.min(56, step - 8), 56, px0, y + th / 2 - 28)); }
            }
        }
    }
    /** everyone over the line of keys: dim until their phone has answered; with the answer shown, the ones who were right lit with what they won */
    private void strip(boolean reveal) {
        int n = game.players(); boolean full = scene.on(), big = typed(); float each = Math.min(big ? 340 : 230, 1728f / n), left = 960 + each * n / 2f, w = Math.min(big ? 232 : lines() ? 96 : 112, each - 16), ph = big ? 66 : lines() ? 46 : 50, size = big ? 42 : 30;
        for (int p = 0; p < n; p++) {
            boolean won = reveal && won(p); float x = left - (p + 1) * each; View m = scene.man(face(p), reveal ? won ? GamePeople.WON : GamePeople.CALM : GamePeople.THINK, x + (each - w) / 2, 962 - ph - w * .86f, w, GameScene.STILL);
            String name = won ? name(p) + " \u2066+" + num(score.last[side(p)]) + "\u2069" : name(p);
            TextView t = full ? plate(name, size, won, each - 8) : tag(clip(name, big ? 44 : 36, each - 40), big ? 44 : 36, playerColour(p), GameLook.WORD, 84);
            root.addView(t, full ? scene.box(each - 8, ph, x + 4, 962 - ph) : scene.box(each - 14, 84, x + 7, 862));
            String wrote = !reveal ? null : show != null ? show.wrote(p) : wrote(p); if (wrote != null) root.addView(white(wrote, fitLine(wrote, 60, each - 16), true), scene.box(each - 8, 80, x + 4, full ? 962 - ph - w * .86f - 72 : 768));
            if (reveal) { if (!won) { t.setAlpha(.6f); if (m != null) m.setAlpha(.6f); } } else strip.add(new View[] {m, t});
        }
    }
}
