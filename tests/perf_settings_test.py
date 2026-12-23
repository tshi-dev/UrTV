#!/usr/bin/env python3
"""4.4 speed 9: the settings build their list once for the home's late answers that come together, ask the home once for an opening, and tell it only what
changed. SettingsActivity's own lines and TellOnce are run and counted.   python3 tests/perf_settings_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

st, prefs = (A / "SettingsActivity.java").read_text(encoding="utf-8"), (A / "Prefs.java").read_text(encoding="utf-8")
res = st[st.index("    protected void onResume() {"):]; res = res[:res.index("\n    }\n")]
check("the late answers go through renderSoon: the adhan, its prayers, the home's values, «الوضع البسيط», the taught buttons, the Home key, the add-on, the times' correction",
      st.count("if (changed) renderSoon();") == 4 and "if (changed) render();" not in st and st.count("renderSoon();") == 8, st.count("renderSoon();"))
check("the light mode's line draws at once: its question opens over the list it is about", re.search(r"liteLineKnown = now;\s+render\(\);", st))
first = res[res.index("if (!first) {"):res.index("extrasLook();")]
check("the first showing asks nothing again (onCreate did a moment ago); every return after it does", all(f in first for f in ("adhanAsked = false;", "prayersAsked = false;", "homeAsked.clear();", "cleanAsked = false;",
      "taughtAsked = false;", "homeKeyAsked = false;", "liteLineAsked = false;")) and "final boolean first = justMade;" in res and "justMade = false;" in res and st.count("justMade = true;") == 1)
check("nor draws the page's glass twice", "if (!first) { look = GlassSource.page(this, root, couchVeil()); tvosVeil(); }" in res and st.count("GlassSource.page(this, root, couchVeil())") == 3)   # the third: the look changed on this screen; 4.4: «كنبة» gives the page its scene as it is drawn (couchVeil), not a second layer after it
check("the list is built at the first showing as before (its focus), and at every return", re.search(r"forceWant = back;[^\n]*\n\s+render\(\);", res))
lc = prefs[prefs.index("    void lookChanged() {"):]; lc = lc[:lc.index("\n    }\n")]
check("what is noted as told is read before the signal goes", lc.index("sp.getAll()") < lc.index("sendBroadcast(") < lc.index("LOOK_TOLD.told(now)"))
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
code = st[st.index("    private boolean justMade, renderDue;"):st.index("    private void render() {")]
head = st[st.index("    private void render() {"):].split("\n", 1)[1].split("        latinDigits =", 1)[0]
code = "\n".join(l for l in code.split("\n"))
def run(tmp, *files, cls):
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, files)], capture_output=True, text=True)
    check(f"{cls} compiles on a plain JVM", r.returncode == 0, r.stderr[-900:])
    out = subprocess.run(["java", "-cp", tmp, f"sa.urtv.screensaver.{cls}"], capture_output=True, text=True, timeout=60).stdout if r.returncode == 0 else ""
    return dict(l.split("=", 1) for l in out.split("\n") if "=" in l)
with tempfile.TemporaryDirectory() as tmp:
    j = Path(tmp) / "PerfRenderRun.java"
    j.write_text((ROOT / "tests/PerfRenderRun.java.txt").read_text(encoding="utf-8").replace("@CODE@", code).replace("@HEAD@", head), encoding="utf-8")
    got = run(tmp, A / "OkHold.java", j, cls="PerfRenderRun")
    for k, v in {"before-the-frame": 0, "six-answers": 1, "a-later-answer": 1, "a-press": 1, "a-press-then": 0, "a-press-over-a-waiting-answer": 1, "while-ok-is-held": 0,
                 "at-its-release": 1, "and-after": 1, "closed-meanwhile": 0}.items(): check(f"{k}: the list is built {v} time(s)", got.get(k) == str(v), got.get(k))
    got = run(tmp, A / "TellOnce.java", ROOT / "tests/PerfTellRun.java", cls="PerfTellRun")
    for k, v in {"first-close": 1, "nine-more": 0, "a-club-added": 1, "a-look-told-by-its-row": 1, "one-taken-away": 1, "put-back": 1, "closed-again": 0}.items(): check(f"{k}: the home is told {v} time(s)", got.get(k) == str(v), got.get(k))
sys.exit(1 if failed else 0)
