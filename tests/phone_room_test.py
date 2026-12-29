#!/usr/bin/env python3
"""«اللعب بالجوالات»: the generic phone room of the party games and the game-only server on a plain JVM (tests/PhoneRoomTest.java), and the pins that keep the
phone side to what docs/GAMES-PHONES.md says. Needs javac; without it the JVM part is skipped (exit 1 so CI notices)."""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1

if not shutil.which("javac"):
    print("SKIP phone room: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    src = [str(APP / f"{n}.java") for n in ("PhoneRoom", "GamePhoneRoom", "FirstPress", "PhoneTurn", "LinkCaptains", "GamePeople", "QuizRoom", "QuizServer", "DigitsText")] + [str(ROOT / "tests/PhoneRoomTest.java")]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *src], capture_output=True, text=True)
    check("the phone room compiles on a plain JVM (no Android in the rules or the server)", c.returncode == 0, c.stderr[-600:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.PhoneRoomTest"], capture_output=True, text=True, timeout=120)
        for line in r.stdout.splitlines():
            if line.startswith(("PASS", "FAIL")):
                print(line)
                if line.startswith("FAIL"): failed += 1
        check("the JVM test ran to the end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-600:])
# ---- the pins: what the TV and the page must keep
def src(n): return (APP / n).read_text(encoding="utf-8")
odd, cha, ga, gl, reg = src("OddOneActivity.java"), src("CharadesActivity.java"), src("GameActivity.java"), src("QuizGamesActivity.java"), src("GameRegistry.java")
page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
for name, a in (("odd-one", odd), ("charades", cha)):
    check(f"{name}: «كيف تلعبون؟» (ريموت واحد or جوالات) is the first row, a chip kept per game like the others, with no extra from the list forcing it",
          "modeChip(chips);" in a and 'getBooleanExtra("phones"' not in a and a.index("modeChip(chips)") < a.index("remembered(soundChip(chips))")
          and 'c.add("phones", S.t("كيف تلعبون؟"), new String[]{S.t("ريموت واحد"), S.t("جوالات")}, def)' in ga and 'c.first("phones")' in ga)
    check(f"{name}: with the switch off the room is closed and the game is the remote's, as before", "closePhones();   // the switch is off" in a and "begin(" in a)
    check(f"{name}: no socket, no server and no java.net in the game's own screen (the room is the base's)", not __import__("re").search(r"ServerSocket|QuizServer|QuizRoom|java\.net\.", a))
check("odd-one: the word goes only to its own phone (a card that shows it under the finger alone), the outsider gets «أنت اللي مو معنا», the later cards carry the owner's own word only, the vote cannot be for yourself",
      'phones.room.card(p, GamePhoneRoom.HOLD, names[p], secretWord(p)' in odd and 'return w == null ? S.p("أنت اللي مو معنا") : w.text(en);' in odd and "a, -1, mine(seat, shown))" in odd and odd.count("secretWord(") == 3 and 'S.p("مين اللي مو معنا؟"), "", names, null, i, ' in odd)
check("odd-one: a tie or no name is «ما اتفقنا»; the start needs 3 phones and takes 10 at most", "else if (c[i] == best && best > 0) who = OddOneGame.NOBODY" in odd and "OddOneGame.MIN_PLAYERS" in odd and 'S.t("اللعبة تاخذ لين عشرة لاعبين")' in odd)
check("charades: the word is on the actor's phone alone (the TV never draws it, never peeks it), the clock starts when the actor taps",
      "game.wordVisible() && !byPhones()" in cha and "boolean byPhones() { return showing() || onPhones(); }" in cha and "if (onPhones()) return; game.peek();" in cha and "game.ready(); game.hide();" in cha and "phones.room.replied(actor)" in cha and "if (game.phase == CharadesGame.Phase.PLAY) game.hide();" in cha)
check("the base opens a room only on the person's switch, closes it with the screen, and says so when there is no local network",
      "protected final boolean openPhones()" in ga and "phones = PhonePlay.open(this, S.both(() -> gameName()));" in ga and "protected void onDestroy() { closePhones();" in ga and 'S.t("ما فيه شبكة. وصّل التلفزيون بالواي فاي")' in ga)
check("the games list: no phones filter and no extra: the tile says «ريموت», «جوالات» or «ريموت أو جوالات», and the choice is the game's first row",
      'PHONE_GAMES = {"quiz", "khanat", "missing-word", "letter-hive", "word5", "odd-one", "charades", "domino"' in reg and "filter" not in gl and 'putExtra("phones"' not in gl and "GameRegistry.way(g.id)" in gl)
check("the phone page: no outside address, no innerHTML or eval, text built with text nodes; it talks only to /api/",
      not __import__("re").search(r"https?://(?!www\.w3\.org)", page) and "innerHTML" not in page and "eval(" not in page and page.count("/api/") == 11 and "createTextNode" in page)
check("the game-only server holds no game rules: it routes a PhoneRoom (the quiz's room and this one) and nothing else", "private final PhoneRoom room;" in src("QuizServer.java") and "implements PhoneRoom" in src("QuizRoom.java") and "implements PhoneRoom" in src("GamePhoneRoom.java"))
check("docs/GAMES-PHONES.md says the switch is off by default and what is not in phase 1", "FIRST row" in (ROOT / "docs/GAMES-PHONES.md").read_text(encoding="utf-8") and "Not in phase 1" in (ROOT / "docs/GAMES-PHONES.md").read_text(encoding="utf-8"))
mw = src("MissingWordActivity.java")
check("missing-word: the switch is off unless the phones' view opened the game and is never kept; off, the room is closed and the game is the remote's",
      'getBooleanExtra("phones"' not in mw and "modeChip(chips);" in mw and "closePhones();   // the switch is off" in mw and mw.index("modeChip(chips)") < mw.index("remembered(soundChip(chips))"))
check("missing-word: every phone is a team (1 to 4) with its own name; the statement goes to the phone whose turn it is, the others wait; a right word is judged at once, any other goes to the host with what was typed",
      "begin(in.length, in);" in mw and "phones.room.others(game.turn," in mw and "phones.room.card(game.turn, GamePhoneRoom.TEXT" in mw and "MissingWord.sameWord(word, game.current().word(en))" in mw and "} else go(Screen.SHOWN);" in mw and 'S.t("جواب %s: %s", team, typed)' in mw)
hv = src("LetterHiveActivity.java")
check("letter-hive: the switch is off unless the phones' view opened the game and is never kept; off, the room is closed and the game is the remote's",
      'getBooleanExtra("phones"' not in hv and "modeChip(chips);" in hv and "} else closePhones();   // the switch is off" in hv and hv.index("modeChip(chips)") < hv.index("remembered(soundChip(chips))"))
check("letter-hive: every phone has the buzzer while a question is open, the first press is who answers, and the host says right or wrong of that person alone (R-1350)",
      "GamePhoneRoom.ACT_BUZZ" in hv and "phones.room.firstReplied()" in hv and "race.press(b)" in hv and "teamOf(buzzed)" in hv and "says && chosen == 0 ? teamOf(buzzed) + 1 : 0" in hv and "game.judge(who)" in hv)
w5 = src("Word5Activity.java")
check("word5: the switch is off unless the phones' view opened the game and is never kept; off, the room is closed and the game is the remote's",
      'getBooleanExtra("phones"' not in w5 and "modeChip(chips);" in w5 and "} else closePhones();   // the switch is off" in w5 and w5.index("modeChip(chips)") < w5.index("remembered(soundChip(chips))"))
# the owner, 23 Dec 2026: together on one board, no turns (it was: the first phone that sent a whole guess)
check("word5: one line for everyone: a tap on any phone goes through the same `press` as the remote's keyboard, every phone gets the line back, a new row is a new card, the TV keyboard stays",
      "phones.room.take(i)) {" in w5 and "press(k, false)" in w5 and "press(keys.key(), true);" in w5 and "phones.room.more(i, x)" in w5 and "game.enter()" in w5 and "GamePhoneRoom.KEYS" in w5 and "keys.move(" in w5 and "firstReplied" not in w5)
kh = src("KhanatActivity.java")
check("khanat: the switch is off unless the phones' view opened the game and is never kept; off, the room is closed and the game is the remote's",
      'getBooleanExtra("phones"' not in kh and "modeChip(chips);" in kh and "closePhones();   // the switch is off" in kh and kh.index("modeChip(chips)") < kh.index("remembered(soundChip(chips))"))
check("khanat: every phone is a player with a form of the round's boxes; the first to send ends the writing after a short grace; the answers are shown on the tiles, a first guess is marked (none, same, valid) and the host can change any tile",
      "GamePhoneRoom.TEXT" in kh and "phones.room.firstReplied()" in kh and "graceAt = now + 8000" in kh and "private void autoMark()" in kh and "game.set(i, !ok ? KhanatEngine.NONE" in kh and "typedAns[i][game.box]" in kh and "game.cycle(sel)" in kh)
dm = src("DominoActivity.java")
check("domino: the switch is off unless the phones' view opened the game and is never kept; off, the room is closed and the game is the remote's",
      'getBooleanExtra("phones"' not in dm and "modeChip(chips);" in dm and "closePhones();   // the switch is off" in dm and dm.index("modeChip(chips)") < dm.index("remembered(soundChip(chips))"))
check("domino: a hand is only ever sent to its owner's phone, also while they wait (seat i gets g.hand(i), nobody else's), never drawn on the TV in this mode, and the choices go through the table's own rules (DominoTable.moveFromPhone: select, selectEnd, ok)",
      "List<Tile> h = g.hand(i);" in dm and "phones.room.card(i, GamePhoneRoom.TILES," in dm and "away = byPhones();" in dm and "&& !away;   // a tile still in a phone's hand is never shown here" in dm and "boolean byPhones() { return showing() || onPhones(); }" in dm and "if (byPhones()) return;   // the hands are on the phones, never on the TV" in dm
      and "tb.moveFromPhone(p," in dm and all(k in src("games/domino/DominoTable.java").split("moveFromPhone(")[1][:900] for k in ("select(", "selectEnd(", "ok()")))
# ---- 4.4: a phone is never locked on an answer the game refused, and «تغيير الإعدادات» leads back to the lobby
gu, ask, eg = src("GuessActivity.java"), src("AskActivity.java"), src("EngineGameActivity.java")
check("a number the game cannot take («كم تقدر؟», the question games, the games from data): the card is sent again with what is allowed, or «بدون وقت» would wait for that phone for ever",
      'if (game.bidOf(p) < 0) phones.room.again(p, S.p("اكتب رقم من %s إلى %s", num(1), num(game.cap())));' in gu and 'if (t != null && !had && !game.give(p, -1, t[0], phones.room.repliedAt(p))) phones.room.again(p, S.p("اكتب رقم فقط"));' in ask
      and "else if (t != null) phones.room.again(p, " in eg.split("eng.answer(p, a, tookOf(p))")[1][:200])
for name, a in (("domino", dm), ("word5", w5), ("missing-word", mw), ("letter-hive", hv), ("khanat", kh), ("charades", cha)):
    st = a.split("private void start() {")[1].split("\n    }")[0]
    check(f"{name}: «تغيير الإعدادات» after a phone round closes the room, and the start goes on at once only when every phone is still here: else a new room and its lobby",
          ("== -2) { closePhones();" in a or name == "letter-hive" and "S.t(\"تغيير الإعدادات\")" not in a and "endLabels()" not in a) and "allHere()" in st and "closePhones(); if (openPhones()) { screen = Screen.LOBBY;" in st and "!onPhones()" not in st)
check("domino: Back on the end screen goes to the games, like every game (R-834), and the room is closed with the screen; letter-hive: «إنهاء الجولة» goes to the settings and closes it there", "if (back) { finish(); return; }" in dm and "protected void onDestroy() { closePhones();" in ga and "leaveGame(); closePhones(); screen = Screen.SETUP;" in hv)
# ---- G1 round 2: the start, old answers and the words, once for every game that uses the room
import re
games = {f.name: f.read_text(encoding="utf-8") for f in sorted(APP.glob("*Activity.java")) if "private void startWithPhones()" in f.read_text(encoding="utf-8")}
asked = [f.name for f in sorted(APP.glob("*Activity.java")) if re.search(r"class \w+ extends (AskActivity|PickActivity)\b", f.read_text(encoding="utf-8")) and not f.name.startswith("Pick")]   # the question games start in AskActivity, the one place
bad = [n for n, t in games.items() if "takeSeats(" not in t or "phones.room.start(" in t or "phones.room.count()" in t.split("private void startWithPhones()")[1].split("\n    }")[0]]
check(f"the start: all {len(games) - 1 + len(asked)} games take their players from takeSeats (count, check and freeze in one step), none counts the seats itself", len(games) - 1 + len(asked) >= 20 and len(asked) == 5 and not bad, (bad, asked, len(games)))
check("the lobby shows and counts who is here: a phone that left is neither drawn nor counted", "phones.room.sitting()" in ga.split("void drawPhoneLobby")[1][:900] and "phones.room.look(s), phoneColour(s)" in ga and "here = in.size()" in ga)
dom = src("DominoActivity.java"); tick = dom.split("protected void onTick")[1][:900]
check("domino: the new hands go out before any answer is read, and a tap counts only for the card of this turn, round and game",
      tick.index("sendHands()") < tick.index("fromPhone()") and "phones.room.reply(p, handCards[p])" in dom and "handCards[i] = phones.room.card(" in dom and dom.count("freshHands();") == 3 and "phones.room.reply(resultHost, resultCard)" in dom and 'g.round() + ":" + (on ? g.events().size() : 0)' in dom)
check("odd-one: who has the buttons is part of what is sent, so when the judge's phone goes the next judge gets them, and the answer is read from that card",
      'String key = screen + ":" + game.round + ":" + by;' in odd and "int by = judge ? judge() : host();" in odd and "phones.room.reply(momentBy, momentCard)" in odd)
kh = src("KhanatActivity.java")
check("khanat: the new letter's forms go out (and the last letter's «first» is forgotten) before the writing is drawn", "sendForms();\n        go(Screen.WRITING);" in kh)
verb = re.compile(r"%s ي(?!\S*ون)|%s (?:ليس|ضغط|خلّص(?!وا)|سمّى|كتب|فاز)|\b(?:فاز|كتب|سحب|مرّر|كان|قالها|خمّنها|طلع من القرية:?) ?%s(?! من)|كشفتوه|له نقطتين|يلعب عنه")
said = {n: sorted({m for m in re.findall(r'S\.t\("([^"]*)"', t) if verb.search(m) and m != "يلعب %s"}) for n, t in list(games.items()) + [("GameActivity.java", ga), ("QuizActivity.java", src("QuizActivity.java"))]}
check("the words fit everyone: no verb or «له» of a man beside a player's name («الجولة لـ ريم», not «فاز ريم»; «يلعب %s» is the computer only)", not any(said.values()), {k: v for k, v in said.items() if v})
sys.exit(1 if failed else 0)
