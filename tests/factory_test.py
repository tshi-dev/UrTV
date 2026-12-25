#!/usr/bin/env python3
"""«تخلّص من واجهة المصنع» (its own row in the settings): the engine on SetupEngineRun's fake TV (the offer and its refusals, the step, the one-press restore: exactly the ledger and nothing
more) and the boot-failure counter (BootGuard), on a plain JVM; the screen's rules from the source (double confirmation, focus on «إلغاء», the PIN, the readable list, its own settings row).
Run: python3 tests/factory_test.py   (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

act = (SETUP / "FactoryActivity.java").read_text(encoding="utf-8")
clean = (HOME / "CleanActivity.java").read_text(encoding="utf-8")
eng = (SETUP / "SetupEngine.java").read_text(encoding="utf-8")
recv, home_recv = ((SETUP / f).read_text(encoding="utf-8") for f in ("RescueBootReceiver.java", "SetupBootReceiver.java"))   # R-735: the factory guard is the rescue's
hook = (SETUP / "SetupHook.java").read_text(encoding="utf-8")
sess = (SETUP / "SetupSession.java").read_text(encoding="utf-8")
man = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
mainsrc = (HOME / "MainActivity.java").read_text(encoding="utf-8")

check("the screen asks twice: a first screen and «متأكد؟», each with the focus on «إلغاء», and only «نعم، عطّل» runs the step (with the family PIN when one is set)",
      act.count('View cancel = button(S.t("إلغاء"), v -> finish());') == 2 and act.count("focus(cancel);") == 2 and 'button(S.t("نعم، عطّل"), v -> pin(this::run))' in act and 'S.t("متأكد؟")' in act
      and act.count("factoryOff()") == 1 and "PinGuard.confirm(this," in act)
check("one OK on the settings' row lands on a first page, not on the check: a plain description and two buttons, the focus on «رجوع»; nothing starts until «ابدأ»; Back always leaves",
      "else intro();" in act and "private void intro()" in act and 'View back = button(S.t("رجوع"), v -> finish());' in act.split("private void intro()")[1].split("// ----")[0] and 'button(S.t("ابدأ"), v -> check())' in act
      and "focus(back);" in act.split("private void intro()")[1].split("// ----")[0] and "check();" not in act.split("private void intro()")[0].split("onCreate")[1] and "public void onBackPressed() { leavePairing(); finish(); }" in act)   # 4.4 beta 3: the pairing (when shown) is let go too, off the UI thread
check("it lists exactly what it will turn off, by readable name (the TV's label, else the package), says «تعطيل لا حذف», what stays protected and how to undo",
      "names(offer.packages)" in act and "getApplicationLabel" in act and "تعطيل لا حذف" in act and "يبقى محميًّا ولا نلمسه" in act and "للتراجع: اضغط رجّع واجهة المصنع" in act)
saver = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java").read_text(encoding="utf-8")
check("its own row in the settings next to «خلّ UrTV هي الشاشة الرئيسية», on or off clean mode: not on CleanActivity any more; the row turns into «رجّع واجهة المصنع» while it is on; the activity is exported only behind the signature permission",
      "FactoryActivity" not in clean and "setup.FactoryActivity" not in mainsrc and 'row("رجّع واجهة المصنع", "مفعّل' in saver
      and saver.index('"تخلّص من واجهة المصنع"') > saver.index('"خلّ UrTV هي الشاشة الرئيسية"')
      and '"sa.urtv.home.setup.FactoryActivity"' in saver
      and re.search(r'android:name="\.setup\.FactoryActivity"\s+android:exported="true"\s+android:permission="sa\.urtv\.home\.OPEN_CLEAN"', man) is not None)
adb = (SETUP / "AdbClient.java").read_text(encoding="utf-8"); ses = (SETUP / "SetupSession.java").read_text(encoding="utf-8")
check("the check tries the TV's own loopback first, as the first-run setup does it (the screensaver held back while the TV asks: SaverHold), then the TV's own address on the network (LanAddress: adbd sees a network client), each for 45 s, never one dead three-minute wait; the address is never logged or shown",
      'final String host = path == 0 ? "127.0.0.1" : LanAddress.find();' in act and "SaverHold.begin(" in act and "PROMPT_MS = 45_000" in act and 'AdbClient.connect(host, 5555,' in ses
      and "isSiteLocalAddress()" in (SETUP / "LanAddress.java").read_text(encoding="utf-8") and "getHostAddress" not in act and "the TV's address on the network" in adb)
check("every step of the connection is logged under UrTVFactory (the key, the path, the connect, the key offered, the answer, the time it took, the offer), and the failure says plainly what this TV needs (the computer's setup, or none) and that nothing changed",
      "static volatile Trace trace;" in adb and adb.count("note(") >= 8 and '"UrTVFactory"' in ses and act.count("UrTVFactory") >= 5 and "optimize/install.sh" not in act and "ما غيّرنا شيئًا، وUrTV يشتغل ممتاز بدونها" in act and "adb disconnect" not in act and "إلغاء تصريحات تصحيح USB" in act)
check("step 62: the page keeps the screen on while it waits (a sleeping screen shows no question), the log says what adbd replied after CNXN (AUTH type, a second TOKEN after our key), and the final text only says nothing changed and UrTV works fine without the step",
      "FLAG_KEEP_SCREEN_ON" in act and 'note("adbd said "' in adb and "a second one after our key" in adb and "UrTV يشتغل ممتاز بدونها" in act and "optimize/install.sh" not in act)
check("it refuses with the reason where debugging is off (the connect says so), and the engine refuses where the wizard owns the Wi-Fi or the safety switch cannot be set",
      "debugging is off" in act and "تصحيح USB مطفأ" in act and "wizardOwnsWifi()" in eng.split("FactoryOffer factoryOffer()")[1][:1800] and "deadman.arm(30)" in eng.split("FactoryOffer factoryOffer()")[1][:2400])   # (4.4 R7: two refusals first)
check("the ADB key is kept while the step is on (the automatic restore needs it) and deleted once the interface is given back (4.4 F20: the screen's restore and the boot restore, only when DONE); the restore at boot is tried again at the next boot when it did not finish",
      "static void keepKey(" in sess and "AdbKeys.delete(c);" in sess and "restoreFactory()" in recv and "restoreFactory()" not in home_recv and "the next boot tries again" in recv
      and "SetupSession.dropKey(app)" in recv and "Status.DONE) { new FileStore(app).put(BootGuard.FILE" in recv
      and "if (r.status == SetupEngine.Status.DONE) SetupSession.dropKey(this);" in (SETUP / "FactoryActivity.java").read_text(encoding="utf-8"))
check("the boot counter: a boot counts only when our home did not come up in it and our process crashed in it (ApplicationExitInfo; older Android: no home is enough); two in a row restore",
      "SetupHook.homeUp(this)" in mainsrc and "getHistoricalProcessExitReasons" in home_recv and "REASON_CRASH" in home_recv and "SetupBootReceiver.crashesSince(app, prev.bootAt)" in recv and "), now, HomeState.boot(app));" in recv)
body = lambda s, sig: s[s.index(sig):].split("\n    }\n")[0]
check("R-735: that our home came back to the front does not say that it works: only homeLived writes the two files (it drew and lived a minute), on a thread of its own, and it never throws",
      "BootGuard" not in body(hook, "private static void homeUpNow(") and hook.count("BootGuard.homeUp(") == 1 and "BootGuard.homeUp(s, boot)" in body(hook, "private static void lived(")
      and '"home-lived").start();' in body(hook, "public static void homeLived(Context c)") and "catch (RuntimeException ignored)" in body(hook, "public static void homeLived(Context c)")
      and "lived(store, HOME_GUARD, boot);" in body(hook, "private static void livedNow(") and "if (factoryOff(app)) lived(store, BootGuard.FILE, boot);" in body(hook, "private static void livedNow("))
check("R-735: ... and on an Android that can not say a home died, a home that somebody left while it worked counts as one that lived", "SDK_INT < 30) livedNow(app);" in body(hook, "public static void homeLeft("))
run = recv[recv.index("public void run(Runnable end)"):recv.index("private static boolean factoryGuard(")]
check("R-735: the count and the restore run in the rescue's process, one after the other with its own give-back and never beside it; both writers of the file hold one lock",
      run.index("factoryGuard(app);") < run.index("SetupRecovery.attempt(") < run.index("factoryRestore(app, until);") < run.index("Rescue.on(app, due, false, end);")
      and "if (restore && due != HomeBook.Due.RESCUE && due != HomeBook.Due.LATER) factoryRestore(" in run and "new Thread(" not in recv
      and "store.lock(BootGuard.LOCK, BootGuard.LOCK_MS)" in recv and "store.lock(BootGuard.LOCK, BootGuard.LOCK_MS)" in hook and "BootGuard.FILE" not in home_recv
      and re.search(r'\.setup\.RescueBootReceiver"[^>]*android:process=":rescue"', man) is not None)
check("R-751: a repair is compared only with a start whose clock was set (a TV that wakes in 1970)", "r.repairedAt > since && since > HomeRest.CLOCK_SET" in (SETUP / "HomeState.java").read_text(encoding="utf-8"))
check("R-735: the TV's adb may come later than the broadcast: asked again while the broadcast has time", "SystemClock.elapsedRealtime() + ADB_AGAIN_MS >= until) return;" in recv and "SystemClock.sleep(ADB_AGAIN_MS);" in recv and "+ Rescue.ADB_MS;" in recv)
if not shutil.which("javac"):
    print("SKIP factory logic: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [HOME / "phone/UpdateRules.java", HOME / "SuggestedApps.java", HOME / "ExtrasWords.java", HOME / "RoleBootRule.java", HOME / "StockHome.java"]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java"), str(ROOT / "tests/FactoryRun.java"), str(ROOT / "tests/BootGuardRun.java")], capture_output=True, text=True)
    check("the engine, the fake TV and the runners compile", r.returncode == 0, r.stderr[-800:])
    if r.returncode:
        sys.exit(1)
    fr = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.setup.FactoryRun"], capture_output=True, text=True)
    out = {l.split(" ", 1)[0]: l.split(" ", 1)[1] for l in fr.stdout.splitlines() if " " in l}
    check("F1 a healthy TV: it may go on, the plan is the stock home first then the safe list (installed, not off already), nothing changed, the safety switch tried and let go",
          out.get("F1", "").startswith("true first=com.google.android.apps.tv.launcherx plan=true changed=0 armed=1 disarmed=1"), out.get("F1"))
    check("F2 the setup wizard owns the Wi-Fi: refused with the reason, nothing changed", out.get("F2") == "true changed=0", out.get("F2"))
    check("F3 the safety switch cannot be set: refused with the reason, nothing changed", out.get("F3") == "true changed=0", out.get("F3"))
    check("F4 the step: done, the stock home is off and in the ledger (written first), so is the safe list; no protected feature is touched; nothing is uninstalled; the mark says on",
          out.get("F4") == "DONE stockOff=true ledgerHasStock=true ledgerHasSafe=true keepTouched=false uninstall=0 mark=true isOff=true", out.get("F4"))
    check("F5 the one-press restore: the TV is as it was, Home is the stock one, the ledger is empty, the mark says off, and the only things enabled are the ledger, the stock home, the wizard and the home's helpers",
          out.get("F5") == "DONE same=true home=true ledgerEmpty=true enabledAllLedger=true extraEnabled=[] mark=true isOff=false", out.get("F5"))
    check("F6 the restore is not the full undo: nothing uninstalled, no setting or appop touched", out.get("F6") == "uninstall=0 settingsPut=0 appops=0", out.get("F6"))
    check("F7 a package the TV will not turn on stays in the ledger and the mark stays «on» for the next try", out.get("F7") == "FAILED ledger=true mark=true", out.get("F7"))
    check("the runner ended well", fr.returncode == 0, fr.stderr[-400:])
    br = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.BootGuardRun"], capture_output=True, text=True)
    b = {l.split(" ", 1)[0]: l.split(" ", 1)[1] for l in br.stdout.splitlines() if " " in l}
    check("boot counter: the first boot after switching on counts nothing; a boot with no home and a crash counts, the second one restores", b.get("b1") == "0 false false" and b.get("b2") == "1 false" and b.get("b3") == "2 true", (b.get("b1"), b.get("b2"), b.get("b3")))
    check("boot counter: a home that came up resets the count; a boot with no home and no crash (the TV started in an HDMI input) does not count; an Android that cannot say crashes counts a boot with no home",
          b.get("reset") == "0 false" and b.get("hdmi") == "0 false" and b.get("unknown") == "2 true", (b.get("reset"), b.get("hdmi"), b.get("unknown")))
    check("R-751 boot counter: Android 8 to 10: a start whose home showed its picture and was not found broken is no failed one (the plug was pulled); the others count as before", b.get("drew") == "0 -1 -1 -1 -1 2 0 0 8 9", b.get("drew"))
    check("R-735 boot counter: a second broadcast of the same start counts and restores nothing more", b.get("twice") == "2 true 2 false 8", b.get("twice"))
    check("R-735 boot counter: our home that lived before a late broadcast keeps its good start", b.get("early") == "0 true false 0 false", b.get("early"))
    check("R-735 boot counter: a home that comes up and dies in every start: the TV's own interface comes back at the second", b.get("dies") == "false false true true", b.get("dies"))
    check("R-735 boot counter file: the start's number is kept; a file of an older version has none and counts on", b.get("number") == "9 1 -1 1", b.get("number"))
    check("boot counter file: round trip; a damaged or missing file is clean (no false alarm)", b.get("file") == "1 false 123" and b.get("damaged") == "0 true" and b.get("none") == "true", (b.get("file"), b.get("damaged"), b.get("none")))
sys.exit(1 if failed else 0)
