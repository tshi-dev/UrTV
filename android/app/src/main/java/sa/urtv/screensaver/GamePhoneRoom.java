package sa.urtv.screensaver;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * «اللعب بالجوالات» (docs/GAMES-PHONES.md): the generic room of the party games. The TV owns the game and decides what each phone shows; a phone only joins,
 * reads ITS OWN card (a secret word, a vote, an actor's buttons) and sends back one number for the card it is looking at. Nothing is kept on disk and
 * nothing of one phone's card is sent to another. No Android, no network: tests/phone_room_test.py runs it on a plain JVM with a fake clock.
 * The seats are the players of the game, in the order they joined; the TV maps seat i to player i.
 */
final class GamePhoneRoom implements PhoneRoom {
    static final int MAX_PLAYERS = 12, ANSWER_PER_SEC = 5, KEYS_PER_SEC = 12, INBOX_MAX = 32, JOIN_PER_MIN = 20, WRONG_CODE_LOCK = 5;
    static final long CONNECTED_MS = 6000, LOCK_MS = 60000, LOBBY_LIFE_MS = 10 * 60 * 1000;   // the last: how long a room takes new phones while the TV does NOT show its code
    /** what a card is: a secret to read, a vote for one name, a few action buttons, a plain line to wait on, or a list to pick one from («pick»: `opts` are the choices, `acts` the numbers that can be chosen now), or a key to look at («key»: `text` is one character a cell, `opts` the cell words; it takes no answer), or a form of one or more short answers to type («text»: `opts` are the field labels) */
    static final String SECRET = "secret", VOTE = "vote", ACT = "act", WAIT = "wait", TEXT = "text", PICK = "pick", TILT = "tilt", KEY = "key", DRAW = "draw", ORDER = "order";
    /** the whole-game cards (docs/GAMES-PHONES.md): a hand of dominoes («tiles»), a word that shows only under the finger («hold»), and buttons with their own words («say»: `opts` the words, `acts` their numbers).
     *  What more they draw travels in the card's `x`, a JSON object the TV writes; one answer per card. */
    static final String TILES = "tiles", HOLD = "hold", SAY = "say";
    /** a keyboard for a line that everyone writes together («keys»: a tap is a number of `acts`, as many as they like; the TV keeps the line and writes it back into `x` with `more`) */
    static final String KEYS = "keys";
    /** the action buttons of an «act» card */
    static final int ACT_OK = 0, ACT_SKIP = 1, ACT_FOUL = 2, ACT_BUZZ = 3, ACT_READY = 4;

    enum Phase { LOBBY, PLAY, CLOSED }

    private static final class Seat {
        final QuizRoom.Player who; long lastSeen; boolean left;
        int cardId; String kind = WAIT, title = "", text = "", note = ""; String[] opts = new String[0]; int[] acts = new int[0]; int self = -1; String more = ""; int person, tone;
        long firstAt, cardAt, heardAt; final ArrayDeque<Integer> inbox = new ArrayDeque<>(); final ArrayDeque<String> posted = new ArrayDeque<>(); final ArrayDeque<Long> sent = new ArrayDeque<>(); final ArrayDeque<Long> drawSent = new ArrayDeque<>(); final java.util.List<int[]> strokes = new java.util.ArrayList<>(); int drawPoints, drawRev;
        Seat(QuizRoom.Player who) { this.who = who; }
    }

    private final QuizRoom.Clock clock; private final Random rnd; final String code;
    /** the TV's «simple look» (GamePrefs.simple): the phones leave the characters and the decoration out too */
    private boolean simple;
    synchronized void simple(boolean on) { if (on != simple) { simple = on; version++; } }
    synchronized boolean simple() { return simple; }
    /** the game's two colours on the TV, «#0c3e2e,#1b6b50»: the phones stand on the same ground */
    private String ground = "";
    synchronized void ground(int top, int low) { ground = String.format(java.util.Locale.US, "#%06x,#%06x", top & 0xFFFFFF, low & 0xFFFFFF); }
    private int limit = MAX_PLAYERS;
    private Phase phase = Phase.LOBBY; private int version, serial; private long hiddenAt, lockedUntil; private int wrongCodes;
    private final List<Seat> seats = new ArrayList<>(); private final ArrayDeque<Long> joins = new ArrayDeque<>();
    private final java.util.LinkedHashSet<String> gone = new java.util.LinkedHashSet<>();

    GamePhoneRoom(String code, QuizRoom.Clock clock, Random rnd) { this.code = code; this.clock = clock; this.rnd = rnd; }
    /** the TV shows the room's screen, or something else stands before it (HOME). While the code can be read the room stays open; a forgotten one behind another screen takes nobody after LOBBY_LIFE_MS. */
    synchronized void shown(boolean on) { if (on) hiddenAt = 0; else if (hiddenAt == 0) hiddenAt = clock.getAsLong(); }

    @Override public String code() { return code; }

    // ---------------------------------------------------------------- the phones: join, state, answer, leave

    @Override public QuizRoom.Result join(String c, String name, int color, String token) { return join(c, name, color, token, null); }
    @Override public QuizRoom.Result join(String c, String name, int color, String token, String person) { return join(c, name, color, token, person, null); }
    private Homes homes; synchronized void homes(Homes h) { homes = h; }
    private boolean inRoom(String home) { for (Seat s : seats) if (!s.left && !home.isEmpty() && s.who.home.equals(home)) return true; return false; }
    /** who of the home is behind each name of the round, "" for a guest */
    synchronized java.util.Map<String, String> homeNames() { java.util.Map<String, String> m = new java.util.LinkedHashMap<>(); for (Seat s : seats) m.put(s.who.name, s.who.home); return m; }
    @Override public synchronized QuizRoom.Result join(String c, String name, int color, String token, String person, String home) {
        long now = clock.getAsLong();
        if (phase == Phase.CLOSED || (phase == Phase.LOBBY && hiddenAt != 0 && now - hiddenAt > LOBBY_LIFE_MS)) return new QuizRoom.Result(false, "closed", null);
        if (now < lockedUntil) return new QuizRoom.Result(false, "locked", null);
        while (!joins.isEmpty() && now - joins.peekFirst() > 60000) joins.pollFirst();
        if (joins.size() >= JOIN_PER_MIN) return new QuizRoom.Result(false, "rate", null);
        joins.addLast(now);
        if (!code.equals(c)) {
            if (++wrongCodes >= WRONG_CODE_LOCK) { lockedUntil = now + LOCK_MS; wrongCodes = 0; }
            return new QuizRoom.Result(false, "code", null);
        }
        wrongCodes = 0;
        Seat known = byToken(token);
        if (known != null && known.left && phase == Phase.LOBBY && active() >= limit) return new QuizRoom.Result(false, "full", null);   // it left, and someone else took the last place meanwhile
        if (known != null) { known.left = false; known.lastSeen = now; version++; if (sitsElse(known)) known.person = GamePeople.free(people()); if (GamePeople.index(person) == known.person) known.tone = GamePeople.tone(person); return new QuizRoom.Result(true, null, known.who); }   // the same phone coming back keeps its seat
        if (phase != Phase.LOBBY) return new QuizRoom.Result(false, "closed", null);   // a game in play takes no one new
        String[] mine = homes == null || home == null || home.isEmpty() ? null : homes.of(home);
        if (mine != null && inRoom(home)) return new QuizRoom.Result(false, "in", null);   // this person is here on another phone
        String n = mine != null ? mine[0] : QuizRoom.cleanName(name);
        if (n.isEmpty()) return new QuizRoom.Result(false, "name", null);
        if (active() >= limit) return new QuizRoom.Result(false, "full", null);
        int who = GamePeople.index(mine != null ? mine[1] : person), tone = GamePeople.tone(mine != null ? mine[1] : person);
        if (who >= 0 && sits(who)) { if (mine == null) return new QuizRoom.Result(false, "taken", null); who = -1; tone = 0; }   // two people on one character: the second one chooses again; somebody of the home gets a free one this time
        QuizRoom.Player p = new QuizRoom.Player(newToken(), unique(n), colour(color, who >= 0), seats.size());
        Seat s = new Seat(p); s.lastSeen = now; s.person = who >= 0 ? who : GamePeople.free(people()); s.tone = tone; if (mine != null) p.home = home; else if (homes != null && "new".equals(home)) { String id = homes.add(n, GamePeople.id(GamePeople.look(s.person, s.tone))); if (!inRoom(id)) p.home = id; } seats.add(s); version++;
        return new QuizRoom.Result(true, null, p);
    }

    @Override public synchronized String stateFor(String token, boolean en) {
        if (phase == Phase.CLOSED) return "{\"ok\":false,\"e\":\"closed\"}";
        Seat s = byToken(token);
        if (s == null) return gone.contains(token) ? "{\"ok\":false,\"e\":\"gone\"}" : "{\"ok\":false,\"e\":\"token\"}";
        s.lastSeen = clock.getAsLong();
        StringBuilder b = new StringBuilder("{\"ok\":true,\"v\":").append(version).append(",\"ph\":\"").append(phase == Phase.LOBBY ? "lobby" : "play")
            .append("\",\"me\":{\"n\":").append(QuizRoom.esc(s.who.name)).append(",\"k\":").append(s.who.color).append(",\"p\":").append(QuizRoom.esc(GamePeople.id(GamePeople.look(s.person, s.tone)))).append("},\"pl\":").append(active());
        if (simple) b.append(",\"sm\":1");
        if (!ground.isEmpty()) b.append(",\"gd\":\"").append(ground).append('"');
        b.append(",\"card\":{\"id\":").append(s.cardId).append(",\"kind\":").append(QuizRoom.esc(s.kind)).append(",\"title\":").append(QuizRoom.esc(clip(QuizRoom.half(s.title, en))))
            .append(",\"text\":").append(QuizRoom.esc(clip(QuizRoom.half(s.text, en)))).append(",\"note\":").append(QuizRoom.esc(clip(QuizRoom.half(s.note, en)))).append(",\"self\":").append(s.self).append(",\"opts\":[");
        for (int i = 0; i < s.opts.length; i++) b.append(i > 0 ? "," : "").append(QuizRoom.esc(QuizRoom.half(s.opts[i], en)));
        b.append("],\"acts\":[");
        for (int i = 0; i < s.acts.length; i++) b.append(i > 0 ? "," : "").append(s.acts[i]);
        b.append(']'); if (!s.more.isEmpty()) b.append(",\"x\":").append(QuizRoom.half(s.more, en));
        return b.append("}}").toString();
    }

    private long ago;   // how long ago the answer that is being read was pressed (PhoneRoom.AGO_MAX)
    private int wait;   // how long the first press waits for one that was earlier but had a longer way: 0 while every phone is on the TV's own Wi-Fi
    /** phones from outside are in the room (the link is open): firstReplied() waits this long before it names the first */
    synchronized void far(boolean on) { wait = on ? 400 : 0; }
    @Override public synchronized String answer(String token, int q, int a, String x, long ago) {
        this.ago = Math.max(0, Math.min(AGO_MAX, ago));
        try { return answer(token, q, a, x); } finally { this.ago = 0; }
    }
    private void first(Seat s, long now) { s.heardAt = now; s.firstAt = Math.max(s.cardAt, now - ago); }
    /** the phone answers the card it looks at (`q`); a card the TV has already replaced is refused (a stale tap), as is anything the card does not offer */
    @Override public synchronized String answer(String token, int q, int a, String x) {
        Seat s = byToken(token);
        if (s == null) return "token";
        if (phase != Phase.PLAY) return "phase";
        long now = clock.getAsLong();
        while (!s.sent.isEmpty() && now - s.sent.peekFirst() > 1000) s.sent.pollFirst();
        if (s.sent.size() >= (KEYS.equals(s.kind) ? KEYS_PER_SEC : ANSWER_PER_SEC)) return "rate";
        s.sent.addLast(now);
        if (q != s.cardId) return "stale";
        boolean ok;
        switch (s.kind) {
            case VOTE: ok = a >= 0 && a <= s.opts.length && a != s.self && s.inbox.isEmpty(); break;   // one vote per card; a == opts.length is «ما أدري / ما اتفقنا»
            case ACT: case TILT: case KEYS: ok = false; for (int t : s.acts) if (t == a) ok = true; break;   // a tilt card is an action card the phone also answers by tilting
            case SECRET: case HOLD: ok = a == 0 && s.inbox.isEmpty(); break;
            case TILES: case SAY: { boolean on = false; for (int t : s.acts) if (t == a) on = true; ok = on && s.inbox.isEmpty(); break; }   // one tap per card: a second one, or two at once, changes nothing
            case KEY: { boolean on = false; for (int t : s.acts) if (t == a) on = true; ok = on && s.inbox.isEmpty(); if (ok && x != null) { String f = form(x, 1); if (f != null) s.posted.addLast(f); else if (!x.trim().isEmpty()) s.posted.addLast("?"); } break; }   // a key may carry numbers to choose (the captain's clue number) and the clue itself, typed; signs alone are no word and never pass for a clue that was said aloud
            case PICK: { boolean on = false; for (int t : s.acts) if (t == a) on = true; ok = on && a >= 0 && a < s.opts.length && s.inbox.isEmpty(); break; }
            case ORDER: {   // «x» is the options' numbers in the order the phone chose, «2,0,1»: a permutation of 0..n-1, once
                ok = a == 0 && permutation(x, s.opts.length) && s.posted.isEmpty();
                if (ok) { s.posted.addLast(x); first(s, now); s.inbox.addLast(0); version++; return null; }
                break;
            }
            case TEXT: {   // the answers, one line per field, each cleaned; one post per card
                String f = form(x, s.opts.length, s.self == 1);   // self 1: a card for a number
                ok = a == 0 && f != null && s.posted.isEmpty();
                if (ok) { s.posted.addLast(f); first(s, now); s.inbox.addLast(0); version++; return null; }
                break;
            }
            default: ok = false;
        }
        if (!ok) return "card";
        if (s.inbox.isEmpty()) first(s, now);
        if (s.inbox.size() >= INBOX_MAX) s.inbox.pollFirst();
        s.inbox.addLast(a); version++;
        return null;
    }

    /** limits of a drawing card: a post of at most 500 points, 8 posts a second, 300 strokes and 6000 points in all; every coordinate a whole number from 0 to 1000 */
    static final int DRAW_POST_MAX = 7000, DRAW_POST_POINTS = 500, DRAW_PER_SEC = 8, DRAW_STROKES = 300, DRAW_POINTS = 6000, DRAW_COORD = 1000;

    /** the phone of a drawing card posts its new strokes: «x,y x,y» is a stroke, «+x,y» continues the last one, «C» clears; a post with anything else in it is refused whole */
    @Override public synchronized String draw(String token, int q, String x) {
        Seat s = byToken(token);
        if (s == null) return "token";
        if (phase != Phase.PLAY) return "phase";
        long now = clock.getAsLong();
        while (!s.drawSent.isEmpty() && now - s.drawSent.peekFirst() > 1000) s.drawSent.pollFirst();
        if (s.drawSent.size() >= DRAW_PER_SEC) return "rate";
        s.drawSent.addLast(now);
        if (q != s.cardId || !DRAW.equals(s.kind)) return "stale";
        if (x == null || x.length() > DRAW_POST_MAX) return "card";
        java.util.List<int[]> parsed = new java.util.ArrayList<>(); java.util.List<Boolean> cont = new java.util.ArrayList<>(); boolean clear = false; int points = 0;
        for (String item : x.split(";", -1)) {
            if (item.isEmpty()) continue;
            if (item.equals("C")) { clear = true; parsed.clear(); cont.clear(); continue; }
            boolean c = item.startsWith("+"); String body = c ? item.substring(1) : item;
            String[] pts = body.split(" ");
            if (pts.length == 0 || pts.length > DRAW_POST_POINTS) return "card";
            int[] st = new int[pts.length * 2];
            for (int i = 0; i < pts.length; i++) {
                int k = pts[i].indexOf(',');
                if (k <= 0 || k > 4 || pts[i].length() - k - 1 > 4 || pts[i].length() - k - 1 < 1) return "card";
                try { int px = Integer.parseInt(pts[i].substring(0, k)), py = Integer.parseInt(pts[i].substring(k + 1)); if (px < 0 || py < 0 || px > DRAW_COORD || py > DRAW_COORD) return "card"; st[i * 2] = px; st[i * 2 + 1] = py; }
                catch (NumberFormatException e) { return "card"; }
            }
            points += pts.length; if (points > DRAW_POST_POINTS) return "card";
            parsed.add(st); cont.add(c);
        }
        if (clear) { s.strokes.clear(); s.drawPoints = 0; }
        for (int i = 0; i < parsed.size(); i++) {
            int[] st = parsed.get(i);
            if (s.drawPoints + st.length / 2 > DRAW_POINTS) return "card";
            if (cont.get(i) && !s.strokes.isEmpty()) { int[] last = s.strokes.get(s.strokes.size() - 1), m = java.util.Arrays.copyOf(last, last.length + st.length); System.arraycopy(st, 0, m, last.length, st.length); s.strokes.set(s.strokes.size() - 1, m); }
            else { if (s.strokes.size() >= DRAW_STROKES) return "card"; s.strokes.add(st); }
            s.drawPoints += st.length / 2;
        }
        s.drawRev++; return null;
    }
    /** the drawing so far, a copy: one flat array «x0,y0,x1,y1…» per stroke */
    synchronized java.util.List<int[]> strokes(int seat) { return new java.util.ArrayList<>(seats.get(seat).strokes); }
    synchronized int drawRev(int seat) { return seats.get(seat).drawRev; }

    @Override public synchronized void leave(String token) { Seat s = byToken(token); if (s != null) { s.left = true; version++; } }

    // ---------------------------------------------------------------- the TV: who is here, what each phone shows, what came back

    synchronized int count() { return seats.size(); }
    synchronized int active() { int n = 0; for (Seat s : seats) if (!s.left) n++; return n; }
    synchronized String name(int seat) { return seats.get(seat).who.name; }
    /** the character of a seat (GamePeople.IDS), and of every seat that is still here */
    synchronized int person(int seat) { return seats.get(seat).person; }
    /** the same with the skin tone its phone chose (GamePeople.look): what the pictures are drawn from */
    synchronized int look(int seat) { Seat s = seats.get(seat); return GamePeople.look(s.person, s.tone); }
    /** the colour a phone asked for; one that chose a character never chose a colour, so it gets a free one (the simple look tells the players apart by it) */
    private int colour(int c, boolean any) {
        if (c < 0 || c >= QuizRoom.COLORS) c = seats.size() % QuizRoom.COLORS;
        if (any) for (int i = 0; i < QuizRoom.COLORS; i++) { int t = (c + i) % QuizRoom.COLORS; boolean on = false; for (Seat s : seats) if (!s.left && s.who.color == t) on = true; if (!on) return t; }
        return c;
    }
    private int[] people() { int[] r = new int[seats.size()]; for (int i = 0; i < r.length; i++) r[i] = seats.get(i).left ? -1 : seats.get(i).person; return r; }
    private boolean sits(int who) { for (Seat s : seats) if (!s.left && s.person == who) return true; return false; }
    private boolean sitsElse(Seat me) { for (Seat s : seats) if (s != me && !s.left && s.person == me.person) return true; return false; }
    @Override public synchronized String takenPeople() { StringBuilder b = new StringBuilder("["); for (Seat s : seats) if (!s.left) b.append(b.length() > 1 ? "," : "").append(QuizRoom.esc(GamePeople.IDS[s.person])); return b.append(']').toString(); }
    /** how many this game seats: the phone after the last one is told that the room is full */
    synchronized void limit(int max) { limit = Math.max(1, Math.min(MAX_PLAYERS, max)); }
    /** for a test that looks at one phone's state */
    synchronized String tokenOf(int seat) { return seats.get(seat).who.token; }
    synchronized int color(int seat) { return seats.get(seat).who.color; }
    synchronized List<String> names() { List<String> r = new ArrayList<>(); for (Seat s : seats) r.add(s.who.name); return r; }
    synchronized boolean connected(int seat) { Seat s = seats.get(seat); return !s.left && clock.getAsLong() - s.lastSeen < CONNECTED_MS; }
    /** the player closed the page (one that is only asleep has not left) */
    synchronized boolean left(int seat) { return seats.get(seat).left; }
    synchronized int version() { return version; }
    synchronized Phase phase() { return phase; }

    /** the lobby ends: nobody new joins (a phone that left is dropped now, so the seats are the players) */
    synchronized void start() { start(0, Integer.MAX_VALUE); }
    /**
     * The lobby ends with the ones who are in it now, and their names are the players: the count, the check and the freeze are one step, so a phone that leaves or joins on the
     * server's thread at that moment is either in the game or not, never half. Null (and the lobby stays) when they are fewer than `min` or more than `max`.
     */
    synchronized String[] start(int min, int max) {
        if (phase != Phase.LOBBY || active() < min || active() > max) return null;
        for (int i = seats.size() - 1; i >= 0; i--) if (seats.get(i).left) { gone.add(seats.get(i).who.token); seats.remove(i); }
        phase = Phase.PLAY; version++;
        return names().toArray(new String[0]);
    }
    /**
     * Before the start of a round that goes on: `want` are its places by name. A phone whose name is the name of a place gets that place, the others sit in the free ones in their order, so
     * points go back to the same person. Who left the lobby stays behind them until the start drops them.
     */
    synchronized void sit(String[] want) {
        if (phase != Phase.LOBBY) return;
        List<Seat> here = new ArrayList<>(), away = new ArrayList<>(); for (Seat s : seats) (s.left ? away : here).add(s);
        List<String> n = new ArrayList<>(); for (Seat s : here) n.add(s.who.name);
        seats.clear(); for (int i : QuizRoom.order(want, n)) if (i >= 0) seats.add(here.get(i));
        seats.addAll(away); version++;
    }
    /** the place that the next phone would get when its name is none of `want` */
    synchronized int next(String[] want) { List<String> n = new ArrayList<>(); for (Seat s : seats) if (!s.left) n.add(s.who.name); return QuizRoom.free(QuizRoom.order(want, n)); }
    /** the seats of the ones who are here, in their order: a phone that left the lobby keeps its number until the start, but it is not a player */
    synchronized int[] sitting() { int[] r = new int[active()]; int k = 0; for (int i = 0; i < seats.size(); i++) if (!seats.get(i).left) r[k++] = i; return r; }

    /** `seat` shows a new card: the old one is gone, anything it had not yet sent is dropped. `self` is the option the phone may not choose (its own name in a vote) or -1. Returns the card's id. */
    synchronized int card(int seat, String kind, String title, String text, String note, String[] opts, int[] acts, int self) { return card(seat, kind, title, text, note, opts, acts, self, ""); }
    /** the same with `more`, a JSON object of what this one phone draws besides the words (written by the TV, never by a phone) */
    synchronized int card(int seat, String kind, String title, String text, String note, String[] opts, int[] acts, int self, String more) {
        Seat s = seats.get(seat);
        s.cardId = ++serial; s.cardAt = clock.getAsLong(); s.kind = kind; s.title = title; s.text = text; s.note = note;   // cut to 200 letters when they are read, each language by itself
        s.opts = opts == null ? new String[0] : opts.clone(); s.acts = acts == null ? new int[0] : acts.clone(); s.self = self; s.more = more == null ? "" : more;
        s.inbox.clear(); s.posted.clear(); s.strokes.clear(); s.drawPoints = 0; s.drawRev++; version++;
        return s.cardId;
    }
    /** what the phone sent cannot be taken: the same card once more, as a new one (a phone sends each card once), with `note` saying what is allowed */
    synchronized void again(int seat, String note) { Seat s = seats.get(seat); card(seat, s.kind, s.title, s.text, note, s.opts, s.acts, s.self, s.more); }
    /** what the card draws changes (the shared line of «keys»), the card and what the phone has sent stay */
    synchronized void more(int seat, String more) { Seat s = seats.get(seat); if (!s.more.equals(more)) { s.more = more; version++; } }
    synchronized void hold(int seat, String text) { card(seat, WAIT, "", text, "", null, null, -1); }
    /**
     * It is the turn of `by`: that phone is lit as a whole and says what to do (`mine` over `todo`), every other one closes and says whose turn it is (`label` over the name and the picture, `rest` under
     * them). No phone has a button now, so nobody answers for somebody else.
     */
    synchronized void turn(int by, String mine, String todo, String label, String rest) { lit(by, mine, todo); others(by, label, rest); }
    /** the same when `by` has a card with something to do: every phone but that one */
    synchronized void others(int by, String label, String rest) {
        String more = "{\"by\":{\"n\":" + esc(name(by)) + ",\"k\":" + color(by) + ",\"p\":" + esc(GamePeople.id(look(by))) + "}}";
        for (int i = 0; i < seats.size(); i++) if (i != by) card(i, WAIT, label, rest, "", null, null, -1, more);
    }
    /** the phone of the one whose turn it is, lit as a whole */
    synchronized void lit(int seat, String mine, String todo) { card(seat, WAIT, mine, todo, "", null, null, -1, ON); }
    /** the card this phone has is its turn: the page is lit under it */
    synchronized void lit(int seat) { more(seat, ON); }
    private static final String ON = "{\"on\":1}";
    /** every seat waits on the same line */
    synchronized void waitAll(String text) { for (int i = 0; i < seats.size(); i++) hold(i, text); }

    /** the first answer the phone sent for its current card, or -1 */
    synchronized int reply(int seat) { Integer a = seats.get(seat).inbox.peekFirst(); return a == null ? -1 : a; }
    /** the same, but only when it answers the card `card` (the number card() gave): an answer to any other card is an old one and counts for nothing */
    synchronized int reply(int seat, int card) { return card != 0 && seats.get(seat).cardId == card ? reply(seat) : -1; }
    private int first = -1, firstCard, races;   // who was named the first, on which card, and how many times someone was (the ties: FirstPress.of)
    /** the seat whose phone answered its current card first (a buzzer), or -1 when none has. Once named it stays, also when that phone leaves, until the TV gives it another card. */
    synchronized int firstReplied() {
        if (first >= 0 && first < seats.size() && seats.get(first).cardId == firstCard && !seats.get(first).inbox.isEmpty()) return first;
        long[] at = new long[seats.size()]; for (int i = 0; i < at.length; i++) { Seat s = seats.get(i); at[i] = s.left || s.inbox.isEmpty() ? -1 : s.firstAt; }
        int best = FirstPress.of(at, races);
        if (best < 0 || far(best)) return -1;
        first = best; firstCard = seats.get(best).cardId; races++; return best;
    }
    /** the room waits a moment longer: a phone from outside may have pressed earlier */
    private boolean far(int best) {
        if (wait == 0) return false;
        long heard = Long.MAX_VALUE; for (Seat s : seats) if (!s.left && !s.inbox.isEmpty()) heard = Math.min(heard, s.heardAt);
        return clock.getAsLong() - heard < wait && repliedCount() < active();
    }
    /** somebody pressed: asked after firstReplied() named nobody, it says that an earlier press may still be on its way (or came this very moment), and the time that is up waits for it too */
    synchronized boolean pressed() { return repliedCount() > 0; }
    /** the id of the card `seat` shows now (a test and the TV's own bookkeeping) */
    synchronized int stateIdOf(int seat) { return seats.get(seat).cardId; }
    synchronized int stateId(int seat) { return seats.get(seat).cardId; }
    /** when the phone of `seat` first answered its current card (the clock's ms), 0 when it has not */
    synchronized long repliedAt(int seat) { Seat s = seats.get(seat); return s.inbox.isEmpty() ? 0 : s.firstAt; }
    synchronized boolean replied(int seat) { return !seats.get(seat).inbox.isEmpty(); }
    synchronized int repliedCount() { int n = 0; for (Seat s : seats) if (!s.left && !s.inbox.isEmpty()) n++; return n; }
    /** every answer sent for the current card since the last call, oldest first (an actor's buttons) */
    synchronized List<Integer> take(int seat) { Seat s = seats.get(seat); List<Integer> r = new ArrayList<>(s.inbox); s.inbox.clear(); return r; }

    /** what the phone typed for its current «text» card: one string per field (empty where it left a field empty), or null while nothing has been sent */
    synchronized String[] typed(int seat) {
        Seat s = seats.get(seat);
        if (s.posted.isEmpty()) return null;
        String[] v = s.posted.peekFirst().split("\n", -1), r = new String[Math.max(1, s.opts.length)];
        for (int i = 0; i < r.length; i++) r[i] = i < v.length ? v[i] : "";
        return r;
    }

    synchronized void close() { phase = Phase.CLOSED; version++; seats.clear(); }

    // ---------------------------------------------------------------- inside

    /** the fields of a post: `n` lines (a missing one is empty), each letters, digits and single spaces up to 30 characters; null when every one is empty or the post is too long */
    static String form(String x, int n) { return form(x, n, false); }
    /** `number`: the point, the comma and the minus stay too, or «1.5» would be read as 15 */
    static String form(String x, int n, boolean number) {
        if (x == null || x.length() > 600 || n < 1) return null;
        String[] v = x.split("\n", -1);
        StringBuilder b = new StringBuilder(); boolean any = false;
        for (int i = 0; i < n; i++) {
            String f = i < v.length ? field(v[i], number) : "";
            if (!f.isEmpty()) any = true;
            b.append(i > 0 ? "\n" : "").append(f);
        }
        return any ? b.toString() : null;
    }
    private static final String IN_NUMBER = ".,\u066B\u066C\u060C-\u2212";   // . , ٫ ٬ ، - −
    private static String field(String raw, boolean number) {
        StringBuilder b = new StringBuilder(); int n = 0;
        for (int i = 0; i < raw.length() && n < 30; ) {
            int cp = raw.codePointAt(i); i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp) || number && IN_NUMBER.indexOf(cp) >= 0) { b.appendCodePoint(cp); n++; }
            else if (cp == ' ' && b.length() > 0 && b.charAt(b.length() - 1) != ' ') { b.append(' '); n++; }
        }
        return b.toString().trim();
    }

    /** is `x` the numbers 0 to n-1, each once, comma between, at most 12 */
    static boolean permutation(String x, int n) {
        if (x == null || n < 2 || n > 12 || x.length() > 40) return false;
        String[] p = x.split(",", -1);
        if (p.length != n) return false;
        boolean[] seen = new boolean[n];
        for (String v : p) {
            if (!v.matches("\\d{1,2}")) return false;
            int k = Integer.parseInt(v);
            if (k >= n || seen[k]) return false;
            seen[k] = true;
        }
        return true;
    }

    /** a word as JSON text, for the games that write a card's `x` */
    static String esc(String v) { return QuizRoom.esc(v); }
    private Seat byToken(String t) { if (t == null || t.isEmpty()) return null; for (Seat s : seats) if (s.who.token.equals(t)) return s; return null; }
    private static String clip(String s) { return s == null ? "" : s.length() > 200 ? s.substring(0, 200) : s; }
    private String unique(String n) {
        String cand = n; int k = 1;
        while (taken(cand)) { k++; cand = n + " " + (n.charAt(0) < 0x250 ? String.valueOf(k) : QuizRoom.arabicDigits(k)); }   // «Omar 2», «سارة ٢»
        return cand;
    }
    private boolean taken(String n) { for (Seat s : seats) if (s.who.name.equals(n)) return true; return false; }
    private String newToken() { StringBuilder b = new StringBuilder(); for (int i = 0; i < 16; i++) b.append("0123456789abcdefghijklmnopqrstuvwxyz".charAt(rnd.nextInt(36))); return b.toString(); }
}
