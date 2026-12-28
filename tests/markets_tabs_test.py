#!/usr/bin/env python3
"""4.4, the owner on his TV: «the stock market page switching between the market then my list takes splits of seconds» (R-1060). Every change of tab threw
the page away and built 100 to 150 views on the UI thread, and each word read and unpacked its whole font again. Now a tab is kept as it was built, the
ones beside the shown one are built while nobody presses, and a font is read once. TabKeep (no Android) on cases, then the wiring.
Run: python3 tests/markets_tabs_test.py"""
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

src = (H / "MarketsActivity.java").read_text(encoding="utf-8")
def method(sig):
    a = src.index(sig)
    return src[a:src.index("\n    }\n", a)]

check("a font is read once, not at every word", "createFromAsset" not in src and 't.setTypeface(Wide.font(this, "Thmanyah-" + weight));' in src
      and "FONTS.get(f)" in (H / "Wide.java").read_text(encoding="utf-8"))
show, want, build, stamp = method("private void show(int k, boolean top)"), method("private void want(int k)"), method("private void build(int k)"), method("private String words(int k)")
check("a kept tab is shown as it is; only one that is not up to date is built", "if (!ready) build(k);" in show and "boolean ready = !again && keeps(k);" in show)
check("up to date: the same prices and the same words", "return kept[k] != null && words(k).equals(kept[k].said);" in src and "return keeps(k) && kept[k].of == data && kept[k].live == liveNow();" in src
      and all(w in stamp for w in ("S.lang()", "Digits.latin()", "Digits.clock24()", "zone()", "liveOn", "loading", "data == null", "watchlist()", "Portfolio.mark(this)", "fxChosen()", "MarketFile.fxText()"))
      and 'param("stocks")' in method("private List<String> watchlist()") and "room.minute();" in method("private void header()") and "p.note = session(code);" in src)
check("a load that ends: the shown tab is drawn again, the others take it when they are shown (R-1105: a price builds no hidden page)", "p.of = null;" in method("private void deliver(int gen, MarketData d)") and "redraw();" in method("private void deliver(int gen, MarketData d)"))
check("one that is not ready: its word lights first, the page comes after that frame", "AfterFrame.run(tabRow, lateGo)" in want and "tabRow.invalidate();" in want)
check("the PIN is asked before anything of the wallet is shown", want.index("closed(k)") < want.index("keeps(k)"))
quiet = src[src.index("private final Runnable quiet"):src.index("private void quietSoon()")]
check("built while nobody presses: never a wallet behind the PIN, never without the page in front, one at a time", "closed(i)" in quiet and "!resumed" in quiet and quiet.count("build(k);") == 1 and "TabKeep.GAP_MS" in quiet)
check("the wallet is open for the phone only when its tab is shown, not when it is built ahead", "Portfolio.openEditing" not in method("private void portfolio()") and "if (k == 2) Portfolio.openEditing" in show)
check("live prices ask for the shown tab: its own symbols come with it", "onScreen = p.codes;" in src and "stand(kept[tab]);" in quiet)
check("a hidden tab is laid out (INVISIBLE), takes no focus, and its buttons are in its own page", "on ? View.VISIBLE : View.INVISIBLE" in src and "ViewGroup.FOCUS_BLOCK_DESCENDANTS" in src and "content.addView(actions, wrap());" in build and "ctl" not in src)
check("three words, each its page: the stocks, the wallet, the currencies; «watch» still opens the stocks", "TAB_OF = {0, 2, 3};" in src and 'S.t("أسهمي"), S.t("محفظتي"), S.t("العملات")' in src and "want(start < 2 ? 0 : start);" in src and "shut[i] = i == 1 || closed(i);" in quiet)
shown = src[src.index("void shown(boolean on, boolean fade)"):src.index("void letGo()")]
check("the change is alpha alone, at most 150 ms, none on a weak TV", "translation" not in shown and "scale" not in shown and ".setDuration(TabKeep.FADE_MS).withLayer()" in shown and "before >= 0 && !weak" in show
      and int(re.search(r"FADE_MS = (\d+)", (H / "TabKeep.java").read_text(encoding="utf-8")).group(1)) <= 150)
check("the quiet building ends with the page", "main.removeCallbacks(quiet);" in method("protected void onPause()"))

if not shutil.which("javac"):
    print("SKIP the tab rule: no javac here")
    sys.exit(1 if failed else 0)
# the second number is «قائمتي» of before: it is inside the first page since 4.4, so it always says it is shut (R-1100)
CASES = [
    ("on the stocks: the wallet first", "0,1000,0100,0", "2"),
    ("then the currencies", "0,1010,0100,0", "3"),
    ("all three there: nothing", "0,1011,0100,0", "-1"),
    ("a wallet behind the PIN is never built ahead: the currencies are", "0,1000,0110,0", "3"),
    ("and then nothing", "0,1001,0110,0", "-1"),
    ("on the wallet: the currencies, then the stocks", "2,0010,0100,0", "3"),
    ("on the wallet, with the currencies there: the stocks", "2,0011,0100,0", "0"),
    ("on the currencies: the wallet", "3,0001,0100,0", "2"),
    ("the old list is never built", "2,1011,0100,0", "-1"),
    ("no tab yet: nothing", "-1,0000,0100,0", "-1"),
    ("a weak TV builds one ahead", "0,1000,0100,1", "2"),
    ("and no more", "0,1010,0100,1", "-1"),
    ("a strong one lets nothing go", "d,0,2,1,0", "0"),
    ("a weak one lets go of the third", "d,0,2,1,1", "1"),
    ("not of the one before", "d,1,2,1,1", "0"),
    ("nor of the shown one", "d,2,2,1,1", "0"),
]
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-d", tmp, str(H / "TabKeep.java"), str(ROOT / "tests/MarketsTabsRun.java")], capture_output=True, text=True)
    check("TabKeep compiles alone", r.returncode == 0, r.stderr[-500:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.MarketsTabsRun", *[c[1] for c in CASES]], capture_output=True, text=True).stdout.split()
        for (name, _, w), got in zip(CASES, out + [""] * len(CASES)):
            check(name, got == w, f"{got!r}, wanted {w!r}")
sys.exit(1 if failed else 0)
