#!/usr/bin/env python3
"""4.4 beta 4 (the tester, a real TV): scrolled down in «كل التطبيقات», the side cards (prayer / hours / match) lay over the grid's first column. The column is a
WebView fixed on the window while the page scrolls under it; its guard looked at the strip only, and a strip scrolled off the top reads as «no strip» (negative).
The column now shows on the first screen only (SideCards.fits), and the check runs at every scroll, not only at a layout."""
import sys
from pathlib import Path
H = Path(__file__).resolve().parents[1] / "android/launcher/src/main/java/sa/urtv/home"
sc = (H / "SideCards.java").read_text(encoding="utf-8")
ma = (H / "MainActivity.java").read_text(encoding="utf-8")
failed = 0
def check(n, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + n); failed += not ok
check("SideCards.fits: shown only when the page is not scrolled and the strip is absent or below the column",
      "static boolean fits(int scrollY, int top, int bottomPx) {\n        return scrollY <= 0 && (top < 0 || bottomPx <= top);" in sc)
fit = sc.split("private void fit() {")[1].split("\n    }\n")[0]
check("fit() asks fits() with the page's scroll (LAYOUT.md: the strip is beside the column, so only the scroll hides it)", "fits(page.scrollY(), -1, 0)" in fit)
check("the page's scroll is read from the home's ScrollView (no disk, no IPC)", "() -> scroll == null ? 0 : scroll.getScrollY()" in ma)
check("every scroll of the home re-checks the column at once", "scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> { if (sideCards != null) sideCards.refit(); if (!scrollGliding) couchAway(y); nudgeAway(y); });" in ma)
check("the column's place and size are the home's grid (docs/design/LAYOUT.md: x 122, three columns, down to the dock's gap)", "X = HomeGrid.EDGE, W = HomeGrid.SIDE_COLS * HomeGrid.COL + (HomeGrid.SIDE_COLS - 1) * HomeGrid.GUTTER, TOP = 120, BOTTOM = 728, GAP = HomeGrid.GAP;" in sc)
sys.exit(1 if failed else 0)
