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

# ---- R-831: only the button with the focus looks chosen
rows = body(kit, "protected final void pills(")
check("R-831: a row of answers has saffron and the ring on one button (the kit's row: «خلية الحروف», «الكلمة المفقودة»)", "sel == i, sel == i)" in rows and "i == 0" not in rows, rows)
judge = body(code(raw("OddOneActivity")), "case GUESS_JUDGE: {")
check("R-831: «تخمين ... صح؟» in «واحد مو معنا» too", "sel == i, sel == i)" in judge, judge[:300])
hive = code(raw("LetterHiveActivity")); card = body(hive, "private void teamCard(")
panel = num(re.search(r"PANEL_W = (\d+)", hive).group(1)); inner = [num(x) for x in re.search(r"float in = scene\.on\(\) \? (\d+) : (\d+), w = PANEL_W - in - (\d+);", card).groups()]
place = re.search(r"f\.addView\(wy, tileAt\((.*?), 54, (.*?), 142\)\)", card)
ends = [eval(place.group(2), {"in_": i}) + eval(place.group(1), {"w": panel - i - inner[2]}) for i in inner[:2]] if "in" not in place.group(2) else [eval(re.sub(r"\bin\b", "in_", place.group(2)), {"in_": i}) + eval(place.group(1), {"w": panel - i - inner[2]}) for i in inner[:2]]
check("R-831: a team's line «من اليمين إلى اليسار» keeps 30 px from its box's edge, in both looks", all(panel - e >= 30 for e in ends), [panel - e for e in ends])

# ---- R-832: a name is never cut in two lines
mo = body(kit, "protected final void moment(")
check("R-832: the big line and the line under it keep a name whole («لاعب ٤»): its spaces do not break, and a long one is made smaller before it is wider than the line",
      "name.replace(' ', '\\u00A0')" in mo and "big = big.replace(name, whole)" in mo and "sub = sub.replace(name, whole)" in mo and "fitLine(whole, 150, w)" in mo and "fitSize(big, most, w, 380, 2)" in mo, mo[:400])
odd = code(raw("OddOneActivity"))
calls = re.findall(r"moment\((.*)\);", odd)
check("R-832: every moment that says a player's name gives the name to it", calls and all(re.search(r"names\[game\.\w+\]\s*$", c) for c in calls if "names[" in c), calls)

# ---- R-833: «ابدأ» and «الأسماء»
setup = body(kit, "protected final void setup(GameChips c")
s = re.search(r"startLabel, 52, 540\).*?at\((\d+), 122, ([\d +-]+), 846\)", setup); n = re.search(r'fitLine\(S\.t\("الأسماء"\).*?at\((\d+), 122, ([\d +-]+), 846\)', setup)
gap = num(n.group(2)) - num(s.group(2)) - num(s.group(1))   # between the two boxes; the ring of the focus fills its box, so this is what stays clear with the focus on either
check("R-833: «ابدأ» and «الأسماء» stand at least 24 px apart also with the focus ring on one of them, on the one setup page of every game", gap >= 24, gap)
check("R-833: and the names' button still ends before the people beside the rows", num(n.group(2)) + num(n.group(1)) <= 1340)

# ---- R-834: Back on the end page
bad = []
def ends_with_finish(name, block):
    m = re.search(r"if \(back\) (\{.*?\}|[^;]*;)", block, flags=re.S)
    if not m or not re.fullmatch(r"\{?\s*finish\(\);?\s*(return;)?\s*\}?", m.group(1).strip()): bad.append((name, m.group(1) if m else "no Back"))
shared = 0
for g in games:   # the keys of an end page are the ones that end in its three buttons (again, the settings, out); the `if (back)` just before them is Back
    c = code(raw(g))
    if g in ("GamePacksActivity", "PartyActivity", "ChoiceActivity", "QuizActivity"): continue
    if re.search(r"keyEnd\(back, ok, dx, this::start", c): shared += 1; continue
    at = [m.start() for m in re.finditer(r"finish\(\);", c) if "Screen.SETUP" in c[m.start() - 170:m.start()] and "if (back)" in c[max(0, m.start() - 700):m.start()]]
    if not at: bad.append((g, "its end page's keys were not found")); continue
    before = c[max(0, at[-1] - 700):at[-1]]; ends_with_finish(g, before[before.rindex("if (back)"):])
for g in ("PartyActivity", "QuizActivity"): ends_with_finish(g, body(code(raw(g)), "void keyEnd("))
check("R-834: Back on the end page is one rule in every game: it goes to the games («تغيير الإعدادات» on the page is the way to the setup)", not bad and shared >= 6, (bad, shared))

# ---- R-835: the stones of a hand on the TV (one remote)
dom = code(raw("DominoActivity")); C = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+) = (\d+)", dom)}
m = re.search(r"float step = Math\.min\(HAND_U \* 9 / 8f, 1728f / Math\.max\(1, h\.size\(\)\)\), u = step \* 8 / 9", dom)
size = lambda k: min(C["HAND_U"] * 9 / 8, 1728 / k) * 8 / 9
most = 7 + 14   # two players: seven stones and the whole boneyard
check("R-835: a stone of the hand is 90 px a half, 180 high (it was 64), up to seventeen of them", m is not None and C["HAND_U"] >= 90 and size(17) == C["HAND_U"], C["HAND_U"])
check("R-835: the most a hand can hold, 21, still stands whole in one row, and each is bigger than any stone was before", m is not None and size(most) >= 70 and most * size(most) * 9 / 8 <= 1728.01, size(most))
check("R-835: they stand between the table and the line under them, and touch neither", C["TABLE_Y"] + C["TABLE_H"] <= C["HAND_Y"] and C["HAND_Y"] + 2 * C["HAND_U"] < C["ROW_Y"], C)
sys.exit(1 if failed else 0)
