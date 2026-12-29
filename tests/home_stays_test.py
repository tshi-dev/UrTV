#!/usr/bin/env python3
"""R-1440 to R-1443: the factory home came back after the TV was switched off and on, and our app said it for six seconds or not at all. Now: one line on the home's bar, once per
loss, with one button; a TV that came from 4.3.8 has its home given back like every other; an evening without a key on our screens is no short start; the reports name the last
reason. The rule runs in tests/HomeLostRun.java; the wiring is read here. Run: python3 tests/home_stays_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8") if p.exists() else ""
def part(s, a, b="\n    }\n"): return s.split(a, 1)[1].split(b, 1)[0] if a in s else ""
main, hook, lost, start = read(HOME / "MainActivity.java"), read(HOME / "setup/SetupHook.java"), read(HOME / "setup/HomeLost.java"), read(HOME / "StartApp.java")
state, host, rep, prob = (read(HOME / f"setup/{n}.java") for n in ("HomeState", "SetupHost", "SetupReport", "ProblemReport"))

# R-1441, R-1443: the two faults
note = part(hook, "private static void noteOurs(Context app, int in) {")
check("R-1441: a TV from 4.3.8 (no home-wanted file) where Android opens ours gets its wish written, so a loss is given back; an empty file is somebody's no and stays",
      "if (ours && f.get(SetupEngine.HOME_WANTED) == null && HomeState.mayTake(app)) oursChosen(app);" in note)
later, opens, left = part(start, "public static void fineLater(Context c) {"), part(start, "static void opens(Context c) {"), part(hook, "public static void homeLeft(Context c) {")
check("R-1443: our home left while it works, in the TV's first ten minutes: the alarm that lets our process see that the TV is still on, whatever was opened",
      "if (now() < HomeState.CUTS_MS) startedAgain(c, HomeState.CUTS_MS + 1_000);" in later and "if (wake != null && wake.boot) startedAgain(c, HomeState.CUTS_MS + 1_000);" in opens
      and left.find("if (p != null && !p.isInteractive()) return;") < left.find("StartApp.fineLater(app);") != -1)
check("R-1443: ... the dead remote's safety is as strong as before: the alarm writes nothing itself, only a key or ten minutes do, and never after a page nobody came to",
      re.search(r"class Later [^{]*\{\s*@Override public void onReceive\(Context c, Intent i\) \{ \}", start) and "boolean good = key || !alone(app); if (good) " in state and state.count("OK_FILE, b") == 1)

# R-1440: the bar
nudge, press, back = part(main, "private void updateHomeNudge("), part(main, "private void homeBack() {"), part(hook, "public static int homeBack(Context c) {")
check("the look: after the first frame of every visit, on a thread of its own, after the home's own give-back", "AfterFrame.run(getWindow().getDecorView(), this::checkLost);" in part(main, "protected void onResume() {")
      and "new Thread(() -> {" in part(main, "private void checkLost() {") and "ROLE.held()" in part(hook, "public static int lookLost(Context c) {"))
check("the bar: not for children, over a recitation or an adhan, or while a setup runs; guests and the simple home have no bar; after a home that does not open, before the rest",
      "nudgeIsLost = lost != 0 && !askStock && !kids && !quiet && !KickoffOverlay.showing() && !sa.urtv.home.setup.SetupHold.on();" in nudge and nudge.find("if (cleanShown || guests != null)") < nudge.find("nudgeIsLost =") < nudge.find("askStock |= nudgeIsLost;") < nudge.find("UpdateNotice.Card card")
      and "nudgeIsStock = askStock && !nudgeIsLost;" in nudge)
check("a stock-home offer keeps its own words and press", nudge.find("else if (nudgeIsRemote) nudgeAsk") < nudge.find("else if (nudgeIsLost) nudgeAsk") < nudge.find("else if (askStock) nudgeAsk"))
check("the family PIN comes first", "if (nudgeIsLost) { SetupGate.guard(this, this::homeBack, () -> { }); return; }" in main)
check("«لاحقاً» (or Back) is written, and one that was seen and left is said too: once per loss", "if (nudgeIsLost) { if (!lostWorks) { lostSaid(true); updateHomeNudge(false); } return; }" in part(main, "private void snoozeNudge() {") and "lostLeft();" in part(main, "protected void onPause() {")
      and "lostRead.end(SystemClock.elapsedRealtime()) >= 4000" in part(main, "private void lostLeft() {") and "lostSaid(false);" in part(main, "private void lostLeft() {"))
check("R-1591 only the time it is on the screen counts, not under a scroll or behind a page: the count stops before the bar is worked out anew, and goes on only where it is seen",
      -1 < nudge.find("lostRead.look(false, SystemClock.elapsedRealtime());") < nudge.find("nudge.setVisibility(") and -1 < nudge.rfind("nudge.setVisibility(") < nudge.find("lostSeen();")
      and -1 < part(main, "private void nudgeAway(int y) {").find("nudge.setVisibility(want);") < part(main, "private void nudgeAway(int y) {").find("lostSeen();")
      and "lostRead.look(nudgeIsLost && nudge.getVisibility() == View.VISIBLE, SystemClock.elapsedRealtime());" in part(main, "private void lostSeen() {"))
check("one press at a time; where the TV's list did not help, or the step was half way, the setup", "if (lostWorks) return;" in press and "HALF_WAY || lostChose) { lostChose = false; setup.run(); return; }" in press)
check("the six second line waits for the look, and is not said beside the bar", "if (!lostLooked) return;" in part(main, "private void roleNotice() {") and "if (nudgeIsLost) RoleNotice.shown(); else roleNotice();" in main)
check("the way back takes Home only where it may (the remote proved itself): the check is first, and every other state goes to the setup and its own trial",
      back.find("if (!HomeState.mayTake(app) || SetupRunner.get().running() || SetupRecovery.pending(app)) return SETUP;") != -1 and back.find("HomeState.mayTake(app)") < back.find("oursChosen(app)") and "s.engine.reapplyHomeRole(() -> true)" in back and "openAny(app, 0, null" in back)
check("the lost look writes no state of who may be the home", not re.search(r"HomeState\.(pass|fail|clear|paid|book)\b", part(hook, "public static int lookLost(Context c) {") + back))
check("«تراجع» and the TV's own home taken on our bar are the person's answer", "SetupHook.lostByPerson(app);" in part(host, "void undone() {", "\n") and "lostByPerson(c);" in part(hook, "public static void stockTaken(Context c) {"))
check("the question «تبي تلفزيونك يفتح على UrTV؟» is not asked beside it for a home an update found lost", '&& !"1".equals(t.get("lost"))' in state)

# the settings
flow = part(hook, "// ---- R-1440:", "/** the home's next start says once") + part(main, "// R-1440: our home was the TV's home", "private boolean nudgeIsDoctor;")
check("nothing in the flow touches a setting: no preferences and no clear; its files are the setup's own three", flow and not re.search(r"SharedPreferences|\.clear\(|\.delete\(|deleteFile|ConfigSnapshot", flow)
      and set(re.findall(r"\.put\(([A-Za-z_.]+),", flow)) <= {"HomeLost.FILE", "SetupEngine.HOME_REAPPLIED"}, re.findall(r"\.put\(([A-Za-z_.]+),", flow))

# R-1442: the reports
check("R-1442: every report has the line: the code page, the setup's report and a problem report", "SetupHook.lostLine(c)" in part(state, "static String reportLine(Context c)", "\n") + state and "HomeLost.parse(store.get(HomeLost.FILE)).reportLine()" in rep and "HomeLost.parse(s.get(HomeLost.FILE)).reportLine()" in prob)
check("R-1442: ... also for what only looks like a loss: short starts with no key, a home that kept failing", "SetupHook.lostNote(c, HomeLost.SHORT_STARTS);" in state and "SetupHook.lostNote(c, HomeLost.RESTS);" in read(HOME / "setup/HomeCare.java"))

en = dict(l.split("\t", 1) for l in read(ROOT / "i18n/en/home.tsv").splitlines() if "\t" in l)
words = re.findall(r'S\.t\("([^"]+)"\)', part(main, "private void homeBack() {")) + ["التلفزيون رجع لواجهة المصنع. إعداداتك محفوظة.", "ما اكتملت خطوة الشاشة الرئيسية. إعداداتك محفوظة.", "رجّع تلفزيونك"]
check("the words are in English too, and in the bar", len(words) == 7 and all(w in en for w in words) and all(w in main for w in words), [w for w in words if w not in en])

if not shutil.which("javac"):
    print("SKIP the rule: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f"{n}.java") for n in ("setup/HomeLost", "setup/HomeTrust", "setup/TimeLimit", "setup/ShortStarts", "RoleBootRule", "StockHome")], str(ROOT / "tests/HomeLostRun.java")], check=True)
        for line in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.HomeLostRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines():
            check(line[5:], line.startswith("PASS "))
print("home stays: " + ("ok" if not failed else f"{failed} failed"))
sys.exit(1 if failed else 0)
