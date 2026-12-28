package sa.urtv.screensaver;

/**
 * «جوالات من برا البيت بعد» for ONE open room (docs/LINK.md): the link that brings phones from outside to it, from the person's own press until the game's screen is left or the
 * choice is taken back. Nothing is remembered: the next room is of the home alone again. Whoever comes this way is a guest: the page is told the room's number, the game's name and
 * the look, never the people of the home (docs/GAMES-NUMBERS.md), and cannot say it is one of them. No Android here: tests/OutsideRoomTest.java.
 */
final class OutsideRoom {
    static final String RELAY = "wss://urtv.tv", PAGE = "https://urtv.tv/play#";
    /** nothing asked; the way opens; phones from outside can come; it did not open (the home's phones play on) */
    static final int OFF = 0, OPENING = 1, OPEN = 2, AWAY = 3;
    /** how long the way may take before the screen says so; a short cut in the middle is not shown at all: the link comes back with the same code */
    static final long PATIENCE = 10_000;

    private final RelayLink link; private long good; private boolean was;

    OutsideRoom(String relay, QuizServer server, String hello, long now) {
        good = now;
        link = new RelayLink(relay, (get, path, text) -> path.equals("/api/hello") ? get ? hello : null : server.api(get, path, path.equals("/api/join") ? "o=1&" + guest(text) : text, () -> { }));
        link.start();
    }

    /** what the page on urtv.tv hears first: the room's number, which of the two pages it is, the look, the TV's language and the game's name in both */
    static String hello(String code, boolean quiz, boolean simple, boolean en, String game) {
        String ar = QuizRoom.half(game, false), name = QuizRoom.half(game, true);
        return "{\"ok\":true,\"c\":" + QuizRoom.esc(code) + ",\"k\":\"" + (quiz ? "quiz" : "game") + "\",\"sm\":" + (simple ? 1 : 0) + ",\"tv\":\"" + (en ? "en" : "ar") + "\",\"g\":" + QuizRoom.esc(ar) + ",\"e\":" + QuizRoom.esc(name) + "}";
    }
    /** a join without its word about who of the home it is, and without the mark that is ours to set (the last of two would count) */
    static String guest(String form) {
        StringBuilder b = new StringBuilder();
        for (String kv : (form == null ? "" : form).split("&")) { java.util.Map<String, String> one = QuizServer.form(kv); if (!one.containsKey("h") && !one.containsKey("o")) b.append(b.length() > 0 ? "&" : "").append(kv); }
        return b.toString();
    }

    synchronized int state(long now) {
        if (link.up()) { good = now; was = true; return OPEN; }
        return now - good > PATIENCE ? AWAY : was ? OPEN : OPENING;
    }
    /** what the code on the screen holds while state() is OPEN */
    String url() { return PAGE + link.key; }
    /** the room is over or the choice taken back: the relay sends the phones away and forgets the room */
    void close() { link.stop(); }
}
