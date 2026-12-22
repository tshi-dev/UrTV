"""4.4, the remote's safety: the home trial (HomeTrial) against the fake TV, with the ways a remote was reported to die (K1 to K8) and the run cut at every point (the TV's adb
gone, our process killed, the power pulled). A TV may end in two ways when the remote did not prove itself: "stock" (its own home holds Home) or "pass" (ours still holds Home and
passes every press on); in both the remote works, our watch, catch and filter are off, and it is still so after two more starts. tests/HomeTrialRun.java plays it on a plain JVM.

Usage: python3 tests/home_trial_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda n: (SETUP / n).read_text(encoding="utf-8")
code = lambda s: re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
trial, act, runner, host = code(read("HomeTrial.java")), code(read("TrialActivity.java")), code(read("SetupRunner.java")), code(read("SetupHost.java"))
check("the trial sends no key and never opens a screen by adb while the remote is asked", "keyevent" not in trial and "keyevent" not in act)
check("a mouse cannot do a square: they take keys, and the start needs OK", "setOnClickListener" not in act.split("class Grid")[1].split("private int dp")[0] and "SystemClock.uptimeMillis() - okAt < OK_CLICK_MS" in act and "HomeTrial.LIVE.byMouse()" in act)
check("every stage after the switch has the way out for a mouse", 'S.t("ريموتي ما يشتغل"), v -> HomeTrial.LIVE.no()' in act)
check("the screensaver does not start over it", "PowerManager.SCREEN_BRIGHT_WAKE_LOCK" in read("SetupService.java"))   # the setup's service holds the screen for the whole run (fix7_test: no window flag of its own)
check("a TV whose firmware is not on the tested list keeps its own home; only a tester's switch over adb offers the trial there", 'return tested || sa.urtv.home.DebugFlags.on(app, "hometrial");' in host)
check("the setup's home step: a TV that did not prove itself goes to the trial, never to the switch", re.search(r'if \(!c\.engine\.trust\(\)\.mayTake\(\)\) return HomeTrial\.LIVE\.run\(c\);\s*SetupEngine\.Result r = c\.engine\.home\(\);', runner))
plan = re.findall(r'new Def\("([a-z-]+)"', runner[runner.index("static List<Def> fullPlan()"):])
check("what changes more of the TV than our apps comes after the home step", plan.index("home") < min(plan.index(x) for x in ("safe", "community", "tweaks", "extras")) and plan.index("screensaver") < plan.index("home"), plan)
check("... and waits when the remote did not prove itself", all(re.search(rf'new Def\("{x}", true, c -> !?proved\(c\)', runner) for x in ("safe", "community", "tweaks")) and 'HomeTrust.State.FAILED ? waits()' in runner)
rows = [l for l in (ROOT / "optimize/lists/tested-tvs.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
check("no firmware may be listed as tested before every step that turns an app off is followed by a check of the remote (not built yet: 4.4 turns none off)", not rows or "remoteAsk(" in runner, rows)

if not shutil.which("javac"):
    print("SKIP the trial on a JVM: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    H = SETUP.parent
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [H / "phone/UpdateRules.java"] + [H / f"{n}.java" for n in ("SuggestedApps", "ExtrasWords", "KeyFilterRule", "RemoteButtons", "SettingsKey")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), *[str(ROOT / f"tests/{n}.java") for n in ("SetupEngineRun", "SetupRunnerRun", "AdbClientRun", "KeyFilterProbe", "HomeTrialRun")]], capture_output=True, text=True)
    check("the trial and its fake TV compile", r.returncode == 0, r.stderr[-1500:])
    if r.returncode:
        sys.exit(1)
    run = subprocess.run(["java", "-Dassets=" + str(ROOT / "android/launcher/src/main/assets"), "-cp", tmp, "sa.urtv.home.setup.HomeTrialRun"], capture_output=True, text=True, timeout=600, encoding="utf-8")
    if run.returncode:
        print(run.stderr[-2000:])
got = {l.split()[0]: l.split(" ", 1)[1] for l in run.stdout.splitlines() if " " in l}
g = lambda k: got.get(k, "")
check("a TV that is fine: squares, Home, squares, a minute, squares; then ours is the home. No key was sent by us and nothing of the TV was turned off",
      g("HEALTHY") == "DONE true steps=ASK,KEYS,HOME,KEYS_AFTER,WAIT,KEYS_LATE end=ours journal=done wanted=1 sentKeys=0 off=0 disarmed=true", g("HEALTHY"))
check("a Google TV that keeps the Home key: the add-on is set up inside the trial, Home is asked again, then it passes", g("GOOGLE") == "DONE steps=ASK,KEYS,HOME,WORKING,HOME_AGAIN,KEYS_AFTER,WAIT,KEYS_LATE extras=true told=[true] end=PASSED", g("GOOGLE"))
check("a slow person passes", g("SLOW") == "DONE ours", g("SLOW"))
check("... and one who needs the extra time, given once", g("MORE") == "DONE again=false ours", g("MORE"))
check("nobody there: no switch, nothing changed", g("AWAY") == "SKIPPED true armed=0 changes=0 NONE stock", g("AWAY"))
check("started with a mouse: no switch, nothing changed", g("MOUSE") == "SKIPPED true armed=0 changes=0 stock", g("MOUSE"))
check("a TV nobody tested: an app and a screensaver, its own home stays", g("UNKNOWN") == "DONE true armed=0 changes=0 stock", g("UNKNOWN"))
check("a TV whose own home does not come up is never switched: nothing could be given back", g("NOSTOCK") == "SKIPPED true armed=0 changes=0", g("NOSTOCK"))
check("a TV of home-keep.txt is not even asked", g("KEEPS") == "SKIPPED true armed=0 changes=0", g("KEEPS"))
check("the power pulled in a trial of a healthy TV: its own home, and a new trial passes later", g("AGAIN") == "stock DONE ours", g("AGAIN"))
WHAT = {"FINE": "no fault", "K1_HELPER": "a maker's helper that only the TV's own home starts", "K2_FILTER": "a key filter that eats the keys", "K3_AFTER_HOME": "the remote dies at the first real Home press", "K4_CHOOSER": "an invisible chooser over our home takes the keys",
        "K5_HANG": "our home hangs", "K6_MOUSE_FILTER": "a mouse with a key filter", "K7_VENDOR_APP": "a vendor app the remote needs", "K8_LATER": "the remote dies later"}
fine = lambda t: set(t) <= {"stock", "pass", "ours"} and t
for k, what in WHAT.items():
    s = g(k)
    f = dict(x.split("=", 1) for x in re.findall(r"(\w+=(?:\{[^}]*\}|\S+))", s))
    t = {c: dict(x.split("=") for x in f.get(c, "{}").strip("{}").split(",") if x) for c in ("adb", "kill", "power")}
    broken = k in ("K1_HELPER", "K2_FILTER", "K3_AFTER_HOME", "K4_CHOOSER", "K5_HANG")
    want = "stock" if broken else "later" if k == "K8_LATER" else "ours"
    check(f"{k} ({what}): by itself the TV ends with {want}, also when a mouse says so", f.get("alone") == want and f.get("mouse") == want, s)
    check(f"{k}: the adb gone, our process killed or the power pulled at each of {f.get('points')} points: never a dead remote, now and after two more starts", all(fine(v) for v in t.values()) and int(f.get("points", 0)) > 100 and not (broken and any("ours" in v for v in t.values())), s)
    check(f"{k}: nothing of the TV is turned off before the remote proved itself", f.get("vendorOff") == "0", s)
    print(f"     {k}: " + "; ".join(f"{c} {v}" for c, v in t.items()))
check("K8, an hour after a passed trial: three short starts bring the plain page, its button gives the TV's own home back", g("LATE") == "dead held_after=3 page=true then=FAILED home=true front=true", g("LATE"))
check("... and with the adb gone: ours holds Home and passes the press on", g("LATECUT") == "FAILED holds=true press=true front=true", g("LATECUT"))
for v in ("4.3.8", "rc9"):
    check(f"an update from {v} with ours as Home: left alone, no trial, not one change", re.match(r"EXISTING DONE armed=0 changes=0 ours$", g("UPDATE_" + v)), g("UPDATE_" + v))
check("the squares need all four arrows and OK, and OK elsewhere counts for nothing", g("SQUARES") == "allArrows=true edge=true stays=true", g("SQUARES"))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
