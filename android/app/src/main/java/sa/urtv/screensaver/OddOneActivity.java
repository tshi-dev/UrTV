package sa.urtv.screensaver;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import sa.urtv.screensaver.games.oddone.OddOneGame;
import sa.urtv.screensaver.games.oddone.OddOneWords;

/**
 * «واحد مو معنا» (docs/GAMES-PARTY.md, games/odd-one/SPEC.md): everyone is shown the same word but one player, who sees the topic only; one sentence each,
 * then the room points at who it thinks did not know. One remote: the words go round through the kit's hand-over («غطّوا عيونكم»), the vote is by show of
 * hands and the host enters who got the most. The rules are OddOneGame (no Android); this class only draws them with the kit's blocks.
 * With phones the whole game is on them (docs/GAMES-PHONES.md): the word shows on its owner's phone only while a finger holds it, the one whose turn it is asks the next one
 * (aloud, or with a ready question that the TV shows), the vote and every «go on» are taps. The TV shows the majlis, who asks whom, the time and the result, and says nothing
 * about who was given no word until the reveal; that is written on one phone only, theirs. The remote still moves everything on.
 */
public class OddOneActivity extends GameActivity {
    static final int BYTES_MAX = 150_000;
    static final GameDataCheck.Parser<List<OddOneWords.Topic>> DATA = raw -> OddOneWords.parse(GameDataCheck.root(raw, '{'));
    private static final int[] PLAYERS = {3, 4, 5, 6, 7, 8, 9, 10};
    private static final int COLS = 5;

    private enum Screen { SETUP, LOBBY, SEEN, TALK, HANDS, ACCUSED, ODD, GUESS_ASK, GUESS_JUDGE, SCORE, END }
    private Screen screen = Screen.SETUP;
    private GameChips chips; private List<OddOneWords.Topic> topics; private OddOneGame game; private GameScore score; private String[] names; private int[] who = new int[0];
    private int sel; private TimeBar timer; private boolean beeped; private final Random rnd = new Random();

    @Override protected String id() { return "odd-one"; }
    @Override protected String[] effects() { return new String[] {GameSounds.FLIP, GameSounds.TAP}; }
    @Override protected boolean inPlay() { return screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.END; }
    @Override protected String namesKind() { return "players"; }
    @Override protected int namesCount() { return PLAYERS[chips.picked("players")]; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        topics = GameData.load(this, "odd-one", DATA, DATA);
        GameData.refresh(this, "odd-one", DATA, BYTES_MAX);
        String[] players = new String[PLAYERS.length], rounds = new String[OddOneGame.ROUNDS.length];
        for (int i = 0; i < players.length; i++) players[i] = num(PLAYERS[i]);
        for (int i = 0; i < rounds.length; i++) rounds[i] = num(OddOneGame.ROUNDS[i]);
        chips = new GameChips().add("players", S.t("اللاعبين"), players, 1).add("rounds", S.t("الجولات"), rounds, 0)
            .add("laps", S.t("الكلام"), new String[]{S.t("لفّة وحدة"), S.t("لفّتين")}, 0);
            modeChip(chips);
        remembered(soundChip(chips));
    }
    @Override protected void onPause() { super.onPause(); keep(); }
    /** the words this TV played last wait in the next games (ids only, the newest first) */
    private void keep() {
        if (game == null) return;
        List<String> r = game.recent(); Collections.reverse(r);
        GamePrefs.remember(this, id(), r);
    }

    @Override protected String phoneGround() { return "brick"; }
    @Override protected String[] phoneHidden() { return new String[] {"players"}; }
    @Override protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }
    @Override protected GameChips lobbyChips() { return chips; }
    private void start() {
        if (topics == null) { toast(S.t("قريبًا")); return; }
        if (chips.picked("phones") == 1) {
            if (onPhones() && phones.room.active() == phones.room.count()) { begin(phones.room.count(), phones.room.names().toArray(new String[0])); return; }   // «العب من جديد» with the same people
            closePhones();   // someone left: the room opens again, or they would be dealt a word
            if (!openPhones()) return; screen = Screen.LOBBY; phoneLobby = true; redraw(); return;
        }
        closePhones();   // the switch is off: the remote plays alone, as it always did
        begin(PLAYERS[chips.picked("players")], null);
    }
    /** the lobby's start: the phones that came in are the players, in the order they came */
    private void startWithPhones() {
        String[] in = takeSeats(OddOneGame.MIN_PLAYERS, OddOneGame.MAX_PLAYERS, S.t("اللعبة تاخذ لين عشرة لاعبين")); if (in == null) return;
        begin(in.length, in);
    }
    private void begin(int players, String[] phoneNames) {
        List<String> recent = new ArrayList<>(GamePrefs.recent(this, id())); Collections.reverse(recent);
        game = new OddOneGame(topics, players, OddOneGame.ROUNDS[chips.picked("rounds")], chips.picked("laps") + 1, false, null, recent, System::currentTimeMillis, rnd);
        score = new GameScore(game.players);
        names = new String[game.players];
        String[] own = phoneNames != null ? phoneNames : playerNames(names.length);   // the phones' own names, else what the people wrote, else «لاعب 1»
        System.arraycopy(own, 0, names, 0, names.length);
        who = GamePeople.table(chosenFaces("players"), names.length, 0); if (phoneNames != null) for (int i = 0; i < who.length; i++) who[i] = phones.room.look(i);
        deal();
    }
    /** the remote goes round: each player's own hand-over; under it waits the talk */
    private void deal() {
        if (onPhones()) { dealToPhones(); return; }
        screen = Screen.TALK; beeped = false; sel = 0;
        final OddOneGame g = game; final int round = g.round, p = g.dealPlayer();
        OddOneWords.Word w = g.secretFor(p);
        handOver(names[p], w == null ? S.t("أنت برا السالفة") : w.text(en), S.t("الموضوع: %s", g.topic.name(en)), () -> {
            if (g != game || g.round != round || g.phase != OddOneGame.Phase.DEAL) return;   // the round was ended from the pause card meanwhile
            g.show(); g.hide();
            if (g.phase == OddOneGame.Phase.DEAL) deal();
        });
    }
    /** ready questions for the phone of the one who asks: they fit any word and give nothing away; asking aloud is always there */
    static final String[] ASK = {S.n("وين تلقاه؟"), S.n("متى آخر مرة شفته؟"), S.n("عندك منه في البيت؟"), S.n("تحبه؟"), S.n("غالي ولا رخيص؟"), S.n("وش أول شي يجي في بالك عنه؟"), S.n("تشوفه كل يوم؟"), S.n("مين يحبه أكثر، الصغار ولا الكبار؟"), S.n("كم حجمه؟")};
    private static final int ASKS = 3, DONE = 9, GO = 1, NO = 2;
    private int asked = -1; private String sent = "";   // the ready question that was picked (-1: none, asked aloud), and what the phones show now
    private boolean onPhones() { return phones != null && phones.room.phase() == GamePhoneRoom.Phase.PLAY; }
    // the switch keeps the names, the points and the round. To the phones: until the vote is closed the round gets a new word, for nobody knows whose phone holds which word of before.
    @Override protected int[] goesOnWith(boolean toPhones) { return game == null || !inPlay() ? null : new int[] {game.players, game.players}; }
    @Override protected String placeFor(int i) { return i < names.length ? names[i] : null; }
    private boolean voting() { return game.phase == OddOneGame.Phase.DEAL || game.phase == OddOneGame.Phase.TALK || game.phase == OddOneGame.Phase.VOTE; }
    @Override protected String switchNote(boolean toPhones) { return toPhones && goesOnWith(true) != null && voting() ? S.t("بنفس النقاط، وكلمة جديدة") : super.switchNote(toPhones); }
    @Override protected void onSwitched(String[] seats) {
        sent = ""; sel = 0; if (seats != null) { names = seats; for (int i = 0; i < who.length; i++) who[i] = phones.room.look(i); }
        if (seats != null && voting()) { game.again(); deal(); } else if (game.phase == OddOneGame.Phase.DEAL) { game.redealAll(); deal(); }   // to the remote: the same word goes round, for not everyone may have seen it
    }
    /** who is asked: the next one in the order of the talk */
    private int target() { int[] o = game.order(); int at = game.talkDone() % o.length; return o[(at + 1) % o.length]; }
    /** what player `p` alone may see on their phone: the word, or that they are the one without it */
    private String secretWord(int p) { OddOneWords.Word w = game.secretFor(p); return w == null ? S.p("أنت اللي مو معنا") : w.text(en); }
    /** the owner's word travels with their own cards during the talk, so a finger can show it again */
    private String mine(int p, int shown) { return "{" + phonePerson(shown, GamePeople.CALM) + ",\"my\":{\"t\":" + GamePhoneRoom.esc(secretWord(p)) + "}}"; }
    /** with phones: every player's word goes to their own phone at once, under their finger (the one outside gets «أنت اللي مو معنا» on the very same card: the same colours, sizes and lines, so a glance at a phone tells nothing); the TV waits until they have seen it */
    private void dealToPhones() {
        screen = Screen.SEEN; beeped = false; sel = 0; sent = ""; voted = 0;
        for (int p = 0; p < game.players; p++) {
            phones.room.card(p, GamePhoneRoom.HOLD, names[p], secretWord(p), S.p("الموضوع: %s", game.topic.name(en)), null, null, -1, "{\"s\":" + GamePhoneRoom.esc(S.p("لا تبيّن!")) + "}");
        }
        redraw();
    }
    /** everyone has seen their word (or the host went on): the talk starts */
    private void seenAll() {
        while (game.phase == OddOneGame.Phase.DEAL) { game.show(); game.hide(); }
        screen = Screen.TALK; beeped = false; sel = 0; asked = -1; sent = ""; redraw();
    }
    /** the talk on the phones: the one who asks picks a question or asks aloud and says when it is done; the one who is asked and the others read who asks whom */
    private void sendTalk() {
        int from = game.speaker(), to = target(), host = host(); boolean here = phones.room.connected(from);
        String key = "t" + game.round + ":" + game.talkDone() + ":" + asked + ":" + (here ? -1 : host); if (key.equals(sent)) return; sent = key;
        String said = asked >= 0 ? S.both(() -> S.tv(ASK[asked])) : "";
        for (int i = 0; i < game.players; i++) {
            if (i == from) {
                List<String> o = new ArrayList<>(); List<Integer> a = new ArrayList<>();
                if (asked < 0) for (int k = 0; k < ASKS; k++) { int q = (game.round * 7 + game.talkDone() * ASKS + k) % ASK.length; o.add(S.both(() -> S.tv(ASK[q]))); a.add(10 + q); }
                o.add(S.p("خلصنا")); a.add(DONE);
                say(i, S.p("اسأل %s", names[to]), asked < 0 ? S.p("بصوت عالي، أو اختر سؤالًا") : said, o, a, to);
            } else {
                List<String> o = new ArrayList<>(); List<Integer> a = new ArrayList<>(); if (!here && i == host) { o.add(S.p("خلصنا")); a.add(DONE); }
                say(i, i == to ? S.p("السؤال لك من %s", names[from]) : S.p("سؤال من %s إلى %s", names[from], names[to]), !said.isEmpty() ? said : i == to ? S.p("جاوب بصوت عالي") : S.p("اسمعوا الجواب زين"), o, a, from);
            }
        }
    }
    private void say(int seat, String title, String words, List<String> opts, List<Integer> acts, int shown) {
        int[] a = new int[acts.size()]; for (int i = 0; i < a.length; i++) a[i] = acts.get(i);
        phones.room.card(seat, GamePhoneRoom.SAY, title, words, "", opts.toArray(new String[0]), a, -1, mine(seat, shown));
    }
    private void talkFromPhones() {
        int from = game.speaker(), a = phones.room.reply(from); if (a < 0) a = phones.room.reply(host()); if (a < 0) return;
        if (a >= 10 && a - 10 < ASK.length) { asked = a - 10; redraw(); } else if (a == DONE) nextTalk();
    }
    private void nextTalk() {
        game.nextSpeaker(); beeped = false; asked = -1;
        if (game.phase == OddOneGame.Phase.VOTE) { screen = Screen.HANDS; sel = 0; if (phoneVote()) voteOnPhones(); }
        redraw();
    }
    /** the moments after the vote: every phone says what the TV says, the host's has the button that goes on; the spoken guess is judged on the first phone that is not the odd one's */
    private void sendMoment() {
        boolean end = screen == Screen.END, points = end || screen == Screen.SCORE, judge = screen == Screen.GUESS_JUDGE; int by = judge ? judge() : host();   // the one with the buttons
        String key = screen + ":" + game.round + ":" + by; if (key.equals(sent)) return; sent = key;   // `by` is in it: when that phone goes, the next one gets the buttons
        for (int i = 0; i < game.players; i++) {
            boolean won = points && (end ? score.rank(i) == 1 && !score.nobody() : game.gained[i] > 0);
            String head = end ? won ? S.p("أنت الأول") : S.p("مركزك %s", num(score.rank(i))) : screen == Screen.SCORE ? won ? S.p("كسبت نقطة") : S.p("الجولة الجاية لك")
                : judge ? i == by ? S.p("تخمين %s صح؟", names[game.odd]) : S.p("الكلمة") : screen == Screen.GUESS_ASK ? i == game.odd ? S.p("خمّن الكلمة بصوت عالي") : S.p("التخمين الحين عند %s", names[game.odd])
                : screen == Screen.ODD ? game.caught() ? S.p("كشفتوا السر") : S.p("ما كشفتوا السر") : game.accused == OddOneGame.NOBODY ? S.p("ما اتفقتوا على أحد") : S.p("اخترتوا %s", names[game.accused]);
            if (screen == Screen.SCORE && won && game.gained[i] == 2) head = S.p("كسبت نقطتين");
            String words = points ? S.p("نقاطك: %s", num(score.points[i])) : judge ? game.word.text(en) : screen == Screen.ODD ? S.p("اللي مو معنا: %s", names[game.odd]) : S.p("شوفوا التلفزيون");
            String[] o = null; int[] a = null;
            if (i == by) { o = judge ? new String[] {S.p("صح"), S.p("غلط")} : new String[] {end ? S.p("العب من جديد") : screen == Screen.ACCUSED ? S.p("اكشف") : screen == Screen.GUESS_ASK ? S.p("اكشف الكلمة") : S.p("كمّل")}; a = judge ? new int[] {GO, NO} : new int[] {GO}; }
            int show = points ? i : screen == Screen.ACCUSED ? game.accused : game.odd;
            phoneSay(i, head, words, "", o, a, show, won ? GamePeople.WON : screen == Screen.GUESS_ASK || judge ? GamePeople.THINK : screen == Screen.ODD ? game.caught() ? GamePeople.LOST : GamePeople.WINK : GamePeople.CALM);
        }
        momentBy = by; momentCard = phones.room.stateId(by);
    }
    private int judge() { for (int i = 0; i < game.players; i++) if (i != game.odd && phones.room.connected(i)) return i; return game.odd == 0 ? 1 : 0; }
    private int momentBy, momentCard;   // the seat with the buttons and the card they are on
    private void momentFromPhones() {
        boolean j = screen == Screen.GUESS_JUDGE; int a = phones.room.reply(momentBy, momentCard); if (a < 0) return;
        sent = "";
        if (j) { game.guess(a == GO); settle(); redraw(); } else if (screen == Screen.END) start(); else goOn();
    }
    /** OK on the TV, or «كمّل» on the host's phone, in the moments after the vote */
    private void goOn() {
        switch (screen) {
            case ACCUSED: screen = Screen.ODD; effect(GameSounds.FLIP); redraw(); break;
            case ODD: game.afterReveal(); if (game.phase == OddOneGame.Phase.GUESS) screen = Screen.GUESS_ASK; else settle(); redraw(); break;
            case GUESS_ASK: game.showWord(); screen = Screen.GUESS_JUDGE; sel = 0; redraw(); break;
            case SCORE: game.nextRound(); next(); break;
            default: break;
        }
    }
    /** with phones: the vote cards go out, one name each (not your own), «ما أدري» last */
    private void voteOnPhones() {
        StringBuilder w = new StringBuilder(), k = new StringBuilder();   // the picture and the colour of every name on the card
        for (int i = 0; i < game.players; i++) { w.append(i > 0 ? "," : "").append(GamePhoneRoom.esc(GamePeople.id(phones.room.look(i)))); k.append(i > 0 ? "," : "").append(phones.room.color(i)); }
        for (int i = 0; i < game.players; i++) phones.room.card(i, GamePhoneRoom.VOTE, "", S.p("مين اللي مو معنا؟"), "", names, null, i, "{\"who\":[" + w + "],\"ks\":[" + k + "]}");
        voted = 0;
    }
    private boolean phoneVote() { return onPhones(); }
    private int voted;   // how many phones had answered when the screen was drawn
    /** the votes of the phones: the name with the most, «ما اتفقنا» when two share the most or nobody voted a name */
    private int tally() {
        int[] c = new int[game.players]; int best = 0, who = OddOneGame.NOBODY;
        for (int i = 0; i < game.players; i++) { int a = phones.room.reply(i); if (a >= 0 && a < c.length) c[a]++; }
        for (int i = 0; i < c.length; i++) { if (c[i] > best) { best = c[i]; who = i; } else if (c[i] == best && best > 0) who = OddOneGame.NOBODY; }
        return who;
    }
    private void accuseNow(int who) {
        game.accuse(who);
        screen = Screen.ACCUSED; sent = ""; redraw();
    }
    private void settle() {
        score.newRound();
        for (int i = 0; i < game.players; i++) score.add(i, game.gained[i]);
        screen = Screen.SCORE;
    }
    private void next() {
        if (game.phase == OddOneGame.Phase.END) { keep(); sent = ""; screen = Screen.END; sel = 0; play(QuizSound.FANFARE); redraw(); }
        else deal();
    }

    @Override protected void onPauseChanged(boolean paused, long now) { if (game != null) { if (paused) game.pause(); else game.resume(); } }
    @Override protected void onEndRound() { if (game != null && inPlay()) { game.finish(); next(); } }

    @Override protected void onTick(long now) {
        if (screen == Screen.SEEN && onPhones()) { if (phones.room.repliedCount() >= phones.room.active()) seenAll(); else if (phones.room.repliedCount() != voted) { voted = phones.room.repliedCount(); redraw(); } return; }
        if (screen == Screen.HANDS && phoneVote()) { if (phones.room.repliedCount() >= phones.room.active()) accuseNow(tally()); else if (phones.room.repliedCount() != voted) { voted = phones.room.repliedCount(); effect(GameSounds.TAP, .7f, 0); redraw(); } return; }
        if (onPhones() && screen == Screen.TALK && game.phase == OddOneGame.Phase.TALK) { sendTalk(); talkFromPhones(); }
        else if (onPhones() && screen != Screen.SETUP && screen != Screen.LOBBY && screen != Screen.TALK && game != null) { sendMoment(); momentFromPhones(); return; }
        if (screen != Screen.TALK || timer == null || game.phase != OddOneGame.Phase.TALK) return;
        long left = game.talkLeftMs();
        timer.set(left);
        if (left == 0 && !beeped) { beeped = true; play(QuizSound.LOW); }   // the time is a guide: one soft tone, nothing moves
    }

    // ---------------------------------------------------------------- the moving «طريقة اللعب»: these same screens over a round that is only for show

    private int showIn; private boolean byPhones() { return showing() || onPhones(); }
    private boolean in(int p) { return showing() ? p < showIn : onPhones() && phones.room.replied(p); }
    private int inCount() { return showing() ? showIn : phones.room.repliedCount(); }
    @Override protected int[][] howtoRemote() { return new int[][] {{1200, 2400}, {2600, 1000, 900, 900}, {2600, 2500}}; }
    @Override protected void howtoPose(HowToScript s, HowToScene v) {
        OddOneGame g = game; GameScore sc = score; Screen on = screen; String[] n = names; int[] w = who; int k = sel, a = asked, b = s.beat; boolean ph = s.way.equals(HowToScript.PHONES);
        try {
            names = showNames(4); who = GamePeople.table(null, 4, 0); score = new GameScore(4); sel = 0; asked = 4; showIn = 0;
            String topic = S.tv("المشروبات"), word = S.tv("قهوة"); OddOneWords.Topic t = new OddOneWords.Topic("show", topic, topic); t.words.add(new OddOneWords.Word("show", word, word, 1));
            for (int seed = 0; seed < 400; seed++) { game = new OddOneGame(java.util.Collections.singletonList(t), 4, 3, 1, false, null, null, () -> 0L, new Random(seed)); while (game.phase == OddOneGame.Phase.DEAL) { game.show(); game.hide(); } if (game.odd == 2 && game.speaker() == 0) break; }   // the first one asks, the third one was given no word
            if (s.step == 0 && !ph) { showHand(names[0], b == 0 ? null : word, S.t("الموضوع: %s", topic)); v.remote(b == 1 ? HowToScene.OK : HowToScene.NONE); return; }
            screen = s.step == 0 ? Screen.SEEN : s.step == 1 ? b == 0 ? Screen.TALK : Screen.HANDS : b == 0 ? Screen.ODD : Screen.SCORE;
            if (s.step == 0) showIn = b; if (s.step == 1 && b > 0) { showIn = b == 1 ? 1 : b == 2 ? 2 : 4; if (!ph) sel = b == 1 ? 0 : 2; }
            if (screen != Screen.SEEN && screen != Screen.TALK) { while (game.phase == OddOneGame.Phase.TALK) game.nextSpeaker(); if (s.step == 2) { game.accuse(2); if (b == 1) { game.afterReveal(); game.showWord(); game.guess(false); for (int i = 0; i < 4; i++) score.add(i, game.gained[i]); } } }
            if (!ph) v.remote(s.step == 1 && b == 2 ? HowToScene.NEXT : s.step == 1 && b == 3 ? HowToScene.OK : HowToScene.NONE); draw();
        } finally { game = g; score = sc; screen = on; names = n; who = w; sel = k; asked = a; }
    }
    @Override protected void howtoTick(HowToScript s, long ms) { if (timer != null && s.step == 1 && s.beat == 0) timer.set(Math.max(0, OddOneGame.TALK_MS - 6000 - ms)); }

    // ---------------------------------------------------------------- the screens

    private String round() { return S.t("الجولة %s من %s", num(game.round + 1), num(game.rounds)); }
    /** the wall behind the vote and the moments after it */
    private void ground() { onGround(GameLook.BRICK); scene.place("hall"); }
    private void topic() {
        String t = S.t("الموضوع: %s", game.topic.name(en));
        if (scene.on()) { TextView v = centered(t, 38, GameLook.WHITE, true); v.setSingleLine(true); v.setBackground(round(GameLook.WORD, 18)); v.setPadding(px(30), px(2), px(30), px(8)); FrameLayout.LayoutParams p = at(100, 68, 80, 104); p.width = -2; root.addView(v, p); }
        else root.addView(text(t, fitLine(t, 48, 1000), GameLook.WHITE, true), at(1040, 74, 110, 76));
    }

    /** the talk in the majlis: who speaks sits large on one side, who is asked on the other, some of the others behind; the names and the time between them */
    private void talk() {
        boolean ph = byPhones(); int sp = game.speaker(), to = target(), n = game.players; int[] o = game.order(); int at = game.talkDone() % n;
        String line = ph ? S.t("سؤال من %s إلى %s", names[sp], names[to]) : S.t("دور %s", names[sp]), said = !ph ? S.t("قل جملة وحدة عن الكلمة بدون ما تقولها") : asked >= 0 ? S.tv(ASK[asked]) : null;
        onGround(GameLook.BRICK);
        if (scene.on()) {
            float bw = ph ? 450 : 620;
            scene.place("majlis", "floor");
            for (int k = 0, seen = 0; k < n && seen < 3; k++) { int p = o[(at + k + 1) % n]; if (p == sp || (ph && p == to)) continue; scene.man(who[p], GamePeople.CALM, 1700 - bw - 224 - seen * 220, 420, 200, GameScene.STILL); seen++; }
            scene.man(who[sp], GamePeople.CALM, 1420, 612, 430, GameScene.ACT);
            if (ph) scene.man(who[to], GamePeople.THINK, 70, 612, 430, GameScene.BOB);
            topic();
            float y = ph ? 846 : 770;
            View g = new View(this); g.setBackground(raised(GameLook.CARD, 36, 8)); root.addView(g, scene.box(800, 170, 560, y));
            root.addView(centered(line, fitLine(line, 70, 740), GameLook.WORD, true), scene.box(780, 104, 570, y + 12));
            timer = new TimeBar(640, 18, scene.box(640, 18, 640, y + 126), GameLook.soft(GameLook.WORD, 0x22), OddOneGame.TALK_MS);
            if (said != null) {
                Bubble b = new Bubble(this); root.addView(b, scene.box(bw, 230, 1700 - bw, 356));
                TextView t = centered(said, fitSize(said, 58, bw - 60, 160, 2), GameLook.WORD, true); t.setMaxLines(2); root.addView(t, scene.box(bw - 40, 170, 1720 - bw, 356));
            }
        } else {
            topic(); timer = new TimeBar(520, 26, scene.box(520, 26, 110, 98), GameLook.soft(GameLook.WORD, 0x33), OddOneGame.TALK_MS);
            if (ph) {
                root.addView(tag(clip(names[sp], 130, 600), fitLine(names[sp], 130, 600), GameLook.CARD, GameLook.WORD, 300), scene.box(650, 300, 1160, 240));
                root.addView(tag(clip(names[to], 130, 600), fitLine(names[to], 130, 600), GameLook.LAMP, GameLook.WORD, 300), scene.box(650, 300, 110, 240));
                root.addView(white(S.t("سؤال"), fitLine(S.t("سؤال"), 88, 380), true), scene.box(400, 130, 760, 250)); root.addView(new Arrow(this), scene.box(220, 70, 850, 410));
            } else root.addView(tag(clip(names[sp], 150, 1600), fitLine(names[sp], 150, 1600), GameLook.CARD, GameLook.WORD, 300), scene.box(1700, 300, 110, 200));
            if (said != null) { TextView t = white(said, fitSize(said, 60, 1700, 100, 1), true); t.setSingleLine(true); root.addView(t, scene.box(1700, 110, 110, ph ? 560 : 520)); }
            View g = new View(this); g.setBackground(round(GameLook.BRICK_DARK, 44)); float y = ph ? 700 : 660; root.addView(g, scene.box(1700, 250, 110, y));
            root.addView(text(S.t("الجاي"), fitLine(S.t("الجاي"), 56, 200), GameLook.WHITE, true), scene.box(210, 90, 1550, y + 76));
            for (int k = 1; k <= Math.min(3, n - 1); k++) { int p = o[(at + k) % n]; root.addView(tag(clip(names[p], 60, 380), 60, GameLook.soft(GameLook.WHITE, 0x24), GameLook.WHITE, 150), scene.box(430, 150, 1090 - (k - 1) * 460, y + 50)); }
        }
        if (scene.on()) hintsAt = 560;   // the one who speaks sits in that corner
        if (ph) return;   // the phones say when a turn is over (OK on the remote does it too)
        String okDoes = game.talkDone() + 1 >= game.talkTotal() ? S.t("التصويت") : S.t("اللي بعده");
        if (game.canRedeal()) hints(S.t("اختيار"), okDoes, "▼", S.t("نعيد توزيع الكلمات"), S.t("رجوع"), S.t("إيقاف"));
        else hints(S.t("اختيار"), okDoes, S.t("رجوع"), S.t("إيقاف"));
    }
    /** everyone in rows of five with their name; `pick`: the names take the focus (the vote on the remote). A name turns saffron when its phone has answered. */
    private void everyone(float top, boolean pick) {
        int n = game.players, rows = (n + COLS - 1) / COLS; boolean full = scene.on(); float cellH = full ? rows > 1 ? 296 : 400 : rows > 1 ? 190 : 260, w = full ? rows > 1 ? 190 : 270 : 0;
        for (int i = 0; i < n; i++) {
            int c = i % COLS, r = i / COLS, in = Math.min(COLS, n - r * COLS); float x = 960 + ((in - 1) / 2f - c) * 350, y = top + r * cellH; boolean done = in(i);
            if (full) scene.man(who[i], GamePeople.CALM, x - w / 2, y, w, GameScene.BOB);
            float py = full ? y + w * 1.02f : y, h = full ? 88 : cellH - 40; float ns = 46; while (ns > 30 && measure(names[i], ns) > 270) ns -= 2; String nm = clip(names[i], ns, 270);
            if (pick) root.addView(pill(nm, ns, sel == i, done), scene.box(330, h, x - 165, py)); else root.addView(full ? plate(names[i], 46, done, 306) : tag(nm, ns, done ? GameLook.GOLD : GameLook.soft(GameLook.WHITE, 0x24), done ? GameLook.WORD : GameLook.WHITE, h), scene.box(306, h - 14, x - 153, py + 6));
        }
    }
    private void head(String s, String sub) {
        root.addView(white(s, fitSize(s, 84, 1700, 116, 1), true), at(1728, 160, 96, 58));   // taller than the line: the dots of a last «ي»
        if (sub != null) root.addView(centered(sub, fitLine(sub, 44, 1600), GameLook.LAMP, true), at(1728, 62, 96, 196));
    }

    @Override protected void draw() {
        timer = null;
        switch (screen) {
            case SETUP: setup(chips, S.t("ابدأ")); break;
            case LOBBY: drawPhoneLobby(OddOneGame.MIN_PLAYERS, OddOneGame.MAX_PLAYERS); break;
            case SEEN:
                ground(); head(S.t("شوفوا كلماتكم في جوالاتكم"), S.t("شافوا %s من %s", num(inCount()), num(game.players)));
                everyone(game.players > COLS ? 280 : 360, false);
                hints(S.t("اختيار"), S.t("كمّل"), S.t("رجوع"), S.t("إيقاف"));
                break;
            case TALK: talk(); break;
            case HANDS: {
                int n = game.players; ground();
                head(S.t("مين اللي مو معنا؟"), byPhones() ? S.t("صوّت %s من %s", num(inCount()), num(n)) : S.t("أشّروا كلكم على ثلاثة"));
                everyone(n > COLS ? 262 : 330, true);
                String none = S.t("ما اتفقنا"), count = S.t("عدّوا الأصوات");
                root.addView(pill(none, fitLine(none, 44, 460), sel == n, false), scene.box(540, 108, byPhones() ? 980 : 690, 858));
                if (byPhones()) root.addView(pill(count, fitLine(count, 44, 460), sel == n + 1, true), scene.box(540, 108, 400, 858));
                hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), byPhones() ? S.t("عدّوا الأصوات أو الأصابع") : S.t("اللي عليه أكثر الأصابع"), S.t("رجوع"), S.t("إيقاف"));
                break;
            }
            case ACCUSED: {
                boolean none = game.accused == OddOneGame.NOBODY; ground();
                moment(round(), none ? S.t("ما اتفقتوا على أحد") : S.t("اخترتوا %s", names[game.accused]), S.t("مين كان اللي مو معنا؟"), none ? -1 : who[game.accused], GamePeople.THINK, none ? null : names[game.accused]);
                hints(S.t("اختيار"), S.t("اكشف"));
                break;
            }
            case ODD:
                ground(); moment(game.caught() ? S.t("كشفتوا السر") : S.t("ما كشفتوا السر"), S.t("اللي مو معنا: %s", names[game.odd]), game.caught() ? S.t("باقي فرصة: تخمين الكلمة") : S.t("نقطتين لـ %s", names[game.odd]), who[game.odd], game.caught() ? GamePeople.LOST : GamePeople.WINK, names[game.odd]);
                hints(S.t("اختيار"), S.t("كمّل"));
                break;
            case GUESS_ASK:
                ground(); moment(S.t("الموضوع: %s", game.topic.name(en)), S.t("خمّن الكلمة بصوت عالي"), null, who[game.odd], GamePeople.THINK, names[game.odd]);
                hints(S.t("اختيار"), S.t("اكشف الكلمة"));
                break;
            case GUESS_JUDGE: {
                ground(); moment(S.t("الكلمة"), game.word.text(en), S.t("تخمين %s صح؟", names[game.odd]), who[game.odd], GamePeople.THINK, names[game.odd]);
                String[] l = {S.t("صح"), S.t("غلط")}; for (int i = 0; i < 2; i++) root.addView(pill(l[i], 56, sel == i, sel == i), at(460, 126, 88 + i * 480, 816));
                hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
                break;
            }
            case SCORE:
                ground();
                scores(game.outcome == OddOneGame.Outcome.CAUGHT ? S.t("كشفتوا السر") : game.outcome == OddOneGame.Outcome.CAUGHT_GUESSED ? S.t("كشفتوا السر، والكلمة انعرفت") : S.t("ما كشفتوا السر"), S.t("الكلمة: %s", game.word.text(en)), score, names, who, true, -1);
                hints(S.t("اختيار"), game.lastRound() ? S.t("النتيجة النهائية") : S.t("الجولة الجاية"));
                break;
            default: {
                int[] best = score.ranked(); ground();
                scores(S.t("خلصت اللعبة"), score.nobody() ? S.t("ما فاز أحد هالمرة") : score.tie() ? S.t("تعادل في المركز الأول") : S.t("الفوز لـ %s", names[best[0]]), score, names, who, false, sel);
                hints("◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("تأكيد"));
            }
        }
    }

    /** what someone says: a paper bubble whose tail points at the one who speaks (down, toward the start side) */
    private final class Bubble extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Bubble(android.content.Context c) { super(c); paint.setColor(GameLook.CARD); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), b = h * .74f, r = h * .18f; c.drawRoundRect(0, 0, w, b, r, r, paint);
            android.graphics.Path p = new android.graphics.Path(); float x = rtl ? w - h * .5f : h * .5f, d = rtl ? 1 : -1;
            p.moveTo(x - d * h * .22f, b - 2); p.lineTo(x + d * h * .2f, b - 2); p.lineTo(x + d * h * .32f, h); p.close(); c.drawPath(p, paint);
        }
    }
    /** the simple look: from the one who asks to the one who is asked */
    private final class Arrow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Arrow(android.content.Context c) { super(c); paint.setColor(GameLook.WHITE); paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas c) {
            float k = getWidth() / 220f; paint.setStrokeWidth(12 * k); if (!rtl) { c.translate(getWidth(), 0); c.scale(-1, 1); }
            android.graphics.Path p = new android.graphics.Path(); p.moveTo(212 * k, 35 * k); p.lineTo(12 * k, 35 * k); p.moveTo(42 * k, 8 * k); p.lineTo(12 * k, 35 * k); p.lineTo(42 * k, 62 * k); c.drawPath(p, paint);
        }
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (screen == Screen.SETUP) { if (keySetup(chips, back, ok, dx, dy)) start(); return; }
        if (screen == Screen.LOBBY) {
            if (back) { closePhones(); screen = Screen.SETUP; redraw(); } else if (ok) startWithPhones();
            return;
        }
        if (screen == Screen.END) {
            if (back) { finish(); return; }
            int v = keyButtons(sel, 3, ok, dx);
            if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
            if (v == -1) start(); else if (v == -2) { screen = Screen.SETUP; game = null; redraw(); } else finish();
            return;
        }
        if (back) { openPause(); return; }
        switch (screen) {
            case SEEN: if (ok) seenAll(); break;
            case TALK:
                if (ok) nextTalk();
                else if (dy > 0 && game.canRedeal()) { game.redeal(); deal(); }
                break;
            case HANDS: {
                int n = game.players, to = sel, last = phoneVote() ? n + 1 : n;
                if (ok) { accuseNow(sel == n + 1 ? tally() : sel == n ? OddOneGame.NOBODY : sel); return; }
                if (dy > 0) to = sel >= n ? last : sel / COLS < (n - 1) / COLS ? Math.min(n - 1, sel + COLS) : n;
                else if (dy < 0) to = sel == n + 1 ? n : sel == n ? (n - 1) / COLS * COLS : sel >= COLS ? sel - COLS : sel;
                else if (dx != 0 && sel < n) to = Math.max(0, Math.min(n - 1, sel + dx));
                else if (dx != 0 && last == n + 1 && sel >= n) to = sel == n ? (dx > 0 ? n + 1 : n) : (dx < 0 ? n : n + 1);
                if (to != sel) { sel = to; redraw(); }
                break;
            }
            case ACCUSED: case ODD: case GUESS_ASK: case SCORE: if (ok) goOn(); break;
            case GUESS_JUDGE: {
                int v = keyButtons(sel, 2, ok, dx);
                if (v >= 0) { if (v != sel) { sel = v; redraw(); } return; }
                game.guess(v == -1); settle(); redraw();
                break;
            }
            default: break;
        }
    }
}
