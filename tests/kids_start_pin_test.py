#!/usr/bin/env python3
"""4.4 «ابدأ بـ» «للصغار», design review S16 (R-515): the start said «والباقي مقفول» and was applied before any PIN existed (Back from the family settings
left the parts changed and nothing locked). Kids mode needs a PIN, so the start waits for it: with a PIN set it is applied, with none nothing changes
and the launcher's PIN page opens. The launcher says only «set or not» (NowPlayingProvider ".../pin_set"); read in the code.
Run: python3 tests/kids_start_pin_test.py"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")

start, bridge = read(APP / "StartActivity.java"), read(APP / "NowPlayingBridge.java")
prov, kids = read(HOME / "tilawah/NowPlayingProvider.java"), read(HOME / "KidsNow.java")

choose = start[start.index("private void choose(String key)"):start.index("private void kidsStart()")]
check("choose(): «للصغار» goes to kidsStart() before anything is applied; the other starts apply as before",
      choose.index('"kids".equals(key)) { kidsStart(); return; }') < choose.index("prefs.applyStart(key);"), choose)
check("no start is applied for «kids» outside kidsStart()", start.count('applyStart("kids")') == 1 and "prefs.applyStart(key);" in choose)
ks = start[start.index("private void kidsStart()"):].split("\n    }\n", 1)[0]
check("kidsStart(): asks the launcher on a thread (a query blocks), applies only on a true answer, then opens the family settings for the locks",
      "new Thread(" in ks and "NowPlayingBridge.pinAsk(app)" in ks and "Boolean.TRUE.equals(set)" in ks
      and ks.index("Boolean.TRUE.equals(set)") < ks.index('prefs.applyStart("kids")') < ks.index('putExtra("start_kids", true)'), ks)
check("with a PIN: the family screen of the launcher gets «start_kids» (it asks the PIN, then kids mode goes on: review F153), the screensaver's family settings only if it is missing",
      'setClassName("sa.urtv.home", "sa.urtv.home.ParentalActivity").putExtra("start_kids", true)' in ks and ks.index('putExtra("start_kids", true)') < ks.index("SettingsHub.FAMILY")
      and 'getIntent().getBooleanExtra("start_kids", false)' in read(ROOT / "android/launcher/src/main/java/sa/urtv/home/ParentalActivity.java") and "if (Parental.state(this).pinSet && !Parental.state(this).kids) kids();" in read(ROOT / "android/launcher/src/main/java/sa/urtv/home/ParentalActivity.java"))
check("no PIN (or no answer): nothing is applied, the screen stays, a line says why and the launcher's PIN page opens",
      ks.index('prefs.applyStart("kids")') < ks.index("return;", ks.index('prefs.applyStart("kids")')) < ks.index("Toast.makeText") < ks.rindex("sa.urtv.home.ParentalActivity")
      and "finish()" not in ks[ks.index("return;", ks.index('prefs.applyStart("kids")')):], ks)
check("the line is translated (Words, saver.tsv)", 'S.n("للصغار يحتاج رمزًا: حط الرمز، ثم اختر شكل للصغار مرة ثانية")' in read(APP / "Words.java")
      and "للصغار يحتاج رمزًا: حط الرمز، ثم اختر شكل للصغار مرة ثانية\t" in read(ROOT / "i18n/en/saver.tsv"))
ask = bridge[bridge.index("static Boolean pinAsk("):].split("\n    }\n", 1)[0]
check("pinAsk: null when the launcher did not answer (never false for no answer), reads only the «set» column of .../pin_set",
      "content://sa.urtv.home.nowplaying/pin_set" in ask and ask.count("return null;") == 2 and "return false" not in ask and 'getColumnIndex("set")' in ask, ask)
check("the launcher answers «set or not», never the PIN, from the same state the parental switches read (Parental.state)",
      '"pin_set".equals(uri.getLastPathSegment())' in prov and "KidsNow.pinSet(getContext())" in prov
      and "Parental.state(c).pinSet" in kids and "PinStore" not in kids)

raise SystemExit(1 if failed else 0)
