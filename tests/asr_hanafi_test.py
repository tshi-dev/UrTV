#!/usr/bin/env python3
"""R-1031 (the owner, 25 December 2026: «let's add Islamic variety and Islamic coverage»): every authority's calculation can be chosen by hand for any city, and
«وقت العصر» has the Hanafi Asr. Both are choices: until somebody chooses, every time stays what it was. The home's arithmetic (Java), the settings' side and the page
(src/template.html) are each held against Aladhan's own answer with school=1 for twelve countries (tests/asr_hanafi.tsv).
No network. Needs javac; the page's part is tests/asr_hanafi_page.mjs.   Run: python3 tests/asr_hanafi_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def java(files, cls, *args):
    global failed
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, files)], check=True, capture_output=True)
        run = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, cls, *args], capture_output=True)
    out = run.stdout.decode("utf-8")
    print(out, end="")
    if run.returncode or "FAIL" in out:
        print(run.stderr.decode("utf-8", "replace")[-600:])
        failed += 1


read = lambda p: p.read_text(encoding="utf-8")
prefs, settings, receiver, sh = read(APP / "Prefs.java"), read(APP / "SettingsActivity.java"), read(APP / "SaverReceiver.java"), read(ROOT / "optimize/saver.sh")
check("the default is the standard Asr, and only the two names are kept", 'ASR = {{"standard", ' in prefs and '"hanafi"' in prefs)
check("the row «وقت العصر» is there, and not with the Ja'fari, which has its own Asr", '"وقت العصر"' in settings and re.search(r"JAFARI[^\n]*\n?[^\n]*وقت العصر", settings) is not None)
numbers = re.search(r"CHOICES = \{(.*?)\};", read(APP / "PrayerMethod.java"), re.S).group(1)
numbers = re.findall(r'"(\d+)"', numbers)
m = re.search(r"jafari\|gulf\|auto\|([\d|]+)\)", sh)
check("saver.sh takes the same numbers as the TV's list", m and m.group(1).split("|") == numbers, m and m.group(1))
m = re.search(r'tuple\("([\d ]+)"\.split', read(ROOT / "optimize/settings_move.py"))
check("... and so does the copy of the settings to another TV", m and m.group(1).split() == numbers, m and m.group(1))
check("saver.sh asr standard|hanafi sends it, and the adhan is set again", 'SET "--es asr $2"' in sh and "standard|hanafi)" in sh and 'getStringExtra("asr")' in receiver)
if shutil.which("javac"):
    java([HOME / "tilawah/PrayerMath.java", HOME / "tilawah/PlaceFragment.java", HOME / "tilawah/PrayerAdjust.java", HOME / "ZoneFix.java", HOME / "ZoneTable.java",
          ROOT / "tests/AsrHanafiRun.java"], "sa.urtv.home.tilawah.AsrHanafiRun", str(ROOT / "tests/asr_hanafi.tsv"))
    java([APP / "PrayerMethod.java", APP / "Cities.java", APP / "Location.java", ROOT / "tests/AsrChoiceRun.java"], "sa.urtv.screensaver.AsrChoiceRun")
else:
    print("SKIP the JVM part: no javac here")
sys.exit(1 if failed else 0)
