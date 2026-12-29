package sa.urtv.screensaver;

import sa.urtv.screensaver.games.closest.ClosestGame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** The faults three reviews found in the games before beta 3 (R-1600 to R-1612), as rules on a plain JVM: run by tests/games_fair_test.py. */
public class GamesFairTest {
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }

    static long now = 1_000_000;
    static GamePhoneRoom room(int n) { GamePhoneRoom r = new GamePhoneRoom("0000", () -> now, new Random(4)); for (int i = 0; i < n; i++) r.join("0000", "p" + i, i, null); r.start(); return r; }
    static String typed(String x, int self) { GamePhoneRoom r = room(1); r.card(0, GamePhoneRoom.TEXT, "", "?", "", new String[] {"n"}, null, self); r.answer(r.tokenOf(0), r.stateIdOf(0), 0, x); String[] t = r.typed(0); return t == null ? null : t[0]; }

    public static void main(String[] a) {
        // R-1601: a number is read as it was typed
        check("R-1601: a card for a number keeps the point, the comma and the minus (" + typed("1.5", 1) + " " + typed("٢٫٥", 1) + " " + typed("-4", 1) + ")", "1.5".equals(typed("1.5", 1)) && "٢٫٥".equals(typed("٢٫٥", 1)) && "-4".equals(typed("-4", 1)));
        check("R-1601: a card for words drops them as before", "15".equals(typed("1.5", -1)) && "كلمة".equals(typed("كلمة!", -1)));
        check("R-1601: from the phone to the game: 1.5 is 1.5, 1,000 is a thousand, 12,500.5, 2,5 and 0,125 are what they say", GameEngine.parseNumber(typed("1.5", 1)) == 1.5 && GameEngine.parseNumber(typed("1,000", 1)) == 1000 && GameEngine.parseNumber(typed("١٢،٥٠٠", 1)) == 12500 && GameEngine.parseNumber("12,500.5") == 12500.5 && GameEngine.parseNumber(typed("2,5", 1)) == 2.5 && GameEngine.parseNumber("0,125") == .125 && GameEngine.parseNumber(typed("−4", 1)) == -4);
        check("R-1601: «الأقرب», «أسرع حساب» and «خمّن كم» take whole numbers: 1.5 and 2,5 are asked again, never read as 15 or 25; 86,400 stays", ClosestGame.number(typed("1.5", 1)) == null && ClosestGame.number(typed("2,5", 1)) == null && ClosestGame.number(typed("-5", 1)) == null && ClosestGame.number(typed("86,400", 1)) == 86400 && ClosestGame.number(typed("1,234,567", 1)) == 1234567 && ClosestGame.number(typed("٨٦٬٤٠٠", 1)) == 86400);
        // R-1604: a press that is not named yet
        GamePhoneRoom r4 = room(3); for (int i = 0; i < 3; i++) r4.card(i, GamePhoneRoom.ACT, "", "?", "", null, new int[] {GamePhoneRoom.ACT_BUZZ}, -1);
        boolean none = r4.pressed(); now += 100; r4.answer(r4.tokenOf(2), r4.stateIdOf(2), GamePhoneRoom.ACT_BUZZ, null);
        check("R-1604: a press of the home's own phone, in the moment between two looks of the TV, is a press too", !none && r4.pressed() && r4.firstReplied() == 2);
        // R-1603: the same millisecond is not always the same chair's
        StringBuilder who = new StringBuilder(); boolean same = true;
        for (int q = 0; q < 3; q++) {
            QuizRoom r = new QuizRoom("1234", () -> now, new Random(5)); for (int i = 0; i < 3; i++) { now += 4000; r.join("1234", "p" + i, i, null); }
            List<QuizRoom.Q> qs = new ArrayList<>(); for (int i = 0; i < 4; i++) qs.add(new QuizRoom.Q("q" + i, new String[] {"a", "b", "c", "d"}, i % 4));
            r.goOn(qs, q, new String[] {"p0", "p1", "p2"}, new int[3], 0, true, null, 0); now += 2000; for (QuizRoom.Player p : r.players()) r.answer(p.token, r.index, r.current().correct);
            int first = -1; for (int i = 0; i < 3; i++) if (r.players().get(i).lastPoints == 3) first = i; who.append(first); same &= r.fastest() == r.players().get(first);
        }
        check("R-1603: «الأسرع» after a switch: three right answers in one millisecond: the three points move on with every question, and go to the one the screen names (" + who + ")", who.toString().equals("012") && same);
        GameDef.Def d = new GameDef.Def(); d.id = "x"; d.name = d.line = new GameDef.Text("x", "x"); d.minPlayers = 2; d.maxPlayers = 10; d.rounds = 3; d.seconds = 20; d.points = 3; d.score = "first"; d.items = new ArrayList<>();
        for (int i = 0; i < 3; i++) { GameDef.Item it = new GameDef.Item(); it.t = "tf"; it.tf = true; it.q = new GameDef.Text("q", "q"); d.items.add(it); }
        GameEngine g = new GameEngine(d, d.items, 3, 0, new Random(1), null); who.setLength(0);
        for (int q = 0; q < 3; q++) { for (int p = 0; p < 3; p++) g.answer(p, true, 700); g.reveal(); for (int p = 0; p < 3; p++) if (g.placeOf(p) == 1) who.append(p); g.next(); }
        check("R-1603: the same in a game made of blocks (" + who + ")", who.toString().equals("012"));
        g = new GameEngine(d, d.items, 3, 0, new Random(1), null); g.answer(0, true, 900); g.answer(2, true, 400); g.reveal(); check("R-1603: and who pressed earlier is first, whatever the seat", g.placeOf(2) == 1 && g.placeOf(0) == 2);
        // R-1610: a draw that goes on with more sides than the list of who is level
        boolean whole = true; int first = -2; List<QuizRoom.Q> more = new ArrayList<>(); for (int i = 0; i < 6; i++) more.add(new QuizRoom.Q("q" + i, new String[] {"a", "b", "c", "d"}, 0));
        try { first = new QuizTeams(new int[] {4, 4, 4}, new int[3], 5, 0, new boolean[] {false, true}, 1, more, 0, () -> now).side(); } catch (RuntimeException e) { whole = false; }
        check("R-1610: «الأسرع»: a draw that goes on on the remote with one phone more than when it began does not end the app", whole && first == 1);
        System.exit(failed == 0 ? 0 : 1);
    }
}
