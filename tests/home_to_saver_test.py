#!/usr/bin/env python3
"""R-1450: from the home to the screensaver as one screen (test44/saver45/6-home-to-saver.mp4). The photo stays, the home's clock grows into the screensaver's place, and the
screensaver's first frame is that very picture. HomePass (no Android) on cases: which of the page's addresses the home's photo is, foreign names; then the wiring: nothing waits,
nothing is asked at the press, only our home may, and any doubt is the start of before.
Run: python3 tests/home_to_saver_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def src(p): return p.read_text(encoding="utf-8") if p.is_file() else ""
def body(s, sig):
    b = (s.split(sig, 1) + [""])[1]
    return b.split("\n    }\n", 1)[0]
def block(s, sig):   # a nested class, from its line to its own closing brace
    b = (s.split(sig, 1) + [""])[1]
    return b.split("\n    }\n", 1)[0]

main, pas, opening, start, dream, prov, act, rule = src(HOME / "MainActivity.java"), src(HOME / "SaverPass.java"), src(APP / "SaverOpening.java"), src(APP / "SaverStart.java"), src(APP / "ScreenDream.java"), src(APP / "ConfigProvider.java"), src(APP / "HomeSaverActivity.java"), src(APP / "HomePass.java")
man = src(ROOT / "android/app/src/main/AndroidManifest.xml")

# ---- the two apps draw the same picture
for n in ("OpenClock", "OpenShade"):
    a, b = src(APP / (n + ".java")), src(HOME / (n + ".java"))
    check(f"{n}: the same file in both apps but its package", a and a.replace("package sa.urtv.screensaver;", "package sa.urtv.home;") == b)
flat = lambda s: re.sub(r"\s+", " ", re.sub(r"/\*\*.*?\*/|//[^\n]*", "", s, flags=re.S)).strip()
stamp = (src(HOME / "OpenStamp.java").split("final class OpenStamp {", 1) + [""])[1].rsplit("}", 1)[0]
check("the big digits are made the same way in both", flat(stamp) and flat(stamp).replace("OpenStamp", "Stamp") == flat(block(opening, "static final class Stamp {")))
check("the last picture of the home and the first of the screensaver lay the photo and its shades with the same lines",
      "OpenShade.frame(photo.getWidth(), photo.getHeight(), w, h, k)" in pas and "OpenShade.frame(seen.sharp.getWidth(), seen.sharp.getHeight(), w, h, 1)" in opening and "OpenShade.of(s.dark, s.veil)" in pas and "OpenClock.dim(n.url, n.minutes)" in pas)

# ---- the press
go, now, ready, begin = body(main, "private boolean passToSaver()"), body(main, "private SaverPass.Now passNow()"), body(pas, "boolean ready("), body(pas, "boolean begin(")
check("the screensaver is started in the press itself, nothing waits for the move", "if (launch(i," in go and go.index("saverPass.begin(") < go.index("launch(i,") and not re.search(r"postDelayed|withEndAction|Thread|\.query\(", go))
check("nothing is asked of the other app at the press", ".query(" not in now + ready + begin and pas.count(".query(") == 2 and ".query(" in body(pas, "void ask(") and body(pas, "void ask(").index("new Thread(") < body(pas, "void ask(").index(".query("))
check("Android moves nothing between the two", "makeCustomAnimation(this, 0, 0)" in go)
check("what refuses it (an older screensaver) puts the home back and starts as always", "catch (RuntimeException e) {\n            return false;" in body(main, "private boolean launch(Intent i, Bundle how)") and "saverPass.end();" in go and "return false;" in go)
save = body(main, "private void startSaver()")
check("no: the start of before, untouched", "if (passToSaver()) return;" in save and 'SAVER_PKG + ".MainActivity"' in save and "Guests.whenTold(" in save)
for what, words in {"motion off": ("animationsOn", "Motion.move(this) == 0"), "guests": ("guests != null", "Guests.on(this)"), "the simple mode, scenes and the clean one": ("cleanShown", "scenesOn"), "children, night, sleep, the adhan": ("Parental.state(this).kids", "nightVeil != null", "Asleep.on(this)", "NowPlaying.adhanLive()"),
                    "a page over the home": ("overHome() != OverHome.HOME", "stage().covers()", "hasWindowFocus()"), "a photo on its way or laid otherwise": ("wallFront.getAlpha() < 1f", "wallFront.getScaleX() != 1f"), "hands": ("if (at < 1) return null;",), "another photo or another size of screen": ("saverPass.ready(n.key, dm.widthPixels, dm.heightPixels)",),
                    "things being moved about": ("edit != null", "appsEdit != null")}.items():
    check(f"off: {what}", all(w in now for w in words) and now, [w for w in words if w not in now])
check("off: an answer of another photo, another size, or an old one", all(w in ready for w in ("s.key.equals(key)", "s.w == w", "s.h == h", "FRESH_MS")))
check("off: an older screensaver answers with its settings", 'getColumnIndex("veil") >= 0' in pas and "HomePage.providerIsOurs(app)" in pas)
check("it is asked at every return, after the first frame, and for each new photo", re.search(r"AfterFrame\.run\([^\n]*askPass\(\)", body(main, "protected void onResume()")) and "if (resumed) askPass();" in main)

# ---- the home is never left as it was in the middle
check("the home is as it was when it is left, when it comes back, and when nothing came", "saverPass.end();" in body(main, "protected void onStop()") and "saverPass.end();" in body(main, "protected void onResume()") and "postDelayed(late, LEFT_MS)" in begin)
check("the picture kept for the next cold start is never one of the middle", "if (saverPass.running()) return false;" in body(main, "private boolean snapSettled()"))
check("no pixels are read, no picture is taken of the home", pas and not re.search(r"getPixels|PixelCopy|drawToBitmap|\.draw\(new Canvas", pas + go + now))
check("only place, size and see-through move: nothing is laid out again", "requestLayout" not in pas and "setLayoutParams" not in pas and "translationY(" in begin)

# ---- the screensaver's side
one = (man.split('android:name=".HomeSaverActivity"', 1) + [""])[1].split("/>", 1)[0]
check("only our own home may start it with a photo", 'android:permission="sa.urtv.screensaver.READ_CONFIG"' in one and re.search(r'<permission[^>]*READ_CONFIG[^>]*signature', man, re.S), one)
check("no window of Android's between: none before its first frame, see-through only where one would be shown (Android 12)",
      "@style/FromHome" in one and 'windowDisablePreview">true' in src(ROOT / "android/app/src/main/res/values/styles.xml") and "windowIsTranslucent" not in src(ROOT / "android/app/src/main/res/values/styles.xml") and 'windowIsTranslucent">true' in src(ROOT / "android/app/src/main/res/values-v31/styles.xml"))
check("it holds its first drawing for its picture, a second at the most", "HOLD_MS = 1_000" in act and "if (!content &&" in act and "return false;" in act)
check("every other start stays as it was: the preview and the dream name no photo", 'String homePhoto() { return ""; }' in src(APP / "MainActivity.java") and '}, shownUrl, "", () -> {' in dream)
check("a page built again in the same window opens as always", 'passed ? "" : homePhoto()' in src(APP / "MainActivity.java"))
load = body(opening, "static Seen load(Context c, String url, int w, int h, String homePhoto)")
check("no longer than before: the photo is read beside the rest, half as large, and the last picture is not read for nothing", load and "begun(home)" in load and "new Thread(f, \"saver-photo\")" in opening and "SaverOpening.early(this, homePhoto()," in body(act, "void onCreate(").split("super.onCreate(b);")[0] and "w / 2" in body(opening, "private static Bitmap sharp(") and "ready ? null : SaverSnapshot.load(" in start)
check("…and the one begun with is let go in any case", "begun = null;" in body(opening, "FutureTask<Bitmap> begun(String home)") and "homePhoto.isEmpty() ? null : begun(home)" in load)
check("a photo that cannot be read: the opening of R-757", 'if (sharp == null) return load(c, url, w, h, "");' in load)
check("never from the network", body(opening, "private static Bitmap sharp(").count("PhotoCache.disk(c, at)") == 2 and not re.search(r"\bopen\(|serve\(", body(opening, "private static Bitmap sharp("))
      and 'startsWith(HomePass.REPO + "photos/")) return new FileInputStream(' in body(src(APP / "PhotoCache.java"), "static InputStream disk("))
early, begun, reads = body(opening, "static void early("), body(opening, "FutureTask<Bitmap> begun(String home)"), body(opening, "FutureTask<Bitmap> read(Context c, String home, String name, int w)")
check("no memory for the shades, or a wait too long: never a photo without them, but the opening of R-757, whole",
      0 < load.find("s.shade = OpenShade.of(") < load.find("s.sharp = sharp;") and "photo.get(PHOTO_MS," in load and "photo.get()" not in load and int((re.search(r"PHOTO_MS = (\d+)", opening) or [0, "9999"])[1]) <= 500
      and 'if (!homePhoto.isEmpty()) return load(c, url, w, h, "");' in load.split("catch (Exception | OutOfMemoryError e)")[-1])
hurry = body(pas, "private static void hurry(")
check("the photo is begun with at the press already, on a thread nobody waits for, once, and let go when no window comes",
      0 < hurry.find("new Thread(") < hurry.find(".query(") and begin.rstrip().endswith("hurry(a, n.key, w, h);\n        return true;") and '"1".equals(uri.getQueryParameter("go"))' in prov
      and "if (begun != null && name.equals(begunName)) return;" in early and "if (begun == f) begun = null;" in early)
check("the main thread never waits for the old picture that is being written", "synchronized (BEGUN)" in early and "synchronized (BEGUN)" in begun and "synchronized void early" not in opening and "static synchronized java.util.concurrent" not in opening)
check("a photo of theirs deleted meanwhile (the others move up): asked before the answer, and again after the photo was read",
      "new Prefs(c).ownRev()" in body(opening, "static String[] forHome("))
check("…after it was read, not before", 0 < reads.find("sharp(c, home, w)") < reads.find("!Own.still(c, rev)") and "static synchronized boolean still(" in src(APP / "Own.java"))
check("no thread can be made (a TV out of memory): the start of before, on both sides", "catch (OutOfMemoryError e) { return null; }" in reads and pas.count("catch (OutOfMemoryError e)") == 3 and "end(); return false;" in begin and "if (!saverPass.begin(this, n)) return false;" in go)
check("a second OK while the first start is on its way starts nothing over it", save.split("\n")[1].strip().startswith("if (saverPass.running()) return;"), save[:200])
check("the home says whether it is night there, in the question and in the start", main.count("SaverPass.name(wallShownKey, nightOn)") == 2)
check("the page goes on with the same photo (R-792)", "shown = home;" in load)
asked = body(opening, "static String[] forHome(")
check("the home's question: the photo checked, the clock one of digits and of these settings, one small file read", asked and "HomePass.address(key, url)" in asked and "clock.dial" in asked and "OpenClock.look(url, w, h)" in asked and "Bitmap" not in asked)
check("the question has its own path, and one that is none gets no row", '"opening".equals(uri.getPathSegments().get(0))' in prov and "catch (RuntimeException e) { }   // a question that is none" in prov)

if not shutil.which("javac") or not rule:
    if not rule: check("HomePass is there", False)
    else: print("SKIP HomePass: no javac here")
    sys.exit(1 if failed else 0)
R = "https://raw.githubusercontent.com/tshi-dev/UrTV/master/"
OWN, PACK = (re.search(rf'String {n} = "([^"]+)"', src(APP / "PhotoCache.java"))[1] for n in ("OWN", "PACKS"))
CASES = [
    ("one of the app's own photos", "address\td:bundled:wallpapers/9hWJs7iblh8.jpg\t#city=x", "/9hWJs7iblh8.jpg"),
    ("one of ours from the list", "address\td:photo:h12.jpg\t#city=x", R + "photos/h12.jpg"),
    ("our photos are off", "address\td:photo:h12.jpg\t#ours=0", ""),
    ("…the app's own too", "address\td:bundled:wallpapers/a.jpg\t#ours=0", ""),
    ("a night photo, chosen", "address\tn:bundled:night/0rvKw0fDiHk.jpg\t#nightpics=1", R + "assets/night/0rvKw0fDiHk.jpg"),
    ("a night photo, not chosen there", "address\tn:bundled:night/0rvKw0fDiHk.jpg\t#city=x", ""),
    ("the person's own", "address\td:own:3:1735000000\t#own=5", OWN + "3.jpg"),
    ("one more than there are", "address\td:own:6:1735000000\t#own=5", ""),
    ("only the person's own: not ours", "address\td:photo:h12.jpg\t#own=5&ownmode=only", ""),
    ("only the person's own: theirs", "address\td:own:3:1\t#own=5&ownmode=only", OWN + "3.jpg"),
    ("the album has its own page", "address\td:own:3:1\t#own=5&ownmode=album", ""),
    ("a pack's photo", "address\td:pack:desert:4\t#packs=sea:9,desert:6", PACK + "desert/4.jpg"),
    ("a pack not chosen there", "address\td:pack:desert:4\t#packs=sea:9", ""),
    ("a pack's photo there is no more", "address\td:pack:desert:7\t#packs=desert:6", ""),
    ("the frame: its photo hangs on a wall", "address\td:photo:h12.jpg\t#design=frame", ""),
    ("no name", "address\tnull\t#city=x", ""),
    ("an empty one", "address\t\t#city=x", ""),
    ("a way out of the folder", "address\td:photo:../../databases/x.jpg\t#city=x", ""),
    ("…of a pack", "address\td:pack:../x:1\t#packs=../x:2", ""),
    ("an address of another place", "address\td:https://example.com/a.jpg\t#city=x", ""),
    ("a second line inside the name", "address\td:photo:h12.jpg#x\t#city=x", ""),
    ("a name without an end", "address\td:photo:" + "a" * 4000 + ".jpg\t#city=x", ""),
    # night by «صور ليلية»: the page shows our dark photos and their dark ones, nothing else (template.html applyBackground)
    ("a name that does not say night or day", "address\tphoto:h12.jpg\t#city=x", ""),
    ("night: a night photo by day there", "address\td:bundled:night/0rvKw0fDiHk.jpg\t#nightpics=1", ""),
    ("night: our day photo", "address\tn:photo:h12.jpg\t#nightpics=1", ""),
    ("night: the app's own day photo", "address\tn:bundled:wallpapers/a.jpg\t#nightpics=2", ""),
    ("night: a pack rests", "address\tn:pack:desert:4\t#packs=desert:6&nightpics=1", ""),
    ("night: their bright photo", "address\tn:own:3:1\t#own=5&nightpics=1&owndark=1,4", ""),
    ("night: their dark one", "address\tn:own:4:1\t#own=5&nightpics=1&owndark=1,4", OWN + "4.jpg"),
    ("night: theirs only, and enough are dark: not ours", "address\tn:bundled:night/0rvKw0fDiHk.jpg\t#own=5&ownmode=only&nightpics=1&owndark=1,2,4", ""),
    ("night: theirs only, too few are dark: ours too", "address\tn:bundled:night/0rvKw0fDiHk.jpg\t#own=5&ownmode=only&nightpics=1&owndark=1,2", R + "assets/night/0rvKw0fDiHk.jpg"),
    ("night: the setting is off there", "address\tn:own:4:1\t#own=5&owndark=1,4", ""),
    ("night, before the settings are read: theirs", "likely\tn:own:4:1", OWN + "4.jpg"),
    ("the revision their photo was given under", "revision\td:own:3:17", "17"),
    ("…none for ours", "revision\td:photo:h12.jpg", "null"),
    ("before the settings are read: ours", "likely\td:photo:h12.jpg", R + "photos/h12.jpg"),
    ("…a pack's", "likely\td:pack:desert:4", PACK + "desert/4.jpg"),
    ("…the person's own", "likely\td:own:3:1735000000", OWN + "3.jpg"),
    ("…a pack's that is an address", "likely\td:pack:../x:1", ""),
    ("…none", "likely\tnull", ""),
    ("how black, and the shade", "shade\t" + R + "photos/h1.jpg 0.35 true", "0.35 1.0"),
    ("no shade", "shade\t/a.jpg 0 false", "0.0 0.0"),
    ("a TV that has not shown the page yet", "shade\t", "null"),
    ("no notes", "shade\tnull", "null"),
    ("a number that is none", "shade\t/a.jpg NaN true", "null"),
    ("blacker than black", "shade\t/a.jpg 7.5 true", "null"),
    ("half a line", "shade\t/a.jpg 0.3", "null"),
]
with tempfile.TemporaryDirectory() as tmp:
    stub = Path(tmp) / "PhotoCache.java"
    stub.write_text(f'package sa.urtv.screensaver;\nfinal class PhotoCache {{ static final String OWN = "{OWN}", PACKS = "{PACK}"; }}\n', encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(stub), str(APP / "OpenClock.java"), str(APP / "NightPics.java"), str(APP / "HomePass.java"), str(ROOT / "tests/HomePassRun.java")], capture_output=True, text=True)
    check("HomePass compiles without Android", r.returncode == 0, r.stderr[-500:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.HomePassRun"], input="\n".join(c[1] for c in CASES) + "\n", capture_output=True, text=True).stdout.split("\n")
        for (name, _, want), got in zip(CASES, out + [""] * len(CASES)):
            check(name, got == want, f"{got!r}, wanted {want!r}")
sys.exit(1 if failed else 0)
