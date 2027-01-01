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
check("every stage after the switch has the way out for a mouse", re.search(r'S\.t\("رجّع الشاشة الأصلية"\), v -> \{\s*long now = SystemClock\.uptimeMillis\(\);\s*if \(now - okAt < OK_CLICK_MS && now - shownAt < STRAY_MS\) return;[^\n]*\n\s*HomeTrial\.LIVE\.no\(\);', act) is not None)   # the one press that does not count is a key's (okAt), never a mouse's
check("the screensaver does not start over it", "PowerManager.SCREEN_BRIGHT_WAKE_LOCK" in read("SetupService.java"))   # the setup's service holds the screen for the whole run (fix7_test: no window flag of its own)
check("every new user is offered the trial in the setup (the owner, 22 Dec 2026), or a downloaded UrTV never becomes the home; a TV of home-keep.txt is answered before it", "public boolean trialOffered(boolean tested) { return true; }" in host
      and "p.trial = !may && c.host.trialOffered(p.tested) && !c.engine.keepsOwnHome();" in runner and trial.index("c.engine.home()") < trial.index("h.trialOffered("))
check("the setup's home step: a TV that did not prove itself goes to the trial, never to the switch", re.search(r'if \(!c\.engine\.trust\(\)\.mayTake\(\)\) return held\(c, HomeTrial\.LIVE\.run\(c\)\);\s*SetupEngine\.Result r = c\.engine\.home\(\);', runner))
plan = re.findall(r'new Def\("([a-z-]+)"', runner[runner.index("static List<Def> fullPlan()"):])
check("what changes more of the TV than our apps comes after the home step", plan.index("home") < min(plan.index(x) for x in ("safe", "community", "tweaks", "extras")) and plan.index("screensaver") < plan.index("home"), plan)
check("... and waits when the remote did not prove itself", all(re.search(rf'new Def\("{x}", true, c -> !?proved\(c\)', runner) for x in ("safe", "community", "tweaks")) and 'HomeTrust.State.FAILED ? waits()' in runner)
rows = [l for l in (ROOT / "optimize/lists/tested-tvs.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
check("no firmware is listed as tested: the scripts of a computer turn apps off without asking the remote again", not rows, rows)
clear = trial.index("SetupRunner.clearApps(c, id, WATCH_MS);")
check("the extra apps go off inside the trial only: after the first squares, before Home and the two later rounds of squares, and never in a trial by hand", trial.index("wait(Stage.KEYS, ") < clear < trial.index("wait(Stage.HOME, ") < trial.index("wait(Stage.KEYS_AFTER, ") < trial.index("wait(Stage.KEYS_LATE, ") and trial.count("clearApps(") == 1 and "if (c != null) {" in trial[:clear])
check("both lists turn apps off through ClearGuard: the TV's own timer first, then only while the trial goes on", all("ClearGuard.set(" in s and s.index("ClearGuard.set(") < s.index("ClearGuard.off(") for s in (code(read("SetupEngine.java")), code(read("SetupCommunity.java")))))

if not shutil.which("javac"):
    print("SKIP the trial on a JVM: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    H = SETUP.parent
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [H / "phone/UpdateRules.java"] + [H / f"{n}.java" for n in ("SuggestedApps", "ExtrasWords", "KeyFilterRule", "RemoteButtons", "SettingsKey", "RoleBootRule", "StockHome")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), *[str(ROOT / f"tests/{n}.java") for n in ("SetupEngineRun", "SetupRunnerRun", "AdbClientRun", "KeyFilterProbe", "HomeTrialRun", "HomeBookRun")]], capture_output=True, text=True)
    check("the trial and its fake TV compile", r.returncode == 0, r.stderr[-1500:])
    if r.returncode:
        sys.exit(1)
    run = subprocess.run(["java", "-Dassets=" + str(ROOT / "android/launcher/src/main/assets"), "-cp", tmp, "sa.urtv.home.setup.HomeTrialRun"], capture_output=True, text=True, timeout=600, encoding="utf-8")
    if run.returncode:   # -9: the computer killed it (no memory left), not a result about the app
        print(f"the fake TV's JVM ended with {run.returncode}", run.stderr[-2000:])
    race = Path(tmp) / "race"; race.mkdir()
    jvm = lambda *a: ["java", "-Xshare:auto", "-cp", tmp, "sa.urtv.home.setup.HomeBookRun", *a]
    dead = subprocess.run(jvm("held", str(race), "0"), capture_output=True, text=True, timeout=60)
    second = subprocess.Popen(jvm("fail", str(race), "300"), stdout=subprocess.DEVNULL)
    race_out = subprocess.run(jvm("pass", str(race), "300"), capture_output=True, text=True, timeout=300).stdout.strip()
    second.wait(timeout=60)
got = {l.split()[0]: l.split(" ", 1)[1] for l in run.stdout.splitlines() if " " in l}
g = lambda k: got.get(k, "")
check("a TV that is fine: squares, Home, squares, a minute, squares; then ours is the home. No key was sent by us, the extra apps went off after the first squares, and the TV's timer was taken back",
      g("HEALTHY") == "DONE true steps=ASK,KEYS,HOME,KEYS_AFTER,WAIT,KEYS_LATE end=ours journal=done wanted=1 sentKeys=0 off=17 early=0 timer= disarmed=true", g("HEALTHY"))
check("a Google TV that keeps the Home key: the add-on is set up inside the trial, Home is asked again, then it passes", g("GOOGLE") == "DONE steps=ASK,KEYS,HOME,WORKING,HOME_AGAIN,KEYS_AFTER,WAIT,KEYS_LATE extras=true told=[true] end=PASSED", g("GOOGLE"))
check("R-1000: a TV that never starts the add-on: not passed, its home is back, and the page says it was the add-on and what to do", g("NOADDON").startswith("FAILED true stock"), g("NOADDON"))
check("R-621: a maker's home that opens itself over ours after each press of Home: the add-on's watch is turned on, Home is asked again, and only then it passes", g("MAKER") == "DONE steps=ASK,KEYS,HOME,KEYS_AFTER,WORKING,HOME_AGAIN,KEYS_AFTER,WAIT,KEYS_LATE told=[true] why= ours", g("MAKER"))
check("... one that wins over the watch too: not passed, its home is back", g("MAKER_STUBBORN") == "FAILED steps=ASK,KEYS,HOME,KEYS_AFTER,WORKING,HOME_AGAIN,KEYS_AFTER told=[true] why=keys_after_home stock", g("MAKER_STUBBORN"))
check("... ours chosen by hand on such a TV: no adb to turn the watch on, so not passed", g("MAKER_HAND") == "false keys_after_home", g("MAKER_HAND"))
check("... the trial's own page over our home is no loss of Home, however slow the person", g("PAGE_BACK") == "DONE steps=ASK,KEYS,HOME,KEYS_AFTER,WAIT,KEYS_LATE", g("PAGE_BACK"))
check("a command over the add-on lands after the rescue of another process: the rescue was not called done, and the next try takes Home back", g("LATECMD") == "said=true early=false marked=true landed=true over=true stock=true mark=[]", g("LATECMD"))
sl = [l[9:] for l in run.stdout.splitlines() if l.startswith("SLOWLOOK ")]
check("a slow look before a command over the add-on: looked again under a new mark that covers the command to its last moment; always slow: nothing is sent", sl == ["1 cut sent=true covered=true mark=true", "99 STOPPED sent=false covered=false mark=false"], sl)
check("the mark's time: an old mark, not yet, over, the TV started again since, not readable", g("SETTLED") == "true false true true true", g("SETTLED"))
check("the add-on takes no command the home has given up on (an older home sends no time)", g("PAIRLATE") == "false false true" and "ExtrasWords.pairLate(extras.getLong(ExtrasWords.PAIR_AT)" in (ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasCallProvider.java").read_text(encoding="utf-8"), g("PAIRLATE"))
cov = g("COVERED").split(" / ")
check("R-1033: the remote is dead, and our home comes to the front while the TV's own home is put back: neither the trial's page nor the setup's comes over it, it is seen, and Home is the TV's own (with «السماح» for one connection only); it is on, so nothing writes its state and Android does not end it",
      cov[0] == "FAILED keys_after_home role=stock owed=false starts=1 ended=0 page=true live=false next=true", g("COVERED"))
check("... a page of ours that was on its way: the TV's own home is opened again until it is seen", cov[1:2] == ["FAILED keys_after_home role=stock owed=false starts=3 ended=0 page=true live=false next=true"], g("COVERED"))
check("... never seen at all: ours stays (no TV without a home that works), and the debt stays open", cov[2:3] == ["FAILED keys_after_home role=sa.urtv.home owed=true starts=4 ended=0 page=true live=false next=true"], g("COVERED"))
check("... the connection is cut meanwhile: the setup's page still comes back, and the next trial has its own", cov[3:] == ["error=true page=true live=false next=true"], g("COVERED"))
check("a slow person passes", g("SLOW") == "DONE ours", g("SLOW"))
check("... and one who needs the extra time, given once", g("MORE") == "DONE again=false ours", g("MORE"))
check("nobody there: no switch, nothing changed", g("AWAY") == "SKIPPED true armed=0 changes=0 NONE stock", g("AWAY"))
check("started with a mouse: no switch, nothing changed", g("MOUSE") == "SKIPPED true armed=0 changes=0 stock", g("MOUSE"))
check("a TV nobody tested: an app and a screensaver, its own home stays", g("UNKNOWN") == "DONE true armed=0 changes=0 stock", g("UNKNOWN"))
check("a TV whose own home does not come up is never switched: nothing could be given back", g("NOSTOCK") == "SKIPPED true armed=0 changes=0", g("NOSTOCK"))
check("a TV of home-keep.txt is not even asked", g("KEEPS") == "SKIPPED true armed=0 changes=0", g("KEEPS"))
check("R-1034: the TCL Percee OTT box (Android 8.0) gets the trial: a remote that lives makes ours the home, one that stops on our home brings TCL's back by itself",
      g("PERCEE") == "FINE=DONE,tried,ours K1_HELPER=FAILED,tried,stock K3_AFTER_HOME=FAILED,tried,stock K5_HANG=FAILED,tried,stock", g("PERCEE"))
check("the power pulled in a trial of a healthy TV: its own home, and a new trial passes later", g("AGAIN") == "stock DONE ours", g("AGAIN"))
WHAT = {"FINE": "no fault", "K1_HELPER": "a maker's helper that only the TV's own home starts", "K2_FILTER": "a key filter that eats the keys", "K3_AFTER_HOME": "the remote dies at the first real Home press", "K4_CHOOSER": "an invisible chooser over our home takes the keys",
        "K5_HANG": "our home hangs", "K6_MOUSE_FILTER": "a mouse with a key filter", "K7_VENDOR_APP": "a vendor app the remote needs", "K8_LATER": "the remote dies later"}
fine = lambda t: set(t) <= {"stock", "pass", "ours"} and t
for k, what in WHAT.items():
    s = g(k)
    f = dict(x.split("=", 1) for x in re.findall(r"(\w+=(?:\{[^}]*\}|\S+))", s))
    t = {c: dict(x.split("=") for x in f.get(c, "{}").strip("{}").split(",") if x) for c in ("adb", "kill", "power", "rescue")}
    broken = k in ("K1_HELPER", "K2_FILTER", "K3_AFTER_HOME", "K4_CHOOSER", "K5_HANG")
    want = "stock" if broken or k == "K7_VENDOR_APP" else "later" if k == "K8_LATER" else "ours"
    check(f"{k} ({what}): by itself the TV ends with {want}, also when a mouse says so", f.get("alone") == want and f.get("mouse") == want, s)
    check(f"{k}: the adb gone, our process killed, the power pulled, or the rescue in the other process ending the trial, at each of {f.get('points')} points: never a dead remote, and never the TV's own home with an app still off, now and after two more starts", all(fine(v) for v in t.values()) and int(f.get("points", 0)) > 100 and not (broken and any("ours" in v for v in t.values())), s)
    check(f"{k}: nothing of the TV is turned off before the first squares were done, or without the TV's own timer", f.get("early") == "0" and (int(f.get("vendorOff", -1)) == 0) == (k in ("K1_HELPER", "K5_HANG")), s)
    print(f"     {k}: " + "; ".join(f"{c} {v}" for c, v in t.items()))
check("a remote that needs one of the extra apps: all of them come back with the TV's own home; the next trial leaves them on and passes", g("NEEDS_APP") == "stock DONE more=0 ours", g("NEEDS_APP"))
check("passed, but the adb was gone before the timer was taken back: the apps are on, and the next setup only puts the list right: nothing goes off without a trial", g("PASS_CUT") == "seen=true off=0 listed=17 then=DONE,DONE,0 more=0 mark=ok/safe community file=[]", g("PASS_CUT"))
check("a list that failed is not written as done, and the next setup does not say its apps are off", g("HALF").endswith("saidOff=false") and "safe" not in g("HALF").split()[0], g("HALF"))
check("adb lost in the middle of the first list: the person is told to keep «تصحيح USB» on, every time", g("OWED").startswith("true "), g("OWED"))
act = code(read("TrialActivity.java"))
check("a stray OK of the squares does not press «رجّع الشاشة الأصلية» on the page after them; a mouse always does", "if (now - okAt < OK_CLICK_MS && now - shownAt < STRAY_MS) return;" in act and "HomeTrial.LIVE.no();" in act.split("STRAY_MS) return;")[1][:60], act.count("STRAY_MS"))
check("«السماح» without «دائماً»: the setup's own connection gives all back, and nothing stays owed (R-618)", g("ONCE") == "FAILED owed=false alarm=false off=0", g("ONCE"))
check("the person gave the TV its own home back by hand after adb was gone: nothing owed, and the switch's record is closed too (R-620)", g("HAND").startswith("true "), g("HAND"))
check("a TV that does not take the timer: no app goes off", g("NO_TIMER") == "DONE off=0 ours", g("NO_TIMER"))
check("K8, an hour after a passed trial: three short starts bring the plain page, its button gives the TV's own home back", g("LATE") == "dead held_after=3 page=true then=FAILED home=true front=true", g("LATE"))
check("... and with the adb gone: ours holds Home and passes the press on", g("LATECUT") == "FAILED holds=true press=true front=true", g("LATECUT"))
for v in ("4.3.8", "rc9"):
    check(f"an update from {v} with ours as Home: left alone, no trial, not one change", re.match(r"EXISTING DONE armed=0 changes=0 ours$", g("UPDATE_" + v)), g("UPDATE_" + v))
check("the squares need all four arrows and OK, and OK elsewhere counts for nothing", g("SQUARES") == "allArrows=true edge=true stays=true", g("SQUARES"))
check("two real processes write at once, 300 trials: exactly one word counts for each, and the file says that one; a process that died with the lock does not hold it", dead.returncode == 9 and "HELD" in dead.stdout and race_out == "RACE both=0 none=0 wrong=0 mixed=true", (dead.stdout, race_out))
check("the alarm of a trial that passed changes nothing, now or an hour later: no word, no command", g("LATE_ALARM") == "same=true commands=0 ours", g("LATE_ALARM"))
check("no new trial while a debt is open; a word or an alarm of an older trial counts for nothing while a new one lives", g("OLD_ALARM") == "whileOwed=refused differ=true live=true oldPass=false oldExtend=false oldFail=false pass=true again=false PASSED", g("OLD_ALARM"))
check("a trial past its time, or failed, is never given more time: only a new one from the person's OK", g("TIME_OUT") == "extend=false pass=false due=RESCUE extendFailed=false FAILED owed=true alarm=true", g("TIME_OUT"))
check("the rescue's process ended at each of its own commands: the alarm stays set and the debt written, and the next alarm finishes", re.fullmatch(r"\{=(\d+),stock=\1\} points=true", g("RESCUE_KILLED")), g("RESCUE_KILLED"))
check("the rescue in the other process at every moment of the switch, also where Android 9's last command alone gives Home: ours never stays the home after it", re.fullmatch(r"\{ours=\d+,stock=\d{3}\}", g("RESCUE_ANDROID9")), g("RESCUE_ANDROID9"))
check("... and while our home takes Home back: given back", g("REAPPLY_STRUCK").count("ours") <= 1 and "true,ours" not in g("REAPPLY_STRUCK") and "true,stock" in g("REAPPLY_STRUCK"), g("REAPPLY_STRUCK"))
cap = int(re.search(r"CAP = (\d+);", read("HomeBook.java")).group(1))
check("an app the TV does not turn on again: the debt and the alarm stay, Home is moved once, the tries end at the cap", g("DEBT_stuck") == f"after1=true tries={cap + 1} owed=true alarm=false moves=1 APPS_OFF", g("DEBT_stuck"))
check("... paid when it comes on, or is gone from the TV", all(g("DEBT_" + k) == "after1=true tries=2 owed=false alarm=false moves=1 stock" for k in ("comes", "gone")), (g("DEBT_comes"), g("DEBT_gone")))
check("the TV's own home is on but does not open: ours keeps Home, nothing says «restored», tried again; and given back when it opens", g("STOCK_SHUT") == "ours,owed,alarm,journal=true,true,true,done later=stock journal=restored", g("STOCK_SHUT"))
check("a home the person chose after a failed trial is not moved by a late try", g("PERSONS_HOME") == "com.other.home owed=false", g("PERSONS_HOME"))
check("a 4.3.x TV with its own home off and adb off: ours goes on after the update; the remote dies: a page of ours, never no home; adb answers: all given back", g("OLD_STOCK_OFF") == "update=EXISTING,true,ours dead=FAILED,true,true,true adb=stock off=false", g("OLD_STOCK_OFF"))
check("a model of home-keep.txt where ours was the home before: a setup moves nothing", g("BLOCKED") == "DONE true moves=0 journal=true ours", g("BLOCKED"))
check("ours picked by hand on a TV that never tried its remote: the trial is offered, and passes", g("HAND_FINE_does") == "ask=true true PASSED again=false ours", g("HAND_FINE_does"))
check("... ignored, or started with a mouse: Home is passed on from then, and it is not asked again", all(g(f"HAND_FINE_{k}") == "ask=true false NONE again=false pass" for k in ("ignores", "mouse")), g("HAND_FINE_ignores"))
check("... the remote dies in it: the TV's own home", all(g(f"HAND_{k}_does") == "ask=true false FAILED again=false stock" for k in ("K1_HELPER", "K3_AFTER_HOME")), g("HAND_K1_HELPER_does"))
setup_page = code(read("SetupActivity.java"))
check("the trial's page comes also when the trial began after the setup's screen was in front again (Android 13: nobody saw it)",
      "if (resumedNow && HomeTrial.LIVE.live()) TrialActivity.open(SetupActivity.this);" in setup_page[setup_page.index("Runnable secondTick"):][:600])
check("the first OK after a mouse starts the trial, it is not spent on leaving the mouse", "go.setFocusableInTouchMode(true);" in act)
hook = code(read("SetupHook.java"))
check("a Google TV that names its own home while ours holds the role: ours is the home, the wish for it stays after a passed trial",
      "ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(c))) return true;" in hook[hook.index("static boolean oursIsDefault"):][:220])
check("an OK too many while it asks for Home, or waits, does not press «رجّع الشاشة الأصلية»", "first = dead" not in act and "first = col.getChildAt(0);" in act)
check("the page is back in front: the ten seconds of «another home came» start again", "HomeTrial.LIVE.back();" in act[act.index("void onResume()"):][:120] and "void back() { awayFor = -1; }" in trial)
check("an arrow too many at the squares' edge stays there; under them the harmless button comes first",
      "if (!squares.move(way) && way == HomeTrial.Squares.DOWN) return super.dispatchKeyEvent(e);" in act and "grid.setNextFocusDownId(MORE);" in act and "more.setId(MORE);" in act)
check("R-675: the page is wide: the words, the count and the two buttons on one side, the nine squares (276 dp) on the other, whole on a 540 dp screen; the ways between them are said",
      "wide.addView(grid, other);" in act and "SIDE = 276;" in act and "row(col, more, dead);" in act and "grid.setNextFocusDownId(MORE);" in act and "dead.setNextFocusUpId(SQUARES);" in act
      and "first.setNextFocusDownId(can ? MORE : DEAD);" in act)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
