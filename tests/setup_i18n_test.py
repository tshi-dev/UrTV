#!/usr/bin/env python3
"""«إعداد تلفزيوني» in English mode (tester GO 178): every fixed Arabic sentence SetupRunner puts on the start, plan, wait and progress
screens is listed in SetupActivity.WORDS (S.n, so i18n/en/setup.tsv must translate it), the Activity shows them through S.tv / the TR hook,
and its own labels go through S.t. Text is laid out with Dir (start gravity and text direction), not a fixed right.   python3 tests/setup_i18n_test.py"""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
D = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
run = (D / "SetupRunner.java").read_text(encoding="utf-8")
act = (D / "SetupActivity.java").read_text(encoding="utf-8")
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


AR = re.compile("[؀-ۿ]")
lit = lambda seg: [m for m in re.findall(r'"((?:[^"\\]|\\.)*)"', seg) if AR.search(m)]
words = set(re.findall(r'S\.n\("((?:[^"\\]|\\.)*)"\)', act[act.index("static final String[] WORDS"):act.index("static final String[] ENDS")]))
need = lit(run[run.index("static String label(String id)"):run.index("/** The start screen")])
need += lit(run[run.index("static List<String> planLines(Preview p, java"):run.index("/** The precheck, then")])
for n in ("PROMPT_LINE", "PROMPT_LATE", "NOT_STARTED"):
    need += lit(re.search(n + r" = (.*?);\n", run).group(1))
need.append("".join(re.findall(r'"((?:[^"\\]|\\.)*)"', re.search(r"WIFI_ASK_TEXT = (.*?);\n", run, re.S).group(1))))
interrupted = re.search(r'String why = "(انقطعت هذه الخطوة.*?)";', run).group(1)
need += re.split(r"(?<=\.) ", interrupted)
check("recovery notifies the setup screen and updates the visible Home notice",
      "SetupRunner.get().changed();" in (D / "SetupRecovery.java").read_text(encoding="utf-8")
      and "homeNotice.setText(digits(SetupRunner.homeNotice(r.steps(), new FileStore(this), TR)))" in act)
missing = [w for w in need if w not in words]
check("every fixed sentence of SetupRunner's labels, plan, extras line and prompt/Wi-Fi texts is in SetupActivity.WORDS", not missing, missing[:3])
check("the screen shows them through the table", all(x in act for x in ("S.tv(SetupRunner.label(", "S.tv(SetupRunner.PROMPT_LATE)", "S.tv(SetupRunner.PROMPT_LINE)",
      "S.tv(SetupRunner.WIFI_ASK_TEXT)", "SetupRunner.planLines(p, TR)", "TR.apply(a.why)", "say(S.tv(e.text)")))
body = act[act.index("private void buildStart"):act.index("private void buildDone")]
bare = [l.strip() for l in body.splitlines() if re.search(r'(text|button|say)\([^S\n]*"[^"]*[؀-ۿ]', l) and "S.t" not in l]
check("no Arabic literal of the start, plan, progress or wait screens is shown without S.t", not bare, bare[:3])
check("the layout follows the language (Dir): text start gravity and direction", "t.setGravity(Dir.start())" in act and "t.setTextDirection(Dir.text())" in act)
# R-672: what a person reads has no « » or “ ”, and nothing is «completed» or «continued» in stiff words; the button «كمّل» stays
RESCUE = ROOT / "android/rescue/src/main/java/sa/urtv/home/setup"
KEEP = {"OldWords.java", "SetupReport.java", "AdbClient.java", "WizardHome.java"}   # what an older version wrote, the reports' and the log's English lines
STIFF = re.compile("يكمل|نكمل|كملت|كمّلنا|كتمل|لإكمال|استكمال|أكمل|تكمل|يُستأنف")
bad = []
for p in sorted(D.glob("*.java")) + sorted(RESCUE.glob("*.java")):
    if p.name in KEEP: continue
    for l in p.read_text(encoding="utf-8").splitlines():
        if l.strip().startswith(("*", "/*", "//")): continue
        for s in lit(re.sub(r"\s//[^\"]*$", "", l)):
            if re.search("[«»“”]", s) and "not started" not in s or STIFF.search(s): bad.append(p.name + ": " + s[:80])
check("R-672: no « », no “ ” and no stiff «complete» words in any sentence of the setup and the rescue app", not bad, bad[:4])
table = [l for l in (ROOT / "i18n/en/setup.tsv").read_text(encoding="utf-8").splitlines() if "\t" in l and not l.startswith("#")]
bad = [l[:90] for l in table if re.search('[«»“”"]', l) or STIFF.search(l) or re.search(r"\b(carr(y|ies) on|goes on|is being continued|completed?)\b", l, re.I)]
check("R-672: ... and in the table, both sides", len(table) > 200 and not bad, bad[:4])
# R-703: why it stopped before any change (the gates: the checks and the backup) is shown on the page, so it is in the table, in plain words
eng, prep = (D / "SetupEngine.java").read_text(encoding="utf-8"), (D / "SetupPrep.java").read_text(encoding="utf-8")
part = lambda src, head: src[src.index(head):].split("\n    }\n")[0]
gates = lit("\n".join(re.findall(r"failed\((.*?)\);", part(eng, "    Result precheck() throws") + part(prep, "    SetupEngine.Result backup() throws")))) + lit(re.search(r"NOT_A_TV = (.*?);\n", eng).group(1))
ends = set(re.findall(r'S\.n\("((?:[^"\\]|\\.)*)"\)', act[act.index("static final String[] STOPS"):act.index("static final String[] ENDS")]))
gates = [g for g in gates if len(g) > 20]
check("R-703: every reason of a stop before any change is in SetupActivity.STOPS, with no technical word", len(gates) >= 4 and not [g for g in gates if g not in ends or "leanback" in g], [g for g in gates if g not in ends][:3])
check("R-703: a box that is no Android TV gets Android's own choice of a home there, not a start that ends the same way",
      "if (noTv) SetupGate.guard(SetupActivity.this, () -> homeSettings(), () -> { }); else go(false);" in act and "Settings.ACTION_HOME_SETTINGS, android.provider.Settings.ACTION_SETTINGS}" in act and "phones |= SetupEngine.NOT_A_TV.equals(s.reason);" in act)
# R-1041: the page of the run. What every setup shows is in plain words and in the table, an English screen gets no Arabic line, and the TV's settings never come over the page unsaid
mea, twk = (D / "SetupMeasure.java").read_text(encoding="utf-8"), (D / "SetupTweaks.java").read_text(encoding="utf-8")
every = lit(re.search(r"QUICK = (.*?);", mea).group(1)) + lit(re.search(r"ENOUGH_SPACE = (.*?);\n", twk).group(1)) + lit(re.search(r"HOME_KEY_TRY = (.*?);\n", eng).group(1))
check("R-1041: the lines every setup shows are in the table, with no number and no bracket", len(every) == 4 and all(w in words for w in every) and not re.search(r"[0-9()]|ميغابايت", " ".join(every)), every)
check("R-1041: ... and an English screen shows no Arabic line of the run", "m.doing = lines.isEmpty() ? \"\" : digits(doing(" in act and "S.en() && said.matches(" in part(act, "    private static String doing(String line)"))
protect = lit(re.search(r"PROTECT_LINE = (.*?);\n", (D / "SetupInstall.java").read_text(encoding="utf-8")).group(1))
check("R-1041: ... but the line that asks the person for something (Play Protect) is in the table", len(protect) == 1 and protect[0] in words)
rep, say = part(run, "    static SetupEngine.Result report(Context c) throws"), part(eng, "    private void sayHomeKeyTry() throws")
kept = eng[eng.index("if (KEEP_STOCK_ON) {   // ours holds Home"):]
check("R-1041: the try of the Home button is said, and can be read, while the setup's page is still in front: before the switch presses Home, before the watch is tried, before the report",
      0 < say.index("out.line(HOME_KEY_TRY)") < say.index("HOME_KEY_SAID_MS") and 0 < rep.index("HOME_KEY_TRY") < rep.index("HOME_KEY_SAID_MS") < rep.index("new SetupReport(")
      and kept.index("sayHomeKeyTry();") < kept.index("KEYCODE_HOME") and eng.index("if (watchOk) sayHomeKeyTry();") < eng.index("if (watchOk && boundWithin(") and int(re.search(r"HOME_KEY_SAID_MS = (\d+)", eng).group(1)) >= 2500)
sys.exit(1 if failed else 0)
