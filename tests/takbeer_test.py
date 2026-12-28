#!/usr/bin/env python3
"""4.5 «تكبير العيد», what is promised beside its times (tests/takbeer_rule_test.py) and the screensaver's page (tests/takbeer_page.test.mjs): its words are one file, letter by letter as copied
from its source, and stand nowhere else in the code; it is off until the family says yes, the yes to «العيد بكرة؟» only offers it, once; no sound, no network, no log; any key puts its card away; it
steps down for an adhan, a task's card, a goal, the iftar and the children's moon.   Run: python3 tests/takbeer_test.py"""
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


read = lambda p: Path(p).read_text(encoding="utf-8")
def code(p): return re.sub(r"(?m)(^|[\s;{})])//.*$", r"\1", re.sub(r"/\*.*?\*/", "", read(p), flags=re.S))
def body(text, head):
    i = text.index(head)
    j, n = text.index("{", i), 0
    for k in range(j, len(text)):
        n += {"{": 1, "}": -1}.get(text[k], 0)
        if n == 0: return text[i:k + 1]


# ---- the words
f = json.loads(read(ROOT / "assets/shared/takbeer.json"))
check("the words are the source's, letter by letter (their hash; never write them again by hand)", hashlib.sha256(f["text"].encode()).hexdigest() == "83603212fe91ffe5e694052e8c9276ee696a6cb3a303d7228ffeb8c05c4dc716" and f["source"] == "https://binbaz.org.sa/fatwas/8774" and f["number"] == 8774, f)
piece = f["text"].split("، ")[1]
places = [str(p.relative_to(ROOT)) for d in ("src", "i18n", "android/app/src", "android/launcher/src", "docs", "tests") for p in (ROOT / d).rglob("*") if p.is_file() and p.suffix in (".java", ".js", ".mjs", ".html", ".tsv", ".py", ".md", ".xml", ".json", ".css") and piece in p.read_text(encoding="utf-8", errors="replace")]
check("and stand in no other file: one place", not places, places)
build = read(ROOT / "src/build.py")
check("the page has them from that file, after the translation: Arabic in English too", 'js.replace("__TAKBEER__"' in build and build.index("tr.translate(js, tr.load())") < build.index('js.replace("__TAKBEER__"') and "TAKBEER = __TAKBEER__" in read(ROOT / "src/eid.js"))
check("the home has them from that file", "include 'takbeer.json'" in read(ROOT / "android/launcher/build.gradle") and 'open("web/takbeer.json")' in read(HOME / "Takbeer.java"))

# ---- off until yes
own, card, eid, home, page = code(HOME / "Takbeer.java"), code(HOME / "TakbeerCard.java"), code(HOME / "Eid.java"), code(HOME / "EidHome.java"), code(HOME / "EidActivity.java")
main, js = code(HOME / "MainActivity.java"), read(ROOT / "src/eid.js")
check("off by itself, on the home and on the page", "getBoolean(ON, false)" in own and "takbeer: _Q.get('takbeer') === '1'" in read(ROOT / "src/template.html"))
sets = {p.name: len(re.findall(r"Takbeer\.set\(", code(p))) for p in HOME.rglob("*.java") if "Takbeer.set(" in code(p)}
check("turned on in two places only: its row, and the yes to its own question", sets == {"EidActivity.java": 1, "EidHome.java": 1} and "Takbeer" not in eid, sets)
offer, asks = body(home, "private void offer()"), body(home, "private void question(")
check("the yes to «العيد بكرة؟» does not turn it on, it offers it: once in this TV's life, the focus on no", "Takbeer.set" not in asks and asks.count("offer()") == 1 and "Eid.say(a, EidRule.said(day, true)); offer();" in asks
      and "!Takbeer.offer(a)) return;" in offer and re.search(r'S\.t\("نعم"\), \(\) -> \{ Takbeer\.set\(a, true\); return true; \}\)\s*\.answer\(S\.t\("لا"\), null\)\.safe\(\)\.show\(\)', offer) is not None, offer)
once = body(own, "static boolean offer(")
check("kept as asked before it is asked; a family that has chosen by itself is never asked", once.index("putBoolean(OFFERED, true)") < once.index("return true") and "getBoolean(OFFERED, false)) return false" in once and "putBoolean(OFFERED, true)" in body(own, "static void set("))
due = body(own, "static String due(")
check("off, nothing is worked out", due.index("if (!on(c)") < due.index("DayParts.now") and "return null" in due[:due.index("DayParts.now")])
check("its card is not made until it is first due", main.count("new TakbeerCard(") == 1 and "if (takbeer == null) takbeer = new TakbeerCard(" in body(main, "private void showTakbeer("))

# ---- quiet
every = own + card + code(HOME / "TakbeerRule.java")
out = re.findall(r"HttpURL\w*|new URL\(|https?://|Socket|DownloadManager|WebView|Log\.\w\(|printStackTrace|System\.(?:out|err)|MediaPlayer|SoundPool|ToneGenerator|playSoundEffect|AudioTrack|INFINITE|setRepeat\w+|postDelayed|Timer\b", every)
check("no sound, no network, no log, nothing that runs on", not out, out)
tk = js[js.index("// ---- 4.5 «تكبير العيد»"):]
check("nor on the page", not re.findall(r"Audio|fetch\(|XMLHttpRequest|setInterval|animation|duaSound", tk))
check("no line round its card, on the home or the page", "setStroke" not in card and ".rm.tk-card{border:0;" in js)

# ---- what goes before it
show = body(main, "private void showTakbeer(")
check("never over the iftar, the moon, an adhan, a task's card, a goal, or somebody who is in the middle of something", all(x in show for x in ("OverHome.IFTAR", "OverHome.MOON", "!NowPlaying.adhanLive()", "!reminder.showing()", "!KickoffOverlay.showing()", "eid.still()", "edit == null", "hasWindowFocus()", "resumed")), show)
keys = main[main.index("if (adhanTakes(e)) return true;"):][:900]
check("the adhan's key and a task's card come before it", keys.index("reminder.key(e)") < keys.index("takbeer.key(e)") < keys.index("iftar.key(e)"))
check("any key puts it away until the next prayer; the volume stays the TV's", "Takbeer.shut(c, id)" in body(card, "private void done()") and "ReminderKeys.PASS) return false" in body(card, "boolean key("))
check("it goes when the home does", main.count("takbeer.hide()") == 2 and "if (takbeer != null) takbeer.hide();" in body(main, "protected void onPause()"))
check("the page: one card at a time, and never over an adhan or the iftar", "!ADHAN_LIVE && !(IFTAR && IFTAR.up())" in tk and "REM_NOW || DUA_NOW ? -1" in tk)
for a, b in ((HOME, SAVER),):
    x, y = read(a / "GuestsRule.java"), read(b / "GuestsRule.java")
    check("guests: it stays, on both sides", all('{"takbeer", STAYS' in s for s in (x, y)))
print(f"{failed} failed" if failed else "all passed")
sys.exit(1 if failed else 0)
