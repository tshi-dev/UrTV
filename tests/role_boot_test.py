#!/usr/bin/env python3
"""R-401: the HOME role did not stick on some TVs (ignored, back to the stock home after a reboot, or a Chromecast's setup wizard took it); the home
gave it back once and then said nothing, and no log said who held Home. Now at BOOT_COMPLETED the holder is read again and logged (never an app
the person installed by name), the role is given back once over the kept adb link (no new key offered), and when that is spent or did not hold the
home says so ONCE at its next start, until the role is ours again. The rule runs in tests/RoleBootRun.java; the wiring is read here.
Run: python3 tests/role_boot_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

def read(p): return p.read_text(encoding="utf-8") if p.exists() else ""
boot, hook, main = read(HOME / "setup/SetupBootReceiver.java"), read(HOME / "setup/SetupHook.java"), read(HOME / "MainActivity.java")
rule, notice, en = read(HOME / "RoleBootRule.java"), read(HOME / "RoleNotice.java"), read(ROOT / "i18n/en/home.tsv")

check("the boot reads the role again (SetupHook.roleAtBoot)", "SetupHook.roleAtBoot(app);" in boot)
rb = hook.split("public static void roleAtBoot(Context c) {")[1].split("\n    /** R-401: the home showed")[0] if "roleAtBoot(Context c)" in hook else ""
check("the holder is read from RoleManager and the resolver, and logged through holderWord only", "Extras.homeRole(app)" in rb and "resolveActivity(" in rb
      and 'Log.i(TAG, "home role at boot: holder " + sa.urtv.home.RoleBootRule.holderWord(pkg, cls, app.getPackageName())' in rb)
check("no log line joins the raw package", not any("+ pkg" in l for l in rb.splitlines() if "Log.i(" in l))
check("ours again clears the notice", 'if (ours) { oursNow(store); if (!notice.isEmpty()) store.put(ROLE_NOTICE, "");' in rb)
check("once Android names ours, the home of the trial's day is no excuse any more (a person may choose it later): at the boot and at every look", 'if (ours) { PROOF.found(in); oursNow(f); }' in hook and 'f.put(AT_PASS, "");' in hook)
lost = hook[hook.index("public static void reapplyIfLost("):].split("\n    }\n")[0]
check("R-1473: the boot's look and the home's own take the same claim before the thread, look once more under it, and free it at the end, also when no thread is to be had",
      all(x.count("ROLE.take()") == 1 and x.count("ROLE.free(); return; }") == 1 and x.index("ROLE.take()") < x.index("claimed(new Thread(") and "} finally {\n                        ROLE.free();" in x for x in (rb, lost))
      and "ROLE.free(); throw e;" in hook and "roleGiving" not in hook and "reapplying" not in hook)
check("the decision is RoleBootRule's, busy = an offer, a pending switch or a running setup", "RoleBootRule.decide(wanted, false, pkg," in rb
      and "stockBackOffered(app) || SetupRecovery.pending(app) || SetupRunner.get().running()" in rb)
check("given back over the kept key only (no approval wait: no new key offered, R-307), off the boot's thread",
      "SetupSession.openAny(app, 0, null," in rb and "s.engine.reapplyHomeRole(() -> !leftToThem(app))" in rb and 'new Thread(' in rb)
check("a give-back that did not hold leaves the one notice, not when the person chose another home meanwhile", "else if (!ok && \"1\".equals(trim(store.get(SetupEngine.HOME_WANTED)))) store.put(ROLE_NOTICE, sa.urtv.home.RoleBootRule.PENDING);" in rb)
ra = hook.split("public static void reapplyIfLost(Context c) {")[1].split("\n    }\n")[0]
check("R-592: a home the person chose is never taken back: asked before the give-back, at the start of the TV and later; our wish ends and the add-on hears it",
      ra.index("if (leftToThem(app)) return;") < ra.index("s.engine.reapplyHomeRole(() -> !leftToThem(app))") and rb.index("leftToThem(app)) return;") < rb.index("RoleBootRule.decide(") and "personTookHome(app);" in hook.split("boolean leftToThem(")[1][:400]
      and 'put(SetupEngine.HOME_WANTED, WANTED_BEFORE);' in hook.split("private static void personTookHome(")[1][:300] and "tellWatchNow(app);" in hook.split("private static void personTookHome(")[1][:500])
lc = hook.split("public static void lostByCrash(Context c) {")[1].split("\n    }\n")[0]
check("R-737: the home says that it died and was counted; one call, nothing read on its thread, one after another with the other looks, and it never throws",
      "died = true;" in lc and "LOOKS.execute(() -> { try { reapplyIfLost(app); }" in lc and "catch (RuntimeException ignored) { }\n" in lc + "\n" and "FileStore" not in lc)
ct = hook.split("private static boolean crashTook(Context app) {")[1].split("\n    }\n")[0]
check("R-737: Android itself took it only where its own list has no other choice for Home; then nobody is said to have chosen (R-592 stays: a choice in that list always wins)",
      "getPreferredActivities(what, who, null)" in ct and "CATEGORY_HOME) && !app.getPackageName().equals(" in ct and "if (!died || android.os.Build.VERSION.SDK_INT >= 29) return false;" in ct
      and "if (system && crashTook(app)) return sa.urtv.home.RoleBootRule.TV;" in hook.split("private static int took(Context app) {")[1][:1200])
check("R-737: the crash's own time is written with our version and leaves the one of the person's switch as it was; a give-back that did not work is said once by the home (RoleNotice)",
      ra.index("if (leftToThem(app)) return;") < ra.index("RoleBootRule.crashBack(crash, trim(store.get(CRASH_BACK))") < ra.index("if (!once.isEmpty() && !more) {") < ra.index("s.engine.reapplyHomeRole(")
      < ra.index('store.put(CRASH_BACK, sa.urtv.home.BuildConfig.VERSION_CODE') < ra.index("store.put(SetupEngine.HOME_REAPPLIED, once);") and ra.count("if (crash) homeLost(app);") == 2 and "if (!ok && !unanswered() && crash && " in ra)
check("R-609: what Android named when the trial passed is written down, and asked before anybody is said to have taken Home", ra.index("if (neverOurs(app)) return;") < ra.index("if (leftToThem(app)) return;") and rb.index("neverOurs(app)) return;") < rb.index("leftToThem(app)) return;")
      and "SetupHook.passed(app);" in read(HOME / "setup/SetupHost.java").split("boolean trialPass(")[1][:200] and 'oursIsDefault(app) ? "" : opens(app)' in hook)
check("in doubt it is left as it is, and our app says one line", "if (who == sa.urtv.home.RoleBootRule.DOUBT) homeLost(app);" in hook and "RoleBootRule.PENDING" in hook.split("static void homeLost(")[1][:300])
check("R-592: looked at when our home is left, also for a settings page beside it; a screen that goes off is no leaving", "SetupHook.homeLeft(this);" in main.split("protected void onPause() {")[1][:300]
      and hook.split("public static void homeLeft(")[1].index("!p.isInteractive()) return;") < hook.split("public static void homeLeft(")[1].index("PROOF.left();"))
sw = read(HOME / "setup/HomeSwitch.java")
check("rule D: the person's choice is asked once more by the one place that moves Home, inside its lock right before each command", hook.count("boolean ok = s.engine.reapplyHomeRole(() -> !leftToThem(app));") == 2 and "still" in sw.split("private Now now(")[1][:900])
check("the home's start reads the waiting notice", "RoleBootRule.PENDING.equals(trim(new FileStore(app).get(ROLE_NOTICE)))) sa.urtv.home.RoleNotice.waiting(app);" in hook)
check("the home shows it after its first frame, never over the adhan, a kick-off or the lite line, and marks it told",
      "if (RoleNotice.pending() != null) AfterFrame.run(getWindow().getDecorView(), this::roleNotice);" in main
      and "NowPlaying.adhanLive() || KickoffOverlay.showing()) return;" in main and "RoleNotice.shown();" in main)
txt = notice.split('TEXT = S.n("')[1].split('");')[0] if 'TEXT = S.n("' in notice else ""
check("the notice is plain Arabic with its English (no «·»)", txt and "·" not in txt and ("\n" + txt + "\t") in en, txt)
check("the rule has no Android", "import android" not in rule)

if not shutil.which("javac"):
    print("SKIP the rule: no javac here"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "RoleBootRule.java"), str(HOME / "StockHome.java"), str(ROOT / "tests/RoleBootRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.RoleBootRun"], capture_output=True, text=True).stdout
    print(out.strip())
    check("every case of RoleBootRun ran", "ALL PASS" in out, out[-200:])
print("failed" if failed else "ok")
raise SystemExit(1 if failed else 0)
