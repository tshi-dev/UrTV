#!/usr/bin/env python3
"""«أرقام البيت» (docs/GAMES-NUMBERS.md): the people of the home and their numbers on a plain JVM (tests/HomePeopleTest.java), and what the owner asked for by the source: off until
somebody says yes, offered once, nothing leaves the TV, kids mode and the family lock, a line at the end of a game at most, off = the games as before."""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(what, ok, extra=""):
    global failed
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  -> " + str(extra)[:600]))
    if not ok: failed += 1
def src(n): return (APP / f"{n}.java").read_text(encoding="utf-8")
def code(s): return re.sub(r"/\*.*?\*/|//[^\n]*", "", s, flags=re.S)

if not shutil.which("javac"):
    print("SKIP the numbers of the home: no javac"); sys.exit(1)
with tempfile.TemporaryDirectory() as tmp:
    files = [str(APP / f"{n}.java") for n in ("HomePeople", "PhoneRoom", "GamePhoneRoom", "FirstPress", "GamePeople", "GameNames", "QuizRoom", "DigitsText")] + [str(ROOT / "tests/HomePeopleTest.java")]
    c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp, *files], capture_output=True, text=True)
    check("the people of the home need no Android", c.returncode == 0, c.stderr[-600:])
    if c.returncode == 0:
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.HomePeopleTest"], capture_output=True, text=True, timeout=120)
        for l in r.stdout.splitlines():
            if l.startswith(("PASS", "FAIL")):
                print(l); failed += l.startswith("FAIL")
        check("the JVM test ran to the end", r.returncode == 0 or "FAIL" in r.stdout, r.stderr[-600:])

store, people, page, game, hub, st = src("HomeStore"), src("HomePeople"), src("NumbersActivity"), src("GameActivity"), src("QuizGamesActivity"), src("SettingsActivity")
java = {p.stem: p.read_text(encoding="utf-8") for p in APP.glob("**/*.java")}
check("off until somebody says yes, kept in a file of its own", 'sp(c).getBoolean("on", false)' in store and 'getSharedPreferences("homepeople"' in store)
check("off: no name goes into the join page, no room knows a person, nothing is counted",
      'return on(c) ? read(c, HomePeople::json) : ""' in store and "return !on(c) ? null : new PhoneRoom.Homes()" in store and game.count("if (HomeStore.on(this)) homeAnswerOf(") == 1
      and "if (HomeStore.on(this) && !id.isEmpty()) HomeStore.change" in game and "if (!HomeStore.on(this)) { if (!homeCut) HomeStore.ended(this); return; }" in game)
net = re.compile(r"\bNet\.|HttpURLConnection|URLConnection|RelayLink|Socket|okhttp|Reports?\.")
check("nothing leaves the TV: the numbers, their store and their page touch no network", not [n for n, s in (("HomeStore", store), ("HomePeople", people), ("NumbersActivity", page)) if net.search(code(s))])
users = sorted(n for n, s in java.items() if re.search(r"\bHome(Store|People)\b", code(s)))
allowed = {"HomeStore", "HomePeople", "HomeSeats", "NumbersActivity", "GameActivity", "QuizActivity", "QuizGamesActivity", "PhonePlay", "SettingsActivity", "TurnPeople"}   # TurnPeople: «دور مين؟» on this TV offers the names of the house, none with guests
check("…and nobody else reads them (a new reader is looked at first)", set(users) <= allowed, sorted(set(users) - allowed))
check("the usage count, the reports and the phone's settings page know nothing of it", not [n for n, s in java.items() if n != "MoveExportRule" and n != "HomeStore" and '"homepeople"' in s])
check("the room gives the phones no number: names and characters only", "asked" not in re.search(r"String json\(\) \{.*?\n    \}", people, re.S).group(0))
check("offered once: after two rounds, never again whatever the answer, and never with kids mode or the lock",
      "if (HomeStore.chosen(c) || GuestsMask.on(c) || HomeStore.asked(c) || !HomeStore.played(c)) return false;\n        HomeStore.setAsked(c);" in page and "if (a.free && front && drawn > 0 && NumbersActivity.askNow(this)) { opened = false; return; }" in hub and "if (offer && !a.free) { finish(); return; }" in page)
check("with kids mode or the family lock nobody is changed, removed or begun from zero, on the page and in the settings",
      "private boolean latin, full, locked = true" in page and 'if (!locked) { String s = S.t("تعديل")' in page and "if (p == null || locked) { pages(ME); return; }" in page and "if (!locked) { go.run();" in page and "if (n.isEmpty() || locked) return;" in page
      and re.search(r"private void homeNumbers\(\) \{\s*if \(GuestsMask\.on\(this\)\) \{[^}]*return; \}\s*AdGate\.ask\(this, a -> \{\s*if \(!a\.free\)", st) and "free = takka;" in src("AdGate"))
check("the settings row: on and off, the numbers, from zero after a question", 'row("أرقام البيت", HomeStore.chosen(this)' in st and '"شوف الأرقام", "ابدأ من الصفر", "إيقاف"' in st and 'setTitle("نبدأ أرقام البيت من الصفر؟")' in st)
check("at most one line at the end of a game: the game's own best result first, else the home's", "if (more != null) endLine(more, 490); else if (homeLine != null) endLine(homeLine, 760);" in game and game.count("endLine(homeLine") == 3
      and "homeOver(names, s.nobody() ? null : r); if (homeLine != null) endLine(homeLine, 500); return homeLine != null;" in game and "bestLine(" not in src("PenaltyActivity") and src("PenaltyActivity").count("ended(score, names)") == 1)   # the third: a game with its own last screen, which has no best result of its own
check("a round is counted once, however often its end is drawn, and not again when the people move between the phones and the remote",
      "if (homeDone) return; homeDone = true;" in game and "if (on && !again) { homeDone = homeCut = false; homeLine = null; homeBy.clear(); }" in game and "homeBy.clear(); homeBy.putAll(homeRoom()); phonesPicked(0);" in game)
closest = src("ClosestActivity")
check("a question with no right answer counts for nobody: the closest number, votes, drawings, buzzers", "protected boolean rightOrWrong() { return false; }" in closest and "if (rightOrWrong()) for" in src("AskActivity") and '"choose", "odd", "tf", "word", "blank"' in src("EngineGameActivity"))
check("the first time one line says to keep the same name, on the TV and on the phone", 'first ? S.t("خلّوا نفس الاسم كل مرة، عشان أرقامكم تبقى لكم")' in src("HomeSeats") and all("keep:" in (ROOT / f"assets/quiz/{f}.html").read_text(encoding="utf-8") for f in ("game", "play")))
check("no underline, no « » and no outline in the new pages", not re.search(r"setStroke|UNDERLINE", page + src("HomeSeats")) and not re.search(r'"[^"\n]*[«»]', code(page + src("HomeSeats"))))
check("R-1226 guests mode: the names and numbers are off everywhere, the page closes, nothing is counted, offered or lost, and a room that is open already gives no name",
      "static boolean on(Context c) { return chosen(c) && !GuestsMask.on(c); }" in store and "if (!chosen(c) && !asked(c) && !GuestsMask.on(c))" in store and page.count("if (GuestsMask.on(this)) { finish(); return; }") == 2
      and "return !on(c) ? null : read(" in store and "!on(c) ? null : HomeStore.add(" in store and '{"page:NumbersActivity", HIDDEN' in src("GuestsRule")
      and not [n for n, s in java.items() if n not in ("HomeStore", "NumbersActivity", "SettingsActivity") and "HomeStore.chosen(" in s])
check("R-1227 guests mode comes on while «مين يلعب؟» is open: the list goes with the next look at the screen and with the next key",
      "guestsHere(); redraw();" in game and "if (guestsHere()) { redraw(); return; }" in game and "closeFaces(); closeSeats(); namesMode = 0; return true;" in game
      and "boolean went = guestsHere(); if (went || GuestsMask.on(c)) redraw();" in game and "{ if (GuestsMask.on(c)) finish(); }" in page)
check("R-1241 the switch while any names list is open closes it, and a names button that went keeps no focus: OK there never opens a list without a kind",
      "namesMask == GuestsMask.on(this)" in game and "namesMask = GuestsMask.on(this);" in game and "if (!c.names) c.btn = 0; }" in game and "String kind = peopleKind(); if (kind == null) { redraw(); return; }" in game
      and src("GamePrefs").count("if (GuestsMask.on(c)) { guestNames.put(") == 2)
check("R-1227 kids mode or the lock: nobody new, from the remote or from a phone", "HomePeople.Person add(Context c, String name, String look) { if (closed(c)) return null;" in store and "!AdGate.free(c)" in store and "else if (HomeStore.closed(this)) {" in game)
check("Android 5 and 6: no Map.merge, List.sort, removeIf, getOrDefault in what the numbers use", not [n for n in ("HomePeople", "HomeStore", "HomeSeats", "NumbersActivity") if re.search(r"\.(merge\([^)]*::|sort\(\(|removeIf\(|getOrDefault\(|computeIf\w+\(|putIfAbsent\()", re.sub(r"Collections\.sort\(v, \(", "", src(n)))])
big = [(int(z), int(h), l.strip()[:60]) for l in page.splitlines() for z, h in re.findall(r"line\((?!percent).*?, (\d+), \d+, (?:0xFFFFFFFF|GOLD), display, Gravity\.(?:START|END), .*?\), [^;]*?, (\d+)\);", l)]
check("R-1243 the box of every big title is twice its letters or more: the dots under a ي are whole", len(big) >= 7 and all(h >= 2 * z for z, h, _ in big) and "fitSize(big, 92, 1080, 130, 1), GameLook.WHITE, true), 1100, 170, 96, 84)" in game, big)
sys.exit(1 if failed else 0)
