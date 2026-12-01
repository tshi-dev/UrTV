#!/usr/bin/env python3
"""R-514 (the design review S8, rc2 «كنبة»): the home's date read «١ ديسمبر٢٠٢٦», no space between the month and the year. The day and month
come from one pattern, the year from another, and GregDate.java joins them with one plain space (cleaning marks and odd spaces).
    python3 tests/gregdate_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
main = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

check("the home builds its Gregorian line from the day-month and the year apart, joined by GregDate",
      'gregFormat = new SimpleDateFormat("d MMMM", new Locale("ar"))' in main and 'gregYear = new SimpleDateFormat("y", new Locale("ar"))' in main
      and "GregDate.line(gregFormat.format(now.getTime()), gregYear.format(now.getTime()))" in main and "gregYear.setTimeZone(ZoneFix.zone(tz));" in main)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "android/launcher/src/main/java/sa/urtv/home/GregDate.java"), str(ROOT / "tests/GregDateRun.java")], check=True)
        got = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.GregDateRun"], check=True, capture_output=True).stdout.decode("utf-8").split("\n")[:-1]
    want = ["١ ديسمبر ٢٠٢٦"] * 4 + ["١ ديسمبر"]
    check("a space between day, month and year whatever the formatter put there (marks, no-break and narrow spaces, none)", got == want, got)
else:
    print("SKIP GregDate run: no javac here"); failed += 1
sys.exit(1 if failed else 0)
