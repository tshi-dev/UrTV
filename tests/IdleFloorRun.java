package sa.urtv.screensaver;

/** tests/idle_floor_test.py: IdleFloor (4.4 R-474, Google TV's 6-minute floor) on a plain JVM. One line per case: «ok …» or «BAD …». */
public class IdleFloorRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + n); if (!ok) bad++; }

    public static void main(String[] a) {
        String[] base = {"1", "2", "5", "10", "15", "30"};
        check("another TV: the same list, nothing raised", IdleFloor.offered(base, false) == base && IdleFloor.clamp("1", false).equals("1")
            && !IdleFloor.unavailable("1", false));
        check("a Google TV: 6 is offered in its place, the shorter ones stay listed", String.join(",", IdleFloor.offered(base, true)).equals("1,2,5,6,10,15,30"));
        check("a Google TV: 1, 2 and 5 are unavailable, 6 and up are not", IdleFloor.unavailable("1", true) && IdleFloor.unavailable("5", true)
            && !IdleFloor.unavailable("6", true) && !IdleFloor.unavailable("10", true) && !IdleFloor.unavailable("x", true));
        check("a Google TV: a shorter delay is written as 6 (360000 ms), a longer one as it is", IdleFloor.clamp("1", true).equals("6") && IdleFloor.clamp("5", true).equals("6")
            && IdleFloor.clamp("15", true).equals("15") && Integer.parseInt(IdleFloor.clamp("2", true)) * 60000 == 360000);
        check("the line, plain and short", IdleFloor.LINE.equals("أقل وقت في هالتلفزيون ٦ دقايق") && IdleFloor.LINE.split(" ").length <= 8);
        System.exit(bad == 0 ? 0 : 1);
    }
}
