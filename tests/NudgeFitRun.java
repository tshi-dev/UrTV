package sa.urtv.home;

/** R-978: the notice strip between the open row of buttons and the weather (tests/home_nudge_test.py) */
public class NudgeFitRun {
    static int failed;
    static void ok(String n, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + n); if (!b) failed++; }
    public static void main(String[] a) {
        // the fake TVs' own pictures (round 37), px of 1920: the row open, the weather at the other end
        float[] ar = {202, 974}, arT = {1544, 1798}, en = {1186, 1698}, enT = {122, 428};
        float r1 = NudgeFit.room(ar, arT, 1920, 96, 16), r2 = NudgeFit.room(en, enT, 1920, 96, 16);
        ok("Arabic tvOS: the room is what lies between the two, 16 beside each", r1 == 1544 - 974 - 32);
        ok("English tvOS, mirrored", r2 == 1186 - 428 - 32);
        ok("no weather: up to the edge", NudgeFit.room(ar, null, 1920, 96, 16) == 1920 - 96 - 974 - 16);
        ok("Arabic tvOS: the city question does not fit whole any more, its words go on two lines", NudgeFit.pick(NudgeFit.WHOLE, r1, 566, 316, 250, true) == NudgeFit.SHORT);
        ok("English in large letters: whole is 768 of 726", NudgeFit.pick(NudgeFit.WHOLE, r2, 768, 500, 330, true) == NudgeFit.SHORT);
        ok("less room: the button says it all", NudgeFit.pick(NudgeFit.WHOLE, 400, 768, 500, 330, true) == NudgeFit.BUTTONS);
        ok("words that are needed go under the row", NudgeFit.pick(NudgeFit.WHOLE, 400, 768, 500, 330, false) == NudgeFit.UNDER);
        ok("not even the buttons fit: under the row", NudgeFit.pick(NudgeFit.WHOLE, 200, 768, 500, 330, true) == NudgeFit.UNDER);
        ok("the row closes: it stays as short as it was, no jumping", NudgeFit.pick(NudgeFit.BUTTONS, 1200, 768, 500, 330, true) == NudgeFit.BUTTONS);
        ok("room enough: as it always was", NudgeFit.pick(NudgeFit.WHOLE, 900, 768, 500, 330, true) == NudgeFit.WHOLE);
        boolean clear = true;
        for (int room = 0; room < 1500; room += 7) {   // whatever the room: what is picked fits in it, or stands under the row
            int how = NudgeFit.pick(NudgeFit.WHOLE, room, 768, 500, 330, room % 2 == 0);
            float w = how == NudgeFit.WHOLE ? 768 : how == NudgeFit.SHORT ? 330 + 500 * NudgeFit.HALF : how == NudgeFit.BUTTONS ? 330 : 0;
            clear &= w <= room;
        }
        ok("never wider than its room", clear);
        // R-1364: the arrows between the row of buttons and the strip, both ways and both languages
        float[] x = {100, 150, 200, 250};
        boolean[] all = {true, true, true, true}, closed = {false, true, true, false}, none = new boolean[4];
        ok("R-1364: ◀ comes in at the rightmost button that can take it, ▶ at the leftmost", NudgeFit.door(x, all, false) == 3 && NudgeFit.door(x, all, true) == 0 && NudgeFit.door(x, closed, false) == 2 && NudgeFit.door(x, closed, true) == 1);
        ok("R-1364: none can: nowhere", NudgeFit.door(x, none, true) == -1 && NudgeFit.door(new float[0], new boolean[0], false) == -1);
        ok("R-1364: Arabic (the row at the left): ◀ from the strip, ▶ from the row", NudgeFit.toward(true, true, false) && !NudgeFit.toward(true, true, true) && NudgeFit.toward(false, true, true) && !NudgeFit.toward(false, true, false));
        ok("R-1364: English (the row at the right): the other way round", NudgeFit.toward(true, false, true) && !NudgeFit.toward(true, false, false) && NudgeFit.toward(false, false, false) && !NudgeFit.toward(false, false, true));
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
    }
}
