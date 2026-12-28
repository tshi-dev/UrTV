#!/usr/bin/env python3
"""The family games' kit (docs/GAMES-KIT.md) and the games built on it: the pure-Java parts run on a plain JVM (tests/GamesKitTest.java: the registry, the
score table, the setup chips, the clock, the data checks, and each game's rules), then the pins that keep the Android side to what the doc says.
A game's session adds its engine to ENGINES, its checks to GamesKitTest (or its own test) and its pins at the end. Needs javac (exit 1 without, so CI notices)."""
import json, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
sys.path.insert(0, str(ROOT / "i18n"))
import tr
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(name): return (APP / name).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)

KIT = ["GameRegistry", "GameScore", "GameChips", "GameClock", "GameDataCheck", "SunPos", "GameNames"]   # no Android in these
ENGINES = ["KhanatData", "KhanatEngine", "KhanatLayout", "MissingWord", "games/domino/Tile", "games/domino/DominoGame", "games/domino/DominoBot", "games/domino/Snake", "games/domino/DominoTable"]                           # each game's rules and data: no Android either
if not shutil.which("javac"):
    print("SKIP games kit: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-d", tmp, *(str(APP / f"{n}.java") for n in KIT + ENGINES), str(APP / "MiniJson.java"), str(APP / "DigitsText.java"), str(ROOT / "tests/GamesKitTest.java")], capture_output=True, text=True)
    check("the kit's rules and every game's engine compile on a plain JVM (no Android in them)", c.returncode == 0, c.stderr[-800:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.GamesKitTest", str(ROOT / "assets/games/khanat.json"), str(ROOT / "assets/games/missing-word.json")], capture_output=True, text=True, timeout=120)
        ran = 0
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")):
                print(line); ran += 1
                if line.startswith("FAIL"): failed += 1
        check("the JVM test ran to the end", ran > 40 and (r.returncode == 0 or "FAIL" in r.stdout), r.stderr[-600:])
for n in KIT + ENGINES:
    check(f"{n}: no Android, no S, no Prefs (the phone mode will drive the same class)", not re.search(r"\bimport android\.|\bS\.t\(|\bS\.n\(|\bPrefs\b|Context\b", code(src(n + ".java"))))

# ---- the registry and the games list
reg = src("GameRegistry.java"); hub = src("QuizGamesActivity.java"); base = src("GameActivity.java"); manifest = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
games = re.findall(r'new Game\("([\w-]+)", "([^"]+)", "([^"]+)", "(\w+)", (true|false), (true|false)\)', reg)
table = tr.load()
check("the registry lists the games in this order, one line each (the new games are added at the end, «حزم المحتوى» last)", [g[0] for g in games][:8] == ["quiz", "khanat", "missing-word", "odd-one", "charades", "letter-hive", "word5", "domino"] and games[-1][0] == "packs" and len({g[0] for g in games}) == len(games), [g[0] for g in games])
words = [ar for _, ar in tr.java_literals(hub.split("WORDS = {")[1].split("};")[0])]
check("every name and line of the registry is marked for the English table in the games list (WORDS), in order, and has its English", words == [w for g in games for w in (g[1], g[2])] and all(w in table for w in words), [w for w in words if w not in table])
for gid, name, line, act, phones, ready in games:
    if ready == "true":
        check(f"{gid}: ready, so its activity {act} exists, is in the manifest, not exported, landscape", (APP / f"{act}.java").is_file() and re.search(r'android:name="\.%s"\s+android:exported="false"\s+android:screenOrientation="landscape"' % act, manifest) is not None)
        if phones == "false":
            check(f"{gid}: played with one remote: it extends GameActivity and opens no server and no socket", f"class {act} extends GameActivity" in src(f"{act}.java") and not re.search(r"ServerSocket|QuizServer|QuizRoom|java\.net\.", src(f"{act}.java")))
check("the list reads the registry: one row of cards that moves with the focus, «قريبًا» for a game that is not ready, the big scene says how many play and with what («ريموت», «جوالات», «ريموت أو جوالات»: GameRegistry.way), no sentence in the header",
      "GameRegistry.ALL" in hub and "static int first(int sel, int n)" in hub and 'if (!live) {' in hub and "GameRegistry.way(g.id)" in hub and "GameActivity.wayWord(way)" in hub and "GameRegistry.players(g.id)" in hub and 'text(S.t("بالجوالات")' not in hub and 'بدون جوالات' not in hub and "GameRegistry.firstFocus(shown(), GamePrefs.last(this))" in hub)
check("the list opens a ready game by its registry line, and a game whose screen is missing says «قريبًا» instead of stopping the app", 'setClassName(this, getClass().getPackage().getName() + "." + g.activity)' in hub and "catch (RuntimeException notThere)" in hub)
shown = code(hub + base + "".join(src(f"{g[3]}.java") for g in games if g[5] == "true" and g[4] == "false"))
check("no «·» or «•» separator in what the games show (the rounded cards are the drawing the owner approved, docs/GAMES-LOOK.md)", not re.search("[·•]", shown))

# ---- the base activity: what every game gets
look = src("GameLook.java"); data = src("GameData.java"); prefs = src("GamePrefs.java")
check("the screen stays on while a game is open (the window flag, again after every return)", base.count("FLAG_KEEP_SCREEN_ON") >= 2)
check("Back is the game's to answer with the pause card (متابعة، إنهاء الجولة، الرئيسية); the card stops the clocks; HOME in a round leaves the card up",
      'S.t("متابعة"), S.t("إنهاء الجولة"), S.t("الرئيسية")' in base and "onPauseChanged(true, System.currentTimeMillis());" in base and "if (inPlay() && !pauseCard && hand == 0) openPause();" in base)
check("the hand-over: pass screen, a 2 s count, the secret alone; Back hides it first; it hides by itself after 20 s and when the app leaves the front",
      "HAND_HIDE_MS = 20000, HAND_COUNT_MS = 2000" in base and 'S.t("عطوا %s الريموت", handName)' in base and 'S.t("الباقين: غطّوا عيونكم")' in base and "if (back) { hand = 1; redraw(); }" in base
      and "if (up - handAt >= HAND_HIDE_MS) { hand = 1; redraw(); }" in base and "if (hand > 1) { hand = 1; handCount = null; }" in base.split("protected void onPause()")[1][:300])
# R-791: the real step() and keyHand() of the base, with the TV's clock moved while the count of 2 s is on
def part(head): i = base.index(head); return base[i:base.index("\n    }\n", i) + 7]
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "android/os").mkdir(parents=True)
    (Path(tmp) / "android/os/SystemClock.java").write_text("package android.os; public class SystemClock { public static long up = 50_000; public static long elapsedRealtime() { return up; } }", encoding="utf-8")
    (Path(tmp) / "System.java").write_text("package hand; class System { static long wall = 1_790_000_000_000L; static long currentTimeMillis() { return wall; } }", encoding="utf-8")
    (Path(tmp) / "Hand.java").write_text("""package hand; import android.os.SystemClock;
class Hand { static final int HAND_HIDE_MS = 20000, HAND_COUNT_MS = 2000;
  static class Room { int version() { return 0; } } static class Phones { Room room = new Room(); } static class Text { void setText(String s) { } }
  Phones phones; int phoneSeen, hand = 1; boolean joining, pauseCard, howtoOpen, phoneLobby; String handSecret = "x"; Runnable handDone; long handAt; Text handCount = new Text();
  void anyPhone(long n) { } void onTick(long n) { } boolean joinChanged() { return false; } void redraw() { } void openPause() { } String num(int n) { return "" + n; }
""" + part("private void step() {") + part("private void keyHand(boolean back, boolean ok) {") + """
  void go(long ms, long clock) { for (long i = 0; i < ms; i += 100) { SystemClock.up += 100; System.wall += 100; step(); if (i == 500) System.wall += clock; } }
  static String day(long clock) { Hand h = new Hand(); h.keyHand(false, true); String s = "" + h.hand; h.go(1500, clock); s += h.hand; h.go(700, 0); s += h.hand; h.go(18000, clock); s += h.hand; h.go(3000, 0); return s + h.hand; }
  public static void main(String[] a) { java.lang.System.out.println(day(0) + " " + day(-3_600_000L) + " " + day(3_600_000L)); } }""", encoding="utf-8")
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, Path(tmp).rglob("*.java"))], capture_output=True, text=True)
    said = subprocess.run(["java", "-cp", tmp, "hand.Hand"], capture_output=True, text=True).stdout.strip() if c.returncode == 0 else c.stderr[-600:]
check("R-791: the hand-over's 2 seconds and the secret's 20 go by the time since the TV was started: a clock moved back or forward in the middle changes nothing", said == "22331 22331 22331", said)
check("low-RAM TVs and reduced motion: no animation; a mid TV keeps the small moves and drops the confetti (Prefs.ramTier, the animator scale)",
      "tier = Prefs.ramTier(this);" in base and "ANIMATOR_DURATION_SCALE" in base and "animate = tier != Prefs.RAM_LOW && anim > 0f;" in base and "confetti = animate && tier == Prefs.RAM_NORMAL;" in base)
check("language, direction and digits follow UrTV's settings (S, Dir, DigitsText); the arrows are turned for Arabic once, in the base", "latin = DigitsText.isLatin(prefs.digits()); en = S.en(); rtl = Dir.rtl();" in base and "if (rtl) dx = -dx;" in base and "root.setLayoutDirection(Dir.layout());" in base)
check("R-1204: every game's setup opens on its first row, OK on what is picked goes on to the start button (a round starts with OK twice), and a picked chip is remembered", "phoneRows(c); c.opens = true; return c; }" in base and "if (c.opens) { c.opens = false; c.top(); }" in base and "if (c.settled()) { c.next(); redraw(); return false; }" in base and "GamePrefs.saveChips(this, id(), c.save());" in base)
check("«إنهاء الجولة» while a hand-over is up drops it (cancelHandOver, also for a game to call); ten sides fit: ten colours, ten names, rank rows of 64 from the ninth",
      "END_ROUND) { gone = none = pauseCard = false; goneAt = 0; cancelHandOver(); onPauseChanged(false" in base and "toPhones) == null) { gone = none = pauseCard = false; goneAt = 0; cancelHandOver();" in base and "protected final void cancelHandOver() { hand = 0; handDone = null;" in base and "static final int MAX = 10;" in src("GameScore.java")
      and len(re.findall(r"0xFF[0-9A-F]{6}", look.split("SIDES = {")[1].split("}")[0])) == 10 and "tiny ? 72 : small ? 90 : 142" in base and 236 + 9 * 72 + 64 <= 960 and 236 + 7 * 90 + 80 <= 960)
check("the sounds are the existing tones (QuizSound), behind the one sound switch", "sounds.tone(sound, which)" in base and "AudioTrack" not in base)
check("one look: the paper by day and three night palettes, decided in one place (GamePrefs.nightNow); a game writes no colour of its own",
      "static final GameLook PAPER" in look and "NIGHTS = {" in look and look.count("new GameLook(true") == 4 and "static GameLook of(Context c)" in look and "return GamePrefs.chose(c) && GamePrefs.nightNow(c) ? NIGHTS[GamePrefs.palette(c)] : SLATE;" in look and "static final GameLook SLATE" in look and "if (GlassSource.light(c)) return PAPER;" in look
      and all(not re.search(r"0xFF[0-9A-Fa-f]{6}", code(src(f"{g[3]}.java"))) for g in games if g[5] == "true" and g[4] == "false"))
check("data: the kept copy must pass the published check, the starter its own; a download goes through Net with a size cap (urtv-data first, DataHost), is checked whole, written beside and renamed, the last good copy stays",
      "published.parse(Bounded.readAll(in, GameDataCheck.BYTES_MAX))" in data and "starter.parse(Bounded.readAll(in, GameDataCheck.BYTES_MAX))" in data and "DataHost.get(BASE + name + \".json\", 15000, 20000, Math.min(maxBytes, GameDataCheck.BYTES_MAX))" in data
      and "r.status != 200" in data and "if (published.parse(b) == null) return;" in data and "tmp.renameTo(f)" in data and "data-games/games/" in data and "org.json" not in data)
check("nothing about the people playing is stored but the team and player names they chose to write and the characters they chose beside them (R-927; this TV only, «أسماء جديدة» forgets both): chips, the last game, the sound switch, the night look and its palette, the simple look, the list's filter, item ids, and the best result of someone who played alone (a number, no name), and which games were already taught; 4.4: whether «وش نلعب؟» stands in the row and whether it was offered, and this evening's two answers with the games it has offered (a number, a yes or no, ids; PlayRule.Evening forgets them after six hours)", set(re.findall(r'put\w+\("([\w.]+)"', prefs)) == {"chips.", "last", "sound", "recent.", "night", "palette", "simple", "filter", "names.", "names.asked.", "faces.", "best.", "learnt.", "playbox", "playasked", "play"} and "FileOutputStream" not in base)
# the night look: contrast floors in every set, the switch and the sun
def _lum(h):
    r, g, b = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    f = lambda c: c / 12.92 if c <= .03928 else ((c + .055) / 1.055) ** 2.4
    return .2126 * f(r) + .7152 * f(g) + .0722 * f(b)
def _ratio(a, b):
    x, y = sorted((_lum(a), _lum(b)), reverse=True)
    return (x + .05) / (y + .05)
sets = re.findall(r"new GameLook\((true|false), " + ", ".join([r"0xFF(\w{6})"] * 10), look)
floors = []
for night, paper, ink, tile, deep, tick, saff, on_saff, on_deep, ok, pink in sets:
    floors += [_ratio(ink, paper) >= 7, _ratio(ink, tile) >= 7, _ratio(paper, ink) >= 7, _ratio(on_deep, deep) >= 4.5, _ratio(on_saff, saff) >= 4.5, _ratio(on_deep, ok) >= (3 if night == "false" else 4.5), _ratio(pink, paper) >= (3 if night == "true" else 2.5)]
    if night == "true": floors += [_ratio(saff, paper) >= 4.5, _ratio(ok, paper) >= 3, _ratio(on_deep, pink) >= 3]
sides_night = re.findall(r"0xFF(\w{6})", look.split("SIDES_NIGHT = {")[1].split("}")[0])
floors += [len(set(sides_night)) == 10] + [_ratio(c, p[1]) >= 5 for c in sides_night for p in sets if p[0] == "true"]
check("night mode: all five sets meet the contrast floors (words 7:1, words on the green block and on saffron 4.5:1, the right answer's words 4.5:1 at night, saffron and the right green 3:1 or more on the night ground) and the ten dimmed team colours are ten different ones, each at least 5:1 on every night ground",
      len(sets) == 5 and all(floors), (len(sets), floors))
sw = src("QuizGamesActivity.java"); pf = src("GamePrefs.java")
check("night mode: the switch is at the top of the games list (dark or light only, no automatic state; the three palettes), remembered per TV; the shared views read the same colours",
      "headerButtons()" in sw and "GamePrefs.setNight(this, dark ? GamePrefs.NIGHT_OFF : GamePrefs.NIGHT_ON)" in sw and "dark = GamePrefs.chose(this) && GamePrefs.nightNow(this)" in sw and "NIGHT_AUTO" not in pf and "NIGHT_AUTO" not in sw and "SunPos" not in pf and "تلقائي بعد المغرب" not in sw and "QuizActivity.applyLook(L)" in base and "extends GameActivity" in src("QuizActivity.java")
      and not re.search(r"0xFF(EFE8DA|16140F|FBF8F1|0E5A45)", code(src("QuizActivity.java")).split("static void applyLook")[1]) and "GameLook.SIDES[" not in "".join(code(src(g[3] + ".java")) for g in games if g[5] == "true" and g[3] != "QuizActivity"))
lim = json.loads(json.dumps({"khanat": 200_000, "missing-word": 300_000}))
check("the app's limits are docs/GAMES-DATA.md's: khanat 200 KB, 200 to 4,000 samples of 24; missing-word 300 KB, 100 to 5,000 items, 90 characters",
      "BYTES_MAX = 200_000, SAMPLES_MAX = 4000, SAMPLE_LEN = 24, PUBLISHED_MIN = 200" in src("KhanatData.java") and "BYTES_MAX = 300_000, ITEMS_MAX = 5000, PUBLISHED_MIN = 100" in src("MissingWord.java") and "TEXT_LEN = 90" in src("MissingWord.java"))
doc = (ROOT / "docs/GAMES-KIT.md").read_text(encoding="utf-8") if (ROOT / "docs/GAMES-KIT.md").exists() else ""
check("docs/GAMES-KIT.md says how to add a game and names every kit class", all(n in doc for n in KIT + ["GameActivity", "GameLook", "GameData", "GamePrefs", "How to add a game"]))
run = (ROOT / "tests/run.sh").read_text(encoding="utf-8")
check("tests/run.sh runs the quiz's and the games' tests", all(f"tests/{n}" in run for n in ("quiz_test.py", "quiz_phone.test.mjs", "quiz_e2e.test.mjs", "games_kit_test.py", "games_data_test.py")))
# ---- step 58: nothing a game draws is cut by its own box or by the time bar
ga, qg, ch, kh, w5, lh, od = (code(src(n)) for n in ("GameActivity.java", "QuizGamesActivity.java", "CharadesActivity.java", "KhanatActivity.java", "Word5Activity.java", "LetterHiveActivity.java", "OddOneActivity.java"))
check("khanat: «أفراد» offers 2 to 10 players (GameScore.MAX) beside 2 to 4 teams; the two tile layouts come from KhanatLayout, not from the screen; the players are numbered and no name is asked of anyone",
      "COUNTS = {2, 3, 4, 5, 6, 7, 8, 9, 10}" in kh and "MAX = 10" in code(src("GameScore.java")) and 'add("mode"' in kh and 'add("count"' in kh and "KhanatLayout.tile(" in kh and "KhanatLayout.who(" in kh
      and "playerNames(" in kh and "KhanatLayout.moveMark(" in kh and "KhanatLayout.moveWho(" in kh)
check("letter hive: after «اكشف الجواب» the host says who answered (the first team, the second, or «ما أحد»), and the setting «من يختار الحرف» defaults to the team that answered right",
      "judge(who)" in lh and 'S.t("ما أحد")' in lh and 'add("next"' in lh and "s.alternate = chips.picked(\"next\") == 1" in lh and "S.t(\"صح\")" not in lh)
check("the kit fits the question block's words to their box (fitSize: the size comes down until no line is taller than the box; a TextView clips what is taller, which cut the dots of a big letter and the line above the time bar)",
      "protected final float fitSize(" in ga and "fitSize(words, sizeFor(s, 104, 88, 72, 40, 70)" in ga and "fitSize(game.letter, 230, 300, 300, 1)" in kh and 'word(S.t("الكلمة لك وحدك"), game.word.text(en)' in ch and "root.addView(card(words, 190, fill, w, 350, 2)" in ch and "fitSize(words, size, w - 90, hgt - 50, lines)" in ga)
check("the games list fits every word by lowering the size before cutting (the big title, its line, the way, the card's name), the name's box is taller than its line so the dots of a last «ي» stay; the English names are short",
      "fit(display, title, 124, w - 10, 170, 1, 1f)" in qg and "fit(medium, about, 38, full ? 750 : w, 56, 1, 1f)" in qg and "fit(medium, how, 34, w - 256, 60, 1, 1f)" in qg and "fit(display, title, 44, w - 28, 72, 1, 1f)" in qg and "px(full ? 112 : 84), Gravity.BOTTOM" in qg)
tsv = {l.split("\t")[0]: l.split("\t")[1] for l in (ROOT / "i18n/en/saver.tsv").read_text(encoding="utf-8").splitlines() if "\t" in l}
check("every game's English name is at most 14 characters and its English line at most 60 (a tile is 344 design pixels wide inside)",
      all(len(tsv.get(g[1], g[1])) <= 14 and len(tsv.get(g[2], g[2])) <= 60 for g in re.findall(r'new Game\("([a-z0-9-]+)", "([^"]+)", "([^"]+)"', src("GameRegistry.java"))), [(g[1], tsv.get(g[1])) for g in re.findall(r'new Game\("([a-z0-9-]+)", "([^"]+)", "([^"]+)"', src("GameRegistry.java")) if len(tsv.get(g[1], g[1])) > 14])
check("«إنهاء الجولة» ends the GAME in every game (the result screen), «خمّن الكلمة» shows the word first; a double OK on «أخفِ الكلمة» cannot count a word",
      "game.finish(); next();" in od and "onEndRound() { ended(); }" in w5 and "screen = Screen.END; sel = 0; more = null;" in w5 and "guardUntil = clock.now() + GUARD_MS;   // the second press" in (APP / "games/charades/CharadesGame.java").read_text(encoding="utf-8"))
check("a key press redraws only what it changes: «خمّن الكلمة» repaints the keys and the typed row, «خلية الحروف» only the honeycomb (the whole screen was rebuilt per key: 46 % and 19 % janky frames)",
      "drawKey(was); drawKey(keys.key());" in w5 and "private void typedChanged()" in w5 and "hexBoard.invalidate(); return;" in lh)

check("«خمّن الكلمة»: ة ى ء are spellings of ه ي ا, one letter for the rules: their keys take the colour of their letter, and the tile shows what was typed", "game.key(letterOf(k));" in w5 and "game.typingShown()" in w5 and "game.guessShown(r)" in w5)

# ---- names written by the people playing (4.3.3)
_ga = (APP / "GameActivity.java").read_text(encoding="utf-8")
check("the base: team and player names come from what the people wrote (else the suggestions), the ready screen has a «الأسماء» button, the list has a reset, the keyboard is the TV's own",
      'GameNames.resolve(GamePrefs.names(this, "teams")' in _ga and 'GameNames.resolve(GamePrefs.names(this, "players")' in _ga and 'S.t("الأسماء")' in _ga and 'S.t("أسماء جديدة")' in _ga and "GameNames.Pad" in _ga)
for _g, _k in (("Khanat", "players\" : \"teams"), ("MissingWord", "teams"), ("Charades", "teams"), ("OddOne", "players"), ("DominoActivity", "teams"), ("LetterHive", "teams")):
    _f = _g if _g.endswith("Activity") else _g + "Activity"
    _t = (APP / f"{_f}.java").read_text(encoding="utf-8")
    check(f"{_f}: names the kind of names it has and how many", "namesKind()" in _t and "namesCount()" in _t and _k.split('"')[0] in _t)
check("no game builds its own default names any more: the only «لاعب %s» is the base's", sum((APP / f"{g}.java").read_text(encoding="utf-8").count('S.t("لاعب %s"') for g in ("KhanatActivity", "OddOneActivity", "MissingWordActivity", "CharadesActivity", "DominoActivity", "LetterHiveActivity")) == 0)

check("the night colours start on the third palette (dim beige); a stored choice and an out-of-range value are handled in one place",
      "PALETTE_DEFAULT = 2" in prefs and 'getInt("palette", PALETTE_DEFAULT)' in prefs and "? PALETTE_DEFAULT : v" in prefs)
# ---- the owner's notes on the games list (build 413)
gi = src("GameIcons.java")
check("the night's two header buttons are pictures only (a moon, a palette; the phone filter is gone: the way is chosen on the game's own page), the state is the picture (filled = on, dots = the palette), TalkBack gets the words; no word is drawn on them",
      "GameIcons.MOON" in qg and "GameIcons.PALETTE" in qg and "GameIcons.PHONE" not in qg and "setContentDescription(label[h == MOON ? 0 : 1])" in qg and 'text(label[' not in qg and "static final int PHONE = 0, PALETTE = 1, MOON = 2" in gi and "Path.Op.DIFFERENCE" in gi
      and not re.search(r"0x[0-9A-Fa-f]{8}|Color\.parseColor", gi))
check("the header has no explaining line (the title, the switch of the simple look, the night's buttons, the banner's place), and the page title's box is taller than its line so the tail of «ع» is not cut",
      "TextView mode" not in qg and 'text(S.t("الألعاب"), 96, L.ink, true)' in qg and "page.addView(name, at(440, 140, 96, 36))" in qg and "page.addView(sw, at(408, 96, 432, 62))" in qg)
hx = re.search(r"at\(\d+, 96, (\d+), 62\).*?float x = (\d+) \+ (\d+) \+ (\d+);.*?at\((\d+), \5, x, 72\)\); x \+= (\d+);", qg, re.S)
last = sum(map(int, hx.groups()[1:4])) + int(hx.group(6)) + int(hx.group(5)) if hx else 9999   # the end edge of the second button (the palette, shown at night)
slot = 1920 - 96 - 800 - 12   # where the banner's view begins: SLOT_X, SLOT_W, TakkaStrip.PAD
check("the banner beside the title touches no button: with the night on, the palette ends before the banner's ring", hx and "SLOT_W = 800, SLOT_H = 128, SLOT_X = 96" in qg and "PAD = 12" in src("TakkaStrip.java") and last + 8 <= slot, (last, slot))
check("a late answer about the games finds the one in focus by the row that was drawn, and the keys go by that row too; OK held down opens a game once",
      "gs = row = shown();" in qg and "row.get(sel).id : null" in qg and "row.get(sel);" in qg and qg.count("shown()") == 3 and "dy > 0 || e.getRepeatCount() > 0) return true;" in qg)
check("the list has no phones filter (the games' own first row «كيف تلعبون؟» chooses): no filter, no phones extra; every game that has a phone mode is still in PHONE_GAMES, only the packs page is not",
      "filter" not in qg and 'putExtra("phones"' not in qg and "FILTER_WORDS" not in qg
      and {"quiz", "khanat", "missing-word", "letter-hive", "word5", "odd-one", "charades", "domino"} <= set(re.findall(r'"([a-z0-9-]+)"', re.search(r"PHONE_GAMES = \{([^}]*)\}", src("GameRegistry.java")).group(1)))
      and "packs" not in re.search(r"PHONE_GAMES = \{([^}]*)\}", src("GameRegistry.java")).group(1))
check("a game's setup page never hides a row behind the start button: the rows that fit are shown (the list scrolls with the focus, with arrows when more are above or below)",
      "int fit = Math.max(1, (int) ((840 - y) / step + 0.02f))" in base and "c.scroll = ws" in base and 'centered("▲"' in base and 'centered("▼"' in base and "int scroll;" in src("GameChips.java"))
check("«ابدأ» always starts the game: the names are an optional «الأسماء» button (kept per TV), never asked first",
      "GamePrefs.namesAsked(this, namesKind())" not in code(base) and "if (c.btn == 1) { openNames(); return false; }" in base and "GamePrefs.setNamesAsked(this, nameKind)" in base and 'names.asked."' in prefs)
sys.exit(1 if failed else 0)
