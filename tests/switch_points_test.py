#!/usr/bin/env python3
"""R-920 to R-924: the points stay when a game goes from the phones to one remote or back (docs/games/PLAY-MODES.md, "The switch while playing"). The rules of the games whose round used to start again run on a
plain JVM (tests/SwitchPointsRun.java: play, points, switch, the same points under the same names, and back); then every one of the 18 games that can switch is held to it by its source: it goes on with the round,
it says which place is whose, and its pause card says what is true. Needs javac (exit 1 without, so CI notices)."""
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

if not shutil.which("javac"):
    print("SKIP switch points: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, "-sourcepath", str(APP.parents[2]), str(ROOT / "tests/SwitchPointsRun.java"),
                        *(str(APP / f"{n}.java") for n in ("QuizRoom", "QuizTeams", "GamePhoneRoom", "FirstPress", "PhoneRoom", "GamePeople", "DigitsText", "MiniJson"))], capture_output=True, text=True)
    check("the rules compile on a plain JVM", c.returncode == 0, c.stderr[-900:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.SwitchPointsRun", str(ROOT / "assets/games/odd-one.json"), str(ROOT / "assets/games/charades.json")], capture_output=True, text=True)
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")): print(line); failed += line.startswith("FAIL")
        check("the JVM part ran to the end", r.returncode == 0 and r.stdout.strip().endswith("ok"), r.stderr[-600:])

reg = src("GameRegistry.java")
games = {m.group(1): (m.group(2), m.group(3) == "true") for m in re.finditer(r'new Game\("([^"]+)", "[^"]+", "[^"]*", "(\w+)", (true|false), (?:true|false)\)', reg)}
def strings(name): return re.findall(r'"([^"]+)"', re.search(r"static final String\[\] " + name + r" = \{([^}]*)\};", reg).group(1))
both = [g for g, (_, phones) in games.items() if g != "packs" and (g in strings("REMOTE_WAY") if phones else g in strings("PHONE_GAMES"))]
check("eighteen games have both ways", len(both) == 18, both)
def body(t, head):
    i = t.index(head); d = 0
    for k in range(t.index("{", i), len(t)):
        d += {"{": 1, "}": -1}.get(t[k], 0)
        if d == 0: return t[i:k + 1]
for g in both:
    t = code(src(games[g][0] + ".java"))
    while (m := re.search(r"class \w+ extends (\w+Activity)\b", t)) and m.group(1) != "GameActivity": t = re.sub(r"class \w+ extends \w+Activity\b", "", t, count=1) + code(src(m.group(1) + ".java"))
    ways = body(t, "protected int[] goesOnWith(boolean toPhones)") if "protected int[] goesOnWith(boolean toPhones)" in t else ""
    check(f"{g}: the round goes on with the other way (goesOnWith, onSwitched), no new round", "new int[] {" in ways and "protected void onSwitched(String[] " in t, ways)
    if g not in ("word5", "charades", "forehead"):   # one board for all, or teams that every phone joins in turn
        check(f"{g}: the free seats say whose place they are, so the points find their person", "protected String placeFor(int i)" in t)

base, quiz, dom, odd, fore, cha, ask = (code(src(n + ".java")) for n in ("GameActivity", "QuizActivity", "DominoActivity", "OddOneActivity", "ForeheadActivity", "CharadesActivity", "AskActivity"))
card = body(base, "private void drawPause()")
check("the pause card says what the game says (switchNote), on two lines when it needs them", "String t = switchNote(!onPhonesNow());" in card and "setMaxLines(2)" in card)
check("«بنفس النقاط» is only said by a game that goes on", 'protected String switchNote(boolean toPhones) { return goesOnWith(toPhones) != null ? S.t("بنفس النقاط") : S.t("الجولة تبدأ من جديد"); }' in base)
check("domino: the card says that the tiles are dealt again, and only then are they", 'dealsAgain(toPhones) ? S.t("بنفس النقاط، وأحجار جديدة")' in dom and "else if (dealsAgain(false)) { later(null, 0); tb.redeal();" in dom and "!toPhones && tb.people() > 1" in dom)
check("odd-one: the card says that a new word comes, and only then does it", 'voting() ? S.t("بنفس النقاط، وكلمة جديدة")' in odd and "if (seats != null && voting()) { game.again(); deal(); }" in odd)
check("a phone with a name of the round sits in that name's place, in every game", "protected String[] joinSeats(int min, int max) { phones.room.sit(places(min)); return takeSeats(min, max, null); }" in base and "in = joinSeats(n[0], n[1])" in base.replace("String[] ", ""))
check("the quiz: its own room goes on with the names, the points and the question (goOn); a room that does not open leaves the round where it was", "room.goOn(asQuestions(round, rnd), over, places(n), g.points" in quiz and "if (turns != null) { closeRoom(); QuizBank.playing = true; return; }" in quiz)
check("the quiz and the question games: more questions are never ones of this round", "if (!in.contains(it.id)) rest.add(it)" in quiz and "ids.size()" in body(ask, "private void toRemote()"))
check("a round played both ways is no best result of one of them", "alone() && whole && before == 0" in ask and "big && had.length == 0 &&" in quiz and "more = !mixed &&" in code(src("GameTurns.java")))
check("«على جبيني» and «بدون كلام»: the round goes with the screen, and comes back when no phone came", "carried.into(i)" in fore and "if (carried != null) toRemote(true);" in fore and "HeadRound.from(getIntent())" in cha)
print("failed" if failed else "ok"); sys.exit(1 if failed else 0)
