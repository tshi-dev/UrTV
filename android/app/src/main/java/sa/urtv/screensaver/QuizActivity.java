package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * «الأسرع», the TV side (docs/QUIZ.md, docs/GAMES-LOOK.md). With phones: the room, the question everyone answers, the answer with who was fastest and who chose what, the points, the first
 * three. The rules live in QuizRoom, the game-only server in QuizServer. With one remote (QuizTeams): the question belongs to one team, in turns, and one person alone plays for their own best
 * result. The frame (the setup page, the pause card, the switch between the two ways, the simple look, the held screen) is GameActivity's; this class draws the screens and reads the remote.
 */
public class QuizActivity extends GameActivity {
    /** the colours the shared views (check mark, confetti, ink letters) read: the day paper until applyLook gives the night look (GameLook, one place) */
    static int PAPER = 0xFFEFE8DA, DEEP = 0xFF0E5A45, SAFF = 0xFFF2A93B, INK = 0xFF16140F, TILE = 0xFFFBF8F1, OKB = 0xFF17A673, PINK = 0xFFE4572E, TICKOFF = 0xFF0A4A39, ONDEEP = 0xFFFFFFFF;
    static int[] PLAYER = {0xFF5AA9F0, 0xFFF2705A, 0xFF7BD88F, 0xFFC28BFF, 0xFFFFD15C, 0xFF4FD1C5, 0xFFFFB86B, 0xFF8FD6FF};
    static void applyLook(GameLook l) {
        PAPER = l.paper; DEEP = l.deep; SAFF = l.saff; INK = l.ink; TILE = l.tile; OKB = l.ok; PINK = l.pink; TICKOFF = l.tickOff; ONDEEP = l.onDeep;
        PLAYER = java.util.Arrays.copyOf(l.sides, 8);   // the quiz's eight player colours: the first eight of the ten
    }
    /** one string: the game's working name (the owner has not confirmed it) */
    static final String NAME = S.n("الأسرع");
    static final int INTRO_MS = 1600, REVEAL_VIEW_MS = 4000, BOARD_ROWS = 8;

    /** with phones up to LIST; the last three with the remote */
    enum Screen { SETUP, LOBBY, INTRO, QUESTION, REVEAL, BOARD, END, LIST, TASK, RESULT }

    private List<QuizPick.Item> bank = new ArrayList<>(); private GameChips chips;
    private final HomesScreen homes = new HomesScreen(this);
    private Screen screen = Screen.SETUP; private int sel;
    // the choices
    private String cat; private int level, countIdx; private boolean kids;
    // the game on the phones
    private QuizRoom room; private QuizServer server; private String url = "", code = ""; private long introAt;
    private int shownVersion = -1, shownIndex = -2; private QuizRoom.Phase shownPhase;
    private TimeBar bar; private TextView secs; private int shownSecs = -1; private final List<View[]> strip = new ArrayList<>(); private final List<QuizRoom.Player> stripOf = new ArrayList<>();
    // the game with one remote
    private GameTurns turns; private String more;
    /**
     * A round goes on when it moves between the phones and the remote (docs/games/PLAY-MODES.md), as in AskActivity: `remembered` are its questions in the order they are asked, the ones still to come among them;
     * `before`: those that were over when the remote took it; `planned`: how many the round has; `had`: how many each side had to itself on the remote. `raw`, `who`: the sides' names and characters, `team`: they are teams.
     * `big`: it began on the phones and counts in hundreds, so a right answer with the remote is worth WORTH.
     */
    private int before, planned; private int[] had = new int[0]; private String[] raw = new String[0]; private int[][] who = new int[0][]; private boolean team, big;
    private static final int WORTH = 500;

    @Override protected String id() { return "quiz"; }
    @Override protected int countPhones() { return room == null ? 0 : room.players().size(); }
    @Override protected boolean inPlay() { return screen == Screen.QUESTION || screen == Screen.REVEAL || screen == Screen.BOARD || screen == Screen.TASK; }
    @Override protected String namesKind() { return GameTurns.namesKind(chips); }
    @Override protected int namesCount() { return GameTurns.sides(chips); }
    @Override protected boolean homeAlone() { return chips != null && chips.picked("who") == 0; }
    @Override protected Map<String, String> homeRoom() { return room == null || room.phase == QuizRoom.Phase.LOBBY || turns != null ? new java.util.HashMap<>() : room.homeNames(); }
    /** the answers of the question on the screen are counted once for the people of the home, also when the round was paused over it */
    private boolean toCount;
    private void count() { if (!toCount) return; toCount = false; QuizRoom.Q q = room.current(); if (q != null) for (QuizRoom.Player p : room.players()) if (p.lastOk != null && !p.waiting && (!p.left || p.out)) homeAnswerOf(p.home, "c:" + q.about, p.lastOk); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!GamePrefs.soundChosen(this)) sound = QuizBank.sound(this);   // this game had a switch of its own before it shared the games' one: read until the shared one is used
        final List<QuizPick.Item> base = QuizBank.load(this);
        bank = QuizPick.forLang(base, S.en());   // an English room plays only the items whose English text is really English
        QuizBank.withExtras(this, base, merged -> {   // the packs of questions come from a thread (they are parsed slowly), then the screen has them
            if (isFinishing() || isDestroyed() || root == null) return;
            bank = QuizPick.forLang(merged, S.en());
            if (screen == Screen.SETUP) { offers(); redraw(); }
        });
        QuizBank.refresh(this);
        useMeta();   // games/meta.json: the chips' names and groups from the data (the built-in lists are the offline default)
        cat = QuizBank.category(this); level = QuizBank.level(this); countIdx = QuizBank.count(this); kids = getIntent().getBooleanExtra(PlayRule.LITTLE, getIntent().hasExtra(PlayRule.PEOPLE) ? false : QuizBank.kids(this));   // «وش نلعب؟» has asked it
        String[] times = new String[TIMES.length];
        for (int i = 0; i < times.length; i++) times[i] = TIMES[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(TIMES[i]));
        chips = new GameChips(); GameTurns.rows(this, chips);
        chips.add("cat", S.t("الفئة"), catLabels(), catIndex()).add("level", S.t("المستوى"), levelLabels(), level).add("count", S.t("الأسئلة"), new String[] {num(5), num(10), num(15)}, countIdx)
            .add("time", S.t("الوقت"), times, 1).add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, kids ? 1 : 0);
        modeChip(chips, 1);
        remembered(soundChip(chips));
        chips.get("cat").picked = catIndex(); chips.get("level").picked = level; chips.get("count").picked = countIdx; chips.get("kids").picked = kids ? 1 : 0; chips.get("kids").kept = getIntent().hasExtra(PlayRule.PEOPLE) ? QuizBank.kids(this) ? 1 : 0 : -1;   // the questions' choices are kept with the bank (QuizBank), the category by its key
        offers();
    }
    @Override protected void onResume() { super.onResume(); if (screen == Screen.SETUP) homes.resume(chips); }
    @Override protected GameHowTo.Content howtoContent() { return homes.active() ? null : super.howtoContent(); }
    @Override protected void onDestroy() { closeRoom(); super.onDestroy(); }
    @Override protected void onPause() { homes.pause(); super.onPause(); asked(); }   // the screen may not come back

    // ---------------------------------------------------------------- the choices

    private static final int[] TIMES = {20, 30, 60, 0};
    /** the chips' words (QuizPick has no Android in it, so they are marked here for the English table) */
    private static final String[] CHIP_WORDS = {S.n("مزيج"), S.n("جغرافيا"), S.n("علوم"), S.n("إسلامية"), S.n("رياضيات ومنطق"), S.n("حيوانات"), S.n("السعودية والخليج"), S.n("سهل"), S.n("متوسط"), S.n("صعب"), S.n("متنوع")};
    private int levelValue() { return QuizPick.LEVEL_VALUE[level]; }
    private int wanted() { return QuizPick.COUNTS[countIdx]; }
    private boolean catOffered(String key) { return QuizPick.offered(bank, key, levelValue(), kids, wanted()); }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected String[] phoneHidden() { return new String[] {"who", "sides", "time"}; }
    @Override protected void onRows(GameChips c) { c.hide("sides", c.picked("who") == 0, S.t("لاعب واحد")); }
    @Override protected String phoneWhy(String key) { return key.equals("who") ? S.t("كل واحد بجواله") : key.equals("time") ? S.t("%s ثانية لكل سؤال", num(QuizRoom.QUESTION_MS / 1000)) : super.phoneWhy(key); }
    /** what can be offered now: a category with enough questions for the level, and at most four teams */
    private void offers() {
        for (int i = 0; i < cats.length; i++) chips.setOff("cat", i, !catOffered(cats[i][0]));
        cat = cats[chips.picked("cat")][0];
        GameTurns.offers(chips);
    }
    @Override protected void onChips(GameChips c) {
        cat = cats[c.picked("cat")][0]; level = c.picked("level"); countIdx = c.picked("count"); kids = c.picked("kids") == 1; offers();
        QuizBank.save(this, cat, level, countIdx, c.kept("kids") == 1, sound);   // what «وش نلعب؟» was told is for this time only
    }

    /** the category chips: «مزيج» and the built-in ones, or, when games/meta.json is on the TV, the groups and categories it names (the data's names in UrTV's language) */
    private String[][] cats = QuizPick.CATEGORIES;
    private void useMeta() {
        GamesMeta meta = GameData.load(this, "meta", GamesMeta::parse, GamesMeta::parse);
        GameData.refresh(this, "meta", GamesMeta::parse, GamesMeta.BYTES_MAX);
        if (meta == null) return;
        List<String[]> v = new ArrayList<>();
        v.add(QuizPick.CATEGORIES[0]);
        for (GamesMeta.Chip c : meta.quizChips()) v.add(new String[] {c.key, c.ar, c.en});
        cats = v.toArray(new String[0][]);
        QuizPick.GROUPS = meta.quizGroups();
    }
    private String[] catLabels() { String[] v = new String[cats.length]; for (int i = 0; i < v.length; i++) v[i] = cats[i].length > 2 ? (en ? cats[i][2] : cats[i][1]) : S.tv(cats[i][1]); return v; }
    private String[] levelLabels() { String[] v = new String[QuizPick.LEVELS.length]; for (int i = 0; i < v.length; i++) v[i] = S.tv(QuizPick.LEVELS[i]); return v; }
    private int catIndex() { for (int i = 0; i < cats.length; i++) if (cats[i][0].equals(cat)) return i; return 0; }


    // ---------------------------------------------------------------- starting, and the switch between the phones and the remote

    @Override protected String[] effects() { return new String[] {GameSounds.FLIP}; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; start(); }; }
    @Override protected boolean onPhonesNow() { return room != null; }
    /** the round of the phones as it was when they left: its people with their points, for the remote */
    private QuizRoom last; private List<QuizRoom.Player> lastPlayers = new ArrayList<>(); private int lastOver;
    @Override protected void leaveRoom() {
        if (turns != null) { closeRoom(); QuizBank.playing = true; return; }   // the room over a round of the remote: that round is still there
        if (room != null) { last = room; lastPlayers = room.players(); lastOver = room.leave(); }
        closeRoom();
    }
    @Override protected int[] goesOnWith(boolean toPhones) {
        if (!inPlay() || (toPhones ? turns == null : room == null)) return null;
        return new int[] {toPhones && turns.asTeams ? turns.g.n : 1, QuizRoom.MAX_PLAYERS};
    }
    @Override protected String placeFor(int i) { return turns == null || turns.g.n < 2 ? null : turns.asTeams ? team(turns.names[i % turns.g.n], true) : i < turns.g.n ? turns.names[i] : null; }
    /** the room over the paused round; when it does not open, the round is still there */
    @Override protected boolean openJoin() {
        InetAddress lan = lanAddress(); boolean open = lan != null && makeRoom(lan); if (!open) { closeRoom(); toast(S.t("ما انفتحت الغرفة")); } QuizBank.playing = true; return open;
    }
    @Override protected void drawJoin(int min, int max) { shownVersion = room.version(); drawRoom(sitters(inRoom()), min, max, url, -1, null); }
    @Override protected boolean joinChanged() { if (room == null) return false; room.simple(!scene.on()); room.tick(); return room.version() != shownVersion; }
    @Override protected int nextPlace(int here, String[] places) { return QuizRoom.free(QuizRoom.order(places, namesOf(inRoom()))); }
    private static List<String> namesOf(List<QuizRoom.Player> ps) { List<String> v = new ArrayList<>(); for (QuizRoom.Player p : ps) v.add(p.name); return v; }
    @Override protected String[] joinSeats(int min, int max) {
        QuizTeams g = turns.g; int n = g.n, over = g.over(), left = g.forPhones(planned); team = turns.asTeams; Random rnd = new Random();
        more(over + left - remembered.size(), rnd); left = Math.max(0, Math.min(left, remembered.size() - over));
        int[] h = g.asked.clone(); if (g.phase == QuizTeams.Phase.ASK) h[g.side()]--;
        List<QuizPick.Item> round = remembered.subList(0, over + left);
        if (team) { room.teamNames = new String[n]; for (int i = 0; i < n; i++) room.teamNames[i] = S.p("فريق %s", phoneName(turns.names[i])); }
        String[] in = room.goOn(asQuestions(round, rnd), over, places(n), g.points, team ? n : 0, !big, g.drawn(), g.extras()); if (in == null) return null;
        QuizBank.remember(this, round); if (g.drawn() == null) planned = Math.max(planned, over + left); had = h; raw = turns.names; who = turns.who; return in;
    }
    @Override protected void onSwitched(String[] seats) {
        if (seats == null) { toRemote(); return; }
        turns = null; seat = -1; toCount = true; shownPhase = room.phase; shownIndex = room.index; QuizBank.playing = true; if (room.phase == QuizRoom.Phase.END) ended(); else { effect(GameSounds.FLIP, .5f, 0); show(Screen.QUESTION); }
    }
    /** the question that was open is asked again, no other; one whose answer was shown is over */
    private void toRemote() {
        QuizRoom r = last; List<QuizRoom.Player> ps = lastPlayers; last = null; lastPlayers = new ArrayList<>(); int over = lastOver, n; int[] points;
        if (r.teams > 0) { n = r.teams; points = r.teamScore.clone(); }
        else {
            for (int i = ps.size() - 1; i >= 0 && ps.size() > QuizRoom.MAX_PLAYERS; i--) if (ps.get(i).left) ps.remove(i);   // twelve sides at most: who left goes first
            team = false; n = ps.size(); points = new int[n]; String[] nm = new String[n]; int[][] w = new int[n][]; seatColours = new int[n]; int[] k = new int[n];
            for (int i = 0; i < n; i++) { QuizRoom.Player p = ps.get(i); nm[i] = p.name; w[i] = new int[] {look(p)}; points[i] = p.score; seatColours[i] = colour(p); if (i < had.length) k[i] = had[i]; }
            raw = nm; who = w; had = k; if (n == 1) had[0] = over;
        }
        boolean[] drawn = r.drawn(); int extras = r.extras(), left = drawn != null || r.settled ? 0 : Math.max(0, planned - over); Random rnd = new Random();
        if (left > 0 || drawn != null) more(QuizTeams.ready(left, n) + over - remembered.size(), rnd);
        List<QuizRoom.Q> qs = left > 0 || drawn != null ? asQuestions(remembered.subList(Math.min(over, remembered.size()), remembered.size()), rnd) : new ArrayList<>();
        QuizTeams g = new QuizTeams(points, had, over, left, drawn, extras, qs, TIMES[chips.picked("time")] * 1000L, System::currentTimeMillis); if (big) g.worth = WORTH;
        turns = new GameTurns(this, raw, who, team, g, new GameTurns.Look() { }, this::result); before = over; QuizBank.playing = true;
        if (turns.empty()) result(); else { effect(GameSounds.FLIP, .5f, 0); show(Screen.TASK); }
    }
    /** `n` more questions for this round, none that is in it already */
    private void more(int n, Random rnd) {
        if (n <= 0) return; java.util.Set<String> in = new java.util.HashSet<>(); for (QuizPick.Item it : remembered) in.add(it.id);
        List<QuizPick.Item> rest = new ArrayList<>(); for (QuizPick.Item it : bank) if (!in.contains(it.id)) rest.add(it);
        remembered = new ArrayList<>(remembered); remembered.addAll(QuizPick.pick(rest, cat, levelValue(), kids, n, QuizBank.recent(this), rnd));
    }
    @Override protected int[] phonesHere() {
        if (room == null || !(room.phase == QuizRoom.Phase.QUESTION || room.phase == QuizRoom.Phase.REVEAL || room.phase == QuizRoom.Phase.PAUSED)) return null;
        int here = 0; for (QuizRoom.Player p : room.players()) if (room.connected(p)) here++;
        return new int[] {room.activeCount(), here};
    }
    @Override protected void onPauseChanged(boolean paused, long now) {   // also HOME in the middle of a game: the phones are told «اللعبة متوقفة» at once instead of staying on the last screen
        if (room != null) { if (paused) room.pause(); else room.resume(); } else if (turns != null) { if (paused) turns.g.pause(); else turns.g.resume(); }
    }
    @Override protected void onEndRound() { if (room != null) { room.finish(); shownPhase = room.phase; ended(); } else if (turns != null) { turns.g.finish(); result(); } }
    private void show(Screen s) { if (s != screen) { sel = 0; if (s == Screen.SETUP) homes.resume(chips); } screen = s; redraw(); }
    private void start() { if (remoteOn(chips)) startTeams(); else openRoom(); }

    private List<QuizPick.Item> picks(int n, Random rnd) { return QuizPick.pick(bank, cat, levelValue(), kids, n, QuizBank.recent(this), rnd); }
    private List<QuizRoom.Q> asQuestions(List<QuizPick.Item> picks, Random rnd) { List<QuizRoom.Q> qs = new ArrayList<>(); for (QuizPick.Item it : picks) { qs.add(digits(QuizPick.toQ(it, rnd))); qs.get(qs.size() - 1).about = it.cat; } return qs; }

    // ---- the room: the code, the people
    private void openRoom() {
        if (room != null) { show(Screen.LOBBY); return; }
        InetAddress lan = lanAddress();
        if (lan == null) { noRoom(S.t("ما فيه شبكة. وصّل التلفزيون بالواي فاي")); return; }
        if (!makeRoom(lan)) { noRoom(S.t("ما انفتحت الغرفة")); return; }
        shownPhase = QuizRoom.Phase.LOBBY; shownVersion = -1; shownIndex = -1; if (turns != null) keep(); turns = null; lobbyBtn = 0; seat = -1;
        show(Screen.LOBBY);
    }
    /** the room and its server; false: it did not open */
    private boolean makeRoom(InetAddress lan) {
        Random rnd = new java.security.SecureRandom();   // the room code and the players' tokens are not guessable from a seed
        room = new QuizRoom(QuizRoom.freshCode(rnd, System.currentTimeMillis()), System::currentTimeMillis, rnd);
        room.latinDigits = latin;   // «سارة 2», not «سارة ٢», when the person's digits are Latin
        room.simple(GamePrefs.simple(this)); room.homes(HomeStore.homes(this)); final Context app = getApplicationContext();
        final GameHowTo.Content words = howtoContent();
        server = new QuizServer(room, new QuizServer.Assets() {
            @Override public byte[] page() { return PhoneHowTo.mark(GamePeople.page(asset(app, "quiz/play.html"), asset(app, "art/people.json"), HomeStore.json(app), GamePrefs.simple(app), ""), "quiz"); }
            @Override public byte[] howto() { return PhonePlay.howto(app, "quiz", words); }
            @Override public byte[] font(String n) { return asset(app, "fonts/" + n + ".woff2"); }
        }, true);
        try {
            int port = server.start(lan);
            code = room.code;
            url = "http://" + lan.getHostAddress() + ":" + port + "/" + code;
        } catch (java.io.IOException e) { return false; }
        cable = onCable(); askOutside(); return true;
    }
    /** it did not open: the setup page is drawn again, also when the pause card was on the screen (the switch in the middle of a round) */
    private void noRoom(String why) { closeRoom(); toast(why); show(Screen.SETUP); }
    static byte[] asset(Context c, String name) {
        try (java.io.InputStream in = c.getAssets().open(name)) { return Bounded.readAll(in, 4 << 20); } catch (Exception e) { return null; }
    }
    /** the TV hangs on a cable: the phones are then on the home's Wi-Fi, not on «the TV's» */
    static boolean onCable() {
        try { InetAddress a = lanAddress(); NetworkInterface n = a == null ? null : NetworkInterface.getByInetAddress(a); return n != null && n.getName().startsWith("eth"); }
        catch (java.net.SocketException e) { return false; }
    }
    static InetAddress lanAddress() {
        try {
            Enumeration<NetworkInterface> all = NetworkInterface.getNetworkInterfaces();
            InetAddress any = null;
            while (all != null && all.hasMoreElements()) {
                NetworkInterface n = all.nextElement();
                if (!n.isUp() || n.isLoopback() || n.isVirtual()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    if (n.getName().startsWith("wlan") || n.getName().startsWith("eth")) return a;
                    if (any == null) any = a;
                }
            }
            return any;
        } catch (java.net.SocketException e) { return null; }
    }
    void closeRoom() {
        homes.close();
        QuizBank.playing = false; lobbyBtn = 0;
        if (room != null) { room.close(); room = null; }   // first the room: the phones hear that it is closed before nobody answers them
        if (server != null) { server.stopSoon(); server = null; } closeOutside();
    }

    /** the player the host stands on in the room (-1: the buttons), and the one whose name asks «نشيله؟» */
    private int seat = -1; private String armedKick = "";
    @Override protected QuizServer roomServer() { return server; }
    @Override protected boolean quizPage() { return true; }
    private List<QuizRoom.Player> inRoom() { List<QuizRoom.Player> v = new ArrayList<>(); for (QuizRoom.Player p : room.players()) if (!p.left) v.add(p); return v; }
    private void drawLobby() {
        shownVersion = room.version(); List<QuizRoom.Player> ps = inRoom(); if (seat >= ps.size()) { seat = -1; armedKick = ""; }
        List<Sitter> in = sitters(ps);
        drawRoom(in, 1, QuizRoom.MAX_PLAYERS, url, seat, seat >= 0 && ps.get(seat).token.equals(armedKick) ? S.t("نشيله؟") : null);
    }
    private List<Sitter> sitters(List<QuizRoom.Player> ps) { List<Sitter> in = new ArrayList<>(); for (QuizRoom.Player p : ps) in.add(new Sitter((int) p.order, p.name, GamePeople.look(p.person, p.tone), colour(p), room.connected(p))); return in; }
    private static int colour(QuizRoom.Player p) { return GameLook.SIDES[p.color % GameLook.SIDES.length]; }
    /** the seats and the two buttons: toward the end of the line from the buttons are the seats, ▲ ▼ go between their rows; OK twice on a seat takes that player out */
    private void keyLobby(boolean back, boolean ok, int dx, int dy) {
        List<QuizRoom.Player> ps = inRoom(); int n = ps.size();
        if (back) { closeRoom(); shownPhase = null; show(Screen.SETUP); return; }
        if (dx != 0 || dy != 0) {
            armedKick = ""; boolean full = scene.on(); int next = n < QuizRoom.MAX_PLAYERS ? n + 1 : n, shown = Math.max(4, next), cols = full ? shown > 4 ? (shown + 1) / 2 : 4 : shown > 4 ? 3 : 2;   // as drawRoom sets them
            if (seat < 0) {
                int on = lobbyStep(dy != 0 ? dy : !full || lobbyBtn == 2 && dx < 0 ? dx : 0); if (on != lobbyBtn) lobbyBtn = on; else if ((full && dx > 0 || dy < 0) && n > 0) seat = 0;
            } else {
                int to = seat + dx + dy * cols; if (to < 0 && dy < 0) to = seat; seat = to < 0 || to >= n ? -1 : to; if (seat < 0) lobbyBtn = 0;
            }
            redraw(); return;
        }
        if (!ok) return;
        if (seat >= 0 && seat < n) {
            QuizRoom.Player p = ps.get(seat);
            if (p.token.equals(armedKick)) { room.kick(p.token); armedKick = ""; seat = -1; } else armedKick = p.token;
            redraw();
        } else if (outsideKey()) { return;
        } else if (lobbyBtn == 1) {
            chips.get("phones").picked = 0; GamePrefs.saveChips(this, id(), chips.save());   // remembered: this game is played on the remote now
            closeRoom(); remoteWay().run();
        } else if (room.canStart()) { introAt = System.currentTimeMillis(); show(Screen.INTRO); }
    }
    private void startRound() {
        Random rnd = new Random(); List<QuizPick.Item> picks = picks(wanted(), rnd); List<QuizRoom.Q> qs = asQuestions(picks, rnd);
        screen = Screen.LOBBY;
        if (qs.isEmpty() || !room.start(qs)) { redraw(); return; }
        QuizBank.remember(this, picks); remembered = picks; before = 0; planned = picks.size(); had = new int[0]; team = false; big = true;
        QuizBank.playing = true;   // a round is on: the background bank download waits
        shownPhase = null;   // onTick draws the first question
    }
    /** the same for the page with another home */
    QuizRoom.Q ownDigits(QuizRoom.Q q) { return digits(q); }
    /** the bank's Arabic text stores Arabic-Indic digits: with Latin digits set, the question and the four answers (on the TV and on the phones) use 0-9; a sum inside the Arabic sentence is isolated left to right */
    private QuizRoom.Q digits(QuizRoom.Q q) {
        String[] tx = {fixAr(q.texts[0]), q.texts[1]};   // the English text is left as it is
        String[][] ob = new String[2][4];
        for (int p = 0; p < 4; p++) { ob[0][p] = fixAr(q.optsBy[0][p]); ob[1][p] = q.optsBy[1][p]; }
        return new QuizRoom.Q(tx, ob, q.correct);
    }
    /** an Arabic text: Latin digits when the person's setting is Latin, and a sum isolated left to right */
    private String fixAr(String s) { return QuizRoom.isolateMath(latin ? DigitsText.convert(s, true) : s); }

    // ---------------------------------------------------------------- the clock

    private long netCheckAt;
    @Override protected void onTick(long now) {
        if (homes.active()) { homes.tick(); return; }
        if (screen == Screen.TASK && turns != null) { turns.tick(); return; }
        if (room == null) return;
        if (now - netCheckAt > 2000) {   // the TV lost its local network: the room closes (the phones cannot reach it any more and say so)
            netCheckAt = now;
            if (lanAddress() == null) { closeRoom(); shownPhase = null; toast(S.t("انقطعت الشبكة وتقفّلت الغرفة")); show(Screen.SETUP); return; }
        }
        room.simple(!scene.on()); room.tick();
        QuizRoom.Phase p = room.phase;
        if (screen == Screen.INTRO && now - introAt >= INTRO_MS) { startRound(); return; }
        if (p != shownPhase || room.index != shownIndex) {
            shownPhase = p; shownIndex = room.index;
            if (p == QuizRoom.Phase.QUESTION) { toCount = true; effect(GameSounds.FLIP, .5f, 0); show(Screen.QUESTION); }
            else if (p == QuizRoom.Phase.REVEAL) { count(); show(Screen.REVEAL); if (room.fastest() != null) play(QuizSound.CHIME); }
            else if (p == QuizRoom.Phase.END && screen != Screen.LIST) ended();
            else if (p == QuizRoom.Phase.LOBBY && screen != Screen.SETUP && screen != Screen.INTRO) { seat = -1; show(Screen.LOBBY); }
            return;
        }
        if (screen == Screen.LOBBY && room.version() != shownVersion) { redraw(); return; }
        if (screen == Screen.QUESTION) live();
        if (screen == Screen.REVEAL && room.revealLeftMs() <= QuizRoom.REVEAL_MS - REVEAL_VIEW_MS) { if (alone()) room.skipReveal(); else show(Screen.BOARD); }
    }
    /** one person on one phone: no table of points between the questions, their own best result at the end */
    private boolean alone() { return room.players().size() == 1; }
    private void ended() {
        QuizBank.playing = false; more = null;
        if (alone()) { QuizRoom.Player p = room.players().get(0); if (big && had.length == 0 && room.index + 1 >= room.total()) more = bestLine("phone." + room.total(), p.score, null); }   // a round that was cut short, or played in part with the remote, is not a result
        play(QuizSound.FANFARE); show(Screen.END);
    }

    // ---------------------------------------------------------------- keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP && homes.key(chips, back, ok, dx, dy)) return;
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); break;
            case LOBBY: keyLobby(back, ok, dx, dy); break;
            case QUESTION: if (back) openPause(); break;
            case REVEAL: case BOARD: if (back) openPause(); else if (ok) { if (screen == Screen.REVEAL && !alone()) show(Screen.BOARD); else room.skipReveal(); } break;
            case END: case RESULT: keyEnd(back, ok, dx, dy); break;
            case LIST: if (back || ok || dy < 0) show(Screen.END); break;
            case TASK: turns.key(back, ok, dx, dy); break;
            default: break;
        }
    }
    private void keyEnd(boolean back, boolean ok, int dx, int dy) {
        if (back) { finish(); return; }
        if (dy > 0 && screen == Screen.END && standing().size() > 3) { show(Screen.LIST); return; }
        if (dx != 0) { sel = Math.max(0, Math.min(2, sel + dx)); redraw(); return; }
        if (!ok) return;
        if (sel == 2) finish();
        else if (room == null) { if (sel == 0) startTeams(); else show(Screen.SETUP); }
        else if (sel == 0) { room.playAgain(); shownPhase = null; }
        else { room.playAgain(); shownPhase = QuizRoom.Phase.LOBBY; shownIndex = room.index; show(Screen.SETUP); }   // the room stays open: «افتح الغرفة» goes back to the same people
    }

    // ---------------------------------------------------------------- the screens with phones

    @Override protected void draw() {
        bar = null; secs = null; shownSecs = -1; strip.clear(); stripOf.clear();
        switch (screen) {
            case SETUP: if (homes.active()) { homes.draw(); break; } setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); break;
            case LOBBY: drawLobby(); break;
            case INTRO: drawIntro(); break;
            case QUESTION: drawQuestion(false); break;
            case REVEAL: drawQuestion(true); break;
            case BOARD: drawBoard(); break;
            case END: drawEnd(); break;
            case LIST: drawList(); break;
            case TASK: turns.draw(); break;
            default: turns.end(sel); break;
        }
    }
    private static int look(QuizRoom.Player p) { return GamePeople.look(p.person, p.tone); }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private static final int[][] SHOW_PHONES = {{2200, 2200}, {900, 600, 1500, 1500}, {2100, 1800, 2400}}, SHOW_REMOTE = {{2000, 2000}, {800, 800, 1300, 1700}, {2300, 2700}};
    private QuizRoom show; private long showAt;
    @Override protected HowToScript howtoScript() {
        return (screen == Screen.SETUP ? remoteOn(chips) : turns != null || room == null && remoteOn(chips)) ? script(HowToScript.REMOTE, SHOW_REMOTE, 0, 2, 1) : script(HowToScript.PHONES, SHOW_PHONES, 0, 2, 2);
    }
    private static QuizRoom.Q showQ(String q, int right, String... o) {
        String[][] by = new String[2][4]; for (int i = 0; i < 4; i++) { String[] h = halves(o[i]); by[0][i] = h[0]; by[1][i] = h[1]; } return new QuizRoom.Q(halves(q), by, right);
    }
    private static QuizRoom.Q capital() { return showQ(S.p("وش عاصمة السعودية؟"), 1, S.p("جدة"), S.p("الرياض"), S.p("الدمام"), S.p("أبها")); }
    /** a room of three with the question open and the first `n` answers given, 1.4, 3 and 5 seconds after it came */
    private QuizRoom showRoom(int n) {
        showAt = 1000; QuizRoom r = new QuizRoom("0000", () -> showAt, new Random(4)); r.simple(true); String[] who = {S.t("سارة"), S.t("فهد"), S.t("نورة")}, t = new String[3];
        for (int i = 0; i < 3; i++) t[i] = r.join("0000", who[i], i, null).player.token;
        List<QuizRoom.Q> qs = new ArrayList<>(); for (int i = 0; i < 5; i++) qs.add(capital()); r.start(qs); long from = showAt; int[] at = {1400, 3000, 5000}, says = {1, 1, 0};
        for (int i = 0; i < n; i++) { showAt = from + at[i]; r.answer(t[i], 0, says[i]); } r.tick(); return r;
    }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        QuizRoom r = room; GameTurns t = turns; Screen on = screen; int k = sel; String m = more;
        try { sel = 0; more = null; if (s.way.equals(HowToScript.PHONES)) showPhones(s, v); else showRemote(s, v); } finally { room = r; turns = t; screen = on; sel = k; more = m; }
    }
    private void showPhones(HowToScript s, HowToScene v) {
        String[] words = new String[4]; for (int i = 0; i < 4; i++) words[i] = capital().opt(i, en);
        turns = null; int b = s.beat; room = show = showRoom(s.step == 0 ? 0 : s.step == 1 ? Math.max(0, b - 1) : 3); screen = Screen.QUESTION;
        if (s.step == 0) { if (b == 0) showAt = 1000; else { showAt = 3200; v.look(960, 557, 1.1f); } v.answers(HowToScene.BLUE, words, -1, -1); }
        else if (s.step == 1) { if (b < 2) showAt = 1700 + b * 500; v.look(960, 557, 1.1f); v.answers(HowToScene.BLUE, words, b < 2 ? -1 : 1, b == 1 ? 1 : -1); }
        else {
            QuizRoom.Player p = room.ranked().get(0); screen = b == 0 ? Screen.REVEAL : b == 1 ? Screen.BOARD : Screen.END; if (b == 2) room.finish();
            if (b < 2) v.says(HowToScene.GREEN, S.t("صح"), pointsWord(p.lastPoints)); else v.says(HowToScene.NIGHT, S.t("الأول"), pointsWord(p.score));
        }
        showFrom = showAt; draw();
    }
    private long showFrom;
    @Override protected void howtoTick(HowToScript s, long ms) {
        if (s.step == 2 || show == null || !s.way.equals(HowToScript.PHONES)) return;
        QuizRoom r = room; room = show; showAt = showFrom + ms; try { live(); } finally { room = r; }
    }
    private void showRemote(HowToScript s, HowToScene v) {
        List<QuizRoom.Q> qs = new ArrayList<>(); qs.add(capital()); qs.add(showQ(S.p("كم يوم في الأسبوع؟"), 0, num(7), num(5), num(6), num(8)));
        QuizTeams g = new QuizTeams(new int[] {2, 2}, new int[] {2, 2}, 4, 2, null, 0, qs, 0, () -> 0); int b = s.beat;
        room = null; screen = Screen.TASK; turns = new GameTurns(this, teamNames(2), cast(2, false), true, g, new GameTurns.Look() { }, () -> { });
        if (s.step == 0) { if (b == 1) { g.answer(1); g.next(); } v.remote(HowToScene.NONE); }
        else if (s.step == 1) { turns.sel = b == 0 ? 0 : 1; if (b >= 2) turns.marked = 1; if (b == 3) g.answer(1); v.remote(b == 0 ? HowToScene.NONE : b == 1 ? HowToScene.NEXT : HowToScene.OK); }
        else { g.answer(1); if (b == 1) { g.next(); g.answer(1); g.next(); g.finish(); screen = Screen.RESULT; } v.remote(HowToScene.NONE); }
        draw();
    }

    private void drawIntro() {
        gameGround(); List<QuizRoom.Player> ps = inRoom(); int n = ps.size();
        root.addView(white(S.t("جاهزين؟"), 220, true), at(1728, 340, 96, scene.on() ? 170 : 330));
        root.addView(centered(S.tv(NAME), 64, GameLook.LAMP, true), at(1728, 100, 96, scene.on() ? 500 : 680));
        float w = Math.min(330, 1700f / Math.max(1, n)); for (int i = 0; i < n; i++) scene.man(look(ps.get(i)), GamePeople.WON, 960 + (n / 2f - i - 1) * w, 1080 - w * 1.02f, w * .95f, GameScene.ACT);
    }

    /** the question for everyone and, with `reveal`, its answer: who was fastest stands beside the question, and who chose what stands on the answers */
    private void drawQuestion(boolean reveal) {
        QuizRoom.Q q = room.current();
        if (q == null) return;
        gameGround(); boolean full = scene.on(); QuizRoom.Player fast = reveal ? room.fastest() : null; boolean beside = fast != null && full; float cw = beside ? 1290 : 1728;
        String mt = room.draw() ? S.t("سؤال كسر التعادل") : S.t("السؤال %s من %s", num(room.index + 1), num(room.total()));
        if (fast != null) {
            String sec = DigitsText.convert(String.format(java.util.Locale.US, "%.1f", fast.answerMs / 1000.0), latin); if (!latin) sec = sec.replace('.', '٫');
            mt = S.t("الأسرع: %s، %s ثانية", fast.name, sec);
        } else if (reveal) mt = room.endedEarly ? S.t("الكل جاوب") : S.t("خلص الوقت");   // all answered early: not «time's up»
        root.addView(text(mt, fitLine(mt, 58, reveal ? cw : 1400), GameLook.LAMP, true), at(reveal ? cw : 1400, 92, 96, 92));
        String qText = q.text(en);   // the TV's own language: English UrTV, English question
        root.addView(card(qText, 92, GameLook.CARD, cw, 262, 3), at(cw, 262, 96, 196));
        if (!reveal) {
            secs = boxed("", 72, GameLook.WORD); secs.setBackground(round(GameLook.GOLD, 28)); root.addView(secs, atEnd(170, 96, 96, 82));
            bar = new TimeBar(1728, 20, scene.box(1728, 20, 96, 476), GameLook.soft(GameLook.WORD, 0x66), QuizRoom.QUESTION_MS);
        } else if (beside) {
            scene.man(look(fast), GamePeople.WON, 150, 84, 300, GameScene.ACT); root.addView(plate(fast.name, 48, true, 390), scene.box(390, 84, 105, 402));
        }
        List<QuizRoom.Player> ps = room.players(); float tw = 864, th = 172;
        for (int i = 0; i < 4; i++) {
            boolean right = reveal && i == q.correct; List<QuizRoom.Player> chose = new ArrayList<>(); if (reveal) for (QuizRoom.Player p : ps) if (p.answer == i && !p.waiting) chose.add(p);
            float x = 96 + (i % 2) * tw, y = 506 + (i / 2) * th, step = chose.size() > 5 ? 340f / chose.size() : 74, keep = chose.isEmpty() ? 0 : step * chose.size() + 20;
            String a = q.opt(i, en);
            root.addView(choice(letter(i), a, right ? STAMP_RIGHT : reveal ? STAMP_WRONG : STAMP, tw, th, keep), at(tw, th, x, y));
            for (int k = 0; k < chose.size(); k++) {   // at the end side of the answer, the first to answer nearest the words
                QuizRoom.Player p = chose.get(k); float px0 = 1920 - x - tw + 32 + (chose.size() - 1 - k) * step;
                if (full) scene.man(look(p), right ? GamePeople.WON : GamePeople.LOST, px0, y + 42, 84, GameScene.STILL); else { View v = new View(this); v.setBackground(round(colour(p), 12)); root.addView(v, scene.box(Math.min(56, step - 8), 56, px0, y + 56)); }
            }
        }
        if (reveal) { hints(S.t("اختيار"), alone() ? S.t("السؤال الجاي") : S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return; }
        // everyone in the round along the bottom: dim until their phone has answered
        List<QuizRoom.Player> in = new ArrayList<>(); for (QuizRoom.Player p : ps) if (!p.left && !p.waiting) in.add(p);
        float each = Math.min(230, 1728f / Math.max(1, in.size())), left = 960 + each * in.size() / 2f;
        for (int i = 0; i < in.size(); i++) {
            QuizRoom.Player p = in.get(i); float x = left - (i + 1) * each, w = Math.min(128, each - 16); View m = scene.man(look(p), GamePeople.THINK, x + (each - w) / 2, 860, w, GameScene.STILL);
            TextView t = full ? plate(p.name, 30, false, each - 8) : tag(clip(p.name, 36, each - 40), 36, colour(p), GameLook.WORD, 84);
            root.addView(t, full ? scene.box(each - 8, 50, x + 4, 968) : scene.box(each - 14, 84, x + 7, 890));
            strip.add(m == null ? new View[] {t} : new View[] {m, t}); stripOf.add(p);
        }
        live();
    }
    private void live() {
        if (bar == null || room == null) return;
        long ms = room.leftMs(); bar.set(ms); int s = (int) ((ms + 999) / 1000); if (s != shownSecs) { shownSecs = s; secs.setText(num(s)); }
        for (int i = 0; i < strip.size(); i++) { float a = stripOf.get(i).answer >= 0 ? 1f : .38f; for (View v : strip.get(i)) if (v.getAlpha() != a) { v.setAlpha(a); if (a == 1f) scene.pop(v); } }
    }

    // ---- the points between the questions, the first three, everyone
    /** who the points belong to, from first to last: the people, or the teams that the phones play for */
    private List<QuizRoom.Player> standing() {
        if (room.teams == 0) return room.ranked();
        List<QuizRoom.Player> v = new ArrayList<>(), ps = room.players();
        for (int i = 0; i < room.teams; i++) {
            QuizRoom.Player t = new QuizRoom.Player("", team(raw[i], true), i, i); t.person = GamePeople.who(who[i][0]); t.tone = GamePeople.tone(who[i][0]); t.score = room.teamScore[i]; t.rank = 1; v.add(t);
            for (int s : room.teamScore) if (s > t.score) t.rank++;
            for (int k = i; k < ps.size(); k += room.teams) t.lastPoints = Math.max(t.lastPoints, ps.get(k).lastPoints);
        }
        java.util.Collections.sort(v, (a, b) -> Integer.compare(a.rank, b.rank)); return v;
    }
    private void drawBoard() {
        gameGround(); List<QuizRoom.Player> r = standing(); int n = Math.min(BOARD_ROWS, r.size());
        GameScore s = new GameScore(n); String[] nm = new String[n]; int[] w = new int[n]; seatColours = new int[n];
        for (int i = 0; i < n; i++) { QuizRoom.Player p = r.get(i); s.points[i] = p.score; s.last[i] = p.lastPoints; nm[i] = p.name; w[i] = look(p); seatColours[i] = colour(p); }
        scores(S.t("الترتيب"), S.t("بعد السؤال %s من %s", num(room.index + 1), num(room.total())), s, nm, w, true, -1);
        hints(S.t("اختيار"), !room.draw() && room.index + 1 >= room.total() ? S.t("النتيجة النهائية") : S.t("السؤال الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private int[] seatColours = new int[0];
    @Override protected int playerColour(int p) { return p < seatColours.length ? seatColours[p] : super.playerColour(p); }

    private void drawEnd() {
        gameGround(); List<QuizRoom.Player> r = standing(); int n = r.size(); boolean won = n > 0 && r.get(0).score > 0;
        String[] nm = new String[n], pt = new String[n]; int[] w = new int[n], rank = new int[n], order = new int[n];
        for (int i = 0; i < n; i++) { QuizRoom.Player p = r.get(i); nm[i] = p.name; pt[i] = pointsWord(p.score); w[i] = look(p); rank[i] = p.rank; order[i] = i; }
        String sub = n == 0 ? null : !won ? n > 1 ? S.t("ما فاز أحد هالمرة") : null : n > 1 && r.get(1).score == r.get(0).score ? S.t("تعادل في المركز الأول") : n > 1 ? TeamTurnView.to(S.n("الفوز لـ %s"), r.get(0).name) : null;
        stage(S.t("خلصت اللعبة"), sub, more, nm, pt, w, rank, order, won, sel);
        if (n > 3) hints("◀ ▶", S.t("الاختيار"), "▼", S.t("الترتيب الكامل")); else hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
    /** everyone at once: two columns of six */
    private void drawList() {
        gameGround(); List<QuizRoom.Player> r = standing(); boolean two = r.size() > 6; float rw = two ? 852 : 1728;
        root.addView(text(S.t("الترتيب الكامل"), 88, GameLook.WHITE, true), at(1200, 130, 96, 84));
        for (int i = 0; i < r.size(); i++) {
            QuizRoom.Player p = r.get(i); float x = 96 + (i / 6) * 876, y = 240 + (i % 6) * 118; boolean first = p.rank == 1 && p.score > 0; int ink = first ? GameLook.WORD : GameLook.WHITE;
            FrameLayout row = new FrameLayout(this); row.setLayoutDirection(Dir.layout()); row.setBackground(round(first ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x66), 26)); row.setContentDescription(num(p.rank) + ", " + p.name + ": " + num(p.score));
            row.addView(centered(num(p.rank), 54, ink, true), new FrameLayout.LayoutParams(px(100), -1, Gravity.START));
            face(row, look(p), first ? GamePeople.WON : GamePeople.CALM, colour(p), 100, 104);
            TextView nm = text(clip(p.name, 48, rw - 462), 48, ink, true); nm.setSingleLine(true); nm.setGravity(Gravity.CENTER_VERTICAL); FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(px(rw - 442), -1, Gravity.START); np.setMarginStart(px(226)); row.addView(nm, np);
            TextView sc = centered(num(p.score), 54, ink, true); sc.setTextDirection(View.TEXT_DIRECTION_LTR); FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(px(180), -1, Gravity.END); sp.setMarginEnd(px(16)); row.addView(sc, sp);
            if (p.left) row.setAlpha(.55f);
            root.addView(row, at(rw, 104, x, y));
        }
        hints(S.t("رجوع"), S.t("الترتيب"));
    }

    // ---------------------------------------------------------------- one remote: the question belongs to one team, in turns; or someone alone

    private void startTeams() {
        closeRoom();   // the room of a game on the phones stays open behind «تغيير الإعدادات»; with one remote nobody needs it
        Random rnd = new Random(); List<QuizPick.Item> picks = picks(GameTurns.wanted(chips, wanted()), rnd);
        turns = new GameTurns(this, chips, wanted(), asQuestions(picks, rnd), TIMES[chips.picked("time")] * 1000L, new GameTurns.Look() { }, this::result);
        if (turns.empty()) { turns = null; toast(S.t("قريبًا")); show(Screen.SETUP); return; }
        remembered = picks; before = 0; planned = turns.g.total(); big = false; seatColours = new int[0]; QuizBank.playing = true; screen = Screen.TASK; effect(GameSounds.FLIP, .5f, 0); redraw();
    }
    private List<QuizPick.Item> remembered = new ArrayList<>();
    /** only the questions that were really asked wait in the next games: the ones kept for a draw are fresh again */
    private void asked() { if (turns != null) QuizBank.remember(this, remembered.subList(0, Math.min(before + turns.asked(), remembered.size()))); }
    private void keep() { asked(); QuizBank.playing = false; }
    private void result() {
        if (turns == null) { show(Screen.SETUP); return; }
        keep(); turns.result(String.valueOf(levelValue())); play(QuizSound.FANFARE); show(Screen.RESULT);
    }

    // ---------------------------------------------------------------- small views

    /** the QR: dark modules on white, drawn square so a phone camera reads it from the sofa */
    static final class QrView extends View {
        private final QrCode code; private final Paint paint = new Paint();
        QrView(Context c, QrCode code) { super(c); this.code = code; paint.setColor(0xFF000000); paint.setAntiAlias(false); }
        @Override protected void onDraw(Canvas cv) {
            int n = code.size; float m = (float) Math.min(getWidth(), getHeight()) / n;
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (code.dark(x, y)) cv.drawRect(x * m, y * m, (x + 1) * m + .5f, (y + 1) * m + .5f, paint);
        }
    }

    /** one letter centred in its box on the glyph's own ink bounds (the font's ascent and descent put أ 7 px high and ب, ج 18 px low in a TextView) */
    static final class InkLetter extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final String t;
        InkLetter(Context c, String t, float size, int color, Typeface f) { super(c); this.t = t; p.setTextSize(size); p.setColor(color); p.setTypeface(f); }
        @Override protected void onDraw(Canvas cv) { float[] at = InkText.middle(p, t, getWidth(), getHeight()); cv.drawText(t, at[0], at[1], p); }   // ink middle on the box middle, across and down
    }

    /** a check mark in ink (the right answer in the timer's place) */
    static final class CheckView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        CheckView(Context c) { super(c); p.setColor(INK); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h) * .42f; p.setStrokeWidth(s * .22f);
            float cx = w / 2, cy = h / 2;
            android.graphics.Path path = new android.graphics.Path(); path.moveTo(cx - s * .6f, cy + s * .05f); path.lineTo(cx - s * .15f, cy + s * .5f); path.lineTo(cx + s * .65f, cy - s * .5f);
            cv.drawPath(path, p);
        }
    }

    /** the podium's few seconds of confetti (not on low-RAM TVs, not with animations off) */
    static final class ConfettiView extends View {
        private final float[] x = new float[40], y = new float[40], v = new float[40]; private final int[] c = new int[40]; private final Paint p = new Paint(); private long t0;
        ConfettiView(Context ctx) { super(ctx); Random r = new Random(); for (int i = 0; i < 40; i++) { x[i] = r.nextFloat(); y[i] = -r.nextFloat(); v[i] = .25f + r.nextFloat() * .35f; c[i] = PLAYER[r.nextInt(8)]; } t0 = System.currentTimeMillis(); }
        @Override protected void onDraw(Canvas cv) {
            float dt = (System.currentTimeMillis() - t0) / 1000f; boolean more = false;
            for (int i = 0; i < 40; i++) { float yy = y[i] + v[i] * dt; if (yy < 1.05f) more = true; p.setColor(c[i]); cv.drawRect(x[i] * getWidth(), yy * getHeight(), x[i] * getWidth() + getWidth() * .012f, yy * getHeight() + getWidth() * .012f, p); }
            if (more && dt < 4.5f) postInvalidateOnAnimation();
        }
    }
}
