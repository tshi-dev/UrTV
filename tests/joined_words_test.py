#!/usr/bin/env python3
"""4.4 (the emulator matrix: 11 lines of the English settings were Arabic): a row's value was cut («متوقف، أقرب مباريات الأسبوع» after its state word) or
joined to where the row shows («الأيام والدوريات، وفرقك أولاً، كل التلفزيون») before it was put into English, and a piece of an entry has no entry.
Here every value a settings row can have is worked out from the source (row("name", VALUE, …): both sides of a «?», every part of a «+», the strings the
settings' own methods return, String.format's words; what is not a string there is a number), goes through CouchText.rowValue as the screen sends it, with
each place a row can show, and must come out with no Arabic letter. In Arabic the same call gives the words as they always were.
And no other join is translated after it was made: tx(), conv() and Words.of() of a «+» are only the ones listed.
    python3 tests/joined_words_test.py   (needs javac)"""
import itertools
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
sys.path.insert(0, str(ROOT / "i18n"))
import tr  # noqa: E402

failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


AR = re.compile("[ء-ي]{2}")
STR = r'"(?:[^"\\\n]|\\.)*"'
OPEN, CLOSE = "([{", ")]}"
src = {f.name: tr.strip_comments(f.read_text(encoding="utf-8")) for f in APP.glob("*.java")}
st = src["SettingsActivity.java"]


def split(e, seps):
    """e cut at its top-level separators (outside strings and brackets)"""
    out, depth, i, last = [], 0, 0, 0
    while i < len(e):
        c = e[i]
        if c in "\"'":
            m = re.compile(STR if c == '"' else r"'(?:[^'\\]|\\.)*'").match(e, i)
            i = m.end() if m else i + 1
            continue
        depth += (c in OPEN) - (c in CLOSE)
        if depth == 0 and c in seps:
            out.append(e[last:i]); last = i + 1
        i += 1
    return out + [e[last:]]


def args(text, at):
    """the arguments of the call whose bracket opens at `at`"""
    depth, i = 0, at
    while True:
        c = text[i]
        if c == '"':
            i = re.compile(STR).match(text, i).end(); continue
        if c == "'":
            i = re.compile(r"'(?:[^'\\]|\\.)*'").match(text, i).end(); continue
        depth += (c in OPEN) - (c in CLOSE)
        i += 1
        if depth == 0:
            return split(text[at + 1:i - 1], ",")


def body(cls, name):
    """what a method that gives a String returns, null when it is not ours"""
    text = src.get(cls + ".java", "") if cls else st
    m = re.search(r"\bString " + re.escape(name) + r"\([^)]*\) *(?:throws \w+ *)?\{", text)
    if not m:
        return None
    depth, i = 1, m.end()
    while depth:
        if text[i] == '"':
            i = re.compile(STR).match(text, i).end(); continue
        depth += (text[i] == "{") - (text[i] == "}")
        i += 1
    return text[m.end():i]


CAP = 400


def values(e, scope, depth=0):
    """every string the expression can be; a number stands for what is not a string here"""
    e = e.strip()
    while e.startswith("(") and len(args(e, 0)) == 1 and e.endswith(")") and split(e, "?+") == [e] and not re.match(r"\(\w+\)", e):
        e = e[1:-1].strip()
    q = split(e, "?")
    if len(q) > 1:
        rest = e[len(q[0]) + 1:]
        # the ":" of this "?": the first one at the top level with no "?" of its own before it
        parts, open_, at = split(rest, ":"), 0, 0
        for k, p in enumerate(parts):
            open_ += len(split(p, "?")) - 1
            at += len(p) + 1
            if open_ == k:
                break
        return (values(rest[:at - 1], scope, depth) | values(rest[at:], scope, depth))
    plus = [p for p in split(e, "+")]
    if len(plus) > 1:
        sets = [values(p, scope, depth) for p in plus]
        return {"".join(x) for x in itertools.islice(itertools.product(*sets), CAP)}
    if re.fullmatch(STR, e):
        return {tr.java_unescape(e[1:-1])}
    m = re.match(r"String\.format\(", e)
    if m:
        a = args(e, m.end() - 1)
        a = [x for x in a if "Locale" not in x]
        return {re.sub(r"%\d*\$?[sd]", "7", v) for v in values(a[0], scope, depth)}
    m = re.fullmatch(r"(?:(\w+)\.)?(\w+)\(.*\)", e, re.S)
    if m and depth < 4:
        b = body(m.group(1) if m.group(1) and m.group(1)[0].isupper() else "Prefs" if m.group(1) == "prefs" else None, m.group(2))
        if b:
            out = set()
            for r in re.finditer(r"\breturn\s", b):
                x = split(b[r.end():], ";")[0]
                out |= values(x, b[:r.start()], depth + 1)
            return out or {"7"}
    if re.fullmatch(r"[a-z]\w*", e) and depth < 6:   # a local: what it was given last before here
        got = [split(scope[m.end():], ";")[0] for m in re.finditer(r"\bString " + e + r" = ", scope)]
        if got:
            return values(got[-1], scope, depth + 1)
    return {"7"}


rows, seen = [], 0
for m in re.finditer(r"\brow\(", st):
    a = args(st, m.end() - 1)
    if len(a) < 3 or a[0].strip().startswith("String "):
        continue
    seen += 1
    start = max(st.rfind("\n    private ", 0, m.start()), st.rfind("\n    protected ", 0, m.start()), 0)
    for v in values(a[1], st[start:m.start()]):
        if AR.search(v):
            rows.append(v)
rows = sorted(set(rows))
scopes = sorted(set(re.findall(r'"([^"]*[ء-ي][^"]*)"', src["SettingsHub.java"][src["SettingsHub.java"].index("static String scopeWords"):].split("\n    }\n")[0])))
check(f"the settings' rows were read ({seen} rows, {len(rows)} different Arabic values, {len(scopes)} places)", seen > 100 and len(rows) > 150 and len(scopes) == 2, (seen, len(rows), scopes))
for v in ("متوقف، أقرب مباريات الأسبوع", "مفعّل، ملاحظة صغيرة وقت تبدأ مباراة فريقك", "الأيام والدوريات، وفرقك أولاً"):
    check(f"…the reported «{v}» among them", v in rows, "")

RUN = r'''package sa.urtv.screensaver;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.UnaryOperator;
public final class JoinedRun {
    public static void main(String[] a) throws Exception {
        final Map<String, String> table = new HashMap<>();
        try (java.util.stream.Stream<Path> files = Files.list(Paths.get(a[0]))) {
            for (Path f : (Iterable<Path>) files.sorted()::iterator) if (f.toString().endsWith(".tsv")) Tr.parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8), table);
        }
        final WordMatch m = new WordMatch(new WordMatch.Table() {
            @Override public String en(String ar, Object... x) { return !table.containsKey(ar) || table.get(ar).equals(ar) ? null : Tr.t(Tr.EN, table, ar, x); }
            @Override public String name(String ar) { return Places.name(ar); }
        }, Files.readAllLines(Paths.get(a[1]), StandardCharsets.UTF_8).toArray(new String[0]));
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(Paths.get(a[2]), StandardCharsets.UTF_8)) {
            String[] p = line.split("\t", -1);
            boolean on = OnOff.state(p[0]) >= 0;
            out.append(CouchText.rowValue(p[0], on, p[1], m::of, ", ")).append('\t').append(CouchText.rowValue(p[0], on, p[1], UnaryOperator.identity(), "، ")).append('\t').append(CouchText.rowValue(p[0], false, p[1], m::of, ", ")).append('\n');
        }
        Files.write(Paths.get(a[3]), out.toString().getBytes(StandardCharsets.UTF_8));
    }
}
'''
if not shutil.which("javac"):
    print("SKIP the JVM part: no javac here")
else:
    words = src["Words.java"]
    pats = [ar for _, ar in tr.java_literals((APP / "Words.java").read_text(encoding="utf-8").split("static final String[] PATTERNS")[1].split("private static volatile WordMatch match;")[0])]
    cases = [(v.replace("\n", " "), s) for v in rows for s in [""] + scopes]
    with tempfile.TemporaryDirectory() as d:
        d = Path(d)
        (d / "JoinedRun.java").write_text(RUN, encoding="utf-8")
        (d / "p.txt").write_text("\n".join(pats) + "\n", encoding="utf-8")
        (d / "in.txt").write_text("".join(f"{v}\t{s}\n" for v, s in cases), encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(d)] + [str(APP / f) for f in ("Tr.java", "WordMatch.java", "Places.java", "Cities.java", "DigitsText.java", "CouchText.java", "OnOff.java")]
                           + [str(d / "JoinedRun.java")], capture_output=True)
        check("CouchText.rowValue and WordMatch compile as plain Java", c.returncode == 0, c.stderr.decode()[-600:])
        r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", str(d), "sa.urtv.screensaver.JoinedRun", str(ROOT / "i18n/en"), str(d / "p.txt"), str(d / "in.txt"), str(d / "out.txt")], capture_output=True)
        check("the JVM run", r.returncode == 0, r.stderr.decode()[-600:])
        got = [l.split("\t") for l in (d / "out.txt").read_text(encoding="utf-8").splitlines()] if r.returncode == 0 else []
    left = sorted({f"{v} + {s!r} -> {g[0]}" for (v, s), g in zip(cases, got) if AR.search(g[0])})
    check(f"every value of every row, wherever it shows, is English whole ({len(cases)} cases)", got and not left, f"{len(left)}: {left[:12]}")
    left = sorted({f"{v} + {s!r} -> {g[2]}" for (v, s), g in zip(cases, got) if AR.search(g[2])})
    check("…and in the other form of the settings, where the state word stays", got and not left, f"{len(left)}: {left[:8]}")

    def arabic(v, s):   # couchRow as it was: the state word and its mark go, the place after «، »
        w = re.match(r"[^ ·•،,]*", v)
        if w.group(0) in re.findall(r'"([^"]+)"', src["OnOff.java"].split("ON = {")[1].split("ON_WORD")[0]):
            v = re.sub(r"^[·•،: ]+", "", v[w.end():].strip())
            if v.startswith("(") and v.endswith(")"):
                v = v[1:-1].strip()
        return "، ".join(x for x in (v, s) if x) or "null"
    diff = [(v, s, g[1], arabic(v, s)) for (v, s), g in zip(cases, got) if g[1] != arabic(v, s)]
    check("in Arabic every one is what it was", got and not diff, diff[:3])

# ---- the source: nothing is joined and then translated, but these (each a pattern of its own in the table)
row = st[st.index("private LinearLayout couchRow("):].split("\n    }\n")[0]
check("couchRow gives the value, its state and its place apart to CouchText.rowValue", "CouchText.rowValue(value, state >= 0, where, s -> String.valueOf(tx(s)), S.sep())" in row and "tx(val)" not in row, "")
check("…and so does the other form's row()", "CouchText.rowValue(value, false, where, s -> noConv ? Words.of(s) : conv(s), S.sep())" in st, "")
joins = []
for f, text in src.items():
    for m in re.finditer(r"(?<![\w.])(?:tx|conv|Words\.of)\(", text):
        a = args(text, m.end() - 1)
        if len(a) == 1 and len(split(a[0], "+")) > 1 and re.search(r'"، ?"|"، |، "', a[0]):
            joins.append(f"{f}: {a[0].strip()[:90]}")
KNOWN = 0
check("no text is joined with «، » inside the call that translates it", len(joins) <= KNOWN, joins[:8])
sys.exit(1 if failed else 0)
