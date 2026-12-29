#!/usr/bin/env python3
"""«من قالها؟» (docs/GAMES-WHO-SAID.md): the bundled bank as the TV reads it and how the questions are dealt, on a plain JVM (tests/WhoSaidTest.java); the pins of the respect rules on the screen: names only, no mark
and no sound of a mistake over a name; the sources stand in the docs and not in the app. Needs javac (exit 1 without, so CI notices)."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
BANK = ROOT / "assets/games/who-said.gb"
sys.path.insert(0, str(ROOT / "games/tools"))
import build_who_said as b
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)

raw = BANK.read_bytes()
check(f"the bank is a small bundle: {len(raw)} bytes (under 40 KB), no readable Arabic, no JSON", len(raw) < 40_000 and raw[:3] == b"GB1" and "الملك".encode() not in raw)
act, base, view = code(src("WhoSaidActivity.java")), code(src("ChoiceActivity.java")), code(src("TeamTurnView.java"))
check("names only: the characters on the screen are the players'; nothing is drawn for who said it", "scene.man(" not in act and "scene.art(" not in act and "Bitmap" not in act)
check("over a name there is no sad sound, no joke and no mark of a mistake: the one sound is for a right answer, the faces are calm, the head says whose words they are whatever was answered",
      "QuizSound.LOW" not in act and "if (ok) play(QuizSound.CHIME);" in act and not re.search(r"GamePeople\.(LOST|WINK|THINK)|STAMP_WRONG|L\.pink|ما صابت|غلط|خطأ", act) and act.count("S.tv(TOLD[q.item.ask])") == 2
      and not re.search(r"GamePeople\.(LOST|WINK|WON)", view + base))
check("each kind has its own question and its own word over the answer; a proverb never says «قالها» alone", 'S.n("من قالها؟"), S.n("من قائل البيت؟"), S.n("من قالها أول؟"), S.n("من كتب الكلمات؟"), S.n("من كتبها؟")' in act and 'S.n("قالها"), S.n("قائل البيت"), S.n("يقال إن أول من قالها"), S.n("كتب الكلمات"), S.n("كتبها")' in act)
check("the same card for every phone, and the choice stays lit until the answer", act.count("\\\"pk\\\":1") == 1 and "GamePhoneRoom.SAY, words(), S.both(() -> asked())," in act)
check("the round goes on from the phones to the remote and back with its points", "protected int[] goesOnWith(boolean toPhones)" in act and "protected void onSwitched(String[] seats)" in act and act.count("score.points,") == 2)
check("what was asked is remembered whole, not only the last hundred", "GamePrefs.remember(this, id(), Collections.singletonList(q.item.id), bank.size());" in act)
check("nothing is fetched and nothing of the players is kept but the best result of someone alone", not re.search(r"Net\.|DataHost|http|GameData\.refresh", act) and act.count("keepBest(") == 1 and base.count("bestLine(") == 1)

doc = (ROOT / "docs/games/WHO-SAID-SOURCES.md").read_text(encoding="utf-8")
ids = re.findall(r"^\| `([0-9a-f]{8})` \| (\w+) \| <https://[^>]+> \|$", doc, re.M)
check(f"every item has its source in docs/games/WHO-SAID-SOURCES.md ({len(ids)}), by its id: the words are not in the open", len(ids) >= 60 and len({i for i, _ in ids}) == len(ids))
x = {"q": "كلمة للتجربة", "a": "اسم", "w": ["ثان", "ثالث", "رابع"], "k": "world", "about": "من كتابه", "src": "https://example.com"}
check("the builder: how an item is asked, an id that does not change with the marks, and what it refuses", b.ask(x) == b.WROTE and b.ask({**x, "k": "proverb"}) == b.FIRST and b.ask({**x, "k": "saudi", "about": "أغنية وطنية"}) == b.LYRICS and b.ask({**x, "k": "saudi", "q": "ا / ب"}) == b.VERSE
      and b.ident("أنا أخو نورة") == b.ident("انا اخو نُورة") and b.problems([x]) == [] and all(b.problems([{**x, **y}]) for y in ({"w": ["اسم", "ثان", "ثالث"]}, {"src": ""}, {"q": "ا" * 101}, {"q": "ا · ب"})) and b.problems([x, x]))

choice = src("ChoiceActivity.java")
check("«العب من جديد» starts at once only when every phone is still here, else the room opens anew", "if (allHere()) { beginPhones(phones.room.names()" in act and "closePhones(); if (openPhones())" in act and "Phase.PLAY) { beginPhones" not in act)
check("a switch keeps the count of the whole round («السؤال ٦ من ١٠», the best result), and the phones that came in after the last answer get the result", "num(number()), num(total)" in act and "toTurns(new TeamTurns(n, Math.max(" in act and "over() + (done ? 1 : 0));" in act and "total = over + t.total();" in choice and act.index("toPhones(new PhoneChoice(seats.length") < act.index("if (more == 0) { toEnd(); return; }"))
check("a draw goes on on the phones with its extra question, for the tied only", "turns.forAll()" in act and "boolean[] drawn = turns.drawn();" in act and "game.drawn = drawn;" in act)
check("«+٣» beside a name keeps its sign on the left", '" \\u2066+" + num(game.gained[i]) + "\\u2069"' in choice)

if not shutil.which("javac"):
    print("SKIP who-said: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    files = [APP / n for n in ("GameBundle.java", "MiniJson.java", "games/remote/PhoneChoice.java", "games/whosaid/WhoSaidGame.java")] + [ROOT / "tests/WhoSaidTest.java"]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *map(str, files)], capture_output=True, text=True)
    check("the rules compile on a plain JVM", c.returncode == 0, c.stderr[-1500:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.WhoSaidTest", str(BANK)], capture_output=True, text=True, timeout=120)
        print(r.stdout.strip()); failed += len(re.findall(r"^FAIL", r.stdout, re.M))
        m = re.search(r"\((\d+) items\)", r.stdout); check("the sources and the bank hold the same number", m and int(m.group(1)) == len(ids))
        check("the rules ran to the end", "ALL OK" in r.stdout or failed, r.stderr[-1500:])
lob = (APP / "ChoiceActivity.java").read_text(encoding="utf-8"); wide = re.search(r"float w = scene\.on\(\) \? (\d+) : \d+", lob); edge = re.search(r"\(scene\.on\(\) \? (\d+) : \d+\) - w - s \* \(w \+ 20\)", lob)
check("R-1575: the two teams' plates in the lobby stand inside the tent, beside the coffee pot and its cup (from 1047 on), not over them", wide and edge and int(edge[1]) < 1047 and int(edge[1]) - 2 * int(wide[1]) - 20 >= 70, (wide and wide[1], edge and edge[1]))
print("ok" if failed == 0 else "failed"); sys.exit(1 if failed else 0)
