#!/usr/bin/env python3
"""4.4 (R7, a user: «I deleted the app and the screen went black»): a TV whose stock home is off keeps a home when UrTV is removed. The rescue app
(«إنقاذ تلفزيونك») carries a HOME activity-alias that is OFF in its manifest; the setup arms it (read back) before the stock home goes and disarms it when the
stock home is back; the rescue's screen steps aside by itself when a stock home answers again. «عطّل واجهة المصنع» is offered only where the home switch
failed (HomeFails) and only with the rescue app installed. A TV switched the old way from the PC (no journal on the TV) gets Google's stock home back at
the home's start. Source pins, and the engine on SetupEngineRun's fake TV (tests/RescueHomeRun.java). Run: python3 tests/rescue_home_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
RESCUE = ROOT / "android/rescue/src/main"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")

man = text(RESCUE / "AndroidManifest.xml")
alias = re.search(r"<activity-alias(.*?)</activity-alias>", man, re.S)
a = alias.group(1) if alias else ""
check("the rescue's manifest: one activity-alias sa.urtv.home.setup.RescueHome, OFF (enabled=false), MAIN + HOME + DEFAULT, onto FallbackHomeActivity",
      man.count("<activity-alias") == 1 and 'android:name="sa.urtv.home.setup.RescueHome"' in a and 'android:enabled="false"' in a
      and 'android:targetActivity="sa.urtv.home.setup.FallbackHomeActivity"' in a and "android.intent.category.HOME" in a and "android.intent.category.DEFAULT" in a, a)
check("no other component of the rescue answers HOME (the rescue screen stays in the apps list only)", re.sub(r"<queries>.*?</queries>", "", man, flags=re.S).count("android.intent.category.HOME") == 1)
gradle = text(ROOT / "android/rescue/build.gradle")
rh = text(SETUP / "RescueHome.java")
check("RescueHome's alias is the manifest's, in the rescue's package (applicationId)", "applicationId 'sa.urtv.rescue'" in gradle
      and 'static final String PKG = "sa.urtv.rescue";' in rh and 'static final String ALIAS_CLASS = "sa.urtv.home.setup.RescueHome";' in rh)
check("the rescue app is built with the same RescueHome (build.gradle's sharedSetup)", re.search(r"def sharedSetup = \[[^\]]*'RescueHome\.java'", gradle) is not None)

eng = text(SETUP / "SetupEngine.java")
fo = eng[eng.index("Result factoryOff()"):eng.index("Result restoreFactory()")]
check("«عطّل واجهة المصنع»: the alias is armed and read back before anything is remembered, before the switch and before the stock home goes; not armed: disarmed and refused",
      fo.index("sh.run(RescueHome.ARM);") < fo.index("RescueHome.armed(text(RescueHome.HOMES))") < fo.index("remember(") < fo.index("Result h = home();") < fo.index('homes.stockOff(seen(holds), stockPkg)')
      and "{ if (!net) sh.run(RescueHome.DISARM); return failed(RescueHome.NOT_ARMED); }" in fo)
of = eng[eng.index("FactoryOffer factoryOffer()"):eng.index("boolean factoryIsOff()")]
check("the offer: only where the switch failed (HomeFails) and only with the rescue app installed, both before anything is asked of the person",
      "HomeFails.count(store.get(HomeFails.FILE)) < 1) return new FactoryOffer(RescueHome.NOT_NEEDED" in of and "!pk.contains(RescueHome.PKG)) return new FactoryOffer(RescueHome.NEED" in of
      and of.index("RescueHome.NOT_NEEDED") < of.index("wizardOwnsWifi()"))
sw = text(SETUP / "HomeSwitch.java")   # 4.4: the one place that moves Home
psb = sw[sw.index("private boolean move("):]
psb = psb[:psb.index("\n    }\n")]
rf = eng[eng.index("Result restoreFactory()"):]
ms = eng[eng.index("Result migrateStockHome()"):eng.index("Result migrateStockNoJournal()")]
check("the alias goes from one place only, after the stock home was seen (R-1384); the two migrations, where nobody sees it, leave it on (R-1472)",
      psb.index('e.run("pm enable " + p);') < psb.index("if (f == Front.THERE) return aside() || pending(back);") and "RescueHome.DISARM" not in rf and "{ e.run(RescueHome.DISARM); return gone(); }" in sw
      and "RescueHome.DISARM" not in ms and "RescueHome.DISARM" not in eng[eng.index("Result migrateStockNoJournal()"):eng.index("// ---- 4.4: the Home key")])
rs = text(ROOT / "optimize/restore.sh")
check("the PC's restore (and reset, through it) disarms the alias only after the stock home was read back on the screen (R-1384)",
      rs.index('echo "pm enable ${STOCK_LAUNCHER%%/*}"') < rs.index('jback "${STOCK_LAUNCHER%%/*}"') < rs.index('if [ "$back" = 0 ]; then\n    printf') < rs.index('"am broadcast -n sa.urtv.rescue/sa.urtv.home.setup.RescueHomeReceiver --user 0 --include-stopped-packages -a sa.urtv.rescue.HOME_OFF 2> /dev/null"'))
recv = re.search(r'<receiver\s+android:name="sa\.urtv\.home\.setup\.RescueHomeReceiver"(.*?)</receiver>', man, re.S)
rr = text(RESCUE / "java/sa/urtv/home/setup/RescueHomeReceiver.java")
check("R-1477: the alias is turned on and off by the rescue itself, asked by the TV's shell alone (android.permission.DUMP), also when the rescue was never opened; no «pm» on one part of an app, which Android refuses its shell",
      recv is not None and 'android:permission="android.permission.DUMP"' in recv.group(1) and "sa.urtv.rescue.HOME_ON" in recv.group(1) and "sa.urtv.rescue.HOME_OFF" in recv.group(1)
      and "--include-stopped-packages" in rh and 'TELL + ON + " 2> /dev/null"' in rh and '"pm ' not in rh and "RescueHome.ON.equals(a)" in rr and "RescueHome.OFF.equals(a)" in rr and "DONT_KILL_APP" in rr)
part = re.compile(r"""pm (?:enable|disable|disable-user|default-state)(?: --user \S+)? (?:" \+ )?[\w.${}]+/\.?[A-Za-z]|pm (?:enable|disable|disable-user)(?: --user \d+)? " \+ \w*(?:ALIAS|COMPONENT|ACTIVITY)""")
bad = [f"{p.name}: {l.strip()[:120]}" for p in [*sorted((ROOT / "android").glob("*/src/main/java/**/*.java")), *sorted((ROOT / "optimize").glob("*.sh")), *sorted((ROOT / "optimize").glob("*.py"))]
       for l in text(p).splitlines() if part.search(l) and not l.lstrip().startswith(("*", "/*", "//", "#"))]
check("... nowhere in the apps or the computer's scripts", bad == [], bad)

fb = text(RESCUE / "java/sa/urtv/home/setup/FallbackHomeActivity.java")
check("the fallback screen: «رجّع واجهة المصنع» (the rescue's adb), «افتح الإعدادات» with the way by hand, the TV's apps; Back goes nowhere",
      "new Intent(this, RescueActivity.class)" in fb and "Settings.ACTION_SETTINGS" in fb and "← تفعيل" in fb and "CATEGORY_LEANBACK_LAUNCHER" in fb
      and "public void onBackPressed() { }" in fb)
res = fb[fb.index("protected void onResume()"):]
stop = fb[fb.index("protected void onStop()"):].split("\n    }\n")[0]
check("R-1462, R-1470: a stock home answers Home again: opened by its name each time this screen comes in front; this screen never turns its alias off, for being covered proves nothing",
      0 < res.index("aside.front(stock() != null, now(), pressed)") < res.index("if (what == StepAside.Do.OPEN && openStock(false)) return;")
      and "setComponentEnabledSetting" not in fb and "COMPONENT_ENABLED_STATE" not in fb and "GONE" not in fb and "postDelayed" not in fb)
check("... covered counts only with the TV on; what the person opens from here does not count; nothing here brings this screen in front",
      "aside.covered(p != null && p.isInteractive(), now());" in stop and "aside.other();" in fb[fb.index("private void open(Intent i)"):][:120] and "FallbackHomeActivity.class" not in fb and "moveTaskToFront" not in fb)
check("... a home that did not stand: the page says so and has a button for it", 'if (shut) side.addView(button("افتح الشاشة الأصلية", v -> openStock(true)));' in fb and "col.addView(text(shut ?" in fb)
check("R-1461: the rescue's own restore counts a home only when it was seen twice", text(RESCUE / "java/sa/urtv/home/setup/RescueActivity.java").count("RescuePlan.opened(p.home, after,") == 2)
check("the rescue's own restore turns the alias off once Home is the stock one's again", "if (opened) {" in text(RESCUE / "java/sa/urtv/home/setup/RescueActivity.java")
      and "RescueHomeReceiver.set(this, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED);" in text(RESCUE / "java/sa/urtv/home/setup/RescueActivity.java"))
check("R-735: UrTV is there and only does not work: other words, calm ones; «افتح UrTV» opens the home by its tile, never the setup (the only plain LAUNCHER entry); the words follow when UrTV is removed",
      'ours != null ? "هذي تطبيقاتك لين يرجع UrTV" : "تلفزيونك بدون شاشة رئيسية"' in fb and 'if (ours != null) side.addView(button("افتح UrTV", v -> open(ours)));' in fb
      and "getLeanbackLaunchIntentForPackage(HOME)" in fb and fb.index("getLeanbackLaunchIntentForPackage(HOME)") < fb.index("getLaunchIntentForPackage(HOME)")
      and '.startsWith(HOME + ".setup.") ? new Intent(i).setClassName(HOME, HOME + ".HomeTile") : i;' in fb and "if (withUrtv != (ours() != null)) { recreate(); return; }" in fb)
lman = text(ROOT / "android/launcher/src/main/AndroidManifest.xml")
check("R-735: ... the tile is our home, not the setup", re.search(r'<activity-alias\s+android:name="\.HomeTile"\s+android:targetActivity="\.MainActivity"\s+android:exported="true"', lman) is not None and 'HomeTile' not in lman.split('".setup.SetupActivity"')[1])
door, resc = text(SETUP / "HomeDoor.java"), text(SETUP / "Rescue.java")
fall = door[door.index("public static ComponentName fallback("):].split("\n    }\n")[0]
check("R-735: the TV's own home is off: the rescue opens the fallback home, only when it is turned on, only after no home of the TV was found; it is never taken for one",
      "setPackage(RescueHome.PKG)" in fall and "RescueHome.ALIAS_CLASS.equals(r.activityInfo.name)" in fall and "try { s = stock(c); } catch (RuntimeException ignored) { }\n        return s != null ? s : fallback(c);" in door
      and "catch (RuntimeException ignored)" in fall and "HomeDoor.other(c)" in resc[resc.index("static boolean openStock("):][:200] and 'pkg.startsWith("sa.urtv.")' in text(HOME / "StockHome.java") and door.count("fallback(") == 2)
check("the fallback screen runs on Android 5 (the rescue's minSdk 21): no List.sort", ".sort(" not in fb.replace("Collections.sort(", ""))

hook = text(SETUP / "SetupHook.java")
mig = hook[hook.index("static void migrate("):hook.index("private static boolean googleHome(")]
check("Google TV's own home, and Android TV's (R-1036), stays off until the add-on that brings Home back to ours is running", "if (googleHome(app) && !extrasBound(app)) return;" in mig and "{SetupEngine.LAUNCHERX, SetupEngine.TVLAUNCHER}" in hook
      and mig.index("!extrasBound(app)") < mig.index("migrateStockHome()") and hook.count("if (googleHome(app) && !extrasBound(app)) return;") == 2)
nj = hook[hook.index("private static void noJournal("):]
check("at the home's start, a TV switched from the PC: asked of the app's own package manager first; adb only where this app's key exists (no «السماح بتصحيح USB؟» at a start), else told once",
      "queryIntentActivities(" in nj and nj.index("if (!AdbKeys.exists(app))") < nj.index("SetupSession.openAny(") and "StockMigration.TOLD_MARK" in nj and "googleHome(app) && !extrasBound(app) ? StockMigration.TOLD_FIRST : StockMigration.TOLD" in nj and "migrateStockNoJournal()" in nj
      and "noJournal(app, store);" in hook)

tell = hook[hook.index("private static void tellVoice("):].split("\n    }\n")[0]
check("Google's voice opens nothing with Google TV's home off: said once, on both ways, before the return that leaves that home off; written down before it is shown",
      mig.index("tellVoice(app, store);") < mig.index("if (googleHome(app) && !extrasBound(app)) return;") and nj.index("if (!AdbKeys.exists(app))") < nj.index("tellVoice(app, store);") < nj.index("if (googleHome(app) && !extrasBound(app)) return;")
      and "getApplicationInfo(SetupEngine.LAUNCHERX, 0).enabled" in tell and tell.index("store.put(StockMigration.VOICE_MARK") < tell.index("S.tv(StockMigration.VOICE_OFF)"))
if not shutil.which("javac"):
    print("SKIP the rescue home scenarios: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in text(p)] + [HOME / "phone/UpdateRules.java", HOME / "SuggestedApps.java", HOME / "ExtrasWords.java", HOME / "RoleBootRule.java", HOME / "StockHome.java"]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/SetupEngineRun.java"), str(ROOT / "tests/RescueHomeRun.java"), str(RESCUE / "java/sa/urtv/home/setup/StepAside.java"), str(ROOT / "tests/StepAsideRun.java")], capture_output=True, text=True)
    check("the engine, the fake TV and the runner compile", r.returncode == 0, r.stderr[-1500:])
    if r.returncode:
        sys.exit(1)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.setup.RescueHomeRun"], capture_output=True, text=True)
    got = {l.split(" ", 1)[0]: l for l in out.stdout.splitlines()}
    steps = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.setup.StepAsideRun"], capture_output=True, text=True, encoding="utf-8")
STOCK = "com.google.android.apps.tv.launcherx"
check("R-1462: the steps' own checks ran", steps.returncode == 0 and len(steps.stdout.splitlines()) == 19, steps.stderr[-600:])
for l in steps.stdout.splitlines():
    check("... " + l[5:], l.startswith("PASS "))
check("armed(): the alias's line, whatever the spacing; nothing or another home: not armed", got.get("ARMED") == "ARMED true false false", got.get("ARMED"))
check("stockHomeOn(): ours, the rescue, Settings and the setup wizard are not a stock home", got.get("STOCKON") == "STOCKON false true false false", got.get("STOCKON"))
check("packages(): the components' packages of the answer", got.get("PKGS") == f"PKGS [{STOCK}, sa.urtv.rescue]", got.get("PKGS"))
check("voiceDue(): Google TV's home off and no add-on; never with that home on, the add-on running, the person's own «عطّل واجهة المصنع», or said already", got.get("VOICE") == "VOICE true false false false false", got.get("VOICE"))
check("googleStockOff(): launcherx first, else tvlauncher; another maker's home is never guessed", got.get("GOOGLE") == f"GOOGLE {STOCK} com.google.android.tvlauncher null null", got.get("GOOGLE"))
check("R1 the step arms the alias before the stock home goes; Home stays ours", got.get("R1") == "R1 DONE armed=true armBeforeStockOff=true stockOff=true homeOurs=true", (got.get("R1"), out.stderr[-500:]))
check("R2 the one-press restore: the stock home back, the alias off", got.get("R2") == "R2 DONE armed=false stockOn=true", got.get("R2"))
for st in ("NONE", "FAILED", "SAFE"):
    check(f"R-1528 {st}: a TV whose remote was not tried: the factory step is refused at the offer, with the reason, and nothing is sent or written", got.get("E-" + st) == f"E-{st} FAILED said=true/true sent=0 ledger=[]", (got.get("E-" + st), out.stderr[-600:]))
SHUT = "deadline=false switching=false alarm=false"
for how, end in (("fresh", f"{SHUT} armed=false role={STOCK}"), ("ours", f"{SHUT} armed=false role=sa.urtv.home"), ("armed", f"{SHUT} armed=true role=sa.urtv.home"), ("refuses", f"{SHUT} armed=false role=sa.urtv.home"),
                 ("loops", "deadline=true switching=true alarm=true armed=true role=sa.urtv.rescue")):
    check(f"R-1528 {how}: the step ends before the TV's own home went: plain Arabic words, nothing left waiting, its name out of our list, Home and the rescue's screen as they were (loops: that home does not work, so the rescue's screen stays and holds Home)",
          got.get("E-" + how) == f"E-{how} FAILED plain=true done=false pending=false {end} stockOn=true listed=com.some.app isOff=false", got.get("E-" + how))
check("R-1579: a power cut right after the TV's own home was given Home: its name alone pays nothing, the mark was written before the command; a later look that sees it stand ends it",
      got.get("P-home") == "P-home cut home=true paid=no mark=true | later=true mark= paid=asks", (got.get("P-home"), out.stderr[-600:]))
check("... a TV that did not take the command: ours holds Home still and no mark is left behind", got.get("P-refused") == "P-refused false mark=", got.get("P-refused"))
check("R-1580: a power cut in the factory step's long list: the button that gives the interface back and the count of failed starts are there", got.get("P-factory") == "P-factory cut stockOff=true isOff=true", got.get("P-factory"))
check("R-1580: the TV does not list its homes after the rescue's screen was asked for: one that was on before stays on, one we turned on goes; nothing was turned off",
      got.get("P-net-true") == "P-net-true FAILED armed=true disables=0" and got.get("P-net-false") == "P-net-false FAILED armed=false disables=0", (got.get("P-net-true"), got.get("P-net-false")))
check("R-1580: the TV does not say what is off after the switch: the step stops, nothing is turned off or called done, the records stay", got.get("P-silent") == "P-silent FAILED lost=true disables=0 isOff=false listed=true armed=true", got.get("P-silent"))
check("R-1529: a press of Home on our screen is told apart from a home that threw it back", "aside.front(stock() != null, now(), pressed)" in fb and "pressed = false;" in fb and "@Override protected void onNewIntent(Intent i) {" in fb and "pressed = i != null && i.hasCategory(Intent.CATEGORY_HOME);" in fb)
check("R3 no rescue app: offered with the reason, the step refuses, nothing changed", got.get("R3") == "R3 offer=true FAILED changes=0", got.get("R3"))
check("R4 the TV does not turn the alias on: nothing turned off, the alias put back off", got.get("R4") == "R4 FAILED said=true disables=0 armed=false disarmSent=true", got.get("R4"))
check("R5 the switch never failed here: not offered (Home opens ours without it), nothing changed", got.get("R5") == "R5 notNeeded=true changes=0", got.get("R5"))
check("R6 a TV switched from the PC: Google's stock home back on, ours still Home, marked, once", got.get("R6") == "R6 DONE stockOn=true role=sa.urtv.home mark=true again=true", got.get("R6"))
check("R7 a stock home already answers Home: nothing done, marked «none»", got.get("R7") == "R7 null enables=0 mark=true", got.get("R7"))
check("R8 the person chose «عطّل واجهة المصنع»: never undone at a start", got.get("R8") == "R8 null enables=0 stockOff=true", got.get("R8"))
# R-1461 (Codex on cd32da632): Android already named the TV's own home, so nobody looked whether it opens, and the rescue went
check("C the TV's own home is named and crashes at every press: not called back, the rescue stays, Home is left with it and the presses end", got.get("C-crashes", "").startswith("C-crashes FAILED armed=true presses=4 home=true undo FAILED armed=true"), got.get("C-crashes"))
check("... it shows itself for a moment and goes: the same", got.get("C-flashes", "").startswith("C-flashes FAILED armed=true presses=4 home=true undo FAILED armed=true"), got.get("C-flashes"))
check("... the TV says nothing about its screen: Home stays with the TV's own home and the rescue stays, but nothing is called done", got.get("C-unsaid", "").startswith("C-unsaid FAILED armed=true presses=4 home=true undo FAILED armed=true"), got.get("C-unsaid"))
OPEN = "deadline=true switching=true alarm=true armed=true"
for how, wanted in (("unsaid", ""), ("crashes", "1")):
    check(f"R-1471 {how}: the deadline, the journal and the alarm stay; a later try looks and presses nothing, the name alone pays nothing; seen to stand, all of it ends", got.get("U-" + how) ==
          f"U-{how} FAILED {OPEN} wanted={wanted} | FAILED {OPEN} paid=asks/no pressed=0 | DONE deadline=false switching=false alarm=false armed=false pressed=0 mark=", got.get("U-" + how))
check("R-1472: the two repairs of an old switch: the TV's own home is on again and the rescue stays on behind ours", got.get("MIG") == "MIG DONE stockOn=true armed=true / DONE stockOn=true armed=true", (got.get("MIG"), out.stderr[-600:]))
check("R-1486: a rescue app too old to hear the setup: the offer and the step say to update it, nothing is changed and the stock home stays on", got.get("OLD") == "OLD FAILED update=true/true changes=0 stockOn=true", got.get("OLD"))
for how in ("stays", "silent"):
    check(f"R-1487 {how}: the TV's home stands and the rescue's screen is not read back as off: not done, all of it stays open, a later try presses nothing and ends it once it is off",
          got.get("A-" + how, "").startswith(f"A-{how} FAILED deadline=true switching=true alarm=true armed=") and " mark=true | FAILED pressed=0 | DONE deadline=false switching=false alarm=false armed=false pressed=0" in got["A-" + how], got.get("A-" + how))
check("... the same for a home somebody chose in the middle of it", got.get("A-theirs0") == "A-theirs0 false asked=true home=true armed=true mark=true" and got.get("A-theirs1") == "A-theirs1 true asked=true home=true armed=false mark=false", (got.get("A-theirs0"), got.get("A-theirs1")))
check("... no rescue app on the TV: nothing to put aside, the give-back is done", got.get("A-none") == "A-none true", got.get("A-none"))
# (R-1499: on real Android 11 and 14 the role alone ended nothing, so the home is ended too; and «unarmed» gets the rescue's screen turned on now, for a person was left in the loop there)
for how, seen in (("loops", "in front at every look"), ("blinks", "and every look misses it")):
    for who in ("press", "itself", "unarmed"):
        w = f"L-{how}-{who}"
        check(f"R-1495, R-1499 {who}: the TV's own home ends and is started again without end, {seen}: not done, Home goes to the rescue's screen and that home is ended, still on; a try of our own opens nothing; a press, once it works, ends it",
              got.get(w) == f"{w} FAILED deadline=true switching=true alarm=true armed=true home=sa.urtv.rescue ended=true on=true | FAILED did=0 | DONE deadline=false switching=false alarm=false armed=false home={STOCK}", got.get(w))
    w = f"L-{how}-absent"
    check("... no rescue app on the TV: there is no other screen, and it is not called done either", got.get(w, "").startswith(f"{w} FAILED deadline=true switching=true alarm=true armed=false home={STOCK} ended=false on=true | FAILED"), got.get(w))
# (R-1578, decided 29 Dec 2026: two processes were the sign before, so a home that works and that Android ended ONCE meanwhile, for want of memory, was stopped and lost Home. Two are a suspicion
# now, and the looks go on: a third process, or no process again, is the loop. Stricter than before: the one restart that lives has its own case, and so has each kind of loop)
check("... one process, or none at some looks, is no sign; two are a suspicion only; the second one that goes on living is a home that works; a third one, or the second gone again, is the loop",
      got.get("L-ends") == "L-ends falsefalse two=false lives=false third=true gone=true", got.get("L-ends"))
ms = {h: int((re.search(r" ms=(\d+)$", got.get("O-" + h, "")) or [0, "999999"])[1]) for h in ("once", "away", "loops", "blinks")}
check("R-1578: a home that works and was ended once by Android, in front: never stopped, Home stays with it (a try of our own leaves the rescue's screen on, as before; a person's press takes it away)", got.get("O-once", "").startswith(f"O-once DONE deadline=false switching=false alarm=false armed=true home={STOCK} ended=false")
      and got.get("O-once-press", "").startswith(f"O-once-press DONE deadline=false switching=false alarm=false armed=false home={STOCK} ended=false"), (got.get("O-once"), got.get("O-once-press")))
check("... the same behind the app a person watches: never stopped, Home stays with it; not seen in front, so the rescue's screen stays, and a press is not called done", got.get("O-away", "").startswith(f"O-away DONE deadline=false switching=false alarm=false armed=true home={STOCK} ended=false")
      and got.get("O-away-press", "").startswith(f"O-away-press FAILED deadline=true switching=true alarm=true armed=true home={STOCK} ended=false"), (got.get("O-away"), got.get("O-away-press")))
check("... and a real loop is still ended, seen or missed at the looks", all(got.get("O-" + h, "").startswith(f"O-{h} FAILED") and "armed=true home=sa.urtv.rescue ended=true" in got["O-" + h] for h in ("loops", "blinks")), (got.get("O-loops"), got.get("O-blinks")))
check("... all the waits of each way leave more than half of the 45 s that the rescue at a start of the TV has", "ADB_MS = 45_000" in text(SETUP / "Rescue.java") and max(ms.values()) <= 20_000, ms)
check("R-1489: a home known by its package alone is opened by its component, where the TV names it", got.get("N-named") == "N-named true name=1 package=0" and got.get("N-unnamed") == "N-unnamed true name=0 package=1", (got.get("N-named"), got.get("N-unnamed")))
fbo = fb[fb.index("private boolean openStock("):].split("\n    }\n")[0]
check("R-1489: the rescue opens the TV's own home by its component too, never by its package alone (Android would take it for the home, and start one that crashes again without end)", ".setClassName(pkg, r.activityInfo.name)" in fbo and "setPackage(" not in fb)
# R-1498: Android 11 and later forget that a start named its component (ActivityStarter never sets componentSpecified), so MAIN + HOME makes it the home whoever asks: seen on the fake TVs of 11 and 14
starts = [text(p) for p in (RESCUE / "java/sa/urtv/home/setup/FallbackHomeActivity.java", SETUP / "HomeDoor.java", SETUP.parent / "SafeActivity.java")]
check("R-1498: the TV's own home is opened without the HOME category, from every place that opens it by name",
      "new Intent(Intent.ACTION_MAIN).setClassName(pkg, r.activityInfo.name)" in fbo and "new Intent(Intent.ACTION_MAIN).setComponent(stock)" in starts[1] and "new Intent(Intent.ACTION_MAIN).setComponent(c)" in starts[2]
      and not any(re.search(r"CATEGORY_HOME\)\s*\.set(?:ClassName|Component)\(", s) for s in starts) and not re.search(r'category\.HOME[^;]*-n " \+ q\(component', text(SETUP / "SetupEngine.java")))
check("R-1500: every screen of the fallback home counts in the one record of the app", "aside = StepAside.of(" in fb and "new StepAside(" not in fb)
rac, plan = text(RESCUE / "java/sa/urtv/home/setup/RescueActivity.java"), text(SETUP / "RescuePlan.java")
check("R-1495: the rescue's own restore: another process a moment later is no home that works, and Home goes to its own screen, turned on first",
      0 < rac.index("adb.run(RescueHome.pid(p.home))") < rac.index("sleep(4000)") < rac.index("if (loops) opened = false;") < rac.index("COMPONENT_ENABLED_STATE_ENABLED") < rac.index("for (String c : RescueHome.hold(p.home)) adb.run(c);") < rac.index("loops = ends(adb, p.home);")
      and "loops = opened && (pid.isEmpty() || !pid.equals(then)) && ends(adb, p.home, pid, then);" in rac and "if (!pid.equals(then)) opened = false;" in rac
      and "if (!opened && !p.home.isEmpty()) loops |= ends(adb, p.home);" in rac)
check("R-1488: Home was asked for ours and refused: the mark of the unseen home stays; it goes when ours is read back", got.get("G") == f"G REFUSED mark={STOCK} OURS mark=", got.get("G"))
check("... it works: one press, seen twice, and the rescue goes", got.get("C-works", "").startswith("C-works DONE armed=false presses=1 home=true") and "armed=false" in got["C-works"].split(" undo ")[1], got.get("C-works"))
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
