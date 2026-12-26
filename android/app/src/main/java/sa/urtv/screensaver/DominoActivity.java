package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.domino.DominoGame;
import sa.urtv.screensaver.games.domino.DominoTable;
import sa.urtv.screensaver.games.domino.Snake;
import sa.urtv.screensaver.games.domino.Tile;

/**
 * «دومينو» on the TV with one remote (docs/DOMINO.md), on the games kit (docs/GAMES-KIT.md). The rules, the computer players, the chain's snake and
 * the turns are plain Java in games/domino; this class only draws them. The table is built once; after that a key changes only what DominoTable says
 * changed: an arrow in the hand redraws the two tiles the focus left and reached and nothing else (no redraw(), no new view), a move redraws the chain
 * once and slides the one tile that was played. Tiles and pips are drawn with lines and circles (TileView, ChainView), no picture.
 * With phones the whole game is on them (docs/GAMES-PHONES.md): each phone holds its own hand from the deal to the end of the round and plays from it; the
 * TV shows the table, who sits at it, how many tiles each one holds, whose turn it is and the open ends, and never a tile that has not been played.
 */
public class DominoActivity extends GameActivity {
    enum Screen { SETUP, LOBBY, PLAY, ROUND, END }
    static final String[] LEVELS = {S.n("سهل"), S.n("متوسط"), S.n("صعب")};
    /** a computer player waits this long before it moves, and its tile slides this long: 600 ms together */
    static final int BOT_MS = 350, MOVE_MS = 250, SETTLE_MS = 900;
    /** the 1920 x 1080 design with the remote alone: the people and their plates, the table, the hand (a half tile is 90, less only when more than 17 stones are held), the button row, the keys */
    static final int PLATE_Y = 194, PLATE_H = 88, TABLE_Y = 284, TABLE_H = 440, HAND_Y = 730, HAND_U = 90, ROW_Y = 914, UNIT = 132;
    /** the table when the hands are on the phones: lower and with bigger tiles in the simple look, under the people and their plates in the full one */
    static final int PHONE_Y = 520, PHONE_H = 440, PHONE_UNIT = 140, SIMPLE_Y = 196, SIMPLE_H = 560, SIMPLE_UNIT = 160;
    static final int PLAIN = 0, FOCUSED = 1, DIM = 2;

    private Screen screen = Screen.SETUP;
    private GameChips chips; private DominoTable tb; private GameScore score; private String[] names; private int[] who = new int[0]; private int endSel;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Runnable pending;
    private ChainView chain; private TileView mover;
    private final List<View> barViews = new ArrayList<>(), handViews = new ArrayList<>(), rowViews = new ArrayList<>(), hintViews = new ArrayList<>();
    private final List<TileView> handTiles = new ArrayList<>();
    private final Runnable botMove = new Runnable() { @Override public void run() { botMove(); } };
    private final Runnable settle = new Runnable() { @Override public void run() { settle(); } };

    @Override protected String id() { return "domino"; }
    @Override protected String[] effects() { return new String[] {GameSounds.TILE, GameSounds.SHUFFLE, GameSounds.DRAW}; }
    @Override protected boolean inPlay() { return screen == Screen.PLAY || screen == Screen.ROUND; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chips = new GameChips();
        chips.add("people", S.t("اللاعبون"), new String[]{num(1), num(2), num(3), num(4)}, 1);
        chips.add("bots", S.t("الكمبيوتر"), new String[]{S.t("بدون"), num(1), num(2), num(3)}, 0);
        chips.add("level", S.t("مستوى الكمبيوتر"), new String[]{S.tv(LEVELS[0]), S.tv(LEVELS[1]), S.tv(LEVELS[2])}, 1);
        chips.add("target", S.t("الهدف"), new String[]{num(DominoGame.TARGETS[0]), num(DominoGame.TARGETS[1]), num(DominoGame.TARGETS[2])}, 1);
        modeChip(chips);
        remembered(soundChip(chips));
        onChips(chips);
    }
    /** two to four at the table: the computer chips that would make fewer or more are switched off */
    @Override protected void onChips(GameChips c) {
        int people = c.picked("people") + 1;
        c.offer("bots", 2 - people, 4 - people);
    }
    /** the app leaves the front: with two people or more a hand on the screen goes back behind «دور ...» */
    @Override protected void onPause() { if (tb != null && screen == Screen.PLAY) tb.hide(); super.onPause(); }
    @Override protected void onDestroy() { ui.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override protected void onPauseChanged(boolean paused, long now) {
        if (paused) { ui.removeCallbacksAndMessages(null); if (tb != null && screen == Screen.PLAY) tb.hide(); }
        else if (pending != null) ui.postDelayed(pending, BOT_MS);
    }
    /** «إنهاء الجولة» on the pause card: the game ends here, with the scores as they stand */
    @Override protected void onEndRound() { later(null, 0); if (tb != null) { screen = Screen.END; endSel = 0; } }

    private void later(Runnable r, int ms) { ui.removeCallbacksAndMessages(null); pending = r; if (r != null && !paused()) ui.postDelayed(r, ms); }

    @Override protected String namesKind() { return "teams"; }
    @Override protected int inSide(int n) { return 1; }
    @Override protected int namesCount() { return chips.picked("people") + 1; }

    // ---------------------------------------------------------------- with phones: every person's hand is on their own phone

    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    private String[] sentKeys = new String[0];   // what each phone shows now, so a card is sent once per change
    private int[] handCards = new int[0];        // the card of each hand as it was sent: a tap counts only as the answer to that card, so one from an earlier turn, round or game plays nothing
    /** new tiles, a new round or a new game: no phone holds a hand yet, and what was tapped before is old */
    private void freshHands() { sentKeys = new String[0]; handCards = new int[0]; resultKey = ""; }
    @Override protected String phoneGround() { return "felt"; }
    @Override protected String[] phoneHidden() { return new String[] {"people", "bots"}; }
    @Override protected String phoneWhy(String key) { return key.equals("bots") ? S.t("يدخل إذا كنت لحالك") : super.phoneWhy(key); }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (chips.picked("phones") == 1) {
            if (allHere()) { begin(phones.room.count(), phones.room.names().toArray(new String[0])); return; }   // «العب من جديد» with the same people
            closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return;
        }
        closePhones();   // the switch is off: the remote plays alone, as it always did
        begin(chips.picked("people") + 1, null);
    }
    private void startWithPhones() {
        String[] in = takeSeats(2, 4, S.t("اللعبة تاخذ أربعة لاعبين")); if (in == null) return;
        begin(in.length, in);
    }
    // the switch keeps the names, the points and the round. To the phones: the table stays as it lies and each hand goes to its owner's phone. To one remote: with two people or more the hands were secret, so the round is dealt again.
    @Override protected int[] goesOnWith(boolean toPhones) { return tb == null || !inPlay() ? null : new int[] {tb.people(), tb.people()}; }
    @Override protected String placeFor(int i) { return tb != null && i < tb.people() ? names[i] : null; }
    private boolean dealsAgain(boolean toPhones) { return !toPhones && tb.people() > 1 && screen == Screen.PLAY && tb.game.phase() == DominoGame.Phase.PLAY; }
    @Override protected String switchNote(boolean toPhones) { return goesOnWith(toPhones) != null && dealsAgain(toPhones) ? S.t("بنفس النقاط، وأحجار جديدة") : super.switchNote(toPhones); }
    @Override protected void onSwitched(String[] seats) {
        freshHands(); goneShown = false;
        if (seats != null) for (int i = 0; i < seats.length; i++) { names[i] = seats[i]; who[i] = phones.room.look(i); }
        else if (dealsAgain(false)) { later(null, 0); tb.redeal(); effect(GameSounds.SHUFFLE); }
    }
    /** a name on a phone: a computer player's in the phone's language */
    private String seatName(int i) { int bots = tb.game.players - tb.people(); return i < tb.people() ? names[i] : bots == 1 ? S.p("الكمبيوتر") : S.p("الكمبيوتر %s", num(i - tb.people() + 1)); }
    /** who has the turn, also a computer player, who has no phone */
    private String turnPerson(int i, char face) { return i < phones.room.count() ? phonePerson(i, face) : "\"w\":\"" + GamePeople.id(who[i]) + "\",\"f\":\"" + face + "\",\"k\":" + i + ",\"gr\":\"" + phoneGround() + "\""; }
    /**
     * Every phone holds its own hand, also while it waits: seat i gets the tiles of player i and of nobody else. On its turn the tiles that fit say on which ends (1 left, 2 right,
     * 3 both: the phone asks which when the ends differ), and with none that fits there is one button, draw or pass.
     */
    private void sendHands() {
        if (!onPhones() || tb == null) return;
        int n = phones.room.count(), turn = tb.game.turn(); DominoGame g = tb.game;
        if (sentKeys.length != n) { sentKeys = new String[n]; handCards = new int[n]; }
        boolean over = tb.state() == DominoTable.State.ROUND_END || tb.state() == DominoTable.State.GAME_END;
        for (int i = 0; i < n; i++) {
            List<Tile> h = g.hand(i); boolean on = i == turn && !over; int press = on ? tb.mustPress(i) : -1;
            StringBuilder t = new StringBuilder(); List<Integer> acts = new ArrayList<>();
            for (int k = 0; k < h.size(); k++) {
                int fit = on ? tb.fitEnds(i, k) : 0; boolean ask = on && tb.asksEnd(i, k); if (fit == 3 && !ask) fit = 4;   // 4: it goes on by itself
                t.append(k > 0 ? "," : "").append('[').append(h.get(k).low).append(',').append(h.get(k).high).append(',').append(fit).append(']');
                if (ask) { acts.add(k * 4 + 1); acts.add(k * 4 + 2); } else if (fit > 0) acts.add(k * 4);
            }
            if (press != -1) acts.add(PRESS);
            String title = on ? S.p("دورك يا %s", names[i]) : S.p("دور %s", seatName(turn));
            String note = on ? press == DominoGame.DRAW ? S.p("ما عندك حجر يركب، اسحب") : press == DominoGame.PASS ? S.p("ما عندك حجر يركب، مرّر") : S.p("اضغط حجر مضوّي") : (turn + 1) % g.players == i ? S.p("الدور الجاي لك") : S.p("أحجارك قدامك");
            String x = "{" + turnPerson(turn, on ? GamePeople.CALM : GamePeople.THINK) + ",\"on\":" + (on ? 1 : 0) + ",\"l\":" + g.left() + ",\"r\":" + g.right() + ",\"h\":[" + t + "]"
                + (press == -1 ? "" : ",\"b\":" + GamePhoneRoom.esc(press == DominoGame.DRAW ? S.p("سحب") : S.p("تمرير"))) + "}";
            String key = g.round() + ":" + (on ? g.events().size() : 0) + title + note + x + over; if (key.equals(sentKeys[i])) continue; sentKeys[i] = key;
            int[] a = new int[acts.size()]; for (int k = 0; k < a.length; k++) a[k] = acts.get(k);
            handCards[i] = phones.room.card(i, GamePhoneRoom.TILES, title, "", note, null, a, -1, x);
        }
    }
    /** the answer of a phone's button; a tile answers `index * 4`, plus 1 for the left end or 2 for the right one when it was asked */
    static final int PRESS = 1000;
    /** what the player to move chose on their phone */
    private void fromPhone() {
        DominoTable.State st = tb.state(); int p = tb.game.turn();
        if (screen != Screen.PLAY || paused() || st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END || p >= handCards.length) return;
        int a = phones.room.reply(p, handCards[p]); if (a < 0) return;
        handCards[p] = 0; sentKeys[p] = "";   // answered once
        int events = tb.game.events().size();
        changed(tb.moveFromPhone(p, a == PRESS ? DominoTable.BUTTON : a / 4, a == PRESS ? -1 : a % 4 == 1 ? DominoGame.LEFT : a % 4 == 2 ? DominoGame.RIGHT : -1), events, null);
    }
    private boolean goneShown;
    /** the phone of the player to move does not answer: OK on the remote lets the computer play this one move, so the table never waits for a flat battery */
    private boolean gone() { DominoTable.State st = tb.state(); return onPhones() && st != DominoTable.State.ROUND_END && st != DominoTable.State.GAME_END && tb.game.turn() < phones.room.count() && !phones.room.connected(tb.game.turn()); }
    private String resultKey = ""; private int resultHost, resultCard;   // who was given the button that goes on, and on which card
    /** between rounds and at the end: each phone its player's own place, with who won; the host's phone has the button that goes on */
    private void sendResult() {
        int host = host(); String key = screen + ":" + host + ":" + tb.game.round(); if (key.equals(resultKey)) return; resultKey = key;
        DominoGame.RoundResult r = tb.game.lastRound(); boolean end = screen == Screen.END; resultHost = host;
        for (int i = 0; i < phones.room.count(); i++) {
            boolean won = end ? score.rank(i) == 1 && !score.nobody() : r != null && r.winner == i;
            String head = end ? score.rank(i) == 1 && !score.nobody() ? S.p("أنت الأول") : S.p("مركزك %s", num(score.rank(i))) : r.winner < 0 ? S.p("تعادل") : won ? S.p("كسبت الجولة") : S.p("الجولة لـ %s", seatName(r.winner));
            phoneSay(i, head, S.p("نقاطك: %s", num(score.points[i])), "", i == host ? new String[] {end ? S.p("العب من جديد") : S.p("الجولة الجاية")} : null, i == host ? new int[] {1} : null, i, won ? GamePeople.WON : GamePeople.CALM);
        }
        resultCard = phones.room.stateId(host);
    }
    @Override protected void onTick(long now) {
        if (tb == null || !onPhones()) return;
        if (screen == Screen.PLAY) {
            sendHands(); fromPhone();   // the hands first: only what answers them is read
            if (screen == Screen.PLAY) { sendHands(); if (gone() != goneShown) { goneShown = !goneShown; row(); } }
        }
        else if (screen == Screen.ROUND || screen == Screen.END) {
            sendResult();
            if (phones.room.reply(resultHost, resultCard) == 1) { resultKey = ""; if (screen == Screen.END) start(); else nextRound(); }
        }
    }
    private void nextRound() { tb.ok(); effect(GameSounds.SHUFFLE); freshHands(); screen = Screen.PLAY; redraw(); }
    private void begin(int people, String[] phoneNames) {
        int bots = phoneNames != null ? 0 : chips.picked("bots");   // F146: with phones the «الكمبيوتر» chip is hidden, so no hidden computers join
        if (people + bots > 4 || people + bots < 2) bots = Math.max(0, 2 - people);   // the table is two to four
        int n = people + bots;
        int[] levels = new int[n];
        names = new String[n];
        String[] team = phoneNames != null ? phoneNames : teamNames(people);
        for (int i = 0; i < n; i++) {
            if (i < people) { names[i] = team[i]; continue; }
            levels[i] = chips.picked("level") + 1;
            names[i] = bots == 1 ? S.t("الكمبيوتر") : S.t("الكمبيوتر %s", num(i - people + 1));
        }
        tb = new DominoTable(levels, DominoGame.TARGETS[chips.picked("target")], new Random(), new Random());
        score = new GameScore(n);
        who = GamePeople.table(chosenFaces("teams"), people, n - people); if (phoneNames != null) for (int i = 0; i < n; i++) who[i] = phones.room.look(i);
        freshHands(); goneShown = false; effect(GameSounds.SHUFFLE);
        screen = Screen.PLAY;
        redraw();
    }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        switch (screen) {
            case SETUP: setup(chips, S.t("ابدأ")); break;
            case LOBBY: drawPhoneLobby(2, 4); break;
            case PLAY: drawTable(); break;
            case ROUND: {
                DominoGame.RoundResult r = tb.game.lastRound(); ground();
                scores(S.t("خلصت الجولة"), r.winner < 0 ? S.t("مقفلة بالتعادل: لا نقاط") : r.blocked ? S.t("مقفلة، والجولة لـ %s بأقل مجموع", names[r.winner]) : S.t("الجولة لـ %s", names[r.winner]), score, names, who, true, -1);
                hints(S.t("اختيار"), S.t("الجولة الجاية"), S.t("رجوع"), S.t("الإيقاف"));
                break;
            }
            default: {
                int[] best = score.ranked(); ground();
                scores(S.t("خلصت اللعبة"), score.nobody() ? S.t("ما فاز أحد هالمرة") : score.tie() ? S.t("تعادل في المركز الأول") : S.t("الفوز لـ %s", names[best[0]]), score, names, who, false, endSel);
                hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
            }
        }
    }

    /** the room behind the points: the room, or the simple look's felt */
    private void ground() { onGround(GameLook.FELT); scene.place("room"); }
    /** the middle of player i's place, from the left edge in Arabic: the first player at the right, as people read */
    private float seatX(int i) { int n = tb.game.players; return 960 + ((n - 1) / 2f - i) * (n == 4 ? 430 : n == 3 ? 520 : 640); }
    private float seatW() { int n = tb.game.players; return n == 4 ? 414 : 500; }
    /** where a tile comes from when its player holds the hand somewhere else: their plate */
    private float[] seatMiddle(int i) {
        if (onPhones() && !scene.on()) { float w = seatW(); return new float[] {px(mirror(1824 - w / 2 - i * (w + 14))), px(SIMPLE_Y + SIMPLE_H + 110)}; }
        return new float[] {px(mirror(seatX(i))), px(onPhones() ? 470 : PLATE_Y + PLATE_H / 2f)};
    }
    private float mirror(float x) { return rtl ? x : 1920 - x; }

    /** the table, built once for a turn of play; after this only the groups below are replaced */
    private void drawTable() {
        barViews.clear(); handViews.clear(); rowViews.clear(); hintViews.clear(); handTiles.clear();
        boolean ph = onPhones(), full = scene.on();
        onGround(GameLook.FELT); if (ph) scene.place("domino", "table"); else scene.place("domino", "low");
        int y = !ph ? TABLE_Y : full ? PHONE_Y : SIMPLE_Y, h = !ph ? TABLE_H : full ? PHONE_H : SIMPLE_H;
        chain = new ChainView(this, h, !ph ? UNIT : full ? PHONE_UNIT : SIMPLE_UNIT); root.addView(chain, at(1728, h, 96, y));
        mover = new TileView(this); mover.setVisibility(View.INVISIBLE);
        root.addView(mover, new FrameLayout.LayoutParams(px(2 * UNIT), px(2 * UNIT), Gravity.LEFT | Gravity.TOP));
        chain.sync();
        bar(); hand(); row(); keys();
        if (tb.state() == DominoTable.State.BOT) later(botMove, BOT_MS);
        else if (tb.state() == DominoTable.State.ROUND_END || tb.state() == DominoTable.State.GAME_END) later(settle, SETTLE_MS);
    }

    /** replaces one group of views: the old ones leave, what `build` adds is the new group */
    private void group(List<View> g, Runnable build) {
        for (View v : g) root.removeView(v);
        g.clear();
        int n = root.getChildCount();
        build.run();
        for (int i = n; i < root.getChildCount(); i++) g.add(root.getChildAt(i));
        if (mover != null) mover.bringToFront();
    }

    /** how many tiles a player holds, in words: this is all the TV says about a hand on a phone */
    private String countWord(int n) { return n == 1 ? S.t("حجر واحد") : n == 2 ? S.t("حجرين") : n <= 10 ? S.t("%s أحجار", num(n)) : S.t("%s حجر", num(n)); }
    private String seatLine(int i) { return countWord(tb.game.count(i)) + (score.points[i] > 0 ? S.sep() + S.t("%s نقطة", num(score.points[i])) : ""); }

    /** the people at the table: whose turn it is moves and has the saffron plate */
    private void bar() {
        scene.stop();
        group(barViews, new Runnable() { @Override public void run() {
            DominoTable.State st = tb.state(); boolean ph = onPhones(), full = scene.on();
            int turn = st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END ? -1 : tb.game.turn();
            for (int i = 0; i < tb.game.players; i++) {
                boolean on = i == turn; char look = tb.game.count(i) == 0 ? GamePeople.WON : GamePeople.CALM; float x = seatX(i);
                if (ph && full) {
                    float w = on ? 316 : 290, y = on ? 98 : 122;
                    scene.manBehind(who[i], look, x - w / 2, y, w, 412, on ? GameScene.ACT : GameScene.BOB);
                    root.addView(seatCard(names[i], seatLine(i), on, 320, 112), scene.box(320, 112, x - 160, 404));
                } else if (ph) { float w = seatW(); root.addView(seatCard(names[i], seatLine(i), on, w, 190), scene.box(w, 190, 1824 - w - i * (w + 14), 780)); }
                else {
                    if (full) scene.manBehind(who[i], look, x - 70, 78, 140, 198, on ? GameScene.ACT : GameScene.BOB);
                    root.addView(seatCard(names[i], seatLine(i), on, 400, full ? PLATE_H : 130), scene.box(400, full ? PLATE_H : 130, x - 200, full ? PLATE_Y : 120));
                }
            }
            if (ph && !full) {
                String t = turn < 0 ? S.t("خلصت الجولة") : S.t("دور %s", names[turn]);
                TextView v = text(t, fitSize(t, 84, 1150, 116, 1), GameLook.WHITE, true); v.setSingleLine(true); root.addView(v, at(1150, 116, 110, 66));
                TextView g = text(S.t("اللعب لـ %s", num(tb.game.target)), 44, GameLook.PALE, false); g.setGravity(Gravity.END); g.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(g, atEnd(500, 64, 110, 92));
            }
        } });
    }

    private void hand() {
        group(handViews, new Runnable() { @Override public void run() {
            handTiles.clear();
            DominoTable.State st = tb.state();
            int turn = tb.game.turn(), shown = tb.shown();
            if (onPhones()) return;   // the hands are on the phones, never on the TV
            if (st == DominoTable.State.HANDOVER) {   // no hand on the screen until its owner says so
                View g = new View(DominoActivity.this); g.setBackground(round(GameLook.FELT_DARK, 30)); root.addView(g, at(1728, 200, 96, HAND_Y));
                TextView a = text(S.t("دور %s", names[turn]), 80, GameLook.WHITE, true); a.setSingleLine(true); root.addView(a, at(1080, 116, 140, HAND_Y + 14));
                root.addView(text(S.t("الباقين: غطّوا عيونكم"), 44, GameLook.LAMP, true), at(1080, 64, 142, HAND_Y + 126));
                String go = S.t("أظهر أحجاري"); root.addView(pill(go, fitLine(go, 50, 420), true, true), atEnd(500, 136, 128, HAND_Y + 32));
                return;
            }
            if (shown < 0) {
                if (st == DominoTable.State.BOT) root.addView(white(S.t("يلعب %s", names[turn]), 56, true), at(1728, 2 * HAND_U, 96, HAND_Y));
                return;
            }
            List<Tile> h = tb.game.hand(shown);
            boolean mine = st == DominoTable.State.TURN || st == DominoTable.State.CHOOSE_END;
            float step = Math.min(HAND_U * 9 / 8f, 1728f / Math.max(1, h.size())), u = step * 8 / 9, x0 = 96 + (1728 - (h.size() * step - (step - u))) / 2;   // as big as the row allows: 17 stones stand whole at the full size, and 21 (seven and the whole boneyard) still do, smaller
            for (int i = 0; i < h.size(); i++) {
                TileView v = new TileView(DominoActivity.this);
                v.set(h.get(i).low, h.get(i).high, true, px(u), mine ? (i == tb.focus() ? FOCUSED : tb.fits(i) ? PLAIN : DIM) : PLAIN);
                root.addView(v, at(u, 2 * u, x0 + i * step, HAND_Y + HAND_U - u));
                handTiles.add(v);
            }
        } });
    }

    /** the line under the hand: the one button when no tile fits (draw, then pass), else what just happened; the target and the boneyard. With phones: under the table. */
    private void row() {
        group(rowViews, new Runnable() { @Override public void run() {
            DominoTable.State st = tb.state(); DominoGame g = tb.game; boolean ph = onPhones();
            if (st == DominoTable.State.HANDOVER && !ph) return;
            int b = ph ? -1 : tb.button(); String said = null;
            if (!g.events().isEmpty()) {
                DominoGame.Event e = g.events().get(g.events().size() - 1);
                said = e.kind == DominoGame.PASS ? S.t("%s مرّر الدور", names[e.player]) : e.kind == DominoGame.DRAW ? S.t("%s سحب حجر", names[e.player]) : null;
            }
            String target = S.t("اللعب لـ %s", num(g.target)), left = g.players == 2 ? S.t("السحب: %s", num(g.boneyard())) : null;
            if (ph) {
                goneShown = gone(); String go = goneShown ? S.t("جوال %s مو متصل، خلّ الكمبيوتر يلعب الدور", names[g.turn()]) : null; float y = scene.on() ? 964 : 986;
                if (go != null) { root.addView(pill(go, fitLine(go, 40, 900), true, true), scene.box(1000, 100, 460, scene.on() ? 956 : 972)); return; }
                String line = said != null ? said : left != null ? target + S.sep() + left : target;
                if (scene.on() || said != null || left != null) root.addView(white(line, 38, false), scene.box(900, 60, 510, y));
                return;
            }
            if (b != -1) {
                String w = b == DominoGame.DRAW ? S.t("سحب") : S.t("تمرير");
                root.addView(pill(w, 42, true, true), at(380, 86, 770, ROW_Y + 6));   // in the middle under the stones: the reason stands before it, the line of keys ends well before it
                TextView why = text(b == DominoGame.DRAW ? S.t("ما عندك حجر يركب، اسحب") : S.t("ما عندك حجر يركب ولا سحب، مرّر"), 38, GameLook.WHITE, false); root.addView(oneLine(why, 640), at(650, 60, 96, ROW_Y + 6));
            } else if (said != null) root.addView(text(said, 42, GameLook.WHITE, true), at(1000, 62, 96, ROW_Y + 2));
            root.addView(text(target, 38, GameLook.PALE, false), atEnd(260, 60, 96, ROW_Y + 6));
            if (left != null) root.addView(text(left, 38, GameLook.PALE, false), atEnd(250, 60, 96 + 260 + 24, ROW_Y + 6));
        } });
    }

    /** the bottom line: the next key in words, for the state the table is in */
    private void keys() {
        group(hintViews, new Runnable() { @Override public void run() {
            int b = tb.button();
            if (onPhones()) return;   // the phones say what to do; Back opens the pause card
            switch (tb.state()) {
                case HANDOVER: hints(S.t("اختيار"), S.t("أظهر أحجاري"), S.t("رجوع"), S.t("الإيقاف")); break;
                case TURN:
                    if (b != -1) hints(S.t("اختيار"), b == DominoGame.DRAW ? S.t("سحب") : S.t("تمرير"), S.t("رجوع"), S.t("الإيقاف"));
                    else hints("◀ ▶", S.t("الحجر"), S.t("اختيار"), S.t("حط الحجر"), S.t("رجوع"), S.t("الإيقاف"));
                    break;
                case CHOOSE_END: hints("◀ ▶", S.t("الطرف"), S.t("اختيار"), S.t("حط الحجر"), S.t("رجوع"), S.t("غيّر الحجر")); break;
                case BOT: hints(S.t("اختيار"), S.t("تخطَّ"), S.t("رجوع"), S.t("الإيقاف")); break;
                default: break;
            }
        } });
    }

    // ---------------------------------------------------------------- the keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return;
            case ROUND:
                if (back) openPause();
                else if (ok) nextRound();
                return;
            case END: {
                if (back) { finish(); return; }
                if (!ok && dx == 0) return;
                int v = keyButtons(endSel, 3, ok, dx);
                if (v >= 0) { if (v != endSel) { endSel = v; redraw(); } return; }
                if (v == -1) start(); else if (v == -2) { closePhones(); screen = Screen.SETUP; redraw(); } else finish();
                return;
            }
            default: break;
        }
        // the table
        DominoTable.State was = tb.state();
        if (was == DominoTable.State.ROUND_END || was == DominoTable.State.GAME_END) { if (ok) settle(); else if (back) openPause(); return; }
        if (onPhones()) {   // the remote moves no tile: Back pauses, OK plays for a player whose phone is gone
            if (back) openPause();
            else if (ok && gone()) { int events = tb.game.events().size(); sentKeys = new String[0]; changed(tb.moveForAbsent(), events, null); }
            return;
        }
        if (back) { if (tb.back()) { chain.sync(); keys(); } else openPause(); return; }
        int focus = tb.focus(), events = tb.game.events().size();
        int c = ok ? tb.ok() : dx != 0 ? tb.move(was == DominoTable.State.CHOOSE_END ? (rtl ? -dx : dx) : dx) : DominoTable.NOTHING;   // the ends are left and right as the eye sees them
        if (c == DominoTable.NOTHING) return;
        if (c == DominoTable.FOCUS) {   // an arrow: two tiles of the hand, or the chain's two ends; nothing else is touched
            if (was == DominoTable.State.CHOOSE_END) chain.sync();
            else { handTiles.get(focus).style(PLAIN); handTiles.get(tb.focus()).style(FOCUSED); }
            return;
        }
        View from = was != DominoTable.State.BOT && focus >= 0 && focus < handTiles.size() ? handTiles.get(focus) : null;
        changed(c, events, from);
    }

    private void botMove() {
        if (screen != Screen.PLAY || paused() || tb.state() != DominoTable.State.BOT) return;
        int events = tb.game.events().size();
        changed(tb.botStep(), events, null);
    }

    /** the game moved on: the chain once, the tile that was played slides to its place, and the groups the change names */
    private void changed(int c, int events, View from) {
        DominoGame g = tb.game;
        float fx = from == null ? 0 : from.getX() + from.getWidth() / 2f, fy = from == null ? 0 : from.getY() + from.getHeight() / 2f;
        if (c != DominoTable.NOTHING) bar();   // the counts and whose turn it is; first, because it stops what moves on the table: the glide and the slide start after it
        chain.sync();
        List<DominoGame.Event> ev = g.events();
        DominoGame.Event last = ev.size() > events ? ev.get(ev.size() - 1) : null;
        if (last != null && last.kind == DominoGame.PLAY) {
            effect(GameSounds.TILE);
            if (animate && chain.snake != null && chain.snake.slots.length > 0) {
                if (from == null) { float[] p = seatMiddle(last.player); fx = p[0]; fy = p[1]; }
                slide(last.end == DominoGame.LEFT ? 0 : chain.snake.slots.length - 1, fx, fy);
            }
        } else if (last != null && last.kind == DominoGame.PASS) play(QuizSound.LOW);
        else if (last != null && last.kind == DominoGame.DRAW) effect(GameSounds.DRAW);
        if ((c & DominoTable.HAND) != 0) hand();
        row(); keys();
        DominoTable.State st = tb.state();
        if (st == DominoTable.State.BOT) later(botMove, BOT_MS + (animate ? MOVE_MS : 0));
        else if (st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END) later(settle, SETTLE_MS);
        else later(null, 0);
    }

    private android.animation.ValueAnimator moving;
    /** the played tile from the hand (or from its player's place in the bar) to its place in the chain */
    private void slide(final int index, float fromX, float fromY) {
        if (moving != null) moving.cancel();
        Snake.Slot s = chain.snake.slots[index];
        float u = chain.snake.unit;
        boolean upright = s.upright();
        int w = Math.round(upright ? u : 2 * u), hgt = Math.round(upright ? 2 * u : u);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mover.getLayoutParams();
        if (lp.width != w || lp.height != hgt) { lp.width = w; lp.height = hgt; mover.setLayoutParams(lp); }
        mover.set(s.v1, s.v2, upright, u, PLAIN);
        mover.setX(fromX - w / 2f); mover.setY(fromY - hgt / 2f);
        mover.setVisibility(View.VISIBLE); mover.bringToFront();
        chain.hidden = index; chain.invalidate();
        final TileView m = mover; final ChainView table = chain;
        android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofPropertyValuesHolder(m, android.animation.PropertyValuesHolder.ofFloat(View.X, table.getX() + s.cx() - w / 2f), android.animation.PropertyValuesHolder.ofFloat(View.Y, table.getY() + s.cy() - hgt / 2f));
        a.setDuration(MOVE_MS); a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator()); moving = a;
        scene.once(a, () -> { m.setVisibility(View.INVISIBLE); table.hidden = -1; table.invalidate(); });   // through the scene: it stops with everything else when another screen comes in front
    }

    /** the round is over: its points to the board, then the round's result or the podium */
    private void settle() {
        if (screen != Screen.PLAY || paused()) return;
        later(null, 0);
        DominoGame.RoundResult r = tb.game.lastRound();
        score.newRound();
        if (r.winner >= 0) score.add(r.winner, r.points);
        boolean over = tb.state() == DominoTable.State.GAME_END;
        play(over ? QuizSound.FANFARE : QuizSound.CHIME);
        screen = over ? Screen.END : Screen.ROUND; endSel = 0;
        redraw();
    }

    // ---------------------------------------------------------------- the drawing: tiles of lines and circles

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final float[][][] PIPS = {{}, {{0, 0}}, {{-1, -1}, {1, 1}}, {{-1, -1}, {0, 0}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}},
        {{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}}};

    /** one tile from the middles of its two halves: a rounded ivory face on its darker foot, the line between the halves with its gold pin, the pips. FOCUSED: a saffron frame; DIM: faded. */
    private void tile(Canvas c, float x1, float y1, int v1, float x2, float y2, int v2, float u, int style) {
        boolean upright = x1 == x2; int fade = style == DIM ? 0x70 : 0xFF;
        float gap = u * .035f, foot = u * .06f, r = u * .16f;
        float l = Math.min(x1, x2) - u / 2 + gap, rt = Math.max(x1, x2) + u / 2 - gap, t = Math.min(y1, y2) - u / 2 + gap, b = Math.max(y1, y2) + u / 2 - gap;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(GameLook.soft(GameLook.FOOT, fade)); c.drawRoundRect(l, t, rt, b, r, r, paint);
        paint.setColor(GameLook.soft(style == FOCUSED ? GameLook.GOLD : GameLook.CARD, fade)); c.drawRoundRect(l, t, rt, b - foot, r, r, paint);
        if (style == FOCUSED) { float in = u * .09f; paint.setColor(GameLook.CARD); c.drawRoundRect(l + in, t + in, rt - in, b - foot - in, r * .6f, r * .6f, paint); }
        float mx = (x1 + x2) / 2, my = (y1 + y2) / 2 - foot / 2, in = u * .17f;
        paint.setColor(GameLook.soft(GameLook.WORD, style == DIM ? 0x30 : 0x55)); paint.setStrokeWidth(u * .04f);
        if (upright) c.drawLine(l + in, my, rt - in, my, paint); else c.drawLine(mx, t + in, mx, b - foot - in, paint);
        paint.setColor(GameLook.soft(GameLook.PIN, fade)); c.drawCircle(mx, my, u * .06f, paint);
        paint.setColor(GameLook.soft(GameLook.WORD, style == DIM ? 0x80 : 0xFF));
        pips(c, x1, y1 - foot / 2, v1, u, upright); pips(c, x2, y2 - foot / 2, v2, u, upright);
    }
    private void pips(Canvas c, float x, float y, int v, float u, boolean upright) {
        float d = u * .24f, rad = u * .085f;
        for (float[] p : PIPS[v]) c.drawCircle(x + (upright ? p[0] : -p[1]) * d, y + (upright ? p[1] : p[0]) * d, rad, paint);   // a lying tile is the standing one turned
    }

    /** one tile as a view: a tile of the hand, and the tile that slides */
    final class TileView extends View {
        private int a, b, style; private boolean upright = true; private float u;
        TileView(Context c) { super(c); }
        void set(int a, int b, boolean upright, float u, int style) { this.a = a; this.b = b; this.upright = upright; this.u = u; this.style = style; invalidate(); }
        void style(int s) { if (s != style) { style = s; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            if (upright) tile(c, u / 2, u / 2, a, u / 2, u * 1.5f, b, u, style); else tile(c, u / 2, u / 2, a, u * 1.5f, u / 2, b, u, style);
        }
    }

    /** the table: the chain as its snake, the two open ends marked; while an end is being chosen, the tile shown on the end it would take */
    final class ChainView extends View {
        Snake snake, was; private float part = 1; private android.animation.ValueAnimator shrinking; int hidden = -1;   // `was`: how the table lay before, while it goes over to a smaller tile
        private int offered = -1, openLeft = -1; private final int high, most;
        /** a table `high` design pixels high whose tiles are at most `most` for a half */
        ChainView(Context c, int high, int most) { super(c); this.high = high; this.most = most; }
        /** lay the chain again from the game: large tiles while they are few, smaller ones as it grows. Every laid tile stays where it was unless a row is added or the unit shrinks; then the whole table glides there */
        void sync() {
            DominoGame g = tb.game;
            List<DominoGame.Placed> list = g.chain(); int anchor = g.anchor(); offered = -1;
            if (tb.state() == DominoTable.State.CHOOSE_END && !onPhones()) {   // a tile still in a phone's hand is never shown here
                List<DominoGame.Placed> with = g.chainWith(g.turn(), g.hand(g.turn()).get(tb.focus()), tb.end());
                if (with != null) { list = with; if (tb.end() == DominoGame.LEFT) { anchor++; offered = 0; } else offered = list.size() - 1; }
            }
            openLeft = anchor;
            Snake old = snake; snake = Snake.lay(list, anchor, px(1728), px(high), px(most));
            hidden = -1; if (shrinking != null) shrinking.cancel();
            if (animate && old != null && old.slots.length > 0 && snake.slots.length > 0 && old.moved(snake)) {
                was = old; part = 0;
                android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1); shrinking = a; a.setDuration(MOVE_MS); a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
                a.addUpdateListener(v -> { part = (Float) v.getAnimatedValue(); invalidate(); });
                scene.once(a, () -> { part = 1; was = null; invalidate(); });
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            if (snake == null) return;
            Snake now = was == null ? snake : snake.from(was, part); Snake.Slot[] s = now.slots; float u = now.unit;
            for (int i = 0; i < s.length; i++) if (i != hidden) tile(c, s[i].x1, s[i].y1, s[i].v1, s[i].x2, s[i].y2, s[i].v2, u, i == offered ? FOCUSED : PLAIN);
            DominoTable.State st = tb.state();
            if (s.length == 0 || hidden >= 0 || st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END) return;
            if (offered != 0) end(c, s[0], openLeft == 0, u);                 // the open ends: a saffron frame on the half that takes the next tile
            if (offered != s.length - 1) end(c, s[s.length - 1], false, u);
        }
        private void end(Canvas c, Snake.Slot s, boolean firstHalf, float u) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(u * .10f); paint.setColor(GameLook.GOLD);
            float x = firstHalf ? s.x1 : s.x2, y = firstHalf ? s.y1 : s.y2, k = u / 2 - u * .07f, r = u * .16f;
            if (s.tile.isDouble()) c.drawRoundRect(Math.min(s.x1, s.x2) - k, Math.min(s.y1, s.y2) - k, Math.max(s.x1, s.x2) + k, Math.max(s.y1, s.y2) + k, r, r, paint);
            else c.drawRoundRect(x - k, y - k, x + k, y + k, r, r, paint);
        }
    }
}
