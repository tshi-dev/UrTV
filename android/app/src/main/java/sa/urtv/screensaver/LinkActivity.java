package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import sa.urtv.screensaver.games.link.LinkGame;

/**
 * «اربط الكلمات» (docs/GAMES-NEW.md): 25 words, two teams; each team's captain alone sees which words are their team's and says a one-word clue and how many words it links; the team finds
 * them. 4 to 10 people. With phones the key is on the captains' phones (the first phone of each team) and the team touches words on theirs. With one remote the captain takes it while the
 * others cover their eyes, sees the key on the TV, picks the number, and OK hides it; the team then picks words on the board. The switch between the two keeps the board. The rules and the
 * words are LinkGame (no Android) and the bundled list assets/games/link.gb; nothing repeats on this TV.
 */
public class LinkActivity extends PartyActivity {
    /** PASS: the remote goes to the captain; KEY: the captain alone; PLAY: the board; TURN: what the last word was; BOARD: the whole key at the end */
    private enum Screen { SETUP, LOBBY, PASS, KEY, PLAY, TURN, BOARD, END }
    static final long KEY_MS = 60_000, TURN_MS = 5_000;
    private Screen screen = Screen.SETUP;
    private List<String[]> bank; private LinkGame game; private int number, last = -1; private final LinkCaptains caps = new LinkCaptains(); private final int[] captains = caps.seat; private String said = "", next = "";

    @Override protected String id() { return "link"; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected String namesKind() { return "teams"; }
    @Override protected int namesCount() { return 2; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = LinkGame.parse(GameBundles.load(this, "link"));
        chips = new GameChips();
        modeChip(chips, 1);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (game != null) { List<String> r = new ArrayList<>(); for (String[] w : game.words) r.add(w[0]); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }
    private String word(int i) { return en ? game.words.get(i)[1] : game.words.get(i)[0]; }
    private String colour(int team) { return team == LinkGame.TEAM1 ? S.t("كلمات فريقك بالأزرق") : S.t("كلمات فريقك بالأحمر"); }
    private String wordsLeft(int n) { return n == 0 ? S.t("كشفوا كل كلماتهم") : n == 1 ? S.t("باقي كلمة وحدة") : n == 2 ? S.t("باقي كلمتين") : S.t("باقي %s كلمات", num(n)); }

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    private void start() {
        keep(); game = null;
        if (bank == null) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        if (remoteOn(chips)) { closePhones(); names = teamNames(2); who = cast(2, false); caps.round(); begin(); return; }
        if (allHere()) { withPhones(); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        if (takeSeats(LinkGame.MIN_PLAYERS, LinkGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")) != null) withPhones();
    }
    private void withPhones() { caps.round(); seats(); begin(); }
    /** the phones take the teams in turn: the first of each team is its captain (LinkCaptains); the characters beside the board are theirs */
    private void seats() {
        names = teamNames(2); int n = phones.room.count(); who = new int[2][]; caps.room(phones.room);
        for (int t = 0; t < 2; t++) { who[t] = new int[Math.min(3, (n + 1 - t) / 2)]; for (int k = 0; k < who[t].length; k++) who[t][k] = phones.room.look(t + 2 * k); }
    }
    private void begin() { game = new LinkGame(LinkGame.pick(bank, new HashSet<>(GamePrefs.recent(this, id())), rnd), rnd); keep(); last = -1; turn(); }

    // ---- the switch: the same board; only the captain's part is asked the new way
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {LinkGame.MIN_PLAYERS, LinkGame.MAX_PLAYERS}; }
    @Override protected String placeFor(int i) { return names.length == 2 && i < LinkGame.MIN_PLAYERS ? names[i % 2] : null; }
    @Override protected void onSwitched(String[] in) {
        cancelHandOver(); if (in != null) seats();
        if (game.phase == LinkGame.Phase.CLUE) turn(); else { screen = game.phase == LinkGame.Phase.END ? Screen.BOARD : Screen.PLAY; mark(); sel = 12; sendCards(); }
    }
    /** a key page that was up when the round was paused is behind the cover again */
    @Override protected void onPauseChanged(boolean paused, long now) { super.onPauseChanged(paused, now); if (!paused && screen == Screen.KEY) turn(); }

    // ---- a turn
    /** the team's captain gives the clue: on their phone, or with the remote in their hand while the others cover their eyes. A team with no phone left passes the remote. */
    private void turn() {
        if (onPhones()) { captains(); sendCards(); if (captains[game.turn - 1] >= 0) { go(Screen.PLAY); return; } }
        screen = Screen.PASS; number = 2; final LinkGame g = game;
        handOver(S.t("كابتن %s", names[game.turn - 1]), null, null, () -> { if (g == game && game.phase == LinkGame.Phase.CLUE) go(Screen.KEY); });
    }
    /** who the captains are now (LinkCaptains); true when one of them changed */
    private boolean captains() { return caps.settle(game.phase == LinkGame.Phase.CLUE ? game.turn - 1 : -1, System.currentTimeMillis()); }
    /** every phone gets what its role needs: the captains the key (the one whose turn it is also the numbers), the team's other phones the words to touch */
    private void sendCards() {
        if (!onPhones()) return;
        if (game.phase == LinkGame.Phase.END) { phones.room.waitAll(S.p("شوفوا التلفزيون")); return; }
        String[] cells = new String[LinkGame.CELLS]; for (int i = 0; i < cells.length; i++) cells[i] = word(i);
        for (int s = 0; s < phones.room.count(); s++) {
            int team = 1 + s % 2; boolean mine = game.turn == team;
            if (s == captains[team - 1]) {
                int[] nums = mine && game.phase == LinkGame.Phase.CLUE ? new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9} : new int[0];
                String note = mine ? (game.phase == LinkGame.Phase.CLUE ? S.p("قل التلميح بصوت عالٍ، ثم اختر عدد الكلمات") : S.p("فريقك يخمّن، باقي %s", num(game.guessesLeft))) : S.p("دور الفريق الثاني");
                phones.room.card(s, GamePhoneRoom.KEY, S.both(() -> colour(team)), game.keyString(), note, cells, nums, -1, rtl ? "" : "{\"ltr\":1}"); caps.tell(s);   // the words stand as on the TV, whatever language the phone reads
            } else if (mine && game.phase == LinkGame.Phase.GUESS && caps.knows(s)) phones.room.hold(s, S.p("شفت المفتاح، خلّ فريقك يخمّن"));
            else if (mine && game.phase == LinkGame.Phase.GUESS) {
                String[] opts = new String[LinkGame.CELLS + 1]; int[] acts = new int[LinkGame.CELLS + 1]; int k = 0;
                for (int i = 0; i < LinkGame.CELLS; i++) { opts[i] = cells[i]; if (!game.shown[i]) acts[k++] = i; }
                opts[LinkGame.CELLS] = S.p("خلّصنا"); acts[k++] = LinkGame.CELLS;
                phones.room.card(s, GamePhoneRoom.PICK, phoneName(names[team - 1]), S.p("اختاروا كلمة"), S.p("باقي %s", num(game.guessesLeft)), opts, java.util.Arrays.copyOf(acts, k), -1);
            } else phones.room.hold(s, mine ? S.p("الكابتن يعطي التلميح") : S.p("دور %s", phoneName(names[game.turn - 1])));
        }
    }
    private void clue(int n) { if (!game.clue(n)) return; turned(); last = -1; sendCards(); go(Screen.PLAY); sel = 12; redraw(); }
    /** the team picked word `i` (from a phone or the remote), or ends its turn (`CELLS`); false when it did not count */
    private boolean pick(int i) {
        int t = game.turn;
        if (i == LinkGame.CELLS) { said = S.t("%s خلّصوا دورهم", names[t - 1]); last = -1; game.pass(); } else {
            if (!game.guess(i)) return false; last = i; int k = game.key[i];
            said = k == LinkGame.END ? S.t("كلمة النهاية: %s!", word(i)) : k == t ? S.t("صح! كلمة %s لكم", word(i)) : k == LinkGame.NONE ? S.t("كلمة %s ما هي لأحد", word(i)) : S.t("كلمة %s من كلمات %s", word(i), names[k - 1]);
        }
        if (game.phase == LinkGame.Phase.END) { play(QuizSound.FANFARE); keep(); sendCards(); go(Screen.BOARD); return true; }
        if (last >= 0 && game.key[last] == t) play(QuizSound.CHIME);   // a wrong word is silent
        if (game.turn == t) { sendCards(); redraw(); return true; }
        next = S.t("الدور على %s", names[game.turn - 1]); if (onPhones()) { captains(); sendCards(); } go(Screen.TURN); return true;
    }

    @Override protected void onTick(long now) {
        if (screen == Screen.KEY) { if (age() >= KEY_MS) turn(); return; }   // a key left on the screen hides by itself
        if (game == null || !onPhones() || screen != Screen.PLAY && screen != Screen.TURN) return;
        if (captains()) { if (game.phase == LinkGame.Phase.CLUE && screen == Screen.PLAY) turn(); else { sendCards(); redraw(); } return; }
        if (game.phase == LinkGame.Phase.CLUE) {
            int cap = captains[game.turn - 1], a = cap < 0 ? -1 : phones.room.reply(cap);
            if (a >= 1) clue(a); else if (screen == Screen.TURN && age() >= TURN_MS) turn();
            return;
        }
        int best = -1; long at = Long.MAX_VALUE;   // the first touch counts
        for (int s = game.turn - 1; s < phones.room.count(); s += 2) if (s != captains[game.turn - 1] && phones.room.replied(s) && phones.room.repliedAt(s) < at) { at = phones.room.repliedAt(s); best = s; }
        if (best >= 0 && !pick(phones.room.reply(best))) sendCards();
    }
    @Override protected void onEndRound() { if (screen == Screen.BOARD) { go(Screen.END); return; } if (game != null) { cancelHandOver(); game.finish(); keep(); sendCards(); go(Screen.BOARD); } }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case KEY:
                if (back) turn(); else if (ok) clue(number); else if (dx != 0 || dy != 0) { mark(); int v = Math.max(1, Math.min(9, number + (dx != 0 ? dx : -dy))); if (v != number) { number = v; redraw(); } }
                return;
            case PLAY:   // the board by the remote; with phones too, for a team whose phones are gone
                if (back) { openPause(); return; }
                if (game.phase != LinkGame.Phase.GUESS) return;
                if (ok) { pick(sel); return; }
                int to = sel; if (sel == LinkGame.CELLS) { if (dy > 0) to = 2; } else if (dy < 0 && sel < 5) to = LinkGame.CELLS; else if (dy != 0) { int v = sel + 5 * dy; if (v >= 0 && v < LinkGame.CELLS) to = v; } else if (dx != 0 && sel % 5 + dx >= 0 && sel % 5 + dx < 5) to = sel + dx;
                if (to != sel) { sel = to; redraw(); }
                return;
            case TURN: if (back) openPause(); else if (ok) turn(); return;
            case BOARD: if (back) openPause(); else if (ok) go(Screen.END); return;
            case END: keyEnd(back, ok, dx, this::start, () -> { game = null; go(Screen.SETUP); }); return;
            default:
        }
    }

    // ---- the screens
    @Override protected void draw() {
        switch (screen) {
            case SETUP: setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return;
            case LOBBY: drawPhoneLobby(LinkGame.MIN_PLAYERS, LinkGame.MAX_PLAYERS); return;
            case PASS: gameGround(); return;   // under the hand-over
            case KEY:
                board(colour(game.turn), S.t("قل كلمة وحدة تربطها، وكم كلمة؟"), true); stepper();
                hints("◀ ▶", S.t("عدد الكلمات"), S.t("اختيار"), S.t("أخفِ المفتاح وابدأوا")); return;
            case PLAY: {
                boolean clue = game.phase == LinkGame.Phase.CLUE; int cap = onPhones() ? captains[game.turn - 1] : -1;
                board(S.t("دور %s", names[game.turn - 1]), clue ? cap >= 0 ? S.t("الكابتن: %s", phones.room.name(cap)) : "" : null, false);
                if (clue) { hints(S.t("رجوع"), S.t("إيقاف مؤقت")); return; }
                String l = S.t("خلّصنا"); TextView t = centered(game.guessesLeft == 1 ? S.t("آخر محاولة") : game.guessesLeft == 2 ? S.t("باقي محاولتين") : S.t("باقي %s محاولات", num(game.guessesLeft)), 46, GameLook.WHITE, true); t.setSingleLine(true); root.addView(t, at(470, 84, 560, 132)); root.addView(pill(l, fitLine(l, 44, 230), sel == LinkGame.CELLS, false), at(300, 92, 1050, 128));
                hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("اكشف الكلمة"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case TURN: board(said, next, false); hints(S.t("اختيار"), S.t("كمّلوا"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case BOARD: board(game.winner == 0 ? S.t("خلصت اللعبة") : S.t("الفوز لـ %s", names[game.winner - 1]), game.lostByEnd ? S.t("كلمة النهاية: %s!", word(last)) : S.t("هذا المفتاح كله"), true); hints(S.t("اختيار"), S.t("النتيجة النهائية")); return;
            default: end();
        }
    }
    private void end() {
        gameGround(); int w = game.winner, a = w != 0 ? w - 1 : game.remaining(1) <= game.remaining(2) ? 0 : 1; boolean tie = w == 0 && game.remaining(1) == game.remaining(2); int[] rank = new int[2]; rank[a] = 1; rank[1 - a] = tie ? 1 : 2;
        stage(S.t("خلصت اللعبة"), w == 0 ? S.t("ما فاز أحد هالمرة") : S.t("الفوز لـ %s", names[a]), null, names, new String[] {wordsLeft(game.remaining(1)), wordsLeft(game.remaining(2))}, new int[] {who[0][0], who[1][0]}, rank, new int[] {a, 1 - a}, w != 0, sel);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
    }
    /** a team over the board: its character, its name and, in the colour its words have, how many are left */
    private void side(int t) {
        boolean lit = game.phase != LinkGame.Phase.END && game.turn == t + 1 && screen != Screen.TURN, full = scene.on(); float w = 440, h = 132; int ink = lit ? GameLook.WORD : GameLook.WHITE;
        FrameLayout f = cell(lit ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80), false, 28); f.setLayoutDirection(Dir.layout()); f.setContentDescription(names[t] + ": " + wordsLeft(game.remaining(t + 1)));
        if (full) face(f, who[t][0], lit ? GamePeople.THINK : GamePeople.CALM, L.sides[t], 14, 108);
        TextView n = nameIn(names[t], 46, full ? 172 : 270, ink); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(full ? 196 : 292), -1, Gravity.START); p.setMarginStart(px(full ? 126 : 24)); f.addView(n, p);
        TextView c = centered(num(game.remaining(t + 1)), 58, GameLook.WORD, true); c.setBackground(round(L.sides[t], 20)); p = new FrameLayout.LayoutParams(px(92), px(92), Gravity.END | Gravity.CENTER_VERTICAL); p.setMarginEnd(px(20)); f.addView(c, p);
        root.addView(f, t == 0 ? at(w, h, 96, 74) : atEnd(w, h, 96, 74));
    }
    /** the two teams and two lines over the 25 words; `key`: the colour of every word (the captain alone, or the end) */
    private void board(String big, String small, boolean key) {
        gameGround(); side(0); side(1); float mw = 816;
        root.addView(centered(big, fitLine(big, 52, mw), GameLook.LAMP, true), at(mw, 74, 552, small == null ? 58 : 64)); if (small != null) root.addView(centered(small, fitLine(small, 44, mw), GameLook.WHITE, true), at(mw, 66, 552, screen == Screen.KEY ? 130 : 138));
        float w = 1740f / 5, top = screen == Screen.KEY ? 290 : 222, h = (964 - top) / 5; boolean hide = screen == Screen.KEY, picks = screen == Screen.PLAY && game.phase == LinkGame.Phase.GUESS;
        for (int i = 0; i < LinkGame.CELLS; i++) {
            int k = game.key[i]; boolean open = key || game.shown[i], now = i == last && !hide;
            int fill = !open ? GameLook.CARD : k == LinkGame.TEAM1 ? L.sides[0] : k == LinkGame.TEAM2 ? L.sides[1] : k == LinkGame.END ? GameLook.WORD : GameLook.FOOT;
            FrameLayout t = cell(fill, picks && sel == i || now && screen != Screen.PLAY, 22); String s = word(i); float size = Math.min(60, h * .46f);
            TextView v = centered(s, fitLine(s, size, w - 50), open && k == LinkGame.END ? GameLook.WHITE : GameLook.WORD, true); v.setSingleLine(true); t.addView(v, new FrameLayout.LayoutParams(-1, -1)); t.setContentDescription(s);
            if (hide && game.shown[i]) t.setAlpha(.3f);
            root.addView(t, at(w, h, 90 + (i % 5) * w, top + (i / 5) * h));
        }
    }
    /** how many words the clue links */
    private void stepper() {
        float each = 88, x = 960 - 4.5f * each; for (int n = 1; n <= 9; n++) { FrameLayout c = cell(n == number ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80), n == number, 20); c.addView(centered(num(n), 46, n == number ? GameLook.WORD : GameLook.WHITE, true), new FrameLayout.LayoutParams(-1, -1)); root.addView(c, at(each, 84, x + (n - 1) * each, 202)); }
    }
}
