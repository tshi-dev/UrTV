package sa.urtv.home;

/**
 * 4.4 beta 4 (a user: the «كل التطبيقات» grid was cut at the top): the rows a key brings are whole, the focused one and every one over it: a grid of any height showed the row
 * above the focused one cut in half once it scrolled (it scrolls a row at a time with the keys). R-778: the room that is left under the whole rows is not an empty band any more;
 * the next row looks in there, cut by the sheet's own edge, so that everybody sees there is more. No Android in here (tests/GridFitRun.java).
 */
final class GridFit {
    private GridFit() { }

    /**
     * {the grid's height, its padding at the foot} for {@code room} px of box and {@code rows} rows of {@code cell} px with {@code gap} between them. All the rows and {@code padBottom}
     * when they fit; else whole rows, and a quarter to a half of the next one, drawn in the padding: a list of keys keeps the focused row over its padding.
     */
    static int[] sheet(int room, int cell, int gap, int padTop, int padBottom, int rows) {
        if (cell <= 0 || room <= 0) return new int[] {Math.max(0, room), padBottom};
        long all = padTop + (long) rows * cell + (rows - 1L) * gap + padBottom;
        if (all <= room) return new int[] {(int) all, padBottom};
        int whole = Math.max(1, (room - padTop - cell / 4) / (cell + gap)), end = padTop + whole * cell + (whole - 1) * gap;
        int next = Math.min(Math.max(0, room - end), gap + cell / 2);
        return new int[] {end + next, next};
    }
}
