package sa.urtv.screensaver;

import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.night.NightGame;

/**
 * «الذيب بيننا» (docs/GAMES-NEW.md, the owner's picture 250): secret roles in a village, 3 to 10 phones. At night every living player chooses someone on the very same card; in the
 * morning the village learns who the wolf took, talks and votes. The rules are NightGame (no Android); this class draws them and writes the phones' cards.
 * A phone never gives its owner away: every card of one moment has the same colours, sizes, lines and buttons for all, comes and goes at the same time, and what differs is
 * written only under the finger (HOLD). A choice that a role may not make is told there too. The night ends a while after the last choice of everyone, never with a role's.
 * The TV shows how many have chosen, not who. It names a role only when its player leaves by the vote, and all of them at the end. Points: none.
 */
public class NightActivity extends GameActivity {
    private enum Screen { SETUP, LOBBY, ROLES, NIGHT, DAY, VOTE, VOTED, END }
    static final long ROLES_MS = 40000, NIGHT_MS = 60000, NIGHT_MIN_MS = 15000, NIGHT_AFTER_MS = 3000, TALK_MS = 90000, VOTE_MS = 40000, VOTED_MS = 9000;
    private static final int GO = 1;

    private Screen screen = Screen.SETUP; private GameChips chips; private NightGame game; private String[] names = new String[0]; private int[] who = new int[0];
    private final Random rnd = new Random(); private long phaseAt, pausedAt, allAt; private int sel, count, goBy, goCard, second = -1; private TextView clock;
    private int[] picked = new int[0], cards = new int[0]; private boolean[] chosen = new boolean[0], changing = new boolean[0]; private List<Integer> voters = new ArrayList<>();

    @Override protected String id() { return "night"; }
    @Override protected String[] effects() { return new String[] {GameSounds.HOWL, GameSounds.CRICKETS, GameSounds.ROOSTER, GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chips = new GameChips();
        remembered(soundChip(chips));
    }
    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    private void start() { if (!openPhones()) return; screen = Screen.LOBBY; phoneLobby = true; redraw(); }
    private void startWithPhones() {
        String[] in = takeSeats(NightGame.MIN_PLAYERS, NightGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in == null) return;
        begin(in);
    }
    private void begin(String[] in) {
        names = in; who = new int[in.length]; for (int i = 0; i < who.length; i++) who[i] = phones.room.look(i);
        game = new NightGame(in.length, rnd); toRoles();
    }
    /** «العب من جديد»: the same people at once when every phone is still there, else the room opens again */
    private void again() {
        boolean all = onPhones(); if (all) for (int i = 0; i < phones.room.count(); i++) all &= phones.room.connected(i);
        if (all) { begin(phones.room.names().toArray(new String[0])); return; }
        closePhones(); game = null; screen = Screen.SETUP; start();
    }
    private void go(Screen to) { screen = to; phaseAt = System.currentTimeMillis(); sel = 0; count = 0; allAt = 0; second = -1; goBy = -1; }

    // ---------------------------------------------------------------- the words of the roles

    private String roleName(int r) { return r == NightGame.WOLF ? S.t("ذيب") : r == NightGame.GUARD ? S.t("حارس") : r == NightGame.TRACKER ? S.t("قصّاص الأثر") : S.t("من أهل القرية"); }
    private String roleWord(int p) {
        int r = game.role[p];
        return r == NightGame.WOLF ? NightGame.wolvesFor(game.players) == 1 ? S.p("أنت الذيب") : S.p("أنت ذيب") : r == NightGame.GUARD ? S.p("أنت الحارس") : r == NightGame.TRACKER ? S.p("أنت قصّاص الأثر") : S.p("أنت من أهل القرية");
    }
    /** the line under the role: what it does, and for wolves who is with them */
    private String roleNote(int p) {
        int r = game.role[p];
        if (r != NightGame.WOLF) return r == NightGame.GUARD ? S.p("كل ليلة تحمي واحد من الذيب") : r == NightGame.TRACKER ? S.p("كل ليلة تسأل عن واحد: ذيب ولا لا؟") : S.p("اعرف مين الذيب بالسوالف");
        StringBuilder b = new StringBuilder(); for (int i = 0; i < game.players; i++) if (i != p && game.role[i] == NightGame.WOLF) b.append(b.length() > 0 ? S.both(() -> S.sep()) : "").append(names[i]);
        return b.length() > 0 ? S.p("معك: %s", b.toString()) : S.p("كل ليلة تاخذ واحد من القرية");
    }
    /** the same line on the night's card, with what holds tonight */
    private String nightNote(int p) {
        int r = game.role[p];
        if (r == NightGame.WOLF && game.quiet()) return S.p("الليلة بس تجربة، ما تاخذ أحد");
        if (r == NightGame.GUARD && game.lastGuarded() >= 0) return game.lastGuarded() == p ? S.p("حميت نفسك أمس، احمِ غيرك") : S.p("حميت %s أمس، اختر واحد ثاني", names[game.lastGuarded()]);
        return r == NightGame.VILLAGER ? S.p("اختر اللي تشك فيه، تخمين بس") : roleNote(p);
    }
    /** why tonight's choice was not taken */
    private String refused(int p, int target) {
        if (game.role[p] == NightGame.GUARD) return S.p("نفس اختيارك أمس، غيّره");
        if (target == p) return game.role[p] == NightGame.WOLF ? S.p("ما تاخذ نفسك، غيّر اختيارك") : S.p("ما تسأل عن نفسك، غيّر اختيارك");
        return S.p("ذيب معك، غيّر اختيارك");
    }

    // ---------------------------------------------------------------- the phones' cards: one shape for everyone at every moment

    /** the box that is read only under a finger: `word` and one line, the closed box's `hint`, the button and what it says after */
    private void secret(int p, String word, String note, String hint, String button, String done, boolean free) {
        cards[p] = phones.room.card(p, GamePhoneRoom.HOLD, names[p], word, "", null, null, -1, "{\"s\":" + q(S.p("لا تبيّن!")) + ",\"n\":" + q(note) + ",\"h\":" + q(hint) + ",\"b\":" + q(button) + ",\"d\":" + q(done)
            + ",\"l\":" + q(S.p("ارفع إصبعك ويختفي")) + ",\"o\":" + (free ? 1 : 0) + ",\"gr\":\"night\"}");
    }
    private static String q(String s) { return GamePhoneRoom.esc(s); }
    /** who is out only watches: the same calm card until the end */
    private void out(int p, String head) { phoneSay(p, head, S.p("تابع التلفزيون"), "", null, null, p, GamePeople.CALM); }
    /** the night's card: everyone else who is living, with their faces, and yourself last as «أنا». The page draws it from `acts`, so no role shows in it */
    private void sendPick(int p) {
        List<Integer> a = new ArrayList<>(); for (int j = 0; j < game.players; j++) if (game.alive[j] && j != p) a.add(j); a.add(p);
        int[] acts = new int[a.size()]; for (int i = 0; i < acts.length; i++) acts[i] = a.get(i);
        String[] opts = names.clone(); opts[p] = S.p("أنا");
        cards[p] = phones.room.card(p, GamePhoneRoom.PICK, "", S.p("اختر واحد الليلة"), "", opts, acts, -1, "{" + faces(null) + ",\"b\":" + q(S.p("تم")) + ",\"h\":" + q(S.p("اضغط مطوّلًا لو نسيت دورك")) + ",\"my\":{\"t\":" + q(roleWord(p)) + ",\"n\":" + q(nightNote(p)) + "},\"gr\":\"night\"}");
        changing[p] = false; chosen[p] = false; game.change(p);
    }
    /** the pictures and the colours of the names on a card (`of` null: every player) */
    private String faces(List<Integer> of) {
        StringBuilder w = new StringBuilder(), k = new StringBuilder(); int n = of == null ? game.players : of.size();
        for (int i = 0; i < n; i++) { int s = of == null ? i : of.get(i); w.append(i > 0 ? "," : "").append(q(GamePeople.id(phones.room.look(s)))); k.append(i > 0 ? "," : "").append(phones.room.color(s)); }
        return "\"who\":[" + w + "],\"ks\":[" + k + "]";
    }
    /** the choice came in: the same card for everyone, what was chosen (or why it does not count) under the finger; it can be changed while the night lasts */
    private void answered(int p, int target) {
        boolean ok = game.choose(p, target); chosen[p] = true; picked[p] = target;
        secret(p, ok ? target == p ? S.p("اخترت نفسك") : S.p("اخترت %s", names[target]) : S.p("ما ينفع الليلة"), ok ? S.p("تقدر تغيّره قبل الصباح") : refused(p, target),
            S.p("اضغط مطوّلًا وشوف اختيارك"), S.p("أغيّر اختياري"), S.p("لحظة"), true);
    }

    private void toRoles() {
        go(Screen.ROLES); picked = new int[game.players]; cards = new int[game.players]; chosen = new boolean[game.players]; changing = new boolean[game.players];
        for (int i = 0; i < game.players; i++) secret(i, roleWord(i), roleNote(i), S.p("اضغط مطوّلًا وشوف دورك"), S.p("شفته"), S.p("تمام، ننتظر الباقين"), false);
        redraw();
    }
    private void toNight() {
        go(Screen.NIGHT); java.util.Arrays.fill(chosen, false);
        for (int i = 0; i < game.players; i++) if (game.alive[i]) sendPick(i); else out(i, S.p("طلعت من القرية"));
        effect(GameSounds.HOWL, .7f, 0); effect(GameSounds.CRICKETS, .35f, 2700);
        redraw();
    }
    private void toDay() {
        read(); game.endNight();
        if (game.phase == NightGame.Phase.END) { toEnd(); return; }
        go(Screen.DAY); effect(GameSounds.ROOSTER, .6f, 0);
        for (int i = 0; i < game.players; i++) {
            if (!game.alive[i]) { out(i, i == game.outLast ? S.p("أخذك الذيب") : S.p("طلعت من القرية")); continue; }
            boolean asked = game.role[i] == NightGame.TRACKER; int t = game.asked;
            secret(i, !asked ? S.p("مين الذيب؟") : t < 0 ? S.p("ما سألت عن أحد") : game.askedWolf ? S.p("%s ذيب", names[t]) : S.p("%s مو ذيب", names[t]), asked ? S.p("هذا جواب قصّاص الأثر") : S.p("اسمع الكل قبل ما تصوّت"),
                S.p("اضغط مطوّلًا وشوف خبر الصباح"), S.p("شفته"), S.p("تكلموا الحين"), false);
        }
        redraw();
    }
    private void toVote() {
        game.startVote(); go(Screen.VOTE);
        voters = new ArrayList<>(); for (int i = 0; i < game.players; i++) if (game.alive[i]) voters.add(i);
        String[] opts = new String[voters.size()]; for (int i = 0; i < opts.length; i++) opts[i] = names[voters.get(i)];
        for (int i = 0; i < game.players; i++) if (!game.alive[i]) out(i, S.p("طلعت من القرية")); else cards[i] = phones.room.card(i, GamePhoneRoom.VOTE, "", S.p("مين الذيب؟"), "", opts, null, voters.indexOf(i), "{" + faces(voters) + ",\"gr\":\"night\"}");
        redraw();
    }
    private void toVoted() {
        game.endVote();
        if (game.phase == NightGame.Phase.END) { toEnd(); return; }
        go(Screen.VOTED); effect(GameSounds.FLIP); redraw();
    }
    private void toEnd() { go(Screen.END); play(QuizSound.FANFARE); redraw(); }
    private void nextNight() { game.nextNight(); toNight(); }

    private String votedLine() { return game.voteOut < 0 ? S.t("ما اتفقتوا على أحد") : S.t("برا القرية: %s", names[game.voteOut]); }
    private String endLine() { return game.winner == NightGame.VILLAGE_WINS ? S.t("كسبت القرية") : game.winner == NightGame.WOLVES_WIN ? NightGame.wolvesFor(game.players) == 1 ? S.t("كسب الذيب") : S.t("كسبوا الذيابة") : S.t("خلصت اللعبة"); }
    /** after the vote and at the end the phones say what the TV says; the first phone that answers has the button that goes on */
    private void sendMoment() {
        int by = host(); if (by == goBy) return; goBy = by; boolean end = screen == Screen.END;
        for (int i = 0; i < game.players; i++) {
            boolean won = end && game.winner != 0 && (game.role[i] == NightGame.WOLF) == (game.winner == NightGame.WOLVES_WIN); int show = end || game.voteOut < 0 ? i : game.voteOut;
            phoneSay(i, S.both(() -> end ? endLine() : votedLine()), end ? roleWord(i) : game.voteOut < 0 ? S.p("القرية كلها باقية") : S.p("الدور: %s", S.both(() -> roleName(game.role[game.voteOut]))), "",
                i == by ? new String[] {end ? S.p("العب من جديد") : S.p("كمّل")} : null, i == by ? new int[] {GO} : null, show, won ? GamePeople.WON : GamePeople.CALM);
        }
        goCard = phones.room.stateId(by);
    }

    // ---------------------------------------------------------------- the clock

    @Override protected void onPauseChanged(boolean paused, long now) { if (paused) pausedAt = now; else if (pausedAt != 0) { phaseAt += now - pausedAt; if (allAt != 0) allAt += now - pausedAt; pausedAt = 0; } }
    @Override protected void onEndRound() { if (game != null) { game.finish(); toEnd(); } }

    /** how many of the living have answered; `all`: every living player whose phone is there has (a phone that left is not waited for). A refused choice counts as an answer on the TV, or the number would tell who has a role; the night only waits for the new one */
    private int answers() { int n = 0; for (int i = 0; i < game.players; i++) if (game.alive[i] && (showing() ? i < showIn : screen == Screen.NIGHT ? chosen[i] : phones.room.replied(i))) n++; return n; }
    private boolean all() { boolean any = false; for (int i = 0; i < game.players; i++) if (game.alive[i] && phones.room.connected(i)) { any = true; if (!(screen == Screen.NIGHT ? game.stands(i) : phones.room.replied(i))) return false; } return any; }
    private void recount() { int n = answers(); if (n == count) return; if (n > count && screen == Screen.VOTE) effect(GameSounds.TAP, .7f, 0); count = n; redraw(); }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() {
        if (!onPhones()) return;
        for (int p = 0; p < game.players; p++) {
            if (!game.alive[p]) continue;
            int a = phones.room.reply(p, cards[p]); if (a < 0) continue;
            if (changing[p]) sendPick(p); else { answered(p, a); changing[p] = true; }
        }
    }

    @Override protected void onTick(long now) {
        if (game == null || !onPhones()) return;
        long age = now - phaseAt;
        switch (screen) {
            case ROLES: if (all() || age >= ROLES_MS) toNight(); else recount(); break;
            case NIGHT:
                read();
                if (!all()) allAt = 0; else if (allAt == 0) allAt = now;   // a refused choice, or one that is being changed, is waited for
                if (age >= NIGHT_MS || allAt != 0 && age >= NIGHT_MIN_MS && now - allAt >= NIGHT_AFTER_MS) toDay(); else recount();
                break;
            case DAY: if (age >= TALK_MS) toVote(); else clock(TALK_MS - age); break;
            case VOTE: if (all() || age >= VOTE_MS) countVotes(); else recount(); break;
            case VOTED: if (age >= VOTED_MS) { nextNight(); return; }   // falls into the phones' button
            case END: sendMoment(); if (phones.room.reply(goBy, goCard) == GO) { if (screen == Screen.END) again(); else nextNight(); } break;
            default: break;
        }
    }
    private void countVotes() {
        for (int p : voters) { int a = phones.room.reply(p, cards[p]); if (a >= 0 && a < voters.size()) game.vote(p, voters.get(a)); else game.pass(p); }
        toVoted();
    }
    private void clock(long left) {
        int s = (int) ((left + 999) / 1000); if (s == second || clock == null) return;
        if (second >= 0 && s > 0 && s <= 5) play(QuizSound.TICK);
        second = s; clock.setText(talkLine(s));
    }
    private String talkLine(int s) { return S.t("تكلموا: مين الذيب؟ %s", "\u2066" + num(s / 60) + ":" + (s % 60 < 10 ? num(0) : "") + num(s % 60) + "\u2069"); }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) {
            if (back) { finish(); return; }
            int v = keyButtons(sel, 3, ok, dx);
            if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
            if (v == -1) again(); else if (v == -2) { closePhones(); game = null; screen = Screen.SETUP; redraw(); } else finish();
            return;
        }
        if (back) { openPause(); return; }
        if (!ok) return;
        switch (screen) {
            case ROLES: toNight(); break;
            case NIGHT: toDay(); break;
            case DAY: toVote(); break;
            case VOTE: countVotes(); break;
            default: nextNight(); break;
        }
    }

    // ---------------------------------------------------------------- the TV

    /** the village behind everything, the title at the start, a line under it, and (when there is one) the gold pill at the end side */
    private void head(boolean day, String title, String sub, String pill) {
        boolean full = scene.on(); onGround(day ? GameLook.VILLAGE_DAY : GameLook.VILLAGE_NIGHT);
        if (full) scene.place(day ? "morning" : "night");
        int words = day && full ? GameLook.WORD : GameLook.WHITE; float pw = pill == null ? 0 : Math.min(720, measure(pill, 50) + 84), w = 1740 - (pw > 0 ? pw + 40 : 0);
        TextView t = text(title, fitSize(title, 124, w, 190, 1), words, true); t.setSingleLine(true); t.setGravity(android.view.Gravity.CENTER_VERTICAL); root.addView(t, at(w, 200, 90, 72));
        TextView s = text(sub, fitLine(sub, 46, w), day ? words : GameLook.MOON, false); s.setSingleLine(true); root.addView(s, at(w, 76, 94, 264));
        if (pill != null) { clock = centered(pill, fitLine(pill, 50, pw - 60), GameLook.WORD, true); clock.setSingleLine(true); clock.setPadding(0, 0, 0, px(10)); clock.setBackground(round(GameLook.GOLD, 26)); root.addView(clock, atEnd(pw, 100, 90, 112)); }
        if (day && full) root.addView(rect(GameLook.soft(GameLook.WORD, 0x8C)), at(-1, 114, 0, 966));   // the line of keys on the bright sand
    }
    /** everyone in one row, the first at the start edge: the ones who are out dim with their name struck through. `turn`: whose plates are saffron; `sub`: a line under the name (the roles at the end) */
    private void village(boolean[] turn, String[] sub) {
        int n = game.players; boolean full = scene.on();
        float step = Math.min(300, 1800f / n), man = Math.min(230, step - 14), pw = Math.min(280, step - 8);
        for (int i = 0; i < n; i++) {
            boolean in = game.alive[i] || sub != null, on = turn != null && turn[i]; float x, y, w = pw, h = sub != null ? 104 : 76;
            if (full) {
                x = 960 + ((n - 1) / 2f - i) * step; y = 950 - h;
                View m = scene.man(who[i], game.alive[i] ? GamePeople.CALM : GamePeople.LOST, x - man / 2, y + (in ? 14 : 0) - man * 1.11f, man, game.alive[i] ? GameScene.BOB : GameScene.STILL); if (m != null && !in) m.setAlpha(.45f);
            } else { int cols = n > 5 ? (n + 1) / 2 : n, c = i % cols, r = i / cols, here = Math.min(cols, n - r * cols); w = Math.min(420, 1740f / cols - 24); h = 150; x = 960 + ((here - 1) / 2f - c) * (w + 24); y = (n > cols ? 500 : 590) + r * 180; }
            View p = badge(names[i], sub == null ? null : sub[i], on, !in, w, h); if (!in) p.setAlpha(.6f);
            root.addView(p, scene.box(w, h, x - w / 2, y));
        }
    }
    /** a name (and a role under it) on a raised plate, or on a flat one in the simple look: the name stands whole on its line, smaller when it is long; struck through for who is out */
    private View badge(String name, String sub, boolean on, boolean struck, float w, float h) {
        boolean full = scene.on(); int words = on || full ? GameLook.WORD : GameLook.WHITE; float size = full ? 44 : 56; while (size > 18 && measure(name, size) > w - 18) size--;
        FrameLayout f = new FrameLayout(this); f.setBackground(full ? raised(on ? GameLook.GOLD : GameLook.CARD, 20, 6) : round(on ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x26), 32));
        TextView n = centered(name, size, words, true); n.setSingleLine(true); if (struck) n.setPaintFlags(n.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        float low = sub == null ? full ? 12 : 8 : h * .38f; FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, -1); np.bottomMargin = px(low); np.topMargin = -px(8); f.addView(n, np);
        if (sub != null) { TextView s = centered(sub, fitLine(sub, full ? 28 : 40, w - 14), words, false); s.setSingleLine(true); FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, px(h * .4f), android.view.Gravity.BOTTOM); sp.bottomMargin = px(full ? 9 : 8); f.addView(s, sp); }
        f.setContentDescription(sub == null ? name : name + ": " + sub);
        return f;
    }
    private String wolves() { int w = NightGame.wolvesFor(game.players); return w == 1 ? S.t("بينكم ذيب واحد") : w == 2 ? S.t("بينكم ذيبين") : S.t("بينكم ثلاث ذيابة"); }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private int showIn;
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        NightGame g = game; Screen on = screen; String[] n = names; int[] w = who; long at = phaseAt, pa = pausedAt; int k = sel, sec = second, b = s.beat; TextView c = clock;
        try {
            names = showNames(5); int[][] own = GamePeople.cast(null, 5, 1); who = new int[5]; for (int i = 0; i < 5; i++) who[i] = own[i][0]; sel = 0; pausedAt = 0; phaseAt = System.currentTimeMillis() - 9000;
            for (int seed = 0; seed < 400; seed++) { game = new NightGame(5, new Random(seed)); if (game.role[0] == NightGame.GUARD && game.role[1] == NightGame.WOLF) break; }   // you are the guard, the second one is the wolf
            showIn = s.step == 0 ? b * 2 : s.step == 1 ? b == 2 || b == 5 ? 3 : 0 : 5; boolean day = s.step == 2 || b >= 3;
            if (s.step > 0) { game.choose(0, 2); game.choose(1, 2); if (day) { game.endNight(); game.startVote(); } }   // the guard saves the one the wolf wants
            if (s.step == 2) { for (int i = 0; i < 5; i++) if (i != 1) game.vote(i, 1); game.endVote(); }
            screen = s.step == 0 ? Screen.ROLES : s.step == 1 ? day ? Screen.VOTE : Screen.NIGHT : b == 0 ? Screen.VOTED : Screen.END; draw();
        } finally { game = g; screen = on; names = n; who = w; phaseAt = at; pausedAt = pa; sel = k; second = sec; clock = c; }
    }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        clock = null; second = -1;
        switch (screen) {
            case SETUP: setup(chips, S.t("ابدأ")); break;
            case LOBBY: drawPhoneLobby(NightGame.MIN_PLAYERS, NightGame.MAX_PLAYERS); break;
            case ROLES:
                head(false, S.t("شوفوا أدواركم في جوالاتكم"), wolves(), S.t("شافوا %s من %s", num(answers()), num(game.players))); village(null, null);
                hints(S.t("اختيار"), S.t("ابدأ الليل"), S.t("رجوع"), S.t("إيقاف مؤقت"));
                break;
            case NIGHT:   // how many, never who: nothing here may tell a quick role from a slow one
                head(false, S.t("القرية نايمة"), S.t("كلكم اختاروا من جوالاتكم، حتى اللي ما عنده دور"), S.t("اختاروا %s من %s", num(answers()), num(game.aliveCount()))); village(null, null);
                hints(S.t("اختيار"), S.t("طلع الصباح"), S.t("رجوع"), S.t("إيقاف مؤقت"));
                break;
            case DAY:
                head(true, S.t("طلع الصباح"), game.outLast >= 0 ? S.t("الذيب أخذ %s الليلة", names[game.outLast]) : game.night == 1 && NightGame.quietFirst(game.players) ? S.t("أول ليلة هادية، ما راح أحد") : S.t("ما أخذ الذيب أحد الليلة"), talkLine((int) ((TALK_MS - Math.min(TALK_MS, (pausedAt != 0 ? pausedAt : System.currentTimeMillis()) - phaseAt) + 999) / 1000)));
                village(null, null);
                hints(S.t("اختيار"), S.t("نصوّت"), S.t("رجوع"), S.t("إيقاف مؤقت"));
                break;
            case VOTE: {
                head(true, S.t("مين الذيب؟"), S.t("صوّتوا من جوالاتكم"), S.t("صوّت %s من %s", num(answers()), num(game.aliveCount())));
                boolean[] on = new boolean[game.players]; for (int i = 0; i < on.length; i++) on[i] = game.alive[i] && (showing() ? i < showIn : phones != null && phones.room.replied(i)); village(on, null);
                hints(S.t("اختيار"), S.t("عدّوا الأصوات"), S.t("رجوع"), S.t("إيقاف مؤقت"));
                break;
            }
            case VOTED:
                head(true, votedLine(), game.voteOut < 0 ? S.t("القرية كلها باقية") : S.t("الدور: %s", roleName(game.role[game.voteOut])), null); village(null, null);
                hints(S.t("اختيار"), S.t("الليل"), S.t("رجوع"), S.t("إيقاف مؤقت"));
                break;
            default: {
                head(game.winner != NightGame.WOLVES_WIN, endLine(), S.t("وهذي أدواركم"), null);
                if (confetti && game.winner != 0) root.addView(new QuizActivity.ConfettiView(this), scene.on() ? 1 : 0, new FrameLayout.LayoutParams(-1, -1));   // over the place, behind everything else (R-1433)
                String[] role = new String[game.players]; boolean[] wolf = new boolean[game.players]; for (int i = 0; i < role.length; i++) { role[i] = roleName(game.role[i]); wolf[i] = game.role[i] == NightGame.WOLF; }
                village(wolf, role);
                String[] l = endLabels(); for (int i = 0; i < l.length; i++) root.addView(pill(l[i], fitLine(l[i], 42, 320), sel == i, i == 0), at(380, 108, 90 + i * 396, 344));
                hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
            }
        }
    }
}
