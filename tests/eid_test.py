#!/usr/bin/env python3
"""4.5 «تهنئة العيد», what is promised about it beside its rule (tests/eid_rule_test.py) and the page (tests/eid_page.test.mjs): it asks nothing of the network and writes nothing into the
person's settings, their name is in no address, a guest sees no name and no photo of theirs, what one app tells the other is four words in one shape, nothing it draws runs on, it is never
over an adhan, a light start has none of it, and its photos are this app's own with their credit.   Run: python3 tests/eid_test.py"""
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
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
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


files = sorted(HOME.glob("Eid*.java")) + [HOME / "tilawah/EidTimes.java", SAVER / "EidMask.java"]
java = {p.name: code(p) for p in files}
every = "\n".join(java.values())
page = read(ROOT / "src/template.html")
eid_js = read(ROOT / "src/eid.js")
main, state, home, screen, photos, mask = code(HOME / "MainActivity.java"), java["Eid.java"], java["EidHome.java"], java["EidScreen.java"], java["EidPhotos.java"], java["EidMask.java"]
check("all of it is found", len(files) >= 10, [p.name for p in files])

# ---- off until the person turns it on (the owner, 28 Dec 2026: no new thing by itself)
check("off by itself, on the home and on the page", "getBoolean(ON, false)" in state and "_Q.get('eid') === '1'" in eid_js and "_Q.get('eid') !== '1' && !CONFIG.takbeer) return;" in page[page.index("function eidTick()"):][:200])

# ---- nothing of the network, no log, no setting of the person's
net = re.findall(r"HttpURL\w*|new URL\(|https?://|Socket|DownloadManager|WebView|Log\.\w\(|printStackTrace|System\.(?:out|err)", every)
check("the home's side asks nothing of the network and writes no log", not net, net)
check("nor does the page's", not re.search(r"\bfetch\(|XMLHttpRequest|\bload(?:Json|JSON)\(|https?:", eid_js), re.findall(r"\bfetch\(|https?:[^'\"]*", eid_js))
files_written = set(re.findall(r'getSharedPreferences\((\w+|"\w+")', every))
check("it writes one file of the home's and its copy in the other app", files_written == {"PREFS", '"hub_seen"'} and 'PREFS = "eid"' in state, files_written)
check("the person's Hijri correction is read, never written", "HijriShift.fromFragment" in state and not re.search(r"HijriShift\.(?!fromFragment)\w+|hijri_(?:shift|adj)|\"hijri\"", every), re.findall(r"HijriShift\.\w+", every))
said = {n for n, s in java.items() if re.search(r"\.call\(", s)}
check("the home says one thing to the other app, by one method", said == {"Eid.java"} and re.findall(r'"(eid_\w+)"', state) == ["eid_mask"], said)
for n in ("Backup.java", "BackupRule.java", "SaverSettingsCopy.java", "Report.java", "ReportActivity.java"):
    if (HOME / n).exists(): check(f"{n} does not take the answer or the switch along (they are this TV's and this Eid's)", not re.search(r'"eid(?:_words)?"', code(HOME / n)))

# ---- what one app tells the other
provider = code(SAVER / "ConfigProvider.java")
take = provider[provider.index('"eid_mask".equals(method)'):][:420]
check("only the home may tell it", "checkCallingPermission" in take and "READ_CONFIG" in take and "SecurityException" in take and take.index("SecurityException") < take.index("EidMask.keep"), take)
parts = dict(re.findall(r'(OFF|SAID|TAKBEER) = "([^"]+)"', mask))
shape = re.compile("|".join(["", "eid=1(&" + parts["OFF"] + ")?(&" + parts["SAID"] + ")?(&" + parts["TAKBEER"] + ")?", "(" + parts["SAID"] + "&)?" + parts["TAKBEER"]]).replace("\\\\", "\\"))
good, bad = ["", "eid=1", "eid=1&eidoff=1448-10", "eid=1&eidsaid=2027-03-10", "eid=1&eidoff=1448-12&eidsaid=2027-03-10", "takbeer=1", "eidsaid=2027-03-10&takbeer=1", "eid=1&takbeer=1", "eid=1&eidoff=1448-12&eidsaid=2027-03-10&takbeer=1"], ["takbeer=0", "takbeer=1&eid=1", "eidoff=1448-10&takbeer=1", "eidsaid=2027-03-10", "eid=0", "eid=2", "eidoff=1448-10", "eid=1&eidoff=1448-11", "eid=1&eidsaid=2027-3-1", "eidoff=1448-10&eid=1", "x", "eid=1&eidsaid=2027-03-10&city=x", "eid=1&eidoff=1448-10#", " eid=1", "eid=1&eidsaid=2027-03-10\n"]
check("it is four words in one shape, whole", 'matches("|eid=1(&" + OFF + ")?(&" + SAID + ")?(&" + TAKBEER + ")?|(" + SAID + "&)?" + TAKBEER)' in mask and all(shape.fullmatch(x) for x in good) and not any(shape.fullmatch(x) for x in bad), [x for x in bad if shape.fullmatch(x)] + [x for x in good if not shape.fullmatch(x)])
check("nothing else is kept", "if (!valid(words)" in body(mask, "static synchronized void keep"))
check("the settings never wait for the home", "query(" not in body(mask, "static String fragment").replace("ask(app)", "") and "new Thread" in body(mask, "static String fragment"))
bridge = body(code(SAVER / "NowPlayingBridge.java"), "public String eidName()")
check("the name is asked of the bridge, none while there are guests", "GuestsMask.on(app) ? \"\"" in bridge and "greetingName()" in bridge, bridge)
frag = body(code(SAVER / "Prefs.java"), "String fragment(")
check("and is in no address", "greetingName" not in frag and "eidName" not in frag and "UrtvNative.eidName()" in eid_js and not re.search(r"_Q\.get\('eidname", eid_js))
check("the page's own script is read only beside the page of its build, and by the days", "EID_BUILD:__BUILD__:" in eid_js and "loadPart('eid', " in page and "part.toUpperCase() + '_BUILD:'" in page and "includes(mark)" in page)

# ---- guests, kids, a light start, the adhan
check("a guest is greeted without the family's name", 'Guests.on(c) ? "" : cfg.greetingName' in body(home, "static EidScreen.Words words("))
check("and sees none of their photos", "Guests.on(c) ? 0 : own(c)" in body(photos, "static Band read("))
ask = body(home, "private void question(")
check("only the family is asked, never a guest, a child, or over something else", all(x in ask for x in ("Guests.on(a)", "host.kids()", "!host.free(fresh)")) and ask.index("return;") < ask.index("new Ask("))
check("OK pressed without reading answers nothing", ".safe().show()" in ask and re.search(r'S\.t\("ما أدري"\), null\)\.safe\(\)', ask) is not None)
check("the page never asks, and never answers", "العيد بكرة؟" not in re.sub(r"(?m)//.*$|/\*.*?\*/", "", page + eid_js, flags=re.S))
check("a light start has none of it", re.search(r"if \(!LightStart\.on\(\)\) \{\s*eid = new EidHome\(", main) is not None and main.count("new EidHome(") == 1)
free = body(main, "@Override public boolean free(boolean came)")
check("it waits for the adhan, a goal, the setup and «الوضع البسيط»", all(x in free for x in ("!adhan()", "!KickoffOverlay.showing()", "!sa.urtv.home.setup.SetupHook.setupRunning()", "!cleanShown", "resumed")), free)
check("the adhan sends it away", re.search(r"if \(plays && eidUp\(\)\) eid\.hush\(\);", main) is not None and "host.adhan()" in body(home, "void tick("))
check("Back, Home and its first button are the home", "host.apps()" in body(screen, "boolean key(") and "if (eidUp() && !away) eid.aside();" in main)
check("one press turns it off for this Eid", "Eid.stop(a, now)" in body(home, "@Override public void stop()") and "OFF, n.key()" in state)

# ---- calm: nothing runs on, nothing heavy
runs = re.findall(r"INFINITE|setRepeat\w+|ObjectAnimator|ValueAnimator|RenderEffect|BlurMask\w+|setShadowLayer|postDelayed|Timer\b|MediaPlayer|SoundPool", every)
check("nothing on the home's greeting runs on, blurs or sounds", not runs, runs)
css = eid_js[eid_js.index(".eid-band{"):eid_js.index("document.head.appendChild(st)")]
check("nor on the page's", not re.search(r"animation|filter:|backdrop|transition|box-shadow", css), re.findall(r"animation[^;]*|filter:[^;]*|transition[^;]*", css))
check("photos are read off the UI thread, at the size they are shown", "io.execute(() ->" in home and "inSampleSize" in photos and "Ram.tight(c)" in photos)
theirs = java["EidActivity.java"]
check("its page's words are drawn by the greeting itself", "EidHome.words(" in theirs)

# ---- its photos
want = {k: re.findall(r"'([\w-]{11})'", v) for k, v in re.findall(r"(10|12): (\[[^\]]+\])", eid_js[eid_js.index("EID_PHOTOS"):eid_js.index("EID_LOW")])}
have = {k: re.findall(r"/([\w-]{11})\.jpg", re.search(n + r" = \{([^}]+)\}", photos).group(1)) for k, n in (("10", "FITR"), ("12", "ADHA"))}
evening = re.search(r"evening: '([\w-]{11})'", eid_js).group(1)
check("the home and the page have the same photos, day by day", want == have and f"{evening}.jpg" in re.search(r'EVENING = "([^"]+)"', photos).group(1), (want, have))
credits = read(ROOT / "docs/PHOTO-CREDITS.md")
lost = [i for i in {evening, *sum(want.values(), [])} if i not in credits or not ((ROOT / f"assets/backgrounds/{i}.jpg").exists() or (ROOT / f"assets/night/{i}.jpg").exists())]
check("each is in the app and has its photographer's name", not lost, lost)

# ---- its page is ours only
manifest = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
entry = manifest[manifest.index('android:name=".EidActivity"'):][:420]
check("its settings page opens for our apps only", 'android:permission="sa.urtv.home.OPEN_CLEAN"' in entry.split("/>")[0], entry)
check("the switch is a row of the settings", '"تهنئة العيد"' in code(SAVER / "SettingsActivity.java") and 'openHomePage("EidActivity")' in code(SAVER / "SettingsActivity.java"))

# ---- R-819: the screensaver's copy of the home's words, run as it is, while the home answers, is away, fails, is an older one, and is not on this TV
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        files = []
        for part in read(ROOT / "tests/EidMaskRun.txt").split("\n=== ")[1:]:
            name, text = part.split("\n", 1)
            files.append(Path(tmp, name))
            files[-1].parent.mkdir(parents=True, exist_ok=True)
            files[-1].write_text(text, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SAVER / "EidMask.java"), str(SAVER / "GuestsMask.java"), *map(str, files)], check=True)
        got = dict(l.split("\t") for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.EidMaskRun"], capture_output=True, encoding="utf-8", check=True, timeout=120).stdout.splitlines())
    said = "&eid=1&eidoff=1448-10&eidsaid=2027-03-10"
    check("the family's answer is kept as the home says it, and followed when it changes", got["said"] == said and got["changed"] == "&eid=1", got)
    check("a home that is being updated or cannot answer now: the last answer stays, the greeting does not come back", got["away"] == said and got["fails"] == said and got["away2"] == "&eid=1", got)
    check("an older home, or none on this TV: there is no such answer, and no greeting; turned off, it is off here too", got["older"] == "" and got["gone"] == "" and got["off"] == "", got)
    check("the guests' switch keeps to the same rule", got["guests"] == "truetruefalse", got)
else:
    print("SKIP the screensaver's copy of the words: no javac here")

sys.exit(1 if failed else 0)
