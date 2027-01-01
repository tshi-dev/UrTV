package sa.urtv.screensaver;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import sa.urtv.screensaver.games.reciter.ReciterClips;
import sa.urtv.screensaver.games.reciter.ReciterGame;
import sa.urtv.screensaver.games.reciter.ReciterPack;
import sa.urtv.screensaver.games.reciter.VerseGate;
import sa.urtv.screensaver.games.remote.TeamTurns;

/**
 * «من القارئ؟» (docs/GAMES-QURAN.md): one WHOLE verse is heard, who is the reciter? Respect comes first: a verse is never cut (OK and a last answer both wait for its end, a pause or an adhan starts it again from
 * its beginning), the game has no sound of its own, no jumps, nothing falling, calm faces only. The verses are fetched by the TV itself from the public files «تلاوة» plays, a hundred at a time, and only after the
 * person said yes (ReciterStore / ReciterPack).
 *
 * Three ways to play, one state: on the phones everyone alone or in two teams (ReciterGame), on one remote teams in turns (TeamTurns, drawn by TeamTurnView), and someone alone with either. `score`, the sides and
 * the question in hand belong to this class, so the pause card's switch goes on with them.
 */
public class QuranReciterActivity extends ChoiceActivity {
    private enum Screen { WAIT, OFFER, LOAD, SETUP, LOBBY, LISTEN, ANSWER, END, FINISHED }
    private static final int DARK = GameLook.GREEN_DEEP, GO = 20, AGAIN = 21;
    private static final long RETRY_MS = 20_000;

    private Screen screen = Screen.WAIT;   // WAIT: the clips' table is being read, or the clips deleted, on a thread
    private ReciterStore store; private Map<Integer, String[]> surahs = Collections.emptyMap(); private GameChips chips; private final Random rnd = new Random();
    private ReciterVoice voice;
    private ReciterGame.Question q; private String lastReciter = "";
    private boolean heard, repeated, replay; private long askMs, heardAt, pausedAt;
    private Runnable waiting; private int need;   // what starts when enough clips have come
    private int seen; private long triedAt; private boolean renewing, wantNew;   // `wantNew`: «نزّل الجديدة» was pressed; until the new hundred has taken the place of the old one, going on is asking for it again
    private boolean asksNew() { return store.pack.finished() || wantNew && store.pack.complete(); }
    private Wave wave; private TimeBar bar; private String sent = ""; private int answers = -1; private VerseGate.State drawnState; private boolean drawnAdhan, drawnAsleep, cut;

    @Override protected String id() { return "reciter"; }
    @Override protected boolean inPlay() { return screen == Screen.LISTEN || screen == Screen.ANSWER; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sound = false; confetti = false; calm = true;   // whatever the other games' switch says: nothing sounds here but the verse
        voice = new ReciterVoice(this); surahs = surahs();
        String[] count = new String[ReciterGame.QUESTIONS.length], each = new String[ReciterGame.EACH.length], secs = new String[ReciterGame.SECONDS.length];
        for (int i = 0; i < count.length; i++) count[i] = num(ReciterGame.QUESTIONS[i]);
        for (int i = 0; i < each.length; i++) each[i] = num(ReciterGame.EACH[i]);
        for (int i = 0; i < secs.length; i++) secs[i] = ReciterGame.SECONDS[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(ReciterGame.SECONDS[i]));
        chips = new GameChips();
        modeChip(chips, 1);
        chips.add("teams", S.t("اللعب"), new String[] {S.t("كل واحد لحاله"), S.t("فريقين")}, 1).add("sides", S.t("اللعب"), new String[] {S.t("لحالي"), S.t("فريقين"), S.t("%s فرق", num(3)), S.t("%s فرق", num(4))}, 1)
            .add("count", S.t("المقاطع"), count, 1).add("each", S.t("لكل فريق"), each, 1).add("level", S.t("المستوى"), new String[] {S.t("سهل"), S.t("صعب")}, 0).add("time", S.t("وقت الجواب"), secs, 1);
        remembered(chips); PlayRule.forTwo(chips, told(), 0);
        new Thread(() -> {   // a megabyte of names and a hundred files: never on the UI thread
            ReciterStore s = ReciterStore.of(getApplicationContext()); if (s != null) s.pack.touch(System.currentTimeMillis());
            runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; store = s; screen = Screen.SETUP; if (s != null) { seen = s.version(); screen = !s.pack.accepted() ? Screen.OFFER : s.pack.finished() ? Screen.FINISHED : Screen.SETUP; } redraw(); });
        }, "reciter-open").start();
    }
    private Map<Integer, String[]> surahs() {
        Map<Integer, String[]> m = new java.util.HashMap<>();
        try (java.io.InputStream in = getAssets().open("quran/surahs.json")) {
            for (Object o : (List<?>) ((Map<?, ?>) MiniJson.parse(new String(Bounded.readAll(in, 200_000), java.nio.charset.StandardCharsets.UTF_8))).get("surahs")) { Map<?, ?> s = (Map<?, ?>) o; m.put(((Number) s.get("n")).intValue(), new String[] {(String) s.get("name"), (String) s.get("en")}); }
        } catch (Exception e) { /* the number is shown then */ }
        return m;
    }
    @Override protected void onResume() { super.onResume(); if (store != null) triedAt = 0; }
    @Override protected void onPause() { super.onPause(); voice.release(); if (store != null) store.pack.rest(); }   // the verse and the download stop with the screen
    @Override protected void onDestroy() { voice.close(); super.onDestroy(); }

    // ---------------------------------------------------------------- the setup

    private boolean byPhones() { return !remoteOn(chips); }
    @Override protected boolean facesOn() { return false; }
    private int remoteSides() { return chips.picked("sides") + 1; }
    @Override protected String setupLine() { return S.t("التلاوات من mp3quran.net"); }
    /** two pairs that take turns, each in one place: how many sides, and how many clips */
    private void rows() { boolean ph = byPhones(), team = !ph && remoteSides() > 1; chips.hide("sides", ph); chips.hide("teams", !ph); chips.hide("count", team); chips.hide("each", !team); }
    @Override protected String namesKind() { return byPhones() || remoteSides() == 1 ? null : "teams"; }
    @Override protected int namesCount() { return remoteSides(); }
    @Override protected boolean homeAlone() { return !byPhones() && remoteSides() == 1; }
    @Override protected String phoneGround() { return "felt"; }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    private boolean easy() { return chips.picked("level") == 0; }

    private void start() {
        if (store == null) { toast(S.t("قريبًا")); return; }
        if (byPhones()) {
            int n = ReciterGame.QUESTIONS[chips.picked("count")];
            enough(n, 1, () -> { if (allHere()) { beginPhones(phones.room.names().toArray(new String[0])); return; } closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); });
            return;
        }
        closePhones(); int s = remoteSides(), n = s == 1 ? ReciterGame.QUESTIONS[chips.picked("count")] : ReciterGame.EACH[chips.picked("each")] * s;
        enough(n, s, () -> beginRemote(s));
    }
    /** runs `go` when the clips of the round are on the TV: now, or on the loading page as soon as they are; fewer left than chosen: with what is left; nothing left: the new hundred is offered */
    private void enough(int clips, int least, Runnable go) {
        ReciterPack p = store.pack;
        if (!p.accepted()) { screen = Screen.OFFER; sel = 0; redraw(); return; }
        need = Math.min(clips, p.coming(easy()));
        if (need < least) { screen = Screen.FINISHED; sel = 0; redraw(); return; }
        if (p.ready(easy()) >= need) { waiting = null; go.run(); return; }
        waiting = go; screen = Screen.LOAD; sel = 0; if (p.paused()) p.accept(System.currentTimeMillis()); triedAt = 0; redraw();
    }

    private void beginRemote(int n) {
        sides(n); if (n == 1) { names[0] = S.t("أنت"); men[0] = new int[] {GamePeople.seat(0)}; people = true; }
        int each = n == 1 ? need : Math.max(1, Math.min(ReciterGame.EACH[chips.picked("each")], need / n));
        round(); toTurns(new TeamTurns(n, each, null, 0), 0);
        ask(null);
    }
    private void round() { askMs = ReciterGame.SECONDS[chips.picked("time")] * 1000L; right = 0; sent = ""; lastReciter = ""; score = new GameScore(names.length); }
    private void beginPhones(String[] in) {
        boolean team = chips.picked("teams") == 1 && in.length > 1 && !pairIn();   // two people are two names, not two teams of one (R-1843)
        if (team) sides(2); else { names = in; people = true; men = new int[in.length][]; for (int i = 0; i < in.length; i++) men[i] = new int[] {phones.room.look(i)}; }
        round(); toPhones(new ReciterGame(in.length, team ? 2 : 0, Math.min(need, Math.max(1, store.pack.coming(easy()))), null, 0));
        ask(null);
    }
    private void startWithPhones() {
        String[] in = takeSeats(ReciterGame.MIN_PLAYERS, ReciterGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) beginPhones(in);
    }

    // ---------------------------------------------------------------- phones or remote, the same round (GameActivity's switch)

    @Override protected int[] goesOnWith(boolean toPhones) {
        if (!inPlay() || score == null) return null;
        if (!toPhones) return new int[] {1, ReciterGame.MAX_PLAYERS};
        return people ? new int[] {names.length, names.length} : new int[] {names.length, ReciterGame.MAX_PLAYERS};
    }
    @Override protected String placeFor(int i) { return names.length < 2 ? null : !people ? names[i % names.length] : i < names.length ? names[i] : null; }
    @Override protected void onSwitched(String[] seats) {
        boolean done = screen == Screen.ANSWER; int n = names.length;
        if (seats != null) {
            int more = turns.forAll(), over = over() + (done ? 1 : 0); boolean[] drawn = turns.drawn();
            if (people) { names = seats; for (int i = 0; i < n; i++) men[i] = new int[] {phones.room.look(i)}; }
            sent = ""; toPhones(new ReciterGame(seats.length, people ? 0 : n, over + more, score.points, over)); game.drawn = drawn;
            if (more == 0) { toEnd(); return; }   // the last answer was on the screen: the phones that came in get the result
        } else {
            int left = game.total - game.index - (done ? 1 : 0); if (left <= 0) { toEnd(); return; }
            toTurns(new TeamTurns(n, Math.max(1, Math.min(ReciterGame.eachFrom(left, n), store.pack.coming(easy()) / n)), score.points, 0), over() + (done ? 1 : 0));
        }
        ask(done ? null : q);   // the question in hand is asked again, no other
    }

    // ---------------------------------------------------------------- a question

    private String reciter(String id) { return showHeard >= 0 ? id : store.reciters.get(id).name(en); }
    private void ask(ReciterGame.Question again) {
        if (again == null) {
            ReciterClips.Clip c = store.pack.take(easy(), Collections.<String>emptyList(), lastReciter);
            if (c == null) { toEnd(); return; }
            q = ReciterGame.question(c, store.clips, easy(), rnd); lastReciter = c.reciter;
        } else q = again;
        repeated = replay = false; screen = Screen.LISTEN; sel = 0; answers = -1;
        if (turns != null) { turns.ask(q.options.size(), q.right, true); view.sel = 0; }
        else { game.ask(q.options.size(), q.right, true); cards(); }
        verse(); redraw();
    }
    /** the verse from its beginning; whatever is pressed, the answer waits for its end */
    private void verse() { heard = false; if (turns != null) turns.hold(); else game.heard(false); voice.play(store.pack.file(q.clip)); }
    /** «نعيدها»: once more for each question, before the answer or after it */
    private void again() {
        if (repeated || !heard) return;
        repeated = true; replay = screen == Screen.ANSWER; if (replay) { heard = false; voice.play(store.pack.file(q.clip)); } else verse();
        sel = 0; if (view != null) view.sel = 0; sent = ""; redraw();
    }
    private void over(long now) {
        heard = true; heardAt = now;
        if (replay) { redraw(); return; }
        if (turns != null) { turns.release(); if (turns.phase == TeamTurns.Phase.ANSWER) { answered(); return; } } else { game.heard(true); if (everyoneIn()) { reveal(); return; } }
        redraw();
    }
    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() { if (onPhones()) for (int p = 0; p < game.players; p++) if (!game.answered(p)) { int r = phones.room.reply(p); if (r >= 0) game.answer(p, r, phones.room.repliedAt(p)); } }
    private void reveal() { read(); if (game.reveal()) answered(); }
    /** the answer comes: only now does the clip count as played */
    private void answered() {
        store.pack.played(q.clip, System.currentTimeMillis()); screen = Screen.ANSWER; sel = 0; sent = ""; score.newRound(); homeCount(q.right);
        if (turns != null) { view.sel = 0; if (turns.wasRight()) { score.add(turns.turn, TeamTurns.POINTS); right++; } }
        else { for (int s = 0; s < game.sides; s++) score.add(s, game.gained[s]); if (game.gained[0] > 0) right++; }
        redraw();
    }
    private void next() {
        if (screen != Screen.ANSWER || (replay && !heard)) return;   // a verse that is heard again ends first
        if (turns != null) { turns.next(); if (turns.phase == TeamTurns.Phase.END) { toEnd(); return; } }
        else { game.next(); if (game.phase == ReciterGame.Phase.END) { toEnd(); return; } }
        ask(null);
    }
    private void toEnd() {
        voice.release(); if (turns != null) turns.finish(); else if (game != null) game.finish();
        screen = Screen.END; sel = 0; sent = "";
        keepBest(String.valueOf(chips.picked("level")));
        redraw();
    }

    // ---------------------------------------------------------------- the phones

    /** the same card for everyone: their own character, the four names; what was chosen stays lit until the answer */
    private void cards() {
        String[] o = new String[q.options.size()]; int[] a = new int[o.length]; for (int i = 0; i < o.length; i++) { o[i] = reciter(q.options.get(i)); a[i] = i; }
        for (int p = 0; p < game.players; p++) phones.room.card(p, GamePhoneRoom.SAY, S.p("من القارئ؟"), "", game.teams > 0 ? S.p("اختيار أغلب الفريق هو جوابكم") : S.p("الجواب بعد ما تخلص الآية"), o, a, -1, "{" + phonePerson(p, GamePeople.CALM) + ",\"pk\":1}");
        sent = "ask";
    }
    private int momentBy, momentCard;
    /** the answer and the end on the phones: the host's has the button that goes on */
    private void moments() {
        int by = host(); boolean end = screen == Screen.END; String key = screen + ":" + game.index + ":" + by + ":" + repeated + ":" + (replay && !heard); if (key.equals(sent)) return; sent = key;
        for (int p = 0; p < game.players; p++) {
            int s = game.team[p]; String head, words;
            if (end) { head = alone() ? S.p("جاوبت %s من %s", num(right), num(total)) : score.rank(s) == 1 && !score.nobody() ? score.tie() ? S.p("تعادل في المركز الأول") : game.teams > 0 ? S.p("فريقكم الأول") : S.p("أنت الأول") : game.teams > 0 ? S.p("خلصت اللعبة") : S.p("مركزك %s", num(score.rank(s))); words = game.teams > 0 ? S.p("نقاط فريقك: %s", num(score.points[s])) : S.p("نقاطك: %s", num(score.points[s])); }
            else { head = reciter(q.clip.reciter); words = game.sideRight(s) ? game.teams > 0 ? S.p("جواب فريقك صح") : S.p("جوابك صح") : game.sideAnswer(s) < 0 ? S.p("ما فيه جواب") : game.teams > 0 ? S.p("فريقك اختار %s", reciter(q.options.get(game.sideAnswer(s)))) : S.p("أنت اخترت %s", reciter(q.options.get(game.sideAnswer(s)))); }
            String[] o = null; int[] a = null;
            if (p == by && !(replay && !heard)) { if (end) { o = new String[] {S.p("العب من جديد")}; a = new int[] {GO}; } else if (repeated) { o = new String[] {S.p("كمّل")}; a = new int[] {GO}; } else { o = new String[] {S.p("كمّل"), S.p("نعيدها")}; a = new int[] {GO, AGAIN}; } }
            phoneSay(p, head, words, "", o, a, p, GamePeople.CALM);
        }
        momentBy = by; momentCard = phones.room.stateId(by);
    }
    private void fromPhones(long now) {
        if (screen == Screen.LISTEN) {
            read();
            if (heard && everyoneIn()) { reveal(); return; }
            if (game.answers() != answers) { answers = game.answers(); redraw(); }
        } else if (screen == Screen.ANSWER || screen == Screen.END) {
            moments(); int r = phones.room.reply(momentBy, momentCard); if (r < 0) return;
            sent = ""; if (r == AGAIN) again(); else if (screen == Screen.END) start(); else next();
        }
    }

    // ---------------------------------------------------------------- the clock

    @Override protected void onTick(long now) {
        if (store == null || screen == Screen.WAIT) return;
        load(now);
        if (screen == Screen.LISTEN || (screen == Screen.ANSWER && replay && !heard)) {
            if (!heard) {
                if (voice.broken()) { bad(); return; }
                if (voice.state() == VerseGate.State.OVER) { over(now); return; }
                if (voice.state() != drawnState) cut = drawnState == VerseGate.State.PLAYING && voice.state() == VerseGate.State.WAIT;
                if (voice.state() != drawnState || voice.adhan() != drawnAdhan || voice.asleep() != drawnAsleep) redraw(); else if (wave != null) wave.at(voice.progress());
            } else if (voice.busy()) heardAt += 100;   // an adhan while they think: their time stands still
            else if (askMs > 0) {
                long left = Math.max(0, askMs - (now - heardAt)); if (bar != null) bar.set(left);
                if (left == 0) { if (turns != null) { turns.timeOver(); if (turns.phase == TeamTurns.Phase.ANSWER) { answered(); return; } } else { reveal(); return; } }
            }
        }
        if (onPhones()) fromPhones(now);
    }
    /** a clip that does not play on this TV: another one takes its place, nobody loses a turn; the same when it is heard again */
    private void bad() { store.pack.broken(q.clip); voice.release(); if (replay) { heard = true; redraw(); } else ask(null); }
    /** the download goes on by itself while the game is open, unless the person stopped it; the pages that show it are drawn again */
    private void load(long now) {
        ReciterPack p = store.pack; ReciterPack.Stop last = store.last();
        if (!store.loading() && !renewing && p.accepted() && !p.paused() && !p.complete() && (last == null || last == ReciterPack.Stop.STOPPED || now - triedAt > RETRY_MS)) { triedAt = now; store.download(false); }
        if (!store.loading()) { renewing = false; if (store.last() == ReciterPack.Stop.DONE) wantNew = false; }   // the new hundred is here: it is not asked for again
        if (waiting != null && screen == Screen.LOAD && p.ready(easy()) >= Math.min(need, p.coming(easy()))) { Runnable go = waiting; waiting = null; go.run(); return; }
        if (seen != store.version()) { seen = store.version(); if (screen == Screen.LOAD || screen == Screen.SETUP) redraw(); }
    }

    @Override protected void onPauseChanged(boolean paused, long now) {
        if (paused) { pausedAt = now; voice.release(); return; }
        if (pausedAt == 0) return; heardAt += now - pausedAt; pausedAt = 0;
        if (inPlay() && !heard && q != null) voice.play(store.pack.file(q.clip));   // from its beginning, never from the middle
    }
    @Override protected void onEndRound() { if (score != null && inPlay()) toEnd(); }

    // ---------------------------------------------------------------- drawing

    @Override protected int dark() { return DARK; }
    private String round1() { return S.t("المقطع %s من %s", num(number()), num(total)); }
    // the moving «طريقة اللعب»: a verse is heard for show (no sound, no word of it on the screen), then the four names of HowToShow
    private float showHeard = -1; private long showFrom;
    @Override protected Runnable keepScreen() { final Screen on = screen; final ReciterGame.Question was = q; final long ms = askMs, at = heardAt; final boolean h = heard, r = repeated, rp = replay, c = cut; final VerseGate.State d = drawnState; final boolean da = drawnAdhan; return () -> { screen = on; q = was; askMs = ms; heardAt = at; heard = h; repeated = r; replay = rp; cut = c; showHeard = -1; drawnState = d; drawnAdhan = da; }; }
    @Override protected void showScreen(int what, int nth, HowToScript s) {
        HowToShow.Ask a = HowToShow.question(id(), nth == 1, S::tv); java.util.List<String> o = java.util.Arrays.asList(a.opts()); q = new ReciterGame.Question(new sa.urtv.screensaver.games.reciter.ReciterClips.Clip(o.get(a.right), true, 112, 1, 0, 1, 1, 0, 1, 1), o);
        screen = what == 0 ? Screen.LISTEN : what == 1 ? Screen.ANSWER : Screen.END; showFrom = s.before(true); heard = s.step > 0; repeated = true; replay = cut = false; askMs = 20_000; heardAt = System.currentTimeMillis() - s.before(false); showHeard = heard ? 1 : showFrom / 4000f;
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step == 0 && wave != null) wave.at(Math.min(1, (showFrom + ms) / 4000f)); else if (s.step == 1 && bar != null) bar.set(Math.max(0, 20_000 - s.before(false) - ms)); }
    private void badge() {
        if (turns != null && turns.draw()) return;
        badge(round1());
    }
    /** what everyone should do now, in a few words */
    private String now() {
        boolean wait = voice.state() == VerseGate.State.WAIT;
        if (!heard && voice.needsOk()) return S.t("الصوت عند تطبيق ثاني. اضغط اختيار ونعيدها");
        if (!heard && voice.asleep()) return S.t("البيت نايم، ونسمّعكم الآية إذا صحي");
        if (!heard && voice.adhan()) return S.t("الأذان الحين، ونعيد الآية بعده");
        if (!heard && wait && cut) return S.t("نعيد الآية بعد شوي");
        if (turns != null) return turns.locked() ? S.t("الجواب بعد ما تخلص الآية") : turns.marked >= 0 ? S.t("اضغط اختيار مرة ثانية للتأكيد") : heard ? alone() ? S.t("من القارئ؟") : S.t("تشاوروا واختاروا") : S.t("استمعوا للآية");
        return heard ? S.t("جاوب %s من %s", num(game.answers()), num(game.players)) : S.t("استمعوا للآية، واختاروا من جوالاتكم");
    }
    private void waveAt(float w, float h, float x, float y) { wave = new Wave(this); wave.at(showHeard >= 0 ? showHeard : heard ? 1 : voice.progress()); root.addView(wave, scene.box(w, h, x, y)); }
    private void timeAt(float x, float y) { if (askMs > 0 && heard && !replay) { bar = new TimeBar(640, 20, scene.box(640, 20, x, y), GameLook.soft(GameLook.WHITE, 0x33), askMs); bar.set(Math.max(0, askMs - (System.currentTimeMillis() - heardAt))); } }

    @Override protected void draw() {
        wave = null; bar = null;
        switch (screen) {
            case WAIT: gameGround(); line(S.t("من القارئ؟"), 110, GameLook.WHITE, true, 1700, 170, 110, 110); line(S.t("لحظة"), 76, GameLook.LAMP, true, 1200, 120, 360, 480); hints(S.t("رجوع"), S.t("الألعاب")); break;
            case OFFER: offer(); break;
            case FINISHED: finished(); break;
            case LOAD: loading(); break;
            case SETUP:
                rows(); setup(chips, S.t("ابدأ"));
                if (store != null && store.pack.accepted() && !store.pack.complete()) { String s = S.t("نزل %s من %s", num(store.pack.count()), num(store.pack.size())); TextView v = text(s, fitLine(s, 36, 520), GameLook.LAMP, false); v.setSingleLine(true); v.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.END); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(v, atEnd(540, 56, howtoContent() != null ? 176 : 96, 174)); }   // R-1774: under the line that names the source, over the rows (they begin at 232): the buttons' line has no place left
                break;
            case LOBBY: drawPhoneLobby(ReciterGame.MIN_PLAYERS, ReciterGame.MAX_PLAYERS); if (chips.picked("teams") == 1 && !PlayRule.pair(phones.room.sitting().length, told())) legend(); break;
            case LISTEN: if (turns != null) turnsAsk(); else phonesAsk(); break;
            case ANSWER: if (turns != null) turnsAnswer(); else phonesAnswer(); break;
            default: endScreen();
        }
        drawnState = voice.state(); drawnAdhan = voice.adhan(); drawnAsleep = voice.asleep();
    }
    private void turnsAsk() {
        gameGround(); String[] o = new String[q.options.size()]; for (int i = 0; i < o.length; i++) o[i] = reciter(q.options.get(i));
        String head = alone() ? S.t("من القارئ؟") : turns.draw() ? S.t("تعادل! مقطع زيادة: %s", names[turns.turn]) : TeamTurnView.to(people ? "المقطع لـ %s" : "السؤال لـ %s", names[turns.turn]);
        view.ask(turns, head, o, now(), heard && !repeated ? S.t("نعيدها") : null);
        waveAt(560, 128, 680, 276);
        if (alone()) badge(); else { String r = round1(); if (!turns.draw()) line(r, 36, GameLook.LAMP, false, 500, 56, 710, 208); }
        timeAt(640, 424);
        hintsAt = 96;
        hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), turns.marked >= 0 && turns.marked == view.sel ? S.t("تأكيد") : S.t("اختر"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private String where() { String[] s = surahs.get(q.clip.surah); return S.t("سورة %s، الآية %s", s == null ? num(q.clip.surah) : s[en ? 1 : 0], num(q.clip.ayah)); }
    private void turnsAnswer() {
        gameGround(); int to = turns.after(); boolean ok = turns.wasRight();
        String head = alone() ? ok ? S.t("جوابك صح") : S.t("القارئ هو") : ok ? TeamTurnView.to("صح، نقطة لـ %s", names[turns.turn]) : S.t("ما صابت، القارئ هو");
        view.answer(turns, head, reciter(q.clip.reciter), where(), alone() || to < 0 ? null : TeamTurnView.to("السؤال الجاي لـ %s", names[to]), to < 0 ? S.t("النتيجة") : S.t("كمّل"), repeated ? null : S.t("نعيدها"));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    private void phonesAsk() {
        gameGround(); badge();
        line(S.t("من القارئ؟"), 120, GameLook.WHITE, true, 1000, 180, 460, 88); line(now(), 46, GameLook.LAMP, false, 1200, 70, 360, 270);
        if (heard) waveAt(680, 116, 620, 356); else waveAt(800, 170, 560, 366);
        if (heard) { two(S.t("الجواب"), repeated ? null : S.t("نعيدها"), 494); timeAt(640, 634); }
        everyone(680, screen == Screen.ANSWER);
        if (heard) hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت")); else hints(S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void phonesAnswer() {
        gameGround(); boolean silent = replay && !heard; String who = reciter(q.clip.reciter);
        line(S.t("القارئ"), 54, GameLook.LAMP, false, 800, 80, 560, 92); line(who, 132, GameLook.WHITE, true, 1700, 250, 110, 146); line(where(), 54, GameLook.LAMP, false, 1500, 84, 210, 392);
        if (silent) waveAt(560, 110, 680, 496); else two(S.t("كمّل"), repeated ? null : S.t("نعيدها"), 496);
        everyone(680, screen == Screen.ANSWER);
        if (silent) hints(S.t("رجوع"), S.t("إيقاف مؤقت")); else hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    // ---------------------------------------------------------------- the clips: asking first, the progress, a new hundred

    private String mb(long bytes) { return num(Math.max(1, Math.round(bytes / 1e6f))); }
    private void card(String title, String head, String one, String two, String a, String b) {
        gameGround(); line(title, 110, GameLook.WHITE, true, 1700, 170, 110, 110);
        View c = new View(this); c.setBackground(round(GameLook.CARD, 48)); root.addView(c, scene.box(1360, 560, 280, 330));
        line(head, 70, GameLook.WORD, true, 1240, 116, 340, 356); line(one, 42, GameLook.WORD, false, 1260, 70, 330, 486); if (two != null) line(two, 42, GameLook.WORD, false, 1260, 70, 330, 556);
        String[] l = b == null ? new String[] {a} : new String[] {a, b};
        for (int i = 0; i < l.length; i++) { TextView v = onCard(l[i], sel == i, i == 0); root.addView(v, scene.box(500, 130, b == null ? 710 : i == 0 ? 980 : 440, 700)); }
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("الألعاب"));
    }
    /** a button on the paper card: its ring is ink there, white would not show */
    private TextView onCard(String s, boolean focus, boolean lead) {
        TextView v = centered(s, fitLine(s, 48, 420), GameLook.WORD, true); v.setSingleLine(true); GradientDrawable in = round(lead ? GameLook.GOLD : GameLook.STONE, 26);
        if (focus) { android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {round(GameLook.WORD, 38), round(GameLook.CARD, 32), in}); d.setLayerInset(1, px(7), px(7), px(7), px(7)); d.setLayerInset(2, px(15), px(15), px(15), px(15)); v.setBackground(d); }
        else v.setBackground(new android.graphics.drawable.InsetDrawable(in, px(15)));
        return v;
    }
    private void offer() {
        String size = mb(store.pack.offerBytes()); int n = store.pack.offerCount();   // the first of the two chooses the hundred
        card(S.t("من القارئ؟"), S.t("نزّل مقاطع اللعبة"), S.t("%s مقطع، حوالي %s ميجا. ما ينزل شي إلا إذا وافقت", num(n), size), S.t("إذا لعبتوها كلها، تنحذف وتنزل %s جديدة مكانها", num(ReciterPack.SIZE)), S.t("نزّل"), S.t("لا، شكرًا"));
        line(S.t("التلاوات من mp3quran.net"), 32, GameLook.WHITE, false, 1200, 52, 360, 906);
    }
    private void finished() {
        int hard = easy() && !store.pack.finished() ? store.pack.coming(false) : 0;
        card(hard > 0 ? S.t("خلصت مقاطع السهل") : S.t("سمعتوا المقاطع كلها"), S.t("تبون %s مقطع جديد؟", num(ReciterPack.SIZE)), hard > 0 ? (hard > 2 && hard < 11 ? S.t("باقي %s مقاطع في المستوى الصعب، من الإعدادات", num(hard)) : S.t("باقي %s مقطع في المستوى الصعب، من الإعدادات", num(hard))) : S.t("المقاطع القديمة تنحذف، والجديدة تاخذ مكانها"), hard > 0 ? S.t("المقاطع القديمة تنحذف، والجديدة تاخذ مكانها") : S.t("يعني ما تزيد المساحة على التلفزيون"), S.t("نزّل الجديدة"), S.t("احذفها بس"));
    }
    /** a hundred files go on a thread; until then nothing asks the pack (it is locked), and the offer comes with its focus on the first button */
    private void deleteClips() {
        screen = Screen.WAIT; sel = 0; redraw(); ReciterPack p = store.pack;
        new Thread(() -> { p.delete(); runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; screen = Screen.OFFER; sel = 0; redraw(); }); }, "reciter-delete").start();
    }
    private boolean stopped() { return store.pack.paused() || (!store.loading() && store.last() != null && store.last() != ReciterPack.Stop.STOPPED && store.last() != ReciterPack.Stop.DONE); }
    /** all the clips are here and nothing else is wanted: nothing is left to stop or to go on with */
    private boolean done() { return store.pack.complete() && !store.loading() && !renewing && !asksNew() && waiting == null; }
    private void loading() {
        ReciterPack p = store.pack; int n = Math.max(1, p.size()), c = renewing ? 0 : p.count(); boolean room = store.last() == ReciterPack.Stop.NO_ROOM && !store.loading(), net = store.last() == ReciterPack.Stop.NO_NETWORK && !store.loading();
        gameGround(); boolean done = done(); line(done ? S.t("من القارئ؟") : waiting != null ? S.t("نجهّز المقاطع") : S.t("ننزّل المقاطع"), 110, GameLook.WHITE, true, 1700, 170, 110, 110);
        line(S.t("نزل %s من %s", num(c), num(n)), 76, GameLook.LAMP, true, 1200, 120, 360, 340);
        FrameLayout f = new FrameLayout(this); f.setBackground(round(GameLook.soft(GameLook.WHITE, 0x33), 18)); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); View in = new View(this); in.setBackground(round(GameLook.GOLD, 18)); f.addView(in, new FrameLayout.LayoutParams(px(1200f * c / n), -1, rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT)); root.addView(f, scene.box(1200, 36, 360, 486));
        String s = room ? S.t("المساحة ما تكفي على التلفزيون") : net ? asksNew() ? S.t("ما فيه نت. المقاطع القديمة باقية") : S.t("انقطع النت، وإذا رجع نمشي من نفس المكان") : !done && p.paused() ? S.t("التنزيل واقف") : waiting != null ? (need > 2 && need < 11 ? S.t("تبدأ اللعبة أول ما تجهز %s مقاطع", num(need)) : S.t("تبدأ اللعبة أول ما يجهز %s مقطع", num(need))) : S.t("%s من %s ميجا", num(Math.round(p.onDisk() / 1e6f)), mb(p.onDisk() + p.missingBytes()));
        line(s, 46, GameLook.WHITE, false, 1500, 76, 210, 556);
        String a = waiting != null ? S.t("رجوع للإعدادات") : S.t("جهّز اللعبة"), b = stopped() ? S.t("نزّل الباقي") : S.t("وقّف التنزيل");
        root.addView(pill(a, fitLine(a, 46, 380), done || sel == 0, true), scene.box(480, 128, done ? 720 : 980, 720)); if (!done) root.addView(pill(b, fitLine(b, 46, 380), sel == 1, false), scene.box(480, 128, 460, 720));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), waiting != null ? S.t("الإعدادات") : S.t("الألعاب"));
    }

    // ---------------------------------------------------------------- the keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case WAIT: if (back) finish(); return;
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return;
            case OFFER: case FINISHED: {
                if (back) { if (screen == Screen.FINISHED && !store.pack.finished()) { screen = Screen.SETUP; redraw(); } else finish(); return; }
                int v = keyButtons(sel, 2, ok, dx != 0 ? dx : dy);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (screen == Screen.OFFER) { if (v == -2) { finish(); return; } store.pack.accept(System.currentTimeMillis()); triedAt = 0; }
                else if (v == -2) { deleteClips(); return; }
                else { renewing = wantNew = true; store.download(true); }
                waiting = null; screen = Screen.LOAD; sel = 0; redraw(); return;
            }
            case LOAD: {
                if (back) { if (waiting == null) { finish(); return; } waiting = null; screen = Screen.SETUP; redraw(); return; }
                if (done()) sel = 0;
                int v = keyButtons(sel, done() ? 1 : 2, ok, dx != 0 ? dx : dy);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -1) { waiting = null; wantNew = false; screen = store.pack.finished() && !store.loading() ? Screen.FINISHED : Screen.SETUP; redraw(); return; }
                if (stopped()) { if (asksNew()) { renewing = true; store.download(true); } else { store.pack.accept(System.currentTimeMillis()); triedAt = System.currentTimeMillis(); store.download(false); } } else { store.pack.pause(); }
                redraw(); return;
            }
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
        if (ok && voice.needsOk()) { voice.ok(); redraw(); return; }
        if (turns != null) {
            int r = screen == Screen.LISTEN ? view.keyAsk(turns, q.options.size(), heard && !repeated, ok, dx, dy) : replay && !heard ? TeamTurnView.NONE : view.keyAnswer(!repeated, ok, dx, dy);
            if (r == TeamTurnView.EXTRA) again(); else if (r == TeamTurnView.NEXT) next(); else if (r == TeamTurnView.CONFIRMED && turns.phase == TeamTurns.Phase.ANSWER) answered(); else if (r != TeamTurnView.NONE) redraw();
            return;
        }
        if (!heard) return;   // the verse plays to its end, whatever is pressed
        int v = keyButtons(sel, repeated ? 1 : 2, ok, dx != 0 ? dx : dy);
        if (v >= 0) { if (v != sel) { sel = v; redraw(); } }
        else if (v == -2) again(); else if (screen == Screen.LISTEN) reveal(); else next();
    }

    /** the verse being heard: 25 still bars, saffron as far as it went; they do not dance to the recitation */
    private final class Wave extends View {
        private final int[] tall = {34, 60, 92, 56, 120, 150, 96, 70, 130, 172, 140, 88, 60, 110, 160, 124, 76, 48, 96, 140, 104, 62, 84, 50, 30}; private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private int on = -1;
        Wave(android.content.Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void at(float k) { int n = Math.round(k * tall.length); if (n != on) { on = n; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), step = w / tall.length, b = step * .54f;
            for (int i = 0; i < tall.length; i++) { float x = (rtl ? tall.length - 1 - i : i) * step + (step - b) / 2, t = h * tall[i] / 172f; paint.setColor(i < on ? GameLook.GOLD : GameLook.soft(GameLook.GOLD, 0x59)); c.drawRoundRect(x, (h - t) / 2, x + b, (h + t) / 2, b / 2, b / 2, paint); }
        }
    }
}
