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
RESCUE = (".setup.HomeStateProvider", ".setup.SetupRevertReceiver", ".setup.RestOverReceiver", ".setup.RescueBootReceiver", ".setup.RescueActivity", ".SafeActivity")   # R-716: the page after a home that failed
check("the rescue's parts run in their own process, and nothing else does", all(part[n].get(A + "process") == ":rescue" for n in RESCUE) and sum(e.get(A + "process") is not None for e in part.values()) == len(RESCUE))
check("the door the add-on asks is guarded by the signature permission", part[RESCUE[0]].get(A + "permission") == "sa.urtv.permission.EXTRAS")
check("our home stays the HOME entry, always on", any(c.get(A + "name") == "android.intent.category.HOME" for c in part[".MainActivity"].iter("category")) and part[".MainActivity"].get(A + "enabled") is None)
app = code(read(HOME / "HomeApp.java"))
check("none of the home's start-up work runs in the rescue's process", app.index("if (rescue()) return;") < app.index("CrashLoopStore.hook(this)"))

prov, resc, state = code(read(SETUP / "HomeStateProvider.java")), code(read(SETUP / "Rescue.java")), code(read(SETUP / "HomeState.java"))
book, eng_ = code(read(SETUP / "HomeBook.java")), code(read(SETUP / "SetupEngine.java"))
puts = [p.name for p in HOME.rglob("*.java") if re.search(r"put\(HomeTrust\.(FILE|DEBT)|save\(HomeTrust\.", code(read(p)))]
check("the state file has one writer", puts == ["HomeBook.java"], puts)
uses = sorted(p.name for p in HOME.rglob("*.java") if re.search(r"HomeState\.book\(|new HomeBook\(", code(read(p))) and p.name != "HomeState.java")
check("... used only by the parts of the rescue's process", uses == ["HomeStateProvider.java", "RescueBootReceiver.java", "SetupRevertReceiver.java"], uses)
words = re.split(r"\n    (?=(?:boolean|String|Due) \w+\()", book)[1:]
words = [w for w in words if "lock();" in w[:1200]]
check("every word of it is a comparison and a write under the one lock, and none goes on without it", len(words) == 10 and all(re.search(r"if \(l == null\) return (\"\"|false|later\(.*?\)|Due\.NOTHING);", w) and "finally { free(l); }" in w for w in words) and book.count("= lock();") == 10, [w[:40] for w in words])
check("the add-on may only ask; every other word is this app's own", prov.index("HomeState.TRUST.equals(method)") < prov.index("Binder.getCallingUid() != Process.myUid()") < prov.index("switch (method)"))
f_ = book[book.index("private Due failNow("):]
check("a failure: the next alarm is set before the word is written, so a rescue killed at any point is called again", f_.index("again(0, word)") < f_.index("save(HomeTrust.DEBT"))
order = [resc.index(x) for x in ('put(SetupEngine.HOME_WANTED, "")', "tellAddon(app);", 'thread("rescue-open"', 'thread("rescue-adb"')]
check("the rescue: the add-on told, the TV's home opened, then adb", order == sorted(order), order)
check("each outside call on a thread of its own", all(f'thread("{n}"' in resc for n in ("rescue-open", "rescue-adb", "rescue-addon")) and "endHome(app);" in resc)
rec, boot = code(read(SETUP / "SetupRevertReceiver.java")), code(read(SETUP / "RescueBootReceiver.java"))
hold = int(re.search(r"HOLD_MS = ([\d_]+)", rec).group(1).replace("_", "")); adb = int(re.search(r"ADB_MS = ([\d_]+)", resc).group(1).replace("_", ""))
check("the alarm's and the start's broadcast is held until the rescue is done, for a bounded time under Android's 60 s", "goAsync()" in rec and "pending.finish()" in rec and "work(this," in rec and "SetupRevertReceiver.work(this," in boot and "Rescue.on(app, due, false, end)" in rec
      and "Rescue.on(app, due, false, end)" in boot and "if (done != null) done.run();" in resc and "join(adb, ADB_MS); done.run();" in resc and adb < hold < 60_000)
check("a trial found at the TV's start is the rescue's", 'due("")' in boot and "if (due == HomeBook.Due.RESCUE)" in resc)
dead = code(read(SETUP / "SetupDeadman.java"))
check("the trial's alarm and the give-back's are two, and the trial's carries its number", "GIVE_BACK = 71, OF_TRIAL = 72" in dead and "putExtra(TRIAL, word)" in dead and ".due(trial)" in rec)

main = code(read(HOME / "MainActivity.java"))
cr = main[main.index("protected void onCreate(Bundle b)"):]
check("our home asks first in onCreate, before the setup's checks and any view; only its own crashes come before (R-713: one that dies at the door is seen, and that page passes the press on: HomeCare.plan)",
      cr.index("CrashLoopStore.safe(this)") < cr.index("HomeDoor.handled(this, getIntent())") < cr.index("SetupHook.atHomeStart") < cr.index("setContentView("))
ni = main[main.index("protected void onNewIntent(Intent intent)"):][:1000]
check("Home pressed twice at a cold start: a home that drew nothing and is closing touches no view (it crashed on a Google TV 14)",
      "if (safeRedirect) {" in ni and ni.index("setIntent(intent);") < ni.index("if (safeRedirect) {") < ni.index("            return;\n        }") < ni.index("HomeDoor.handled(this, intent)"))
check("the UI thread reads nothing for it: only what is kept in memory", not re.search(r"FileStore|HomeState\.|getPackageManager|read\(", re.search(r"static boolean handled\(.*?\n    }\n", code(read(SETUP / "HomeDoor.java")), re.S).group(0)) and "HomeDoor.warm(" in read(HOME / "HomeApp.java")
      and "new Thread(" in code(read(SETUP / "DoorActivity.java")).split("private void ask()")[1][:600], "")
check("... in onNewIntent and in onResume", "if (sa.urtv.home.setup.HomeDoor.handled(this, intent)) return;" in ni and "HomeDoor.resumed(this, () -> resumed);" in main[main.index("protected void onResume()"):][:600] and "handled(a, a.getIntent());" in read(SETUP / "HomeDoor.java").split("void resumed(")[1][:700])
da = code(read(SETUP / "DoorActivity.java"))
late, ask = da[da.index("private void late()"):].split("\n    }\n")[0], da[da.index("private void ask()"):].split("\n    }\n")[0]
check("R-739: the empty page has a time limit: no answer after four seconds opens our home, and the late answer is dropped", "ANSWER_MS = 4_000" in da and "if (mine == asks && !isFinishing()) { asks++; late(); }" in ask and "}, ANSWER_MS);" in ask
      and ask.index("ANSWER_MS") < ask.index("new Thread(") and "if (mine == asks && !isFinishing()) { handler.removeCallbacksAndMessages(null); go(go, l); }" in ask)
check("R-739: ... as an app: a HOME of ours would come back to the same empty page", "sa.urtv.home.MainActivity" in late and "CATEGORY_HOME" not in late and "ACTION_MAIN" not in late and "finish();" in late)
check("R-738: the door writes down when the TV's own home covered it, and a round that was called broken ends", "came = SystemClock.elapsedRealtime(); passing = false; finish();" in da and "marked, SystemClock.elapsedRealtime(), came)" in da
      and "PassRule.broken(f.get(TRIES), SystemClock.elapsedRealtime())" in read(SETUP / "HomeDoor.java") and "new FileStore(app).drop(HomeDoor.TRIES);" in read(SETUP / "RescueActivity.java"))
door = code(read(SETUP / "HomeDoor.java"))
check("the pass-through needs no adb and turns nothing on or off", not re.search(r"SetupSession|AdbClient|setComponentEnabledSetting", door) and "setComponent(stock)" in door)

eng, hook = code(read(SETUP / "SetupEngine.java")), code(read(SETUP / "SetupHook.java"))
body = lambda s, sig: s[s.index(sig):].split("\n    }\n")[0]
gates = {
    "confirmOurs": "if (!trust().mayTake()) return;" in body(eng, "private void confirmOurs()"),
    "reapplyHomeRole": "giveUs(new HomeSwitch.Seen(trust(), resolveHome(), still))" in body(eng, "boolean reapplyHomeRole(") and hook.count("reapplyHomeRole(() -> !leftToThem(app))") == 2,
    "confirmDrawn": "store.trust().mayTake()" in body(eng, "static boolean confirmDrawn("),
    "recoverIfCutOff": body(eng, "Result recoverIfCutOff()").index("if (!was.trust.mayTake()) return rescueBack(was);") < body(eng, "Result recoverIfCutOff()").index("confirmOurs()"),
    "homeSwitch": "if (!(trial ? seen.trust.live(trialId) : seen.trust.mayTake())) return done(NEEDS_TRIAL);" in body(eng, "private Result homeSwitch(boolean trial)"),
    "confirmIfDrawn": "!HomeState.mayTake(app)" in body(hook, "static void confirmIfDrawn("),
    "reapplyIfLost": "!HomeState.mayTake(app)" in body(hook, "public static void reapplyIfLost("),
    "tellWatch": "&& HomeState.mayTake(app)" in body(hook, "static void tellWatch("),
    "roleAtBoot": "&& HomeState.mayTake(app)" in body(hook, "public static void roleAtBoot("),
    "bootHome": "&& HomeState.mayTake(app)" in body(code(read(SETUP / "SetupBootReceiver.java")), "private void bootHome("),
}
check("every path that takes or keeps Home asks the state", all(gates.values()), [k for k, v in gates.items() if not v])
# who holds Home changes in one place. The other two names: PairCommandShapes is the list the paired route is checked against, and RescuePlan is «إنقاذ تلفزيونك», another app on another
# key, where the person pressed the button; it gives Home to the TV's own home
# (4 since R-1495: Home to the rescue's screen, off a home that crashes without end; behind the same check. RescueHome only holds the words of that since R-1499: one list for UrTV and the
# rescue app; HomeSwitch and RescueActivity run them, nobody else)
MOVES = re.compile(r"(?:add|remove)-role-holder|clear-role-holders|set-home-activity|disable-user --user 0 \" \+ (?:stock|LAUNCHERX|TVLAUNCHER)")
movers = sorted({p.name for d in ("launcher", "extras", "app", "rescue") for p in (ROOT / f"android/{d}/src/main").rglob("*.java") if MOVES.search(code(read(p)))})
check("a command that changes who holds Home is written in one place of the app (HomeSwitch)", movers == ["HomeSwitch.java", "PairCommandShapes.java", "RescueHome.java", "RescuePlan.java"]
      and sorted(p.name for d in ("launcher", "extras", "app", "rescue") for p in (ROOT / f"android/{d}/src/main").rglob("*.java") if "RescueHome.hold(" in code(read(p))) == ["HomeSwitch.java", "RescueActivity.java"], movers)
sw = code(read(SETUP / "HomeSwitch.java"))
check("... and its words are used nowhere else", [p.name for p in HOME.rglob("*.java") if re.search(r"\bUS_(?:ROLE|HOME)\b", code(read(p)))] == ["HomeSwitch.java"])
runs = [m.start() for m in re.finditer(r"e\.run\((?:c\)|\"pm disable-user)", sw)]
check("... each one behind the check inside the lock: who holds Home, then the state and the person's choice, with nothing between it and the command", len(runs) == 4 and all(("now(s, " in sw[r - 260:r] or "!clear(s)" in sw[r - 260:r]) and "sleep" not in sw[r - 200:r] for r in runs)
      and body(sw, "private Now now(").index("e.resolveHome()") < body(sw, "private Now now(").index("s.trust.same(store.trust())") < body(sw, "private Now now(").index("s.still.getAsBoolean()"))
clear = re.sub(r"\s+", " ", body(sw, "private boolean clear("))
check("... clear() is that check: the mark, the look, and after the look only the clock is read (a look that took too long is done again)",
      "long from = store.clock(); mark(); if (now(s, SetupEngine.SELF) != Now.AS_SEEN) return false; if (e.landsMs <= LANDS_MS || store.clock() - from <= LOOK_MS) return true;" in clear, clear)
check("... and none without the lock", sw.count('store.lock("home"') == 5 and all(x in sw for x in ("if (l == null || !unseen(store).isEmpty() ", "if (l == null) return Give.STOPPED;", "if (l == null) return null;", "if (l == null || !move(", "if (l == null || String.valueOf(store.get(GIVING))")))
pays = sorted(p.name for p in HOME.rglob("*.java") if re.search(r"\bbook(?:\(\w*\))?\.paid\(", code(read(p))))
check("the debt is paid in one place, after a check that asks Android itself", pays == ["HomeSwitch.java"] and "HomeState.paid(app); HomeState.clear(app);" in read(SETUP / "SetupHost.java") and "f.trust().owed() && HomeState.pay(c)" in prov, pays)
trial = eng[eng.index("if (trial) { journalStep(\"trial\");"):][:120]
check("the switch of a trial sends no key and confirms nothing", "return new Result(Status.DONE, \"trial\")" in trial and "KEYCODE_HOME" not in trial)

svc = code(read(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java"))
ask = body(svc, "private void askTrust(")
check("the add-on: off at its start and until a yes came; a question has a number and a time; asked only of our own app", "trust.off();" in body(svc, "protected void onServiceConnected()") and "trust.ask()" in ask and "trust.late(ask)" in ask and "TrustLease.ANSWER_MS" in ask
      and "trust.answer(ask," in ask and "HOME_PKG.equals(pi.packageName)" in ask)
check("... its watch, its catch, its filter and a key already on the way ask it", "watchOn(this) && mayTake()" in svc and "return mayTake() && homeKey(this)" in svc and "want = want && mayFilter();" in svc and "if (!mayFilter() || !KeyFilterRule.now(" in svc
      and "if (owed && mayTake() " in svc and "if (mayTake()) bringOurs(22);" in svc)
check("... and a change while it runs turns them off before it asks", "s.trust.off(); s.trusted(); s.askTrust(0);" in svc)
check("rule F: a press it took is its own until the UP: asked before every other gate, and the filter is not dropped under it; no answer: asked again without end", svc.index("if (held.ours(") < svc.index("if (!KeyButton.mayFilter()) return false;") and "if (has && held.held(" in svc
      and "Math.min(again, TRUST_AGAIN_MS.length - 1)" in svc and "if (!said || left > 0)" in svc)
back = body(sw, "boolean back(")
check("rule B: a give-back is over only with the lock of Home, and read back once more when a command that gives Home was cut", back.index("if (l == null || !move(") < back.index("e.sleep(LANDS_MS)") < back.index('store.put(GIVING, "")') < back.index("e.restored()") and "if (!trust().owed()) deadman.disarm();" in body(eng, "void restored()"))
check("a command over the add-on that ran out of time and has not ended: the stock home is back, but the mark, the debt and the alarm stay", back.index("e.sleep(LANDS_MS)") < back.index("late = !settled(") < back.index("move(", back.index("late =")) < back.index("if (late) return false;") < back.index('store.put(GIVING, "")'))
check("three short starts hold the add-on back in the same answer", prov.count("&& !held") == 2)

check("one command over the add-on's connection has a limit: HomeSwitch holds the lock of Home meanwhile", "TimeLimit.call(() -> call(c, ExtrasWords.PAIR_RUN, null, in), RUN_MS)" in (SETUP / "PairRoute.java").read_text(encoding="utf-8"))

if not shutil.which("javac"):
    print("SKIP home trust: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(SETUP / f"{n}.java") for n in ("HomeTrust", "PassRule", "ShortStarts", "TimeLimit")], str(ROOT / "tests/HomeTrustRun.java"), str(ROOT / "tests/TimeLimitRun.java")], check=True)
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "android/extras/src/main/java/sa/urtv/home/HeldKey.java"), str(ROOT / "android/extras/src/main/java/sa/urtv/home/TrustLease.java"), str(ROOT / "tests/TrustLeaseRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.HomeTrustRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
    out += subprocess.run(["java", "-cp", tmp, "sa.urtv.home.TrustLeaseRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
    out += subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.TimeLimitRun"], capture_output=True).stdout.decode("utf-8").splitlines()
print("\n".join(out))
failed += sum(not l.startswith("PASS ") for l in out)
check("every rule ran", len(out) == 66, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
