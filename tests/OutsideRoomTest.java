package sa.urtv.screensaver;

import java.net.InetAddress;
import java.util.Random;

/** «جوالات من برا البيت بعد» on a plain JVM (tests/outside_room_test.py): what the page is told, that a phone from outside is a guest, and what the screen shows while the way is away. */
public final class OutsideRoomTest {
    static int bad;
    static void check(String what, boolean ok, Object extra) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + extra)); if (!ok) bad++; }
    public static void main(String[] a) throws Exception {
        String h = OutsideRoom.hello("4321", true, false, true, QuizRoom.both("الأسرع", "Fastest"));
        check("hello: the number, the page, the look, the language and the game's name, nothing else", h.equals("{\"ok\":true,\"c\":\"4321\",\"k\":\"quiz\",\"sm\":0,\"tv\":\"en\",\"g\":\"الأسرع\",\"e\":\"Fastest\"}"), h);
        check("a join loses its word about who of the home it is", OutsideRoom.guest("c=4321&n=Ali&h=p1&k=2").equals("c=4321&n=Ali&k=2"), OutsideRoom.guest("c=4321&n=Ali&h=p1&k=2"));
        check("…also written another way, twice, first or last", OutsideRoom.guest("%68=p1&c=1&h=x&h=y").equals("c=1") && OutsideRoom.guest(null).isEmpty(), OutsideRoom.guest("%68=p1&c=1&h=x&h=y"));
        final int[] asked = {0};
        QuizRoom room = new QuizRoom("4321", System::currentTimeMillis, new Random(1));
        room.homes(new PhoneRoom.Homes() {
            public String[] of(String id) { asked[0]++; return new String[] {"نورة", "noura"}; }
            public String add(String name, String look) { asked[0]++; return "p9"; }
        });
        QuizServer srv = new QuizServer(room, new QuizServer.Assets() { public byte[] page() { return new byte[0]; } public byte[] font(String n) { return null; } }, true);
        for (String who : new String[] {"p1", "new"}) {
            String r = srv.api(false, "/api/join", OutsideRoom.guest("c=4321&k=1&n=Ali&h=" + who), () -> { });
            check("from outside «" + who + "» sits down as a guest: no id, and the home's people are never asked", r.startsWith("{\"ok\":true") && !r.contains("\"h\"") && asked[0] == 0, r + asked[0]);
        }
        {   // R-1228: somebody of the home answers first: the home's phones hear who, a phone from outside does not
            final long[] at = {1000}; QuizRoom r = new QuizRoom("77", () -> at[0], new Random(1));
            r.homes(new PhoneRoom.Homes() { public String[] of(String id) { return new String[] {"نورة", "noura"}; } public String add(String name, String look) { return ""; } });
            QuizServer s = new QuizServer(r, new QuizServer.Assets() { public byte[] page() { return new byte[0]; } public byte[] font(String n) { return null; } }, true);
            String home = r.join("77", "x", 1, null, null, "p1").player.token; s.api(false, "/api/join", "o=1&" + OutsideRoom.guest("c=77&k=2&n=Ali&o=0&%6F=0"), () -> { });
            QuizRoom.Player far = null; for (QuizRoom.Player p : r.players()) if (p.outside) far = p;
            check("the one who came through urtv.tv is known as such, nobody else", far != null && far.name.equals("Ali") && !r.byToken(home).outside, r.players().size());
            r.start(java.util.Arrays.asList(new QuizRoom.Q("?", new String[] {"a", "b", "c", "d"}, 2))); at[0] += 500; r.answer(home, 0, 2); at[0] += 500; r.answer(far.token, 0, 2); r.reveal();
            String near = r.stateFor(home), away = r.stateFor(far.token);
            check("the fastest of the home is named to the home's phones, never to one from outside", near.contains("\"f\":{") && near.contains("نورة") && away.contains("\"rv\":{") && !away.contains("\"f\":{") && !away.contains("نورة"), away);
        }
        long now = 1_000_000;
        OutsideRoom out = new OutsideRoom("ws://127.0.0.1:9", srv, h, now);   // nobody listens there
        check("the code is the page's address and 22 letters after the #", out.url().matches("https://urtv\\.tv/play#[A-Za-z0-9_-]{22}"), out.url());
        check("the way opens, and only after ten seconds the screen says it is away", out.state(now) == OutsideRoom.OPENING && out.state(now + 9_000) == OutsideRoom.OPENING && out.state(now + 11_000) == OutsideRoom.AWAY, out.state(now + 11_000));
        OutsideRoom two = new OutsideRoom("ws://127.0.0.1:9", srv, h, now);
        check("every room has a key of its own", !two.url().equals(out.url()), out.url());
        out.close(); two.close();
        if (bad > 0) System.exit(1);
    }
}
