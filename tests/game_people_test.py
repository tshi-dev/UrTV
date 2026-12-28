#!/usr/bin/env python3
"""The games' new look (docs/GAMES-LOOK.md): one list of 32 characters for the TV and the phone, the drawings written from games/art, how many play each game, the switch
of the simple look, the one layer that holds everything that is only decoration, and what keeps a weak TV safe. Needs node (the drawings are written by a script)."""
import json, re, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
def src(n): return (APP / n).read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)

# ---- one list of characters
people, art, scene = src("GamePeople.java"), src("GameArt.java"), src("GameScene.java")
data = json.loads((ROOT / "assets/art/people.json").read_text(encoding="utf-8")); places = json.loads((ROOT / "assets/art/scenes.json").read_text(encoding="utf-8"))
ids = re.findall(r'"([a-z]+)"', people.split("IDS = {")[1].split("}")[0]); drawn = [p["id"] for p in data["people"]]
source = (ROOT / "games/art/people.js").read_text(encoding="utf-8")
check("the 32 characters are the same ids in the same order in the app's list and in the drawings both the TV and the phone read", len(ids) == 32 and ids == drawn and len(set(ids)) == 32, (ids, drawn))
check("the drawings are the ones games/art writes from its one source (make_art.mjs --check), and every id is in that source",
      all(re.search(r"id:\s*'%s'" % i, source) for i in ids) and shutil.which("node") and subprocess.run(["node", str(ROOT / "games/art/make_art.mjs"), "--check"], capture_output=True, text=True).returncode == 0,
      [i for i in ids if not re.search(r"id:\s*'%s'" % i, source)])
check("every character has an Arabic and an English name of its own, its colour, an outline and the five faces, and every face's parts exist",
      all(re.search("[ء-ي]", p["n"]) and re.fullmatch(r"[A-Za-z ]+", p["en"]) and re.fullmatch(r"#[0-9A-Fa-f]{6}", p["b"]) and p["sil"] and set(p["e"]) == set("nhtsw") and all(e and max(e) < len(p["o"]) for e in p["e"].values()) for p in data["people"])
      and len({p["n"] for p in data["people"]}) == 32 and len({p["en"] for p in data["people"]}) == 32)
java = re.search(r"TONES = (\d+)", people)
check("the skin tones: six for the TV and the phone, every person has its skin's colours in each of them (none is also a colour of the clothes: make_art.mjs stops there), the animals and the computer have none",
      java and int(java.group(1)) == len(data["tones"]) == 6 and all(("k" in p) == (p["id"] not in ("saqr", "jamal", "qattu", "computer")) for p in data["people"])
      and all(len(p["k"]) == 7 and len({len(r) for r in p["k"]}) == 1 and len(p["k"][0]) >= 5 and len({json.dumps(r) for r in p["k"][1:]}) == 6 for p in data["people"] if "k" in p))
check("the TV draws the tone a phone chose everywhere it draws that player (look, not person)", all("phones.room.person(" not in src(f + ".java") for f in ("GameActivity", "DominoActivity", "OddOneActivity")))
check("the five faces of a character are five different drawings", all(len({json.dumps(e) for e in p["e"].values()}) == 5 for p in data["people"]))
raw = (ROOT / "assets/art/people.json").read_text(encoding="utf-8")
check("the drawings can stand inside the phone page: no «<» in them, no address, nothing outside the colours and paths", "<" not in raw and "http" not in raw and "url(" not in raw)
page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
check("the phone page takes the drawings from the TV (one place, once) and gives every pattern and gradient an id of its own", page.count('"@people@"') == 1 and page.count('"@room@"') == 1 and "uid++" in page.replace("++uid", "uid++") and "typeof CAST === 'string'" in page)

# ---- the games on the page
reg, hub = src("GameRegistry.java"), src("QuizGamesActivity.java")
games = re.findall(r'new Game\("([\w-]+)", "[^"]+", "[^"]+", "(\w+)"', reg)
check("every game of the registry has its scene, its card, its sign and its colours, and only characters of the list sit in it",
      all(g in places["games"] and places["games"][g]["card"] and places["games"][g]["sign"] and places["games"][g]["big"] and all(p[0] in ids for p in places["games"][g]["people"]) for g, _ in games),
      [g for g, _ in games if g not in places["games"]])
def reach(steps):   # the ends of a drawing's points, with half its lines' width: its curves stay inside them here
    xs, ys = [], []
    for st in steps:
        n = [float(v) for v in re.findall(r"-?\d+\.?\d*", st["d"])]; pad = st.get("w", 0) / 2 if "s" in st else 0   # make_art.mjs writes M, L, C and Q with absolute points only
        xs += [v - pad for v in n[::2]] + [v + pad for v in n[::2]]; ys += [v - pad for v in n[1::2]] + [v + pad for v in n[1::2]]
    return min(xs), max(xs), min(ys), max(ys)
out = {g: reach(p["sign"]) for g, p in places["games"].items()}
check("R-1170 the simple look's row: every game's sign lies whole in its picture on the tile (240 x 170 with 20 and 8 before it: GameArt.sign)",
      "else c.translate(20, 8);" in art and all(set(re.findall("[A-Za-z]", st["d"])) <= set("MLCQZ") for p in places["games"].values() for st in p["sign"]) and all(a >= -20 and b <= 220 and c >= -8 and d <= 162 for a, b, c, d in out.values()),
      {g: v for g, v in out.items() if v[0] < -20 or v[1] > 220 or v[2] < -8 or v[3] > 162})
def const(text, act):
    m = re.fullmatch(r"\d+", text.strip())
    if m: return int(text)
    if text.strip() == "teamCount()": return 2
    if text.strip() == "least()": text = "LinkGame.MIN_TOGETHER"   # «الكلمة المخفية»: 4 for two teams, 2 when everybody plays together
    if text.strip() == "TEAMS[TEAMS.length - 1]": return int(re.search(r"TEAMS = \{([^}]*)\}", src(act + ".java")).group(1).split(",")[-1])
    if text.strip() == "GameScore.MAX": return int(re.search(r"MAX = (\d+)", src("GameScore.java")).group(1))
    cls, name = text.strip().split("."); f = next(APP.rglob(f"{cls}.java")); return int(re.search(name + r" = (\d+)", f.read_text(encoding="utf-8")).group(1))
said = {}
for line in re.findall(r'case ("[^:]+(?:: case "[^:]+)*): return new int\[\] \{(\d+), (\d+)\}', reg.split("static int[] players(")[1].split("default:")[0]):
    for g in re.findall(r'"([\w-]+)"', line[0]): said[g] = (int(line[1]), int(line[2]))
wrong = []
for g, act in games:
    t = src(act + ".java") if (APP / f"{act}.java").exists() else ""; m = re.search(r"drawPhoneLobby\(([^,]+), ([^;]+)\);", t)
    least = {"forehead": 2}.get(g)   # people, not phones: one phone goes round, but one person cannot play
    if m and said.get(g) != (least or const(m.group(1), act), const(m.group(2), act)): wrong.append((g, said.get(g), m.group(1), m.group(2)))
check("how many play, as the page says it, is what each game's own room takes", not wrong and len(said) >= 17, wrong)
check("the page shows what the registry and the release rules allow, by the same gate as before (held, nativeOn), and works with any number of games (first() keeps the focus on the row)",
      "if ((!GameRegistry.held(g.id) || GameReleaseStore.nativeOn(g.id))) v.add(g);" in hub and "Math.max(0, Math.min(sel - 2, n - 5))" in hub)
def first(sel, n): return max(0, min(sel - 2, n - 5))
check("the row of cards: with 5, 8 and 19 games the one in focus is always one of the five that are whole", all(0 <= s - first(s, n) < 5 for n in (1, 5, 8, 19) for s in range(n)))
check("a late answer about the engine's games draws nothing behind another screen, and is taken at the return", "if (!front || isFinishing() || root == null || GameReleaseStore.signature()" in hub and "scene.wake(); releaseChanged();" in hub)
check("the banner's place is empty and takes no room and no focus until a view is given, and a banner that goes gives the focus back",
      "private View banner;" in hub and "if (banner == null) return dark" in hub and "if (banner == null && head == BANNER) head = TILES;" in hub and hub.count("banner(") == 3)   # its own line, and Takka's small banner coming and going (docs/ADS.md)

# ---- the simple look: one saved switch, one layer
prefs, base, play = src("GamePrefs.java"), src("GameActivity.java"), src("PhonePlay.java")
check("«الشكل البسيط»: kept per TV, the full look by default", 'getBoolean("simple", false)' in prefs and 'putBoolean("simple", on)' in prefs)
check("the switch stands beside the title, the remote reaches it with ▲ and leaves it with ▼, and it never has the first focus (that is the game played last)",
      "TILES = 0" in hub and "private int sel, head = TILES;" in hub and "if (dy < 0) { head = SIMPLE; draw(); return true; }" in hub and "if (dy > 0) { head = TILES; draw(); }" in hub and "head = SIMPLE" not in hub.split("protected void onCreate")[1].split("onResume")[0]
      and "return dark ? new int[] {SIMPLE, MOON, PALETTE}" in hub and 'setContentDescription(word + ": "' in hub)
check("the choice covers the page, every game (one base reads it at every drawing) and the phones (the room, and the page a phone opens to join), also while they are in",
      "!GamePrefs.simple(this)" in hub and "private void look() { boolean simple = GamePrefs.simple(this); scene.on(!simple); if (phones != null) phones.room.simple(simple); }" in base and "scene.stop(); look();" in base
      and "room.simple(GamePrefs.simple(ctx));" in play and 'GamePrefs.simple(ctx), game)' in play)
body = code(scene)
check("everything that is only decoration goes through GameScene, and each of its calls gives nothing in the simple look (but the ground and the table a game is played on, R-1261, R-1262)",
      all(re.search(p, body) for p in (r"boolean place\(String\.\.\. names\) \{\s*return on && table\(names\);", r"View man\([^)]*\) \{\s*if \(!on\) return null;", r"View manBehind\([^)]*\) \{\s*if \(!on\) return null;", r"View piece\([^)]*\) \{\s*if \(!on\) return null;", r"View weave\([^)]*\) \{ return on \? ground\(name, cell\) : null;"))
      and all(not re.search(r"\bart\(\)|new GameArt|art\.person|art\.place", code(src(a + ".java"))) for _, a in games if a not in ("QuizGamesActivity",) and (APP / f"{a}.java").exists()))
check("the phone in the simple look draws no character", "var p = simple ? null : person(id); if (!p) return null;" in page.split("function man(id, face, w) {")[1][:120])

# ---- a weak TV, an old Android
check("nothing moves with the animations off, on a weak TV or with the light mode; every move (sitting down too) stops when the screen leaves the front and a late redraw behind another screen starts none; the pictures go when it closes",
      "animate && !prefs.liteNow(this)" in base and "animate = tier != Prefs.RAM_LOW && anim > 0f;" in base and "anim > 0 && !low && !new Prefs(this).liteNow(this)" in hub and "if (!moves || resting) return;" in scene and "v == null || !moves || resting" in scene and "if (resting) { end.run(); return; }" in scene and ".animate()" not in scene
      and "if (scene != null) scene.rest();" in base.split("protected void onPause()")[1][:300] and "scene.rest(); super.onPause();" in hub and "scene.wake();" in hub and "scene.wake();" in base and "resting = true; stop();" in scene and "scene.close(); super.onDestroy();" in base and "scene.close(); super.onDestroy();" in hub and "b.recycle()" in art.split("void close()")[1][:400])
kit = [f for f in ("QuizGamesActivity", "GameActivity", "GameScene", "GameArt", "DominoActivity", "OddOneActivity")]
check("no view is told its next focus (one that named itself froze Android 8.0): the pages move their own focus by keys, and the pictures never take it",
      all("setNextFocus" not in src(f + ".java") and "nextFocus" not in src(f + ".java") for f in kit) and "v.setFocusable(false)" in scene and not re.search(r"setFocusable\(true\)|requestFocus", "".join(code(src(f + ".java")) for f in ("QuizGamesActivity", "GameScene", "DominoActivity", "OddOneActivity"))))
def page_bytes(sel, ids):   # what the games' page shows at once at 1080p with game `sel` in focus: the wall, its people, its table, the cards (QuizGamesActivity.hero, cards)
    g = places["games"].get(ids[sel]) or places["games"]["other"]; n = len(ids); first = max(0, min(sel - 2, n - 5)); half = lambda v: int(v + .5)
    men = {(p[0], p[4], p[3]) for p in g["people"]}; person = lambda w: half(220 * w / 200) * half(230 * w / 200)
    return 4 * (1728 * 440 + 900 * 440 + sum(person(w) for _, _, w in men) + sum(352 * 314 if i == sel else 320 * 286 for i in range(max(0, first - 1), min(n, first + 6))))
room = int(re.search(r"\(low \? (\d+)L : 14L\) << 20", art).group(1)) << 20; ids_page = [g for g, _ in games]; most = max(page_bytes(i, ids_page) for i in range(len(ids_page)))
check(f"a weak TV keeps every picture of the games' page ({most / 2**20:.1f} MB at most, room for {room >> 20} MB): a key draws only what is new", most <= room <= 10 << 20, most)
locked = re.findall(r"synchronized (?:\w+ )?(\w+)\(", code(art))
check("no key waits for a picture that is being drawn: only the list of finished pictures has a lock, each thread has its own pen, and a cell the painter may hold is not recycled",
      sorted(locked) == ["bytesKept", "close", "keep", "kept"] and "ThreadLocal<Paint>" in art and "weaves.values()) b.recycle()" not in art and "if (closed) return b;" in art, locked)
check("the drawings' files are read once for all the screens and, the first time, on the page's own thread",
      "static volatile java.lang.ref.SoftReference<Data>" in art and "static volatile java.lang.ref.SoftReference<Places>" in art and "if (scene.art().ready()) draw(); else painter.execute(() -> { scene.art().read();" in hub
      and "synchronized" not in code(art).split("boolean ready()")[1].split("\n    }")[0] and "if (row.isEmpty()) return true;" in hub)
size = sum((ROOT / "assets/art" / f).stat().st_size for f in ("people.json", "scenes.json", "tables.json"))
import zlib
packed = sum(len(zlib.compress((ROOT / "assets/art" / f).read_bytes(), 9)) for f in ("people.json", "scenes.json", "tables.json"))
check(f"the drawings are {packed // 1024} KB in the APK ({size // 1024} KB open): well under the 400 KB the whole new look may add", packed < 200_000)
check("the tables under the games are what their script writes", subprocess.run([sys.executable, str(ROOT / ".github/tools/make_game_tables.py"), "--check"], capture_output=True).returncode == 0)
doc = (ROOT / "docs/GAMES-LOOK.md").read_text(encoding="utf-8") if (ROOT / "docs/GAMES-LOOK.md").exists() else ""
check("docs/GAMES-LOOK.md says where the drawings come from, how to add a character, the simple look and the banner's place", all(w in doc for w in ("games/art/people.js", "make_art.mjs", "GameScene", "الشكل البسيط", "banner(")))
sys.exit(1 if failed else 0)
