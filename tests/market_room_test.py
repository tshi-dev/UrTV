#!/usr/bin/env python3
"""4.4, the owner on his TV: «the stocks page, make it better, trading centre wise, make it wow», and the picture he approved. The page «أسهمي» is one room
(MarketRoom): his stocks, the big screen that follows the remote, what is known of the day, the 30 companies as blocks, the moving line on top.
R-1100 the room itself, R-1101 what made the page open slower each time, R-1102 the screen it held on all evening, R-1103 the wallet's colours on the focus.
What it decides runs on a JVM (MarketRules, tests/MarketRoomRun.java); the wiring and the rules of motion are read from the source.
Run: python3 tests/market_room_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

def src(n): return (H / f"{n}.java").read_text(encoding="utf-8")
def method(s, sig):
    a = s.index(sig)
    return s[a:s.index("\n    }\n", a)]

act, room, board, heat, ticker, ink = (src(n) for n in ("MarketsActivity", "MarketRoom", "MarketBoard", "MarketHeat", "MarketTicker", "MarketInk"))
drawn = room + board + heat + ticker + ink

# ---- R-1100: a step of the remote is one drawing
on, big = method(room, "\n    void on(String code) {"), method(room, "private void big(boolean soft) {")
check("R-1100: a row under the remote changes the big screen in that key: from memory, no request, no thread, no view made", "big(true);" in on and "board.show(host.page(shown, period), soft);" in big
      and not re.search(r"new Thread|post\(|postDelayed|addView|requestLayout", on + big + method(act, "private MarketBoard.Page board(String code, int period) {") + method(act, "private List<String[]> known(String code) {")))
shows = method(room, "void show(List<Item> mine, List<MarketHeat.Item> market) {")
check("R-1100: new prices go into the rows that are there; a row is made only for a stock more, and none is thrown away", "while (rows.size() < n)" in shows and "removeAllViews" not in room and "removeView" not in room)
check("R-1100: a price that comes draws the first page again without building it: the room is kept as long as the page", "if (k == 0) { room(); return; }" in method(act, "private void build(int k) {") and "if (kept[k] == null || k == 0) return;" in act and "if (tab == 0) { show(0, false); return; }" in method(act, "private void redraw() {"))
check("R-1100: OK on a row or a block opens the stock's card, a long press or MENU its choices", "host.open(it.code)" in room and "host.hold(it.code)" in room and "host.open(code)" in room and "KEYCODE_MENU && tab == 0" in act
      and "stockCard(code," in act[act.index("private final MarketRoom.Host roomHost"):][:700])
hold = method(act, "private void hold(String code) {")
check("R-1100: the choices: move it, take it off or add it, one more stock, live prices, back", all(w in hold for w in ('S.t("انقله")', 'S.t("شيله من أسهمي")', 'S.t("أضفه إلى أسهمي")', 'S.t("أضف سهم")', 'S.t("الأسعار المباشرة")', 'S.t("رجوع")')))
move = method(act, "private void move(String code, int by, boolean done) {")
check("R-1100: a carried stock is saved once, when it is put down, by the screensaver's own door", move.count("saverSet(") == 1 and "if (!done) {" in move and move.index("return;\n        }") < move.index("saverSet("))
check("R-1100: nothing under the last row of blocks, over the words or past an edge takes the focus away: each arrow is answered in the room", "return true;   // at an edge the arrow stays where it is" in room and "focusSearch" not in drawn)

# ---- motion: translation and alpha, only in front, still on a weak TV
moves = set(re.findall(r"View\.(TRANSLATION_X|TRANSLATION_Y|ALPHA|SCALE_X|SCALE_Y|ROTATION)", drawn)) | set(re.findall(r"\.animate\(\)\.(\w+)\(", drawn)) - {"cancel"}
check("motion is translation and alpha alone", moves <= {"TRANSLATION_X", "TRANSLATION_Y", "ALPHA", "alpha", "translationY"} and "ValueAnimator.of" not in drawn, moves)
check("nothing is laid out or made while something moves: no listener on an animation asks for a layout, and no drawing makes a bitmap, a paint or a shader",
      "addUpdateListener" not in drawn and "createBitmap" not in drawn and all(not re.search(r"new (Paint|TextPaint|Path|LinearGradient|RectF)\(", m) for m in re.findall(r"void onDraw\(Canvas g\) \{(.*?)\n        ?\}\n", drawn, re.S)))
check("the moving line stands still on a weak TV, with motion off, when it fits, and while the page is not in front", "still = weak || !ValueAnimator.areAnimatorsEnabled();" in ticker and "if (still || fits())" in ticker and "if (!front) return;" in ticker)
check("a new price does not send the moving line back to its beginning", "glide.setCurrentFraction(at / round);" in ticker)
check("the page is in front only when resumed and nothing lies over it", "boolean on = resumed && hasWindowFocus();" in act and "front();" in method(act, "protected void onPause()") and "onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); front(); }" in act)
check("the last point breathes only when the board says the price is alive, in front, and never on a weak TV", "now.alive" in board and "weak" in method(board, "private void breathe("))
check("no underline and no outline: a focus is the solid block", "underline" not in drawn.lower() and "GlassPaint.focused(" in room and "GlassPaint.focused(" in board and "setLayerHeight" not in act and "setStroke(" not in act)

# ---- words
check("with very large letters no word loses the dots under its last «ي»: a block and the words over the page ask how deep the letters go (R-1100)",
      "MarketRules.line(MarketInk.base(name, getHeight() / 2f), deep, getHeight() - ink.dp)" in heat and "deep = MarketInk.deep(name);" in heat and "MarketRules.lead(p.ascent(), p.descent(), MarketInk.deep(p), box)" in act and "MarketRules.word(wordPx, box, on)" in act)
check("live is the ordinary way and is not said in front; late prices are said once", 'S.t("مباشر")' not in act and "liveSwitch" not in act and method(act, "private String session(String code) {").count("الأسعار متأخرة") == 1)
check("the screen reader hears a stock's name, its price and which way it went", "ink.said(i.pct)" in room and "ink.said(i.pct)" in heat and "setContentDescription(" in board)
check("a change of nothing is neutral in the wallet and the card too", "private static int way(double v) { return v >= 0.005 ? 1 : v <= -0.005 ? -1 : 0; }" in act and ">= 0 ? UP : DOWN" not in act)

# ---- R-1101: what the page left behind it
check("R-1101: a range chosen on a card is kept by the stock's name, never by its prices (every price ever shown stayed in memory)", "java.util.Map<String, Integer> ranges" in act and "ranges.put(sym, k);" in act and "Map<MarketData.Quote" not in act)
gone = method(act, "@Override protected void onDestroy() {")
check("R-1101: a closed page leaves no thread and nothing waiting", "saverQueue.shutdown();" in gone and "main.removeCallbacksAndMessages(null);" in gone)
check("R-1101: the currencies' file is read once for as long as it is the same", "if (fxRead == null || t != fxOf)" in act)

check("R-1101: the wallet is written on the page's own saving thread, never on the press (a slow disk held the remote), and a second press on «احفظ» does not write twice",
      "Portfolio.save(this" not in act and "Portfolio.wipe(this" not in act and act.count("Portfolio.save(app, ") == 2 and act.count("saverQueue.execute(") == 4 and "if (saving[0]) return;" in act)
# ---- R-1102
check("R-1102: the screen is let go 20 minutes after the last key, and every key takes it again", "main.postDelayed(letGo, MarketRules.LET_GO_MS - since);" in act and "private final Runnable letGo = this::keepAwake;" in act
      and "lastKey = android.os.SystemClock.elapsedRealtime();" in method(act, "private void pressed(KeyEvent e) {") and "keepAwake();" in method(act, "private void pressed(KeyEvent e) {") and "public boolean dispatchKeyEvent(KeyEvent e) {\n        pressed(e);" in act)
# ---- R-1104, R-1105: the reviewer's faults (the walk itself runs below, on MarketsWalkRun)
edge, keys, word_keys = method(act, "private boolean edge(int code) {"), method(act, "public boolean dispatchKeyEvent(KeyEvent e) {\n        pressed(e);"), method(act, "private boolean wordKey(int at, int code) {")
check("R-1104: every arrow from a button of the wallet or the currencies is answered by the page before Android looks through the window", "if (edge(e.getKeyCode())) return true;" in keys and "findNextFocus(scroll, at, dir)" in edge
      and "MarketRules.arrow(up, to != null, row, scroll.canScrollVertically(-1))" in edge and "to = wordOf(tab);" in edge and "if (tab <= 0 ||" in edge)
check("R-1104: a closed wallet's word only lights under the remote; OK and down ask for the PIN", "if (has && MarketRules.opens(k, tab, rebuilding, closed(k))) want(k);" in act and "if (TAB_OF[at] != tab) { want(TAB_OF[at]); return true; }" in word_keys and "else want(k); });" in act)
quiet = act[act.index("private final Runnable quiet"):act.index("private void quietSoon()")]
check("R-1105: a price builds no hidden page again, and the same prices are handed to every page as they are", "ready[i] = keeps(i);" in quiet and "ready(i)" not in quiet and "if (same) { for (Kept p : kept) if (p != null && p.of == was) p.of = data; } else redraw();" in act
      and "p.of = null;" in method(act, "private void deliver(int gen, MarketData d)") and "liveNow()" not in method(act, "private String words(int k)"))
check("R-1105: a word's page comes at the press with what it had, and takes the prices of now when the remote rests", "if (tab < 0 || keeps(k)) { late = -1; show(k, true); return; }" in act and "if (keeps(tab) && !ready(tab)) { redraw(); return; }" in quiet and "kept[k].of == data && kept[k].live == liveNow()" in act)
check("R-1105: a key in one of the page's boxes counts for the 20 minutes too", "public boolean dispatchKeyEvent(KeyEvent e) { pressed(e); return super.dispatchKeyEvent(e); }" in method(act, "private Dialog dialog()"))
seat = method(heat, "private void seat() {")
check("R-1105: another set of companies keeps the block the remote stands on, and the big screen follows its new company", "removeAllViews" not in heat and "next[at] = blocks[had];" in seat and "if (other && hasFocus()) host.on(i.code);" in heat and "if (below && heat.focused() < 0) enter();" in room)
check("R-1105: a row of currencies that is not full is as high as the others (the last currency had no height)", "for (; row != null && i % ACROSS > 0; i++) {" in act and "new LinearLayout.LayoutParams(0, -1, 1f);" in act.split("for (; row != null && i % ACROSS > 0; i++) {")[1][:260])
# ---- R-1103
row = method(act, "private View holdingRow(")
check("R-1103: the wallet's gain and loss keep their colours on the focused row, in the shade that reads there", "MarketRules.ink(way[i], MarketRules.ground(look, MarketRules.FOCUS), 0)" in row and "inks.onFocusChange(v, has);" in row)
check("the wallet keeps its lock and its hidden amounts", "closed(k)" in method(act, "private void want(int k) {") and "Parental.confirm(" in act and 'S.t("أظهر المبالغ") : S.t("أخفِ المبالغ")' in act and "Portfolio.hidden(this)" in act)

if not shutil.which("javac"):
    print("SKIP the room's rules: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(H / f"{n}.java") for n in ("MarketRules", "MarketData", "MarketNames", "DigitsText", "GlassStyle")], str(ROOT / "tests/MarketRoomRun.java")], capture_output=True, text=True)
    check("MarketRules has no Android in it", r.returncode == 0, r.stderr[-600:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.MarketRoomRun"], capture_output=True)
        print(out.stdout.decode("utf-8"), end="")
        failed += out.returncode != 0
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-cp", tmp, "-d", tmp, str(ROOT / "tests/MarketsWalkRun.java")], capture_output=True, text=True)
        check("the walk compiles against MarketRules", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.MarketsWalkRun", str(ROOT / "tests/markets_walk.tsv")], capture_output=True)
            print(out.stdout.decode("utf-8"), end="")
            failed += out.returncode != 0
sys.exit(1 if failed else 0)
