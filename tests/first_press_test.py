#!/usr/bin/env python3
"""R-1350 to R-1354: whose turn it is stands large and lit with the name in every game, and nobody answers for somebody else. The rule of the first press runs on a plain JVM
(tests/FirstPressTest.java); then every game of the registry is held to it: how it is answered, and where its screen shows who."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / f"{n}.java").read_text(encoding="utf-8")

if not shutil.which("javac"): print("SKIP first press: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, str(APP / "FirstPress.java"), str(ROOT / "tests/FirstPressTest.java")], capture_output=True, text=True)
    check("the rule compiles on a plain JVM", c.returncode == 0, c.stderr[-600:])
    out = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.FirstPressTest"], capture_output=True, text=True).stdout if c.returncode == 0 else ""
    print(out, end=""); failed += out.count("FAIL "); check("the rule's test ran to the end", out.count("PASS ") >= 9)

hv, ga, page = src("LetterHiveActivity"), src("GameActivity"), (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
block = ga[ga.index("FrameLayout speaks("):]; block = block[:block.index("root.addView(f,")]
check("R-1350: the block of whose turn it is is solid saffron with the name on more than half of its height, the picture on the person's colour, no outline and nothing that moves",
      "raised(GameLook.GOLD" in block and "h * .56f" in block and "scene.manIn(" in block and "round(colour" in block and not re.search(r"ringed|setStroke|scene\.man\(|animate", block))
check("R-1350: «خلية الحروف»: with somebody answering the remote has right and wrong for that person alone; no button gives the letter to another team, and with nobody only «ما أحد»",
      "ph ? says && chosen == 0 ? teamOf(buzzed) + 1 : 0 :" in hv and 'judge ? new String[] {S.t("إيه، صح"), S.t("لا، غلط")}' in hv and 'speaks(S.t("الجواب عند"), phones.room.name(buzzed)' in hv and "race.press(b)" in hv and "race.out(i)" in hv)
check("R-1350: the phone whose turn it is is lit as a whole, the others name them", "look(c.x && c.x.on ? 'mine' : 'game')" in page and "c.x && c.x.by" in page and "mine: ['#F2A93B'" in page)
# every game of the registry: who may answer, and what in its source puts that name on the shared block (or, when everyone answers at once, what keeps the answers hidden)
GAMES = {
    "quiz": ("Quiz", "all", ["fastest("]), "khanat": ("Khanat", "all", ["speaks(", "firstReplied()"]), "missing-word": ("MissingWord", "turn", ["middle(", "room.lit(game.turn)", "room.others("]),
    "odd-one": ("OddOne", "turn", ["speaks(line, names[sp]", "phoneVote() ? tally()"]), "charades": ("Charades", "turn", ["middle(", "room.lit(", "room.others("]),
    "letter-hive": ("LetterHive", "press", ["speaks(", "race.press(", "room.turn("]), "word5": ("Word5", "together", []), "domino": ("Domino", "turn", ['speaks("", head, who[g.turn()]']),
    "forehead": ("Forehead", "turn", ["middle(", "room.lit(", "room.others("]), "author": ("Author", "all", ["moment("]), "closest": ("Closest", "all", []), "liar": ("Liar", "all", ["moment(", "room.replied("]),
    "emoji": ("Emoji", "all", []), "link": ("Link", "turn", ["speaks("]), "night": ("Night", "all", ["room.replied("]), "draw": ("Draw", "turn", ["drawer(", "room.lit("]), "quran-verse": ("QuranVerse", "all", []),
    "reciter": ("QuranReciter", "all", []), "who-said": ("WhoSaid", "all", ["fastest("]), "maths": ("Math", "all", []), "logic": ("Logic", "all", []),
    "penalty": ("Penalty", "all", ['S.t("دور %s", name(t))', "phones.room.reply(now[s], cards[s])"]),   # the two who have this kick choose at the same time, unseen; with one remote the name stands over the goal
}
ids = re.findall(r'new Game\("([^"]+)"', src("GameRegistry")); ids = [i for i in ids if i != "packs"]   # the packs row is storage, not a game
check("R-1351: every game of the registry has its row here: a new game says who may answer and where the name stands", set(ids) == set(GAMES), set(ids) ^ set(GAMES))
for g, (f, how, marks) in GAMES.items():
    s = src(f + "Activity"); gone = [m for m in marks if m not in s]
    check(f"R-1351: {g} ({how}): the name of who answers stands on the shared block", not gone and (how not in ("press", "turn") or marks), gone)
# the games without a marker of their own get it from the screen they share
share = {"AskActivity": ["fastest(", "speaks("], "PartyActivity": ["speaks("], "EngineGameActivity": ["speaks(", "room.turn("], "GuessActivity": ["speaks(", "room.others(", "room.lit("], "TeamTurnView": ["whose("]}
for f, marks in share.items(): check(f"R-1351: {f}: the shared block", all(m in src(f) for m in marks), marks)
check("R-1351: the question games stand on the shared question screen", all(re.search(r"extends (Ask|Pick)Activity", src(f + "Activity")) for f in ("Closest", "Emoji", "Math", "Logic", "QuranVerse")) and "extends AskActivity" in src("PickActivity"))
check("R-1352: «واحد مو معنا» with phones: the votes decide, the remote names nobody", "if (phoneVote()) return;" in src("OddOneActivity") and "everyone(n > COLS ? 262 : 330, !phoneVote())" in src("OddOneActivity"))
sys.exit(1 if failed else 0)
