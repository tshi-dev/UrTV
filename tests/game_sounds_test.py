#!/usr/bin/env python3
"""The games' sound effects (docs/SOUNDS.md): every file has its page, its author and its free licence written down, the files are small one-channel oggs, and they stay
silent while the Quran, the radio or an adhan plays, with the sound switch off, behind another screen, and always in the Quran games."""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
files = sorted((ROOT / "assets/sounds").iterdir()); doc = (ROOT / "docs/SOUNDS.md").read_text(encoding="utf-8"); gs, base, make = src("GameSounds.java"), src("GameActivity.java"), (ROOT / "games/sounds/make_sounds.py").read_text(encoding="utf-8")
names = {f.stem for f in files}
check("assets/sounds holds oggs only, together under 250 KB", all(f.suffix == ".ogg" for f in files) and sum(f.stat().st_size for f in files) < 250_000, sum(f.stat().st_size for f in files))
bad = []
for f in files:
    b = f.read_bytes(); i = b.find(b"\x01vorbis")
    if b[:4] != b"OggS" or i < 0 or b[i + 11] != 1 or int.from_bytes(b[i + 12:i + 16], "little") != 32000: bad.append(f.name); continue
    last = b.rfind(b"OggS"); sec = int.from_bytes(b[last + 6:last + 14], "little") / 32000
    if not .1 < sec <= 3.2: bad.append((f.name, sec))
check("each is one channel at 32 kHz and at most 3.2 seconds: effects, not music", not bad, bad)
table = [l for l in doc.split("## What was done")[0].splitlines() if l.startswith("| `")]
known = {n for l in table for n in re.findall(r"`([a-z0-9]+)`", l.split("|")[1])}
check("docs/SOUNDS.md has every file with the page it came from, and names no file that is not there", known == names and all(re.search(r"https://(freesound\.org/s/\d+/|opengameart\.org/|kenney\.nl/)", l) for l in table) and "CC0 1.0" in doc and "23 December 2026" in doc, known ^ names)
check("the script that cuts them makes the same names", set(re.findall(r'^    "([a-z0-9]+)":', make, re.M)) == names)
java = dict(re.findall(r'(\w+) = "(\w+)"', gs.split("static final String TILE")[1].split(";")[0].join(['static final String TILE', ''])))
want = {v for v in java.values() if v != "tile"} | {"tile1", "tile2", "tile3"}
check("the app plays these files and no other", want == names and "TILES = 3" in gs, want ^ names)
check("usage GAME, no focus taken from anyone, freed when the game closes, stopped behind another screen", "USAGE_GAME" in gs and "requestAudioFocus" not in gs and "pool.release()" in gs and "if (sounds != null) sounds.close();" in base.split("void onDestroy()")[1].split("\n")[0] and "if (sounds != null) sounds.rest();" in base.split("void onPause()")[1].split("}")[0])
check("the sound switch rules them", "sounds.play(sound, name, volume)" in base and "sounds.after(after, sound, name, volume)" in base and "if (!on || !front || pool == null) return;" in gs)
check("silent until the TV says that neither the Quran, the radio nor an adhan plays (the ads' own question), asked at each return to the game, and hushed when one begins",
      "AdGate.quiet(c)" in gs and "private boolean clear, front;" in gs and "clear = !plays && front; if (plays) hush();" in gs and "void wake() { front = true; ask(); }" in gs and "if (!clear) {" in gs and "if (!may()) return;" in gs and "sounds.wake();" in base.split("void onResume()")[1].split("}")[0])
check("the four tones too (the clock's tick, a right answer, the end), in every game, also one without an effect of its own: only GameSounds plays them, never while it is not known what else plays, and the one that sounds is cut",
      "void tone(boolean on, int which) { if (!on || !front || !may()) return;" in gs and "tones.add(t);" in gs and "return false; } return true; }" in gs.split("private boolean may()")[1].split("\n")[0] and "while (!tones.isEmpty()) tones.poll().release();" in gs.split("private void hush()")[1].split("\n")[0]
      and "        sounds = new GameSounds(this, effects());" in base and "effects().length > 0" not in base and "protected final void play(int which) { if (which == QuizSound.FANFARE) SupportActivity.gameEnded(this); if (sounds != null) sounds.tone(sound, which); }" in base
      and [f.name for f in APP.rglob("*.java") if "QuizSound.play(" in f.read_text(encoding="utf-8")] == ["GameSounds.java"] and gs.index("quiet = AdGate.quiet(c);") < gs.index("if (names.length == 0) return;"))
OLDER = ("KhanatActivity.java", "MissingWordActivity.java", "CharadesActivity.java", "LetterHiveActivity.java", "Word5Activity.java")
users = {f.name for f in APP.glob("*Activity.java") if "effects()" in f.read_text(encoding="utf-8")} - {"GameActivity.java"}
QURAN = ("QuranVerseActivity.java", "QuranReciterActivity.java")
check("who uses them: dominoes, «واحد مو معنا», «الذيب بيننا», «الأسرع», «من قالها؟», the party games, the question games (one place each), the penalty kicks and the five older games (R-928); no other game names an effect",
      users == {"DominoActivity.java", "OddOneActivity.java", "NightActivity.java", "QuizActivity.java", "PartyActivity.java", "AskActivity.java", "WhoSaidActivity.java", "PenaltyActivity.java"} | set(OLDER), users)
named = {n: set(re.findall(r"GameSounds\.([A-Z]+)", src(n).split("effects() { return")[1].split(";")[0])) if "effects() { return" in src(n) else set() for n in OLDER}
used = {n: set(re.findall(r"effect\(GameSounds\.([A-Z]+)", src(n))) for n in OLDER}
check("R-928: the five older games have a real sound for a clear event, not only tones: a card is put down for what is new, a knock for a phone; each names what it uses and uses what it names",
      all(named[n] == used[n] and "FLIP" in used[n] for n in OLDER) and all("TAP" in used[n] for n in OLDER if n != "Word5Activity.java"), (named, used))
ask = src("AskActivity.java")
check("the Quran games never: they name no effect, and the question games' own list is empty for a quiet game, which the verse game is (no tone either)",
      not any("effect(" in src(n) or "GameSounds" in src(n) for n in QURAN) and "effects() { return quiet() ? new String[0] :" in ask and "protected boolean quiet() { return true; }" in src("QuranVerseActivity.java") and "else sound = false;" in ask and "extends PartyActivity" not in src("QuranReciterActivity.java"))
mine = {n: src(n) for n in ("AskActivity.java", "GameTurns.java", "QuizActivity.java", "AuthorActivity.java", "LiarActivity.java", "DrawActivity.java", "LinkActivity.java", "GuessActivity.java", "EngineGameActivity.java", "ForeheadActivity.java", "WhoSaidActivity.java")}
check("a wrong answer is silent in the party and the question games: the low tone is only the end of a guide time", {n: t.count("QuizSound.LOW") for n, t in mine.items() if "QuizSound.LOW" in t} == {"GameTurns.java": 1, "LiarActivity.java": 1} and "g.leftMs() == 0) { rang = true; a.play(QuizSound.LOW); }" in mine["GameTurns.java"] and "rang = true; play(QuizSound.LOW);" in mine["LiarActivity.java"], [n for n, t in mine.items() if "QuizSound.LOW" in t])
check("a tile never sounds the same twice running", "(lastTile + 1 + rnd.nextInt(TILES - 1)) % TILES" in gs)
sys.exit(1 if failed else 0)
