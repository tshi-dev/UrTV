package sa.urtv.screensaver;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import sa.urtv.screensaver.games.link.LinkClue;
import sa.urtv.screensaver.games.link.LinkGame;
import sa.urtv.screensaver.games.link.LinkPicks;

/**
 * «الكلمة المخفية» (docs/GAMES-NEW.md): 25 word cards on a table seen from above. Each team's captain alone sees which words are their team's and gives one word and a number; the team opens the
 * words, and an agent's card is laid over each. Two teams of 4 to 10 people, or everybody together against the clock (2 or more).
 * With phones the key is on the captains' phones only, where the clue is typed or its number chosen, and the team points at words on theirs before one is opened (LinkPicks). With one remote the
 * captain takes it while the others cover their eyes, sees the key on the TV, picks the number, and OK hides it. The switch between the two keeps the board. The rules and the words are LinkGame
 * and LinkClue (no Android) and the bundled list assets/games/link.gb, what lies on the table is LinkTable; no word comes back on this TV before the others were there.
 */
public class LinkActivity extends PartyActivity {
    /** LEARN: the three pictures, once; PASS: the remote goes to the captain; KEY: the captain alone; PLAY: the board; TURN: what the last word was; BOARD: the whole key at the end */
    private enum Screen { SETUP, LEARN, LOBBY, PASS, KEY, PLAY, TURN, BOARD, END }
    static final long KEY_MS = 60_000, TURN_MS = 4_000, BLACK_MS = 2_400;
    /** what a phone of the team sends beside a word's number */
    static final int OPEN = 25, STOP = 26;
    private static final int[] TURN_CLOCK = {0, 60, 90, 120}, RACE = {180, 300, 480, 0};
    private Screen screen = Screen.SETUP; private LinkTable table; private final LinkPicks picks = new LinkPicks();
    private List<String[]> bank; private LinkGame game; private int number, last = -1, dealt = -1; private final LinkCaptains caps = new LinkCaptains(); private final int[] captains = caps.seat; private String said = "", next = "";
    /** the boards these people have played, who starts the next one, and what each team has won */
    private int nth, first; private final int[] wins = new int[2];
    /** the clock: what is left, when it was looked at last, and its words on the screen */
    private long left, seen, blackAt; private TextView clock;

    @Override protected String id() { return "link"; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LEARN && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected String namesKind() { return chips != null && together() ? null : "teams"; }
    @Override protected int namesCount() { return 2; }
    /** two or three phones came in with «فريقين» picked: this round is played together, and what was picked stays as it is (R-1840) */
    private boolean few;
    private boolean together() { return !posing() && (chips.picked("kind") == 1 || few && screen != Screen.SETUP); }
    private int least() { return together() ? LinkGame.MIN_TOGETHER : LinkGame.MIN_PLAYERS; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = LinkGame.parse(GameBundles.load(this, "link")); table = new LinkTable(scene, scale);
        chips = new GameChips();
        modeChip(chips, 1);
        chips.add("kind", S.t("اللعب"), new String[] {S.t("فريقين"), S.t("كلكم ضد الوقت")}, 0);
        chips.add("words", S.t("الكلمات"), new String[] {S.t("للكل"), S.t("للأطفال")}, 0);
        chips.add("clock", S.t("وقت الدور"), new String[] {S.t("بدون وقت"), S.t("دقيقة واحدة"), S.t("دقيقة ونص"), S.t("دقيقتين")}, 0);
        chips.add("race", S.t("الوقت كله"), new String[] {S.t("%s دقائق", num(3)), S.t("%s دقائق", num(5)), S.t("%s دقائق", num(8)), S.t("بدون وقت")}, 1);
        chips.add("open", S.t("فتح الكلمة"), new String[] {S.t("إذا اتفقتوا"), S.t("أي واحد يفتح")}, 0);
        remembered(soundChip(chips));
        int people = getIntent().getIntExtra(PlayRule.PEOPLE, 0); if (people > 0 && people < LinkGame.MIN_PLAYERS) chips.get("kind").picked = 1;   // «وش نلعب؟» offers it to two or three as well: they play it together
        rows();
    }
    /** the two clocks take turns in one place; who opens a word is a matter of the phones */
    private void rows() { chips.hide("clock", together()); chips.hide("race", !together()); chips.hide("open", remoteOn(chips), S.t("من اللوحة، بالريموت")); }
    @Override protected void onDestroy() { super.onDestroy(); if (table != null) table.close(); }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (game != null) { List<String> r = new ArrayList<>(); for (String[] w : game.words) r.add(w[0]); Collections.reverse(r); GamePrefs.remember(this, id(), r, bank.size()); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }
    private String word(int i) { return en ? game.words.get(i)[1] : game.words.get(i)[0]; }
    private String colour(int team) { return team == LinkGame.TEAM1 ? S.t("كلمات فريقك بالأزرق") : S.t("كلمات فريقك بالأحمر"); }
    private String wordsLeft(int n) { return n == 0 ? S.t("كشفوا كل كلماتهم") : n == 1 ? S.t("باقي كلمة وحدة") : n == 2 ? S.t("باقي كلمتين") : S.t("باقي %s كلمات", num(n)); }
    private String triesLeft() { int n = game.guessesLeft; return game.open() ? S.t("افتحوا قد ما تبون") : n == 1 ? S.t("آخر محاولة") : n == 2 ? S.t("باقي محاولتين") : S.t("باقي %s محاولات", num(n)); }
    private String numberWord(int n) { return n == LinkGame.UNLIMITED ? S.t("مفتوح") : num(n); }

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    /** the three pictures were seen on this TV: they come by themselves once. A name of their own: a game's id is marked the moment «ابدأ» is pressed (GameActivity.keySetup), before they would show */
    private static final String TAUGHT = "link.pictures";
    /** new people, or the same ones who chose something else: nobody has won yet and any team may start */
    private void anew() { nth = first = wins[0] = wins[1] = 0; if (GamePrefs.learnt(this, TAUGHT)) start(); else go(Screen.LEARN); }
    private void start() {
        keep(); game = null; few &= screen == Screen.END;   // «العب من جديد» on the remote: the same few people
        if (bank == null) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        if (remoteOn(chips)) { closePhones(); sides(); begin(); return; }
        if (allHere() && phones.room.count() >= LinkGame.MIN_TOGETHER) { withPhones(); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        wood();
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        if (takeSeats(LinkGame.MIN_TOGETHER, LinkGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")) != null) withPhones();
    }
    private void withPhones() { few = LinkGame.tooFew(chips.picked("kind") == 0, phones.room.count()); seats(); begin(); }
    /** the phones lie on the same table: one brown to the very edges of the screen */
    private void wood() { phones.room.ground(GameLook.LINK_WOOD[1], GameLook.LINK_WOOD[1]); }
    /** who sits where with one remote */
    private void sides() { names = together() ? new String[] {S.t("كلكم سوا")} : teamNames(2); who = cast(names.length, false); }
    /** the phones take the teams in turn, and each new board has the next captain (LinkCaptains) */
    private void seats() {
        wood(); sides(); int n = phones.room.count(), t2 = names.length; who = new int[t2][]; caps.room(phones.room);
        for (int t = 0; t < t2; t++) { who[t] = new int[Math.min(3, (n + t2 - 1 - t) / t2)]; for (int k = 0; k < who[t].length; k++) who[t][k] = phones.room.look(t + t2 * k); }
    }
    private void begin() { caps.round(nth, names.length); deal(first); }
    /** the 25 words of a new board: none that this TV has had, as long as there are others; `starts`: the team that begins, 0 for either */
    private void deal(int starts) {
        picks.clear(); game = new LinkGame(LinkGame.pick(chips.picked("words") == 1 ? LinkGame.kids(bank) : bank, GamePrefs.recent(this, id()), rnd), rnd, starts, together());
        keep(); last = dealt = -1; blackAt = 0; first = game.other(game.starter); left = 1000L * RACE[chips.picked("race")]; fill(); turn();
    }

    // ---- the switch: the same board; only the captain's part is asked the new way
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {least(), LinkGame.MAX_PLAYERS}; }
    @Override protected String placeFor(int i) { return i < least() && names.length > 0 ? names[i % names.length] : null; }
    @Override protected void onSwitched(String[] in) {
        cancelHandOver(); picks.clear(); if (in != null) seats();
        if (game.phase == LinkGame.Phase.CLUE) turn(); else { if (onPhones()) captains(); screen = game.phase == LinkGame.Phase.END ? Screen.BOARD : Screen.PLAY; mark(); sel = 12; sendCards(); }
    }
    /** a key page that was up when the round was paused is behind the cover again */
    @Override protected void onPauseChanged(boolean paused, long now) { super.onPauseChanged(paused, now); seen = 0; if (!paused && screen == Screen.KEY && (!onPhones() || caps.in(phones.room))) turn(); }   // a switch to the phones comes through here first: their captains are chosen in onSwitched, and the clock never counts the pause

    // ---- a turn
    /** the team's captain gives the clue: on their phone, or with the remote in their hand while the others cover their eyes. A team with no phone left passes the remote. */
    private void turn() {
        if (onPhones()) { captains(); sendCards(); if (captains[game.turn - 1] >= 0) { go(Screen.PLAY); return; } }
        screen = Screen.PASS; number = 2; final LinkGame g = game; String t = names[game.turn - 1];
        handOver(together() ? S.t("الكابتن") : nth > 0 && game.clues < 2 ? S.t("كابتن جديد من %s", t) : S.t("كابتن %s", t), null, null, () -> { if (g == game && game.phase == LinkGame.Phase.CLUE) go(Screen.KEY); });
    }
    /** from what happened to the next clue: the captain has the card since the turn ended and may be writing on it, so it is not sent again (R-1608) */
    private void onward() { if (onPhones() && !captains() && captains[game.turn - 1] >= 0) go(Screen.PLAY); else turn(); }
    /** who the captains are now (LinkCaptains); true when one of them changed */
    private boolean captains() { return caps.settle(game.phase == LinkGame.Phase.CLUE ? game.turn - 1 : -1, System.currentTimeMillis()); }
    private int teamOf(int seat) { return names.length == 1 ? LinkGame.TEAM1 : 1 + seat % 2; }
    /** the phones that point at words now: of the team whose turn it is, awake, and they never saw the key */
    private List<Integer> guessers() { List<Integer> r = new ArrayList<>(); for (int s = 0; s < phones.room.count(); s++) if (teamOf(s) == game.turn && s != captains[game.turn - 1] && !caps.knows(s) && phones.room.connected(s)) r.add(s); return r; }
    private static final int[] NUMBERS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 0, LinkGame.UNLIMITED}, TOUCH = new int[STOP + 1];
    static { for (int i = 0; i < TOUCH.length; i++) TOUCH[i] = i; }
    /** every phone gets what its role needs: the captains the key (the one whose turn it is also the clue), the team's other phones the words to touch */
    private void sendCards() {
        if (!onPhones()) return;
        if (game.phase == LinkGame.Phase.END) { phones.room.waitAll(S.p("شوفوا التلفزيون")); return; }
        String[] cells = new String[LinkGame.CELLS]; for (int i = 0; i < cells.length; i++) cells[i] = word(i);
        for (int s = 0; s < phones.room.count(); s++) {
            int team = teamOf(s); boolean mine = game.turn == team, clue = game.phase == LinkGame.Phase.CLUE;
            if (s == captains[team - 1]) {
                String note = mine ? clue ? S.p("كلمة وحدة تربط كلماتكم، وكم كلمة؟") : S.p("فريقك يختار، لا تلمّح") : S.p("دور %s", phoneName(names[game.turn - 1]));
                phones.room.card(s, GamePhoneRoom.KEY, S.both(() -> colour(team)), game.keyString(), note, cells, mine && clue ? NUMBERS : new int[0], -1, table(team)); caps.tell(s);
            } else if (mine && !clue && caps.knows(s)) phones.room.hold(s, S.p("شفت المفتاح، خلّ فريقك يخمّن"));
            else if (mine && !clue) phones.room.card(s, GamePhoneRoom.KEYS, phoneName(names[team - 1]), S.both(this::clueWords), S.both(this::triesLeft), cells, TOUCH, -1, marks(s));
            else phones.room.hold(s, mine ? S.p("الكابتن يفكر في كلمة") : S.p("دور %s", phoneName(names[game.turn - 1])));
        }
    }
    /** what the page draws round the words: which are open, whose turn it is, who starts; the words stand as on the TV, whatever language the phone reads */
    private String table(int team) { return "{\"lk\":" + team + ",\"o\":\"" + game.openString() + "\",\"st\":" + game.starter + (rtl ? "" : ",\"ltr\":1") + "}"; }
    /** the same for a phone that points: where the others point (their characters and colours), its own word, and whether it can be opened or the turn ended */
    private String marks(int seat) {
        StringBuilder p = new StringBuilder(); int mine = picks.of(seat);
        for (int s : guessers()) if (picks.of(s) >= 0) p.append(p.length() > 0 ? "," : "").append("{\"c\":").append(picks.of(s)).append(",\"p\":\"").append(GamePeople.id(phones.room.look(s))).append("\",\"k\":").append(phones.room.color(s)).append('}');
        List<Integer> miss = mine < 0 || !agree() ? new ArrayList<>() : picks.missing(seat, guessers()); StringBuilder n = new StringBuilder(); for (int s : miss) n.append(n.length() > 0 ? ", " : "").append(phones.room.name(s));
        String t = table(teamOf(seat)); return t.substring(0, t.length() - 1) + ",\"m\":[" + p + "],\"me\":" + mine + ",\"go\":" + (mine >= 0 && miss.isEmpty() ? 1 : 0) + (miss.isEmpty() ? "" : ",\"w\":" + GamePhoneRoom.esc(S.p("باقي %s", n.toString()))) + ",\"e\":" + (game.mayStop() ? 1 : 0) + "}";
    }
    private boolean agree() { return chips.picked("open") == 0; }
    private void pointed() { for (int s : guessers()) phones.room.more(s, marks(s)); }
    private String clueWords() { return (game.clueWord.isEmpty() ? S.t("العدد") : game.clueWord) + "  " + numberWord(game.clueNumber); }
    private void clue(int n, String w) { if (!game.clue(n, w)) return; turned(); last = -1; picks.clear(); fill(); sendCards(); go(Screen.PLAY); sel = 12; redraw(); }
    /** the team opened word `i` (from a phone or the remote), or ends its turn (`CELLS`); false when it did not count */
    private boolean pick(int i) {
        int t = game.turn;
        if (i == LinkGame.CELLS) { if (!game.mayStop()) { toast(S.t("افتحوا كلمة أول")); return false; } said = together() ? S.t("كلمة جديدة من الكابتن") : S.t("%s خلّصوا دورهم", names[t - 1]); last = -1; game.pass(); } else {
            if (!game.guess(i)) return false; last = dealt = i; int k = game.key[i]; effect(GameSounds.FLIP);
            said = k == LinkGame.END ? S.t("الكلمة الممنوعة: %s!", word(i)) : k == t ? S.t("صح! كلمة %s لكم", word(i)) : k == LinkGame.NONE ? S.t("كلمة %s ما هي لأحد", word(i)) : S.t("كلمة %s من كلمات %s", word(i), names[k - 1]);
        }
        picks.clear();
        if (game.phase == LinkGame.Phase.END) { over(); return true; }
        if (last >= 0 && game.key[last] == t) play(QuizSound.CHIME);   // a wrong word is silent
        if (game.phase == LinkGame.Phase.GUESS) { sendCards(); redraw(); return true; }
        ended(); return true;
    }
    /** the turn is over: what happened stays on the table for a moment, the next captain knows already */
    private void ended() { fill(); next = together() ? S.t("نفس الكابتن، تلميح جديد") : S.t("الدور على %s", names[game.turn - 1]); if (onPhones()) { captains(); sendCards(); } go(Screen.TURN); }
    private void over() {
        nth++; if (game.winner > 0 && !together()) wins[game.winner - 1]++;
        if (game.winner > 0) play(QuizSound.FANFARE); if (game.lostByEnd) blackAt = System.currentTimeMillis();
        keep(); sendCards(); go(Screen.BOARD);
    }

    // ---- the clock
    private boolean timed() { return together() ? RACE[chips.picked("race")] > 0 : TURN_CLOCK[chips.picked("clock")] > 0; }
    /** a team's time begins anew for its clue and for its words; together there is one time for everything */
    private void fill() { if (!together()) left = 1000L * TURN_CLOCK[chips.picked("clock")]; seen = 0; }
    /** it runs while a clue is thought of and while words are opened, never behind a cover, a pause or a result; true when it has just run out */
    private boolean ran(long now) {
        boolean runs = timed() && (screen == Screen.KEY || screen == Screen.PLAY); long was = seen; seen = runs ? now : 0; if (!runs || was == 0) return false;
        left -= Math.max(0, Math.min(1000, now - was)); if (clock != null) clock.setText(clockWords());
        return left <= 0;
    }
    private String clockWords() { long s = Math.max(0, (left + 999) / 1000); return digits(s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60); }
    private void timeOver() {
        cancelHandOver(); picks.clear(); last = -1; said = S.t("خلص الوقت");
        if (together()) { game.timeUp(); over(); return; }
        game.pass(); ended();
    }

    @Override protected void onTick(long now) {
        if (blackAt != 0 && screen == Screen.BOARD && now - blackAt >= BLACK_MS) { blackAt = 0; redraw(); }
        if (game == null) return;
        if (ran(now)) { if (screen == Screen.PLAY && onPhones() && heard()) return; timeOver(); return; }   // what the phones sent before the end counts (R-1607)
        if (screen == Screen.KEY) { if (age() >= KEY_MS) turn(); return; }   // a key left on the screen hides by itself
        if (!onPhones() || screen != Screen.PLAY && screen != Screen.TURN) return;
        if (captains()) { if (game.phase == LinkGame.Phase.CLUE && screen == Screen.PLAY) turn(); else { sendCards(); redraw(); } return; }
        if (game.phase == LinkGame.Phase.CLUE) {
            int cap = captains[game.turn - 1]; if (cap >= 0 && phones.room.replied(cap)) heard(cap); else if (screen == Screen.TURN && age() >= TURN_MS) onward();
            return;
        }
        heard();
    }
    /** what the phones sent: the captain's clue, or where the team points; true when it gave the clue, opened a word or ended the turn */
    private boolean heard() {
        if (game.phase == LinkGame.Phase.CLUE) { int cap = captains[game.turn - 1]; if (cap >= 0 && phones.room.replied(cap)) heard(cap); return game.phase != LinkGame.Phase.CLUE; }
        if (game.phase != LinkGame.Phase.GUESS) return false;
        boolean moved = false;
        for (int s : guessers()) for (int a : phones.room.take(s)) {
            if (a < LinkGame.CELLS) { if (!game.shown[a]) { picks.point(s, a); moved = true; } }
            else if (a == STOP) { if (game.mayStop()) return pick(LinkGame.CELLS); }
            else if (picks.opens(s, guessers(), agree())) return pick(picks.of(s));
        }
        int here = guessers().hashCode(); if (here != awake) { awake = here; moved = true; }   // somebody fell asleep or came back: nobody waits for a phone that is not there
        if (moved) { pointed(); came(); redraw(); }
        return false;
    }
    private int awake;
    /** the captain's phone sent the number, and perhaps the word */
    private void heard(int cap) {
        int n = phones.room.reply(cap); String[] t = phones.room.typed(cap); String w = t == null ? "" : t[0]; LinkClue.Say say = w.isEmpty() ? LinkClue.Say.FINE : LinkClue.check(w, game);
        if (say == LinkClue.Say.ON_BOARD) phones.room.again(cap, S.p("هالكلمة على اللوحة، اختر غيرها")); else if (say == LinkClue.Say.TWO_WORDS) phones.room.again(cap, S.p("كلمة وحدة بس")); else if (say == LinkClue.Say.EMPTY) phones.room.again(cap, S.p("اكتب كلمة فيها حروف")); else clue(n, w);
    }
    @Override protected void onEndRound() { if (screen == Screen.BOARD) { go(Screen.END); return; } if (game != null) { cancelHandOver(); game.finish(); keep(); sendCards(); go(Screen.BOARD); } }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) anew(); return;
            case LEARN: if (back) go(Screen.SETUP); else if (ok) { GamePrefs.setLearnt(this, TAUGHT); start(); } return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case KEY:
                if (back) turn(); else if (ok) clue(NUMBERS[number - 1], ""); else if (dx != 0 || dy != 0) { mark(); int v = Math.max(1, Math.min(NUMBERS.length, number + (dx != 0 ? dx : -dy))); if (v != number) { number = v; redraw(); } }
                return;
            case PLAY:   // the board by the remote; with phones too, for a team whose phones are gone
                if (back) { openPause(); return; }
                if (game.phase != LinkGame.Phase.GUESS) { if (ok && untouched()) deal(game.starter); return; }
                if (ok) { pick(sel); return; }
                int to = sel; if (sel == LinkGame.CELLS) { if (dy > 0) to = 3; } else if (dy < 0 && sel < 5) to = LinkGame.CELLS; else if (dy != 0) { int v = sel + 5 * dy; if (v >= 0 && v < LinkGame.CELLS) to = v; } else if (dx != 0 && sel % 5 + dx >= 0 && sel % 5 + dx < 5) to = sel + dx;
                if (to != sel) { sel = to; redraw(); }
                return;
            case TURN: if (back) openPause(); else if (ok) onward(); return;
            case BOARD: if (back) openPause(); else if (ok) { if (blackAt != 0) { blackAt = 0; redraw(); } else go(Screen.END); } return;
            case END: keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return;
            default:
        }
    }
    /** no clue was given yet: another 25 words cost nobody anything (only where nobody saw a key on the TV) */
    private boolean untouched() { return onPhones() && game.phase == LinkGame.Phase.CLUE && game.clues == 0; }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a board that is only for show

    @Override protected int[][] howtoRemote() { return new int[][] {{1400, 2600}, {1300, 800, 800, 1600}, {900, 900, 800, 1100, 2300}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        LinkGame g = game; Screen on = screen; int nr = number, la = last, de = dealt, k = sel, b = s.beat; long le = left, bl = blackAt; TextView ck = clock; String[] n = names; int[][] w = who; boolean ph = s.way.equals(HowToScript.PHONES);
        try {
            names = teamNames(2); who = cast(2, false); last = dealt = -1; blackAt = 0; left = 1000L * TURN_CLOCK[chips.picked("clock")]; number = 1; sel = 12;
            List<String[]> words = new ArrayList<>(); for (String x : HowToShow.BOARD) words.add(new String[] {S.tv(x), S.tv(x), "", ""});
            game = new LinkGame(words, new java.util.Random(1), LinkGame.TEAM1, false); System.arraycopy(HowToShow.KINDS, 0, game.key, 0, LinkGame.CELLS); int two = HowToShow.LINKED.length;
            if (!ph && s.step == 0 && b == 0) { showHand(S.t("كابتن %s", names[0]), null, null); v.remote(HowToScene.NONE); return; }
            screen = ph || s.step == 2 || s.step == 1 && b == 3 ? Screen.PLAY : Screen.KEY; if (screen == Screen.KEY && s.step == 1 && b > 0) number = two;
            if (s.step == 2 || ph && s.step == 1 && b == 4 || !ph && s.step == 1 && b == 3) game.clue(two, ph ? S.tv(HowToShow.SEA) : "");
            if (s.step == 2) { int open = b == 0 ? 0 : b < 3 ? 1 : 2; for (int i = 0; i < open; i++) game.guess(HowToShow.LINKED[i]); sel = HowToShow.LINKED[b < 2 ? 0 : 1]; }
            if (s.step == 2 && b == 4) { for (int i = 0; i < LinkGame.CELLS; i++) if (game.key[i] == LinkGame.TEAM1) game.shown[i] = true; game.winner = LinkGame.TEAM1; game.phase = LinkGame.Phase.END; screen = Screen.BOARD; }
            if (!ph) v.remote(s.step == 1 && b == 1 ? HowToScene.NEXT : s.step == 1 && b == 2 || s.step == 2 && (b == 1 || b == 3) ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; screen = on; number = nr; last = la; dealt = de; sel = k; left = le; blackAt = bl; clock = ck; names = n; who = w; }
    }

    // ---------------------------------------------------------------- the screens
    @Override protected boolean ownGround() { onGround(GameLook.LINK_WOOD[1]); root.setBackground(table.wood()); View sadu = scene.weave("sadu", 36); if (sadu != null) root.addView(sadu, at(-1, 36, 0, 0)); return true; }
    @Override protected void draw() {
        clock = null;
        switch (screen) {
            case SETUP: rows(); setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return;
            case LEARN: page(gameName(), null); learn(); hints(S.t("اختيار"), S.t("يلا نلعب"), S.t("رجوع"), S.t("الإعدادات")); return;
            case LOBBY: drawPhoneLobby(LinkGame.MIN_TOGETHER, LinkGame.MAX_PLAYERS); return;
            case PASS: gameGround(); return;   // under the hand-over
            case KEY:
                board(true); say(S.t("%s. قل كلمة وحدة، وكم كلمة تربط؟", together() ? S.t("كلماتكم بالأزرق") : colour(game.turn)), 46, GameLook.LAMP, 42, 62); stepper();
                hints("◀ ▶", S.t("عدد الكلمات"), S.t("اختيار"), S.t("أخفِ المفتاح وابدأوا")); return;
            case PLAY: play(); return;
            case TURN: board(false); say(said, 56, GameLook.LAMP, 46, 80); say(next, 44, GameLook.WHITE, 126, 64); hints(S.t("اختيار"), S.t("كمّلوا"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case BOARD: finished(); return;
            default: end();
        }
    }
    private void play() {
        board(false); String t = names[game.turn - 1];
        if (game.phase == LinkGame.Phase.CLUE) {
            int cap = onPhones() ? captains[game.turn - 1] : -1; boolean named = cap >= 0 || showing();
            speaks(named ? S.t("الكابتن: كلمة وحدة، وكم كلمة تربط؟") : "", showing() ? S.t("سارة") : cap >= 0 ? phones.room.name(cap) : game.clues == 0 && !together() ? S.t("%s يبدأون، ولهم %s كلمات", t, num(9)) : S.t("دور %s", t),
                cap >= 0 ? phones.room.look(cap) : who[game.turn - 1][0], GamePeople.THINK, GameLook.LINK_KIND[game.turn][0], BOARD_X, 36, 1320, 156);
            if (untouched()) hints(S.t("اختيار"), S.t("كلمات ثانية"), S.t("رجوع"), S.t("إيقاف مؤقت")); else hints(S.t("رجوع"), S.t("إيقاف مؤقت")); return;
        }
        String l = S.t("خلّصنا"); speaks(S.t("اختاروا كلمة") + S.sep() + triesLeft(), t, who[game.turn - 1][0], GamePeople.THINK, GameLook.LINK_KIND[game.turn][0], 1920 - BOARD_X - 8 - 590, 36, 590, 156);
        slip(); boolean here = sel == LinkGame.CELLS; TextView p = centered(l, fitLine(l, 44, 220), here ? GameLook.WORD : GameLook.WHITE, true); p.setSingleLine(true); p.setBackground(round(here ? GameLook.CARD : GameLook.soft(GameLook.WORD, 0x99), 26)); p.setAlpha(game.mayStop() || here ? 1 : .45f); if (here) { p.setScaleX(1.06f); p.setScaleY(1.06f); }
        root.addView(p, atEnd(236, 108, BOARD_X + 8, 70));
        hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), here ? S.t("خلص دورنا") : S.t("افتح الكلمة"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    /** the captain's clue on a slip of paper: the word when it was typed, and the number */
    private void slip() {
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(table.paper(GameLook.CARD, GameLook.LINK_EDGE, false)); String w = game.clueWord.isEmpty() ? S.t("الكابتن قالها") : game.clueWord, n = numberWord(game.clueNumber); boolean open = game.clueNumber == LinkGame.UNLIMITED; float nw = open ? 150 : 96;
        TextView a = centered(w, fitLine(w, game.clueWord.isEmpty() ? 38 : 58, 440 - nw - 60), GameLook.WORD, true); a.setSingleLine(true); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(440 - nw - 50), -1, Gravity.START); p.setMarginStart(px(18)); p.bottomMargin = px(8); f.addView(a, p);
        TextView b = boxed(n, open ? 40 : 60, GameLook.LINK_KIND[game.turn][3]); b.setBackground(round(GameLook.LINK_KIND[game.turn][0], 20)); p = new FrameLayout.LayoutParams(px(nw), px(92), Gravity.END | Gravity.TOP); p.topMargin = px(18); p.setMarginEnd(px(22)); f.addView(b, p);
        f.setContentDescription(w + " " + n); if (scene.on()) f.setRotation(rtl ? 1.1f : -1.1f); root.addView(f, at(440, 134, BOARD_X + 610, 56));
    }
    private void finished() {
        if (blackAt != 0) { black(); return; }
        board(true); int w = game.winner; boolean won = w > 0;
        say(together() ? won ? S.t("طلعت كل كلماتكم!") : S.t("هالمرة ما ضبطت") : won ? TeamTurnView.to(S.n("الفوز من نصيب %s"), names[w - 1]) : S.t("خلصت اللعبة"), 58, GameLook.LAMP, 46, 80);
        say(game.lostByEnd ? S.t("الكلمة الممنوعة: %s!", word(last)) : game.lostByTime ? S.t("خلص الوقت") : S.t("هذا المفتاح كله"), 42, GameLook.WHITE, 126, 64);
        hints(S.t("اختيار"), S.t("النتيجة النهائية"));
    }
    /** the forbidden word's own moment: its card alone over the dark table, then the whole key */
    private void black() {
        board(false); root.addView(rect(GameLook.soft(GameLook.WORD, 0xEE)), new FrameLayout.LayoutParams(-1, -1)); FrameLayout f = opened(LinkGame.END, 0, word(last), 760, 430, 110); root.addView(f, at(760, 430, 580, 250));
        TextView t = centered(S.t("الكلمة الممنوعة"), 64, GameLook.LAMP, true); root.addView(t, at(1200, 110, 360, 720));
        if (scene.moves) { ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(f, PropertyValuesHolder.ofFloat(View.SCALE_X, 1.5f, 1), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.5f, 1), PropertyValuesHolder.ofFloat(View.ALPHA, 0, 1)); a.setDuration(520); a.setInterpolator(new DecelerateInterpolator()); scene.once(a, () -> { f.setScaleX(1); f.setScaleY(1); f.setAlpha(1); }); }
        dealt = -1;
    }
    private void end() {
        gameGround(); int w = game.winner;
        if (together()) { stage(w > 0 ? S.t("طلعت كل كلماتكم!") : S.t("خلصت اللعبة"), w > 0 ? null : wordsLeft(game.remaining(1)), null, names, new String[] {cluesWord(game.clues)}, new int[] {who[0][0]}, new int[] {1}, new int[] {0}, w > 0, sel); hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد")); return; }
        int a = w != 0 ? w - 1 : game.remaining(1) <= game.remaining(2) ? 0 : 1; boolean tie = w == 0 && game.remaining(1) == game.remaining(2); int[] rank = new int[2]; rank[a] = 1; rank[1 - a] = tie ? 1 : 2;
        stage(S.t("خلصت اللعبة"), w == 0 ? S.t("ما فاز أحد هالمرة") : TeamTurnView.to(S.n("الفوز من نصيب %s"), names[a]), wins[0] + wins[1] > 1 ? names[0] + " " + num(wins[0]) + S.sep() + names[1] + " " + num(wins[1]) : null, names, new String[] {wordsLeft(game.remaining(1)), wordsLeft(game.remaining(2))}, new int[] {who[0][0], who[1][0]}, rank, new int[] {a, 1 - a}, w != 0, sel);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
    private String cluesWord(int n) { return n == 0 ? S.t("بدون تلميحات") : n == 1 ? S.t("تلميح واحد") : n == 2 ? S.t("تلميحين") : n <= 10 ? S.t("%s تلميحات", num(n)) : S.t("%s تلميح", num(n)); }

    // ---- the table
    private static final float BOARD_X = 300, BOARD_Y = 206, CARD_W = 264, CARD_H = 152, SIDE_X = 24, SIDE = 256;
    /** a line over the board, in its middle */
    private void say(String s, float size, int colour, float y, float h) { TextView t = centered(s, fitLine(s, size, 1300), colour, true); t.setSingleLine(true); root.addView(t, at(1320, h, BOARD_X, y)); }

    /** the 25 cards with what lies beside them; `key`: every word in the colour of its kind (the captain alone, or the end) */
    private void board(boolean key) {
        gameGround(); beside(0, key); if (names.length == 2) beside(1, key); else race();
        boolean hide = screen == Screen.KEY, choosing = screen == Screen.PLAY && game.phase == LinkGame.Phase.GUESS; int[] n = new int[4]; View up = null, chosen = null; FrameLayout.LayoutParams at = null, on = null; List<Integer> theirs = choosing && onPhones() ? guessers() : new ArrayList<>();
        for (int i = 0; i < LinkGame.CELLS; i++) {
            int k = game.key[i], person = n[k]++; boolean open = key || game.shown[i], here = choosing && sel == i, now = i == last && screen == Screen.TURN; String s = word(i);
            FrameLayout f = !open ? wordCard(s, here, pointing(i, theirs)) : game.shown[i] ? opened(k, person, s, CARD_W, CARD_H, 48) : told(k, s);
            if (hide && game.shown[i]) f.setAlpha(.32f);
            FrameLayout.LayoutParams p = at(CARD_W, CARD_H, BOARD_X + (i % 5) * CARD_W, BOARD_Y + (i / 5) * CARD_H);
            if (here || now) { f.setScaleX(1.1f); f.setScaleY(1.1f); }
            if (now || i == dealt) { up = f; at = p; } else if (here) { chosen = f; on = p; } else root.addView(f, p);   // two cards can lie over the others at once: the one just opened from a phone and the one the remote stands on
        }
        if (chosen != null) root.addView(chosen, on);
        if (up != null) root.addView(up, at);
        if (dealt >= 0 && up != null) lay(up, dealt); dealt = -1;
    }
    /** whose finger is on word `i`, of the phones that are awake: one that fell asleep does not count, so it is not shown either */
    private List<Integer> pointing(int i, List<Integer> awake) { List<Integer> r = new ArrayList<>(); if (!awake.isEmpty()) for (int s : picks.on(i)) if (awake.contains(s)) r.add(s); return r; }
    /** the card comes from its side of the table and is laid over the word */
    private void lay(View v, int cell) {
        if (!scene.moves) return;
        int k = game.key[cell]; float from = (k == LinkGame.TEAM2 ? 1 : k == LinkGame.TEAM1 ? -1 : 0) * (rtl ? -1 : 1), to = v.getScaleX();
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v, PropertyValuesHolder.ofFloat(View.TRANSLATION_X, px(from * 420), 0), PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, px(from == 0 ? -260 : -70), 0), PropertyValuesHolder.ofFloat(View.ROTATION, from == 0 ? 8 : from * 16, 0), PropertyValuesHolder.ofFloat(View.SCALE_X, 1.35f, to), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.35f, to));
        a.setDuration(480); a.setInterpolator(new DecelerateInterpolator(1.6f)); scene.once(a, () -> { v.setTranslationX(0); v.setTranslationY(0); v.setRotation(0); v.setScaleX(to); v.setScaleY(to); });
    }
    /** a word nobody opened: cream paper, the word large, and (from 1080 up, where it can be read) once more small and turned for who sits across the table; in focus it is white and lifted. `on`: the phones that point at it. */
    private FrameLayout wordCard(String s, boolean here, List<Integer> on) {
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(table.paper(here ? GameLook.WHITE : GameLook.LINK_CARD, GameLook.LINK_EDGE, here)); f.setContentDescription(s); boolean marks = !on.isEmpty(), twice = scale > .99f;
        TextView v = centered(s, fitLine(s, 58, CARD_W - 34), GameLook.WORD, true); v.setSingleLine(true); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, px(96), Gravity.BOTTOM); p.bottomMargin = px(twice ? 12 : 22); f.addView(v, p);
        if (!marks) { if (!twice) return f; TextView t = centered(s, fitLine(s, 24, CARD_W - 60), GameLook.LINK_SMALL, true); t.setSingleLine(true); t.setRotation(180); t.setAlpha(.6f); p = new FrameLayout.LayoutParams(-1, px(36), Gravity.TOP); p.topMargin = px(10); f.addView(t, p); return f; }
        for (int i = 0; i < Math.min(4, on.size()); i++) {
            int seat = on.get(i); FrameLayout c = new FrameLayout(this); c.setBackground(round(phoneColour(seat), 14));
            if (scene.on()) face(c, phones.room.look(seat), GamePeople.CALM, phoneColour(seat), 3, 46); else c.addView(boxed(phones.room.name(seat).substring(0, 1), 32, GameLook.WORD), new FrameLayout.LayoutParams(-1, -1));
            p = new FrameLayout.LayoutParams(px(54), px(48), Gravity.START | Gravity.TOP); p.setMarginStart(px(14 + i * 60)); p.topMargin = px(12); f.addView(c, p);
        }
        return f;
    }
    /** a word whose kind is told and that nobody opened: the whole card in the colour, with the mark */
    private FrameLayout told(int kind, String s) {
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); int[] k = LinkTable.ink(kind); f.setBackground(table.paper(k[0], k[1], false)); f.setContentDescription(s);
        TextView v = centered(s, fitLine(s, 54, CARD_W - 34), k[3], true); v.setSingleLine(true); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, px(96), Gravity.BOTTOM); p.bottomMargin = px(12); f.addView(v, p);
        p = new FrameLayout.LayoutParams(px(34), px(34), Gravity.TOP | Gravity.CENTER_HORIZONTAL); p.topMargin = px(14); f.addView(mark(kind), p); return f;
    }
    private View mark(int kind) { return new View(this) { @Override protected void onDraw(Canvas c) { LinkTable.mark(c, kind, getWidth() / 2f, getHeight() / 2f, getWidth(), new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)); } }; }
    /** the card laid over an opened word, with the word at its foot (null: none) */
    private FrameLayout opened(int kind, int person, String s, float w, float h, float strip) {
        FrameLayout f = new FrameLayout(this); int[] k = LinkTable.ink(kind); if (s != null) f.setContentDescription(s); FrameLayout.LayoutParams p;
        f.setBackground(table.paper(k[0], k[1], false));
        { ImageView v = new ImageView(this); table.card(v, kind, person, w - 8, h - 10, s == null ? 0 : strip); v.setScaleType(ImageView.ScaleType.FIT_XY); p = new FrameLayout.LayoutParams(px(w - 8), px(h - 10), Gravity.TOP | Gravity.CENTER_HORIZONTAL); p.topMargin = px(4); f.addView(v, p); }
        if (s != null) { float z = strip * (strip > 60 ? .66f : .76f); TextView v = centered(s, fitLine(s, z, w - 40), k[3], true); v.setSingleLine(true); p = new FrameLayout.LayoutParams(-1, px(strip + 24), Gravity.BOTTOM); p.bottomMargin = px(strip * .06f - 6); f.addView(v, p); }
        return f;
    }
    private void put(View v, int t, float w, float h, float x, float y) { root.addView(v, t == 0 ? at(w, h, SIDE_X + x, y) : atEnd(w, h, SIDE_X + x, y)); }
    /** a team's side of the table: its name, its cards that are still to be laid, how many, its captain; for the team whose turn it is the clock and the key in its stand */
    private void beside(int t, boolean key) {
        int team = t + 1, n = game.remaining(team); int[] k = LinkTable.ink(team); boolean lit = game.phase != LinkGame.Phase.END && game.turn == team && screen != Screen.TURN || names.length == 1;
        TextView nm = nameIn(names[t], 44, SIDE - 40, lit ? GameLook.WORD : GameLook.WHITE); nm.setBackground(round(lit ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80), 22)); if (!lit) nm.setAlpha(.55f); nm.setContentDescription(names[t] + ": " + wordsLeft(n)); put(nm, t, SIDE, 78, 0, 210);
        for (int i = 0; i < n; i++) { View c = i == n - 1 ? opened(team, 9 - n, null, 212, 126, 0) : new View(this); if (i < n - 1) c.setBackground(table.paper(k[0], k[1], false)); put(c, t, 212, 126, 22, 358 - 7 * i); }
        TextView c = boxed(num(game.remaining(t + 1)), 62, k[3]); c.setBackground(round(k[0], 22)); put(c, t, 100, 92, 22, 500); String of = n == 0 ? S.t("خلصت") : S.t("باقي"); TextView w = centered(of, fitLine(of, 38, 112), GameLook.WHITE, false); w.setSingleLine(true); put(w, t, 116, 92, 130, 500);
        int cap = onPhones() ? captains[t] : -1;
        if (cap >= 0) { FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(round(GameLook.soft(GameLook.WORD, 0x80), 22)); boolean full = scene.on(); if (full) face(f, phones.room.look(cap), lit && !key ? GamePeople.THINK : GamePeople.CALM, 0, 6, 86); float x = full ? 100 : 16, room = SIDE - x - 14;
            String nn = phones.room.name(cap); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(room), px(44), Gravity.START | Gravity.TOP); p.setMarginStart(px(x)); p.topMargin = px(8); TextView a = centered(S.t("الكابتن"), fitLine(S.t("الكابتن"), 30, room), GameLook.LAMP, false); a.setSingleLine(true); f.addView(a, p); p = new FrameLayout.LayoutParams(px(room), px(54), Gravity.START | Gravity.TOP); p.setMarginStart(px(x)); p.topMargin = px(44); f.addView(nameIn(nn, 36, room, GameLook.WHITE), p); put(f, t, SIDE, 104, 0, 606); }
        if (names.length == 2 && lit && timed() && game.phase != LinkGame.Phase.END) clock(t, 716, 68, 52);
        if (key ? t == 0 || names.length == 1 : lit) { View s = new View(this); s.setBackground(table.key(key ? game.key : null, game.starter, rtl)); put(s, t, 184, 172, 36, 792); }
    }
    private void clock(int t, float y, float h, float size) { clock = centered(clockWords(), size, left <= 10_000 ? GameLook.WORD : GameLook.WHITE, true); clock.setSingleLine(true); clock.setBackground(round(left <= 10_000 ? GameLook.LAMP : GameLook.soft(GameLook.WORD, 0x99), 22)); put(clock, t, SIDE, h, 0, y); }
    /** together: the time that is left for everything, and the clues so far */
    private void race() {
        if (timed()) { TextView a = centered(S.t("الوقت"), 40, GameLook.WHITE, false); put(a, 1, SIDE, 60, 0, 214); clock(1, 280, 124, 84); }
        TextView b = centered(S.t("التلميحات"), fitLine(S.t("التلميحات"), 40, SIDE - 20), GameLook.WHITE, false); b.setSingleLine(true); put(b, 1, SIDE, 60, 0, 446); TextView n = boxed(num(game.clues), 72, GameLook.WHITE); n.setBackground(round(GameLook.soft(GameLook.WORD, 0x99), 22)); put(n, 1, SIDE, 116, 0, 512);
        FrameLayout x = opened(LinkGame.END, 0, null, 212, 126, 0); put(x, 1, 212, 126, 22, 690); String s = S.t("ابعدوا عنها"); TextView w = centered(s, fitLine(s, 34, SIDE), GameLook.WHITE, false); w.setSingleLine(true); put(w, 1, SIDE, 56, 0, 824);
    }
    /** how many words the clue links: 1 to 9, none, or as many as they like */
    private void stepper() {
        float each = 92, wide = 180, x = BOARD_X + (1320 - 10 * each - wide) / 2;
        for (int i = 0; i < NUMBERS.length; i++) { int n = NUMBERS[i]; boolean here = i + 1 == number, free = n == LinkGame.UNLIMITED; float w = free ? wide : each; FrameLayout c = new FrameLayout(this); c.setBackground(new android.graphics.drawable.InsetDrawable(round(here ? GameLook.WHITE : GameLook.soft(GameLook.WORD, 0x99), 20), px(5))); int ink = here ? GameLook.WORD : GameLook.WHITE; c.addView(free ? centered(numberWord(n), fitLine(numberWord(n), 38, wide - 30), ink, true) : boxed(num(n), 46, ink), new FrameLayout.LayoutParams(-1, -1)); root.addView(c, at(w, 92, x, 108)); x += w; }
    }
    /** the whole game in three pictures: before the first board on this TV, and behind the «!» */
    private void learn() {
        String[] big = {S.t("الكابتن يشوف المفتاح"), S.t("يقول كلمة وحدة وعدد"), S.t("وأنتم تفتحون الكلمات")}, small = {S.t("وحده يعرف كلمات فريقه"), S.t("كلمة تربط أكثر من كلمة لكم"), S.t("كلمتكم؟ كمّلوا. والسوداء تخسّركم على طول")};
        for (int i = 0; i < 3; i++) {
            float w = 560, x = 96 + i * 584; FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(round(GameLook.soft(GameLook.WORD, 0x73), 36)); root.addView(f, at(w, 690, x, 250));
            TextView n = boxed(num(i + 1), 50, GameLook.WORD); n.setBackground(round(GameLook.LAMP, 22)); root.addView(n, at(80, 80, x + 24, 274));
            TextView a = centered(big[i], fitLine(big[i], 46, w - 50), GameLook.WHITE, true), b = centered(small[i], fitSize(small[i], 38, w - 60, 110, 2), GameLook.WHITE, false); a.setSingleLine(true); b.setMaxLines(2); root.addView(a, at(w - 30, 76, x + 15, 730)); root.addView(b, at(w - 40, 116, x + 20, 806));
        }
        int[] k = new int[25]; int[] say = {1, 2, 0, 1, 2, 2, 1, 1, 0, 0, 1, 3, 2, 1, 2, 0, 2, 1, 2, 0, 1, 0, 2, 1, 0}; System.arraycopy(say, 0, k, 0, 25); View s = new View(this); s.setBackground(table.key(k, 1, rtl)); root.addView(s, at(330, 330, 96 + 115 + 20, 372));
        String[] ex = {S.t("موج"), S.t("سمكة")}; float x = 96 + 584; FrameLayout p = new FrameLayout(this); p.setLayoutDirection(Dir.layout()); p.setBackground(table.paper(GameLook.CARD, GameLook.LINK_EDGE, false)); p.addView(centered(S.t("بحر"), 62, GameLook.WORD, true), new FrameLayout.LayoutParams(px(230), px(124), Gravity.START)); TextView n = boxed(num(2), 58, GameLook.WHITE); n.setBackground(round(GameLook.LINK_KIND[1][0], 20)); FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(px(92), px(92), Gravity.END | Gravity.TOP); np.topMargin = px(18); np.setMarginEnd(px(20)); p.addView(n, np); root.addView(p, at(360, 134, x + 100, 376));
        for (int i = 0; i < 2; i++) root.addView(wordCard(ex[i], false, new ArrayList<>()), at(CARD_W, CARD_H, x + 12 + i * 272, 550));
        x += 584; root.addView(opened(LinkGame.TEAM1, 0, ex[0], CARD_W, CARD_H, 48), at(CARD_W, CARD_H, x + 12, 376)); root.addView(opened(LinkGame.TEAM1, 1, ex[1], CARD_W, CARD_H, 48), at(CARD_W, CARD_H, x + 284, 376)); root.addView(opened(LinkGame.END, 0, S.t("رمل"), CARD_W, CARD_H, 48), at(CARD_W, CARD_H, x + 148, 550));
    }
}
