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
        System.exit(failed == 0 ? 0 : 1);
    }
}
