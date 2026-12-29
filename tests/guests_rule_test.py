#!/usr/bin/env python3
"""4.5 «وضع الضيوف»: GuestsRule is the one place where what a guest may see is decided. This test gathers, FROM THE CODE, every card, every word of the pages' address, every
page of our apps, every button of the top row, every row of the control centre, everything the phone may ask of the TV, every notice and every alarm, and fails when one of them
has no line there: whoever adds one decides it. Then the rule itself is run: an address stripped of everything of the family, the morning's question, the PIN's targets.
Run: python3 tests/guests_rule_test.py"""
import base64
import glob
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: Path(p).read_text(encoding="utf-8")
def code(p):   # the code without its comments
    s = re.sub(r"/\*.*?\*/", "", read(p), flags=re.S)
    return re.sub(r"(?m)(^|[\s;{})])//.*$", r"\1", s)


rule, twin = read(HOME / "GuestsRule.java"), read(SAVER / "GuestsRule.java")
check("the rule is the same in both apps, but its package", rule.replace("package sa.urtv.home;", "package sa.urtv.screensaver;", 1) == twin, "")
check("no Android in the rule", "import android" not in rule)
T = {}
for name in ("CARDS", "KEYS", "PLACES"):
    body = rule.split(f"static final String[][] {name} = {{", 1)[1].split("\n    };", 1)[0]
    rows = re.findall(r'\{"([^"]+)", (STAYS|PARTLY|HIDDEN), "([^"]+)"\}', body)
    T[name] = {k: d for k, d, _ in rows}
    check(f"{name}: every line has its decision and its reason, and no line is there twice", len(rows) == len(T[name]) == body.count('{"') and all(w.strip() for _, _, w in rows), (len(rows), len(T[name]), body.count('{"')))
cards, keys, places = T["CARDS"], T["KEYS"], T["PLACES"]
def decided(what, found, table, prefix="", least=1):
    found = sorted(set(found))
    missing = [k for k in found if prefix + k not in table]
    check(f"{what}: all {len(found)} are decided", len(found) >= least and not missing, f"add a line to GuestsRule (both twins) for: {missing}" if missing else f"only {len(found)} were found: the way this test reads them is old")
def gone(what, found, table, prefix):   # a line for a thing that left the code
    left = sorted(k for k in table if k.startswith(prefix) and k[len(prefix):] not in found)
    check(f"{what}: no line for one that is gone", not left, left)


# ---- the cards
page = read(ROOT / "src/template.html")
kinds = re.findall(r"'([a-z0-9]+)'", page.split("const CARD_KINDS = [", 1)[1].split("]", 1)[0])
panels = re.findall(r'\{"([a-z0-9]+)", "', read(SAVER / "Prefs.java").split("static final String[][] PANELS = {", 1)[1].split("\n    };", 1)[0])
plan = re.findall(r'"([a-z0-9]+)"', read(HOME / "CardsPlan.java").split("private static final String[] FIRST", 1)[0].split("{", 2)[2]) if "FIRST" in read(HOME / "CardsPlan.java") else []
decided("the page's cards (CARD_KINDS)", kinds, cards, least=25)
decided("the settings' cards (PANELS)", panels, cards, least=25)
decided("the cards of «بطاقاتك» (CardsPlan)", [k for k in plan if k in kinds or k in panels], cards, least=20)
gone("the cards", set(kinds) | set(panels), cards, "")
check("the cards that hold something of the family are hidden", {k for k, d in cards.items() if d == "HIDDEN"} >= {"tasks", "stocks", "today", "album"}, cards)

# ---- the words of the address: what the page reads, what our settings send
reads = set(re.findall(r"_Q\.(?:get|has)\('([a-z_0-9]+)'\)", page + read(ROOT / "src/sports.js") + read(ROOT / "src/eid.js")))   # and the scripts that stand beside the page
sent = set()
for f in glob.glob(str(SAVER / "*.java")):
    if not f.endswith(("Arabic.java", "PrayerTimes.java", "Support.java")):   # their own services' addresses, not our page's
        for text in re.findall(r'"([^"\n]*)"', code(f)):
            sent |= set(re.findall(r"(?:^|&)([a-z_0-9]+)=" if f.endswith("/Prefs.java") else r"&([a-z_0-9]+)=", text))
sent -= {"accent", "layout", "name", "language", "apps", "cards", "settings", "line"}   # a kept look's own text, the home's «room» line (R-1561) and the filter of a list, never in an address
# what a page is told by the screen that opens it, after the rule, about its box and its colours; and what only a computer's browser, another make's TV or a test types
OPENER = {"big", "col", "couch", "frost", "hacc", "hero", "hink", "hline", "hpanel", "hsub", "lg", "row", "side", "still", "gallery", "event", "live", "matchpage", "pagedark"}
BROWSER = {"fit", "football", "slots", "tafsir", "team1", "team2", "tvos", "u"}
check("what the screens and the browsers add is not sent by the settings", not (sent & (OPENER | BROWSER)) and not ((OPENER | BROWSER) & set(keys)), (sent & (OPENER | BROWSER), (OPENER | BROWSER) & set(keys)))
decided("the words the page reads", reads - OPENER - BROWSER, keys, least=70)
decided("the words the settings send", sent, keys, least=70)
gone("the words", reads | sent, keys, "")
check("the words of the family are hidden", all(keys[k] == "HIDDEN" for k in ("tasks", "rem", "stocks", "own", "ownmode", "cd", "cdname", "cdmore", "albummode", "albumtitle", "ask")), "")

# ---- the pages and the alarms, from the manifests
pages, alarms = set(), set()
for man, pkg in [(ROOT / f"android/{m}/src/main/AndroidManifest.xml", "sa.urtv.screensaver" if m == "app" else "sa.urtv.home") for m in ("launcher", "app", "extras", "rescue")]:
    s = re.sub(r"<!--.*?-->", "", read(man), flags=re.S)
    for tag, into in (("activity", pages), ("receiver", alarms)):
        for n in re.findall(rf'<{tag}\s[^>]*?android:name="([^"]+)"', s):
            n = pkg + n if n.startswith(".") else n
            if n.startswith("sa.urtv."): into.add(n.split(pkg + ".", 1)[1] if n.startswith(pkg + ".") else n)
decided("the pages of our apps", pages, places, "page:", 60)
decided("the alarms of our apps", alarms, places, "alarm:", 15)
gone("the pages", pages, places, "page:")
gone("the alarms", alarms, places, "alarm:")

# ---- the buttons, the control centre, the phone
main, center, schema = read(HOME / "MainActivity.java"), read(HOME / "ControlCenter.java"), read(HOME / "phone/Schema.java")
pills = set(re.findall(r"\b([a-zA-Z]+)Pill\b(?=[ ,;=])", "\n".join(re.findall(r"(?m)^    private Pill [^;]+;", main))))
decided("the buttons of the top row", pills, places, "pill:", 10)
gone("the buttons", pills, places, "pill:")
arr = lambda text, name: re.findall(r'"([^"]+)"', text.split(name, 1)[1].split("{", 1)[1].split("}", 1)[0])
rows = sorted(set(re.findall(r'tile\("([a-z]+)"', center)) | set(arr(read(HOME / "ControlShape.java"), "static final String[] BIG =")) | set(arr(read(HOME / "ControlShape.java"), "static final String[] SMALL =")))
decided("the control centre's things, large and round", rows, places, "control:", 14)
gone("the control centre", set(rows) | {"settings", "update"}, places, "control:")   # the settings' and the update's own lines at its foot
asked = arr(schema, "String[] TOOLS =") + arr(schema, "String[] DO_OPS =") + [k for k in ("message", "draw") if f'case "{k}"' in schema]
decided("what the phone asks of the TV", asked, places, "phone:", 10)
gone("the phone", set(asked), places, "phone:")

# ---- what comes over a screen by itself: every class with such a name, unless it is one of these
SHAPES = {"FavBar", "GlassBar", "PillBar", "CalmBar", "LevelBar"}   # rows and glass the home draws, not notices
SEEN = {"UpdatesBell": "pill:bell", "AdhanNotice": "alarm:tilawah.AdhanReceiver", "ResumeOffer": "row:nowplaying"}
names = {Path(f).stem for f in glob.glob(str(HOME / "**/*.java"), recursive=True) if re.search(r"(Notice|Overlay|Banner|Nudge|Offer|Notes|Note|Card|Bar|Bell)$", Path(f).stem)}
decided("what comes by itself", names - SHAPES - set(SEEN), places, "notice:", 12)
check("and the ones decided under another name", all(v in places for v in SEEN.values()), SEEN)
gone("what comes by itself", names | {"nudge", "start"}, places, "notice:")

# ---- the code asks the rule, and nothing decides beside it
snap = read(HOME / "ConfigSnapshot.java")
check("the home's settings go through the rule", "GuestsRule.strip(s.fragment)" in snap and "GuestsRule.panels(s.homePanels)" in snap)
check("so does the screensaver's page", "if (GuestsMask.on(c)) return GuestsRule.strip(url);" in read(SAVER / "Prefs.java"))
check("a page that is hidden is closed as it opens, whoever opened it", "GuestsRule.closes(" in read(HOME / "Front.java"))
check("the PIN's targets while the mode is on come from the rule", "GuestsRule.locks(" in read(HOME / "Parental.java"))

if not shutil.which("javac"):
    print("SKIP guests rule: no javac here")
    sys.exit(1 if failed else 0)
b64 = lambda s: base64.b64encode(s.encode("utf-8")).decode("ascii")
un = lambda s: None if s == "-" else base64.b64decode(s).decode("utf-8")
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "GuestsRule.java"), str(HOME / "WifiQr.java"), str(HOME / "phone/QrCode.java"), str(ROOT / "tests/GuestsRuleRun.java")], check=True)
    def run(lines):
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.GuestsRuleRun"], input="\n".join(lines) + "\n", check=True, capture_output=True, encoding="utf-8").stdout.splitlines()
        assert len(out) == len(lines), (len(out), len(lines))
        return out
    full = ("file:///android_asset/tv.html#city=الرياض&lat=24.7&panel=tasks&panel2=album&home_panel=matches,stocks,today,verse&tasks=حليب|موعد%20الأسنان&rem=1|x&stocks=2222,1120&stkchg=v&own=3&ownmode=only"
            "&owndark=1&albummode=1&albumdate=1&albumtitle=العائلة&albumfit=1&albumsize=l&cd=2027-03-01&cdname=زواجي&cdmore=salary-25,citizen,school&teams=136013&markets=1&gold=1&off=x&taskspill=1&lang=ar&unknownword=secret")
    out = run(["strip\t" + b64(full), "strip\t" + b64("panel=today&panel2=stocks&home_panel=tasks,album"), "strip\t" + b64("panel=prayers&home_panel=matches,verse&city=x"),
               "strip\t" + b64(""), "panels\t" + b64("tasks,stocks"), "panels\t" + b64("prayers,tasks,matches"), "panels\t" + b64("newcard,verse"), "panels\t" + b64("none")])
    s = un(out[0])
    check("a whole address keeps its page and loses every word of the family", s.startswith("file:///android_asset/tv.html#city=الرياض&lat=24.7&panel=verse&panel2=none&home_panel=matches,verse&teams=136013") and "gold=1" in s, s)
    left = {p.split("=")[0] for p in s.split("#", 1)[1].split("&")}
    check("none of the hidden words is left", not (left & {k for k, d in keys.items() if d == "HIDDEN"} - {"taskspill"}), left)
    check("nothing of what they held is left", not re.search("حليب|الأسنان|2222|زواجي|العائلة|salary|2027", s), s)
    check("the tasks' button is said to be off, once", s.count("taskspill=") == 1 and s.endswith("taskspill=0"), s)
    check("a word nobody decided is left out, never shown", "unknownword" not in s and "secret" not in s, s)
    check("a hidden card beside the clock gives its place to the verse; the others leave their lists", un(out[1]) == "panel=verse&panel2=none&home_panel=none&taskspill=0", un(out[1]))
    check("what stays is as it was", un(out[2]) == "panel=prayers&home_panel=matches,verse&city=x&taskspill=0", un(out[2]))
    check("no address, no trouble", un(out[3]) == "taskspill=0", un(out[3]))
    check("the home's cards: only hidden ones is none, the others stay in their order, one nobody decided goes", [un(x) for x in out[4:8]] == ["none", "prayers,matches", "verse", "none"], [un(x) for x in out[4:8]])
    hidden = [k[5:] for k, d in places.items() if k.startswith("page:") and d == "HIDDEN"]
    out = run(["closes\t" + b64("sa.urtv.home." + k) for k in hidden] + ["closes\t" + b64(c) for c in ("sa.urtv.home.MainActivity", "sa.urtv.home.GuestsActivity", "com.example.tasks.TasksActivity", "sa.urtv.home.NewActivity", "sa.urtv.screensaver.SettingsActivity", "sa.urtv.screensaver.DominoActivity")])
    check(f"the {len(hidden)} pages of the family close as they open", out[:len(hidden)] == ["true"] * len(hidden) and "TasksActivity" in hidden and "MarketsActivity" in hidden and "MessageActivity" in hidden, list(zip(hidden, out)))
    check("the home, the mode's page, the settings, the games and other apps' pages do not", out[len(hidden):] == ["false"] * 6, out[len(hidden):])

    # the morning after
    R, L = "Asia/Riyadh", "Europe/London"
    ask = [(R, "2026-12-24T19:30", 0, "2026-12-24T23:59", False, "the same night"), (R, "2026-12-24T19:30", 0, "2026-12-25T05:59", False, "before six"), (R, "2026-12-24T19:30", 0, "2026-12-25T06:00", True, "at six"),
           (R, "2026-12-24T19:30", 0, "2026-12-25T13:00", True, "a TV that woke at noon"), (R, "2026-12-24T19:30", 1, "2026-12-25T13:00", False, "asked already"),
           (R, "2026-12-25T01:30", 0, "2026-12-25T06:00", True, "began after midnight: four hours and a half later"), (R, "2026-12-25T03:00", 0, "2026-12-25T06:30", False, "began before dawn: they are still there"),
           (R, "2026-12-25T03:00", 0, "2026-12-26T06:00", True, "so the next morning"), (R, "2026-12-25T09:00", 0, "2026-12-25T20:00", False, "a lunch is not asked about at night"),
           (R, "2026-12-31T20:00", 0, "2027-01-01T06:00", True, "the year's end"), (R, "2027-02-28T20:00", 0, "2027-03-01T06:00", True, "the month's end"), (R, "2027-02-28T20:00", 0, "2027-03-01T05:00", False, "not before it"),
           (L, "2027-03-27T21:00", 0, "2027-03-28T06:00", True, "a night an hour short"), (L, "2027-10-30T21:00", 0, "2027-10-31T05:30", False, "a night an hour long")]
    out = run([f"asks\t{b64(z)}\t{b64(a)}\t{k}\t{b64(n)}" for z, a, k, n, _, _ in ask] + ["asks0\toff", "asks0\told", "asks0\tnow"])
    for (z, a, k, n, want, why), got in zip(ask, out):
        check(f"the question in the morning: {why}", got == str(want).lower(), (a, n, got))
    check("the mode off asks nothing; a clock that was not set when it began asks nothing", out[-3:] == ["false", "false", "true"], out[-3:])

    # the PIN
    sets = [("@urtv", "@urtv"), ("@tvsettings", "@tvsettings"), ("@wifi", "@wifi"), ("@urtv,sa.urtv.screensaver", "@urtv,sa.urtv.screensaver"), ("@saver,sa.urtv.screensaver", ""), ("sa.urtv.screensaver", "sa.urtv.screensaver"), ("com.netflix.ninja", ""), ("@tasks", "")]
    out = run(["locks\t" + b64(a) for a, _ in sets])
    for (a, want), got in zip(sets, out):
        check(f"with a PIN set, {a}: " + (f"asks ({want})" if want else "nothing more than the owner locked"), set(filter(None, un(got).split(","))) == set(filter(None, want.split(","))), un(got))
print("guests rule: " + ("OK" if not failed else f"{failed} FAILED"))
sys.exit(1 if failed else 0)
