package sa.urtv.screensaver;

import android.os.SystemClock;
import android.widget.TextView;

/** Fastest's optional third way. It opens a menu, never a saved selection. */
final class HomesScreen {
    /** The build's switch: the server has no /homes yet (docs/LINK.md). While false nothing of this is seen, asked or opened: the row keeps its two choices. */
    static final boolean READY = false;
    /** the home app's answer may take this long; without one nobody plays on */
    private static final long NO_ANSWER = 5500;
    private final QuizActivity a;
    private GameChips chips;
    private GameChips.Row normal;
    private boolean allowed, menu, checking;
    private int generation, selected, cursor;
    private long checkAt, askedAt;
    private HomesGame game;
    private HomesGame.Mode mode;
    private HomesGame.View shown;
    private TextView clock;
    private int seconds;

    HomesScreen(QuizActivity activity) { a = activity; }
    boolean active() { return menu; }
    void resume(GameChips c) {
        if (!READY) return;
        chips = c;
        if (normal == null) normal = c.get("phones");
        check(null);
    }
    void pause() { generation++; checking = false; close(); allow(false); }
    void close() {
        generation++; checking = false;
        if (game != null) game.stop();
        game = null; shown = null; clock = null; menu = false;
    }

    private void allow(boolean yes) {
        if (allowed == yes || normal == null) return;
        allowed = yes;
        GameChips.Row old = chips.get("phones");
        GameChips.Row next = yes ? new GameChips.Row(normal.key, normal.label,
                new String[] {normal.opts[0], normal.opts[1], S.t("مع بيت ثاني")}, normal.def) : normal;
        next.picked = old.picked;
        int i = chips.rows.indexOf(old);
        chips.rows.set(i, next);
        if (chips.row == i && chips.col >= next.end) chips.col = next.picked;
        if (!yes) close();
    }

    /** Fresh answers before opening either link, and while this room is up. */
    private void check(HomesGame.Mode requested) {
        if (checking && requested == null) return;
        checking = true;
        int mine = ++generation;
        askedAt = SystemClock.elapsedRealtime(); checkAt = askedAt + 1500;
        Thread worker = new Thread(() -> {
            boolean yes = AdGate.homes(a.getApplicationContext());
            a.runOnUiThread(() -> {
                if (generation != mine || a.isFinishing() || a.isDestroyed()) return;
                checking = false;
                boolean was = allowed, changed;
                allow(yes && !GuestsMask.on(a));   // guests who came since the answer count
                changed = was != allowed;
                if (allowed && menu && requested != null && game == null) {
                    a.closeRoom(); menu = true;   // a room of phones from the round before is over, and its way from outside with it
                    mode = requested;
                    game = new HomesGame(OutsideRoom.RELAY, mode, () -> QuizActivity.asset(a, "quiz/starter.json"));
                    game.start();
                    changed = true;
                }
                if (changed) a.redraw();
            });
        }, "homes-check");
        worker.setDaemon(true); worker.start();
    }

    void tick() {
        if (checking && SystemClock.elapsedRealtime() - askedAt >= NO_ANSWER) { generation++; checking = false; allow(false); close(); a.redraw(); return; }
        if (SystemClock.elapsedRealtime() >= checkAt) {
            if (GuestsMask.on(a)) { allow(false); a.redraw(); return; }
            check(null);
        }
        if (game == null) return;
        HomesGame.View v = game.view();
        if (v != shown) { if (shown == null || shown.card != v.card) cursor = 0; a.redraw(); }
        else updateClock();
    }

    boolean key(GameChips c, boolean back, boolean ok, int dx, int dy) {
        if (!menu) {
            if (!allowed || !ok || c.help || c.onButton() || c.rows.get(c.row) != c.get("phones") || c.col != 2) return false;
            menu = true; selected = 0; check(null); a.redraw(); return true;
        }
        if (back) {
            boolean again = game != null;
            close(); menu = again;
        } else if (game == null) {
            if (ok) check(HomesGame.Mode.values()[selected]);
            else selected = Math.max(0, Math.min(2, selected + dy));
        } else if (shown != null) {
            if (ok && shown.state == HomesGame.Page.EMPTY) {
                close(); menu = true; selected = 0; check(HomesGame.Mode.INVITE);
            } else if (shown.state == HomesGame.Page.QUESTION && shown.picked < 0) {
                if (ok) game.answer(shown.card, cursor);
                else cursor = 2 * Math.max(0, Math.min(1, cursor / 2 + dy)) + Math.max(0, Math.min(1, cursor % 2 + dx));
            } else if (ok && (shown.state == HomesGame.Page.FAILED || shown.state == HomesGame.Page.OLD || shown.state == HomesGame.Page.END || shown.state == HomesGame.Page.LEFT)) {
                close(); menu = true;
            }
        }
        a.redraw();
        return true;
    }

    private void line(String s, int y, int size, int ink) {
        a.root.addView(a.centered(s, a.fitLine(s, size, 1690), ink, true), a.at(1728, size * 1.7f, 96, y));
    }

    private void button(String s, int i, int y) {
        boolean focus = selected == i;
        a.root.addView(a.tag(s, a.fitLine(s, 52, 1410), focus ? GameLook.WHITE : 0x9917140F,
                focus ? GameLook.WORD : GameLook.WHITE, 126), a.at(1490, 126, 215, y));
    }

    void draw() {
        clock = null;
        if (game == null) {
            a.page(S.t("مع بيت ثاني"), S.tv(QuizActivity.NAME));
            line(S.t("خمس أسئلة، وكل بيت يلعب بريموت واحد"), 246, 56, GameLook.WHITE);
            button(S.t("أرسل رابط لصديقي"), 0, 408);
            button(S.t("معي رابط من صديقي"), 1, 565);
            button(S.t("دوروا على بيت يلعب الحين"), 2, 722);
            line(S.t("نلعب عبر urtv.tv بدون أسماء أو محادثة"), 880, 40, GameLook.LAMP);
            a.hints("▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.tv(QuizActivity.NAME));
            return;
        }
        shown = game.view();
        switch (shown.state) {
            case QUESTION: case REVEAL: question(); return;
            case CODE: code(); break;
            case SEARCH:
                a.page(S.t("مع بيت ثاني"), S.tv(QuizActivity.NAME));
                line(S.t("ندور على بيت يلعب الحين"), 325, 72, GameLook.WHITE);
                clock = a.centered("", 142, GameLook.LAMP, true);
                a.root.addView(clock, a.at(1728, 230, 96, 486)); seconds = -1; updateClock(); break;
            case EMPTY:
                a.page(S.t("مع بيت ثاني"), S.tv(QuizActivity.NAME));
                line(S.t("ما لقينا بيت يلعب الحين"), 350, 78, GameLook.WHITE);
                selected = 0; button(S.t("أرسل رابط لصديقي"), 0, 630);
                a.hints(S.t("رجوع"), S.t("إلغاء")); return;
            case CONNECT:
                a.gameGround(); line(S.t("لحظة، نفتح الغرفة"), 422, 84, GameLook.WHITE); break;
            default:
                a.page(S.t("مع بيت ثاني"), S.tv(QuizActivity.NAME));
                if (shown.state == HomesGame.Page.FAILED) line(S.t("ما فتح الرابط، جرّبوا مرة ثانية"), 360, 74, GameLook.WHITE);
                else if (shown.state == HomesGame.Page.OLD) line(S.t("حدّثوا UrTV في البيتين وتلعبون مع بعض"), 360, 74, GameLook.WHITE);
                else {
                    String title = shown.state == HomesGame.Page.LEFT ? S.t("البيت الثاني طلع، يعطيكم العافية") :
                            shown.one == shown.two ? S.t("تعادل") : S.t("%s فاز", name(shown.one > shown.two));
                    line(title, 300, 82, GameLook.WHITE);
                    score(500, 126, 72);
                }
                selected = 0; button(S.t("رجوع"), 0, 756); return;
        }
        a.hints(S.t("رجوع"), S.t("إلغاء"));
    }

    private void code() {
        boolean send = mode == HomesGame.Mode.INVITE;
        a.page(send ? S.t("أرسل رابط لصديقي") : S.t("معي رابط من صديقي"), S.tv(QuizActivity.NAME));
        a.root.addView(a.card("", 40, GameLook.WHITE, 644, 644, 1), a.at(644, 644, 180, 262));
        a.root.addView(new QuizActivity.QrView(a, QrCode.encode(shown.qr)), a.at(508, 508, 248, 330));
        String how = send ? S.t("صوّر الكود بجوالك وشارك الرابط مع صديقك") : S.t("صوّر الكود بجوالك والصق رابط صديقك");
        a.root.addView(a.card(how, 60, GameLook.CARD, 846, 318, 3), a.at(846, 318, 920, 320));
        String wait = S.t("ننتظر البيت الثاني دقيقتين");
        a.root.addView(a.centered(wait, a.fitLine(wait, 46, 820), GameLook.LAMP, true), a.at(846, 104, 920, 680));
    }

    /** ours is «your home» on our screen; a stranger's has a name of ours, never its own */
    private String name(boolean one) {
        if (one == shown.host) return S.t("بيتكم");
        if (mode != HomesGame.Mode.FIND) return S.t("البيت الثاني");
        return one ? S.t("بيت السحاب") : S.t("بيت الرمل");
    }
    /** our points first, then theirs: a name and its number in a box, so two numbers never stand side by side */
    private void score(int y, int h, int size) {
        for (int i = 0; i < 2; i++) {
            boolean ours = i == 0;
            String n = name(ours == shown.host), points = a.num((ours == shown.host) ? shown.one : shown.two);
            a.root.addView(a.centered(n, a.fitLine(n, size, 540), GameLook.WHITE, true), a.at(560, h, 140 + i * 864, y));
            a.root.addView(a.tag(points, size, ours ? GameLook.GOLD : 0x9917140F, ours ? GameLook.WORD : GameLook.WHITE, h), a.at(150, h, 730 + i * 864, y));
        }
    }
    private void updateClock() {
        if (clock == null) return;
        int n = Math.max(0, (int) ((shown.until - System.nanoTime() / 1_000_000L + 999) / 1000));
        if (n != seconds) { seconds = n; clock.setText(a.num(n)); }
    }
    private void question() {
        a.gameGround();
        boolean reveal = shown.state == HomesGame.Page.REVEAL;
        String headline = S.t("السؤال %s من %s", a.num(shown.card + 1), a.num(HomeRound.COUNT));
        if (reveal) headline = shown.winner == HomeRound.NONE ? S.t("ما أحد جاوب صح") :
                shown.winner == HomeRound.TIE ? S.t("نقطة لكل بيت") : S.t("%s الأسرع", name(shown.winner == HomeRound.FIRST));
        a.root.addView(a.text(headline, a.fitLine(headline, 54, 1380), GameLook.LAMP, true), a.at(1400, 92, 96, 92));
        if (!reveal) {
            clock = a.tag("", 64, GameLook.GOLD, GameLook.WORD, 92);
            a.root.addView(clock, a.at(160, 92, 1664, 82)); seconds = -1; updateClock();
        }
        QuizRoom.Q q = a.ownDigits(shown.question);
        a.root.addView(a.card(q.text(a.en), 92, GameLook.CARD, 1728, 262, 3), a.at(1728, 262, 96, 196));
        for (int i = 0; i < 4; i++) {
            int state = reveal ? i == q.correct ? GameActivity.STAMP_RIGHT : GameActivity.STAMP_WRONG :
                    shown.picked == i ? GameActivity.MARKED : shown.picked < 0 && cursor == i ? GameActivity.STAMP_FOCUS : GameActivity.STAMP;
            a.root.addView(a.choice(a.letter(i), q.opt(i, a.en), state, 864, 172), a.at(864, 172, 96 + i % 2 * 864, 486 + i / 2 * 172));
        }
        score(846, 78, 46);
        if (reveal) a.hints(S.t("رجوع"), S.t("خروج")); else a.hints(S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("خروج"));
    }
}
