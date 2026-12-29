#!/usr/bin/env python3
"""4.4 the two ads (docs/ADS.md): who may see them (AdRule, run on a plain JVM), one switch each, the label «إعلان» on none (nobody pays for them), the first focus and the ways of the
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
    i = s.find(head)
    if i < 0: return ""
    j = s.index("{", i); n = 0
    for k in range(j, len(s)):
        n += (s[k] == "{") - (s[k] == "}")
        if n == 0: return s[i:k + 1]

OURS = [A / f"{n}.java" for n in ("AdKit", "AdGate", "TakkaLogo", "TakkaStrip", "TakkaActivity", "ZadhmLine")] + [H / f"{n}.java" for n in ("AdKit", "AdRule", "Ads", "ZadhmBanner", "ZadhmActivity")]
src = {p.parent.name + "/" + p.stem: code(p) for p in OURS}

# ---- who may see them
RUN = """package sa.urtv.home;
import java.util.*;
public class AdRuleRun {
  static ParentalPolicy.State s(boolean pin, boolean kids, String... locked) { return new ParentalPolicy.State(pin, kids, new HashSet<>(Arrays.asList(locked)), null); }
  static void p(String n, ParentalPolicy.State s) { System.out.println(n + "=" + (AdRule.games(s) ? 1 : 0) + (AdRule.zadhm(s, true) ? 1 : 0) + (AdRule.zadhm(s, false) ? 1 : 0) + (AdRule.line(s, true, false) ? 1 : 0) + (AdRule.line(s, true, true) ? 1 : 0)); }
  public static void main(String[] a) {
    p("nothing", ParentalPolicy.State.nothingSet()); p("pin", s(true, false)); p("kids", s(true, true));
    p("settings", s(true, false, ParentalPolicy.OWN_SETTINGS)); p("app", s(true, false, "sa.urtv.screensaver")); p("listen", s(true, false, ParentalPolicy.LISTEN));
    p("other", s(true, false, "com.google.android.youtube.tv")); p("nopin", s(false, false, ParentalPolicy.OWN_SETTINGS, ParentalPolicy.LISTEN));
  }
}"""
WANT = {"nothing": "11010", "pin": "11010", "kids": "00000", "settings": "01010", "app": "01010", "listen": "10000", "other": "11010", "nopin": "11010"}   # Takka, Zadhm, Zadhm in a build without «تلاوة», its line in the settings, the line with «UrTV النظيف» on
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as t:
        f = Path(t) / "AdRuleRun.java"; f.write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, str(f), str(H / "AdRule.java"), str(H / "ParentalPolicy.java")], capture_output=True, text=True)
        check("AdRule compiles with nothing of Android", c.returncode == 0, c.stderr[-600:])
        out = dict(l.split("=") for l in subprocess.run(["java", "-cp", t, "sa.urtv.home.AdRuleRun"], capture_output=True, text=True).stdout.split()) if not c.returncode else {}
        for k, v in WANT.items(): check(f"who may see them: {k}", out.get(k) == v, f"{out.get(k)} instead of {v}")
else: print("SKIP AdRule on a JVM: no javac")
ads, prov = src["home/Ads"], code(H / "tilawah/NowPlayingProvider.java")
check("a state that cannot be read shows no ad", ads.count("catch (RuntimeException e) { return false; }") == 3)
check("the provider's row", '"takka", "zadhm", "playing"' in prov and "Ads.games(getContext())" in prov and "Ads.line(getContext())" in prov and "Ads.zadhm(" not in prov and "MusicService.carryOurPlaying()" in prov)
gate = src["screensaver/AdGate"]
check("«الوضع البسيط» (4.3: «UrTV النظيف») takes the settings' line only", "CleanMode.on(c)" in body(ads, "public static boolean line") and "CleanMode" not in body(ads, "public static boolean zadhm") + body(ads, "public static boolean games"))
check("the home app is there but silent, or old: no ad", gate.count("return new Answer(false, false, true);") == 1 and gate.count("return silent(app, mine);") == 2 and "here(app) ? silent(app, mine) :" in gate and "putBoolean(FREE, false)" in body(gate, "private static synchronized Answer silent("))
check("the home app is asked on a thread of its own", gate.count("new Thread(") == 2 and "LOOKS.execute(() -> h.heard(" in gate and "read(" not in body(gate, "static Answer last"))

# ---- one switch each
check("Takka's switch", len(re.findall(r"static final boolean TAKKA = (?:true|false);", gate)) == 1 and "this.takka = TAKKA && takka" in gate)
check("Zadhm's switch", len(re.findall(r"static final boolean ZADHM = (?:true|false);", src["home/AdRule"])) == 1 and "return ZADHM &&" in src["home/AdRule"])
check("a page whose ad is off closes itself", "if (!a.takka) { finish(); return; }" in src["screensaver/TakkaActivity"] and "final boolean may = Ads.zadhm(app);" in src["home/ZadhmActivity"] and "if (!may) { finish(); return; }" in src["home/ZadhmActivity"])

# ---- «إعلان», the words, the languages
for n in ("screensaver/TakkaStrip", "screensaver/TakkaActivity", "screensaver/ZadhmLine", "home/ZadhmBanner", "home/ZadhmActivity"):   # the owner, 23 Dec 2026: nobody pays for them, so nothing is called an ad
    check(f"no label «إعلان», and TalkBack says whose it is: {n}", "إعلان" not in src[n] and "_tag" not in src[n] and re.search(r'S\.t\("(?:تكّة، ألعاب تفهمك|زادهم، مكتبة باسم من تحب)"\)', src[n]))
tags = [p for m in (AM, HM) for p in (m / "res/drawable").glob("ad_*_tag.xml")]
check("the label's pictures are gone", not tags, tags)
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
ask = body(games, "private void adAsk()")
check("R-1367: the games page opens on a game, the one played last; the banner comes later and never takes the focus: only the arrows lead to it, and then no card looks chosen", "sel = GameRegistry.firstFocus(shown(), GamePrefs.last(this));" in games and "head =" not in body(games, "protected void onResume")
      and "head =" not in ask and "private int sel, head = TILES;" in games and games.count("head = BANNER") == 0 and "if (banner == null && head == BANNER) head = TILES;" in body(games, "final void banner(")
      and "head == TILES ? shelf.scale(i) : 1" in games and "c.ring.setAlpha(head == TILES ? shelf.ring(i) : 0)" in games)
check("R-1367: back from a game the focus is on that game, also when a tile came or went meanwhile", "String keep = sel >= 0" in body(games, "private void draw()") and body(games, "private void draw()").index("String keep") < body(games, "private void draw()").index("row = shown()"))
check("the settings open on the line, only while no key was pressed and not when they were opened at one place", "if (!keyed && getIntent().getExtras() == null) adLine.post(() -> { if (!keyed && adLine != null) adLine.requestFocus(); });" in sett)
check("games: Takka's small banner is asked for at every return, comes only with a yes while the page is in front, and goes with a no",
      "adAsk();" in body(games, "protected void onResume") and "if (!a.takka) { if (ad != null) { ad.stop(); ad = null; banner(null, null); } return; }" in ask and "if (!front) return;\n            if (ad != null) { ad.start(); return; }" in ask and "front = false;" in body(games, "protected void onPause"))
check("games: the last of the title's buttons, so it moves nothing under the hand; down leaves it, a held OK opens nothing twice",
      games.count("BANNER}") == 2 and "if (dy > 0) { head = TILES; draw(); }" in body(games, "public boolean dispatchKeyEvent") and "else if (ok && e.getRepeatCount() == 0) press();" in games and "ad.focus(head == BANNER, L.ink)" in games)
check("settings: never pushed in under the hand", "if (!front || adLine != null || (!adRoomOn && keyed)) return;" in sett)
check("settings: down goes back, the other arrows stay", "KEYCODE_DPAD_DOWN) { if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) adDown(); return true; }" in sett)
check("settings: a list built again neither gives the line the focus nor takes it", "adLine.setFocusable(false)" in body(sett, "private void render()") and "if (adHas()) { pendingFocus = null; return; }" in sett)
way = body(sett, "private void adWay")
check("settings: the top buttons lead up to the line, never to themselves", "t.getNextFocusUpId() == View.NO_ID) t.setNextFocusUpId(R.id.ad_line)" in way and "t.getId()" not in way and "t.setNextFocusUpId(View.NO_ID)" in way)
line = src["screensaver/ZadhmLine"]
check("settings: «tvOS» has the line too, as a row of its own look, and its first row leads up to it", "adPlace" not in sett and "new ZadhmLine(this, th, v ->" in sett and "adWay();" in body(sett, "private void tvosHub") and "TV_H = TvosHub.ROW" in line and "tv.wide()" in line and "tv::focus" in line)
check("settings: gone when «الوضع البسيط» came on meanwhile", "postDelayed(() -> { if (front && adLine != null) adAsk(); }, 1500)" in body(sett, "protected void onResume()"))
check("«تلاوة»: no focus on the banner before the list has it", "setFocusable(false);" in src["home/ZadhmBanner"] and "list.post(adReady)" in til and 0 < til.find("focusList(target);") < til.find("list.post(adReady)"))
tk = body(til, "public boolean onKeyDown")
check("«تلاوة»: up from the tabs reaches it, down leaves it", "if (ad != null) ad.requestFocus(); return true;" in tk and "KEYCODE_DPAD_DOWN) { tabViews[tab].requestFocus(); return true; }" in tk)
check("«تلاوة»: gone when kids mode or a lock came meanwhile", "!sa.urtv.home.Ads.zadhm(this)" in body(til, "protected void onResume"))
for n in ("screensaver/TakkaActivity", "home/ZadhmActivity"):
    check(f"the X closes the page, Back is Android's own: {n}", "v -> finish()" in src[n] and "onBackPressed" not in src[n] and "KEYCODE_BACK" not in src[n])
check("the X has the focus from the start", "v.requestFocus();" in body(kit, "static View close"))

# ---- movement
play, begin = body(kit, "void play()"), body(kit, "private void start()")
check("a move needs its view on the screen and animations, before the question and after the answer", all("!view.isAttachedToWindow() || !moves(view.getContext())" in x for x in (play, begin)))
check("a move starts from a fresh answer only: silence starts it, anything else leaves it finished", "ofFloat" not in play and "if (plays) stop(); else if (waits) start();" in play and kit.count("start();") == 2 and "if (mine != turn) return;" in play and "turn++;" in body(kit, "private void over()"))
check("no answer in time: as if something plays", "view.postDelayed(late, WAIT_MS)" in play and "late = () -> { if (waits) stop(); }" in kit)
check("nothing about what plays is kept from before", not re.search(r"static (?:volatile )?boolean \w+\s*[=;,]", gate + ads) and "quiet.now" not in "".join(src.values()))
look = body(gate, "static AdKit.Quiet quiet")
check("the screensaver app listens before it asks, a change stops the move, and a home app it cannot hear means no movement", "h.heard(!watch(app, change) || read(app).plays)" in look and "onChange(boolean self) { h.heard(true); }" in look and "unregisterContentObserver(change)" in look and "return !here(app);" in body(gate, "private static boolean watch"))
service = code(H / "tilawah/MusicService.java")
check("the player says each change, to both apps", "sa.urtv.home.Ads.playbackChanged(this);" in body(service, "private void announce()") and '"|" + playing + "|" + buffering' in body(service, "private void announce()") and "h.heard(true);" in body(ads, "public static void playbackChanged") and "notifyChange(ROW, null)" in ads)
check("the change and the question use one address", '"content://sa.urtv.home.nowplaying/ads"' in ads and '"content://sa.urtv.home.nowplaying/ads"' in gate)
for n, s in (("Takka's page", src["screensaver/TakkaActivity"]), ("Zadhm's page", src["home/ZadhmActivity"])):
    back = body(s, "protected void onResume()")
    check(f"asked at every return, not once: {n}", "return;" not in back.split("finish()")[0].replace("isDestroyed()) return;", "") and "if (!played) AdGate" not in back and "finish(); return; }" in back)
for n, s, off in (("the settings' line", line, "void stop()"), ("«تلاوة»'s banner", src["home/ZadhmBanner"], "public void stop()"), ("Takka's page", src["screensaver/TakkaActivity"], "void onPause()"), ("Zadhm's page", src["home/ZadhmActivity"], "void onPause()")):
    check(f"a start that waits is taken back, and asks whether the screen is in front: {n}", "removeCallbacks(begin)" in body(s, off) and "front = false;" in body(s, off) and re.search(r"void begin\(\) \{ if \(front\) (?:come|move)\.play\(\); \}", s))
check("a late answer puts nothing in after onPause: settings", "if (!front || adLine != null" in sett and "front = false;" in body(sett, "void onPause()") and 0 < sett.find("front = true;") < sett.find("        adAsk();\n        lite"))
gate = src["screensaver/AdGate"]
check("an older answer that comes late is never kept over a newer one", "final int mine = ASKED.incrementAndGet();" in body(gate, "private static Answer read(") and gate.count("keep(app, mine,") == 2 and "if (mine < kept) return a;" in gate and "static synchronized Answer keep(" in gate)
check("only the newest question of a screen is answered: a slow one from before the lock never brings the ad back", "NEWEST.put(a, mine);" in body(gate, "static void ask(") and "if (NEWEST.get(a) == mine && !a.isFinishing()" in body(gate, "static void ask("))
check("a late start after onPause: «تلاوة»", "list.removeCallbacks(adReady);" in body(til, "void onPause()") and "if (front && ad != null) ad.ready();" in til)
check("animations off or «الوضع الخفيف»: none", "Motion.move(c) > 0" in kit and "ANIMATOR_DURATION_SCALE" in kit)
check("a stopped move stands finished, also when its view goes", "pose.at(end);" in body(kit, "void stop()") and "onViewDetachedFromWindow(View v) { stop(); }" in kit)
check("no layout and no endless animator", not any(re.search(r"requestLayout|INFINITE|setRepeat|Handler\(|Timer", s) for s in src.values()))
check("nothing is drawn again as it moves", not [n for n, s in src.items() if re.search(r"\b(?:post)?[iI]nvalidate(?:OnAnimation)?\(\)", s)])
conf = src["screensaver/TakkaActivity"]; conf = conf[conf.index("class Confetti"):]
check("the confetti: a few small views, only moved, turned and faded", 0 < int((re.search(r"MANY = (\d+)", conf) or re.search(r"i < (\d+)", conf)).group(1)) <= 16 and "onDraw" not in conf and ", 20, 20)" in conf and "setVisibility" not in conf and "setTranslationX" in conf)
strip = src["screensaver/TakkaStrip"]
check("the small banner of the games page: its size, the whole logo with its clock, its two lines", "W = 800, H = 128" in strip and "new TakkaLogo(c, LOGO * scale" in strip and 'words("ألعاب تفهمك"' in strip and 'words(S.t("اضغط لمزيد من التفاصيل")' in strip)
size, cx, cy, panel = (float(re.search(rf"\b{k} = ([\d.]+)", strip).group(1)) for k in ("LOGO", "CLOCK_X", "CLOCK_Y", "PANEL"))
check("none of the logo is cut: the clock's square at the left, the word's room at the right, the bells and the feet", cx - .5 * size >= 12 and cx + 2.476 * size <= panel - 12 and cy - .66 * size >= 8 and cy + .42 * size <= 128 - 8, (size, cx, cy, panel))
check("its corners: two ends beside each other, each round at its own, nothing dark under the light one", "put(new View(c), PANEL, 0, W - PANEL, H).setBackground(end(TakkaLogo.INK, !Dir.rtl()))" in strip and "setCornerRadii(" in strip and "setClipToOutline" not in strip)
check("it moves: the logo comes, then its clock again and again, each after a fresh question", "TakkaLogo.INTRO_MS, AdGate.quiet(c)" in strip and "TakkaLogo.AGAIN_MS, AdGate.quiet(c), ms -> { logo.again(ms); name(ms); }" in strip and "if (!come.running() && !again.running()) { if (came) again.play(); else { came = true; come.play(); } }" in strip and int(re.search(r"EVERY = (\d+)", strip).group(1)) >= 5000)
name = body(strip, "private void name(float ms)")
check("a game's box as the website draws it (paper, a thick dark line, a hard shadow, the site's letters), its next name as the bells ring", "new AdKit.Card(scale, TakkaLogo.PAPER, 16, 3, TakkaLogo.INK, 4, TakkaLogo.SAFFRON)" in strip and re.findall(r"R\.drawable\.ad_takka_g(\d+)\b", strip) == list("123456789") and len(re.findall(r"\{\d+\.\df, \d+\.\df\}", strip)) == 9 and "TakkaStrip.GAMES[i]" in src["screensaver/TakkaActivity"] and "TakkaLogo.AGAIN_MS) turning = false;" in name)
words = read(ROOT / ".github/tools/make_ad_words.py")
check("the games in the order Takka's owner gave", (at := [words.find(w) for w in ("تَكّة فيود", "السعر الصح", "كلمة اليوم", "السِيَاق", "خمّن الكَلِم", "مافيا", "مين الامبوستر", "خمّن الإيموجي", "خذ وخل")]) == sorted(at) and at[0] > 0, at)
check("the logo's clock stops on 12 exactly, as the bells ring", "minute.setRotation(-720 * back); hour.setRotation(-60 * back);" in src["screensaver/TakkaLogo"] and "back = 1f - AdKit.part(ms, 0, 1000, SPIN)" in src["screensaver/TakkaLogo"])
check("a ring that never started (the Quran plays, the page left) changes no name", "if (ms == 0f && !turning) { turning = true; was = at; at = (at + 1) % names.length; }" in name and "if (!turning) return;" in name and "if (ms >= TakkaLogo.AGAIN_MS && seen <= 1100) at = was;" in name)
chip = float(re.search(r"\bCHIP = (\d+)", strip).group(1)); wide = max(float(w) for w in re.findall(r"\{(\d+\.\d)f, \d+\.\df\}", strip)) * 25 / 38
check("the widest name stands inside the box", "NAME = 25f / 38" in strip and wide <= chip - 2 * 3 - 12, (wide, chip))
check("only in front, and no waiting round on a TV that wants no movement", "if (!front || !isAttachedToWindow()) return;" in strip and "if (AdKit.moves(getContext())) postDelayed(next, EVERY);" in strip and "removeCallbacks(next); come.stop(); again.stop();" in body(strip, "void stop()") and "stop();" in body(strip, "void onDetachedFromWindow()")
      and "if (ad != null) ad.stop();" in body(games, "protected void onPause") and ask.count("ad.start();") == 2 and ask.count("ad.stop();") == 1)
check("no confetti on a TV with little memory", "Prefs.ramTier(this) == Prefs.RAM_NORMAL ?" in src["screensaver/TakkaActivity"])
for n, s, stop in (("settings", sett, "adLine.stop()"), ("«تلاوة»", til, "ad.stop()"), ("Takka's page", src["screensaver/TakkaActivity"], "move.stop()"), ("Zadhm's page", src["home/ZadhmActivity"], "move.stop()")):
    check(f"onPause stops it: {n}", stop in body(s, "void onPause()"))
check("the Quran, the radio and the adhan are asked: home", all("Ads.QUIET" in src[n] for n in ("home/ZadhmBanner", "home/ZadhmActivity")) and "h.heard(MusicService.carryOurPlaying())" in ads)
check("the Quran, the radio and the adhan are asked: screensaver", all("quiet(" in src[n] for n in ("screensaver/TakkaActivity", "screensaver/ZadhmLine")))

# ---- the ads themselves ask nothing of the network (their sums: docs/COUNTS.md, tests/counts_test.py), no sound
BAD = r"java\.net|HttpURL|openConnection|WebView|ACTION_VIEW|Uri\.parse\(\"http|MediaPlayer|SoundPool|AudioTrack|ToneGenerator|playSoundEffect|Socket|sendBroadcast|Log\."
for n, s in src.items(): check(f"no network, no website, no sound: {n}", not re.search(BAD, s), re.findall(BAD, s))
check("an ad's button is silent", "setSoundEffectsEnabled(false)" in kit)
urls = {n: re.findall(r'"(https?://[^"]+)"', s) for n, s in src.items() if '"http' in s}
check("the two addresses, for the QR codes only", urls == {"screensaver/TakkaActivity": ["https://takkagames.com"], "home/ZadhmActivity": ["https://zadhm.com"]} 
      and 'code(Counts.link(this, "takka", URL));' in body(src["screensaver/TakkaActivity"], "void onResume()") and src["screensaver/TakkaActivity"].count("URL") == 2
      and "Ads.link(app, URL) : URL" in src["home/ZadhmActivity"] and "if (mine != asked || isFinishing() || isDestroyed()) return;\n                if (!may) { finish(); return; }\n                code(to);" in src["home/ZadhmActivity"] and "        code(URL);" in src["home/ZadhmActivity"] and src["home/ZadhmActivity"].count("URL") == 4, urls)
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
check("the docs", all(w in doc for w in ("AdGate.TAKKA", "AdRule.ZADHM", "TakkaStrip", "playbackChanged", "«UrTV النظيف»")) and "no ads" not in read(ROOT / "docs/TILAWAH.md") and "ADS.md" in read(ROOT / "docs/README.md"))
print("All good." if not failed else f"{failed} failed")
raise SystemExit(1 if failed else 0)
