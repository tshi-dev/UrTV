#!/usr/bin/env python3
"""«وقت الأطفال كل يوم»: so many minutes a day (school days and the weekend apart) or until an hour, what counts and what does not, restarts, a clock that somebody moves, the
parents' extra time, and 400 families in any order. KidsDay.java, WatchRule.java and WatchClock.java run for real (tests/KidsDayRun.java). Run: python3 tests/kids_day_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
if not shutil.which("javac"):
    print("SKIP kids day: no javac here")
    sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f) for f in ("SleepWindow.java", "ZoneFix.java", "ZoneTable.java", "WatchClock.java", "WatchRule.java", "KidsDay.java")],
                    str(ROOT / "tests/KidsDayRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.KidsDayRun"], check=True, capture_output=True).stdout.decode()
rows = [l.split("\t") for l in out.split("\n") if l]
failed = 0
for name, res in rows:
    print(("PASS " if res == "ok" else "FAIL ") + name)
    failed += res != "ok"
want = (ROOT / "tests/KidsDayRun.java").read_text(encoding="utf-8").count('        check("')
print(("PASS " if len(rows) == want else "FAIL ") + f"every check ran ({len(rows)} of {want})")
failed += len(rows) != want
sys.exit(1 if failed else 0)
