#!/usr/bin/env python3
"""The games for two people (4.5, docs/GAMES-NEW.md): the rules of the two-person forms of «ارسم وخمّن» and «واحد يكذب» on a plain JVM (tests/PairGamesTest.java), and the pins: the number of people
decides the form by itself, nothing is asked, and three to ten play with the rules they had."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"; G = APP / "games"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
if not shutil.which("javac"): print("SKIP: no javac"); sys.exit(1)
ENGINES = [G / "draw/DrawPair.java", G / "draw/DrawGame.java", G / "guess/GuessGame.java", G / "liar/LiarPair.java", G / "liar/LiarGame.java", G / "author/AuthorGame.java", APP / "MiniJson.java", APP / "GameBundle.java"]
with tempfile.TemporaryDirectory() as t:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, *map(str, [e for e in ENGINES if e.exists()]), str(ROOT / "tests/PairGamesTest.java")], capture_output=True, text=True)
    check("the rules for two compile on a plain JVM (no Android)", c.returncode == 0, c.stderr[-500:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.PairGamesTest", str(ROOT / "assets/games/liar.gb")], capture_output=True, text=True)
        for l in r.stdout.splitlines():
            if l.startswith(("PASS", "FAIL")): print(l); failed += l.startswith("FAIL")
        check("the JVM test ran to the end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-400:])
draw, liar, reg = src("DrawActivity.java"), src("LiarActivity.java"), src("GameRegistry.java")
check("the games page and «وش نلعب؟» offer both from two people; «الذيب بيننا», «من كاتبها؟» and «واحد مو معنا» stay from three",
      'case "link": case "draw": case "liar": return new int[] {2, 10};' in reg and 'case "odd-one": case "author": case "night": return new int[] {3, 10};' in reg)
check("two phones are the whole question: the lobby starts from two, exactly two play the form for two, more play the old one",
      "drawPhoneLobby(DrawPair.PLAYERS, DrawGame.MAX_PLAYERS)" in draw and "takeSeats(DrawPair.PLAYERS, DrawGame.MAX_PLAYERS," in draw and "if (in.length == DrawPair.PLAYERS) { two = new DrawPair(" in draw
      and "drawPhoneLobby(LiarPair.PLAYERS, LiarGame.MAX_PLAYERS)" in liar and "takeSeats(LiarPair.PLAYERS, LiarGame.MAX_PLAYERS," in liar and "pair = names.length == LiarPair.PLAYERS;" in liar and "if (pair) { two = new LiarPair(" in liar)
check("no new row for it: the rows are the ones there were", re.findall(r'\.add\("(\w+)"', draw) == ["turns", "time", "kids"] and re.findall(r'\.add\("(\w+)"', liar) == ["people", "rounds", "time", "kids"], (re.findall(r'\.add\("(\w+)"', draw), re.findall(r'\.add\("(\w+)"', liar)))
check("the row «اللاعبين» of «واحد يكذب» begins with 2 now, still starts on 4, and whoever had picked 6 before the update still has 6 (the old key is read one place on)",
      'S.t("اللاعبين"), ps, 2)' in liar and 'kv.matches("players=[0-7]")' in liar and "kv.charAt(8) - '0' + 1" in liar and "LiarPair.PLAYERS + chips.picked(\"people\")" in liar)
two = draw[draw.index("---- two people"):draw.index("@Override protected void onTick")]
check("draw for two: a guess that came in the last moment is read before the time is over or the word changes (R-1607)", two.index("if (twoRead()") < two.index("age >= roundMs") and "else if (onPhones() && !twoRead()) twoNext(" in draw)
check("draw for two: a word that came right in the last moment is the one the TV shows, no new one is dealt after the time", "if (!two.another() || roundMs > 0 && age() >= roundMs) twoReveal();" in two)
check("draw for two: the word is on the TV only when the turn is over", "word()" not in two[two.index("private void drawTwo"):two.index('hints(S.t("اختيار"), two.lastWord() ?')])
check("R-1849: draw for two: on the last word of a turn with no time OK is «اكشف الكلمة», it brings no other word; and the count on the phone is in the phone's own digits",
      'two.lastWord() ? S.t("اكشف الكلمة") : S.t("كلمة ثانية")' in two and 'S.p("كلمات عرفتوها: %s", phoneNum(two.known))' in two)
check("draw for two: a game that was cut short, or that one phone left, is not a result to keep", "two.finish(); twoEnd(false)" in two and "two.finish(); twoEnd(false)" in draw[draw.index("onEndRound"):draw.index("onEndRound") + 120])
duo = liar[liar.index("---- two people"):liar.index("@Override protected void onTick")]
check("liar for two: which story is made up is never on the TV before the answer: the rules give -1 until then, and with one remote it is chosen behind the hand-over", "return phase == Phase.REVEAL ? invented : -1" in (G / "liar/LiarPair.java").read_text(encoding="utf-8") and "handOver(names[two.teller()], null, null," in duo)
tick = duo[duo.index("private void twoTick()"):duo.index("private void twoKey(")]
check("R-1845: liar for two: a phone that left is seen on every screen, also while the stories are told", 0 < tick.index("if (onPhones() && (away(0) || away(1))) { two.finish(); over(); return; }") < tick.index("if (screen == Screen.TELL)"))
check("R-1845: liar for two: while the secret is chosen only the phone that chooses counts: silent for a minute, the card with «كمّلوا بالريموت» comes by itself, and goes when the phone is back (GameActivity.anyPhone)",
      "@Override protected int[] phonesHere() { int[] in = super.phonesHere(); if (in != null && two != null && screen == Screen.DEAL && !phones.room.connected(two.teller())) in[1] = 0; return in; }" in duo)
check("R-1845: liar for two: from the remote to the phones in the middle of the guess: its time starts then", "else if (screen == Screen.VOTE) { mark(); twoGuessCards(); }" in liar)
ask = src("AskActivity.java")
check("R-1846: «أقرب رقم»: two who are as near are both named, on the plain line; one person's block with their face is only for one", "String level = reveal && f >= 0 ? level(f) : null;" in ask and 'if (level != null) head = S.t("الأقرب: %s", level);' in ask
      and "if (f >= 0 && level == null && rightOrWrong()" in ask and "else if (f >= 0 && level == null && !alone())" in ask)
check("R-1846: only the nearest number can be level (the quickest answer is one person's), and a team is named once", "if (rightOrWrong() || alone()) return null;" in ask and "game.gained(p) == game.gained(f) && !v.contains(names[side(p)])" in ask and "return v.size() < 2 ? null" in ask)
for n in ("QuranReciterActivity.java", "WhoSaidActivity.java", "DominoActivity.java"):
    v = src(n); check(f"R-1848: {n}: level at the end is level on the phones as on the TV, never «أنت الأول» for both", len(re.findall(r'score\.rank\((?:s|i)\) == 1 && !score\.nobody\(\) \? score\.tie\(\) \? S\.p\("تعادل في المركز الأول"\) : ', v)) == 1)
check("«طريقة اللعب» puts the form for two aside while it shows a round, and back", "two = null; game = new DrawGame(3, 1)" in draw and "two = pair;" in draw and "two = null; tellMs = 60_000" in liar and "two = pair;" in liar)
check("neutral words: nobody is «نورة تسأل» or «كشفتها»: the TV does not know who is a man and who is a woman", not re.search("تسأل وتخمّن|كشفتها|ولها نقط|وله نقط", draw + liar))
print("OK" if not failed else f"{failed} FAILED"); sys.exit(1 if failed else 0)
