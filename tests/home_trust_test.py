"""4.4, the remote's safety: whether our home may be the TV's home (HomeTrust), the pass-through of a Home press (PassRule, HomeDoor), the rescue in its own process (Rescue)
and the count of short starts (ShortStarts). The rules run on a plain JVM (tests/HomeTrustRun.java); what holds them together on the TV is read from the sources.

Usage: python3 tests/home_trust_test.py
"""
import re, shutil, subprocess, sys, tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SETUP = HOME / "setup"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
code = lambda s: re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
A = "{http://schemas.android.com/apk/res/android}"
man = ET.parse(ROOT / "android/launcher/src/main/AndroidManifest.xml").getroot().find("application")
part = {e.get(A + "name"): e for e in man if e.get(A + "name")}
RESCUE = (".setup.HomeStateProvider", ".setup.SetupRevertReceiver", ".setup.RescueBootReceiver", ".setup.RescueActivity")
check("the rescue's parts run in their own process, and nothing else does", all(part[n].get(A + "process") == ":rescue" for n in RESCUE) and sum(e.get(A + "process") is not None for e in part.values()) == len(RESCUE))
check("the door the add-on asks is guarded by the signature permission", part[RESCUE[0]].get(A + "permission") == "sa.urtv.permission.EXTRAS")
check("our home stays the HOME entry, always on", any(c.get(A + "name") == "android.intent.category.HOME" for c in part[".MainActivity"].iter("category")) and part[".MainActivity"].get(A + "enabled") is None)
app = code(read(HOME / "HomeApp.java"))
check("none of the home's start-up work runs in the rescue's process", app.index("if (rescue()) return;") < app.index("CrashLoopStore.hook(this)"))

prov, resc, state = code(read(SETUP / "HomeStateProvider.java")), code(read(SETUP / "Rescue.java")), code(read(SETUP / "HomeState.java"))
puts = [p.name for p in HOME.rglob("*.java") if re.search(r"put\(HomeTrust\.(FILE|KNOWN)", code(read(p)))]
check("the state file has one writer", puts == ["HomeStateProvider.java"], puts)
fails = [p.name for p in HOME.rglob("*.java") if re.search(r"HomeStateProvider\.write\(", code(read(p)))]
check("... and only the rescue writes FAILED", fails == ["Rescue.java"] and "HomeTrust.of(HomeTrust.State.FAILED)" in resc and "State.FAILED)" not in prov.replace("t.state != HomeTrust.State.FAILED)", ""), fails)
check("the add-on may only ask; every other word is this app's own", prov.index("HomeState.TRUST.equals(method)") < prov.index("Binder.getCallingUid() != Process.myUid()") < prov.index("switch (method)"))
order = [resc.index(x) for x in ("State.FAILED)", ".arm(SetupRecovery.wait(0))", "tellAddon(app);", 'thread("rescue-open"', 'thread("rescue-adb"')]
check("the rescue: FAILED first, its next try set, the add-on told, the TV's home opened, then adb", order == sorted(order), order)
check("each outside call on a thread of its own", all(f'thread("{n}"' in resc for n in ("rescue-open", "rescue-adb", "rescue-addon")) and "endHome(app);" in resc)
arm = prov[prov.index("case HomeState.ARM"):prov.index("case HomeState.FIELD")]
check("a trial is written and its alarm set, or it is not armed", "write(c, t, false, false) && new SetupDeadman(c).arm(" in arm)
boot = code(read(SETUP / "RescueBootReceiver.java"))
check("a trial found at the TV's start is the rescue's", "raw.state == HomeTrust.State.TRIAL && now.state == HomeTrust.State.FAILED" in boot and "Rescue.start(app" in boot)

main = code(read(HOME / "MainActivity.java"))
cr = main[main.index("protected void onCreate(Bundle b)"):]
check("our home asks first in onCreate, before the crash page, the setup's checks and any view", cr.index("HomeDoor.handled(this, getIntent())") < cr.index("CrashLoopStore.safe(this)") < cr.index("SetupHook.atHomeStart") < cr.index("setContentView("))
ni = main[main.index("protected void onNewIntent(Intent intent)"):][:400]
check("... in onNewIntent and in onResume", "if (sa.urtv.home.setup.HomeDoor.handled(this, intent)) return;" in ni and "HomeDoor.resumed(this, () -> resumed);" in main[main.index("protected void onResume()"):][:600] and "handled(a, a.getIntent());" in read(SETUP / "HomeDoor.java").split("void resumed(")[1][:700])
door = code(read(SETUP / "HomeDoor.java"))
check("the pass-through needs no adb and turns nothing on or off", not re.search(r"SetupSession|AdbClient|setComponentEnabledSetting", door) and "setComponent(stock)" in door)

eng, hook = code(read(SETUP / "SetupEngine.java")), code(read(SETUP / "SetupHook.java"))
body = lambda s, sig: s[s.index(sig):].split("\n    }\n")[0]
gates = {
    "confirmOurs": "if (!trust().mayTake()) return;" in body(eng, "private void confirmOurs()"),
    "reapplyHomeRole": "if (!trust().mayTake()) return false;" in body(eng, "boolean reapplyHomeRole()"),
    "confirmDrawn": "HomeTrust.parse(store.get(HomeTrust.FILE)).mayTake()" in body(eng, "static boolean confirmDrawn("),
    "recoverIfCutOff": body(eng, "Result recoverIfCutOff()").index("if (!trust().mayTake()) return rescueBack();") < body(eng, "Result recoverIfCutOff()").index("confirmOurs()"),
    "homeSwitch": "trial ? trust().state != HomeTrust.State.TRIAL : !trust().mayTake()" in body(eng, "private Result homeSwitch(boolean trial)"),
    "confirmIfDrawn": "!HomeState.mayTake(app)" in body(hook, "static void confirmIfDrawn("),
    "reapplyIfLost": "!HomeState.mayTake(app)" in body(hook, "public static void reapplyIfLost("),
    "tellWatch": "&& HomeState.mayTake(app)" in body(hook, "static void tellWatch("),
    "roleAtBoot": "&& HomeState.mayTake(app)" in body(hook, "public static void roleAtBoot("),
    "bootHome": "&& HomeState.mayTake(app)" in body(code(read(SETUP / "SetupBootReceiver.java")), "private void bootHome("),
}
check("every path that takes or keeps Home asks the state", all(gates.values()), [k for k, v in gates.items() if not v])
trial = eng[eng.index("if (trial) { journalStep(\"trial\");"):][:120]
check("the switch of a trial sends no key and confirms nothing", "return new Result(Status.DONE, \"trial\")" in trial and "KEYCODE_HOME" not in trial)

svc = code(read(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java"))
ask = body(svc, "private void askTrust(")
check("the add-on: off at its start and until a yes came; no answer in time is a no; asked again", "mayTake = mayFilter = false;" in body(svc, "protected void onServiceConnected()") and "private volatile boolean mayTake, mayFilter;" in svc
      and "if (ask == trustAsk) trusted(false, false); }, TRUST_ANSWER_MS" in ask and "HOME_PKG.equals(pi.packageName)" in ask and "TRUST_AGAIN_MS[again]" in ask)
check("... its watch, its catch, its filter and a key already on the way ask it", "watchOn(this) && mayTake" in svc and "return mayTake && homeKey(this)" in svc and "want = want && mayFilter;" in svc and "if (!mayFilter || !KeyFilterRule.now(" in svc
      and "if (owed && mayTake " in svc and "if (mayTake) bringOurs(22);" in svc)
check("... and a change while it runs turns them off before it asks", "s.trusted(false, false); s.askTrust(0);" in svc)
check("three short starts hold the add-on back in the same answer", prov.count("&& !held") == 2)

if not shutil.which("javac"):
    print("SKIP home trust: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(SETUP / f"{n}.java") for n in ("HomeTrust", "PassRule", "ShortStarts")], str(ROOT / "tests/HomeTrustRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.HomeTrustRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
print("\n".join(out))
failed += sum(not l.startswith("PASS ") for l in out)
check("every rule ran", len(out) == 35, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
