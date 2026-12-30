#!/usr/bin/env python3
"""R-1688 to R-1690 (30 December 2026): small faults found by reading. Run: python3 tests/small_reads_test.py"""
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
check("a notice of two sentences is measured line by line and goes under the row before it is squeezed to half", 'split("\\n")) widest = Math.max(widest' in main and "NudgeFit.SHORT && nudgeAsk.getText().toString().indexOf('\\n') >= 0) nudgeFit = NudgeFit.UNDER;" in main)
game = read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/GameActivity.java")
check("a phone that comes back leaves the pause alone while the rules are open", "if (gone && pauseCard && !howtoOpen) closePause();" in game)
heal = read(H / "A11yHeal.java").split("@Override public void onReceive(")[1]
check("R-1689: the add-on is asked when the TV starts, before the check that waits for its answer", 0 < heal.find("Extras.refresh();") < heal.find("check(app, why)"))
rule, notice = read(H / "UpdateNoticeRule.java"), read(H / "UpdateNotice.java")
check("R-1690: a release that gave no answer is asked again in half an hour, not in 6", "RETRY_MS = 30 * 60_000L" in rule and "return now - EVERY_MS + RETRY_MS;" in rule and 'if (build <= 0 || missed) sp.edit().putLong("at_" + asked, UpdateNoticeRule.failedAt(System.currentTimeMillis())).putLong("at_" + ch, UpdateNoticeRule.failedAt(' in notice)
sys.exit(1 if failed else 0)
