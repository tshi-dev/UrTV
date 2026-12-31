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
    /** the 1920 x 1080 design (the drawing of 27 Dec 2026): the players' cards, the stones on the wood, the tray with the hand. Up to MANY stones stand at the full size between the words on both sides, more of them smaller over the whole width with the words above */
    static final int EDGE = 56, SEAT_Y = 92, SEAT_H = 190, TABLE_Y = 304, TABLE_H = 460, UNIT = 132, HAND_FOOT = 1024, HAND_U = 112, MANY = 7, MANY_U = 90, LIFT = 28;
    /** the table when the hands are on the phones: the whole wood under the cards, so with bigger stones */
    static final int PHONE_H = 600, PHONE_UNIT = 160;
    static final int PLAIN = 0, FOCUSED = 1, DIM = 2;

    private Screen screen = Screen.SETUP;
    private GameChips chips; private DominoTable tb; private GameScore score; private String[] names; private int[] who = new int[0]; private int endSel;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Runnable pending;
    private ChainView chain; private TileView mover;
    private final List<View> barViews = new ArrayList<>(), handViews = new ArrayList<>(), rowViews = new ArrayList<>();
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
            String head = end ? score.rank(i) == 1 && !score.nobody() ? score.tie() ? S.p("تعادل في المركز الأول") : S.p("أنت الأول") : S.p("مركزك %s", num(score.rank(i))) : r.winner < 0 ? S.p("تعادل") : won ? S.p("كسبت الجولة") : S.p("الجولة لـ %s", seatName(r.winner));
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

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private boolean byPhones() { return showing() || onPhones(); }
    @Override protected int[][] howtoRemote() { return new int[][] {{1500, 2200}, {1500, 800, 2000}, {1200, 1500, 2600}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        DominoTable t = tb; GameScore sc = score; Screen on = screen; String[] n = names; int[] w = who; ChainView ch = chain; TileView mv = mover; boolean go = goneShown, ph = s.way.equals(HowToScript.PHONES); int b = s.beat;
        List<List<View>> kept = new ArrayList<>(); for (List<View> l : java.util.Arrays.asList(barViews, handViews, rowViews)) kept.add(new ArrayList<>(l)); List<TileView> tiles = new ArrayList<>(handTiles);
        try {
            names = ph ? showNames(2) : teamNames(2); who = GamePeople.table(null, 2, 0); score = new GameScore(2); screen = Screen.PLAY; goneShown = false;
            int done = s.step == 0 ? 8 : s.step == 1 ? b == 2 ? 9 : 8 : b == 0 ? 12 : 13; DominoGame g = new DominoGame(DominoGame.TARGETS[0], HowToShow.STONES, HowToShow.YARD);
            for (int i = 0; i < done; i++) { int[] m = HowToShow.MOVES[i]; g.play(i % 2, new Tile(m[0], m[1]), m[2] == 0 ? DominoGame.LEFT : DominoGame.RIGHT); }
            tb = new DominoTable(g); if (!ph && !(s.step == 0 && b == 0) && done != 9 && done != 13) tb.ok();
            if (s.step == 2 && b == 2) { score.newRound(); score.add(0, g.lastRound().points); screen = Screen.ROUND; }
            if (!ph) v.remote(s.step == 0 && b == 1 || s.step == 1 && b == 1 || s.step == 2 && b == 0 ? HowToScene.OK : HowToScene.NONE); draw();
        } finally {
            tb = t; score = sc; screen = on; names = n; who = w; chain = ch; mover = mv; goneShown = go; handTiles.clear(); handTiles.addAll(tiles);
            int i = 0; for (List<View> l : java.util.Arrays.asList(barViews, handViews, rowViews)) { l.clear(); l.addAll(kept.get(i++)); }
        }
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
                scores(S.t("خلصت اللعبة"), score.nobody() ? S.t("ما فاز أحد هالمرة") : score.tie() ? S.t("تعادل في المركز الأول") : S.t("الفوز من نصيب %s", names[best[0]]), score, names, who, false, endSel);
                hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
            }
        }
    }

    /** the wooden table is behind every page of the game, in both looks; under the kit's own pages and the points it is darker, so that their words lead */
    private void wood() { onGround(GameLook.WOOD); scene.table("wood"); }
    @Override protected boolean ownGround() { wood(); root.addView(rect(GameLook.soft(GameLook.WORD, 0x8C)), at(-1, -1, 0, 40)); return true; }
    private void ground() { ownGround(); }
    /** the card of player i: its left edge in Arabic (the first player at the right, as people read) and its width; two stand at the two sides with the stones to draw between them */
    private float seatW() { int n = tb.game.players; return n == 2 ? 610 : (1920 - 2 * EDGE - (n - 1) * 18) / (float) n; }
    private float seatX(int i) { float w = seatW(); return tb.game.players == 2 ? i == 0 ? 1920 - EDGE - w : EDGE : 1920 - EDGE - w - i * (w + 18); }
    /** where a tile comes from when its player holds the hand somewhere else: their card */
    private float[] seatMiddle(int i) { return new float[] {px(mirror(seatX(i) + seatW() / 2)), px(SEAT_Y + SEAT_H / 2f)}; }
    private float mirror(float x) { return rtl ? x : 1920 - x; }

    /** the table, built once for a turn of play; after this only the groups below are replaced */
    private void drawTable() {
        barViews.clear(); handViews.clear(); rowViews.clear(); handTiles.clear();
        wood(); int h = byPhones() ? PHONE_H : TABLE_H;
        chain = new ChainView(this, h, byPhones() ? PHONE_UNIT : UNIT); root.addView(chain, at(1728, h + 14, 96, TABLE_Y));   // 14 more for the side and the shadow of the lowest stone
        mover = new TileView(this); mover.setVisibility(View.INVISIBLE);
        root.addView(mover, new FrameLayout.LayoutParams(px(2 * UNIT), px(2 * UNIT), Gravity.LEFT | Gravity.TOP));
        chain.sync();
        whole = true; bar(); hand(); row(); whole = false;
        if (posing()) return;   // nobody plays on over a round for show
        if (tb.state() == DominoTable.State.BOT) later(botMove, BOT_MS);
        else if (tb.state() == DominoTable.State.ROUND_END || tb.state() == DominoTable.State.GAME_END) later(settle, SETTLE_MS);
    }

    private boolean whole;   // the whole table is being drawn

    /** replaces one group of views: the old ones leave, what `build` adds is the new group */
    private void group(List<View> g, Runnable build) {
        for (View v : g) root.removeView(v);
        g.clear();
        int n = root.getChildCount();
        build.run();
        for (int i = n; i < root.getChildCount(); i++) g.add(root.getChildAt(i));
        if (!whole) GameLetters.grow(g, S.sit());   // R-1762: after a tile only this group is new; with the whole page GameActivity.redraw does it
        if (mover != null) mover.bringToFront();
    }

    /** how many tiles a player holds, in words: this is all the TV says about a hand on a phone */
    private String countWord(int n) { return n == 1 ? S.t("حجر واحد") : n == 2 ? S.t("حجرين") : n <= 10 ? S.t("%s أحجار", num(n)) : S.t("%s حجر", num(n)); }
    /** the line under a name: how many stones, and whose turn it is */
    private String seatLine(int i, boolean on) { return countWord(tb.game.count(i)) + (!on ? "" : S.sep() + (i < tb.people() ? S.t("دوركم") : S.t("يلعب الحين"))); }

    /** the people at the table on their cards; the card of the one to move is saffron. Between two players lie the stones to draw. */
    private void bar() {
        scene.stop();
        group(barViews, new Runnable() { @Override public void run() {
            DominoTable.State st = tb.state();
            int turn = st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END ? -1 : tb.game.turn();
            for (int i = 0; i < tb.game.players; i++) { View v = seat(i, i == turn); if (turn >= 0 && i != turn) v.setAlpha(.55f); root.addView(v, scene.box(seatW(), SEAT_H + 14, seatX(i), SEAT_Y)); }
            if (tb.game.players != 2) return;
            int left = tb.game.boneyard(); String t = left == 0 ? S.t("ما بقي حجر للسحب") : S.t("السحب: %s", num(left));
            if (left > 0) root.addView(new PileView(DominoActivity.this, Math.min(4, left)), scene.box(300, 160, 810, 86));
            root.addView(oneLine(white(t, 34, false), 460), scene.box(480, 56, 720, left > 0 ? 250 : 160));
        } });
    }
    private View seat(int i, boolean on) {
        float w = seatW(), man = scene.on() ? w > 500 ? 170 : 128 : 0, big = w > 500 ? 56 : 44, points = w > 500 ? 104 : 76; int words = on ? GameLook.WORD : GameLook.WHITE;
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(Dir.layout()); f.setBackground(raised(on ? GameLook.GOLD : GameLook.SEAT, 36, 14)); f.setClipToOutline(true);
        if (man > 0) scene.manIn(f, who[i], tb.game.count(i) == 0 ? GamePeople.WON : GamePeople.CALM, rtl ? w - 24 - man / 2 : 24 + man / 2, SEAT_H + 6, man);
        String p = num(score.points[i]); float pw = Math.max(points * .8f, measure(p, points) + 12), from = man > 0 ? man + 44 : 36, room = w - from - pw - 40;
        TextView n = text(names[i], fitLine(names[i], big, room), words, true); oneLine(n, room); put(f, n, room, 104, from, 22);
        String sub = seatLine(i, on); if (measure(sub, 28) > room) sub = countWord(tb.game.count(i));   // four cards in English: the saffron card says whose turn it is
        TextView l = text(sub, fitLine(sub, 34, room), words, false); oneLine(l, room); put(f, l, room, 56, from, 112);
        TextView v = centered(p, points, words, true); v.setSingleLine(true); put(f, v, pw, SEAT_H - 20, w - pw - 24, 10);
        f.setContentDescription(names[i] + ": " + sub + S.sep() + S.t("%s نقطة", p));
        return f;
    }
    private void put(FrameLayout f, View v, float w, float h, float start, float top) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.TOP | Gravity.START); p.setMarginStart(px(start)); p.topMargin = px(top); f.addView(v, p); }

    /** the wooden tray the hand stands in, `w` wide in the middle of the screen */
    private void tray(float w, float y) {
        View t = new View(this); t.setBackground(round(GameLook.TRAY, 34)); root.addView(t, at(w, 1048 - y, 960 - w / 2, y));
        View e = new View(this); e.setBackground(round(GameLook.TRAY_EDGE, 10)); root.addView(e, at(w, 20, 960 - w / 2, y));
    }

    private void hand() {
        group(handViews, new Runnable() { @Override public void run() {
            handTiles.clear();
            DominoTable.State st = tb.state();
            int turn = tb.game.turn(), shown = tb.shown();
            if (byPhones()) return;   // the hands are on the phones, never on the TV
            if (st == DominoTable.State.HANDOVER) {   // no hand on the screen until its owner says so
                tray(1920 - 2 * EDGE, 812);
                TextView a = text(S.t("دور %s", names[turn]), 80, GameLook.WHITE, true); root.addView(oneLine(a, 1060), at(1080, 116, 110, 838));
                root.addView(text(S.t("الباقين: غطّوا عيونكم"), 46, GameLook.LAMP, true), at(1080, 68, 112, 954));
                String go = S.t("أظهر أحجاري"); root.addView(pill(go, fitLine(go, 52, 440), true, true), atEnd(520, 144, 100, 856));
                return;
            }
            if (shown < 0) return;
            List<Tile> h = tb.game.hand(shown); int n = h.size(); boolean many = n > MANY;
            boolean mine = st == DominoTable.State.TURN || st == DominoTable.State.CHOOSE_END;
            float u = many ? Math.min(MANY_U, (1920 - 2 * EDGE - 60) / (n * 1.14f)) : HAND_U, step = many ? u * 1.14f : HAND_U + (n > 6 ? 20 : 26), wide = n * step - (step - u), x0 = 960 - wide / 2;   // 21 stones, the most a hand can hold, still stand whole
            tray(Math.max(wide + 72, many ? 0 : 620), HAND_FOOT - u * 1.4f);
            for (int i = 0; i < n; i++) {
                TileView v = new TileView(DominoActivity.this);
                v.set(h.get(i).low, h.get(i).high, true, px(u), mine ? (i == tb.focus() ? FOCUSED : tb.fits(i) ? PLAIN : DIM) : PLAIN);
                root.addView(v, at(u, u * TILE_H, x0 + i * step, HAND_FOOT - 2 * u));
                handTiles.add(v);
            }
        } });
    }

    /** the words beside the tray: what to do at the start side (with the one button when no tile fits), what just happened and the target at the end side. With many stones the tray takes the width and they stand in a line above it; with phones under the table. */
    private void row() {
        group(rowViews, new Runnable() { @Override public void run() {
            DominoTable.State st = tb.state(); DominoGame g = tb.game; boolean ph = byPhones(), over = st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END;
            if (st == DominoTable.State.HANDOVER && !ph) return;
            int b = ph ? -1 : tb.button(); String said = null;
            if (!g.events().isEmpty()) {
                DominoGame.Event e = g.events().get(g.events().size() - 1);
                said = e.kind == DominoGame.PASS ? S.t("%s مرّر الدور", names[e.player]) : e.kind == DominoGame.DRAW ? S.t("%s سحب حجر", names[e.player]) : null;
            }
            String target = S.t("الهدف: %s", num(g.target));
            if (ph) {
                goneShown = gone(); String go = goneShown ? S.t("جوال %s مو متصل، خلّ الكمبيوتر يلعب الدور", names[g.turn()]) : null;
                if (go != null) { root.addView(pill(go, fitLine(go, 44, 1100), true, true), scene.box(1240, 110, 340, 926)); return; }
                String head = over ? S.t("خلصت الجولة") : S.t("دور %s", names[g.turn()]);
                if (over) root.addView(oneLine(text(head, 60, GameLook.WHITE, true), 860), at(880, 96, EDGE, 942));
                else speaks("", head, who[g.turn()], GamePeople.THINK, playerColour(g.turn()), 1920 - EDGE - 880, 922, 880, 126);
                end(said == null ? target : said + S.sep() + target, 36, 880, 960); return;
            }
            boolean many = tb.shown() >= 0 && g.count(tb.shown()) > MANY; String head, more = null;
            if (over) head = S.t("خلصت الجولة");
            else if (st == DominoTable.State.BOT) head = S.t("يلعب %s", names[g.turn()]);
            else if (b != -1) { head = S.t("ما عندكم حجر يركب"); more = b == DominoGame.DRAW ? S.t("سحب") : S.t("تمرير"); }
            else if (st == DominoTable.State.CHOOSE_END) { head = S.t("حطوا الحجر"); more = S.t("على اليمين أو اليسار"); }
            else { head = S.t("اختاروا حجر"); more = S.t("الفاتح يركب"); }
            if (many) {
                if (b != -1) { root.addView(pill(more, 42, true, true), at(340, 86, EDGE - 13, 752)); root.addView(oneLine(text(head, 44, GameLook.WHITE, true), 760), at(780, 64, EDGE + 350, 763)); }
                else root.addView(oneLine(text(more == null ? head : head + S.sep() + more, 44, GameLook.WHITE, true), 960), at(980, 64, EDGE, 748));
                end(said == null ? target : said, 36, 700, 756); return;
            }
            float w = b != -1 ? 400 : 440; TextView h = text(head, fitSize(head, 54, w, b != -1 ? 150 : 84, b != -1 ? 2 : 1), GameLook.WHITE, true); h.setMaxLines(b != -1 ? 2 : 1); h.setGravity(Gravity.BOTTOM | Gravity.START);
            root.addView(h, at(w, b != -1 ? 150 : 84, EDGE, b != -1 ? 782 : 872));
            if (b != -1) root.addView(pill(more, 50, true, true), at(380, 116, EDGE - 13, 938));
            else if (more != null) root.addView(oneLine(text(more, 40, GameLook.WHITE, false), 440), at(440, 64, EDGE, 956));
            if (said != null) end(said, 40, 400, 886);
            end(target, 34, 400, 956);
        } });
    }
    /** one line that ends at the end side */
    private void end(String t, float size, float w, float y) {
        TextView v = oneLine(text(t + "\u00A0", size, GameLook.WHITE, false), w); v.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); root.addView(v, atEnd(w, 60, EDGE - 8, y));   // the narrow space at its end is room for the tail of the last letter, which the view would cut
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
        if (back) { if (tb.back()) { chain.invalidate(); row(); } else openPause(); return; }
        int focus = tb.focus(), events = tb.game.events().size();
        int c = ok ? tb.ok() : dx != 0 ? tb.move(was == DominoTable.State.CHOOSE_END ? (rtl ? -dx : dx) : dx) : DominoTable.NOTHING;   // the ends are left and right as the eye sees them
        if (c == DominoTable.NOTHING) return;
        if (c == DominoTable.FOCUS) {   // an arrow: two tiles of the hand, or the chain's two ends; nothing else is touched
            if (was == DominoTable.State.CHOOSE_END) chain.invalidate();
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
        row();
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
        int w = Math.round(upright ? u : 2 * u), hgt = Math.round(u * (upright ? TILE_H : TILE_H - 1)), mid = Math.round(upright ? u : u / 2);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mover.getLayoutParams();
        if (lp.width != w || lp.height != hgt) { lp.width = w; lp.height = hgt; mover.setLayoutParams(lp); }
        mover.set(s.v1, s.v2, upright, u, PLAIN);
        mover.setX(fromX - w / 2f); mover.setY(fromY - mid);
        mover.setVisibility(View.VISIBLE); mover.bringToFront();
        chain.hidden = index; chain.invalidate();
        final TileView m = mover; final ChainView table = chain;
        android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofPropertyValuesHolder(m, android.animation.PropertyValuesHolder.ofFloat(View.X, table.getX() + s.cx() - w / 2f), android.animation.PropertyValuesHolder.ofFloat(View.Y, table.getY() + s.cy() - mid));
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

    /** a view of one tile is this high for a half of 1: the two halves and the side it stands on */
    static final float TILE_H = 2.14f;
    private static final float DEEP = .11f;
    /** what is under a tile: its shadow on the wood and its side; drawn for every tile before the first face, so that none lies over a neighbour */
    private void side(Canvas c, float x1, float y1, float x2, float y2, float u, int style) {
        float gap = u * .035f, r = u * .17f, l = Math.min(x1, x2) - u / 2 + gap, rt = Math.max(x1, x2) + u / 2 - gap, t = Math.min(y1, y2) - u / 2 + gap, b = Math.max(y1, y2) + u / 2 - gap;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(GameLook.soft(GameLook.WORD, 0x48)); c.drawRoundRect(l + u * .02f, t + u * .1f, rt + u * .035f, b + u * (DEEP + .03f), r, r, paint);
        paint.setColor(style == FOCUSED ? GameLook.STONE_ON : style == DIM ? GameLook.STONE_OFF_SIDE : GameLook.STONE_SIDE); c.drawRoundRect(l, t + u * DEEP, rt, b + u * (DEEP - .035f), r, r, paint);
    }
    /** one tile from the middles of its two halves: the ivory face, the line between the halves with its pin, the pips. FOCUSED: the whole stone is saffron; DIM: it does not fit now. */
    private void face(Canvas c, float x1, float y1, int v1, float x2, float y2, int v2, float u, int style) {
        boolean upright = x1 == x2; float gap = u * .035f, r = u * .17f;
        float l = Math.min(x1, x2) - u / 2 + gap, rt = Math.max(x1, x2) + u / 2 - gap, t = Math.min(y1, y2) - u / 2 + gap, b = Math.max(y1, y2) + u / 2 - gap, mx = (x1 + x2) / 2, my = (y1 + y2) / 2, k = u * .025f, in = u * .17f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(style == FOCUSED ? GameLook.GOLD : style == DIM ? GameLook.STONE_OFF : GameLook.CARD); c.drawRoundRect(l, t, rt, b, r, r, paint);
        paint.setColor(GameLook.STONE_LINE); if (upright) c.drawRoundRect(l + in, my - k, rt - in, my + k, k, k, paint); else c.drawRoundRect(mx - k, t + in, mx + k, b - in, k, k, paint);
        paint.setColor(GameLook.STONE_ON); c.drawCircle(mx, my, u * .075f, paint);
        paint.setColor(style == DIM ? GameLook.soft(GameLook.WORD, 0xB4) : GameLook.WORD);
        pips(c, x1, y1, v1, u, upright); pips(c, x2, y2, v2, u, upright);
    }
    private void pips(Canvas c, float x, float y, int v, float u, boolean upright) {
        float d = u * .26f, rad = u * .095f;
        for (float[] p : PIPS[v]) c.drawCircle(x + (upright ? p[0] : -p[1]) * d, y + (upright ? p[1] : p[0]) * d, rad, paint);   // a lying tile is the standing one turned
    }

    /** one tile as a view: a tile of the hand, and the tile that slides */
    final class TileView extends View {
        private int a, b, style; private boolean upright = true; private float u;
        TileView(Context c) { super(c); }
        void set(int a, int b, boolean upright, float u, int style) { this.a = a; this.b = b; this.upright = upright; this.u = u; this.style = style; lift(); invalidate(); }
        void style(int s) { if (s != style) { style = s; lift(); invalidate(); } }
        /** the chosen stone stands a little higher */
        private void lift() { setTranslationY(style == FOCUSED ? -px(LIFT) : 0); }
        @Override protected void onDraw(Canvas c) {
            float x = upright ? u / 2 : u * 1.5f, y = upright ? u * 1.5f : u / 2;
            side(c, u / 2, u / 2, x, y, u, style); face(c, u / 2, u / 2, a, x, y, b, u, style);
        }
    }

    /** the stones to draw, on their faces: as many backs as are left, four at most */
    final class PileView extends View {
        private final int n; private final android.graphics.Path mark = new android.graphics.Path();
        PileView(Context c, int n) { super(c); this.n = n; }
        @Override protected void onDraw(Canvas c) {
            float k = getWidth() / 300f, u = 72 * k, r = u * .17f, x0 = (getWidth() - u - (n - 1) * 34 * k) / 2; paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < n; i++) {
                float x = x0 + i * 34 * k, y = (9 - i * 3) * k, mx = x + u / 2;
                paint.setColor(GameLook.STONE_BACK_SIDE); c.drawRoundRect(x, y + 7 * k, x + u, y + 7 * k + 2 * u, r, r, paint);
                paint.setColor(GameLook.STONE_BACK); c.drawRoundRect(x, y, x + u, y + 2 * u, r, r, paint);
                mark.rewind(); mark.moveTo(mx, y + u * .62f); mark.lineTo(mx + u * .24f, y + u); mark.lineTo(mx, y + u * 1.38f); mark.lineTo(mx - u * .24f, y + u); mark.close(); paint.setColor(GameLook.STONE_MARK); c.drawPath(mark, paint);
            }
        }
    }

    /** the table: the chain as its snake with the two places where the next tile goes; while an end is being chosen, the tile lies in the place it would take */
    final class ChainView extends View {
        Snake snake, was; private float part = 1; private android.animation.ValueAnimator shrinking; int hidden = -1;   // `was`: how the table lay before, while it goes over to a smaller tile
        private final int high, most; private final DominoTable of = tb; private final boolean away = byPhones();   // the table it was made for: a round for show is drawn after the game's own is back in its place
        /** a table `high` design pixels high whose tiles are at most `most` for a half */
        ChainView(Context c, int high, int most) { super(c); this.high = high; this.most = most; }
        /** lay the chain again from the game: large tiles while they are few, smaller ones as it grows. Every laid tile stays where it was unless a row is added or the unit shrinks; then the whole table glides there */
        void sync() {
            DominoGame g = of.game;
            Snake old = snake; snake = Snake.open(g.chain(), g.anchor(), px(1728), px(high), px(most));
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
            for (int i = 0; i < s.length; i++) if (i != hidden) side(c, s[i].x1, s[i].y1, s[i].x2, s[i].y2, u, PLAIN);
            for (int i = 0; i < s.length; i++) if (i != hidden) face(c, s[i].x1, s[i].y1, s[i].v1, s[i].x2, s[i].y2, s[i].v2, u, PLAIN);
            DominoTable.State st = of.state();
            if (s.length == 0 || hidden >= 0 || was != null || st == DominoTable.State.ROUND_END || st == DominoTable.State.GAME_END) return;
            boolean asks = st == DominoTable.State.CHOOSE_END && !away;   // a tile still in a phone's hand is never shown here
            free(c, now.left, of.game.left(), u, asks && of.end() == DominoGame.LEFT); free(c, now.right, of.game.right(), u, asks && of.end() == DominoGame.RIGHT);
        }
        /** the place at an open end: a soft light on the wood, or the tile in hand as it would lie there, its `near` half at the chain */
        private void free(Canvas c, Snake.Slot s, int near, float u, boolean chosen) {
            if (s == null) return;
            if (chosen) { int far = of.game.hand(of.game.turn()).get(of.focus()).other(near); side(c, s.x1, s.y1, s.x2, s.y2, u, FOCUSED); face(c, s.x1, s.y1, near, s.x2, s.y2, far, u, FOCUSED); return; }
            float k = u / 2 - u * .035f; paint.setStyle(Paint.Style.FILL); paint.setColor(GameLook.soft(GameLook.GOLD, 0x5C));
            c.drawRoundRect(Math.min(s.x1, s.x2) - k, Math.min(s.y1, s.y2) - k, Math.max(s.x1, s.x2) + k, Math.max(s.y1, s.y2) + k, u * .17f, u * .17f, paint);
        }
    }
}
