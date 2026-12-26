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
        check("nothing saved: the approved picture, four big and eight small, in its order",
                j(ControlShape.bigs(own, none, all)).equals("games,matches,saver,settings") && j(ControlShape.first(own, none, all)).equals("net,sound,bluetooth,sleep,speed,city,tv,off"));
        check("…and the rest on the second page", j(ControlShape.rest(own, none, all)).equals("adhan,mirror,restart,apps") && ControlShape.away(own, none, all).isEmpty());
        Set<String> noBluetooth = new LinkedHashSet<>(all);
        noBluetooth.remove("bluetooth");
        check("a TV without Bluetooth: the next one takes its place, never a hole", j(ControlShape.first(own, none, noBluetooth)).equals("net,sound,sleep,speed,city,tv,off,adhan"));
        Set<String> noSaver = new LinkedHashSet<>(all);
        noSaver.removeAll(set("games", "saver", "settings", "city"));
        check("the screensaver app is not here: the big line is the matches alone", j(ControlShape.bigs(own, none, noSaver)).equals("matches"));

        // ---- what a version before this page left behind
        check("the old panel saved in its own order (nobody moved anything): the picture's order",
                ControlShape.order("", "net,sound,speed,games,city,adhan,tv,restart,apps,saver,black").equals(own) && ControlShape.order(null, ControlShape.OLD_DEFAULT).equals(own) && ControlShape.order("", "net,speed,tv,apps").equals(own));
        List<String> theirs = ControlShape.order("", "tv,games,sound,net,saver,speed,city,adhan,restart,apps");
        check("rows the person had moved keep their order in the rows' places; the round buttons and the big blocks stay where they are: " + j(theirs),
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

        // ---- the lines
        StringBuilder b = new StringBuilder();
        for (int n = 0; n <= 16; n++) b.append(Arrays.toString(ControlShape.lines(n)));
        check("the small blocks: four to a line at most, the lines within one of each other: " + b, Arrays.equals(ControlShape.lines(8), new int[] {4, 4}) && Arrays.equals(ControlShape.lines(7), new int[] {4, 3})
                && Arrays.equals(ControlShape.lines(5), new int[] {3, 2}) && Arrays.equals(ControlShape.lines(4), new int[] {4}) && ControlShape.lines(0).length == 0 && ControlShape.lines(16).length == 4);
        boolean fills = true;
        for (float[] w : new float[][] {{1.55f, 1, 1, 1}, {1, 1, 1}, {1.55f, 1}, {1}, {1, 1, 1, 1}}) {
            int[][] at = ControlShape.across(w, 1728, 24);
            fills &= at[0][0] == 0 && at[at.length - 1][0] + at[at.length - 1][1] == 1728;
            for (int i = 1; i < at.length; i++) fills &= at[i][0] == at[i - 1][0] + at[i - 1][1] + 24 && at[i][1] >= 200;
        }
        check("a line closes up: whatever is missing, the ones left fill it from edge to edge with the same gap", fills);
        int[][] big = ControlShape.across(new float[] {1.55f, 1, 1, 1}, 1728, 24);
        check("the picture's widths: the games 564, the others 364", big[0][1] == 564 && big[1][1] == 364 && big[3][1] == 364);

        // ---- the D-pad
        boolean reach = true;
        for (int bigs = 1; bigs <= 4; bigs++) for (int n = 1; n <= 8; n++) {   // every block of every size of page is reached from the first with the arrows
            java.util.List<int[][]> lines = new java.util.ArrayList<>();
            float[] w = new float[bigs];
            for (int i = 0; i < bigs; i++) w[i] = i == 0 ? 1.55f : 1f;
            lines.add(ControlShape.across(w, 1728, 24));
            for (int c : ControlShape.lines(n)) { float[] s = new float[c]; Arrays.fill(s, 1f); lines.add(ControlShape.across(s, 1728, 24)); }
            lines.add(new int[][] {{1500, 228}});   // «المزيد»
            Set<String> seen = new HashSet<>();
            java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
            q.add(new int[] {0, 0});
            while (!q.isEmpty()) {
                int[] p = q.poll();
                if (!seen.add(p[0] + ":" + p[1])) continue;
                int[][] line = lines.get(p[0]);
                if (p[1] > 0) q.add(new int[] {p[0], p[1] - 1});
                if (p[1] < line.length - 1) q.add(new int[] {p[0], p[1] + 1});
                if (p[0] > 0) q.add(new int[] {p[0] - 1, ControlShape.near(line[p[1]], lines.get(p[0] - 1))});
                if (p[0] < lines.size() - 1) q.add(new int[] {p[0] + 1, ControlShape.near(line[p[1]], lines.get(p[0] + 1))});
            }
            int count = 0;
            for (int[][] l : lines) count += l.length;
            reach &= seen.size() == count;
        }
        check("every block is reached from the first one with the arrows, for 1 to 4 big and 1 to 8 small", reach);
        int[][] four = ControlShape.across(new float[] {1, 1, 1, 1}, 1728, 24);
        check("down from the games is the first small block, down from the settings the last", ControlShape.near(big[0], four) == 0 && ControlShape.near(big[3], four) == 3);
        check("the adhan comes up beside the title in its last hour, not before and not after it", ControlShape.adhanNear(3_600_000, 1) && !ControlShape.adhanNear(3_600_000 + 5, 1) && !ControlShape.adhanNear(5, 5) && !ControlShape.adhanNear(0, 5));
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
        if (failed != 0) System.exit(1);
    }
}
