#!/usr/bin/env python3
"""«الكلمة المخفية» (R-1290 to R-1299): its rules, the clue's check, the fingers and the captains on a plain JVM with the bundled words (tests/LinkRulesTest.java), what no word may be, and what the
screen and the phones may show. The phones' page is tests/link_phone_page.test.mjs. Run: python3 tests/link_rules_test.py"""
import json, pathlib, re, shutil, subprocess, sys, tempfile, unicodedata
ROOT = pathlib.Path(__file__).resolve().parent.parent; APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"; G = APP / "games/link"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
if not shutil.which("javac"): print("SKIP: no javac"); sys.exit(1)
DUMP = """package sa.urtv.screensaver; public class LinkDump { public static void main(String[] a) throws Exception { java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
 o.print(new String(GameBundle.open("link", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[0]))), "UTF-8")); } }"""
with tempfile.TemporaryDirectory() as t:
    (pathlib.Path(t) / "LinkDump.java").write_text(DUMP, encoding="utf-8")
    srcs = [G / "LinkGame.java", G / "LinkClue.java", G / "LinkPicks.java", *(APP / f"{n}.java" for n in ("LinkCaptains", "PhoneRoom", "GamePhoneRoom", "FirstPress", "PhoneTurn", "GamePeople", "QuizRoom", "DigitsText", "GameBundle", "MiniJson")), ROOT / "tests/LinkRulesTest.java", pathlib.Path(t) / "LinkDump.java"]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", t, *map(str, srcs)], capture_output=True, text=True); check("the rules compile without Android", c.returncode == 0, c.stderr[-600:])
    if c.returncode: sys.exit(1)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", t, "sa.urtv.screensaver.LinkRulesTest", str(ROOT / "assets/games/link.gb")], capture_output=True, text=True)
    for l in r.stdout.splitlines():
        if l.startswith(("PASS", "FAIL")): print(l); failed += l.startswith("FAIL")
    check("the JVM test ran to the end", r.stdout.strip().endswith(("OK", "failed")), r.stderr[-500:])
    words = json.loads(subprocess.run(["java", "-cp", t, "sa.urtv.screensaver.LinkDump", str(ROOT / "assets/games/link.gb")], capture_output=True).stdout.decode())["words"]

def plain(s):
    s = re.sub("[\u0300-\u036F\u064B-\u065F\u0670\u0640]", "", unicodedata.normalize("NFKD", s)); return re.sub("[أإآٱ]", "ا", s).lower()
flat = [(plain(w[0]), plain(w[1])) for w in words]
src = (ROOT / "games/check_words.py").read_text(encoding="utf-8"); names = re.compile(re.search(r'NAMES = re\.compile\(r"([^"]+)"', src).group(1), re.I)
NEVER = {"holy": "الله قران ايه سوره صلاه مسجد كعبه مكه نبي رسول اسلام مسلم حج عمره جنه جهنم ملاك شيطان دعاء امام مصحف منبر", "not ours": "كريسماس بابا نويل صليب كنيسه خنزير خمر نبيذ بيره ويسكي سيجاره قمار", "rude or sad": "موت قبر قتل سلاح مسدس رصاصه حرب سجن مخدرات"}
bad = [(k, a) for k, v in NEVER.items() for a, _ in flat if a.replace("ة", "ه") in v.split()] + [(a, e) for a, e in flat if names.search(a) or names.search(e) or re.search(r"christ|santa|xmas|snowman|jingle|\bpork\b|\bwine\b|\bbeer\b|\bgod\b", e)]
check("words: nothing holy, no Palestine or Israel, no Christmas, nothing rude", not bad, bad)
check("words: every one has Arabic letters and an English word; no digits, no quote marks", all(re.fullmatch(r"[\u0621-\u0652 ]+", w[0]) and re.fullmatch(r"[A-Za-z' -]+", w[1]) for w in words), [w for w in words if not (re.fullmatch(r"[\u0621-\u0652 ]+", w[0]) and re.fullmatch(r"[A-Za-z' -]+", w[1]))])

lk = (APP / "LinkActivity.java").read_text(encoding="utf-8"); tb = (APP / "LinkTable.java").read_text(encoding="utf-8"); page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
draw = lk[lk.index("protected void draw() {"):lk.index("private void play()")]
check("the TV draws the whole key on two screens only: the captain's (one remote) and the end; and its stand is closed while anybody plays",
      len(re.findall(r"\bboard\(true\)", lk)) == 2 and "case KEY:\n                board(true);" in draw and "board(true);" in lk[lk.index("private void finished()"):lk.index("private void black()")] and "table.key(key ? game.key : null," in lk)
send = lk[lk.index("private void sendCards() {"):lk.index("private String table(int team)")]
check("the key string goes to the captain's phone and nowhere else; the others get what is open", lk.count("game.keyString()") == 1 and "if (s == captains[team - 1])" in send and "GamePhoneRoom.KEY, S.both(() -> colour(team)), game.keyString()" in send and "game.openString()" in lk[lk.index("private String table("):lk.index("private String marks(")] and "game.key" not in lk[lk.index("private String table("):lk.index("private boolean agree()")])
check("whoever saw the key never points, on their phone or in the count", "!caps.knows(s)" in lk[lk.index("private List<Integer> guessers()"):].split("\n")[0] and send.index("caps.knows(s)) phones.room.hold(") < send.index("GamePhoneRoom.KEYS"))
check("its three pictures still come once by themselves: «ابدأ» marks the game's own id (keySetup), so they are kept under another name", 'TAUGHT = "link.pictures"' in lk and "GamePrefs.learnt(this, TAUGHT)" in lk and "GamePrefs.setLearnt(this, TAUGHT)" in lk and "learnt(this, id())" not in lk)
check("one remote: the key hides by itself after a minute, behind a pause, and with «رجوع»", "if (screen == Screen.KEY) { if (age() >= KEY_MS) turn(); return; }" in lk and "if (!paused && screen == Screen.KEY && (!onPhones() || caps.in(phones.room))) turn();" in lk and "case KEY:\n                if (back) turn();" in lk)
check("the captains change with every board, and the team that starts too", "caps.round(nth, names.length); deal(first);" in lk and "first = game.other(game.starter)" in lk and "nth++;" in lk)
check("colours are never alone: every kind has a mark on the TV's cards and on the phone", all(s in tb for s in ("kind == LinkGame.TEAM1", "kind == LinkGame.TEAM2", "kind == LinkGame.END")) and "mk(k)" in page and "mk(String(x.lk))" in page)
check("nothing of anybody else's game: no name of it in the code, the words' notes or the page", not re.search(r"code\s*names?\b|كود\s*نيم", "\n".join(p.read_text(encoding="utf-8") for p in [*G.glob("*.java"), *APP.glob("Link*.java"), ROOT / "assets/quiz/game.html"]), re.I))
turn = (APP / "TeamTurnView.java").read_text(encoding="utf-8")
steps = re.findall(r'\.replace\("([^"]+)", "([^"]+)"\)', turn[turn.index("static String to("):].split("\n")[0])
def to(name):
    s = "السؤال لـ " + name
    for x, y in steps: s = s.replace(x, y)
    return s
check("«لـ» is joined to a name as people write it (R-1297), and the winner's line has none: it reads right with a man, a woman and a team (R-1432)", [to(n) for n in ("الصقور", "النجوم", "الليث", "فريق النخيل", "خالد")] == ["السؤال للصقور", "السؤال للنجوم", "السؤال لليث", "السؤال لفريق النخيل", "السؤال لـ خالد"]
      and lk.count('TeamTurnView.to(S.n("الفوز من نصيب %s")') == 2 and not [f.name for f in APP.glob("*.java") if "الفوز لـ" in f.read_text(encoding="utf-8")], steps)
check("two phones never stand in a lobby that asks for four: the room starts from two, and what was picked is not touched (R-1840)", "drawPhoneLobby(LinkGame.MIN_TOGETHER, LinkGame.MAX_PLAYERS)" in draw and "takeSeats(LinkGame.MIN_TOGETHER, LinkGame.MAX_PLAYERS" in lk
      and 'few = LinkGame.tooFew(chips.picked("kind") == 0, phones.room.count());' in lk and "few && screen != Screen.SETUP" in lk and "few &= screen == Screen.END;" in lk)
print("OK" if not failed else f"{failed} failed"); sys.exit(1 if failed else 0)
