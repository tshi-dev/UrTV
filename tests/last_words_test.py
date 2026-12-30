#!/usr/bin/env python3
"""4.4's last round of words (R-990 to R-996): what the eyes found on the fake TVs' pictures of 25 December 2026.
1. A text that says «press X» uses X's own words, in English too («Press Start», and the button said «Turn on»).
2. «No internet» is said only when there is none (UpdateFlow on a JVM, and what PhoneUpdater gives it).
3. Nothing false or empty: «0.0 MB will be cleared», «5 to 10 apps» over four, «Medium» for the middle, Dhuhr on a Friday, a time without its day.
4. Short plain words: no stiff passive (يُ / تُ / أُ) and no «شيء» in the app's own words.
5. A page of «تلاوة» is in one language.   The JVM part needs javac.   Run: python3 tests/last_words_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "i18n"))
import tr  # noqa: E402

H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
A = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
tables = {f: [(a, e) for _, a, e in tr.parse(read(ROOT / f"i18n/en/{f}.tsv"), f)] for f in ("home", "saver", "setup", "phone")}

# ---- 1. the button's name in a text is the button's own word
labels = {}
for f, rows in tables.items():
    for a, e in rows:
        if len(a.split()) <= 6 and "%" not in a and a[-1] not in ".؟:،":
            labels.setdefault(a, set()).add(e.lower())
PRESS = re.compile(r"(?<![\u0621-\u064a])(?:و|ف)?(?:اضغط|اضغطوا|ضغطت)\s+(?:زر\s+)?")


def pressed(rows):
    """[(arabic, english, button, its english)] of every «press X» whose X is a button we know (the longest that fits)"""
    out = []
    for a, e in rows:
        for m in PRESS.finditer(a):
            words = re.split(r"(\s+)", a[m.end():])
            fits = ["".join(words[:n]).strip(".،:؛()") for n in range(1, min(11, len(words)) + 1, 2)]
            fits = [x for x in fits if x in labels and x != a and x not in ("من", "على", "مرة", "مرة ثانية", "في", "أي")]   # «اضغط مرة ثانية» is «press again»; the button of that name is «Play again»
            if fits:
                out.append((a, e, fits[-1], labels[fits[-1]]))
    return out


# the same Arabic word on another button: the phone page's «تشغيل» plays a surah (src/phone_en.py writes that button «Play»); «الإعدادات» is the remote's own key
OTHER = {"اختر القارئ والسورة ثم اضغط تشغيل.": "press play"}
found = [x for rows in tables.values() for x in pressed(rows)]
wrong = [x for x in found if not any(b in x[1].lower() for b in x[3]) and OTHER.get(x[0], "\0") not in x[1].lower() and "Downloader" not in x[1]]
check(f"R-990: {len(found)} texts say «press» and a button's name: the English has the English button's own word", len(found) >= 15 and not wrong, wrong[:3])
check("R-990: the check finds the pair it was made for", any(b == "تشغيل" and "Turn on" in e for _, e, b, _ in found)
      and [x for x in pressed([("اضغط تشغيل ويطلع لك رمز", "Press Start and a code appears")]) if not any(b in x[1].lower() for b in x[3])])

# ---- 2. no internet
up = read(H / "phone/PhoneUpdater.java")
check("R-991: a release that does not answer while Android itself has the internet is not «no internet»",
      "UpdateFlow.versionRead(ver.reached || validated(c), ver.code, newest" in up and "NET_CAPABILITY_VALIDATED" in up.split("private static boolean validated(")[1].split("\n    }")[0])
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as t:
        Path(t, "Run.java").write_text('''import sa.urtv.home.phone.UpdateFlow;
public class Run { public static void main(String[] a) {
  UpdateFlow.Verdict on = UpdateFlow.versionRead(true, 0, -1), off = UpdateFlow.versionRead(false, 0, -1);
  System.out.println(on.result + " " + on.reason + " " + off.result); } }''', encoding="utf-8")
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-sourcepath", str(ROOT / "android/launcher/src/main/java"), "-d", t, str(H / "phone/UpdateFlow.java"), str(Path(t, "Run.java"))], capture_output=True, text=True)
        o = subprocess.run(["java", "-cp", t, "Run"], capture_output=True, text=True).stdout.strip() if c.returncode == 0 else c.stderr[-600:]
        check("R-991: no answer with the internet there: the file could not be fetched, try again later; without it: no internet", o == "CANNOT download OFFLINE", o)
else:
    print("SKIP the update's words on a JVM: no javac here")
plain = "\n".join(tr.strip_comments(read(p)) for p in A.glob("*.java"))
check("R-991: a search or a list that failed for any reason says it could not connect, not that there is no connection", '"ما فيه اتصال"' not in plain and plain.count('"ما قدرنا نوصل، جرّب مرة ثانية"') >= 4)

# ---- 3. nothing false or empty
sa, dock, pt, now, br, mk = (read(p) for p in (A / "SettingsActivity.java", H / "DockActivity.java", H / "tilawah/PrayerTimes.java", H / "tilawah/NowPlaying.java", H / "tilawah/PhoneBridge.java", H / "MarketsActivity.java"))
clear = sa.split("private void clearCaches()")[1].split("\n    }")[0]
check("R-992: nothing to clear: it says so and asks nothing", 0 < clear.find('megabytes(all).equals("0.0")') < clear.find("ما فيه ملفات مؤقتة الآن.") < clear.find("بنمسح"))
check("R-992: the favorites' page says the most that fit, not «5 to 10» over four", 'وأكثر شي %s تطبيقات.", ar(Dock.MAX))' in dock)
table = tr.load()
check("R-992: the row of apps stands in the «Center», the computer's level is «Medium»", table["وسط"] == "Center" and 'S.n("متوسط")' in read(A / "DominoActivity.java") and table["متوسط"] == "Medium")
check("R-993: the next prayer's name is «الجمعة» on a Friday, on the simple home, the page after a failed home and the phone; the computer's key stays",
      "i == DHUHR && day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY" in pt and now.count("n.shown()") == 3 and "n.name()" not in now and "n.shown()" in br and "next.name()" in read(H / "tilawah/MusicReceiver.java"))
check("R-993: a price's time says its day when it is not today's", mk.count("stamp(k)") == 2 and "MarketData.daysAgo(" in mk)
ua = read(H / "UpdateActivity.java")
check("R-993: the update page writes the version in the TV's digits", len(re.findall(r"Digits\.of\((?:PhoneUpdater\.installedName|UpdateText\.versionOf)\(", ua)) == 4 == len(re.findall(r"PhoneUpdater\.installedName\(|UpdateText\.versionOf\(", ua)))

# ---- 4. plain words. Kept: the card «يُتلى الآن» (the Quran's own word) and a source's licence
STIFF = re.compile(r"(?<![\u0621-\u0652])[وف]?[يتأ]\u064f[\u0621-\u064a]|(?<![\u0621-\u0652])[حرم]\u064f[\u0621-\u064a]\u0650?[\u0621-\u064a]ت?(?![\u0621-\u0652])|(?<![\u0621-\u064a])شيء|(?<![\u0621-\u064a])شيئ[اً]")
stiff = [f"{f}: {a[:60]}" for f, rows in tables.items() for a, _ in rows if STIFF.search(a.replace("يُتلى الآن", "")) and not a.startswith("يُنشر كما هو")]
check("R-995: no stiff passive and no «شيء» in what the home, the screensaver's settings, the setup and the phone say", not stiff, stiff[:6])

# ---- 5. one language on a page
ui = read(H / "tilawah/Ui.java")
check("R-994: the language changing while a page of «تلاوة» opens makes it again", "a.recreate();" in ui and "S.changed = " in ui
      and re.search(r"apply\(\);\s+Runnable r = changed;\s+if \(r != null\) r\.run\(\);", read(H / "S.java")))
for f in ("SurahActivity", "MainActivity", "PlayerActivity"):
    s = read(H / f"tilawah/{f}.java")
    check(f"R-994: {f} notes its language before it asks the screensaver", 0 < s.find("Ui.oneLanguage(this);") < s.find("Digits.init(this);") < s.find("Catalog.get(this)"))

# ---- 6. what the setup says when the TV's question is cancelled, never comes, or the connection is cut (S.tv looks the whole text up)
run = read(H / "setup/SetupRunner.java")
part = run[run.index("static String cutText("):run.index("/** For the tests: a fresh runner state")]
ends = [x for x in re.findall(r'(?:return|TEXT =|CUT =) ?"((?:[^"\\]|\\.)*)"', part) if re.search("[\u0621-\u064a]", x)]
known, marked = {a for a, _ in tables["setup"]}, read(H / "setup/SetupActivity.java")
bare = [x for x in ends if x not in known or f'S.n("{x}")' not in marked]
check(f"R-996: the {len(ends)} ends of a cancelled, unanswered or cut connection have their English", len(ends) >= 9 and not bare, bare[:3])

print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
