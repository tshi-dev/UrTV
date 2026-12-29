#!/usr/bin/env python3
"""The faults three reviews found in the games before beta 3 (R-1600 to R-1612): the rules on a plain JVM (GamesFairTest.java, GamesFairClockTest.java), and what each
screen does with them by its source (there is no emulator here)."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return re.sub(r"/\*.*?\*/|//[^\n]*", "", (APP / n).read_text(encoding="utf-8"), flags=re.S)
def part(s, start, end="\n    }\n"): return s.split(start, 1)[1].split(end, 1)[0] if start in s else ""

if not shutil.which("javac"):
    print("SKIP games fair: no javac"); sys.exit(1)
for main in ("GamesFairTest", "GamesFairClockTest"):
    with tempfile.TemporaryDirectory() as tmp:
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-sourcepath", str(ROOT / "android/app/src/main/java"), "-d", tmp, str(ROOT / f"tests/{main}.java")], capture_output=True, text=True)
        check(f"{main} compiles on a plain JVM", c.returncode == 0, c.stderr[-900:])
        if c.returncode: continue
        r = subprocess.run(["java", "-cp", tmp, f"sa.urtv.screensaver.{main}"], capture_output=True, text=True, timeout=120)
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")): print(line); failed += line.startswith("FAIL")
        check(f"{main} ran to its end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-600:])

# R-1600
art, numbers = src("GameArt.java"), src("NumbersActivity.java")
check("R-1600: leaving a game never recycles a picture that may still be drawn: they are let go; «أرقام البيت» lets its own go too",
      "recycle()" not in part(art, "synchronized void close() {") and "kept.clear();" in part(art, "synchronized void close() {") and "art.close();" in part(numbers, "protected void onDestroy() {", "\n"))

# R-1602
ask, said, party, engine = src("AskActivity.java"), src("WhoSaidActivity.java"), src("PartyActivity.java"), src("EngineGameActivity.java")
check("R-1602: the seconds beside the fastest come from the press and the pauses that lay before it, never from a start that the pause has moved",
      "took[p] = answers.elapsed(phones.room.repliedAt(p));" in ask and "times.elapsed(game.when(one))" in said and not re.search(r"(repliedAt\(p\)|when\(one\)) - ", ask + said)
      and all(f"if (paused) {n}.pause(now); else {n}.resume(now);" in s and f"{n}.start(" in s for n, s in (("answers", ask), ("times", said), ("answers", party))))
check("R-1603: a game made of blocks counts by when the phone was pressed, not by when the TV read it (two in one reading were level, and the first seat won)", "eng.answer(p, a, tookOf(p))" in engine and "answers.elapsed(phones.room.repliedAt(p))" in party)

# R-1604 to R-1606
hive, khanat = src("LetterHiveActivity.java"), src("KhanatActivity.java")
def before(s, a, b): return a in s and b in s and s.index(a) < s.index(b)
tick, keys, switch = part(hive, "protected void onTick(long now) {"), part(hive, "protected void onKey("), part(hive, "protected void onSwitched(")
check("R-1604: the hive: a press on its way holds the time, and wins over the remote's «اكشف الجواب» that came after it", "waits && game.grace()" in tick and before(tick, "heard()", "game.tick();") and before(keys, "if (ok && heard()) return;", "game.reveal()"))
check("R-1604: the same in a game made of blocks", "age < total + 500 && waits" in part(engine, "protected void onTick(") and 'if (ok && !(eng.item().t.equals("buzz") && heard())) toReveal();' in engine)
check("R-1605: the switch in the hive: who was answering is let go through again(), and a question whose time is up or whose answer is out is still judged by hand", "if (buzzed >= 0) game.again();" in switch and before(switch, "game.again();", "buzzed = -1;") and "byHand = game.phase() == HiveGame.Phase.JUDGE || game.timeUp()" in switch
      and "ph = onPhones() && !byHand" in keys and "byHand || !onPhones() ? 3" in hive and "judge && hand ? three" in hive and "byHand = false;" in part(hive, "private void toBoardPhones() {") and "byHand = false;" in part(hive, "private void toAskPhones() {", "\n"))
check("R-1606: «خمس خانات»: the first phone is the finisher when the clock ends the writing and when the host presses «خلّصنا»; its eight seconds stand still in a pause and never reach the next letter",
      "game.stopWith(onPhones() ? firstSeat : -1)" in khanat and "hear(System.currentTimeMillis()); if (firstSeat >= 0) { written(); return; }" in khanat and "graceAt += now - pausedAt" in khanat and before(part(khanat, "private void sendForms() {"), "firstSeat = -1;", "if (!onPhones()) return;"))

# R-1607: what came in the last moment is read before the answer is shown
def first_in(s, start, a, b): return before(part(s, start), a, b)
S = {n: src(n + "Activity.java") for n in ("Author", "Draw", "Guess", "Liar", "Night", "MissingWord", "Forehead", "QuranReciter", "Link", "Charades", "Leagues", "Game")}
reads = {
    "the question games": first_in(ask, "private void reveal() {", "read();", "game.reveal();"),
    "blocks": 'if (!eng.item().t.equals("buzz")) read();' in engine and before(engine, 'equals("buzz")) read();', "eng.reveal();"),
    "who said it": "private void reveal() { read(); if (game.reveal())" in said,
    "the reciter": "private void reveal() { read(); if (game.reveal())" in S["QuranReciter"] and "else { reveal(); return; }" in S["QuranReciter"],
    "who wrote it": first_in(S["Author"], "private void reveal() {", "read();", "game.reveal();") and "{ read(); game.endWrite();" in S["Author"],
    "draw": first_in(S["Draw"], "private void toReveal() {", "read();", "game.endRound();"),
    "guess": first_in(S["Guess"], "private void toAnswer() {", "read();", "game.endBids();") and "answered(t == null ? new ArrayList<>() : Arrays.asList(t));" in S["Guess"],
    "the liar": first_in(S["Liar"], "private void reveal() {", "read();", "game.reveal();"),
    "the night": first_in(S["Night"], "private void toDay() {", "read();", "game.endNight();"),
    "the missing word": before(part(S["MissingWord"], "protected void onKey("), "if (heard()) return;", "game.reveal();"),
    "the forehead": first_in(S["Forehead"], "protected void onTick(", "taps();", "game.tick();"),
    "the hidden word": before(part(S["Link"], "protected void onTick("), "heard()) return;", "timeOver();"),
}
check("R-1607: every game reads the phones once more before it shows an answer or ends the time", all(reads.values()), [k for k, v in reads.items() if not v])
link = S["Link"]
check("R-1608: «الكلمة المخفية»: going on from the end of a turn never sends the captain's card again, so a clue that is being written stays; only a new captain gets one",
      "if (onPhones() && !captains() && captains[game.turn - 1] >= 0) go(Screen.PLAY); else turn();" in link and "case TURN: if (back) openPause(); else if (ok) onward(); return;" in link and "age() >= TURN_MS) onward();" in link)
# R-1609
cha, game = S["Charades"], S["Game"]
check("R-1609: «على جبيني» with one remote explains itself, not «بدون كلام», and «وصّف» says to describe: the lines, the rules and the screens",
      'return behind ? "forehead" : described() ? HowToScript.DESCRIBE : id();' in cha and 'behind ? GameHowTo.of(GameRegistry.howto("forehead"))' in cha and "described(), 2, 60, 2" in cha and "s.step == 0 ? Screen.BACK" in cha
      and "new HowToScript(howtoKey(), HowToScript.REMOTE" in game and "mark(" in src("PhonePlay.java") and src("PhonePlay.java").count("ctx.howtoKey()") == 2)
# R-1611, R-1612
check("R-1611: the pairs that are shown at the end keep their numbers and letters (a check stood in their place)", engine.count("reveal ? PAIRED : STAMP, w, h") == 2 and "PAIRED = 5" in game and re.search(r"boolean gold = [^,;]*state == PAIRED", game) and re.search(r"boolean sign = [^;]*;", game) and "PAIRED" not in re.search(r"boolean sign = [^;]*;", game).group(0))
leagues = {a: b for a, b in re.findall(r'\{"([^"]+)", "([^"]+)"\}', src("Prefs.java").split("LEAGUES = {", 1)[1].split("};", 1)[0])}
check("R-1612: the search of the leagues finds the name that is on the screen, in English too", "LeagueGroups.matches(query, S.tv(l[1]), l[1], l[0])" in S["Leagues"] and len(leagues) > 10)

sys.exit(1 if failed else 0)
