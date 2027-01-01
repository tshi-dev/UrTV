#!/usr/bin/env python3
"""The new party games (4.4, docs/GAMES-NEW.md): the rules run on a plain JVM (tests/NewGamesTest.java, fake clocks), and the pins that keep the TV side to what the docs say.
A game's session adds its engine to ENGINES, its checks to NewGamesTest and its pins at the end."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
G = APP / "games"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
if not shutil.which("javac"): print("SKIP: no javac"); sys.exit(1)
ENGINES = [G / "AskRound.java", G / "forehead/ForeheadGame.java", G / "author/AuthorGame.java", G / "closest/ClosestGame.java", G / "liar/LiarGame.java", G / "emoji/EmojiGame.java", G / "link/LinkGame.java", G / "night/NightGame.java", G / "guess/GuessGame.java", G / "draw/DrawGame.java", G / "quran/QuranItems.java", G / "maths/MathGame.java", G / "logic/LogicItems.java", APP / "GameBundle.java", APP / "MiniJson.java"]
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, *map(str, ENGINES), str(ROOT / "tests/NewGamesTest.java")], capture_output=True, text=True)
    check("the new games' rules compile on a plain JVM (no Android)", c.returncode == 0, c.stderr[-500:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.NewGamesTest", str(ROOT / "assets/games/author.gb"), str(ROOT / "assets/games/closest.gb"), str(ROOT / "assets/games/liar.gb"), str(ROOT / "assets/games/emoji.gb"), str(ROOT / "assets/games/link.gb"), str(ROOT / "assets/games/guess.gb"), str(ROOT / "assets/shared/verses.json"), str(ROOT / "android/launcher/src/main/assets/quran/reciters.json"), str(ROOT / "assets/games/logic.gb")], capture_output=True, text=True, timeout=120)
        for l in r.stdout.splitlines():
            if l.startswith(("PASS", "FAIL")): print(l); failed += l.startswith("FAIL")
            elif l.startswith(("NOTE", "     ")): print(l)   # the random games' numbers
        check("the JVM test ran to the end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-400:])
def src(n):
    """a screen's source; a question game's with the screens it is built on (AskActivity, PickActivity, PartyActivity)"""
    t = (APP / n).read_text(encoding="utf-8"); m = re.search(r"class \w+ extends (AskActivity|PickActivity|PartyActivity)\b", t)
    return t + (src(m.group(1) + ".java") if m else "")
reg, gl, room, page = src("GameRegistry.java"), src("QuizGamesActivity.java"), src("GamePhoneRoom.java"), (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
manifest = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
GAMES = {"forehead": "ForeheadActivity", "author": "AuthorActivity", "closest": "ClosestActivity", "liar": "LiarActivity", "emoji": "EmojiActivity", "link": "LinkActivity", "night": "NightActivity", "draw": "DrawActivity", "quran-verse": "QuranVerseActivity", "maths": "MathActivity", "logic": "LogicActivity"}
for gid, act in GAMES.items():
    a = src(act + ".java")
    check(f"{gid}: in the registry (needs phones), in the filter's list, in the manifest (not exported, landscape), and a GameActivity",
          re.search(r'new Game\("%s", "[^"]+", "[^"]+", "%s", true, true\)' % (gid, act), reg) is not None and f'"{gid}"' in reg.split("PHONE_GAMES = {")[1].split("}")[0]
          and re.search(r'android:name="\.%s"\s+android:exported="false"\s+android:screenOrientation="landscape"' % act, manifest) is not None and re.search(rf"class {act} extends (GameActivity|AskActivity|PickActivity|PartyActivity)\b", a) is not None and "extends GameActivity" in a)
    check(f"{gid}: opens the phone room itself (the phones are the game), takes no socket of its own, writes no colour of its own",
          "openPhones()" in a and not re.search(r"ServerSocket|QuizServer|QuizRoom(?!\.Q\b)|java\.net\.", a) and not re.search(r"0x[0-9A-Fa-f]{8}|Color\.parseColor", a))
def real(n):   # the screen without the moving «طريقة اللعب», whose round is only for show (tests/howto_test.py)
    a, b = src(n).split("the moving «طريقة اللعب»: ", 1); return a + b.split("\n    // ----", 1)[1]
fh = real("ForeheadActivity.java")
check("R-1761: forehead: the player's phone left in the middle of a turn: the others are told whose turn it is now, that phone lights up, the TV shows it; and only when it is another phone",
      re.search(r'if \(away\(seat\) && phones\.room\.active\(\) > 0 && playerSeat\(\) != seat\) \{ game\.handOver\(\); ready\(\); return; \}', fh) is not None and re.search(r'private void ready\(\) \{\s+seat = playerSeat\(\); String turn = phoneTurn\(\);\s+rest\(turn\);', fh) is not None)
check("R-1894: forehead: the word goes to a phone after its count alone, or to the one that has just answered: never to one that takes over and is being looked at",
      fh.count("sendWord();") == 2 and "game.phase == ForeheadGame.Phase.PLAY) { sendWord();" in fh and "if (changed) { sync(); sendWord();" in fh)
check("forehead: the word is only ever on the phone (a tilt card), never drawn on the TV; the turns go round the phones of a team; the words are the charades bank and nothing repeats on this TV",
      "GamePhoneRoom.TILT" in fh and "game.word" in fh and fh.count("game.word") == 2 and "CharadesActivity.PUBLISHED" in fh and "GamePrefs.remember(this, id(), r)" in fh and "private int playerSeat()" in fh)
check("the phone page: a tilt card with tilt down = right, up = skip, the two buttons too, permission asked on a tap (iOS); the room answers a tilt card as an action card",
      "c.kind === 'tilt'" in page and "z <= -7" in page and "z >= 7" in page and "requestPermission" in page and "case ACT: case TILT:" in room)
au = real("AuthorActivity.java")
check("author: the prompts come from the bundled bank (GameBundles), nothing repeats on this TV; the answers are typed on the phones (a text card); the vote is the same pick card on every phone, the writer's too, and never offers your own name",
      'GameBundles.load(this, "author")' in au and "GamePrefs.remember(this, id(), r)" in au and "GamePhoneRoom.TEXT" in au and "GamePhoneRoom.PICK" in au and "if (j != i) acts[k++] = j;" in au and "shownWriter" not in au and 'S.p("الإجابة لك؟ اختر أي اسم، وما ينحسب")' in au)
check("the bundled banks are bundles, not plain text: assets/games/author.gb has no readable Arabic and no JSON",
      all(("سمك".encode() not in (ROOT / "assets/games" / f).read_bytes()) and (ROOT / "assets/games" / f).read_bytes()[:3] == b"GB1" for f in ("author.gb",)))
cl = src("ClosestActivity.java")
check("closest: the items come from the bundled bank, nothing repeats on this TV; the guesses are typed on the phones in a number card (a number pad) and read by the rules' own number parser; with one remote the nearest of four numbers is picked",
      'GameBundles.load(this, "closest")' in cl and "GamePrefs.remember(this, id(), r)" in cl and "GamePhoneRoom.TEXT" in cl and "unit.isEmpty() ? S.p(\"رقم\") : unit}, null, 1)" in cl and "game.give(p, -1, t[0], phones.room.repliedAt(p))" in cl and "ClosestGame.options(it.value, rnd)" in cl and "ClosestGame.nearest(o, it.value)" in cl and "inputmode', 'numeric'" in page)
check("the bundled closest bank is a bundle (no readable Arabic, no JSON)", (ROOT / "assets/games/closest.gb").read_bytes()[:3] == b"GB1" and "مساحة".encode() not in (ROOT / "assets/games/closest.gb").read_bytes())
ask = (APP / "AskActivity.java").read_text(encoding="utf-8")
check("the kinds and levels (R-1263): one form in every question game («الفئة», «المستوى» with the words of «الأسرع»); a chip with fewer questions than the round needs is switched off and says why; a level that has none left goes to «متنوع»",
      'chips.add("kind", S.t("الفئة"), kinds(), 0).add("level", S.t("المستوى"), l, usual())' in ask and "QuizPick.LEVELS" in ask and "many(i, ANY) < need" in ask and "many(at, l.picked) < need) l.picked = ANY" in ask and "toast(offWhy(" in src("GameActivity.java")
      and all("protected String[] kinds() { return new String[] {S.t(\"مزيج\")" in src(f + ".java") for f in ("MathActivity", "ClosestActivity", "EmojiActivity", "LogicActivity", "QuranVerseActivity")))
check("the kinds and levels (R-1263): the bank is read before the page asks what there is enough of; a round keeps its kind and level however it goes on; everything keeps the best results it had",
      "{ bank = load(); super.onCreate(b); }" in src("PickActivity.java") and 'GameBundles.load(this, "closest")); super.onCreate(b); }' in cl and "kind = chips.picked(\"kind\"); level =" in ask and 'kind == 0 && level == ANY ? ""' in ask and "chips.picked" not in "".join(src(f + ".java").split("deal(int n) {")[1].split("\n    }")[0].split("recent()")[0].replace('chips.picked("kids")', "") for f in ("MathActivity", "ClosestActivity")))
li = real("LiarActivity.java")
check("liar: the roles go only to the tellers' own phones (a secret card), the others hear the three names; the vote is the same pick card on every phone, never offering yourself; nothing on the TV names the liar before the reveal; nothing repeats on this TV",
      "GamePhoneRoom.SECRET, names[i], game.liarIs(i)" in li and li.count("liarIs(") == 2 and "handOver(names[p], game.liarIs(p)" in li and "if (t[j] != i) acts[k++] = j;" in li and li.count("game.liar()") == 2 and "game.reveal(); int l = game.liar();" in li and "case REVEAL: {\n                gameGround(); int l = game.liar();" in li and "GamePrefs.remember(this, id(), r)" in li and 'GameBundles.load(this, "liar")' in li)
check("the bundled liar topics are a bundle", (ROOT / "assets/games/liar.gb").read_bytes()[:3] == b"GB1" and "موقف".encode() not in (ROOT / "assets/games/liar.gb").read_bytes())
em = src("EmojiActivity.java")
check("emoji: the puzzles come from the bundled bank, nothing repeats on this TV; the options are a pick card of four, the time of each answer is the room's own clock (repliedAt)",
      'GameBundles.load(this, "emoji")' in em and "GamePrefs.remember(this, id(), r)" in em and "GamePhoneRoom.PICK" in em and "phones.room.repliedAt(p)" in em and "synchronized long repliedAt(int seat)" in room)
check("the bundled emoji bank is a bundle", (ROOT / "assets/games/emoji.gb").read_bytes()[:3] == b"GB1" and "كبسة".encode() not in (ROOT / "assets/games/emoji.gb").read_bytes())
lk = src("LinkActivity.java")
check("link: the key goes only to the two captains' phones (a key card), the rest get the words to touch or a wait line; the TV shows the key only on the end screen; nothing repeats on this TV",
      "GamePhoneRoom.KEY" in lk and "if (s == captains[team - 1])" in lk and "boolean open = key || game.shown[i]" in lk and len(re.findall(r"\bboard\(true\)", lk)) == 2 and "keep(); last = dealt = -1;" in lk and 'GameBundles.load(this, "link")' in lk)
check("the phone page and room: a key card is a grid of the words coloured by the key, with number buttons only when the card offers them; it takes answers only for those numbers",
      "c.kind === 'keys' ? linkPoint(c) : linkKey(c, got)" in page and "now = c.acts.length > 0" in page and "case KEY:" in room)
check("the bundled link words are a bundle", (ROOT / "assets/games/link.gb").read_bytes()[:3] == b"GB1" and "بحر".encode() not in (ROOT / "assets/games/link.gb").read_bytes())
ni = src("NightActivity.java")
ncards = ni[ni.index("the phones' cards"):ni.index("// ---------------------------------------------------------------- the clock")]
check("night: what a role knows goes only to its own phone and only under the finger (a HOLD card, or the hold box of the night's card); the TV names a role only when its player leaves by the vote and at the end; the rules are asked for every choice; nothing is killed in the wording",
      "GamePhoneRoom.SECRET" not in ni and ncards.count("roleWord(p)") == 1 and r'",\"my\":{\"t\":" + q(roleWord(p))' in ncards and "secret(i, roleWord(i), roleNote(i)," in ncards and ni.count("roleName(game.role[") == 3
      and "roleName(" not in ni[ni.index("case ROLES:\n"):ni.index("case VOTED:\n                head(")] and "game.endNight()" in ni and "game.choose(p, target)" in ni and "game.vote(p, voters.get(a))" in ni and not re.search("قتل|مات|يموت|kill|dead", ni))
check("night: one card for every role: the night's card and the answer to it ask no role for their shape (opts, acts, buttons), only for the words under the finger; the same moment for all",
      not re.search(r"game\.role|roleWord|nightNote", re.sub(r'\{\\"t\\":" \+ q\(roleWord\(p\)\) \+ ",\\"n\\":" \+ q\(nightNote\(p\)\)', "", ni[ni.index("private void sendPick(int p) {"):ni.index("/** the pictures and the colours")]))
      and "game.role" not in ni[ni.index("private void answered("):ni.index("private void toRoles()")] and "for (int i = 0; i < game.players; i++) if (game.alive[i]) sendPick(i);" in ni)
check("night: the night ends for everyone together, a fixed while after the LAST living phone has chosen (never with a role's), not before 15 s, not after 60 s; a phone that left is not waited for; the TV has the count and never who",
      "NIGHT_MS = 60000, NIGHT_MIN_MS = 15000, NIGHT_AFTER_MS = 3000" in ni and "age >= NIGHT_MS || allAt != 0 && age >= NIGHT_MIN_MS && now - allAt >= NIGHT_AFTER_MS" in ni and "game.alive[i] && phones.room.connected(i)" in ni
      and "village(null, null)" in ni[ni.index("case NIGHT:   //"):ni.index("case DAY:\n                head(")])
check("night: a refused choice, or one that is being changed, holds the night open (within its 60 s), and the TV counts the refused one like any other: the number tells nothing",
      "screen == Screen.NIGHT ? game.stands(i) : phones.room.replied(i)" in ni and "if (!all()) allAt = 0; else if (allAt == 0) allAt = now;" in ni and "boolean ok = game.choose(p, target); chosen[p] = true;" in ni and "chosen[p] = false; game.change(p);" in ni)
fh, ch, od = src("ForeheadActivity.java"), src("CharadesActivity.java"), src("OddOneActivity.java")
check("link: the captains come from LinkCaptains, and whoever saw the key gets no words to touch for the rest of the round", "caps.settle(" in lk and "caps.tell(s);" in lk and lk.index("caps.knows(s)) phones.room.hold(") < lk.index("GamePhoneRoom.KEYS") and "caps.round(nth, names.length);" in lk)
check("R-1844: charades: whoever acted may guess now, so the phone that takes over gets another word, never the one that was on the first phone", "if (s != actor) { game.pause(); game.fresh(); toActor(s); return; }" in ch)
check("R-1870: charades: from the remote to the phones, before the clock or in the middle of a word: the first phone may be a guesser's, so it gets another word",
      "game.resume(); if (onPhones()) game.fresh();" in ch and ch.index("if (onPhones()) game.fresh();") < ch.index("if (!game.clockRunning()) { pass(); return; }"))
check("R-1870: forehead: the remote hands the phones its points and its time, never its word, and that word counts as seen", "r.words = game.recent();" in ch and "r.word =" not in ch and "carried.seen(recent)" in fh)
check("forehead, charades: the turn goes past a phone that is not there (PhoneTurn), and past the one that has it when it does not come", "turns.next(mine, game.round())" in fh and "turns.gone(seat, now) && playerSeat() != seat" in fh and "turns.next(mine, nth / step)" in ch and "turns.gone(actor, now)" in ch and "phones.room.left(actor)" in ch)
check("odd-one: «العب من جديد» goes on at once only when nobody has left; else the room opens again and nobody who is gone is dealt a word", "if (onPhones() && phones.room.active() == phones.room.count()) { begin(" in od)
gu = src("GuessActivity.java")
check("guess: every phone bids on a number pad (a text card, self = 1), only the top bid gets the typing fields, the others wait; the topics come from the bundled bank and nothing repeats on this TV; points only",
      "GamePhoneRoom.TEXT" in gu and ", null, 1)" in gu and "phones.room.others(game.winner, " in gu and 'GameBundles.load(this, "guess")' in gu and "GamePrefs.remember(this, id(), r)" in gu and "money" not in gu.lower())
check("guess: built but HIDDEN (no registry entry, no filter entry) until its topic lists are checked against sources; the activity stays in the manifest", "GuessActivity" in manifest and "GuessActivity" not in reg and '"guess"' not in reg)
check("the bundled guess topics are a bundle", (ROOT / "assets/games/guess.gb").read_bytes()[:3] == b"GB1" and "فواكه".encode() not in (ROOT / "assets/games/guess.gb").read_bytes())
dr = src("DrawActivity.java"); srv = src("QuizServer.java")
check("draw: the strokes of the drawer's card (a draw card) are shown on the TV, the others type guesses; the words are the charades bank and nothing repeats on this TV",
      "GamePhoneRoom.DRAW" in dr and "phones.room.strokes(d)" in dr and "game.guess(p, t[0])" in dr and "GamePrefs.remember(this, id(), r)" in dr and "CharadesActivity.PUBLISHED" in dr)
check("draw: only /api/draw may carry more than a kilobyte (8 KB), the room takes it only for a draw card of that phone, at most 8 posts a second, 300 strokes, 6000 points, every coordinate 0 to 1000; the other routes keep 1 KB",
      'static final int BODY_MAX = 1024, DRAW_MAX = 8192' in srv and 'rl[1].equals("/api/draw") ? DRAW_MAX : BODY_MAX' in srv and "DRAW_PER_SEC = 8" in room and "DRAW_STROKES = 300" in room and "DRAW_POINTS = 6000" in room and "!DRAW.equals(s.kind)" in room
      and "default String draw(" in src("PhoneRoom.java") and srv.count("DRAW_MAX") == 2)
check("draw: the phone page sends strokes in small posts to /api/draw and builds nothing from them", "'/api/draw'" in page and "c.kind === 'draw'" in page and "setPointerCapture" in page)
qv = src("QuranVerseActivity.java")
check("quran-verse: the text comes only from the verified mushaf file (shared/verses.json), shown as stored (no digits changed, nothing replaced); nothing repeats on this TV; no sound at all in this game",
      'getAssets().open("shared/verses.json")' in qv and "QuranItems.verses(" in qv and "GamePrefs.remember(this, id(), r)" in qv and "protected boolean quiet() { return true; }" in qv and "else sound = false;" in qv and "protected String words(String s) { return s; }" in qv and ".replace(" not in (APP / "QuranVerseActivity.java").read_text(encoding="utf-8"))
check("reciter: shown for everyone since the terms of mp3quran were read (docs/GAMES-QURAN.md), playable without phones; its own test is reciter_test.py",
      "QuranReciterActivity" in manifest and 'new Game("reciter", "من القارئ؟"' in reg and '"QuranReciterActivity", true, true)' in reg and '"reciter"' not in reg.split("HELD = {")[1].split("}")[0] and "clips(" not in src("games/quran/QuranItems.java"))
ma = src("MathActivity.java")
check("maths: made by code, no bank; the numbers are typed on a number pad (a text card, self = 1) with the task in the TV's language, the sum on the TV is the same in both; with one remote there are four answers",
      "MathGame.generate(" in ma and ", null, 1)" in ma and 'en ? q.en : q.ar' in ma and "MathGame.options(q.answer, rnd)" in ma and "GameBundles" not in ma)
lo = src("LogicActivity.java")
check("logic: made by code plus a bundled hand-written bank, nothing from the bank repeats on this TV; the TV and the phones show the puzzle in the TV's language (each puzzle has both); the options are a pick card",
      "LogicItems.generate(" in lo and 'GameBundles.load(this, "logic")' in lo and "GamePrefs.remember(this, id(), r)" in lo and "LogicItems.side(s, en)" in lo and "GamePhoneRoom.PICK" in lo)
check("the bundled logic puzzles are a bundle", (ROOT / "assets/games/logic.gb").read_bytes()[:3] == b"GB1" and "حفرة".encode() not in (ROOT / "assets/games/logic.gb").read_bytes())
# review F145 / F146 (final gate of 4.4)
cl, dom = src("ClosestActivity.java"), src("DominoActivity.java")
check("the question games: a round with one remote that ends goes to its own result, never to the phones' game (F145)", "if (turns != null) { turns.g.finish(); result(); } else if (game != null)" in cl and "case RESULT: turns.end(sel); return;" in cl)
check("domino: with phones there are no hidden computer players (F146)", 'int bots = phoneNames != null ? 0 : chips.picked("bots");' in dom)
sys.exit(1 if failed else 0)
