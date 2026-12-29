package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * Plays any game of GameDef (docs/GAME-ENGINE.md): one screen for every game of the engine, opened by the hub with the game's id. It draws the building blocks (choose, true or false, odd one
 * out, order, type a word, fill the blank, match pairs, closest number, draw and guess, buzz, vote) with the kit's blocks and the phone cards of GamePhoneRoom, and keeps the rules in GameEngine
 * (no Android). The phones are the players; the TV reads only the game it was opened for, from memory (GameReleaseStore.def), and a game that is not on closes the screen. Nothing is kept
 * but the chips and the numbers of the items played (so they wait next time).
 */
public class EngineGameActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, ASK, REVEAL, BOARD, END }
    static final long REVEAL_MS = 9_000, BOARD_MS = 6_000;
    private static final String[] TABS_AR = {"أ", "ب", "ج", "د", "هـ", "و"}, TABS_EN = {"A", "B", "C", "D", "E", "F"};
    private Screen screen = Screen.SETUP;
    private GameDef.Def def; private GameEngine eng; private String[] sideNames = new String[0]; private int[] sideWho = new int[0];
    private int teams; private List<int[]> strokes = new ArrayList<>(); private int strokeRev = -1; private boolean hinted;

    @Override protected String lastId() { String g = getIntent() == null ? null : getIntent().getStringExtra("game"); return g == null ? null : "e:" + g; }   // the hub lists it as «e:game» (QuizGamesActivity): the focus finds it again
    @Override protected String id() { String g = getIntent() == null ? null : getIntent().getStringExtra("game"); return "e-" + (g == null ? "none" : g); }
    @Override protected String gameName() { return def == null ? "" : def.name.get(S.en()); }   // asked twice for the phones, once in each language
    /** put together from the game's own definition */
    @Override protected GameHowTo.Content howtoContent() { return def == null ? null : GameHowTo.of(EngineHowTo.row(def, S.en(), S::tv)); }
    @Override protected String howtoKey() { String k = def == null ? null : EngineHowTo.key(def); return k == null ? id() : k; }
    @Override protected boolean inPlay() { return screen == Screen.ASK || screen == Screen.REVEAL || screen == Screen.BOARD; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        def = GameReleaseStore.def(getIntent().getStringExtra("game"));
        if (def == null) { finish(); return; }   // not on (or not a game the engine can run): there is nothing to show
        chips = new GameChips();
        if (def.teams) {
            String[] t = {S.tv(ON_OFF[0]), num(2), num(3), num(4)};
            chips.add("teams", S.t("الفرق"), t, 0);
        }
        remembered(soundChip(chips));
    }
    private void go(Screen s) { screen = s; mark(); redraw(); }
    private String tab(int i) { return (en ? TABS_EN : TABS_AR)[i % 6]; }
    private String q() { return eng.item().q.get(en); }

    private void start() {
        keep(); eng = null;
        if (def.items.isEmpty()) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        String[] same = samePeople(); if (same != null) { begin(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(def.minPlayers, def.maxPlayers, S.t("اللعبة تاخذ لاعبين أقل")); if (in != null) begin(in);
    }
    private void begin(String[] in) {
        int n = in.length;
        teams = def.teams && chips.get("teams") != null ? chips.picked("teams") == 0 ? 0 : chips.picked("teams") + 1 : 0;
        if (teams > n) teams = 0;
        names = in; who = cast(n, true);
        try { eng = new GameEngine(def, def.items, n, teams, rnd, new HashSet<>(recent())); } catch (IllegalArgumentException e) { toast(S.t("قريبًا")); closePhones(); screen = Screen.SETUP; redraw(); return; }
        sideNames = def.score.equals("bank") ? new String[] {S.t("الفريق كله")} : teams > 0 ? teamNames(teams) : names;
        score = new GameScore(eng.sides); sideWho = GamePeople.table(teams > 0 ? chosenFaces("teams") : null, eng.sides, 0); if (eng.sides == n) for (int i = 0; i < n; i++) sideWho[i] = who[i][0];
        toAsk();
    }
    private List<Integer> recent() { List<Integer> r = new ArrayList<>(); for (String s : GamePrefs.recent(this, id())) { try { r.add(Integer.parseInt(s)); } catch (NumberFormatException ignored) { } } return r; }
    private void keep() { if (eng != null) { List<String> r = new ArrayList<>(); for (int i : eng.usedItems()) r.add(String.valueOf(i)); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void sync() { for (int i = 0; i < eng.sides; i++) { score.last[i] = eng.score[i] - score.points[i]; score.points[i] = eng.score[i]; } }
    @Override protected void onPause() { super.onPause(); keep(); }

    // ---------------------------------------------------------------- a round: what each phone is shown

    private void toAsk() {
        if (eng.phase == GameEngine.Phase.END) { toEnd(); return; }
        strokes = new ArrayList<>(); strokeRev = -1; hinted = false;
        GameDef.Item it = eng.item(); String[] opts;
        for (int p = 0; p < eng.players; p++) {
            switch (it.t) {
                case "choose": case "odd": opts = new String[it.o.size()]; for (int i = 0; i < opts.length; i++) opts[i] = it.o.get(i).get(en); phones.room.card(p, GamePhoneRoom.PICK, "", q(), "", opts, range(opts.length), -1); break;
                case "tf": phones.room.card(p, GamePhoneRoom.PICK, "", q(), "", new String[] {S.p("صح"), S.p("غلط")}, range(2), -1); break;
                case "order": opts = new String[it.o.size()]; for (int k = 0; k < opts.length; k++) opts[k] = it.o.get(eng.shown()[k]).get(en); phones.room.card(p, GamePhoneRoom.ORDER, "", q(), S.p("من الأول إلى الأخير"), opts, null, -1); break;
                case "pairs": {
                    int n = it.pairs.size(); opts = new String[n]; StringBuilder left = new StringBuilder();
                    for (int k = 0; k < n; k++) { opts[k] = it.pairs.get(eng.shown()[k])[1].get(en); left.append(k > 0 ? S.both(() -> S.sep()) : "").append(phoneNum(k + 1)).append(" ").append(it.pairs.get(k)[0].get(en)); }
                    phones.room.card(p, GamePhoneRoom.ORDER, "", q(), S.p("اضغط ما يناسب كل واحد بالترتيب: %s", left.toString()), opts, null, -1); break;
                }
                case "word": case "blank": phones.room.card(p, GamePhoneRoom.TEXT, "", q(), "", new String[] {S.p("إجابتك")}, null, -1); break;
                case "closest": phones.room.card(p, GamePhoneRoom.TEXT, "", q(), "", new String[] {it.unit.isEmpty() ? S.p("رقم") : it.unit}, null, 1); break;
                case "draw":
                    if (p == eng.drawer()) phones.room.card(p, GamePhoneRoom.DRAW, S.p("ارسم"), it.word.get(en), S.p("لا تكتب حروفًا ولا أرقامًا"), null, null, -1);
                    else phones.room.card(p, GamePhoneRoom.TEXT, names[eng.drawer()], S.p("خمّن الرسمة"), "", new String[] {S.p("تخمينك")}, null, -1);
                    break;
                case "buzz": phones.room.card(p, GamePhoneRoom.ACT, "", q(), "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1); break;
                default: { int[] acts = new int[eng.players - 1]; int k = 0; for (int j = 0; j < eng.players; j++) if (j != p) acts[k++] = j; phones.room.card(p, GamePhoneRoom.PICK, "", q(), S.p("اختر اللاعب الأنسب"), names, acts, -1); }
            }
        }
        if (it.t.equals("draw")) phones.room.lit(eng.drawer());
        turned(); go(Screen.ASK);
    }
    private static int[] range(int n) { int[] r = new int[n]; for (int i = 0; i < n; i++) r[i] = i; return r; }

    private void toReveal() { if (!eng.item().t.equals("buzz")) read(); if (eng.item().t.equals("draw")) strokes = phones.room.strokes(eng.drawer()); eng.reveal(); boolean any = false; for (int p = 0; p < eng.players; p++) any |= eng.rightOf(p); homeCount(); shown(any); }
    /** a question that has a right answer, for the numbers of the home: not a vote, a drawing, a buzzer or the closest number */
    private void homeCount() { if (java.util.Arrays.asList("choose", "odd", "tf", "word", "blank").contains(eng.item().t)) for (int p = 0; p < eng.players; p++) if (eng.hasAnswered(p)) homeAnswer(phones.room.name(p), "g:" + countId(), eng.rightOf(p)); }
    private void shown(boolean right) { sync(); if (right) play(QuizSound.CHIME); phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.REVEAL); }
    private void onward() { if (screen == Screen.REVEAL) { go(Screen.BOARD); return; } eng.next(); if (eng.phase == GameEngine.Phase.ASK) toAsk(); else toEnd(); }
    private void toEnd() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (eng != null) { eng.finish(); sync(); toEnd(); } }

    // ---------------------------------------------------------------- what the phones send

    private static int[] ints(String s) { String[] v = s.split(","); int[] r = new int[v.length]; for (int i = 0; i < v.length; i++) r[i] = Integer.parseInt(v[i].trim()); return r; }

    @Override protected void onTick(long now) {
        if (eng == null || !onPhones()) return;
        long age = age(), total = eng.def.seconds * 1000L;
        if (screen == Screen.ASK) {
            GameDef.Item it = eng.item(); boolean changed = false;
            if (it.t.equals("buzz")) {
                boolean waits = heard() && eng.buzzer < 0;
                if (age >= total && eng.buzzer < 0 && !(age < total + 500 && waits)) { toReveal(); return; }
            } else {
                changed = read();
                if (it.t.equals("draw")) {
                    int d = eng.drawer(), rev = phones.room.drawRev(d);
                    if (rev != strokeRev) { strokeRev = rev; strokes = phones.room.strokes(d); if (board != null) board.set(strokes); }
                }
                boolean all = true; for (int p = 0; p < eng.players; p++) all &= eng.hasAnswered(p) || away(p) || it.t.equals("draw") && p == eng.drawer();   // a phone that left is not waited for
                if (eng.allAnswered() || all || age >= total) { toReveal(); return; }
                if (!hinted && clue(it)) { hinted = true; changed = true; }
                if (changed) redraw();
            }
            if (bar != null && eng.buzzer < 0) bar.set(Math.max(0, total - age));
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private boolean read() {
        GameDef.Item it = eng.item(); boolean changed = false;
        for (int p = 0; p < eng.players; p++) {
            if (eng.hasAnswered(p)) continue;
            Object a = null; String[] t = null;
            switch (it.t) {
                case "choose": case "odd": { int r = phones.room.reply(p); if (r >= 0) a = r; break; }
                case "tf": { int r = phones.room.reply(p); if (r >= 0) a = r == 0; break; }
                case "vote": { int r = phones.room.reply(p); if (r >= 0) a = r; break; }
                case "word": case "blank": case "draw": { t = p == eng.drawer() && it.t.equals("draw") ? null : phones.room.typed(p); if (t != null) a = t[0]; break; }
                case "closest": { t = phones.room.typed(p); if (t != null) { double v = GameEngine.parseNumber(t[0]); if (!Double.isNaN(v)) a = v; } break; }
                default: { t = phones.room.typed(p); if (t != null) try { a = ints(t[0]); } catch (RuntimeException e) { a = null; } }   // order and pairs
            }
            if (a != null && eng.answer(p, a, tookOf(p))) { came(); changed = true; }
            else if (t != null) phones.room.again(p, it.t.equals("closest") ? S.p("اكتب رقم فقط") : "");   // not an answer: the phone writes again
        }
        return changed;
    }
    /** the buzzer: true when somebody has just been named, or pressed and who was first is not known yet */
    private boolean heard() {
        if (eng.buzzer >= 0) return false;
        int p = phones.room.firstReplied(); if (p < 0) return phones.room.pressed();   // the first press, not the first seat
        if (!eng.buzz(p, tookOf(p))) return false;
        speaker(p); redraw(); return true;
    }
    /** the phone that pressed first speaks; the others wait, the host calls it right or wrong */
    private void speaker(int p) {
        phones.room.turn(p, S.p("دورك"), S.p("جاوب بصوت عالي"), S.p("الجواب عند"), S.p("شوفوا التلفزيون"));
        spokeAt = age(); came();
    }
    private long spokeAt;   // the question's time stands still while somebody answers: it is not lost for the others
    private void judge(boolean ok) {
        if (!ok) stood(age() - spokeAt); eng.judgeBuzz(ok);
        if (eng.phase == GameEngine.Phase.REVEAL) { shown(ok); return; }
        for (int i = 0; i < eng.players; i++) { if (eng.lockedOut(i)) phones.room.hold(i, S.p("جاوبت غلط، انتظر الباقين")); else phones.room.card(i, GamePhoneRoom.ACT, "", q(), "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1); }
        redraw();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case ASK:
                if (back) { openPause(); return; }
                if (eng.item().t.equals("buzz") && eng.buzzer >= 0) { if (ok) judge(true); else if (dy > 0) judge(false); return; }
                if (ok && !(eng.item().t.equals("buzz") && heard())) toReveal();   // who pressed before this key answers first
                return;
            case END: keyEnd(back, ok, dx, this::start, () -> { eng = null; go(Screen.SETUP); }); return;
            default: if (back) openPause(); else if (ok) onward();
        }
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private GameDef.Text say(String v) { return new GameDef.Text(v, en ? v : ""); }
    /** the question for show of the kind this game has most, five times over */
    private GameDef.Def showDef(String kind) {
        GameDef.Item it = new GameDef.Item(); String[] a = HowToShow.sample(kind, S::tv); it.t = kind; it.q = say(a[0]);
        switch (kind) {
            case "choose": case "odd": for (int i = 1; i < a.length; i++) it.o.add(say(a[i])); it.a = HowToShow.right(kind); break;
            case "order": for (int i = 1; i < a.length; i++) it.o.add(say(a[i])); break;
            case "pairs": for (int i = 1; i < a.length; i += 2) it.pairs.add(new GameDef.Text[] {say(a[i]), say(a[i + 1])}); break;
            case "tf": it.tf = true; break; case "closest": it.num = Double.parseDouble(a[1]); break; case "draw": it.word = say(a[1]); it.answers.add(a[1]); break;
            case "vote": break; default: it.answers.add(a[1]);
        }
        GameDef.Def d = def.copy(); d.teams = false; d.minPlayers = 1; d.maxPlayers = 10; d.rounds = 5; d.points = 3; d.items = new ArrayList<>(); for (int i = 0; i < 5; i++) d.items.add(it); return d;
    }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        GameDef.Def d = def; GameEngine g = eng; Screen on = screen; String[] sn = sideNames; int[] sw = sideWho; List<int[]> st = strokes; int b = s.beat; String kind = howtoKey().split(":")[1]; boolean end = s.step == 2 && b == 1, sent = s.step == 2 || s.step == 1 && b == s.beats[1].length - 1;
        Runnable back = aside(s.step == 0 ? 0 : s.step == 1 ? 5000 + s.before(false) : 0);
        try {
            String name = def.name.get(en); def = showDef(kind); def.name = say(name); for (int seed = 0; seed < 200; seed++) { eng = new GameEngine(def, def.items, 3, 0, new java.util.Random(seed), null); if (eng.shown().length == 0 || java.util.Arrays.equals(eng.shown(), HowToShow.SHUFFLED)) break; }
            boolean bank = def.score.equals("bank"); sideNames = bank ? new String[] {S.t("الفريق كله")} : names; sideWho = GamePeople.table(null, eng.sides, 0); score = new GameScore(eng.sides); screen = end ? Screen.BOARD : s.step == 2 ? Screen.REVEAL : Screen.ASK;
            if (kind.equals("draw")) { boolean second = s.step > 0; if (second) { eng.reveal(); eng.next(); def.items.get(0).word = say(S.tv("بيت")); def.items.get(0).answers.set(0, S.tv("بيت")); } int[] n = {0, 1, 4, 7, 9}; strokes = HowToShow.ink(second ? HowToShow.HOUSE : HowToShow.SUN, second ? s.step == 1 && b == 0 ? 2 : 4 : n[Math.min(b, 4)]); }
            if (kind.equals("buzz")) { if (sent) eng.buzz(0, 0); if (s.step == 2) eng.judgeBuzz(true); }
            else { if (sent || s.step == 1 && b > 0) showAnswer(kind, 1, true); if (sent) showAnswer(kind, 0, true); if (s.step == 2) { showAnswer(kind, 2, false); eng.reveal(); } }
            if (s.step == 2) sync(); draw();
        } finally { def = d; eng = g; screen = on; sideNames = sn; sideWho = sw; strokes = st; back.run(); }
    }
    /** what one of the three sends: the first one is the fastest and right, the second is right too, the third is not (or the farthest from the number) */
    private void showAnswer(String kind, int p, boolean ok) {
        GameDef.Item it = eng.item(); Object a;
        switch (kind) {
            case "choose": case "odd": a = ok ? it.a : 0; break; case "tf": a = ok; break; case "vote": a = p == 1 ? 2 : 1; break; case "order": case "pairs": a = ok ? new int[] {2, 0, 1} : new int[] {0, 1, 2}; break;
            case "closest": a = Double.parseDouble(HowToShow.written("closest")[p]); break; default: a = ok ? it.answers.get(0) : "؟!";
        }
        eng.answer(p, a, p == 0 ? 0 : 6000);
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step < 2 && eng == null) showBar(def.seconds * 1000L, ms); }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; board = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("افتح الغرفة")); break;
            case LOBBY: drawPhoneLobby(def.minPlayers, def.maxPlayers); break;
            case ASK: drawRound(false); break;
            case REVEAL: drawRound(true); break;
            case BOARD:
                gameGround(); scores(S.t("الترتيب"), S.t("السؤال %s من %s", num(eng.index + 1), num(eng.total())), score, sideNames, sideWho, true, -1);
                hints(S.t("اختيار"), eng.index + 1 >= eng.total() ? S.t("النتيجة النهائية") : S.t("السؤال الجاي"), S.t("رجوع"), S.t("إيقاف مؤقت")); break;
            default: { int[][] w = new int[sideWho.length][]; for (int i = 0; i < w.length; i++) w[i] = new int[] {sideWho[i]}; finale(score, sideNames, w, null, sel); }
        }
    }
    /** half of the time is over and the item has a clue */
    private boolean clue(GameDef.Item it) { return eng.def.hints && it.hint != null && !it.t.equals("buzz") && age() > eng.def.seconds * 500L; }

    /** a line on top (which question, then who was right), the question on its card with the time under it, the answers, and the players in a row when there is room */
    private void drawRound(boolean reveal) {
        GameDef.Item it = eng.item(); boolean buzz = it.t.equals("buzz"), spoke = buzz && eng.buzzer >= 0 && !reveal; int n = it.o == null ? 0 : it.o.size();
        int won = -1; if (buzz && reveal) for (int p = 0; p < eng.players; p++) if (eng.rightOf(p)) won = p;   // the one who pressed first and was right
        String meta = S.t("السؤال %s من %s", num(eng.index + 1), num(eng.total()));
        if (it.t.equals("draw")) drawing(it, reveal); else {
            gameGround(); String big = reveal ? result(it) : clue(it) ? S.t("تلميح: %s", it.hint.get(en)) : meta;
            root.addView(text(big, fitLine(big, 48, reveal ? 1728 : 1180), GameLook.LAMP, true), at(reveal ? 1728 : 1180, 70, 96, 70));
            if (!reveal && !buzz) { String s = it.t.equals("vote") ? S.t("صوّت %s من %s", num(eng.answeredCount()), num(eng.players)) : S.t("أجاب %s من %s", num(eng.answeredCount()), num(eng.players)); TextView t = text(s, fitLine(s, 44, 520), GameLook.WHITE, false); t.setGravity(Gravity.CENTER_VERTICAL | Gravity.END); t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); t.setSingleLine(true); root.addView(t, atEnd(530, 70, 96, 70)); }
            String words = it.t.equals("blank") ? fill(q(), reveal, it) : q(); root.addView(card(words, 78, GameLook.CARD, 1728, 246, 2), at(1728, 246, 96, 146));
            if (!reveal) time(96, 1728, 404, eng.def.seconds * 1000L);
            switch (it.t) {
                case "choose": case "odd": { String[] o = new String[n]; for (int i = 0; i < n; i++) o[i] = it.o.get(i).get(en); stamps(o, it.a, reveal); break; }
                case "tf": stamps(new String[] {S.t("صح"), S.t("غلط")}, it.tf ? 0 : 1, reveal); n = 2; break;
                case "order": list(it, reveal); break;
                case "pairs": pairs(it, reveal); n = 0; break;
                case "vote": if (reveal) { String[] v = new String[eng.players]; for (int i = 0; i < v.length; i++) v[i] = num(eng.votesFor(i)); people(all(), 96, 1728, 800, 300, GamePeople.CALM, p -> eng.topVoted().contains(p), null, v); } break;
                case "buzz": if (spoke) { speaks(S.t("الجواب عند"), names[eng.buzzer], who[eng.buzzer][0], GamePeople.THINK, playerColour(eng.buzzer), 260, 460, 1400, 240); middleLine(S.t("جاوب صح؟"), 740); } else if (!reveal) middleLine(S.t("اضغطوا زر أنا في جوالاتكم، وأسرعكم يجاوب"), 540); else { if (!it.answers.isEmpty()) answerCard(it.answers.get(0)); if (won >= 0) speaks(S.t("صح عليك"), names[won], who[won][0], GamePeople.WON, playerColour(won), 460, 726, 1000, 210); } break;
                default:   // word, blank, closest
                    if (reveal) answerCard(it.t.equals("closest") ? digits(trim(it.num)) + (it.unit.isEmpty() ? "" : " " + it.unit) : it.answers.get(0)); else middleLine(it.t.equals("closest") ? S.t("اكتبوا الرقم من جوالاتكم") : S.t("اكتبوا الإجابة من جوالاتكم"), 540);
            }
            boolean room = n != 3 && n < 5 && !spoke && won < 0 && !it.t.equals("pairs") && !(reveal && it.t.equals("vote"));   // three rows of answers, or two facing columns, leave no room for the people
            if (room) row(p -> reveal ? eng.rightOf(p) : buzz ? !eng.lockedOut(p) : eng.hasAnswered(p));
        }
        hints(S.t("اختيار"), reveal ? S.t("الترتيب") : spoke ? S.t("صح") : S.t("كفاية، نشوف النتيجة"), spoke ? "▼" : S.t("رجوع"), spoke ? S.t("غلط") : S.t("إيقاف مؤقت"));
    }
    /** the statement of a blank: the dashed box, or the answer in its place once revealed */
    private String fill(String s, boolean reveal, GameDef.Item it) { return reveal ? s.replace("___", it.answers.get(0)) : s; }
    private void middleLine(String s, float y) { root.addView(centered(s, fitLine(s, 62, 1728), GameLook.WHITE, true), at(1728, 100, 96, y)); }
    private void answerCard(String s) { root.addView(card(s, 120, GameLook.GOLD, 1728, 230, 1), at(1728, 230, 96, 470)); }

    /** the answers: while asking all plain; revealed the right one saffron and the others pale */
    private void stamps(String[] o, int right, boolean reveal) {
        for (int i = 0; i < o.length; i++) {
            float[] r = EngineLayout.rect(i, o.length);
            root.addView(choice(tab(i), digits(o[i]), !reveal ? STAMP : i == right ? STAMP_RIGHT : STAMP_WRONG, r[2], r[3]), at(r[2], r[3], r[0], r[1]));
        }
    }
    /** an order item: the things as they were shown, and once revealed numbered in the right order */
    private void list(GameDef.Item it, boolean reveal) {
        int n = it.o.size(); int[] sh = eng.shown();
        for (int k = 0; k < n; k++) { float[] r = EngineLayout.rect(k, n); root.addView(choice(reveal ? num(k + 1) : tab(k), digits(it.o.get(reveal ? k : sh[k]).get(en)), STAMP, r[2], r[3]), at(r[2], r[3], r[0], r[1])); }
    }
    /** two columns that face each other down the whole page: the numbered things, and what fits them with its letter; once revealed each stands beside its own with the letter it had, joined in saffron */
    private void pairs(GameDef.Item it, boolean reveal) {
        int n = it.pairs.size(); int[] sh = eng.shown(), was = new int[n]; for (int k = 0; k < n; k++) was[sh[k]] = k; float h = EngineLayout.pairH(n), w = EngineLayout.PAIR_W, end = EngineLayout.RIGHT - w;
        for (int k = 0; k < n; k++) {
            float y = EngineLayout.PAIR_TOP + k * h; String a = it.pairs.get(k)[0].get(en), b = it.pairs.get(reveal ? k : sh[k])[1].get(en);
            if (reveal) { View join = new View(this); join.setBackground(round(GameLook.GOLD, 0)); root.addView(join, at(end - EngineLayout.LEFT - w + 40, 20, EngineLayout.LEFT + w - 20, y + h / 2 - 10)); }
            root.addView(choice(num(k + 1), digits(a), reveal ? STAMP_RIGHT : STAMP, w, h, 0, 76), at(w, h, EngineLayout.LEFT, y)); root.addView(choice(tab(reveal ? was[k] : k), digits(b), reveal ? STAMP_RIGHT : STAMP, w, h, 0, 76), at(w, h, end, y));
        }
    }
    private static String trim(double v) { return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.valueOf(v); }
    private void drawing(GameDef.Item it, boolean reveal) {
        int d = eng.drawer(); paper(strokes);
        if (reveal) { line(result(it), 48, GameLook.LAMP, 92, 80); root.addView(card(it.word.get(en), 110, GameLook.GOLD, ROOM, 230, 2), at(ROOM, 230, LEFT, 176)); }
        else { drawer(d); time(1004, ROOM, 922, eng.def.seconds * 1000L); }
        guessers(d, p -> reveal ? eng.rightOf(p) : eng.hasAnswered(p), null);
    }
    /** after the round: who was right */
    private String result(GameDef.Item it) {
        List<Integer> r = new ArrayList<>(); for (int p = 0; p < eng.players; p++) if (eng.rightOf(p)) r.add(p);
        return it.t.equals("vote") ? (eng.topVoted().isEmpty() ? S.t("ما أحد صوّت") : S.t("الأكثر: %s", names[eng.topVoted().get(0)])) : r.isEmpty() ? S.t("ما أحد جاوب صح") : S.t("جاوب صح: %s", join(r));
    }
}
