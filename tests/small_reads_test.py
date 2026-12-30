#!/usr/bin/env python3
"""R-1688 (30 December 2026): three small faults found by reading. Run: python3 tests/small_reads_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
read = lambda p: p.read_text(encoding="utf-8")
failed = 0


def check(name, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + name)
    failed += not ok


key = read(H / "StartHome.java").split("    boolean key(KeyEvent e) {")[1].split("\n    }\n")[0]
check("the volume, mute and power keys do their work while the count runs", 0 < key.find("if (AdhanKeys.reserved(k)) return false;") < key.find("if (!pressed()) return false;"))
main = read(H / "MainActivity.java").split("    private void keepNudgeClear() {")[1].split("\n    }\n")[0]
check("a notice of two sentences is measured line by line and never squeezed to half", 'split("\\n")) widest = Math.max(widest' in main and "NudgeFit.SHORT && nudgeAsk.getText().toString().indexOf('\\n') < 0" in main)
game = read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/GameActivity.java")
check("a phone that comes back leaves the pause alone while the rules are open", "if (gone && pauseCard && !howtoOpen) closePause();" in game)
sys.exit(1 if failed else 0)
