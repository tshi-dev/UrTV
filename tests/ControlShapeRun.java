package sa.urtv.home;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The one page of «مركز التحكم» (4.4): which block stands where, an older version's arrangement read into it, and the D-pad's arithmetic */
public final class ControlShapeRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }
    static Set<String> set(String... k) { return new LinkedHashSet<>(Arrays.asList(k)); }
    static String j(Collection<String> l) { return String.join(",", l); }

    public static void main(String[] a) {
        Set<String> all = new LinkedHashSet<>(Arrays.asList(ControlShape.BIG));
        all.addAll(Arrays.asList(ControlShape.SMALL));
        Set<String> none = set();
        List<String> own = ControlShape.order("", "");
        check("nothing saved: the approved picture, four large and eight round, in its order",
                j(ControlShape.bigs(own, none, all)).equals("games,matches,saver,settings") && j(ControlShape.first(own, none, all)).equals("net,sound,bluetooth,sleep,speed,city,tv,off"));
        check("…and the rest on the second page", j(ControlShape.rest(own, none, all)).equals("room,adhan,guests,mirror,restart,apps,asleep") && ControlShape.away(own, none, all).isEmpty());
        Set<String> noBluetooth = new LinkedHashSet<>(all);
        noBluetooth.remove("bluetooth");
        check("a TV without Bluetooth: the next one takes its place, never a hole", j(ControlShape.first(own, none, noBluetooth)).equals("net,sound,sleep,speed,city,tv,off,room"));
        Set<String> noSaver = new LinkedHashSet<>(all);
        noSaver.removeAll(set("games", "saver", "settings", "city"));
        check("the screensaver app is not here: the big line is the matches alone", j(ControlShape.bigs(own, none, noSaver)).equals("matches"));

        // ---- what a version before this page left behind
        check("the old panel saved in its own order (nobody moved anything): the picture's order",
                ControlShape.order("", "net,sound,speed,games,city,adhan,tv,restart,apps,saver,black").equals(own) && ControlShape.order(null, ControlShape.OLD_DEFAULT).equals(own) && ControlShape.order("", "net,speed,tv,apps").equals(own));
        List<String> theirs = ControlShape.order("", "tv,games,sound,net,saver,speed,city,adhan,restart,apps");
        check("rows the person had moved keep their order in the rows' places; the others and the large blocks stay where they are: " + j(theirs),
                j(ControlShape.first(theirs, none, all)).equals("tv,sound,bluetooth,sleep,net,speed,city,off") && j(ControlShape.bigs(theirs, none, all)).equals("games,matches,saver,settings"));
        check("…nothing is lost and nothing is there twice", new HashSet<>(theirs).equals(all) && theirs.size() == all.size());
        check("an old list with keys of no block now («ours», «black») or broken words: read without them", new HashSet<>(ControlShape.order("", "ours,tv,black,,x,net")).equals(all));
        Set<String> off = ControlShape.hidden("", "saver,apps,restart,speed,bluetooth,games");
        check("what the person hid stays hidden, a round button and the games too: " + j(off), off.containsAll(set("speed", "bluetooth", "games", "apps", "restart")));
        check("«شاشة التوقف» was off from the start in the old panel, so an old list says nothing about it: its block is there", !off.contains("saver"));
        check("…but hidden on this page it stays hidden", ControlShape.hidden("games,matches", "saver").contains("saver"));
        check("«الإعدادات» can never be hidden", !ControlShape.hidden("", "settings").contains("settings") && !ControlShape.hidden("games", "settings").contains("settings"));
        check("a hidden one is on the second page to be brought back, and on neither page as a working block",
                j(ControlShape.away(own, set("speed", "games"), all)).equals("games,speed") && !ControlShape.first(own, set("speed", "games"), all).contains("speed") && !ControlShape.rest(own, set("speed", "games"), all).contains("speed"));

        // ---- this page's own list
        List<String> moved = ControlShape.swapped(own, "net", "tv");
        check("moving changes places with one other and nothing else", j(ControlShape.first(moved, none, all)).equals("tv,sound,bluetooth,sleep,speed,city,net,off") && ControlShape.swapped(moved, "net", "tv").equals(own));
        check("saved and read again: the same", ControlShape.order(j(moved), "tv,net").equals(moved));
        check("a block newer than the saved list comes after the ones they placed", ControlShape.order("settings,games,net", "").indexOf("sound") > ControlShape.order("settings,games,net", "").indexOf("net") && ControlShape.order("settings,games,net", "").size() == all.size());

        // ---- R-1072: any block in any place
        List<String> mixed = ControlShape.swapped(own, "sleep", "matches");
        check("the first four places are the large ones: the sleep timer moved to the second stands large, the matches round in its place",
                j(ControlShape.bigs(mixed, none, all)).equals("games,sleep,saver,settings") && j(ControlShape.first(mixed, none, all)).equals("net,sound,bluetooth,matches,speed,city,tv,off"));
        check("a large one hidden or not on this TV: the others close up, no round one jumps into its place, and it comes back to where it was",
                j(ControlShape.bigs(own, set("matches"), all)).equals("games,saver,settings") && j(ControlShape.first(own, set("matches"), all)).equals("net,sound,bluetooth,sleep,speed,city,tv,off")
                && j(ControlShape.bigs(own, none, all)).equals("games,matches,saver,settings"));
        boolean twice = true;
        for (String x : own) for (String y : own) { List<String> o = ControlShape.swapped(own, x, y); List<String> seen = new java.util.ArrayList<>(ControlShape.bigs(o, none, all)); seen.addAll(ControlShape.first(o, none, all)); seen.addAll(ControlShape.rest(o, none, all)); twice &= new HashSet<>(seen).equals(all) && seen.size() == all.size(); }
        check("whatever is moved, every block is shown once", twice);

        // ---- the places
        StringBuilder b = new StringBuilder();
        for (int n = 0; n <= 16; n++) b.append(Arrays.toString(ControlShape.lines(n)));
        check("the round buttons: eight to a line at most, the lines within one of each other: " + b, Arrays.equals(ControlShape.lines(8), new int[] {8}) && Arrays.equals(ControlShape.lines(9), new int[] {5, 4})
                && Arrays.equals(ControlShape.lines(3), new int[] {3}) && ControlShape.lines(0).length == 0 && Arrays.equals(ControlShape.lines(16), new int[] {8, 8}));
        int[][] eight = ControlShape.across(new float[] {1, 1, 1, 1, 1, 1, 1, 1}, 1728, 24);
        check("eight round buttons fill the line from edge to edge", eight[0][0] == 0 && eight[7][0] + eight[7][1] == 1728 && eight[0][1] >= 190);
        int[][] four = ControlShape.large(4, 1728, 520, 24);
        check("the picture's places: the games 488, the matches 704 in the middle, the screensaver 300 high over the settings: " + Arrays.deepToString(four),
                Arrays.deepEquals(four, new int[][] {{0, 0, 488, 520}, {512, 0, 704, 520}, {1240, 0, 488, 300}, {1240, 324, 488, 196}}));
        boolean fills = true;
        for (int n = 1; n <= 4; n++) for (int h : new int[] {520, 480}) {
            int[][] at = ControlShape.large(n, 1728, h, 24);
            long area = 0;
            for (int[] x : at) { area += (long) x[2] * x[3]; fills &= x[0] >= 0 && x[1] >= 0 && x[0] + x[2] <= 1728 && x[1] + x[3] <= h; }
            int columns = Math.min(n, 3);
            fills &= at.length == n && area == (1728L - 24 * (columns - 1)) * h - (n == 4 ? 24L * at[3][2] : 0);
        }
        check("fewer large ones close up: whatever is missing, the ones left fill the room with the same gap", fills && ControlShape.large(0, 1728, 520, 24).length == 0);

        // ---- the D-pad
        boolean reach = true, back = true;
        for (int bigs = 0; bigs <= 4; bigs++) for (int n = 0; n <= 8; n++) for (int heads = 0; heads <= 2; heads++) {   // every block of every size of page is reached from every other with the arrows
            List<int[]> all4 = new java.util.ArrayList<>();
            for (int i = 0; i < heads; i++) all4.add(new int[] {980 + i * 484, 53, 460, 104});
            for (int[] x : ControlShape.large(bigs, 1728, 520, 24)) all4.add(new int[] {96 + x[0], 184 + x[1], x[2], x[3]});
            float[] w = new float[n];
            Arrays.fill(w, 1f);
            for (int[] x : ControlShape.across(w, 1728, 24)) all4.add(new int[] {96 + x[0], 766, x[1], 220});
            all4.add(new int[] {1600, 986, 224, 52});   // «المزيد»
            int[][] at = all4.toArray(new int[0][]);
            for (int from = 0; from < at.length; from++) {
                Set<Integer> seen = new HashSet<>();
                java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
                q.add(from);
                while (!q.isEmpty()) {
                    int p = q.poll();
                    if (!seen.add(p)) continue;
                    for (int d = 0; d < 4; d++) { int to = ControlShape.to(at[p], at, d); if (to >= 0) q.add(to); back &= to != p; }
                }
                reach &= seen.size() == at.length;
            }
        }
        check("every block is reached from every other with the arrows, for 0 to 4 large, 0 to 8 round and 0 to 2 notices", reach && back);
        int[][] page = {{96, 184, 488, 520}, {608, 184, 704, 520}, {1336, 184, 488, 300}, {1336, 508, 488, 196}, {96, 766, 195, 220}, {1605, 766, 195, 220}};
        check("the arrows as the picture is seen: from the games on to the matches, then the screensaver, down the settings, from there back to the matches; down from the games the first round one, from the settings the last; nothing wraps",
                ControlShape.to(page[0], page, ControlShape.AFTER) == 1 && ControlShape.to(page[1], page, ControlShape.AFTER) == 2 && ControlShape.to(page[2], page, ControlShape.DOWN) == 3 && ControlShape.to(page[3], page, ControlShape.BEFORE) == 1
                && ControlShape.to(page[0], page, ControlShape.DOWN) == 4 && ControlShape.to(page[3], page, ControlShape.DOWN) == 5 && ControlShape.to(page[0], page, ControlShape.BEFORE) == -1 && ControlShape.to(page[2], page, ControlShape.UP) == -1);
        check("the adhan comes up beside the title in its last hour, not before and not after it", ControlShape.adhanNear(3_600_000, 1) && !ControlShape.adhanNear(3_600_000 + 5, 1) && !ControlShape.adhanNear(5, 5) && !ControlShape.adhanNear(0, 5));
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
