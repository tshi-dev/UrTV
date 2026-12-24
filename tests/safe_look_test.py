#!/usr/bin/env python3
"""4.4 the safe pages as approved in pictures (24 Dec 2026): the page after a failed home, the light home and the screensaver's plain clock stand over a photo of ours, not a grey box on
black. The rule of that photo: it comes with the app, one small copy, read on a thread after the page's first picture; whatever fails while it is read leaves the page's own colours and the
page as it was; after a light home fell (its photo may have been why) the next page and the next light home have none. That runs on a JVM with a made-up Android
(tests/SafeLookStubs.txt), as do the page's measures, its row of apps (0, 3, 40) and where the D-pad goes (SafePlan); the wiring is read from the source. Needs javac.

    python3 tests/safe_look_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME, APP = (ROOT / "android" / p for p in ("launcher/src/main/java/sa/urtv/home", "app/src/main/java/sa/urtv/screensaver"))
ASSETS = ROOT / "android/launcher/src/main/assets"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")
def body(s, sig):
    b = s.split(sig, 1)[1]
    return b[:b.index("\n    }\n")]

ground, page, plan, safe, main, care, clock = (text(p) for p in (HOME / "PhotoGround.java", HOME / "SafePage.java", HOME / "SafePlan.java", HOME / "SafeActivity.java", HOME / "MainActivity.java",
                                                                HOME / "setup/HomeCare.java", APP / "PlainClock.java"))

# ---- the photo
check("the screensaver's PhotoGround is the home's", text(APP / "PhotoGround.java") == ground.replace("package sa.urtv.home;", "package sa.urtv.screensaver;", 1))
names = {k: re.search(k + r' = "([^"]+)"', ground)[1] for k in ("DUSK", "NIGHT")}
where = {"DUSK": ASSETS / names["DUSK"], "NIGHT": ROOT / "assets" / names["NIGHT"]}
check("both photos are in the repository once, and come with the apps", all(p.is_file() for p in where.values()) and sum(1 for d in (ROOT / "assets", ROOT / "android/launcher/src/main/assets", ROOT / "android/app/src/main/assets") for p in d.rglob("*.jpg") if p.name in [w.name for w in where.values()]) == 2
      and "'../../assets'" in text(ROOT / "android/app/build.gradle").split("main { assets.srcDirs")[1].split("\n")[0], {k: str(p) for k, p in where.items() if not p.is_file()})
credits = text(ROOT / "docs/PHOTO-CREDITS.md")
check("both have their photographer's line in docs/PHOTO-CREDITS.md", all(Path(n).stem in credits for n in names.values()), names)
code = re.sub(r"/\*.*?\*/|//[^\n]*", "", ground, flags=re.S)
check("nothing is asked of the network, a cache, the person's photos or another app: only the packed file is opened", not re.search(r"http|URL|getCacheDir|getContentResolver|Uri|Glide|sceneDir", code) and code.count("getAssets().open(asset)") == 2 and code.count("BitmapFactory.decode") == 2, code.count("getAssets()"))
for sig, words in (("private void read() {", "catch (OutOfMemoryError | RuntimeException e)"), ("private void file(final int mine) {", "catch (IOException | RuntimeException | LinkageError | OutOfMemoryError e)")):
    check(f"{sig.split('(')[0].split()[-1]}(): whatever fails there ends there", words in body(ground, sig))

# ---- who has it
check("the page after a failed home, the light home and the plain clock: one PhotoGround each, with a mark of its own", 'PhotoGround.dusk(c, "safe", null)' in page and 'PhotoGround.home(this, "home", ' in main and 'PhotoGround.night(c, "saver", null)' in clock
      and sum(s.count("PhotoGround.") for s in (page, main, clock)) == 3)
check("the home has it only when it is the light one, and not when a light home fell and none has lived since", re.search(r"if \(LightStart\.on\(\)\) \{ final Context app = getApplicationContext\(\); backdrop\.setBackground\(PhotoGround\.home\(this, \"home\", \(\) -> !sa\.urtv\.home\.setup\.HomeCare\.fell\(app\)\)\); \}", main)
      and "return HomeState.rest(c).rests > 0;" in care)
begin, fallen = body(safe, "private void begin(boolean again) {"), body(safe, "private void fallen() {")
check("the page after the light home fell has no photo: when the home itself says so (tried), and when it fell or never came while this page waited under it",
      begin.index("if (getIntent().getBooleanExtra(TRIED, false)) photo = false;") < begin.index("if (tried) own(); else repairing();") and begin.index("photo = false;") < begin.index("apps(); return;")
      and fallen.index("photo = false;") < fallen.index("own();"))
draw = body(safe, "private void draw(")
check("...it is told before the page is drawn, and also after Android made the page again", draw.index("page.photo(photo);") < draw.index("page.set(") and 'photo = b == null || b.getBoolean("photo", true);' in safe and 'b.putBoolean("photo", photo);' in safe)
check("a new failure, after a home that lived, has it again", "setIntent(i); photo = true; begin(false);" in safe)
check("nobody sees the screensaver's clock any more: its photo is let go", "ground.setVisible(false, false); super.onDetachedFromWindow();" in clock)

# ---- the page
check("the gold line is SafePlan's (never full), and page 1 has it; the ring is on the page that counts; the row on the page of apps", "SafePlan.filled(" in page and "SafePlan.ring(left, from)" in page
      and "stage == REPAIRS ? SafePage.WORKS : stage == LISTS ? SafePage.LISTS : SafePage.COUNTS" in safe)
check("a hidden button is left out before the row is measured", "for (Button b : buttons) if (b != null) { keys.add(b); addView(b); }" in page)
check("the focus: the first app, else the first button, asked for after the page stands", "want = stop(SafePlan.first(sheet.keys.size(), cells.getChildCount()));" in page and "v.requestFocus()" in body(page, "protected void onLayout(boolean changed, int l, int t, int r, int b) {"))
check("the D-pad goes where SafePlan says, all four ways", "SafePlan.go(at, way, n, cells.getChildCount(), lastButton, lastApp)" in page and all(f"SafePlan.{w}" in page for w in ("UP", "DOWN", "FORWARD", "BACK")))
check("an app's icon that cannot be read leaves its letter", "Monogram.letter(app.name)" in page and "catch (RuntimeException | LinkageError | OutOfMemoryError e) { return null; }" in page)
check("a message is the sheet's own line, in gold, and is said aloud", "setTextColor(String.valueOf(s).equals(body) ? SOFT : GOLD);" in page and "line.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);" in page)
check("the page asks no other app and no network for its date, clock and prayer", not re.search(r"getContentResolver|http|ConfigSnapshot|WebView", re.sub(r"/\*.*?\*/|//[^\n]*", "", page, flags=re.S)))
kept = body(text(HOME / "tilawah/NowPlaying.java"), "public static String keptPrayer(Context")
check("...the next prayer is counted from the place this app kept", "Place.kept(" in kept, kept)

# ---- the words
words = re.findall(r'S\.n\("([^"]+)"\)', safe)
rows = dict(l.split("\t", 1) for f in ("home.tsv", "setup.tsv") for l in text(ROOT / "i18n/en" / f).splitlines() if "\t" in l and not l.startswith("#"))
check("every word of the page has its English", all(w in rows for w in words), [w for w in words if w not in rows])
check("no quotation marks and no scary words, in both languages", not [w for w in words for s in (w, rows.get(w, "")) if re.search("[«»]|crash|error|fail|broke|stopped|خطأ|تعطل|انهار|وقفت|فشل", s, re.I)])

if not shutil.which("javac"):
    print("SKIP the JVM part: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    t, files = Path(tmp), []
    for part in text(ROOT / "tests/SafeLookStubs.txt").split("//// ")[1:]:
        name, src = part.split("\n", 1)
        (t / "s" / name).parent.mkdir(parents=True, exist_ok=True)
        (t / "s" / name).write_text(src, encoding="utf-8")
        files.append(str(t / "s" / name))
    for n, p in where.items():
        (t / "assets" / names[n]).parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(p, t / "assets" / names[n])
    (t / "files").mkdir()
    files += [str(HOME / f) for f in ("PhotoGround.java", "SafePlan.java", "CouchPlan.java", "NightPics.java", "ScenePlan.java")] + [str(ROOT / "tests/SafeLookRun.java")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *files], capture_output=True, text=True)
    check("PhotoGround and SafePlan compile with the stubs", r.returncode == 0, r.stderr[-1500:])
    if r.returncode == 0:
        r = subprocess.run(["java", "-Djava.awt.headless=true", f"-Dfiles={t / 'files'}", f"-Dassets={t / 'assets'}", "-cp", tmp, "sa.urtv.home.SafeLookRun"], capture_output=True, text=True, timeout=120)
        print(r.stdout, end="")
        if r.stderr: print(r.stderr[-1500:])
        failed += r.stdout.count("FAIL ") + (r.returncode != 0)
        got = r.stdout.count("PASS ") + r.stdout.count("FAIL ")
        want = len(re.findall(r"^ +check\(", text(ROOT / "tests/SafeLookRun.java"), re.M)) + 5 + 3   # the loops: six photos that cannot be read, four marks
        check("every check ran", want > 40 and got == want, (got, want))
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
