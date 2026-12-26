package sa.urtv.screensaver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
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
 * «خلية الحروف» (games/letter-hive/SPEC.md, docs/GAMES-KIT.md, docs/GAMES-LOOK.md): two teams, one remote. The board is 5 rows of 5 hexagons and fills the screen; the team in
 * turn moves over it and presses OK on a letter, answers its question aloud, OK shows the answer and the host says «صح» or «غلط». The first team to join its
 * two sides wins. The rules are HiveGame (plain Java, tests/HiveTest.java); this class only draws and passes the keys on.
 */
public class LetterHiveActivity extends GameActivity {
    private enum Screen { SETUP, LOBBY, BOARD, ASK, WON }
    private static final int BOARD_W = 1232, BOARD_H = 864, PANEL_W = 456;

    private Screen screen = Screen.SETUP;
    private GameChips chips;
    private HiveBank bank;
    private HiveGame game;
    private String[] names;
    private int focus = HiveBoard.cell(2, 2), sel;
    private TimeBar bar; private int[][] who = new int[0][];
    private HiveGame.Phase drawn;
    private boolean drawnUp;
    private int buzzed = -1;   // with phones: the seat whose phone buzzed first on this question
    // the game's clock stands still while the pause card is up
    private long pausedAt, pausedFor;

    @Override protected String id() { return "letter-hive"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected boolean inPlay() { return screen == Screen.BOARD || screen == Screen.ASK; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Map<?, ?> index = GameData.load(this, "letter-hive", GamesBoardData::hiveIndex, GamesBoardData::hiveIndex);
        Map<?, ?> samples = GameData.load(this, "khanat", GamesBoardData::samples, GamesBoardData::samples);
        final List<QuizPick.Item> base = QuizBank.load(this);
        bank = GamesBoardData.hive(base, index, samples);
        QuizBank.withExtras(this, base, merged -> { if (!isFinishing() && !isDestroyed() && screen != Screen.BOARD && screen != Screen.ASK) bank = GamesBoardData.hive(merged, index, samples); });   // the packs of questions come from a thread; a game in play keeps its bank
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
        focus = HiveBoard.cell(2, 2); pausedAt = 0; pausedFor = 0;
        screen = Screen.BOARD; people();
        toBoardPhones();
        redraw();
    }

    // the switch keeps the board: the phones take the two teams in turn, whoever holds them
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {2, GamePhoneRoom.MAX_PLAYERS}; }
    @Override protected String placeFor(int i) { return names[teamOf(i)]; }
    @Override protected void onSwitched(String[] seats) {
        people(); buzzed = -1; if (!onPhones()) return;
        if (screen == Screen.BOARD) toBoardPhones(); else if (game.phase() == HiveGame.Phase.JUDGE || game.timeUp()) phones.room.waitAll(S.p("شوفوا التلفزيون")); else toAskPhones();
    }

    /** between questions every phone looks at the TV; its title says whose team it is */
    private void toBoardPhones() {
        buzzed = -1;
        if (!onPhones()) return;
        for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.WAIT, phoneName(names[teamOf(i)]), S.p("اختاروا حرفًا من الخلية"), "", null, null, -1);
    }
    /** a question is open: every phone has the buzzer, the first tap is who answers */
    private void toAskPhones() {
        buzzed = -1;
        if (!onPhones()) return;
        for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.ACT, phoneName(names[teamOf(i)]), S.p("حرف %s", String.valueOf(game.question().letter)), "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1);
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
                    if (hexBoard != null) { hexBoard.invalidate(); return; }
                }
                redraw();
                break;
            case ASK:
                if (back) { openPause(); return; }
                int n = game.phase() == HiveGame.Phase.JUDGE ? 3 : game.canShowOptions() ? 2 : 1;
                int v = keyButtons(Math.min(sel, n - 1), n, ok, dx);
                if (v >= 0) { sel = v; redraw(); return; }
                int chosen = -1 - v;
                if (game.phase() == HiveGame.Phase.JUDGE) {
                    int who = chosen == 2 ? 0 : chosen == 0 ? HiveBoard.TEAM_SIDES : HiveBoard.TEAM_TOP;   // the buttons: team 1, team 2, nobody
                    game.judge(who);
                    play(who != 0 ? QuizSound.CHIME : QuizSound.LOW);
                    if (game.phase() == HiveGame.Phase.WON) { leaveGame(); screen = Screen.WON; sel = 0; play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); }
                    else { screen = Screen.BOARD; if (who != 0) focus = nearestFree(focus); toBoardPhones(); }
                } else if (chosen == 1) game.showOptions();
                else if (game.reveal()) effect(GameSounds.FLIP, .5f, 0);
                sel = game.phase() == HiveGame.Phase.JUDGE ? (buzzed >= 0 && onPhones() ? teamOf(buzzed) : game.answering() - 1) : 0;   // «من جاوب؟» starts on the team of the phone that buzzed, else the team that was answering
                redraw();
                break;
            default:
                if (back) { finish(); return; }
                int w = dy != 0 ? keyButtons(sel, 3, false, dy) : keyButtons(sel, 3, ok, 0);
                if (w >= 0) { sel = w; redraw(); return; }
                if (w == -1) start(); else if (w == -2) { closePhones(); screen = Screen.SETUP; redraw(); } else finish();
        }
    }

    /** after a hexagon is taken the focus steps to a free one beside it (or stays), so the next team starts on a letter it can pick */
    private int nearestFree(int from) {
        if (game.board.owner[from] == HiveBoard.FREE) return from;
        for (int nb : HiveBoard.neighbours(from)) if (game.board.owner[nb] == HiveBoard.FREE) return nb;
        for (int i = 0; i < HiveBoard.CELLS; i++) if (game.board.owner[i] == HiveBoard.FREE) return i;
        return from;
    }

    @Override protected void onTick(long now) {
        if (screen == Screen.ASK && game != null && onPhones() && buzzed < 0 && !game.timeUp() && game.phase() != HiveGame.Phase.JUDGE) {
            int b = phones.room.firstReplied();
            if (b >= 0) {   // the first phone to buzz: its team answers; the other phones are told
                buzzed = b; effect(GameSounds.TAP, .7f, 0);
                for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.WAIT, phoneName(names[teamOf(i)]), i == b ? S.p("أنت أول واحد! جاوب بصوت عالي") : S.p("أول ضغطة من %s", phones.room.name(b)), "", null, null, -1);
                redraw();
            }
        }
        if (screen != Screen.ASK || game == null) return;
        game.tick();
        if (game.phase() != drawn || game.timeUp() != drawnUp) { if (game.timeUp()) play(QuizSound.LOW); redraw(); return; }
        if (bar != null && !game.timeUp()) bar.set(game.leftMs());
    }

    // ---------------------------------------------------------------- the screens

    /** the teams' characters: with phones the ones of the phones in each team */
    private void people() {
        who = cast(2, false); if (!onPhones()) return;
        for (int t = 0; t < 2; t++) { int n = Math.min(3, (phones.room.count() + 1 - t) / 2); if (n < 1) continue; who[t] = new int[n]; for (int k = 0; k < n; k++) who[t][k] = phones.room.look(t + 2 * k); }
    }
    private int cells(int t) { int n = 0; for (int o : game.board.owner) if (o == t + 1) n++; return n; }

    @Override protected void draw() {
        bar = null; hexBoard = null;
        if (screen == Screen.SETUP) { setup(chips, S.t("ابدأ")); return; }
        if (screen == Screen.LOBBY) { drawPhoneLobby(2, 12); return; }
        gameGround();
        if (screen == Screen.ASK) { drawAsk(); return; }
        boolean won = screen == Screen.WON; float x = 96 + BOARD_W + 40;
        hexBoard = new HexBoard(this);
        root.addView(hexBoard, at(BOARD_W, BOARD_H, 96, 84));
        String head = won ? S.t("الفوز لـ %s", names[game.winner() - 1]) : S.t("دور %s", names[game.turn() - 1]);
        root.addView(centered(head, fitLine(head, 60, PANEL_W), GameLook.LAMP, true), at(PANEL_W, 96, x, 72));
        for (int t = 0; t < 2; t++) teamCard(t, x, 176 + t * 236, won ? game.winner() == t + 1 : game.turn() == t + 1, won);
        if (won) {
            String[] labels = endLabels();
            for (int i = 0; i < 3; i++) root.addView(pill(labels[i], fitLine(labels[i], 46, PANEL_W - 70), sel == i, i == 0), at(PANEL_W, 106, x, 652 + i * 102));
            if (confetti) root.addView(new QuizActivity.ConfettiView(this), new FrameLayout.LayoutParams(-1, -1));
            hints("▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
        } else {
            String how = S.t("حددوا حرفًا ثم اضغطوا اختيار"); root.addView(card(how, 52, GameLook.CARD, PANEL_W, 216, 3), at(PANEL_W, 216, x, 690));
            hints("◀ ▶ ▲ ▼", S.t("الحرف"), S.t("اختيار"), S.t("السؤال"), S.t("رجوع"), S.t("توقف"));
        }
    }

    /** a team beside the board, in the colour of its two sides when it is its turn: its characters, which way it joins, and how many letters it has */
    private void teamCard(int t, float x, float y, boolean on, boolean won) {
        float h = 222; int ink = on ? GameLook.WORD : GameLook.WHITE; FrameLayout f = cell(on ? L.sides[t] : GameLook.soft(GameLook.WORD, 0x80), on, 32); f.setLayoutDirection(Dir.layout());
        if (scene.on()) face(f, who[t][0], on ? won ? GamePeople.WON : GamePeople.THINK : GamePeople.CALM, L.sides[t], 14, 150);
        else { View c = new View(this); c.setBackground(round(L.sides[t], 14)); f.addView(c, tileAt(72, 72, 34, 74)); }
        float in = scene.on() ? 172 : 126, w = PANEL_W - in - 36; TextView nm = nameIn(names[t], 50, w, ink); f.addView(nm, tileAt(w, 74, in, 18));
        String way = t == 0 ? S.t("من اليمين إلى اليسار") : S.t("من الأعلى إلى الأسفل"), got = S.t("الحروف: %s", num(cells(t)));
        f.addView(centered(got, fitLine(got, 38, w), ink, false), tileAt(w, 54, in, 90)); TextView wy = centered(way, fitLine(way, 34, w), ink, true); wy.setSingleLine(true); f.addView(wy, tileAt(w, 54, in, 142));
        if (!on) { View c = new View(this); c.setBackground(round(L.sides[t], 6)); f.addView(c, tileAt(PANEL_W - 80, 10, 40, h - 28)); }
        f.setContentDescription(names[t] + ", " + got + ", " + way); root.addView(f, at(PANEL_W, h, x, y));
    }

    private FrameLayout.LayoutParams tileAt(float w, float h, float x, float y) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), android.view.Gravity.START | android.view.Gravity.TOP);
        p.setMarginStart(px(x)); p.topMargin = px(y);
        return p;
    }

    private void drawAsk() {
        HiveGame.Question q = game.question();
        HiveGame.Phase ph = game.phase();
        drawn = ph; drawnUp = game.timeUp();
        boolean judge = ph == HiveGame.Phase.JUDGE, first = buzzed >= 0 && onPhones();
        String who = names[first ? teamOf(buzzed) : game.answering() - 1], letter = String.valueOf(q.letter); float x = MID_X, w = MID_W;
        String meta = judge ? S.t("حرف %s، من جاوب؟", letter) : game.timeUp() ? S.t("خلص الوقت") : ph == HiveGame.Phase.STEAL ? S.t("حرف %s، فرصة %s", letter, who) : S.t("حرف %s، دور %s", letter, who);
        String words = q.kind == HiveGame.Kind.BANK ? digits(q.item.q[en ? 1 : 0])
            : q.kind == HiveGame.Kind.CATEGORY ? S.t("قل دولة أو مدينة أو حيوان يبدأ بحرف %s", letter) : S.t("قل اسم يبدأ بحرف %s", letter);
        sides(names, new String[] {S.t("الحروف: %s", num(cells(0))), S.t("الحروف: %s", num(cells(1)))}, this.who, judge ? sel < 2 ? sel : -1 : first ? teamOf(buzzed) : game.answering() - 1, judge ? GamePeople.WON : GamePeople.THINK);
        root.addView(centered(meta, fitLine(meta, 66, w), GameLook.LAMP, true), at(w, 110, x, 78));
        root.addView(card(words, 76, GameLook.CARD, w, 300, 4), at(w, 300, x, 196));
        if (!judge && !game.timeUp() && game.settings.seconds > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, 514), GameLook.soft(GameLook.WORD, 0x66), game.settings.seconds * 1000L); bar.set(game.leftMs()); }
        if (q.kind == HiveGame.Kind.BANK && game.optionsShown()) {
            for (int i = 0; i < q.choices(); i++) {
                int state = judge ? (i == q.rightPlace() ? STAMP_RIGHT : STAMP_WRONG) : STAMP;
                root.addView(choice(letter(i), digits(q.option(i, en)), state, w / 2, 134), at(w / 2, 134, x + (i % 2) * w / 2, 542 + (i / 2) * 130));
            }
        } else if (judge && q.kind == HiveGame.Kind.BANK) {
            TextView a = card(digits(q.item.a[en ? 1 : 0]), 110, GameLook.GOLD, w, 236, 2); root.addView(a, at(w, 236, x, 536));
        } else {
            String line = !judge ? (first ? S.t("أول ضغطة من %s: %s", phones.room.name(buzzed), names[teamOf(buzzed)]) : onPhones() ? S.t("اللي يعرف يضغط من جواله أول") : S.t("جاوبوا بصوت عالي")) : S.t("الحكم لكم: أي جواب صح ينحسب");
            root.addView(centered(line, fitLine(line, 60, w), GameLook.WHITE, true), at(w, 100, x, judge && q.kind == HiveGame.Kind.CATEGORY ? 520 : 600));
            if (judge && q.kind == HiveGame.Kind.CATEGORY) { String ex = S.t("أمثلة: %s", android.text.TextUtils.join(en ? ", " : "، ", q.hints)); root.addView(card(ex, 56, GameLook.GOLD, w, 164, 2), at(w, 164, x, 626)); }
        }
        String[] labels = judge ? new String[] {names[0], names[1], S.t("ما أحد")} : game.canShowOptions() ? new String[] {S.t("اكشف الجواب"), S.t("خيارات")} : new String[] {S.t("اكشف الجواب")};
        float bw = labels.length == 1 ? 560 : w; pills(labels, Math.min(sel, labels.length - 1), x + (w - bw) / 2, bw, 816);
        hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("توقف"));
    }

    private View hexBoard;

    /** the honeycomb: 5 rows of 5, the odd rows half a cell toward the end of the line; a row starts at the right in Arabic. Each team's two sides carry its colour. */
    private final class HexBoard extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(); private final Rect bounds = new Rect();
        HexBoard(Context c) {
            super(c);
            fill.setStyle(Paint.Style.FILL); line.setStyle(Paint.Style.STROKE); line.setStrokeJoin(Paint.Join.ROUND); fill.setPathEffect(new android.graphics.CornerPathEffect(px(20))); line.setPathEffect(new android.graphics.CornerPathEffect(px(20)));
            ink.setTypeface(display()); ink.setTextAlign(Paint.Align.LEFT);
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), m = px(32), cw = (w - 2 * m) / (HiveBoard.COLS + .5f), hw = cw / 2, r = (h - 2 * m) / (1.5f * (HiveBoard.ROWS - 1) + 2);
            // the sides: team 1 right and left, team 2 top and bottom
            fill.setColor(L.sides[0]); cv.drawRect(0, m, px(18), h - m, fill); cv.drawRect(w - px(18), m, w, h - m, fill);
            fill.setColor(L.sides[1]); cv.drawRect(m, 0, w - m, px(18), fill); cv.drawRect(m, h - px(18), w - m, h, fill);
            boolean won = game.phase() == HiveGame.Phase.WON;
            int[] chain = won ? game.chain() : null;
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < HiveBoard.CELLS; i++) {
                boolean focused = !won && i == focus, lit = false;
                if (chain != null) for (int c : chain) lit |= c == i;
                if ((pass == 1) != (focused || lit)) continue;   // the focus and the winning chain are drawn last, over their neighbours' lines
                int row = HiveBoard.row(i), owner = game.board.owner[i];
                float x = m + hw + HiveBoard.col(i) * cw + ((row & 1) == 1 ? hw : 0), y = m + r + row * 1.5f * r, g = px(5), a = hw - g, b = r - g;
                if (rtl) x = w - x;
                path.rewind();
                path.moveTo(x, y - b); path.lineTo(x + a, y - b / 2); path.lineTo(x + a, y + b / 2); path.lineTo(x, y + b); path.lineTo(x - a, y + b / 2); path.lineTo(x - a, y - b / 2); path.close();
                fill.setColor(owner != HiveBoard.FREE ? L.sides[owner - 1] : focused ? GameLook.GOLD : GameLook.CARD);
                fill.setAlpha(won && !lit ? 0x66 : 0xFF);
                cv.drawPath(path, fill);
                if (focused || lit) { line.setColor(GameLook.WHITE); line.setStrokeWidth(px(12)); cv.drawPath(path, line); }
                String s = String.valueOf(game.board.letter[i]);
                ink.setTextSize(r * 1.05f); ink.setColor(GameLook.WORD); ink.setAlpha(won && !lit ? 0x8C : 0xFF);   // paper, saffron and both teams' colours are bright: the letter is always the dark word
                ink.getTextBounds(s, 0, 1, bounds);   // centred on the glyph's ink, not the font's line box
                cv.drawText(s, x - bounds.exactCenterX(), y - bounds.exactCenterY(), ink);
            }
        }
    }
}
