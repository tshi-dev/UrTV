package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.charades.CharadesGame;
import sa.urtv.screensaver.games.charades.CharadesWords;

/**
 * «بدون كلام» and «وصّف» (docs/GAMES-PARTY.md, docs/GAMES-LOOK.md, games/charades/SPEC.md): a team's actor sees a word and gets the team to say it before the clock ends, by acting
 * or by describing. One remote: the actor holds it; the first word comes through the kit's hand-over («غطّوا عيونكم»), then OK is «صح», the left arrow
 * «تخطّي», up shows the word again, down is «مخالفة» (in «وصّف», when switched on). The rules are CharadesGame (no Android); this class only draws them.
 */
public class CharadesActivity extends GameActivity {
    static final int BYTES_MAX = 250_000;
    static final GameDataCheck.Parser<List<CharadesWords.Word>> PUBLISHED = raw -> CharadesWords.parse(GameDataCheck.root(raw, '{'), CharadesWords.WORDS_MIN);
    static final GameDataCheck.Parser<List<CharadesWords.Word>> STARTER = raw -> CharadesWords.parse(GameDataCheck.root(raw, '{'), CharadesWords.STARTER_MIN);
    private static final int[] TEAMS = {2, 3, 4, 1};   // the last: everyone together against the clock

    private enum Screen { SETUP, LOBBY, ACTOR, BACK, PLAY, TURN_END, END }
    private Screen screen = Screen.SETUP;
    private GameChips chips; private List<CharadesWords.Word> words; private CharadesGame game; private GameScore score; private String[] names;
    private String more; private int sel, actor, passes; private PhoneTurn turns; private TimeBar bar; private TextView secs; private int[][] who = new int[0][]; private final Random rnd = new Random();
    private boolean behind;   // «على جبيني» with one remote (opened by ForeheadActivity): the word on the TV for all but the guesser
    private CharadesWords.Word pushed; private boolean pushedSkip, pushedFoul;   // what the actor's phone shows now

    @Override protected String id() { return "charades"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected String lookId() { return countId(); }
    @Override protected String countId() { return behind ? "forehead" : id(); }
    @Override protected String gameName() { return behind ? S.tv(GameRegistry.byId("forehead").name) : super.gameName(); }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected String namesKind() { return TEAMS[chips.picked("teams")] == 1 ? null : "teams"; }
    @Override protected int namesCount() { return TEAMS[chips.picked("teams")]; }
    /** two phones where the two teams of the beginning are picked: this round they play together, and what was picked stays as it is (R-1841) */
    private boolean pair;
    private int teams() { return pair ? 1 : TEAMS[chips.picked("teams")]; }

    /** two people who play together, as far as the TV can know */
    private boolean two() { return teams() == 1 && (pair || (onPhones() ? pairIn() : told() == 2)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        behind = getIntent() != null && getIntent().getBooleanExtra("behind", false);
        words = GameData.load(this, "charades", PUBLISHED, STARTER);
        GameData.refresh(this, "charades", PUBLISHED, BYTES_MAX);
        String[] teams = new String[TEAMS.length], secs = new String[CharadesGame.SECONDS.length];
        for (int i = 0; i < teams.length; i++) teams[i] = TEAMS[i] == 1 ? S.t("كلكم سوا") : num(TEAMS[i]);
        for (int i = 0; i < secs.length; i++) secs[i] = S.t("%s ثانية", num(CharadesGame.SECONDS[i]));
        chips = new GameChips().add("mode", S.t("الطريقة"), new String[]{S.t("بدون كلام"), S.t("وصّف")}, 0).add("teams", S.t("الفرق"), teams, 0).add("time", S.t("الوقت"), secs, 1)
            .add("age", S.t("الكلمات"), new String[]{S.t("للجميع"), S.t("للأطفال")}, 0).add("foul", S.t("المخالفات"), new String[]{S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0);
            modeChip(chips);
        remembered(soundChip(chips)); PlayRule.forTwo(chips, told(), TEAMS.length - 1);
        if (behind) {   // opened by «على جبيني» in «ريموت واحد»: its teams, time and kids filter (the two lists have the same values)
            chips.get("teams").picked = Math.max(0, Math.min(TEAMS.length - 1, getIntent().getIntExtra("teams", 0)));
            chips.get("time").picked = Math.max(0, Math.min(CharadesGame.SECONDS.length - 1, getIntent().getIntExtra("time", 1)));
            chips.get("age").picked = getIntent().getIntExtra("kids", 0) == 1 ? 1 : 0;
            chips.get("phones").picked = 0;
        }
        onChips(chips);
        if (behind) new android.os.Handler(android.os.Looper.getMainLooper()).post(getIntent().getBooleanExtra("again", false) ? this::startAgain : this::start);   // the forehead's setup page was the setup: straight to the cover
    }
    /** «مخالفة» belongs to «وصّف» only */
    @Override protected void onChips(GameChips c) { c.setOff("foul", 1, c.picked("mode") == 0); }
    @Override protected void onPause() { super.onPause(); keep(); }
    /** the words this TV played last wait in the next games (the words only, the newest first) */
    private void keep() {
        if (game == null) return;
        List<String> r = game.recent(); Collections.reverse(r);
        GamePrefs.remember(this, id(), r);
    }

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    /** «على جبيني» goes on with the phones on its own screen */
    @Override protected Runnable phonesWay() {
        return !behind ? super.phonesWay() : () -> { startActivity(new android.content.Intent(this, ForeheadActivity.class).putExtra("room", true).putExtra("again", switching())); finish(); };
    }
    /** in the middle of a round it goes with it: the points, whose turn it is, the time and the words that were seen */
    @Override protected boolean openJoin() {
        if (!behind) return super.openJoin();
        HeadRound r = new HeadRound(); r.points = game.score.clone(); r.turn = game.turn; r.each = game.turns; r.got = game.got; r.skipped = game.skips; r.over = game.phase == CharadesGame.Phase.TURN_END; r.left = game.rest(); r.sudden = game.sudden; r.tiedAt = game.tiedAt(); r.words = game.recent();
        List<Integer> t = game.suddenTeams(); r.tied = new int[t.size()]; for (int i = 0; i < r.tied.length; i++) r.tied[i] = t.get(i);
        startActivity(r.into(new android.content.Intent(this, ForeheadActivity.class).putExtra("room", true).putExtra("again", true).putExtra("teams", chips.picked("teams")).putExtra("time", chips.picked("time")).putExtra("kids", chips.picked("age"))));
        finish(); return false;
    }
    private void startAgain() { restart(this::start); }
    private void start() {
        if (words == null) { toast(S.t("قريبًا")); return; }
        pair &= screen == Screen.END;   // «العب من جديد» on the remote: the same two
        if (chips.picked("phones") == 1) {
            if (allHere()) { passes = 0; turns = new PhoneTurn(phones.room); begin(); return; }   // «العب من جديد» with the same people
            closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return;   // the room of the round before is closed: its lobby could not start
        }
        closePhones();   // the switch is off: the remote plays alone, as it always did
        begin();
    }
    /** the lobby's start: the phones that came in are the actors' phones, in turn (two at least, so there is someone else to guess) */
    private void startWithPhones() {
        if (takeSeats(2, GamePhoneRoom.MAX_PLAYERS, null) == null) return;
        passes = 0; turns = new PhoneTurn(phones.room);
        begin();
    }
    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    private void begin() {
        if (onPhones()) pair = TEAMS[chips.picked("teams")] == 2 && pairIn();
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id())); Collections.reverse(recent); HeadRound c = behind ? HeadRound.from(getIntent()) : null; if (c != null) { c.seen(recent); getIntent().removeExtra(HeadRound.KEY); }
        boolean describe = behind || chips.picked("mode") == 1;   // «على جبيني» uses the «وصّف» words
        game = new CharadesGame(new CharadesWords.Deck(words, describe, chips.picked("age") == 1, recent, rnd), describe, teams(),
            CharadesGame.SECONDS[chips.picked("time")], c != null ? c.each : behind ? getIntent().getIntExtra("turns", CharadesGame.DEFAULT_TURNS) : PlayRule.turns(CharadesGame.DEFAULT_TURNS, two()), chips.picked("foul") == 1, System::currentTimeMillis);
        game.behind = behind && !onPhones();
        game.coverNext = !onPhones();   // with one remote a new word waits behind a cover (the TV is where the guessers look); with phones it is on the actor's phone
        score = new GameScore(game.teams); names = together() ? new String[] {S.t("كلكم سوا")} : teamNames(game.teams); more = null; who = cast(game.teams, false);
        if (c != null) { game.carry(c.points, c.turn, c.got, c.skipped, c.left, c.over, c.sudden, c.tied, c.tiedAt); if (c.over) { turnEnded(); redraw(); return; } }
        pass();
    }
    /** no teams: whoever's turn it is acts, all the others guess, and the TV keeps their best result (three people are enough) */
    private boolean together() { return game.teams == 1; }
    private String turnLine() { return together() ? S.t("الدور %s من %s", num(game.turn + 1), num(game.turns)) : S.t("دور %s", names[game.team]); }
    /** the team's actor takes the remote and sees the first word alone; hiding it starts the clock */
    private void pass() {
        if (game.behind) { screen = Screen.BACK; redraw(); return; }   // the guesser turns their back first; OK starts the clock
        screen = Screen.PLAY;
        final CharadesGame g = game; final int turn = g.turn, sudden = g.sudden, team = g.team;
        g.ready();
        if (g.phase == CharadesGame.Phase.END) { end(); return; }
        effect(GameSounds.FLIP, .5f, 0);   // a new turn, a new word
        if (onPhones()) { passes++; toActor(actorSeat()); return; }
        handOver(together() ? S.t("اللي عليه الدور") : names[team], g.word.text(en), S.t("الوقت يبدأ لما تخفي الكلمة"), () -> {
            if (g != game || g.turn != turn || g.sudden != sudden || g.team != team || (g.phase != CharadesGame.Phase.PASS && g.phase != CharadesGame.Phase.PLAY)) return;   // ended from the pause card meanwhile
            g.ready(); g.hide();
        });
    }
    /** the phones act in turn, a team's own ones when the teams share them evenly; one that is not there is passed over (PhoneTurn) */
    private int actorSeat() {
        int n = phones.room.count(), nth = passes - 1, step = n % game.teams == 0 ? game.teams : 1; List<Integer> mine = new ArrayList<>(), all = new ArrayList<>();
        for (int s = 0; s < n; s++) { all.add(s); if (s % step == nth % step) mine.add(s); }
        int s = turns.next(mine, nth / step); if (s < 0) s = turns.next(all, nth); return s < 0 ? host() : s;
    }
    @Override protected int speaker() { return onPhones() && !game.behind && actor >= 0 && actor < phones.room.count() ? actor : -1; }
    /** with phones: the word goes to the actor's phone alone (the turns go round the phones); the clock starts when the actor says they have it */
    private void toActor(int seat) {
        actor = seat;
        phones.room.others(actor, S.p("الدور على"), S.p("شوفوا التلفزيون"));
        phones.room.card(actor, GamePhoneRoom.SECRET, S.p("الكلمة لك وحدك"), game.word.text(en), S.p("الوقت يبدأ لما تضغط شفتها"), null, null, -1); phones.room.lit(actor);
        pushed = null; screen = Screen.ACTOR; redraw();
    }
    private void actorReady() {
        game.resume(); game.ready(); game.hide();   // the clock starts (or goes on); the word never stays on the TV
        screen = Screen.PLAY; pushWord(); redraw();
    }
    /** the actor's phone shows the word in play and the buttons that can be used now */
    private void pushWord() {
        if (game.word == null || game.phase != CharadesGame.Phase.PLAY) return;
        pushed = game.word; pushedSkip = game.canSkip(); pushedFoul = game.canFoul();
        List<Integer> a = new ArrayList<>(); a.add(GamePhoneRoom.ACT_OK); if (pushedSkip) a.add(GamePhoneRoom.ACT_SKIP); if (pushedFoul) a.add(GamePhoneRoom.ACT_FOUL);
        int[] acts = new int[a.size()]; for (int i = 0; i < acts.length; i++) acts[i] = a.get(i);
        phones.room.card(actor, GamePhoneRoom.ACT, game.describe ? S.p("وصّفها بدون ما تقولها") : S.p("مثّلها بدون كلام"), game.word.text(en), "", null, acts, -1); phones.room.lit(actor);
    }
    /** what the actor pressed on the phone, in order; the word that comes next is hidden on the TV at once */
    private void phoneActions() {
        boolean changed = false;
        for (int a : phones.room.take(actor)) {
            if (game.phase != CharadesGame.Phase.PLAY) break;
            if (a == GamePhoneRoom.ACT_OK) { if (game.correct()) { changed = true; play(QuizSound.CHIME); if (game.phase == CharadesGame.Phase.PLAY) game.hide(); } }
            else if (a == GamePhoneRoom.ACT_SKIP) { if (game.skip()) { changed = true; effect(GameSounds.FLIP, .5f, 0); game.hide(); } }
            else if (a == GamePhoneRoom.ACT_FOUL) { if (game.foul()) { changed = true; play(QuizSound.LOW); } }
        }
        if (game.deckReshuffled()) toast(S.t("خلصت الكلمات، نعيدها من جديد"));
        if (game.phase == CharadesGame.Phase.TURN_END) { turnEnded(); redraw(); return; }
        if (changed || pushed != game.word || pushedSkip != game.canSkip() || pushedFoul != game.canFoul()) { pushWord(); redraw(); }
    }
    private void sync() { for (int i = 0; i < game.teams; i++) score.points[i] = game.score[i]; }
    private void end() {
        keep(); sync();
        if (together() && game.turn >= game.turns) more = bestLine("together." + (behind ? 2 : chips.picked("mode")) + "." + game.seconds + "." + chips.picked("age") + (game.turns == CharadesGame.DEFAULT_TURNS ? "" : "." + game.turns), score.points[0], null, true);   // a game that was cut short is not a result
        if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); screen = Screen.END; sel = 0; play(QuizSound.FANFARE); redraw();
    }
    private void turnEnded() { sync(); screen = Screen.TURN_END; if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); }

    @Override protected void onPauseChanged(boolean paused, long now) { if (game != null) { if (paused) game.pause(); else game.resume(); if (!paused && screen == Screen.ACTOR && game.clockRunning()) game.pause(); } }   // the clock waits while the actor reads the word on their phone
    /** the turn ends with what it has, also before its clock has started; on the turn's own result the game ends */
    @Override protected void onEndRound() { if (game == null || !inPlay()) return; if (screen == Screen.TURN_END) { end(); return; } game.dropTurn(); turnEnded(); }

    // the switch keeps the points and the time: the phones are the actors' phones in turn; the actor's phone gets another word; on the remote the word stays hidden and is seen again with ▲
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null || !inPlay() ? null : new int[] {2, GamePhoneRoom.MAX_PLAYERS}; }
    @Override protected void onSwitched(String[] seats) {
        game.coverNext = !onPhones(); passes = 0; if (onPhones()) turns = new PhoneTurn(phones.room);
        if (screen == Screen.TURN_END) { if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); return; }
        game.resume(); if (onPhones()) game.fresh();   // nobody knows whose phone the first one is: it may be a guesser's, so the word that ran is spent, no point and no skip (R-1870)
        if (!game.clockRunning()) { pass(); return; }   // the turn had not begun: from the hand-over
        screen = Screen.PLAY; if (!onPhones()) return;
        if (game.covered()) game.uncover(); game.hide(); game.pause(); passes++; toActor(actorSeat());   // the clock waits until the actor has read the word
    }

    private int seconds() { return (int) ((game.leftMs() + 999) / 1000); }
    @Override protected void onTick(long now) {
        if (screen == Screen.ACTOR && phones != null && phones.room.replied(actor)) { effect(GameSounds.TAP, .4f, 0); actorReady(); return; }
        if (onPhones() && (screen == Screen.ACTOR && turns.gone(actor, now) || screen == Screen.PLAY && phones.room.left(actor)) && game.phase != CharadesGame.Phase.TURN_END) {   // another phone acts; one that only sleeps in the middle of the acting keeps the word, and the remote marks
            int s = actorSeat(); if (s != actor) { game.pause(); game.fresh(); toActor(s); return; }
        }
        if (screen == Screen.PLAY && onPhones() && game.phase == CharadesGame.Phase.PLAY) phoneActions();
        if (screen != Screen.PLAY || game.phase != CharadesGame.Phase.PLAY) return;
        boolean changed = game.tick();
        if (game.phase == CharadesGame.Phase.TURN_END) { turnEnded(); play(QuizSound.CHIME); redraw(); return; }   // the bell: time is up
        if (changed) redraw(); else setTime();
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private long showNow, showFrom; private CharadesGame show; private boolean byPhones() { return showing() || onPhones(); }
    private CharadesWords.Word showWord(String ar) { String t = S.tv(ar); return new CharadesWords.Word("show", t, t, "", 1, true, 3); }
    /** «على جبيني» with one remote is played here but it is that game: its lines, its rules, its screens; and «وصّف» is not «بدون كلام» (R-1609) */
    @Override protected String howtoKey() { return behind ? "forehead" : described() ? HowToScript.DESCRIBE : id(); }
    @Override protected GameHowTo.Content howtoContent() { return behind ? GameHowTo.of(GameRegistry.howto("forehead")) : super.howtoContent(); }
    private boolean described() { return behind || chips != null && chips.picked("mode") == 1; }
    @Override protected int[][] howtoRemote() { return behind ? new int[][] {{3600}, {2200, 700, 2100}, {2300, 2600}} : new int[][] {{2700, 900}, {2200, 700, 2100}, {2300, 2600}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        CharadesGame g = game; Screen on = screen; String m = more; int k = sel; GameScore sc = score; String[] n = names; int[][] w = who; boolean ph = s.way.equals(HowToScript.PHONES); int b = s.beat;
        try {
            more = null; sel = 0; names = teamNames(2); who = cast(2, false); score = new GameScore(2); showNow = 0; List<CharadesWords.Word> two = new ArrayList<>(); two.add(showWord("سمكة")); two.add(showWord("أسد"));
            game = show = new CharadesGame(new CharadesWords.Deck(two, described(), false, new ArrayList<String>(), rnd), described(), 2, 60, 2, false, () -> showNow); game.score[1] = 2; if (behind) { behind(s, v); return; } game.ready(); game.word = two.get(0); boolean next = s.step == 1 && b == 2;
            if (s.step > 0) { game.hide(); showNow = showFrom = 9000 + s.before(false); if (next) { game.correct(); game.hide(); if (ph) game.word = two.get(1); } }
            if (s.step == 0 && !ph && b == 1) game.hide();
            if (s.step == 2) { game.score[0] = game.got = 3; showNow = 90_000; game.tick(); game.word = null; }
            screen = s.step == 0 ? ph ? Screen.ACTOR : Screen.PLAY : s.step == 1 ? Screen.PLAY : b == 0 ? Screen.TURN_END : Screen.END;
            if (next && game.covered()) { game.uncover(); game.hide(); }
            if (!ph) v.remote(s.step == 0 && b == 1 || s.step == 1 && b == 1 ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; screen = on; more = m; sel = k; score = sc; names = n; who = w; }
    }
    /** the guesser's back is to the TV, the word is for the others */
    private void behind(HowToScript s, HowToScene v) {
        game.behind = true; if (s.step > 0) { game.ready(); showNow = showFrom = 9000 + s.before(false); if (s.step == 1 && s.beat == 2) game.correct(); }
        if (s.step == 2) { game.score[0] = game.got = 3; showNow = 90_000; game.tick(); game.word = null; }
        screen = s.step == 0 ? Screen.BACK : s.step == 1 ? Screen.PLAY : s.beat == 0 ? Screen.TURN_END : Screen.END; v.remote(s.step == 1 && s.beat == 1 ? HowToScene.OK : HowToScene.NONE); draw();
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step != 1 || show == null || bar == null) return; CharadesGame g = game; game = show; showNow = showFrom + ms; try { setTime(); } finally { game = g; } }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; secs = null;
        if (screen == Screen.SETUP) { setup(chips, S.t("ابدأ")); return; }
        if (screen == Screen.LOBBY) { drawPhoneLobby(2, 12); return; }
        sync();
        if (screen == Screen.END) { finale(score, names, who, more, sel); return; }
        String turn = turnLine();
        if (screen == Screen.BACK) {
            float[] m = middle(together() ? turn : S.t("اللي يخمّن من %s", names[game.team]), score, names, who, game.team, GamePeople.THINK); float x = m[0], w = m[1]; String go = S.t("جاهزين، ابدأوا الوقت"), say = S.t("الباقين: شوفوا الكلمة ووصّفوها بدون ما تقولونها");
            root.addView(card(S.t("ولّ ظهرك للتلفزيون"), 120, GameLook.CARD, w, 330, 2), at(w, 330, x, 196));
            root.addView(centered(say, fitSize(say, 54, w - 40, 140, 2), GameLook.WHITE, true), at(w, 160, x, 552));
            root.addView(pill(go, fitLine(go, 52, 560), true, true), at(640, 124, x + (w - 640) / 2, 744));
            hints(S.t("اختيار"), S.t("يبدأ الوقت"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        } else if (screen == Screen.ACTOR) {
            float[] m = middle(turn, score, names, who, game.team, GamePeople.THINK); float x = m[0], w = m[1]; String say = S.t("الباقين: غطّوا عيونكم");
            root.addView(card(S.t("الممثل يشوف الكلمة في جواله"), 80, GameLook.CARD, w, 200, 2), at(w, 200, x, 196));
            boolean man = scene.on(); if (man) scene.man(showing() ? who[0][0] : phones.room.look(actor), GamePeople.WINK, 1920 - x - w / 2 - 160, 416, 320, GameScene.BOB);
            root.addView(plate(showing() ? S.t("سارة") : phones.room.name(actor), 72, true, 560), scene.box(560, 120, 1920 - x - w / 2 - 280, man ? 742 : 540));
            root.addView(centered(say, fitLine(say, 48, w), GameLook.LAMP, true), at(w, 74, x, 868));
            hints(S.t("اختيار"), S.t("ابدأ الوقت"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        } else if (screen == Screen.TURN_END) {
            float[] m = middle(game.timeUp ? S.t("خلص الوقت") : S.t("خلص الدور"), score, names, who, game.team, game.got > 0 ? GamePeople.WON : GamePeople.LOST); float x = m[0], w = m[1]; boolean word = game.word != null;
            if (word) root.addView(card(S.t("الكلمة كانت: %s", game.word.text(en)), 90, GameLook.CARD, w, 270, 2), at(w, 270, x, 196));
            TextView got = card(S.t("جبتوا %s", num(game.got)), 150, GameLook.GOLD, w, word ? 330 : 400, 1); root.addView(got, at(w, word ? 330 : 400, x, word ? 500 : 300)); scene.pop(got);
            hints(S.t("اختيار"), S.t("كمّل"));
        } else drawPlay(turn);
    }

    /** the turn: the word (never while a guesser may look: CharadesGame says when), or what the actor does, how many are right and the time */
    private void drawPlay(String turn) {
        if (game.behind && game.wordVisible()) {   // the word for the room; the guesser's back is to the TV
            word(S.t("وصّفوها بدون ما تقولونها"), game.word.text(en), GameLook.GOLD, S.t("اللي يخمّن: ولّ ظهرك للتلفزيون"));
            if (game.canSkip()) hints(S.t("اختيار"), S.t("صح والكلمة اللي بعدها"), "◀", S.t("تخطّي (باقي %s)", num(CharadesGame.SKIPS_MAX - game.skips)));
            else hints(S.t("اختيار"), S.t("صح والكلمة اللي بعدها"));
        } else if (game.wordVisible() && !byPhones()) {
            word(S.t("الكلمة لك وحدك"), game.word.text(en), GameLook.GOLD, S.t("الباقين: غطّوا عيونكم"));
            if (game.canSkip()) hints(S.t("اختيار"), S.t("أخفِ الكلمة"), "◀", S.t("تخطّي"));
            else hints(S.t("اختيار"), S.t("أخفِ الكلمة"));
        } else if (game.covered() && !byPhones()) {   // the next word waits: nothing of it on the TV until the actor asks
            word(S.t("الكلمة الجاية جاهزة"), S.t("الممثل: اضغط اختيار لتشوفها"), GameLook.CARD, S.t("الباقين: غطّوا عيونكم قبل ما يضغط"));
            hints(S.t("اختيار"), S.t("شوف الكلمة"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        } else {
            float[] m = middle(turn, score, names, who, game.team, GamePeople.THINK); float x = m[0], w = m[1], half = (w - 24) / 2;
            root.addView(card(game.describe ? S.t("وصّفها بدون ما تقولها") : S.t("مثّلها بدون كلام"), 84, GameLook.CARD, w, 230, 2), at(w, 230, x, 196));
            time(x, w, 450, x + half + 24, 490, half, 340, 210);
            root.addView(card(S.t("جبتوا %s", num(game.got)), 110, GameLook.GOLD, half, 340, 1), at(half, 340, x, 490));
            List<String> h = new ArrayList<>();
            Collections.addAll(h, S.t("اختيار"), S.t("صح"));
            if (game.canSkip()) Collections.addAll(h, "◀", S.t("تخطّي (باقي %s)", num(CharadesGame.SKIPS_MAX - game.skips)));
            if (!byPhones()) Collections.addAll(h, "▲", S.t("شوف الكلمة"));
            if (game.canFoul()) Collections.addAll(h, "▼", S.t("مخالفة"));
            Collections.addAll(h, S.t("رجوع"), S.t("إيقاف مؤقت"));
            hints(h.toArray(new String[0]));
        }
        setTime();
    }
    /** a word (or the cover in its place) large on a card, who must not look under it, and the time */
    private void word(String line, String words, int fill, String note) {
        float[] m = middle(line, score, names, who, game.team, GamePeople.THINK); float x = m[0], w = m[1];
        root.addView(card(words, 190, fill, w, 350, 2), at(w, 350, x, 196));
        root.addView(centered(note, fitLine(note, 54, w), GameLook.WHITE, true), at(w, 90, x, 598));
        time(x, w, 570, x + (w - 330) / 2, 700, 330, 190, 130);
    }
    /** the bar and the seconds in a tile of their own */
    private void time(float x, float w, float barY, float tx, float ty, float tw, float th, float size) {
        bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, barY), GameLook.soft(GameLook.WORD, 0x66), game.turnMs());
        FrameLayout t = cell(GameLook.soft(GameLook.WORD, 0x80), false, 36); secs = boxed("", size, GameLook.WHITE); t.addView(secs, new FrameLayout.LayoutParams(-1, -1)); root.addView(t, at(tw, th, tx, ty));
    }
    private void setTime() { if (bar == null) return; bar.set(game.leftMs()); int n = seconds(); String v = num(n); if (!v.contentEquals(secs.getText())) { secs.setText(v); secs.setTextColor(n <= 5 ? L.pink : GameLook.WHITE); } }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) {
            if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones();
            return;
        }
        if (screen == Screen.BACK) { if (back) openPause(); else if (ok) { game.ready(); if (game.phase == CharadesGame.Phase.END) end(); else { screen = Screen.PLAY; redraw(); } } return; }
        if (screen == Screen.END) {
            if (back) { finish(); return; }
            int v = keyButtons(sel, 3, ok, dx);
            if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
            if (v == -1) start(); else if (v == -2) { closePhones(); screen = Screen.SETUP; game = null; redraw(); } else finish();
            return;
        }
        if (back) { openPause(); return; }
        if (screen == Screen.ACTOR) { if (ok) actorReady(); return; }
        if (screen == Screen.TURN_END) {
            if (!ok) return;
            int was = game.sudden;
            game.nextTurn();
            if (game.phase == CharadesGame.Phase.END) { end(); return; }
            if (game.sudden > was) toast(S.t("تعادل، كلمة وحدة لكل فريق"));
            pass();
            return;
        }
        boolean left = dx == (rtl ? 1 : -1);   // the arrow that points left on the remote, in both languages
        if (game.behind && game.phase == CharadesGame.Phase.PLAY) {   // the word stays on the TV: OK is «صح» (the next word at once), left is «تخطّي»
            if (ok) { if (!game.correct()) return; play(QuizSound.CHIME); if (game.phase == CharadesGame.Phase.TURN_END) turnEnded(); }
            else if (left) { if (!game.skip()) return; effect(GameSounds.FLIP, .5f, 0); }
            else return;
            redraw(); return;
        }
        if (game.wordVisible()) {
            if (ok) game.hide(); else if (left) { if (game.skip()) effect(GameSounds.FLIP, .5f, 0); } else return;
        } else if (game.covered()) {
            if (ok || dy < 0) { if (game.uncover()) effect(GameSounds.FLIP, .5f, 0); } else return;   // the new word shows only when the actor asks
        } else if (ok) {
            if (!game.correct()) return;
            play(QuizSound.CHIME);
            if (game.phase == CharadesGame.Phase.TURN_END) turnEnded();
        } else if (left) { if (!game.skip()) return; effect(GameSounds.FLIP, .5f, 0); }
        else if (dy < 0) { if (onPhones()) return; game.peek(); }   // the word is on the actor's phone, never again on the TV
        else if (dy > 0) { if (!game.foul()) return; play(QuizSound.LOW); }
        else return;
        if (onPhones() && game.wordVisible()) game.hide();
        if (game.deckReshuffled()) toast(S.t("خلصت الكلمات، نعيدها من جديد"));
        redraw();
    }
}
