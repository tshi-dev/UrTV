package sa.urtv.screensaver;

import android.content.Context;

import java.net.InetAddress;
import java.util.Random;

/**
 * «اللعب بالجوالات»: one room and its game-only server for the party games (docs/GAMES-PHONES.md). It is the same server and the same limits as «الأسرع»
 * (QuizServer: the local network only, a private address, small bodies, no route outside the game); only the page and the room are the party games'.
 * Opened when the person turns the switch on and presses start, closed with the game's screen (Back from the lobby, leaving the game). Nothing is kept.
 */
final class PhonePlay {
    final GamePhoneRoom room; final String url, code; final QuizServer server;

    private PhonePlay(GamePhoneRoom room, QuizServer server, String url) { this.room = room; this.server = server; this.url = url; this.code = room.code; }

    /** a room with no server, for the moving «طريقة اللعب»: it is only drawn, nobody can come in */
    static PhonePlay still(GamePhoneRoom room) { return new PhonePlay(room, null, ""); }

    /** null when the TV has no local network address or the server cannot open */
    static PhonePlay open(final GameActivity ctx, final String game) {
        InetAddress lan = QuizActivity.lanAddress();
        if (lan == null) return null;
        final GameHowTo.Content words = ctx.howtoContent();
        Random rnd = new java.security.SecureRandom();   // the room code and the tokens are not guessable from a seed
        GamePhoneRoom room = new GamePhoneRoom(QuizRoom.freshCode(rnd, System.currentTimeMillis()), System::currentTimeMillis, rnd);
        room.simple(GamePrefs.simple(ctx)); room.homes(HomeStore.homes(ctx));
        QuizServer server = new QuizServer(room, new QuizServer.Assets() {
            @Override public byte[] page() { return PhoneHowTo.mark(GamePeople.page(asset(ctx, "quiz/game.html"), asset(ctx, "art/people.json"), HomeStore.json(ctx), GamePrefs.simple(ctx), game), ctx.howtoKey()); }
            @Override public byte[] howto() { return PhonePlay.howto(ctx, ctx.howtoKey(), words); }   // asked for each time: the way may be changed while the room is open
            @Override public byte[] font(String n) { return asset(ctx, "fonts/" + n + ".woff2"); }
            @Override public byte[] picture(String n) { return asset(ctx, "art/people/" + n); }
        }, true);
        try {
            int port = server.start(lan);
            return new PhonePlay(room, server, "http://" + lan.getHostAddress() + ":" + port + "/" + room.code);
        } catch (java.io.IOException e) {
            server.stop(); room.close();
            return null;
        }
    }

    /** the phones' moving «طريقة اللعب» with its words in both languages */
    static byte[] howto(Context c, String id, GameHowTo.Content words) { String b = S.both(() -> PhoneHowTo.words(id, words, S.forEnglish(), S::tv)); return PhoneHowTo.file(asset(c, "quiz/howto.js"), id, QuizRoom.half(b, false), QuizRoom.half(b, true)); }

    /** first the room, so the phones hear «أُغلقت الغرفة» at their next question, then the server. A new room has a port of its own. */
    void close() { room.close(); server.stopSoon(); }

    private static byte[] asset(Context c, String name) {
        try (java.io.InputStream in = c.getAssets().open(name)) { return Bounded.readAll(in, 4 << 20); } catch (Exception e) { return null; }
    }
}
