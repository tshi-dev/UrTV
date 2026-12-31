#!/usr/bin/env python3
"""The play modes of every game (docs/games/PLAY-MODES.md, the owner's rule of 1 Dec 2026): every game can be played with phones (the QR room); the
lobby's «نلعب بالريموت» is there only for a game that can really be played with one remote; a game where a player holds a secret (a word, a role, a hand,
who wrote what) puts it on that player's own phone only, never on the TV, and with one remote passes it round behind «غطّوا عيونكم» or a cover.
One check per game and mode, by the source (the rules of GameRegistry.remote / secret run on a JVM in tests/GamesKitTest.java), and the table of the doc
is the registry's. No Android needed."""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n):
    """a screen's source; a question game's with the screens it is built on (AskActivity, PickActivity, PartyActivity)"""
    t = (APP / n).read_text(encoding="utf-8"); m = re.search(r"class \w+ extends (AskActivity|PickActivity|PartyActivity)\b", t)
    return t + (src(m.group(1) + ".java") if m else "")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
def strings(name, text):
    m = re.search(r"static final String\[\] " + name + r" = \{([^}]*)\};", text)
    return re.findall(r'"([^"]+)"', m.group(1)) if m else []

reg = src("GameRegistry.java")
games = [(m.group(1), m.group(2), m.group(3), m.group(4) == "true") for m in re.finditer(r'new Game\("([^"]+)", "([^"]+)", "[^"]*", "(\w+)", (true|false), (?:true|false)\)', reg)]
phone_list, remote_way, secret = strings("PHONE_GAMES", reg), strings("REMOTE_WAY", reg), strings("SECRET", reg)
check("the registry is read: 23 rows (22 games and «حزم المحتوى»)", len(games) == 23 and games[-1][0] == "packs", [g[0] for g in games])
GAMES = [g for g in games if g[0] != "packs"]
def remote(gid, phones_only): return gid in remote_way if phones_only else gid in phone_list   # GameRegistry.remote, the same rule

# what keeps each secret safe, by game: the phone road (the player's own seat only) and, where there is one, the remote road
SECRET_PHONE = {
    "odd-one": ("OddOneActivity.java", ["phones.room.card(p, GamePhoneRoom.HOLD, names[p], secretWord(p)", 'S.t("شوفوا كلماتكم في جوالاتكم")']),
    "charades": ("CharadesActivity.java", ['phones.room.card(actor, GamePhoneRoom.SECRET, S.p("الكلمة لك وحدك"), game.word.text(en)', "if (onPhones()) return; game.peek();"]),
    "domino": ("DominoActivity.java", ["phones.room.card(i, GamePhoneRoom.TILES,", "// the hands are on the phones, never on the TV"]),
    "forehead": ("ForeheadActivity.java", ["phones.room.card(seat, GamePhoneRoom.TILT, phoneTurn(), game.word", 'S.t("الكلمة على الجوال فقط")']),
    "liar": ("LiarActivity.java", ['if (!game.isTeller(i)) phones.room.hold(i,', 'else phones.room.card(i, GamePhoneRoom.SECRET, names[i], game.liarIs(i) ? S.p("اكذب: ألّف قصة") : S.p("احكِ قصة حقيقية")']),
    "link": ("LinkActivity.java", ["phones.room.card(s, GamePhoneRoom.KEY, S.both(() -> colour(team)), game.keyString()", "if (s == captains[team - 1])"]),
    "night": ("NightActivity.java", ["cards[p] = phones.room.card(p, GamePhoneRoom.HOLD, names[p], word,", "secret(i, roleWord(i), roleNote(i),"]),
    "draw": ("DrawActivity.java", ["if (i == d) phones.room.card(i, GamePhoneRoom.DRAW, S.p(\"ارسم\"), w.text(en)"]),
    "penalty": ("PenaltyActivity.java", ["cards[s] = phones.room.card(now[s], GamePhoneRoom.PICK,", 'S.t("اختاروا من جوالاتكم")', "game.choose(s, p)) taken(s)"]),   # what was chosen: only in the rules (penalty_test.py, PenaltyRoomTest.java)
    "author": ("AuthorActivity.java", ['S.p("اكتب إجابة قصيرة، ولا أحد يعرف أنها لك")', 'S.p("الإجابة لك؟ اختر أي اسم، وما ينحسب")']),
}
SECRET_REMOTE = {
    "odd-one": ("OddOneActivity.java", ['handOver(names[p], w == null ? S.t("أنت برا السالفة") : w.text(en)']),
    "charades": ("CharadesActivity.java", ["S.t(\"اللي عليه الدور\") : names[team], g.word.text(en)", "game.coverNext = !onPhones();"]),
    "domino": ("DominoActivity.java", ['S.t("الباقين: غطّوا عيونكم")', "if (st == DominoTable.State.HANDOVER) {   // no hand on the screen until its owner says so"]),
    "forehead": ("ForeheadActivity.java", ['putExtra("behind", true)']),   # the word is on the TV for the describers, the guesser's back is to it
    "liar": ("LiarActivity.java", ["handOver(names[p], game.liarIs(p) ?"]),
    "link": ("LinkActivity.java", ['handOver(together() ? S.t("الكابتن")', 'S.t("كابتن %s", t), null, null, () ->', "if (screen == Screen.KEY) { if (age() >= KEY_MS) turn(); return; }", "if (!paused && screen == Screen.KEY && (!onPhones() || caps.in(phones.room))) turn();", "case KEY:\n                if (back) turn();"]),
    "penalty": ("PenaltyActivity.java", ['S.t("غطّوا الريموت بيدكم")', "else go(Screen.CHOOSE);   // the same for every key"]),   # the secret is a key, not a word: the hand covers it, the TV shows nothing of it
}

for gid, name, act, phones_only in GAMES:
    a = src(act + ".java"); ca = code(a)
    # phones: every game; its phone room is the lobby of the kit (QuizActivity has its own room)
    room = "drawPhoneLobby(" in ca and "openPhones()" in ca and "takeSeats(" in ca if gid != "quiz" else "openRoom()" in ca and "drawLobby()" in ca
    check(f"{gid} ({name}): can be played with phones (in PHONE_GAMES, opens the QR room)", gid in phone_list and room)
    # the remote: «نلعب بالريموت» in the room iff the game can be played with one remote
    rem = remote(gid, phones_only)
    has_way = "protected Runnable remoteWay()" in ca
    check(f"{gid} ({name}): «نلعب بالريموت» {'shows' if rem else 'does not show'} in its room (remoteWay {'overridden' if rem else 'left null'})", has_way == rem and (not rem or "lobbyChips()" in ca))
    if rem and phones_only:
        check(f"{gid} ({name}): the party game asks «كيف تلعبون؟» with «جوالات» first, and «ريموت واحد» takes its remote road", "modeChip(chips, 1);" in ca and "remoteOn(chips)" in ca)
    elif rem:
        check(f"{gid} ({name}): the older game asks «كيف تلعبون؟» («ريموت واحد» first) and its start opens the room only on «جوالات»", "modeChip(chips);" in ca and 'chips.picked("phones") == 1' in ca and "closePhones();" in ca)
    # the secret: on the player's own phone; with one remote, behind the hand-over or a cover; a secret game with no safe remote way has none
    if gid in secret:
        f, need = SECRET_PHONE[gid]; t = src(f)
        check(f"{gid} ({name}): its secret goes to the player's own phone only (a card for that seat), the TV says to look at the phone", all(n in t for n in need), [n for n in need if n not in t])
        if rem:
            f, need = SECRET_REMOTE[gid]; t = src(f)
            check(f"{gid} ({name}): with one remote the secret goes round behind «غطّوا عيونكم» or a cover", all(n in t for n in need), [n for n in need if n not in t])
        else:
            check(f"{gid} ({name}): a secret game with no safe remote way stays phones only", phones_only and gid not in remote_way)
check("every secret game is known here, and every game this file knows of is a secret game", set(secret) == set(SECRET_PHONE) and set(SECRET_REMOTE) <= set(secret))
check("most games can be played with one remote", sum(remote(g, p) for g, _, _, p in GAMES) * 2 > len(GAMES))

# the phone room's way out: the button follows remoteWay (no list of its own), and the kit's hand-over is the one cover for a secret on the TV
base = src("GameActivity.java")
check("the room shows «نلعب بالريموت» only when the game has a remote way, and OK on it takes that way",
      "boolean can = missing <= 0, way = remoteWay() != null;" in base and 'if (way) root.addView(pill(S.t("نلعب بالريموت")' in base and "Runnable go = remoteWay();" in base and "protected Runnable remoteWay() { return null; }" in base)
check("the switch while playing (the owner, 23 Dec 2026): the pause card has «كمّلوا بالريموت» / «كمّلوا بالجوالات» only for a game that has the other way, says whether the points stay, and remembers the choice",
      ": otherWay() == null ? new int[] {GO_ON, END_ROUND, HOME} : new int[] {GO_ON, SWITCH, END_ROUND, HOME}" in base and 'onPhonesNow() ? S.t("كمّلوا بالريموت") : S.t("كمّلوا بالجوالات")' in base and 'S.t("بنفس النقاط") : S.t("الجولة تبدأ من جديد")' in base
      and "private Runnable otherWay() { return onPhonesNow() ? remoteWay() : phonesWay(); }" in base and "protected boolean onPhonesNow() { return phones != null; }" in base and "phonesPicked(toPhones ? 1 : 0)" in base and base.count("phonesPicked(") >= 5)
check("no dead end: with every phone out of a round (all left, or silent for a minute) the pause card opens by itself on «كمّلوا بالريموت», and closes by itself when a phone is back; no network leaves the round as it is",
      "in[0] == 0 || now - goneAt >= GONE_MS" in base and "new int[] {phones.room.active()," in base and "gone = true; openPause(); pauseSel = none || otherWay() == null ? 0 : 1; redraw();" in base and "if (gone && pauseCard && !howtoOpen) closePause();" in base and "if (toPhones && QuizActivity.lanAddress() == null)" in base)
check("a remote screen that is a page of its own («على جبيني» behind the back) goes back to its game's phone room",
      all('putExtra("room", true)' in src(f) and "protected Runnable phonesWay()" in src(f) for f in ("CharadesActivity.java",)) and 'getBooleanExtra("room", false)' in base)
check("the engine games (from the release file) are played with phones only: no remote way, the room as every game",
      "protected Runnable remoteWay()" not in src("EngineGameActivity.java") and "drawPhoneLobby(" in src("EngineGameActivity.java"))
ask, turns = src("AskActivity.java"), src("GameTurns.java")
check("the question games with one remote: the question belongs to one side, OK marks and OK again confirms, nothing opens over the question, the time only tells (GameTurns, the same one «الأسرع» uses)",
      "new GameTurns(this," in ask and "new GameTurns(this," in src("QuizActivity.java") and "if (marked != sel) { marked = sel; a.redraw(); return; }" in turns and "if (g.answer(sel))" in turns and "g.leftMs() == 0) { rang = true; a.play(QuizSound.LOW); }" in turns)
check("the question games with phones: one phone is enough, a phone that left is not waited for, alone the best result is kept",
      "takeSeats(1, most()," in ask and "drawPhoneLobby(1, most())" in ask and "game.gave(p) || phones.room.left(p)" in ask and "alone() && whole && before == 0) more = bestLine(" in ask)

# the doc's table is the registry's
doc = (ROOT / "docs/games/PLAY-MODES.md").read_text(encoding="utf-8")
rows = {}
for line in doc.splitlines():
    m = re.match(r"\|\s*`([a-z0-9-]+)`\s*\|[^|]*\|\s*(نعم|لا)\s*\|\s*(نعم|لا)\s*\|\s*(نعم|لا)\s*\|", line)
    if m: rows[m.group(1)] = (m.group(2) == "نعم", m.group(3) == "نعم", m.group(4) == "نعم")
want = {g: (remote(g, p), g in phone_list, g in secret) for g, _, _, p in GAMES}
check("docs/games/PLAY-MODES.md: one row per game, its remote / phones / secret columns as the registry says", rows == want, {k: (rows.get(k), v) for k, v in want.items() if rows.get(k) != v})
# the review of 23 December 2026
join = base.split("private void keyJoining(")[1].split("\n    }")[0]
check("«نلعب بالريموت» in the room that opened over a paused remote round only goes back to that round: nothing is switched (the choice games crashed there)", "if (lobbyBtn == 1) { leaveRoom(); closePhones(); closePause(); return; }" in join and "onRemote()" not in join)
check("every phone left: the card has no «متابعة» and Back stays on it, until a phone comes back; phones that are only silent keep both", "none ? new int[] {SWITCH, END_ROUND, HOME} :" in base and "if (back) { if (!none) closePause(); return; }" in base and "if (none != (in[0] == 0)) { none = !none;" in base)
check("a game with phones only («الذيب بيننا», «من كاتبها؟», «ارسم وخمّن», the engine's) stops too when nobody is there: the same card, whose rows without a remote are «إنهاء الجولة» and «الرئيسية»",
      "int[] in = !(inPlay() || gone) ? null : phonesHere();" in base and "none && otherWay() == null ? new int[] {END_ROUND, HOME} :" in base)
again = {f: src(f + ".java") for f in ("AskActivity", "LiarActivity", "LinkActivity", "AuthorActivity", "DrawActivity", "GuessActivity", "ForeheadActivity", "EngineGameActivity", "DominoActivity", "Word5Activity", "CharadesActivity")}
def begins(t):
    st = code(t).split("private void start() {")[1].split("\n    }")[0]; here = min((st.find(w) for w in ("samePeople()", "allHere()") if w in st), default=-1)
    return here >= 0 and "closePhones(); if (" in st[here:]   # asked before the room is closed
check("«العب من جديد» in every game starts at once with the same phones when all are here; the room closes only after that was asked", all(begins(t) for t in again.values()), [f for f, t in again.items() if not begins(t)])
check("one way to ask whether the people of the last round are all still here (allHere), for «العب من جديد»", "if (!phones.room.connected(i)) return false;" in base.split("protected final boolean allHere()")[1].split("\n    }")[0])
check("the TV's networks are asked once when a room opens, not at every drawing of it", "onCable()" not in base.split("private void lobbyWifi(")[1].split("\n    }")[0] and "cable = QuizActivity.onCable();" in base)
print("failed" if failed else "ok"); sys.exit(1 if failed else 0)
