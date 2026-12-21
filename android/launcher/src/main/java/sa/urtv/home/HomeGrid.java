package sa.urtv.home;

/**
 * docs/design/LAYOUT.md §1: the one grid of the home at 1920x1080, in 1080p px (FavBar.px scales them to the screen's height). Every block of the
 * home starts on EDGE and ends on 1920 - EDGE: the quick buttons' panel, the greeting, the side cards, the strip of cards, the classic cards, the dock.
 * Between them twelve columns of 114 with gutters of 28 (12 x 114 + 11 x 28 = 1676, the dock's own width). A card is three columns wide (398): the
 * side column and each slot of the strip beside it. No Android in here: tests/HomeGridRun.java and tests/layout_grid_test.py check the numbers.
 */
final class HomeGrid {
    private HomeGrid() { }

    /** the content's edge from each side: inside the 5 % overscan area (96) with 26 to spare for a focus ring; the dock's FavBar.SIDE */
    static final int EDGE = FavBar.SIDE;
    static final int WIDTH = 1920 - 2 * EDGE;
    static final int COLS = 12, COL = 114, GUTTER = 28;
    /** the vertical rhythm: 24 between cards in a column, 32 between rows (the strip and the dock, the buttons and the column) */
    static final int GAP = 24, ROW_GAP = 32;
    /** a card's corners, its inner padding, and the room the page keeps round a focused card (none: the focus is a ring inside its edge) */
    static final int RADIUS = 24, PAD = 24;   // GlassStyle.RADIUS_OUTER
    /** «كنبة»'s side column: the first three columns */
    static final int SIDE_COLS = 3;

    /** the left edge of column {@code i} (0 is the screen's left), 1080p px */
    static int colX(int i) { return EDGE + i * (COL + GUTTER); }

    /** the width of {@code n} columns and the gutters between them */
    static int span(int n) { return n * COL + Math.max(0, n - 1) * GUTTER; }

    /** «كنبة»: the side column, x and width (1080p px) */
    static int sideX() { return EDGE; }
    static int sideW() { return span(SIDE_COLS); }

    /** the strip of cards: {x, width} in 1080p px; beside the side column it starts at the column after it, else it is the whole width */
    static int[] strip(boolean besideColumn) {
        return besideColumn ? new int[] {colX(SIDE_COLS), span(COLS - SIDE_COLS)} : new int[] {EDGE, WIDTH};
    }

    /** «كنبة»'s shelf (LAYOUT.md §2): the line the strip and the side column both end on: ROW_GAP above the dock, and never lower than the icons' row's
     *  room for its focus (CardBox.APPS_FOCUS_TOP - GAP_APPS, 782 at 1080p) */
    static int shelf(int dockTop, int screenH) {
        return Math.min(FavBar.px(CardBox.APPS_FOCUS_TOP - CardBox.GAP_APPS, screenH), aboveDock(dockTop, screenH));
    }

    /** the lowest a row of cards may end (screen px): ROW_GAP above the dock's top ({@code dockTop}, screen px; 0 or less: not laid out, the rest place 760) */
    static int aboveDock(int dockTop, int screenH) {
        int top = dockTop > 0 ? dockTop : FavBar.px(1080 - FavBar.REST_BOTTOM - FavBar.TRAY_H, screenH);
        return top - FavBar.px(ROW_GAP, screenH);
    }
}
