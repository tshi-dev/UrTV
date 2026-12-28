package sa.urtv.screensaver;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/** For tests/play_page.test.mjs: a real party room that phones reach only from outside, through the real OutsideRoom. a[0]: the relay. Prints KEY k; lines on stdin. */
public final class OutsideServe {
    public static void main(String[] a) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8"));
        GamePhoneRoom r = new GamePhoneRoom("4321", System::currentTimeMillis, new Random(3)); r.far(true);
        QuizServer game = new QuizServer(r, null, true);   // never started: no local socket, only its five questions
        OutsideRoom out = new OutsideRoom(a[0], game, OutsideRoom.hello("4321", false, false, false, QuizRoom.both("ارسم وخمّن", "Draw and guess")), System.currentTimeMillis());
        System.out.println("KEY " + out.url().substring(OutsideRoom.PAGE.length()));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String l; (l = in.readLine()) != null; ) {
            String[] w = l.split(" ", 3); int seat = w.length > 1 && w[1].matches("\\d+") ? Integer.parseInt(w[1]) : 0; String txt = w.length > 2 ? w[2] : "";
            switch (w[0]) {
                case "up": { long end = System.currentTimeMillis() + 15000; while (out.state(System.currentTimeMillis()) != OutsideRoom.OPEN && System.currentTimeMillis() < end) Thread.sleep(20); System.out.println("UP " + out.state(System.currentTimeMillis())); break; }
                case "start": r.start(); break;
                case "secret": r.card(seat, GamePhoneRoom.SECRET, r.name(seat), txt, "note", null, null, -1); break;
                case "draw": r.card(seat, GamePhoneRoom.DRAW, "", txt, "", null, null, -1); break;
                case "text": r.card(seat, GamePhoneRoom.TEXT, "", "وش هذا؟", "", new String[] {"اكتب جوابك"}, null, -1); break;
                case "vote": r.card(seat, GamePhoneRoom.VOTE, "", "who?", "", r.names().toArray(new String[0]), null, seat); break;
                case "wait": r.hold(seat, txt); break;
                case "strokes": System.out.println("STROKES " + r.strokes(seat).size()); break;
                case "typed": { String[] t = r.typed(seat); System.out.println("TYPED " + (t == null ? "none" : String.join("|", t))); break; }
                case "reply": System.out.println("REPLY " + r.reply(seat)); break;
                case "count": System.out.println("COUNT " + r.active()); break;
                case "close": r.close(); out.close(); break;
                default: break;
            }
        }
        out.close();
    }
}
