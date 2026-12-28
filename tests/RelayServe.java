package sa.urtv.screensaver;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Random;

/** For tests/relay_link.test.mjs: a real game room behind the real RelayLink. a[0] = the relay. Prints KEY k, then UP; lines on stdin: up, down (waits for it), stop, count. */
public final class RelayServe {
    public static void main(String[] a) throws Exception {
        GamePhoneRoom room = new GamePhoneRoom("4321", System::currentTimeMillis, new Random(1));
        QuizServer game = new QuizServer(room, null, true);   // never started: no local socket, only its five questions
        RelayLink link = new RelayLink(a[0], (get, path, text) -> path.equals("/api/hello") ? "{\"ok\":true,\"c\":\"4321\"}" : game.api(get, path, text, () -> { }));
        System.out.println("KEY " + link.key); link.start();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (String l; (l = in.readLine()) != null; ) {
            if (l.equals("up") || l.equals("down")) { boolean want = l.equals("up"); long end = System.currentTimeMillis() + 15000; while (link.up() != want && System.currentTimeMillis() < end) Thread.sleep(5); System.out.println(link.up() == want ? "ok" : "late"); }
            else if (l.equals("stop")) { link.stop(); System.out.println("ok"); }
            else if (l.equals("count")) System.out.println(room.count());
            System.out.flush();
        }
    }
}
