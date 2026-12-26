package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 (the owner, 26 Dec 2026: «the games beside the apps»): «الألعاب» as a tile of the apps row. The saved favourites (Dock's "dock") hold it as
 * "@games" beside the packages and the inputs (InputFav), so it is moved, taken out and hidden as any app is. Until the row is saved once by this
 * version (Dock's "games_tile"), it stands second by itself and nothing is written: a TV that updates finds it there, its own apps in their order, and
 * whoever takes it out or hides it never sees it come back. It does not count against the ten favourites, so it never pushes one out.
 *
 * No Android in here: tests/GamesTileRun.java runs it.
 */
final class GamesTile {
    static final String PKG = "@games";
    /** the tile's ground (R-1072: the quiet dark plum of the picture the owner chose), and of the tile's height: where its picture ends, its name's letters and their middle */
    static final int COLOR = 0xFF2B2440;
    static final float ART = 132f / 170f, NAME = 34f / 170f, MIDDLE = 138f / 170f;

    private GamesTile() {}

    static boolean is(String entry) { return PKG.equals(entry); }

    /** the saved row as this version reads it: with the tile second while the row was never saved with it */
    static List<String> read(List<String> saved, boolean placed) {
        List<String> out = new ArrayList<>(saved);
        if (!placed && !out.contains(PKG)) out.add(Math.min(1, out.size()), PKG);
        return out;
    }

    /** while the row was never saved with it: second of the tiles that show (an app of the list that is not on this TV takes no place) */
    static List<String> second(List<String> shown, boolean placed) {
        List<String> out = new ArrayList<>(shown);
        if (!placed && out.remove(PKG)) out.add(Math.min(1, out.size()), PKG);
        return out;
    }

    /** the row an editor saves while the tile is not there to be seen (the games are off, kids mode): it keeps its place for the day it is back */
    static List<String> keep(List<String> before, List<String> row) {
        List<String> out = new ArrayList<>(row);
        int at = before.indexOf(PKG);
        if (at >= 0 && !out.contains(PKG)) out.add(Math.min(at, out.size()), PKG);
        return out;
    }

    /** how many a row may hold: {@code max} apps and inputs, and this tile beside them */
    static int max(List<String> row, int max) { return max + (row.contains(PKG) ? 1 : 0); }

    /** the fewest tiles the row is filled up to: a row not saved with the tile yet keeps the apps it was filled with */
    static int min(List<String> row, boolean placed, int min) { return min + (!placed && row.contains(PKG) ? 1 : 0); }

    /**
     * R-1075: the same for the row that shows ({@code row}) of the saved one: the tile taken out, hidden or away leaves the row as long as the person
     * made it, no app they never chose comes in its place. A favourite that went from the TV is still topped up, and the row is never empty.
     */
    static int floor(List<String> row, List<String> saved, boolean placed, int min) {
        if (!placed || row.contains(PKG)) return min(row, placed, min);
        int chosen = saved.size() - (saved.contains(PKG) ? 1 : 0);
        return chosen == 0 ? min : Math.min(min, chosen);
    }

    /** may this one of the row be taken out of it (the hold menu and both editors): an app while more than {@code min} are there, this tile always (R-1076) */
    static boolean mayGo(List<String> row, String entry, int min) { return is(entry) || row.size() > min; }

    /** and may this one come in: an app while there is room beside this tile, the tile always */
    static boolean mayCome(List<String> row, String entry, int max) { return is(entry) || row.size() < max(row, max); }

    /** the tile that has the focus once the one at {@code i} is gone from the row; null: none is left (R-1074) */
    static String beside(List<String> row, int i) { return row.isEmpty() ? null : row.get(Math.max(0, Math.min(i - 1, row.size() - 1))); }
}
