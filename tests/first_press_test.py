#!/usr/bin/env python3
"""R-1330 to R-1334: whose turn it is stands large and lit with the name in every game, and nobody answers for somebody else. The rule of the first press runs on a plain JVM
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
check("R-1330: the block of whose turn it is is solid saffron with the name on more than half of its height, the picture on the person's colour, no outline and nothing that moves",
      "raised(GameLook.GOLD" in block and "h * .56f" in block and "scene.manIn(" in block and "round(colour" in block and not re.search(r"ringed|setStroke|scene\.man\(|animate", block))
check("R-1330: «خلية الحروف»: with somebody answering the remote has right and wrong for that person alone; no button gives the letter to another team, and with nobody only «ما أحد»",
      "ph ? says && chosen == 0 ? teamOf(buzzed) + 1 : 0 :" in hv and 'judge ? new String[] {S.t("إيه، صح"), S.t("لا، غلط")}' in hv and 'speaks(S.t("الجواب عند"), phones.room.name(buzzed)' in hv and "race.press(b)" in hv and "race.out(i)" in hv)
check("R-1330: the phone whose turn it is is lit as a whole, the others name them", "look(c.x && c.x.on ? 'mine' : 'game')" in page and "c.x && c.x.by" in page and "mine: ['#F2A93B'" in page)
sys.exit(1 if failed else 0)
