package sa.urtv.home.tilawah;

/**
 * R-1830: the surah page shows whole rows only. Its cells were 78dp in a room of three and a half of them, so the last row was cut at the bottom. Now the room says how many rows
 * there are and how high a cell is: the count whose cell comes nearest to the wanted height, and no cell lower than its own words. No Android in here (tests/SurahRowsRun.java).
 */
final class SurahRows {
    private SurahRows() { }

    /** {rows, a cell's height} for {@code room} px, {@code gap} px between the rows, a wanted height and the least one (its words, larger with the TV's large letters) */
    static int[] fit(int room, int gap, int want, int least) {
        int low = Math.max(1, least);
        if (room <= low) return new int[] {1, Math.max(1, room)};
        int most = Math.max(1, (room + gap) / (low + gap)), rows = 1;
        for (int n = 2; n <= most; n++) if (Math.abs(cell(room, gap, n) - want) < Math.abs(cell(room, gap, rows) - want)) rows = n;
        return new int[] {rows, cell(room, gap, rows)};
    }

    private static int cell(int room, int gap, int rows) { return (room - (rows - 1) * gap) / rows; }
}
