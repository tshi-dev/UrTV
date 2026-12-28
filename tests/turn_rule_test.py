#!/usr/bin/env python3
"""4.4 «دور مين؟»: whose turn it is, how long is left of it, who comes after, beside the watching time and the children's every day; a TV nobody used for an hour, a power cut, a clock somebody
moves, the adhan, guests, and 400 families in any order. TurnRule.java, KidsDay.java, WatchRule.java and WatchClock.java run for real (tests/TurnRuleRun.java). Run: python3 tests/turn_rule_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
if not shutil.which("javac"):
    print("SKIP turn rule: no javac here")
    sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f) for f in ("SleepWindow.java", "ZoneFix.java", "ZoneTable.java", "WatchClock.java", "WatchRule.java", "KidsDay.java", "KhatmaRule.java", "TurnRule.java")],
                    str(ROOT / "tests/TurnRuleRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.TurnRuleRun"], check=True, capture_output=True).stdout.decode()
rows = [l.split("\t") for l in out.split("\n") if l]
failed = 0
for name, res in rows:
    print(("PASS " if res == "ok" else "FAIL ") + name)
    failed += res != "ok"
want = (ROOT / "tests/TurnRuleRun.java").read_text(encoding="utf-8").count('        check("')
print(("PASS " if len(rows) == want else "FAIL ") + f"every check ran ({len(rows)} of {want})")
failed += len(rows) != want
sys.exit(1 if failed else 0)
