#!/usr/bin/env python3
"""«طريقة اللعب» (docs/GAMES-KIT.md): the small «!» on a game's start screen and the panel behind it. The rules of the texts and of the «!» focus run on a plain JVM (tests/HowToTest.java);
the pins keep the Android side and the three places a text lives (the registry's HOWTO table, saver.tsv, Words.java) and docs/mockups/howto/TEXTS.md the same."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
sys.path.insert(0, str(ROOT / "i18n")); import tr
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
if not shutil.which("javac"): print("SKIP: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, *(str(APP / f"{n}.java") for n in ("GameHowTo", "EngineHowTo", "HowToScript", "PhoneHowTo", "QuizRoom", "FirstPress", "PhoneRoom", "DigitsText", "GamePeople", "GameDef", "GameRegistry", "GameChips", "MiniJson")), str(ROOT / "tests/HowToTest.java")], capture_output=True, text=True)
    check("the how-to texts and the «!» focus compile on a plain JVM (no Android)", c.returncode == 0, c.stderr[-600:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.HowToTest"], capture_output=True, text=True, timeout=120)
        for l in r.stdout.splitlines():
            if l.startswith(("PASS", "FAIL")): print(l); failed += l.startswith("FAIL")
        check("the JVM test ran to the end", r.returncode == 0 and "DONE" in r.stdout, r.stdout[-300:] + r.stderr[-300:])
for n in ("GameHowTo", "EngineHowTo", "HowToScript", "PhoneHowTo"): check(f"{n}: no Android, no S, no Prefs", not re.search(r"\bimport android\.|\bS\.t\(|\bS\.n\(|\bPrefs\b|Context\b", code(src(n + ".java"))))
# ---- the three places a text lives, and the review file
reg, words, table = src("GameRegistry.java"), src("Words.java"), tr.load()
rows = re.findall(r"\n        \{((?:\"[^\"]*\"(?:, )?)+)\},", reg.split("HOWTO = {")[1].split("    };")[0])
texts = [[x for x in re.findall(r'"([^"]*)"', r)] for r in rows]
flat = [x for r in texts for x in r[1:] if x]
marked = {ar for _, ar in tr.java_literals(words, "Words.java")}
heads = ["طريقة اللعب", "هدف اللعبة", "كيف تلعب", "بالجوالات", "النقاط", "النهاية", "تصفّح", "إغلاق"]
check("every text of the table and every heading has its English in i18n/en/saver.tsv (no Arabic letter in it) and is marked once in Words.java",
      all(x in table and x in marked and not re.search("[؀-ۿ]", table[x]) for x in flat + heads), [x for x in flat + heads if x not in table or x not in marked or re.search("[؀-ۿ]", table.get(x, ""))][:3])
review = (ROOT / "docs/mockups/howto/TEXTS.md").read_text(encoding="utf-8")
secs = re.split(r"\n## ", review)[1:]
def ar_of(line): return line.rsplit(" / ", 1)[0].strip()
same = len(secs) == len(texts) == 21
for sec, row in zip(secs, texts):
    got = []
    for l in sec.split("\n")[1:]:
        m = re.match(r"\*\*([^*]+)\*\*\s*(.*)", l)
        if m and m.group(2): got.append((m.group(1), ar_of(m.group(2))))
        elif m: pass
        elif l.strip(): got.append(("step", ar_of(re.sub(r"^\d+\.\s*", "", l))))
    byname = {}
    for k, v in got: byname.setdefault(k, []).append(v)
    want = [byname["الهدف"][0], (byname.get("بالجوالات") or [""])[0], byname["النقاط"][0], byname["النهاية"][0]] + byname["step"]
    if row[1:] != want: same = False; print("   differs:", row[0])
check("the registry's table says exactly what docs/mockups/howto/TEXTS.md (the reviewed texts) says, game by game", same)
# ---- no game without its «!»: a row of the table, or words of its own (R-1257)
extra = sorted(set(re.findall(r'"([^"]*[؀-ۿ][^"]*)"', code(src("EngineHowTo.java")))) | set(re.findall(r'S\.n\("([^"]*)"\)', src("GuessActivity.java").split("HOW = {")[1].split("};")[0])))
check("the words of the engine's games and of the one held back have their English too, and the engine's are marked once in Words.java", len(extra) == 30 and all(x in table and not re.search("[؀-ۿ]", table[x]) for x in extra) and all(x in marked for x in re.findall(r'"([^"]*[؀-ۿ][^"]*)"', code(src("EngineHowTo.java")))), [x for x in extra if x not in table][:3])
ids = {p.stem: re.search(r'protected String id\(\) \{ (?:return "([^"]+)"|String g)', p.read_text(encoding="utf-8")) for p in APP.glob("*Activity.java")}
bare = [n for n, m in ids.items() if m and m.group(1) not in [r[0] for r in texts] + ["packs"] and "howtoContent()" not in src(n + ".java")]
check("every screen that is a game has its words: the registry's row or its own howtoContent()", sum(1 for m in ids.values() if m) >= 23 and not bare, bare)
listed = re.findall(r'new Game\("([^"]+)"', reg)
check("every game of the list has its row", [g for g in listed if g != "packs" and g not in [r[0] for r in texts]] == [])
# ---- the Android side
base, view, quiz, chips = src("GameActivity.java"), src("GameHowToView.java"), src("QuizActivity.java"), src("GameChips.java")
check("GameActivity: the «!» is a small 48 x 48 mark at the end corner (a white ring with the focus), the small line makes room (80), up from the first row reaches it, OK opens the panel",
      "atEnd(48, 48, 96, 116)" in base and "atEnd(80, 80, 80, 100)" in base and "titleInset = c.hasHelp ? 80 : 0;" in base and "if (c.help) { openHowTo(); return false; }" in base and "if (dy < 0 && step(row, -1) == row && hasHelp) { help = true; return true; }" in chips
      and "here = !c.help && c.row == r" in base and "focus = here && c.col == i" in base and "c.onButton() && c.btn == 0 && !c.help" in base)
check("GameActivity: Menu opens the panel (and closes it), a round is paused first (the clocks stop), a secret on the screen or the names keep it closed; Back closes it, ▲ ▼ scroll, no other key reaches the game; no tick runs while it is open",
      "k == KeyEvent.KEYCODE_MENU" in base and "if (inPlay() && !pauseCard) openPause(); openHowTo();" in base and "namesMode == 0 && hand == 0" in base and "if (back) closeHowTo(); else if (dy != 0 && howtoView != null) howtoView.scroll(dy); return true;" in base
      and "if (pauseCard || howtoOpen) return;" in base and "if (howtoOpen) { showHowTo(); return; }" in base)
check("GameActivity: a game can give its own content (howtoContent(), for a game whose rules are in its data file: GameHowTo.fromJson), the registry's row is the default",
      "protected GameHowTo.Content howtoContent() { return GameHowTo.of(GameRegistry.howto(id())); }" in base)
check("«الأسرع»: the «!» in the setup (up from the first row, OK opens, Menu opens), Back or Menu closes it, ▲ ▼ scroll, the row of the room's screens never gets it (they refresh by themselves)",
      "extends GameActivity" in quiz and "keySetup(chips, back, ok, dx, dy)" in quiz and "openHowTo" not in quiz and 'return "quiz";' in quiz)   # the kit's own «!», checked above for every game
check("the panel: the title band, the goal and the steps at the start edge, the phones, the points and the end in boxes at the other, a ScrollView with ▲ ▼ cues; body text 36 design px, 42 on a 720p screen (28 real), and up to 1.3 more with the system font; the games' colours only; no «·»",
      "new ScrollView(c)" in view and "width <= 1400 ? 42f / 36f : 1f" in view and "Math.min(1.3f, fs)" in view and "canScrollVertically(1)" in view and "canScrollVertically(-1)" in view and 'S.tv(ar)' in view and "DigitsText.convert(v, latin)" in view
      and not re.search(r"0x[0-9A-Fa-f]{8}|Color\.parseColor", code(view)) and not re.search("[·•]", code(view)) and "setCornerRadius" not in view)
# ---- the moving part (R-1258, R-1259)
hive, scn, phone, server, js = src("LetterHiveActivity.java"), src("HowToScene.java"), src("PhonePlay.java"), src("QuizServer.java"), (ROOT / "assets/quiz/howto.js").read_text(encoding="utf-8")
lines = re.findall(r'"([^"]*[؀-ۿ][^"]*)"', code(src("HowToScript.java"))) + re.findall(r'"([^"]*[؀-ۿ][^"]*)"', re.split("PANEL = ", code(src("PhoneHowTo.java")))[1])
check("moving: the TV's lines, and what the phone shows, have their English and are marked in Words.java", len(lines) >= 30 and all(x in table and x in marked for x in lines), [x for x in lines if x not in table or x not in marked])
check("moving: ◀ ▶ go through the steps, OK plays, ▼ is «كل القواعد» and up or Back from there comes back; nothing of it opens by itself (only the «!», the button and Menu)",
      "else if (ok) playFromHowTo(); else if (dx != 0) moving.go(dx); else if (dy > 0) { rules = true; redraw(); } return true;" in base and "if (howtoOpen && rules && (back || dy < 0" in base and base.count("openHowTo()") == 5, base.count("openHowTo()"))
check("moving: what is drawn for show counts nothing and keeps nothing: the game's own fields are put back whatever happens, the home's answers and the confetti are off, no sound and no preference is touched by a pose",
      "try { howtoPose(s, v); } finally { root = r;" in base and "posing = homeDone = true; pauseCard = confetti = false; phones = null;" in base
      and all(not re.search(r"\bplay\(|effect\(|GamePrefs|QuizBank|homeAnswer", p) and "finally {" in p for p in (quiz.split("private static final int[][] SHOW_PHONES")[1].split("private void drawIntro")[0], hive.split("private static final int[][] SHOW =")[1].split("// ---- the cells")[0])))
check("moving: no video, no sound and no picture file: the scene is drawn", not re.search(r"MediaPlayer|VideoView|SoundPool|BitmapFactory|getAssets", scn) and not list((ROOT / "assets").rglob("*howto*.mp4")))
check("the pause card has the «!» too: up from its first line, OK opens it, and Menu as before", "pauseSel = Math.max(pauseHelp() ? -1 : 0," in base and "if (pauseSel < 0) { openHowTo(); return; }" in base and "if (pauseHelp()) helpMark(pauseSel < 0);" in base)
check("setup: «شوفوا كيف تنلعب» only for a game that has the moving part, until it was seen or a round was started", "c.see = !GamePrefs.learnt(this, id()) && howtoScript() != null;" in base and "if (c.onButton() && c.btn == 0 && (c.get(\"phones\") == null || remoteOn(c) || QuizActivity.lanAddress() != null)) GamePrefs.setLearnt(this, id());" in base and "if (script != null) GamePrefs.setLearnt(this, id());" in base)
check("R-1339: «العب» under the moving part never takes the pause away while the phones come into the paused round", "else if (p && !none && !joining) closePause();" in base)
check("R-1339: «الأسرع»: on the setup page the moving part shows the way that is chosen there, not the round before", "(screen == Screen.SETUP ? remoteOn(chips) : turns != null || room == null && remoteOn(chips))" in quiz)
check("R-1339: a game of the engine with every kind of question keeps all its steps", "OWN_MAX = 14" in src("GameHowTo.java") and "steps.size() < OWN_MAX" in src("GameHowTo.java"))
check("the button that was used once and went keeps no focus: «ابدأ» has it again, so OK never opens the panel from nowhere", "if (!c.see && c.btn == 2) c.btn = 0;" in base and base.index("c.see = !GamePrefs.learnt") < base.index("        phoneRows(c);"))
check("phone: the file is asked for only when the «!» is pressed, the TV's server alone puts the mark in (the page files of urtv.tv have none)", 'path.equals("/howto.js")' in server and 'PATH = "/howto.js"' in src("PhoneHowTo.java") and "PhoneHowTo.mark(" in phone and "PhoneHowTo.mark(" in quiz
      and not any("howto" in (ROOT / "assets/quiz" / n).read_text(encoding="utf-8") for n in ("play.html", "game.html")) and len(js.encode()) < 16384 and js.count("/*UR-HOWTO*/null") == 1)
check("phone: no word of its own in the file (they come from the TV)", not re.search("[؀-ۿ]{2,}", re.sub(r"/\*.*?\*/|//[^\n]*", "", js, flags=re.S)), re.findall("[؀-ۿ]{2,}", re.sub(r"/\*.*?\*/|//[^\n]*", "", js, flags=re.S))[:3])
check("the docs say it", "طريقة اللعب" in (ROOT / "docs/GAMES-KIT.md").read_text(encoding="utf-8") and "howtoContent" in (ROOT / "docs/GAMES-KIT.md").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
