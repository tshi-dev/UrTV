#!/usr/bin/env python3
"""4.4 speed 6: a return to the home asks the screensaver for its settings ONCE (the clock, the cards and the side cards each asked), and really asks: a
setting saved a second ago shows at once. The home's LastGood is run and counted, then the wiring.   python3 tests/perf_config_once_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

text = lambda n: (H / f"{n}.java").read_text(encoding="utf-8")
snap, card, side, main = text("ConfigSnapshot"), text("HomeCard"), text("SideCards"), text("MainActivity")
res = main[main.index("    protected void onResume() {"):]; res = res[:res.index("\n    }\n")]
for n, s in (("the cards", card), ("the side cards", side)):
    check(f"{n} take the shared answer and never ask the settings' provider themselves", s.count("ConfigSnapshot.read(") == 1 and "urtv.screensaver.config\")" not in s)
check("ConfigSnapshot asks in one place", snap.count("getContentResolver()") == 1)
check("only a real answer reaches the cards (no old copy, not the defaults): else each falls back to what it kept, as before",
      "boolean real() { return !stale && fragment != null; }" in snap and "if (cfg.real()) {" in card and "if (!cfg.real()) return null;" in side)
heard = main.split("private final BroadcastReceiver cardsChanged")[1][:700]   # 4.5: a press on the khatma waits a moment (SETTLE), the copy is dropped at once either way
check("the return drops the copy first, before anything reads; so does «the cards changed» from the phone",
      all(w not in res.split("ConfigSnapshot.expire();")[0] for w in ("updateClock(", "homeCard.refresh(", "refreshSideCards(", "buildApps(", "ConfigSnapshot.")) and "updateClock();" in res.split("ConfigSnapshot.expire();")[1] and "private void cardsNow() { if (resumed) { homeCard.refresh(); refreshSideCards();" in main
      and 0 < heard.find("ConfigSnapshot.expire();") < heard.find("cardsNow.run();") < heard.find("private final Runnable cardsNow = this::cardsNow;"))
made = re.search(r"private static ConfigSnapshot query\(Context c\) \{(.*?)\n    \}\n", snap, re.S)[1]
for f, col in (("homePanel", "cur.getString(1)"), ("homePanels", 'getColumnIndex("home_panels")'), ("layoutSaid", 'getColumnIndex("home_layout")'), ("cardFit", 'getColumnIndex("card_fit")')):
    check(f"{f}: read from its column, and in every copy of the snapshot (2: asStale and with)", col in made and f"made.{f} = {f};" in made and snap.count(f"c.{f} = {f};") == 2)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "LastGood.java"), str(ROOT / "tests/PerfConfigRun.java")], capture_output=True, text=True)
        check("compiles on a plain JVM", r.returncode == 0, r.stderr[-600:])
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfConfigRun"], capture_output=True, text=True, timeout=60).stdout if r.returncode == 0 else ""
    got = dict(l.split("=", 1) for l in out.split("\n") if "=" in l)
    for k, v in {"return": "1 [old]", "change-1s-later": "1 [new]", "phone-changed-cards": "1 [cards]", "no-answer": "1 [(old)cards]", "answers-again": "1 [cards]"}.items():
        check(f"{k}: queries and what every reader saw = {v}", got.get(k) == v, got.get(k))
else:
    print("SKIP the count: no javac here")
sys.exit(1 if failed else 0)
