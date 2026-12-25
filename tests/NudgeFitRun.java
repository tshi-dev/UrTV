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
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
    }
}
