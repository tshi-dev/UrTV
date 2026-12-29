#!/usr/bin/env python3
"""The games' new look (docs/GAMES-LOOK.md): one list of 52 characters for the TV and the phone, their pictures and where the skin is in them, the places written from games/art, how many play each game, the switch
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
OLD = ("saad noura majed reem fahd lama jad jaddah haya sultan aboudi lulwa turki shouq khalid joud muhandis fannan chef doctor captain itfai sayyad mikaniki hakam mandoob muallima raida "   # 4.3.x to 4.4 beta 2: never renamed, never in another order
       "nasser maryam hamza salma saeed nouf yousef sara saqr jamal qattu computer").split()
NEW = "muhandisa fannana chefa doctora captaina itfaiya sayyada mikanikiya hakama mandooba muallim raid".split()   # each beside the other of its career (GameFacesTest)
NO_SKIN = OLD[-4:]
check("the 52 characters are the same ids in the same order in the app's list and in the list both the TV and the phone read; every old id is there in its old order, so a phone's own one still counts, and the 12 new ones",
      [i for i in ids if i not in NEW] == OLD and set(ids) == set(OLD + NEW) and ids == drawn and len(ids) == 52, (ids, drawn))
check("the list is the one games/art writes from its one source (make_art.mjs --check), and every id is in that source",
      all(re.search(r"id:\s*'%s'" % i, source) for i in ids) and shutil.which("node") and subprocess.run(["node", str(ROOT / "games/art/make_art.mjs"), "--check"], capture_output=True, text=True).returncode == 0,
      [i for i in ids if not re.search(r"id:\s*'%s'" % i, source)])
check("every character has an Arabic name of its own and its colour, and an English one: only the two of a career share it, and there the list says man or woman for the screen reader (R-1429)",
      all(re.search("[ء-ي]", p["n"]) and re.fullmatch(r"[A-Za-z ]+", p["en"]) and re.fullmatch(r"#[0-9A-Fa-f]{6}", p["b"]) for p in data["people"])
      and len({p["n"] for p in data["people"]}) == 52 and len({(p["en"], p.get("g")) for p in data["people"]}) == 52 and [p["g"] for p in data["people"] if "g" in p] == ["man", "woman"] * 12)
# ---- the pictures
FACES = ROOT / "assets/art/people"
def webp(f):   # width, height, has it a soft edge (alpha): from the file's own head
    b = f.read_bytes(); assert b[:4] == b"RIFF" and b[8:12] == b"WEBP", f
    if b[12:16] == b"VP8X": return 1 + int.from_bytes(b[24:27], "little"), 1 + int.from_bytes(b[27:30], "little"), bool(b[20] & 16)
    if b[12:16] == b"VP8L": v = int.from_bytes(b[21:25], "little"); return (v & 16383) + 1, (v >> 14 & 16383) + 1, bool(v >> 28 & 1)
    return int.from_bytes(b[26:28], "little") & 16383, int.from_bytes(b[28:30], "little") & 16383, False
want = {}
for p in data["people"]:
    for m in p["m"]:
        n = p["id"] + ("" if m == "n" else "-" + m); want[n + ".webp"] = (576, 576, True)
        if "s" in p: want[n + ".m.webp"] = (256, 256, False)
    want["small/" + p["id"] + ".webp"] = (240, None, True)
    if "s" in p: want["small/" + p["id"] + ".m.webp"] = (120, None, False)
have = {str(f.relative_to(FACES)): f for f in FACES.rglob("*") if f.is_file()}
check("every picture of the list is there and none that is not in it: each character's calm one, the other faces it has, the head for small places, and where the skin is", set(want) == set(have), sorted(set(want) ^ set(have))[:12])
odd = [(n, webp(have[n]), w) for n, w in want.items() if n in have and any(x is not None and x != y for x, y in zip(w, webp(have[n])))]
check("every picture has its size and a soft edge of its own (no ground behind anybody), every skin's mask is small and grey", not odd, odd[:6])
check("every character has its calm face, no face twice and none the games do not know; a hand beside the head is said only of a face that is there",
      all(p["m"][0] == "n" and len(set(p["m"])) == len(p["m"]) and set(p["m"]) <= set("nhtsw") and set(p.get("u", "")) <= set(p["m"]) for p in data["people"]))
check("the faces of a character are different pictures", all(len({have[f"{p['id']}{'' if m == 'n' else '-' + m}.webp"].read_bytes() for m in p["m"]}) == len(p["m"]) for p in data["people"]))
kb = {n: f.stat().st_size for n, f in have.items()}; faces = sum(len(p["m"]) for p in data["people"])
full = sum(kb.values()) / faces * 260   # what fifty-two people with five faces come to, at the size of the ones that are here
check(f"the pictures are {sum(kb.values()) / 2**20:.1f} MB for {faces} faces: under 6 MB, and no picture over 80 KB, no small one over 24 KB (a phone on mobile data)",
      sum(kb.values()) < 6 << 20 and max(kb.values()) < 80 << 10 and max(v for n, v in kb.items() if n.startswith("small/")) < 24 << 10, max(kb.items(), key=lambda x: x[1]))
java = re.search(r"TONES = (\d+)", people); COLOUR = r"#[0-9A-F]{6}"
check("the skin tones: six for the TV and the phone, every person has the colour of its own skin and a mask for each face, the animals and the computer have none",
      java and int(java.group(1)) == len(data["tones"]) == 6 and all(re.fullmatch(COLOUR, t) for t in data["tones"]) and all(("s" in p) == (p["id"] not in NO_SKIN) for p in data["people"])
      and all(re.fullmatch(COLOUR, p["s"]) and all(m in p["m"] and re.fullmatch(COLOUR, c) for m, c in p.get("t", {}).items()) for p in data["people"] if "s" in p))
pics = json.loads((ROOT / "games/art/people_pics.json").read_text(encoding="utf-8")); stand = [i for i in ids if pics.get(i, {}).get("standin")]
if "--ready" in sys.argv: check("ready to go out: no stand-in among the pictures", not stand, " ".join(stand))
elif stand: print(f"NOTE {len(stand)} of 52 are stand-ins, not to go out (python3 tests/game_people_test.py --ready): " + " ".join(stand))
twice = {}
for i in ids:   # a stand-in is a copy on purpose and has its own line above
    if i not in stand: twice.setdefault((FACES / f"{i}.webp").read_bytes(), []).append(i); twice.setdefault((FACES / f"small/{i}.webp").read_bytes(), []).append(i)
check("no two characters have the same picture, large or small", all(len(v) == 1 for v in twice.values()) and len(twice) == 2 * (len(ids) - len(stand)), [v for v in twice.values() if len(v) > 1])
check("the TV draws the tone a phone chose everywhere it draws that player (look, not person)", all("phones.room.person(" not in src(f + ".java") for f in ("GameActivity", "DominoActivity", "OddOneActivity")))
raw = (ROOT / "assets/art/people.json").read_text(encoding="utf-8")
check(f"the list can stand inside the phone page and is light ({len(raw) // 1024} KB): no «<» in it, no address, nothing outside the names, colours and patterns", "<" not in raw and "http" not in raw and "url(" not in raw and len(raw) < 12_000)
check("no region is written where a player sees it: a character is a name and no more", not re.search("نجد|حجاز|عسير|جازان|جنوب|شمال|شرقي|غربي|منطقة|بدو|najd|hijaz|asir|jazan|region|bedouin", raw, re.I))
play = (ROOT / "assets/quiz/play.html").read_text(encoding="utf-8")
def man(h): b = h.split("var PICS = {}")[1]; return b[:b.index("\nfunction sadu()")]
gamepage = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
check("the two phone pages draw a character with the very same lines", man(play) == man(gamepage))
# the one rule of a tone, run as each of the three writes it: the tool that makes the pictures (its sheets), the phones' pages, the TV
rule = subprocess.run(["node", "-e", """
const fs = require('fs'), cut = fs.readFileSync('games/art/people_cut.js', 'utf8').match(/^function toneTable.*$/m)[0], toneTable = new Function(cut + ';return toneTable')();
const page = fs.readFileSync('assets/quiz/game.html', 'utf8').match(/v \\+ \\(\\((v <= x .*?) - v\\) \\* M\\[j\\] \\/ 255/)[1], phone = new Function('v', 'x', 'y', 'return (' + page);
const java = fs.readFileSync('android/app/src/main/java/sa/urtv/screensaver/GameArt.java', 'utf8').match(/t\\[c << 8 \\| v\\] = (.*?); \\}/)[1], tv = new Function('v', 'from', 'to', 'return Math.trunc(' + java + ')');
const d = JSON.parse(fs.readFileSync('assets/art/people.json', 'utf8')), rgb = h => [1, 3, 5].map(i => parseInt(h.substr(i, 2), 16)); let far = 0, n = 0;
for (const p of d.people) if (p.s) for (const t of d.tones) { const a = toneTable(rgb(p.s), rgb(t)); for (let c = 0; c < 3; c++) for (let v = 0; v < 256; v++, n++) { const x = rgb(p.s)[c], y = rgb(t)[c]; far = Math.max(far, Math.abs(a[c][v] - phone(v, x, y)), Math.abs(a[c][v] - tv(v, x, y))); } if (Math.abs(phone(rgb(p.s)[0], rgb(p.s)[0], rgb(t)[0]) - rgb(t)[0]) > 1) far = 99; }
console.log(n, far.toFixed(2));"""], cwd=ROOT, capture_output=True, text=True)
check("a tone gives the same colour on the TV, on both phone pages and on the sheets we look at (within one step of 255), and the skin's own colour becomes the tone", rule.returncode == 0 and rule.stdout and float(rule.stdout.split()[1]) <= 1.01, rule.stdout + rule.stderr)
check("a face without a picture is the calm one, an unknown character is nobody's crash: on the TV and on the phones (a quiet shape until the picture is there)",
      "p.moods.indexOf(look) >= 0 ? look : GamePeople.CALM" in art and "p.m.indexOf(face) < 0 ? 'n' : face" in gamepage and "g.fill(); if (!p) return c;" in gamepage and "who >= d.people.size()) return who >= 0 ? nobody(who, w) : null;" in art)
serve = src("QuizServer.java")
check("the phones get a picture by its plain name only, from the pictures' own folder, and keep it a week", 'n.matches("(small/)?[a-z]{1,20}(-[a-z])?(\\\\.m)?\\\\.webp") ? assets.picture(n) : null' in serve and "max-age=604800" in serve
      and all('"art/people/" + ' in src(f + ".java") for f in ("PhonePlay", "QuizActivity")))
check("no picture is read or coloured on the screen's own thread: the screen asks only for the finished one, the rest is the pictures' own thread, which ends with the screen (the numbers' page has its own painter)",
      "painter.execute(() -> { if (mine != drawn) return; art.read(); Bitmap b = art.person(" in src("NumbersActivity.java") and "art.personKept(" in scene and "cutOut" not in art.split("Bitmap personKept(")[1].split("\n    }\n")[0] and '"game-people"' in scene and not re.search(r"\.person\(", "".join(code(src(f + ".java")) for f in ("GameActivity", "DominoActivity", "OddOneActivity", "AskActivity", "PartyActivity", "QuizActivity"))))
faces_java, table_java, link_java = src("GameFaces.java"), src("LinkTable.java"), src("LinkActivity.java")
check("R-1430: a picture that cannot be read is a plain figure (a broken face is the calm one), and the large picture beside the list never stays another character's",
      "mood == GamePeople.CALM ? nobody(who, w) : person(GamePeople.look(who, tone), GamePeople.CALM, w);" in art and "into.setImageBitmap(b != null && !b.isRecycled() ? b : null);" in faces_java and "v.setImageBitmap(made != null && !made.isRecycled() ? made : null);" in scene)
check("R-1431: the hidden words' cards read a person's picture on the painter, never while the keys wait; a card that was drawn is there at once",
      "else scene.later(v, () -> card(kind, who, key, w, h, strip));" in table_java and "private Bitmap card(" in table_java and "ConcurrentHashMap" in table_java and "table.card(v, kind, person," in link_java and "new HashMap" not in table_java)
ga, hive = src("GameActivity.java"), src("LetterHiveActivity.java")
def before(text, start, first, then): b = text[text.index(start):][:9000]; return "ConfettiView" in b and b.index("ConfettiView") < b.index(then) and (not first or b.index(first) < b.index("ConfettiView"))
check("R-1433: what falls at the end is behind the points, the names and the people, in every game", before(ga, "protected final void podium(", "", "title(") and before(ga, "protected final void scores(", "", "root.addView(text(head") and before(ga, "protected final void stage(", "", "root.addView(text(head")
      and before(src("Word5Activity.java"), "private void drawEnd(", "", "root.addView(text(head") and before(src("NightActivity.java"), 'S.t("وهذي أدواركم")', "", "village(wolf, role)") and sum(src(f.name).count("new QuizActivity.ConfettiView(") for f in APP.glob("*.java")) == 5)
big = re.search(r"float mw = (\d+);.*\n\s+scene\.manBehind\(who\[show\].*, 370 - mw / 2, (\d+), mw, (\d+),", ga); plate = re.search(r"plate\(names\[show\], 60, best >= 0, (\d+)\), scene\.box\(\1, 100, (\d+), (\d+)\)", ga); mw, my, edge = map(float, big.groups()); pw, px, py = map(float, plate.groups())
check("R-1434: the large winner is no wider than the name's plate, stands over its middle, and its soft end is behind the plate, also while it jumps",
      mw * 1.1 <= pw and px + pw / 2 == 370 and py <= edge <= py + 20 and my + mw * 1.15 * .88 - 20 >= py, (mw, my, edge, pw, px, py))
m3, s3, s2 = map(float, re.search(r"card \* \.(\d+)f : one, step = m == 3 \? card \* \.(\d+)f : w \* \.(\d+)f", hive).groups())
_u = {p["id"]: p.get("u", "") for p in json.loads((ROOT / "assets/art/people.json").read_text(encoding="utf-8"))["people"]}
check("the referees' small round picture has no slice of the red card: it is taken out there, so the head keeps the size of the others", all("n" not in _u[i] for i in ("hakam", "hakama")) and "fix.small ? [without(" in (ROOT / "games/art/people_cut.js").read_text(encoding="utf-8"), _u["hakam"] + _u["hakama"])
check("R-1434: nor does the soft end of somebody on a block of the end show over it", "base - h - mw * .94f, mw, base - h," in ga)
check("R-1436: a name's plate and the letters' game clock raise their words from above; a padding below cuts the dots of a last «ي»", "v.setPadding(px(8), -px(size * .18f), px(8), px(6)); return v;" in ga and "v.setPadding(0, -px(6), 0, 0); root.addView(v, scene.box(300, 60" in hive)
check("R-1434: the letters' game keeps its people inside their card, two or three of them", all((m3 / 100 * .55 + s3 / 100) * c <= c / 2 and w * (.55 + s2 / 200) <= c / 2 for c, w in ((300, float(re.search(r"300, h, (\d+)\)", hive).group(1))), (336, float(re.search(r"336, 720, (\d+)\)", hive).group(1))))))
play_page = play; page = (ROOT / "assets/quiz/game.html").read_text(encoding="utf-8")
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
check("the phone in the simple look draws no character", all("if (simple || !CAST || !id) return null;" in h.split("function man(id, face, w) {")[1][:80] for h in (page, play_page)))

# ---- a weak TV, an old Android
check("nothing moves with the animations off, on a weak TV or with the light mode; every move (sitting down too) stops when the screen leaves the front and a late redraw behind another screen starts none; the pictures go when it closes",
      "animate && !prefs.liteNow(this)" in base and "animate = tier != Prefs.RAM_LOW && anim > 0f;" in base and "anim > 0 && !low && !new Prefs(this).liteNow(this)" in hub and "if (!moves || resting) return;" in scene and "v == null || !moves || resting" in scene and "if (resting) { end.run(); return; }" in scene and ".animate()" not in scene
      and "if (scene != null) scene.rest();" in base.split("protected void onPause()")[1][:300] and "scene.rest(); super.onPause();" in hub and "scene.wake();" in hub and "scene.wake();" in base and "resting = true; stop();" in scene and "scene.close(); super.onDestroy();" in base and "scene.close(); super.onDestroy();" in hub and "kept.clear();" in art.split("void close()")[1][:400] and "recycle()" not in art.split("void close()")[1][:400])   # let go, not recycled: a view may draw one once more (R-1600)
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
check(f"the places are {packed // 1024} KB in the APK ({size // 1024} KB open): well under the 400 KB they may add; the people's pictures have their own limit above", packed < 200_000)
check("the tables under the games are what their script writes", subprocess.run([sys.executable, str(ROOT / ".github/tools/make_game_tables.py"), "--check"], capture_output=True).returncode == 0)
doc = (ROOT / "docs/GAMES-LOOK.md").read_text(encoding="utf-8") if (ROOT / "docs/GAMES-LOOK.md").exists() else ""
check("docs/GAMES-LOOK.md says where the drawings come from, how to add a character, the simple look and the banner's place", all(w in doc for w in ("games/art/people.js", "make_art.mjs", "people_pics.mjs", "assets/art/people", "--ready", "GameScene", "الشكل البسيط", "banner(")))
sys.exit(1 if failed else 0)
