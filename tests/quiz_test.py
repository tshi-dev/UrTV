#!/usr/bin/env python3
"""«الأسرع» (the live quiz): the rules, the room, the picking and the game-only server run on a plain JVM (tests/QuizTest.java, a fake clock, the server on the
loopback), and the pins that keep the TV side to what docs/QUIZ.md says. Needs javac; without it the JVM part is skipped (exit 1 so CI notices)."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1

if not shutil.which("javac"):
    print("SKIP quiz: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-d", tmp, *(str(APP / f"Quiz{n}.java") for n in ("Room", "Pick", "Server", "BankCheck", "Teams")), str(APP / "GamePeople.java"), str(APP / "FirstPress.java"), str(ROOT / "tests/QuizTeamsTest.java"), str(APP / "MiniJson.java"), str(APP / "PhoneRoom.java"), str(APP / "DigitsText.java"), str(APP / "GamesMeta.java"), str(APP / "GameDataCheck.java"), str(APP / "GameBundle.java"), str(ROOT / "tests/QuizTest.java")], capture_output=True, text=True)
    check("the quiz compiles on a plain JVM (no Android in the rules, the picking or the server)", c.returncode == 0, c.stderr[-600:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.QuizTest", str(ROOT / "assets/quiz/starter.json"), str(ROOT / "assets/quiz/bank.json")], capture_output=True, text=True, timeout=240)
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")):
                print(line)
                if line.startswith("FAIL"): failed += 1
        check("the JVM test ran to the end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-600:])
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.QuizTeamsTest"], capture_output=True, text=True, timeout=60)   # one remote: teams in turns, a tie, alone
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")):
                print("PASS one remote: " + line[5:] if line.startswith("PASS") else line)
                if line.startswith("FAIL"): failed += 1
        check("the one-remote JVM test ran to the end", r.returncode == 0 and r.stdout.count("PASS") >= 20, r.stderr[-600:])
# ---- the bank's tools: the workflow, and the Python check agrees with the app's
wf = "\n".join(l for l in (ROOT / ".github/workflows/quiz-bank.yml").read_text(encoding="utf-8").splitlines() if not l.lstrip().startswith("#")) if (ROOT / ".github/workflows/quiz-bank.yml").exists() else ""
check("quiz-bank.yml: runs games/check.py first, then builds and verifies, then publishes to data-games as one commit by tshi-dev, and only the push of games/** and by hand",
      wf.index("games/check.py") < wf.index("make_quiz_bank.py gd/") < wf.index("--verify") < wf.index("git push -f origin data-games") and "workflow_dispatch" in wf
      and 'user.name "tshi-dev"' in wf and "272740088+tshi-dev@users.noreply.github.com" in wf and "Co-Authored" not in wf and "Claude" not in wf and "--orphan data-games" in wf)
sys.path.insert(0, str(ROOT / ".github/tools"))
import make_quiz_bank as mqb, json as _json
check("the Python verify (CI) accepts the starter and the full compact bank form, as the app's check does", mqb.verify(str(ROOT / "assets/quiz/starter.json"), 40) == [])
with tempfile.TemporaryDirectory() as t2:
    good = _json.load(open(ROOT / "assets/quiz/starter.json", encoding="utf-8"))
    def bad(mut, name):
        d = _json.loads(_json.dumps(good)); mut(d); f = Path(t2) / name; f.write_text(_json.dumps(d, ensure_ascii=False), encoding="utf-8"); return mqb.verify(str(f), 40)
    (Path(t2) / "h.json").write_text("<html>404</html>", encoding="utf-8")
    check("the Python verify refuses an HTML page, a duplicate option, a duplicate id, difficulty 4, an extra key, too few items",
          mqb.verify(str(Path(t2) / "h.json"), 40) and bad(lambda d: d[0]["w"][0].__setitem__(0, d[0]["a"][0]), "a.json") and bad(lambda d: d[1].__setitem__("i", d[0]["i"]), "b.json")
          and bad(lambda d: d[0].__setitem__("d", 4), "c.json") and bad(lambda d: d[0].__setitem__("x", 1), "d.json") and bad(lambda d: d.__delitem__(slice(10, None)), "e.json"))
bank_src = (APP / "QuizBank.java").read_text(encoding="utf-8")
check("the app checks what it downloads before it keeps it: through Net (a size cap, no redirect; urtv-data first, DataHost), the whole-file check, a temporary file renamed, the last good copy kept; no org.json in the quiz",
      "QuizBankCheck.parse(r.body)" in bank_src and "DataHost.get(url, 15000, 20000, QuizBankCheck.BYTES_MAX)" in bank_src and "r.status != 200" in bank_src and "tmp.renameTo(f)" in bank_src and "fetch(URL_V2)" in bank_src and "fetch(URL)" in bank_src
      and "org.json" not in bank_src + (APP / "QuizBankCheck.java").read_text(encoding="utf-8"))
check("the room code and the tokens come from a SecureRandom", "new java.security.SecureRandom()" in (APP / "QuizActivity.java").read_text(encoding="utf-8"))

# ---- the pins: what the TV side must keep
act = (APP / "QuizActivity.java").read_text(encoding="utf-8")
kit = (APP / "GameActivity.java").read_text(encoding="utf-8")   # 23 Dec 2026: the quiz stands on the games' kit, so what every game shares (the held screen, the animation rule, the room, the podium, the pause) is checked there
srv = (APP / "QuizServer.java").read_text(encoding="utf-8")
room = (APP / "QuizRoom.java").read_text(encoding="utf-8")
bank = (APP / "QuizBank.java").read_text(encoding="utf-8")
manifest = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
hub = (APP / "YourTvHubActivity.java").read_text(encoding="utf-8")
doc = (ROOT / "docs/QUIZ.md").read_text(encoding="utf-8") if (ROOT / "docs/QUIZ.md").exists() else ""
check("the screen is held awake from the lobby to the end (no screensaver mid-game), by the window flag and nothing else",
      "class QuizActivity extends GameActivity" in act and "FLAG_KEEP_SCREEN_ON" in kit and "closeRoom();" in act and "protected void onDestroy() { closeRoom(); super.onDestroy(); }" in act)
check("the game server answers the local network only, binds to the TV's own private address, and has no route outside the game",
      "lanOnly && !local(c.getInetAddress())" in srv and "server.start(lan)" in act and "isSiteLocalAddress" in act and "static final int BODY_MAX = 1024" in srv
      and not re.search(r'path\.(equals|startsWith)\("/(remote|pair|key|app|settings)', srv))
check("nothing about a game is written to disk: no names, scores or tokens in prefs or files (only the chips, the sound switch and the question ids)",
      "getSharedPreferences" not in room and "FileOutputStream" not in room and "FileOutputStream" not in srv and "putString(\"cat\"" in bank and "name" not in re.findall(r'put\w+\("(\w+)"', bank))
check("it is its own thing: not the remote-control pairing (no Pairing, PhoneBridge or ConfigProvider in the quiz), opened from the hub's «الألعاب» window",
      not re.search(r"Pairing|PhoneBridge|ConfigProvider|SaverReceiver", act + srv + room) and "QuizGamesActivity.class" in hub and "GAMES_READY = true" in hub)
check("both activities are in the manifest, not exported, landscape", 'android:name=".QuizActivity"' in manifest and 'android:name=".QuizGamesActivity"' in manifest and manifest.count('android:exported="false"') >= 3)
check("low-RAM TVs and reduced motion: no animation, no confetti (isLowRamDevice, the animator scale)",
      "ANIMATOR_DURATION_SCALE" in kit and "animate = tier != Prefs.RAM_LOW && anim > 0f;" in kit and "if (confetti && won) root.addView(new QuizActivity.ConfettiView" in kit and "confetti = animate" in kit and "ConfettiView(this)" not in act)
check("the quiz's QR encoder is the launcher's own, unchanged but for the package line",
      (ROOT / "android/launcher/src/main/java/sa/urtv/home/phone/QrCode.java").read_text(encoding="utf-8").split("\n", 1)[1] == (APP / "QrCode.java").read_text(encoding="utf-8").split("\n", 1)[1])
check("no «·» as a separator in what it shows", "·" not in re.sub(r"/\*.*?\*/|//[^\n]*", "", act + (APP / "QuizGamesActivity.java").read_text(encoding="utf-8"), flags=re.S))
check("the sounds are made from tones in the code, no audio file (our own: no melody of any show)", "Math.sin(" in (APP / "QuizSound.java").read_text(encoding="utf-8") and not list((ROOT / "assets").glob("**/*.mp3")))
check("the starter bank ships in assets/quiz and has at least 40 items of each level and 40 for kids (so the first game works offline, mix with any chips)",
      (lambda d: all(sum(1 for x in d if x["d"] == lv) >= 40 for lv in (1, 2, 3)) and sum(x["k"] for x in d) >= 40 and all(len(x["w"]) == 3 for x in d))(__import__("json").load(open(ROOT / "assets/quiz/starter.json", encoding="utf-8"))))
# ---- step 48: what the real-TV test found
page = (ROOT / "assets/quiz/play.html").read_text(encoding="utf-8")
# the room is the kit's own (GameActivity.drawRoom): one room for every game. Someone alone may start since the owner's rule of 23 Dec 2026
check("lobby: the kit's room with the quiz's own people and address; the address is the whole host:port/code, left to right, on one line; one phone is enough to start",
      "drawRoom(in, 1, QuizRoom.MAX_PLAYERS, url, seat," in act and "link.replace(\"http://\", \"\")" in kit and "TEXT_DIRECTION_LTR" in kit and "addr.setSingleLine(true)" in kit
      and "room.canStart()" in act and "activeCount() >= 1" in room)
check("names are cut with «…» by measuring (the list, the simple look's tiles; the podium's plates by the kit's nameIn), not left to the view", act.count("clip(p.name") == 2 and "nameIn(names[p]" in kit and 'cut + "…"' in kit)
check("reveal: the four answers end at y 850 (506 + 2 x 172), above the hint line at 978, drawn at once at full size (no scale-in from 0); who chose what stands on the answer; no «·»",
      "tw = 864, th = 172;" in act and "y = 506 + (i / 2) * th" in act and "setScaleX(0)" not in act and "choice(letter(i), a, right ? STAMP_RIGHT : reveal ? STAMP_WRONG : STAMP, tw, th, keep)" in act)
check("reveal 4 s + the top five 4 s (REVEAL_MS 8000, REVEAL_VIEW_MS 4000)", "REVEAL_MS = 8000" in room and "REVEAL_VIEW_MS = 4000" in act)
check("podium: the winner is the tallest and in the middle (heights 236 / 190 / 156 under the characters, 470 / 390 / 340 in the simple look), the blocks stand on y 822, above the three buttons at 848",
      "{236, 190, 156} : new float[] {470, 390, 340}" in kit and "base = 822" in kit and "bw, 116, 96 + i * (bw + 114), 848" in kit and "stage(S.t(\"خلصت اللعبة\")" in act)
check("digits: the duplicate-name number and the bank's question and four answers follow the person's setting (Latin: 0-9) on the TV and the phones",
      "room.latinDigits = latin;" in act and "private QuizRoom.Q digits(" in act and "qs.add(digits(QuizPick.toQ(it, rnd)))" in act and "latinDigits" in room and "ar && !latinDigits" in room)
check("board: the kit's table with the last gain beside the points; the last question's hint says «النتيجة النهائية»; up and down are on each phone, where its owner looks",
      "s.last[i] = p.lastPoints" in act and "seatColours, " not in act and 'room.index + 1 >= room.total() ? S.t("النتيجة النهائية")' in act and "rv.d" in page and "S.up" in page)
check("phone state: the rank is among the players still in (rank 3 of 3, never 4 of 3), in the state, the reveal and the end", room.count("activeRank(p)") == 3 and "int activeRank(Player p)" in room)
check("setup: the kit's setup page (what is picked is saffron, the focus is a white ring: tests/games_kit_test.py)", "setup(chips, " in act and "keySetup(chips, back, ok, dx, dy)" in act)
check("HOME in the middle of a game pauses it (the phones say «اللعبة متوقفة»); the screen stays on from every screen, the podium included, and after every return",
      "room.pause();" in act.split("protected void onPauseChanged(")[1][:400] and "openPause()" in kit.split("protected void onPause()")[1][:500] and kit.count("FLAG_KEEP_SCREEN_ON") >= 2)
check("the phone: the join page offers ع / EN (reloads with ?l=), answers carry the nonce x", "function langSwitch()" in page and "langSwitch()]);" in page and "x: q.x || ''" in page)
check("server: a locked address gets a page or a 429 JSON, the body is read first, a busy or flooding connection is told 429, never cut silently",
      "LOCKED_PAGE" in srv and "reply(c, 429," in srv and "private static void drain(" in srv and "busy(s)" in srv)
# ---- step 52
check("drawing: the answer letters are drawn on the glyph's ink bounds (InkLetter: InkText.middle, measured in tests/letters_test.py), not centred by the font's line box",
      "static final class InkLetter extends View" in act and "float[] at = InkText.middle(p, t, getWidth(), getHeight()); cv.drawText(t, at[0], at[1], p);" in act
      and "new QuizActivity.InkLetter(this, tab," in kit and "choice(letter(i)," in act)
check("end: «ما فاز أحد هالمرة» when the best has 0, a tie for first is said; «الكل جاوب» when the question ended early; places are the shared ones (p.rank)",
      '!won ? n > 1 ? S.t("ما فاز أحد هالمرة")' in act and 'S.t("تعادل في المركز الأول")' in act and 'room.endedEarly ? S.t("الكل جاوب")' in act and "rank[i] = p.rank;" in act and "num(p.rank)" in act)
check("phone: «gone» keeps the token and says «خرجت من الغرفة، ادخل من جديد»; the room code is 0-9 in the Arabic page; sums are isolated by the TV before they reach the phone",
      "e === 'gone'" in page and "e_gone: 'خرجت من الغرفة، ادخل من جديد'" in page and "function roomLabel()" in page and "QuizRoom.isolateMath(" in act)
check("language: the TV shows the question and the four answers in UrTV's language (q.text(en), q.opt(i, en)); the letters are A B C D in English and أ ب ج د in Arabic on the TV; the setup page's chips follow it (S.tv)",
      "String qText = q.text(en);" in act and "String a = q.opt(i, en);" in act and '{"أ", "ب", "ج", "د"}' in kit and '{"A", "B", "C", "D"}' in kit and "letter(i)" in act
      and "S.tv(cats[i][1])" in act and "S.tv(QuizPick.LEVELS[i])" in act and "QuizPick.forLang(base, S.en())" in act and "QuizBank.load(this)" in act)
check("language: each phone gets its own page's language (the state poll sends &l=, the room answers in it), the letters on the phone are أ ب ج د in Arabic and A B C D in English, the digits fixing touches the Arabic text only",
      "'&l=' + L, null, 4000)" in page and 'room.stateFor(p.get("t"), "en".equals(p.get("l")))' in srv and "letters: ['أ', 'ب', 'ج', 'د']" in page and "letters: ['A', 'B', 'C', 'D']" in page
      and "q.texts[1]};   // the English text is left as it is" in act)
check("docs/QUIZ.md exists and names the conflicts between the SPEC and the mockups", "conflicts" in doc.lower() and "SPEC" in doc)

# ---- offline first (4.3.3): a bundled bank, a downloaded copy only when newer, every game reads local storage only
bk = (APP / "QuizBank.java").read_text(encoding="utf-8")
check("the bank: the downloaded copy is used only when it is at least as new as the bundled one, then the bundled bank, then the starter set, with no network in load()",
      'sp(c).getLong("rev", 0) >= BUNDLED_REV' in bk and bk.index('asset(c, "quiz/bank.json")') < bk.index('asset(c, "quiz/starter.json")') and "Net." not in bk[bk.index("static List<QuizPick.Item> load"):bk.index("private static List<QuizPick.Item> asset")])
check("the bank: the background check asks for rev.txt first, at most once a day, never while a round is on, at the lowest priority, and downloads only a newer build",
      "CHECK_MS = 24L * 3600 * 1000" in bk and "long remote = fetchRev();" in bk and "if (remote > have)" in bk and "if (playing) return;" in bk and "Thread.MIN_PRIORITY" in bk)
import re as _re2
check("R-1201: the bundled bank counts as newer than the published build 2026122711, which holds the questions from before their check: no TV swaps the corrected questions for the old ones",
      int(_re2.search(r"BUNDLED_REV = (\d+)L", bk).group(1)) > 2026122711)
check("the quiz marks a round as on and the workflow publishes rev.txt after the verify",
      "QuizBank.playing = true;" in act and "QuizBank.playing = false;" in act and wf.index("--verify out out/quiz/quiz.json") < wf.index("out/quiz/rev.txt"))
import json as _j2
_b = _j2.load(open(ROOT / "assets/quiz/bank.json", encoding="utf-8"))
check("the bundled bank is the v2 file with the whole verified bank (at least 1000 items) and stays small (under 500 KB, it is compressed in the APK)",
      _b["v"] == 2 and len(_b["items"]) >= 1000 and (ROOT / "assets/quiz/bank.json").stat().st_size < 500_000)
_qb = (APP / "QuizBank.java").read_text(encoding="utf-8"); _ps = (APP / "GamePackStore.java").read_text(encoding="utf-8")
check("the quiz bank adds the questions of every installed pack of kind «quiz» to whatever bank was chosen (the downloaded copy, the bundled one or the starter) with one rule: an id the bank has is kept, a missing or bad pack adds nothing, nothing throws",
      "static void withExtras(" in _qb and "merge(base, extra)" in _qb and "for (GamePacks.Pack p : packs)" in _qb and "GamePackStore.quizPacks(c)" in _qb and "GameBundles.peekBytes(c, p.id)" in _qb and "if (ids.add(it.id)) out.add(it)" in _qb and "catch (RuntimeException e)" in _qb)
check("a quiz screen fetches the new packs (a small index first, a pack only when the TV has room and the sha256 matches); the downloaded questions are in no public file and no question is bundled in the app",
      "GamePackStore.ensureQuiz(c, null)" in _qb and "static void ensureQuiz" in _ps and "GamePacks.canDownload(app.getFilesDir().getUsableSpace(), p.bytes)" in _ps and not (ROOT / "assets/games/bank-extra.gb").exists() and "bank-extra" not in "".join(f.read_text(encoding="utf-8") for f in APP.glob("*.java")))
teams, opened = act.split("private void startTeams() {")[1].split("\n    }")[0], act.split("private void openRoom() {")[1].split("\n    }")[0]
check("one remote closes the room that stayed open behind «تغيير الإعدادات», before anything else", teams.strip().startswith("closeRoom();"))
check("a room that does not open leads to the setup page, drawn again (the pause card stood there)", opened.count("noRoom(") == 2 and "toast(" not in opened and "private void noRoom(String why) { closeRoom(); toast(why); show(Screen.SETUP); }" in act)
check("the game's old sound switch is read only until the shared one was used once", "if (!GamePrefs.soundChosen(this)) sound = QuizBank.sound(this);" in act and act.count("QuizBank.sound(") == 1 and 'contains("sound")' in (APP / "GamePrefs.java").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
