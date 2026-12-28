#!/usr/bin/env python3
"""4.5 «وضع الضيوف», what is promised about it: the guests' Wi-Fi is on this TV only (in no backup, copy, move, report, log or answer of the phone's page), its code is read back by
a real decoder to the very name and password, the mode writes none of the person's settings (so the end, and a restart in the middle of it, is the home as it was), and with a
family PIN set the way out, the settings and the network ask for it. What a guest may see is tests/guests_rule_test.py.   Run: python3 tests/guests_test.py"""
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
def code(p):
    s = re.sub(r"/\*.*?\*/", "", read(p), flags=re.S)
    return re.sub(r"(?m)(^|[\s;{})])//.*$", r"\1", s)
def body(text, head):   # the method that starts with head, to its closing brace
    i = text.index(head)
    j, n = text.index("{", i), 0
    for k in range(j, len(text)):
        n += {"{": 1, "}": -1}.get(text[k], 0)
        if n == 0: return text[i:k + 1]


wifi, guests, now, page, screen = (code(HOME / n) for n in ("GuestsWifi.java", "Guests.java", "GuestsNow.java", "GuestsActivity.java", "GuestsScreen.java"))
java = {Path(f): code(f) for m in ("launcher", "app", "extras", "rescue") for f in glob.glob(str(ROOT / f"android/{m}/src/main/java/**/*.java"), recursive=True)}

# ---- the network's one place
users = {p.name for p, s in java.items() if re.search(r"\bGuestsWifi\b|\"guests_wifi\"", s)}
check("only the mode's own files know the network's file", users == {"GuestsWifi.java", "GuestsNow.java", "GuestsActivity.java", "GuestsScreen.java", "MainActivity.java"}, users)
main = code(HOME / "MainActivity.java")
check("the home only listens for a change of it", set(re.findall(r"GuestsWifi\.(\w+)", main)) == {"listen"}, set(re.findall(r"GuestsWifi\.(\w+)", main)))
check("the guests' screen draws the code and never writes the name or the password", set(re.findall(r"GuestsWifi\.(\w+)", screen)) == {"code"}, set(re.findall(r"GuestsWifi\.(\w+)", screen)))
check("the password is read back by the file itself, the code and the mode's own page only (which draws dots)", [n for n in users if re.search(r"GuestsWifi\.password\(", code(HOME / n))] == ["GuestsActivity.java"] and '"••••••••"' in page and "typedPassword)" not in body(page, "private void draw()"), "")
check("the file is private, and the app has no Android backup", 'getSharedPreferences(PREFS, Context.MODE_PRIVATE)' in wifi and 'android:allowBackup="false"' in read(ROOT / "android/launcher/src/main/AndroidManifest.xml"))
out = [(p.name, m) for p, s in java.items() if p.name.startswith(("Guests", "WifiQr")) for m in re.findall(r"\b(?:Log\.\w+|System\.out|printStackTrace|setClip|ClipData)\b", s)]
check("nothing of the mode writes a log or the clipboard", not out, out)
for n in ("Backup.java", "BackupRule.java", "SaverSettingsCopy.java", "Report.java", "ReportActivity.java", "NetLog.java", "NetLogcat.java", "DockReceiver.java", "SaverReceiver.java"):
    if (HOME / n).exists():
        check(f"{n} takes named files and the network's is not one", not re.search(r"guests_wifi|GuestsWifi|GuestsNow|shared_prefs\"", code(HOME / n)))
for n in ("MoveExportRule.java", "SettingsCopyRule.java", "SettingsCopy.java", "GamesCopy.java"):
    check(f"{n} neither", not re.search(r"guests_wifi", code(SAVER / n)))
tools = [str(p.relative_to(ROOT)) for d in ("optimize", "share", ".github/tools") for p in (ROOT / d).rglob("*") if p.is_file() and p.suffix in (".sh", ".py", ".md", ".txt") and re.search(r"guests_wifi", p.read_text(encoding="utf-8", errors="ignore"))]
check("no tool on the computer reads it", not tools, tools)
check("the two apps say on or off to each other, nothing of the network", 'new MatrixCursor(new String[]{"guests"})' in code(HOME / "tilawah/NowPlayingProvider.java") and "GuestsNow.on(getContext()) ? 1 : 0" in code(HOME / "tilawah/NowPlayingProvider.java") and "wifi" not in guests.lower() and "wifi" not in code(SAVER / "GuestsMask.java").lower())
acts = code(HOME / "phone/PhoneActions.java")
# R-813: the family's own things have a second door on a phone that is connected already: the copy (/b) and the photos (/u)
for head, no in (("public String[] backup()", 'return new String[] {"guests_on"};'), ("public Result restore(String text)", 'return Result.fail("guests_on");'),
                 ("public byte[] photoThumb(String id)", "return null;"), ("public Result photoDelete(String id)", 'return Result.fail("guests_on");')):
    check(f"guests in the house: {head.split('(')[0].split()[-1]} says so before it reads or asks anything", re.sub(r"\s+", " ", body(acts, head)[body(acts, head).index("{") + 1:]).strip().startswith("if (sa.urtv.home.GuestsNow.on(app)) " + no), body(acts, head)[:200])
ph = body(acts, "public Map<String, Object> photos()")
check("guests in the house: the photos' list is empty and says why, before the screensaver is asked", 0 < ph.find("if (sa.urtv.home.GuestsNow.on(app))") < ph.index("saver(")
      and re.search(r'GuestsNow\.on\(app\)\) \{ m\.put\("ids", new ArrayList<>\(\)\); m\.put\("guests", true\); return m; \}', ph), ph[:300])
check("the phone's page is told on or off and whether there is a network, never which", re.sub(r"\s+", "", body(acts, "public Map<String, Object> guests()")).count("m.put(") == 2 and "GuestsNow.on(app)" in body(acts, "public Map<String, Object> guests()") and "GuestsNow.wifi(app)" in body(acts, "public Map<String, Object> guests()")
      and "GuestsWifi.has(c)" in body(now, "public static boolean wifi(") and not re.search(r"GuestsWifi\.(name|password|code)\(", now), "")
check("a password typed on the TV is not learned by its keyboard", "TYPE_TEXT_VARIATION_VISIBLE_PASSWORD" in page and "TYPE_TEXT_FLAG_NO_SUGGESTIONS" in page)

# ---- the way back: a mask, never a write
puts = re.findall(r"getSharedPreferences\(([^,]+),", guests)
check("the switch writes its own file only", puts == ["PREFS"] and 'PREFS = "guests"' in guests, puts)
for n in ("GuestsRule.java", "GuestsNow.java", "GuestsScreen.java"):
    check(f"{n} writes nothing", not re.search(r"\.edit\(\)|getSharedPreferences", code(HOME / n)))
snap = code(HOME / "ConfigSnapshot.java")
check("the guests' answer is made beside the person's own, which stays whole in memory and on disk", "g.whole = s" in snap and "guests(" not in body(snap, "private static ConfigSnapshot readOwn(") and "guests(" not in body(snap, "private static ConfigSnapshot kept("), "")
for n in ("CardsActivity.java", "CountdownActivity.java"):
    check(f"{n}, which writes a list back, starts from the person's own", ".own()" in code(HOME / n))
mask = code(SAVER / "GuestsMask.java")
check("the screensaver keeps only its copy of the switch", re.findall(r'getSharedPreferences\("(\w+)"', mask) == ["hub_seen", "hub_seen"] and re.findall(r"\.put\w+\((\w+)", mask) == ["KEPT"], "")
prov = code(SAVER / "ConfigProvider.java")
check("only the home may change that copy", "READ_CONFIG" in prov.split('"guests_mask".equals(method)', 1)[1].split("GuestsMask.keep", 1)[0])
games = code(SAVER / "GamePrefs.java")
check("the family's names in the games are neither shown nor written over", "GuestsMask.on(c)" in body(games, "static String[] names(") and body(games, "static void setNames(").index("guestNames.put(kind, j); return;") < body(games, "static void setNames(").index("sp(c).edit()"))
check("a restart starts with the switch as it was kept, and the home and the screensaver with it", "prefs(c).getBoolean(ON, false)" in guests and "getInt(KEPT, 0)" in mask)
check("a reminder of the guests' time is kept for after them, not marked as shown", "Guests.on(" in code(HOME / "ReminderReceiver.java"))

# ---- the family PIN
gone = body(main, "private void guestsGone()")
check("«الضيوف راحوا» asks for the PIN each time one is set, from the home, the control centre, the tile and the phone", "Parental.confirm(" in gone and "pinSet" in gone and [m for m in re.findall(r"Guests\.set\((\w+), false\)", main)] == ["this"] and "Guests.set(this, false)" in gone)
check("and so does the mode's own page", "pinAlways(() -> { Guests.set(this, false)" in page and all(re.search(p, page) for p in (r"pin\(this::askName\)", r"pin\(\(\) -> \{ if \(typedName", r"pin\(this::askClear\)", r"pin\(\(\) -> \{ typedOpen", r"pin\(\(\) -> \{ typedHidden")))
offs = sorted((p.name, m) for p, s in java.items() for m in re.findall(r"Guests\.set\(\w+, (?:false|!\w+[^)]*)\)", s))
check("nothing else ends it", [n for n, _ in offs] == ["GuestsActivity.java", "MainActivity.java"], offs)
check("turning it on forgets what the PIN had opened before", "Parental.SESSION.clear()" in body(guests, "static void set("))
check("the settings, the network's own page and the mode's settings row are behind the PIN too", "guarded(ParentalPolicy.OUR_SETTINGS" in body(main, "private void openGuestsPage()") and "GuestsRule.locks(" in code(HOME / "Parental.java"))
man = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
check("the page opens from our own apps only", "OPEN_CLEAN" in man.split('".GuestsActivity"', 1)[1][:200])
hub = code(SAVER / "YourTvHubActivity.java")
check("«نلعب؟» opens the games' list alone: Back from it is the guests' screen, never the hub or the settings", body(hub, "protected void onCreate(").index("QuizGamesActivity.class") < body(hub, "protected void onCreate(").index("CleanMask.state"))

# ---- the second look's five points (24 Dec 2026)
matches = body(code(HOME / "MatchesActivity.java"), "void openTeams()")
check("«إعدادات فرقي» on the matches page is a door to our settings too: the PIN first", re.search(r"Parental\.guard\(this, .*ParentalPolicy\.targets\(ParentalPolicy\.OUR_SETTINGS, null\), \(\) -> \{\s*teamsOpened = true;\s*try \{ startActivity\(go\); \}", matches) and matches.count("startActivity(") == 1, matches)
front = code(HOME / "Front.java")
check("a page of the family that was left open is closed when it is brought back, not only when it is made", all("guests(a);" in body(front, f"public void {m}(") for m in ("onActivityCreated", "onActivityStarted")) and "GuestsRule.closes(" in body(front, "private static void guests("))
check("the bar of an adhan and the card of a dua are reached with «up» from the guests' screen, so OK stops them", "dir == View.FOCUS_UP && above != null" in body(screen, "boolean arrow(") and re.search(r"private View above\(\) \{ return duaCard != null && duaCard\.showing\(\) \? duaCard\.stop : adhanBar\.getVisibility\(\) == View\.VISIBLE && adhanBar\.isFocusable\(\) \? adhanBar : null; \}", main) and "return guests.key(e) || guests.arrow(e, above())" in main)
check("a home that is here and does not answer leaves the screensaver as it was, never «off»", "if (q == null) return homeHere(c) ? -1 : 0;" in body(mask, "private static int ask("))
check("«شبكة بدون رقم سري» pressed by mistake forgets nothing: the password waits beside it, and only a whole one", 'if (open && WifiQr.check(n, p, false) != WifiQr.Check.OK) p = "";' in body(wifi, "static WifiQr.Check save("))

if not shutil.which("javac"):
    print("SKIP guests: no javac here")
    sys.exit(1 if failed else 0)
b64 = lambda s: base64.b64encode(s.encode("utf-8")).decode("ascii")
un = lambda s: None if s == "-" else base64.b64decode(s).decode("utf-8")
def parse(t):   # what a phone's camera makes of the words of a Wi-Fi code
    assert t.startswith("WIFI:") and t.endswith(";;"), t
    got, k, v, esc, inkey = {}, "", "", False, True
    for ch in t[5:-1]:
        if esc: v += ch; esc = False
        elif inkey and ch == ":": inkey = False
        elif inkey: k += ch
        elif ch == "\\": esc = True
        elif ch == ";": got[k] = v; k = v = ""; inkey = True
        else: v += ch
    return got
NETS = [("Majlis", "welcome2026", 0, 0), ("شبكة الضيوف", "abcd1234", 0, 0), ("a;b,c:d\"e\\f", "p;a,s:s\"w\\ord", 0, 0), ("Hidden one", "12345678", 0, 1), ("Open cafe", "", 1, 0), ("Open hidden", "", 1, 1),
        (" x ", " spaces at ends ", 0, 0), (";" * 32, ":" * 63, 0, 1), ("n" * 32, "0123456789abcdef" * 4, 0, 0), ("5 جيجا", "WPA;T:nopass;", 0, 0), ("\\\\", "\\\\\\\\\\\\\\\\", 0, 0)]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "GuestsRule.java"), str(HOME / "WifiQr.java"), str(HOME / "phone/QrCode.java"), str(ROOT / "tests/GuestsRuleRun.java")], check=True)
    def run(lines):
        o = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.GuestsRuleRun"], input="\n".join(lines) + "\n", check=True, capture_output=True, encoding="utf-8").stdout.splitlines()
        assert len(o) == len(lines), (len(o), len(lines))
        return o
    q = lambda op, n: f"{op}\t{b64(n[0])}\t{b64(n[1])}\t{n[2]}\t{n[3]}"
    texts = [un(x) for x in run([q("text", n) for n in NETS])]
    for n, t in zip(NETS, texts):
        want = {"T": "nopass" if n[2] else "WPA", "S": n[0], **({} if n[2] else {"P": n[1]}), **({"H": "true"} if n[3] else {})}
        check(f"the code's words give back {n[0][:12]!r}" + (" (open)" if n[2] else "") + (" (hidden)" if n[3] else ""), parse(t) == want, t)
    check("the plain one is the words every phone knows", texts[0] == "WIFI:T:WPA;S:Majlis;P:welcome2026;;", texts[0])
    try:
        import zxingcpp
        from PIL import Image
    except ImportError:
        print("SKIP the codes read back by a decoder: zxing-cpp or pillow is not installed")
    else:
        for n, t, m in zip(NETS, texts, run([q("code", n) for n in NETS])):
            size, bits = m.split(" ")
            size = int(size)
            img = Image.new("L", (size + 8, size + 8), 255)
            img.putdata([0 if 4 <= x < size + 4 and 4 <= y < size + 4 and bits[(y - 4) * size + x - 4] == "1" else 255 for y in range(size + 8) for x in range(size + 8)])
            got = [r.text for r in zxingcpp.read_barcodes(img.resize(((size + 8) * 6,) * 2, Image.NEAREST))]
            check(f"a camera reads the code of {n[0][:12]!r} back to the very same words ({size} squares)", got == [t], got)
    checks = [("", "12345678", 0, "NO_NAME"), ("n" * 33, "12345678", 0, "LONG_NAME"), ("ش" * 17, "12345678", 0, "LONG_NAME"), ("ش" * 16, "12345678", 0, "OK"), ("a", "1234567", 0, "SHORT_PASSWORD"), ("a", "", 0, "SHORT_PASSWORD"), ("a", "", 1, "OK"),
              ("a", "x" * 63, 0, "OK"), ("a", "x" * 64, 0, "LONG_PASSWORD"), ("a", "F" * 64, 0, "OK"), ("a", "كلمة سرية", 0, "ODD_PASSWORD")]
    for (n, p, o, want), got in zip(checks, run([f"check\t{b64(n)}\t{b64(p)}\t{o}" for n, p, o, _ in checks])):
        check(f"what may be kept: name of {len(n.encode())} bytes, password of {len(p)}{', open' if o else ''}: {want}", got == want, got)
    check("nothing wrong becomes a code", run([q("code", ("", "12345678", 0, 0)), q("code", ("a", "short", 0, 0))]) == ["-", "-"])
    check("digits typed on an Arabic keyboard are the plain ones, and nothing else is touched", un(run(["typed\t" + b64("Abc٠١٢٣۹ x ")])[0]) == "Abc01239 x ", "")
en = read(ROOT / "i18n/en/home.tsv")
check("the guests' screen has its English", all(f"{t}\t" in en for t in ("حياكم الله", "نوّرتوا البيت", "نلعب؟", "الضيوف راحوا", "أضف واي فاي الضيوف", "صوّر المربع بجوالك وتتصل على طول")))
check("the photo behind it is ours to show, and says whose it is", (ROOT / "android/launcher/src/main/assets/guests/CREDITS.txt").exists() and "rijal-almaa" in read(ROOT / "docs/PHOTO-CREDITS.md").lower())
print("guests: " + ("OK" if not failed else f"{failed} FAILED"))
_h = ROOT / "android/launcher/src/main/java/sa/urtv/home"
_g, _m = (_h / "Guests.java").read_text(encoding="utf-8"), (_h / "MainActivity.java").read_text(encoding="utf-8")
_k = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/GuestsMask.java").read_text(encoding="utf-8")
check("R-1240 …and it is said with the start too, it can only hide; an answer older than the switch changes nothing", 'if (Guests.on(this)) i.putExtra("guests", true);' in _m and 'GuestsMask.keep(getApplicationContext(), 1);' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/MainActivity.java").read_text(encoding="utf-8") and "if (before == said) put(app, now);" in _k and "{ said++; put(app, now); }" in _k)
check("R-1240 the screensaver starts only after its app knows of the switch, two seconds at most", "Guests.whenTold(() -> { if (getPackageManager().resolveActivity(i, 0)" in _m and "if (said < asked) return;" in _g and "}, 2000);" in _g)
sys.exit(1 if failed else 0)
