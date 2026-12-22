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
    enum Screen { SETUP, LOBBY, INTRO, QUESTION, REVEAL, BOARD, END, LIST, TASK, ANSWER, RESULT }

    private List<QuizPick.Item> bank = new ArrayList<>(); private GameChips chips;
    private Screen screen = Screen.SETUP; private int sel;
    // the choices
    private String cat; private int level, countIdx; private boolean kids;
    // the game on the phones
    private QuizRoom room; private QuizServer server; private String url = "", code = ""; private long introAt;
    private int shownVersion = -1, shownIndex = -2; private QuizRoom.Phase shownPhase;
    private TimeBar bar; private TextView secs; private int shownSecs = -1; private final List<View[]> strip = new ArrayList<>(); private final List<QuizRoom.Player> stripOf = new ArrayList<>();
    // the game with one remote
    private QuizTeams teams; private String[] names = new String[0]; private int[][] who = new int[0][]; private boolean asTeams, rang; private int marked = -1; private String more;

    @Override protected String id() { return "quiz"; }
    @Override protected int countPhones() { return room == null ? 0 : room.players().size(); }
    @Override protected boolean inPlay() { return screen == Screen.QUESTION || screen == Screen.REVEAL || screen == Screen.BOARD || screen == Screen.TASK || screen == Screen.ANSWER; }
    @Override protected String namesKind() { int w = chips == null ? 0 : chips.picked("who"); return w == 1 ? "teams" : w == 2 ? "players" : null; }
    @Override protected int namesCount() { return SIDES[chips.picked("sides")]; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sound &= QuizBank.sound(this);   // this game had a switch of its own before it shared the games' one
        final List<QuizPick.Item> base = QuizBank.load(this);
        bank = QuizPick.forLang(base, S.en());   // an English room plays only the items whose English text is really English
        QuizBank.withExtras(this, base, merged -> {   // the packs of questions come from a thread (they are parsed slowly), then the screen has them
            if (isFinishing() || isDestroyed() || root == null) return;
            bank = QuizPick.forLang(merged, S.en());
            if (screen == Screen.SETUP) { offers(); redraw(); }
        });
        QuizBank.refresh(this);
        useMeta();   // games/meta.json: the chips' names and groups from the data (the built-in lists are the offline default)
        cat = QuizBank.category(this); level = QuizBank.level(this); countIdx = QuizBank.count(this); kids = QuizBank.kids(this);
        String[] sides = new String[SIDES.length], times = new String[TIMES.length];
        for (int i = 0; i < sides.length; i++) sides[i] = num(SIDES[i]);
        for (int i = 0; i < times.length; i++) times[i] = TIMES[i] == 0 ? S.t("بدون وقت") : S.t("%s ثانية", num(TIMES[i]));
        chips = new GameChips().add("who", S.t("نوع اللعب"), new String[] {S.t("لحالي"), S.t("فرق"), S.t("أفراد")}, 1).add("sides", S.t("العدد"), sides, 0)
            .add("cat", S.t("الفئة"), catLabels(), catIndex()).add("level", S.t("المستوى"), levelLabels(), level).add("count", S.t("الأسئلة"), new String[] {num(5), num(10), num(15)}, countIdx)
            .add("time", S.t("الوقت"), times, 1).add("kids", S.t("للأطفال"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, kids ? 1 : 0);
        modeChip(chips, 1);
        remembered(soundChip(chips));
        chips.get("cat").picked = catIndex(); chips.get("level").picked = level; chips.get("count").picked = countIdx; chips.get("kids").picked = kids ? 1 : 0;   // the questions' choices are kept with the bank (QuizBank), the category by its key
        offers();
    }
    @Override protected void onDestroy() { closeRoom(); super.onDestroy(); }

    // ---------------------------------------------------------------- the choices

    private static final int[] SIDES = {2, 3, 4, 5, 6}, TIMES = {20, 30, 60, 0};
    /** the chips' words (QuizPick has no Android in it, so they are marked here for the English table) */
    private static final String[] CHIP_WORDS = {S.n("مزيج"), S.n("جغرافيا"), S.n("علوم"), S.n("إسلامية"), S.n("رياضيات ومنطق"), S.n("حيوانات"), S.n("السعودية والخليج"), S.n("سهل"), S.n("متوسط"), S.n("صعب"), S.n("متنوع")};
    private int levelValue() { return QuizPick.LEVEL_VALUE[level]; }
    private int wanted() { return QuizPick.COUNTS[countIdx]; }
    private boolean catOffered(String key) { return QuizPick.offered(bank, key, levelValue(), kids, wanted()); }
    @Override protected GameChips lobbyChips() { return chips; }
    @Override protected String[] phoneHidden() { return new String[] {"who", "sides", "time"}; }
    @Override protected void onRows(GameChips c) { c.hide("sides", c.picked("who") == 0); }
    /** what can be offered now: a category with enough questions for the level, and at most four teams */
    private void offers() {
        for (int i = 0; i < cats.length; i++) chips.setOff("cat", i, !catOffered(cats[i][0]));
        cat = cats[chips.picked("cat")][0];
        for (int i = 0; i < SIDES.length; i++) chips.setOff("sides", i, chips.picked("who") == 1 && SIDES[i] > 4);
    }
    @Override protected void onChips(GameChips c) {
        cat = cats[c.picked("cat")][0]; level = c.picked("level"); countIdx = c.picked("count"); kids = c.picked("kids") == 1; offers();
        QuizBank.save(this, cat, level, countIdx, kids, sound);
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

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; start(); }; }
    @Override protected boolean onPhonesNow() { return room != null; }
    @Override protected void leaveRoom() { closeRoom(); }
    @Override protected int[] phonesHere() {
        if (room == null || !(room.phase == QuizRoom.Phase.QUESTION || room.phase == QuizRoom.Phase.REVEAL || room.phase == QuizRoom.Phase.PAUSED)) return null;
        int here = 0; for (QuizRoom.Player p : room.players()) if (room.connected(p)) here++;
        return new int[] {room.activeCount(), here};
    }
    @Override protected void onPauseChanged(boolean paused, long now) {   // also HOME in the middle of a game: the phones are told «اللعبة متوقفة» at once instead of staying on the last screen
        if (room != null) { if (paused) room.pause(); else room.resume(); } else if (teams != null) { if (paused) teams.pause(); else teams.resume(); }
    }
    @Override protected void onEndRound() { if (room != null) { room.finish(); shownPhase = room.phase; ended(); } else if (teams != null) { teams.finish(); result(); } }
    private void show(Screen s) { if (s != screen) { sel = 0; marked = -1; } screen = s; redraw(); }
    private void start() { if (remoteOn(chips)) startTeams(); else openRoom(); }

    private List<QuizPick.Item> picks(int n, Random rnd) { return QuizPick.pick(bank, cat, levelValue(), kids, n, QuizBank.recent(this), rnd); }
    private List<QuizRoom.Q> asQuestions(List<QuizPick.Item> picks, Random rnd) { List<QuizRoom.Q> qs = new ArrayList<>(); for (QuizPick.Item it : picks) qs.add(digits(QuizPick.toQ(it, rnd))); return qs; }

    // ---- the room: the code, the people
    private void openRoom() {
        if (room != null) { show(Screen.LOBBY); return; }
        InetAddress lan = lanAddress();
        if (lan == null) { toast(S.t("لا توجد شبكة محلية. وصّل التلفزيون بالواي فاي")); return; }
        Random rnd = new java.security.SecureRandom();   // the room code and the players' tokens are not guessable from a seed
        room = new QuizRoom(QuizRoom.freshCode(rnd, System.currentTimeMillis()), System::currentTimeMillis, rnd);
        room.latinDigits = latin;   // «سارة 2», not «سارة ٢», when the person's digits are Latin
        room.simple(GamePrefs.simple(this)); final Context app = getApplicationContext();
        server = new QuizServer(room, new QuizServer.Assets() {
            @Override public byte[] page() { return GamePeople.page(asset(app, "quiz/play.html"), asset(app, "art/people.json"), GamePrefs.simple(app), ""); }
            @Override public byte[] font(String n) { return asset(app, "fonts/" + n + ".woff2"); }
        }, true);
        try {
            int port = server.start(lan);
            code = room.code;
            url = "http://" + lan.getHostAddress() + ":" + port + "/" + code;
        } catch (java.io.IOException e) {
            closeRoom();
            toast(S.t("ما انفتحت الغرفة"));
            return;
        }
        shownPhase = QuizRoom.Phase.LOBBY; shownVersion = -1; shownIndex = -1; teams = null; lobbyBtn = 0; seat = -1;
        show(Screen.LOBBY);
    }
    private static byte[] asset(Context c, String name) {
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
    private void closeRoom() {
        QuizBank.playing = false; lobbyBtn = 0;
        if (server != null) { server.stop(); server = null; }
        if (room != null) { room.close(); room = null; }
    }

    /** the player the host stands on in the room (-1: the buttons), and the one whose name asks «أزل؟» */
    private int seat = -1; private String armedKick = "";
    private List<QuizRoom.Player> inRoom() { List<QuizRoom.Player> v = room.players(); v.removeIf(p -> p.left); return v; }
    private void drawLobby() {
        shownVersion = room.version(); List<QuizRoom.Player> ps = inRoom(); if (seat >= ps.size()) { seat = -1; armedKick = ""; }
        List<Sitter> in = new ArrayList<>(); for (QuizRoom.Player p : ps) in.add(new Sitter((int) p.order, p.name, GamePeople.look(p.person, p.tone), colour(p), room.connected(p)));
        drawRoom(in, 1, QuizRoom.MAX_PLAYERS, url, seat, seat >= 0 && ps.get(seat).token.equals(armedKick) ? S.t("أزل؟") : null);
    }
    private static int colour(QuizRoom.Player p) { return GameLook.SIDES[p.color % GameLook.SIDES.length]; }
    /** the seats and the two buttons: toward the end of the line from the buttons are the seats, ▲ ▼ go between their rows; OK twice on a seat takes that player out */
    private void keyLobby(boolean back, boolean ok, int dx, int dy) {
        List<QuizRoom.Player> ps = inRoom(); int n = ps.size();
        if (back) { closeRoom(); shownPhase = null; show(Screen.SETUP); return; }
        if (dx != 0 || dy != 0) {
            armedKick = ""; boolean full = scene.on(); int next = n < QuizRoom.MAX_PLAYERS ? n + 1 : n, shown = Math.max(4, next), cols = full ? shown > 4 ? (shown + 1) / 2 : 4 : shown > 4 ? 3 : 2;   // as drawRoom sets them
            if (seat < 0) {
                if (dy > 0 || (!full && dx > 0)) lobbyBtn = 1; else if ((dy < 0 || (!full && dx < 0)) && lobbyBtn == 1) lobbyBtn = 0; else if ((dx > 0 || dy < 0) && n > 0) seat = 0;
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
        } else if (lobbyBtn == 1) {
            chips.get("phones").picked = 0; GamePrefs.saveChips(this, id(), chips.save());   // remembered: this game is played on the remote now
            closeRoom(); remoteWay().run();
        } else if (room.canStart()) { introAt = System.currentTimeMillis(); show(Screen.INTRO); }
    }
    private void startRound() {
        Random rnd = new Random(); List<QuizPick.Item> picks = picks(wanted(), rnd); List<QuizRoom.Q> qs = asQuestions(picks, rnd);
        screen = Screen.LOBBY;
        if (qs.isEmpty() || !room.start(qs)) { redraw(); return; }
        QuizBank.remember(this, picks);
        QuizBank.playing = true;   // a round is on: the background bank download waits
        shownPhase = null;   // onTick draws the first question
    }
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
        if (screen == Screen.TASK && teams != null) { if (bar != null) { bar.set(teams.leftMs()); if (!rang && teams.leftMs() == 0) { rang = true; play(QuizSound.LOW); } } return; }   // the time is a guide: one soft tone, nothing is lost
        if (room == null) return;
        if (now - netCheckAt > 2000) {   // the TV lost its local network: the room closes (the phones cannot reach it any more and say so)
            netCheckAt = now;
            if (lanAddress() == null) { closeRoom(); shownPhase = null; toast(S.t("انقطعت الشبكة، أُغلقت الغرفة")); show(Screen.SETUP); return; }
        }
        room.simple(!scene.on()); room.tick();
        QuizRoom.Phase p = room.phase;
        if (screen == Screen.INTRO && now - introAt >= INTRO_MS) { startRound(); return; }
        if (p != shownPhase || room.index != shownIndex) {
            shownPhase = p; shownIndex = room.index;
            if (p == QuizRoom.Phase.QUESTION) show(Screen.QUESTION);
            else if (p == QuizRoom.Phase.REVEAL) { show(Screen.REVEAL); play(room.fastest() != null ? QuizSound.CHIME : QuizSound.LOW); }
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
        if (alone()) { QuizRoom.Player p = room.players().get(0); if (room.index + 1 >= room.total()) more = bestLine("phone." + room.total(), p.score, null); }   // a round that was cut short is not a result
        play(QuizSound.FANFARE); show(Screen.END);
    }

    // ---------------------------------------------------------------- keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); break;
            case LOBBY: keyLobby(back, ok, dx, dy); break;
            case QUESTION: if (back) openPause(); break;
            case REVEAL: case BOARD: if (back) openPause(); else if (ok) { if (screen == Screen.REVEAL && !alone()) show(Screen.BOARD); else room.skipReveal(); } break;
            case END: case RESULT: keyEnd(back, ok, dx, dy); break;
            case LIST: if (back || ok || dy < 0) show(Screen.END); break;
            case TASK: keyTask(back, ok, dx, dy); break;
            case ANSWER: if (back) openPause(); else if (ok) { teams.next(); if (teams.phase == QuizTeams.Phase.END) result(); else task(); } break;
            default: break;
        }
    }
    private void keyEnd(boolean back, boolean ok, int dx, int dy) {
        if (back) { finish(); return; }
        if (dy > 0 && screen == Screen.END && room.players().size() > 3) { show(Screen.LIST); return; }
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
            case SETUP: setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); break;
            case LOBBY: drawLobby(); break;
            case INTRO: drawIntro(); break;
            case QUESTION: drawQuestion(false); break;
            case REVEAL: drawQuestion(true); break;
            case BOARD: drawBoard(); break;
            case END: drawEnd(); break;
            case LIST: drawList(); break;
            case TASK: drawTask(); break;
            case ANSWER: drawAnswer(); break;
            default: drawResult(); break;
        }
    }
    private static int look(QuizRoom.Player p) { return GamePeople.look(p.person, p.tone); }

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
        String mt = S.t("السؤال %s من %s", num(room.index + 1), num(room.total()));
        if (fast != null) {
            String sec = DigitsText.convert(String.format(java.util.Locale.US, "%.1f", fast.answerMs / 1000.0), latin); if (!latin) sec = sec.replace('.', '٫');
            mt = S.t("الأسرع: %s، %s ثانية", fast.name, sec);
        } else if (reveal) mt = room.endedEarly ? S.t("جاوب الجميع") : S.t("انتهى الوقت");   // all answered early: not «time's up»
        root.addView(text(mt, fitLine(mt, 58, reveal ? cw : 1400), GameLook.LAMP, true), at(reveal ? cw : 1400, 92, 96, 92));
        String qText = q.text(en);   // the TV's own language: English UrTV, English question
        root.addView(card(qText, 92, GameLook.CARD, cw, 262, 3), at(cw, 262, 96, 196));
        if (!reveal) {
            secs = centered("", 72, GameLook.WORD, true); secs.setBackground(round(GameLook.GOLD, 28)); root.addView(secs, atEnd(170, 96, 96, 82));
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
        if (reveal) { hints(S.t("اختيار"), alone() ? S.t("السؤال التالي") : S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return; }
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
    private void drawBoard() {
        gameGround(); List<QuizRoom.Player> r = room.ranked(); int n = Math.min(BOARD_ROWS, r.size());
        GameScore s = new GameScore(n); String[] nm = new String[n]; int[] w = new int[n]; seatColours = new int[n];
        for (int i = 0; i < n; i++) { QuizRoom.Player p = r.get(i); s.points[i] = p.score; s.last[i] = p.lastPoints; nm[i] = p.name; w[i] = look(p); seatColours[i] = colour(p); }
        scores(S.t("الترتيب"), S.t("بعد السؤال %s من %s", num(room.index + 1), num(room.total())), s, nm, w, true, -1);
        hints(S.t("اختيار"), room.index + 1 >= room.total() ? S.t("النتيجة النهائية") : S.t("السؤال التالي"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private int[] seatColours = new int[0];
    @Override protected int playerColour(int p) { return room != null && p < seatColours.length ? seatColours[p] : super.playerColour(p); }

    private void drawEnd() {
        gameGround(); List<QuizRoom.Player> r = room.ranked(); int n = r.size(); boolean won = n > 0 && r.get(0).score > 0;
        String[] nm = new String[n], pt = new String[n]; int[] w = new int[n], rank = new int[n], order = new int[n];
        for (int i = 0; i < n; i++) { QuizRoom.Player p = r.get(i); nm[i] = p.name; pt[i] = pointsWord(p.score); w[i] = look(p); rank[i] = p.rank; order[i] = i; }
        String sub = n == 0 ? null : !won ? n > 1 ? S.t("لا فائز هذه المرة") : null : n > 1 && r.get(1).score == r.get(0).score ? S.t("تعادل في المركز الأول") : n > 1 ? S.t("الفوز لـ %s", r.get(0).name) : null;
        stage(S.t("خلصت اللعبة"), sub, more, nm, pt, w, rank, order, won, sel);
        if (n > 3) hints("◀ ▶", S.t("الاختيار"), "▼", S.t("الترتيب الكامل")); else hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
    /** everyone at once: two columns of six */
    private void drawList() {
        gameGround(); List<QuizRoom.Player> r = room.ranked(); boolean two = r.size() > 6; float rw = two ? 852 : 1728;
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
        int kind = chips.picked("who"), n = kind == 0 ? 1 : SIDES[chips.picked("sides")]; Random rnd = new Random(); asTeams = kind == 1;
        List<QuizPick.Item> picks = picks(QuizTeams.wanted(wanted(), n), rnd);
        teams = new QuizTeams(n, wanted(), asQuestions(picks, rnd), TIMES[chips.picked("time")] * 1000L, System::currentTimeMillis);
        if (teams.phase == QuizTeams.Phase.END) { teams = null; toast(S.t("قريبًا")); show(Screen.SETUP); return; }
        remembered = picks; QuizBank.playing = true;
        names = n == 1 ? new String[] {S.t("أنت")} : asTeams ? teamNames(n) : playerNames(n);
        int each = !asTeams ? 1 : n == 2 ? 3 : 2; who = new int[n][each]; for (int i = 0; i < n; i++) for (int k = 0; k < each; k++) who[i][k] = GamePeople.seat(i * each + k);
        task();
    }
    private List<QuizPick.Item> remembered = new ArrayList<>();
    /** only the questions that were really asked wait in the next games: the ones kept for a draw are fresh again */
    private void keep() { int k = 0; for (int a : teams.asked) k += a; QuizBank.remember(this, remembered.subList(0, Math.min(k, remembered.size()))); QuizBank.playing = false; }
    private void task() { rang = false; screen = Screen.TASK; sel = 0; marked = -1; redraw(); }
    /** OK marks an answer, OK again on it is final: nothing opens over the question, a slip of the thumb costs nothing, and the same key does both */
    private void keyTask(boolean back, boolean ok, int dx, int dy) {
        if (back) { if (marked >= 0) { marked = -1; redraw(); } else openPause(); return; }
        int to = sel; if (dx != 0) to = sel / 2 * 2 + Math.max(0, Math.min(1, sel % 2 + dx)); else if (dy != 0) to = Math.max(0, Math.min(1, sel / 2 + dy)) * 2 + sel % 2;
        if (to != sel) { sel = to; marked = -1; redraw(); return; }
        if (!ok) return;
        if (marked != sel) { marked = sel; redraw(); return; }
        if (teams.answer(sel)) { play(teams.right ? QuizSound.CHIME : QuizSound.LOW); show(Screen.ANSWER); }
    }
    private void result() {
        if (teams == null) { show(Screen.SETUP); return; }
        keep(); more = teams.n == 1 && teams.asked[0] == teams.each && teams.picked >= 0 ? bestLine("one." + teams.each + "." + levelValue(), teams.points[0], S.t("%s من %s", num(GamePrefs.best(this, "quiz.one." + teams.each + "." + levelValue())), num(teams.each))) : null;
        play(QuizSound.FANFARE); show(Screen.RESULT);
    }
    private String bare(int side) { String s = names[side]; return s.startsWith("فريق ") ? s.substring(5) : s; }
    private String[] labels() { String[] v = new String[teams.n]; for (int i = 0; i < v.length; i++) v[i] = team(names[i], asTeams); return v; }
    private String[] pointLines() { String[] v = new String[teams.n]; for (int i = 0; i < v.length; i++) v[i] = pointsWord(teams.points[i]); return v; }
    /** the frame of the two screens: the teams at the sides (alone: the player at the end side with their points), the line over the question and the question; returns {x, width} of the middle */
    private float[] frame(String line, char face) {
        gameGround(); boolean one = teams.n == 1; float x = one ? 96 : MID_X, w = one ? 1296 : MID_W;
        if (!one) sides(labels(), pointLines(), who, teams.side(), face);
        else if (scene.on()) { scene.man(who[0][0], face, 110, 300, 400, face == GamePeople.WON ? GameScene.ACT : GameScene.BOB); root.addView(plate(pointsWord(teams.points[0]), 54, true, 380), scene.box(380, 96, 120, 726)); }
        else root.addView(tag(pointsWord(teams.points[0]), 60, GameLook.GOLD, GameLook.WORD, 180), scene.box(380, 180, 110, 400));
        root.addView(centered(line, fitLine(line, 66, w), GameLook.LAMP, true), at(w, 110, x, 78));
        root.addView(card(teams.current().text(en), 76, GameLook.CARD, w, 272, 4), at(w, 272, x, 196));
        return new float[] {x, w};
    }
    private void drawTask() {
        QuizRoom.Q q = teams.current(); int s = teams.side(); boolean one = teams.n == 1;
        String count = teams.extra() ? S.t("سؤال كسر التعادل") : S.t("السؤال %s من %s", num(teams.number()), num(teams.total()));
        float[] m = frame(one ? count : asTeams ? S.t("السؤال لفريق %s", bare(s)) : S.t("السؤال لـ %s", names[s]), GamePeople.THINK); float x = m[0], w = m[1], th = 184;
        if (teams.timed()) { bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, 488), GameLook.soft(GameLook.WORD, 0x66), teams.timeMs()); bar.set(teams.leftMs()); }
        for (int i = 0; i < 4; i++) root.addView(choice(letter(i), q.opt(i, en), i == marked ? MARKED : i == sel ? STAMP_FOCUS : STAMP, w / 2, th, 0), at(w / 2, th, x + (i % 2) * w / 2, 516 + (i / 2) * (th - 4)));
        String low = marked >= 0 ? S.t("اضغط مرة ثانية للتأكيد") : one ? null : count;
        if (low != null) root.addView(centered(low, fitLine(low, 44, w), marked >= 0 ? GameLook.LAMP : GameLook.WHITE, marked >= 0), at(w, 70, x, 888));
        hints("◀ ▶ ▲ ▼", S.t("الجواب"), S.t("اختيار"), marked >= 0 ? S.t("تأكيد") : S.t("اختيار الجواب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void drawAnswer() {
        QuizRoom.Q q = teams.current(); int s = teams.side(), next = teams.nextSide(); boolean one = teams.n == 1;
        String line = !teams.right ? S.t("خطأ، شوفوا الجواب الصح") : one ? S.t("صح، نقطة لك") : asTeams ? S.t("صح، نقطة لفريق %s", bare(s)) : S.t("صح، نقطة لـ %s", names[s]);
        float[] m = frame(line, teams.right ? GamePeople.WON : GamePeople.LOST); float x = m[0], w = m[1];
        TextView f = card(q.opt(q.correct, en), 110, GameLook.GOLD, w, 236, 2); root.addView(f, at(w, 236, x, 500)); scene.pop(f);
        if (!teams.right) { String b = S.t("جوابكم: %s", q.opt(teams.picked, en)); if (one) b = S.t("جوابك: %s", q.opt(teams.picked, en)); root.addView(white(clip(b, 44, w), 44, false), at(w, 74, x, 744)); }
        String after = next < 0 ? S.t("خلصت الأسئلة") : one ? null : asTeams ? S.t("السؤال الجاي لفريق %s", bare(next)) : S.t("السؤال الجاي لـ %s", names[next]);
        if (after != null) root.addView(white(after, fitLine(after, 54, w), true), at(w, 90, x, 838));
        hints(S.t("اختيار"), next < 0 ? S.t("النتيجة النهائية") : S.t("السؤال التالي"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void drawResult() {
        gameGround(); int n = teams.n; GameScore s = new GameScore(n); System.arraycopy(teams.points, 0, s.points, 0, n); int[] order = s.ranked(), rank = new int[n], w = new int[n]; for (int i = 0; i < n; i++) { rank[i] = s.rank(i); w[i] = who[i][0]; }
        String sub = n == 1 ? S.t("%s من %s", num(teams.points[0]), num(teams.asked[0])) : s.nobody() ? S.t("لا فائز هذه المرة") : s.tie() ? S.t("تعادل في المركز الأول") : asTeams ? S.t("الفوز لفريق %s", bare(order[0])) : S.t("الفوز لـ %s", names[order[0]]);
        stage(S.t("خلصت اللعبة"), sub, more, labels(), pointLines(), w, rank, order, !s.nobody(), sel);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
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
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final String t; private final android.graphics.Rect b = new android.graphics.Rect();
        InkLetter(Context c, String t, float size, int color, Typeface f) { super(c); this.t = t; p.setTextSize(size); p.setColor(color); p.setTypeface(f); p.setTextAlign(Paint.Align.LEFT); p.getTextBounds(t, 0, t.length(), b); }
        /** the baseline that puts the ink's middle (top and bottom of the bounds) on the box's middle */
        static float baseline(float boxH, int inkTop, int inkBottom) { return boxH / 2f - (inkTop + inkBottom) / 2f; }
        @Override protected void onDraw(Canvas cv) {
            cv.drawText(t, getWidth() / 2f - (b.left + b.right) / 2f, baseline(getHeight(), b.top, b.bottom), p);   // ink middle on the box middle, across and down
        }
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
