#!/usr/bin/env python3
"""R-1850: whatever the setup says about a step that did not finish is said in the person's language and in plain words. Every fixed sentence the steps can end with
(failed, skipped, a refusal of the factory page) is read from the sources; SetupWords.java itself (compiled here) turns it into what the page shows, and each sentence of that
is in the table. No code of Android's installer, no bracket of Latin letters, no word only a developer knows.   python3 tests/setup_reasons_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
D = ROOT / "android/launcher/src/main/java/sa/urtv/home/setup"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


AR = re.compile("[؀-ۿ]")
STR = r'"((?:[^"\\]|\\.)*)"'
src = {p.stem: p.read_text(encoding="utf-8") for p in sorted(D.glob("*.java"))}
const = {}
for name, text in src.items():
    for k, v in re.findall(r"\b([A-Z][A-Z_]+) = ((?:" + STR + r"(?:\s*\+\s*)?)+)", text) and [(m.group(1), m.group(2)) for m in re.finditer(r"\b([A-Z][A-Z_]+) = ((?:\"(?:[^\"\\]|\\.)*\"(?:\s*\+\s*)?)+)", text)]:
        const[(name, k)] = "".join(re.findall(STR, v))


def args(text, at):
    """the text between the bracket that opens at `at` and the one that closes it (strings are stepped over)"""
    depth, i = 0, at
    while i < len(text):
        c = text[i]
        if c == '"':
            i += 1
            while text[i] != '"': i += 2 if text[i] == "\\" else 1
        elif c == "(": depth += 1
        elif c == ")":
            depth -= 1
            if depth == 0: return text[at + 1:i]
        i += 1
    raise ValueError(text[at:at + 60])


def values(expr, own):
    """what an expression of strings can be: each arm of a choice, a value of the TV's as «XX»"""
    expr = expr.strip()
    out = [""]
    for part in re.split(r"\s*\+\s*(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", expr):
        part = part.strip()
        m = re.fullmatch(STR, part)
        if m: v = m.group(1).replace('\\"', '"').replace("\\n", "\n")
        elif re.fullmatch(r"(?:\w+\.)?[A-Z][A-Z_]+", part):
            cls, _, k = part.rpartition(".")
            v = const.get((cls or own, k), None)
            if v is None: v = "XX"
        else: v = "XX"
        out = [o + v for o in out]
    return out


reasons = {}
for name in ("SetupInstall", "SetupEngine", "SetupCommunity", "SetupPrep", "HomeTrial"):
    text = re.sub(r"(?m)^\s*(?:\*|//|/\*).*$", "", src[name])
    for m in re.finditer(r"\b(?:failed|skipped|problems\.add|new FactoryOffer|new (?:SetupEngine\.)?Result|abort|said)(\()", text):
        a = args(text, m.start(1))
        if m.group(0) in ("abort(", "said(", "failed(") and "," in a and name in ("SetupEngine", "HomeTrial"):   # the reason is one of several values
            if m.group(0) == "said(" and not re.match(r"c, SetupEngine\.Status\.(FAILED|SKIPPED),", a): continue
            a = " : ".join(x for x in re.split(r",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", a) if '"' in x or re.search(r"[A-Z]_[A-Z]|OWED|BACK", x)) if m.group(0) != "failed(" or name == "HomeTrial" else a
        if "Result(" in m.group(0):
            if not re.match(r"(?:SetupEngine\.)?Status\.(FAILED|SKIPPED),", a): continue
            a = a.split(",", 1)[1]
        if m.group(0).startswith("new FactoryOffer"): a = re.split(r",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", a)[0]
        arms = re.split(r"\s[?:]\s(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", a)
        for arm in arms:
            for v in values(arm, name):
                v = re.sub(r"^(?:XX)? |XX$", "", v) if m.group(0) in ("abort(", "failed(") and (v[:3] in ("XX ",) or v[0] == " " or m.group(0) == "abort(") else v   # what is added there is a sentence of ours, read by itself
                if AR.search(v): reasons.setdefault(v, name)
check("the sources give the sentences (the reading here did not go blind)", len(reasons) > 60, len(reasons))
if not shutil.which("javac"):
    print("SKIP the rule: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "R.java").write_text("""package sa.urtv.home.setup;
public class R { public static void main(String[] a) throws Exception {
  java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
  for (String l : new String(System.in.readAllBytes(), "UTF-8").split("\\u0001")) o.print(String.join("\\u0002", SetupWords.parts(l)) + "\\u0001"); } }
""", encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(D / "SetupWords.java"), str(Path(tmp) / "R.java")], capture_output=True, text=True)
    check("SetupWords compiles without Android", r.returncode == 0, r.stderr[-400:])
    said = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.R"], input="\1".join(reasons), capture_output=True, text=True, encoding="utf-8").stdout.split("\1")[:-1]
table = {}
for f in (ROOT / "i18n/en").glob("*.tsv"):
    for l in f.read_text(encoding="utf-8").splitlines():
        if "\t" in l and not l.startswith("#"): table.update([l.split("\t")[:2]])
check("every reason has an answer", len(said) == len(reasons), (len(said), len(reasons)))
lost, hard = [], []
for (was, where), now in zip(reasons.items(), said):
    parts = now.split("\2")
    if was in table: parts = [was]
    for p in parts:
        if p not in table: lost.append(where + ": " + p)
        if re.search(r"XX|[(\[]\s*\w*[a-z_]{3}|hung|dead-man|UAD|WebView ?\(", p): hard.append(where + ": " + p)
if "-v" in sys.argv: print("\n".join(sorted(set(lost))) + "\n---- hard\n" + "\n".join(sorted(set(hard))))
check("each sentence of a step that did not finish is in the table (an English screen shows no Arabic line)", not lost, (len(set(lost)), lost[:3]))
check("... and holds nothing of the TV's own output and no developer's word", not hard, (len(set(hard)), hard[:3]))
act, fac, run = src["SetupActivity"], src["FactoryActivity"], src["SetupRunner"]
check("the pages show the reasons through it, and the report keeps the step's own words",
      "SetupWords.parts(" in run[run.index("static String said("):][:900] and "S.tv(res.message)" not in fac and "S.tv(reason)" not in fac and "SetupRunner.said(" in fac
      and "S.tv(s.reason)" not in act and "S.tv(r.message)" not in act and "SetupWords" not in src["SetupReport"])
sys.exit(1 if failed else 0)
