#!/usr/bin/env python3
"""R-836: no row of a settings page ends in dots, in the three looks, in Arabic and English, with small and large letters.

1. The rows' own code: the name and the value are one view (RowText) that gives the value the name's line, else the row's whole width under it, and nothing
   there cuts (no «…», no most lines); the first list of the tvOS look, the pages beside the settings and the family lock's list of apps the same.
2. No name and no line of a row ends in dots of its own (a person cannot tell them from a cut).
3. Every row's words, taken from the settings' own lists (SettingsHub.ROWS and each row("…", …) of SettingsActivity with all the values it can have) and
   measured with the app's own font at letter size 1.3 in the narrowest look: at most three lines, so a row stays a row. The ones the old rows cut are named.
Run: python3 tests/settings_rows_whole_test.py   (the measuring needs javac and the fonts, which are not in the repository)
"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
sys.path.insert(0, str(ROOT / "i18n"))
import tr  # noqa: E402

failed = 0


def check(name, ok, detail=""):
    global failed
    print(("ok   " if ok else "FAIL ") + name + ("" if ok else f"  {str(detail)[:1500]}"))
    failed += 0 if ok else 1


def src(p):
    return p.read_text(encoding="utf-8")


st, hub = src(APP / "SettingsActivity.java"), src(APP / "SettingsHub.java")
rowtext = tr.strip_comments(src(APP / "RowText.java")) if (APP / "RowText.java").is_file() else ""
rowfn = st[st.index("    private View row(String label, String value, int icon, final Runnable onClick) {"):].split("\n    }\n")[0]
couch = st[st.index("    private LinearLayout couchCard("):].split("\n    }\n")[0]
CUTS = re.compile(r"setEllipsize|setMaxLines|setSingleLine\(true\)|setLines\(")
check("a row's name and value are RowText in ours and the tvOS look, and in Couch", "new RowText(this, name, " in rowfn and "new RowText(this, name, v, gap, " in couch)
check("RowText: beside the name up to two lines, else under it over the whole width; the row's height follows, nothing is cut",
      "static final int BESIDE = 2;" in rowtext and "under = value.getLineCount() > BESIDE;" in rowtext
      and "value.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), any);" in rowtext and "h += value.getMeasuredHeight();" in rowtext)
for what, code in (("ours and tvOS", rowfn), ("Couch", couch), ("RowText", rowtext or "setEllipsize"), ("the tvOS look's first list", tr.strip_comments(src(APP / "TvosHub.java")))):
    check(f"no line of a row is cut: {what}", not CUTS.search(code), CUTS.findall(code))
par = src(HOME / "ParentalActivity.java")
check("the family lock's list of apps: a long app name takes a second line", not CUTS.search(par[par.index("    private View row(String label, String pkg"):].split("\n    }\n")[0]))
hubcard = src(APP / "YourTvHubActivity.java")
hubcard = hubcard[hubcard.index("    private View card(final String[] w) {"):].split("\n    }\n")[0]
packs = src(APP / "PhotoPacksActivity.java")
packs = packs[packs.index("    private View card(String tag, "):].split("\n    }\n")[0]
look = src(APP / "AppearanceActivity.java")
look = look[look.index("    private View tile(String tag, "):].split("\n    }\n")[0]
check("the pages beside the settings: the line of a window of «تلفزيونك», the name of a photo pack, the name of a look's choice",
      not re.search(r"\bv\.set(Ellipsize|MaxLines|SingleLine)", hubcard) and not CUTS.search(packs) and not CUTS.search(look))

# ---- the rows and every value each can have, from the code
STR = r'"((?:[^"\\]|\\.)*)"'
names = set(re.findall(r'\{"([^"]+)", (?:SEARCH|LANG|PLACE|LOOK|APPS|BUTTONS|PRAY|CONTENT|SAVER|FAMILY|UPDATE|PHOTOS)\}', hub))
TOKEN = re.compile(STR + r"|([?:+(),])|([^\"?:+(),]+)")


def values(expr):
    """every text an expression can give: a choice (a ? b : c) both ways, parts joined with +, a call or a variable as nothing"""
    toks, at = [m.groups() for m in TOKEN.finditer(expr)], 0

    def choice():
        nonlocal at
        first = joined()
        if at < len(toks) and toks[at][1] == "?":
            at += 1
            a = choice()
            at += 1   # the ':'
            return a + choice()
        return first

    def joined():
        nonlocal at
        out = [""]
        while at < len(toks):
            s, op, word = toks[at]
            if op in ("?", ":", ")", ","):
                break
            at += 1
            if op == "(":   # a group, or a call's arguments (their words are not the row's own)
                call = at > 1 and toks[at - 2][2] is not None and toks[at - 2][2].strip() and re.search(r"\w$", toks[at - 2][2].strip())
                inner = choice()
                while at < len(toks) and toks[at][1] == ",":
                    at += 1
                    choice()
                at += 1
                if not call:
                    out = [a + b for a in out for b in inner]
            elif s is not None:
                out = [a + s.replace("\\n", "\n") for a in out]
        return out
    return choice()


rows = {}
for m in re.finditer(r"\brow\(" + STR, st):
    depth, i = 1, m.end()
    part, parts, quoted = "", [], False
    while depth:
        c = st[i]
        if c == '"' and st[i - 1] != "\\":
            quoted = not quoted
        if not quoted:
            depth += (c == "(") - (c == ")")
            if c == "," and depth == 1:
                parts.append(part)
                part = ""
                i += 1
                continue
        part += c
        i += 1
    if len(parts) > 1:
        rows.setdefault(m.group(1), set()).update(v.strip() for v in values(parts[1]) if v.strip())
check(f"the settings' rows are read from the code ({len(names)} names, {len(rows)} rows with {sum(map(len, rows.values()))} lines)", len(names) > 120 and len(rows) > 100 and sum(map(len, rows.values())) > 120)
dots = sorted(n for n in names | set(rows) if n.endswith(("…", "..."))) + sorted(v for r in rows.values() for v in r if v.endswith(("…", "...")))
check("no row's name or line ends in dots of its own", not dots, dots)
names_fn = src(APP / "CouchText.java")
check("a row that lists names (clubs, leagues, markets, shows, parts) says as many as two lines hold and how many more", "static String names(java.util.List<String> v, String sep)" in names_fn
      and st.count("CouchText.names(") == 6 and '"و%s غيرها"' in names_fn and 'S.n("و%s غيرها")' in src(APP / "Words.java"))

# ---- measured
table = {a: e for _, a, e in tr.parse((ROOT / "i18n/en/saver.tsv").read_text(encoding="utf-8"))}


def english(s):
    if s in table:
        return table[s]
    if "، " in s:
        return ", ".join(english(p) for p in s.split("، "))
    return s


scope = dict(re.findall(r'\{"([^"]+)", "(home|saver|both|tv)"\}', hub[hub.index("static final String[][] SCOPES = {"):]))   # where the row shows: said after its value
said = dict(re.findall(r'"(both|tv)"\.equals\(r\[1\]\) \? "([^"]+)"', hub[hub.index("static String scopeWords("):]))
WHERE = {n: said.get(scope.get(n.rstrip(" (")), "") for n in rows}
FONT = ROOT / "android/launcher/src/main/assets/fonts/Thmanyah-Regular.otf"
RUN = '''import java.awt.*; import java.awt.font.*; import java.awt.geom.*; import java.io.*; import java.nio.charset.StandardCharsets; import java.text.*;
public class RowsRun { public static void main(String[] a) throws Exception {
  Font f = Font.createFont(Font.TRUETYPE_FONT, new File(a[0])).deriveFont(Float.parseFloat(a[1])); FontRenderContext c = new FontRenderContext(null, true, true);
  BufferedReader r = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)); PrintStream o = new PrintStream(System.out, true, "UTF-8");
  for (String l; (l = r.readLine()) != null; ) { String[] p = l.split("\\t"); float w = Float.parseFloat(p[0]); AttributedString s = new AttributedString(p[1]); s.addAttribute(TextAttribute.FONT, f);
    LineBreakMeasurer m = new LineBreakMeasurer(s.getIterator(), c); int n = 0; while (m.getPosition() < p[1].length()) { m.nextLayout(w); n++; } o.println(n + "\\t" + Math.round(f.getStringBounds(p[1], c).getWidth())); } } }
'''
if not FONT.is_file() or not shutil.which("javac"):
    print("NOTE the app's fonts or javac are not here: the rows' lines are not measured (the rows wrap whatever their length)")
else:
    # px of a 1920 x 1080 TV: what TvosHub.LIST (860) leaves the words after the padding, the icon and the chevron; ROW_SP 18 at letter size 1.3
    WIDE, GAP, SIZE = 649, 32, 18 * 2 * 1.3
    ask = [(lang, n, v) for lang in ("ar", "en") for n, vs in sorted(rows.items()) for v in sorted(vs)]
    say = {"ar": lambda s: s, "en": english}
    sep = {"ar": "، ", "en": ", "}
    with tempfile.TemporaryDirectory() as d:
        (Path(d) / "RowsRun.java").write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(Path(d) / "RowsRun.java")], capture_output=True)
        check("the measuring compiles", c.returncode == 0, c.stderr.decode()[-500:])

        def lines(texts):
            r = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", d, "RowsRun", str(FONT), str(SIZE)], input="\n".join(f"{w:.0f}\t{t}" for w, t in texts).encode("utf-8"), capture_output=True)
            return [tuple(map(int, l.split("\t"))) for l in r.stdout.decode().split("\n") if l]
        full = [say[lang](v).replace("\n", " ") + (sep[lang] + say[lang](WHERE[n]) if WHERE[n] else "") for lang, n, v in ask]
        name_w = [w for _, w in lines([(9999, say[lang](n)) for lang, n, v in ask])]
        whole = [n for n, _ in lines([(WIDE, t) for t in full])]
        beside = [n for n, _ in lines([(max(60, WIDE - GAP - w), t) for w, t in zip(name_w, full)])]
    cut = sorted({f"{lang} {n}" for (lang, n, v), b, w in zip(ask, beside, name_w) if b > 2})
    print(f"  under the name now, cut with dots before R-836 ({len(cut)}): " + " | ".join(cut))
    check("where a row shows is said with it", len(said) == 2 and sum(bool(w) for w in WHERE.values()) > 60, (said, WHERE))
    long_ = [f"{lang} {n}: {t} ({k})" for (lang, n, v), t, k in zip(ask, full, whole) if k > 3]
    check(f"every line of every row fits in three lines at letter size 1.3 in the narrowest look ({len(ask)} measured)", len(whole) == len(ask) > 240 and not long_, long_)
    big = sorted({f"{lang} {n} ({w})" for (lang, n, v), w in zip(ask, name_w) if w > WIDE})
    check("every row's name is whole on its first line, or wraps to a second", not [b for b in big if int(b.rsplit("(", 1)[1][:-1]) > 2 * WIDE], big)
sys.exit(1 if failed else 0)
