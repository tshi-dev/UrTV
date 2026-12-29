#!/usr/bin/env python3
"""The setup's end page and its trial page (R-1001 to R-1005, found on fake TVs of Android 8 to 14, 25 Dec 2026): the page names the home that Home opens, also on Android 8 and 9 where Android
names the TV's own; an add-on that is away for a moment or not needed is no alarm; the rows follow what is true when the page comes back; only the ticked apps missing is a setup that is
done; one floor for the WebView everywhere; the trial's square is a whole white one.   python3 tests/setup_end_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
D = H / "setup"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def body(src, head):
    return src.split(head, 1)[1].split("\n    }\n", 1)[0] if head in src else ""


act, hook, trial, eng = ((D / f"{n}.java").read_text(encoding="utf-8") for n in ("SetupActivity", "SetupHook", "TrialActivity", "SetupEngine"))
end = body(act, "private final class EndLook implements Runnable {")
check("R-1001: the end page reads its facts on a thread, never with the page", "SetupHook.endFacts(app);" in end and '"end-facts").start();' in end and end.index("new Thread(") < end.index("SetupHook.endFacts(app);") and act.count("SetupHook.endFacts(") == 1)
check("R-1001: the page's first sentence and its home row ask more than Android's name for Home", "named = SetupHook.oursIsDefault(this), wanted = SetupHook.oursWanted(this), ours = named || wanted;" in act and "f.ours(missed)" in end and "oursIsDefault" not in end)
check("R-1001: looked at again while the page is in front, and at once when it comes back", "left > 0 ? 1000 : 5000" in end and "!resumedNow" in end and "if (endLook != null) endLook.run();" in body(act, "@Override protected void onResume() {")
      and "RESULT_RECHECK = 10;" in act and "endLook = null;" in body(act, "private void clear() {"))
check("R-1001: the apps' row is one of them (the rescue may have given all back)", "apps.setText(f.off == 0 ?" in end and "stillOff(c)" in body(hook, "static EndFacts endFacts(Context c) {") and "A11yHeal.listed(c)" in body(hook, "static EndFacts endFacts(Context c) {") and "getApplicationInfo(p, 0).enabled) n++;" in body(hook, "private static int stillOff(Context c) {"))
check("R-1001: «كل شي اشتغل» never stands beside an add-on that stopped", 'fine.setText(stopped && (ours || f.wanted) ? S.t("باقي شي واحد: ' in end and ": fineWords);" in end)
check("R-1002: one floor for the WebView: the setup's, the computer's and the page's own test say 58", "MIN_WEBVIEW = 58" in eng and re.search(r"^MIN_WEBVIEW = 58$", (ROOT / "optimize/precheck.py").read_text(encoding="utf-8"), re.M)
      and "chrome58.tsv" in (ROOT / "tests/old_webview.test.mjs").read_text(encoding="utf-8"))
grid = body(trial, "private final class Grid extends View {")
two = act[act.index("LinearLayout both = row();"):act.index("add(both, dp(8));")]
check("R-1393: the end page's two buttons are of one width, the gap between them in the middle", "both.addView(ok, share(1, " in two and "both.addView(undo, share(1, dp(12)));" in two and "1.3f :" not in two)
check("R-1003: the trial's square is a whole white one, bigger, with no line round it", "Style.STROKE" not in trial and "here ? Color.WHITE : gold ? GOLD : REST" in grid and "x - grow, y - grow, x + w + grow, y + w + grow" in grid)
check("R-1003: on the gold square the gold stays, with dark ink on it", "if (!here || !gold) continue;" in grid and "p.setColor(INK);" in grid)
check("R-1003: the words say the same square, in both languages", 'S.t("حرّك المربع الأبيض للمربع الذهبي، واضغط اختيار.")' in trial and "Move the white square to the gold square" in (ROOT / "i18n/en/setup.tsv").read_text(encoding="utf-8") and "الإطار الأبيض" not in trial)
check("R-1003: a person who listens hears where the gold square is after every key", "grid.say();" in body(trial, "@Override public boolean dispatchKeyEvent(KeyEvent e) {") and all(w in grid for w in ("فوق", "تحت", "يسار", "يمين", "announceForAccessibility(w)")))
check("R-1004: the apps that did not come can be tried again, behind the family's PIN", 'stateOf(steps, "extras") == SetupRunner.State.FAILED' in act and "SetupGate.guard(SetupActivity.this, () -> startActivity(new android.content.Intent(SetupActivity.this, sa.urtv.home.SuggestedAppsActivity.class))" in act)
check("R-1005: no package name and no word about another maker's TV on the progress page; «٠» chosen apps is not said",
      'out.line("جهّزنا " + p' not in (D / "SetupTweaks.java").read_text(encoding="utf-8") and "ليس تلفزيون TCL" not in (D / "SetupPrep.java").read_text(encoding="utf-8") and "summary.setVisibility(n == 0 ? View.GONE : View.VISIBLE);" in act)

side = (D / "SideCol.java").read_text(encoding="utf-8")
check("R-1006: the plan's «ابدأ» and «إلغاء» stand under what scrolls, whole at any font; the scroll alone gives way", "SideCol.foot(side, both);" in act and "side.addView(both" not in act
      and "s.setLayoutParams(new LinearLayout.LayoutParams(-1, -2, 1f));" in side and "side.addView(button, p);" in side)

if not shutil.which("javac"):
    print("SKIP the facts on a JVM: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:   # SideCol itself, run over a few small view classes
    for part in (ROOT / "tests/SideColStubs.txt").read_text(encoding="utf-8").split("=== ")[1:]:
        name, src = part.split("\n", 1)
        (Path(tmp) / name).parent.mkdir(parents=True, exist_ok=True)
        (Path(tmp) / name).write_text(src, encoding="utf-8")
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, sorted(Path(tmp).rglob("*.java"))), str(D / "SideCol.java"), str(ROOT / "tests/SideColRun.java")], capture_output=True, text=True)
    r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.SideColRun"], capture_output=True, text=True, timeout=60) if c.returncode == 0 else c
    check("R-1006: run: the plan's column takes its buttons at the foot without a crash, the scroll and its arrow stay above them", "foot ran children=2 last=True first=True".lower() in r.stdout.lower(), r.stdout + r.stderr[-900:])
    check("R-1006: run: what scrolls gives way when the column is short, the buttons never do and never scroll", "gives scrolls=true weight=1.0 button=0.0 buttonScrolls=false" in r.stdout, r.stdout + r.stderr[-300:])
with tempfile.TemporaryDirectory() as tmp:
    pure = [p for p in sorted(D.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [H / "phone/UpdateRules.java"] + [H / f"{n}.java" for n in ("SuggestedApps", "ExtrasWords", "RoleBootRule", "StockHome")]
    stub = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, pure), str(ROOT / "tests/EndFactsRun.java")], capture_output=True, text=True)
    check("the end page's facts compile", stub.returncode == 0, stub.stderr[-1500:])
    if stub.returncode:
        sys.exit(1)
    run = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.EndFactsRun", *(re.search(r'if \(web < ' + w + r'\) return skipped\((.+)\);', eng).group(1) for w in ("MIN_WEBVIEW", "0"))], capture_output=True, text=True, timeout=120, encoding="utf-8")
g = {l.split(" ", 1)[0]: l.split(" ", 1)[1] for l in run.stdout.splitlines() if " " in l}
for key, want, words in (
        ("android8", "true/false", "Android 8 and 9: Android names the TV's own home, the add-on runs: Home opens ours, and the page says so"),
        ("android8-blink", "true/false", "... the add-on away for three looks (a screen reader, a slow TV): no alarm, the same home"),
        ("android8-stopped", "false/true", "... away for good: Home opens the TV's own, and the page says the add-on stopped"),
        ("android8-off", "false/true false/false", "... taken off in the TV's settings: the same"),
        ("stock", "false/false false/false", "the TV's own home is the home by choice: no word about the add-on, however long"),
        ("named-blink", "true/false", "Android names ours, the add-on away for a moment: no alarm"),
        ("named-stopped", "true/true", "... on in the list and away for good: said"),
        ("named-not-needed", "true/false", "... installed, never turned on and not needed: no alarm beside «كل شي اشتغل»"),
        ("no-addon", "true/false", "no add-on on the TV: nothing said of it"),
        ("webview", "true false false", "R-1002: «waiting for an update» only for the reason that asks for one, not for a TV that did not say its version"),
        ("back", "0", "it came back: the count starts again"),
        ("loop", "0" * 32, "R-1385: on no TV does the page build itself again while nothing changes (it did every second where Home is meant to be ours, Android names another and the add-on is off)"),
        ("turned", "1 2 0 2", "... the add-on turned on: the page follows at the second look that says so; one look alone moves nothing"),
        ("ends", "fine/true/0 fine/false/1 bad/false/2 bad/false/2 fine/false/2 fine/false/1", "R-1004: only the ticked apps failed: the setup is done, with a word about them; any other step that failed stays «ما خلصنا»")):
    check(words, g.get(key) == want, g.get(key, run.stderr[-600:]))
print("\nall end page checks passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
