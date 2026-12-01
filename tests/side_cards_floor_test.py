#!/usr/bin/env python3
"""R-514 (the design review S8, rc2 «كنبة»): the quick buttons' bar (the phone and مركز التحكم buttons) lay about 15 px over «الصلاة القادمة», the
side column's first card. The column now starts GAP under the bar when the bar reaches lower than its own top (SideCards.top), and follows the bar
at every layout. A device-less pin of the source (the column is a native WebView, no browser can draw it).
    python3 tests/side_cards_floor_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
side = (ROOT / "android/launcher/src/main/java/sa/urtv/home/SideCards.java").read_text(encoding="utf-8")
main = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

check("the column's top is the larger of its own place and the bar's bottom plus GAP, never leaving under 200 px of height",
      "static int top(int floorPx, int h) {" in side and "Math.max(FavBar.px(TOP, h), floorPx > 0 ? floorPx + FavBar.px(GAP, h) : 0)" in side
      and "Math.min(top, FavBar.px(BOTTOM - 200, h))" in side)
check("the view is made at that top and ends 32 above the dock (LAYOUT.md; BOTTOM before the dock is laid out)", "int top = top(floor.bottom(), h);" in side and "bottom(h) - top" in side and "lp.topMargin = top;" in side)
check("every layout moves it when the bar or the dock moved, and only then", "if (lp != null && (lp.topMargin != top || lp.height != height)) { lp.topMargin = top; lp.height = height; web.setLayoutParams(lp); }" in side)
check("the home tells it where the bar ends (window px; 0 while hidden)", "this::pillBarBottom" in main and "private int pillBarBottom() {" in main
      and "pillBar.getLocationInWindow(at);" in main and "return at[1] + pillBar.getHeight();" in main)
sys.exit(1 if failed else 0)
