package sa.urtv.screensaver;

import java.io.*;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * For tests/howto_phone.test.mjs: the real server on the loopback with the phone page as the TV serves it, the «!» in it, for «الأسرع» (`quiz`) or «خلية الحروف» (`letter-hive`).
 * `HowToServe <repo> <game> [folder of the web fonts]`; lines on stdin: start, pause, resume, act, wait, nofile, asked (how many times the file was fetched).
 */
public final class HowToServe {
    public static void main(String[] a) throws Exception {
        final Path root = Paths.get(a[0]); final String id = a[1], fonts = a.length > 2 ? a[2] : null; final int[] asked = {0}; final boolean[] gone = {false}, simple = {false};
        final Map<String, String> table = new HashMap<>(); for (String l : Files.readAllLines(root.resolve("i18n/en/saver.tsv"))) { String[] w = l.split("\t"); if (w.length > 1) table.put(w[0], w[1]); }
        final byte[] js = Files.readAllBytes(root.resolve("assets/quiz/howto.js")), html = Files.readAllBytes(root.resolve(id.equals("quiz") ? "assets/quiz/play.html" : "assets/quiz/game.html")), people = Files.readAllBytes(root.resolve("assets/art/people.json"));
        final GameHowTo.Content c = GameHowTo.of(GameRegistry.howto(id));
        final QuizRoom quiz = id.equals("quiz") ? new QuizRoom("4321", System::currentTimeMillis, new Random(1)) : null; final GamePhoneRoom room = quiz == null ? new GamePhoneRoom("4321", System::currentTimeMillis, new Random(1)) : null;
        QuizServer s = new QuizServer(quiz != null ? quiz : room, new QuizServer.Assets() {
            public byte[] page() { return PhoneHowTo.mark(GamePeople.page(html, people, simple[0], quiz != null ? "" : QuizRoom.both("خلية الحروف", "Letter hive")), id); }
            public byte[] font(String n) { try { return fonts == null ? null : Files.readAllBytes(Paths.get(fonts, n + ".woff2")); } catch (IOException e) { return null; } }
            public byte[] howto() { asked[0]++; return gone[0] ? null : PhoneHowTo.file(js, id, PhoneHowTo.words(id, c, false, x -> x), PhoneHowTo.words(id, c, true, x -> table.getOrDefault(x, "MISSING " + x))); }
        }, true);
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8")); System.out.println("PORT " + s.start(InetAddress.getLoopbackAddress()));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String l; (l = in.readLine()) != null; ) {
            switch (l) {
                case "start": if (quiz != null) quiz.start(new ArrayList<>(Arrays.asList(new QuizRoom.Q("سؤال؟", new String[] {"أ", "ب", "ج", "د"}, 1)))); else { room.start(); room.waitAll(QuizRoom.both("شوفوا التلفزيون", "Watch the TV")); } break;
                case "pause": quiz.pause(); break;
                case "resume": quiz.resume(); break;
                case "act": room.card(0, GamePhoneRoom.ACT, "", QuizRoom.both("حرف ن", "Letter P"), "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1); break;
                case "wait": room.waitAll(QuizRoom.both("شوفوا التلفزيون", "Watch the TV")); break;
                case "simple": simple[0] = true; if (quiz != null) quiz.simple(true); else room.simple(true); break;
                case "nofile": gone[0] = true; break;
                default: break;
            }
            System.out.println("asked " + asked[0]);
        }
        System.exit(0);
    }
}
