package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import sa.urtv.screensaver.games.author.AuthorGame;
import sa.urtv.screensaver.games.liar.LiarGame;
import sa.urtv.screensaver.games.liar.LiarPair;

/**
 * «واحد يكذب» (docs/GAMES-NEW.md): three players tell a short story on one topic, one of the three is made up; everyone votes on the liar. 2 to 10 people, with phones (the secret on each
 * teller's own phone, a vote on every phone) or one remote (the remote goes round for the secret, the room points and the host marks it). The switch between the two keeps the points and the
 * round. The rules are LiarGame (no Android); the topics are the bundled bank assets/games/liar.gb. Two people have their own form (`two`, the rules are LiarPair): one tells three
 * stories, one of them made up, the other finds it. Their number decides it, nothing is asked.
 */
public class LiarActivity extends PartyActivity {
    private enum Screen { SETUP, LOBBY, DEAL, TELL, VOTE, REVEAL, BOARD, END }
    static final long VOTE_MS = 45_000, REVEAL_MS = 9_000, BOARD_MS = 6_000, DEAL_MS = 30_000;
    private Screen screen = Screen.SETUP;
    private List<AuthorGame.Prompt> bank; private LiarGame game; private LiarPair two; private long tellMs; private int dealt, seen; private boolean rang;

    @Override protected String id() { return "liar"; }
    @Override protected String namesKind() { return "players"; }
    @Override protected int namesCount() { return LiarPair.PLAYERS + chips.picked("people"); }
    @Override protected String[] phoneHidden() { return new String[] {"people"}; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bank = AuthorGame.parse(GameBundles.load(this, "liar"));
        String[] ps = new String[LiarGame.MAX_PLAYERS - LiarPair.PLAYERS + 1]; for (int i = 0; i < ps.length; i++) ps[i] = num(LiarPair.PLAYERS + i);
        chips = new GameChips().add("people", S.t("اللاعبين"), ps, 2).add("rounds", S.t("الجولات"), nums(LiarGame.ROUNDS), 1).add("time", S.t("وقت الحكاية"), seconds(LiarGame.TELL_SECONDS), 1).add("kids", S.t("للأطفال"), onOff(), 0);
        for (String kv : GamePrefs.chips(this, id()).split(";")) if (kv.matches("players=[0-7]")) chips.get("people").picked = kv.charAt(8) - '0' + 1;   // the row began with 3 until 4.5: whoever picked 6 still has 6
        modeChip(chips, 1);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    private void keep() { if (game != null || two != null) { List<String> r = new ArrayList<>(two != null ? two.asked() : game.asked()); Collections.reverse(r); GamePrefs.remember(this, id(), r); } }
    private void go(Screen s) { screen = s; mark(); redraw(); }

    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    private void start() {
        keep(); game = null; two = null;
        if (bank == null) { closePhones(); toast(S.t("قريبًا")); go(Screen.SETUP); return; }
        if (remoteOn(chips)) { startRemote(); return; }
        String[] same = samePeople(); if (same != null) { withPhones(same); return; }   // «العب من جديد»
        closePhones(); if (!openPhones()) { go(Screen.SETUP); return; }
        phoneLobby = true; go(Screen.LOBBY);
    }
    private void startWithPhones() {
        String[] in = takeSeats(LiarPair.PLAYERS, LiarGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in != null) withPhones(in);
    }
    private void withPhones(String[] in) { names = in; who = cast(in.length, true); begin(); }
    /** one remote: the players have the names people wrote, or their numbers; the remote goes round for the secret, the room votes by pointing */
    private void startRemote() { closePhones(); int n = namesCount(); names = playerNames(n); people(n); begin(); }
    private void people(int n) { who = GamePeople.cast(chosenFaces("players"), n, 1); }
    private void begin() {
        score = new GameScore(names.length); tellMs = LiarGame.TELL_SECONDS[chips.picked("time")] * 1000L; int rounds = LiarGame.ROUNDS[chips.picked("rounds")]; boolean pair = names.length == LiarPair.PLAYERS;
        List<AuthorGame.Prompt> picks = AuthorGame.pick(bank, pair ? bank.size() : rounds, chips.picked("kids") == 1, new HashSet<>(GamePrefs.recent(this, id())), rnd);
        if (pair) { two = new LiarPair(rounds, picks); twoPick(); return; }
        game = new LiarGame(names.length, picks, rnd); deal();
    }

    // ---- the switch: the same people, points and round; the secret is given again the new way
    @Override protected int[] goesOnWith(boolean toPhones) { return two != null ? new int[] {LiarPair.PLAYERS, LiarPair.PLAYERS} : game == null ? null : new int[] {game.players, game.players}; }
    @Override protected String placeFor(int i) { return i < names.length ? names[i] : null; }
    @Override protected void onSwitched(String[] seats) {
        if (seats != null) { names = seats; who = cast(seats.length, true); }
        if (two != null) { sel = 0; if (screen == Screen.DEAL) twoPick(); else if (screen == Screen.TELL) twoTellCards(); else if (screen == Screen.VOTE) { mark(); twoGuessCards(); } else if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); return; }
        if (screen == Screen.DEAL) deal(); else if (screen == Screen.TELL) tellCards(); else if (screen == Screen.VOTE) { sel = 0; voteCards(); } else if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون"));
    }

    // ---- a round
    /** the three get their secret alone: a card on their own phone, or the remote in their hand while the others cover their eyes */
    private void deal() {
        if (game.phase == LiarGame.Phase.END) { over(); return; }
        dealt = seen = 0; go(Screen.DEAL); if (!onPhones()) { dealNext(); return; }
        String topic = S.p("الموضوع: %s", game.topic().text(en)), three = S.both(() -> tellers());
        for (int i = 0; i < game.players; i++) {
            if (!game.isTeller(i)) phones.room.hold(i, S.p("%s يحكون، استعدوا للأسئلة", three));
            else phones.room.card(i, GamePhoneRoom.SECRET, names[i], game.liarIs(i) ? S.p("اكذب: ألّف قصة") : S.p("احكِ قصة حقيقية"), topic, null, null, -1);
        }
    }
    private void dealNext() {
        if (game == null || game.phase != LiarGame.Phase.DEAL || onPhones()) return;
        int[] t = game.tellers(); if (dealt >= t.length) { tell(); return; }
        final LiarGame g = game; final int p = t[dealt];
        handOver(names[p], game.liarIs(p) ? S.t("اكذب: ألّف قصة") : S.t("احكِ قصة حقيقية"), S.t("الموضوع: %s", game.topic().text(en)), () -> { if (g != game) return; dealt++; dealNext(); });
    }
    private String tellers() { List<Integer> v = new ArrayList<>(); for (int t : game.tellers()) v.add(t); return join(v); }
    private void tell() { rang = false; game.startTelling(); tellCards(); go(Screen.TELL); }
    private void tellCards() { if (onPhones()) for (int i = 0; i < game.players; i++) phones.room.hold(i, game.isTeller(i) ? S.p("احكِ قصتك، وجاوب على الأسئلة") : S.p("اسألوهم: مين يكذب؟")); }
    private void vote() { game.endTelling(); seen = 0; voteCards(); go(Screen.VOTE); }
    /** every phone gets the same card, the liar's too, so no phone says whose it is; nobody can name themselves */
    private void voteCards() {
        if (!onPhones()) return;
        int[] t = game.tellers(); String[] opts = new String[3]; for (int i = 0; i < 3; i++) opts[i] = names[t[i]];
        for (int i = 0; i < game.players; i++) { int k = 0; int[] acts = new int[game.isTeller(i) ? 2 : 3]; for (int j = 0; j < 3; j++) if (t[j] != i) acts[k++] = j; phones.room.card(i, GamePhoneRoom.PICK, "", S.p("مين يكذب؟"), "", opts, acts, -1); }
    }
    private void reveal() {
        read(); game.reveal(); int l = game.liar(); for (int i = 0; i < game.players; i++) { score.points[i] = game.score[i]; score.last[i] = game.gained[i]; }
        turned(); if (game.caught) play(QuizSound.CHIME);
        if (onPhones()) for (int i = 0; i < game.players; i++) { int got = game.gained[i]; phoneSay(i, S.p("الكذّاب: %s", names[l]), S.both(() -> pointsWord(got)), "", null, null, l, game.caught ? GamePeople.LOST : GamePeople.WINK); }
        go(Screen.REVEAL);
    }
    private void onward() { if (screen == Screen.REVEAL) { go(Screen.BOARD); return; } game.next(); deal(); }
    private void over() { keep(); play(QuizSound.FANFARE); if (onPhones()) phones.room.waitAll(S.p("شوفوا التلفزيون")); go(Screen.END); }
    @Override protected void onEndRound() { if (two != null) { two.finish(); over(); } else if (game != null) { game.finish(); over(); } }

    /** what the phones have sent so far: also read once more before an answer is shown, or what came in the last moment would be lost (R-1607) */
    private void read() { if (onPhones()) for (int p = 0; p < game.players; p++) { int a = phones.room.reply(p); if (a >= 0 && a < 3) game.vote(p, game.tellers()[a]); } }

    // ---- two people: one tells three stories, one of them made up; the other asks and says which. Then they change places.
    private static final String[] NTH = {S.n("الأولى"), S.n("الثانية"), S.n("الثالثة")}, MADE_UP = {S.n("الخيال: القصة الأولى"), S.n("الخيال: القصة الثانية"), S.n("الخيال: القصة الثالثة")};
    /** the one who tells gets three topics and chooses alone which one they make up: on their phone, or with the remote while the other covers their eyes */
    private void twoPick() {
        if (two.phase == LiarPair.Phase.END) { over(); return; }
        twoAsk(); go(Screen.DEAL); if (onPhones()) return;
        final LiarPair g = two; handOver(names[two.teller()], null, null, () -> { if (g == two) mark(); });
    }
    private void twoAsk() {
        if (!onPhones()) return;
        String[] opts = new String[LiarPair.STORIES + 1]; for (int i = 0; i < LiarPair.STORIES; i++) opts[i] = twoTopic(i); opts[LiarPair.STORIES] = S.p("مواضيع ثانية");
        phones.room.card(two.teller(), GamePhoneRoom.PICK, "", S.p("أي قصة بتألّفها؟"), S.p("الباقي قصص صارت لك"), opts, new int[] {0, 1, 2, 3}, -1); phones.room.lit(two.teller());
        phones.room.hold(two.other(), S.p("القصص عند %s، استعد للأسئلة", names[two.teller()]));
    }
    private String twoTopic(int i) { AuthorGame.Prompt t = two.topic(i); return S.both(() -> t.text(S.en())); }
    /** story `i` is the one they make up; the last choice asks for three other topics */
    private void twoChose(int i) {
        if (i == LiarPair.STORIES) { two.others(); sel = 0; twoAsk(); redraw(); return; }
        if (!two.invent(i)) return; rang = false; twoTellCards(); turned(); go(Screen.TELL);
    }
    private void twoTellCards() { if (onPhones()) { phones.room.hold(two.teller(), S.p("احكِ قصصك الثلاث، وجاوب على الأسئلة")); phones.room.hold(two.other(), S.p("اسمع واسأل: أي قصة خيال؟")); } }
    private void twoGuess() { two.endTelling(); twoGuessCards(); go(Screen.VOTE); }
    private void twoGuessCards() {
        if (!onPhones()) return;
        String[] opts = new String[LiarPair.STORIES]; for (int i = 0; i < opts.length; i++) { int k = i; opts[i] = S.both(() -> S.tv(NTH[k]) + ": " + two.topic(k).text(S.en())); }
        phones.room.card(two.other(), GamePhoneRoom.PICK, "", S.p("أي قصة خيال؟"), "", opts, new int[] {0, 1, 2}, -1); phones.room.lit(two.other()); phones.room.hold(two.teller(), S.p("شوفوا التلفزيون"));
    }
    private void twoReveal() {
        if (onPhones()) two.guess(two.other(), phones.room.reply(two.other())); two.reveal(); turned(); if (two.found()) play(QuizSound.CHIME);
        for (int i = 0; i < LiarPair.PLAYERS; i++) { score.points[i] = two.score[i]; score.last[i] = two.gained[i]; }
        if (onPhones()) for (int i = 0; i < LiarPair.PLAYERS; i++) { int got = two.gained[i]; phoneSay(i, S.both(() -> S.tv(MADE_UP[two.invented()])), S.both(() -> pointsWord(got)), "", null, null, two.winner(), two.found() ? GamePeople.WON : GamePeople.WINK); }
        go(Screen.REVEAL);
    }
    private void twoNext() { two.next(); twoPick(); }
    /** nothing goes on before the one who tells has chosen, and that is on their phone alone: while it is silent the round counts as one with no phone (GameActivity.anyPhone) */
    @Override protected int[] phonesHere() { int[] in = super.phonesHere(); if (in != null && two != null && screen == Screen.DEAL && !phones.room.connected(two.teller())) in[1] = 0; return in; }
    private void twoTick() {
        if (screen == Screen.END || screen == Screen.SETUP || screen == Screen.LOBBY) return;
        if (onPhones() && (away(0) || away(1))) { two.finish(); over(); return; }   // one alone cannot go on
        long age = age();
        if (screen == Screen.TELL) {
            if (bar != null) bar.set(Math.max(0, tellMs - age));
            if (tellMs > 0 && age >= tellMs) { if (onPhones()) twoGuess(); else guideOver(); }
            return;
        }
        if (!onPhones()) return;
        if (screen == Screen.DEAL) { int a = phones.room.reply(two.teller()); if (a >= 0) twoChose(a); }
        else if (screen == Screen.VOTE) { if (bar != null) bar.set(Math.max(0, VOTE_MS - age)); if (phones.room.replied(two.other()) || age >= VOTE_MS) twoReveal(); }
        else if (screen == Screen.REVEAL && age >= REVEAL_MS) twoNext();
    }
    private void twoKey(boolean ok, int dx, int dy) {
        boolean choose = !onPhones() && (screen == Screen.DEAL || screen == Screen.VOTE);
        if (choose && !ok) {
            int to = screen == Screen.DEAL && dy > 0 ? LiarPair.STORIES : dy < 0 && sel == LiarPair.STORIES ? 1 : dx != 0 && sel < LiarPair.STORIES ? Math.max(0, Math.min(LiarPair.STORIES - 1, sel + dx)) : sel; if (to != sel) { sel = to; redraw(); }
            return;
        }
        if (!ok) return;
        switch (screen) {
            case DEAL: twoChose(onPhones() ? LiarPair.STORIES : sel); break;   // with phones the choice is on the phone: OK is «مواضيع ثانية»
            case TELL: twoGuess(); break;
            case VOTE: if (!onPhones()) two.guess(two.other(), sel); twoReveal(); break;
            default: twoNext();
        }
    }
    private void drawTwo() {
        gameGround(); int t = two.teller(), o = two.other(); boolean ph = onPhones(), deal = screen == Screen.DEAL, choose = !ph && (deal || screen == Screen.VOTE), shown = screen == Screen.REVEAL; int gold = shown ? two.invented() : choose ? sel : -1;
        head(shown ? S.tv(MADE_UP[two.invented()]) : screen == Screen.VOTE ? S.t("أي قصة خيال؟") : deal && !ph ? S.t("أي قصة بتألّفها؟") : S.t("ثلاث قصص، ووحدة منها خيال"), deal && !ph ? S.t("لك وحدك") : S.t("الجولة %s من %s", num(two.index + 1), num(two.total)));
        for (int i = 0; i < LiarPair.STORIES; i++) {
            float x = 96 + i * 588, w = 552; String s = two.topic(i).text(en); TextView c = card(s, 72, i == gold ? GameLook.GOLD : GameLook.CARD, w, 258, 3); c.setPadding(px(40), px(38), px(40), px(16)); if (choose && i == gold) { c.setBackground(rimmed(round(GameLook.GOLD, 24), true)); c.setPadding(px(53), px(51), px(53), px(29)); root.addView(c, at(w + 26, 326, x - 13, 249)); } else root.addView(c, at(w, 300, x, 262));
            TextView n = centered(S.tv(NTH[i]), fitLine(S.tv(NTH[i]), 44, 250), GameLook.WORD, true); n.setBackground(round(i == gold ? GameLook.WHITE : GameLook.LAMP, 22)); n.setSingleLine(true); root.addView(n, at(290, 72, x + 131, 228));
        }
        if (deal && !ph) {
            String other = S.t("مواضيع ثانية"); root.addView(pill(other, fitLine(other, 48, 460), sel == LiarPair.STORIES, false), scene.box(560, 116, 680, 660)); line2(S.t("الباقي قصص صارت لك"), 96, 1728, 800);
            hints("◀ ▶ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
        }
        if (shown) {
            int win = two.winner(); speaks(two.found() ? S.t("انكشفت! نقطتين لـ") : S.t("ما انكشفت! نقطة لـ"), names[win], who[win][0], GamePeople.WON, playerColour(win), 1920 - 96 - 850, 672, 850, 226);
            if (!two.last()) line2(S.t("الدور الجاي: %s", names[o]), 984, 840, 735);
            hints(S.t("اختيار"), two.last() ? S.t("النتيجة النهائية") : S.t("الجولة الجاية"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
        }
        boolean guess = screen == Screen.VOTE; int p = guess ? o : t;
        if (!deal) time(96, 1728, 608, guess ? ph ? VOTE_MS : 0 : tellMs);
        speaks(deal ? S.t("السر في الجوال عند") : guess ? S.t("التخمين عند") : S.t("الحكي عند"), names[p], who[p][0], guess ? GamePeople.THINK : GamePeople.CALM, playerColour(p), 1920 - 96 - 850, 672, 850, 226);
        scene.man(who[1 - p][0], guess ? GamePeople.CALM : GamePeople.THINK, 130, 640, 250, GameScene.BOB); if (!guess) { String s = S.t("التخمين عند %s", names[o]); root.addView(centered(s, fitLine(s, 50, 440), GameLook.WHITE, true), scene.box(440, 90, 400, 740)); }
        if (choose) hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("اكشف الجواب"), S.t("رجوع"), S.t("إيقاف مؤقت"));
        else hints(S.t("اختيار"), deal ? S.t("مواضيع ثانية") : guess ? S.t("اكشف الجواب") : S.t("خلصت القصص"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
    private void line2(String s, float x, float w, float y) { root.addView(centered(s, fitLine(s, 58, w), GameLook.WHITE, true), at(w, 100, x, y)); }

    /** with one remote the time is a guide: one soft tone when it is over */
    private void guideOver() { if (!rang) { rang = true; play(QuizSound.LOW); } }
    @Override protected void onTick(long now) {
        if (two != null) { twoTick(); return; }
        if (game == null) return; long age = age();
        if (screen == Screen.TELL) {   // the phones go on by themselves; with one remote the time is a guide: one soft tone, the host moves on
            if (bar != null) bar.set(Math.max(0, tellMs - age));
            if (tellMs > 0 && age >= tellMs) { if (onPhones()) vote(); else guideOver(); }
            return;
        }
        if (!onPhones()) return;
        if (screen == Screen.DEAL) { boolean all = true; int n = 0; for (int t : game.tellers()) { all &= phones.room.replied(t) || away(t); if (phones.room.replied(t)) n++; } if (all || age >= DEAL_MS) tell(); else if (n != seen) { came(); seen = n; redraw(); } }
        else if (screen == Screen.VOTE) {
            boolean all = true; read(); for (int p = 0; p < game.players; p++) all &= game.voteOf(p) >= 0 || away(p);
            if (all || age >= VOTE_MS) reveal(); else if (game.votes() != seen) { came(); seen = game.votes(); redraw(); }
        } else if (screen == Screen.REVEAL && age >= REVEAL_MS || screen == Screen.BOARD && age >= BOARD_MS) onward();
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) { if (back) { closePhones(); go(Screen.SETUP); } else if (ok) startWithPhones(); return; }
        if (screen == Screen.END) { keyEnd(back, ok, dx, this::start, () -> { game = null; two = null; go(Screen.SETUP); }); return; }
        if (back) { openPause(); return; }
        if (two != null) { twoKey(ok, dx, dy); return; }
        if (screen == Screen.VOTE && !onPhones()) {   // the room points on three; the host marks who has the most fingers, or «ما اتفقنا»
            if (ok) { game.room(sel < 3 ? game.tellers()[sel] : -1); reveal(); return; }
            int to = dy > 0 ? 3 : dy < 0 && sel == 3 ? 1 : dx != 0 && sel < 3 ? Math.max(0, Math.min(2, sel + dx)) : sel; if (to != sel) { sel = to; redraw(); }
            return;
        }
        if (!ok) return;
        switch (screen) { case DEAL: if (onPhones()) tell(); else dealNext(); break; case TELL: vote(); break; case VOTE: reveal(); break; default: onward(); }
    }

    // ---- the screens
    private String round() { return S.t("الجولة %s من %s", num(game.index + 1), num(game.total)); }
    /** the topic on its card and the three who tell */
    private void three(String line, char face, Who lit) {
        gameGround(); head(line, round()); String t = game.topic().text(en);
        root.addView(card(t, 76, GameLook.CARD, 1728, 210, 2), at(1728, 210, 96, 196));
        people(game.tellers(), 210, 1500, 790, 300, face, lit, null, null);
    }
    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private int showIn; private boolean byPhones() { return showing() || onPhones(); }
    @Override protected int[][] howtoRemote() { return new int[][] {{3600}, {1900, 900, 900, 1500}, {2600, 2600}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        LiarGame g = game; LiarPair pair = two; Screen on = screen; long ms = tellMs; boolean ph = s.way.equals(HowToScript.PHONES); int b = s.beat; Runnable back = aside(s.step == 1 ? 12_000 : 0, 4);
        try {
            two = null; tellMs = 60_000; List<AuthorGame.Prompt> q = new ArrayList<>(); for (int i = 0; i < 3; i++) q.add(new AuthorGame.Prompt("show", S.tv("أغرب شي أكلته"), "", true));
            for (int seed = 0; seed < 400; seed++) { game = new LiarGame(4, q, new java.util.Random(seed)); int[] t = game.tellers(); if (t[0] == 0 && t[1] == 1 && t[2] == 2 && game.liarIs(1)) break; }   // the first three tell, the second one lies
            showIn = s.step == 0 && b == 1 ? 1 : 0; screen = s.step == 0 ? Screen.DEAL : s.step == 1 ? b == 0 ? Screen.TELL : Screen.VOTE : b == 0 ? Screen.REVEAL : Screen.BOARD;
            if (s.step > 0) { game.startTelling(); if (screen != Screen.TELL) game.endTelling(); }
            if (ph) { if (s.step == 2 || s.step == 1 && b == 3) { game.vote(0, 1); game.vote(3, 1); } if (s.step == 2) game.vote(2, 0); } else { sel = s.step == 1 && b >= 2 ? 1 : 0; if (s.step == 2) { sel = 0; game.room(1); } v.remote(s.step == 1 && b == 2 ? HowToScene.NEXT : s.step == 1 && b == 3 ? HowToScene.OK : HowToScene.NONE); }
            if (s.step == 2) { game.reveal(); for (int i = 0; i < 4; i++) score.add(i, game.gained[i]); }
            draw();
        } finally { game = g; two = pair; screen = on; tellMs = ms; back.run(); }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (s.step == 1 && s.beat == 0) showBar(60_000, ms); }

    // ---------------------------------------------------------------- the screens

    @Override protected void draw() {
        bar = null; if (two != null && inPlay()) { drawTwo(); return; }
        switch (screen) {
            case SETUP: setup(chips, chips.picked("phones") == 1 ? S.t("افتح الغرفة") : S.t("ابدأ")); return;
            case LOBBY: drawPhoneLobby(LiarPair.PLAYERS, LiarGame.MAX_PLAYERS); return;
            case DEAL:
                three(byPhones() ? S.t("شوفوا سركم في جوالاتكم") : S.t("واحد من الثلاثة يكذب"), GamePeople.CALM, p -> showing() ? p < showIn : onPhones() && phones.room.replied(p));
                hints(S.t("اختيار"), S.t("ابدأوا الحكي"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case TELL:
                three(S.t("احكوا قصصكم، والباقي يسألون"), GamePeople.CALM, p -> true); time(96, 1728, 424, tellMs);
                hints(S.t("اختيار"), S.t("نصوّت"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            case VOTE: voting(); return;
            case REVEAL: {
                gameGround(); int l = game.liar(); List<Integer> got = new ArrayList<>(); for (int p = 0; p < game.players; p++) if (p != l && game.voteOf(p) == l) got.add(p);
                String sub = !byPhones() && got.size() > 0 ? S.t("كشفتوا الكذّاب! نقطة للباقين") : got.isEmpty() ? S.t("ما أحد كشف الكذّاب. نقطتين لـ %s", names[l]) : game.caught ? S.t("كشف الكذّاب: %s", join(got)) : S.t("كشف الكذّاب: %s. ونقطتين لـ %s", join(got), names[l]);
                moment(S.t("الكذّاب"), names[l], sub, who[l][0], game.caught ? GamePeople.LOST : GamePeople.WINK, names[l]);
                hints(S.t("اختيار"), S.t("الترتيب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            }
            case BOARD: points(S.t("الترتيب"), round()); hints(S.t("اختيار"), game.index + 1 >= game.total ? S.t("النتيجة النهائية") : S.t("الجولة الجاية"), S.t("رجوع"), S.t("إيقاف مؤقت")); return;
            default: finale(score, names, who, null, sel);
        }
    }
    private void voting() {
        gameGround(); boolean ph = byPhones(); head(S.t("مين يكذب؟"), ph ? S.t("صوّت %s من %s", num(game.votes()), num(game.players)) : S.t("أشّروا كلكم على ثلاثة"));
        people(game.tellers(), 210, 1500, ph ? 590 : 640, ph ? 330 : 380, GamePeople.THINK, p -> !ph && sel < 3 && game.tellers()[sel] == p, null, null);
        if (ph) { row(p -> game.voteOf(p) >= 0); hints(S.t("اختيار"), S.t("اكشف الكذّاب"), S.t("رجوع"), S.t("إيقاف مؤقت")); return; }
        String none = S.t("ما اتفقنا"); root.addView(pill(none, fitLine(none, 48, 460), sel == 3, false), scene.box(560, 116, 680, 804));
        hints("◀ ▶ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("اللي عليه أكثر الأصابع"), S.t("رجوع"), S.t("إيقاف مؤقت"));
    }
}
