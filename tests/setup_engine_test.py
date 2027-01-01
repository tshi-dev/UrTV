"""«إعداد تلفزيوني» (android/launcher/.../setup/SetupEngine.java): the TV sets itself up over its own local ADB. The engine runs on a plain JVM against a
fake TV, and its choices are compared with the shell scripts' own (the same lists, the same ledger, the same journal fields). No Android, no TV needed.

    python3 tests/setup_engine_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
import os; os.environ['URTV_TV_TESTED'] = '1'   # T3: the fake TV counts as a tested firmware (optimize/lists/tested-tvs.txt); elsewhere disable.sh turns nothing off

ROOT = Path(__file__).resolve().parent.parent
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

# the generated lists are the very lists of optimize/
gen = subprocess.run([sys.executable, str(ROOT / "optimize/gen_setup_lists.py"), "--check"], capture_output=True, text=True)
check("SetupLists.java is what optimize/lists say (python3 optimize/gen_setup_lists.py rewrites it)", gen.returncode == 0, gen.stdout + gen.stderr)

if not shutil.which("javac"):
    print("SKIP setup engine: no javac on this machine")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    # (the Android-facing classes of the folder are compiled by tests/android_compile.sh; here only the pure ones)
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [SETUP.parent / "phone/UpdateRules.java", SETUP.parent / "SuggestedApps.java", SETUP.parent / "ExtrasWords.java", SETUP.parent / "RoleBootRule.java", SETUP.parent / "StockHome.java"]   # (read only: its rule for updates)
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java")], capture_output=True, text=True)
    check("the pure classes compile", r.returncode == 0, r.stderr)
    if r.returncode:
        sys.exit(1)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.SetupEngineRun"], capture_output=True, text=True, timeout=300, encoding="utf-8").stdout.splitlines()
    got = {l.split()[0]: l for l in out}

safe = [l.split()[0] for l in (ROOT / "optimize/lists/tcl-safe.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.lstrip().startswith("#")]
keep = [l.split()[0] for l in (ROOT / "optimize/lists/keep.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.lstrip().startswith("#")]
check("A: the whole run on a healthy TV: checks, grants, the safe list, the screensaver and the home switch are all done",
      got.get("A_steps") == "A_steps DONE DONE DONE DONE DONE", got.get("A_steps"))
ledger = (got.get("A_ledger") or "").split(" ", 1)[-1].split(",")
check("A: the ledger holds the safe list minus what the TV had off before (com.tcl.bi), once each", sorted(ledger) == sorted(p for p in safe if p != "com.tcl.bi"), ledger)
check("A: the journal has the fields of optimize/home-journal.sh and says done", all(f'"{k}"' in (got.get("A_journal") or "") for k in ("nonce", "state", "stock", "role_holder_before", "wizard_before", "stock_before", "safety_switch", "written"))
      and '"state": "done"' in got.get("A_journal", "") and '"role_holder_before": "com.google.android.apps.tv.launcherx"' in got.get("A_journal", ""), got.get("A_journal"))
check("A: ours is home, the safety switch was armed once and disarmed, the stock home's helpers are off", got.get("A_home") == "A_home sa.urtv.home sa.urtv.home/.MainActivity armed=1 disarmed=1 helpersOff=true", got.get("A_home"))
check("A: ours is the screensaver", got.get("A_screensaver") == "A_screensaver sa.urtv.screensaver/.ScreenDream", got.get("A_screensaver"))
check("A: the undo gives back the stock home, the role, the screensaver the TV had and empties the ledger",
      got.get("A_undo") == "A_undo DONE com.google.android.apps.tv.launcherx com.google.android.apps.tv.launcherx/.home.HomeActivity com.google.android.apps.tv.dreamx/.service.Dream ledger=[]", got.get("A_undo"))
check("A: after the undo the TV is as it was (only what was already off stays off), and the journal says restored", got.get("A_same") == "A_same true [com.tcl.bi]" and got.get("A_journal_state") == "A_journal_state restored", (got.get("A_same"), got.get("A_journal_state")))
check("A: a second run changes nothing more (the ledger is the same, Home is already ours)", (got.get("A2") or "").startswith("A2 true DONE true"), got.get("A2"))
check("B: the TV does not end its list of disabled packages: nothing turned off, nothing remembered", got.get("B") == "B FAILED disables=0 ledger=null", got.get("B"))
check("Kacct (R-450): the partner setup, the TCL account and a sync adapter an earlier setup turned off are turned back on, leave the ledger and are not turned off again",
      got.get("Kacct") == "Kacct DONE off=falsefalsefalse ledger=false disables=0", got.get("Kacct"))
check("Kheal (R-362): a TV an earlier setup turned com.tcl.partnercustomizer off on gets it back on, out of the ledger, and a package the maker had off stays off",
      got.get("Kheal") == "Kheal DONE partnerOff=false makerOff=true ledgerHas=false healed=[com.tcl.partnercustomizer]", got.get("Kheal"))
check("C: a TV that answers nothing: no step counts as done, and not one change is sent, no file written, no safety switch armed",
      got.get("C") == "C FAILED FAILED FAILED FAILED FAILED changes=0 files=[] armed=0", got.get("C"))
check("D: Home does not open ours: the stock home and the role are back, the setup app is not left off, the switch is disarmed, the journal says restored",
      got.get("D") == "D FAILED com.google.android.apps.tv.launcherx stockOff=false wizOff=false armed=1 disarmed=1 state=restored", got.get("D"))
check("E: a TV that answers «illegal» to disabling its own home: skipped, put back as it was", got.get("E") == "E SKIPPED com.google.android.apps.tv.launcherx stockOff=false state=restored disarmed=1", got.get("E"))
check("R-1000: an EMPTY list of services (Android 8 and 9, after an app with such a service was removed) is «none»: the add-on is turned on, so the setup finishes after a removal", got.get("E8") == "E8 DONE true 1", got.get("E8"))
check("R-1000: ... a list that is empty for a moment only is asked again: the undo takes ours out and the person's other service stays", got.get("E8o") == "E8o com.example.keys/.Svc", got.get("E8o"))
check("R-1021: a key mapper and a reader are on already: ours goes beside them, both stay", got.get("E8k") == "E8k DONE true", got.get("E8k"))
check("R-1497: the add-on is waited for before it is turned off and on again: a loaded TV binds it after more than 2.5 s", got.get("B11") == "B11 DONE", got.get("B11"))
check("R-1937: TCL's three auto-start ops are allowed for the add-on, before its service is turned on (a TCL of Android 11 refused to bind it)", got.get("B11ops") == "B11ops true allow allow allow", got.get("B11ops"))
check("R-1497: Android 11 holds ours back 5 s after the Home key: one press, looked at again; a newer Android is judged as before", got.get("H11") == "H11 true presses=1 newer=false presses=3", got.get("H11"))
check("R-1000: ... a TV that says nothing at all: refused as before, not one setting written", got.get("E8m") == "E8m FAILED com.example.keys/.Svc puts=0", got.get("E8m"))
check("F58 (R-1002): WebView 58, what the first Android 8 brings, takes our screensaver", got.get("F58") == "F58 DONE", got.get("F58"))
check("F: WebView too old, unknown, or no screensaver installed: skipped, not one setting written", got.get("F") == "F SKIPPED SKIPPED SKIPPED puts=0", got.get("F"))
check("G6: a TCL whose wizard has the cast provider too (tester 4.2) is not a Google cast device: the wizard off as before; the rule: Google, or a Google codename, and the provider",
      got.get("G6") == "G6 wizardDisabled=1 rule=truefalsetruefalse", got.get("G6"))
check("G3-G5: a Chromecast (castinfo.CastInfoProvider in the wizard) keeps its wizard on even when the Wi-Fi is not its own, unless cast.txt says off; and no Wi-Fi question there",
      got.get("G3") == "G3 DONE wizardDisabled=0" and got.get("G4") == "G4 wizardDisabled=1" and got.get("G5") == "G5 asks=false", (got.get("G3"), got.get("G4"), got.get("G5")))
check("A3 (4.3): the wizard owns 3 of 4 saved networks: the ask says the count and «forget ALL saved networks», and wifi-ask.txt keeps the count",
      got.get("A3wifi") == "A3wifi asked=true file=owned=3/4 said=true one=true oneOfTwo=true count=[1, 2]", got.get("A3wifi"))
check("A3 (4.3): a CVTE TV (its own com.cvte.tv.launcher answers Home, FallbackHomes left out): the switch is made with it as the stock home; the undo gives it back; two homes or one not installed: none taken",
      got.get("A3cvte") == "A3cvte DONE stock=com.cvte.tv.launcher/.home.HomeActivity sa.urtv.home stockOff=true undo=DONE back=com.cvte.tv.launcher stockOff=false two=null notInstalled=null", got.get("A3cvte"))
check("G: the setup wizard owns the Wi-Fi: left on; another owner: turned off", got.get("G") == "G DONE wizardDisabled=0" and got.get("G2") == "G2 wizardDisabled=1", (got.get("G"), got.get("G2")))
check("H: a switch cut off (journal «switching», Home not ours) is undone; nothing to do when there is no cut-off switch", got.get("H") == "H DONE restored com.google.android.apps.tv.launcherx" and got.get("H2") == "H2 true", (got.get("H"), got.get("H2")))
check("L: no alarm could be set: the home switch does not start (journal «aborted»), not one change on the TV, no deadline left behind", got.get("L") == "L FAILED state=aborted changes=0 deadline=[]", got.get("L"))
check("M: the TV rejects the role or the home activity: the stock home is never disabled, it is put back and CHECKED, then «restored»",
      got.get("M") == "M FAILED stockDisabled=0 com.google.android.apps.tv.launcherx state=restored disarmed=1" and got.get("M2") == "M2 FAILED stockDisabled=0 com.google.android.apps.tv.launcherx", (got.get("M"), got.get("M2")))
check("N: the stock home cannot be confirmed back (stuck on the wizard's recovery screen): NOT «restored», the safety switch stays armed, the deadline stays on disk; a later recovery finishes it",
      got.get("N") == "N FAILED state=switching disarmed=0 deadlineSet=true" and got.get("N2") == "N2 DONE state=restored disarmed=1 deadline=0 com.google.android.apps.tv.launcherx", (got.get("N"), got.get("N2")))
check("O: a journal value is never pasted into a shell command as it is (a holder that is not a package name is replaced by the stock home); a component with $Inner is single-quoted",
      got.get("O") == "O holderOk=true com.google.android.apps.tv.launcherx" and got.get("O2") == "O2 quoted=true", (got.get("O"), got.get("O2")))
check("Q: the permissions are read back (a refused appop is FAILED, said); the exact-alarm mode is given back as it was, and untouched when it was already allowed",
      got.get("Q") == "Q FAILED alreadyAllow=allow/0 ignore->allow->ignore", got.get("Q"))
check("O3: where the TV opens its own home while the role is still ours, the give-back takes the role from us too (R-611)", got.get("O3") == "O3 opens=com.google.android.apps.tv.launcherx/.home.HomeActivity DONE role=com.google.android.apps.tv.launcherx", got.get("O3"))
check("O3b: ... on Android 10 to 13 too, whose «cmd role» cannot say who holds it", got.get("O3b") == "O3b DONE role=com.google.android.apps.tv.launcherx", got.get("O3b"))
check("O6: Google's home is there but off, and the maker's home answers Home: that is the TV's own (R-615); with Google's on, a home the person installed is not", got.get("O6") == "O6 com.maker.desk/.home.HomeActivity personsOwn=com.google.android.apps.tv.launcherx/.home.HomeActivity", got.get("O6"))
check("O7: ours chosen by hand on such a TV: the maker's home comes back; the Google home and the wizard its maker turned off stay off (R-620)", got.get("O7") == "O7 DONE role=com.maker.desk googleOff=true wizardOff=true", got.get("O7"))
check("O7b: Google TV's home off by the maker and Android TV's in use: the one in use, before and while ours is Home; one OUR list turned off is still the TV's own",
      got.get("O7b") == "O7b com.google.android.tvlauncher/.home.HomeActivity com.google.android.tvlauncher/.home.HomeActivity byUs=com.google.android.apps.tv.launcherx/.home.HomeActivity", got.get("O7b"))
check("O7c (R-1035): Google TV's home turned off by an old setup from a computer, nothing written down here, and only first-run helpers answer Home: the rescue turns Google's on and gives it Home",
      got.get("O7c") == "O7c com.google.android.apps.tv.launcherx/.home.HomeActivity DONE home=com.google.android.apps.tv.launcherx/.home.HomeActivity off=false", got.get("O7c"))
check("O8: «تراجع» with a HOME role that does not leave us is not called done; a role nobody holds is not read as the next one's (R-620)", got.get("O8") == "O8 FAILED role=sa.urtv.home noHolder=[]", got.get("O8"))
check("O9: a TV whose maker turned Google's home off, set up by 4.3.8 (its journal says Google's): the rescue, a cut switch, «تراجع» and «رجّع واجهة المصنع» give the maker's home back and Google's stays off (R-622)",
      got.get("O9") == "O9 " + " ".join(f"{w}=DONE,com.maker.desk,true" for w in ("rescue", "cut", "undo", "factory", "holder")), got.get("O9"))
check("O9b: ... but one our own list turned off, or one that is on now, is the TV's own", got.get("O9b") == "O9b true true", got.get("O9b"))
check("O8c: an undo with no record of ours, while an app of our list is off (set up from a computer), says so and never «as it was»; with a backup, a ledger or nothing off, as before (#89)",
      got.get("O8c") == "O8c nothing=DONE,true,false,true backup=DONE,false,true,true ledger=DONE,false,true,false allOn=DONE,false,true,false", got.get("O8c"))
check("O10: the home of before was taken off the TV since: «تراجع» gives the TV's own back (R-623)", got.get("O10") == "O10 DONE role=com.google.android.apps.tv.launcherx", got.get("O10"))
check("O11: another home opens while the role is still ours: the role leaves us whichever it is, else the debt never closes (R-623)", got.get("O11") == "O11 DONE role=com.persons.home", got.get("O11"))
check("O12: a failed give-back says it is tried again by itself only where it is (R-624)", got.get("O12") == "O12 done=FAILED,false done=FAILED,false owed=FAILED,true owed=FAILED,true gaveUp=FAILED,false gaveUp=FAILED,false", got.get("O12"))
check("O4: a HOME role that does not leave us is not called given back: tried again (R-614)", got.get("O4") == "O4 opens=com.google.android.apps.tv.launcherx/.home.HomeActivity FAILED role=sa.urtv.home", got.get("O4"))
check("O5: the TV's own home does not come up: the apps we turned off come on all the same (R-614)", got.get("O5") == "O5 FAILED off=false role=sa.urtv.home", got.get("O5"))
check("Q2: Android 11 ends an app when its install permission changes: the setup and the undo leave it alone there; a run that goes on after a restart asks the TV its version (R-608)",
      got.get("Q2") == "Q2 29=1,1,0 30=0,0,0 31=1,1,1", got.get("Q2"))
check("R: Android 12+ without the exact-alarm permission: the screen says the safety switch can be late", got.get("R") == "R late=true", got.get("R"))
check("S: the safety switch retries with a growing wait, 30 s doubling, ten minutes at most", got.get("S") == "S 30 60 240 600 600", got.get("S"))
check("T: putStockBack checks Home once before its first wait: a quick TV waits for nothing but the one look that its home stands (R-1461, 4 seconds)", got.get("T") == "T sleeps: 4000", got.get("T"))
check("H3: the journal says switching but ours is Home: confirmed done, the alarm cancelled", got.get("H3") == "H3 DONE done disarmed=2", got.get("H3"))
restored = " رجّعنا الشاشة السابقة وتأكدنا أن تلفزيونك مو الشاشة الرئيسية. افتح تلفزيونك من صف التطبيقات."
verify = "الشاشة الرئيسية ما فتحت تلفزيونك."
translations = (ROOT / "i18n/en/setup.tsv").read_text(encoding="utf-8")
for key, expected in {
    "RoleNotice": "ما قبل التلفزيون تعيين تلفزيونك شاشة رئيسية." + restored,
    "RollbackNotice": verify + restored,
    "SkipNotice": "هذا الجهاز لا يسمح بإيقاف شاشته الرئيسية الأصلية." + restored,
    "UnknownNotice": verify + " ما تأكدنا أي شاشة تفتح الآن، ومفتاح الأمان بيحاول يرجّع السابقة. انتظر 5 دقائق ثم اضغط زر الرئيسية في الريموت.",
    "MissingNotice": "ما عرفنا أي تطبيق هو الشاشة الرئيسية الآن، فما بدّلناها. اضغط زر الرئيسية في الريموت للتأكد.",
    "OwnedNotice": verify + " تركنا وسيط الإعداد شغّالاً عشان ما تضيع شبكة الواي فاي المحفوظة باسمه." + restored,
    "RetryNotice": verify + restored,
    "SuccessNotice": "[]",
}.items():
    check("done screen: " + key, got.get(key) == key + " " + expected, got.get(key))
    if expected != "[]":
        check("English: " + key, all(part + "\t" in translations for part in re.split(r"(?<=\.) ", expected)))

check("I: the app that answers Home is the «before» only when it is the stock home; nothing readable at all stops before any change", got.get("I") == "I com.google.android.apps.tv.launcherx FAILED changes=0 files=[]", got.get("I"))
check("J: the safe list holds nothing from keep.txt or core.txt", got.get("J") == f"J 0 {len(safe)} {len(safe)}" and not set(safe) & set(keep), got.get("J"))
check("K: lists need their end marker; WebView and ledger parsing", got.get("K") == "K true 1 true 120 -1 [a.b, e.f]", got.get("K"))

# the shell's own answer on the same TV: optimize/disable.sh with the same installed and already-off sets writes the same ledger
with tempfile.TemporaryDirectory() as d:
    d = Path(d); tr = d / "tree"; (tr / "optimize").mkdir(parents=True)
    shutil.copytree(ROOT / "optimize/lists", tr / "optimize/lists")
    for f in ("disable.sh", "offlist.py", "settle.sh"):
        shutil.copy(ROOT / "optimize" / f, tr / "optimize")
    installed = safe + ["com.google.android.apps.tv.launcherx", "com.android.vending", "com.tcl.airplay2", "sa.urtv.home", "sa.urtv.screensaver", "com.google.android.tungsten.setupwraith",
                        "com.google.android.leanbacklauncher.recommendations", "com.tcl.tv.tclhome_passive"]
    (d / "state").write_text("\n".join(["-com.tcl.bi"] + [p for p in installed if p != "com.tcl.bi"]) + "\n")
    (d / "py").write_text('''#!/usr/bin/env python3
import os, sys
a = sys.argv[3:]
st = open(os.environ["STATE"]).read().split()
if a[0] == "--batch":
    for l in sys.stdin:
        w = l.split()
        if w[:3] == ["pm", "disable-user", "--user"] and w[4] in [s.lstrip("-") for s in st]:
            st = [("-" + s.lstrip("-")) if s.lstrip("-") == w[4] else s for s in st]
    open(os.environ["STATE"], "w").write("\\n".join(st) + "\\n")
elif "android.settings.SETTINGS" in a[0]:   # disable.sh's handler guard (4.4): the stock Settings answers, nothing in the safe list does
    print("== settings\\n    com.android.tv.settings/.MainSettings\\n== tv\\nEND_OF_LIST")
elif "dumpsys package" in a[0]:   # disable.sh's input guard: no input driver here
    print("END_OF_LIST")
elif a[0].startswith("pm list packages -d"):
    print("".join("package:%s\\n" % s[1:] for s in st if s.startswith("-")) + "END_OF_LIST")
elif a[0].startswith("pm list packages"):
    print("package:android\\n" + "".join("package:%s\\n" % s.lstrip("-") for s in st) + "END_OF_LIST")
''')
    (d / "py").chmod(0o755)
    import os
    env = dict(os.environ, STATE=str(d / "state"), PY=str(d / "py"), URTV_RUN_DIR=str(tr / "optimize/run"), URTV_HOME=str(d / "home"), PACKAGE_SETTLE_S="0")
    # the shell would run offlist.py with PY; give it a real python
    (d / "pyreal").write_text('#!/bin/bash\nif [ "$2" = optimize/tv.py ]; then exec "' + str(d / "py") + '" "$@"; else exec python3 "$@"; fi\n'); (d / "pyreal").chmod(0o755)
    env["PY"] = str(d / "pyreal")
    r = subprocess.run(["bash", str(tr / "optimize/disable.sh"), "optimize/lists/tcl-safe.txt"], env=env, capture_output=True, text=True, cwd=tr)
    shell_ledger = sorted((tr / "optimize/run/disabled-by-us.txt").read_text().split()) if (tr / "optimize/run/disabled-by-us.txt").exists() else None
    check("PARITY: optimize/disable.sh on the same TV writes the very ledger the app writes", r.returncode == 0 and shell_ledger == sorted(ledger), (r.returncode, r.stderr[-300:], shell_ledger, sorted(ledger)))

# the home journal's field names: the app writes the ones optimize/home-journal.sh reads
hj = (ROOT / "optimize/home-journal.sh").read_text(encoding="utf-8")
sh_fields = re.findall(r'"([a-z_]+)": "', hj[hj.index("jwrite()"):hj.index("jstate()")])
src_ = (SETUP / "SetupEngine.java").read_text(encoding="utf-8")
app_fields = re.findall(r'\\"([a-z_]+)\\": \\"', src_[src_.index("private void journalWrite"):src_.index("void journalStep")])
check("PARITY: the journal fields of the app are the shell's, in the same order, «step» last (home-journal.sh's jstep)",
      app_fields == sh_fields == ["nonce", "state", "stock", "role_holder_before", "wizard_before", "stock_before", "safety_switch", "written", "step"], (app_fields, sh_fields))
jstep = src_[src_.index("void journalStep"):src_.index("void journalStep") + 600]
check("PARITY: the app writes the step the way jstep does (the line «step», before the step acts)", '"(?m)^  \\"step\\": \\"[^\\"]*\\""' in jstep, jstep)
engine_src = (SETUP / "SetupEngine.java").read_text(encoding="utf-8")
adb_src = (SETUP / "AdbClient.java").read_text(encoding="utf-8")
act_src = (SETUP / "SetupActivity.java").read_text(encoding="utf-8")
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
check("the ADB client and the engine are package-private (nothing outside the setup package can run a command)", "\nfinal class AdbClient" in adb_src and "\nfinal class SetupEngine" in engine_src and "public final class AdbClient" not in adb_src, "")
check("the ADB client says the truth about port 5555 (adbd listens on the LAN; a device there can raise the prompt, not get in)", "listens on TCP 5555 on the whole LAN" in adb_src and "cannot get in unless the person accepts" in adb_src, "")
check("the safety switch survives a restart: a BOOT_COMPLETED receiver (system only) re-arms it from the saved deadline and tries at once; the setup screen does the same at its start",
      ".setup.SetupBootReceiver" in manifest and "BOOT_COMPLETED" in manifest[manifest.index(".setup.SetupBootReceiver"):][:500] and "SetupRecovery.rearmFromDisk" in act_src and "SetupRecovery.attempt" in act_src, "")
btn = act_src[act_src.index("private TextView button("):]
btn = btn[:btn.index("\n    }\n")]
check("the buttons ask for the family PIN when one is set, and ignore touches through another window (every button is made by button(), which sets it)",
      "SetupGate.guard" in act_src and "setFilterTouchesWhenObscured(true)" in btn and act_src.count("setFocusable(true)") == 1 and "setFocusable(true)" in btn, "")
runner_src = (SETUP / "SetupRunner.java").read_text(encoding="utf-8")
host_src = (SETUP / "SetupHost.java").read_text(encoding="utf-8")
all_setup = {p.name: p.read_text(encoding="utf-8") for p in SETUP.glob("*.java")}
sess_src = all_setup["SetupSession.java"]
keep_body = sess_src[sess_src.index("static void keepKey("):sess_src.index("static void dropKey(")]
check("4.4 (step 86 B, F20): the ADB key is kept between the steps of a run and after a normal done (every run made a new key and the TV's list filled): the host's finished() only says so, nothing in keepKey or finished() deletes",
      "SetupSession.keepKey(app)" in host_src and "AdbKeys.delete" not in keep_body and "dropKey" not in host_src[host_src.index("void finished()"):host_src.index("void undone()")]
      and "deleteKeyIfFinished" not in "".join(all_setup.values()), "")
check("4.4 (F20, the owner's decision): the key is DELETED at «تراجع» (the runner tells the host once the undo step is done) and when the factory interface is given back, only through SetupSession.dropKey, which keeps it while a home switch or a run still waits for it",
      "static synchronized void delete(Context c)" in all_setup["AdbKeys.java"]
      and [n for n, t in all_setup.items() if "AdbKeys.delete(" in t] == ["SetupSession.java"]
      and sorted(n for n, t in all_setup.items() if "SetupSession.dropKey(" in t and n != "SetupSession.java") == ["FactoryActivity.java", "RescueBootReceiver.java", "SetupHost.java"]   # R-735: the restore after bad boots moved to the rescue's process
      and "if (r.status == SetupEngine.Status.DONE) {" in all_setup["RescueBootReceiver.java"].split("SetupSession.dropKey(")[0].splitlines()[-1]
      and "SetupRecovery.pending(c) || SetupRunner.awaiting(new FileStore(c))" in sess_src
      and "undone = k == Kind.UNDO && complete" in runner_src and "host.undone()" in runner_src and "default void undone()" in runner_src, "")
main_src = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MainActivity.java").read_text(encoding="utf-8")
hook_src = (SETUP / "SetupHook.java").read_text(encoding="utf-8")
check("the home screen re-arms a cut-off switch at its start with ONE call that never throws (a Force-stop, then Home)", main_src.count("SetupHook.atHomeStart(this)") == 1 and "catch (RuntimeException ignored)" in hook_src and "rearmFromDisk" in hook_src and "SetupRecovery.attempt" in hook_src, "")
fin = runner_src[runner_src.index("private void run(Kind k"):runner_src.index("private End runSteps")]
check("after EVERY end of a run the host is told (4.4: it keeps the one key and says so): host.finished() after the try, outside every catch",
      "host.finished()" in fin and fin.index("host.finished()") > fin.rindex("catch (RuntimeException ex)") and "if (finished)" not in fin
      and "adb key: kept between the steps" in (SETUP / "SetupSession.java").read_text(encoding="utf-8"), "")
check("after the automatic attempts run out the person is told at every start (the home and the setup screen)", "GAVE_UP_NOTICE" in hook_src and "GAVE_UP_NOTICE" in act_src, "")
check("the setup screen is not in the home screen's own app grid (Dock.catalogue skips this package)", "p.equals(c.getPackageName())" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/Dock.java").read_text(encoding="utf-8"), "")
check("the engine runs only fixed commands: none is built from text the TV sent, except package names that matched [A-Za-z0-9_.]+",
      "PKG.matcher" in engine_src and "COMPONENT.matcher" in engine_src, "")
check("the engine's lines name no network, serial or address (it never prints what dumpsys wifi or getprop said)", not re.search(r'out\.line\([^;]*(wifi|ssid|serial)', engine_src, re.I), "")
# ---- 4.3.2: the home switch keeps the stock home, the wizard and the helpers ON (no TV can fail to start because of it), and a TV switched the old way gets them back once
check("S1: the switch makes ours the HOME role and turns NOTHING off (no stock home, no wizard even where it owns the Wi-Fi, no helpers), no Wi-Fi question, the journal says done, the safety switch armed and disarmed",
      (got.get("S1") or "").startswith("S1 DONE asked=false role=sa.urtv.home home=sa.urtv.home/.MainActivity stockOff=false wizardOff=false helperOff=false disables=0 journal=done armed=1 disarmed=1"), got.get("S1"))
check("S1: «تراجع» gives the stock home its role and Home back", got.get("S1_undo") == "S1_undo DONE role=com.google.android.apps.tv.launcherx home=com.google.android.apps.tv.launcherx/.home.HomeActivity", got.get("S1_undo"))
check("S2: a TV switched the old way: the stock home, the wizard and the helper are turned on again by the journal (what the TV had off itself, com.tcl.bi, stays off), ours stays Home, the notice is the one line, the mark is written",
      "status=DONE notice=true off=[com.tcl.bi] role=sa.urtv.home home=sa.urtv.home/.MainActivity mark=true" in (got.get("S2") or ""), got.get("S2"))
check("S2: only once: a second start turns nothing on and says nothing", got.get("S2_twice") == "S2_twice true extra_enables=0", got.get("S2_twice"))
check("HF0 (4.4): the Home key still opens the stock home after the role is ours (Google TV): the switch waits for the add-on's watch, not counted yet, the stock home NOT given the role back yet",
      (got.get("HF0") or "").startswith("HF0 FAILED pending=true role=sa.urtv.home fails_after_first=null"), got.get("HF0"))
check("HF (4.4, step 88 T1): the home switch failed twice on this TV: the third run STILL tries (never skipped for old failures: on Google TV the add-on is the way), the count stays for the start screen's guide",
      got.get("HF") == "HF FAILED FAILED FAILED count=2 third_line=false third_asked=1", got.get("HF"))
eng_src = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/SetupEngine.java").read_text(encoding="utf-8")
hook_src2 = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/SetupHook.java").read_text(encoding="utf-8")
check("4.4 (step 88): the home step never skips for HomeFails; the count is cleared by «تراجع» and once after an update (another versionCode)",
      "HomeFails.givenUp" not in eng_src and "clearFile(HomeFails.FILE);" in eng_src[eng_src.index("Result undo()"):]
      and "clearOldFails(app);" in hook_src2 and "sa.urtv.home.BuildConfig.VERSION_CODE" in hook_src2)
check("HF2 (4.4): a switch that worked starts the count again; two is the limit; nothing tried writes nothing", got.get("HF2") == "HF2 DONE count=0 true false false true", got.get("HF2"))
act = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/SetupActivity.java").read_text(encoding="utf-8")
check("4.4: the setup screen shows the computer's way with a QR to docs/SETUP-PROMPT.md once the switch failed twice (start and done screens)",
      act.count("computerHelp();") == 2 and "qrBeside(words, HomeFails.GUIDE_URL, sa.urtv.home.Compact.QR_DP)" in act and "if (!HomeFails.givenUp(new FileStore(this).get(HomeFails.FILE))) return false;" in act
      and 'GUIDE_URL = "https://github.com/tshi-dev/UrTV/blob/master/docs/SETUP-PROMPT.md"' in (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/HomeFails.java").read_text(encoding="utf-8"))
check("S7 (4.3.3, A17): the wizard owns the saved Wi-Fi: the start screen does not ask about it, «تخلّص من واجهة المصنع» is offered and never names the wizard",
      got.get("S7") == "S7 owns=false refusal=none wizardInPlan=false wizardOff=false", got.get("S7"))
check("S3: «تخلّص من واجهة المصنع» is on (the person's choice): the migration turns nothing on", got.get("S3_factory") == "S3_factory true enables=0 stockOff=true", got.get("S3_factory"))
check("S4: what the TV had off before UrTV (the journal says «disabled») is never turned on", got.get("S4_off_before_us") == "S4_off_before_us true off=[com.google.android.apps.tv.launcherx, com.google.android.tungsten.setupwraith, com.tcl.bi] enables=0", got.get("S4_off_before_us"))
check("S5: a switch still «switching» is the recovery's, not the migration's", got.get("S5_switching") == "S5_switching true enables=0", got.get("S5_switching"))
check("S6: the pure rule: due only for a finished switch of ours that is not migrated, with no factory step on, and with something that was on before",
      got.get("S6") == "S6 true false false false false true", got.get("S6"))
src = (SETUP / "SetupEngine.java").read_text(encoding="utf-8")
hook = (SETUP / "SetupHook.java").read_text(encoding="utf-8")
check("the switch's code: KEEP_STOCK_ON leaves the wizard, the stock home and the helpers alone (no pm disable-user before it returns), and the factory step is the one that still disables the stock home",
      "if (KEEP_STOCK_ON) {   // ours holds Home" in src and src.index("if (KEEP_STOCK_ON) {   // ours holds Home") < src.index('if (wizardListed) sh.run("pm disable-user --user 0 " + WRAITH);') and "if (!KEEP_STOCK_ON) for (String h : SetupLists.HOME_HELPERS)" in src
      and "Result factoryOff() throws IOException" in src)
check("the migration runs at a start of the home when nothing is being recovered, behind the files' own check, on a background thread, and tells the person with a toast",
      "if (!SetupRecovery.pending(app)) { migrate(app); return; }" in hook and "StockMigration.due(" in hook and 'new Thread(' in hook and "Toast.makeText(app, StockMigration.NOTICE" in hook)
# R-560: a TV of optimize/lists/home-keep.txt keeps its own home; R-1034: the TCL Percee OTT box is tried like every other
check("PK (R-560): a TV of home-keep.txt is never switched: skipped with the one line, the stock home stays Home, no safety switch, nothing off",
      got.get("PK") == "PK SKIPPED true home=com.google.android.apps.tv.launcherx/.home.HomeActivity armed=0 off=false", got.get("PK"))
check("PB (R-560, 4.4): on such a TV where ours already holds Home and works, it stays so: Home is never handed to a home nobody has seen open",
      got.get("PB") == "PB DONE home=sa.urtv.home/.MainActivity", got.get("PB"))
check("PO (R-1034): the TCL Percee OTT box (tcl_eu, Android 8.0, OTT1) is switched like every other TV whose remote proved itself",
      (got.get("PO") or "").startswith("PO DONE home=sa.urtv.home/"), got.get("PO"))
check("PR (R-560): the rule matches the device, the SDK and the build id's start, all three; malformed entries and blanks never match; the shipped list has the Percee no more (R-1034)",
      got.get("PR") == "PR true false false false false false false false", got.get("PR"))
check("PC (T3): a CVTE board with ro.CVT_EN_COMMON_HOME_INTENT=1 and a set whose own home is on the list are never switched, not one change sent; the factory step refuses there too and its home stays on",
      got.get("PC") == "PC SKIPPED armed=0 SKIPPED factory=FAILED true off=false changes=0", got.get("PC"))
check("PV (T3): the key=value entries: maker, model start, two keys joined, a package on the TV, the board; an unknown key, an empty value and a silent TV never match",
      got.get("PV") == "PV false true true false true true true false", got.get("PV"))
check("NT (T3): on a firmware that is not on tested-tvs.txt outside the remote's trial the safe list and the factory step turn nothing off, and what an older setup turned off by mistake still comes back",
      got.get("NT") == "NT DONE disables=0 healed=true left=17 factory=FAILED false", got.get("NT"))

sys.exit(1 if failed else 0)
