package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.remote.PhoneChoice;
import sa.urtv.screensaver.games.remote.TeamTurns;
import sa.urtv.screensaver.games.whosaid.WhoSaidGame;

/**
 * «من قالها؟» (docs/GAMES-WHO-SAID.md): a known saying or a line of verse, and who said it among four names. It names kings, scholars and poets: names only, never a picture of anyone, and over a name there is no joke, no
 * sad sound and no mark of a mistake; the answer screen says the name and one line about the saying, whatever was answered. Each kind is asked by what it is (WhoSaidGame): a verse for its poet, a song for who wrote its
 * words, a proverb for whom the old books name first.
 *
 * On the phones everyone alone or in two teams, on one remote teams in turns, and someone alone with either; ChoiceActivity holds what goes on when they switch.
 */
public class WhoSaidActivity extends ChoiceActivity {
    private enum Screen { SETUP, KIND, LOBBY, ASK, ANSWER, END }
    private static final int GO = 20;
    /** what is asked, in the order of WhoSaidGame's kinds: the name and what is in it */
    private static final String[][] KINDS = {{S.n("خلطة"), S.n("من كل شي")}, {S.n("كلمات سعودية"), S.n("ملوك وقادة ومشاهير")}, {S.n("شعر وقصائد"), S.n("أبيات مشهورة")}, {S.n("أمثال وحكم"), S.n("من قالها أول؟")}, {S.n("من العالم"), S.n("قادة وعلماء وأدباء")}};
    /** the cards of the page: the mix is the wide one at the foot */
    private static final int[] CARDS = {WhoSaidGame.SAUDI, WhoSaidGame.POEM, WhoSaidGame.PROVERB, WhoSaidGame.WORLD, WhoSaidGame.ALL};
    /** the question of each kind of item, and the line over the name that answers it */
    private static final String[] ASKS = {S.n("من قالها؟"), S.n("من قائل البيت؟"), S.n("من قالها أول؟"), S.n("من كتب الكلمات؟"), S.n("من كتبها؟")}, TOLD = {S.n("قالها"), S.n("قائل البيت"), S.n("يقال إن أول من قالها"), S.n("كتب الكلمات"), S.n("كتبها")};

    private Screen screen = Screen.SETUP;
    private List<WhoSaidGame.Item> bank; private GameChips chips; private final Random rnd = new Random();
    private WhoSaidGame.Deal deal; private WhoSaidGame.Question q;
    private boolean chosen; private long askMs, askedAt, pausedAt; private final AnswerClock times = new AnswerClock();
    private TimeBar bar; private String sent = ""; private int answers = -1;

    @Override protected String id() { return "who-said"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }   // a card for each question, a knock for each answer that came in (docs/SOUNDS.md)
    @Override protected boolean inPlay() { return screen == Screen.ASK || screen == Screen.ANSWER; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = WhoSaidGame.parse(GameBundles.load(this, id()));
        String[] count = new String[WhoSaidGame.QUESTIONS.length], each = new String[WhoSaidGame.EACH.length], secs = new String[WhoSaidGame.SECONDS.length], kinds = new String[KINDS.length];
        for (int i = 0; i < count.length; i++) count[i] = num(WhoSaidGame.QUESTIONS[i]);
        for (int i = 0; i < each.length; i++) each[i] = num(WhoSaidGame.EACH[i]);
        for (int i = 0; i < secs.length; i++) secs[i] = WhoSaidGame.SECONDS[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(WhoSaidGame.SECONDS[i]));
        for (int i = 0; i < kinds.length; i++) kinds[i] = S.tv(KINDS[i][0]);
        chips = new GameChips();
        modeChip(chips, 1);
        chips.add("teams", S.t("اللعب"), new String[] {S.t("كل واحد لحاله"), S.t("فريقين")}, 1).add("sides", S.t("اللعب"), new String[] {S.t("لحالي"), S.t("فريقين"), S.t("%s فرق", num(3)), S.t("%s فرق", num(4))}, 1)
            .add("count", S.t("الأسئلة"), count, 1).add("each", S.t("لكل فريق"), each, 1).add("time", S.t("وقت الجواب"), secs, 1).add("kind", S.t("وش تبون؟"), kinds, WhoSaidGame.ALL);
        remembered(soundChip(chips)); PlayRule.forTwo(chips, told(), 0);
    }

    // ---------------------------------------------------------------- the setup, and what is asked

    private boolean byPhones() { return !remoteOn(chips); }
    private int remoteSides() { return chips.picked("sides") + 1; }
    @Override protected String setupLine() { return en ? S.t("الكلمات والأبيات بالعربي") : super.setupLine(); }
    /** two pairs that take turns, each in one place: how many sides, and how many questions; what is asked has a page of its own after «ابدأ» */
    private void rows() { boolean ph = byPhones(), team = !ph && remoteSides() > 1; chips.hide("sides", ph); chips.hide("teams", !ph); chips.hide("count", team); chips.hide("each", !team); chips.hide("kind", true); }
    @Override protected String namesKind() { return byPhones() || remoteSides() == 1 ? null : "teams"; }
    @Override protected int namesCount() { return remoteSides(); }
    @Override protected boolean homeAlone() { return !byPhones() && remoteSides() == 1; }
    @Override protected String phoneGround() { return "game"; }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }

    private void start() {
        if (bank == null) { toast(S.t("قريبًا")); return; }
        if (!chosen) { screen = Screen.KIND; sel = 0; for (int i = 0; i < CARDS.length; i++) if (CARDS[i] == chips.picked("kind")) sel = i; redraw(); return; }
        if (byPhones()) {
            if (allHere()) { beginPhones(phones.room.names().toArray(new String[0])); return; }   // «العب من جديد» with the same people
            closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP;
            redraw(); return;
        }
        closePhones(); beginRemote(remoteSides());
    }
    private void round() {
        askMs = WhoSaidGame.SECONDS[chips.picked("time")] * 1000L; right = 0; sent = ""; score = new GameScore(names.length);
        deal = new WhoSaidGame.Deal(bank, chips.picked("kind"), new ArrayList<>(GamePrefs.recent(this, id())), rnd);
    }
    private void beginRemote(int n) {
        sides(n); if (n == 1) { names[0] = S.t("أنت"); men[0] = new int[] {GamePeople.seat(0)}; people = true; }
        round(); toTurns(new TeamTurns(n, WhoSaidGame.eachOf(n == 1 ? WhoSaidGame.QUESTIONS[chips.picked("count")] : WhoSaidGame.EACH[chips.picked("each")], n, deal.left()), null, 0), 0);
        ask(null);
    }
    private void beginPhones(String[] in) {
        boolean team = chips.picked("teams") == 1 && in.length > 1 && !pairIn();   // two people are two names, not two teams of one (R-1843)
        if (team) sides(2); else { names = in; people = true; men = new int[in.length][]; for (int i = 0; i < in.length; i++) men[i] = new int[] {phones.room.look(i)}; }
        round(); toPhones(new PhoneChoice(in.length, team ? 2 : 0, Math.min(WhoSaidGame.QUESTIONS[chips.picked("count")], deal.left()), null, 0));
        ask(null);
    }
    private void startWithPhones() {
        String[] in = takeSeats(WhoSaidGame.MIN_PLAYERS, WhoSaidGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) beginPhones(in);
    }

    // ---------------------------------------------------------------- phones or remote, the same round (GameActivity's switch)

    @Override protected int[] goesOnWith(boolean toPhones) {
        if (!inPlay() || score == null) return null;
        return new int[] {toPhones ? names.length : 1, toPhones && people ? names.length : WhoSaidGame.MAX_PLAYERS};
    }
    @Override protected String placeFor(int i) { return names.length < 2 ? null : !people ? names[i % names.length] : i < names.length ? names[i] : null; }
    @Override protected void onSwitched(String[] seats) {
        boolean done = screen == Screen.ANSWER; int n = names.length;
        if (seats != null) {
            int more = turns.forAll(), over = over() + (done ? 1 : 0); boolean[] drawn = turns.drawn();
            if (people) { names = seats; for (int i = 0; i < n; i++) men[i] = new int[] {phones.room.look(i)}; }
            sent = ""; toPhones(new PhoneChoice(seats.length, people ? 0 : n, over + more, score.points, over)); game.drawn = drawn;
            if (more == 0) { toEnd(); return; }   // the last answer was on the screen: the phones that came in get the result
        } else {
            int left = game.total - game.index - (done ? 1 : 0); if (left <= 0) { toEnd(); return; }
            toTurns(new TeamTurns(n, Math.max(1, Math.min(PhoneChoice.eachFrom(left, n), (deal.left() + (done ? 0 : 1)) / n)), score.points, 0), over() + (done ? 1 : 0));
        }
        ask(done ? null : q);   // the question in hand is asked again, no other
    }

    // ---------------------------------------------------------------- a question

    /** what the bank holds is Arabic: it keeps its own direction in the English page, on the TV and on the phones */
    private String ar(String s) { return en ? "\u2067" + s + "\u2069" : digits(s); }
    /** as it is read: a verse on two lines, anything else between «» */
    private String words() { String[] v = q.item.words.split(" / ", 2); return v.length == 2 ? ar(v[0]) + "\n" + ar(v[1]) : ar("«" + q.item.words + "»"); }
    private String who() { return ar(q.item.who); }
    private String asked() { return S.tv(ASKS[q.item.ask]); }
    private String[] options() { String[] o = new String[q.options.size()]; for (int i = 0; i < o.length; i++) o[i] = ar(q.options.get(i)); return o; }

    private void ask(WhoSaidGame.Question again) {
        if (again == null) {
            WhoSaidGame.Question n = deal.next(); if (n == null) { toEnd(); return; }
            q = n; GamePrefs.remember(this, id(), Collections.singletonList(q.item.id), bank.size());
        } else q = again;
        screen = Screen.ASK; sel = 0; answers = -1; askedAt = System.currentTimeMillis(); times.start(askedAt);
        if (turns != null) { turns.ask(q.options.size(), q.right, false); view.sel = 0; } else { game.ask(q.options.size(), q.right, false); cards(); }
        effect(GameSounds.FLIP, .5f, 0); redraw();
    }
    private void answered() {
        screen = Screen.ANSWER; sel = 0; sent = ""; score.newRound(); homeCount(q.right); boolean ok = false;
        if (turns != null) { view.sel = 0; ok = turns.wasRight(); if (ok) { score.add(turns.turn, TeamTurns.POINTS); right++; } }
        else { for (int s = 0; s < game.sides; s++) { score.add(s, game.gained[s]); ok |= game.gained[s] > 0; } if (game.gained[0] > 0) right++; }
        if (ok) play(QuizSound.CHIME);   // a wrong answer has no sound: a name of honour is on the screen
        redraw();
    }
    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() { if (onPhones()) for (int p = 0; p < game.players; p++) if (!game.answered(p)) { int r = phones.room.reply(p); if (r >= 0) game.answer(p, r, phones.room.repliedAt(p)); } }
    private void reveal() { read(); if (game.reveal()) answered(); }
    private void next() {
        if (screen != Screen.ANSWER) return;
        if (turns != null) turns.next(); else game.next();
        if (turns != null ? turns.phase == TeamTurns.Phase.END : game.phase == PhoneChoice.Phase.END) toEnd(); else ask(null);
    }
    private void toEnd() {
        if (turns != null) turns.finish(); else if (game != null) game.finish();
        screen = Screen.END; sel = 0; sent = "";
        keepBest(String.valueOf(chips.picked("kind")));
        if (!score.nobody()) play(QuizSound.FANFARE);
        redraw();
    }

    // ---------------------------------------------------------------- the phones

    /** the same card for everyone: their own character, the words, the four names; what was chosen stays lit until the answer */
    private void cards() {
        String[] o = options(); int[] a = new int[o.length]; for (int i = 0; i < a.length; i++) a[i] = i;
        for (int p = 0; p < game.players; p++) phones.room.card(p, GamePhoneRoom.SAY, words(), S.both(() -> asked()), game.teams > 0 ? S.p("اختيار أغلب الفريق هو جوابكم") : "", o, a, -1, "{" + phonePerson(p, GamePeople.CALM) + ",\"pk\":1}");
        sent = "ask";
    }
    private int momentBy, momentCard;
    /** the answer and the end on the phones: the host's has the button that goes on */
    private void moments() {
        int by = host(); boolean end = screen == Screen.END; String key = screen + ":" + game.index + ":" + by; if (key.equals(sent)) return; sent = key;
        for (int p = 0; p < game.players; p++) {
            int s = game.team[p]; String head, words, note = "";
            if (end) { head = alone() ? S.p("جاوبت %s من %s", num(right), num(total)) : score.rank(s) == 1 && !score.nobody() ? score.tie() ? S.p("تعادل في المركز الأول") : game.teams > 0 ? S.p("فريقكم الأول") : S.p("أنت الأول") : game.teams > 0 ? S.p("خلصت اللعبة") : S.p("مركزك %s", num(score.rank(s))); words = game.teams > 0 ? S.p("نقاط فريقك: %s", num(score.points[s])) : S.p("نقاطك: %s", num(score.points[s])); }
            else { head = who(); note = ar(q.item.about); words = game.sideRight(s) ? game.teams > 0 ? S.p("جواب فريقك صح") : S.p("جوابك صح") : game.sideAnswer(s) < 0 ? S.p("ما فيه جواب") : game.teams > 0 ? S.p("فريقك اختار %s", ar(q.options.get(game.sideAnswer(s)))) : S.p("أنت اخترت %s", ar(q.options.get(game.sideAnswer(s)))); }
            phoneSay(p, head, words, note, p == by ? new String[] {end ? S.p("العب من جديد") : S.p("كمّل")} : null, p == by ? new int[] {GO} : null, p, GamePeople.CALM);
        }
        momentBy = by; momentCard = phones.room.stateId(by);
    }
    private void fromPhones() {
        if (screen == Screen.ASK) {
            read();
            boolean came = game.answers() > Math.max(0, answers); if (came) effect(GameSounds.TAP, .4f, 0);
            if (everyoneIn()) { reveal(); return; }
            if (game.answers() != answers) { answers = game.answers(); redraw(); }
        } else if (screen == Screen.ANSWER || screen == Screen.END) {
            moments(); if (phones.room.reply(momentBy, momentCard) < 0) return;
            sent = ""; if (screen == Screen.END) start(); else next();
        }
    }

    // ---------------------------------------------------------------- the clock

    @Override protected void onTick(long now) {
        if (screen == Screen.ASK && askMs > 0) {
            long left = Math.max(0, askMs - (now - askedAt)); if (bar != null) bar.set(left);
            if (left == 0) { if (turns != null) { turns.timeOver(); answered(); } else { if (onPhones()) fromPhones(); if (screen == Screen.ASK) reveal(); } return; }
        }
        if (onPhones()) fromPhones();
    }
    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) times.pause(now); else times.resume(now); if (paused) pausedAt = now; else if (pausedAt > 0) { askedAt += now - pausedAt; pausedAt = 0; } }
    @Override protected void onEndRound() { if (score != null && inPlay()) toEnd(); }

    // ---------------------------------------------------------------- drawing

    @Override protected int dark() { return GameLook.CLAY_DEEP; }
    private String round1() { return S.t("السؤال %s من %s", num(number()), num(total)); }
    // the moving «طريقة اللعب»: the question for show, and what it stands in the place of
    private long showLeft;
    @Override protected Runnable keepScreen() { final Screen on = screen; final WhoSaidGame.Question was = q; final long ms = askMs, at = askedAt; return () -> { screen = on; q = was; askMs = ms; askedAt = at; }; }
    @Override protected void showScreen(int what, int nth, HowToScript s) {
        HowToShow.Ask a = HowToShow.question(id(), nth == 1, S::tv); java.util.List<String> o = java.util.Arrays.asList(a.opts()); q = new WhoSaidGame.Question(new WhoSaidGame.Item("show", WhoSaidGame.WORLD, WhoSaidGame.SAID, a.text[0], o.get(a.right), new ArrayList<String>(), S.tv(nth == 1 ? "عالم من اليونان" : "فيلسوف من فرنسا")), o, a.right);
        screen = what == 0 ? Screen.ASK : what == 1 ? Screen.ANSWER : Screen.END; askMs = 20_000; askedAt = System.currentTimeMillis() - s.before(true); showLeft = askMs - s.before(true);
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (bar != null && s.step < 2) bar.set(Math.max(0, showLeft - ms)); }
    /** the words on their card, as big as they fit */
    private void quote(float w, float h, float x, float y, float size) {
        String s = words(); boolean verse = s.indexOf('\n') > 0; int lines = verse ? 2 : 3; float in = w - 80;
        TextView v = centered(s, fitSize(s, size, in, h - 28, lines), GameLook.WORD, true); v.setMaxLines(lines); v.setLineSpacing(0, .98f); v.setPadding(0, 0, 0, px(8));
        FrameLayout f = new FrameLayout(this); f.setBackground(round(GameLook.CARD, 44)); f.addView(v, new FrameLayout.LayoutParams(px(in), -1, android.view.Gravity.CENTER)); root.addView(f, scene.box(w, h, x, y));
    }
    /** how much lower the answers stand on the remote: the words get most of it, the time stands under them */
    private static final float LOW = 84;
    private void timeAt(float w, float x, float y) { if (askMs > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, x, y), GameLook.soft(GameLook.WHITE, 0x33), askMs); bar.set(Math.max(0, askMs - (System.currentTimeMillis() - askedAt))); } }

    @Override protected void draw() {
        bar = null;
        switch (screen) {
            case SETUP: rows(); setup(chips, S.t("ابدأ")); break;
            case KIND: kinds(); break;
            case LOBBY: drawPhoneLobby(WhoSaidGame.MIN_PLAYERS, WhoSaidGame.MAX_PLAYERS); if (chips.picked("teams") == 1 && !PlayRule.pair(phones.room.sitting().length, told())) legend(); break;
            case ASK: if (turns != null) turnsAsk(); else phonesAsk(); break;
            case ANSWER: if (turns != null) turnsAnswer(); else phonesAnswer(); break;
            default: endScreen();
        }
    }
    /** «وش تبون؟»: the approved page of the kinds, one more card for the world */
    private void kinds() {
        gameGround(); line(S.t("وش تبون؟"), 92, GameLook.WHITE, true, 1500, 130, 210, 84);
        for (int i = 0; i < CARDS.length; i++) {
            boolean on = sel == i, wide = i == CARDS.length - 1; float w = wide ? 1656 : 810, x = wide ? 132 : i % 2 == 0 ? 978 : 132, y = 236 + i / 2 * 238; String[] k = KINDS[CARDS[i]];
            View c = new View(this); c.setBackground(on ? ringed(GameLook.GOLD, 36) : new android.graphics.drawable.InsetDrawable(round(GameLook.CARD, 36), px(11)));
            c.setContentDescription(S.tv(k[0])); root.addView(c, scene.box(w, 226, x, y));
            line(S.tv(k[0]), 68, GameLook.WORD, true, w - 90, 104, x + 45, y + 28); line(S.tv(k[1]), 40, GameLook.WORD, false, w - 90, 60, x + 45, y + 134);
        }
        hintsAt = 132; hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("ابدأ"), S.t("رجوع"), S.t("الإعدادات"));
    }
    private void turnsAsk() {
        gameGround(); view.low = LOW; boolean mark = turns.marked >= 0;
        String head = alone() ? asked() : turns.draw() ? S.t("تعادل! سؤال زيادة: %s", names[turns.turn]) : TeamTurnView.to("السؤال لـ %s", names[turns.turn]);
        view.ask(turns, head, options(), mark ? S.t("اضغط اختيار مرة ثانية للتأكيد") : alone() ? S.t("اختر الجواب") : turns.draw() ? asked() : round1() + (en ? ": " : "، ") + asked(), null);
        quote(TeamTurnView.MID_W, 280, TeamTurnView.MID_X, 232, 110); timeAt(TeamTurnView.MID_W, TeamTurnView.MID_X, 524);
        if (alone()) badge(round1());
        hintsAt = 96; hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), mark && turns.marked == view.sel ? S.t("تأكيد") : S.t("اختر"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void turnsAnswer() {
        gameGround(); int to = turns.after(); boolean ok = turns.wasRight(); String how = ok ? alone() ? S.t("جوابك صح") : TeamTurnView.to("صح، نقطة لـ %s", names[turns.turn]) : null, then = alone() || to < 0 ? null : TeamTurnView.to("السؤال الجاي لـ %s", names[to]);
        view.answer(turns, S.tv(TOLD[q.item.ask]), who(), ar(q.item.about), how == null ? then : then == null ? how : how + (en ? ". " : "، ") + then, to < 0 ? S.t("النتيجة") : S.t("كمّل"), null);
        hints(S.t("اختيار"), to < 0 ? S.t("النتيجة") : S.t("كمّل"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void phonesAsk() {
        gameGround(); badge(round1()); line(asked(), 92, GameLook.WHITE, true, 1000, 130, 460, 84);
        quote(1620, 320, 150, 232, 120); line(S.t("جاوب %s من %s", num(game.answers()), num(game.players)), 40, GameLook.LAMP, false, 900, 58, 510, 566); timeAt(640, 640, 636);
        everyone(680, false);
        hints(S.t("اختيار"), S.t("اكشف الجواب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void phonesAnswer() {
        gameGround(); line(S.tv(TOLD[q.item.ask]), 92, GameLook.WHITE, true, 1300, 130, 310, 84);
        FrameLayout f = new FrameLayout(this); f.setBackground(round(GameLook.GOLD, 44)); TextView v = centered(who(), fitLine(who(), 120, 1500), GameLook.WORD, true); v.setSingleLine(true); v.setPadding(0, 0, 0, px(8)); f.addView(v, new FrameLayout.LayoutParams(-1, -1)); root.addView(f, scene.box(1620, 210, 150, 232));
        line(ar(q.item.about), 54, GameLook.LAMP, false, 1620, 84, 150, 456); int one = alone() ? -1 : game.fastest(); if (one >= 0 && game.gained[game.team[one]] == 0) one = -1;
        if (one >= 0 && showing()) fastest(names[one], 2400, men[one][0], playerColour(one), 590, 545, 1180, 126);
        else if (one >= 0) fastest(phones.room.name(one), times.elapsed(game.when(one)), phones.room.look(one), phoneColour(one), 590, 545, 1180, 126);
        root.addView(pill(S.t("كمّل"), 46, true, true), scene.box(380, 104, one < 0 ? 770 : 150, 556));
        everyone(680, true);
        hints(S.t("اختيار"), S.t("كمّل"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    // ---------------------------------------------------------------- the keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) { chosen = false; start(); } return;
            case KIND: {
                if (back) { screen = Screen.SETUP; redraw(); return; }
                if (ok) { chips.get("kind").picked = CARDS[sel]; GamePrefs.saveChips(this, id(), chips.save()); chosen = true; start(); return; }
                int to = dx > 0 && sel % 2 == 0 && sel < 4 ? sel + 1 : dx < 0 && sel % 2 == 1 ? sel - 1 : dy > 0 ? Math.min(4, sel + 2) : dy < 0 ? sel == 4 ? 2 : sel >= 2 ? sel - 2 : sel : sel;
                if (to != sel) { sel = to; redraw(); } return;
            }
            case LOBBY: if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return;
            case END: {
                if (back) { finish(); return; }
                int v = keyButtons(sel, 3, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -1) start(); else if (v == -2) { closePhones(); screen = Screen.SETUP; redraw(); } else finish();
                return;
            }
            default: break;
        }
        if (back) { openPause(); return; }
        if (turns != null) {
            int r = screen == Screen.ASK ? view.keyAsk(turns, q.options.size(), false, ok, dx, dy) : view.keyAnswer(false, ok, dx, dy);
            if (r == TeamTurnView.NEXT) next(); else if (r == TeamTurnView.CONFIRMED) answered(); else if (r != TeamTurnView.NONE) redraw();
            return;
        }
        if (ok) { if (screen == Screen.ASK) reveal(); else next(); }
    }
}
