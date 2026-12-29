package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * «الكلمة المفقودة» on the TV (games/missing-word/SPEC.md, the remote-only flow; the rules, the picking and the data check are MissingWord, the screens
 * the kit's blocks: docs/GAMES-KIT.md, docs/GAMES-LOOK.md). The teams stand at the two sides and the statement on a card between them, with a dashed box for the hidden word; the team in turn says the
 * word aloud, OK shows it, and the host says how it went: «صح», «غلط», or, with «الخطف» on, the next team that said it right before the reveal.
 */
public class MissingWordActivity extends GameActivity {
    enum Screen { SETUP, LOBBY, ASK, SHOWN, END }

    static final int[] TEAMS = {1, 2, 3, 4};
    /** the kinds' names, marked for the English table (MissingWord has no S in it) */
    static final String[] DECK_WORDS = {S.n("مزيج"), S.n("حكمة ومثل"), S.n("معلومة")};

    private List<MissingWord.Item> all = new ArrayList<>(); private GameChips chips; private MissingWord.Engine game; private String[] names = new String[0];
    private Screen screen = Screen.SETUP; private int sel; private boolean timeUp; private int[][] who = new int[0][]; private String more; private String typed;   // typed: what the team's phone sent for this statement
    private final GameClock clock = new GameClock(); private TimeBar bar; private final Random rnd = new Random();

    @Override protected String id() { return "missing-word"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        List<MissingWord.Item> v = GameData.load(this, "missing-word", MissingWord.PUBLISHED, MissingWord.STARTER);
        if (v != null) all = v;
        GameData.refresh(this, "missing-word", MissingWord.PUBLISHED, MissingWord.BYTES_MAX);
        chips = new GameChips()
            .add("deck", S.t("الفئة"), new String[]{S.tv(DECK_WORDS[0]), S.tv(DECK_WORDS[1]), S.tv(DECK_WORDS[2])}, 0)
            .add("teams", S.t("الفرق"), new String[]{S.t("لحالي"), num(2), num(3), num(4)}, 1)
            .add("count", S.t("الأسئلة"), new String[]{num(5), num(10), num(15)}, 1)
            .add("time", S.t("الوقت"), new String[]{S.t("%s ثانية", num(10)), S.t("%s ثانية", num(15)), S.t("%s ثانية", num(30)), S.t("بدون وقت")}, 1)
            .add("kids", S.t("للأطفال"), new String[]{S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0)
            .add("steal", S.t("الخطف"), new String[]{S.tv(ON_OFF[0]), S.tv(ON_OFF[1])}, 0);
            modeChip(chips);
        remembered(soundChip(chips));
        onChips(chips);
    }

    /** what the data can fill now: a kind with too few statements, and «للأطفال» with none, are dashed */
    @Override protected void onChips(GameChips c) {
        c.setOff("kids", 1, MissingWord.available(all, MissingWord.MIX, true, en) == 0);
        boolean kids = c.picked("kids") == 1;
        for (int i = 0; i < MissingWord.DECKS.length; i++) c.setOff("deck", i, !MissingWord.offered(all, MissingWord.DECKS[i], kids, en));
    }

    @Override protected boolean inPlay() { return screen == Screen.ASK || screen == Screen.SHOWN; }
    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    @Override protected String namesKind() { return "teams"; }
    @Override protected int namesCount() { return TEAMS[chips.picked("teams")]; }
    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) clock.pause(now); else clock.resume(now); }
    @Override protected void onEndRound() { if (game != null) { game.finish(); clock.stop(); end(false); } }
    /** `whole`: every statement was played. One side alone (someone by themselves, or one phone) has its best result kept, for these settings; a round that was cut short is not a result. ("point.": the results kept when a right word was worth 10 are not measured against these.) */
    private void end(boolean whole) {
        String kind = "point." + game.total() + "." + MissingWord.SECONDS[chips.picked("time")] + "." + MissingWord.DECKS[chips.picked("deck")] + (chips.picked("kids") == 1 ? ".kids" : ""); int old = GamePrefs.best(this, id() + "." + kind);
        more = whole && game.score.n == 1 ? bestLine(kind, game.score.points[0], pointsWord(old)) : null;
        if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون"));
        go(Screen.END); play(QuizSound.FANFARE);
    }

    // the switch keeps the points: every team's place is one phone, the same number of them
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null ? null : new int[] {game.score.n, game.score.n}; }
    @Override protected String placeFor(int i) { return i < names.length ? names[i] : null; }
    @Override protected void onSwitched(String[] seats) {
        if (seats != null) { names = seats; who = cast(seats.length, true); }
        if (game.phase == MissingWord.Engine.Phase.SHOWN) { if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); } else ask();   // the statement in hand is asked again
    }

    private void go(Screen s) { screen = s; sel = 0; redraw(); }

    /** with phones every phone is a team (1 to 4), its name is the team's name; a team's phone types the word on its turn */
    @Override protected String[] phoneHidden() { return new String[] {"teams"}; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (chips.picked("phones") == 1) {
            if (allHere()) { begin(phones.room.count(), phones.room.names().toArray(new String[0])); return; }   // «العب من جديد» with the same people
            closePhones(); if (openPhones()) { screen = Screen.LOBBY; phoneLobby = true; } else screen = Screen.SETUP; redraw(); return;
        }
        closePhones();   // the switch is off: the remote plays alone, as it always did
        begin(TEAMS[chips.picked("teams")], null);
    }
    private void startWithPhones() {
        String[] in = takeSeats(1, TEAMS[TEAMS.length - 1], S.t("اللعبة تاخذ أربعة فرق")); if (in == null) return;
        begin(in.length, in);
    }
    private void begin(int teams, String[] phoneNames) {
        boolean kids = chips.picked("kids") == 1;
        List<MissingWord.Item> picks = MissingWord.pick(all, MissingWord.DECKS[chips.picked("deck")], kids, en, MissingWord.COUNTS[chips.picked("count")], GamePrefs.recent(this, id()), rnd);
        if (picks.isEmpty()) { toast(S.t("قريبًا")); return; }
        List<String> ids = new ArrayList<>();
        for (MissingWord.Item it : picks) ids.add(it.id);
        GamePrefs.remember(this, id(), ids);
        names = phoneNames != null ? phoneNames : teamNames(teams); if (phoneNames == null && teams == 1 && names[0].equals(S.tv(GameScore.TEAMS[0]))) names[0] = S.t("نتيجتك"); who = cast(teams, phoneNames != null); more = null;
        game = new MissingWord.Engine(teams, picks, chips.picked("steal") == 1);
        ask();
    }
    private void ask() {
        timeUp = false; typed = null; clock.start(MissingWord.SECONDS[chips.picked("time")] * 1000L, System.currentTimeMillis()); effect(GameSounds.FLIP, .5f, game.index > 0 ? 350 : 0); go(Screen.ASK);   // the next statement: a card put down, after the tone of the verdict
        if (onPhones() && game.current() != null) {   // the statement goes to the phone of the team whose turn it is; the others wait
            phones.room.others(game.turn, S.p("الدور على"), S.p("شوفوا التلفزيون"));
            if (game.turn < phones.room.count()) {
                phones.room.card(game.turn, GamePhoneRoom.TEXT, "", digits(game.current().text(en)).replace(MissingWord.BLANK, "_____"), S.p("اكتبوا الكلمة الناقصة"), new String[]{S.p("الكلمة")}, null, -1);
                phones.room.lit(game.turn);
            }
        }
    }
    /** the team's phone sent a word: the right one (spellings meet) is marked right at once, any other goes to the host with what was typed */
    private void fromPhone(String word) {
        typed = word; clock.stop(); game.reveal(); effect(GameSounds.TAP, .4f, 0);
        if (MissingWord.sameWord(word, game.current().word(en))) {
            game.judge(MissingWord.Engine.CORRECT);
            if (game.phase == MissingWord.Engine.Phase.END) end(true); else { play(QuizSound.CHIME); ask(); }
        } else go(Screen.SHOWN);
    }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private boolean heard() {
        if (screen != Screen.ASK || !onPhones() || game.turn >= phones.room.count()) return false;
        String[] t = phones.room.typed(game.turn); if (t == null) return false;
        fromPhone(t[0]); return true;
    }

    @Override protected void onTick(long now) {
        if (heard()) return;
        if (screen != Screen.ASK || !clock.running()) return;
        if (bar != null) bar.set(clock.leftMs(now));
        if (clock.over(now)) { clock.stop(); timeUp = true; play(QuizSound.LOW); redraw(); }   // the word is not shown by the clock: the host presses OK
    }

    // ---------------------------------------------------------------- keys

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        switch (screen) {
            case SETUP: if (keySetup(chips, back, ok, dx, dy)) start(); return;
            case LOBBY: if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return;
            case ASK: {
                if (back) { openPause(); return; }
                int v = keyButtons(sel, 2, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                if (v == -2) { if (game.hint()) { sel = 0; redraw(); } return; }
                if (heard()) return;
                clock.stop(); game.reveal(); effect(GameSounds.FLIP, .5f, 0); go(Screen.SHOWN);
                return;
            }
            case SHOWN: {
                if (back) { openPause(); return; }
                int n = game.canSteal() ? 3 : 2;
                int v = keyButtons(sel, n, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                int pick = -1 - v;   // the buttons from the start: «صح», («خطف»), «غلط»
                int verdict = pick == 0 ? MissingWord.Engine.CORRECT : pick == n - 1 ? MissingWord.Engine.WRONG : MissingWord.Engine.STOLEN;
                game.judge(verdict);
                if (game.phase == MissingWord.Engine.Phase.END) end(true);
                else { play(game.lastPoints > 0 ? QuizSound.CHIME : QuizSound.LOW); ask(); }
                return;
            }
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

    // ---------------------------------------------------------------- screens

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private long showLeft; private boolean byPhones() { return showing() || onPhones(); }
    @Override protected int[][] howtoRemote() { return new int[][] {{3400}, {1700, 800, 1300, 900}, {2500, 2600}}; }
    private static MissingWord.Item showItem(String text, String word) { String t = S.tv(text), w = S.tv(word); return new MissingWord.Item("show", "", 1, true, new String[] {t, t}, new String[] {w, w}); }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        MissingWord.Engine g = game; Screen on = screen; int k = sel, b = s.beat; boolean up = timeUp, ph = s.way.equals(HowToScript.PHONES); String[] n = names; int[][] w = who; String m = more, ty = typed;
        try {
            sel = 0; timeUp = false; more = typed = null; names = ph ? showNames(2) : teamNames(2); who = cast(2, false); showLeft = 15_000 - (s.step == 1 ? 3300 + s.before(false) : 0);
            List<MissingWord.Item> v2 = new ArrayList<>(); for (int i = 0; i < 6; i++) v2.add(i % 2 == 0 ? showItem("في التأني ___", "السلامة") : showItem("الصديق وقت ___", "الضيق")); game = new MissingWord.Engine(2, v2, false); game.score.points[0] = 2; game.score.points[1] = 2; screen = Screen.ASK;
            boolean open = !ph && s.step == 1 && b >= 2; if (open) { game.reveal(); screen = Screen.SHOWN; } if (s.step == 2) { game.reveal(); game.judge(MissingWord.Engine.CORRECT); if (b == 1) { game.finish(); screen = Screen.END; } }
            if (!ph) v.remote(s.step == 1 && (b == 1 || b == 3) ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; screen = on; sel = k; timeUp = up; names = n; who = w; more = m; typed = ty; }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (bar != null && screenAsks(s)) bar.set(Math.max(0, showLeft - ms)); }
    private boolean screenAsks(HowToScript s) { return s.step < 2 && (s.way.equals(HowToScript.PHONES) || s.step == 0 || s.beat < 2); }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("ابدأ")); break;
            case LOBBY: drawPhoneLobby(1, TEAMS[TEAMS.length - 1]); break;
            case ASK: drawTurn(false); break;
            case SHOWN: drawTurn(true); break;
            case END: finale(game.score, names, who, more, sel); break;
            default:
        }
    }

    private void drawTurn(boolean shown) {
        MissingWord.Item it = game.current();
        if (it == null) return;
        String words = digits(it.text(en)), word = digits(it.word(en)), team = names[game.turn], count = S.t("السؤال %s من %s", num(game.index + 1), num(game.total())); boolean one = game.score.n == 1;
        float[] m = middle(one ? count : S.t("دور %s", team), game.score, names, who, game.turn, GamePeople.THINK); float x = m[0], w = m[1];
        TextView c = card(blanked(words, MissingWord.BLANK, word, game.hinted ? it.firstLetter(en) : null, shown), 84, GameLook.CARD, w, 344, 4); root.addView(c, at(w, 344, x, 196)); if (shown) scene.pop(c);
        if (!shown) {
            long total = MissingWord.SECONDS[chips.picked("time")] * 1000L;   // 0: no time, no bar, the statement waits for OK or the phone
            if (total > 0) { bar = new TimeBar(w, 18, scene.box(w, 18, 1920 - x - w, 562), GameLook.soft(GameLook.WORD, 0x66), total); bar.set(posing() ? showLeft : timeUp ? 0 : clock.leftMs(System.currentTimeMillis())); }
            String line = timeUp ? S.t("خلص الوقت") : byPhones() ? S.t("الكلمة تنكتب في جوال %s", team) : S.t("قولوا الكلمة بصوت عالي");
            root.addView(centered(line, fitLine(line, 56, w), timeUp ? GameLook.LAMP : GameLook.WHITE, true), at(w, 90, x, 596));
            String[] l = {S.t("اكشف الكلمة"), game.hinted ? S.t("أول حرف ظاهر") : S.t("تلميح: أول حرف")};
            pills(l, sel, x, w, 712); if (game.hinted) root.getChildAt(root.getChildCount() - 1).setAlpha(.5f);
            hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), sel == 0 ? S.t("اكشف الكلمة") : S.t("تلميح"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        } else {
            String line = one ? S.t("قلتوا الكلمة؟ الصح بنقطة") : S.t("جواب %s صح؟ الصح بنقطة", team);
            root.addView(centered(line, fitLine(line, 56, w), GameLook.WHITE, true), at(w, 90, x, typed == null ? 580 : 556));
            if (typed != null) { String t = S.t("جواب %s: %s", team, typed); root.addView(centered(clip(t, 44, w - 40), 44, GameLook.LAMP, false), at(w, 70, x, 636)); }
            pills(game.canSteal() ? new String[]{S.t("صح"), S.t("خطف %s", names[game.stealer()]), S.t("غلط")} : new String[]{S.t("صح"), S.t("غلط")}, sel, x, w, 712);
            hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        }
        if (!one) root.addView(centered(count, 42, GameLook.LAMP, false), at(w, 66, x, 868));
    }
}
