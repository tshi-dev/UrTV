#!/usr/bin/env python3
"""«من القارئ؟» (docs/GAMES-QURAN.md): the bundled table, the rules on the phones and on one remote (games/remote/TeamTurns, which the next choice games use too), the sound's rules and the clips' store against a small server,
on a plain JVM (tests/ReciterTest.java); and the pins of the respect rules on the screen: no sound but the verse, never cut, calm faces, nothing downloaded before a yes. Needs javac (exit 1 without, so CI notices)."""
import gzip, json, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
TABLE, LIST = ROOT / "android/app/src/main/assets/quran/reciter-clips.txt", ROOT / "android/launcher/src/main/assets/quran/reciters.json"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")

raw = TABLE.read_bytes()
check(f"the table is small: {len(gzip.compress(raw))} bytes packed (under 40 KB), numbers only: no text of the Quran, no sound", len(gzip.compress(raw)) < 40_000 and raw.isascii())
names = {r["id"]: r for r in json.loads(LIST.read_text(encoding="utf-8"))["reciters"]}
ids = re.findall(r"^r (\w+) [01]$", raw.decode(), re.M)
check("every reciter of the table is in the list of «تلاوة», with an English name and an https folder", ids and len(set(ids)) == len(ids) and all(i in names and names[i].get("en") and names[i]["server"].startswith("https://") and names[i]["server"].endswith("/") for i in ids))

act, voice, store, base, view, page = src("QuranReciterActivity.java"), src("ReciterVoice.java"), src("ReciterStore.java"), src("GameActivity.java"), src("TeamTurnView.java"), (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
code = re.sub(r"/\*.*?\*/|//[^\n]*", "", act, flags=re.S)
check("no sound but the verse: the game plays no tone, its switch is off whatever the other games' says, and there is no sound row", "QuizSound" not in code and "play(" not in code.replace("voice.play(", "") and "sound = false; confetti = false; calm = true;" in code and "soundChip" not in code)
check("calm: no happy, sad or winking face, nobody jumps, no confetti, no podium", not re.search(r"GamePeople\.(WON|LOST|WINK|THINK)|GameScene\.(ACT|BOB)|Confetti|podium", code + re.sub(r"/\*.*?\*/|//[^\n]*", "", view, flags=re.S)) and "calm ? GamePeople.CALM" in base and "&& confetti && !calm" in base)
check("the verse is never cut by a key or by the last answer: on the phones the keys do nothing until it is over, and only the end of the verse opens the answer", "if (!heard) return;" in code and code.count("game.heard(true)") == 1 and code.count("turns.release()") == 1 and "if (heard && everyoneIn())" in code)
check("the verse stops with the screen and with the pause card, and starts again from its beginning", "super.onPause(); voice.release();" in code and "if (paused) { pausedAt = now; voice.release(); return; }" in code and "if (inPlay() && !heard && q != null) voice.play(" in code and "seekTo" not in voice)
check("the sound is asked for properly: the launcher's adhan first, then audio focus; a loss stops the verse at once", "NowPlayingBridge.adhanState(app)" in voice and "requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED" in voice and "abandonAudioFocusRequest(focus)" in voice and "if (gate.loss(good)) drop();" in voice and "setWillPauseWhenDucked(true)" in voice)
check("nothing is downloaded before the yes: only «نزّل», «نزّل الجديدة» and «كمّل التنزيل» or a download that was agreed to start one", code.count("store.download(") == 4 and "p.accepted() && !p.paused() && !p.complete()" in code and "if (!accepted) return Stop.STOPPED;" in src("games/reciter/ReciterPack.java"))
check("room on the TV by the packs' own rule, and the clips stand in «حزم المحتوى»", "GamePacks.canDownload(app.getFilesDir().getUsableSpace(), need)" in store and "clips.pack.delete()" in src("GamePacksActivity.java") and "ReciterStore.sweep(this)" in src("QuizGamesActivity.java"))
packs = src("GamePacksActivity.java")
check("the table and the files are read and deleted on a thread, in the game and in «حزم المحتوى»; the answer is dropped when the screen is closed",
      act.count("ReciterStore.of(") == 1 and "ReciterStore.of(" in act.split("new Thread(() -> {")[1][:200] and code.count(".delete()") == 1 and "new Thread(() -> { p.delete(); runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return;" in code and "if (store == null || screen == Screen.WAIT) return;" in code
      and packs.count("ReciterStore.of(") == 1 and "ReciterStore.of(" in packs.split("new Thread(() -> {")[1][:200] and "new Thread(() -> clips.pack.delete()," in packs and "if (isFinishing() || isDestroyed()) return;" in packs)
check("while it waits the game says «لحظة» and Back leaves; the clips' line in «حزم المحتوى» comes in above and the focus stays on its pack", "case WAIT: if (back) finish(); return;" in code and "case WAIT: gameGround();" in code and "if (!rows.isEmpty()) sel++; rows.add(0," in packs)
check("the source is named on the setup page and before the download", 'setupLine() { return S.t("التلاوات من mp3quran.net"); }' in act and act.count("mp3quran.net") >= 2)
check("the same card for every phone: the four names and the player's own character, and the choice stays lit until the answer", code.count("\\\"pk\\\":1") == 1 and "x.pk && got === a" in page and ".go2.on[disabled]" in page)
check("the round goes on from the phones to the remote and back with its points", "protected int[] goesOnWith(boolean toPhones)" in act and "protected void onSwitched(String[] seats)" in act and act.count("score.points,") == 2)
check("one remote: the turns are the shared part, which knows nothing of reciters", "eciter" not in re.sub(r"/\*.*?\*/|//[^\n]*", "", view + src("games/remote/TeamTurns.java"), flags=re.S))

choice = src("ChoiceActivity.java")
check("«العب مرة أخرى» starts at once only when every phone is still here, else the room opens anew", "if (allHere()) { beginPhones(phones.room.names()" in act and "closePhones(); if (openPhones())" in act and "Phase.PLAY) { beginPhones" not in act)
check("«كمّل التنزيل» goes on with the NEW hundred while the old one still stands", "wantNew && store.pack.complete()" in act and "if (stopped()) { if (asksNew()) { renewing = true; store.download(true); }" in act)
check("all the clips are here: one button, «جهّز اللعبة»; nothing says «ننزّل» or «التنزيل واقف» and no key stops a download that is over", "private boolean done() { return store.pack.complete() && !store.loading() && !renewing && !asksNew() && waiting == null; }" in act and "if (!done) root.addView(pill(b," in act and "!done && p.paused()" in act and "keyButtons(sel, done() ? 1 : 2," in act and "if (!store.loading()) { renewing = false; if (store.last() == ReciterPack.Stop.DONE) wantNew = false; }" in act)
check("a switch keeps the count of the whole round («السؤال ٦ من ١٠», the best result), and the phones that came in after the last answer get the result", "num(number()), num(total)" in act and "toTurns(new TeamTurns(n, Math.max(" in act and "over() + (done ? 1 : 0));" in act and "total = over + t.total();" in choice and act.index("toPhones(new ReciterGame(seats.length") < act.index("if (more == 0) { toEnd(); return; }"))
check("a draw goes on on the phones with its extra question, for the tied only", "turns.forAll()" in act and "boolean[] drawn = turns.drawn();" in act and "game.drawn = drawn;" in act)
check("«+٣» beside a name keeps its sign on the left", '" \\u2066+" + num(game.gained[i]) + "\\u2069"' in choice)

if not shutil.which("javac"):
    print("SKIP reciter: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    files = [APP / n for n in ("Net.java", "NetLog.java", "ReciterFetch.java", "games/remote/TeamTurns.java", "games/remote/PhoneChoice.java")] + sorted((APP / "games/reciter").glob("*.java")) + [ROOT / "tests/ReciterTest.java"]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *map(str, files)], capture_output=True, text=True)
    check("the rules compile on a plain JVM", c.returncode == 0, c.stderr[-1500:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-Dstdout.encoding=UTF-8", f"-Djava.io.tmpdir={tmp}", "-cp", tmp, "sa.urtv.screensaver.ReciterTest", str(TABLE), str(LIST)], capture_output=True, text=True, timeout=300)
        print(r.stdout.strip())
        failed += len(re.findall(r"^FAIL", r.stdout, re.M))
        check("the rules ran to the end", "ALL OK" in r.stdout or failed, r.stderr[-1500:])
print("ok" if failed == 0 else "failed"); sys.exit(1 if failed else 0)
