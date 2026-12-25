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

# ---- R-799: a phone reads its own language, whatever the TV's is
def closed(s, i):
    """s[i] is a bracket: the place just after the one that closes it (letters inside quotes do not count)"""
    depth, q, k = 0, None, i
    while k < len(s):
        c = s[k]
        if q: k += c == "\\"; q = None if c == q else q
        elif c in "\"'": q = c
        elif c in "([{": depth += 1
        elif c in ")]}":
            depth -= 1
            if depth == 0: return k + 1
        k += 1
    return len(s)
def without_both(s):
    """the text without its S.both(...) parts: what is inside is written in both languages"""
    while (m := re.search(r"\bS\.both\(", s)): s = s[:m.start()] + '""' + s[closed(s, m.end() - 1):]
    return s
SENT = re.compile(r"\bphones\.room\.(?:card|hold|again|waitAll|more)\(|\bphoneSay\(")
ONE = re.compile(r"\bS\.(?:t|tv|sep)\(")
def blocks(s): return [(m.start(), m.group(1), closed(s, m.end() - 1)) for m in re.finditer(r"^    (?:@Override )?(?:(?:private|protected|public|static|final|synchronized) )*[\w<>\[\], ]+? (\w+)\([^)]*\) \{", s, re.M)]
def one_language(name):
    """the words that a game sends to a phone in the TV's language only: in the call itself, in what its method put into a variable for it, and in the game's own methods that wrote it"""
    s = code(raw(name)); out = set(); heads = blocks(s)
    methods = {**{n: kit[a:b] for a, n, b in blocks(kit) if not n.startswith("phone")}, **{n: s[a:b] for a, n, b in heads}}   # the kit's words («نقطتين») are the TV's; its phoneName and phoneNum have both
    todo, seen = [], set()
    for m in SENT.finditer(s):
        inside = next((s[a:b] for a, n, b in heads if a <= m.start() < b), None)
        if inside and not re.match(r"    protected final void phoneSay\(", inside): todo.append((s[m.end() - 1:closed(s, m.end() - 1)], inside))
    while todo:
        text, inside = todo.pop(); text = without_both(text)
        if (text, inside) in seen: continue
        seen.add((text, inside))
        if ONE.search(text): out.add(text[:160])
        for v in set(re.findall(r"\b[a-z]\w*\b(?!\()", re.sub(r'"(?:\\.|[^"\\])*"', '""', text))):
            for a in re.finditer(rf"\bString(?:\[\])? (?:[^;{{}}]*?, )?{v} = |(?<![\w.]){v}(?:\[\w+\])? = ", inside): todo.append((inside[a.end():inside.find(";", a.end())], inside))
        for f in set(re.findall(r"(?<![\w.])([a-z]\w*)\(", text)):
            if f in methods and re.match(r"    [^\n(]*\bString(?:\[\])? ", methods[f]): todo += [(r, methods[f]) for r in re.findall(r"\breturn ([^;]+);|\.append\(([^;]+)\);", methods[f]) for r in r if r]
    return out
senders = [g for g in games + ["PartyActivity", "ChoiceActivity", "EngineGameActivity"] if (APP / f"{g}.java").exists() and SENT.search(code(raw(g)))]
bare = {g: sorted(w) for g in senders if (w := one_language(g))}
check(f"R-799: the words that a game sends to a phone ({len(senders)} games) are written in both languages (S.p, S.both), never in the TV's alone", len(senders) >= 18 and not bare, bare)
s_java = code(raw("S")); page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
check("R-799: the TV writes both halves, the room gives a phone its own (tests/PhoneRoomTest.java plays it)", "QuizRoom.both(Tr.t(Tr.AR, null, ar, args), Tr.t(Tr.EN, table(), ar, en))" in s_java and 'half(s.title, en)' in raw("GamePhoneRoom"))
teams = re.search(r"protected final String phoneName\(String name\) \{", kit)
told = re.findall(r"phones\.room\.card\(\w+, GamePhoneRoom\.\w+, names\[\w+(?:\(| - )[^\]]*\]", "".join(code(raw(g)) for g in senders))
check("R-799: a name that the TV gave («الصقور», «لاعب ٢») goes to a phone in its language too, a name that people wrote stays", teams and not told, told)
check("R-799: the game's name over the join form (the simple look has it) is in the phone's language", "S.both(() -> gameName())" in kit and '"?l=en"' not in kit and "L === 'en' && ROOM.e || ROOM.g" in page)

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
b = re.search(r"at\((\d+), (\d+), (\d+), ROW_Y ([+-]) (\d+)\)\)", dom[dom.index("S.t(\"تمرير\");\n"):]); bw, bh, bx, by = int(b.group(1)), int(b.group(2)), int(b.group(3)), C["ROW_Y"] + int(b.group(4) + b.group(5))
keys_y = int(re.search(r"root\.addView\(row, at\(-1, 48, hintsAt, (\d+)\)\);", kit).group(1))
check("R-835: «سحب» and «تمرير» touch neither the stones over them nor the line of keys (which ends before 700), nor the count of stones left at the other end", by >= C["HAND_Y"] + 2 * C["HAND_U"] + 8 and (by + bh + 4 <= keys_y or bx >= 750) and bx + bw <= 1920 - 380 - 250 and by + bh <= 1026, (bx, by, bw, bh, keys_y))
sys.exit(1 if failed else 0)
