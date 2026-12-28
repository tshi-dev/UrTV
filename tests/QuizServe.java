package sa.urtv.screensaver;

import java.io.*;
import java.net.InetAddress;
import java.nio.file.*;
import java.util.*;

/** For tests/quiz_e2e.test.mjs: the real room and server on the loopback with the real phone page, driven by lines on stdin (start, reveal, next, finish, close). Prints PORT n. */
public final class QuizServe {
    public static void main(String[] a) throws Exception {
        final byte[] page = Files.readAllBytes(Paths.get(a[0]));
        QuizRoom room = new QuizRoom("4321", System::currentTimeMillis, new Random(1));
        QuizServer srv = new QuizServer(room, new QuizServer.Assets() {
            public byte[] page() { return page; }
            public byte[] font(String n) { return null; }
        }, true);
        System.out.println("PORT " + srv.start(InetAddress.getLoopbackAddress()));
        System.out.flush();
        List<QuizRoom.Q> qs = new ArrayList<>();
        qs.add(new QuizRoom.Q("كم عدد أضلاع المسدّس؟", new String[]{"أربعة", "خمسة", "ستة", "ثمانية"}, 2));
        qs.add(new QuizRoom.Q("Second?", new String[]{"a", "b", "c", "d"}, 0));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        OutsideRoom link = null;   // «link ws://…» (tests/quiz_crowd.test.mjs): the same room for phones outside the house too
        String l;
        while ((l = in.readLine()) != null) {
            if (l.startsWith("link ")) {
                link = new OutsideRoom(l.substring(5).trim(), srv, OutsideRoom.hello("4321", true, false, false, QuizRoom.both("الأسرع", "Fastest")), System.currentTimeMillis());
                System.out.println("KEY " + link.url().substring(OutsideRoom.PAGE.length())); System.out.flush(); continue;
            }
            switch (l.trim()) {
                case "start6": {
                    List<QuizRoom.Q> six = new ArrayList<>();
                    for (int i = 0; i < 6; i++) six.add(new QuizRoom.Q("سؤال " + i, new String[]{"أ", "ب", "ج", "د"}, i % 4));
                    System.out.println(room.start(six) ? "ok" : "no"); break;
                }
                case "scores": {   // name:score:rank:points of the last question
                    StringBuilder b = new StringBuilder("scores");
                    for (QuizRoom.Player p : room.ranked()) b.append('|').append(p.name).append(':').append(p.score).append(':').append(p.rank).append(':').append(p.lastPoints);
                    System.out.println(b); break;
                }
                case "up": { long end = System.currentTimeMillis() + 15000; while ((link == null || link.state(System.currentTimeMillis()) != OutsideRoom.OPEN) && System.currentTimeMillis() < end) Thread.sleep(30); System.out.println(link != null && link.state(System.currentTimeMillis()) == OutsideRoom.OPEN ? "ok" : "no"); break; }
                case "start": System.out.println(room.start(qs) ? "ok" : "no"); break;
                case "reveal": room.reveal(); System.out.println("ok"); break;
                case "next": room.skipReveal(); System.out.println("ok"); break;
                case "finish": room.finish(); System.out.println("ok"); break;
                case "close": room.close(); System.out.println("ok"); break;
                case "players": System.out.println("players " + room.players().size()); break;
                default: System.out.println("?"); break;
            }
            System.out.flush();
        }
        if (link != null) link.close();
        srv.stop();
    }
}
