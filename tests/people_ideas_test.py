"""4.4 four ideas from people on GitHub («أوقات الليل», «دعاء الوسيلة», «الذهب بالعيار», «تكبير مباراة فريقك»): their settings from the command to the
page's address, off by default, the dua's words and its times on the home (tests/PeopleIdeasRun.java, on a JVM). What the page shows is
tests/people_page_test.mjs, the export and import tests/settings_move_test.py.
Run: python3 tests/people_ideas_test.py"""
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
from tight import tight   # the built page has no spaces beside signs
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    if not ok:
        failed += 1


def text(p):
    return Path(p).read_text(encoding="utf-8")


prefs, rcv, st = text(SAVER / "Prefs.java"), text(SAVER / "SaverReceiver.java"), text(SAVER / "SettingsActivity.java")
words, hub, tsv = text(SAVER / "Words.java"), text(SAVER / "SettingsHub.java"), text(ROOT / "i18n/en/saver.tsv")
sh, docs, tree, feats = text(ROOT / "optimize/saver.sh"), text(ROOT / "docs/SETTINGS.md"), text(ROOT / "docs/SETTINGS-TREE.md"), text(ROOT / "docs/FEATURES.md")
parts, rule, tpl = text(SAVER / "Parts.java"), text(HOME / "BackupRule.java"), text(ROOT / "src/template.html")
fragment = prefs.split("String fragment()")[1].split("\n    }\n")[0]
# title, command, its words, key in the settings file, the page's address, section
ROWS = [("تكبير مباراة فريقك", "matchbig", ("on", "off"), "matchBig", "&mbig=1", "CONTENT"),
        ("دعاء الوسيلة", "duaadhan", ("on", "off"), "duaAdhan", "&duaadhan=1", "PRAY"),
        ("أوقات الليل", "nightline", ("off", "mid", "third"), "nightLine", "&nline=", "PRAY"),
        ("الذهب بالعيار", "goldcard", ("off", "with", "only"), "goldCard", "&gold=", "CONTENT")]
for title, cmd, vals, key, frag, sec in ROWS:
    switch = vals == ("on", "off")
    check(f"{cmd}: off by default, and it joins the page's address only when on",
          (f'sp.getBoolean("{key}", false)' in prefs and f'+ ({key}() ? "{frag}" : "")' in fragment) if switch
          else ('{{"off", "بدون"}' in prefs.split({"nightLine": "NIGHT_LINES", "goldCard": "GOLD_CARDS"}[key] + " = ")[1][:20]
                and f'("off".equals({key}()) ? "" : "{frag}" + {key}()' in fragment))
    check(f"{cmd}: the word is checked before anything is set, then set, and `show` says it",
          f"error: {cmd} is one of" in rcv and rcv.index(f"error: {cmd} is one of") < rcv.index("if (idle != null) {   // first")
          and f"p.set{key[0].upper()}{key[1:]}(" in rcv and f'"\\n{cmd}: "' in rcv and f"[--es {cmd} {'|'.join(vals)}]" in rcv)
    check(f"{cmd}: the row «{title}» is in the settings, its map, its order, its part and in English",
          f'row("{title}"' in st and f'S.n("{title}")' in words and f"\n{title}\t" in tsv and f'{{"{title}", {sec}}}' in hub
          and hub.count(f'"{title}"') >= 3 and (title in parts or key == "matchBig"))
    check(f"{cmd}: saver.sh, its usage, the docs and the backup's list",
          f"  {cmd}) case" in sh and f"usage: optimize/saver.sh {cmd} {'|'.join(vals)}" in sh and f"optimize/saver.sh {cmd} " in sh.split("set -euo")[0]
          and f"`optimize/saver.sh {cmd} " in docs and title in docs and title in tree and title in feats and rule.count(f" {key}") >= 2)
check("page: the four are read from the address", all(f"_Q.get('{q}')" in tpl for q in ("nline", "duaadhan", "gold", "goldcc", "mbig")))

# the dua: the app's own hadith, cut by code, never typed
dua, hadith = json.loads(text(ROOT / "dist/dua.json")), text(ROOT / "assets/shared/hadith.json")
bare = lambda s: "".join(c for c in s if not "\u064b" <= c <= "\u0652" and c != "\u0670")
check("dua: dist/dua.json is a piece of assets/shared/hadith.json, number 614, whole from its first word to its last",
      dua["number"] == 614 and dua["text"] in hadith and bare(dua["text"]).startswith("اللهم رب هذه الدعوة") and bare(dua["text"]).endswith("الذي وعدته"), dua)
check("dua: its words are typed nowhere (the template has the build's token, the home reads the file)",
      "__DUA__" in tpl and "الوسيلة والفضيلة" not in bare(tpl) and "web/dua.json" in text(HOME / "DuaAfter.java")
      and all("الوسيلة والفضيلة" not in bare(text(f)) for f in HOME.glob("*.java")))
check("dua: the page has the same text", all(json.dumps(dua["text"], ensure_ascii=False)[1:-1] in text(ROOT / "dist" / n) for n in ("tv.html", "tv-en.html")))
main = text(HOME / "MainActivity.java").split("private void showDuaAfter(")[1].split("\n    }\n")[0]
check("dua on the home: only when chosen, in front, with no adhan playing, the prayers' part on and not in kids mode",
      all(w in main for w in ("cfg.duaAdhan()", "resumed", "!plays", '!cfg.partOff("prayer")', "!Parental.state(this).kids", "PrayerScreen.mask(this)")))
card = text(HOME / "ReminderCard.java")
check("dua on the home: ◀ ▶ close it while «تم» is its only button", "duaSound.getVisibility() == View.VISIBLE) { focus = 1 - focus; paint(); } else away(); }" in card)
check("dua on the home: the one put away is kept in a file, so a home that is made again does not bring it back",
      ".putString(SHUT, dua).apply();" in card and ".getString(SHUT, null))" in card and "duaShut" not in card and "DuaAfter.same(id, dua)" in card)
check("dua on the home: last night's Isha is asked for until Fajr", "d.isha, d.ishaBefore}" in main and "yesterday.add(Calendar.DAY_OF_MONTH, -1);" in text(HOME / "tilawah/DayParts.java"))
sounds = [f.name for f in (ROOT / "assets/recordings").glob("*.mp3")]
check("sound: no recording yet, so no file in the page and no button", bool(sounds) or tight("const SOUNDS = {}") in tight(text(ROOT / "dist/tv.html")), sounds)

STUBS = {"android/content/Context.java": "package android.content; public class Context { public Assets getAssets() { return null; } public static class Assets { public java.io.InputStream open(String s) { return null; } } }",
         "org/json/JSONObject.java": "package org.json; public class JSONObject { public JSONObject(String s) { } public int getInt(String k) { return 0; } public String getString(String k) { return null; } }",
         "sa/urtv/home/S.java": "package sa.urtv.home; class S { static String t(String s, Object... a) { return s; } }",
         "sa/urtv/home/Digits.java": "package sa.urtv.home; class Digits { static String of(String s) { return s; } }"}
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        files = []
        for name, body in STUBS.items():
            f = Path(tmp, "stub", name)
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(body, encoding="utf-8")
            files.append(str(f))
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *files, str(HOME / "DuaAfter.java"), str(ROOT / "tests/PeopleIdeasRun.java")], capture_output=True, text=True)
        check("DuaAfter compiles on a JVM", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            r = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.PeopleIdeasRun"], capture_output=True, text=True)
            check("the dua's times on the home (PeopleIdeasRun)", r.returncode == 0 and r.stdout.strip() == "done", r.stdout + r.stderr)
else:
    print("SKIP the JVM run (no javac here)")
sys.exit(1 if failed else 0)
