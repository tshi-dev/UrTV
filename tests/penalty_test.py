#!/usr/bin/env python3
"""«ركلات الترجيح» (docs/GAMES-NEW.md): its rules on a plain JVM (tests/PenaltyTest.java), what a phone that reads every message can learn (tests/PenaltyRoomTest.java, the real room), and the
pins that keep the choice on the TV: who may read it, what is written down, what the screen says. The phone's page: tests/penalty_phone_page.test.mjs. Needs javac."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1

if not shutil.which("javac"):
    print("SKIP penalty: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    src = [str(APP / "games/penalty/PenaltyGame.java"), *(str(APP / f"{n}.java") for n in ("PhoneRoom", "GamePhoneRoom", "FirstPress", "PhoneTurn", "LinkCaptains", "GamePeople", "QuizRoom", "QuizServer", "DigitsText")),
           str(ROOT / "tests/PenaltyTest.java"), str(ROOT / "tests/PenaltyRoomTest.java")]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *src], capture_output=True, text=True)
    check("the rules and the room compile on a plain JVM", c.returncode == 0, c.stderr[-800:])
    if c.returncode == 0:
        for main in ("PenaltyTest", "sa.urtv.screensaver.PenaltyRoomTest"):
            r = subprocess.run(["java", "-cp", tmp, main], capture_output=True, text=True, timeout=120)
            for line in r.stdout.splitlines():
                if line.startswith(("PASS", "FAIL")):
                    print(line[:900])
                    if line.startswith("FAIL"): failed += 1
            check(f"{main} ran to the end", r.returncode == 0 and "PASS" in r.stdout or "FAIL" in r.stdout, r.stderr[-600:])

def text(p): return (ROOT / p).read_text(encoding="utf-8")
def body(s, head):
    i = s.index(head); j = s.index("{", i); d = 0
    for k in range(j, len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]
act, art, rules, reg = (text(APP / n) for n in ("PenaltyActivity.java", "PenaltyArt.java", "games/penalty/PenaltyGame.java", "GameRegistry.java"))
ask, read, taken = body(act, "private void askOne("), body(act, "private void read("), body(act, "private void taken(")
room = text("tests/PenaltyRoomTest.java")

# ---- the choice stays in the game until both are ready
check("a phone's card says what its own person does (the ball or the gloves) and nothing of the other side: the same card PenaltyRoomTest reads",
      '"{\\"goal\\":\\"" + (keeps(s) ? "k" : "b") + "\\",\\"side\\":" + s + "}"' in ask and '\\"goal\\":\\"" + (keeper ? "k" : "b") + "\\",\\"side\\":" + side' in room and "chosen" not in ask and "Part(" not in ask)
check("what a phone sent goes into the rules and off that phone's card at once, with words that do not say it", "game.choose(s, p)" in read and "GamePhoneRoom.WAIT" in taken and "Part(" not in taken + read and not re.search(r"num\(|\bp\b\s*\+", taken + read))
check("the parts are asked for only where the ball lands and the result is drawn, and to push the keeper: never on the screen of the choice, nor at «جاهزين؟»",
      all("Part(" not in body(act, h) for h in ("private void choosing(", "private void card(", "private void tell(", "private void ask(", "protected void onSwitched(", "protected void onKey(")) and "Part(" not in act[act.index("case MOMENT:"):act.index("case RESULT: shown()")])
check("both parts are secret in the rules until kick(): private, given out as -1, and the game's own text has no part in it",
      re.search(r"private[^;]*\bsecret\b", rules) and "Part()" not in body(rules, "public String toString(") and "secret" not in body(rules, "public String toString("))
check("nothing of the game is written to a log, a file, the preferences or another screen", not re.search(r"\bLog\.|System\.out|printStackTrace|getSharedPreferences|openFile|putExtra|sendBroadcast|Toast", act + art + rules))
key = body(act, "protected void onKey(")
check("one remote: the same sound and the same screen for every key (no word, colour or tone depends on the part), and a key held down never chooses for the other one",
      key.count("came();") == 1 and "came(part" not in key and "effect(" not in key and "play(" not in key and "if (held || part < 0) return;" in key and "e.getEventTime()" in body(act, "public boolean dispatchKeyEvent(") and "held = at - pressed < PRESS_MS || at - shown < PRESS_MS; pressed = at;" in body(act, "public boolean dispatchKeyEvent("))
check("the left of the remote is the left of the goal in both languages", "(dx > 0) == rtl ? 0 : 2" in key and "Gravity.LEFT | Gravity.TOP" in act)

# ---- what moves, and a weak TV
fly = body(act, "private void fly(")
check("the ball flies by pushing two views; nothing in the drawing asks to be drawn again", "TRANSLATION_X" in fly and "invalidate" not in act + art and "postOnAnimation" not in act + art and "redraw" not in fly)
check("nothing bounces: no overshoot, bounce or spring", not re.search(r"Overshoot|Bounce|Anticipate|Spring", act + art))
check("with animations off or on a weak TV the result is there at once", "if (scene.moves) go(Screen.MOMENT); else { game.kick(); result(); }" in act)
check("a phone that sleeps never stops the game, and one that left is passed over", "age() >= CHOOSE_MS" in read and "away(now[s])" in read)

# ---- «طريقة اللعب» shows the same goal
show = text(APP / "HowToShow.java")
check("the moving how-to: 1 is on the left in both languages, on its phone and its small TV, and its remote presses the key of the part that is then shown (▶ for 3)",
      "return en ? i : 2 - i;" in show and "14 + spot(en, i) * 97" in show and "72 + spot(en, i) * 114" in show and "beat < 2 ? rtl ? HowToScene.PREV : HowToScene.NEXT" in act and "game.choose(0, 2)" in body(act, "protected void howtoPose("))

# ---- its place among the games
check("hidden until the release file opens it (docs/GAMES-RELEASE.md)", re.search(r'HELD = \{[^}]*"penalty"', reg))
check("a secret game with a way for one remote, two people at least", all(re.search(n + r' = \{[^}]*"penalty"', reg) for n in ("SECRET", "REMOTE_WAY", "PHONE_GAMES")) and 'case "penalty": return new int[] {2, 12};' in reg)
check("the end counts as a finished game for the support question and the home's own numbers", "play(QuizSound.FANFARE)" in body(act, "private void over(") and "ended(score, names)" in act)
page = text("assets/quiz/game.html")
check("the phone's page draws the goal only for a card that asks for it; any other pick card is as it was", "if (c.kind === 'pick' && c.x && c.x.goal) return goalCard(c, got);" in page and "goalCard" not in text("assets/quiz/play.html"))
sys.exit(1 if failed else 0)
