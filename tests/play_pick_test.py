#!/usr/bin/env python3
"""4.4 «وش نلعب؟»: which game suits the people in the room (PlayRule and the facts in GameRegistry, run as they are), those facts against what each game really does (its rows, its
numbers at the start), and what is promised about the box and its page: it is the last of the games and never the first thing, it goes away with one row of the settings and leaves
nothing, no game waits behind it that the row would not open, and nothing about the people is kept but how many they are for one evening.
Run: python3 tests/play_pick_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def src(f): return (APP / f).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)
def body(s, head):
    at = s.index(head); i = s.index("{", at); n = 0
    for j in range(i, len(s)):
        n += (s[j] == "{") - (s[j] == "}")
        if n == 0: return s[at:j + 1]


page, hub, reg, rule, prefs, base = src("PlayPickActivity.java"), src("QuizGamesActivity.java"), src("GameRegistry.java"), src("PlayRule.java"), src("GamePrefs.java"), src("GameActivity.java")
check("no Android in the rule", "import android" not in rule and "android." not in rule)
if not shutil.which("javac"):
    print("SKIP «وش نلعب؟»: no javac here")
    sys.exit(1)
facts = {}
with tempfile.TemporaryDirectory() as tmp:
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *(str(APP / f"{n}.java") for n in ("PlayRule", "GameRegistry", "GameChips")), str(ROOT / "tests/PlayRuleRun.java")], capture_output=True, text=True)
    check("it compiles on a plain JVM", c.returncode == 0, c.stderr[-600:])
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.PlayRuleRun"], capture_output=True, encoding="utf-8")
    check("it runs to its end", r.returncode == 0, r.stderr[-600:])
    for line in r.stdout.splitlines():
        if line.startswith("GAME "): _, i, m, s = line.split(); facts[i] = (int(m), s == "true")
        else:
            print(line); failed += line.startswith("FAIL")

# ---- the facts against the games themselves
act = {m[0]: m[1] for m in re.findall(r'new Game\("([^"]+)", "[^"]+", "[^"]+", "(\w+)"', reg)}
sources = {i: src(f"{a}.java") + (src("PickActivity.java") if "extends PickActivity" in src(f"{a}.java") else "") for i, a in act.items() if i != "packs"}
for_kids = {i for i, s in sources.items() if re.search(r'\.add\("(kids|age)"', s)}
extra = {"maths": "the easy sums", "domino": "no words at all", "penalty": "three numbers, nothing to read"}   # a level row, or nothing to read
apart = {"author": "everyone types", "liar": "a secret read alone, and lying well", "draw": "phones only, and words read alone"}   # they have the row, for older children
small = {i for i, f in facts.items() if f[1]}
check("small ones are offered a game only where it has something for them", small <= for_kids | set(extra) and (lambda ask: "extends AskActivity" in sources["maths"] and 'add("level", S.t("المستوى"), l, usual())' in ask and "levels()" not in sources["maths"] and 'LEVELS = {"سهل",' in src("QuizPick.java"))(src("AskActivity.java")), small - for_kids - set(extra))
check("«الكلمة المخفية» is offered to two or three because they play it together against the clock, and it opens so", "MIN_PLAYERS = 4, MIN_TOGETHER = 2" in (APP / "games/link/LinkGame.java").read_text(encoding="utf-8") and 'if (people > 0 && people < LinkGame.MIN_PLAYERS) chips.get("kind").picked = 1;' in sources["link"])
ch, fo = sources["charades"], sources["forehead"]
check("two phones do not make two teams of one: «بدون كلام» and «على جبيني» are played together then, with the points of «كلكم سوا», and three or four teams that were picked stay (R-1841)", all('TEAMS[chips.picked("teams")] == 2 && pairIn();' in s and "PlayRule.forTwo(chips, told(), TEAMS.length - 1);" in s and "pair &= screen == Screen.END;" in s for s in (ch, fo))
      and 'describe, teams(),' in ch and 'putExtra("teams", pair ? TEAMS.length - 1 : chips.picked("teams"))' in fo)
check("both of two people have as many turns, by the phones and by the remote, however «كلكم سوا» came (picked, lent by «وش نلعب؟», or by itself); a round that is carried over keeps its own number (R-1847)",
      "private boolean two() { return teams() == 1 && (pair || (onPhones() ? pairIn() : told() == 2)); }" in ch and "PlayRule.turns(CharadesGame.DEFAULT_TURNS, two())" in ch and "c != null ? c.each :" in ch
      and "PlayRule.turns(ForeheadGame.TURNS[chips.picked(\"turns\")], n == 1 && pairIn())" in fo and "carried != null ? carried.each :" in fo and 'putExtra("turns", PlayRule.turns(ForeheadGame.TURNS[chips.picked("turns")], pair || TEAMS[chips.picked("teams")] == 1 && told() == 2))' in fo)
check("the best result of «بدون كلام» is kept for as many turns as were played, and is said to all of them (R-1847)", '(game.turns == CharadesGame.DEFAULT_TURNS ? "" : "." + game.turns), score.points[0], null, true)' in ch and "score.points[0], null, true)" in fo)
rounds = {i: sources[i] for i in ("reciter", "who-said")}
check("two phones are two names in «من القارئ؟» and «من قالها؟», in the room and in the round (R-1843)", all('chips.picked("teams") == 1 && in.length > 1 && !pairIn();' in s and '!PlayRule.pair(phones.room.sitting().length, told())) legend();' in s and "PlayRule.forTwo(chips, told(), 0);" in s for s in rounds.values()))
check("a game with a row for small ones that is not offered to them has its reason", for_kids - small == set(apart) - (set(apart) - for_kids), for_kids - small)


def first(cls, name, at):   # the number a game starts with: NAME = {a, b, c} of its rules, at the row's first choice
    if at is None: return int(re.search(r"\b" + name + r" = (\d+)", (APP / f"games/penalty/{cls}.java").read_text(encoding="utf-8")).group(1))   # one number, not a row to choose from
    f = next(p for p in (APP / f"{cls}.java", *APP.glob(f"games/*/{cls}.java")) if p.exists()).read_text(encoding="utf-8")
    return [int(x) for x in re.search(r"\b" + name + r" = \{([^}]*)\}", f).group(1).split(",")][at]


# how many rounds or questions a game starts with, and about how many seconds one of them takes with a family: read, think, answer, see the right one
TIMES = {"quiz": (first("QuizPick", "COUNTS", 1), 30), "missing-word": (first("MissingWord", "COUNTS", 1), 30), "emoji": (first("EmojiGame", "QUESTIONS", 0), 30), "quran-verse": (first("EmojiGame", "QUESTIONS", 0), 30),
         "maths": (first("MathGame", "QUESTIONS", 0), 30), "who-said": (first("WhoSaidGame", "QUESTIONS", 1), 30), "closest": (first("ClosestGame", "QUESTIONS", 0), 45), "logic": (first("EmojiGame", "QUESTIONS", 0), 60),
         "reciter": (first("ReciterGame", "QUESTIONS", 1), 60), "odd-one": (first("OddOneGame", "ROUNDS", 0), 200), "khanat": (first("KhanatActivity", "ROUNDS", 1), first("KhanatActivity", "SECONDS", 1) + 90),
         "author": (first("AuthorGame", "QUESTIONS", 0), first("AuthorGame", "WRITE_SECONDS", 1) + 140), "liar": (first("LiarGame", "ROUNDS", 1), first("LiarGame", "TELL_SECONDS", 1) + 90),
         "draw": (first("DrawGame", "TURNS", 0) * 4, first("DrawGame", "SECONDS", 1) + 60), "forehead": (first("ForeheadGame", "TURNS", 1) * 2, first("ForeheadGame", "SECONDS", 1) + 40), "penalty": (first("PenaltyGame", "KICKS", None) * 2, 30), "charades": (6, first("CharadesGame", "SECONDS", 1) + 40)}
NO_COUNT = {"word5", "letter-hive", "domino", "link", "night"}   # they end by what happens: a word found, a line joined, a hand played out, the last wolf
wrong = {i: (n * s / 60, facts[i][0]) for i, (n, s) in TIMES.items() if round(n * s / 60 / 5) * 5 != facts[i][0]}
check("the minutes are what the game's own numbers at the start come to, to the nearest five", not wrong and set(TIMES) | NO_COUNT == set(facts), wrong or set(facts) ^ (set(TIMES) | NO_COUNT))

# ---- the box in the row
shown = body(hub, "private java.util.List<GameRegistry.Game> shown()")
check("one box of the row, after every game and before «حزم المحتوى»; the registry of games does not know it", shown.index("GameReleaseStore.games()") < shown.index("GamePrefs.playBox(this)") and 'PLAY = "play"' in hub and 'new Game("play"' not in reg and '"play"' not in reg)
check("it is never the game played last, so the focus begins on the games as it did", "&& !g.id.equals(PLAY)) GamePrefs.setLast(this, g.id);" in hub and "sel = GameRegistry.firstFocus(shown(), GamePrefs.last(this));" in hub)
check("one row of the settings takes it away and brings it back, it goes with «الألعاب» of «أجزاء UrTV», and is in the backup", 'row("وش نلعب؟"' in src("SettingsActivity.java") and "GamePrefs.setPlayBox(SettingsActivity.this, !playBox)" in src("SettingsActivity.java")
      and '{"وش نلعب؟", GAMES}' in src("Parts.java") and '{"playBox", "games", "playbox", "b"}' in src("GamesCopy.java"))
check("the answers are in no backup", '"play"' not in src("GamesCopy.java") and 'putString("play", v)' in prefs)

check("off until a yes: nothing stands in the row before it, and a yes or a no is kept", 'getBoolean("playbox", false)' in prefs and "setPlayBox(this, i == 0); if (i != 0) { finish(); return; }" in page)
offer, ask = body(page, "static boolean askNow(Context c)"), body(hub, "private void adAsk()")
check("offered once, to a home that has played before, never to guests, and it counts as asked before it is seen", "if (GamePrefs.playBox(c) || GamePrefs.playAsked(c) || GuestsMask.on(c) || GamePrefs.last(c).isEmpty()) return false;" in offer and offer.index("setPlayAsked(c)") < offer.index("startActivity(")
      and 'putBoolean("playbox", on).putBoolean("playasked", true)' in prefs)
check("asked last, when they open the games and not on the way back from one, before any key, and not with kids mode or the lock", ask.index("NumbersActivity.askNow") < ask.index("SupportActivity.askNow") < ask.index("PlayPickActivity.askNow") and "a.free && front && drawn > 0 && !keyed && opened && PlayPickActivity.askNow(this)" in ask)
check("its drawing is the app's own file: nothing of it in the games the phones get", (ROOT / "assets/art/play.json").exists() and "نلعب" not in (ROOT / "games/art/scenes.js").read_text(encoding="utf-8") and 'json("play.json")' in src("GameArt.java"))
check("no line round a box", "setStroke" not in page)

# ---- the page
low = code(page)
check("the page is ours alone, and guests may play", re.search(r'android:name="\.PlayPickActivity"\s+android:exported="false"', (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")) is not None
      and all('{"page:PlayPickActivity", STAYS, "games"}' in p.read_text(encoding="utf-8") for p in (APP / "GuestsRule.java", ROOT / "android/launcher/src/main/java/sa/urtv/home/GuestsRule.java")))
check("only what the row would open: ready, not held back, and «من القارئ؟» only with its clips here", "g.ready && GameRegistry.minutes(g.id) > 0 && (!GameRegistry.held(g.id) || GameReleaseStore.nativeOn(g.id)) && (!g.id.equals(\"reciter\") || clips != null && clips.pack.complete())" in low)
check("files and the network are looked at away from the keys", "painter.execute(() -> {" in body(low, "protected void onCreate(") and low.count("here()") == 2 and low.count("lanAddress()") == 1 and "lanAddress" in body(low, "protected void onCreate("))
check("no network: nobody is offered a game that needs phones", "return phonesCan ? PlayRule.way(last, GamePrefs.chips(this, last)) : PlayRule.REMOTE;" in low)
check("two questions and no third: how many, and whether small ones are with them", low.count('S.t("كم أنتم؟")') == 1 and low.count('S.t("معكم صغار؟")') == 1 and len(re.findall(r'S\.t\("[^"]*؟"\)', low)) == 4)
check("the game opens once, is kept as the one played last, and its answers go with it", "if (leaving || game == null) return;" in low and "GamePrefs.setLast(this, g.id); leaving = played = true;" in low and all(f"putExtra(PlayRule.{k}," in low for k in ("PEOPLE", "LITTLE", "ONE_REMOTE")))
check("what they answered is not kept in the game: only «ريموت واحد» is, as if it was picked there, and before the rest is put in", (lambda b: b.index("GamePrefs.saveChips") < b.index("PlayRule.suit") and b.count("saveChips") == 1)(body(base, "private void asked(GameChips c)"))
      and 'asked(c); c.first("phones"); phoneRows(c);' in base)
check("the photo comes in after the page is there, small, and is let go when nobody sees it (PhotoGround); every other picture is made on one thread that ends with the page", "new PhotoGround(this, PHOTO" in low and "BitmapFactory" not in low and "painter.shutdownNow(); page.removeAllViews(); art.close();" in low)
check("the focus is asked for again once the page is on the screen", "if (!at.isFocused()) at.post(() -> at.requestFocus());" in low)
check("the line under the question is on the page", re.search(r"^[^/\n]*TextView u = text\(under[^/\n]*l\.addView\(u, up\);", page, re.M))
photo = ROOT / "android/app/src/main/assets/play/najran.jpg"
check("the photo is in the app, light, and has its credit", photo.exists() and photo.stat().st_size < 110_000 and "`play/najran.jpg`" in (ROOT / "docs/PHOTO-CREDITS.md").read_text(encoding="utf-8"))
cast = re.findall(r'"(\w+)(?:\.[1-6])?"', page[page.index("String[] BIG"):page.index("private static final int OFFER")])
import json
cuts = json.loads((ROOT / "assets/art/people.json").read_text(encoding="utf-8"))["cuts"]; art = src("GameArt.java"); drawn = re.search(r"GamePeople\.WON, px\((\d+)\)", page); wider = re.search(r"WIDER = ([.\d]+)f / ([.\d]+)f, ROOM = (\d+);", page)
check("R-1577: «وش نلعب؟»: the people are asked for as large as the widest cut needs, so a raised fist is whole, and their place is wider by just that and has room for it",
      drawn and int(drawn[1]) >= int(re.search(r"LARGE = (\d+)", art)[1]) and wider and float(wider[1]) == cuts["h"][2] and float(wider[2]) == cuts["b"][2] and int(wider[3]) >= 250 * (float(wider[1]) / float(wider[2]) - 1) / 2
      and "px(w * WIDER), px(h * WIDER)" in page and "900 + 2 * ROOM" in page, (drawn and drawn[1], wider and wider.groups()))
check("our own people stand on it, and none in red beside green", set(cast) <= set(re.findall(r'"(\w+)"', src("GamePeople.java"))) and not {"joud", "reem", "majed", "mandoob"} & set(cast), cast)
check("R-1334: the offer is an offer until it is answered, also when the page is made anew", 'getBooleanExtra("offer", false) && !GamePrefs.playBox(this)) step = OFFER;' in low)
check("R-1335: «الأسرع» keeps «للأطفال» with its questions, not what this one evening was told", 'QuizBank.save(this, cat, level, countIdx, c.kept("kids") == 1, sound);' in src("QuizActivity.java"))
check("no quote marks, stiff words or shouting in its words", not re.search(r'S\.[tn]\("[^"]*(«|»|!|جاري|تم )', low))
print("FAILED" if failed else "OK", failed)
sys.exit(1 if failed else 0)
