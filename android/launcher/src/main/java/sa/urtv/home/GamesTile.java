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
}
