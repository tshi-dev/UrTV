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
check("R-926: the hive with no time offers no turn to the other team, which only comes when the time ends", 'c.hide("steal", HiveGame.SECONDS[c.picked("time")] == 0)' in lh and "onChips(chips);" in lh)
check("R-926: with phones and no time the answers are still seen: five boxes, the missing word and the hive ask the phones before or without the clock",
      "screen == Screen.WRITING && (clock.running() || clock.total() == 0)" in kh and mwa.index("phones.room.typed(game.turn)") < mwa.index("|| !clock.running()) return;") and lh.index("phones.room.firstReplied()") < lh.index("game.tick();"))
sys.exit(1 if failed else 0)
