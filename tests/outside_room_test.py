#!/usr/bin/env python3
"""«جوالات من برا البيت بعد» (docs/LINK.md): the rules on a plain JVM (tests/OutsideRoomTest.java), and by the source that it is off for every room, kept nowhere, never there in kids mode or
behind the family lock, and closed with the room. The way itself, with real browsers: tests/quiz_crowd.test.mjs and tests/play_page.test.mjs."""
import pathlib, re, shutil, subprocess, sys, tempfile
ROOT = pathlib.Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
bad = 0
def check(name, ok, extra=""):
    global bad
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {extra}")); bad += not ok
def body(src, head):
    i = src.index(head); d = 0
    for j in range(src.index("{", i), len(src)):
        d += (src[j] == "{") - (src[j] == "}")
        if d == 0: return src[i:j + 1]
game, quiz, room = ((APP / f"{n}.java").read_text(encoding="utf-8") for n in ("GameActivity", "QuizActivity", "OutsideRoom"))
users = sorted(p.name for p in APP.glob("*.java") if re.search(r"\bnew (RelayLink|OutsideRoom)\(", p.read_text(encoding="utf-8")))
check("the phone room is opened in one place, by the person's press in the room", users == ["GameActivity.java", "HomesGame.java", "OutsideRoom.java"] and "new OutsideRoom(" not in (APP / "HomesGame.java").read_text() and game.count("new OutsideRoom(") == 1 and "new OutsideRoom(" in body(game, "private void switchOutside()"), users)
check("off for every room, and kept nowhere", "private OutsideRoom out; private boolean outOk" in game and not re.search(r"Prefs|SharedPref", room) and "Prefs" not in body(game, "private void switchOutside()"))
ask = body(game, "protected final void askOutside()")
check("offered only after the home app said that neither kids mode nor the family lock is on, asked again when the screen comes back; its no closes the way", "outOk = a.free; if (!outOk) closeOutside();" in ask and "outOk && !joining" in body(game, "private boolean outChoice()") and "else if (outOk &&" in body(game, "private void switchOutside()") and "if (roomServer() != null) askOutside();" in body(game, "protected void onResume()"), ask)
check("it ends with the room, in both kinds of room", "closeOutside();" in body(game, "protected final void closePhones()") and "closeOutside();" in body(quiz, "private void closeRoom()") and "closePhones();" in body(game, "protected void onDestroy()") and "closeRoom();" in body(quiz, "protected void onDestroy()"))
check("only urtv.tv, and only closed", 'RELAY = "wss://urtv.tv", PAGE = "https://urtv.tv/play#"' in room and "OutsideRoom.RELAY" in game)
check("the code on the screen changes only when the way is open", "outSeen == OutsideRoom.OPEN ? out.url() : link" in game)
if not shutil.which("javac"): print("SKIP the outside room: no javac"); sys.exit(1 if bad else 0)
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-sourcepath", str(APP.parents[2]), "-d", t, str(ROOT / "tests/OutsideRoomTest.java")], capture_output=True, text=True)
    check("compiles with no Android", c.returncode == 0, c.stderr[-1200:])
    r = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.OutsideRoomTest"], capture_output=True, text=True); print(r.stdout, end="")
    check("the rules hold", r.returncode == 0, r.stderr[-800:])
sys.exit(1 if bad else 0)
