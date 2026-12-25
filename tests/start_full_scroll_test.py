#!/usr/bin/env python3
"""R-516 (the design review S19): «كامل»'s list of ten parts was in a plain LinearLayout with a weight spacer; at 720p with large text the rows are
taller than the screen and «كمّل» was pushed off it, out of the remote's reach. The list is now a ScrollView that takes the room between the title
and «كمّل» (weight 1, height 0), and «كمّل» is added after it, pinned under it. A device-less pin of the source (a native screen, no browser
draws it; no 720p large-text device run was made here).
    python3 tests/start_full_scroll_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
src = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/StartActivity.java").read_text(encoding="utf-8")
full = src[src.index("private void drawFull() {"):src.index("@Override public boolean dispatchKeyEvent")]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

check("the parts' columns sit in a ScrollView, not directly in the page", "import android.widget.ScrollView;" in src and "ScrollView scroll = new ScrollView(this);" in full
      and "scroll.addView(cols, new ScrollView.LayoutParams(-1, -2));" in full and "page.addView(cols" not in full)
check("the ScrollView takes the room left (height 0, weight 1), so the page's own height is never outgrown", "new LinearLayout.LayoutParams(-1, 0, 1f)" in full and "page.addView(scroll, sp);" in full)
check("the scroller itself never takes the focus (the D-pad moves between the rows and «كمّل»)", "scroll.setFocusable(false);" in full)
check("«كمّل» is added after the list, outside it: pinned under it", full.index("page.addView(scroll, sp);") < full.index('TextView go = button("كمّل");') < full.index("page.addView(go, lp(dp(300), -2, 0, 0));"))
sys.exit(1 if failed else 0)
