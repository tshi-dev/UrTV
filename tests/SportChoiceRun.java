package sa.urtv.home;

/** tests/football_test.py: «الملعب»'s menu (R-1098), what it keeps and which lines a card has. Prints PASS/FAIL lines. */
public class SportChoiceRun {
    private static void check(String name, boolean ok, Object got) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + got)); }
    private static String m(String card, String hidden, int leagues, boolean part, boolean off) { return SportChoice.menu(card, hidden, leagues, part, off).toString(); }

    public static void main(String[] a) {
        check("R-1098 nothing kept: no card hidden, no league", SportChoice.hidden(null).isEmpty() && SportChoice.hidden("").isEmpty() && SportChoice.league(null).isEmpty(), "");
        check("R-1098 only the two side cards can be hidden, never the big game, whatever was kept", SportChoice.hidden("mt,tb,x,lv,tb").equals("lv,tb") && SportChoice.hidden("mt").isEmpty() && SportChoice.hidden("lv');x('").isEmpty(), SportChoice.hidden("mt,tb,x,lv,tb"));
        check("R-1098 hidden and brought back, one without the other", SportChoice.with("", "tb", true).equals("tb") && SportChoice.with("tb", "lv", true).equals("lv,tb") && SportChoice.with("lv,tb", "tb", false).equals("lv") && SportChoice.with("lv", "lv", false).isEmpty(), SportChoice.with("lv,tb", "tb", false));
        check("R-1098 a league is a number", SportChoice.league("4668").equals("4668") && SportChoice.league("4668','x").isEmpty() && SportChoice.league("12345678").isEmpty(), "");
        check("R-1098 the big game: another team, the next prayer; it is never hidden", m("mt", "", 3, true, false).equals("[1, 6]") && m("mt", "", 3, true, true).equals("[1, 7]") && m("pk", "", 3, false, false).equals("[1]"), m("mt", "", 3, true, false));
        check("R-1098 the side cards: hide; the table its league too, when there is more than one", m("lv", "", 3, true, false).equals("[2]") && m("tb", "", 3, true, false).equals("[3, 2]") && m("tb", "", 1, true, false).equals("[2]"), m("tb", "", 3, true, false));
        check("R-1098 what is hidden comes back from every card that is left", m("mt", "lv,tb", 3, true, false).equals("[1, 4, 5, 6]") && m("tb", "lv", 3, true, false).equals("[3, 2, 4]") && m("lv", "tb", 3, true, false).equals("[2, 5]"), m("mt", "lv,tb", 3, true, false));
    }
}
