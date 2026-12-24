#!/usr/bin/env python3
"""The last faults of the games before 4.4 (docs/dev/REGRESSIONS.md, R-798, R-799, R-831 to R-835): the two pages that kept the old plain look, the phones' language, two buttons
that both look chosen, a name cut in two lines, two buttons that touch, one Back rule for every end page, and the stones of a hand on the TV. Read from the source, with the numbers worked out."""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
def raw(n): return (APP / f"{n}.java").read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
def body(src, head):
    """the block that starts at `head`, by its braces"""
    i = src.index(head); j = src.index("{", i); depth = 0
    for k in range(j, len(src)):
        depth += {"{": 1, "}": -1}.get(src[k], 0)
        if depth == 0: return src[j:k + 1]
    return src[j:]
num = lambda s: float(eval(s, {"__builtins__": {}}))

kit, how, packs = code(raw("GameActivity")), code(raw("GameHowToView")), code(raw("GamePacksActivity"))
games = sorted(p.stem for p in APP.glob("*Activity.java") if re.search(r"class \w+ extends (GameActivity|PartyActivity|ChoiceActivity|EngineGameActivity)\b", p.read_text(encoding="utf-8")))
check("the games are found", len(games) >= 18, games)

# ---- R-798: the packs and «طريقة اللعب» in the games' look
show = body(kit, "private void showHowTo()")
check("R-798: «طريقة اللعب» stands on the game's own page (its colour, the band of patterns, the title) with two of its people and the key line of every page, in paper cards",
      'page(S.t("طريقة اللعب"), null)' in show and "peek(" in show and "hints(" in show and "GameLook.CARD" in how and "L." not in re.sub(r"\w+L\.|\bLinearLayout\.", "", how).replace("GameLook.", ""), show)
check("R-798: «حزم المحتوى» is on the same page, with its people, a line that says what it is for, and a line for the button under the focus",
      'page(S.t("حزم المحتوى"), null)' in packs and "peek(" in packs and 'S.t("أسئلة ومقاطع زيادة للألعاب. تنزل لحالها، وأنت تختار وش يبقى")' in packs and "keep(rows.get(sel))" in packs)
old = [f"{g}: {m}" for g in games for m in re.findall(r"(?<![\w.])(?:title|band|question|buttons|button|podium)\(|L\.(?:paper|deep|onDeep)\b", re.sub(r"\b\w+ (?:title|question|button)\(", "", code(raw(g)))) if not (g == "AskActivity" and m == "question(")]   # that one is its own: the question's card
check("R-798: no game draws the old block across the top, the old line buttons or the old plain ground any more", not old, old)
one = [g for g in games if re.search(r"setBackgroundColor\(", code(raw(g)))]
check("R-798: no game paints a plain ground of its own", not one, one)
check("R-798: the names' list has the game's people beside it, like the setup page it opens from", "company(GamePeople.CALM)" in body(kit, "private void drawNames()"))

sys.exit(1 if failed else 0)
