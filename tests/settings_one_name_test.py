#!/usr/bin/env python3
"""R-839: a page has the name of the row that opens it. Every row of the settings is walked: the dialog it opens (its own title, or that of the method it
calls) begins with the row's name, a page of either app has it over it, and a row of tvOS's first screen names the screen it opens. The search still finds
a row by the other word.
    python3 tests/settings_one_name_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def read(p): return p.read_text(encoding="utf-8")


st = read(APP / "SettingsActivity.java")
hub = read(APP / "SettingsHub.java")
th = read(APP / "TvosHub.java")
TITLE = r'(?:setTitle|pick\w*|ask|page)\((?:"\w+", )?(?:home \? HOME_CARD_NAMES\[place\] : |country < 0 \? )?"([^"]*[\u0600-\u06FF][^"]*)"'


def body(method):
    """the text of a method of SettingsActivity, "" when it has none by this name"""
    m = re.search(r"\n    (?:private |public |protected |static |final )*[\w<>\[\].]+ %s\([^\n]*\{[^\n]*" % re.escape(method), st)
    if not m: return ""
    return m.group(0) if m.group(0).rstrip().endswith("}") else st[m.start():st.index("\n    }", m.start())]


def own(line):
    """«المدينة» of «المدينة: …», «الأسواق (حتى ٤)», «اللغة، Language»"""
    return re.split(r"\s*[(:،]", line)[0].strip()


# a row that opens a page of ours: the page's file, and how its title is written there (told which row it was, or always the row's name)
PAGES = {
    "الألوان والإضاءة": (APP / "AppearanceActivity.java", 'text(w("{}"), 28'), "الدوريات كاملة": (APP / "LeaguesActivity.java", 'text(S.t("{}"), 28'),
    "ابدأ من جديد": (APP / "StartActivity.java", '"{0}".equals(getIntent().getStringExtra(SettingsActivity.ROW)) ? "{0}"'),
    "المظهر على الرئيسية": (APP / "LookPanelActivity.java", 'text("{}", CouchStyle.TITLE'), "صور شاشة التوقف": (APP / "PhotoPacksActivity.java", 'text(w("{}"), 28'),
    "ترتيب المفضلة": (HOME / "DockActivity.java", 'page.say(S.t("{}")'), "أسماء المصادر": (HOME / "InputNamesActivity.java", 'page.say(S.t("{}")'),
    "تصفية المواقع": (HOME / "FamilyDnsActivity.java", 'page.title.setText(S.t("{}"))'), "كمّل المشاهدة": (HOME / "WatchNextActivity.java", 'title.setText(S.t("{}")'),
    "تطبيقات مقترحة": (HOME / "SuggestedAppsActivity.java", 'text(S.t("{}"), 30'), "نسخة احتياطية": (HOME / "BackupActivity.java", 'page(S.t("{}"))'),
    "بطاقاتك": (HOME / "CardsActivity.java", 'head(S.t("{}")'), "ترتيب الشاشة": (HOME / "LayoutsActivity.java", 'head(S.t("{}")'), "الوضع البسيط": (HOME / "CleanActivity.java", 'head(S.t("{}")'),
    "تخلّص من واجهة المصنع": (HOME / "setup/FactoryActivity.java", 'page(S.t("{}")'), "أرسل تقرير": (HOME / "Report.java", 'TITLE = S.n("{}")'),
    "الرقابة الأبوية": (HOME / "ParentalActivity.java", ': S.t("{}"), '), "الجديد في التحديث": (HOME / "WhatsNewRule.java", 'NEW_IN = S.n("{} %s")'),
}
for r, f in {"قفل التطبيقات": "ParentalActivity", "أضف صوري من الجوال": "PhoneActivity", "الجوالات المسموح لها": "PhoneActivity", "أرسل ملاحظة عن النسخة التجريبية": "ReportActivity",
             "إعداد تلفزيوني": "setup/SetupActivity", "خلّ UrTV هي الشاشة الرئيسية": "setup/SetupActivity"}.items():
    PAGES[r] = (HOME / f"{f}.java", None)   # one page of several rows: told which one was pressed
lost = []
for r, (f, how) in PAGES.items():
    t = read(f)
    at = st.index(f'row("{r}"')
    told = st[at:min(x for x in (st.find("\n        row(", at + 5), at + 900) if x > 0)]
    ok = how.format(r) in t if how else re.search(r'"%s"\.equals\((?:row|getIntent\(\)\.getStringExtra\("row"\))\) \? S\.t\("%s"\)' % (r, r), t) and re.search(r'open\w+\("%s"\)' % r, told)
    if not ok: lost.append(r)
check(f"the {len(PAGES)} rows that open a page of ours: the row's name is over it", len(PAGES) >= 24 and not lost, lost)
check("a page opened from several rows is told the row by the home's own launch (nothing else of it changes)", st.count("putExtra(ROW, row)") == 4 and 'static final String ROW = "row";' in st, st.count("putExtra(ROW, row)"))

# the dialogs: the title of the first one the row's own code, or a method it calls, puts up
ends = [m.start() for m in re.finditer(r'\n        (?:final |else |if \([^\n]*\) )*(?:row|header)\(', st)]
seen, odd = {}, []
for m in re.finditer(r'\brow\("([^"]+)"', st):
    name = m.group(1)
    text = st[m.start():min(e for e in ends + [m.start() + 1500] if e > m.start())]
    run = text[text.index("run()"):] if "run()" in text else ""
    if name in PAGES or not run: continue
    titles = re.findall(TITLE, run)
    for c in re.findall(r"\b([a-z]\w+)\(", run): titles += re.findall(TITLE, body(c)) if c not in ("run", "render", "row", "conv") else []
    titles = [t for t in titles if t != "اكتب الرمز"]   # the PIN, asked before some rows, is its own
    if not titles: continue
    seen[name] = titles[0]
    if own(titles[0]) != own(name) and not titles[0].startswith(name + " "): odd.append((name, titles[0]))
check(f"the {len(seen)} rows that open a dialog: its title is the row's name", len(seen) >= 50 and not odd, (len(seen), odd))
check("«المدينة»: its first list too (the regions)", 'setTitle(country < 0 ? "المدينة" : Location.COUNTRIES' in st)

# tvOS's first screen: a row that opens a section says its name; «البطاقات», «التطبيقات» and «الريموت والأزرار» open a part of one, and the screen says theirs
rows = re.findall(r'new Row\((\S+?), "([^"]*)", SettingsHub\.(\w+), "([^"]*)"', th)
names = dict(re.findall(r'\{([A-Z]+), "([^"]+)", "[^"]*", null,', hub[hub.index("CATEGORIES = {"):hub.index("\n    };", hub.index("CATEGORIES = {"))]))
shared = [r[1] for r in rows if names[r[2]] != r[1]]
check("tvOS: a row that opens a whole section has the section's name", len(rows) == 13 and shared == ["البطاقات", "التطبيقات", "الريموت والأزرار"], shared)
check("tvOS: over the rows stands the name of the row that opened them, the same as beside them", "at != null ? at.name : screen != null ? SettingsHub.name(screen)" in st and "if (at != null) tvosShow(at.key);" in st
      and "return at != null && at.section.equals(screen) ? at : screen == null ? null : TvosHub.of(screen);" in st)

# the other word still finds the row
WORDS = {"المظهر": "الألوان والإضاءة", "مناظر": "الخلفية", "المناظر": "حزم الآفاق", "دورياتك": "الدوريات كاملة", "المنطقة": "المدينة", "بجانب الساعة": "المحتوى", "dns": "تصفية المواقع",
         "ترتيب التطبيقات المفضلة": "ترتيب المفضلة", "القفل": "الرقابة الأبوية", "الأسهم": "قائمة الأسهم", "الأسواق": "افتح صفحة الأسواق", "المدينة": "المدينة", "الموقع": "المدينة",
         "الجوال": "الجوالات المسموح لها", "تجهيز": "إعداد تلفزيوني", "تحكم من الجوال": "الجوالات المسموح لها"}
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "FindRun.java").write_text('''package sa.urtv.screensaver;
public class FindRun { public static void main(String[] a) throws Exception { java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
  for (String q : a) { StringBuilder b = new StringBuilder(); for (String[] r : SettingsHub.search(q)) b.append(r[0]).append('|'); o.println(b); } } }''', encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "SettingsHub.java"), str(APP / "FocusKey.java"), str(Path(tmp) / "FindRun.java")], check=True, capture_output=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.FindRun", *WORDS], check=True, capture_output=True).stdout.decode("utf-8").split("\n")
    bad = [(q, r, got) for (q, r), got in zip(WORDS.items(), out) if r not in got.split("|")]
    check(f"the search finds the row by its other name too ({len(WORDS)} words)", not bad, bad)
else:
    print("SKIP the search: no javac here")
sys.exit(1 if failed else 0)
