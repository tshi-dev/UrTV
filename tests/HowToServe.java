package sa.urtv.screensaver;

import java.io.*;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * For tests/howto_phone.test.mjs: the real server on the loopback with the phone page as the TV serves it, the «!» in it, for «الأسرع» (`quiz`) or any other game of the registry.
 * `HowToServe <repo> files <folder>`: no server; howto.js of every game with phones and of every kind of the engine, with its words in it, one file each (tests/howto_pages.test.mjs; the files for urtv.tv/play).
 * `HowToServe <repo> <game> [folder of the web fonts]`; lines on stdin: start, pause, resume, act, wait, nofile, asked (how many times the file was fetched).
 */
public final class HowToServe {
    public static void main(String[] a) throws Exception {
        final Path root = Paths.get(a[0]); final String id = a[1], fonts = a.length > 2 ? a[2] : null; final int[] asked = {0}; final boolean[] gone = {false}, simple = {false};
        final Map<String, String> table = new HashMap<>(); for (File f : new File(a[0], "i18n/en").listFiles()) if (f.getName().endsWith(".tsv")) for (String l : Files.readAllLines(f.toPath())) {   // all of them, as S.java does
             String[] w = l.split("\t"); if (w.length > 1) table.put(w[0], w[1]); }
        final byte[] js = Files.readAllBytes(root.resolve("assets/quiz/howto.js")), html = Files.readAllBytes(root.resolve(id.equals("quiz") ? "assets/quiz/play.html" : "assets/quiz/game.html")), people = Files.readAllBytes(root.resolve("assets/art/people.json"));
        if (id.equals("files")) {
            for (GameRegistry.Game g : GameRegistry.ALL) if (HowToShow.has(g.id)) Files.write(Paths.get(a[2], g.id + ".js"), file(js, g.id, GameHowTo.of(GameRegistry.howto(g.id)), table));
            for (String[] k : HowToScript.KINDS) for (String[] w : HowToScript.WINS) { String e = HowToScript.ENGINE + k[0] + ":" + w[0]; Files.write(Paths.get(a[2], "e-" + k[0] + "-" + w[0] + ".js"), file(js, e, null, table)); }
            return;
        }
        final GameRegistry.Game game = GameRegistry.byId(id); final GameHowTo.Content c = GameHowTo.of(GameRegistry.howto(id));
        final QuizRoom quiz = id.equals("quiz") ? new QuizRoom("4321", System::currentTimeMillis, new Random(1)) : null; final GamePhoneRoom room = quiz == null ? new GamePhoneRoom("4321", System::currentTimeMillis, new Random(1)) : null;
        QuizServer s = new QuizServer(quiz != null ? quiz : room, new QuizServer.Assets() {
            public byte[] page() { return PhoneHowTo.mark(GamePeople.page(html, people, simple[0], quiz != null ? "" : QuizRoom.both(game.name, table.getOrDefault(game.name, game.name))), id); }
            public byte[] font(String n) { try { return fonts == null ? null : Files.readAllBytes(Paths.get(fonts, n + ".woff2")); } catch (IOException e) { return null; } }
            public byte[] picture(String n) { try { return Files.readAllBytes(root.resolve("assets/art/people/" + n)); } catch (IOException e) { return null; } }
            public byte[] howto() { asked[0]++; return gone[0] ? null : file(js, id, c, table); }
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
    static byte[] file(byte[] js, String id, GameHowTo.Content c, Map<String, String> table) { return PhoneHowTo.file(js, id, PhoneHowTo.words(id, c, false, x -> x), PhoneHowTo.words(id, c, true, x -> table.getOrDefault(x, x.matches("(?s).*[\\u0621-\\u064A].*") ? "MISSING " + x : x))); }
}
