#!/usr/bin/env python3
"""4.4 the two ads (docs/ADS.md): who may see them (AdRule, run on a plain JVM), one switch each, «إعلان» on every one, the first focus and the ways of the
remote, no view that names a next focus (Android 8.0), movement only in front and never while the Quran plays, no network, no sound, small files, the QR codes'
addresses, the words, the licences and the docs. SKIP of the first part without javac.   Run: python3 tests/ads_test.py"""
import re, shutil, subprocess, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
AM, HM = ROOT / "android/app/src/main", ROOT / "android/launcher/src/main"
A, H = AM / "java/sa/urtv/screensaver", HM / "java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8")
def code(p): return re.sub(r'("(?:\\.|[^"\\\n])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", read(p), flags=re.S)   # no comments
def body(s, head):
    """a method's text, from its head to its closing brace"""
    i = s.index(head); j = s.index("{", i); n = 0
    for k in range(j, len(s)):
        n += (s[k] == "{") - (s[k] == "}")
        if n == 0: return s[i:k + 1]

OURS = [A / f"{n}.java" for n in ("AdKit", "AdGate", "TakkaLogo", "TakkaBanner", "TakkaActivity", "ZadhmLine")] + [H / f"{n}.java" for n in ("AdKit", "AdRule", "Ads", "ZadhmBanner", "ZadhmActivity")]
src = {p.parent.name + "/" + p.stem: code(p) for p in OURS}

# ---- who may see them
RUN = """package sa.urtv.home;
import java.util.*;
public class AdRuleRun {
  static ParentalPolicy.State s(boolean pin, boolean kids, String... locked) { return new ParentalPolicy.State(pin, kids, new HashSet<>(Arrays.asList(locked)), null); }
  static void p(String n, ParentalPolicy.State s) { System.out.println(n + "=" + (AdRule.games(s) ? 1 : 0) + (AdRule.zadhm(s, true) ? 1 : 0) + (AdRule.zadhm(s, false) ? 1 : 0)); }
  public static void main(String[] a) {
    p("nothing", ParentalPolicy.State.nothingSet()); p("pin", s(true, false)); p("kids", s(true, true));
    p("settings", s(true, false, ParentalPolicy.OWN_SETTINGS)); p("app", s(true, false, "sa.urtv.screensaver")); p("listen", s(true, false, ParentalPolicy.LISTEN));
    p("other", s(true, false, "com.google.android.youtube.tv")); p("nopin", s(false, false, ParentalPolicy.OWN_SETTINGS, ParentalPolicy.LISTEN));
  }
}"""
WANT = {"nothing": "110", "pin": "110", "kids": "000", "settings": "010", "app": "010", "listen": "100", "other": "110", "nopin": "110"}   # Takka, Zadhm, Zadhm in a build without «تلاوة»
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as t:
        f = Path(t) / "AdRuleRun.java"; f.write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, str(f), str(H / "AdRule.java"), str(H / "ParentalPolicy.java")], capture_output=True, text=True)
        check("AdRule compiles with nothing of Android", c.returncode == 0, c.stderr[-600:])
        out = dict(l.split("=") for l in subprocess.run(["java", "-cp", t, "sa.urtv.home.AdRuleRun"], capture_output=True, text=True).stdout.split()) if not c.returncode else {}
        for k, v in WANT.items(): check(f"who may see them: {k}", out.get(k) == v, f"{out.get(k)} instead of {v}")
else: print("SKIP AdRule on a JVM: no javac")
ads, prov = src["home/Ads"], code(H / "tilawah/NowPlayingProvider.java")
check("a state that cannot be read shows no ad", ads.count("catch (RuntimeException e) { return false; }") == 2)
check("the provider's row", '"takka", "zadhm", "playing"' in prov and "Ads.games(getContext())" in prov and "Ads.zadhm(getContext())" in prov and "MusicService.carryOurPlaying()" in prov)
gate = src["screensaver/AdGate"]
check("the home app is there but silent, or old: no ad", gate.count("playing = true; return new Answer(false, false);") >= 2 and "if (here(app))" in gate)
check("before any answer nothing moves", "boolean playing = true" in gate)
check("the home app is asked on a thread of its own", gate.count("new Thread(") == 2 and "read(" not in body(gate, "static Answer last"))

# ---- one switch each
check("Takka's switch", len(re.findall(r"static final boolean TAKKA = (?:true|false);", gate)) == 1 and "this.takka = TAKKA && takka" in gate)
check("Zadhm's switch", len(re.findall(r"static final boolean ZADHM = (?:true|false);", src["home/AdRule"])) == 1 and "return ZADHM &&" in src["home/AdRule"])
check("a page whose ad is off closes itself", "if (!a.takka) { finish(); return; }" in src["screensaver/TakkaActivity"] and "final boolean may = Ads.zadhm(app);" in src["home/ZadhmActivity"] and "if (!may) { finish(); return; }" in src["home/ZadhmActivity"])

# ---- «إعلان», the words, the languages
for n, pic in (("screensaver/TakkaBanner", "ad_takka_tag"), ("screensaver/ZadhmLine", "ad_zadhm_tag"), ("home/ZadhmBanner", "ad_zadhm_tag"), ("home/ZadhmActivity", "ad_zadhm_tag")):
    check(f"«إعلان» is on it: {n}", "R.drawable." + pic in src[n] and 'S.t("إعلان: ' in src[n])
check("«إعلان» is on it: screensaver/TakkaActivity", "TakkaBanner.tag(page" in src["screensaver/TakkaActivity"] and 'S.t("إعلان: ' in src["screensaver/TakkaActivity"])
tags = [p for m in (AM, HM) for p in (m / "res/drawable").glob("ad_*_tag.xml")]
check("the label's picture is the word «إعلان»", len(tags) == 3 and all("«إعلان»" in read(p).split("\n")[0] for p in tags), tags)
en = {m: dict(l.split("\t", 1) for l in read(ROOT / f"i18n/en/{m}.tsv").split("\n") if "\t" in l) for m in ("saver", "home")}
for side, m in (("screensaver/", "saver"), ("home/", "home")):
    said = {w for n, s in src.items() if n.startswith(side) for w in re.findall(r'S\.t\("([^"]+)"\)', s)}
    check(f"every description has its English ({m})", said and all(re.search("[A-Za-z]", en[m].get(w, "")) or w == "إغلاق" for w in said), [w for w in said if w not in en[m]])
tag = re.search(r'<string name="tagline">([^<]*)<', read(HM / "res/values/strings.xml")).group(1)
check("«تلاوة»'s line no longer says «بلا إعلانات»", tag == "القرآن الكريم" and en["home"].get(tag) and "بلا إعلانات" not in tag)

# ---- the same kit in both apps
check("AdKit is one file in both apps", read(A / "AdKit.java").replace("package sa.urtv.screensaver;", "package sa.urtv.home;", 1) == read(H / "AdKit.java"))

# ---- the remote
for n, s in src.items(): check(f"no view names a next focus: {n}", not re.search(r"setNextFocus|nextFocus", s))
kit = src["screensaver/AdKit"]
games = code(A / "QuizGamesActivity.java"); sett = code(A / "SettingsActivity.java"); til = code(H / "tilawah/MainActivity.java")
check("the games list starts on a game", "sel = GameRegistry.firstFocus(shown(), GamePrefs.last(this));" in games and "head = AD" not in body(games, "protected void onResume"))
key = body(games, "public boolean dispatchKeyEvent")
check("games: up reaches the banner, down leaves it, a held OK opens nothing twice",
      "if (dy < 0 && sel < COLS) { head = adMay && adHere() ? AD : 1;" in key and "if (dy != 0) { head = dy > 0 ? 0 : 1;" in key and "if (e.getRepeatCount() == 0) startActivity(new Intent(this, TakkaActivity.class))" in key)
check("games: never pushed in under the hand", "if (a.takka && !was && keyed) return;" in games)
check("settings: never pushed in under the hand", "if (adLine != null || (!adRoomOn && keyed)) return;" in sett)
check("settings: down goes back, the other arrows stay", "KEYCODE_DPAD_DOWN) { if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) adDown(); return true; }" in sett)
check("settings: a list built again neither gives the line the focus nor takes it", "adLine.setFocusable(false)" in body(sett, "private void render()") and "if (adHas()) { pendingFocus = null; return; }" in sett)
way = body(sett, "private void adWay")
check("settings: the top buttons lead up to the line, never to themselves", "t.getNextFocusUpId() == t.getId()) t.setNextFocusUpId(R.id.ad_line)" in way and "t.setNextFocusUpId(View.NO_ID)" in way)
check("settings: one hook for the «tvOS» style", sett.count("ts == null") >= 1 and "private boolean adPlace() { return ts == null; }" in sett and "HOOK" in read(A / "SettingsActivity.java"))
check("«تلاوة»: no focus on the banner before the list has it", "setFocusable(false);" in src["home/ZadhmBanner"] and "list.post(() -> { if (ad != null) ad.ready(); })" in til and til.index("focusList(target);") < til.index("ad.ready()"))
tk = body(til, "public boolean onKeyDown")
check("«تلاوة»: up from the tabs reaches it, down leaves it", "if (ad != null) ad.requestFocus(); return true;" in tk and "KEYCODE_DPAD_DOWN) { tabViews[tab].requestFocus(); return true; }" in tk)
check("«تلاوة»: gone when kids mode or a lock came meanwhile", "!sa.urtv.home.Ads.zadhm(this)" in body(til, "protected void onResume"))
for n in ("screensaver/TakkaActivity", "home/ZadhmActivity"):
    check(f"the X closes the page, Back is Android's own: {n}", "v -> finish()" in src[n] and "onBackPressed" not in src[n] and "KEYCODE_BACK" not in src[n])
check("the X has the focus from the start", "v.requestFocus();" in body(kit, "static View close"))

# ---- movement
play = body(kit, "boolean play()")
check("a move needs its view on the screen, animations, and silence", "!view.isAttachedToWindow() || !moves(view.getContext()) || quiet.now()" in play and "if (quiet.now()) { stop(); return; }" in play)
check("animations off or «الوضع الخفيف»: none", "Motion.move(c) > 0" in kit and "ANIMATOR_DURATION_SCALE" in kit)
check("a stopped move stands finished, also when its view goes", "pose.at(end);" in body(kit, "void stop()") and "onViewDetachedFromWindow(View v) { stop(); }" in kit)
check("no layout and no endless animator", not any(re.search(r"requestLayout|INFINITE|setRepeat|Handler\(|Timer", s) for s in src.values()))
check("only the confetti draws again as it moves", [n for n, s in src.items() if re.search(r"\binvalidate\(\)", s)] == ["screensaver/TakkaActivity"])
check("no confetti on a TV with little memory", "Prefs.ramTier(this) == Prefs.RAM_NORMAL ?" in src["screensaver/TakkaActivity"])
ban = src["screensaver/TakkaBanner"]
check("Takka's clock again every nine seconds, while in front", "EVERY_MS = 9000" in ban and "if (!on) { intro.stop(); again.stop(); return; }" in ban and "removeCallbacks(turn)" in ban and "front(false)" in body(ban, "protected void onDetachedFromWindow"))
for n, s, stop in (("games", games, "ad.front(false)"), ("settings", sett, "adLine.stop()"), ("«تلاوة»", til, "ad.stop()"), ("Takka's page", src["screensaver/TakkaActivity"], "move.stop()"), ("Zadhm's page", src["home/ZadhmActivity"], "move.stop()")):
    check(f"onPause stops it: {n}", stop in body(s, "void onPause()"))
check("the Quran, the radio and the adhan are asked: home", all("carryOurPlaying" in src[n] for n in ("home/ZadhmBanner", "home/ZadhmActivity")))
check("the Quran, the radio and the adhan are asked: screensaver", all("quiet(" in src[n] for n in ("screensaver/TakkaActivity", "screensaver/ZadhmLine")) and "AdGate.quiet(this)" in games)

# ---- nothing leaves the TV, no sound
BAD = r"java\.net|HttpURL|openConnection|WebView|ACTION_VIEW|Uri\.parse\(\"http|MediaPlayer|SoundPool|AudioTrack|ToneGenerator|playSoundEffect|Socket|sendBroadcast|Log\."
for n, s in src.items(): check(f"no network, no website, no sound, no count: {n}", not re.search(BAD, s), re.findall(BAD, s))
check("an ad's button is silent", "setSoundEffectsEnabled(false)" in kit)
urls = {n: re.findall(r'"(https?://[^"]+)"', s) for n, s in src.items() if '"http' in s}
check("the two addresses, for the QR codes only", urls == {"screensaver/TakkaActivity": ["https://takkagames.com"], "home/ZadhmActivity": ["https://zadhm.com"]} and all("QrCode.encode(URL)" in src[n] and src[n].count("URL") == 2 for n in urls), urls)
am, hm = read(AM / "AndroidManifest.xml"), read(HM / "AndroidManifest.xml")
def act(m, n): return re.search(r"<activity(?:(?!/?>).)*?" + re.escape(f'"{n}"') + r".*?>", m, re.S).group(0)
check("Takka's page is ours alone", 'android:exported="false"' in act(am, ".TakkaActivity"))
check("Zadhm's page opens for our two apps only", 'android:permission="sa.urtv.home.READ_NOW_PLAYING"' in act(hm, ".ZadhmActivity"))

# ---- small
own = OURS + [p for m in (AM, HM) for d in ("drawable", "drawable-nodpi") for p in (m / "res" / d).glob("ad_*")]
size = sum(p.stat().st_size for p in own)
check("everything of the two ads, unpacked, is under 300 KB", size < 300_000, size)
check("no font came with them", not [p for m in (AM, HM) for p in m.rglob("*") if re.search(r"(?i)(lemonada|zain|tajawal).*\.(ttf|otf|woff2?)$", p.name)])
check("no word's path is longer than Android's compiler takes", all(len(d.encode()) < 32767 for p in own if p.suffix == ".xml" for d in re.findall(r'pathData="([^"]*)"', read(p))))

# ---- said where it should be
note = read(ROOT / "THIRD_PARTY_NOTICES.md"); doc = read(ROOT / "docs/ADS.md")
check("the fonts' licences", all(w in note for w in ("Lemonada Project Authors", "Zain Project Authors", "Boutros International", "SIL Open", "make_ad_words.py")))
check("the docs", all(w in doc for w in ("AdGate.TAKKA", "AdRule.ZADHM", "adPlace()")) and "no ads" not in read(ROOT / "docs/TILAWAH.md") and "ADS.md" in read(ROOT / "docs/README.md"))
print("All good." if not failed else f"{failed} failed")
raise SystemExit(1 if failed else 0)
