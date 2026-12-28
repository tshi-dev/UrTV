#!/usr/bin/env python3
"""4.5 «ختمة البيت»: the days a goal can be (KhatmaDays), run as it is: the end of this month (of the next one when this is nearly over) and the last day of Ramadan, from any day of
the year; a TV with no Hijri calendar is offered the month only.
Run: python3 tests/khatma_days_test.py"""
import datetime
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "android/launcher/src/main/java/sa/urtv/home/KhatmaDays.java"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


check("no Android in it", "import android" not in SRC.read_text(encoding="utf-8"))
if not shutil.which("javac"):
    print("SKIP the days: no javac here")
    sys.exit(1 if failed else 0)
first = datetime.date(2026, 1, 1)
every = [str(first + datetime.timedelta(days=i)) for i in range(0, 1500)]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SRC), str(SRC.with_name("EidRule.java")), str(ROOT / "tests/KhatmaDaysRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.KhatmaDaysRun", *every], capture_output=True, text=True, check=True).stdout
got = {l.split("\t")[0]: l.split("\t")[1:] for l in out.splitlines()}
D = datetime.date.fromisoformat
check("the end of this month", got["2026-12-01"][0] == "m2026-12-31" and got["2027-02-10"][0] == "m2027-02-28" and got["2028-02-10"][0] == "m2028-02-29", got["2027-02-10"])
check("seven days before its end it is still this month, six days are the next one's", got["2026-12-24"][0] == "m2026-12-31" and got["2026-12-25"][0] == "m2027-01-31", got["2026-12-25"])
check("from any day: a month's last day, a week to five weeks ahead", not [d for d, g in got.items() if not (7 <= (D(g[0][1:]) - D(d)).days <= 37 and (D(g[0][1:]) + datetime.timedelta(1)).day == 1)])
# Umm al-Qura (Java's own): 1447, 1448 and 1449
check("the last day of the next Ramadan", [got[d][1] for d in ("2026-01-01", "2026-12-24", "2027-12-24")] == ["r2026-03-19", "r2027-03-08", "r2028-02-25"], [got[d][1] for d in ("2026-01-01", "2026-12-24", "2027-12-24")])
end = got["2026-12-24"][1][1:]
check("in Ramadan it is this one's, on its last day too, and the day after it the next one's",
      got[str(D(end) - datetime.timedelta(10))][1][1:] == end and got[end][1][1:] == end and D(got[str(D(end) + datetime.timedelta(1))][1][1:]) > D(end) + datetime.timedelta(300), got[end])
check("from any day: never behind it, never more than a year and a bit ahead", not [d for d, g in got.items() if not 0 <= (D(g[1][1:]) - D(d)).days <= 385])
check("no Hijri calendar: no Ramadan to choose, and the month is there", {g[2] for g in got.values()} == {""})
print("khatma days: " + ("all good" if not failed else f"{failed} failed"))
sys.exit(1 if failed else 0)
