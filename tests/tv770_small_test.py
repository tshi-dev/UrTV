#!/usr/bin/env python3
"""R-1772 to R-1775: four small faults the owner's TV showed on build 770.
R-1772 the settings' search: the first found row was white on white while the words were typed.
R-1773 the same search with nothing found: the keyboard's tick went to «إلغاء» and the keyboard stayed.
R-1774 the setup page of «من القارئ؟»: how many clips are here lay over «شوفوا كيف تنلعب».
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

# ---- R-1773. A line to type in without an action of its own gives the tick to Android: «the next place», the keyboard still up
tick = body(st, "    private void tick(final EditText in, final Runnable then) {") if "    private void tick(final EditText in" in st else ""
check("R-1773 the tick is «done»: it puts the keyboard away and never goes to the next place by itself",
      "in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);" in tick and "hideSoftInputFromWindow(in.getWindowToken(), 0)" in tick
      and re.findall(r"return (\w+);", tick) == ["true", "true"] and "Focus" not in tick, "no action of its own")
check("R-1773 with the rows found the focus goes to the first of them, with none it stays in the field; no button is named (both shapes of the search)",
      "tick(in, () -> { h.removeCallbacks(look_); look_.run(); found.requestFocus(); });" in search and search.index("found.setAdapter(") < search.index("tick(in,")
      and "tick(searchIn, () -> { searchH.removeCallbacks(searchNow); searchNow.run(); if (searchFound != null) searchFound.requestFocus(); });" in st)

# ---- R-1774. Every place on the setup page is a number on the 1920 x 1080 design, scaled as one: what is apart there is apart on every TV. Each box as x from the start side, y, w, h
game, reciter = src("GameActivity.java"), src("QuranReciterActivity.java")
setup, page = body(game, "    protected final void setup(GameChips c, String startLabel) {"), body(game, "    protected final void page(String big, String small) {")
N = r"(\d+)(?: - (\d+))?"
def num(m, i): return int(m.group(i)) - int(m.group(i + 1) or 0)
boxes = {}
def start(name, m, w=1, h=2, x=3, y=5): boxes[name] = (num(m, x), int(m.group(y)), int(m.group(w)), int(m.group(h))) if m else None
start("the start button", re.search(r"pill\(startLabel,.*?at\((\d+), (\d+), " + N + r", (\d+)\)", setup))
start("«الأسماء»", re.search(r"if \(c\.names\) root\.addView\(pill\(.*?at\((\d+), (\d+), " + N + r", (\d+)\)", setup))
start("«كل واحد يكتب اسمه»", re.search(r"atEdge\(t, (\d+), (\d+), " + N + r", (\d+)\)", setup))
m = re.search(r"at\((\d+), (\d+), third \? (\d+) : (\d+), (\d+)\)", setup)
for name, i in (("«شوفوا كيف تنلعب», third", 3), ("«شوفوا كيف تنلعب», second", 4)): boxes[name] = (int(m.group(i)), int(m.group(5)), int(m.group(1)), int(m.group(2))) if m else None
m = re.search(r"float y = (\d+), gap", setup)
boxes["the rows"] = (96, int(m.group(1)), 1728, 840 - int(m.group(1))) if m else None
m = re.search(r"atEnd\((\d+), (\d+), (\d+) \+ titleInset, (\d+)\)", page)
boxes["the line that names the source"] = (1920 - int(m.group(3)) - 80 - int(m.group(1)), int(m.group(4)), int(m.group(1)), 62) if m else None   # one line of 42 is under 62 high
m = re.search(r"atEdge\(text\(big.*?\), (\d+), (\d+), (\d+), (\d+)\)", page)
boxes["the title"] = (int(m.group(3)), int(m.group(4)), int(m.group(1)), int(m.group(2))) if m else None
line = next((l for l in reciter.split("\n") if "نزل %s من %s" in l), "")
m = re.search(r"atEnd\((\d+), (\d+), (?:howtoContent\(\) != null \? (\d+) : )?(\d+), (\d+)\)", line)
check("every box of the setup page is found in the source", all(boxes.values()) and m, [k for k, v in boxes.items() if not v])
over = []
for end in {int(m.group(3) or m.group(4)), int(m.group(4))}:   # with the «!» and without
    x, y, w, h = 1920 - end - int(m.group(1)), int(m.group(5)), int(m.group(1)), int(m.group(2))
    over += [k for k, (a, b, c, d) in boxes.items() if x < a + c and a < x + w and y < b + d and b < y + h]
check("R-1774 «نزل ٢٢ من ١٠٠» shares no place with a button, a row, the title or the line over it, with the third button or without", not over, sorted(set(over)))
size = re.search(r"fitLine\(s, (\d+), (\d+)\)", line)
check("R-1774 its letters get smaller before they leave their own box, on one line", size and int(size.group(2)) < int(m.group(1)) and int(size.group(1)) * 1.5 <= int(m.group(2)) and "v.setSingleLine(true);" in line)

sys.exit(1 if failed else 0)
