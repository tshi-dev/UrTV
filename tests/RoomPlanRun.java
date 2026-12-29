package sa.urtv.home;
import java.util.*;
/** For tests/one_look_test.py (R-1561): the numbers of the one look's choices (RoomPlan), and the look as it comes against CouchPlan's own. */
public final class RoomPlanRun {
  static String bad = ""; static int n;
  static void is(String at, Object got, Object want) { n++; if (!String.valueOf(want).equals(String.valueOf(got))) bad += "\n  " + at + ": " + got + "  (wanted " + want + ")"; }
  static void ok(String at, boolean b) { is(at, b, true); }
  static void done(String name) { System.out.println((bad.isEmpty() ? "PASS " : "FAIL ") + name + " (" + n + " checks)" + bad); n = 0; bad = ""; }

  public static void main(String[] a) {
    RoomPlan w = RoomPlan.WAS;
    for (float sit : new float[] {1f, 1.13f, 1.25f}) { CouchPlan.sit = sit;
      for (int cards = 0; cards <= 3; cards++) for (int icons = 0; icons <= 16; icons++) is(icons + " icons over " + cards + " cards at " + sit, Arrays.toString(w.tray(Math.max(0, icons - 2), Math.min(2, icons), cards)), Arrays.toString(CouchPlan.tray(icons, cards)));
      is("the icon", w.icon() + " " + w.cell() + " " + w.lift() + " " + w.focus(), CouchPlan.icon() + " " + CouchPlan.icon() + " " + CouchPlan.lift() + " " + CouchPlan.FOCUS); }
    CouchPlan.sit = 1f;
    is("the bar's place", w.trayH() + " " + w.trayBottom() + " " + w.trayX() + " " + w.gap() + " " + w.radius() + " " + w.ring(), CouchPlan.TRAY_H + " " + CouchPlan.TRAY_BOTTOM + " " + CouchPlan.TRAY_X + " " + CouchPlan.ICON_GAP + " " + CouchPlan.ICON_RADIUS + " true");
    for (int h : new int[] {720, 1080, 2160}) for (int aside : new int[] {0, 200}) is("the clock's box at " + h, Arrays.toString(w.clockBox(h * 16 / 9, h, aside)), Arrays.toString(CouchPlan.clockBox(h * 16 / 9, h, aside)));
    for (String none : new String[] {null, "", "new=1;", "line=2;clock=;"}) ok("words this home does not know are the look as it comes: " + none, RoomPlan.of(none).same(w));
    done("nothing chosen: the bar, the icons, the button and the clock are the look's own numbers, at every seat and screen");

    RoomPlan m = RoomPlan.of(RoomPlan.MOVED);
    for (float sit : new float[] {1f, 1.13f, 1.25f}) { CouchPlan.sit = sit;
      for (String icons : new String[] {"", "icons=wide;"}) for (String bar : new String[] {"bar=fit;", "bar=wide;", ""}) for (String line : new String[] {"line=1;", ""}) for (int cards = 0; cards <= 3; cards++) for (int apps = 0; apps <= 20; apps++) {
        RoomPlan r = RoomPlan.of(line + icons + bar); int[] t = r.tray(apps, 2, cards); String at = line + icons + bar + apps + " apps, " + cards + " cards, " + sit;
        ok(at + ": in the middle", Math.abs(t[0] * 2 + t[1] - 1920) <= 1);
        ok(at + ": between the look's two edges", t[0] >= CouchPlan.SIDE && t[1] <= CouchPlan.WIDTH);
        int all = apps * r.cell() + 2 * r.icon() + (apps + 1) * t[2] + 2 * r.trayX();
        ok(at + ": wide is the whole width, fit is no wider than its icons", bar.equals("bar=wide;") ? t[1] == CouchPlan.WIDTH : !bar.equals("bar=fit;") || t[1] == Math.min(CouchPlan.WIDTH, all));
        ok(at + ": the icons spread without a hole", t[2] >= r.gap() && t[2] <= Math.max(r.gap(), CouchPlan.ICON_GAP_MAX)); }
      for (String s : new String[] {"line=1;", ""}) { RoomPlan r = RoomPlan.of(s); float grown = r.icon() * r.focus(), mid = r.trayH() / 2f - r.lift();
        ok("the grown icon stays inside the bar at " + sit + " " + s, mid - grown / 2 >= 0 && mid + grown / 2 <= r.trayH()); } }
    CouchPlan.sit = 1f;
    is("the approved picture's bar", m.trayH() + " " + m.trayBottom() + " " + m.trayX() + " " + m.gap() + " " + m.icon() + " " + m.focus() + " " + m.ring(), "148 32 24 22 108 1.2 false");
    is("the approved picture's button and words", m.button() + " " + m.side() + " " + m.buttonTop() + " " + RoomPlan.WORDS, "80 84 58 30");
    int[] b = m.clockBox(1920, 1080, 0); ok("the natural clock stands clear of the words above it and of the bar", b[1] > RoomPlan.WORDS_MID + RoomPlan.WORDS_PITCH / 2 && b[3] < 1080 - m.trayBottom() - m.trayH());
    for (int top = 0; top <= 1080; top += 20) { int t = CouchPlan.naturalTop(top); ok("the clock over scenery from " + top, t >= CouchPlan.NATURAL_TOP_MIN && t <= CouchPlan.NATURAL_TOP && (t == CouchPlan.NATURAL_TOP_MIN || t + CouchPlan.NATURAL + CouchPlan.FOOT_AIR <= top)); }
    done("the choices: the approved numbers, the bar inside the look's edges with 0 to 20 apps, the clock's foot over the towers");

    is("moved", Arrays.toString(m.on(CouchPlan.NONE, 0, 1)), "[1, 1, 1, -1, 1]");
    is("as it comes, three cards", Arrays.toString(w.on("row", 3, 0)), "[0, 0, 0, -1, 1]"); is("as it comes, one card", Arrays.toString(w.on("row", 1, 0)), "[0, 0, 1, -1, 1]");
    is("all chosen", Arrays.toString(RoomPlan.of("bar=wide;icons=wide;glass=1;").on("row", 1, 2)), "[0, 0, 0, 2, 0]");
    for (int r = 0; r < RoomPlan.ROWS.length; r++) { int k = 0; for (int i = 0; i < RoomPlan.VALUES[r].length; i++) k = Arrays.asList(RoomPlan.VALUES[r]).indexOf(RoomPlan.after(r, k)); is("OK goes round in " + RoomPlan.ROWS[r], k, 0); is("from none", RoomPlan.after(r, -1), RoomPlan.VALUES[r][0]);
      is("a name and a line for each value of " + RoomPlan.ROWS[r], RoomPlan.SAID[r].length + " " + RoomPlan.LINES[r].length, RoomPlan.VALUES[r].length + " " + RoomPlan.VALUES[r].length); }
    done("the box says what is on, and OK goes round every row");
  }
}
