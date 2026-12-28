"""Fastest, two homes. A JVM, no Android or network."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as out:
    subprocess.run(["javac", "-encoding", "UTF-8", "-sourcepath", "android/app/src/main/java",
                    "-d", out, "tests/HomeRoundTest.java"], cwd=root, check=True)
    subprocess.run(["java", "-cp", out, "sa.urtv.screensaver.HomeRoundTest"], cwd=root, check=True)

app = root / "android/app/src/main/java/sa/urtv/screensaver"
src = {f.name: f.read_text(encoding="utf-8") for f in app.glob("*.java")}
screen, game, quiz = src["HomesScreen.java"], src["HomesGame.java"], src["QuizActivity.java"]
def check(name, ok):
    print(("PASS " if ok else "FAIL ") + name)
    assert ok, name
check("a match is opened in one place, after a fresh yes of both gates and the person's own press", [n for n in src if "new HomesGame(" in src[n]] == ["HomesScreen.java"]
      and "boolean yes = AdGate.homes(" in screen and "if (allowed && menu && requested != null && game == null) {" in screen
      and "return read(app).free && GuestsMask.clearForPlay(app);" in src["AdGate.java"] and "return ask(app) == 0 && !kept(app);" in src["GuestsMask.java"])
check("nothing of it is kept, and nothing of the home is read", not any(w in screen + game + src["HomeWire.java"] + src["HomeRound.java"] for w in ("Prefs", "HomeStore", "GamePeople", "Build.", "Log.")))
check("leaving the screen or closing the room ends the link", "homes.pause(); super.onPause()" in quiz and "homes.close();" in quiz[quiz.index("void closeRoom()"):][:120])
check("hidden until the server is ready: with the switch off nothing asks, shows a choice or opens a link", "static final boolean READY = false;" in screen
      and "void resume(GameChips c) {\n        if (!READY) return;" in screen and "if (allowed == yes || normal == null) return;" in screen and "if (!allowed || !ok" in screen)
check("R-1345 Back while the phone hands over: the links are read once, then stopped", "RelayLink l = link, p = phone;" in game and "if (p != null) p.stop();" in game)
check("R-1346 the room of phones from the round before is closed before a match", 0 < screen.index("a.closeRoom(); menu = true;") < screen.index("game = new HomesGame("))
check("R-1347 no answer about kids mode, the lock and the guests ends the match, and guests who come before the start stop it",
      "if (checking && SystemClock.elapsedRealtime() - askedAt >= NO_ANSWER) { generation++; checking = false; allow(false); close();" in screen and "allow(yes && !GuestsMask.on(a));" in screen)
