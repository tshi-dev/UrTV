package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import sa.urtv.screensaver.games.hive.HiveBank;
import sa.urtv.screensaver.games.hive.HiveBoard;
import sa.urtv.screensaver.games.hive.HiveGame;

/**
 * «خلية الحروف» (games/letter-hive/SPEC.md, docs/GAMES-KIT.md, docs/GAMES-LOOK.md): two teams, one remote. The whole screen is the hive: 5 rows of 5 letters, and around
 * them the cells of the sides, team 1's right and left, team 2's above and below. The team in turn moves over it and presses OK on a letter, answers its question aloud, OK shows the answer and
 * the host says who answered. The first team to join its
 * two sides wins. The rules are HiveGame (plain Java, tests/HiveTest.java); this class only draws and passes the keys on.
 */
public class LetterHiveActivity extends GameActivity {
    private enum Screen { SETUP, LOBBY, BOARD, ASK, WON }

    private Screen screen = Screen.SETUP;
    private GameChips chips;
    private HiveBank bank;
    private HiveGame game;
    private String[] names;
    private int focus = HiveBoard.cell(2, 2), sel;
    private Clock tag; private int[][] who = new int[0][];
    private HiveGame.Phase drawn;
    private boolean drawnUp;
    private int taken = -1;    // the cell that has just been won: it turns to its team's colour once
    private int buzzed = -1;   // with phones: the seat whose phone buzzed first on this question
    private boolean byHand;    // the phones took this question over when its time was up or its answer was out: the host says who had it, as with the remote alone
    private final FirstPress race = new FirstPress();   // who may still press on this question
    // the game's clock stands still while the pause card is up
    private long pausedAt, pausedFor;

    @Override protected String id() { return "letter-hive"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected boolean inPlay() { return screen == Screen.BOARD || screen == Screen.ASK; }

    /** the words for the wrong choices; null: the choices come from the questions alone */
    private byte[] nearWords() { try (java.io.InputStream in = getAssets().open("games/hive-near.json")) { return Bounded.readAll(in, GamesBoardData.HIVE_BYTES); } catch (java.io.IOException | RuntimeException e) { return null; } }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Map<?, ?> index = GameData.load(this, "letter-hive", GamesBoardData::hiveIndex, GamesBoardData::hiveIndex);
        Map<?, ?> samples = GameData.load(this, "khanat", GamesBoardData::samples, GamesBoardData::samples);
        final List<QuizPick.Item> base = QuizBank.load(this);
        final byte[] near = nearWords();
        bank = GamesBoardData.near(GamesBoardData.hive(base, index, samples), near);
        QuizBank.withExtras(this, base, merged -> { if (!isFinishing() && !isDestroyed() && screen != Screen.BOARD && screen != Screen.ASK) bank = GamesBoardData.near(GamesBoardData.hive(merged, index, samples), near); });   // the packs of questions come from a thread; a game in play keeps its bank
        GameData.refresh(this, "letter-hive", GamesBoardData::hiveIndex, GamesBoardData.HIVE_BYTES);
        QuizBank.refresh(this);
        names = teamNames(2);
        chips = new GameChips();
        chips.add("level", S.t("المستوى"), new String[] {S.t("متنوع"), S.t("سهل"), S.t("متوسط")}, 0);
        chips.add("kids", S.t("الفئة"), new String[] {S.t("للجميع"), S.t("أطفال")}, 0);
        chips.add("time", S.t("وقت السؤال"), new String[] {S.t("%s ثانية", num(15)), S.t("%s ثانية", num(20)), S.t("%s ثانية", num(30)), S.t("بدون وقت")}, 0);
        chips.add("options", S.t("زر الخيارات"), new String[] {S.tv(ON_OFF[1]), S.tv(ON_OFF[0])}, 0);
        chips.add("steal", S.t("فرصة للفريق الآخر"), new String[] {S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0);
        chips.add("next", S.t("من يختار الحرف"), new String[] {S.t("من يجاوب صح يختار الحرف"), S.t("بالتناوب")}, 0);
        modeChip(chips);
        remembered(soundChip(chips)); onChips(chips);
    }
    /** with no time there is no moment for the other team's turn: its place says why (whoever said it is chosen under the answer all the same) */
    @Override protected void onChips(GameChips c) { c.hide("steal", HiveGame.SECONDS[c.picked("time")] == 0, S.t("تحتاج وقت للسؤال")); }

    private long clock() { return (pausedAt != 0 ? pausedAt : System.currentTimeMillis()) - pausedFor; }
    @Override protected void onPauseChanged(boolean paused, long now) {
        if (paused) pausedAt = now; else if (pausedAt != 0) { pausedFor += now - pausedAt; pausedAt = 0; }
    }

    @Override protected String namesKind() { return "teams"; }
    @Override protected int namesCount() { return 2; }

    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    /** a phone's team: the phones take the two teams in turn (first phone team 1, second team 2, third team 1 ...) */
    private int teamOf(int seat) { return seat % 2; }
    private void startWithPhones() {
        if (takeSeats(2, GamePhoneRoom.MAX_PLAYERS, null) == null) return;
        begin();
    }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (chips.picked("phones") == 1) {
            if (!allHere()) { closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return; }   // all here: «العب من جديد» with the same people
        } else closePhones();   // the switch is off: the remote plays alone, as it always did
        begin();
    }
    private void begin() {
        names = teamNames(2);   // what the people wrote on the ready screen, else the suggestions
        if (bank == null) { toast(S.t("قريبًا")); return; }
        HiveGame.Settings s = new HiveGame.Settings();
        s.level = chips.picked("level"); s.kids = chips.picked("kids") == 1; s.seconds = HiveGame.SECONDS[chips.picked("time")];
        s.challenge = chips.picked("options") == 1; s.steal = chips.picked("steal") == 1; s.alternate = chips.picked("next") == 1; s.english = en;
        Random rnd = new Random();
        game = new HiveGame(bank, s, rnd.nextBoolean() ? HiveBoard.TEAM_SIDES : HiveBoard.TEAM_TOP, this::clock, rnd);
        game.avoid(GamePrefs.recent(this, id()));
        focus = HiveBoard.cell(2, 2); taken = -1; pausedAt = 0; pausedFor = 0;
        screen = Screen.BOARD; people();
        toBoardPhones();
        redraw();
    }

    // the switch keeps the board: the phones take the two teams in turn, whoever holds them
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {2, GamePhoneRoom.MAX_PLAYERS}; }
    @Override protected String placeFor(int i) { return names[teamOf(i)]; }
    @Override protected void onSwitched(String[] seats) {
        if (buzzed >= 0) game.again();   // who was answering has no phone now: the question is open again, with the time that was left
        people(); buzzed = -1; byHand = false; if (!onPhones()) return;
        if (screen == Screen.BOARD) toBoardPhones(); else if (byHand = game.phase() == HiveGame.Phase.JUDGE || game.timeUp()) phones.room.waitAll(S.p("شوفوا التلفزيون")); else toAskPhones();
    }

    /** between questions every phone looks at the TV; its title says whose team it is */
    private void toBoardPhones() {
        buzzed = -1; byHand = false;
        if (!onPhones()) return;
        for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.WAIT, phoneName(names[teamOf(i)]), S.p("اختاروا حرفًا من الخلية"), "", null, null, -1);
    }
    /** a question is open: every phone has the buzzer, the first tap is who answers */
    private void toAskPhones() { byHand = false; if (onPhones()) race.open(phones.room.count()); buzzers(); }
    /** the button on every phone that may press: not on one that has answered this question wrong */
    private void buzzers() {
        buzzed = -1;
        if (!onPhones()) return;
        for (int i = 0; i < phones.room.count(); i++) if (race.out(i)) phones.room.hold(i, S.p("جاوبت غلط، انتظر الباقين")); else phones.room.card(i, GamePhoneRoom.ACT, phoneName(names[teamOf(i)]), S.p("حرف %s", String.valueOf(game.question().letter)), "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1);
    }
    /** the time is up or the answer is shown, and nobody pressed: a press counts no more, so the button goes from the phones */
    private void tooLate() { if (onPhones() && buzzed < 0) phones.room.waitAll(S.p("شوفوا التلفزيون")); }
    /** «غلط»: the one who answered is out for this question and the others press again; when nobody is left the answer comes */
    private void wrong() {
        race.wrong(); play(QuizSound.LOW); boolean any = false; for (int i = 0; i < phones.room.count(); i++) any |= !race.out(i) && !phones.room.left(i);
        if (any) { game.again(); buzzers(); } else { buzzed = -1; game.reveal(); tooLate(); }
    }
    private void leaveGame() {
        if (game != null) GamePrefs.remember(this, id(), new ArrayList<>(game.asked()));
    }
    @Override protected void onEndRound() { leaveGame(); closePhones(); screen = Screen.SETUP; }

    // ---------------------------------------------------------------- the keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP:
                if (keySetup(chips, back, ok, dx, dy)) start();
                break;
            case LOBBY:
                if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones();
                break;
            case BOARD:
                if (back) { openPause(); return; }
                if (ok) {
                    if (game.pick(focus)) { screen = Screen.ASK; sel = 0; effect(GameSounds.FLIP, .5f, 0); toAskPhones(); } else play(QuizSound.LOW);   // a taken hexagon
                } else {   // the focus moved: only the honeycomb is painted again (the whole screen was rebuilt per key: 19 % janky frames)
                    focus = HiveBoard.move(focus, dx > 0 ? HiveBoard.NEXT : dx < 0 ? HiveBoard.PREV : dy < 0 ? HiveBoard.UP : HiveBoard.DOWN);
                    if (hexBoard != null) { hexBoard.says(); hexBoard.invalidate(); return; }
                }
                redraw();
                break;
            case ASK:
                if (back) { openPause(); return; }
                if (ok && heard()) return;   // somebody pressed before this key: they answer, the answer is not shown over them
                boolean ph = onPhones() && !byHand, says = ph && buzzed >= 0; int n = under();
                int v = keyButtons(Math.min(sel, n - 1), n, ok, dx);
                if (v >= 0) { sel = v; redraw(); return; }
                int chosen = -1 - v;
                if (game.phase() == HiveGame.Phase.JUDGE) {
                    int who = ph ? says && chosen == 0 ? teamOf(buzzed) + 1 : 0 : chosen == 2 ? 0 : chosen == 0 ? HiveBoard.TEAM_SIDES : HiveBoard.TEAM_TOP;   // the buttons: right or wrong for the one who pressed first, never for anyone else; with the remote alone team 1, team 2, nobody
                    if (who != 0) taken = game.cell();
                    game.judge(who);
                    play(who != 0 ? QuizSound.CHIME : QuizSound.LOW);
                    if (game.phase() == HiveGame.Phase.WON) { leaveGame(); screen = Screen.WON; sel = 0; play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); }
                    else { screen = Screen.BOARD; if (who != 0) focus = nearestFree(focus); toBoardPhones(); }
                } else if (chosen == 1) { if (says) wrong(); else game.showOptions(); }
                else if (game.reveal()) { effect(GameSounds.FLIP, .5f, 0); tooLate(); }
                sel = game.phase() == HiveGame.Phase.JUDGE && !ph ? game.answering() - 1 : 0;   // «من جاوب؟» starts on the team that was answering
                redraw();
                break;
            default:
                if (back) { finish(); return; }
                if (ok) start();   // another round, as the card says
        }
    }

    /** the row under a question: show the answer (and the choices, before anyone pressed); with somebody answering, right or wrong for them alone */
    private int under() { boolean says = onPhones() && buzzed >= 0; return game.phase() == HiveGame.Phase.JUDGE ? byHand || !onPhones() ? 3 : says ? 2 : 1 : says || game.canShowOptions() ? 2 : 1; }

    /** after a hexagon is taken the focus steps to a free one beside it (or stays), so the next team starts on a letter it can pick */
    private int nearestFree(int from) {
        if (game.board.owner[from] == HiveBoard.FREE) return from;
        for (int nb : HiveBoard.neighbours(from)) if (game.board.owner[nb] == HiveBoard.FREE) return nb;
        for (int i = 0; i < HiveBoard.CELLS; i++) if (game.board.owner[i] == HiveBoard.FREE) return i;
        return from;
    }

    /** the buzzer: true when somebody has just been named, or pressed and who was first is not known yet */
    private boolean heard() {
        if (screen != Screen.ASK || game == null || !onPhones() || buzzed >= 0 || game.timeUp() || game.phase() == HiveGame.Phase.JUDGE) return false;
        int b = phones.room.firstReplied(); if (b < 0) return phones.room.pressed();
        if (!race.press(b)) return false;
        buzzed = b; sel = 0; game.press(); effect(GameSounds.TAP, .7f, 0);   // the first phone to buzz: its owner answers; the other phones are told
        phones.room.turn(b, S.p("دورك"), S.p("جاوب بصوت عالي"), S.p("الجواب عند"), S.p("شوفوا التلفزيون"));
        redraw(); return true;
    }

    @Override protected void onTick(long now) {
        boolean waits = heard() && buzzed < 0;
        if (screen != Screen.ASK || game == null || waits && game.grace()) return;
        game.tick();
        if (game.phase() != drawn || game.timeUp() != drawnUp) { if (game.timeUp()) { play(QuizSound.LOW); tooLate(); } redraw(); return; }
        if (tag != null && !game.timeUp()) tag.set(game.leftMs());
    }

    // ---------------------------------------------------------------- the screens

    /** the teams' characters: with phones the ones of the phones in each team */
    private void people() {
        who = cast(2, false); if (!onPhones()) return;
        for (int t = 0; t < 2; t++) { int n = Math.min(3, (phones.room.count() + 1 - t) / 2); if (n < 1) continue; who[t] = new int[n]; for (int k = 0; k < n; k++) who[t][k] = phones.room.look(t + 2 * k); }
    }
    private int cells(int t) { int n = 0; for (int o : game.board.owner) if (o == t + 1) n++; return n; }

    @Override protected void draw() {
        tag = null; hexBoard = null;
        if (screen == Screen.SETUP) { setup(chips, S.t("ابدأ")); return; }
        if (screen == Screen.LOBBY) { drawPhoneLobby(2, 12); return; }
        ground();
        hexBoard = new HexBoard(this); root.addView(hexBoard, scene.box(BOARD_W, BOARD_H, BOARD_X, BOARD_Y));
        if (screen == Screen.ASK) { shade(); drawAsk(); return; }
        int fresh = taken; taken = -1; int up = game.turn() - 1; if (screen == Screen.WON) { end(game.winner() - 1); return; }
        if (fresh >= 0 && scene.moves) hexBoard.turn(fresh);
        for (int t = 0; t < 2; t++) team(t, way(t), t == up ? GamePeople.WON : GamePeople.CALM);
        tagOver(up, S.t("دوركم"));
    }

    private String way(int t) { return t == 0 ? S.t("من اليمين لليسار") : S.t("من فوق لتحت"); }

    // ---- the ground: the outer cells and the band, drawn once into one picture

    /** the drawing's hive: how large a cell is, how far from the next, and where the first letter's middle is (its right side in Arabic; English is the mirror) */
    private static final float R = 114, CW = 197.45f, X0 = 960 + CW * 2.25f, Y0 = 220;
    private static float midX(int row, int col) { return X0 - col * CW - ((row & 1) != 0 ? CW / 2 : 0); }
    private static float midY(int row) { return Y0 + row * 1.5f * R; }
    /** a cell `k` times the normal size round 0, 0, its corners `grow` round */
    private static Path hex(float k, float grow) {
        float a = (CW / 2 - 6) * k - 12, b = (R - 7) * k - 14; Path p = new Path(); RectF o = new RectF();
        float[][] at = {{0, -b}, {a, -b / 2}, {a, b / 2}, {0, b}, {-a, b / 2}, {-a, -b / 2}};
        for (int i = 0; i < 6; i++) { o.set(at[i][0] - grow, at[i][1] - grow, at[i][0] + grow, at[i][1] + grow); p.arcTo(o, -120 + i * 60, 60, i == 0); }
        p.close(); return p;
    }

    private Bitmap out; private int outKind;
    private void ground() {
        onGround(GameLook.HIVE_GAP); int kind = (scene.on() ? 1 : 0) + (screen == Screen.WON && !paused() ? 2 : 0);   // the simple look has no band; at the end it is dark
        if (out == null || outKind != kind) { out = null; out = outer(scene.on(), kind > 1); outKind = kind; }
        if (out == null) return;   // no memory for it: the letters stand on the plain dark
        root.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), out));
    }
    private Bitmap outer(boolean full, boolean dark) {
        Bitmap b = GameArt.blank(px(1920), px(1080), false); if (b == null) return null;
        b.setDensity(getResources().getDisplayMetrics().densityDpi); Canvas c = new Canvas(b); c.drawColor(GameLook.HIVE_GAP); c.scale(scale, scale);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Path edge = hex(1, 12), face = hex(.96f, 11.3f);
        for (int row = -1; row <= HiveBoard.ROWS; row++) for (int col = -3; col <= HiveBoard.COLS + 2; col++) {
            boolean side = row >= 0 && row < HiveBoard.ROWS, in = side && col >= 0 && col < HiveBoard.COLS;   // a letter's place: seen only behind the kit's pages, the board covers it
            int[] two = in ? GameLook.HIVE_OUT[2] : (dark ? GameLook.HIVE_OUT_WON : GameLook.HIVE_OUT)[side ? 0 : 1]; float x = midX(row, col);
            c.save(); c.translate(rtl ? x : 1920 - x, midY(row)); p.setColor(two[1]); c.drawPath(edge, p); p.setColor(two[0]); c.drawPath(face, p); c.restore();
        }
        if (full) for (int x = 0; x <= 1920; x += 48) {   // the band of the approved drawing: diamonds, larger than the kit's; the simple look has none
            if (x == 0) { p.setColor(GameLook.HIVE_BAND); c.drawRect(0, 0, 1920, 40, p); }
            diamond(c, p, GameLook.CARD, x, 9, 15); diamond(c, p, GameLook.BRICK, x, 4, 8); diamond(c, p, GameLook.GOLD, x + 24, 17, 15); diamond(c, p, GameLook.WORD, x + 24, 9, 8);
        }
        return b;
    }
    private static void diamond(Canvas c, Paint p, int colour, float x, float w, float h) { Path d = new Path(); d.moveTo(x, 20 - h); d.lineTo(x + w, 20); d.lineTo(x, 20 + h); d.lineTo(x - w, 20); d.close(); p.setColor(colour); c.drawPath(d, p); }
    /** the hive goes dark under its band, behind a question, and behind the kit's own pages (the setup, the pause) */
    private void shade() { root.addView(rect(0xB80C121C), at(-1, -1, 0, scene.on() ? 40 : 0)); }
    @Override protected boolean ownGround() { ground(); shade(); return true; }
    @Override protected void onDestroy() { super.onDestroy(); out = null; }

    // ---- the teams

    /** a box with a foot of its own colour */
    private Drawable block(int fill, int foot, float radius, float high) {
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new Drawable[] {round(foot, radius), round(fill, radius)}); d.setLayerInset(1, 0, 0, 0, px(high)); return d;
    }
    private void put(FrameLayout f, View v, float h, float y) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, px(h), android.view.Gravity.TOP); p.topMargin = px(y); f.addView(v, p); }

    /** a team on its side of the hive: its name, how many letters it has, a few words and its people; the same size in every turn, the word over it says whose turn it is */
    private void team(int t, String words, char mood) {
        float h = 470, n = 132; boolean lost = screen == Screen.WON;
        FrameLayout f = side(t, 300, h, 48, 326, lost ? GameLook.HIVE_LOST[t] : t == 0 ? GameLook.HIVE_BLUE : GameLook.HIVE_RED, words);
        put(f, nameIn(names[t], 46, 268, GameLook.WHITE), 70, 14); count(f, t, n, 143); put(f, oneLine(centered(words, 30, GameLook.WHITE, false), 272), 62, 60 + n * 1.1f);
        men(f, t, mood, 300, h, 158);
    }
    /** a card on the team's side, `x` from the screen's edge, over its shadow */
    private FrameLayout side(int t, float w, float h, float x, float y, int fill, String words) {
        float at = t == 0 ? 1920 - x - w : x; View under = new View(this); under.setBackground(round(0x47000000, 34)); root.addView(under, scene.box(w, h, at, y + 14));
        FrameLayout f = new FrameLayout(this); f.setBackground(round(fill, 34)); f.setClipToOutline(true); f.setContentDescription(names[t] + ", " + S.t("الحروف: %s", num(cells(t))) + ", " + words); root.addView(f, scene.box(w, h, at, y)); return f;
    }
    private void count(FrameLayout f, int t, float size, float middle) { put(f, centered(num(cells(t)), size, GameLook.WHITE, true), size * 1.3f, middle - size * .65f); }
    /** two of the team's people side by side, with phones up to three, cut by the card's lower edge */
    private void men(FrameLayout f, int t, char mood, float card, float h, float one) {
        int m = Math.min(who[t].length, onPhones() ? 3 : 2); float w = m == 3 ? card * .39f : one, step = m == 3 ? card * .28f : w * .72f, first = card / 2 - (m - 1) * step / 2;
        for (int k = 0; k < m; k++) scene.manIn(f, who[t][k], mood, first + (rtl ? m - 1 - k : k) * step, h, w);
    }
    /** the end: nothing stands over the board, where the chain is bright. The winner's card is large at its side with the one button under it; the other team's is as always, darker. */
    private void end(int t) {
        team(1 - t, S.t("قريبين"), GamePeople.LOST);
        String how = t == 0 ? S.t("وصلتوا من اليمين لليسار") : S.t("وصلتوا من فوق لتحت"), won = S.t("فزتوا!"), again = S.t("جولة ثانية"); FrameLayout f = side(t, 336, 720, 40, 110, GameLook.HIVE_CELL[t + 1][0], won + " " + how);
        put(f, nameIn(names[t], 50, 300, GameLook.WHITE), 76, 18); put(f, centered(won, fitLine(won, 84, 300), GameLook.WHITE, true), 126, 74); put(f, oneLine(centered(how, 30, GameLook.WHITE, true), 304), 62, 191); count(f, t, 150, 318);
        men(f, t, GamePeople.WON, 336, 720, 178);
        TextView b = centered(again, fitLine(again, 46, 290), GameLook.WORD, true); b.setSingleLine(true); b.setPadding(0, 0, 0, px(20)); b.setBackground(block(GameLook.HIVE_CELL[3][0], GameLook.HIVE_GOLD_FOOT, 30, 12)); root.addView(b, scene.box(336, 116, t == 0 ? 1544 : 40, 866));
    }
    /** the saffron tag over the team whose turn it is */
    private TextView tagOver(int t, String words) {
        TextView v = centered(words, fitLine(words, 38, 270), GameLook.WORD, true); v.setSingleLine(true); v.setBackground(round(GameLook.GOLD, 22)); v.setPadding(0, -px(6), 0, 0); root.addView(v, scene.box(300, 60, t == 0 ? 1572 : 48, 262)); return v;
    }
    /** the seconds left on the tag, red in the last five with the tick sound */
    private final class Clock {
        private final TextView[] at; private int shown = -1; private boolean red;
        Clock(int t) { at = t < 0 ? new TextView[] {tagOver(0, " "), tagOver(1, " ")} : new TextView[] {tagOver(t, " ")}; }   // over both while either may press
        void set(long leftMs) {
            int s = (int) ((leftMs + 999) / 1000); if (s == shown) return; shown = s; String w = seconds(s); for (TextView v : at) v.setText(w);
            if (red != (s <= 5)) { red = s <= 5; for (TextView v : at) v.setBackground(round(red ? GameLook.PAPER.pink : GameLook.GOLD, 22)); }
            if (s > 0 && s <= 5) play(QuizSound.TICK);
        }
    }
    private String seconds(int s) { return s == 1 ? S.t("ثانية وحدة") : s == 2 ? S.t("ثانيتين") : s > 2 && s < 11 ? S.t("%s ثواني", num(s)) : S.t("%s ثانية", num(s)); }

    // ---- the question

    private static final float ASK_X = 400, ASK_W = 1120;

    private void drawAsk() {
        HiveGame.Question q = game.question();
        HiveGame.Phase ph = game.phase();
        drawn = ph; drawnUp = game.timeUp();
        boolean judge = ph == HiveGame.Phase.JUDGE, up = game.timeUp(), steal = ph == HiveGame.Phase.STEAL, first = buzzed >= 0 && onPhones(), race = onPhones() && !first && !judge && !up, bank = q.kind == HiveGame.Kind.BANK;
        boolean open = onPhones() && !first, hand = byHand || !onPhones();   // nobody has pressed: both teams are the same
        int on = first ? teamOf(buzzed) : judge || open ? -1 : game.answering() - 1;
        for (int t = 0; t < 2; t++) { team(t, judge || up ? way(t) : race ? S.t("أول ضغطة تجاوب") : t == on ? steal && !first ? S.t("الفرصة لكم") : S.t("جاوبوا بصوت عالي") : steal && !first ? S.t("خلص وقتهم") : S.t("ينتظرون"),
            judge && hand ? t == sel ? GamePeople.WON : GamePeople.CALM : t != on ? GamePeople.CALM : up ? GamePeople.LOST : GamePeople.THINK);
            if (on >= 0 && t != on) root.getChildAt(root.getChildCount() - 1).setAlpha(.4f); }   // the side that waits goes dim
        if (first) speaks(S.t("الجواب عند"), phones.room.name(buzzed), phones.room.look(buzzed), GamePeople.THINK, phoneColour(buzzed), on == 0 ? 1092 : 48, 38, 780, 186);
        else if (on >= 0) speaks(S.t("الدور على"), names[on], who[on][0], GamePeople.THINK, GameLook.HIVE_CELL[on + 1][0], on == 0 ? 1092 : 48, 38, 780, 186);
        if (!judge) {
            if (up) { if (on >= 0) tagOver(on, S.t("خلص الوقت")); } else if (game.settings.seconds > 0) { tag = new Clock(on); tag.set(game.leftMs()); } else if (on >= 0) tagOver(on, S.t("دوركم"));
        }
        String words = bank ? digits(q.item.q[en ? 1 : 0]) : q.kind == HiveGame.Kind.CATEGORY ? S.t("قل دولة أو مدينة أو حيوان يبدأ بحرف %s", String.valueOf(q.letter)) : S.t("قل اسم يبدأ بحرف %s", String.valueOf(q.letter));
        if (!bank) words = words.replace(" " + q.letter, "\u00A0" + q.letter);   // the letter never stands alone on the second line
        TextView ask = centered(words, fitSize(words, 70, ASK_W - 110, 196, 4), GameLook.WORD, true); ask.setMaxLines(4); ask.setLineSpacing(0, .98f); ask.setPadding(px(50), px(70), px(50), px(24)); ask.setBackground(block(GameLook.HIVE_PAPER, GameLook.HIVE_PAPER_FOOT, 44, 16)); root.addView(ask, scene.box(ASK_W, 306, ASK_X, 236));
        root.addView(new Letter(this, q.letter), scene.box(240, 270, 840, 50));
        boolean middle = true;
        if (bank && game.optionsShown()) {
            float w = (ASK_W - 26) / 2;
            for (int i = 0; i < q.choices(); i++) root.addView(option(digits(q.option(i, en)), !judge ? 0 : i == q.rightPlace() ? 1 : -1, w), at(w, 112, ASK_X + (i % 2) * (w + 26), 562 + (i / 2) * 126));
        } else if (judge && q.kind != HiveGame.Kind.NAME) {
            String a = bank ? digits(q.item.a[en ? 1 : 0]) : S.t("أمثلة: %s", android.text.TextUtils.join(en ? ", " : "، ", q.hints));
            TextView v = centered(a, fitSize(a, bank ? 110 : 56, ASK_W - 90, 180, 2), GameLook.WORD, true); v.setMaxLines(2); v.setLineSpacing(0, .98f); v.setPadding(px(40), 0, px(40), px(22)); v.setBackground(block(GameLook.GOLD, GameLook.HIVE_GOLD_FOOT, 36, 12)); root.addView(v, scene.box(ASK_W, 226, ASK_X, 562));
        } else middle = false;
        String line = judge && first ? S.t("الجواب صح؟") : judge && !hand ? S.t("ما أحد جابها") : judge ? bank ? S.t("من جاوب؟") : S.t("من جاوب؟ أي جواب صح ينحسب") : first && !up ? S.t("جاوب بصوت عالي") : up ? S.t("خلص الوقت") : race ? S.t("اللي يعرف يضغط من جواله أول") : steal ? TeamTurnView.to(S.n("الفرصة لـ %s"), names[on]) : null;
        if (line != null) {   // on a dark plate: the letters behind it never run into the words
            float size = fitLine(line, middle ? 40 : 60, ASK_W - 90), w = Math.min(ASK_W, measure(line, size) + 90); TextView v = centered(line, size, GameLook.WHITE, true); v.setSingleLine(true); v.setPadding(0, 0, 0, px(6)); v.setBackground(round(GameLook.soft(GameLook.HIVE_GAP, 0xE0), 26));
            root.addView(v, scene.box(w, middle ? 62 : 116, 960 - w / 2, middle ? 803 : 645));
        }
        String[] three = {names[0], names[1], S.t("ما أحد")};
        String[] labels = first ? judge ? new String[] {S.t("إيه، صح"), S.t("لا، غلط")} : new String[] {S.t("اكشف الجواب"), S.t("غلط، مين يعرف؟")} : judge && hand ? three : judge && onPhones() ? new String[] {S.t("كمّلوا")} : game.canShowOptions() ? new String[] {S.t("اكشف الجواب"), S.t("خيارات")} : new String[] {S.t("اكشف الجواب")};
        int n = labels.length; float w = n == 1 ? 560 : (ASK_W - (n - 1) * 20) / n, x = n == 1 ? 680 : ASK_X;
        for (int i = 0; i < n; i++) root.addView(choose(labels[i], Math.min(sel, n - 1) == i, !judge || !hand ? GameLook.HIVE_TILE : i == 0 ? GameLook.HIVE_BLUE : i == 1 ? GameLook.HIVE_RED : GameLook.STONE, w), at(w, 112, x + i * (w + 20), 868));
    }
    /** a button: saffron in a white ring with the focus, else a dark tile (the teams' own colours under the answer) */
    private TextView choose(String s, boolean focus, int fill, float w) {
        TextView v = centered(s, fitLine(s, 46, w - 60), focus || fill == GameLook.STONE ? GameLook.WORD : GameLook.WHITE, true); v.setSingleLine(true); v.setBackground(focus ? ringed(GameLook.GOLD, 26) : new android.graphics.drawable.InsetDrawable(round(fill, 26), px(11))); v.setPadding(px(20), 0, px(20), px(4)); return v;
    }
    /** a choice: `state` 1 the right one, saffron with a check; -1 a wrong one, dim */
    private FrameLayout option(String s, int state, float w) {
        boolean right = state > 0; FrameLayout f = new FrameLayout(this); f.setBackground(right ? block(GameLook.GOLD, GameLook.HIVE_GOLD_FOOT, 28, 10) : block(GameLook.HIVE_TILE, GameLook.HIVE_TILE_FOOT, 28, 10)); f.setLayoutDirection(Dir.layout());
        float in = right ? 104 : 24; TextView v = centered(s, fitSize(s, 46, w - in - 32, 96, 2), right ? GameLook.WORD : GameLook.WHITE, false); v.setMaxLines(2); v.setLineSpacing(0, .96f);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1); p.setMarginStart(px(in)); p.setMarginEnd(px(right ? 28 : 24)); p.bottomMargin = px(10); f.addView(v, p);
        if (right) { View m = new Mark(this, true); m.setBackground(round(GameLook.WORD, 18)); p = new FrameLayout.LayoutParams(px(64), px(64), android.view.Gravity.START | android.view.Gravity.TOP); p.setMarginStart(px(28)); p.topMargin = px(19); f.addView(m, p); }
        if (state < 0) f.setAlpha(.5f); f.setContentDescription(s); return f;
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a board that is only for show

    @Override protected int[][] howtoRemote() { return new int[][] {{1900, 2300}, {900, 700, 1700, 1500, 1500}, {1700, 2800}}; }
    /** the blue team is two letters from the other side; the one in the middle is asked for, then the last */
    private HiveGame showGame(int blue) {
        HiveGame.Settings s = new HiveGame.Settings(); s.english = en; HiveBank b = new HiveBank(); String q = S.p("شجرة يطلع منها التمر"), a = S.p("نخلة");
        b.add("show", 'ن', 'P', 1, true, halves(q), halves(a), new String[][] {{"", ""}, {"", ""}, {"", ""}});
        HiveGame g = new HiveGame(b, s, HiveBoard.TEAM_SIDES, () -> 0, new Random(7)); char[] l = g.board.letter; char want = en ? 'P' : 'ن'; int mid = HiveBoard.cell(2, 2);
        for (int i = 0; i < l.length; i++) if (l[i] == want) { l[i] = l[mid]; l[mid] = want; break; }
        int[] row = {HiveBoard.cell(2, 0), HiveBoard.cell(2, 1), HiveBoard.cell(2, 3), mid}; for (int i = 0; i < blue; i++) g.board.owner[row[i]] = HiveBoard.TEAM_SIDES;
        int[] red = {HiveBoard.cell(0, 3), HiveBoard.cell(1, 3), HiveBoard.cell(3, 1)}; for (int i = 0; i < Math.min(blue, 3); i++) g.board.owner[red[i]] = HiveBoard.TEAM_TOP;
        return g;
    }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        HiveGame g = game; Screen on = screen; int f = focus, k = sel, t = taken, z = buzzed; boolean h = byHand; String[] n = names; int[][] w = who;
        try { names = teamNames(2); sel = 0; taken = buzzed = -1; byHand = false; if (s.way.equals(HowToScript.PHONES)) showSeats(); show(s, v); } finally { game = g; screen = on; focus = f; sel = k; taken = t; buzzed = z; byHand = h; names = n; who = w; }
    }
    /** two phones, one in each team */
    private void showSeats() { GamePhoneRoom r = new GamePhoneRoom("0000", () -> 0, new Random(4)); r.join("0000", S.t("سارة"), 0, null); r.join("0000", S.t("فهد"), 1, null); r.start(); phones = PhonePlay.still(r); }
    private void show(HowToScript s, HowToScene v) {
        boolean ph = s.way.equals(HowToScript.PHONES); int b = s.beat, mid = HiveBoard.cell(2, 2); screen = Screen.BOARD; focus = HiveBoard.cell(1, 2); 
        who = cast(2, false);
        if (s.step == 0) {
            game = showGame(b == 0 ? 1 : 3); if (b == 1) taken = HiveBoard.cell(2, 3); focus = b == 0 ? HiveBoard.cell(2, 1) : mid;
            if (!ph) v.remote(HowToScene.NONE);
        } else if (s.step == 1) {
            game = showGame(3); int at = ph ? b + 2 : b;   // with phones it begins at the open question
            if (at >= 1) focus = mid; if (at >= 2) { game.pick(mid); screen = Screen.ASK; }
            if (ph) { if (b >= 2) buzzed = 0; }
            else { if (b >= 3) game.reveal(); v.remote(b == 0 ? HowToScene.NONE : b == 1 ? HowToScene.DOWN : HowToScene.OK); if (b == 4) { game.judge(HiveBoard.TEAM_SIDES); screen = Screen.BOARD; taken = mid; focus = HiveBoard.cell(2, 4); } }
        } else {
            game = showGame(4); focus = HiveBoard.cell(2, 4); if (b == 1) { game.pick(focus); game.reveal(); game.judge(HiveBoard.TEAM_SIDES); screen = Screen.WON; }
            if (!ph) v.remote(HowToScene.NONE);
        }
        draw();
    }

    // ---- the cells

    /** the board's place on the screen: the 25 letters with room for the one in focus and for the chain's light */
    private static final int BOARD_X = 360, BOARD_Y = 52, BOARD_W = 1200, BOARD_H = 1016;
    private HexBoard hexBoard;

    /** what draws a cell with its letter, in the drawing's own units; the shapes are made once */
    private final class Pen {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path body = hex(1, 12), face = hex(.94f, 11), big = hex(1.13f, 12), bigFace = hex(1.07f, 11), litFace = hex(.91f, 10.4f);
        Pen() { ink.setTypeface(display()); }
        private void shape(Canvas cv, Path p, float x, float y, int colour) { fill.setColor(colour); cv.save(); cv.translate(x, y); cv.drawPath(p, fill); cv.restore(); }
        /** `foot` 0: none */
        void cell(Canvas cv, boolean large, float x, float y, int top, int edge, int foot, char letter, int word) { cell(cv, large ? big : body, large ? bigFace : face, large ? 1.24f : 1.08f, x, y, top, edge, foot, letter, word); }
        void cell(Canvas cv, Path all, Path inside, float size, float x, float y, int top, int edge, int foot, char letter, int word) {
            if (foot != 0) shape(cv, all, x, y + 11, foot);
            shape(cv, all, x, y, edge); shape(cv, inside, x, y, top);
            String s = String.valueOf(letter); ink.setTextSize(R * size); ink.setColor(word); float[] at = InkText.middle(ink, s, 0, 0);   // centred on the glyph's ink, not the font's line box
            cv.drawText(s, x + at[0], y + at[1], ink);
        }
    }

    /** the letter of the question, over its card */
    private final class Letter extends View {
        private final Pen pen = new Pen(); private final char letter;
        Letter(Context c, char letter) { super(c); this.letter = letter; setContentDescription(S.t("حرف %s", String.valueOf(letter))); }
        @Override protected void onDraw(Canvas cv) { int[] c = GameLook.HIVE_CELL[3]; cv.scale(scale, scale); pen.cell(cv, true, 120, 134, c[0], c[1], c[2], letter, GameLook.WORD); }
    }

    /** the 25 letters: 5 rows of 5, the odd rows half a cell toward the end of the line; a row starts at the right in Arabic. Painted only when a key moves the focus, and for the moment in which a cell changes its colour. */
    private final class HexBoard extends View {
        private final Pen pen = new Pen(); private int turning = -1; private float turned;
        /** the board it was made for: a drawing for show (howtoPose) is painted after the game has its own fields back */
        private final HiveGame game = LetterHiveActivity.this.game; private final Screen screen = LetterHiveActivity.this.screen; private final int held = posing() ? LetterHiveActivity.this.focus : -1;
        HexBoard(Context c) { super(c); says(); }
        /** the screen reader hears the letter in focus and whose it is */
        void says() { int focus = held >= 0 ? held : LetterHiveActivity.this.focus, o = game.board.owner[focus]; setContentDescription(S.t("حرف %s", String.valueOf(game.board.letter[focus])) + (o == HiveBoard.FREE ? "" : ", " + names[o - 1])); }
        /** the cell that was just won goes from paper to its team's colour, once */
        void turn(int cell) {
            turning = cell; android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1); a.setDuration(600); a.setInterpolator(Motion.ease());
            a.addUpdateListener(x -> { turned = (Float) x.getAnimatedValue(); invalidate(); }); scene.once(a, () -> { turning = -1; invalidate(); });
        }
        @Override protected void onDraw(Canvas cv) {
            cv.scale(scale, scale); cv.translate(-BOARD_X, -BOARD_Y);
            if (screen == Screen.WON) { ended(cv); return; }
            int focus = held >= 0 ? held : LetterHiveActivity.this.focus;
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < HiveBoard.CELLS; i++) {   // the one in focus last, over its neighbours
                boolean focused = screen == Screen.BOARD && i == focus; if ((pass > 0) != focused) continue;
                int owner = game.board.owner[i]; boolean free = owner == HiveBoard.FREE;
                int[] c = GameLook.HIVE_CELL[focused && free ? 3 : owner]; int top = c[0], edge = focused && !free ? GameLook.WHITE : c[1], foot = c[2];
                int word = free ? GameLook.WORD : GameLook.WHITE;   // paper and saffron carry the dark word, a team's own colour the white one
                if (i == turning) { int[] was = GameLook.HIVE_CELL[0]; top = GameLook.mix(was[0], top, turned); edge = GameLook.mix(was[1], edge, turned); foot = GameLook.mix(was[2], foot, turned); word = GameLook.mix(GameLook.WORD, word, turned); }
                pen.cell(cv, focused, x(i), midY(HiveBoard.row(i)), top, edge, foot, game.board.letter[i], word);
            }
        }
        private float x(int i) { float x = midX(HiveBoard.row(i), HiveBoard.col(i)); return rtl ? x : 1920 - x; }

        /** the end: every cell dark in its own colour, then the chain's light, then the chain, each cell in a white edge of its own */
        private void ended(Canvas cv) {
            boolean[] lit = new boolean[HiveBoard.CELLS]; for (int c : game.chain()) lit[c] = true;
            for (int i = 0; i < HiveBoard.CELLS; i++) if (!lit[i]) { int[] c = GameLook.HIVE_WON[game.board.owner[i]]; pen.cell(cv, false, x(i), midY(HiveBoard.row(i)), c[0], c[1], 0, game.board.letter[i], c[2]); }
            if (light == null && !dull) { light = glow(); dull = light == null; }
            if (light != null) cv.drawBitmap(light, null, new RectF(BOARD_X, BOARD_Y, BOARD_X + BOARD_W, BOARD_Y + BOARD_H), soft);
            int[] c = GameLook.HIVE_CELL[game.winner()];
            for (int i = 0; i < HiveBoard.CELLS; i++) if (lit[i]) pen.cell(cv, pen.body, pen.litFace, 1.14f, x(i), midY(HiveBoard.row(i)), c[0], GameLook.WHITE, c[2], game.board.letter[i], GameLook.WHITE);
        }
        private Bitmap light; private boolean dull; private final Paint soft = new Paint(Paint.FILTER_BITMAP_FLAG);
        /** the chain's light, blurred once into a small picture (a quarter of the size, some 300 KB); the screen only stretches it. Null: no memory for it, the chain is bright without it. */
        private Bitmap glow() {
            Bitmap b = GameArt.blank(BOARD_W / 4, BOARD_H / 4, true); if (b == null) return null;
            Canvas c = new Canvas(b); c.scale(.25f, .25f); c.translate(-BOARD_X, -BOARD_Y); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(GameLook.soft(GameLook.HIVE_GLOW[game.winner() - 1], 0xBF)); p.setMaskFilter(new android.graphics.BlurMaskFilter(27, android.graphics.BlurMaskFilter.Blur.NORMAL));
            Path cell = hex(1.02f, 20); for (int i : game.chain()) { c.save(); c.translate(x(i), midY(HiveBoard.row(i))); c.drawPath(cell, p); c.restore(); }
            return b;
        }
    }
}
