package sa.urtv.home;

/**
 * 4.4 (a report: «the focus jumps and another app opens»): when the favourites and the grid are built again (a package update, the favourites' retry
 * after a start, a look switch), the focus goes back to the same app, by its package. The tiles get new view ids at each build, so a restore by the
 * old id always missed and the focus fell to the first favourite: the person's next OK opened another app. Plain Java (tests/FocusKeepRun.java).
 */
final class FocusKeep {
    private FocusKeep() { }

    /**
     * The package to give the focus back to after the rebuild: one already asked for (after an edit or «إضافة إلى المفضلة») wins; else the app that has the
     * focus now, but only once the person has moved since Home (Home puts the focus on the first app on purpose); null: the first favourite as before.
     */
    static String keep(boolean keyedSinceHome, String focusedPkg, String asked) {
        if (asked != null) return asked;
        return keyedSinceHome ? focusedPkg : null;
    }

    /**
     * R-1023: the bar at the top asks something and has the focus: a row that is built again (favourites that came late after a start) leaves it there. The first row of a start takes it as
     * always, but not from the question whether the TV shall open on UrTV: an OK meant for its answer opened the first app.
     */
    static boolean bar(boolean barFocused, boolean asksHome, boolean rowThere) { return barFocused && (asksHome || rowThere); }

    /** R-768: an app whose tile is only in the grid is not given the focus while the home shows no grid (Android gives it to a tile nobody sees); null: the first favourite */
    static String seen(String pkg, boolean inRow, boolean gridShown) { return inRow || gridShown ? pkg : null; }
}
