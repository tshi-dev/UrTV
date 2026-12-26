package sa.urtv.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** For tests/games_tile_test.py: GamesTile's rules, one "name<TAB>got" line per check. */
public final class GamesTileRun {
    private static List<String> l(String csv) { return csv.isEmpty() ? new ArrayList<>() : Arrays.asList(csv.split(",")); }
    private static void p(String name, Object got) { System.out.println(name + "\t" + (got instanceof List ? String.join(",", (List<String>) got) : String.valueOf(got))); }

    public static void main(String[] args) {
        p("an update: second, the others in their order", GamesTile.read(l("a,b,c"), false));
        p("an empty row", GamesTile.read(l(""), false));
        p("saved with it: where it was left", GamesTile.read(l("a,b,@games,c"), true));
        p("taken out: never again", GamesTile.read(l("a,b,c"), true));
        p("read twice", GamesTile.read(GamesTile.read(l("a,b"), false), false));
        p("the first app is not on this TV", GamesTile.second(l("@games,b,c"), false));
        p("moved by the person: not touched", GamesTile.second(l("a,b,@games"), true));
        p("saved while it cannot be seen", GamesTile.keep(l("a,@games,b"), l("b,a")));
        p("saved while it cannot be seen, a shorter row", GamesTile.keep(l("a,b,c,@games"), l("a")));
        p("nothing to keep", GamesTile.keep(l("a,b"), l("b,a")));
        p("ten apps and it", GamesTile.max(l("a,@games"), 10) + " " + GamesTile.max(l("a"), 10));
        p("the fewest", GamesTile.min(l("a,@games"), false, 5) + " " + GamesTile.min(l("a,@games"), true, 5) + " " + GamesTile.min(l("a"), false, 5));
    }
}
