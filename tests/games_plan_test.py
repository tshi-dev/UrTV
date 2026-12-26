#!/usr/bin/env python3
"""The last points of the games' plan (REGRESSIONS R-925 to R-931): one question for one team is one point, a round can be played with no clock and still ends,
the characters are chosen with the remote, the five older games have real sounds, and the lines say plainly what happens."""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
tsv = dict(l.split("\t")[:2] for l in (ROOT / "i18n/en/saver.tsv").read_text(encoding="utf-8").splitlines() if "\t" in l)
reg, mw, mwa = src("GameRegistry.java"), src("MissingWord.java"), src("MissingWordActivity.java")

# ---- R-925: one point
how = next(l for l in reg.splitlines() if l.strip().startswith('{"missing-word",'))
points = re.findall(r'"((?:[^"\\]|\\.)*)"', how)[3]
check("R-925: the missing word: right is one point, with the hint too, and a steal is one point: one number in the rules, no other", "static final int POINT = 1;" in mw and not re.search(r"\bRIGHT = 10|HINT_COST|worth\(\)", mw + mwa))
check("R-925: the page of the rules says one point and no 10 or 5, in both languages", points.startswith("الجواب الصح بنقطة") and not re.search(r"\d", points) and "1 point" in tsv[points] and not re.search(r"\b(5|10)\b", tsv[points]), points)
check("R-925: the hint and the verdict say it on the screen; the results kept at 10 a word are not measured against the new ones", 'S.t("تلميح: أول حرف")' in mwa and "الصح بـ %s" not in mwa and mwa.count("الصح بنقطة") == 2 and 'kind = "point." +' in mwa)

# ---- R-926: no time
lh, kh, clock = src("LetterHiveActivity.java"), src("KhanatActivity.java"), src("GameClock.java")
hive = (APP / "games/hive/HiveGame.java").read_text(encoding="utf-8")
check("R-926: the missing word and the letter hive offer the word the other games have, last in the row, so a choice kept on a TV stays what it was", "SECONDS = {10, 15, 30, 0}" in mw and "SECONDS = {15, 20, 30, 0}" in hive
      and all(re.search(r'num\(30\)\), S\.t\("بدون وقت"\)\}, \d\)', t) for t in (mwa, lh)))
check("R-926: no time bar is drawn when there is no time (its share of nothing is not a number)", "if (total > 0) { bar = new TimeBar(" in mwa and "game.settings.seconds > 0) { bar = new TimeBar(" in lh and "running = ms > 0;" in clock)
check("R-926: the hive with no time offers no turn to the other team, which only comes when the time ends", 'c.hide("steal", HiveGame.SECONDS[c.picked("time")] == 0, S.t("تحتاج وقت للسؤال"))' in lh and "onChips(chips);" in lh)
check("R-926: with phones and no time the answers are still seen: five boxes, the missing word and the hive ask the phones before or without the clock",
      "screen == Screen.WRITING && (clock.running() || clock.total() == 0)" in kh and mwa.index("phones.room.typed(game.turn)") < mwa.index("|| !clock.running()) return;") and lh.index("phones.room.firstReplied()") < lh.index("game.tick();"))

# ---- R-929: plain lines
home = dict(l.split("\t")[:2] for l in (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8").splitlines() if "\t" in l)
shown = reg + src("QuizGamesActivity.java") + src("Words.java") + (ROOT / "docs/mockups/howto/TEXTS.md").read_text(encoding="utf-8")
phone = (ROOT / "android/launcher/src/main/java/sa/urtv/home/PhoneActivity.java").read_text(encoding="utf-8")
stiff = ("من يكملها؟", "أكمل الآية", "باختيار تمامها", "فما نستقبل جوال جديد", "المتصل يكمل عادي")
check("R-929: the stiff lines are gone from the games' list, the page of the rules and the phone's page, and from the English table", not [w for w in stiff if w in shown + phone or any(w in k for k in list(tsv) + list(home))], [w for w in stiff if w in shown + phone])
line = next(k for k in home if k.startswith("الرمز انكتب غلط خمس مرات، "))
check("R-929: the phone's page still says all of it: five wrong codes, no new phone, the connected one goes on, and what to do", line in phone and all(w in line for w in ("إضافة الجوالات", "الجوال المتصل", "أوقف التحكم وشغّله من جديد")) and "five times" in home[line])

# ---- R-927: the characters with the remote
import subprocess, tempfile
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, "-sourcepath", str(ROOT / "android/app/src/main/java"), str(APP / "GamePeople.java"), str(ROOT / "tests/GameFacesTest.java")], capture_output=True, text=True)
    r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.GameFacesTest"], capture_output=True, text=True) if c.returncode == 0 else c
    print(r.stdout, end=""); failed += r.stdout.count("FAIL ") if r.stdout.count("PASS ") + r.stdout.count("FAIL ") == 7 else 1
    if c.returncode: print("FAIL GameFacesTest does not compile", c.stderr[-600:])
ga, gf, prefs = src("GameActivity.java"), (APP / "GameFaces.java").read_text(encoding="utf-8") if (APP / "GameFaces.java").exists() else "", src("GamePrefs.java")
check("R-927: the character stands beside the name and is kept with it, slot by slot, on this TV; new names forget it too", 'getString("faces." + kind' in prefs and "nameCur[i] = nameFaces[i] = \"\"; saveNames(); GamePrefs.setFaces(" in ga and "GamePrefs.setFaces(this, nameKind, nameFaces); })" in ga)
check("R-927: not in the two games about the Quran, and not in the simple look, which draws no people", all("boolean facesOn() { return false; }" in src(n) for n in ("QuranVerseActivity.java", "QuranReciterActivity.java"))
      and {f.name for f in APP.rglob("*.java") if "boolean facesOn() { return false; }" in f.read_text(encoding="utf-8")} == {"QuranVerseActivity.java", "QuranReciterActivity.java"} and ga.count("facesOn() && scene.on()") == 2 and "!facesOn() ? null" in ga)
users = [n for n in ("DominoActivity", "OddOneActivity", "LiarActivity", "ChoiceActivity", "EngineGameActivity", "GameTurns") if "chosenFaces(" not in src(n + ".java")]
check("R-927: every game that asks for names takes the character with the name", not users and "return GamePeople.cast(chosenFaces(" in ga, users)
check("R-927: the page uses the characters that are there, draws them away from the keys and stops with the screen", "art().person(" in gf and "painter.execute(" in gf and "painter.shutdownNow()" in gf and "onDestroy() { closePhones(); closeFaces();" in ga and not re.search(r"0x[0-9A-F]{6,8}", gf))
sys.exit(1 if failed else 0)
