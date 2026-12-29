package sa.urtv.screensaver;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * «خمس خانات» on the TV (games/khanat/SPEC.md, the remote-only flow; the rules are KhanatEngine, the letters and examples KhanatData, the screens are the
 * kit's blocks: docs/GAMES-KIT.md, docs/GAMES-LOOK.md). The teams write on paper or just say their answers; the remote is the host's: OK stops the writing («خلّصنا»), then
 * each box is judged by the group and marked team by team. In English UrTV the letters are A to Z and the examples the English names.
 */
public class KhanatActivity extends GameActivity {
    enum Screen { SETUP, LOBBY, LETTER, WRITING, WHO, REVEAL, SCORE, END }

    static final int[] ROUNDS = {3, 5, 8}, SECONDS = {60, 90, 0}, COUNTS = {2, 3, 4, 5, 6, 7, 8, 9, 10};
    /** teams: 2 to 4 (the first three counts); individual mode: 2 to 10 players (GameScore.MAX) */
    static final int MAX_TEAMS = 4;
    static final int SPIN_MS = 1500, LETTER_MS = 3000;
    /** the boxes' names, marked for the English table: the five of every round, then the two a sixth can be («أكلة», «مدينة سعودية») */
    static final String[] BOX_KEYS = {"animal", "plant", "object", "country", "name", "food", "saudi_city"};
    static final String[] BOX_NAMES = {S.n("حيوان"), S.n("نبات"), S.n("جماد"), S.n("بلاد"), S.n("اسم"), S.n("أكلة"), S.n("مدينة سعودية")};

    private KhanatData data; private GameChips chips; private KhanatEngine game; private String[] names = new String[0];
    private Screen screen = Screen.SETUP; private int sel; private boolean examples;
    private final GameClock clock = new GameClock(); private TimeBar bar; private int[][] who = new int[0][]; private long letterAt; private GlyphView spinView; private boolean settled; private final Random rnd = new Random();

    @Override protected String id() { return "khanat"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        data = GameData.load(this, "khanat", KhanatData.PUBLISHED, KhanatData.STARTER);
        GameData.refresh(this, "khanat", KhanatData.PUBLISHED, KhanatData.BYTES_MAX);
        chips = new GameChips()
            .add("rounds", S.t("الجولات"), new String[]{num(3), num(5), num(8)}, 1)
            .add("time", S.t("الوقت"), new String[]{S.t("%s ثانية", num(60)), S.t("%s ثانية", num(90)), S.t("بدون وقت")}, 1)
            .add("mode", S.t("نوع اللعب"), new String[]{S.t("فرق"), S.t("أفراد")}, 0)
            .add("count", S.t("العدد"), new String[]{num(2), num(3), num(4), num(5), num(6), num(7), num(8), num(9), num(10)}, 0)
            .add("boxes", S.t("الخانات"), new String[]{num(5), S.t("%s مع أكلة", num(6)), S.t("%s مع مدينة سعودية", num(6))}, 0)
            .add("hard", S.t("حروف صعبة"), new String[]{S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0);
            modeChip(chips);
        remembered(soundChip(chips));
        onChips(chips);
    }

    /** teams are 2 to 4; with «أفراد» every count to ten is offered */
    @Override protected void onChips(GameChips c) { c.offer("count", 0, c.picked("mode") == 0 ? MAX_TEAMS - 2 : COUNTS.length - 1); }
    private boolean solo() { return chips.picked("mode") == 1; }
    @Override protected String namesKind() { return solo() ? "players" : "teams"; }
    @Override protected int namesCount() { return COUNTS[chips.picked("count")]; }

    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) { clock.pause(now); pausedAt = now; } else { clock.resume(now); if (graceAt != 0 && pausedAt != 0) graceAt += now - pausedAt; pausedAt = 0; } }
    @Override protected void onEndRound() { if (game != null) { game.finish(); clock.stop(); go(Screen.END); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); } }

    // the switch keeps the points and the round in hand: every side's place is one phone
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {game.score.n, game.score.n}; }
    @Override protected String placeFor(int i) { return i < names.length ? names[i] : null; }
    @Override protected void onSwitched(String[] seats) {
        if (seats != null) { names = seats; who = cast(seats.length, true); }
        if (screen == Screen.WRITING) beginWriting(); else if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون"));   // the letter in hand is written again, with its whole time
    }

    private String boxName(String key) { for (int i = 0; i < BOX_KEYS.length; i++) if (BOX_KEYS[i].equals(key)) return S.tv(BOX_NAMES[i]); return key; }
    private void go(Screen s) {
        if (s == Screen.REVEAL && screen != Screen.REVEAL && onPhones()) { collect(); autoMark(); }
        screen = s; sel = 0; examples = false; redraw();
    }

    // ---------------------------------------------------------------- with phones: every phone is a player and types its answers

    private String[][] typedAns = new String[0][0];   // [side][box]: what each phone typed
    private boolean typedHere() { return typedAns.length == game.score.n && typedAns[0].length == game.boxes.length; }   // also after the remote took over
    private int firstSeat = -1, sent; private long graceAt, lateAt, pausedAt;
    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    /** the boxes' forms go to every phone: the round's letter and one field per box */
    private void sendForms() {
        firstSeat = -1; sent = 0; graceAt = lateAt = 0;
        if (!onPhones()) return;
        String[] labels = new String[game.boxes.length];
        for (int i = 0; i < labels.length; i++) { String box = game.boxes[i]; labels[i] = S.both(() -> boxName(box)); }
        for (int i = 0; i < phones.room.count(); i++) phones.room.card(i, GamePhoneRoom.TEXT, "", S.p("كلمة لكل خانة تبدأ بحرف %s", game.letter), "", labels, null, -1);
    }
    /** what the phones typed, into [side][box] (empty where nothing was typed) */
    private void collect() {
        typedAns = new String[game.score.n][game.boxes.length];
        for (int i = 0; i < typedAns.length; i++) {
            String[] t = i < phones.room.count() ? phones.room.typed(i) : null;
            for (int b = 0; b < game.boxes.length; b++) typedAns[i][b] = t == null || b >= t.length ? "" : t[b];
        }
        phones.room.waitAll(S.p("شوفوا التلفزيون"));
    }
    /** the host's first guess for this box: nothing for an empty answer or one that does not start with the letter, «مكررة» when another player wrote the same word, else «صحيحة»; the host can change any tile */
    private void autoMark() {
        if (!typedHere() || game.phase != KhanatEngine.Phase.REVEAL) return;
        int n = game.score.n, b = game.box; String lead = MissingWord.fold(game.letter);
        String[] f = new String[n];
        for (int i = 0; i < n; i++) f[i] = MissingWord.fold(typedAns[i][b]);
        for (int i = 0; i < n; i++) {
            boolean ok = !f[i].isEmpty() && !lead.isEmpty() && f[i].charAt(0) == lead.charAt(0), dup = false;
            for (int j = 0; j < n; j++) if (j != i && f[j].equals(f[i])) dup = true;
            game.set(i, !ok ? KhanatEngine.NONE : dup ? KhanatEngine.SAME : KhanatEngine.VALID);
        }
    }
    private void startWithPhones() {
        String[] in = takeSeats(2, GameScore.MAX, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in == null) return;
        begin(in.length, in);
    }

    @Override protected String[] phoneHidden() { return new String[] {"count"}; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (chips.picked("phones") == 1) {
            if (!allHere()) { if (data == null || data.letters(en, false).size() < 10) { toast(S.t("قريبًا")); return; } closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return; }   // all here: «العب من جديد» with the same people
            begin(phones.room.count(), phones.room.names().toArray(new String[0]));
            return;
        }
        closePhones();   // the switch is off: the remote plays alone, as it always did
        begin(COUNTS[chips.picked("count")], null);
    }
    private void begin(int teams, String[] phoneNames) {
        if (data == null || data.letters(en, false).size() < 10) { toast(S.t("قريبًا")); return; }
        int sixth = chips.picked("boxes"), n = sixth == 0 ? 5 : 6;
        String[] boxes = new String[n];
        System.arraycopy(BOX_KEYS, 0, boxes, 0, 5);
        if (n == 6) boxes[5] = BOX_KEYS[4 + sixth];
        names = phoneNames != null ? phoneNames : solo() ? playerNames(teams) : teamNames(teams);
        game = new KhanatEngine(teams, ROUNDS[chips.picked("rounds")], boxes, data.letters(en, chips.picked("hard") == 1), rnd);
        who = cast(teams, phoneNames != null);
        beginLetter();
    }
    private void beginLetter() { letterAt = System.currentTimeMillis(); settled = !animate; typedAns = new String[0][0]; clock.stop(); go(Screen.LETTER); if (settled) play(QuizSound.CHIME); else effect(GameSounds.FLIP, .5f, 0); }
    private void beginWriting() {
        game.write();
        clock.start(SECONDS[chips.picked("time")] * 1000L, System.currentTimeMillis());
        sendForms();
        go(Screen.WRITING);
    }

    // ---------------------------------------------------------------- the clock

    @Override protected void onTick(long now) {
        if (screen == Screen.LETTER) {
            long t = now - letterAt;
            if (!settled && t < SPIN_MS) { if (spinView != null) { List<String> all = data.letters(en, false); spinView.set(all.get(rnd.nextInt(all.size()))); } }   // the wheel: a letter every tick
            else if (!settled) { settled = true; if (spinView != null) spinView.set(game.letter); play(QuizSound.CHIME); }
            else if (t >= LETTER_MS) beginWriting();
        } else if (screen == Screen.WRITING && (clock.running() || clock.total() == 0)) {   // «بدون وقت»: no clock, but the phones' answers end the round all the same
            if (bar != null) bar.set(clock.leftMs(now));
            if (onPhones()) {   // the first phone to send ends the writing for everyone after a short grace; when every phone has sent, at once
                hear(now);
                int n = phones.room.repliedCount(); if (n > Math.max(1, sent)) effect(GameSounds.TAP, .4f, 0); sent = n;   // the first phone rings (its eight seconds start), the ones after it knock
                if (firstSeat >= 0 && (now >= graceAt || n >= phones.room.active())) {
                    written(); return;
                }
            }
            if (clock.over(now)) {
                if (lateAt == 0) lateAt = now;
                if (onPhones() && firstSeat < 0 && phones.room.pressed() && now - lateAt < 500) return;   // somebody sent in the last moment, and who was first is not known yet
                clock.stop(); game.stopWith(onPhones() ? firstSeat : -1); play(QuizSound.LOW); go(Screen.REVEAL);
            }
        }
    }

    /** the first phone that sent all its boxes: it is the finisher, however the writing ends */
    private void hear(long now) {
        if (firstSeat >= 0) return;
        int f = phones.room.firstReplied(); if (f >= 0) { firstSeat = f; graceAt = now + 8000; play(QuizSound.CHIME); redraw(); }
    }
    private void written() { clock.stop(); game.stopWith(firstSeat); effect(GameSounds.FLIP, .5f, 0); go(Screen.REVEAL); }

    // ---------------------------------------------------------------- keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case LETTER: if (back) openPause(); else if (ok) { settled = true; beginWriting(); } return;
            case WRITING: if (back) openPause(); else if (ok) {
                if (onPhones()) { hear(System.currentTimeMillis()); if (firstSeat >= 0) { written(); return; } if (phones.room.pressed()) return; }   // the phones know who was first: nobody is asked
                clock.stop(); game.stop(true); go(Screen.WHO);
            } return;
            case WHO: {
                if (back) { openPause(); return; }
                if (ok) { game.finishedFirst(sel < game.score.n ? sel : -1); effect(GameSounds.FLIP, .5f, 0); go(Screen.REVEAL); return; }
                int to = KhanatLayout.moveWho(game.score.n + 1, sel, dx, dy);
                if (to != sel) { sel = to; redraw(); }
                return;
            }
            case REVEAL: keyReveal(back, ok, dx, dy); return;
            case SCORE:
                if (back) openPause();
                else if (ok) { game.next(); if (game.phase == KhanatEngine.Phase.END) { go(Screen.END); play(QuizSound.FANFARE); } else beginLetter(); }
                return;
            case END: {
                if (back) { finish(); return; }
                int v = keyButtons(sel, 3, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -1) start(); else if (v == -2) { closePhones(); go(Screen.SETUP); } else finish();
                return;
            }
            default:
        }
    }

    /** the reveal's focus: 0..n-1 the sides' tiles (one row up to five, two rows from six), n «التالي», n + 1 «أمثلة» */
    private void keyReveal(boolean back, boolean ok, int dx, int dy) {
        int n = game.score.n;
        if (back) { openPause(); return; }
        if (dx != 0 || dy != 0) { int to = KhanatLayout.moveMark(n, sel, dx, dy); if (to != sel) { sel = to; redraw(); } return; }
        if (!ok) return;
        if (sel < n) { game.cycle(sel); redraw(); }
        else if (sel == n + 1) { examples = !examples; redraw(); }
        else {
            game.nextBox();
            if (game.phase == KhanatEngine.Phase.SCORE) { go(Screen.SCORE); play(QuizSound.CHIME); } else { effect(GameSounds.FLIP, .5f, 0); autoMark(); sel = 0; examples = false; redraw(); }
        }
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private static final int SHOW_SECS = 90; private long showLeft; private boolean byPhones() { return showing() || onPhones(); }
    @Override protected int[][] howtoRemote() { return new int[][] {{1600, 2000}, {2400, 800, 1500}, {2000, 2000, 2400}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        KhanatEngine g = game; Screen on = screen; String[] n = names; int[][] w = who; int k = sel, b = s.beat, first = firstSeat; boolean e = examples, st = settled; String[][] t = typedAns; boolean ph = s.way.equals(HowToScript.PHONES);
        try {
            int sides = ph ? 3 : 2; names = ph ? showNames(3) : teamNames(2); who = cast(sides, false); sel = 0; firstSeat = -1; examples = false; settled = true; typedAns = new String[0][0];
            showLeft = s.step == 0 ? SHOW_SECS * 1000L : 52_000 - s.before(false); game = new KhanatEngine(sides, 5, java.util.Arrays.copyOf(BOX_KEYS, 5), java.util.Collections.singletonList(HowToShow.khanatLetter(en)), rnd);
            screen = s.step == 0 ? b == 0 ? Screen.LETTER : Screen.WRITING : s.step == 1 ? ph || b < 2 ? Screen.WRITING : Screen.WHO : b == s.beats[2].length - 1 ? Screen.SCORE : Screen.REVEAL;
            if (ph && s.step == 1 && b == s.beats[1].length - 1) firstSeat = 0;   // the first one is in: the last seconds run
            if (s.step == 2) {
                game.write(); game.stop(false); int at = !ph && b == 1 ? 1 : 0; if (ph) typedAns = HowToShow.khanatWords(en);
                for (int box = 0; box < 5; box++) { for (int i = 0; i < sides; i++) game.marks[box][i] = ph ? box == 0 && i > 0 ? KhanatEngine.SAME : KhanatEngine.VALID : box == 1 ? KhanatEngine.SAME : box == 4 && i == 1 ? KhanatEngine.NONE : KhanatEngine.VALID; if (screen == Screen.SCORE || box < at) game.nextBox(); }
                if (screen == Screen.REVEAL) sel = sides;
            }
            if (!ph) v.remote(s.step == 1 && b >= 1 ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; screen = on; names = n; who = w; sel = k; firstSeat = first; examples = e; settled = st; typedAns = t; }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (bar != null && s.step < 2) bar.set(Math.max(0, showLeft - ms)); }

    // ---------------------------------------------------------------- screens

    private String roundLine() { return game.tiebreak ? S.t("جولة فاصلة") : S.t("الجولة %s من %s", num(game.round + 1), num(game.rounds)); }

    @Override protected void draw() {
        bar = null; spinView = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("ابدأ")); break;
            case LOBBY: drawPhoneLobby(2, GameScore.MAX); break;
            case LETTER: drawLetter(); break;
            case WRITING: drawWriting(); break;
            case WHO: drawWho(); break;
            case REVEAL: drawReveal(); break;
            case SCORE: drawScore(); break;
            case END: finale(game.score, names, who, null, sel); break;
            default:
        }
    }

    /** the Arabic letters' names (alef, baa ...): said under the letter, because «ه» and the digit «٥» are drawn alike; in English, or for a letter not in the table, nothing */
    static final String LETTERS = "األف أألف بباء تتاء ثثاء ججيم ححاء خخاء ددال ذذال رراء ززاي سسين ششين صصاد ضضاد ططاء ظظاء ععين غغين ففاء ققاف ككاف للام مميم ننون ههاء وواو يياء";
    static String letterName(String letter, boolean english) {
        if (english || letter == null || letter.length() != 1) return "";
        for (String t : LETTERS.split(" ")) if (t.charAt(0) == letter.charAt(0)) return " " + t.substring(1);
        return "";
    }
    private void drawLetter() {
        float[] m = middle(roundLine(), game.score, names, who, -1, GamePeople.CALM); float x = m[0], w = m[1], d = 540;
        FrameLayout t = letterTile(); spinView = glyph(settled ? game.letter : "", 400, GameLook.WORD); t.addView(spinView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(t, at(d, d, x + (w - d) / 2, 210)); if (settled) scene.pop(t);
        String say = S.t("حرف هذه الجولة") + (settled ? letterName(game.letter, en) : ""); root.addView(centered(say, fitLine(say, 64, w), GameLook.WHITE, true), at(w, 110, x, 780));   // «هاء» under the letter: ه and ٥ are drawn alike
        hints(S.t("اختيار"), S.t("ابدأ"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private FrameLayout letterTile() { FrameLayout f = new FrameLayout(this); f.setBackground(scene.on() ? raised(GameLook.GOLD, 40, 12) : round(GameLook.GOLD, 40)); return f; }

    /** the boxes of this round, three to a line under the letter */
    private void boxTiles(float x, float w, float y) {
        int n = game.boxes.length; float cw = w / 3, h = 132;
        for (int i = 0; i < n; i++) {
            int in = Math.min(3, n - i / 3 * 3); String word = boxName(game.boxes[i]); FrameLayout t = cell(GameLook.CARD, false, 26);
            t.addView(centered(word, fitLine(word, 52, cw - 50), GameLook.WORD, true), new FrameLayout.LayoutParams(-1, -1));
            root.addView(t, at(cw, h, x + (3 - in) * cw / 2 + (i % 3) * cw, y + i / 3 * h));
        }
    }

    private void drawWriting() {
        float[] m = middle(roundLine(), game.score, names, who, -1, GamePeople.THINK); float x = m[0], w = m[1]; FrameLayout t = letterTile();
        t.addView(glyph(game.letter, fitSize(game.letter, 230, 300, 300, 1), GameLook.WORD), new FrameLayout.LayoutParams(-1, -1)); root.addView(t, at(320, 310, x, 196));
        String say = en ? S.t("كلمة لكل خانة تبدأ بهذا الحرف") : S.t("كلمة لكل خانة تبدأ بحرف %s", letterName(game.letter, false).trim());   // the letter's name too: ه and ٥ look alike
        root.addView(card(say, 76, GameLook.CARD, w - 344, 310, 3), at(w - 344, 310, x + 344, 196));
        int secs = posing() ? SHOW_SECS : SECONDS[chips.picked("time")];
        if (secs > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, 530), GameLook.soft(GameLook.WORD, 0x66), secs * 1000L); bar.set(posing() ? showLeft : clock.leftMs(System.currentTimeMillis())); }
        boxTiles(x, w, 564);
        if (byPhones()) { String line = S.t("اكتبوا في جوالاتكم"); if (firstSeat >= 0) speaks(S.t("أول جواب، وباقي ثواني"), showing() ? names[firstSeat] : phones.room.name(firstSeat), showing() ? who[firstSeat][0] : phones.room.look(firstSeat), GamePeople.WON, playerColour(firstSeat), 1920 - x - w, 834, w, 132); else root.addView(centered(line, fitLine(line, 48, w), GameLook.LAMP, true), at(w, 80, x, 838)); }
        hints(S.t("اختيار"), S.t("خلّصنا"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    /** a side's card on the two screens of the host: the character over the name (one row) or beside it (two rows); `words` lines stand under the name */
    private void sideCard(float[] r, int side, String name, int fill, boolean focus, char face, String line, String points) {
        boolean tall = r[3] > 200, full = scene.on(); int ink = fill == GameLook.CARD || fill == GameLook.LEAF || fill == GameLook.GOLD ? GameLook.WORD : GameLook.WHITE; boolean some = line != null;
        FrameLayout t = cell(fill, focus, 28); t.setContentDescription(name + (some ? ": " + line + " " + points : "")); root.addView(t, at(r[2], r[3], r[0], r[1])); boolean man = full && side >= 0;
        if (tall) {
            float mw = !man ? 0 : some ? 130 : 190, top = some ? 150 : 224; if (!man) top = some ? 116 : 170;
            if (man) scene.man(who[side][0], face, 1920 - r[0] - (r[2] + mw) / 2, r[1] + 16, mw, GameScene.STILL); else if (side >= 0) dot(t, side, 64, some ? 40 : 86);
            put(t, nameIn(name, 54, r[2] - 50, ink), 72, top);
            if (some) { put(t, centered(clip(line, 42, r[2] - 150) + "  \u2066" + points + "\u2069", 42, ink, false), 60, top + 70); }
            return;
        }
        float in = side < 0 ? 20 : full ? 122 : 84; if (man) scene.man(who[side][0], face, 1920 - r[0] - 118, r[1] + (r[3] - 110) / 2, 100, GameScene.STILL); else if (side >= 0) dot(t, side, 44, -1);
        float w = r[2] - in - 24; TextView nm = nameIn(name, 42, w, ink); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(w), px(60), Gravity.START | Gravity.TOP); p.setMarginStart(px(in)); p.topMargin = px(some ? 16 : r[3] / 2 - 34); t.addView(nm, p);
        if (some) { TextView v = centered(clip(line, 36, w - 80) + "  \u2066" + points + "\u2069", 36, ink, false); p = new FrameLayout.LayoutParams(px(w), px(52), Gravity.START | Gravity.TOP); p.setMarginStart(px(in)); p.topMargin = px(78); t.addView(v, p); }
    }
    private void put(FrameLayout t, View v, float h, float y) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, px(h), Gravity.TOP); p.topMargin = px(y); t.addView(v, p); }
    /** the simple look: the side's colour in place of its character */
    private void dot(FrameLayout t, int side, float d, float y) {
        View c = new View(this); c.setBackground(round(playerColour(side), 14)); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(d), px(d), y < 0 ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.TOP | Gravity.CENTER_HORIZONTAL); if (y < 0) p.setMarginStart(px(26)); else p.topMargin = px(y); t.addView(c, p);
    }
    private void head(String big, String small, float w) {
        gameGround(); root.addView(text(small, fitLine(small, 46, w), GameLook.LAMP, true), at(w, 74, 96, 78));
        root.addView(text(big, fitSize(big, 96, w, 140, 1), GameLook.WHITE, true), at(w, 150, 96, 150));
    }

    private void drawWho() {
        head(S.t("من خلّص أول؟"), roundLine(), 1728);
        int n = game.score.n, total = n + 1;
        for (int i = 0; i < total; i++) sideCard(KhanatLayout.who(total, i), i < n ? i : -1, i < n ? names[i] : S.t("ما أحد"), sel == i ? GameLook.GOLD : i < n ? GameLook.CARD : GameLook.soft(GameLook.WORD, 0x80), sel == i, sel == i && i < n ? GamePeople.WON : GamePeople.CALM, null, "");
        String note = S.t("من خلّص أول وكل خاناته صحيحة له %s نقاط زيادة", num(KhanatEngine.FIRST_BONUS));
        root.addView(text(note, fitLine(note, 48, 1728), GameLook.LAMP, false), at(1728, 80, 96, 740));
        hints(KhanatLayout.rows(total) > 1 ? "◀ ▶ ▲ ▼" : "◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    private void drawReveal() {
        int n = game.score.n; String key = game.boxes[game.box];
        head(S.t("%s بحرف", boxName(key)), S.t("الخانة %s من %s", num(game.box + 1), num(game.boxes.length)), 1440);
        FrameLayout lt = letterTile(); lt.addView(glyph(game.letter, 144, GameLook.WORD), new FrameLayout.LayoutParams(-1, -1)); root.addView(lt, atEnd(232, 216, 96, 84));
        for (int i = 0; i < n; i++) {
            int st = game.marks[game.box][i];
            String verdict = typedHere() && !typedAns[i][game.box].isEmpty() ? typedAns[i][game.box] : st == KhanatEngine.VALID ? S.t("صحيحة") : st == KhanatEngine.SAME ? S.t("مكررة") : S.t("بدون");   // with phones the tile shows what was typed; its colour and points are the verdict
            sideCard(KhanatLayout.tile(n, i), i, names[i], st == KhanatEngine.VALID ? GameLook.LEAF : st == KhanatEngine.SAME ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80), sel == i, st == KhanatEngine.NONE ? GamePeople.CALM : GamePeople.WON, verdict, "+" + num(KhanatEngine.points(st)));
        }
        boolean last = game.box + 1 >= game.boxes.length; String go = last ? S.t("نتيجة الجولة") : S.t("الخانة الجاية");
        root.addView(pill(go, fitLine(go, 48, 500), sel == n, true), at(560, 116, 96, 664)); root.addView(pill(S.t("أمثلة"), 48, sel == n + 1, false), at(360, 116, 96 + 560 + 24, 664));
        String line = S.t("اتفقوا بصوت عالي، وعلّموا لكل فريق: صحيحة، مكررة مع غيره، أو بدون"); if (solo()) line = S.t("اتفقوا بصوت عالي، وعلّموا لكل لاعب: صحيحة، مكررة مع غيره، أو بدون");
        if (examples) { List<String> ex = data.samples(en, game.letter, key, 5); line = ex.isEmpty() ? S.t("لا أمثلة لهذا الحرف") : android.text.TextUtils.join(en ? ", " : "، ", ex); }
        TextView tv = text(line, fitSize(line, examples ? 58 : 48, 1728, 120, 2), examples ? GameLook.LAMP : GameLook.WHITE, examples); tv.setMaxLines(2); root.addView(tv, at(1728, 140, 96, 806));
        hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), sel < n ? S.t("غيّر الحكم") : S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }

    private void drawScore() {
        gameGround(); boolean bonus = game.bonusGiven && game.finisher >= 0; int[] w = new int[game.score.n]; for (int i = 0; i < w.length; i++) w[i] = who[i][0];
        String sub = !bonus ? roundLine() : solo() ? S.t("الأول %s: %s نقاط زيادة", names[game.finisher], num(KhanatEngine.FIRST_BONUS)) : S.t("%s خلّصوا أول: %s نقاط زيادة", names[game.finisher], num(KhanatEngine.FIRST_BONUS));
        scores(S.t("النتيجة"), sub, game.score, names, w, true, -1);
        boolean tieNext = !game.tiebreak && game.lastRound() && game.score.tie();
        hints(S.t("اختيار"), tieNext ? S.t("جولة فاصلة") : game.lastRound() ? S.t("النتيجة النهائية") : S.t("الجولة الجاية"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
}
