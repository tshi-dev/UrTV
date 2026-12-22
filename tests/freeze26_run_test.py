#!/usr/bin/env python3
"""The Android 8.0 freeze run (tester/auto/ci/freeze26/run.py) on a stand-in TV: its first version sent keys that do not exist, nothing moved, and it said PASS.
Here: a build with the circle freezes and is seen, the fixed one does not, and a TV whose keys never arrive is never a pass. Run: python3 tests/freeze26_run_test.py"""
import json
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RUN = ROOT / "tester/auto/ci/freeze26/run.py"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[-900:]))
    failed += not ok


# adb of a TV: one row of favourites (r), three cards (c), a top row p0..p3 of which p1 stays. MODE: circle (cards come unwired) | first (UP goes to p0) | fixed | dead (no key arrives) | error (input says a word) | slow (held, but not in the search)
FAKE = r'''#!/usr/bin/env python3
import json, os, re, sys, time
F, MODE = os.environ["FAKE"], os.environ["MODE"]
s = json.load(open(F)) if os.path.exists(F) else {"at": "r1", "cards": False, "up": "p1", "wired": True, "front": True, "stuck": False, "n": 0}
a, KEYS = sys.argv[1:], {"DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT"}
def bye(t="", c=0):
    json.dump(s, open(F, "w")); print(t); sys.exit(c)
def closed(p): return p != "p1" and s["at"][0] != "p"
def key(k):
    at, s["n"] = s["at"], s["n"] + 1
    if MODE == "dead" or k not in KEYS: return True
    if s["stuck"]: return False
    if MODE == "slow" and s["n"] == 30: s["stuck"] = "slow"; return False
    z, i = at[0], int(at[1:])
    if k == "DPAD_UP" and z != "p":
        if z == "r" and s["cards"]: s["at"] = "c0"; return True
        to = "p0" if MODE == "first" and z == "r" else s["up"] if z == "c" and not s["wired"] and MODE != "fixed" else "p1"
        if closed(to): s["stuck"] = "search"; return False
        s["at"] = to
    elif k == "DPAD_DOWN" and z != "r": s["at"] = "c0" if z == "p" and s["cards"] else "r1"
    elif k in ("DPAD_LEFT", "DPAD_RIGHT"): s["at"] = z + str(max(0, min({"p": 3, "c": 2, "r": 1}[z], i + (1 if k == "DPAD_RIGHT" else -1))))
    if s["at"][0] == "p": s["up"] = s["at"]
    return True
def hang(): json.dump(s, open(F, "w")); sys.stdout.flush(); time.sleep(60)
if a[0] != "shell": bye("Success")
c = a[1]
if "getprop ro.kernel" in c: bye("1")
if "getprop ro.build" in c: bye("26")
if "am broadcast" in c:
    m = re.search(r"home_panel (\S+)", c)
    if m: s["cards"], s["wired"] = "," in m.group(1), MODE != "circle"
    if "," not in (m.group(1) if m else ","): s["cards"] = "stocks" in c; s["wired"] = True
    bye('Broadcast completed: result=0, data="ok"')
if "force-stop" in c: s.update(stuck=False, at="r1"); bye()
if "SETTINGS" in c: bye()
if c.startswith("am start"): s["at"] = "r1"; bye()
if "dumpsys activity activities" in c: bye("mResumedActivity: ActivityRecord{1 u0 sa.urtv.home/.MainActivity t1}")
if "dumpsys activity" in c:
    row = lambda z, n, kind: [f"   {kind}{{{ord(z):x}{i} {'V' + ('.' if z == 'p' and closed('p%d' % i) else 'F') + 'E......'} {'.F......' if s['at'] == z + str(i) else '........'} 0,0-203,114 #{i}}}" for i in range(n)]
    bye("\n".join(row("p", 4, "sa.urtv.home.Pill") + (row("c", 3, "android.view.View") if s["cards"] else []) + row("r", 2, "sa.urtv.home.MainActivity$AspectFrame")))
if c.startswith("input"):
    if MODE == "error" and s["n"] > 40: bye("Error: java.lang.SecurityException\nrc=1")
    if not key(re.search(r"KEYCODE_(\w+)", c).group(1)): hang()
    bye("rc=0")
if "FreezeKeys" in c:
    t = 0
    for w in c.split(" FreezeKeys ")[1].split()[1:]:
        k, ms = w.split(":")
        if not key(k): bye("HELD " + k, 7)
        print(f"key {k} at {t} took 3"); t += int(ms)
    bye("done")
if "pidof" in c: bye("77")
if "/data/anr" in c or "dropbox" in c:
    old = '----- pid 12 at 2026 -----\n"main" prio=5\n  at android.view.FocusFinder.findNextUserSpecifiedFocus(F.java:1)\n\n'   # an older process's: must not count
    bye(old + '----- pid 77 at 2026 -----\n"main" prio=5\n  at ' + ("android.view.FocusFinder.findNextUserSpecifiedFocus(F.java:1)" if s["stuck"] == "search" else "java.lang.Thread.sleep(T.java)") + "\n\n")
bye()
'''


def tv(mode, build, ram, expect, into, rounds=16):
    d = Path(into) / f"freeze26-{build}-{ram}"
    with tempfile.TemporaryDirectory() as t:
        (Path(t) / "adb").write_text(FAKE, encoding="utf-8")
        os.chmod(f"{t}/adb", 0o755)
        env = {**os.environ, "PATH": t + ":" + os.environ["PATH"], "FAKE": t + "/s.json", "MODE": mode, "BUILD": build, "RAM": str(ram), "EXPECT": expect, "OUT": str(d), "ROUNDS": str(rounds), "WAIT": "0"}
        src = RUN.read_text(encoding="utf-8").replace("HELD = 8\n", "HELD = 2\n")   # the same script, less waiting
        (Path(t) / "run.py").write_text(src, encoding="utf-8")
        r = subprocess.run([sys.executable, f"{t}/run.py"], env=env, capture_output=True, text=True)
    return r.returncode, r.stdout + r.stderr, json.loads((d / "cell.json").read_text())


def answer(d):
    r = subprocess.run([sys.executable, str(RUN), "answer", str(d)], capture_output=True, text=True)
    return r.returncode, r.stdout + r.stderr


with tempfile.TemporaryDirectory() as t:
    good = Path(t) / "good"
    c, o, j = tv("first", "released", 1024, "hang", good)
    check("4.3.8: UP from the favourites of the usual home freezes, with the stack", c == 0 and j["froze"]["A"] == 4 and "released: FROZE" in o, o)
    c, o, j = tv("circle", "before", 1024, "hang", good)
    check("4.4 before the fix: the cards that come late freeze in B, C and D", c == 0 and min(j["froze"][k] for k in "BCD") > 0 and not j["froze"]["A"], o)
    for ram in (1024, 2048):
        c, o, j = tv("fixed", "fixed", ram, "none", good)
        check(f"fixed, {ram} MB: did not freeze, every round went through everything, keys inside the closing too", c == 0 and sum(j["counted"].values()) == 16 and j["quick"] > 9 and j["tries"] > 30, o)
    c, o = answer(good)
    check("the answer over the four: PROVEN", c == 0 and "ANSWER: PROVEN" in o, o)
    check("the word PASS is nowhere in what the run says", "PASS" not in o and "PASS" not in (good / "freeze26-fixed-1024/result.txt").read_text())

    bad = Path(t) / "bad"
    c, o, j = tv("dead", "fixed", 1024, "none", bad)
    check("no key arrives (what happened in the first run): NOT COUNTED and red, for the fixed build too", c == 1 and "NOT COUNTED" in o and "did not move the focus" in o, o)
    c, o, j = tv("error", "fixed", 1024, "none", bad)
    check("«input» says an error: the run stops loudly", c == 1 and "THE RUN IS BROKEN: input said: Error" in o, o)
    c, o, j = tv("slow", "before", 1024, "hang", bad, 4)
    check("a key held elsewhere is no proven freeze (an older process's stack does not count)", c == 1 and sum(j["froze"].values()) == 0 and sum(j["held"].values()) == 1, o)

    sys.path.insert(0, str(RUN.parent))
    import run
    cells = [json.loads(p.read_text()) for p in sorted(good.glob("*/cell.json"))]
    get = lambda b, r: next(x for x in cells if x["build"] == b and int(x["ram"]) == r)
    def but(b, **k): return [{**x, **k} if x["build"] == b else x for x in cells]
    none = dict.fromkeys("ABCD", 0)
    for b in ("released", "before"):
        check(f"{b} did not freeze: NOT PROVEN, whatever the fixed one did", run.answer(but(b, froze=none))[0] == "NOT PROVEN", run.answer(but(b, froze=none)))
    check("a missing report, or none: NOT PROVEN", run.answer(cells[:3])[0] == "NOT PROVEN" and run.answer([])[0] == "NOT PROVEN")
    check("the fixed one froze once: THE FIX FAILS", run.answer(but("fixed", froze={**none, "B": 1}))[0] == "THE FIX FAILS")
    rare = run.answer(but("before", froze={**none, "B": 1}, counted=dict.fromkeys("ABCD", 40)))
    check("the build before froze once in 160: the fixed one's rounds may be luck, NOT PROVEN", rare[0] == "NOT PROVEN" and "luck" in rare[1], rare)

android = subprocess.run(["grep", "-rIl", "FreezeKeys", str(ROOT / "android")], capture_output=True, text=True).stdout
check("the key tool is in no app", android == "", android)
yml = (ROOT / ".github/workflows/freeze26.yml").read_text(encoding="utf-8")
try:
    import yaml
    jobs = yaml.safe_load(yml)["jobs"]
    clean = jobs["clean-up"]
    check("the APKs' cache is deleted at the end in every case, by a job that may do only that", clean["if"] == "always()" and set(clean["needs"]) == {"build", "tv"} and clean["permissions"] == {"actions": "write"})
    check("nothing else in it may write", yaml.safe_load(yml)["permissions"] == {"contents": "read"} and not any("permissions" in v for k, v in jobs.items() if k != "clean-up"))
    check("four TVs", [(m["build"], m["ram"]) for m in jobs["tv"]["strategy"]["matrix"]["include"]] == [("released", 1024), ("before", 1024), ("fixed", 1024), ("fixed", 2048)])
except ImportError:
    print("SKIP no yaml module")
sys.exit(1 if failed else 0)
