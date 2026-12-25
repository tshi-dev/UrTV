"""4.4, the remote's safety: the orders that broke the second round, played by hand, and 24,000 random ones (tests/HomeStormRun.java: the real HomeBook, HomeTrial, SetupEngine and
PassRule; writes and commands that stand still, processes killed, the power cut, alarms early, late or twice, a person who passes, refuses or picks another home, the adb gone and
back, a disk that takes no word, a wait at every edge of a lock, «تراجع», a restore from a computer, the TV taking Home). When all is quiet: a home that works is in front, ours
does not hold Home after FAILED, no alarm goes on, no debt is open on a restored TV. On the way: no command moves Home on what was true before a wait (judge).

Usage: python3 tests/home_storm_test.py [FIRST_SEED [ORDERS]]     one order with its story: python3 tests/home_storm_test.py SEED 1
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


if not shutil.which("javac"):
    print("SKIP the storm: no javac here")
    sys.exit(0)
seed, orders = (sys.argv[1:] + ["1"])[0], (sys.argv[2:] + ["24000"])[0]
with tempfile.TemporaryDirectory() as tmp:
    pure = [p for p in sorted((H / "setup").glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [H / "phone/UpdateRules.java"] + [H / f"{n}.java" for n in ("SuggestedApps", "ExtrasWords", "KeyFilterRule", "RemoteButtons", "SettingsKey", "RoleBootRule", "StockHome")]
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", tmp, *map(str, pure), *[str(ROOT / f"tests/{n}.java") for n in ("SetupEngineRun", "SetupRunnerRun", "AdbClientRun", "HomeStormRun")]], check=True)
    java = lambda *a: subprocess.run(["java", "-Dassets=" + str(ROOT / "android/launcher/src/main/assets"), "-cp", tmp, "sa.urtv.home.setup.HomeStormRun", *a], capture_output=True, text=True, timeout=1200, encoding="utf-8")
    r = java("replay")
    got = {l.split()[0]: l.split(" ", 1)[1].strip() for l in r.stdout.splitlines() if " " in l}
    s = java("storm", seed, orders)
g = lambda k: got.get(k, r.stderr[-600:])
check("1: the command that gives ours Home stands still for a minute while the trial fails, and the setup is killed when it lands, or before: the TV's own home in the end", all(g(k) == "FAILED ours=false" for k in ("R1_at", "R1_before")), (g("R1_at"), g("R1_before")))
check("2: the write of PASSED stands still over the trial's end, and its alarm comes: still PASSED", g("R2") == "passed=true PASSED", g("R2"))
check("3: a working 4.3.x TV whose first look is killed at a write: EXISTING at the next", g("R3") == "EXISTING EXISTING", g("R3"))
check("6: a debt is open: no new trial, and the app is turned on again later", g("R6") == "started=false ledger= owed=false", g("R6"))
check("8: the counter cannot be written and the adb is gone: the tries end at the cap", g("R8") == "alarms=40 set=false", g("R8"))
check("8: no word of a failure can be written at all: the alarms end too, and ours answers no Home", g("R8b") == "began=true bounded=true set=false mayAnswer=false", g("R8b"))
check("9: a no to the trial by hand counts at once, also when the disk does not take it; written when it does", g("R9") == "first=true again=false written=true front=true", g("R9"))
check("found by the storm (seeds 198888, 249810, 290044 of the first try): the rescue is killed between its alarm and the next one: it is called again", g("R10") == "FAILED ours=false owed=false", g("R10"))
for how, who in (("undo", "«تراجع»"), ("computer", "a computer, and the next start of our app")):
    check(f"the tries ran out, then {who} restored the TV: the debt is paid and a new trial starts", g("R11_" + how) == "out=true trial=true tries=", g("R11_" + how))
check("a failure's alarm that comes after its trial passed: once, never set again", g("R12") == "alarms=1 set=false PASSED", g("R12"))
last = s.stdout.strip().splitlines()[-1] if s.stdout.strip() else s.stderr[-600:]
check(f"{orders} random orders from seed {seed}: a home that works in front, ours never the home after FAILED, nothing moved on an old check, no endless alarm, no debt left", s.returncode == 0 and f"orders={orders} bad=0 " in last, s.stdout[-3000:])
print("     " + last)
if orders == "1":
    print(s.stdout)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
