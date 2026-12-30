#!/usr/bin/env python3
"""«اقرأ الإيموجي» with its harder bank (4.4, docs/GAMES-NEW.md): the rules and the bank on a plain JVM (tests/EmojiGameTest.java) and the pins of the TV side. R-1820 to R-1825."""
import re, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent; APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed; print(("PASS " if ok else "FAIL ") + what + ("" if ok else f"  -> {extra}")); failed += not ok
src = lambda f: (APP / f).read_text(encoding="utf-8")
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-sourcepath", str(APP.parents[2]), "-d", t, *(str(APP / f) for f in ("games/AskRound.java", "games/emoji/EmojiGame.java", "MiniJson.java", "GameBundle.java", "QuizTeams.java", "QuizRoom.java")), str(ROOT / "tests/EmojiGameTest.java")], capture_output=True, text=True)
    check("the rules compile on a plain JVM", c.returncode == 0, c.stderr[-1500:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.EmojiGameTest", str(ROOT / "assets/games/emoji.gb")], capture_output=True, text=True); print(r.stdout, end="")
        check("the rules hold", r.returncode == 0 and "PASS R-1825" in r.stdout, r.stderr[-500:])
em, pk, gp = src("EmojiActivity.java"), src("PickActivity.java"), src("GamePrefs.java")
check("R-1820 the level a person chose counts; only a mixed round climbs, for the sides that play", "if (levelValue() != 0) return EmojiGame.pick(of, n" in em and "remoteOn(chips) ? GameTurns.sides(chips) : 1" in em and "EmojiGame.ladder(of, each, sides, Math.max(0, n - each * sides)" in em)
m = re.search(r'id\.equals\("emoji"\) \? (\d+) : RECENT_MAX', gp)
check("R-1821 the TV remembers a whole evening of them, not the last 100", m and int(m[1]) >= 300)
check("R-1823 one round has one seed: a new one only when a new round begins", "if (ids.isEmpty()) { deck.clear(); seed = rnd.nextLong(); }" in pk and "pool(), en, new Random(seed))" in pk)
check("R-1824, R-1825 the bank of a room is what works in its language and what this TV can draw", "EmojiGame.playable(v, S.en(), s -> draws(p, s))" in em and "SDK_INT >= 23) return p.hasGlyph(s)" in em)
sys.exit(1 if failed else 0)
