#!/usr/bin/env python3
"""4.4 speed 1: leaving the home makes its cold-start picture again only when the last good one is of another home or 10 minutes old: the pictures
made are counted (SnapFresh, no Android), then the wiring: every thing the picture shows is in its word.   python3 tests/perf_snapshot_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

read = lambda n: (H / n).read_text(encoding="utf-8")
main, snap, cfg = read("MainActivity.java"), read("HomeSnapshot.java"), read("ConfigSnapshot.java")
state = main.split("private String snapState() {")[1].split("\n    }\n")[0]
check("the word holds the look, light, size and language, this screen, the favourites as built, the photo, the cards' page, the settings, kids mode, the clean home",
      all(x in state for x in ("HomeSnapshot.key(", "identityHashCode(this)", "appsShownGen", "wallShownKey", "wallShownRev", "sceneHome.word()", "homeCard.shownUrl()", "sideCards.word()", "lastCfg.fragment", "lastCfg.values()", "cleanShown", "Ram.tier(this)", "drawnWith", "HomeSnapshot.shape(homeRoot")), state)
values = cfg.split("String values() {")[1].split("\n    }\n")[0]
# every field of the screensaver's answer is in the state, or says here why it draws nothing: a new one fails until it is in one of the two
ELSEWHERE = {"fragment": "in the state by itself", "homePanel": "the cards' address (shownUrl)", "homePanels": "the cards' address", "layoutSaid": "the cards' address (and homeLayout)",
             "cardFit": "the cards' address", "stale": "how the answer was got", "placeTicket": "when the answer was asked", "keyApps": "what a key opens: nothing is drawn", "lookId": "in the state by itself (lookId())"}
top = "\n".join(l for l in cfg.split("\n") if re.match(r"    (?! )(?!.*\bstatic\b)", l))
declared = {n.strip().split(" ")[0].split("=")[0] for m in re.finditer(r"^    (?:private |final |volatile )*(?:String|boolean|int|long)\s+([^;(){}]+);", top, re.M) for n in re.sub(r'"[^"]*"', "", m[1]).split(",")}
check("the screensaver's answer: each field is in values() or has its reason", len(declared) > 25 and all((f in values) != (f in ELSEWHERE) for f in declared) and set(ELSEWHERE) <= declared,
      [f for f in declared if (f in values) == (f in ELSEWHERE)])
fields = ("appearance look tweaks pagesDark matchApp greetingOn adhanBarOn listenPillOn updateBellOn watchNextOn favBar pillsHidden homeLayout scenePacks sceneStay sceneByTime "
          "sceneByWeather homeBg homeClock appsStyle greetingName cityChosen glassSize glassRows appsAlign uiSmooth simple still weatherLine").split()
check("values(): every setting the home is drawn from", all(f in values for f in fields), [f for f in fields if f not in values])
# every settings file of the launcher is a whole one of HomeDrawn, or says here why the home's picture does not need it: a new file fails until it is in one of the two
SHOWN = "whether it shows is in the state (HomeSnapshot.shape)"
REASON = {"home_snapshot": "when the kept picture was let go: nothing is drawn from it", "greeting": "the weather's last answer (some minutes old, as the clock); the fog is in the scene's word", "home_nudge": SHOWN, "update_notice": SHOWN, "doctor_offer": SHOWN, "sleep": SHOWN,
          "config_last": "the screensaver's answer: lastCfg", "place": "the same", "homecard": "the cards' address (shownUrl)", "urtv_lang": "HomeSnapshot.key", "ram": "Ram.tier in the state; the rest are signals",
          "tilawah": "the adhan and the recitation: " + SHOWN, "duas": "a player's page", "audio_lib": "a player's page", "reminders": "said once", "kickoffs": "alarms", "notify_ask": "asked once",
          "home_follows": "«المباريات»'s page", "portfolio": "«الأسهم»'s page", "markets_fx": "«الأسهم»'s page", "suggested": "its page", "tv_clean": "whether the button «تنظيف» shows is in the state (HomeSnapshot.shape), and its name too (cleanPillWanted() ? TvCleaner.way(this), checked in tests/off_as_44_test.py)", "control": "«مركز التحكم»'s page",
          "scenes": "a pack's download (SceneHome.word has the scene)", "a11y": "repairs", "beta_notes": "asked once", "beta_update": "asked once", "start_ask": "when «ابدأ بـ» was last asked (R-1142): a page over the home, nothing on it", "update_carry": "repairs", "mute_keep": "the sound", "maghrib": "the sound (the mark of a mute of ours, and the day of the last quiet)", "start_app": "the sign on the box is drawn as the apps are built, and that is in the state",
          "videos": "which videos of «مقترحات» this TV has shown: its page, nothing on the home is drawn from it", "crashloop": "repairs", "ledger_push": "the setup", "saver_hold": "the setup", "parts": "the setup", "linked": "the phones joined by the site: their own page, nothing on the home is drawn from it", "adhan_phone": "which phone may set the adhan, and what goes back: its own page, nothing on the home is drawn from it", "guests": "no picture is taken or shown while the mode is on", "guests_wifi": "the guests' screen alone", "iftar": "the evening whose countdown was closed: no picture is taken while its screen is up (snapSettled)", "eid": "the greeting: no picture is taken while it is up (snapSettled); the family's day of the Eid is in the date, which is as old as the clock", "eid_gifts": "its page", "watch": "the children's moon: no picture is taken while it is up (snapSettled)", "asleep": "the darker home and its moon: no picture is taken while it is on (snapSettled)", "school": "the school morning: no picture is taken while it is up (snapSettled)", "ad_sums": "the day's counts (Ads.sums): nothing on the home is drawn from it"}
LEFT_OUT = {"wallpaper", "wallpaperAt", "wallNight", "wallSmallNight", "photoIndex", "photoIndexAt", "ownRev", "homePacksRev", "glass_key", "glass_hi", "glass_lo", "glass_home_light", "options_hint", "options_hint_en", "options_hint_v"}
code = {p: p.read_text(encoding="utf-8") for p in sorted((ROOT / "android/launcher/src/main/java").rglob("*.java"))}
names = {m[1]: m[2] for t in code.values() for m in re.finditer(r'String (NUDGE_PREFS|BETA_PREFS) = "(\w+)"', t)}
opened = set()
for p, t in code.items():
    if p.name == "HomeDrawn.java": continue
    own = {**names, **{m[1]: m[2] for m in re.finditer(r'\b(PREFS) = "(\w+)"', t)}}
    for a in re.findall(r"getSharedPreferences\(\s*([^,]+?)\s*,", t):
        a = a.split(".")[-1]
        if p.name == "MainActivity.java" and a in ("f", "f[0]"): continue   # HomeDrawn's own files
        opened.add(a.strip('"') if a.startswith('"') else own.get(a, "?" + a))
drawn = read("HomeDrawn.java").split("FILES = {")[1].split("\n    };")[0]
whole = [re.findall(r'"(\w+)"', x) for x in re.findall(r"\{([^{}]*)\}", re.sub(r"//[^\n]*", "", drawn))]
files = [w[0] for w in whole]
check("our own settings: every file the launcher opens is a whole one of HomeDrawn, or has its reason", len(opened) > 30 and not set(files) & set(REASON) and opened == set(files) | set(REASON),
      (sorted(opened - set(files) - set(REASON)), sorted((set(files) | set(REASON)) - opened)))
check("the names left out of a whole file are the known ones", {n for w in whole for n in w[1:]} == LEFT_OUT, whole)
check("the settings in the state are those the home was last drawn with, and must still be the ones kept", "drawnWith = ownSettings();" in main.split("private void updateClock(ConfigSnapshot cfg) {")[1].split("\n    }\n")[0][-60:]
      and "HomeDrawn.word(f -> getSharedPreferences(f, MODE_PRIVATE).getAll())" in main)
ready = main.split("private boolean snapSettled() {")[1].split("\n    }\n")[0]
check("both pictures wait for a settled home (WallFirstFrame.snapshotSettled)", main.count("wallTrimmed) && snapSettled()") == 2 and main.count("HomeSnapshot.capture(") == 2)
check("settled: the photo's fade is over (its layer is opaque), or the scene's; no cover; the cards' page and the side cards painted; the asked apps and the lines of «الوضع البسيط» drawn", all(x in ready for x in (
      "scenesOn && sceneHome != null ? sceneHome.settled()", "wallFront.getDrawable() != null && wallFront.getAlpha() >= 1f", "homeLook.busy()", "snapGoing.getParent() != null", "homeCard.settled()", "sideCards.settled()",
      "appsSettled()", "simpleDrawn == simpleAsked", "ownSettings().equals(drawnWith)")), ready)
check("a start straight into the scenes keeps a picture too; an old prayer answer that comes late is dropped; our files are read on a thread first", "return fullPhotoShown || scenesOn && sceneHome != null;" in main
      and "if (asked != simpleAsked) return;   // an older answer that comes late\n                simpleDrawn = asked;" in main and "clockReads.execute(() -> { for (String[] f : HomeDrawn.FILES) app.getSharedPreferences(f[0], MODE_PRIVATE).getAll(); });" in main)
card, side, scene = read("HomeCard.java"), read("SideCards.java"), read("SceneHome.java")
check("the cards' page let go while it loaded is not «loading» for ever (the clean home could never keep a picture)", "loading = false;" in card.split("    void destroy() {")[1].split("\n    }\n")[0])
check("the side cards: asked and answered, their page painted", "asked == answered && !(web != null && loading)" in side and side.count("loading = true;") == 1 and "if (v == web) loading = false;" in side and "side.answered(asked);" in main)
check("the scene: the word is the scene DRAWN and its mood; settled only with its fade over", 'drawn = sc.pack + "/" + sc.id;' in scene.split("front = back == slots[0]")[1][:120] and 'night ? "night" : "day"' in scene and 'byWeather && fog ? "fog"' in scene
      and "!waiting && slots[front].photoBm != null && slots[front].box.getAlpha() >= 1f" in scene and scene.count("waiting = true;") == 2)
check("onPause asks before it copies; the idle picture is always made", "&& !HomeSnapshot.fresh(snapState())) HomeSnapshot.capture(this" in main and main.count("HomeSnapshot.fresh(") == 1)
check("kept only after the file was written; a wipe forgets it, and one written after a wipe goes", "if (save(app, full, key, look) && !FRESH.kept(state, at, wipes)) clear(app);" in snap
      and "FRESH.forget();" in snap.split("static void clear(Context c) {")[1][:60])
if not shutil.which("javac"):
    print("SKIP the count: no javac here"); sys.exit(1 if failed else 0)
want = {"nine-leaves-in-nine-minutes": 1, "ten-minutes-old": 1, "another-look-at-once": 1, "the-first-look-again": 1, "wiped": 1, "two-failures-then-one-good": 3, "written-after-a-wipe": 0,
        "clean-keep-changed": 1, "clean-prayer-changed": 1, "clean-place-changed": 1, "a-setting-nobody-listed": 1, "a-lock": 1, "the-photo-turn-only": 0, "not-settled": 0, "settled": 1}
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "SnapFresh.java"), str(H / "HomeDrawn.java"), str(H / "WallFirstFrame.java"), str(ROOT / "tests/PerfSnapRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PerfSnapRun"], check=True, capture_output=True, text=True).stdout.split()
got = {k: int(v) for k, v in zip(out[::2], out[1::2])}
for k, v in want.items(): check(f"pictures made, {k}: {v}", got.get(k) == v, got.get(k))
sys.exit(1 if failed else 0)
