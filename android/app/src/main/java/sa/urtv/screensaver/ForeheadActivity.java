package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sa.urtv.screensaver.games.charades.CharadesWords;
import sa.urtv.screensaver.games.forehead.ForeheadGame;

/**
 * «على جبيني» (docs/GAMES-NEW.md): a player holds the phone to the forehead, the others describe the word on it without saying it; tilt down = right, tilt up = skip, two buttons do the same.
 * Two to four teams, or everyone together against the clock; one phone is enough. The TV shows the turn, the clock and the points, never the word. The rules are ForeheadGame (no Android); the
 * words are the «وصّف» words of «بدون كلام». «ريموت واحد» is a mode of «بدون كلام»: the word on the TV, the guesser's back to it.
 */
public class ForeheadActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, READY, COUNT, PLAY, TURN_END, END }
    /** the last: everyone together (CharadesActivity has the same row) */
    private static final int[] TEAMS = {2, 3, 4, 1};
    private Screen screen = Screen.SETUP;
    private List<CharadesWords.Word> words; private ForeheadGame game; private CharadesWords.Deck deck; private int seat; private PhoneTurn turns; private TextView secs; private String more;

    @Override protected String id() { return "forehead"; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }   // every screen of the round: with every phone gone, each one of them offers the remote
    /** two phones where the two teams of the beginning are picked: this round they play together, and what was picked stays as it is (R-1841) */
    private boolean pair;
    private int teams() { return pair && screen != Screen.SETUP ? 1 : TEAMS[chips.picked("teams")]; }
    @Override protected String namesKind() { return teams() == 1 ? null : "teams"; }
    @Override protected int namesCount() { return teams(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        words = GameData.load(this, "charades", CharadesActivity.PUBLISHED, CharadesActivity.STARTER);
        GameData.refresh(this, "charades", CharadesActivity.PUBLISHED, CharadesActivity.BYTES_MAX);
        chips = new GameChips().add("teams", S.t("الفرق"), new String[]{num(2), num(3), num(4), S.t("كلكم سوا")}, 0).add("time", S.t("الوقت"), seconds(ForeheadGame.SECONDS), 1)
            .add("turns", S.t("أدوار كل فريق"), nums(ForeheadGame.TURNS), 1).add("kids", S.t("للأطفال"), onOff(), 0);
        modeChip(chips, 1);
        remembered(soundChip(chips)); PlayRule.forTwo(chips, told(), TEAMS.length - 1);
        carried = HeadRound.from(getIntent()); if (carried != null) getIntent().removeExtra(HeadRound.KEY); if (carried != null) for (String k : new String[] {"teams", "time", "kids"}) GameChips.lend(chips.get(k), Math.max(0, Math.min(chips.get(k).opts.length - 1, getIntent().getIntExtra(k, 0))));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (deck != null) { List<String> r = deck.recent(); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    /** a round that moves between this screen and «بدون كلام» (its points, whose turn it is, its time): until the phones are in, or the remote has it back */
    private HeadRound carried;
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null || !inPlay() ? null : new int[] {1, GamePhoneRoom.MAX_PLAYERS}; }
    @Override protected boolean goingOn() { return carried != null || super.goingOn(); }
    @Override protected void onSwitched(String[] seats) {   // to the remote: the round goes on over there
        carried = new HeadRound(); carried.points = game.score.clone(); carried.turn = game.turn; carried.each = game.turnsEach; carried.got = game.got; carried.skipped = game.skipped; carried.over = game.phase == ForeheadGame.Phase.TURN_END; carried.left = game.rest();
        carried.sudden = game.sudden; carried.tied = game.tied; carried.tiedAt = game.tiedAt; carried.words = deck.recent(); screen = Screen.SETUP; keep(); game = null; toRemote(true);
    }
    /** «ريموت واحد»: «على جبيني» is a mode of «بدون كلام»: the word on the TV, the guesser's back to it */
    private void toRemote(boolean again) {
        android.content.Intent i = new android.content.Intent(this, CharadesActivity.class).putExtra("behind", true).putExtra("again", again).putExtra("teams", pair ? TEAMS.length - 1 : chips.picked("teams")).putExtra("time", chips.picked("time")).putExtra("kids", chips.picked("kids")).putExtra("turns", PlayRule.turns(ForeheadGame.TURNS[chips.picked("turns")], pair || TEAMS[chips.picked("teams")] == 1 && told() == 2));
        if (carried != null) carried.into(i); startActivity(i); finish();
    }
    private void start() {
        if (words == null) { toast(S.t("قريبًا")); return; }
        pair &= screen == Screen.END;
        if (remoteOn(chips)) { toRemote(switching() || carried != null); return; }
        keep(); game = null; if (allHere()) { begin(); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { if (carried != null) toRemote(true); else go(Screen.SETUP); return; }   // no room: the round goes back to the remote as it was
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        if (takeSeats(1, GamePhoneRoom.MAX_PLAYERS, null) != null) begin();   // one phone goes from forehead to forehead
    }
    private void begin() {
        pair = carried == null && TEAMS[chips.picked("teams")] == 2 && pairIn(); int n = teams(); names = n == 1 ? new String[] {S.t("كلكم سوا")} : teamNames(n); who = cast(n, false); more = null;
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id())); Collections.reverse(recent); if (carried != null) carried.seen(recent);
        deck = new CharadesWords.Deck(words, true, chips.picked("kids") == 1, recent, rnd);
        game = new ForeheadGame(n, carried != null ? carried.each : PlayRule.turns(ForeheadGame.TURNS[chips.picked("turns")], n == 1 && pairIn()), ForeheadGame.SECONDS[chips.picked("time")],
            () -> { CharadesWords.Word w = deck.draw(); return w == null ? "" : w.text(en); }, System::currentTimeMillis);
        score = new GameScore(n); turns = new PhoneTurn(phones.room);
        if (carried != null) { HeadRound c = carried; carried = null; game.carry(c.points, c.turn, c.got, c.skipped, c.left, c.over, c.sudden, c.tied, c.tiedAt); if (c.over) { sync(); phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.TURN_END); return; } }
        ready();
    }
    private boolean together() { return game.teams == 1; }
    /** the phones of a team take its turns in turn, one that is not there is passed over (PhoneTurn); a team with no phone in the room uses the first one that is here */
    private int playerSeat() {
        int team = game.team(), n = phones.room.count(); List<Integer> mine = new ArrayList<>(); for (int s = team; s < n; s += game.teams) mine.add(s);
        int s = turns.next(mine, game.round()); return s < 0 ? host() : s;
    }
    private boolean own() { return phones != null && seat % game.teams == game.team() && phones.room.active() > 1; }
    private String turnLine() { return together() ? S.t("الدور %s من %s", num(Math.min(game.turn + 1, game.turns())), num(game.turns())) : S.t("دور %s", names[game.team()]); }
    private String phoneTurn() { return together() ? S.both(() -> turnLine()) : S.p("دور %s", phoneName(names[game.team()])); }
    private void sync() { for (int i = 0; i < game.teams; i++) score.points[i] = game.score[i]; }

    /** every phone but the one on the forehead: whose turn it is, by name when it is that person's own phone */
    private void rest(String s) { if (own()) phones.room.others(seat, S.p("الدور على"), s); else for (int i = 0; i < phones.room.count(); i++) if (i != seat) phones.room.hold(i, s); }
    @Override protected int speaker() { return onPhones() && screen != Screen.END && own() ? seat : -1; }
    private void ready() {
        seat = playerSeat(); String turn = phoneTurn();
        rest(turn);
        phones.room.card(seat, GamePhoneRoom.ACT, turn, S.p("حط الجوال على جبينك واضغط جاهز"), "", null, new int[] {GamePhoneRoom.ACT_READY}, -1); phones.room.lit(seat);
        turned(); go(Screen.READY);
    }
    private void count() {
        game.ready(); rest(S.p("استعدوا، الوقت يبدأ")); phones.room.lit(seat, S.p("دورك"), S.p("ثبّت الجوال على جبينك"));
        go(Screen.COUNT);
    }
    private void sendWord() { if (!game.word.isEmpty()) phones.room.card(seat, GamePhoneRoom.TILT, phoneTurn(), game.word, "", null, new int[] {GamePhoneRoom.ACT_OK, GamePhoneRoom.ACT_SKIP}, -1); }
    private void ended() {
        keep(); sync(); if (together() && game.turn >= game.turns()) more = bestLine("together." + game.turnsEach + "." + game.turnMs / 1000 + "." + chips.picked("kids"), score.points[0], null, true);   // a game that was cut short is not a result
        play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END);
    }

    @Override protected void onPauseChanged(boolean paused, long now) { super.onPauseChanged(paused, now); if (game != null) { if (paused) game.pause(); else game.resume(); } }
    @Override protected void onEndRound() { if (game != null) { game.finish(); ended(); } }

    /** what the phone on the forehead sent: right, or another word */
    private boolean taps() {
        boolean changed = false;
        for (int a : phones.room.take(seat)) {
            if (a == GamePhoneRoom.ACT_OK && game.right()) { changed = true; play(QuizSound.CHIME); }
            else if (a == GamePhoneRoom.ACT_SKIP && game.skip()) changed = true;
        }
        return changed;
    }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return;
        if (screen == Screen.READY) { if (phones.room.replied(seat)) count(); else if (turns.gone(seat, now) && playerSeat() != seat) ready(); return; }
        if (screen != Screen.COUNT && screen != Screen.PLAY) return;
        boolean changed = screen == Screen.PLAY && taps();   // before the clock: the last tilt of a turn counts (R-1607)
        ForeheadGame.Phase was = game.phase; game.tick();
        if (was == ForeheadGame.Phase.COUNT && game.phase == ForeheadGame.Phase.PLAY) { sendWord(); rest(S.p("وصّفوا الكلمة بدون ما تقولوها")); go(Screen.PLAY); return; }
        if (game.phase == ForeheadGame.Phase.TURN_END) { sync(); play(QuizSound.CHIME); phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.TURN_END); return; }
        if (screen != Screen.PLAY) return;
        if (away(seat) && phones.room.active() > 0) { int left = seat; seat = playerSeat(); if (seat != left) { game.fresh(); rest(S.p("وصّفوا الكلمة بدون ما تقولوها")); sendWord(); phones.room.lit(seat); redraw(); } }   // the turn goes on with another phone, and the others are told whose (R-1761)
        if (changed) { sync(); sendWord(); redraw(); } else setTime();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); if (carried != null) toRemote(true); else go(Screen.SETUP); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) { keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return; }
        if (back) { openPause(); return; }
        if (!ok) return;
        if (screen == Screen.READY) count();   // the host can start the count for a player
        else if (screen == Screen.TURN_END) { int was = game.sudden; game.nextTurn(); if (game.sudden > was) toast(S.t("تعادل، كلمة وحدة لكل فريق")); if (game.phase == ForeheadGame.Phase.END) ended(); else ready(); }
    }

    // ---- the screens
    private void setTime() { if (bar == null) return; bar.set(game.leftMs()); int n = (int) ((game.leftMs() + 999) / 1000); String v = num(n); if (!v.contentEquals(secs.getText())) { secs.setText(v); secs.setTextColor(n <= 5 ? L.pink : GameLook.WHITE); } }
    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private long showNow, showFrom; private ForeheadGame show;
    @Override protected int[][] howtoRemote() { return new int[][] {{3600}, {2200, 700, 2100}, {2300, 2600}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        ForeheadGame g = game; Screen on = screen; String m = more; boolean ph = s.way.equals(HowToScript.PHONES); int b = s.beat; Runnable back = aside(0);
        try {
            more = null; names = teamNames(2); who = cast(2, false); score = new GameScore(2); showNow = 0; final String[] w = {S.tv("قهوة"), S.tv("جمل"), S.tv("بحر"), S.tv("قهوة")}; final int[] at = {0};
            game = show = new ForeheadGame(2, 1, 60, () -> w[at[0]++ % 4], () -> showNow); game.score[1] = 2;
            if (s.step > 0 || ph && b == 2) { game.ready(); showNow = 3000; game.tick(); showNow += showFrom = s.step == 0 ? 0 : 1900 + s.before(false); showFrom = showNow; }
            int got = s.step == 2 ? 3 : s.step == 1 && b > 0 ? ph || b == 2 ? 1 : 0 : 0; for (int i = 0; i < got; i++) game.right(); if (s.step == 2) { showNow = 90_000; game.tick(); }
            screen = s.step == 2 ? b == 0 ? Screen.TURN_END : Screen.END : s.step == 0 && !(ph && b == 2) ? Screen.READY : Screen.PLAY; sync();
            if (ph || s.step == 2) draw(); else behind(s.step == 0);
            if (!ph) v.remote(s.step == 1 && b == 1 ? HowToScene.OK : HowToScene.NONE);
        } finally { game = g; screen = on; more = m; back.run(); }
    }
    /** with one remote: the guesser's back is to the TV and the word is on it (CharadesActivity plays it) */
    private void behind(boolean turn) {
        bar = null; float[] m = middle(turn ? S.t("اللي يخمّن من %s", names[0]) : S.t("وصّفوها بدون ما تقولونها"), score, names, who, 0, GamePeople.THINK); float x = m[0], w = m[1]; String low = turn ? S.t("جاهزين، ابدأوا الوقت") : S.t("جبتوا %s", num(game.got));
        root.addView(card(turn ? S.t("ولّ ظهرك للتلفزيون") : game.word, turn ? 120 : 190, turn ? GameLook.CARD : GameLook.GOLD, w, 350, 2), at(w, 350, x, 196));
        if (turn) root.addView(pill(low, fitLine(low, 52, 560), true, true), at(640, 124, x + (w - 640) / 2, 700)); else root.addView(centered(low, 84, GameLook.WHITE, true), at(w, 130, x, 640));
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (show == null || bar == null || secs == null || show.phase != ForeheadGame.Phase.PLAY) return; ForeheadGame g = game; game = show; showNow = showFrom + ms; try { setTime(); } finally { game = g; } }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; secs = null;
        if (screen == Screen.SETUP) { setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return; }
        if (screen == Screen.LOBBY) { drawPhoneLobby(1, GamePhoneRoom.MAX_PLAYERS); return; }
        if (screen == Screen.END) { finale(score, names, who, more, sel); return; }
        sync(); boolean end = screen == Screen.TURN_END, man = scene.on(); float[] m = middle(end ? S.t("خلص الوقت") : turnLine(), score, names, who, game.team(), end ? game.got > 0 ? GamePeople.WON : GamePeople.LOST : GamePeople.THINK); float x = m[0], w = m[1], mid = 1920 - x - w / 2, half = (w - 24) / 2;
        switch (screen) {
            case READY: {
                root.addView(card(S.t("حط الجوال على جبينك واضغط جاهز"), 80, GameLook.CARD, w, 200, 2), at(w, 200, x, 196));
                boolean own = own(); String name = own ? phones.room.name(seat) : S.t("اللي عليه الدور"), say = S.t("الباقين يوصفون الكلمة بدون ما يقولونها");
                if (man) scene.man(own ? phones.room.look(seat) : who[game.team()][0], GamePeople.WINK, mid - 160, 416, 320, GameScene.BOB);
                root.addView(plate(name, 72, true, 640), scene.box(640, 120, mid - 320, man ? 742 : 540));
                root.addView(centered(say, fitLine(say, 48, w), GameLook.LAMP, true), at(w, 74, x, 868));
                hints(S.t("اختيار"), S.t("ابدأ العدّ"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case COUNT:
                root.addView(card(S.t("ثبّتوا الجوال على الجبين"), 120, GameLook.GOLD, w, 330, 2), at(w, 330, x, 280));
                root.addView(centered(S.t("الوقت يبدأ بعد لحظات"), 64, GameLook.WHITE, true), at(w, 110, x, 660));
                hints(S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case PLAY: {
                root.addView(card(S.t("الكلمة على الجوال فقط"), 84, GameLook.CARD, w, 200, 2), at(w, 200, x, 196));
                bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, 420), GameLook.soft(GameLook.WORD, 0x66), game.turnMs);
                android.widget.FrameLayout t = cell(GameLook.soft(GameLook.WORD, 0x80), false, 36); secs = boxed("", 210, GameLook.WHITE); t.addView(secs, new android.widget.FrameLayout.LayoutParams(-1, -1)); root.addView(t, at(half, 330, x + half + 24, 462));
                root.addView(card(S.t("جبتوا %s", num(game.got)), 110, GameLook.GOLD, half, 330, 1), at(half, 330, x, 462));
                String say = game.skipped > 0 ? S.t("تخطّيتوا %s", num(game.skipped)) : S.t("وصّفوا الكلمة بدون ما تقولوها"); root.addView(centered(say, fitLine(say, 52, w), GameLook.LAMP, true), at(w, 84, x, 830));
                setTime(); hints(S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            default: {
                TextView got = card(S.t("جبتوا %s", num(game.got)), 150, GameLook.GOLD, w, 400, 1); root.addView(got, at(w, 400, x, 300)); scene.pop(got);
                hints(S.t("اختيار"), game.sudden == 0 && game.turn + 1 >= game.turns() ? S.t("النتيجة النهائية") : S.t("الدور الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت"));
            }
        }
    }
}
