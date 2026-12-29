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

sys.exit(1 if failed else 0)
