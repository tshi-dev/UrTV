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
public class QuranReciterActivity extends GameActivity {
    private enum Screen { OFFER, LOAD, SETUP, LOBBY, LISTEN, ANSWER, END, FINISHED }
    private static final int DARK = GameLook.GREEN_DEEP, GO = 20, AGAIN = 21;
    private static final long RETRY_MS = 20_000;

    private Screen screen = Screen.SETUP; private int sel;
    private ReciterStore store; private Map<Integer, String[]> surahs = Collections.emptyMap(); private GameChips chips; private final Random rnd = new Random();
    private ReciterVoice voice;
    // the round: one of the two engines, the sides (teams or people) with their names, characters and points
    private TeamTurns turns; private ReciterGame game; private TeamTurnView view; private GameScore score; private String[] names = new String[0]; private int[][] men = new int[0][]; private boolean people;
    private ReciterGame.Question q; private String lastReciter = "";
    private boolean heard, repeated, replay; private long askMs, heardAt, pausedAt; private int right, total;   // right: of someone alone
    private Runnable waiting; private int need;   // what starts when enough clips have come
    private int seen; private long triedAt; private boolean renewing;
    private Wave wave; private TimeBar bar; private String sent = ""; private int answers = -1; private VerseGate.State drawnState; private boolean drawnAdhan, cut, newBest; private int best;

    @Override protected String id() { return "reciter"; }
    @Override protected boolean inPlay() { return screen == Screen.LISTEN || screen == Screen.ANSWER; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sound = false; confetti = false; calm = true;   // whatever the other games' switch says: nothing sounds here but the verse
        store = ReciterStore.of(this); voice = new ReciterVoice(this); surahs = surahs();
        String[] count = new String[ReciterGame.QUESTIONS.length], each = new String[ReciterGame.EACH.length], secs = new String[ReciterGame.SECONDS.length];
        for (int i = 0; i < count.length; i++) count[i] = num(ReciterGame.QUESTIONS[i]);
        for (int i = 0; i < each.length; i++) each[i] = num(ReciterGame.EACH[i]);
        for (int i = 0; i < secs.length; i++) secs[i] = ReciterGame.SECONDS[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(ReciterGame.SECONDS[i]));
        chips = new GameChips();
        modeChip(chips, 1);
        chips.add("teams", S.t("اللعب"), new String[] {S.t("كل واحد لحاله"), S.t("فريقين")}, 1).add("sides", S.t("اللعب"), new String[] {S.t("لحالي"), S.t("فريقين"), S.t("%s فرق", num(3)), S.t("%s فرق", num(4))}, 1)
            .add("count", S.t("المقاطع"), count, 1).add("each", S.t("لكل فريق"), each, 1).add("level", S.t("المستوى"), new String[] {S.t("سهل"), S.t("صعب")}, 0).add("time", S.t("وقت الجواب"), secs, 1);
        remembered(chips);
        if (store != null) { store.pack.touch(System.currentTimeMillis()); seen = store.version(); screen = !store.pack.accepted() ? Screen.OFFER : store.pack.finished() ? Screen.FINISHED : Screen.SETUP; }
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
    private int remoteSides() { return chips.picked("sides") + 1; }
    @Override protected String setupLine() { return S.t("التلاوات من mp3quran.net"); }
    @Override protected String[] phoneHidden() { return new String[] {"sides"}; }
    private void rows() { boolean ph = byPhones(), team = !ph && remoteSides() > 1; chips.hide("sides", ph); chips.hide("teams", !ph); chips.hide("count", team); chips.hide("each", !team); }
    @Override protected String namesKind() { return byPhones() || remoteSides() == 1 ? null : "teams"; }
    @Override protected int namesCount() { return remoteSides(); }
    @Override protected String phoneGround() { return "felt"; }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    private boolean easy() { return chips.picked("level") == 0; }

    private void start() {
        if (store == null) { toast(S.t("قريبًا")); return; }
        if (byPhones()) {
            int n = ReciterGame.QUESTIONS[chips.picked("count")];
            enough(n, 1, () -> { if (phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY) { beginPhones(phones.room.names().toArray(new String[0])); return; } if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); });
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

    private String side(String team) { return team.startsWith("فريق") || team.toLowerCase(java.util.Locale.ROOT).startsWith("team") ? team : S.t("فريق %s", team); }
    private void sides(int n) {   // the teams of the TV: their names, three characters each
        String[] t = teamNames(n); names = new String[n]; men = new int[n][]; people = false;
        for (int i = 0; i < n; i++) { names[i] = side(t[i]); men[i] = new int[] {GamePeople.seat(i * 3), GamePeople.seat(i * 3 + 1), GamePeople.seat(i * 3 + 2)}; }
    }
    private void beginRemote(int n) {
        sides(n); if (n == 1) { names[0] = S.t("أنت"); men[0] = new int[] {GamePeople.seat(0)}; people = true; }
        int each = n == 1 ? need : Math.max(1, Math.min(ReciterGame.EACH[chips.picked("each")], need / n));
        round(); toTurns(new TeamTurns(n, each, null, 0));
        ask(null);
    }
    private void round() { askMs = ReciterGame.SECONDS[chips.picked("time")] * 1000L; right = 0; sent = ""; newBest = false; lastReciter = ""; score = new GameScore(names.length); }
    private void toTurns(TeamTurns t) { turns = t; game = null; total = t.total(); view = new TeamTurnView(this, names, men, DARK); }
    private void beginPhones(String[] in) {
        boolean team = chips.picked("teams") == 1 && in.length > 1;
        if (team) sides(2); else { names = in; people = true; men = new int[in.length][]; for (int i = 0; i < in.length; i++) men[i] = new int[] {phones.room.look(i)}; }
        round(); toPhones(new ReciterGame(in.length, team ? 2 : 0, Math.min(need, Math.max(1, store.pack.coming(easy()))), null, 0));
        ask(null);
    }
    private void toPhones(ReciterGame g) {
        game = g; turns = null; view = null; total = g.total;
        if (g.teams > 0) for (int s = 0; s < g.sides; s++) { int k = 0; for (int t : g.team) if (t == s) k++; men[s] = new int[k]; k = 0; for (int p = 0; p < g.players; p++) if (g.team[p] == s) men[s][k++] = phones.room.look(p); }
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
    @Override protected String placeFor(int i) { return names.length < 2 ? null : names[i % names.length]; }
    @Override protected void onSwitched(String[] seats) {
        boolean done = screen == Screen.ANSWER; int n = names.length;
        if (seats != null) {
            int left = turns.sides * turns.each - turns.asked - (done ? 1 : 0), more = turns.draw() ? 1 : ReciterGame.eachFrom(Math.max(0, left), n), index = (turns.asked + (done ? 1 : 0)) / n;
            if (left <= 0) { toEnd(); return; }
            if (people) { names = seats; for (int i = 0; i < n; i++) men[i] = new int[] {phones.room.look(i)}; }
            sent = ""; toPhones(new ReciterGame(seats.length, people ? 0 : n, index + more, score.points, index));
        } else {
            int left = game.total - game.index - (done ? 1 : 0); if (left <= 0) { toEnd(); return; }
            toTurns(new TeamTurns(n, Math.max(1, Math.min(ReciterGame.eachFrom(left, n), store.pack.coming(easy()) / n)), score.points, 0));
        }
        ask(done ? null : q);   // the question in hand is asked again, no other
    }

    // ---------------------------------------------------------------- a question

    private boolean alone() { return names.length == 1; }
    private String reciter(String id) { return store.reciters.get(id).name(en); }
    private void ask(ReciterGame.Question again) {
        if (again == null) {
            ReciterClips.Clip c = store.pack.take(easy(), Collections.<String>emptyList(), lastReciter);
            if (c == null) { toEnd(); return; }
            q = ReciterGame.question(c, store.clips, easy(), rnd); lastReciter = c.reciter;
        } else q = again;
        repeated = replay = false; screen = Screen.LISTEN; sel = 0; answers = -1;
        if (turns != null) { turns.ask(q.options.size(), q.right, true); view.sel = 0; }
        else { game.ask(q); cards(); }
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
    private boolean everyoneIn() { int n = 0; for (int p = 0; p < game.players; p++) { if (game.answered(p)) n++; else if (phones.room.connected(p)) return false; } return n > 0; }
    private void reveal() { if (game.reveal()) answered(); }
    /** the answer comes: only now does the clip count as played */
    private void answered() {
        store.pack.played(q.clip, System.currentTimeMillis()); screen = Screen.ANSWER; sel = 0; sent = ""; score.newRound();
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
        if (alone()) { String how = chips.picked("level") + "." + total; newBest = GameBest.keep(this, id(), how, right); best = GameBest.of(this, id(), how); }
        redraw();
    }

    // ---------------------------------------------------------------- the phones

    private boolean onPhones() { return game != null && phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    /** the same card for everyone: their own character, the four names; what was chosen stays lit until the answer */
    private void cards() {
        String[] o = new String[q.options.size()]; int[] a = new int[o.length]; for (int i = 0; i < o.length; i++) { o[i] = reciter(q.options.get(i)); a[i] = i; }
        for (int p = 0; p < game.players; p++) phones.room.card(p, GamePhoneRoom.SAY, S.t("من القارئ؟"), "", game.teams > 0 ? S.t("اختيار أغلب الفريق هو جوابكم") : S.t("الجواب بعد ما تخلص الآية"), o, a, -1, "{" + phonePerson(p, GamePeople.CALM) + ",\"pk\":1}");
        sent = "ask";
    }
    private int momentBy, momentCard;
    /** the answer and the end on the phones: the host's has the button that goes on */
    private void moments() {
        int by = host(); boolean end = screen == Screen.END; String key = screen + ":" + game.index + ":" + by + ":" + repeated + ":" + (replay && !heard); if (key.equals(sent)) return; sent = key;
        for (int p = 0; p < game.players; p++) {
            int s = game.team[p]; String head, words;
            if (end) { head = alone() ? S.t("جاوبت %s من %s", num(right), num(total)) : score.rank(s) == 1 && !score.nobody() ? game.teams > 0 ? S.t("فريقكم الأول") : S.t("أنت الأول") : game.teams > 0 ? S.t("خلصت اللعبة") : S.t("مركزك %s", num(score.rank(s))); words = game.teams > 0 ? S.t("نقاط فريقك: %s", num(score.points[s])) : S.t("نقاطك: %s", num(score.points[s])); }
            else { head = reciter(q.clip.reciter); words = game.sideRight(s) ? game.teams > 0 ? S.t("جواب فريقك صح") : S.t("جوابك صح") : game.sideAnswer(s) < 0 ? S.t("ما فيه جواب") : game.teams > 0 ? S.t("فريقك اختار %s", reciter(q.options.get(game.sideAnswer(s)))) : S.t("أنت اخترت %s", reciter(q.options.get(game.sideAnswer(s)))); }
            String[] o = null; int[] a = null;
            if (p == by && !(replay && !heard)) { if (end) { o = new String[] {S.t("العب مرة أخرى")}; a = new int[] {GO}; } else if (repeated) { o = new String[] {S.t("كمّل")}; a = new int[] {GO}; } else { o = new String[] {S.t("كمّل"), S.t("نعيدها")}; a = new int[] {GO, AGAIN}; } }
            phoneSay(p, head, words, "", o, a, p, GamePeople.CALM);
        }
        momentBy = by; momentCard = phones.room.stateId(by);
    }
    private void fromPhones(long now) {
        if (screen == Screen.LISTEN) {
            for (int p = 0; p < game.players; p++) if (!game.answered(p)) { int r = phones.room.reply(p); if (r >= 0) game.answer(p, r, phones.room.repliedAt(p)); }
            if (heard && everyoneIn()) { reveal(); return; }
            if (game.answers() != answers) { answers = game.answers(); redraw(); }
        } else if (screen == Screen.ANSWER || screen == Screen.END) {
            moments(); int r = phones.room.reply(momentBy, momentCard); if (r < 0) return;
            sent = ""; if (r == AGAIN) again(); else if (screen == Screen.END) start(); else next();
        }
    }

    // ---------------------------------------------------------------- the clock

    @Override protected void onTick(long now) {
        if (store == null) return;
        load(now);
        if (screen == Screen.LISTEN || (screen == Screen.ANSWER && replay && !heard)) {
            if (!heard) {
                if (voice.broken()) { bad(); return; }
                if (voice.state() == VerseGate.State.OVER) { over(now); return; }
                if (voice.state() != drawnState) cut = drawnState == VerseGate.State.PLAYING && voice.state() == VerseGate.State.WAIT;
                if (voice.state() != drawnState || voice.adhan() != drawnAdhan) redraw(); else if (wave != null) wave.at(voice.progress());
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
        if (!store.loading()) renewing = false;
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

    /** the game's green, the woven band over it, quiet stars: the approved picture; the simple look is the green alone */
    private void ground() {
        onGround(GameLook.FELT_DARK); root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {GameLook.GREEN_TOP, GameLook.GREEN_LOW}));
        View stars = scene.weave("stars", 150), band = scene.weave("sadu", 60);
        if (stars != null) { stars.setAlpha(.09f); root.addView(stars, new FrameLayout.LayoutParams(-1, -1)); }
        if (band != null) root.addView(band, at(-1, 60, 0, 0));
    }
    private TextView line(String s, float size, int colour, boolean heavy, float w, float h, float x, float y) { TextView v = centered(s, fitLine(s, size, w), colour, heavy); v.setSingleLine(true); root.addView(v, scene.box(w, h, x, y)); return v; }
    private String round1() { return S.t("المقطع %s من %s", num(Math.min(total, (turns != null ? turns.asked : game.index) + 1)), num(total)); }
    private void badge() {
        if (turns != null && turns.draw()) return;
        String s = round1(); TextView v = centered(s, 40, GameLook.WORD, true); v.setSingleLine(true); v.setBackground(round(GameLook.GOLD, 22)); v.setPadding(px(30), 0, px(30), px(8));
        FrameLayout.LayoutParams p = atEnd(10, 76, 96, 104); p.width = -2; root.addView(v, p);
    }
    /** what everyone should do now, in a few words */
    private String now() {
        boolean wait = voice.state() == VerseGate.State.WAIT;
        if (!heard && voice.needsOk()) return S.t("الصوت عند تطبيق ثاني. اضغط اختيار ونعيدها");
        if (!heard && voice.adhan()) return S.t("الأذان الحين، ونعيد الآية بعده");
        if (!heard && wait && cut) return S.t("نعيد الآية بعد شوي");
        if (turns != null) return turns.locked() ? S.t("الجواب بعد ما تخلص الآية") : turns.marked >= 0 ? S.t("اضغط اختيار مرة ثانية للتأكيد") : heard ? alone() ? S.t("من القارئ؟") : S.t("تشاوروا واختاروا") : S.t("استمعوا للآية");
        return heard ? S.t("جاوب %s من %s", num(game.answers()), num(game.players)) : S.t("استمعوا للآية، واختاروا من جوالاتكم");
    }
    private void waveAt(float w, float h, float x, float y) { wave = new Wave(this); wave.at(heard ? 1 : voice.progress()); root.addView(wave, scene.box(w, h, x, y)); }
    private void timeAt(float x, float y) { if (askMs > 0 && heard && !replay) { bar = new TimeBar(640, 20, scene.box(640, 20, x, y), GameLook.soft(GameLook.WHITE, 0x33), askMs); bar.set(Math.max(0, askMs - (System.currentTimeMillis() - heardAt))); } }

    @Override protected void draw() {
        wave = null; bar = null;
        switch (screen) {
            case OFFER: offer(); break;
            case FINISHED: finished(); break;
            case LOAD: loading(); break;
            case SETUP:
                rows(); setup(chips, S.t("ابدأ"));
                if (store != null && store.pack.accepted() && !store.pack.complete()) { String s = S.t("نزل %s من %s", num(store.pack.count()), num(store.pack.size())); TextView v = text(s, 40, L.ink(0xCC), false); v.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.END); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(v, atEnd(420, 104, 96, 856)); }
                break;
            case LOBBY: drawPhoneLobby(ReciterGame.MIN_PLAYERS, ReciterGame.MAX_PLAYERS); if (chips.picked("teams") == 1) legend(); break;
            case LISTEN: if (turns != null) turnsAsk(); else phonesAsk(); break;
            case ANSWER: if (turns != null) turnsAnswer(); else phonesAnswer(); break;
            default: end();
        }
        drawnState = voice.state(); drawnAdhan = voice.adhan();
    }
    /** the two teams under the tent: who sits in which, from the moment they come in */
    private void legend() {
        String[] t = teamNames(2); int[] in = phones.room.sitting(); float w = scene.on() ? 560 : 475, y = scene.on() ? 954 : 986;
        for (int s = 0; s < 2; s++) {
            StringBuilder b = new StringBuilder(); for (int i = s; i < in.length; i += 2) b.append(b.length() == 0 ? "" : en ? ", " : "، ").append(phones.room.name(in[i]));
            String all = side(t[s]) + (b.length() == 0 ? "" : ": " + b); boolean one = measure(all, 30) <= w - 40; TextView v = centered(all, one ? fitLine(all, 36, w - 40) : 26, GameLook.WORD, true); v.setMaxLines(one ? 1 : 2); v.setEllipsize(android.text.TextUtils.TruncateAt.END); v.setLineSpacing(0, .92f); float h = one ? 72 : 92; v.setBackground(round(s == 0 ? GameLook.GOLD : GameLook.CARD, 20)); v.setPadding(px(16), 0, px(16), px(6));
            root.addView(v, scene.box(w, h, (scene.on() ? 1240 : 1080) - w - s * (w + 20), y - (h - 72)));
        }
    }

    private void turnsAsk() {
        ground(); String[] o = new String[q.options.size()]; for (int i = 0; i < o.length; i++) o[i] = reciter(q.options.get(i));
        String head = alone() ? S.t("من القارئ؟") : turns.draw() ? S.t("تعادل! مقطع زيادة: %s", names[turns.turn]) : TeamTurnView.to(people ? "المقطع لـ %s" : "السؤال لـ %s", names[turns.turn]);
        view.ask(turns, head, o, now(), heard && !repeated ? S.t("نعيدها") : null);
        waveAt(560, 128, 680, 276);
        if (alone()) badge(); else { String r = round1(); if (!turns.draw()) line(r, 36, GameLook.LAMP, false, 500, 56, 710, 208); }
        timeAt(640, 424);
        hintsAt = 96;
        hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), turns.marked >= 0 && turns.marked == view.sel ? S.t("تأكيد") : S.t("اختر"), S.t("رجوع"), S.t("إيقاف"));
    }
    private String where() { String[] s = surahs.get(q.clip.surah); return S.t("سورة %s، الآية %s", s == null ? num(q.clip.surah) : s[en ? 1 : 0], num(q.clip.ayah)); }
    private void turnsAnswer() {
        ground(); int to = turns.after(); boolean ok = turns.wasRight();
        String head = alone() ? ok ? S.t("جوابك صح") : S.t("القارئ هو") : ok ? TeamTurnView.to("صح، نقطة لـ %s", names[turns.turn]) : S.t("ما صابت، القارئ هو");
        view.answer(turns, head, reciter(q.clip.reciter), where(), alone() || to < 0 ? null : TeamTurnView.to("السؤال الجاي لـ %s", names[to]), to < 0 ? S.t("النتيجة") : S.t("كمّل"), repeated ? null : S.t("نعيدها"));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف"));
    }

    private void phonesAsk() {
        ground(); badge();
        line(S.t("من القارئ؟"), 120, GameLook.WHITE, true, 1000, 180, 460, 88); line(now(), 46, GameLook.LAMP, false, 1200, 70, 360, 270);
        if (heard) waveAt(680, 116, 620, 356); else waveAt(800, 170, 560, 366);
        if (heard) { two(S.t("الجواب"), repeated ? null : S.t("نعيدها"), 494); timeAt(640, 634); }
        everyone(680);
        if (heard) hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف")); else hints(S.t("رجوع"), S.t("إيقاف"));
    }
    private void phonesAnswer() {
        ground(); boolean silent = replay && !heard; String who = reciter(q.clip.reciter);
        line(S.t("القارئ"), 54, GameLook.LAMP, false, 800, 80, 560, 92); line(who, 132, GameLook.WHITE, true, 1700, 250, 110, 146); line(where(), 54, GameLook.LAMP, false, 1500, 84, 210, 392);
        if (silent) waveAt(560, 110, 680, 496); else two(S.t("كمّل"), repeated ? null : S.t("نعيدها"), 496);
        everyone(680);
        if (silent) hints(S.t("رجوع"), S.t("إيقاف")); else hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف"));
    }
    private void two(String a, String b, float y) {
        root.addView(pill(a, fitLine(a, 46, 300), sel == 0 || b == null, true), scene.box(380, 112, b == null ? 770 : 970, y));
        if (b != null) root.addView(pill(b, fitLine(b, 46, 300), sel == 1, false), scene.box(380, 112, 570, y));
    }
    /** who plays, at the foot: the two teams on their cards, or everyone with their name; a name turns saffron when its phone has answered, and on the answer when it was right */
    private void everyone(float y) {
        boolean show = screen == Screen.ANSWER;
        if (game.teams > 0) {
            int n = game.sides; float gap = 40, w = (1728 - (n - 1) * gap) / n, h = 276;
            for (int s = 0; s < n; s++) {
                float x = 1824 - w - s * (w + gap); boolean won = show && game.gained[s] > 0; String pts = TeamTurnView.points(this, score.points[s]);
                if (scene.on()) {
                    FrameLayout card = new FrameLayout(this); card.setBackground(round(DARK, 40)); root.addView(card, scene.box(w, h, x, y));
                    int k = men[s].length; float mw = Math.min(150, (w - 40) / Math.max(1, k) - 8); for (int i = 0; i < k; i++) scene.manBehind(men[s][i], GamePeople.CALM, x + w / 2 + (k * (mw + 8)) / 2 - (i + 1) * (mw + 8) + 4, y + 14 + (150 - mw) * .8f, mw, y + h - 88, GameScene.STILL);
                }
                FrameLayout foot = new FrameLayout(this); GradientDrawable g = round(won ? GameLook.GOLD : GameLook.CARD, 0); float r = px(40); boolean f = scene.on(); g.setCornerRadii(new float[] {f ? 0 : r, f ? 0 : r, f ? 0 : r, f ? 0 : r, r, r, r, r}); foot.setBackground(g); float fh = f ? 92 : 170, fy = f ? y + h - 92 : y + 50;
                root.addView(foot, scene.box(w, fh, x, fy)); foot.setContentDescription(names[s] + ": " + pts);
                float pw = Math.min(260, w * .38f); TextView nm = nameIn(names[s], f ? 44 : 60, w - pw - 70, GameLook.WORD); root.addView(nm, scene.box(w - pw - 50, fh, x + pw + 30, fy - 4));
                TextView pt = centered(pts, fitLine(pts, 36, pw - 40), GameLook.WORD, true); pt.setSingleLine(true); pt.setBackground(round(won ? GameLook.CARD : GameLook.GOLD, 18)); pt.setPadding(px(12), 0, px(12), px(6)); root.addView(pt, scene.box(pw, 62, x + 24, fy + (fh - 62) / 2));
            }
            return;
        }
        int n = game.players, rows = n > 5 ? 2 : 1, cols = (n + rows - 1) / rows; float cw = Math.min(400, 1728f / cols), ch = 280f / rows;
        for (int i = 0; i < n; i++) {
            int c = i % cols, r = i / cols, in = Math.min(cols, n - r * cols); float x = 960 + (in / 2f - c - 1) * cw, top = y + r * ch; boolean on = show ? game.gained[i] > 0 : game.answered(i);
            String name = show && game.gained[i] > 0 ? names[i] + " +" + num(game.gained[i]) : names[i];
            if (scene.on() && rows == 1) { float mw = 150; scene.man(men[i][0], GamePeople.CALM, x + (cw - mw) / 2, top, mw, GameScene.STILL); TextView p = plate(name, 40, on, cw - 24); root.addView(p, scene.box(cw - 24, 78, x + 12, top + 176)); }
            else if (scene.on()) { float mw = 96; scene.man(men[i][0], GamePeople.CALM, x + cw - mw - 4, top + 4, mw, GameScene.STILL); TextView p = plate(name, 34, on, cw - mw - 20); root.addView(p, scene.box(cw - mw - 20, 72, x + 8, top + 38)); }
            else { float h = rows == 1 ? 150 : 110; TextView t = tag(clip(name, fitLine(name, 48, cw - 60), cw - 60), fitLine(name, 48, cw - 60), on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x24), on ? GameLook.WORD : GameLook.WHITE, h); root.addView(t, scene.box(cw - 24, h, x + 12, top + 10)); }
        }
    }

    private void end() {
        if (!alone()) {
            ground(); int[] best = score.ranked(); int[] face = new int[names.length]; for (int i = 0; i < face.length; i++) face[i] = men[i].length > 0 ? men[i][0] : GamePeople.seat(i);
            scores(S.t("خلصت اللعبة"), score.nobody() ? S.t("لا فائز هذه المرة") : score.tie() ? S.t("تعادل في المركز الأول") : TeamTurnView.to("الفوز لـ %s", names[best[0]]), score, names, face, false, sel);
        } else {
            ground(); String sub = newBest ? S.t("هذي أفضل نتيجة لك") : S.t("أفضل نتيجة لك: %s من %s", num(best), num(total));
            moment(S.t("عرفت"), S.t("%s من %s", num(right), num(total)), sub, men[0][0], GamePeople.CALM, null);
            String[] l = endLabels(); float bw = scene.on() ? 366 : 560; for (int i = 0; i < l.length; i++) root.addView(pill(l[i], fitLine(l[i], 42, bw - 60), sel == i, i == 0), at(bw, 108, 96 + i * (bw + 16), 838));
        }
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }

    // ---------------------------------------------------------------- the clips: asking first, the progress, a new hundred

    private String mb(long bytes) { return num(Math.max(1, Math.round(bytes / 1e6f))); }
    private void card(String title, String head, String one, String two, String a, String b) {
        ground(); line(title, 110, GameLook.WHITE, true, 1700, 170, 110, 110);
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
        card(hard > 0 ? S.t("خلصت مقاطع السهل") : S.t("سمعتوا المقاطع كلها"), S.t("تبون %s مقطع جديد؟", num(ReciterPack.SIZE)), hard > 0 ? S.t("باقي %s مقطع في المستوى الصعب، من الإعدادات", num(hard)) : S.t("المقاطع القديمة تنحذف، والجديدة تاخذ مكانها"), hard > 0 ? S.t("المقاطع القديمة تنحذف، والجديدة تاخذ مكانها") : S.t("يعني ما تزيد المساحة على التلفزيون"), S.t("نزّل الجديدة"), S.t("احذفها بس"));
    }
    private boolean stopped() { return store.pack.paused() || (!store.loading() && store.last() != null && store.last() != ReciterPack.Stop.STOPPED && store.last() != ReciterPack.Stop.DONE); }
    private void loading() {
        ReciterPack p = store.pack; int n = Math.max(1, p.size()), c = renewing ? 0 : p.count(); boolean room = store.last() == ReciterPack.Stop.NO_ROOM && !store.loading(), net = store.last() == ReciterPack.Stop.NO_NETWORK && !store.loading();
        ground(); line(waiting != null ? S.t("نجهّز المقاطع") : S.t("ننزّل المقاطع"), 110, GameLook.WHITE, true, 1700, 170, 110, 110);
        line(S.t("نزل %s من %s", num(c), num(n)), 76, GameLook.LAMP, true, 1200, 120, 360, 340);
        FrameLayout f = new FrameLayout(this); f.setBackground(round(GameLook.soft(GameLook.WHITE, 0x33), 18)); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); View in = new View(this); in.setBackground(round(GameLook.GOLD, 18)); f.addView(in, new FrameLayout.LayoutParams(px(1200f * c / n), -1, rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT)); root.addView(f, scene.box(1200, 36, 360, 486));
        String s = room ? S.t("المساحة ما تكفي على التلفزيون") : net ? p.finished() ? S.t("ما فيه نت. المقاطع القديمة باقية") : S.t("انقطع النت، ويكمّل من نفس المكان") : p.paused() ? S.t("التنزيل واقف") : waiting != null ? S.t("تبدأ اللعبة أول ما يجهز %s مقطع", num(need)) : S.t("%s من %s ميجا", num(Math.round(p.onDisk() / 1e6f)), mb(p.onDisk() + p.missingBytes()));
        line(s, 46, GameLook.WHITE, false, 1500, 76, 210, 556);
        String a = waiting != null ? S.t("رجوع للإعدادات") : S.t("جهّز اللعبة"), b = stopped() ? S.t("كمّل التنزيل") : S.t("وقّف التنزيل");
        root.addView(pill(a, fitLine(a, 46, 380), sel == 0, true), scene.box(480, 128, 980, 720)); root.addView(pill(b, fitLine(b, 46, 380), sel == 1, false), scene.box(480, 128, 460, 720));
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), waiting != null ? S.t("الإعدادات") : S.t("الألعاب"));
    }

    // ---------------------------------------------------------------- the keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return;
            case OFFER: case FINISHED: {
                if (back) { if (screen == Screen.FINISHED && !store.pack.finished()) { screen = Screen.SETUP; redraw(); } else finish(); return; }
                int v = keyButtons(sel, 2, ok, dx != 0 ? dx : dy);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (screen == Screen.OFFER) { if (v == -2) { finish(); return; } store.pack.accept(System.currentTimeMillis()); triedAt = 0; }
                else if (v == -2) { store.pack.delete(); screen = Screen.OFFER; sel = 0; redraw(); return; }
                else { renewing = true; store.download(true); }
                waiting = null; screen = Screen.LOAD; sel = 0; redraw(); return;
            }
            case LOAD: {
                if (back) { if (waiting == null) { finish(); return; } waiting = null; screen = Screen.SETUP; redraw(); return; }
                int v = keyButtons(sel, 2, ok, dx != 0 ? dx : dy);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -1) { waiting = null; screen = store.pack.finished() && !store.loading() ? Screen.FINISHED : Screen.SETUP; redraw(); return; }
                if (stopped()) { if (store.pack.finished()) { renewing = true; store.download(true); } else { store.pack.accept(System.currentTimeMillis()); triedAt = System.currentTimeMillis(); store.download(false); } } else { store.pack.pause(); }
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
