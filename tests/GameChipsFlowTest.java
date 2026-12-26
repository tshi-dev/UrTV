package sa.urtv.screensaver;

/** The mode row of the older games («كيف تلعبون؟»): first, kept per game, and the rows that do not apply with phones are skipped by the focus (no Android: GameChips only). */
public class GameChipsFlowTest {
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }

    static GameChips game() {
        GameChips c = new GameChips();
        c.add("rounds", "r", new String[] {"3", "5"}, 1).add("players", "p", new String[] {"3", "4", "5"}, 1).add("laps", "l", new String[] {"1", "2"}, 0).add("phones", "m", new String[] {"remote", "phones"}, 0);
        return c;
    }
    public static void main(String[] a) {
        GameChips c = game();
        c.first("phones");
        check("the mode row moves to the top", c.rows.get(0).key.equals("phones") && c.rows.size() == 4);
        check("the save is keyed, so the order does not matter: an old save loads into the new order", cLoads());
        c.row = c.rows.size();
        check("with the remote all rows are shown", c.shown().size() == 4);
        c.hide("players", true);
        check("a hidden row is not shown", c.shown().size() == 3 && !c.shown().contains(c.rows.indexOf(c.get("players"))));
        c.row = 0; c.col = 0;
        check("down from the mode row skips the hidden row", c.move(0, 1) && c.rows.get(c.row).key.equals("rounds") && c.move(0, 1) && c.rows.get(c.row).key.equals("laps"));
        check("up from the row after the hidden one skips it too", c.move(0, -1) && c.rows.get(c.row).key.equals("rounds") && c.move(0, -1) && c.row == 0);
        c.row = c.rows.size() - 1; c.move(0, 1);
        check("the start button is always reached", c.onButton());
        c.hide("players", false);
        check("shown again with the remote", c.shown().size() == 4);
        c.hasHelp = true; c.row = 0; c.hide("phones", false);
        check("up from the first shown row reaches the «!» when the first row is the mode row", c.move(0, -1) && c.help);
        GameChips d = game(); d.first("phones"); d.hide("phones", true); d.row = 1; d.hasHelp = true;
        check("a hidden first row: up from the first shown row reaches the «!»", d.move(0, -1) && d.help);
        // R-1052: a row that does not apply keeps its place and says why, so the page's measure is the same whatever is picked
        GameChips p = game(); p.first("phones"); int all = p.places().size();
        p.hide("players", true, "as many as the phones");
        check("R-1052: a hidden row with its words keeps its place: as many places as before, the same row in each", all == 4 && p.places().size() == 4 && p.places().equals(java.util.Arrays.asList(0, 1, 2, 3)) && p.shown().size() == 3);
        p.row = 1; p.col = 0;
        check("R-1052: and the focus still passes over it", p.move(0, 1) && p.rows.get(p.row).key.equals("laps") && p.move(0, -1) && p.rows.get(p.row).key.equals("rounds"));
        p.hide("players", false, "as many as the phones"); check("R-1052: back with the remote: its chips stand there again", p.places().size() == 4 && p.shown().size() == 4);
        GameChips t = new GameChips(); t.add("clips", "a", new String[] {"5", "10"}, 0).add("each", "b", new String[] {"3", "5"}, 0).add("time", "c", new String[] {"1", "2"}, 0);
        t.hide("clips", false); t.hide("each", true); java.util.List<Integer> one = t.places(); t.hide("clips", true); t.hide("each", false);
        check("R-1052: two rows that take turns stand in one place", one.equals(java.util.Arrays.asList(0, 2)) && t.places().equals(java.util.Arrays.asList(1, 2)));
        // R-1053: a number this way of playing never has is not drawn and not reached
        GameChips o = game(); o.offer("players", 0, 0); o.row = 1; o.col = 0;
        check("R-1053: a number that is not offered now is not there: the arrow stops at the last one offered", o.get("players").end == 1 && !o.move(1, 0) && o.picked("players") == 0);
        o.offer("players", 0, 2); check("R-1053: and it is there again when it is offered", o.get("players").end == 3 && o.move(1, 0) && o.move(1, 0) && !o.move(1, 0) && o.pick() && o.picked("players") == 2);
        o.offer("players", 0, 1); check("R-1053: what was picked and is not offered any more falls back to one that is", o.picked("players") == 0 && !o.get("players").off[0]);
        o.offer("players", 1, 2); check("R-1053: the first ones missing stand dashed, so no chip changes its place, and the pick is one that is offered", o.get("players").end == 3 && o.get("players").off[0] && o.picked("players") == 1);
        System.out.println(failed == 0 ? "ok" : "failed");
        System.exit(failed == 0 ? 0 : 1);
    }
    static boolean cLoads() {
        GameChips c = game(); c.first("phones"); c.load("rounds=0;players=2;laps=1;phones=1");
        return c.picked("rounds") == 0 && c.picked("players") == 2 && c.picked("laps") == 1 && c.picked("phones") == 1 && c.save().startsWith("phones=1;");
    }
}
