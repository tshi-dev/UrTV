#!/usr/bin/env python3
"""4.4 «أجزاء UrTV», design review S17 (R-516): «المواقيت والأذان» and «تلاوة وأذان» both named the adhan, and turning «تلاوة وأذان» off did not stop it
(AdhanReceiver reads «prayer»). The adhan is named by one part only: the second is «تلاوة». Every setting stays reachable: the rows keep their
names and their parts, and the settings search still finds them. Run: python3 tests/parts_names_test.py"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")

parts, hub, words, tsv = read(APP / "Parts.java"), read(APP / "SettingsHub.java"), read(APP / "Words.java"), read(ROOT / "i18n/en/saver.tsv")
names = dict(re.findall(r'\{(PRAYER|TILAWAH|MATCHES|MARKETS|WEATHER|CARDS|SAVER|GAMES|TASKS|DUAS), "([^"]+)", "[^"]+"\}', parts))
check("ten parts named", len(names) == 10, names)
check("the adhan is in one part's name only: «المواقيت والأذان»; the other is «تلاوة»",
      [k for k, v in names.items() if "أذان" in v] == ["PRAYER"] and names.get("TILAWAH") == "تلاوة", names)
check("«مصلّي» names the two parts as they are now", '"المواقيت والأذان وتلاوة", "family"' in parts and "وتلاوة وأذان" not in parts)
check("the rows that open and hide the Quran screen keep their names and stay in «تلاوة»'s part and in the settings (every setting reachable)",
      '{"افتح تلاوة وأذان", TILAWAH}, {"زر تلاوة وأذان", TILAWAH}' in parts and '{"افتح تلاوة وأذان", PRAY}' in hub and '{"زر تلاوة وأذان", APPS}' in hub)
check("the part's new name is translated (Words, saver.tsv) and the old prayer line is gone from both",
      'S.n("تلاوة")' in words and "\nتلاوة\tRecitation\n" in tsv and 'S.n("المواقيت والأذان وتلاوة")' in words
      and "وتلاوة وأذان" not in words and "وتلاوة وأذان" not in tsv)
check("the part «تلاوة» says no adhan in its line", re.search(r'\{TILAWAH, "تلاوة", "[^"]*أذان', parts) is None)
sett = read(ROOT / "docs/SETTINGS.md")
check("docs/SETTINGS.md says the part is «تلاوة» and the adhan is the prayer part's alone", "`tilawah` (تلاوة:" in sett and "the adhan is `prayer`'s alone" in sett)

raise SystemExit(1 if failed else 0)
