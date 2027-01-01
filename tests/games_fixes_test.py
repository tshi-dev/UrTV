#!/usr/bin/env python3
"""The tester's ten game bugs of build 629 (tester/GAMES-REVIEW.md, ranked top 10), each pinned: the Android side by its source (there is no emulator here),
the readable colours by computing them, «بدون كلام»'s cover by the JVM test in tests/PartyGamesTest.java (run by tests/party_games_test.py)."""
import json, re, sys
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
base, hub, reg = src("GameActivity.java"), src("QuizGamesActivity.java"), src("GameRegistry.java")
tsv = {l.split("\t")[0]: l.split("\t")[1] for l in (ROOT / "i18n/en/saver.tsv").read_text(encoding="utf-8").split("\n") if "\t" in l}
words = src("Words.java")

# 1: the badge says how a game is played
need = set(re.findall(r'new Game\("([\w-]+)", "[^"]+", "[^"]+", "\w+", true, true\)', reg))
free = set(re.findall(r'new Game\("([\w-]+)", "[^"]+", "[^"]+", "\w+", false, true\)', reg)) - {"packs"}
check("1: «جوالات» for the games that need phones (the registry's `phones` flag: «الأسرع» and the party games), «ريموت أو جوالات» for the older games that have both, «ريموت» for the one-remote games",
      "static boolean needsPhones(String id)" in reg and {"quiz", "forehead", "night", "draw"} <= need and {"khanat", "domino", "word5", "charades"} <= free and not (need & free)
      and "int way = GameRegistry.way(g.id);" in hub and "static int way(String id) { return needsPhones(id) ? (remoteWay(id) ? 1 : 2) : inPhones(id) ? 1 : 0; }" in reg and 'id.startsWith("e:") || id.startsWith("e-")' in reg)
check("1: how a game is played is ONE quiet line for the three words (white on the game's colour, no box of its own: the approved drawing); the setup page says the same at its end corner, in lamp yellow, when the game has no row «كيف تلعبون؟»",
      "TextView mark = text(how, " in hub and "GameLook.WHITE, false)" in hub.split("TextView mark = text(how, ")[1][:80] and "int way = GameRegistry.needsPhones(id()) ? 2 : 0;" in base and "? line : wayWord(way)" in base)
check("1: both words have their English", all(tsv.get(w) for w in ("جوالات", "ريموت", "ريموت أو جوالات")) and all(f'S.n("{w}")' in words for w in ("جوالات", "ريموت", "ريموت أو جوالات")))

# 2: «ابدأ» always starts
b = code(base)
check("2: OK on «ابدأ» starts the game; the names are only the «الأسماء» button beside it", "namesAsked(this, namesKind())" not in b and "if (c.btn == 1) { openNames(); return false; }" in b
      and "return true;" in b[b.index("if (c.onButton()) {"):b.index("if (c.onButton()) {") + 200])

# 3: Domino: the opponents' tiles are drawn backs
dom = src("DominoActivity.java"); 
check("3: the other players' hands are said in words under their names, «٥ أحجار» (the approved drawing; the little backs were once read as missing glyphs)",
      "private String countWord(int n)" in dom and "String sub = seatLine(i, on);" in dom and "CountsView" not in dom)

# 4: the hex letters are readable on every palette
look = src("GameLook.java")
def lum(c):
    r, g, b2 = ((c >> 16) & 255) / 255, ((c >> 8) & 255) / 255, (c & 255) / 255
    f = lambda v: v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b2)
def ratio(a, b2): x, y = sorted((lum(a), lum(b2)), reverse=True); return (x + 0.05) / (y + 0.05)
sets = re.findall(r"new GameLook\((?:false|true), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8}), (0x[0-9A-Fa-f]{8})", look)
sets = [[int(x, 16) for x in s] for s in sets]   # paper, ink, tile, deep, tickOff, saff, onSaff
side_sets = [[int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]{8}", m)] for m in re.findall(r"SIDES(?:_NIGHT)? = \{([^}]*)\}", look)]
hive = src("LetterHiveActivity.java")
check("R-1225: the hive takes the button off the phones when the time is up or the answer is shown, and when nobody pressed there is only «ما أحد» (R-1350)",
      "play(QuizSound.LOW); tooLate(); }" in hive and "effect(GameSounds.FLIP, .5f, 0); tooLate(); }" in hive and "buzzed < 0) phones.room.waitAll(" in hive and "!onPhones() ? 3 : says ? 2 : 1" in hive and 'judge && onPhones() ? new String[] {S.t("كمّلوا")}' in hive)
# 4.4: the free cell is paper day and night now (it was the tile's colour, dark at night). R-1176: the owner's drawing has white letters on a team's own cell: deeper colours, so the large letter reads at 3:1 or more
cells = [[int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]{8}", r)] for r in re.findall(r"\{(0x[^{}]*)\}", re.search(r"HIVE_CELL = \{(.*?)\}\},", look, re.S).group(0))]
word = int(re.search(r"\bWORD = (0x[0-9A-Fa-f]{8})", look).group(1), 16)
check("4: «خلية الحروف»: the cells are the same by day and by night; the dark word on paper and saffron at 7:1 or more, the white one on a team's colour at 3:1 or more",
      len(cells) == 4 and ratio(word, cells[0][0]) >= 7 and ratio(word, cells[3][0]) >= 7 and all(ratio(0xFFFFFF, c[0]) >= 3 for c in cells[1:3])
      and "int word = free ? GameLook.WORD : GameLook.WHITE;" in hive and "ink.setColor(word);" in hive and "ink.setColor(L." not in hive, [round(ratio(word, cells[i][0]), 1) for i in (0, 3)] + [round(ratio(0xFFFFFF, c[0]), 1) for c in cells[1:3]])
won = [[int(x, 16) for x in re.findall(r"0x[0-9A-Fa-f]{8}", r)] for r in re.findall(r"\{(0x[^{}]*)\}", re.search(r"HIVE_WON = \{(.*?)\}\},", look, re.S).group(0))]
check("4: at its end the dark cells' letters read too (4:1 or more)", len(won) == 3 and all(ratio(c[2], c[0]) >= 4 for c in won), [round(ratio(c[2], c[0]), 1) for c in won])
check("4: and on all five palettes (the paper, the three night ones and rc7's slate) on the tile and the dark word on every side's colour and on saffron read at 4.5:1 or more",
      len(sets) == 5 and all(ratio(s[1], s[2]) >= 4.5 and ratio(s[6], s[5]) >= 4.5 for s in sets)
      and all(ratio(sets[i][6], c) >= 4.5 for i, sd in ((0, side_sets[0]), (1, side_sets[1]), (2, side_sets[1]), (3, side_sets[1]), (4, side_sets[1])) for c in sd),
      [round(ratio(s[1], s[2]), 1) for s in sets])
check("4: the old colour (the dark word on every cell) was unreadable on a night tile, which is what the tester saw", all(ratio(s[6], s[2]) < 3 for s in sets[1:]), [round(ratio(s[6], s[2]), 1) for s in sets])

# 5: «بدون كلام»: no word on the TV by itself
ch = src("CharadesActivity.java"); eng = src("games/charades/CharadesGame.java")
check("5: a new word waits behind a cover on one remote (OK or ▲ shows it, the clock stands still while it is open, never with phones); the screen says so and shows nothing of the word",
      "public boolean coverNext = true;" in eng and "if (coverNext) { visible = false; covered = true; }" in eng and "held = Math.max(0, deadline - clock.now())" in eng and "game.coverNext = !onPhones();" in ch
      and "game.covered() && !byPhones()" in ch and "boolean byPhones() { return showing() || onPhones(); }" in ch and 'S.t("الممثل: اضغط اختيار لتشوفها")' in ch and "game.uncover()" in ch)
check("5: its words have their English", all(tsv.get(w) for w in ("الكلمة الجاية جاهزة", "الممثل: اضغط اختيار لتشوفها", "الباقين: غطّوا عيونكم قبل ما يضغط")))

# 6: the letter «ه» and the digit «٥», the zero: the cause is the script, not a missing glyph
kh = src("KhanatActivity.java"); table = re.search(r'LETTERS = "([^"]+)"', kh).group(1).split(" ")
names = {t[0]: t[1:] for t in table}
kd = json.loads((ROOT / "assets/games/khanat.json").read_text(encoding="utf-8"))
used = set(kd["L"]) | set(kd["R"])
check("6: every letter of «خمس خانات» has its name (ألف … ياء), said under the big letter and in the writing line; the letter «ه» says «هاء»",
      used <= set(names) and names.get("ه") == "هاء" and names.get("ا") == "ألف" and len(set(names.values())) >= 27 and "letterName(game.letter, en)" in kh and 'S.t("كلمة لكل خانة تبدأ بحرف %s"' in kh)

# 7: «خمّن الكلمة»
w5 = src("Word5Activity.java"); w5c = code(w5)
check("7: a colour key is a shortcut (green «إدخال», red «حذف»): the base takes the remote's four colour keys, the game answers them", "KeyEvent.KEYCODE_PROG_GREEN" in base and "protected boolean onColourKey(int colour)" in base and "if (colour == 2)" in w5c and "enterGuess();" in w5c.split("onColourKey")[1][:300] and "if (colour == 1)" in w5c)
check("7: a guess that is not in the list says so once (a typo like «ابتثج» costs no try) and the same word entered again is taken (the list is short and refused real words before)",
      "!words.accepts(game.typing()) && !game.typing().equals(maybe)" in w5c and "maybe = game.typing();" in w5c and 'S.t("مو في قائمة الكلمات، إدخال مرة ثانية إذا أنت متأكد")' in w5c)
check("7: Back pauses at once (it no longer deletes letters first); the last hint is «توقف»", "if (back) { openPause(); return; }" in w5c and "game.delete()) { message = \"\"; typedChanged(); } else openPause()" not in w5c and 'S.t("رجوع"), S.t("توقف")' in w5c)
check("7: the words have their English", all(tsv.get(w) for w in ("مو في قائمة الكلمات، إدخال مرة ثانية إذا أنت متأكد", "أخضر")))

# 8: the how-to steps
hv = src("GameHowToView.java")
check("8: a step's text keeps its last line whole (font padding on, 12 px under it, no clip), so the next number box never covers it", "s.setIncludeFontPadding(true); s.setPadding(0, 0, 0, px(12));" in hv and "step.setClipChildren(false)" in hv)

check("R-1330: the panel takes its listeners out of the window when it goes", hv.count("getViewTreeObserver().add") == 2 and hv.count("getViewTreeObserver().remove") == 2 and "body.getViewTreeObserver()" not in hv)
check("R-1331: a round that goes from the phones' room to the remote counts its questions anew", "if (remoteOn(chips)) offers(chips);" in src("AskActivity.java").split("private void start() {")[1].split("kind = ")[0])
check("R-1332: the pairs shown at the end keep the letters people answered with", "was[sh[k]] = k;" in src("EngineGameActivity.java") and "choice(tab(reveal ? was[k] : k), digits(b)" in src("EngineGameActivity.java"))

# 9: the room page
lob = base[base.index("protected final void drawPhoneLobby"):]
check("9: the lobby says it in two short lines on the code's own card («صوّروا الكود», «أو اكتب العنوان في المتصفح»: the approved drawing) with the ADDRESS under them, never wider than the card (shrunk to fit), Latin digits, the code inside it: no separate code box",
      'S.t("صوّروا الكود")' in lob and 'S.t("أو اكتب العنوان في المتصفح")' in lob and "while (us > 26 && measure(url, us) > w - 60) us -= 2;" in lob and "inCard(qr, addr, " in lob and "phones.code" not in lob and "codeBox" not in lob)
check("9: its words have their English", all(tsv.get(w) for w in ("صوّروا الكود", "أو اكتب العنوان في المتصفح")))

check("9: the Wi-Fi rule has a band of its own in both looks, with what to do when the page does not open, and all of it has its English",
      "lobbyWifi(scene.on());" in lob and all(f'S.t("{w}")' in lob and tsv.get(w) for w in ("كل الجوالات على نفس واي فاي التلفزيون", "كل الجوالات على نفس واي فاي التلفزيون", "ما فتحت الصفحة؟ طفّ بيانات الجوال والـVPN")))

# 10: the rows are never under the fold
su = base[base.index("protected final void setup("):base.index("private float chipRow")]
check("10, R-1460: a row of the setup page is 96 down to 76 px high and never less (his yes on the picture, 29 Dec 2026): eight rows stand above the start button, a ninth is one press down with the arrow that says so",
      "CHIP_WORD = 42, CHIP_ROW = 76;" in base and "float rowH = Math.min(96, Math.max(CHIP_ROW, (840 - y) / Math.max(1, n) - gap))" in su and "(int) ((840 - y) / step + 0.02f)" in su and 'centered("▼"' in su)
# the rows' height by the same arithmetic, for each game's setup (the rows each game really has are counted from its chips)
check("10: the gap of eight rows", "float y = 232, gap = Math.max(0, Math.min(8, (840 - y) / Math.max(1, n) - CHIP_ROW));" in su)
cr = base[base.index("private float chipRow("):base.index("protected final boolean keySetup(")]
check("R-1460: a choice's words are one size on every row of every game: neither the number of rows nor a long row makes them smaller; a long row slides", "float f = CHIP_WORD;" in cr and "f -= 2" not in cr and "fitLine(row.label, 44, labelW)" in cr and "for (GameChips.Row one : c.rows) labelW =" in su and "hgt * 0." not in cr and "if (total > avail) {" in cr)
def fits(n): y = 232; g = max(0, min(8, (840 - y) / n - 76)); h = min(96, max(76, (840 - y) / n - g)); return int((840 - y) / (h + g) + 0.02) >= n
counts = {}
for f in sorted(APP.glob("*Activity.java")):
    t = f.read_text(encoding="utf-8"); n = len(re.findall(r"chips\.add\(|\.add\(\"", t))
    if "extends GameActivity" in t: counts[f.name] = n
check("10: with the sound row and the phones row, a game's rows (counted from its chips.add calls) all fit: eight or fewer", all(fits(n + 2 if n else 2) for g, n in counts.items() if n + 2 <= 8 and g != "QuizActivity.java") and max(counts.values()) <= 9, counts)
qz = (APP / "QuizActivity.java").read_text(encoding="utf-8")   # «الأسرع» asks six things with phones; with one remote it also asks who plays, how many and the time: nine, and the ninth is one press down
check("10: «الأسرع» has nine rows, eight on the page, and the last is «الصوت»; with phones three of them only say what is true then", counts["QuizActivity.java"] == 5 and src("GameTurns.java").count('.add("') == 2 and fits(8) and not fits(9) and 'return new String[] {"who", "sides", "time"};' in qz and qz.index("modeChip(chips, 1);") < qz.index("remembered(soundChip(chips));"))

# the review of 23 December 2026 (R-657 to R-667)
keys = code(base).split("public boolean dispatchKeyEvent(KeyEvent e) {")[1].split("\n    }")[0]
check("a held OK or Back is one press: its repeats are swallowed before any screen gets them (the arrows go on repeating); Menu and a colour key the same",
      0 < keys.find("if ((ok || back) && e.getRepeatCount() > 0) return true;") < keys.find("if (howtoOpen) { howToKey(") and "ACTION_DOWN && e.getRepeatCount() == 0) {\n                if (howtoOpen) closeHowTo();" in keys and "if (e.getRepeatCount() > 0 && colourUsed == colour) return true;" in keys)
quiz = code(src("QuizActivity.java")); room_open = quiz.split("private void openRoom() {")[1].split("\n    }")[0]; shut = quiz.split("void closeRoom() {")[1].split("\n    }")[0]
check("«الأسرع» with one remote: what was asked is kept also when the round is left or goes to the phones, not only at the result",
      "protected void onPause() { homes.pause(); super.onPause(); asked(); }" in quiz and "if (turns != null) keep(); turns = null;" in room_open and "private void keep() { asked(); QuizBank.playing = false; }" in quiz)
check("a room is closed before its server, which goes by itself a moment later: the phones say «closed», not «your Wi-Fi»",
      "void close() { room.close(); server.stopSoon(); }" in src("PhonePlay.java") and 0 < shut.find("room.close();") < shut.find("server.stopSoon();"))
check("the lobby counts its ten minutes only while the TV does not show it", "phones.room.shown(true)" in base.split("protected void onResume()")[1].split("\n    }")[0] and "phones.room.shown(false)" in base.split("protected void onPause()")[1].split("\n    }")[0])
end = code(ch).split("protected void onEndRound() {")[1].split("\n")[0]
check("«بدون كلام»: «إنهاء الجولة» works on every screen of a round: before the clock and in it the turn ends, on the turn's result the game does",
      "if (game == null || !inPlay()) return; if (screen == Screen.TURN_END) { end(); return; } game.dropTurn(); turnEnded();" in end)
check("«الكلمة المخفية»: «إنهاء الجولة» on the board at the end goes to the result, not to the same board again",
      "protected void onEndRound() { if (screen == Screen.BOARD) { go(Screen.END); return; } if (game != null)" in code(src("LinkActivity.java")))
lk = code(src("LinkActivity.java"))
check("R-1327: «الكلمة المخفية»: from the remote to the phones while the key was on the TV: the captains are asked for only after they know the room, and a pause costs the clock nothing",
      "seen = 0; if (!paused && screen == Screen.KEY && (!onPhones() || caps.in(phones.room))) turn();" in lk)
check("R-1329: «الكلمة المخفية»: a word opened from a phone and the one the remote stands on both keep their card, and only fingers of phones that are awake are shown",
      "else if (here) { chosen = f; on = p; } else root.addView(f, p);" in lk and "if (chosen != null) root.addView(chosen, on);" in lk and "if (awake.contains(s)) r.add(s);" in lk)
check("«خمّن الكلمة»: a second «إدخال» from the phones within 1.5 s of the warning takes no try; the remote's still does",
      "if (k == Word5Keys.ENTER) { if (remote || !justWarned()) enterGuess(); return; }" in w5c and "maybe = game.typing(); maybeAt = System.currentTimeMillis();" in w5c and "WARN_MS = 1500" in w5c and "game.typing().equals(maybe) && System.currentTimeMillis() - maybeAt < WARN_MS" in w5c)
voice = src("ReciterVoice.java")
check("«من القارئ؟»: a clip that fails is tried once more after 2 s and only then given up (and deleted)", "if (gate.failed()) { h.removeCallbacks(again); h.postDelayed(again, RETRY_MS); return; } broken = true;" in voice and "RETRY_MS = 2000" in voice)
pk = src("games/reciter/ReciterPack.java")
check("R-1939: «من القارئ؟»: a player that is still getting ready is not asked how long its clip is (error -38 threw a good clip away), and what 4.4 called bad has a second chance",
      voice.index("if (mp == null || mp != ready) return 0;") < voice.index("mp.getDuration()") and "ready = p; m.start();" in voice and "mp = ready = null;" in voice and 'case "bad2": ids(bad' in pk and '\\nbad2:"' in pk and 'case "bad":' not in pk)
ca = src("ClosestActivity.java")
check("R-1940: «أقرب رقم»: two who are equally near are both named, each team once; «سباق الحساب» tells the phone what to do in the TV's one language",
      'S.t("الأقرب: %s", nearest(f))' in ca and "!v.contains(names[side(p)])" in ca and "game.gained(p) == top" in ca and "said(seat, en ? q.en : q.ar)" in src("MathActivity.java"))

qg = code(src("QuizGamesActivity.java"))
check("R-1342: the games page is built again when the language changed behind it: its sides follow the words", "super.onResume(); if (rtl != Dir.rtl()) { recreate(); return; }" in qg and "rtl = Dir.rtl(); root.setLayoutDirection(Dir.layout());" in qg)
nu = src("NumbersActivity.java"); big = re.search(r'"باقي %s", num\(left\)\), 170, 90,.*?110, (\d+), 1000, 340\)', nu); under = re.search(r'"أجوبة وتطلع النسبة"\), 44, .*?110, (\d+), 900, 70\)', nu)
# in our display font at 170 the line is 213 high, its letters stand on 170 of them and the tails of «ق» and «ي» go 80 below
check("R-1343: the numbers of the home: the big «باقي ٢٠» ends above the line below it", big and under and int(big.group(1)) + (340 - 213) / 2 + 170 + 80 < int(under.group(1)))

print("failed" if failed else "ok"); sys.exit(1 if failed else 0)
