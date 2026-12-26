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
        p("R-1074: the row was the tile alone", GamesTile.beside(l(""), 0));
        p("R-1074: beside the one that went", GamesTile.beside(l("a,b"), 0) + " " + GamesTile.beside(l("a,b"), 1) + " " + GamesTile.beside(l("a,b"), 2));
        p("R-1075: taken out of four and it: four stay", GamesTile.floor(l("a,b,c,d"), l("a,b,c,d"), true, 5));
        p("R-1075: a favourite went from the TV: filled as before", GamesTile.floor(l("a,b,c,d"), l("a,b,c,d,e"), true, 5));
        p("R-1075: five and it", GamesTile.floor(l("a,b,c,d,e"), l("a,b,c,d,e"), true, 5));
        p("R-1075: the games turned off: the four stay", GamesTile.floor(l("a,b,c,d"), l("a,@games,b,c,d"), true, 5));
        p("R-1075: never an empty row", GamesTile.floor(l(""), l(""), true, 5));
        p("R-1075: not saved with it yet, and saved with it there", GamesTile.floor(l("a,@games"), l("a,@games"), false, 5) + " " + GamesTile.floor(l("a,@games"), l("a,@games"), true, 5));
        List<String> five = l("a,b,c,d,@games"), ten = l("a,b,c,d,e,f,g,h,i,j");
        p("R-1076: out at the least, an app not", GamesTile.mayGo(five, "@games", 5) + " " + GamesTile.mayGo(five, "a", 5) + " " + GamesTile.mayGo(ten, "a", 5));
        p("R-1076: in beside ten, an app not", GamesTile.mayCome(ten, "@games", 10) + " " + GamesTile.mayCome(ten, "k", 10) + " " + GamesTile.mayCome(l("a,b,c,d,e,f,g,h,i,@games"), "k", 10));
    }
}
