#!/usr/bin/env python3
"""What the owner saw on his TV on 26 December 2026: a game's setup page changed the size and the place of every row between «ريموت واحد» and «جوالات» (R-1052), numbers
nobody can choose stood there (R-1053), and the games' page went from one game to the next with a cut (R-1054). The rules run on a plain JVM (GameChipsFlowTest in
games_flow_test.py, GameShelfTest here); this file keeps the pages on them. Run: python3 tests/games_moves_test.py   (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
def body(s, head): return s[s.index(head):].split("\n    }\n")[0]

if not shutil.which("javac"):
    print("SKIP games moves: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, str(APP / "GameShelf.java"), str(ROOT / "tests/GameShelfTest.java")], capture_output=True, text=True)
    check("GameShelf compiles on a plain JVM", c.returncode == 0, c.stderr[-600:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.GameShelfTest"], capture_output=True, text=True, timeout=60)
        print(r.stdout.strip()); failed += sum(l.startswith("FAIL") for l in r.stdout.splitlines())
        check("the JVM test ran to the end", r.returncode in (0, 1) and r.stdout.count("PASS") + r.stdout.count("FAIL") >= 12, r.stderr[-400:])

# ---- R-1052: nothing that stays moves on a setup page
base = code(src("GameActivity.java")); setup = body(base, "protected final void setup(GameChips c"); row = body(base, "private float chipRow(")
check("R-1052: the rows' height, letters and places are counted from the page's places (the same number whatever is picked), never from the rows in use",
      "vis = c.places();" in setup and "shown()" not in setup and "int n = vis.size();" in setup)
check("R-1052: a row that does not apply says in its place what is true, quietly and with no chip; the page has no hole there",
      "if (row.hidden) {" in row and "row.why" in row and row.index("if (row.hidden) {") < row.index("boxed(row.opts[i]") and "return y + hgt + gap;" in row.split("if (row.hidden) {")[1].split("}")[0])
bad = []
for f in sorted(APP.glob("*Activity.java")):
    t = code(f.read_text(encoding="utf-8"))
    if f.name == "GameActivity.java" or "GameChips" not in t: continue
    # hide(key, when) without words is only for two rows that take turns in one place, or a row that is never on the page
    bare = re.findall(r'\b(?:c|chips)\.hide\("(\w+)", ([^,()"]+(?:\([^()]*\)[^,()"]*)*)\);', t)
    when = [w.strip() for _, w in bare]
    if any(w != "true" and not (w.startswith("!") and w[1:] in when or "!" + w in when) for w in when): bad.append((f.name, bare))
check("R-1052: no game takes a row away without words for its place, unless another row comes to the same place", not bad, bad)
check("R-1052: the two games where rows take turns still do (sides, questions), and both pairs were found by this test", all(len(re.findall(r'chips\.hide\("(?:sides|teams|count|each)"', src(f))) == 4 for f in ("WhoSaidActivity.java", "QuranReciterActivity.java")))
hidden = {f.name: re.search(r"phoneHidden\(\) \{ return new String\[\] \{([^}]*)\}", f.read_text(encoding="utf-8")) for f in APP.glob("*Activity.java")}
check("R-1052: every row the phones decide has words: how many (the shared ones), who plays, the computer players and the time (their own)",
      'protected String phoneWhy(String key) { return S.t("على عدد الجوالات"); }' in base and all("phoneWhy(" in src(n) for n, m in hidden.items() if m and re.search('"(who|bots|time)"', m.group(1))), {n: m.group(1) for n, m in hidden.items() if m})
check("R-1052: the names' button gives its place to who writes the names then", 'S.t("كل واحد يكتب اسمه في جواله")' in setup and "atEdge(t, 480, 122, 790, 846)" in setup)

# ---- R-1053: the numbers
check("R-1053: «العدد» has only the numbers of this way of playing (two to four teams), and the letters' size does not change with them",
      'c.offer("count", 0, ' in src("KhanatActivity.java") and 'c.offer("sides", 0, last)' in src("GameTurns.java") and 'c.offer("bots", 2 - people, 4 - people)' in src("DominoActivity.java")
      and "to = row.end - 1" in row and "i < row.opts.length; i++) w[i]" in row and "float f = CHIP_WORD;" in row and "f -=" not in row and row.index("i < row.opts.length") < row.index("i < row.end"))   # R-1460: one size, whatever the row holds

# ---- R-1054: from one game to the next
hub = code(src("QuizGamesActivity.java")); choose = body(hub, "private void choose(int to)"); place = body(hub, "private void place(float ms)")
check("R-1054: ◀ ▶ choose the game in the press itself, and the page is not built again (that was the cut: a frame with no picture at every press)",
      "if (to != sel) choose(to); return true;" in hub and choose.index("sel = to;") < choose.index("shelf.aim(") and "draw()" not in choose and "removeAllViews" not in choose)
check("R-1054: a press in the middle of a move goes on from there: what is on its way is not finished first, and an old move's end changes nothing",
      "int mine = ++move;" in choose and "if (glide != null) glide.cancel();" in choose and choose.index("++move") < choose.index("glide.cancel()") and choose.count("mine == move") == 2)
check("R-1054: a frame only moves, scales and fades: no layout, no picture, no view made in it",
      not re.search(r"(?<!get)LayoutParams\(|requestLayout|setTextSize|addView|removeView|Bitmap|new |setBackground|setLayerType", place) and all(w in place for w in ("setTranslationX", "setScaleX", "setAlpha")))
check("R-1054: with the animations off, on a weak TV or in the light mode the next game is simply there; leaving the screen ends the move in its place",
      "if (scene.moves) scene.once(glide," in choose and "else arrived();" in choose and "scene.rest(); super.onPause();" in hub)
check("R-1054: the move is between 200 and 280 ms, on the curve of every other move", 200 <= int(re.search(r"\bMS = (\d+)", src("GameShelf.java")).group(1)) <= 280 and "Motion.ease().getInterpolation(t)" in hub)
print("ok" if failed == 0 else "failed"); sys.exit(1 if failed else 0)
