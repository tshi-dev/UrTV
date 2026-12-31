#!/usr/bin/env python3
"""R-1444 to R-1446 (a tester's TCL on Android 14, 29 Dec 2026: Google TV's home took Home back at every start though ours held the role, and they removed it with a computer). A TV whose own
home was removed is never left without one: a give-back, «تراجع», the factory button and the rescue app bring it back out of the system image first, and where that fails ours stays. A TV that
takes Home back at its start is led to the add-on's watch, asked, and the setup does not call that home done without it. The reports name the TV's own home by fixed words. Nothing of ours
removes it. The rules run in tests/NoStockRun.java on the fake TV; the wiring is read here. Run: python3 tests/no_stock_home_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SETUP = HOME / "setup"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8") if Path(p).exists() else ""
def part(s, a, b="\n    }\n"): return s.split(a, 1)[1].split(b, 1)[0] if a in s else ""
hook, act, page, safe, door, main, extras = (read(p) for p in (SETUP / "SetupHook.java", SETUP / "SetupActivity.java", SETUP / "RescueActivity.java", HOME / "SafeActivity.java", SETUP / "HomeDoor.java", HOME / "MainActivity.java", HOME / "ExtrasActivity.java"))

# 1: every place that ends or hands over our home
press = part(page, "private void rescue() {")
check("the dead remote's page: with no home but ours it brings the TV's own back first; until then no failure is written and nothing of ours is ended",
      0 < press.find("HomeDoor.other(app) == null") < press.find("SetupHook.returnStock(app, ASK_MS)") < press.find("if (!back) { ") < press.find("HomeState.failByPerson(app)") and "S.tv(SetupEngine.NO_HOME)); }); return; }" in press)
check("... and a page nobody stands before never brings a removed home back by itself", "returnStock" not in part(page, "private void openAlone() {") + part(page, "private void waitAlone() {"))
check("a press of Home: ours is shown where it is the only home (nothing on, nothing off, no fallback)", "l.only = l.stock == null && other(c) == null && RescueActivity.shut(c) == null;" in door and "broken, only); }" in door)
check("the page of a home that keeps failing: the TV's own home comes back by its button, never by itself", "!hasStock() && gone() ? button(S.tv(STOCK), v -> openStock()) : null" in safe and "if (off == null && stockHome() == null && gone()) { returns(mine); return; }" in safe
      and "returnStock(app, 0)" in safe and "gone()" not in part(safe, "private void own() {"))
check("without a person's yes on the TV: only where our key is known", "if (approvalMs <= 0 && !AdbKeys.exists(c)) return false;" in part(hook, "public static boolean returnStock(Context c, int approvalMs) {"))
check("who removes our app is told to press the undo first", "تبي تحذف تطبيق تلفزيونك؟ اضغط %s أول، عشان ترجع الشاشة الأصلية قبل." in part(act, "private void doneDetails("))
resc = read(ROOT / "android/rescue/src/main/java/sa/urtv/home/setup/RescueActivity.java")
check("«إنقاذ تلفزيونك» brings it back before it plans", 0 < resc.find("RescuePlan.missing(") < resc.find("adb.run(RescuePlan.BACK + gone);") < resc.find("RescuePlan.plan("))

# 3: never the other way round
bad = []
for p in ROOT.glob("android/*/src/main/java/**/*.java"):
    for l in read(p).splitlines():
        if not l.strip().startswith(("*", "/*", "//")) and re.search(r"pm uninstall|cmd package uninstall|ACTION_DELETE|UNINSTALL_PACKAGE|--uninstall", l): bad.append((p.name, l.strip()[:110]))
check("nothing of ours can remove the TV's own home: our undo takes the known homes out of its list, and the options of an app are not offered for a system app",
      "ours.removeAll(java.util.Arrays.asList(sa.urtv.home.StockHome.known()));" in read(SETUP / "SetupInstall.java") and {n for n, _ in bad} <= {"SetupInstall.java", "PairCommandShapes.java", "MainActivity.java"}, bad)
reset, restore = read(ROOT / "optimize/reset.sh"), read(ROOT / "optimize/restore.sh")
check("the computer's reset names what it removes, never a home of the TV, and stops before it while that home is not on the screen",
      0 < reset.find('if [ "$stock" = no ]; then') < reset.find("exit 1", reset.find('if [ "$stock" = no ]; then')) < reset.find("\nfi\n", reset.find('if [ "$stock" = no ]; then')) < reset.find("pm uninstall") and not re.search(r"^for p in .*(launcher|google)", reset, re.M))
check("the computer's restore brings a removed Google home back before it gives it Home", 0 < restore.find("cmd package install-existing --user 0 ${STOCK_LAUNCHER%%/*}") < restore.find("cmd role add-role-holder"))

with tempfile.TemporaryDirectory() as tmp:   # the computer's way, on a small fake TV
    fake = Path(tmp) / "py"
    fake.write_text("""#!/bin/bash
shift 2
case "$1" in
  --batch) cat >> "$T/batch" ;;
  "pm list packages") echo package:android; echo package:sa.urtv.home; { [ "$W" != there ] && ! grep -q "install-existing.*launcherx" "$T/batch"; } || echo package:com.google.android.apps.tv.launcherx ;;
  "pm list packages -s -u") echo package:android; echo package:com.google.android.apps.tv.launcherx ;;
  "cmd package query"*) echo "    sa.urtv.home/.MainActivity"; [ "$W" != maker ] || echo "    com.maker.tv/.Home" ;;
esac
""", encoding="utf-8"); fake.chmod(0o755)
    got = {}
    for w in ("gone", "there", "maker"):
        (Path(tmp) / "batch").write_text("")
        r = subprocess.run(["bash", str(ROOT / "optimize/restore.sh")], env=dict(__import__("os").environ, T=tmp, W=w, PY=str(fake), URTV_RUN_DIR=tmp + "/run", PACKAGE_SETTLE_S="0"), capture_output=True, text=True, timeout=120)
        if w == "maker": unknown = (r.returncode, r.stdout)
        got[w] = (Path(tmp) / "batch").read_text()
    lx = "com.google.android.apps.tv.launcherx"
    check("... run: brought back first and then given Home; a TV that has it, or a maker's own home, gets no such command", 0 <= got["gone"].find("install-existing --user 0 " + lx) < got["gone"].find("add-role-holder --user 0 android.app.role.HOME " + lx)
          and "install-existing" not in got["there"] + got["maker"] and "add-role-holder" in got["there"] and lx not in got["maker"], got)

    check("R-1583: ... run: no home of the TV's own is known: said, exit 1, and never called restored", unknown[0] == 1 and "could not tell which app" in unknown[1] and "Restored." not in unknown[1], unknown)

# 1b (R-1384): the net under the TV (the rescue's own screen, the safety switch of the last home switch) goes only after the TV's own home is on, holds Home and is on the screen
with tempfile.TemporaryDirectory() as tmp:
    fake = Path(tmp) / "py"
    fake.write_text(r"""#!/bin/bash
shift 2
lx=com.google.android.apps.tv.launcherx
one() { echo "$1" >> "$T/log"
  case "$1" in
    "echo PIDS;"*) echo PIDS; if [ "$W" = once ]; then [ -e "$T/twice" ] && echo 75 || { echo 71; echo -; }; echo 75; echo 75; touch "$T/twice"; elif [ "$W" = loops ] || [ "$W" = held ]; then echo 71; echo 75; else echo 812; echo 812; fi ;;
    *"HOME_ON 2>"*) [ "$W" != held ] && [ "$W" != once ] || touch "$T/held" ;;
    "cmd package resolve-activity"*) [ ! -e "$T/held" ] || echo sa.urtv.rescue/sa.urtv.home.setup.RescueHome ;;
    "cmd package install-existing"*) [ "$W" = noimage ] || touch "$T/in" ;;
    "pm list packages") echo package:android; echo package:sa.urtv.home; echo package:sa.urtv.rescue; [ ! -e "$T/in" ] || echo package:$lx ;;
    "pm list packages -d") echo package:com.some.off; [ "$W" != staysoff ] || echo package:$lx ;;
    "pm list packages -s -u") echo package:android; echo package:$lx ;;
    "echo BACK_LIST; "*) echo BACK_LIST; echo BACK_OFF; echo $lx/.home.HomeActivity; echo BACK_HOLDS; [ "$W" = black ] || [ "$W" = once ] || echo "mResumedActivity: u0 $lx/.home.HomeActivity"; echo BACK_PID; if [ "$W" = loops ] || [ "$W" = held ]; then echo $RANDOM$RANDOM; else echo 812; fi; echo BACK_END ;;
    "cmd package query-activities"*) [ "$W" = mute ] || echo "    $lx/.home.HomeActivity"; [ "$W" != stays ] && [ ! -e "$T/held" ] || echo "    sa.urtv.rescue/sa.urtv.home.setup.RescueHome" ;;
  esac; }
if [ "$1" = --batch ]; then while IFS= read -r l; do one "$l"; done; else one "$1"; fi
""", encoding="utf-8"); fake.chmod(0o755)
    (Path(tmp) / "bin").mkdir(); (Path(tmp) / "bin/sleep").write_text("#!/bin/sh\n"); (Path(tmp) / "bin/sleep").chmod(0o755)
    env, ran = __import__("os").environ, {}
    for w in ("good", "noimage", "staysoff", "black", "loops", "held", "once", "stays", "mute"):
        run = Path(tmp) / ("run-" + w); run.mkdir(); (Path(tmp) / "in").unlink(missing_ok=True); (Path(tmp) / "held").unlink(missing_ok=True); (Path(tmp) / "log").write_text("")
        (run / "home-switch.json").write_text('{\n  "nonce": "n1",\n  "state": "done",\n  "stock": "com.google.android.apps.tv.launcherx/.home.HomeActivity",\n  "step": "verify"\n}\n')
        r = subprocess.run(["bash", str(ROOT / "optimize/restore.sh")], env=dict(env, T=tmp, W=w, PY=str(fake), URTV_RUN_DIR=str(run), PACKAGE_SETTLE_S="0", PATH=tmp + "/bin:" + env["PATH"]), capture_output=True, text=True, timeout=120)
        ran[w] = (r.returncode, r.stdout, (Path(tmp) / "log").read_text().splitlines())
    net = lambda l: [x for x in l if "RescueHome" in x or "home_ok" in x]
    code, out, log = ran["good"]
    seen_at = max([i for i, x in enumerate(log) if x.startswith("echo BACK_LIST")] or [999])
    check("R-1384: the computer's restore: brought back, read back as Home on the screen, and only then the rescue and the safety switch go", code == 0 and "Restored." in out and len(net(log)) >= 3 and all(log.index(x) > seen_at for x in net(log)), log)
    for w, what in (("noimage", "the TV would not put it back"), ("staysoff", "it stays turned off")):
        code, out, log = ran[w]
        check(f"... {what}: said plainly, exit 1, the rescue, the safety switch and Home are left as they are", code == 1 and "Restored." not in out and "!! restore:" in out and "nothing was moved" in out and not net(log) and not any("add-role-holder" in x or "set-home-activity" in x for x in log), (code, out, log))
    code, out, log = ran["black"]
    check("... it holds Home and nothing of it comes to the screen: said plainly, exit 1, the rescue and the safety switch stay", code == 1 and "Restored." not in out and "did not come to the front" in out and "rescue" in out and not net(log), (code, out, log))
    code, out, log = ran["loops"]
    check("R-1495: ... in front at every look and another process each time (it ends and is started again without end): not restored, the rescue and the safety switch stay", code == 1 and "Restored." not in out and "did not come to the front" in out and not [x for x in net(log) if "HOME_ON" not in x] and not any("force-stop" in x for x in log), (code, out, log))   # (R-1499: the rescue's screen is asked for there; a rescue that does not answer changes nothing)
    code, out, log = ran["held"]
    at = [next((i for i, x in enumerate(log) if w in x), -1) for w in ("HOME_ON", "android.app.role.HOME sa.urtv.rescue", "am force-stop com.google.android.apps.tv.launcherx", "home_ok.n1")]
    check("R-1499: ... with the rescue app there: its screen is turned on, Home goes to it, that home is ended (never turned off), and the safety switch, which would open it again, goes last; not restored",
          code == 1 and "Restored." not in out and "crashes at its start" in out and -1 not in at and at == sorted(at) and not any("disable" in x or "HOME_OFF" in x for x in log), (code, out, log))
    check("R-1583: ... and after that nothing says that the safety switch stays armed; where the rescue did not take Home it does", "stays so" not in out and "(if any) stay" not in out and "safety switch" in out
          and all("stays so" in ran[w][1] and "(if any) stay" in ran[w][1] for w in ("black", "loops")), out)
    code, out, log = ran["once"]
    check("R-1578: ... its process was another one once and lives since: that is no loop: looked at twice, never stopped, Home stays with it",
          code == 1 and "crashes at its start" not in out and sum(x.startswith("echo PIDS") for x in log) == 2 and not any("force-stop" in x or "HOME_ON" in x or "HOME sa.urtv.rescue" in x for x in log), (code, out, log))
    said = "it was not confirmed that the rescue app's own screen is off"
    check("R-1496: ... the rescue's screen is read back: still on, or the TV does not list its homes: said; off: nothing is said", said in ran["stays"][1] and said in ran["mute"][1] and said not in ran["good"][1], (ran["stays"], ran["mute"]))
sw, eng, ra = read(SETUP / "HomeSwitch.java"), read(SETUP / "SetupEngine.java"), read(ROOT / "android/rescue/src/main/java/sa/urtv/home/setup/RescueActivity.java")
mv = part(sw, "private boolean move(Seen s, String stock, String holder, boolean helpers) throws IOException {")
check("... on the TV: the give-back takes the rescue's screen away only where Home was read back AND that home stands on the screen (R-1461), also when somebody chose another meanwhile",
      "RescueHome.DISARM" not in mv and mv.count("return aside()") == 1 and "if (f == Front.THERE) return aside() || pending(back);" in mv and mv.count("f = has ? stands(back) : Front.OTHER") == 2
      and "return n == Now.THEIRS && aside(pkg(e.resolveHome()), stockPkg);" in mv and mv.count("aside(") == 3 and "if (at == Front.LOOPS || at != Front.THERE && ends(pkg(h))) return loops(s, pkg(h));\n            if (pkg(h).equals(unseen(store)) && !(at == Front.THERE && aside())) return false;" in mv and "boolean there = stands(theirs) == Front.THERE;\n        if (there && aside() || !there && !theirs.equals(stockPkg)) return true;" in sw
      and "private boolean aside() throws IOException { e.run(RescueHome.DISARM); return gone(); }" in sw and sw.count("RescueHome.DISARM") == 1)
check("... the two repairs of an old switch never take it away (R-1472): the engine itself does so only where the alias did not arm", eng.count("RescueHome.DISARM") == 1 and "if (!RescueHome.armed(text(RescueHome.HOMES))) { if (!net) sh.run(RescueHome.DISARM);" in eng)   # R-1580: and only one that this step turned on
check("... the rescue app: its own screen goes only after the TV's home was seen on the screen, and it says so when it was not", 0 < ra.find("RescuePlan.opened(p.home,") < ra.find("if (opened) {") < ra.find("COMPONENT_ENABLED_STATE_DISABLED") and "RescuePlan.notSeen(net)" in ra)

# 2: the TV that takes Home back at its start
back = part(hook, "public static int homeBack(Context c) {")
check("the bar's button there: the add-on's watch before everything else, and never a promise that the role alone holds", 0 < back.find("RoleBootRule.needsWatch(") < back.find("return extrasBound(app) ? AT_PRESS : WATCH;") < back.find("reapplyHomeRole"))
check("... it opens the add-on's own page, which says why in one line and asks", 'launchGuarded(ParentalPolicy.PILL_TV_SETTINGS, Extras.intent(this, "home"), "إضافات تلفزيونك");' in part(main, "private void homeBack() {")
      and 'if ("home".equals(what)) return S.t("هذا التلفزيون ممكن يرجّع شاشته الأصلية لما يشتغل.' in extras)
check("a start of the TV without a press of Home that reached us is known", "SetupHook.homePressed(a);" in part(door, "public static boolean handled(Activity a, Intent i) {") and "l.atStart = l.ours && tookStart(app);" in hook)
done = part(act, "private void buildDone(SetupRunner r) {")
check("the setup's end: on Android 12 and later with Google TV's home on and no add-on, it is not called done: one line and the button first",
      done.find("watchLeft = (full || whole) && EndFacts.left(SetupHook.watchOpen(this), named, wanted);") < done.find("if (whole && watchLeft) {") < done.find("} else if (whole) {") and "if (hold != null && again == null) page.focusFirst(hold);" in done and '"home")), () -> { });' in done and "SetupGate.guard(" in done)
check("... and the page follows when it was turned on", 'other = f.other(watchLeft, other);\n            if (other >= EndFacts.TWICE) { mode = ""; SetupActivity.this.show(); return; }' in act)
check("the add-on is never turned on by itself here", "enableWatch" not in act + main + hook)

# 4: the reports
check("the line is in every report: the code page, the setup's report, a problem report", "SetupHook.stockReport(c)" in read(SETUP / "HomeState.java") and "StockState.reportLine(" in read(SETUP / "SetupReport.java") and "StockState.reportLine(" in read(SETUP / "ProblemReport.java"))

en = {l.split("\t", 1)[0] for f in ("home", "setup") for l in read(ROOT / f"i18n/en/{f}.tsv").splitlines() if "\t" in l}
no_home = re.search(r'NO_HOME = "([^"]+)"', read(SETUP / "SetupEngine.java"))
words = [no_home.group(1) if no_home else "?", "باقي خطوة وحدة", "شغّل إضافات تلفزيونك", "باقي تشغيل إضافات تلفزيونك", "نرجّع الشاشة الأصلية، وتاخذ دقيقة تقريباً. لو سألك التلفزيون عن تصحيح USB، اضغط السماح."] + re.findall(r'watchLine\(\) \{ return S\.t\("([^"]+)"', act)
check("the new words are in English too", len(words) == 6 and all(w in en for w in words), [w for w in words if w not in en])

if not shutil.which("javac"):
    print("SKIP the rules: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in read(p)] + [HOME / "phone/UpdateRules.java", *(HOME / f"{n}.java" for n in ("SuggestedApps", "ExtrasWords", "RoleBootRule", "StockHome"))]
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java"), str(ROOT / "tests/NoStockRun.java")], capture_output=True, text=True)
        check("the rules and the fake TV compile", r.returncode == 0, r.stderr[-1500:])
        if r.returncode == 0:
            r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.NoStockRun"], capture_output=True, text=True, encoding="utf-8")
            n = 0
            for line in r.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")): n += 1; check(line[5:], line.startswith("PASS "))
            check("every case ran", n == 24 and r.returncode == 0, (n, r.stderr[-900:]))
known = re.findall(r'"([a-z][\w.]+)"', read(HOME / "StockHome.java").split("KNOWN = {")[1].split("};")[0])
queries = read(ROOT / "android/launcher/src/main/AndroidManifest.xml").split("<queries>")[1].split("</queries>")[0]
check("R-1763: every maker's home we know by name is named in the manifest too: from Android 11 one that is off is not seen otherwise", len(known) > 20 and all(f'<package android:name="{k}" />' in queries for k in known), [k for k in known if f'"{k}"' not in queries])
print("no stock home: " + ("ok" if not failed else f"{failed} failed"))
sys.exit(1 if failed else 0)
