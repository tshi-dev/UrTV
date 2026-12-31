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
hive = code(raw("LetterHiveActivity")); card = body(hive, "private void team(")
panel = num(re.search(r"side\(t, (\d+), h, 48", card).group(1)); lines = [num(x) for x in re.findall(r"(?:nameIn\(names\[t\], 46, |oneLine\(centered\(words, 30, GameLook\.WHITE, false\), )(\d+)", card)]
check("R-831: a team's name and its line («من اليمين لليسار») keep 14 px or more from each edge of its card", len(lines) == 2 and all((panel - w) / 2 >= 14 for w in lines), (panel, lines))
hb = body(hive, "private TextView choose(")
check("R-831: and under the answer only the button with the focus is saffron in the ring, the others keep their own colours", "focus ? ringed(GameLook.GOLD, 26) : new" in hb and hb.count("GOLD") == 1)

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
    if g == "LetterHiveActivity": ends_with_finish(g, c[c.index("default:"):c.index("private int nearestFree")]); continue   # its end has one button, another round (the owner's drawing): the setup is the game's first page, Back and the list lead to it
    if g == "PenaltyActivity": ends_with_finish(g, c[c.index("if (screen == Screen.END)"):]); continue   # its end has two buttons, again and the games (the approved picture)
    at = [m.start() for m in re.finditer(r"finish\(\);", c) if "Screen.SETUP" in c[m.start() - 170:m.start()] and "if (back)" in c[max(0, m.start() - 700):m.start()]]
    if not at: bad.append((g, "its end page's keys were not found")); continue
    before = c[max(0, at[-1] - 700):at[-1]]; ends_with_finish(g, before[before.rindex("if (back)"):])
for g in ("PartyActivity", "QuizActivity"): ends_with_finish(g, body(code(raw(g)), "void keyEnd("))
check("R-834: Back on the end page is one rule in every game: it goes to the games («تغيير الإعدادات» on the page is the way to the setup)", not bad and shared >= 6, (bad, shared))

# ---- R-835 and R-1261: the stones of a hand on the TV (one remote), on the new table
dom = code(raw("DominoActivity")); C = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+) = (\d+)", dom)}
m = "float u = many ? Math.min(MANY_U, (1920 - 2 * EDGE - 60) / (n * 1.14f)) : HAND_U, step = many ? u * 1.14f : HAND_U + (n > 6 ? 20 : 26)" in dom
size = lambda n: min(C["MANY_U"], (1920 - 2 * C["EDGE"] - 60) / (n * 1.14)) if n > C["MANY"] else C["HAND_U"]
wide = lambda n: n * size(n) * 1.14 if n > C["MANY"] else n * (C["HAND_U"] + 26)
most = 7 + 14   # two players: seven stones and the whole boneyard
check("R-835: a stone of the hand is 112 px a half up to seven of them, 90 up to seventeen (it was 64)", m and C["HAND_U"] == 112 and C["MANY"] == 7 and size(8) == size(17) == 90, C)
check("R-835: the most a hand can hold, 21, still stands whole in one row, and each is bigger than any stone was before", m and size(most) >= 70 and wide(most) <= 1920 - 2 * C["EDGE"], size(most))
top = lambda n: C["HAND_FOOT"] - 2 * size(n) - C["LIFT"]
check("R-835: they stand between the table and the end of the screen, the chosen one too, and touch neither", all(C["TABLE_Y"] + C["TABLE_H"] <= top(n) for n in (1, 7, 8, 21)) and C["HAND_FOOT"] + C["HAND_U"] * .14 <= 1048, (C, top(7)))
few, lots = re.search(r"pill\(more, 50, true, true\), at\((\d+), (\d+), EDGE - 13, (\d+)\)", dom), re.search(r"pill\(more, 42, true, true\), at\((\d+), (\d+), EDGE - 13, (\d+)\)", dom)
fw, fh, fy = map(int, few.groups()); lw, lh, ly = map(int, lots.groups()); tray = max(620, 7 * 138 + 72)
check("R-835: «سحب» and «تمرير» touch no stone and no tray: beside the tray with seven stones, over the stones with more", C["EDGE"] - 13 + fw <= 960 - tray / 2 + 0.5 and fy + fh <= 1066 and ly + lh <= C["HAND_FOOT"] - 2 * C["MANY_U"], (fw, tray, ly, lh))
# ---- R-1175 to R-1181: «خلية الحروف» as in the owner's drawing (docs/GAMES-LOOK.md): the whole screen is the hive
R_, CW = num(re.search(r"\bR = (\d+)", hive).group(1)), num(re.search(r"CW = ([\d.]+)f", hive).group(1)); X0, Y0 = 960 + CW * 2.25, num(re.search(r"Y0 = (\d+)", hive).group(1))
half = lambda k, grow: (CW / 2 - 6) * k - 12 + grow            # half the width of a cell's shape: hex(k, grow)
tall = lambda k, grow: (R_ - 7) * k - 14 + grow
hexes = {m[0]: (num(m[1]), num(m[2])) for m in re.findall(r"(\w+) = hex\(([\d.]+)f?, ([\d.]+)f?\)", hive)}
mid = lambda row, col: X0 - col * CW - (CW / 2 if row & 1 else 0)
left, right = min(mid(r, c) for r in range(5) for c in range(5)) - half(1, 12), max(mid(r, c) for r in range(5) for c in range(5)) + half(1, 12)
draw, outer, ground, board = body(hive, "protected void draw()"), body(hive, "private Bitmap outer("), body(hive, "private void ground()"), hive[hive.index("final class HexBoard"):]
check("R-1175: the outer cells fill the screen round the 25: two rows and eight columns more than the letters", "int row = -1; row <= HiveBoard.ROWS" in outer and "int col = -3; col <= HiveBoard.COLS + 2" in outer
      and all(mid(r, -3) + half(1, 12) >= 1920 and mid(r, 7) - half(1, 12) <= 0 for r in (0, 1)) and Y0 - 1.5 * R_ + tall(1, 12) > 40 and Y0 + 7.5 * R_ + tall(1, 12) >= 1080)
check("R-1175: they and the band are drawn once into one picture of 16 bits a pixel, kept while it fits, and gone with the screen; without memory for it the letters stand on the plain dark",
      "if (out == null || outKind != kind) { out = null; out = outer(" in ground and "if (out == null) return;" in ground and "GameArt.blank(px(1920), px(1080), false)" in outer and "super.onDestroy(); out = null;" in hive)
check("R-1175: English is the mirror, the letters and the cells round them alike", "rtl ? x : 1920 - x" in outer and "return rtl ? x : 1920 - x;" in board)
b, f = hexes.get("body", (0, 0)), hexes.get("face", (0, 0))
check("R-1176: two cells beside each other stay apart by the dark (10 px or more), each with an even edge of its own", b == (1, 12) and CW - 2 * half(*b) >= 10 and 5 <= half(*b) - half(.94, 11) <= 8 and abs((half(*b) - half(.94, 11)) - (tall(*b) - tall(.94, 11)) * .866) < 1.5, (CW - 2 * half(*b), half(*b) - half(.94, 11)))
lf = hexes.get("litFace", (1, 12))
check("R-1176: at the end the chain's cells are as large as the others, each in its own white edge of 8 to 11 px on every side", "pen.cell(cv, pen.body, pen.litFace," in board and 8 <= half(*b) - half(*lf) <= 11 and abs((half(*b) - half(*lf)) - (tall(*b) - tall(*lf)) * .866) < 1.5)
team, cl = body(hive, "private void team("), hive[hive.index("final class Clock"):]
check("R-1177: a team stands on its own side with its number, its words and its people; both cards the same size in every turn (his word of 27 Dec), the one whose turn it is under a tag that says so or the seconds left, red in the last five with the tick",
      "h = 470" in team and 'tagOver(up, S.t("دوركم"))' in draw and "red = s <= 5" in cl and "if (s > 0 && s <= 5) play(QuizSound.TICK);" in cl and "if (s == shown) return;" in cl)
check("R-1177: the seconds are said right in Arabic: one, two, three to ten, more", all(w in hive for w in ('S.t("ثانية وحدة")', 'S.t("ثانيتين")', 's > 2 && s < 11 ? S.t("%s ثواني"', 'S.t("%s ثانية"')))
ask = body(hive, "private void drawAsk(")
check("R-1178: every step of the question is there: the choices, the answer, examples, who answered with the team that was asked first, the steal, no time left, no time at all, the first phone",
      all(w in ask for w in ("game.optionsShown()", "q.rightPlace()", "HiveGame.Kind.CATEGORY", "أمثلة: %s", "من جاوب؟", "names[0], names[1]", "ما أحد", "الفرصة لـ %s", "خلص الوقت", "game.canShowOptions()", "الجواب عند", "phones.room.name(buzzed)", "اللي يعرف يضغط من جواله أول")) and "game.settings.seconds > 0) { tag = new Clock(on);" in ask)
ys = [(num(a), num(h)) for h, a in re.findall(r"scene\.box\(ASK_W, (\d+), ASK_X, (\d+)\)", ask)]
check("R-1178: the question, the answer and the buttons stand one under the other, clear of each other and of the screen's edge", ys == [(236, 306), (562, 226)] and 236 + 306 < 562 and '562 + (i / 2) * 126)' in ask and 562 + 126 + 112 <= 803 and 803 + 62 <= 868 + 11 and 868 + 112 <= 1000 and "at(w, 112, x + i * (w + 20), 868)" in ask, ys)
end = body(hive, "private void end("); wide = num(re.search(r"side\(t, (\d+), 720, 40", end).group(1))
check("R-1179: at the end nothing stands over the board: both cards end before the first letter", 1920 - 40 - wide > right and 40 + wide < left and 48 + 300 < left, (left, right, wide))
won = hive[hive.index("default:\n"):hive.index("private int nearestFree")] if "default:\n" in hive else ""
check("R-1179: OK starts another round, as its one button says, and Back goes to the games", "if (back) { finish(); return; }" in won and "if (ok) start();" in won and end.count("GameLook.HIVE_GOLD_FOOT") == 1 and 'S.t("جولة ثانية")' in end)
glow, ended = body(board, "private Bitmap glow("), body(board, "private void ended(")
check("R-1179: the chain's light is blurred once into a small picture and only stretched after that; the chain is bright without it too", "BOARD_W / 4" in glow and "BlurMaskFilter" in glow and hive.count("BlurMaskFilter(") == 1 and "if (light == null && !dull)" in ended and "RenderEffect" not in hive)
turn = body(board, "void turn(")
check("R-1180: a cell that was won turns to its team's colour once, and at once where nothing moves", "if (fresh >= 0 && scene.moves) hexBoard.turn(fresh);" in draw and "int fresh = taken; taken = -1;" in draw and "scene.once(a," in turn and 400 <= num(re.search(r"setDuration\((\d+)\)", turn).group(1)) <= 700)
check("R-1181: at rest nothing is painted: no swaying people, no repeating move, nothing falls from above", not re.search(r"scene\.sway|scene\.man\(|INFINITE|postInvalidate|ConfettiView|postDelayed", hive) and hive.count("invalidate()") == 3)
check("R-1181: the simple look has the same places without the band and the people", "if (full) for (int x = 0" in outer and "scene.manIn(" in body(hive, "private void men(") and body(code(raw("GameScene")), "void manIn(").split("{", 1)[1].strip().startswith("if (!on) return;") and "outer(scene.on()" in ground)
check("R-1181: the setup and the pause stand on the same hive, dark", "boolean ownGround() { ground(); shade(); return true; }" in hive and body(kit, "protected final void gameGround(").split("{", 1)[1].strip().startswith("if (ownGround()) return;"))

sys.exit(1 if failed else 0)
