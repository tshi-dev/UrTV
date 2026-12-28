#!/usr/bin/env python3
"""The home card when the screensaver's settings can't be read: it keeps the last choice (HomeCardChoice.java), «بدون»
included, and shows the prayers only with nothing remembered. Needs javac (skipped with a note without).
Run: python3 tests/home_card_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "android/launcher/src/main/java/sa/urtv/home/HomeCardChoice.java"
B = "file:///android_asset/web/tv.html#"
# frag, panel (read now), saved frag, saved panel ("-" = nothing) -> the page
CASES = [
    ("city=Riyadh&panel=old&week=1", "matches", "-", "-", B + "city=Riyadh&panel=matches&home_panel=matches&widget=1"),   # read: its own panel/week dropped
    ("city=Riyadh", "none", "-", "-", "off"),                                                          # read: «بدون»
    ("-", "-", "-", "-", B + "panel=prayers&widget=1"),                                                # unreadable, nothing remembered
    ("-", "-", "city=Riyadh", "forecast", B + "city=Riyadh&panel=forecast&home_panel=forecast&widget=1"),                  # unreadable: the last card
    ("-", "-", "city=Riyadh", "none", "off"),                                                          # unreadable: «بدون» stays «بدون»
    ("city=Abha", "verse", "city=Riyadh", "none", B + "city=Abha&panel=verse&home_panel=verse&widget=1"),               # readable wins over the saved
    ("city=Abha", "-", "city=Riyadh", "verse", B + "city=Riyadh&panel=verse&home_panel=verse&widget=1"),                # half read: the saved one
    ("-", "verse", "-", "-", B + "panel=prayers&widget=1"),                                            # half read, nothing saved
    ("-", "-", "city=Riyadh", "-", B + "panel=prayers&widget=1"),                                      # half saved: not used
    ("city=Riyadh&panel=old", "verse,hourly,year", "-", "-", B + "city=Riyadh&panel=verse&home_panel=verse,hourly,year&widget=1"),   # up to three: the first as panel=, all as home_panel=
    ("-", "-", "city=Riyadh", "prayers,stocks", B + "city=Riyadh&panel=prayers&home_panel=prayers,stocks&widget=1&live=1"),  # unreadable: the last cards (the stocks card is a button: live=1)
    # «المهام» among the cards is a button on the home screen: the page is told (live=1), whichever place it has; no other card is
    ("city=Riyadh", "tasks", "-", "-", B + "city=Riyadh&panel=tasks&home_panel=tasks&widget=1&live=1"),
    ("city=Riyadh", "verse,tasks,year", "-", "-", B + "city=Riyadh&panel=verse&home_panel=verse,tasks,year&widget=1&live=1"),
    ("city=Riyadh", "verse,hourly,tasks", "-", "-", B + "city=Riyadh&panel=verse&home_panel=verse,hourly,tasks&widget=1&live=1"),
    ("-", "-", "city=Riyadh", "year,tasks", B + "city=Riyadh&panel=year&home_panel=year,tasks&widget=1&live=1"),    # unreadable: the last cards, live still
    ("city=Riyadh", "today,smart,stocks", "-", "-", B + "city=Riyadh&panel=today&home_panel=today,smart,stocks&widget=1&live=1"),   # «يومك» and the smart card may show a task: not live; the stocks card opens «الأسواق»
    ("city=Riyadh", "today,smart,year", "-", "-", B + "city=Riyadh&panel=today&home_panel=today,smart,year&widget=1"),   # no «المهام», no stocks: not live
    # 4.5 «ختمة البيت»: its words are in the cards' address only where its card is one of them, so a press on a part builds the other cards never again
    ("city=Riyadh&khatma=12%3B&own=3", "verse,tasks", "-", "-", B + "city=Riyadh&own=3&panel=verse&home_panel=verse,tasks&widget=1&live=1"),
    ("city=Riyadh&khatma=12%3B&own=3", "verse,khatma", "-", "-", B + "city=Riyadh&khatma=12%3B&own=3&panel=verse&home_panel=verse,khatma&widget=1&live=1"),
    ("city=Riyadh", "none", "city=Riyadh", "tasks", "off"),                                                           # «بدون»: no card, so nothing live
]

# HomeCard.pause()/refresh() call pauseTimers()/resumeTimers(), which are process-wide: safe only while this card is the launcher's only WebView
launcher = list((ROOT / "android/launcher/src/main/java").rglob("*.java"))
makers = [p.name for p in launcher if p.name != "WebViews.java" and ("new WebView(" in p.read_text(encoding="utf-8") or "WebViews.make(" in p.read_text(encoding="utf-8"))]   # 4.3.5: through WebViews.make
timers = [p.name for p in launcher if "pauseTimers" in p.read_text(encoding="utf-8").replace("pauseTimers()/resumeTimers()", "")]
# «المباريات» (MatchesActivity, docs/PROPOSALS-NOV2.md §1) is the second: never in front with the home, it resumes the timers in its onResume
# and pauses them in its onPause, so whichever of the two comes in front last leaves them running
ma = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MatchesActivity.java").read_text(encoding="utf-8")
ma_ok = ("protected void onResume() {\n        super.onResume();\n        if (web != null) { web.onResume(); web.resumeTimers(); }" in ma
         and "protected void onPause() {\n        super.onPause();\n        if (web != null) { web.onPause(); web.pauseTimers(); }" in ma)
# «كنبة»'s side cards (SideCards, 4.4 beta 4) are the third, in the home itself: they pause with HomeCard in the home's onPause and resume in show(),
# which runs only while the home is in front (HomeCard's card may be «بدون», with no page to resume the timers)
sc = (ROOT / "android/launcher/src/main/java/sa/urtv/home/SideCards.java").read_text(encoding="utf-8")
sc_ok = ("web.onResume();\n        web.resumeTimers();" in sc and "if (web != null) { web.onPause(); web.pauseTimers(); }" in sc
         and "homeCard.pause();\n        if (sideCards != null) sideCards.pause();" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
         and "!isDestroyed() && resumed) side.show(" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8"))
# «بطاقاتك» (CardsActivity, 4.4) is the fourth: a screen of its own like «المباريات», with the same two lines; its page is let go after its last answer
ca = (ROOT / "android/launcher/src/main/java/sa/urtv/home/CardsActivity.java").read_text(encoding="utf-8")
ca_ok = ("super.onResume();\n        inFront = true;\n        if (web != null) { web.onResume(); web.resumeTimers(); }" in ca and "if (inFront) { web.onResume(); web.resumeTimers(); }" in ca   # its page is made late, after onResume: resumed there too (4.4 review 3)
         and "super.onPause();\n        inFront = false;\n        if (web != null) { web.onPause(); web.pauseTimers(); }" in ca)
four = ["CardsActivity.java", "HomeCard.java", "MatchesActivity.java", "SideCards.java"]
card_ok = sorted(makers) == four and sorted(timers) == four and ma_ok and sc_ok and ca_ok
print(("PASS " if card_ok else "FAIL ") + "the launcher's WebViews are HomeCard's, «المباريات»'s, «بطاقاتك»'s and «كنبة»'s side cards', each pausing the process-wide timers when it goes and resuming them when it comes"
      + ("" if card_ok else f"  -> WebViews: {makers}, pauseTimers in: {timers}; revisit HomeCard.pause()/refresh() before adding another"))

main, call = ((ROOT / "android/launcher/src/main/java/sa/urtv/home" / n).read_text(encoding="utf-8") for n in ("MainActivity.java", "KhatmaCall.java"))
wait_ok = "if (i.getBooleanExtra(HomeCard.SETTLE, false)) handler.postDelayed(cardsNow, HomeCard.SETTLE_MS); else cardsNow.run();" in main and "new Intent(HomeCard.CHANGED).putExtra(HomeCard.SETTLE, true)" in call \
    and main.index("handler.removeCallbacks(cardsNow);") < main.index("handler.postDelayed(cardsNow,")
print(("PASS " if wait_ok else "FAIL ") + "4.5 a press on the khatma: the home's cards follow four seconds after the last one, every other change of the cards at once")
card_ok = card_ok and wait_ok

javac, java = shutil.which("javac"), shutil.which("java")
if not (javac and java):
    print("SKIP HomeCardChoice.java: no javac here (CI's Build APKs compiles it)")
    sys.exit(0 if card_ok else 1)
failed = 0 if card_ok else 1
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run([javac, "-encoding", "UTF-8", "-d", tmp, str(SRC), str(ROOT / "tests/HomeCardChoiceRun.java")], capture_output=True, text=True)
    ok = r.returncode == 0
    print(("PASS " if ok else "FAIL ") + "HomeCardChoice.java compiles" + ("" if ok else "  -> " + r.stderr[-600:]))
    failed += not ok
    if ok:
        args = [a for c in CASES for a in c[:4]]
        r = subprocess.run([java, "-cp", tmp, "sa.urtv.home.HomeCardChoiceRun", *args], capture_output=True, text=True)
        got = r.stdout.splitlines()
        for c, g in zip(CASES, got):
            ok = g == c[4]
            print(("PASS " if ok else "FAIL ") + f"{c[:4]} -> {c[4]}" + ("" if ok else f"  -> {g}"))
            failed += not ok
        if len(got) != len(CASES):
            print("FAIL runner printed", len(got), "lines", r.stderr[-300:]); failed += 1
sys.exit(1 if failed else 0)
