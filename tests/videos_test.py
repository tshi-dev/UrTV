#!/usr/bin/env python3
"""4.4 «مقترحات» (R-1890, R-1891): six videos of our own list on one page. VideosRule.java runs here in all its cases (VideosRun, over the invented tests/videos-v1.sample.json): what a line
must be, which six stand on the page, when the last good list stays. Then the promises where it meets the two apps: off until its row is pressed and offered nowhere, no row and no button without a
list, nothing plays here, nothing is counted or sent, pictures only while the page is open, the family's lock and time as for the app that plays them.   python3 tests/videos_test.py"""
import json, re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, S = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def read(p): return Path(p).read_text(encoding="utf-8")
def code(p): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", read(p), flags=re.S))


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, (H / "VideosRule.java", H / "KeyApps.java", H / "RemoteButtons.java", H / "MiniJson.java", ROOT / "tests/VideosRun.java"))], check=True)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.VideosRun", str(ROOT / "tests/videos-v1.sample.json")], capture_output=True, encoding="utf-8", timeout=120)
    print(r.stdout, end="")
    lines = [x for x in r.stdout.splitlines() if x.startswith(("PASS ", "FAIL "))]
    failed += sum(x.startswith("FAIL ") for x in lines)
    check("the rule ran to its end", r.returncode == 0 and len(lines) == 41, f"{len(lines)} lines, {r.stderr}")

rule, store, page = (code(H / f"Videos{n}.java") for n in ("Rule", "", "Activity"))
main, prov, files = code(H / "MainActivity.java"), code(H / "tilawah/NowPlayingProvider.java"), code(H / "ContentFile.java")
prefs, rows, mask = code(S / "Prefs.java"), code(S / "SettingsActivity.java"), code(S / "VideosMask.java")
manifest = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
java = {f: code(f) for d in (H, S) for f in d.rglob("*.java")}
ours = rule + store + page

check("no Android in the rule", "import android" not in rule)
check("off until it is pressed", re.search(r'boolean videos\(\) \{ return \w+\.getBoolean\("videos", false\); \}', prefs) is not None)
turns = sorted(f.name for f, t in java.items() if "setVideos(" in t)
check("only its row in the settings turns it on: nobody offers it", turns == ["Prefs.java", "SettingsActivity.java"] and rows.count("setVideos(") == 1, turns)
opens = sorted(f.name for f, t in java.items() if "VideosActivity.class" in t)
check("one way to the page, the home's button", opens == ["MainActivity.java"] and main.count("VideosActivity.class") == 1, opens)
check("no list, no row and no button", 'if (VideosMask.here(this)) row("مقترحات"' in rows and "applyQuickPill(videosPill, !cleanShown && Videos.wanted(this, cfg)" in main and "getBoolean(KEPT, false)" in mask
      and 'contains("&videos=1&")) return false;' in store and "!VideosRule.allowed(list(), children(c)).isEmpty()" in store and "Videos.list().isEmpty()) { finish(); return; }" in page)
check("the list is read off the screen's thread, and the button asks the memory only", main.count("Videos.load(app)") == 2 and "clockReads.execute(() -> Videos.load(app));" in main and "Videos.load(app);" in main.split("clockReads.execute(() -> {")[1].split("runOnUiThread")[0] and "Videos.load(" not in page and "load(" not in store[store.find("static boolean wanted("):][:400])
check("every home button that goes in the row before it knows it", main.count("videosPill") >= 8, main.count("videosPill"))

check("R-1891: a list that is refused leaves the last good copy: it is looked at before the file is written", 0 < files.find("good != null && !good.good(") < files.find("renameTo("))
check("R-1891: and it waits as after any answer, not again each minute", files.find("failed.put(name") < files.find("good != null && !good.good(") and "VideosRule.good(file, FILE.value(), copy)" in store)
same = lambda p: re.sub(r"(?m)^package .*$|/\*.*?\*/|//.*$", "", read(p), flags=re.S | re.M)
check("ContentFile is one class in both apps", re.sub(r"\s+", "", re.sub(r"^package.*$", "", code(H / "ContentFile.java"), flags=re.M)) == re.sub(r"\s+", "", re.sub(r"^package.*$", "", code(S / "ContentFile.java"), flags=re.M)))

check("nothing plays here: no player, no page of the web", not re.search(r"WebView|MediaPlayer|ExoPlayer|VideoView|iframe|/embed", ours))
check("it opens in the app that is chosen, with a plain sentence when there is none", ".setPackage(app)" in page and "ما لقينا يوتيوب على هذا التلفزيون" in page and "if (app == null)" in page)
hosts = set(re.findall(r"https?://([^/\"]+)", ours))
check("no other host, no key", hosts == {"i.ytimg.com", "www.youtube.com"} and not re.search(r"(?i)api_?key|googleapis|[?&]key=", ours), hosts)
check("nothing is counted, logged or sent", not re.search(r"Counts|Log\.|HomeLog|CrashLog|Net\.post|POST|setRequestProperty", ours) and not any(re.search(r'getSharedPreferences\("videos"', t) for f, t in java.items() if f.name != "Videos.java"))
check("pictures only from the open page, small and few", ours.count("i.ytimg.com") == 1 and "i.ytimg.com" in page and "if (mine != turn || isDestroyed()) return;" in page and "PICTURE_MAX = 200 * 1024, PICTURES = 24" in page and "getCacheDir()" in page)
check("the page leaves when the time is over or kids mode came on", "if (!Videos.may(this)) finish();" in page and "if (WatchTime.over(c)) return false;" in store and "s.allowed.contains(app)" in store)
check("the family's lock, on the button and on each video", "guarded(ParentalPolicy.TILE, Videos.app(this)" in main and "Parental.guard(this," in page and "ParentalPolicy.targets(ParentalPolicy.TILE, app)" in page)
check("children's time: kids mode, their daily time, a time set for them", all(x in store for x in (".kids", "WatchTime.theirs(c)", "WatchTime.kids(c)")))
press, back = page[page.find("private void open("):].split("\n    }\n")[0], page[page.find("void onResume()"):].split("\n    }\n")[0]
check("R-1897: a video for 13 and up that stands on the page since before the children's time does not open: the video itself is asked at the press, and the page is made anew",
      "if (!Videos.may(this, v)) { show(true); return; }" in press and press.find("Videos.may(this, v)") < press.find("Parental.guard(")
      and "return !VideosRule.allowed(java.util.Collections.singletonList(v), children(c)).isEmpty();" in store)
check("R-1897: and back on the page it is made anew when who is there changed", re.search(r"else if \(young != Videos\.children\(this\)\) show\(true\);", back) is not None and "young = Videos.children(this);" in page[page.find("private void show("):])
check("what was shown and the first word of the family's time are read off the screen's thread, as the home starts", "clockReads.execute(() -> Videos.warm(app));" in main and re.search(r"static void warm\(Context c\) \{ prefs\(c\)\.getAll\(\); children\(c\); \}", store) is not None)
check("the settings' search does not name it while there is no list", 'VideosMask.here(this) || !r[0].equals("مقترحات")' in rows[rows.find("List<String[]> present("):].split("\n    }\n")[0] and rows.count("SettingsHub.search(") == rows.count("present(Parts.withLocked(SettingsHub.search("))
act = manifest[manifest.find('android:name=".VideosActivity"'):][:400]
check("the page opens for our own app only", 'android:exported="false"' in act.split("/>")[0], act)
check("the other app hears one word, that there is a list", 'sa.urtv.home.Videos.here(getContext()) ? 1 : 0' in prov and "Videos." not in prov.replace("Videos.here(", ""))
check("the guests' rule names it, alike in both apps", all(k in read(p) for p in (H / "GuestsRule.java", S / "GuestsRule.java") for k in ('"pill:videos"', '"page:VideosActivity"')))

words = re.findall(r'S\.t\("([^"]+)"', page) + ["مقترحات"]
check("the words: calm, no quote marks, nothing about favour, chance or money", not re.search(r"[«»]|عشوائي|تبرع|صدقة|إعلان|كريسماس|random", " ".join(words)) and all("عشوائي" not in t for t in (page, store)), words)
check("no thin line round a tile", "setStroke" not in page and "GlassPaint.fill(VideosActivity.this, look.focus, 16, 0)" in page)
sample = json.loads(read(ROOT / "tests/videos-v1.sample.json"))
stamp = re.search(r'UPDATED = java\.util\.regex\.Pattern\.compile\("(.*?)"\);', code(H / "DataHost.java")).group(1).replace('\\"', '"').replace("\\\\", "\\")
found = re.search(stamp, read(ROOT / "tests/videos-v1.sample.json"))
check("R-1898: the list says when it was changed, with the hour, so that a newer copy at data.urtv.tv is taken at once (DataHost.stale) and not after a day", found is not None and "T" in found.group(1) and '"updated": "2027-01-10T09:00:00Z"' in read(ROOT / "docs/DATA-HOST.md"), stamp)
check("the list in the tests is invented, and the real one is not in the apps", all(v["id"].startswith("TESTVIDEO") for v in sample["videos"]) and not list(ROOT.glob("android/*/src/main/assets/**/videos-v1*")) and not list((ROOT / "dist").glob("videos-v1*")))
print("\nall passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
