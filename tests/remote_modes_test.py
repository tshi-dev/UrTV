#!/usr/bin/env python3
"""The one-remote modes (docs/GAMES-REMOTE.md): the rules on a plain JVM (tests/RemoteModesTest.java: «واحد يكذب», «على الظهر»; the question games in turns: tests/QuizTeamsTest.java),
then the Android side by its source: «ريموت واحد» of the first row «كيف تلعبون؟» (the shared mode row; the old switch «اللعب بالريموت بس» is gone) is the one-remote path of the seven phone games, and the games play as before on «جوالات», no colour literal and no
pill in the new screen, the encrypted banks are only read through GameBundles. Needs javac (exit 1 without, so CI notices)."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)

ENGINES = ["games/author/AuthorGame", "games/liar/LiarGame", "games/charades/CharadesGame", "games/charades/CharadesWords"]
if not shutil.which("javac"):
    print("SKIP remote modes: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-d", tmp, *(str(APP / f"{n}.java") for n in ENGINES), str(APP / "MiniJson.java"), str(ROOT / "tests/RemoteModesTest.java")], capture_output=True, text=True)
    check("the modes' rules compile on a plain JVM (no Android in them)", c.returncode == 0, c.stderr[-800:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.RemoteModesTest", str(ROOT / "assets/games")], capture_output=True, text=True, timeout=240)
        ran = 0
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")):
                print(line); ran += 1
                if line.startswith("FAIL"): failed += 1
        check("the JVM test ran to the end", ran > 7 and (r.returncode == 0 or "FAIL" in r.stdout), r.stderr[-600:])
for n in ENGINES:
    t = code(src(n + ".java"))
    check(f"{n}: no Android, no S, no Prefs", not re.search(r"\bimport android\.|\bS\.t\(|\bS\.n\(|\bPrefs\b|Context\b", t))

base, ask, li, fo, ch = src("GameActivity.java"), src("AskActivity.java"), src("LiarActivity.java"), src("ForeheadActivity.java"), src("CharadesActivity.java")
manifest = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
asked = {"ClosestActivity.java", "EmojiActivity.java", "LogicActivity.java", "QuranVerseActivity.java", "MathActivity.java"}   # their screens are AskActivity's
party = {"AskActivity.java", "LiarActivity.java", "ForeheadActivity.java", "LinkActivity.java"}
check("«ريموت واحد» is the choice of the first row «كيف تلعبون؟» (modeChip, default «جوالات») of the nine phone games and of «من القارئ؟», «من قالها؟» and «ركلات الترجيح», and nowhere else; the old switch and remoteChip are gone",
      'c.add("phones", S.t("كيف تلعبون؟"), new String[]{S.t("ريموت واحد"), S.t("جوالات")}, def)' in base and "remoteChip" not in base and 'c.add("remote"' not in base
      and all("modeChip(chips, 1);" in src(f) for f in party) and "protected final boolean remoteOn(GameChips c) { return c.get(\"phones\") != null && c.picked(\"phones\") == 0; }" in base
      and {f.name for f in APP.glob("*Activity.java") if "modeChip(chips, 1)" in f.read_text(encoding="utf-8")} == party | {"QuizActivity.java", "QuranReciterActivity.java", "WhoSaidActivity.java", "PenaltyActivity.java"}
      and all(re.search(r"class \w+ extends (AskActivity|PickActivity)\b", src(f)) for f in asked))   # «الأسرع» since 23 Dec 2026: teams in turns
check("the question games with one remote (the owner, 23 Dec 2026): the question belongs to one team, someone alone or people in turns (GameTurns over QuizTeams); the room's «نلعب بالريموت» takes the same road",
      "if (remoteOn(chips)) {" in ask and "deal(GameTurns.wanted(chips, n)); turns = new GameTurns(this, chips, n, questions(0), askMs, this, this::result);" in ask and "protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; start(); }; }" in ask)
check("«على جبيني» and «واحد يكذب» leave the phone road as it was unless «ريموت واحد» is picked, and the room takes the same road",
      "if (remoteOn(chips)) { toRemote(switching() || carried != null); return; }" in fo and "/** «ريموت واحد»: «على جبيني» is a mode of «بدون كلام»" in fo and "if (remoteOn(chips)) { startRemote(); return; }" in li
      and all("protected Runnable remoteWay() { return () -> { screen = Screen.SETUP; redraw(); start(); }; }" in src(f) for f in ("LiarActivity.java", "ForeheadActivity.java")))
check("the old «نادوا الجواب» and the paper of «أقرب رقم» are gone: no screen, no rules, nothing in the manifest",
      not (APP / "CallAloudActivity.java").exists() and not (APP / "games/remote/CallAloudRound.java").exists() and not (APP / "games/closest/PaperPlaces.java").exists() and "CallAloud" not in manifest)
check("«واحد يكذب» with one remote: the remote goes to each teller (handOver), the room votes by pointing (the host picks), one verdict for everyone; the least is the phones': two, who have their own form (LiarPair, 4.5), and three for this one (LiarGame.MIN_PLAYERS, 3)",
      "handOver(names[p], game.liarIs(p)" in li and "game.room(sel < 3 ? game.tellers()[sel] : -1); reveal();" in li and "LiarPair.PLAYERS + chips.picked(\"people\")" in li and "pair = names.length == LiarPair.PLAYERS;" in li and "PLAYERS = 2" in src("games/liar/LiarPair.java") and "MIN_PLAYERS = 3" in src("games/liar/LiarGame.java"))
check("«واحد يكذب»: the switch keeps the same people, points and round, and gives the secret again the new way",
      "new int[] {game.players, game.players}" in li and "if (screen == Screen.DEAL) deal(); else if (screen == Screen.TELL) tellCards();" in li)
check("«على جبيني» is a mode of «بدون كلام»: the forehead's setup hands its teams, time and kids to the charades screen with `behind`, which uses the «وصّف» words, shows the word on the TV to all but the guesser and starts the clock at once",
      'putExtra("behind", true)' in fo and 'getBooleanExtra("behind", false)' in ch and "game.behind = behind && !onPhones();" in ch and "boolean describe = behind || chips.picked(\"mode\") == 1;" in ch and "if (game.behind) { screen = Screen.BACK;" in ch)
new = code(ask) + code(src("GameTurns.java")) + code(base[base.index("protected final TextView focusCard"):base.index("protected final void board")])
check("the new screens follow our rules: no colour of their own, no «·», no pill or rounded shape, focus by scale and shadow", not re.search(r"0xFF[0-9A-Fa-f]{6}", new) and "·" not in new and "•" not in new and "setCornerRadius" not in new and "setScaleX(1.06f)" in base and "setElevation(px(24))" in base)
check("the encrypted banks stay closed: only GameBundles opens a .gb, in memory", all(w not in code(src(f)) for f in asked | {"AskActivity.java", "PickActivity.java"} for w in (".gb", "FileOutputStream", "openFileOutput")))
check("the score cells are everywhere: the old sidesBar draws through the same bar (88 high, so no old layout moves), the new screens use it at 112 with the «نقطة» label",
      "protected final void sidesBar(GameScore s, String[] names, int turn, float y) { scoreBarH(s, names, turn, y, 88); }" in base and "scoreBarH(s, names, turn, y, 112)" in base and "h >= 112" in base and "t.setBackground(shape(on ? L.ink" not in base)
print("failed" if failed else "ok"); sys.exit(1 if failed else 0)
