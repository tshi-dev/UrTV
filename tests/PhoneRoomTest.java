package sa.urtv.screensaver;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** For tests/phone_room_test.py: the party games' phone room (GamePhoneRoom) and the game-only server on a plain JVM. Prints PASS/FAIL lines. */
public final class PhoneRoomTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static long[] now = {1_000_000L};
    static GamePhoneRoom room() { now[0] = 1_000_000L; return new GamePhoneRoom("4321", () -> now[0], new Random(7)); }
    static boolean advance() { now[0] += 1500; return true; }   // the room allows 5 answers a second per phone
    static QuizRoom.Player join(GamePhoneRoom r, String n) { return r.join("4321", n, -1, null).player; }

    /** `serve <page.html>`: the real phone page behind the real server on the loopback, driven by lines on stdin (tests/phone_page.test.mjs):
     *  `start`, `secret <seat> <text>`, `vote <seat>`, `act <seat> <text>`, `wait <seat> <text>`, `reply <seat>` (prints the first answer), `take <seat>`, `count`. */
    private static int[] ints(String s) { if (s.isEmpty()) return new int[0]; String[] v = s.split(","); int[] r = new int[v.length]; for (int i = 0; i < r.length; i++) r[i] = Integer.parseInt(v[i]); return r; }
    static void serve(String pagePath, String peoplePath) throws Exception {
        final byte[] page = Files.readAllBytes(Paths.get(pagePath)), people = peoplePath == null ? null : Files.readAllBytes(Paths.get(peoplePath));
        final GamePhoneRoom r = new GamePhoneRoom("4321", System::currentTimeMillis, new Random(3));
        QuizServer s = new QuizServer(r, new QuizServer.Assets() { public byte[] page() { return GamePeople.page(page, people, r.simple(), QuizRoom.both("دومينو", "Dominoes")); } public byte[] font(String n) { return null; }
            public byte[] picture(String n) { try { return peoplePath == null ? null : Files.readAllBytes(Paths.get(peoplePath).resolveSibling("people").resolve(n)); } catch (IOException e) { return null; } } }, true);
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8"));
        System.out.println("PORT " + s.start(InetAddress.getLoopbackAddress())); System.out.flush();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String l; (l = in.readLine()) != null; ) {
            String[] w = l.split(" ", 3);
            int seat = w.length > 1 && w[1].matches("\\d+") ? Integer.parseInt(w[1]) : 0; String txt = w.length > 2 ? w[2] : "";
            switch (w[0]) {
                case "start": r.start(); break;
                case "secret": r.card(seat, GamePhoneRoom.SECRET, r.name(seat), txt, "note", null, null, -1); break;
                case "vote": r.card(seat, GamePhoneRoom.VOTE, "", "who?", "", r.names().toArray(new String[0]), null, seat); break;
                case "act": r.card(seat, GamePhoneRoom.ACT, "act", txt, "", null, new int[]{0, 1, 2}, -1); break;
                case "order": r.card(seat, GamePhoneRoom.ORDER, "", "order these", "note", new String[]{"first", "second", "third"}, null, -1); break;
                case "wait": r.hold(seat, txt); break;
                case "key": { String[] o = txt.split("~"); r.card(seat, GamePhoneRoom.KEY, o[0], o[1], o[2], o[3].split(","), ints(o[4]), -1, o[5]); break; }   // «الكلمة المخفية»: `<title>~<key>~<note>~<25 words,>~<numbers,>~<x json>`
                case "point": { String[] o = txt.split("~"); r.card(seat, GamePhoneRoom.KEYS, o[0], o[1], o[2], o[3].split(","), java.util.stream.IntStream.range(0, 27).toArray(), -1, o[4]); break; }
                case "turn": r.turn(seat, "دورك", "جاوب بصوت عالي", "الجواب عند", "اسمعوا"); break;
                case "buzz": for (int i = 0; i < r.count(); i++) r.card(i, GamePhoneRoom.ACT, "سؤال", "مين يعرف؟", "", null, new int[]{3}, -1); break;
                case "first": System.out.println("FIRST " + r.firstReplied()); break;
                case "again": r.again(seat, txt); break;
                case "pick": r.card(seat, GamePhoneRoom.PICK, "", "tiles", "note", new String[]{"3|5", "1|1", "6|2"}, new int[]{0, 2}, -1); break;
                case "text": r.card(seat, GamePhoneRoom.TEXT, "", "who?", "", txt.isEmpty() ? new String[]{"one"} : txt.split(","), null, -1); break;
                case "typed": { String[] t = r.typed(seat); System.out.println("TYPED " + (t == null ? "none" : String.join("|", t))); break; }
                case "tiles": case "hold": case "say": case "faces": case "picks": {   // `<title>~<text>~<opts,>~<acts,>~<x json>[~<note>]`: the whole-game cards as the TV writes them
                    String[] f = txt.split("~", -1); String[] o = f[2].isEmpty() ? null : f[2].split(","); int[] ac = f[3].isEmpty() ? null : Arrays.stream(f[3].split(",")).mapToInt(Integer::parseInt).toArray();
                    r.card(seat, w[0].equals("tiles") ? GamePhoneRoom.TILES : w[0].equals("hold") ? GamePhoneRoom.HOLD : w[0].equals("say") ? GamePhoneRoom.SAY : w[0].equals("picks") ? GamePhoneRoom.PICK : GamePhoneRoom.VOTE, f[0], f[1], f.length > 5 ? f[5] : "", o, ac, w[0].equals("faces") ? seat : -1, f[4]); break;
                }
                case "both": {   // `<ar>~<en>~<ar>~<en>~<ar>~<en>`: a title, a line and a button in both languages, as S.p writes them
                    String[] f = txt.split("~", -1); r.card(seat, GamePhoneRoom.SAY, QuizRoom.both(f[0], f[1]), QuizRoom.both(f[2], f[3]), "", new String[] {QuizRoom.both(f[4], f[5])}, new int[] {3}, -1); break;
                }
                case "keys": r.card(seat, GamePhoneRoom.KEYS, "", "المحاولة ٢ من ٦", "", null, java.util.stream.IntStream.range(0, 33).toArray(), -1, txt); break;
                case "more": r.more(seat, txt); break;
                case "ground": if (seat == 1) r.ground(0xFF543521, 0xFF543521); else r.ground(0xFF0C3E2E, 0xFF1B6B50); break;
                case "simple": r.simple(seat == 1); break;
                case "person": System.out.println("PERSON " + GamePeople.IDS[r.person(seat)] + " " + r.color(seat)); break;
                case "state": System.out.println("STATE " + r.stateFor(r.tokenOf(seat), false)); break;
                case "reply": System.out.println("REPLY " + r.reply(seat)); break;
                case "take": System.out.println("TAKE " + r.take(seat)); break;
                case "count": System.out.println("COUNT " + r.count()); break;
                default: break;
            }
            System.out.flush();
        }
        s.stop();
    }

    public static void main(String[] a) throws Exception {
        if (a.length >= 2 && a[0].equals("serve")) { serve(a[1], a.length > 2 ? a[2] : null); return; }
        GamePhoneRoom r = room();
        QuizRoom.Player p0 = join(r, "سارة"), p1 = join(r, "سارة"), p2 = join(r, "Omar");
        check("join: three phones take seats in order, a repeated name gets a number", r.count() == 3 && !p0.name.equals(p1.name) && r.name(2).equals("Omar"));
        check("join: the same phone coming back (its token) keeps its seat", r.join("4321", "x", -1, p1.token).player == p1 && r.count() == 3);
        check("join: a wrong code is refused and five lock joining for a minute",
            "code".equals(r.join("0000", "x", -1, null).error) && r.join("1", "x", -1, null).error != null && r.join("2", "x", -1, null).error != null && r.join("3", "x", -1, null).error != null
            && r.join("4", "x", -1, null).error != null && "locked".equals(r.join("4321", "Zed", -1, null).error));
        now[0] += GamePhoneRoom.LOCK_MS + 1;
        check("join: after the lock the right code works again", r.join("4321", "Zed", -1, null).ok);
        check("join: a name that is a link is refused, an empty one too", "name".equals(r.join("4321", "http://x.y", -1, null).error) && "name".equals(r.join("4321", "  ", -1, null).error));
        GamePhoneRoom full = room();
        for (int i = 0; i < GamePhoneRoom.MAX_PLAYERS; i++) { now[0] += 4000; full.join("4321", "p" + i, -1, null); }
        now[0] += 60000;
        check("join: 12 phones at most", "full".equals(full.join("4321", "late", -1, null).error) && full.count() == 12);

        {   // R-799: the phone's language, whatever the TV's is (docs/GAMES-PHONES.md)
            GamePhoneRoom l = room(); QuizRoom.Player ar = join(l, "سارة"), en = join(l, "Omar"), en2 = join(l, "Omar"); l.start();
            String turn = QuizRoom.both("دورك يا Omar", "Your turn, Omar"), left = QuizRoom.both("باقي ٣", "3 left");
            l.card(0, GamePhoneRoom.TILES, turn, "كم عدد الكواكب؟", left, new String[] {QuizRoom.both("سحب", "Draw"), "سارة"}, null, -1, "{\"b\":" + GamePhoneRoom.esc(QuizRoom.both("تمرير", "Pass")) + "}");
            String a1 = l.stateFor(ar.token, false), e1 = l.stateFor(ar.token, true);
            check("language: the same card is Arabic on a phone in Arabic and English on one in English: the title, the note, a button, and what is drawn besides the words",
                a1.contains("\"title\":\"دورك يا Omar\"") && a1.contains("\"note\":\"باقي ٣\"") && a1.contains("\"سحب\"") && a1.contains("\"b\":\"تمرير\"") && !a1.contains("Your turn") && !a1.contains("Draw")
                && e1.contains("\"title\":\"Your turn, Omar\"") && e1.contains("\"note\":\"3 left\"") && e1.contains("\"Draw\"") && e1.contains("\"b\":\"Pass\"") && !e1.contains("دورك") && !e1.contains("تمرير"));
            check("language: a question and a name stay as they are in both, and nothing of the two halves' marks reaches a phone", a1.contains("كم عدد الكواكب؟") && e1.contains("كم عدد الكواكب؟") && e1.contains("\"سارة\"") && !(a1 + e1).matches("(?s).*[\uE000-\uE002].*"));
            check("language: a text inside another one («الدور: %s») takes the same side, and equal halves are plain text", "Role: the guard".equals(QuizRoom.half(QuizRoom.both("الدور: " + QuizRoom.both("الحارس", "the guard"), "Role: " + QuizRoom.both("الحارس", "the guard")), true)) && "Omar".equals(QuizRoom.both("Omar", "Omar")) && QuizRoom.half(null, true) == null);
            StringBuilder longAr = new StringBuilder(), longEn = new StringBuilder(); for (int i = 0; i < 190; i++) { longAr.append('س'); longEn.append('s'); }
            l.hold(0, QuizRoom.both(longAr.toString(), longEn.toString()));
            check("language: a long line is whole in each (200 letters are counted in the phone's own language, not in the two together)", l.stateFor(ar.token, true).contains(longEn) && l.stateFor(ar.token, false).contains(longAr));
            l.hold(1, QuizRoom.both("تم", "Done")); l.again(1, QuizRoom.both("اكتب رقم فقط", "Numbers only"));
            check("language: also «again», the card that asks once more", l.stateFor(en.token, true).contains("Numbers only") && l.stateFor(en.token, false).contains("اكتب رقم فقط"));
            check("names: the number of a repeated name is in the letters of the name («Omar 2»)", l.name(2).equals("Omar 2") && en2 != null);
            byte[] pg = "x \"@room@\" y".getBytes(StandardCharsets.UTF_8); String two = new String(GamePeople.page(pg, null, false, QuizRoom.both("دومينو", "Dominoes")), StandardCharsets.UTF_8), one = new String(GamePeople.page(pg, null, false, "Link"), StandardCharsets.UTF_8);
            check("the page: the game's name is there in both languages, once when it is the same", two.contains("\"g\":\"دومينو\",\"e\":\"Dominoes\"") && one.contains("\"g\":\"Link\"}"));
        }
        {   // the characters (docs/GAMES-LOOK.md): a choice, a taken one, an older phone without one
            GamePhoneRoom c = room(); QuizRoom.Player x = c.join("4321", "A", 2, null, "reem").player;
            check("character: the one that was chosen sits, and the phone is told its own", c.person(0) == GamePeople.index("reem") && c.stateFor(x.token, false).contains("\"p\":\"reem\""));
            QuizRoom.Result again = c.join("4321", "B", 2, null, "reem");
            check("character: the same one a second time is «taken», no seat is used, and the page learns who is free", !again.ok && "taken".equals(again.error) && c.count() == 1 && c.takenPeople().equals("[\"reem\"]"));
            QuizRoom.Player y = c.join("4321", "B", 2, null, "fahd").player, old = c.join("4321", "Old", 2, null).player, odd = c.join("4321", "Odd", 2, null, "no-such-one").player;
            check("character: an older phone that sends none, or an unknown one, gets a free character, never the computer's", c.count() == 4 && c.person(2) >= 0 && c.person(3) >= 0 && c.person(2) != c.person(3) && c.person(2) != c.person(0) && c.person(2) != c.person(1) && c.person(2) != GamePeople.COMPUTER && c.person(3) != GamePeople.COMPUTER);
            check("character: phones that chose a character get different colours for the simple look; one that chose its colour keeps it", c.color(0) != c.color(1) && c.color(2) == 2);
            int seat1 = c.person(1); c.leave(y.token); QuizRoom.Player taker = c.join("4321", "T", 0, null, "fahd").player;
            check("character: one who left frees it; coming back after someone took it, the same seat and name with a free character", c.person(4) == seat1 && c.join("4321", "", -1, y.token).player == y && c.count() == 5 && c.person(1) != seat1);
            GamePhoneRoom sk = room(); QuizRoom.Player t3 = sk.join("4321", "S", 0, null, "saad.3").player;
            check("skin tone: «saad.3» sits as saad in the third tone, the phone is told so, and saad in another tone is still taken", sk.person(0) == 0 && sk.look(0) == GamePeople.look(0, 3) && sk.stateFor(t3.token, false).contains("\"p\":\"saad.3\"") && "taken".equals(sk.join("4321", "S2", 0, null, "saad.5").error) && sk.takenPeople().equals("[\"saad\"]"));
            check("skin tone: a tone that is not ours is no character's name, and a look goes there and back", GamePeople.index("saad.9") == -1 && GamePeople.index("saad.0") == -1 && GamePeople.index(".3") == -1 && GamePeople.index("") == -1 && GamePeople.tone((String) null) == 0 && GamePeople.who(GamePeople.look(31, 6)) == 31 && GamePeople.tone(GamePeople.look(31, 6)) == 6 && GamePeople.id(GamePeople.look(1, 0)).equals("noura") && GamePeople.look(-1, 2) == -1);
            c.simple(true); String s = c.stateFor(x.token, false); int before = c.person(0); c.simple(false);
            check("simple look: switched while phones are in, the next state says so and the characters are kept for the way back", s.contains("\"sm\":1") && !c.stateFor(x.token, false).contains("\"sm\"") && c.person(0) == before);
            GamePhoneRoom few = room(); few.limit(2); join(few, "1"); QuizRoom.Player two = join(few, "2");
            check("limit: a game for two tells the third phone that the room is full; one of the two may still come back", "full".equals(few.join("4321", "3", -1, null).error) && few.join("4321", "", -1, two.token).ok);
            byte[] page = "x \"@people@\" y \"@room@\" z".getBytes(StandardCharsets.UTF_8), cast = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);
            check("page: the drawings, the look and the game's name are written into it; drawings that could end a script leave it alone, no drawings is no crash",
                new String(GamePeople.page(page, cast, true, "a<b\""), StandardCharsets.UTF_8).equals("x {\"a\":1} y {\"sm\":1,\"g\":\"ab\\\"\"} z") && new String(GamePeople.page(page, "</script>".getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8).contains("@people@") && GamePeople.page(page, null, false, null) != null && GamePeople.page(null, cast, false, null) == null);
            boolean all = true; for (int i = 0; i < 40; i++) all &= GamePeople.seat(i) >= 0 && GamePeople.seat(i) < GamePeople.COMPUTER && GamePeople.bot(i) >= 0 && GamePeople.bot(i) < GamePeople.IDS.length; int[] many = new int[20]; for (int i = 0; i < 20; i++) many[i] = i;
            check("character: any seat number has one, also with everyone taken", all && GamePeople.free(many) >= 0 && GamePeople.index(null) == -1);
        }
        {   // whose phone has the turn when one is not there (PhoneTurn), «بدون كلام» and «على جبيني»
            GamePhoneRoom g = room(); QuizRoom.Player[] p = new QuizRoom.Player[4]; for (int i = 0; i < 4; i++) p[i] = join(g, "P" + i); g.start(); PhoneTurn t = new PhoneTurn(g); List<Integer> four = Arrays.asList(0, 1, 2, 3), odd = Arrays.asList(1, 3);
            check("turn: with everyone there the turns go round", t.next(four, 0) == 0 && t.next(four, 5) == 1 && t.next(odd, 1) == 3);
            g.leave(p[1].token); check("turn: a phone that left has no turn, and one that holds it is given up at once", t.next(odd, 0) == 3 && t.next(odd, 1) == 3 && t.gone(1, now[0]));
            now[0] += GamePhoneRoom.CONNECTED_MS + 1; for (int i : new int[] {0, 2}) g.stateFor(p[i].token, false);
            check("turn: a phone that only sleeps still gets its turn and has a while to wake", t.next(odd, 0) == 3 && !t.gone(3, now[0]) && !t.gone(3, now[0] + PhoneTurn.WAIT_MS - 1));
            check("turn: silent too long, it is passed over from then on", t.gone(3, now[0] + PhoneTurn.WAIT_MS) && t.next(odd, 0) == -1 && t.next(four, 3) == 2);
            g.stateFor(p[3].token, false); check("turn: it answered again: its turns are back, and the wait starts from nothing the next time", !t.gone(3, now[0]) && t.next(odd, 0) == 3 && !t.gone(3, now[0]));
        }
        {   // «الكلمة المخفية»: the captains' phones
            GamePhoneRoom g = room(); QuizRoom.Player[] p = new QuizRoom.Player[7]; for (int i = 0; i < 7; i++) p[i] = join(g, "P" + i); g.start();   // team 0: seats 0 2 4 6, team 1: 1 3 5
            LinkCaptains c = new LinkCaptains(); c.round(); check("R-1327: the captains know which room is theirs: before that nothing is asked of them", !c.in(g)); c.room(g); check("R-1327: and after it", c.in(g)); c.settle(0, now[0]); check("captains: the first phone of each team", c.seat[0] == 0 && c.seat[1] == 1); c.tell(0); c.tell(1);
            now[0] += GamePhoneRoom.CONNECTED_MS + 1; for (int i : new int[] {2, 3, 4, 5, 6}) g.stateFor(p[i].token, false);
            check("captains: a phone that is locked for a moment stays the captain", !c.settle(0, now[0]) && !c.settle(0, now[0] + PhoneTurn.WAIT_MS - 1) && c.seat[0] == 0);
            check("captains: nobody else sees the key while no clue is waited for", !c.settle(-1, now[0] + 10 * PhoneTurn.WAIT_MS) && c.seat[1] == 1);
            check("captains: silent too long with the clue waited for, the next phone of the team takes over", c.settle(0, now[0] + PhoneTurn.WAIT_MS) && c.seat[0] == 2 && c.seat[1] == 1); c.tell(2);
            g.stateFor(p[0].token, false); check("captains: the first one is back: the new captain stays, and whoever saw the key is known (never a guesser again)", !c.settle(0, now[0]) && c.seat[0] == 2 && c.knows(0) && c.knows(2) && !c.knows(4));
            g.leave(p[2].token); check("captains: then the next to give clues is the one who knows the key already, no new guesser is spent", c.settle(0, now[0]) && c.seat[0] == 0);
            g.leave(p[0].token); c.settle(0, now[0]); c.tell(c.seat[0]); boolean third = c.seat[0] == 4; g.leave(p[4].token);
            check("captains: the last one who has not seen the key stays a guesser: the remote gives the clue", third && c.settle(0, now[0]) && c.seat[0] == -1 && !c.settle(0, now[0]) && !c.knows(6));
            g.join("4321", "", -1, p[4].token); check("captains: one who knows the key and comes back is the captain again", c.settle(0, now[0]) && c.seat[0] == 4);
            GamePhoneRoom n = room(); for (int i : new int[] {2, 1, 0, 3, 8, 5}) join(n, "P" + i); n.start(); c.room(n); c.settle(0, now[0]);   // seats: P2 P1 P0 P3 P8 P5
            check("captains: after the remote and back the same people are known by their names", c.knows(0) && c.knows(1) && c.knows(2) && !c.knows(3) && !c.knows(4) && c.seat[0] == 0 && c.seat[1] == 1);
            c.round(); check("captains: a new board, a clean start", !c.knows(0));
        }
        {   // the whole-game cards: a hand of dominoes, a word under the finger, buttons with words
            GamePhoneRoom g = room(); QuizRoom.Player a0 = join(g, "A"), a1 = join(g, "B"); g.start();
            int c0 = g.card(0, GamePhoneRoom.TILES, "t", "", "", null, new int[]{0, 5, 6}, -1, "{\"h\":[[6,4,4],[1,3,3]]}"), c1 = g.card(1, GamePhoneRoom.TILES, "w", "", "", null, null, -1, "{\"h\":[[2,2,0]]}");
            check("tiles: each phone has its own hand and nothing of the other's", g.stateFor(a0.token, false).contains("[6,4,4]") && !g.stateFor(a0.token, false).contains("[2,2,0]") && g.stateFor(a1.token, false).contains("[2,2,0]") && !g.stateFor(a1.token, false).contains("[6,4,4]"));
            check("tiles: a waiting phone cannot play; a tile or an end that is not offered is refused; the first tap counts, a second one at the same time changes nothing",
                "card".equals(g.answer(a1.token, c1, 0, null)) && "card".equals(g.answer(a0.token, c0, 4, null)) && g.answer(a0.token, c0, 5, null) == null && "card".equals(g.answer(a0.token, c0, 6, null)) && g.reply(0) == 5);
            check("rejoin: the phone asleep and back with its token has the same seat and the same hand", advance(9000) && !g.connected(0) && g.join("4321", "", -1, a0.token).player == a0 && g.connected(0) && g.stateFor(a0.token, false).contains("[6,4,4]"));
            check("rejoin: another phone cannot take a seat in play", "closed".equals(g.join("4321", "A", -1, null).error) && "closed".equals(g.join("4321", "A", -1, "guess").error));
            now[0] += 1500; int h0 = g.card(0, GamePhoneRoom.HOLD, "A", "قلم", "", null, null, -1, "{\"o\":0}"); g.card(1, GamePhoneRoom.HOLD, "B", "x", "", null, null, -1, "{\"o\":1}");
            check("hold: only its own word, taken once as seen", g.stateFor(a0.token, false).contains("قلم") && !g.stateFor(a1.token, false).contains("قلم") && !g.stateFor(a0.token, false).contains("\"o\":1") && "card".equals(g.answer(a0.token, h0, 1, null)) && g.answer(a0.token, h0, 0, null) == null && "card".equals(g.answer(a0.token, h0, 0, null)));
            now[0] += 1500; int s0 = g.card(0, GamePhoneRoom.SAY, "t", "", "", new String[]{"q", "done"}, new int[]{12, 9}, -1, "{}");
            check("say: only a button's own number is taken, once; the old card is stale", "stale".equals(g.answer(a0.token, h0, 0, null)) && "card".equals(g.answer(a0.token, s0, 1, null)) && g.answer(a0.token, s0, 9, null) == null && "card".equals(g.answer(a0.token, s0, 12, null)) && g.reply(0) == 9);
        }

        {   // the drawing card
            GamePhoneRoom d = room(); QuizRoom.Player a0 = join(d, "A"), a1 = join(d, "B"); d.start();
            int dc = d.card(0, GamePhoneRoom.DRAW, "ارسم", "وردة", "", null, null, -1); d.card(1, GamePhoneRoom.WAIT, "", "w", "", null, null, -1);
            check("draw: strokes arrive (a stroke, a continuation), and the TV reads them as flat arrays", d.draw(a0.token, dc, "10,20 30,40;5,5 6,6") == null && d.draw(a0.token, dc, "+7,8 9,10") == null && d.strokes(0).size() == 2 && d.strokes(0).get(1).length == 8);
            now[0] += 1100;
            check("draw: a phone without a draw card, a stale card, a wrong token are refused", "stale".equals(d.draw(a1.token, d.stateIdOf(1), "1,1 2,2")) && "stale".equals(d.draw(a0.token, dc + 5, "1,1 2,2")) && "token".equals(d.draw("zz", dc, "1,1 2,2")));
            now[0] += 1100;
            check("draw: a coordinate outside 0 to 1000, a word instead of a number, an empty point: the whole post is refused", "card".equals(d.draw(a0.token, dc, "1,1 1001,2")) && "card".equals(d.draw(a0.token, dc, "1,1 a,2")) && "card".equals(d.draw(a0.token, dc, "1,1  ,2")) && d.strokes(0).size() == 2);
            now[0] += 1100;
            check("draw: «C» clears the drawing", d.draw(a0.token, dc, "C;3,3 4,4") == null && d.strokes(0).size() == 1);
            StringBuilder big = new StringBuilder(); for (int i = 0; i < 501; i++) big.append(i % 1000).append(',').append(i % 1000).append(' ');
            now[0] += 1100;
            check("draw: a post of more than 500 points is refused", "card".equals(d.draw(a0.token, dc, big.toString().trim())));
            int ok = 0; String last = null; for (int i = 0; i < 12; i++) { last = d.draw(a0.token, dc, "1,1 2,2"); if (last == null) ok++; }
            check("draw: at most 8 posts a second per phone", ok <= 8 && "rate".equals(last));
            now[0] += 1100; d.card(0, GamePhoneRoom.DRAW, "ارسم", "نخلة", "", null, null, -1);
            check("draw: a new card starts with a clean board", d.strokes(0).isEmpty());
            GamePhoneRoom q = room(); QuizRoom.Player b0 = join(q, "A"); q.start(); int qc = q.card(0, GamePhoneRoom.DRAW, "", "x", "", null, null, -1); int posts = 0, tot = 0;
            for (int i = 0; i < 400 && tot < 7000; i++) { if (i % 8 == 0) now[0] += 1100; StringBuilder st = new StringBuilder(); for (int k = 0; k < 40; k++) st.append(k).append(',').append(k).append(' '); String e = q.draw(b0.token, qc, st.toString().trim() + ";"); if (e == null) tot += 40; }
            check("draw: 6000 points and 300 strokes are the most one card keeps", q.strokes(0).size() <= 300 && tot <= 6000);
        }

        r = room(); p0 = join(r, "A"); p1 = join(r, "B"); p2 = join(r, "C");
        String lobby = r.stateFor(p0.token, false);
        check("state: in the lobby the phone sees its name and the number of players, no card text", lobby.contains("\"ph\":\"lobby\"") && lobby.contains("\"pl\":3") && lobby.contains("\"text\":\"\""));
        check("state: an unknown token is told so, a left one is told gone", r.stateFor("zzz", false).contains("\"e\":\"token\""));
        r.start();
        check("start: nobody new joins a game in play, a known phone can return", "closed".equals(r.join("4321", "Late", -1, null).error) && r.join("4321", "", -1, p1.token).ok);
        int c0 = r.card(0, GamePhoneRoom.SECRET, "A", "كلمة", "الموضوع", null, null, -1);
        r.card(1, GamePhoneRoom.SECRET, "B", "أنت برا السالفة", "", null, null, -1);
        check("secret: each phone sees only its own card", r.stateFor(p0.token, false).contains("كلمة") && !r.stateFor(p1.token, false).contains("كلمة") && r.stateFor(p1.token, false).contains("برا"));
        check("secret: «شفتها» (0) is taken once; a stale card id is refused", "stale".equals(r.answer(p0.token, c0 - 1, 0, null)) && r.answer(p0.token, c0, 0, null) == null && r.replied(0) && "card".equals(r.answer(p0.token, c0, 0, null)));
        r.hold(2, "انتظر");
        check("wait: a waiting card takes no answer", "card".equals(r.answer(p2.token, r.card(2, GamePhoneRoom.WAIT, "", "x", "", null, null, -1), 0, null)));

        int tid = r.card(1, GamePhoneRoom.TEXT, "", "word?", "", new String[]{"a", "b"}, null, -1);
        check("text: nothing typed is none; a post is cleaned (symbols out, spaces single), kept per field, taken once",
            r.typed(1) == null && r.answer(p1.token, tid, 0, "كلمة!!  طويلة\n") == null && Arrays.equals(r.typed(1), new String[]{"كلمة طويلة", ""}) && "card".equals(r.answer(p1.token, tid, 0, "x")));
        now[0] += 1500;
        int od = r.card(1, GamePhoneRoom.ORDER, "", "order", "", new String[]{"a", "b", "c"}, null, -1);
        check("order: the phone answers once with the numbers of the options in its order (a permutation); a repeat, a missing number, a number out of range, text and an empty post are refused; the TV reads it as one string",
            "card".equals(r.answer(p1.token, od, 0, "0,0,1")) && "card".equals(r.answer(p1.token, od, 0, "0,1")) && "card".equals(r.answer(p1.token, od, 0, "0,1,3")) && "card".equals(r.answer(p1.token, od, 0, "a,b,c")) && "card".equals(r.answer(p1.token, od, 0, null))
            && advance() && "card".equals(r.answer(p1.token, od, 1, "0,1,2")) && r.answer(p1.token, od, 0, "2,0,1") == null && "2,0,1".equals(r.typed(1)[0]) && "card".equals(r.answer(p1.token, od, 0, "0,1,2")));
        now[0] += 1500;
        int tid2 = r.card(1, GamePhoneRoom.TEXT, "", "word?", "", new String[]{"a"}, null, -1);
        check("text: an empty post, a link-long post and the wrong card are refused; a new card forgets the old post", "card".equals(r.answer(p1.token, tid2, 0, "  \n ")) && "card".equals(r.answer(p1.token, tid2, 0, "y".repeat(700))) && "stale".equals(r.answer(p1.token, tid, 0, "x")) && r.typed(1) == null);
        int num1 = r.card(1, GamePhoneRoom.TEXT, "", "how many?", "1 to 6", new String[]{"n"}, null, 1); boolean sent = advance() && r.answer(p1.token, num1, 0, "9") == null;
        r.again(1, "from 1 to 6"); int num2 = r.stateId(1); String st2 = r.stateFor(p1.token, false);
        check("text: a number the game cannot take: the same card comes again as a new one with what is allowed, and the phone answers it", sent && num2 != num1 && r.typed(1) == null && st2.contains("\"text\":\"how many?\"") && st2.contains("\"note\":\"from 1 to 6\"") && st2.contains("\"self\":1")
            && advance() && "stale".equals(r.answer(p1.token, num1, 0, "5")) && r.answer(p1.token, num2, 0, "5") == null && "5".equals(r.typed(1)[0]));
        now[0] += 1500;
        for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
        check("buzzer: nobody is first until a phone presses; the earliest press is first, a later one does not take it over",
            r.firstReplied() == -1 && r.answer(p2.token, r.stateId(2), 3, null) == null && r.firstReplied() == 2 && advance(5) && r.answer(p0.token, r.stateId(0), 3, null) == null && r.firstReplied() == 2);
        // R-1350: the first press is decided once
        now[0] += 1500;
        for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
        r.leave(p2.token); check("buzzer: who pressed first stays first when their phone leaves and comes back, and gets no second press", advance() && r.join(r.code, "x", 0, p2.token).ok && r.answer(p2.token, r.stateId(2), 3, null) == null && r.firstReplied() == 2);
        r.leave(p2.token); check("buzzer: ... also while it is away", advance(5) && r.answer(p0.token, r.stateId(0), 3, null) == null && r.firstReplied() == 2); r.join(r.code, "x", 0, p2.token);
        now[0] += 1500; int was = r.stateId(0); int[] won = new int[3];
        for (int t = 0; t < 6; t++) {
            now[0] += 1500; for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
            r.answer(p0.token, r.stateId(0), 3, null); r.answer(p1.token, r.stateId(1), 3, null); r.answer(p2.token, r.stateId(2), 3, null); int f = r.firstReplied(); won[f]++; if (f != r.firstReplied()) won[f] = 99;
        }
        check("buzzer: on the same millisecond the places take turns, each as often as the others", won[0] == 2 && won[1] == 2 && won[2] == 2);
        check("buzzer: a press for the question before counts for nothing", advance() && "stale".equals(r.answer(p0.token, was, 3, null)));
        r.turn(1, "mine", "todo", "answer with", "rest"); String on = r.stateFor(p1.token, false), off = r.stateFor(p0.token, false);
        check("turn: the phone whose turn it is is lit, every other one names them and has no button; a press changes nothing", on.contains("\"x\":{\"on\":1}") && on.contains("\"title\":\"mine\"") && off.contains("\"by\":{\"n\":" + GamePhoneRoom.esc(r.name(1))) && off.contains("\"acts\":[]")
            && !off.contains("\"on\"") && "card".equals(r.answer(p0.token, r.stateId(0), 3, null)) && "card".equals(r.answer(p1.token, r.stateId(1), 3, null)) && r.firstReplied() == -1);
        now[0] += 1500; r.far(true);
        for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
        now[0] += 2000;
        check("fair: with phones from outside the first press waits a moment; one that was pressed earlier but came later is first",
            r.answer(p0.token, r.stateId(0), 3, null, 5) == null && r.firstReplied() == -1 && advance(200) && r.answer(p2.token, r.stateId(2), 3, null, 350) == null && r.firstReplied() == -1 && advance(250) && r.firstReplied() == 2);
        now[0] += 1500;
        for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
        now[0] += 2000;
        check("fair: no phone can push its press back further than the limit, nor by a number below nothing", r.answer(p0.token, r.stateId(0), 3, null, -9999) == null && r.repliedAt(0) == now[0]
            && r.answer(p2.token, r.stateId(2), 3, null, 999999) == null && r.repliedAt(2) == now[0] - PhoneRoom.AGO_MAX);
        now[0] += 1500;
        for (int i = 0; i < 3; i++) r.card(i, GamePhoneRoom.ACT, "", "buzz", "", null, new int[]{GamePhoneRoom.ACT_BUZZ}, -1);
        check("fair: a press is never earlier than its card", r.answer(p1.token, r.stateId(1), 3, null, 600) == null && r.repliedAt(1) == now[0]);
        r.far(false);
        now[0] += 1500;
        int pk = r.card(2, GamePhoneRoom.PICK, "", "tiles", "", new String[]{"3|5", "1|1", "6|2"}, new int[]{0, 2}, -1);
        check("pick: only a number the card offers is taken, once; the TV reads it", "card".equals(r.answer(p2.token, pk, 1, null)) && "card".equals(r.answer(p2.token, pk, 5, null)) && r.answer(p2.token, pk, 2, null) == null && r.reply(2) == 2 && "card".equals(r.answer(p2.token, pk, 0, null)));
        now[0] += 1500;
        String[] names = {"A", "B", "C"};
        int[] ids = new int[3];
        for (int i = 0; i < 3; i++) ids[i] = r.card(i, GamePhoneRoom.VOTE, "", "مين؟", "", names, null, i);
        now[0] += 1500;
        check("vote: you cannot vote for yourself, a number out of range is refused", "card".equals(r.answer(p0.token, ids[0], 0, null)) && "card".equals(r.answer(p0.token, ids[0], 9, null)) && "card".equals(r.answer(p0.token, ids[0], -1, null)));
        check("vote: one vote counts, a second one on the same card is refused, «ما أدري» is the number after the last name",
            r.answer(p0.token, ids[0], 1, null) == null && "card".equals(r.answer(p0.token, ids[0], 2, null)) && r.reply(0) == 1 && r.answer(p1.token, ids[1], 3, null) == null && r.reply(1) == 3 && r.repliedCount() == 2);
        now[0] += 1500;
        for (int i = 0; i < 6; i++) r.answer(p2.token, ids[2], 0, null);
        check("rate: no more than 5 answers a second from one phone", "rate".equals(r.answer(p2.token, ids[2], 0, null)));

        now[0] += 1500;
        int act = r.card(0, GamePhoneRoom.ACT, "", "وردة", "", null, new int[]{GamePhoneRoom.ACT_OK, GamePhoneRoom.ACT_SKIP}, -1);
        check("act: صح and تخطّي are taken in order, مخالفة (not offered) is refused, take() empties the inbox",
            r.answer(p0.token, act, 0, null) == null && r.answer(p0.token, act, 1, null) == null && "card".equals(r.answer(p0.token, act, 2, null)) && r.take(0).equals(Arrays.asList(0, 1)) && r.take(0).isEmpty());
        r.card(0, GamePhoneRoom.ACT, "", "قلم", "", null, new int[]{0}, -1);
        check("act: a new card drops what the old one had not sent, and the old card id is stale", r.take(0).isEmpty() && "stale".equals(r.answer(p0.token, act, 0, null)));
        check("json: a name with quotes and slashes stays valid JSON text", GamePhoneRoom.class != null && QuizRoom.esc("a\"b\\c").equals("\"a\\\"b\\\\c\""));
        r.stateFor(p0.token, false);
        check("connected: a phone that polled lately is connected, one silent for 6 s is not", r.connected(0) && advance(7000) && !r.connected(0));
        r.leave(p1.token); r.close();
        check("close: a closed room answers closed to every poll", r.stateFor(p0.token, false).contains("closed") && "closed".equals(r.join("4321", "x", -1, null).error));

        // G1 round 2: a phone that left the lobby, the start, and answers to old cards
        GamePhoneRoom f = room(); f.limit(2);
        QuizRoom.Player fa = join(f, "ريم"), fb = join(f, "سعد");
        f.leave(fa.token); now[0] += 1000; QuizRoom.Player fc = join(f, "نورة");
        check("restore: a phone that left does not take its seat back when someone filled the room meanwhile", fc != null && "full".equals(f.join("4321", "ريم", -1, fa.token).error) && f.active() == 2);
        f.leave(fc.token); QuizRoom.Result back = f.join("4321", "ريم", -1, fa.token);
        check("restore: with a place free the same phone gets its own seat again, and one that never left is never refused", back.ok && back.player == fa && f.active() == 2 && f.join("4321", "x", -1, fb.token).ok);
        check("the lobby counts the ones who are here, not the seats that were left", Arrays.equals(f.sitting(), new int[]{0, 1}) && f.count() == 3);
        f.leave(fb.token);
        check("start: too few when the count is taken: null, and the lobby stays", f.start(2, 4) == null && f.phase() == GamePhoneRoom.Phase.LOBBY);
        f.join("4321", "سعد", -1, fb.token); String[] in = f.start(2, 4);
        check("start: the players are the seats that are here, by name and in order; the seats left are gone", in != null && Arrays.equals(in, new String[]{"ريم", "سعد"}) && f.count() == 2 && f.person(1) >= 0);
        f.leave(fa.token);
        check("start: in play the same phone always comes back to its seat", f.join("4321", "ريم", -1, fa.token).ok && f.start(2, 4) == null);
        boolean whole = true;
        for (int k = 0; k < 1500 && whole; k++) {   // phones leave on the server's thread while the TV starts
            final GamePhoneRoom g = room(); final String[] tk = new String[4]; for (int i = 0; i < 4; i++) tk[i] = join(g, "P" + i).token;
            Thread t = new Thread(() -> { g.leave(tk[3]); g.leave(tk[2]); g.leave(tk[1]); }); t.start(); String[] got = g.start(2, 4); t.join();
            whole = got == null ? g.phase() == GamePhoneRoom.Phase.LOBBY && g.active() == 1 : got.length >= 2 && got.length == g.count();
            if (got != null) for (int i = 0; i < got.length; i++) whole &= got[i].equals(g.name(i));
        }
        check("start: 1500 starts with phones leaving at that moment: the names and the seats always agree, never under the minimum", whole);
        now[0] += 5000; int say = f.card(0, GamePhoneRoom.SAY, "", "", "", new String[]{"مرة أخرى"}, new int[]{1}, -1); f.answer(fa.token, say, 1, null);
        check("an answer counts for the card it was given to and for no other: the old «مرة أخرى» plays nothing in the new game", f.reply(0, say) == 1 && f.reply(0, say + 1) == -1 && f.reply(0, 0) == -1
            && f.reply(0, f.card(0, GamePhoneRoom.TILES, "", "", "", null, new int[]{0, 1}, -1)) == -1 && f.reply(0, say) == -1);

        {   // the lobby has no clock while the TV shows its code
            GamePhoneRoom l = room(); now[0] += 60 * 60 * 1000L;
            check("lobby: an hour with the code on the TV, a phone still comes in", l.join("4321", "سارة", -1, null).ok);
            l.shown(false); now[0] += GamePhoneRoom.LOBBY_LIFE_MS; boolean soon = l.join("4321", "نورة", -1, null).ok; l.shown(false); now[0] += 1;
            check("lobby: behind another screen it takes phones for ten minutes and no longer", soon && "closed".equals(l.join("4321", "سعد", -1, null).error));
            l.shown(true); check("lobby: the code is on the TV again: it takes phones again", l.join("4321", "سعد", -1, null).ok);
        }
        // the game-only server answers for a GamePhoneRoom as for the quiz
        GamePhoneRoom sr = room();
        QuizServer s = new QuizServer(sr, new QuizServer.Assets() {
            public byte[] page() { return "<html>game</html>".getBytes(StandardCharsets.UTF_8); }
            public byte[] font(String n) { return null; }
        }, true);
        int port = s.start(InetAddress.getLoopbackAddress());
        try {
            String host = "127.0.0.1:" + port;
            check("server: the page is on /<code> and not on another code", http(host, "GET", "/4321", "").contains("<html>game") && http(host, "GET", "/0000", "").contains("404"));
            String j = http(host, "POST", "/api/join", "c=4321&n=%D8%B3%D8%A7%D8%B1%D8%A9&k=1");
            String tok = j.replaceAll("(?s).*\"t\":\"([a-z0-9]+)\".*", "$1");
            check("server: join over HTTP gives a token and the seat", j.contains("\"ok\":true") && tok.length() == 16 && sr.count() == 1);
            sr.start();
            int id = sr.card(0, GamePhoneRoom.SECRET, "", "سر", "", null, null, -1);
            check("server: the phone reads its card and answers it", http(host, "GET", "/api/state?c=4321&t=" + tok, "").contains("سر")
                && http(host, "POST", "/api/answer", "c=4321&t=" + tok + "&q=" + id + "&a=0").contains("\"ok\":true") && sr.reply(0) == 0);
            sr.close(); s.stopSoon();
            check("server: a room that was closed still tells its phones so", http(host, "GET", "/api/state?c=4321&t=" + tok, "").contains("\"closed\""));
            boolean open = true; long until = System.currentTimeMillis() + QuizServer.BYE_MS + 3000;
            while (open && System.currentTimeMillis() < until) { try { http(host, "GET", "/4321", ""); Thread.sleep(100); } catch (IOException e) { open = false; } }
            check("server: and is gone by itself a moment later", !open);
        } finally { s.stop(); }
        System.out.println(failed == 0 ? "DONE" : "FAILED " + failed);
        if (failed > 0) System.exit(1);
    }
    static boolean advance(long ms) { now[0] += ms; return true; }

    static String http(String host, String method, String path, String body) throws IOException {
        try (Socket c = new Socket()) {
            c.connect(new InetSocketAddress("127.0.0.1", Integer.parseInt(host.substring(host.indexOf(':') + 1))), 2000); c.setSoTimeout(3000);
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            String h = method + " " + path + " HTTP/1.1\r\nHost: " + host + "\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
            OutputStream o = c.getOutputStream(); o.write(h.getBytes(StandardCharsets.ISO_8859_1)); o.write(b); o.flush();
            ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n;
            while ((n = c.getInputStream().read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }
}
