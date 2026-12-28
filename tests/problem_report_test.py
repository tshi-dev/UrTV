"""A setup's trouble, sent to us (docs/PROBLEM-REPORTS.md): only after the person's own yes, nothing about the person in it, once, and never worth a run.

    python3 tests/problem_report_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SETUP = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

src = {n: (SETUP / f"{n}.java").read_text(encoding="utf-8") for n in ("ProblemReport", "ProblemSender", "SetupRunner", "SetupActivity", "SetupHost")}
act, send, run = src["SetupActivity"], src["ProblemSender"], src["SetupRunner"]
check("one address, one place that sends, and it is counted", re.findall(r'"(https?://[^"]+)"', src["ProblemReport"] + send) == ["https://c.urtv.tv/r"] and send.count("openConnection()") == 1 and "NetLog.count(" in send)
check("R-1228 a «no» said while the line opens still stops it: asked again just before the first word", "if (!still.getAsBoolean()) return -1;\n            try (java.io.OutputStream" in send and "now != null && now[0].equals(number)" in send)
check("nothing is kept or sent without the yes", "!ProblemReport.allowed(s)) return;" in send and "ProblemReport.allowed(s) ? ProblemReport.waiting(s) : null" in send and send.count("post(ProblemReport.body(") == 1 and "if (wrong.isEmpty() || !allowed(s)) return false;" in src["ProblemReport"])
go = act[act.index("private void go(final boolean undoIt)"):act.index("private void goAfterPin")]
box = act[act.index("private TextView consentBox()"):act.index("private void reportNumber()")]
check("the setup starts only with the box ticked, whatever button asks for it, and the undo never waits for it", "if (!undoIt && !agreed && !mode.equals(\"wifi\") && (boxShown || !ProblemReport.allowed(new FileStore(this)))) {" in go and go.index("!agreed") < go.index("SetupGate.guard(") and act.count("goAfterPin(") == 2)
check("the box is never ticked by us: only a yes of before, or the person's OK, which also takes it away", re.findall(r"agreed (?:\|)?= ([^;]+);", act) == ['b.getBoolean("agreed")', "ProblemReport.allowed(s)", "!agreed"] and "if (!boxShown) agreed = ProblemReport.allowed(s);" in box)
save = act[act.index("protected void onSaveInstanceState("):][:260]
check("the page made again (the language, a remote that connects) keeps the person's ticks, the box's and the apps' (R-626)", 'if (boxShown) b.putBoolean("agreed", agreed);' in save and 'b.putStringArrayList("picks"' in save
      and act.index('b.getStringArrayList("picks")') < act.index('agreed = b.getBoolean("agreed")') < act.index("        show();\n"))
check("the box stands before the button and says beside it what is sent and what is not", act.index("side.addView(consent, ") < act.index("side.addView(start, ")
      and 'two(S.t("أوافق: إذا تعثّر الإعداد توصلكم تفاصيله"), S.t("نوع التلفزيون وخطوات الإعداد ووين وقف. بدون اسمك ولا حساباتك ولا تطبيقاتك ولا شبكتك، وإذا مشى تمام ما يوصل شي."))' in box)
check("no tick, no start, and why is said in one line over the button (R-692: under it large letters pushed it out of sight)", 'note(S.t("علّم المربع أول، وبعدها نبدأ الإعداد."));' in go and act.index("side.addView(note, ") < act.index("side.addView(start, ") and "start.setAlpha(agreed ? 1f : 0.45f);" in box)
check("no id of the TV, no network, no account is read", not re.search(r"ANDROID_ID|SERIAL|getMacAddress|WifiInfo|SSID|AccountManager|getInstalled|Settings\.Secure", send + src["ProblemReport"]))
check("a report that fails never ends a run, and is not made on the run's or the screen's thread", "} catch (RuntimeException ignored) { }   // a report is never worth a run" in run and "new Thread(() -> ProblemSender.note(app, wrong, whole)" in src["SetupHost"] and "new Thread(() -> {" in send)
doc = (ROOT / "docs/PROBLEM-REPORTS.md").read_text(encoding="utf-8")
log = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
check("the changelog (the release's notes) says the tick as it is: the setup starts only with it, never «asked once»", "مربع مكتوب عليه أوافق، والإعداد ما يبدأ إلا إذا علّمت عليه" in log and "يوصلنا إذا سمحت" not in log and "only if you say yes; asked once" not in log)
check("the docs say it", "c.urtv.tv/r" in doc and "c.urtv.tv/s" in doc and "PROBLEM-REPORTS.md" in (ROOT / "docs/NETWORK.md").read_text(encoding="utf-8"))

if not shutil.which("javac"):
    print("SKIP the rules on a JVM: no javac")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as t:
    pure = [p for p in sorted(SETUP.glob("*.java")) if "import android." not in p.read_text(encoding="utf-8")] + [SETUP.parent / "phone/UpdateRules.java", SETUP.parent / "SuggestedApps.java", SETUP.parent / "ExtrasWords.java", SETUP.parent / "RoleBootRule.java", SETUP.parent / "StockHome.java", SETUP.parent / "GlassStyle.java"]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, *map(str, pure), str(ROOT / "tests/ProblemReportRun.java")], capture_output=True, text=True)
    check("the rules compile", c.returncode == 0, c.stderr[-1500:])
    if c.returncode: sys.exit(1)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", t, "sa.urtv.home.setup.ProblemReportRun"], capture_output=True, text=True, encoding="utf-8", timeout=120)
got = dict(l.split("=", 1) for l in r.stdout.splitlines() if "=" in l)
check("it ran to its end", "cutDone" in got, r.stderr[-900:])
g = lambda k: got.get(k, "?")
check("a setup that went well, or that the person stopped, says nothing", g("good") == "" and g("cancelled") == "", (g("good"), g("cancelled")))
w = g("wrong")
check("what went wrong: the step, the trial, the end, our own code's line", all(x in w for x in ("- failed grants: رفض", "- the remote's trial did not pass|", "- ended: ", "- error: java.lang.IllegalStateException < home.setup.ProblemReportRun.main ")), w)
check("no address, mail, file or an error's own words", not re.search(r"203\.0\.113|mail\.com|fe80|sdcard|secret", w) and w.count("(address)") == 2, w)
check("not asked: nothing kept; no: nothing kept", g("asked") == "false false" and g("notAsked") == "false null" and g("no") == "true false false", (g("asked"), g("notAsked"), g("no")))
t = g("text")
check("the report: the TV, the steps, the trouble at its end; a line of another shape is dropped", t.startswith("UrTV problem report, ") and "|TV: TCL 55 (g10), Android 11 (SDK 30), firmware X|" in t and "grants 0:04 FAILED (رفض)" in t and "- Home trial: NONE" in t and "- ended: " in t and "free words" not in t, t)
check("where the setup wrote its own report, that one; not which apps the person took", "TV: TCL whole" in g("whole") and "Screensaver: another app|" in g("whole") and "Home: another app|" in g("whole") and "person" not in g("whole") and "Extras" not in g("whole") and "- failed grants" in g("whole"), g("whole"))
check("it waits, whole", g("kept") == "true" and g("waiting") == "12345678 true")
check("the body is JSON", g("body") == '{"v":1,"id":"12345678","t":"a\\"b\\\\c\\n d"}', g("body"))
check("no answer: it waits; the service has it: its number is kept for the person", g("later") == "true" and g("sent") == "null 12345678", (g("later"), g("sent")))
check("the same trouble once a day; another one goes", g("again") == "false true true", g("again"))
check("a late answer never takes a newer report", g("newer") == "33333333", g("newer"))
check("switched off: what waits is thrown away", g("off") == "null", g("off"))
check("switched off on a full disk: the old yes is gone all the same, and what waited (R-626)", g("full") == "false null", g("full"))
tick = act[act.index("private final class TickBox"):act.index("private TextView text(")]
check("the tick box while its row has the focus: the focus ink on the focus fill, 3:1 or more in every look (the accent and the dim line are not) (R-627)", g("box") == "true" and g("boxOld") == "false"
      and "isStateful() { return true; }" in tick and "focused ? look.onFocus : on ? fill : line" in tick and "focused ? look.focus | 0xFF000000 : ink" in tick, (g("box"), g("boxOld")))
check("never longer than the service takes", 0 < int(g("long")) <= 12000, g("long"))
check("too long: the first line stays (the service takes nothing without it), and so does what went wrong", g("longHead") == "UrTV problem report, - last|", g("longHead")[:200])
check("Home and the screensaver in words: ours, a home we know, none", g("names") == "Home: ours;Home: com.google.android.tvlauncher;Home: ?;Screensaver: ours;Screensaver: none;- Home: free", g("names"))
check("a «yes» is written only when the setup starts, after the family's PIN; a «no» at once, by anybody", act.count("ProblemReport.choose(") == 2 and "if (!agreed) try { ProblemReport.choose(s, false); }" in box
      and "if (!undoIt && agreed) try { ProblemReport.choose(new FileStore(this), true); }" in act[act.index("private void goAfterPin"):])
check("our app closed in the middle: the step it was in; not without a run to go on, not after the step's end", (g("cutNothing"), g("cut"), g("cutDone")) == ("", "grants", ""), (g("cutNothing"), g("cut"), g("cutDone")))
print("failed" if failed else "ok")
sys.exit(1 if failed else 0)
