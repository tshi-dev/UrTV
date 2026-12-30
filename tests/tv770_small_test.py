#!/usr/bin/env python3
"""R-1772 to R-1775: four small faults the owner's TV showed on build 770.
R-1772 the settings' search: the first found row was white on white while the words were typed.
Read from the source: nothing here runs on an Android.
Run: python3 tests/tv770_small_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

def src(n): return (APP / n).read_text(encoding="utf-8")
def body(s, head): return s[s.index(head):].split("\n    }\n")[0]
st = src("SettingsActivity.java")
search = body(st, "    private void searchSettings() {")

# ---- R-1772. Android draws a list's selector behind its first row also while the focus is elsewhere; a row's words take the focus ink only with the focus
head = "    private android.graphics.drawable.Drawable listBlock() {"
block = body(st, head) if head in st else ""
check("R-1772 the found rows' light block is there only while the list has the focus, nothing under them while the words are typed",
      "found.setSelector(listBlock());" in search and "GlassPaint.focused(" not in search
      and "state_focused}, GlassPaint.focused(" in block and "sel.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0));" in block, "the selector is one solid block in every state")
check("R-1772 the row that had the focus takes its quiet colour again when the focus leaves the list",
      "found.setOnFocusChangeListener((v, has) -> v.requestLayout());" in search)

sys.exit(1 if failed else 0)
