package sa.urtv.screensaver;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import sa.urtv.screensaver.games.penalty.PenaltyGame;

/**
 * «ركلات الترجيح» (docs/GAMES-NEW.md): one large goal in three parts. One side chooses where the ball goes, the other where the keeper stands; the same part is saved. Two people or two teams,
 * with phones or one remote. The rules are PenaltyGame (no Android), the drawing is PenaltyArt.
 * What somebody chose stays in PenaltyGame until both have chosen: this screen says only who is ready, on phones and with the remote, and no phone is told anything of the other one's.
 */
public class PenaltyActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, CHOOSE, MOMENT, RESULT, END }
    /** «جاهزين؟» and the ball's way: two seconds together at most; the result; how long a phone may think; a remote's key held down is one choice */
    static final long MOMENT_MS = 900, FLY_MS = 420, RESULT_MS = 3_200, CHOOSE_MS = 60_000, PRESS_MS = 400;
    private Screen screen = Screen.SETUP; private PenaltyGame game;
    /** the people on the phones, seat by seat (null: the remote plays), and whether they are two teams; `names` and `who` are the two sides */
    private String[] seats; private int[][] faces; private boolean teams;
    /** per side whose kick it is: a seat, -1 with the remote */
    private final int[] now = {-1, -1}; private final int[] cards = new int[2];
    private long pressed, shown; private boolean held, flying;

    @Override protected String id() { return "penalty"; }
    @Override protected String namesKind() { return chips.picked("sides") == 1 ? "teams" : "players"; }
    @Override protected int namesCount() { return PenaltyGame.SIDES; }
    @Override protected String[] phoneHidden() { return new String[] {"sides"}; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP, GameSounds.TILE}; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chips = new GameChips().add("sides", S.t("مين يلعب؟"), new String[] {S.t("شخصين"), S.t("فريقين")}, 0);
        modeChip(chips, 1);
        remembered(soundChip(chips));
    }
    @Override protected void onDestroy() { super.onDestroy(); place = null; ball = null; for (int i = 0; i < 2; i++) { figure[i] = null; figureKey[i] = null; } }
    private void go(Screen s) { screen = s; flying = false; mark(); redraw(); drawn(); root.post(this::drawn); }
    private void drawn() { shown = android.os.SystemClock.uptimeMillis(); }
    /** by the time the key was really pressed: on a slow TV a second quick press waits while the screen is drawn, and is still a second quick press */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) { long at = e.getEventTime() > 0 ? e.getEventTime() : android.os.SystemClock.uptimeMillis(); held = at - pressed < PRESS_MS || at - shown < PRESS_MS; pressed = at; }
        return super.dispatchKeyEvent(e);
    }

    // ---- the start
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    private void start() {
        if (remoteOn(chips)) { startRemote(); return; }
        String[] same = samePeople(); if (same != null) { withPhones(same); return; }   // «مرة ثانية»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() { String[] in = takeSeats(PenaltyGame.MIN, PenaltyGame.MAX, S.t("اللعبة تاخذ لين %s لاعب", num(PenaltyGame.MAX))); if (in != null) withPhones(in); }
    private void withPhones(String[] in) { sit(in); begin(); }
    private void startRemote() { closePhones(); remote(); begin(); }
    private void begin() { game = new PenaltyGame(); score = new GameScore(PenaltyGame.SIDES); kick(); }
    /** two phones are two people; from three on they are two teams, the seats in turns */
    private void sit(String[] in) {
        seats = in; faces = cast(in.length, true); teams = in.length > 2; names = teams ? teamNames(2) : in; who = new int[][] {faces[0], faces[1]};
    }
    private void remote() {
        seats = null; faces = null; teams = chips.picked("sides") == 1; names = teams ? teamNames(2) : playerNames(2); who = GamePeople.cast(chosenFaces(namesKind()), 2, 1);
    }

    // ---- the switch: the same score; the kick that was being chosen is chosen again
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {PenaltyGame.MIN, PenaltyGame.MAX}; }
    @Override protected String placeFor(int i) { return names[PenaltyGame.side(i)]; }
    @Override protected void onSwitched(String[] in) {
        String[] was = names; int[][] looks = who; boolean team = teams;
        if (in != null) sit(in); else { seats = null; faces = null; names = was; who = looks; teams = team; }
        if (screen == Screen.CHOOSE) kick(); else if (screen == Screen.RESULT) tell(); else if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون"));
    }

    // ---- a kick
    private void kick() { game.again(); now[0] = next(0); now[1] = next(1); ask(); go(Screen.CHOOSE); }
    /** who of side `s` has this kick: the next person; one whose phone has left is passed over (nobody left: the first one, and the TV chooses for them) */
    private int next(int s) {
        if (seats == null) return -1;
        int n = (seats.length + 1 - s) / 2, p = PenaltyGame.person(game.number(), n); for (int i = 0; i < n; i++) { int seat = (p + i) % n * 2 + s; if (!away(seat)) return seat; }
        return p * 2 + s;
    }
    private String name(int s) { return seats == null ? names[s] : seats[now[s]]; }
    private int face(int s) { return seats == null ? who[s][0] : faces[now[s]][0]; }
    private boolean keeps(int s) { return game.keeper() == s; }

    /** the two who have this kick get the three parts, everybody else looks at the TV. A phone's card says only what its own person has to do. */
    private void ask() {
        if (!onPhones()) return;
        for (int i = 0; i < seats.length; i++) { int s = PenaltyGame.side(i); if (now[s] == i) askOne(s); else phones.room.card(i, GamePhoneRoom.WAIT, phoneName(names[s]), S.p("شوفوا التلفزيون"), "", null, null, -1); }
    }
    /** a phone page from before this game shows the same card as three plain buttons: `goal` is only for how it is drawn */
    private void askOne(int s) {
        String[] parts = {phoneNum(1), phoneNum(2), phoneNum(3)};
        cards[s] = phones.room.card(now[s], GamePhoneRoom.PICK, "", keeps(s) ? S.p("وين يوقف الحارس؟") : S.p("وين تروح الكرة؟"), "", parts, new int[] {0, 1, 2}, -1, "{\"goal\":\"" + (keeps(s) ? "k" : "b") + "\",\"side\":" + s + "}");
    }
    /** what the phones have sent: into the rules, and off the phone's own card, so nobody who takes the phone reads it there */
    private void read() {
        for (int s = 0; s < PenaltyGame.SIDES; s++) {
            if (game.chosen(s)) continue;
            int p = phones.room.reply(now[s], cards[s]);
            if (p >= 0) { if (game.choose(s, p)) taken(s); continue; }
            if (away(now[s])) { int to = next(s); if (!away(to) && to != now[s]) { now[s] = to; askOne(s); redraw(); } else if (game.choose(s, rnd.nextInt(PenaltyGame.PARTS))) taken(s); }   // nobody of this side is left on a phone
            else if (age() >= CHOOSE_MS && game.choose(s, rnd.nextInt(PenaltyGame.PARTS))) taken(s);   // a phone that sleeps never stops the game
        }
    }
    private void taken(int s) {
        phones.room.card(now[s], GamePhoneRoom.WAIT, S.p("جاهز"), S.p("شوفوا التلفزيون"), "", null, null, -1); came();
        if (game.ready()) moment(); else redraw();
    }
    /** both are ready. With nothing that moves (a weak TV, animations off) the result is there at once. */
    private void moment() { if (scene.moves) go(Screen.MOMENT); else { game.kick(); result(); } }
    private void result() {
        for (int s = 0; s < PenaltyGame.SIDES; s++) { score.points[s] = game.score(s); score.last[s] = 0; }
        if (!scene.moves) effect(GameSounds.TILE, .7f, 0);
        play(game.goal() ? QuizSound.CHIME : QuizSound.LOW); tell(); go(Screen.RESULT);
    }
    /** the phones say it too, when the TV does */
    private void tell() {
        if (!onPhones()) return;
        String word = game.goal() ? S.p("هدف!") : S.p("صدّة!"), points = S.both(() -> num(game.score(0)) + " : " + num(game.score(1)));
        for (int i = 0; i < seats.length; i++) { int s = PenaltyGame.side(i); boolean good = keeps(s) != game.goal(); phoneSay(i, word, seats.length > 2 ? phoneName(names[0]) + "  " + points + "  " + phoneName(names[1]) : names[0] + "  " + points + "  " + names[1], "", null, null, now[s], good ? GamePeople.WON : GamePeople.LOST); }
    }
    private void onward() { game.next(); if (game.phase() == PenaltyGame.Phase.END) over(); else kick(); }
    private void over() { for (int s = 0; s < PenaltyGame.SIDES; s++) score.points[s] = game.score(s); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); over(); } }

    @Override protected void onTick(long clock) {
        if (game == null) return;
        if (screen == Screen.CHOOSE) { if (onPhones()) read(); }
        else if (screen == Screen.MOMENT) { if (flying) return; if (game.phase() == PenaltyGame.Phase.SHOWN) result(); else if (age() >= MOMENT_MS) { game.kick(); fly(); } }
        else if (screen == Screen.RESULT && age() >= RESULT_MS) onward();
    }

    /** with one remote the shooter chooses first, then the keeper: whose turn it is, or -1 */
    private int turn() { return seats != null || game.ready() ? -1 : game.chosen(game.shooter()) ? game.keeper() : game.shooter(); }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) {
            if (back) { finish(); return; }
            int v = keyButtons(sel, 2, ok, dx); if (v >= 0) { if (v != sel) { sel = v; redraw(); } } else if (v == -1) start(); else finish();
            return;
        }
        if (back) { openPause(); return; }
        if (screen == Screen.CHOOSE && seats == null) {
            int part = ok ? 1 : dx == 0 ? -1 : (dx > 0) == rtl ? 0 : 2;   // the left of the remote is the left of the goal, in both languages
            if (held || part < 0) return;   // a key held down, pressed twice, or meant for the screen before never chooses for the other one too
            if (!game.choose(turn(), part)) return;
            came(); if (game.ready()) moment(); else go(Screen.CHOOSE);   // the same for every key: nothing on the screen or in the sound says which one it was
        } else if (screen == Screen.RESULT && ok && onPhones() && age() > PRESS_MS) onward();   // with the remote alone an early OK would be the next one's choice
    }

    // ---------------------------------------------------------------- the pieces, in the 1920 x 1080 of the approved picture (docs/GAMES-LOOK.md)

    private volatile Bitmap place; private Bitmap ball; private volatile String placeKey = ""; private final Bitmap[] figure = new Bitmap[2]; private final String[] figureKey = new String[2];
    private View ballView, keeperView;
    private static final float SPOT_Y = 966, NEAR_Y = 948, NEAR_R = 92, FAR_R = 64, MAN = 412, HIT_Y = PenaltyArt.GY + 215;

    /** a box from the left edge of the screen in both languages: the goal and its numbers are never mirrored */
    private FrameLayout.LayoutParams from(float w, float h, float x, float y) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(h), Gravity.LEFT | Gravity.TOP); p.leftMargin = px(x); p.topMargin = px(y); return p; }
    private PenaltyArt.Still still(float unit, PenaltyArt.Step s) { return new PenaltyArt.Still(this, unit * scale, s); }
    private ImageView picture(Bitmap b) { ImageView v = new ImageView(this); v.setScaleType(ImageView.ScaleType.FIT_XY); v.setImageBitmap(b); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return v; }

    /** the stadium is painted away from the screen's thread (docs/PERF.md: 0.1 s on a computer, much more on a weak TV); one at a time is kept */
    private void build(ImageView v, float lampX, String key) {
        int w = px(1920), h = px(1080); boolean full = scene.on(); scene.later(v, () -> { if (key.equals(placeKey) && place != null) return place; Bitmap b = PenaltyArt.place(w, h, full, lampX); place = b; placeKey = key; return b; });
    }
    /** already while the people choose how to play, so that the first kick finds it */
    private void ahead() { String key = scene.on() + " 500.0"; if (place == null) build(new ImageView(this), 500, key); }
    /** the stadium: one bitmap, kept while the game is open */
    private void stadium(float lampX) {
        String key = scene.on() + " " + lampX;
        if (place != null && key.equals(placeKey)) root.addView(picture(place), new FrameLayout.LayoutParams(-1, -1));
        else { gameGround(); ImageView v = picture(null); root.addView(v, new FrameLayout.LayoutParams(-1, -1)); build(v, lampX, key); }   // the game's own plain ground until it is there, or for good without the memory for it
        View sadu = scene.ground("sadu", 40); if (sadu != null) root.addView(sadu, at(-1, 40, 0, 0));
    }
    /** the net is hundreds of lines: while the ball flies it is one picture for the TV's graphics, not lines again and again */
    private void goal(int lit, float[] hit) { View v = still(1, PenaltyArt.goal(lit, hit)); if (screen == Screen.MOMENT) v.setLayerType(View.LAYER_TYPE_HARDWARE, null); root.addView(v, from(PenaltyArt.GW + 500, PenaltyArt.GH + 24, PenaltyArt.GX - 250, PenaltyArt.GY - 10)); }
    private void plates(int on) {
        float gap = 14, w = (PenaltyArt.GW - 2 * gap) / 3;
        for (int i = 0; i < 3; i++) { TextView t = boxed(num(i + 1), 80, i == on ? GameLook.WORD : GameLook.WHITE); t.setBackground(round(i == on ? GameLook.CARD : GameLook.KICK_GLASS, 30)); root.addView(t, from(w, 118, PenaltyArt.GX + i * (w + gap), PenaltyArt.PLATES)); }
    }
    private ImageView ball(float cx, float cy, float r) {
        if (ball == null) ball = PenaltyArt.ball(px(2 * NEAR_R)); ImageView v = picture(ball); root.addView(v, from(2 * r, 2 * r, cx - r, cy - r)); return v;
    }
    private void spot(float cy, float rx) { View v = still(rx / 50, PenaltyArt.SHADOW); root.addView(v, from(2 * rx, rx * .5f, 960 - rx, cy - rx * .24f)); }
    /** the keeper on part `part`, behind the numbers: one bitmap, painted away from the screen's thread */
    private ImageView keeper(int part, char look, boolean caught) {
        int s = game.keeper(), k = caught ? 1 : 0, man = scene.on() ? face(s) : -1, size = px(MAN); String key = man + " " + look + " " + size;
        ImageView v = picture(null); if (key.equals(figureKey[k]) && figure[k] != null) v.setImageBitmap(figure[k]);
        else { GameArt art = scene.figures(); scene.later(v, () -> { Bitmap b = PenaltyArt.keeper(art, man, look, caught, size); figure[k] = b; figureKey[k] = key; return b; }); }
        float w = MAN * PenaltyArt.BOX; v.setClipBounds(new android.graphics.Rect(0, 0, px(w), px(PenaltyArt.GY + PenaltyArt.GH + 2 - keeperTop())));   // nothing of a sleeve under the goal's line, between two numbers
        root.addView(v, from(w, MAN, PenaltyArt.mid(part) - w / 2, keeperTop())); return v;
    }
    private static float keeperTop() { return PenaltyArt.PLATES + 6 - MAN * PenaltyArt.FOOT; }

    /** the large word over the goal, clear of the lamps */
    private void word(String s, float size, float y) { word(s, size, y, 710); }
    private void word(String s, float size, float y, float most) { TextView t = centered(s, fitLine(s, size, most), GameLook.WHITE, true); t.setSingleLine(true); root.addView(t, from(1000, size * 1.7f, 460, y + 65 - size * .85f)); }

    /** a side's card: what it does now, the name of who does it, the score, the five kicks and the character. `state` 1 ready, 0 still choosing, -1 nothing is said */
    private void card(int s, int state, char look) {
        float w = 316, h = 560, x = s == 0 ? 1572 : 32, y = 300; String name = name(s); boolean k = keeps(s);
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); f.setBackground(raised(GameLook.KICK_SIDES[s], 40, 14));
        FrameLayout body = new FrameLayout(this); body.setBackground(round(GameLook.KICK_SIDES[s], 40)); body.setClipToOutline(true); f.addView(body, from(w, h, 0, 0));   // the character ends at its foot
        f.addView(nameIn(name, Math.max(38, fitLine(name, 66, w - 48)), w - 28, GameLook.WHITE), from(w, 104, 0, 12));   // a name of twelve letters stands whole, smaller
        f.addView(centered(num(game.score(s)), 112, GameLook.WHITE, true), from(w, 156, 0, 94));
        f.addView(still(.44f, PenaltyArt.marks(game.marks(s), rtl)), from(255, 46, (w - 252) / 2, 246));
        if (scene.on()) scene.manIn(body, face(s), look, w / 2, 582, 252); else f.addView(still(1.9f, PenaltyArt.sign(k)), from(190, 190, (w - 190) / 2, 326));
        f.setContentDescription(name + ". " + (k ? S.t("الحارس") : S.t("التسديد")) + ". " + num(game.score(s)) + (state == 1 ? ". " + S.t("جاهز") : "")); root.addView(f, scene.box(w, h + 14, x, y));
        sign(x, 196, w, 88, k ? S.t("الحارس") : S.t("التسديد"), GameLook.GOLD, PenaltyArt.sign(k), 58);
        if (teams && seats != null) { TextView t = nameIn(names[s], 46, w - 10, GameLook.WHITE); root.addView(t, scene.box(w, 84, x, 106)); }
        if (state == 1) sign(x, 894, w, 84, S.t("جاهز"), GameLook.CARD, PenaltyArt.CHECK, 50);
        else if (state == 0) { FrameLayout d = new FrameLayout(this); d.setBackground(round(GameLook.KICK_GLASS, 30)); d.addView(still(.84f, PenaltyArt.DOTS), from(84, 84, (w - 84) / 2, 0)); root.addView(d, scene.box(w, 84, x, 894)); }
    }
    /** a word with its sign beside it, in the middle of a round box */
    private void sign(float x, float y, float w, float h, String word, int fill, PenaltyArt.Step step, float size) {
        FrameLayout f = new FrameLayout(this); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); boolean foot = fill == GameLook.GOLD; f.setBackground(foot ? raised(fill, 30, 8) : round(fill, 30)); if (foot) h += 8;
        float gap = 14, most = w - 36 - size - gap, z = fitLine(word, 42, most), tw = Math.min(most, measure(word, z)) + 6, all = tw + gap + size, left = (w - all) / 2, body = foot ? h - 8 : h;
        TextView t = centered(word, z, GameLook.WORD, true); t.setSingleLine(true); f.addView(t, from(tw + 12, body, (rtl ? left : left + size + gap) - 6, foot ? -2 : -3));
        f.addView(still(size / 100, step), from(size, size, rtl ? left + tw + gap : left, (body - size) / 2)); f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); root.addView(f, scene.box(w, h, x, y));
    }

    // ---------------------------------------------------------------- the ball flies: two views are pushed, nothing is drawn again

    private float[] landing() { return game.goal() ? new float[] {PenaltyArt.mid(game.ballPart()) + (game.ballPart() - 1) * 6, HIT_Y, FAR_R} : new float[] {PenaltyArt.mid(game.keeperPart()) + PenaltyArt.HELD_X * MAN, keeperTop() + PenaltyArt.HELD_Y * MAN, .145f * MAN}; }
    private void fly() {
        effect(GameSounds.TILE, .7f, 0); if (ballView == null || keeperView == null) { result(); return; }
        flying = true; float[] to = landing(); float k = to[2] / NEAR_R; final View b = ballView, m = keeperView;
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(b, PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0, px(to[0] - 960)), PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0, px(to[1] - NEAR_Y)), PropertyValuesHolder.ofFloat(View.SCALE_X, 1, k), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1, k), PropertyValuesHolder.ofFloat(View.ROTATION, 0, 150));
        ObjectAnimator c = ObjectAnimator.ofPropertyValuesHolder(m, PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0, px((game.keeperPart() - 1) * PenaltyArt.PART)));
        a.setDuration(FLY_MS); c.setDuration(FLY_MS * 3 / 4); a.setInterpolator(new DecelerateInterpolator(1.3f)); c.setInterpolator(new DecelerateInterpolator());
        scene.once(c, () -> { }); scene.once(a, () -> { if (!flying) return; flying = false; root.post(() -> { if (screen == Screen.MOMENT && !flying && !paused() && !isFinishing() && game != null && game.phase() == PenaltyGame.Phase.SHOWN) result(); }); });
    }

    // ---------------------------------------------------------------- the screens

    private boolean byPhones() { return showing() || seats != null; }
    @Override protected void draw() {
        bar = null; ballView = keeperView = null;
        switch (screen) {
            case SETUP: ahead(); setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return;
            case LOBBY: ahead(); drawPhoneLobby(PenaltyGame.MIN, PenaltyGame.MAX); return;
            case CHOOSE: choosing(); return;
            case MOMENT:
                stadium(500); goal(-1, null); keeperView = keeper(1, GamePeople.CALM, false); plates(-1); root.addView(still(1, PenaltyArt.DARK), new FrameLayout.LayoutParams(-1, -1));
                card(0, -1, GamePeople.CALM); card(1, -1, GamePeople.CALM); spot(1036, 112); ballView = ball(960, NEAR_Y, NEAR_R); word(S.t("جاهزين؟"), 92, 92); return;
            case RESULT: shown(); return;
            default: end();
        }
    }
    private void choosing() {
        boolean ph = byPhones(); int t = ph ? -1 : turn(); stadium(500); goal(-1, null); plates(-1);
        card(0, game.chosen(0) ? 1 : ph || t == 0 ? 0 : -1, GamePeople.CALM); card(1, game.chosen(1) ? 1 : ph || t == 1 ? 0 : -1, GamePeople.CALM);
        if (ph) { word(S.t("اختاروا من جوالاتكم"), 76, 92); spot(1012, 62); ball(960, SPOT_Y, 50); return; }
        word(S.t("دور %s", name(t)), 92, 92);
        String[] keys = {"◀", S.t("اختيار"), "▶"}; float w = 260; for (int i = 0; i < 3; i++) { TextView k = centered(keys[i], fitLine(keys[i], 46, w - 40), GameLook.WORD, true); k.setBackground(round(GameLook.STONE, 24)); root.addView(k, from(w, 78, PenaltyArt.mid(i) - w / 2, 876)); }
        String hide = S.t("غطّوا الريموت بيدكم"); root.addView(centered(hide, fitLine(hide, 50, 1000), GameLook.LAMP, true), from(1040, 92, 440, 966));
    }
    private void shown() {
        boolean goal = game.goal(); int part = game.ballPart(); float[] at = landing(); stadium(500); goal(part, goal ? at : null);
        keeper(game.keeperPart(), goal ? GamePeople.LOST : GamePeople.WON, !goal); plates(part);
        if (goal) { root.addView(still(1, PenaltyArt.trail(960, 1010, at[0], at[1], FAR_R)), new FrameLayout.LayoutParams(-1, -1)); ball(at[0], at[1], FAR_R); }
        word(goal ? S.t("هدف!") : S.t("صدّة!"), 150, 76);
        for (int s = 0; s < PenaltyGame.SIDES; s++) card(s, -1, keeps(s) != goal ? GamePeople.WON : GamePeople.LOST);
    }
    private void end() {
        int win = game.winner(); stadium(400); boolean line = ended(score, names);
        for (int s = 0; s < PenaltyGame.SIDES; s++) {
            boolean first = s == win, tie = win < 0; float w = 460, x = (win == 1 ? s == 1 : s == 0) ? 980 : 480, y = tie ? 606 : first ? 556 : 656, m = first ? 318 : 276; int look = who[s][0];
            if (scene.on()) scene.man(look, first ? GamePeople.WON : GamePeople.CALM, x + w / 2 - m / 2, y + 4 - GameArt.BOX_H * m / 200 * .88f, m, GameScene.STILL);
            FrameLayout f = new FrameLayout(this); f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); android.graphics.drawable.GradientDrawable g = round(GameLook.KICK_SIDES[s], 0); float r = px(40); g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0}); f.setBackground(g);
            float high = 908 - y, big = first ? 130 : 84, foot = first ? 34 : 16; TextView n = nameIn(names[s], first ? 58 : 48, w - 40, GameLook.WHITE); f.addView(n, from(w, 80, 0, first ? 14 : 4));
            f.addView(centered(num(game.score(s)), big, GameLook.WHITE, true), from(w, big * 1.3f, 0, first ? 84 : 72)); int[] m5 = game.marks(s, 10); float u = Math.min(.5f, 420f / (m5.length * 118 - 18)), wide = (m5.length * 118 - 18) * u;   // after five each: all of them, smaller
            f.addView(still(u, PenaltyArt.marks(m5, rtl)), from(wide + 4, 52, (w - wide) / 2, high - foot - 25 - 50 * u));
            f.setContentDescription(names[s] + ". " + num(game.score(s))); root.addView(f, scene.box(w, high, x, y));
        }
        String t = win < 0 ? S.t("تعادل") : TeamTurnView.to(S.n("الفوز من نصيب %s"), names[win]); if (line) { TextView v = centered(t, fitLine(t, 110, 760), GameLook.WHITE, true); v.setSingleLine(true); root.addView(v, scene.box(780, 190, 600, 54)); } else word(t, 120, 84, 800);
        String[] b = {S.t("مرة ثانية"), S.t("الألعاب")}; for (int i = 0; i < 2; i++) { TextView v = centered(b[i], fitLine(b[i], 50, 400), i == sel ? GameLook.WORD : GameLook.WHITE, true); v.setSingleLine(true); v.setBackground(round(i == sel ? GameLook.CARD : GameLook.KICK_GLASS, 36)); root.addView(v, scene.box(460, 112, i == 0 ? 980 : 480, 936)); }
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a kick that is only for show

    @Override protected int[][] howtoRemote() { return new int[][] {{3200}, {1700, 1700, 1300}, {2400, 2400}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        PenaltyGame g = game; Screen on = screen; String[] in = seats; int[][] f = faces; boolean t = teams; int a = now[0], b = now[1], beat = s.beat; Runnable back = aside(0, 2);
        try {
            seats = null; teams = false; game = new PenaltyGame(); boolean save = s.step == 2 && beat == 0; screen = s.step == 2 ? Screen.RESULT : Screen.CHOOSE;
            if (s.step == 1 && beat > 0) game.choose(0, 2); if (s.step == 1 && beat > 1) game.choose(1, 2); if (s.step == 2) { game.choose(0, 2); game.choose(1, save ? 2 : 0); game.kick(); }
            if (!s.way.equals(HowToScript.PHONES)) v.remote(s.step == 1 && beat < 2 ? rtl ? HowToScene.PREV : HowToScene.NEXT : HowToScene.NONE);   // ▶ twice: both choose part 3, on the right in both languages
            draw();
        } finally { game = g; screen = on; seats = in; faces = f; teams = t; now[0] = a; now[1] = b; back.run(); }
    }
}
